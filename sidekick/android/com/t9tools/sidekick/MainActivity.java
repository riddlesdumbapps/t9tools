package com.t9tools.sidekick;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.speech.*;
import android.speech.tts.*;
import android.text.*;
import android.util.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** The thin Android layer: keys in, drawing out, the text box, the internet, the key page and the save file. Everything else is in App. */
public class MainActivity extends Activity implements Host {
    private App app;
    private Screen view;
    private EditText box;
    private boolean quiet;
    private long okAt, closedAt;
    private boolean held, waiting;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        app = new App(this); app.opened(); setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);      // so the volume keys change the reading voice
        FrameLayout root = new FrameLayout(this);
        view = new Screen(this);
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        box = new EditText(this) {
            // Back in an empty box always leaves it, even when the T9 keyboard would keep the key
            @Override public boolean onKeyPreIme(int c, KeyEvent e) {
                if (c == KeyEvent.KEYCODE_BACK && app.editing() && length() == 0) {
                    if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) app.key(App.BACK);
                    return true;
                }
                return super.onKeyPreIme(c, e);
            }
        };
        box.setBackground(null); box.setPadding(0, 0, 0, 0); box.setTextColor(0xFF000000);
        box.setSingleLine(true); box.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        box.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        box.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        box.setFilters(new InputFilter[]{new InputFilter.LengthFilter(400)});
        box.setVisibility(View.GONE); box.setFocusable(false);
        box.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { }
            @Override public void afterTextChanged(Editable e) { if (!quiet && app.editing()) app.typed(e.toString()); }
        });
        // some T9 keyboards keep OK for themselves and send "done" instead of the key
        box.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int id, KeyEvent e) {
                if (box.length() > 0 || app.pick >= 0) ok();    // never lets a stray "done" close an empty box
                return true;
            }
        });
        root.addView(box, new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.LEFT));
        setContentView(root);
        theme();
        useKeyboard(false); view.requestFocus();
    }
    @Override protected void onPause() { super.onPause(); front = false; later.removeCallbacks(auto); if (told != null && !told.equals("\n\n")) send(new String[]{"", "", ""}); told = null; app.pause(); }     // leaves the phone's bar clean for what opens next
    @Override protected void onResume() { super.onResume(); front = true; found = null; app.resume(); if (app.editing()) keyboard(); later.removeCallbacks(auto); later.postDelayed(auto, 900); }      // in case the window never says it's in front
    /** Opened again from the phone's menu while it was still running. */
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); app.opened(); }
    private final Runnable auto = new Runnable() { @Override public void run() { if (front) app.autoListen(); } }; private boolean front;
    @Override protected void onDestroy() { super.onDestroy(); closeDoor(); stopListening(); if (reader != null) reader.shutdown(); if (voicebox != null) voicebox.quit(); for (android.media.AudioTrack b : bells) if (b != null) b.release(); work.shutdownNow(); }

    /** One OK press can arrive as both a key and "done", so the second within a moment is ignored. */
    private void ok() {
        long t = SystemClock.uptimeMillis();
        if (t - okAt < 200 || !app.editing()) return;
        okAt = t; app.key(App.OK);
    }
    // ---- The three keys under the screen, handled the same way as in Launchpad and Pocketbook
    @Override public boolean softKeys() { return KeyEvent.keyCodeFromString("KEYCODE_MULTIFUNC_LEFT") > 0; }
    private final android.os.Handler later = new android.os.Handler(); private long taughtAt;
    private final Runnable menuAlone = new Runnable() { @Override public void run() { int k = app.soft.waited(android.os.SystemClock.uptimeMillis()); if (k >= 0) app.key(App.SOFT + k); } };
    private final Runnable teachMenu = new Runnable() { @Override public void run() { app.teachKey(SoftKeys.MENU); } };
    /** True when the key was a soft key and has been dealt with. */
    private boolean softKey(int c, KeyEvent e) {
        boolean press = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0; long t = android.os.SystemClock.uptimeMillis();
        if (app.guide.waitingForKey()) {        // setting them up: the next key pressed is the one
            if (!SoftKeys.teachable(c)) return false;
            if (press && c == SoftKeys.MENU) { if (t - taughtAt > 400) later.postDelayed(teachMenu, 200); }
            else if (press) { later.removeCallbacks(teachMenu); taughtAt = t; app.teachKey(c); }
            return true;
        }
        String n = KeyEvent.keyCodeToString(c); if (!app.soft.mine(c, n) || c == SoftKeys.MENU && !app.softOn()) return false;
        // the last key of the setup can send a late MENU of its own
        if (press && t - taughtAt < 400) return true;
        if (press) { int k = app.soft.press(c, n, t); if (k >= 0) { app.softSeen(); app.key(App.SOFT + k); } else if (k == SoftKeys.WAIT) later.postDelayed(menuAlone, 200); }
        return true;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(), k = map(c);
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN, first = e.getRepeatCount() == 0;
        held = down;
        if (!down && waiting) keyboard();
        if (softKey(c, e)) return true;
        if (app.editing() && app.dlg == null) {
            // the T9 keyboard sees keys first; only what it leaves alone gets here
            if (k == App.OK) { if (down && first) ok(); return true; }
            if (k == App.UP || k == App.DOWN) { if (down) app.key(k); return true; }
            if (k == App.BACK) {
                if (down) {
                    Editable t = box.getText();
                    if (t.length() > 0) { t.delete(t.length() - 1, t.length()); ime().restartInput(box); }
                    else if (first) app.key(App.BACK);
                }
                return true;
            }
            return super.dispatchKeyEvent(e);
        }
        // an extra OK meant for the keyboard must not tick the item that was just added
        if (k == App.OK && SystemClock.uptimeMillis() - closedAt < 400) return true;
        if (k < 0) return super.dispatchKeyEvent(e);
        if (down && (first || k >= App.UP && k <= App.RIGHT)) app.key(k);
        return true;
    }
    private static int map(int c) {
        if (c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9) return c - KeyEvent.KEYCODE_0;
        if (c >= KeyEvent.KEYCODE_NUMPAD_0 && c <= KeyEvent.KEYCODE_NUMPAD_9) return c - KeyEvent.KEYCODE_NUMPAD_0;
        switch (c) {
            case KeyEvent.KEYCODE_DPAD_UP: return App.UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: return App.DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT: return App.LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return App.RIGHT;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: return App.OK;
            case KeyEvent.KEYCODE_BACK: return App.BACK;
            case KeyEvent.KEYCODE_STAR: case KeyEvent.KEYCODE_NUMPAD_MULTIPLY: return App.STAR;
            case KeyEvent.KEYCODE_POUND: return App.POUND;
            default: return -1;
        }
    }

    // ---- Text box
    private InputMethodManager ime() { return (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); }
    /**
     * Off: this window has nothing to do with the keyboard, so it can't show up and every key comes to the app.
     * On: only while the text box is open.
     */
    private void useKeyboard(boolean on) {
        int f = WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        if (on) getWindow().clearFlags(f); else getWindow().addFlags(f);
    }
    private final Runnable show = new Runnable() {
        @Override public void run() { if (app.editing() && box.hasFocus()) ime().showSoftInput(box, 0); }
    };
    private void keyboard() {
        waiting = false;
        if (!app.editing()) return;
        useKeyboard(true);
        box.setFocusable(true); box.setFocusableInTouchMode(true); box.requestFocus();
        box.post(show); box.postDelayed(show, 200);     // the second try covers phones slow to connect the keyboard
    }
    @Override public void openEditor(String initial, boolean exact) {
        box.setInputType(exact ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        quiet = true; box.setText(initial); box.setSelection(box.length()); quiet = false;
        view.place(); box.setVisibility(View.VISIBLE);
        if (!held) { keyboard(); return; }
        // connect once the key that opened this is let go, so the keyboard doesn't see half a key press
        waiting = true;
        box.postDelayed(new Runnable() { @Override public void run() { if (waiting) keyboard(); } }, 500);
    }
    @Override public void closeEditor() {
        waiting = false; closedAt = SystemClock.uptimeMillis();
        box.removeCallbacks(show);
        ime().hideSoftInputFromWindow(box.getWindowToken(), 0);
        // Focus must go somewhere else first: left alone, Android gives it straight back to the text box.
        view.requestFocus();
        box.setFocusable(false); box.setVisibility(View.GONE);
        ime().restartInput(view);
        useKeyboard(false);
    }

    // ---- Other apps
    @Override public boolean text(String m) { return start(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).putExtra("sms_body", m).putExtra(Intent.EXTRA_TEXT, m)); }
    @Override public boolean browse(String url) { return url.startsWith("http") && start(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)); }
    private boolean start(Intent i) { try { startActivity(i); return true; } catch (Exception e) { return false; } }
    @Override public String paste() {
        try {
            ClipData c = ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
            return c == null || c.getItemCount() == 0 ? null : String.valueOf(c.getItemAt(0).coerceToText(this));
        } catch (Exception e) { return null; }
    }

    // ---- The rest of Host
    @Override public int now() { Calendar c = Calendar.getInstance(); return Dates.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)) * 1440 + c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); }
    private final ExecutorService work = Executors.newCachedThreadPool();
    @Override public void background(Runnable r) { work.execute(r); }
    @Override public void ui(Runnable r) { runOnUiThread(r); }
    private Vault vault; private final String[] keys = new String[2];
    @Override public String key(int i) { if (vault == null) vault = new Vault(this); if (keys[i] == null) keys[i] = vault.get(i); return keys[i]; }
    @Override public void setKey(int i, String k) { key(i); if (vault.put(i, k)) keys[i] = k; else Toast.makeText(this, "Couldn't save the key on this phone.", Toast.LENGTH_LONG).show(); }

    // ---- The internet
    @Override public Engine.Net net() { return new Engine.Net() { @Override public Engine.Reply send(String method, String url, String[] h, String body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(15000); c.setReadTimeout(45000); c.setInstanceFollowRedirects(false); c.setRequestMethod(method); for (int i = 0; i < h.length; i += 2) c.setRequestProperty(h[i], h[i + 1]);
            if (body != null) { byte[] b = body.getBytes("UTF-8"); c.setDoOutput(true); c.setFixedLengthStreamingMode(b.length); OutputStream o = c.getOutputStream(); o.write(b); o.close(); }
            int code = c.getResponseCode(); InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream(); if (in != null) { byte[] b = new byte[16384]; int n; while ((n = in.read(b)) > 0 && o.size() < 4000000) o.write(b, 0, n); in.close(); }
            return new Engine.Reply(code, o.toString("UTF-8"));
        } catch (RuntimeException e) { throw new IOException(e.toString()); } finally { c.disconnect(); }
    } }; }

    // ---- Voice. Sound is only recorded between pressing Speak and the end of the question, and is never saved.
    @Override public long millis() { return SystemClock.elapsedRealtime(); }
    @Override public boolean mic() { return checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED; }
    @Override public void askMic() { requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, 7); }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { if (code == 7 && r.length > 0) app.micAnswer(r[0] == android.content.pm.PackageManager.PERMISSION_GRANTED); }
    @Override public void appSettings(String app) { start(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + (app.isEmpty() ? getPackageName() : app)))); }
    private List<String[]> found;      // looked up again each time the app comes back
    @Override public List<String[]> voices() {
        if (found != null) return found; List<String[]> mine = new ArrayList<String[]>(), built = new ArrayList<String[]>(); android.content.pm.PackageManager pm = getPackageManager(); Set<String> had = new HashSet<String>();
        try {
            for (android.content.pm.ResolveInfo r : pm.queryIntentServices(new Intent(RecognitionService.SERVICE_INTERFACE), 0)) add(pm, r.serviceInfo, "s:", had, mine, built);
            for (android.content.pm.ResolveInfo r : pm.queryIntentActivities(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH), 0)) add(pm, r.activityInfo, "a:", had, mine, built);
        } catch (Exception e) { /* what was found so far will do */ }
        mine.addAll(built); return found = mine;
    }
    private void add(android.content.pm.PackageManager pm, android.content.pm.ComponentInfo c, String kind, Set<String> had, List<String[]> mine, List<String[]> built) {
        if (c == null || !c.exported || c.packageName.equals(getPackageName())) return; String name = String.valueOf(c.applicationInfo.loadLabel(pm)).trim(); boolean twin = !had.add(c.packageName);
        ((c.applicationInfo.flags & (android.content.pm.ApplicationInfo.FLAG_SYSTEM | android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) == 0 ? mine : built).add(new String[]{kind + c.packageName + "/" + c.name, name + (twin && kind.equals("a:") ? " window" : "")});
    }
    @Override public boolean canHear(String id) { int i = id.indexOf('/'); return i < 3 || getPackageManager().checkPermission(android.Manifest.permission.RECORD_AUDIO, id.substring(2, i)) == android.content.pm.PackageManager.PERMISSION_GRANTED; }
    private static ComponentName part(String id) { int i = id.indexOf('/'); return new ComponentName(id.substring(2, i), id.substring(i + 1)); }
    private static Intent speech(Context c) { return new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, c.getPackageName()); }
    /** A voice app that listens in its own window hands the words back here. */
    @Override protected void onActivityResult(int code, int result, Intent i) {
        super.onActivityResult(code, result, i); if (code != 8) return; ArrayList<String> l = i == null ? null : i.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS); app.outside(result != RESULT_OK || l == null || l.isEmpty() || l.get(0) == null ? null : l.get(0));
    }
    private SpeechRecognizer phone; private volatile Taker taker;
    @Override public void listen(String id, boolean bell, int noise) {
        stopListening(); int wait = bell ? ring(true) : 0; if (id.startsWith("a:")) { try { startActivityForResult(speech(this).setComponent(part(id)).putExtra(RecognizerIntent.EXTRA_PROMPT, "What would you like to know?"), 8); } catch (Exception e) { app.earTrouble(false, 106); } return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); if (!id.isEmpty()) listenPhone(id, wait); else { taker = new Taker(wait, noise); work.execute(taker); } }
    private final android.media.AudioTrack[] bells = new android.media.AudioTrack[2];
    @Override public void bellOff() { ring(false); }
    /** Rings, and says how long to wait before listening. 0 when it can't be heard anyway. */
    private int ring(boolean start) {
        int i = start ? 0 : 1; if (sound().getStreamVolume(android.media.AudioManager.STREAM_MUSIC) == 0) return 0;
        try {
            if (bells[1 - i] != null) bells[1 - i].stop();
            if (bells[i] == null) { short[] b = Ear.bell(start); bells[i] = new android.media.AudioTrack(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build(), new android.media.AudioFormat.Builder().setSampleRate(Ear.BELL_RATE).setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT).setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build(), b.length * 2, android.media.AudioTrack.MODE_STATIC, android.media.AudioManager.AUDIO_SESSION_ID_GENERATE); bells[i].write(b, 0, b.length); }
            else { bells[i].stop(); bells[i].reloadStaticData(); }
            bells[i].play(); return Ear.BELL_MS + 60;
        } catch (Exception e) { bells[i] = null; return 0; }
    }
    @Override public void finishListening() { if (phone != null) phone.stopListening(); Taker t = taker; if (t != null) t.done = true; }
    @Override public void stopListening() { getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); Taker t = taker; taker = null; if (t != null) t.dropped = true; SpeechRecognizer p = phone; phone = null; if (p != null) try { p.cancel(); p.destroy(); } catch (Exception e) { /* gone already */ } }
    /** Records until the person stops talking, then hands the sound to App. */
    private final class Taker implements Runnable {
        volatile boolean done, dropped; private final Taker me = this; private final int wait, noise; Taker(int ms, int n) { wait = ms; noise = n; }
        private void tell(final byte[] wav, final int trouble) { ui(new Runnable() { @Override public void run() { if (taker != me) return; stopListening(); if (trouble != 0) app.earTrouble(false, trouble); else app.recorded(wav); } }); }
        @Override public void run() {
            android.media.AudioRecord m = null;
            try {
                Thread.sleep(wait); if (dropped) return;      // the bell isn't part of the question
                int min = android.media.AudioRecord.getMinBufferSize(Ear.RATE, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT); m = new android.media.AudioRecord(android.media.MediaRecorder.AudioSource.VOICE_RECOGNITION, Ear.RATE, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT, Math.max(min, Ear.RATE));
                if (m.getState() != android.media.AudioRecord.STATE_INITIALIZED) { tell(null, 101); return; } m.startRecording(); if (m.getRecordingState() != android.media.AudioRecord.RECORDSTATE_RECORDING) { tell(null, 102); return; }
                Ear ear = new Ear(noise); short[] b = new short[Ear.FRAME]; boolean end = false; int n = 0;
                while (!end && !done && !dropped) { int got = 0; while (got < b.length) { int r = m.read(b, got, b.length - got); if (r <= 0) { tell(null, 103); return; } got += r; } end = ear.feed(b, got); if (n++ % 2 == 0) { final float v = ear.level; ui(new Runnable() { @Override public void run() { if (taker == me) app.loud(v); } }); } }
                if (!dropped) tell(ear.spoke || done && ear.enough() ? ear.wav() : null, 0);
            } catch (Exception e) { tell(null, 104); } finally { if (m != null) { try { m.stop(); } catch (Exception e) { /* never started */ } m.release(); } }
        }
    }
    private void listenPhone(String id, int wait) {
        try {
            final SpeechRecognizer p = SpeechRecognizer.createSpeechRecognizer(this, part(id)); phone = p;
            p.setRecognitionListener(new RecognitionListener() {
                private String best(Bundle b) { ArrayList<String> l = b == null ? null : b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); return l == null || l.isEmpty() || l.get(0) == null ? "" : l.get(0); }
                @Override public void onReadyForSpeech(Bundle b) { } @Override public void onBeginningOfSpeech() { } @Override public void onBufferReceived(byte[] b) { } @Override public void onEndOfSpeech() { if (phone == p) app.earShut(); } @Override public void onEvent(int t, Bundle b) { }
                @Override public void onRmsChanged(float v) { if (phone == p) app.loud(Math.max(0, Math.min(1, (v + 2) / 12))); }
                @Override public void onPartialResults(Bundle b) { String w = best(b); if (phone == p && !w.isEmpty()) app.partial(w); }
                @Override public void onResults(Bundle b) { if (phone != p) return; stopListening(); app.heard(best(b)); }
                @Override public void onError(int e) { if (phone != p) return; stopListening(); app.earTrouble(e == SpeechRecognizer.ERROR_NO_MATCH || e == SpeechRecognizer.ERROR_SPEECH_TIMEOUT, e); }
            });
            later.postDelayed(new Runnable() { @Override public void run() { if (phone == p) try { p.startListening(speech(MainActivity.this).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)); } catch (Exception e) { stopListening(); app.earTrouble(false, 107); } } }, wait);
        } catch (final Exception e) { stopListening(); app.earTrouble(false, 105); }
    }
    private int own = -1;
    @Override public int phoneColor() { if (own < 0) { own = 0; if (Build.VERSION.SDK_INT >= 31) try { int id = getResources().getIdentifier("system_accent1_500", "color", "android"); if (id != 0) own = getColor(id) & 0xFFFFFF; } catch (Exception e) { own = 0; } } return own; }

    // ---- Reading out loud, with Sidekick's own voices or the phone's text-to-speech. Sidekick itself sends nothing anywhere for this.
    private Voicebox voicebox; private Voicebox voicebox() { if (voicebox == null) voicebox = new Voicebox(getApplicationContext(), new Voicebox.Done() { @Override public void done(final int n, final int code) { ui0(new Runnable() { @Override public void run() { told(n, code); } }); } }); return voicebox; }
    @Override public boolean ownVoices() { return Voicebox.fits(); }
    @Override public void warm(String app) { if (app.startsWith("v:")) voicebox().warm(app.substring(2)); }
    /** Out of sight, the voice's memory is better used by other apps. */
    @Override public void onTrimMemory(int level) { super.onTrimMemory(level); if (level >= TRIM_MEMORY_UI_HIDDEN && voicebox != null && !voicebox.busy()) voicebox.drop(); }
    private String readerApp = "";
    @Override public List<String[]> readers() {
        List<String[]> l = new ArrayList<String[]>(); android.content.pm.PackageManager pm = getPackageManager();
        try { for (android.content.pm.ResolveInfo r : pm.queryIntentServices(new Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)) if (r.serviceInfo != null) l.add(new String[]{r.serviceInfo.packageName, String.valueOf(r.loadLabel(pm)).trim()}); } catch (Exception e) { /* what was found so far will do */ }
        return l;
    }
    private TextToSpeech reader; private boolean ready; private String waitingWords; private int turn; private final android.media.AudioManager.OnAudioFocusChangeListener focus = new android.media.AudioManager.OnAudioFocusChangeListener() { @Override public void onAudioFocusChange(int c) { } };
    private android.media.AudioManager sound() { return (android.media.AudioManager) getSystemService(AUDIO_SERVICE); }
    private final Runnable slow = new Runnable() { @Override public void run() { if (waitingWords != null) { waitingWords = null; dropReader(); told(turn, 201); } } };
    private void dropReader() { TextToSpeech t = reader; reader = null; ready = false; if (t != null) try { t.shutdown(); } catch (Exception e) { /* gone already */ } }
    @Override public void say(String words, String app, boolean picked) {
        turn++; if (voicebox != null) voicebox.stop(); if (sound().getStreamVolume(android.media.AudioManager.STREAM_MUSIC) == 0) Toast.makeText(this, "Turn up the volume to hear the answer.", Toast.LENGTH_LONG).show();
        if (app.startsWith("v:")) { takeSound(); voicebox().say(words, app.substring(2), turn, picked); return; }
        if (!app.equals(readerApp)) { dropReader(); readerApp = app; }
        if (reader != null && ready) { speakNow(words); return; }
        waitingWords = words; later.removeCallbacks(slow); later.postDelayed(slow, 8000); if (reader != null) return;
        try {
            final TextToSpeech[] made = new TextToSpeech[1]; made[0] = reader = new TextToSpeech(getApplicationContext(), new TextToSpeech.OnInitListener() { @Override public void onInit(final int status) { ui0(new Runnable() { @Override public void run() {
                if (reader == null || made[0] != null && reader != made[0]) return; String w = waitingWords; waitingWords = null; later.removeCallbacks(slow); if (status != TextToSpeech.SUCCESS) { dropReader(); if (w != null) told(turn, 202); return; }
                int l = reader.setLanguage(Locale.getDefault()); if (l < 0) l = reader.setLanguage(Locale.US); if (l < 0) { dropReader(); if (w != null) told(turn, 203); return; }
                ready = true; reader.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build());
                reader.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    private void end(String id, final int code) { try { final int n = Integer.parseInt(id); ui0(new Runnable() { @Override public void run() { told(n, code); } }); } catch (NumberFormatException e) { /* not one of ours */ } }
                    @Override public void onStart(String id) { } @Override public void onDone(String id) { end(id, 0); } @Override public void onError(String id) { end(id, 204); } @Override public void onError(String id, int code) { end(id, code == 0 ? 204 : Math.abs(code)); }
                });
                if (w != null) speakNow(w);
            } }); } }, readerApp.isEmpty() ? null : readerApp);
        } catch (Exception e) { waitingWords = null; later.removeCallbacks(slow); dropReader(); told(turn, 205); }
    }
    /** Always after what's happening now, even when already on the screen's thread. */
    private void ui0(Runnable r) { later.post(r); }
    private void takeSound() { getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); sound().requestAudioFocus(focus, android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.AUDIOFOCUS_GAIN_TRANSIENT); }
    private void speakNow(String w) { takeSound(); if (reader.speak(w, TextToSpeech.QUEUE_FLUSH, null, "" + turn) != TextToSpeech.SUCCESS) { dropReader(); final int n = turn; ui0(new Runnable() { @Override public void run() { told(n, 206); } }); } }
    private void told(int n, int code) { if (n != turn) return; hushed(); app.toldYou(code); }
    private void hushed() { getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); sound().abandonAudioFocus(focus); }
    @Override public void stopSaying() { turn++; waitingWords = null; later.removeCallbacks(slow); if (voicebox != null) voicebox.stop(); if (reader != null && ready) reader.stop(); hushed(); }
    @Override public void voiceSettings() { if (!start(new Intent("com.android.settings.TTS_SETTINGS"))) start(new Intent(android.provider.Settings.ACTION_SETTINGS)); }

    // ---- The page for a key, only on Wi-Fi and only while its screen is open
    private Door door;
    @Override public String openDoor(String code) {
        closeDoor(); InetAddress a = wifi(); if (a == null) return null;
        for (int port = 8080; port < 8084; port++) try {
            door = new Door(a, port, code, new Door.Owner() { @Override public void keys(final String g, final String t) { ui(new Runnable() { @Override public void run() { app.gotKeys(g, t); } }); } @Override public void opened() { ui(new Runnable() { @Override public void run() { app.doorOpened(); } }); } });
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); return "http://" + a.getHostAddress() + ":" + port;
        } catch (Exception e) { /* that one is taken */ }
        return null;
    }
    @Override public void closeDoor() { if (door != null) door.close(); door = null; getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
    private static InetAddress wifi() {
        try { for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && (n.getName().startsWith("wlan") || n.getName().startsWith("eth") || n.getName().startsWith("ap") || n.getName().startsWith("swlan"))) for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a; } catch (Exception e) { /* none */ }
        return null;
    }
    private AtomicFile file() { return new AtomicFile(new File(getFilesDir(), "sidekick.json")); }
    @Override public String load() { try { return new String(file().readFully(), "UTF-8"); } catch (IOException e) { return null; } }
    @Override public void save(String d) {
        AtomicFile f = file(); FileOutputStream o = null;
        try { o = f.startWrite(); o.write(d.getBytes("UTF-8")); f.finishWrite(o); }
        catch (IOException e) { if (o != null) f.failWrite(o); Toast.makeText(this, "Couldn't save. Is the phone's storage full?", Toast.LENGTH_LONG).show(); }
    }
    @Override public void exit() { finish(); }
    @Override public void redraw() { if (view == null) return; if (app.skin().key != look || hide() != hidden) theme(); tell(); view.invalidate(); }
    // ---- The bar at the bottom. Works the same way as in Launchpad: hidden while the app shows its own soft key labels, or given our words when the user prefers the phone's.
    private boolean hidden, focused; private String told;
    private boolean hide() { return (softKeys() || app.softOn()) && !app.phoneBar(); }
    @Override public boolean phoneBar() { WindowInsets i = getWindow().getDecorView().getRootWindowInsets(); return i == null ? softKeys() : i.getStableInsetBottom() > 0; }
    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); focused = on; told = null; if (on) { theme(); tell(); if (app.editing()) keyboard(); later.removeCallbacks(auto); later.postDelayed(auto, 150); } }      // the question box is ready as soon as the app opens
    private void tell() {
        if (!focused || !softKeys()) return; String[] w = app.phoneWords(); String all = w[0] + "\n" + w[1] + "\n" + w[2]; if (all.equals(told)) return; told = all; send(w);
    }
    private void send(String[] w) {
        try { sendBroadcast(new Intent("android.intent.action.CHANGE_NAV_BAR").putExtra("left", w[0]).putExtra("center", w[1]).putExtra("right", w[2]).putExtra("from_package", getPackageName())); } catch (SecurityException e) { /* not a phone that listens */ }
    }


    private int look = -1;
    /** The parts the app doesn't draw itself: the bar at the top, the edges and the text box. */
    private void theme() {
        boolean dark = app.s.dark; look = app.skin().key; int page = app.skin().get(Skin.SURFACE); android.view.Window w = getWindow();
        w.setStatusBarColor(page); w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(page));
        View v = w.getDecorView(); int f = v.getSystemUiVisibility(), light = 0x2000;     // dark clock and icons on a light bar
        int gone = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY, lightBar = 0x10; hidden = hide();
        f &= ~(light | lightBar | gone); if (!dark) f |= light | lightBar; if (hidden) f |= gone;
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS); w.setNavigationBarColor(page); v.setSystemUiVisibility(f);
        box.setTextColor(app.skin().get(Skin.ON)); box.setHighlightColor(app.skin().get(Skin.PC));
    }

    // ---- Drawing
    private final class Screen extends View implements Gfx {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG),
                text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();
        private Canvas c; private float k = 1, ox; private int tallest;

        Screen(Context x) {
            super(x);
            stroke.setStyle(Paint.Style.STROKE); stroke.setStrokeCap(Paint.Cap.ROUND); stroke.setStrokeJoin(Paint.Join.ROUND);
            text.setLinearText(true);
            setFocusable(true); setFocusableInTouchMode(true);
            // no grey tint over the screen while it holds the focus (Android 8 and up)
            try { View.class.getMethod("setDefaultFocusHighlightEnabled", boolean.class).invoke(this, false); } catch (Exception ignored) { }
        }
        @Override protected void onSizeChanged(int w, int h, int b, int a) {
            tallest = w == b ? Math.max(tallest, h) : h;     // a keyboard sliding up must not shrink everything
            k = Math.max(0.1f, Math.min(w / 240f, tallest / 290f)); ox = (w - 240 * k) / 2;
            post(new Runnable() { @Override public void run() { place(); } });
        }
        @Override protected void onDraw(Canvas canvas) {
            c = canvas; c.drawColor(app.skin().get(Skin.SURFACE));
            c.save(); c.translate(ox, 0); c.scale(k, k);
            app.draw(this);
            c.restore(); if (app.moving()) postInvalidateDelayed(33);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP) app.tap((e.getX() - ox) / k, e.getY() / k);
            return true;
        }
        /** Puts the real text box exactly inside the drawn one. */
        void place() {
            float[] f = App.FIELD;
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) box.getLayoutParams();
            p.leftMargin = Math.round(ox + (f[0] + 16) * k); p.topMargin = Math.round(f[1] * k);
            p.width = Math.round((f[2] - 32) * k); p.height = Math.round(f[3] * k);
            box.setLayoutParams(p); box.setTextSize(TypedValue.COMPLEX_UNIT_PX, 17 * k);
        }
        @Override public float width() { return 240; }
        @Override public float height() { return getHeight() / k; }
        @Override public void rect(float x, float y, float w, float h, int col) { fill.setColor(col); c.drawRect(x, y, x + w, y + h, fill); }
        @Override public void round(float x, float y, float w, float h, float q, int col) { fill.setColor(col); r.set(x, y, x + w, y + h); c.drawRoundRect(r, q, q, fill); }
        @Override public void outline(float x, float y, float w, float h, float q, float s, int col) {
            stroke.setColor(col); stroke.setStrokeWidth(s); r.set(x, y, x + w, y + h); c.drawRoundRect(r, q, q, stroke);
        }
        @Override public void line(float a, float b, float x, float y, float s, int col) {
            stroke.setColor(col); stroke.setStrokeWidth(s); stroke.setStrokeCap(Paint.Cap.BUTT); c.drawLine(a, b, x, y, stroke); stroke.setStrokeCap(Paint.Cap.ROUND);
        }
        private void trace(float[] p, int n) { path.reset(); path.moveTo(p[0], p[1]); for (int i = 1; i < n; i++) path.lineTo(p[i * 2], p[i * 2 + 1]); }
        @Override public void path(float[] p, int n, float s, int col) { trace(p, n); stroke.setColor(col); stroke.setStrokeWidth(s); c.drawPath(path, stroke); }
        @Override public void fill(float[] p, int n, int col) { trace(p, n); path.close(); fill.setColor(col); c.drawPath(path, fill); }
        @Override public void dot(float x, float y, float q, int col) { fill.setColor(col); c.drawCircle(x, y, q, fill); }
        private void font(float size, boolean bold) { text.setTextSize(size); text.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT); }
        @Override public float measure(String s, float size, boolean bold) { font(size, bold); return text.measureText(s); }
        @Override public void text(String s, float x, float y, float size, boolean bold, int col, int align) {
            font(size, bold); text.setColor(col);
            float w = align == LEFT ? 0 : text.measureText(s);
            c.drawText(s, align == CENTER ? x - w / 2 : x - w, y, text);
        }
        @Override public void clip(float x, float y, float w, float h) { c.save(); c.clipRect(x, y, x + w, y + h); }
        @Override public void unclip() { c.restore(); }
    }
}
