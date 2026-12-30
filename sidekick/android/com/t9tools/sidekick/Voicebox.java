package com.t9tools.sidekick;

import android.content.*;
import android.media.*;
import android.os.Build;
import com.k2fsa.sherpa.onnx.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

/**
 * Sidekick's own reading voices. They come with the app and run on the phone, with no internet. One sentence is made while the one before
 * it plays, so there's only a wait before the first. A voice is copied out of the app the first time it's used, and only one is kept.
 */
final class Voicebox {
    interface Done { /** code 0 means all went well. */ void done(int turn, int code); }
    private static final int REST = 250;      // quiet after each sentence, in thousandths of a second
    private static final short[] END = {};
    private final Context c; private final Done out; private final ExecutorService maker = Executors.newSingleThreadExecutor();
    private OfflineTts tts; private String loaded = "";      // only touched by the maker
    private volatile int turn = -1;
    Voicebox(Context c, Done d) { this.c = c; out = d; }
    /** Is the speech engine in this app made for this phone's processor? */
    static boolean fits() { for (String a : Build.SUPPORTED_ABIS) if (a.equals("arm64-v8a") || a.equals("armeabi-v7a")) return true; return false; }

    /** Gets a voice ready, so an answer can start sooner. */
    void warm(final String voice) { maker.execute(new Runnable() { @Override public void run() { try { open(voice, false); } catch (Throwable e) { /* say() will report it */ } } }); }
    /** Lets go of the voice's memory. */
    void drop() { stop(); maker.execute(new Runnable() { @Override public void run() { close(); } }); }
    void quit() { drop(); maker.shutdown(); }
    void stop() { turn = -1; }
    boolean busy() { return turn >= 0; }
    /** fresh: the person picked this voice by hand, so it's worth another try even if it went wrong before. */
    void say(final String words, final String voice, final int id, final boolean fresh) {
        turn = id; final BlockingQueue<short[]> ready = new ArrayBlockingQueue<short[]>(3);
        maker.execute(new Runnable() { @Override public void run() {
            boolean playing = false;
            try {
                if (turn != id) return; open(voice, fresh);
                for (String s : Engine.sentences(Engine.spell(words))) {
                    if (turn != id) return; float[] f = tts.generate(s, 0, 1f).getSamples(); if (f == null || f.length == 0) continue;
                    short[] b = new short[f.length + RATE * REST / 1000]; for (int i = 0; i < f.length; i++) b[i] = Engine.louder(f[i], voice);
                    if (!playing) { playing = true; new Thread(new Player(ready, id)).start(); } if (!hand(ready, b, id)) return;
                }
                if (!playing) finish(id, 303); else hand(ready, END, id);
            } catch (Broken e) { finish(id, 302); } catch (Throwable e) { android.util.Log.w("Sidekick", "reading voice", e); finish(id, 301); }
        } });
    }
    private boolean hand(BlockingQueue<short[]> q, short[] b, int id) throws InterruptedException { while (turn == id) if (q.offer(b, 100, TimeUnit.MILLISECONDS)) return true; return false; }
    private void finish(int id, int code) { if (turn != id) return; turn = -1; out.done(id, code); }

