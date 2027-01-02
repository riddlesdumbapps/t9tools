package com.t9tools.podbooth;

import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import java.util.*;

/** Plays one episode, and then the next one that was lined up. Lives as long as the app's process. All on the main thread. */
final class Player implements Engine.Listener {
    /** A part (chapter) of an episode. */ static final class Part { final long at; final String name; Part(long a, String n) { at = a; name = n == null ? "" : n; } }
    interface Maker { Engine make(Context c, Engine.Listener l); } static Maker maker = Exo::new;
    private static Player one; static Player get(Context c) { if (one == null) one = new Player(c.getApplicationContext()); return one; }
    static void forget() { if (one != null) one.release(); one = null; }

    final Context c; final Prefs prefs; final Db db; final Handler h = new Handler(Looper.getMainLooper()); final List<Runnable> watchers = new ArrayList<>(); PlayService service;
    Ep ep; Show show; List<Part> parts = new ArrayList<>(); /** Something to tell the user once. */ String message;
    private Engine e; private boolean wanted, ready, waiting, focus, resumeLater, opened; private long startAt, saved; private int tries; private final AudioManager audio;
    private Player(Context c) { this.c = c; prefs = new Prefs(c); db = Db.get(c); audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); long id = prefs.p.getLong("ep", 0); ep = id > 0 ? db.ep(id) : null; if (ep != null) { show = db.show(ep.show); startAt = ep.pos; if (ep.done) ep = null; } }

    boolean playing() { return wanted; } boolean loading() { return wanted && waiting; } boolean has() { return ep != null; } boolean is(Ep x) { return ep != null && x != null && ep.id == x.id; }
    long position() { return e != null && opened && ready ? e.position() : startAt; }
    long length() { long l = e != null && ready ? e.length() : 0; return l > 0 ? l : ep == null ? 0 : ep.secs * 1000L; }
    void levels(float[] to) { if (e == null || !wanted || waiting) { to[0] = to[1] = 0; } else e.levels(to); }

    void play(Ep x) { play(x, x.done ? 0 : x.pos); }
    void play(Ep x, long from) {
        if (is(x)) { if (Math.abs(from - position()) > 3000 && from != x.pos) seek(from); if (!wanted) resume(); return; }
        keep(); ep = db.ep(x.id); if (ep == null) return; show = db.show(ep.show); if (ep.queue > 0) db.unqueue(ep); if (ep.done) db.done(ep, false); parts = new ArrayList<>(); startAt = from > 0 && ep.secs > 0 && from > ep.secs * 1000L - 15000 ? 0 : from; prefs.p.edit().putLong("ep", ep.id).apply(); tries = 0; open(true);
    }
    private void open(boolean go) {
        ready = false; opened = false; wanted = go && focus(); waiting = true; if (e == null) e = maker.make(c, this); e.speed(speed()); e.voice(prefs.voice()); e.gaps(prefs.gaps()); e.loud(1); opened = true; e.open(ep.here() ? ep.file : ep.url, startAt, wanted); chapters(); changed();
    }
    void toggle() { if (wanted) pause(); else resume(); }
    void resume() { if (ep == null || !focus()) return; wanted = true; tries = 0; message = null; if (e == null || !opened) open(true); else { e.play(); changed(); } }
    void pause() { boolean w = resumeLater; resumeLater = false; hold(); if (w && service != null) service.show(); }
    private void hold() { if (!wanted && e == null) return; wanted = false; if (e != null) { e.pause(); e.loud(1); } keep(); changed(); }
    void seek(long to) { if (ep == null) return; long l = length(); to = Math.max(0, l > 0 ? Math.min(to, l - 1000) : to); startAt = to; if (e != null && ready) e.seek(to); keep(to); changed(); }
    void skip(int secs) { seek(position() + secs * 1000L); }
    /** Lets go of everything while nothing plays. The place is kept. */
    void rest() { if (wanted || resumeLater) return; if (e != null) { startAt = position(); keep(); e.release(); e = null; ready = opened = false; } if (focus) { audio.abandonAudioFocusRequest(request()); focus = false; } }
    boolean waitingForCall() { return resumeLater; } boolean inCall() { return audio.getMode() != AudioManager.MODE_NORMAL; }

    // ---- parts
    int part() { int k = -1; long p = position() + 400; for (int i = 0; i < parts.size(); i++) if (parts.get(i).at <= p) k = i; return k; }
    void nextPart() { int k = part() + 1; if (k < parts.size()) seek(parts.get(k).at); }
    @Override public void chapters(List<Part> l) { if (parts.size() < 2) { parts = l; changed(); } }
    private void chapters() {
        final Ep x = ep; if (x.chapters.isEmpty()) return; new Thread(() -> { List<Part> l = new ArrayList<>(); try { org.json.JSONArray a = new org.json.JSONObject(Net.text(x.chapters)).getJSONArray("chapters"); for (int i = 0; i < a.length(); i++) { org.json.JSONObject o = a.getJSONObject(i); if (o.optBoolean("toc", true)) l.add(new Part(Math.round(o.optDouble("startTime", 0) * 1000), o.optString("title"))); } } catch (Exception ignored) { } if (l.size() > 1) h.post(() -> { if (is(x)) { parts = l; changed(); } }); }, "parts").start();
    }

    // ---- sound
    float speed() { return show != null && show.speed > 0 ? show.speed : prefs.speed(); } boolean own() { return show != null && show.speed > 0; }
    void speed(float s) { s = Math.round(Math.max(.7f, Math.min(2.5f, s)) * 10) / 10f; if (own()) { show.speed = s; db.speed(show); } else prefs.speed(s); if (e != null) e.speed(s); changed(); }
    /** Switches between a speed for this show alone and the one for all shows. */
    void own(boolean on) { if (show == null) return; float s = speed(); if (on) show.speed = s; else { show.speed = 0; prefs.speed(s); } db.speed(show); changed(); }
    void voice(int v) { prefs.set("voice", Math.max(0, Math.min(8, v))); if (e != null) e.voice(prefs.voice()); changed(); }
    void gaps(int v) { prefs.set("gaps", Math.max(0, Math.min(3, v))); if (e != null) e.gaps(prefs.gaps()); changed(); }
    static final int[] SLEEP = {0, 5, 10, 15, 20, 30, 45, 60, 90, -1}; int sleep; private long sleepAt;
    void sleep(int i) { sleep = Math.max(0, Math.min(SLEEP.length - 1, i)); sleepAt = SLEEP[sleep] > 0 ? SystemClock.elapsedRealtime() + SLEEP[sleep] * 60000L : 0; if (e != null) e.loud(1); changed(); }
    long sleepLeft() { return sleepAt == 0 ? 0 : Math.max(0, sleepAt - SystemClock.elapsedRealtime()); }
    private final Runnable tick = new Runnable() { @Override public void run() {
        if (!wanted) return; h.postDelayed(this, 1000); long p = position(); if (ready && Math.abs(p - saved) > 10000) keep();
        if (sleepAt > 0) { long l = sleepLeft(); if (l <= 0) { sleep = 0; sleepAt = 0; pause(); } else if (l < 20000 && e != null) e.loud(Math.max(.03f, l / 20000f)); }
    } };

    // ---- what the engine says
    @Override public void ready() { ready = true; waiting = false; tries = 0; message = null; if (ep != null && e.length() > 0 && Math.abs(e.length() / 1000 - ep.secs) > 2) db.secs(ep, (int) (e.length() / 1000)); changed(); }
    @Override public void waiting(boolean on) { waiting = on; changed(); }
    @Override public void ended() {
        if (ep == null) return; Ep was = ep; db.done(was, true); if (prefs.clean() && was.load == Ep.HERE) Loads.get(c).remove(was); ready = opened = false; startAt = 0; List<Ep> q = db.queue(); boolean stop = SLEEP[sleep] < 0; if (stop) sleep = 0;
        if (!stop && !q.isEmpty() && wanted) { ep = null; play(q.get(0), q.get(0).pos); return; }
        wanted = false; ep = null; show = null; parts = new ArrayList<>(); prefs.p.edit().remove("ep").apply(); changed();
    }
    @Override public void failed(boolean network) {
        long p = position(); ready = opened = false; startAt = Math.max(startAt, p); if (network && wanted && tries++ < 4) { waiting = true; changed(); final Ep x = ep; h.postDelayed(() -> { if (wanted && is(x) && !opened) open(true); }, 3000L * tries); return; }
        wanted = false; message = network ? "No internet. Download episodes to play them anywhere." : "This episode can't be played."; changed();
    }
    private void keep() { if (ep != null && (ready || startAt > 0)) keep(position()); } private void keep(long p) { saved = p; if (p > 0) db.pos(ep, p); }

    // ---- getting along with calls, headphones and other apps
    private AudioFocusRequest req; private AudioFocusRequest request() { if (req == null) req = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()).setWillPauseWhenDucked(true).setOnAudioFocusChangeListener(onFocus, h).build(); return req; }
    private final AudioManager.OnAudioFocusChangeListener onFocus = f -> {
        if (f == AudioManager.AUDIOFOCUS_GAIN) { if (resumeLater) { resumeLater = false; if (ep != null) { seek(position() - 2000); resume(); } } }
        else if (f == AudioManager.AUDIOFOCUS_LOSS) { focus = false; resumeLater = false; if (wanted) hold(); } else if (wanted) { resumeLater = true; hold(); }
    };
    private boolean focus() { return focus || (focus = audio.requestAudioFocus(request()) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED); }
    private final BroadcastReceiver unplugged = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { if (wanted) pause(); } }; private boolean listening;
    private MediaSession session;
    MediaSession session() {
        if (session == null) { session = new MediaSession(c, "Podbooth"); session.setCallback(new MediaSession.Callback() {
            @Override public void onPlay() { resume(); } @Override public void onPause() { pause(); } @Override public void onStop() { pause(); } @Override public void onSkipToNext() { skip(prefs.forward()); } @Override public void onSkipToPrevious() { skip(-15); } @Override public void onFastForward() { skip(prefs.forward()); } @Override public void onRewind() { skip(-15); } @Override public void onSeekTo(long p) { seek(p); }
        }, h); } return session;
    }
    private String told = "";
    void changed() {
        if (!listening && wanted) { c.registerReceiver(unplugged, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); listening = true; } h.removeCallbacks(tick); if (wanted) h.postDelayed(tick, 1000);
        if (ep != null) {
            MediaSession m = session(); m.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, ep.title).putString(MediaMetadata.METADATA_KEY_ARTIST, ep.showTitle).putString(MediaMetadata.METADATA_KEY_ALBUM, ep.showTitle).putLong(MediaMetadata.METADATA_KEY_DURATION, length()).build());
            m.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_STOP | PlaybackState.ACTION_FAST_FORWARD | PlaybackState.ACTION_REWIND).setState(wanted ? waiting ? PlaybackState.STATE_BUFFERING : PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, position(), wanted && !waiting ? speed() : 0).build()); m.setActive(true);
        } else if (session != null) session.setActive(false);
        String t = (ep == null ? 0 : ep.id) + "," + wanted; if (!t.equals(told)) { told = t; if (wanted && service == null) try { c.startForegroundService(new Intent(c, PlayService.class)); } catch (RuntimeException x) { /* not allowed right now; it still plays while the app is open */ } else if (service != null) service.show(); }
        for (Runnable r : new ArrayList<>(watchers)) r.run();
    }
    private void release() { h.removeCallbacksAndMessages(null); if (e != null) e.release(); e = null; if (session != null) session.release(); if (listening) c.unregisterReceiver(unplugged); wanted = false; }
}
