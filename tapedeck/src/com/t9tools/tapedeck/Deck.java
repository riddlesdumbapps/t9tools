package com.t9tools.tapedeck;

import android.content.*;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import java.util.*;

/** Plays a tape. Lives as long as the app's process, so closing the screen or the phone changes nothing. All on the main thread. */
final class Deck implements MediaPlayer.OnCompletionListener, MediaPlayer.OnErrorListener {
    interface Listener { void deckChanged(); }
    private static Deck one;
    static Deck get(Context c) { if (one == null) one = new Deck(c.getApplicationContext()); return one; }
    static void forget() { if (one != null) one.release(); one = null; }

    final Context c; final Prefs prefs; Listener listener; PlayService service;
    Album album; List<Album.Song> order = new ArrayList<Album.Song>(); int sideA, at;
    private MediaPlayer now, next; private boolean linked, ready, wanted, focus, resumeLater; private long startAt; private int failures;
    private final AudioManager audio; private MediaSession session; private final Handler h = new Handler(Looper.getMainLooper());
    /** The shelf in its order, for going on to the next tape. */
    List<Album> shelf = new ArrayList<Album>(); final Mixes mixes;

    private Deck(Context c) { this.c = c; prefs = new Prefs(c); mixes = new Mixes(c); audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); }

    // ---------------------------------------------------------------- the tape
    boolean loaded() { return album != null && !order.isEmpty(); }
    boolean playing() { return wanted; }
    Album.Song song() { return loaded() ? order.get(at) : null; }
    Album.Song after() { return !loaded() ? null : at + 1 < order.size() ? order.get(at + 1) : prefs.end() == Prefs.AGAIN ? order.get(0) : null; }
    int side(int i) { return i < sideA ? 0 : 1; }
    int side() { return side(at); }
    long length() { Album.Song s = song(); if (s == null) return 0; if (s.length <= 0 && ready) try { s.length = now.getDuration(); } catch (IllegalStateException ignored) { } return Math.max(0, s.length); }
    long position() { if (!ready || now == null) return startAt; try { return now.getCurrentPosition(); } catch (IllegalStateException e) { return 0; } }
    /** How far the tape has run through the side that is playing, 0 to 1. */
    float through() { return part(side(), position()); }
    private float part(int side, long pos) {
        long all = 0, done = 0; int from = side == 0 ? 0 : sideA, to = side == 0 ? sideA : order.size();
        for (int i = from; i < to; i++) { long l = Math.max(1000, order.get(i).length); all += l; if (i < at) done += l; else if (i == at) done += Math.min(l, pos); }
        return all == 0 ? 0 : (float) done / all;
    }
    static List<Album.Song> arrange(Album a, boolean mixed) { List<Album.Song> l = new ArrayList<Album.Song>(a.songs); if (mixed) Collections.shuffle(l); return l; }

    void load(Album a, int i, long pos, boolean play) { load(a, arrange(a, prefs.mixed()), i, pos, play); }
    void load(Album a, List<Album.Song> l, int i, long pos, boolean play) {
        album = a; order = l; sideA = Album.sideA(l); at = Math.max(0, Math.min(i, l.size() - 1)); failures = 0; open(at, pos, play);
    }
    void play(int i) { if (i >= 0 && i < order.size()) { failures = 0; open(i, 0, true); } }
    /** Keeps playing the same song when the play order changes. */
    void reorder() { if (!loaded()) return; Album.Song s = song(); order = arrange(album, prefs.mixed()); int i = Mixes.spot(order, s); if (prefs.mixed() || i < 0) { if (i >= 0) order.remove(i); order.add(0, s); i = 0; } at = i; sideA = Album.sideA(order); prepareNext(); changed(); }
    /** The mixtape in the deck was changed. The song that is playing plays on, even when it was taken off; then it's gone from the tape as soon as another one starts. */
    void edited() {
        Album n = album == null ? null : mixes.find(album.folder); if (n == null || n == album || !loaded()) return; Album.Song s = song(); album = n; List<Album.Song> l = new ArrayList<Album.Song>();
        if (prefs.mixed()) { for (Album.Song x : order) { int i = Mixes.spot(n.songs, x); if (i >= 0) l.add(n.songs.get(i)); } for (Album.Song x : n.songs) if (Mixes.spot(l, x) < 0) l.add(x); } else l.addAll(n.songs);
        int i = Mixes.spot(l, s); if (i < 0) l.add(i = Math.min(at, l.size()), s); order = l; at = i; sideA = Album.sideA(l); prepareNext(); changed();
    }
    private void prune() {
        if (!Mixes.is(album)) return; Album.Song s = order.get(at); List<Album.Song> l = new ArrayList<Album.Song>(); for (Album.Song x : order) if (x == s || Mixes.spot(album.songs, x) >= 0) l.add(x); if (l.size() == order.size()) return; order = l; at = l.indexOf(s); sideA = Album.sideA(l);
    }
    /** The album whose cover suits the song that is playing. */
    Album pictured() {
        if (!Mixes.is(album) || song() == null) return album; for (Album a : shelf) if (Mixes.spot(a.songs, song()) >= 0) return a; Album a = new Album(); a.folder = String.valueOf(new java.io.File(song().path).getParent()); a.songs.add(song()); return a;
    }
    /** The shelf was read again: hold on to the new copy of the same album. */
    void renew(List<Album> l) {
        shelf = l; if (album == null) return;
        for (Album a : l) if (a.folder.equals(album.folder)) { album = a; return; }
    }

    /** What comes after the last song has changed. */
    void endChanged() { if (at + 1 >= order.size()) prepareNext(); changed(); }
    private void open(int i, long pos, boolean play) {
        at = i; prune(); i = at; startAt = pos; ready = false; drop(now); drop(next); now = next = null; linked = false; wanted = play;
        if (play && !focus()) wanted = false;
        final MediaPlayer m = make(order.get(i)); if (m == null) { failed(); return; }
        now = m;
        m.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { @Override public void onPrepared(MediaPlayer p) {
            if (p != now) return; ready = true; if (startAt > 0) p.seekTo((int) startAt); if (wanted) { p.start(); failures = 0; } prepareNext(); changed();
        } });
        try { m.prepareAsync(); } catch (IllegalStateException e) { failed(); return; }
        changed();
    }
    private MediaPlayer make(Album.Song s) {
        for (int go = 0; go < 2; go++) {
            MediaPlayer m = new MediaPlayer();
            try {
                m.setAudioAttributes(attrs()); m.setWakeMode(c, PowerManager.PARTIAL_WAKE_LOCK); m.setOnCompletionListener(this); m.setOnErrorListener(this);
                if (go == 0) m.setDataSource(s.path); else { if (s.id < 0) throw new java.io.IOException(); m.setDataSource(c, ContentUris.withAppendedId(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, s.id)); }
                return m;
            } catch (Exception e) { m.release(); }
        }
        return null;
    }
    private static AudioAttributes attrs() { return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(); }
    private static void drop(MediaPlayer m) { if (m != null) { m.setOnCompletionListener(null); m.setOnErrorListener(null); m.setOnPreparedListener(null); m.release(); } }
    /** Gets the next song ready early, so there is no gap, not even when the tape turns over. */
    private void prepareNext() {
        if (now == null || !ready) return; drop(next); next = null; linked = false; try { now.setNextMediaPlayer(null); } catch (RuntimeException ignored) { }
        int i = at + 1; if (i >= order.size()) { if (prefs.end() != Prefs.AGAIN) return; i = 0; }
        final MediaPlayer m = make(order.get(i)); if (m == null) return; next = m;
        m.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { @Override public void onPrepared(MediaPlayer p) { if (p == next && now != null) try { now.setNextMediaPlayer(p); linked = true; } catch (RuntimeException ignored) { } } });
        try { m.prepareAsync(); } catch (IllegalStateException e) { drop(m); next = null; }
    }
    @Override public void onCompletion(MediaPlayer m) {
        if (m != now) return; boolean again = at + 1 >= order.size();
        // Android has already started the next one by itself
        if (linked && next != null) { drop(now); now = next; next = null; linked = false; try { if (!now.isPlaying()) now.start(); } catch (IllegalStateException e) { open(again ? 0 : at + 1, 0, true); return; } ready = true; startAt = 0; at = again ? 0 : at + 1; prune(); failures = 0; prepareNext(); changed(); return; }
        advance();
    }
    private void advance() {
        if (at + 1 < order.size()) { open(at + 1, 0, true); return; }
        int e = prefs.end(); if (e == Prefs.AGAIN) { open(0, 0, true); return; }
        List<Album> row = new ArrayList<Album>(); int i = -1; for (Album a : Mixes.is(album) ? mixes.list : shelf) { if (a.folder.equals(album.folder)) i = row.size(); else if (a.songs.isEmpty()) continue; row.add(a); }
        if (e == Prefs.NEXT && !row.isEmpty() && !row.get((i + 1) % row.size()).songs.isEmpty()) { Album a = row.get((i + 1) % row.size()); int f = failures; load(a, 0, 0, true); failures = f; return; }
        open(0, 0, false); if (service != null) service.show();
    }
    @Override public boolean onError(MediaPlayer m, int what, int extra) { if (m == next) { drop(next); next = null; linked = false; } else if (m == now) failed(); return true; }
    /** A song that can't be played is skipped. After a whole tape of them, it stops. */
    private void failed() {
        final boolean go = wanted; drop(now); now = null; ready = false; if (++failures >= Math.min(8, order.size()) || !go) { wanted = false; if (go) message = "This tape can't be played. Is the SD card in?"; changed(); return; }
        h.post(new Runnable() { @Override public void run() { advance(); } });
    }
    /** Something to tell the user once, or null. */
    String message;

    // ---------------------------------------------------------------- the buttons
    /** Paused by a call or another app for a moment, and about to carry on by itself. */
    boolean waiting() { return resumeLater; }
    boolean inCall() { return audio.getMode() != AudioManager.MODE_NORMAL; }
    /** Lets go of the players and the sound while nothing plays. The place on the tape is kept, and playing opens the song again. */
    void rest() {
        if (wanted || resumeLater || !loaded()) return; remember(); startAt = position(); drop(now); drop(next); now = next = null; linked = ready = false;
        if (request != null && focus) { audio.abandonAudioFocusRequest(request); focus = false; }
    }
    /** Puts the last tape back at the place it was left, when the app was closed in between. */
    void restore() {
        String f = prefs.text("folder"), s = prefs.text("song"); if (loaded() || f == null) return; for (Album a : f.startsWith(Mixes.MARK) ? mixes.list : new Library(c).load()) if (a.folder.equals(f) && !a.songs.isEmpty()) { List<Album.Song> l = arrange(a, false); int k = 0; for (int i = 0; i < l.size(); i++) if (l.get(i).path.equals(s)) k = i; load(a, l, k, prefs.p.getLong("pos", 0), false); return; }
    }
    void toggle() { if (wanted) pause(); else resume(); }
    void resume() {
        if (!loaded() || !focus()) return; wanted = true; failures = 0;
        if (now == null) { open(at, startAt, true); return; }
        if (ready) try { now.start(); } catch (IllegalStateException e) { open(at, 0, true); return; } changed();
    }
    void pause() { boolean w = resumeLater; resumeLater = false; hold(); if (w && service != null) service.show(); }
    private void hold() { wanted = false; if (ready && now != null) try { startAt = now.getCurrentPosition(); now.pause(); } catch (IllegalStateException ignored) { } changed(); }
    void next() { if (!loaded()) return; boolean p = wanted; if (at + 1 < order.size()) open(at + 1, 0, p); else open(0, 0, p && prefs.end() == Prefs.AGAIN); }
    /** Back to the start of the song, or to the song before when it has only just begun. */
    void previous() { if (!loaded()) return; if (position() > 3500 || at == 0) seek(0); else open(at - 1, 0, wanted); }
    void seek(long to) {
        to = Math.max(0, length() > 0 ? Math.min(to, length() - 500) : to); startAt = to; if (ready && now != null) try { now.seekTo((int) to); } catch (IllegalStateException ignored) { } changed();
    }
    void wind(long by) { seek(position() + by); }

    // ---------------------------------------------------------------- getting along with calls, headphones and other apps
    private AudioFocusRequest request;
    private final AudioManager.OnAudioFocusChangeListener onFocus = new AudioManager.OnAudioFocusChangeListener() { @Override public void onAudioFocusChange(int f) {
        if (f == AudioManager.AUDIOFOCUS_GAIN) { if (resumeLater) { resumeLater = false; resume(); } }
        else if (f == AudioManager.AUDIOFOCUS_LOSS) { focus = false; if (wanted) hold(); else if (resumeLater) pause(); resumeLater = false; }
        else if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT && wanted) { resumeLater = true; hold(); }
    } };
    private boolean focus() {
        if (focus) return true;
        if (request == null) request = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attrs()).setOnAudioFocusChangeListener(onFocus, h).build();
        return focus = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }
    private final BroadcastReceiver unplugged = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { if (wanted) pause(); } }; private boolean listening;
    MediaSession session() {
        if (session == null) {
            session = new MediaSession(c, "Tapedeck");
            session.setCallback(new MediaSession.Callback() {
                @Override public void onPlay() { resume(); } @Override public void onPause() { pause(); } @Override public void onStop() { pause(); }
                @Override public void onSkipToNext() { next(); } @Override public void onSkipToPrevious() { previous(); } @Override public void onSeekTo(long p) { seek(p); }
            }, h);
        }
        return session;
    }
    private Album told; private int toldAt = -1; private boolean toldOn;
    void changed() {
        if (!listening && wanted) { c.registerReceiver(unplugged, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); listening = true; }
        Album.Song s = song();
        if (s != null) {
            MediaSession m = session(); m.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, s.title).putString(MediaMetadata.METADATA_KEY_ARTIST, s.artist.isEmpty() ? album.artist : s.artist).putString(MediaMetadata.METADATA_KEY_ALBUM, album.title).putLong(MediaMetadata.METADATA_KEY_DURATION, length()).build());
            m.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_SEEK_TO | PlaybackState.ACTION_STOP)
                .setState(wanted ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, position(), wanted ? 1 : 0).build());
            m.setActive(true); prefs.last(album.folder, s.path, position());
            if (told != album || toldAt != at || toldOn != wanted) { told = album; toldAt = at; toldOn = wanted; if (wanted && service == null) start(); else if (service != null) service.show(); }
        }
        if (listener != null) listener.deckChanged();
    }
    private void start() { try { c.startForegroundService(new Intent(c, PlayService.class)); } catch (RuntimeException e) { /* Android won't allow it right now; the music still plays while the app is open */ } }
    void remember() { if (loaded()) prefs.last(album.folder, song().path, position()); }
    private void release() { drop(now); drop(next); now = next = null; ready = false; wanted = false; if (request != null) audio.abandonAudioFocusRequest(request); focus = false; if (session != null) session.release(); session = null; if (listening) c.unregisterReceiver(unplugged); listening = false; }
}