    private static final int RATE = 22050;
    private final class Player implements Runnable {
        private final BlockingQueue<short[]> q; private final int id; Player(BlockingQueue<short[]> q, int id) { this.q = q; this.id = id; }
        @Override public void run() {
            AudioTrack t = null;
            try {
                int size = Math.max(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), RATE);      // bytes, so half a second
                t = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(), new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(), size, AudioTrack.MODE_STREAM, AudioManager.AUDIO_SESSION_ID_GENERATE);
                if (t.getState() != AudioTrack.STATE_INITIALIZED) { finish(id, 304); return; } t.play(); int sent = 0;
                while (turn == id) {
                    short[] b = q.poll(100, TimeUnit.MILLISECONDS); if (b == null) continue; if (b == END) break;
                    for (int at = 0; at < b.length && turn == id; ) { int n = t.write(b, at, Math.min(RATE / 10, b.length - at)); if (n <= 0) { finish(id, 305); return; } at += n; sent += n; }      // a tenth of a second at a time, so it hushes quickly
                }
                t.stop(); long most = System.currentTimeMillis() + size * 500L / RATE + 1500; while (turn == id && t.getPlaybackHeadPosition() < sent && t.getPlaybackHeadPosition() > 0 && System.currentTimeMillis() < most) Thread.sleep(20);      // the last of it is still playing
                finish(id, 0);
            } catch (Throwable e) { android.util.Log.w("Sidekick", "reading voice", e); finish(id, 306); } finally { if (t != null) { try { t.pause(); t.flush(); } catch (Exception e) { /* it had stopped */ } t.release(); } }
        }
    }

    // ---- opening a voice
    private static final class Broken extends Exception { }
    private static boolean library;
    private File home() { return new File(c.getNoBackupFilesDir(), "voices"); }
    private void close() { if (tts != null) tts.release(); tts = null; loaded = ""; }
    private void open(String voice, boolean fresh) throws Exception {
        if (loaded.equals(voice)) return; close(); File h = home(); h.mkdirs();
        // A fault inside the engine would close the whole app. So it notes that it's trying, and after two tries that never finished it leaves the voice alone.
        File trying = new File(h, "trying"); if (fresh) trying.delete(); long tries = trying.length(); if (tries >= 2) throw new Broken();
        String v = String.valueOf(c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode); File data = new File(h, "espeak-" + v), model = new File(h, voice + "-" + v + ".onnx"), tokens = new File(h, voice + "-" + v + ".txt");
        File[] old = h.listFiles(); if (old != null) for (File f : old) if (!f.equals(trying) && !f.equals(data) && !f.equals(model) && !f.equals(tokens)) wipe(f);
        if (!data.exists()) unpack(data); if (!tokens.exists()) copy(voice + ".txt", tokens); if (!model.exists()) copy(voice + ".onnx", model);
        FileOutputStream o = new FileOutputStream(trying, true); o.write('x'); o.close();
        if (!library) { System.loadLibrary("sherpa-onnx-jni"); library = true; }
        tts = make(model.getPath(), tokens.getPath(), data.getPath()); tts.generate("Hi.", 0, 1f); loaded = voice; trying.delete();
    }
    static OfflineTts make(String model, String tokens, String data) {
        return new OfflineTts(OfflineTtsConfig.builder().setModel(OfflineTtsModelConfig.builder().setNumThreads(2).setDebug(false).setVits(OfflineTtsVitsModelConfig.builder().setModel(model).setTokens(tokens).setDataDir(data).build()).build()).build());
    }
    private static void wipe(File f) { File[] l = f.listFiles(); if (l != null) for (File x : l) wipe(x); f.delete(); }
    private static void pour(InputStream in, File to) throws IOException { FileOutputStream o = new FileOutputStream(to); try { byte[] b = new byte[65536]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); o.getFD().sync(); } finally { o.close(); } }
    /** Only gets its real name once all of it is there. */
    private void copy(String name, File to) throws IOException { File part = new File(to.getPath() + ".part"); InputStream in = c.getAssets().open("voices/" + name); try { pour(in, part); } finally { in.close(); } if (!part.renameTo(to)) throw new IOException(); }
    private void unpack(File to) throws IOException {
        File part = new File(to.getPath() + ".part"); wipe(part); ZipInputStream z = new ZipInputStream(c.getAssets().open("voices/espeak.zip"));
        try { ZipEntry e; while ((e = z.getNextEntry()) != null) { File f = new File(part, e.getName()); if (e.isDirectory()) f.mkdirs(); else { f.getParentFile().mkdirs(); pour(z, f); } } } finally { z.close(); }
        if (!part.renameTo(to)) throw new IOException();
    }
}
