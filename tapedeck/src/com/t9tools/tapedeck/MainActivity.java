package com.t9tools.tapedeck;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.opengl.GLSurfaceView;
import android.os.*;
import android.provider.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import javax.microedition.khronos.egl.*;
import javax.microedition.khronos.opengles.GL10;

/** Keys in, screens out. The 3D picture is in Scene, everything written on top of it in Hud, the music in Deck. */
public class MainActivity extends Activity implements Deck.Listener, Scene.Ears {
    static final String VERSION = "0.5.0";
    static final int UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, OK = 14, BACK = 15, STAR = 16, POUND = 17, SOFT = 20;
    Prefs prefs; Deck deck; Art art; Library library; Scene scene; Hud hud; GLSurfaceView gl; Levels levels = new Levels();
    final SoftKeys soft = new SoftKeys(); final Handler h = new Handler(Looper.getMainLooper());
    List<Album> albums = new ArrayList<Album>(); boolean scanning, scanned; private boolean front;

    // ---------------------------------------------------------------- where we are
    /** Two shelves: the albums, and the mixtapes. Only one is on screen; the other keeps its place. */
    boolean onMixes; private long otherAt; Mixes mixes;
    List<Album> row() { return onMixes ? mixes.list : albums; }
    /** Where this tape is on the shelf that is on screen, or -1. */
    private int index(Album a) { List<Album> l = row(); for (int i = 0; i < l.size(); i++) if (a != null && l.get(i).folder.equals(a.folder)) return i; return -1; }
    /** Goes to the other shelf. The tapes slide in, unless it's only on the way to one of them. */
    void showShelf(boolean mix, boolean slide) {
        if (mix == onMixes) return; long was = at; onMixes = mix; at = otherAt; otherAt = was; if (!Scene.ring(row().size())) at = Math.max(0, Math.min(row().size() - 1, at)); scene.albums(row()); if (slide) scene.slide(at + (mix ? -2.5 : 2.5), at); else scene.go(at, true); changed();
    }
    /** The tape in the middle. It can run past either end, because the row goes round. */
    long at; boolean open; int shownSide;
    final ArrayList<Page> pages = new ArrayList<Page>(); Setup setup; Hunt hunt; String note; long noteUntil;
    /** The tape being taken out of its case; it starts to play when it lands. */
    Album coming; List<Album.Song> comingSongs; int comingAt; private boolean comingPlay;
    /** A tape that is out of its case to look at, while the deck may be playing another one. Its songs, and the one that OK would play. */
    Album view; List<Album.Song> viewSongs; int pick;

    /** A list on the screen. */
    abstract static class Page {
        String title, sub = ""; final List<Row> rows = new ArrayList<Row>(); int sel; float scroll; String[] soft = {"", "Choose", ""};
        /** Makes the rows again, after something changed. */
        abstract void fill(); void left() { } void right() { } void star() { } void pound() { } /** The list is closed or the app is left. */ void gone() { }
        Row add(String t) { Row r = new Row(); r.text = t; rows.add(r); return r; }
        void refill() { int s = sel; rows.clear(); fill(); sel = Math.max(0, Math.min(s, rows.size() - 1)); if (!rows.isEmpty() && rows.get(sel).ok == null) move(1, false); }
        /** To the next row that can be chosen, round the ends if `round`. */
        void move(int d, boolean round) { int n = rows.size(), i = sel; for (int k = 0; k < n; k++) { i += d; if (i < 0 || i >= n) { if (!round) return; i = (i + n) % n; } if (rows.get(i).ok != null) { sel = i; return; } } }
    }
    static final class Row { String text, small, value = ""; Runnable ok; boolean head, mark, heart; Album album; Album.Song song; Row small(String s) { small = s; return this; } Row value(String v) { value = v; return this; } Row does(Runnable r) { ok = r; return this; } }
    Page page() { return pages.isEmpty() ? null : pages.get(pages.size() - 1); }
    void show(Page p) { p.refill(); pages.add(p); changed(); }
    void closePage() { if (!pages.isEmpty()) pages.remove(pages.size() - 1).gone(); if (page() != null) page().refill(); changed(); }
    Album current() { List<Album> l = row(); return l.isEmpty() ? null : l.get(Scene.at(at, l.size())); }
    static final String[] LOOKS = {"Midnight", "Hi-Fi", "Daylight"};
    int look() { return prefs.num("look", 0); }
    boolean covered() { return page() != null || setup != null || hunt != null; }

    // ---------------------------------------------------------------- start and stop
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); prefs = new Prefs(this); deck = Deck.get(this); mixes = deck.mixes; art = new Art(this); library = new Library(this); scene = new Scene(this, art); scene.ears = this; scene.theme(look()); scene.quick(prefs.is("quick", false)); setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        for (int i = 0; i < 3; i++) soft.learned[i] = prefs.num("soft" + i, 0);
        FrameLayout root = new FrameLayout(this); gl = new Picture(this); hud = new Hud(this); root.addView(gl, new FrameLayout.LayoutParams(-1, -1)); root.addView(hud, new FrameLayout.LayoutParams(-1, -1)); setContentView(root); bars();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM); hud.requestFocus();
        List<Album> l = library.load(); Library.sort(l, prefs.is("byArtist", false)); place(l);
        restore(); if (!prefs.is("ready", false)) setup = new Setup(0, false); else if (!allowed()) setup = new Setup(Setup.ASK, false);
        changed();
    }
    /** Puts the last tape back in the deck, paused, at the place it was left. */
    private void restore() {
        String f = prefs.text("folder"), s = prefs.text("song"); if (deck.loaded()) f = deck.album.folder; if (f == null) return;
        showShelf(f.startsWith(Mixes.MARK), false); List<Album> row = row(); for (int i = 0; i < row.size(); i++) if (row.get(i).folder.equals(f)) {
            Album a = row.get(i); if (a.songs.isEmpty()) return; at = i; scene.go(at, true); if (deck.loaded()) return; List<Album.Song> o = Deck.arrange(a, false); int k = 0; for (int j = 0; j < o.size(); j++) if (o.get(j).path.equals(s)) k = j;
            deck.load(a, o, k, prefs.p.getLong("pos", 0), false); return;
        }
    }
    @Override protected void onResume() { super.onResume(); front = true; deck.listener = this; if (Build.VERSION.SDK_INT >= 0) gl.onResume(); if (setup != null) setup.returned(); filesReturned(); if (prefs.is("ready", false) && allowed()) scan(); changed(); tick.run(); }
    @Override protected void onPause() { super.onPause(); front = false; if (page() != null) page().gone(); deck.remember(); deck.rest(); gl.onPause(); h.removeCallbacks(tick); levels.stop(); if (told != null && !told.equals("\n\n")) send(new String[]{"", "", ""}); told = null; }
    @Override protected void onDestroy() { if (deck.listener == this) deck.listener = null; if (hunt != null) hunt.end(); super.onDestroy(); }

    boolean allowed() { return checkSelfPermission(Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED; }
    void askAllowed() { requestPermissions(Build.VERSION.SDK_INT >= 33 ? new String[]{Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_IMAGES} : new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, 1); }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { if (allowed()) { scan(); if (setup != null) setup.granted(); } else if (setup != null) setup.refused(); changed(); }

    // ---------------------------------------------------------------- the shelf
    void scan() {
        if (scanning) return; scanning = true; final List<Album> before = albums; final boolean byArtist = prefs.is("byArtist", false);
        new Thread("scan") { @Override public void run() {
            List<Album> l; try { l = library.scan(before); } catch (RuntimeException e) { l = null; } final List<Album> f = l; if (f != null) Library.sort(f, byArtist);
            h.post(new Runnable() { @Override public void run() { scanning = false; scanned = true; if (f != null && !Library.same(f, albums)) { boolean lost = f.isEmpty() && !albums.isEmpty(); if (!lost || deck.playing()) { if (!lost) library.save(f); } if (!lost) place(f); else note("Your music isn't there right now. Is the SD card in?"); restoreLater(); } changed(); } });
        } }.start();
    }
    private void restoreLater() { if (!deck.loaded() && !open) restore(); }
    /** Shows a new list of tapes, staying on the same one if it is still there. */
    void place(List<Album> l) {
        Album was = albums.isEmpty() ? null : albums.get(Scene.at(onMixes ? otherAt : at, albums.size())); Map<String, Album> old = new HashMap<String, Album>(); for (Album a : albums) old.put(a.folder, a);
        for (Album a : l) { Album o = old.get(a.folder); if (o != null && o != a) { a.coverState = String.valueOf(o.picture).equals(String.valueOf(a.picture)) ? o.coverState : 0; a.version = o.version + (o.title.equals(a.title) && o.songs.size() == a.songs.size() && String.valueOf(o.picture).equals(String.valueOf(a.picture)) ? 0 : 1); } }
        int n = 0; if (was != null) for (int i = 0; i < l.size(); i++) if (l.get(i).folder.equals(was.folder)) n = i;
        albums = l; deck.renew(l); if (onMixes) otherAt = n; else { at = n; scene.albums(l); scene.go(at, true); } if (!l.isEmpty() && mixes.follow(l)) mixesChanged(null, true); if (page() != null) page().refill();
    }
    private void move(int d) { int n = row().size(); if (n == 0) return; long to = at + d; if (!Scene.ring(n)) to = Math.max(0, Math.min(n - 1, to)); if (to == at) return; at = to; scene.go(at, false); changed(); }
    /** Goes to a tape the short way round. */
    void goTo(int i) { int n = row().size(); if (i < 0) return; long d = i - Scene.at(at, n); if (Scene.ring(n)) { if (d > n / 2) d -= n; if (d < -n / 2) d += n; } at += d; scene.go(at, false); changed(); }
    private static final String[] LETTERS = {"", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"};
    /** 2 goes to the first tape starting with A, B or C, and pressing it again goes to the next one. 1 is for names that start with a number. */
    private void jump(int d) {
        List<Album> row = row(); int n = row.size(); if (n == 0 || d == 0) return; boolean byArtist = !onMixes && prefs.is("byArtist", false); int from = Scene.at(at, n), first = -1, next = -1;
        for (int i = 0; i < n; i++) { Album a = row.get(i); String s = Album.sortable(byArtist && !a.artist.isEmpty() ? a.artist : a.title); char c = s.isEmpty() ? ' ' : s.charAt(0); boolean hit = d == 1 ? !Character.isLetter(c) : LETTERS[d].indexOf(c) >= 0; if (hit) { if (first < 0) first = i; if (i > from && next < 0) next = i; } }
        String w = d == 1 ? "0\u20139" : LETTERS[d].toUpperCase(Locale.ROOT); if (first < 0) { note("No tapes under " + w); return; } goTo(next >= 0 ? next : first);
    }
    boolean isPlaying(Album a) { return a != null && deck.album != null && deck.album.folder.equals(a.folder); }

    // ---------------------------------------------------------------- the deck
    /** Takes a tape out. With a `list` it starts playing; without one it's only to look at, and nothing about the music changes. */
    void openTape(Album a, List<Album.Song> list, int song) {
        if (a == null || open) return; if (a.songs.isEmpty()) { note(Mixes.fixed(a) ? "Nothing here yet. Press * while a song plays" : "This tape is empty. Press # while a song plays"); return; } while (!pages.isEmpty()) pages.remove(pages.size() - 1); open = true; view = null;
        if (list == null && isPlaying(a) && deck.loaded()) { coming = null; shownSide = deck.side(); }
        else { coming = a; comingPlay = list != null; comingSongs = list != null ? list : Deck.arrange(a, prefs.mixed()); comingAt = song; shownSide = song < Album.sideA(comingSongs) ? 0 : 1; }
        scene.order(a, coming != null ? comingSongs : deck.order); scene.open(true, shownSide); hud.opening(); changed();
    }
    @Override public void landed() { h.post(new Runnable() { @Override public void run() { if (open && coming != null) { Album a = coming; coming = null; if (comingPlay) start(a, comingSongs, comingAt); else { view = a; viewSongs = comingSongs; pick = comingAt; } } hud.landed(); changed(); } }); }
    @Override public void ask() { if (gl != null) gl.requestRender(); }
    /** Puts this tape in the deck and plays it. */
    private void start(Album a, List<Album.Song> l, int i) { if (Mixes.is(a) && mixes.find(a.folder) != null) a = mixes.find(a.folder); view = null; lastTape = a; lastSide = -1; deck.load(a, l, i, 0, true); }
    private void lookAt(int i) { if (i < 0 || i >= viewSongs.size()) return; pick = i; int s = i < Album.sideA(viewSongs) ? 0 : 1; if (s != shownSide) { shownSide = s; scene.side(s); } }
    void closeTape() { open = false; coming = null; view = null; scene.open(false, 0); hud.closing(); changed(); }
    /** Turns the tape over to look at the other side. The music plays on. */
    void flip() {
        if (view != null) { int n = Album.sideA(viewSongs); if (n >= viewSongs.size()) note("This tape only has one side"); else lookAt(shownSide == 0 ? n : 0); return; }
        if (coming != null || !deck.loaded() || deck.sideA >= deck.order.size()) { if (coming == null) note("This tape only has one side"); return; } shownSide ^= 1; scene.side(shownSide); changed(); }
    boolean peeking() { return open && coming == null && view == null && deck.loaded() && shownSide != deck.side(); }
    private int lastSide = -1; private Album lastTape;
    @Override public void deckChanged() {
        if (deck.loaded()) scene.order(deck.album, deck.order);
        if (open && coming == null && view == null && deck.loaded()) {
            if (lastTape != null && deck.album != lastTape && !deck.album.folder.equals(lastTape.folder)) { int i = index(deck.album); if (i >= 0) { shownSide = deck.side(); goTo(i); scene.swap(at, shownSide); hud.opening(); } }    // on to the next tape
            else if (deck.side() != lastSide && lastSide >= 0) { shownSide = deck.side(); scene.side(shownSide); }
        }
        lastSide = deck.loaded() ? deck.side() : -1; lastTape = deck.album; if (deck.message != null) { note(deck.message); deck.message = null; } changed();
    }
    void note(String s) { note = s; noteUntil = SystemClock.uptimeMillis() + 3200; h.postDelayed(new Runnable() { @Override public void run() { changed(); } }, 3300); changed(); }

    /** Runs while the deck is on screen: the reels, the light bars and the clock. */
    private int winding; private long wound; private final float[] bars = new float[22];
    private final Runnable tick = new Runnable() { @Override public void run() {
        h.removeCallbacks(this); if (!front) return; boolean see = open && !covered() && coming == null && view == null && deck.loaded();
        if (see) { boolean on = deck.playing() || winding != 0; float p = deck.through(); scene.reels(on, deck.side() == 0 ? p : 1 - p, winding == 0 ? 1 : winding * 9); if (deck.playing()) { levels.listen(deck.song().path); scene.levels(levels.at(deck.position(), bars)); } else scene.levels(null); hud.second(); h.postDelayed(this, on ? 50 : 500); }
        else { scene.reels(false, .02f, 0); scene.levels(null); }
    } };
    /** Something may look different now. */
    void changed() { scene.pause(covered()); scene.meters(view == null && (coming == null || comingPlay)); h.removeCallbacks(tick); if (front) h.post(tick); tell(); if (hidden != hide() || darkIcons != light()) bars(); if (hud != null) hud.invalidate(); }

    // ---------------------------------------------------------------- keys
    String[] softWords() {
        if (setup != null) return setup.words(); if (hunt != null) return hunt.words(); if (page() != null) return page().soft;
        if (open && (view != null || coming != null)) return new String[]{"", view != null || !comingPlay ? "Play" : "", view != null && Album.sideA(viewSongs) < viewSongs.size() ? "Flip" : ""};
        if (open) return new String[]{"Songs", peeking() ? "Play side" : deck.playing() ? "Pause" : "Play", deck.sideA >= deck.order.size() ? "" : "Flip"};
        if (onMixes) return new String[]{"Menu", current() == null || current().songs.isEmpty() ? "" : "Open", deck.loaded() ? "Now playing" : ""}; if (albums.isEmpty()) return new String[]{"Menu", scanning ? "" : "Look again", ""}; return new String[]{"Menu", "Open", deck.loaded() ? "Now playing" : ""};
    }
    /** Back to the tape in the deck, from wherever the shelf is. */
    private void nowPlaying() { if (!deck.loaded()) return; boolean m = Mixes.is(deck.album); if (index2(m) < 0) { note("That tape isn't on the shelf any more"); return; } showShelf(m, false); int i = index(deck.album); goTo(i); openTape(row().get(i), null, 0); }
    private int index2(boolean m) { List<Album> l = m ? mixes.list : albums; for (int i = 0; i < l.size(); i++) if (isPlaying(l.get(i))) return i; return -1; }
    void key(int k) {
        note = null; if (k == SOFT + 1) k = OK;
        if (setup != null) { setup.key(k); changed(); return; }
        if (hunt != null) { hunt.key(k); changed(); return; }
        Page p = page();
        if (p != null) {
            if (k == UP) p.move(-1, true); else if (k == DOWN) p.move(1, true); else if (k == OK) { if (p.sel < p.rows.size() && p.rows.get(p.sel).ok != null) p.rows.get(p.sel).ok.run(); }
            else if (k == LEFT || k == RIGHT) { for (int i = 0; i < 6; i++) p.move(k == LEFT ? -1 : 1, false); } else if (k == BACK) closePage(); else if (k == SOFT) p.left(); else if (k == SOFT + 2) p.right(); else if (k == STAR) p.star(); else if (k == POUND) p.pound(); changed(); return;
        }
        if (k == 0 && coming == null) { if (deck.loaded()) deck.toggle(); changed(); return; }      // pause and play, wherever the tapes are on screen
        if (open) {
            Album.Song s = coming != null ? null : view != null ? viewSongs.get(pick) : deck.song(); if (s != null && (k == STAR || k == POUND)) { Album of = view != null ? view : deck.album; if (k == STAR) favourite(s, of); else addTo(s, of); changed(); return; }
            if (k == BACK) closeTape(); else if (coming != null) { if (k == OK) comingPlay = true; }
            else if (view != null) { if (k == OK) start(view, viewSongs, pick); else if (k == UP || k == LEFT) lookAt(pick - 1); else if (k == DOWN || k == RIGHT) lookAt(pick + 1); else if (k == SOFT + 2) flip(); }
            else if (k == OK) { if (peeking()) deck.play(shownSide == 0 ? 0 : deck.sideA); else deck.toggle(); }
            else if (k == SOFT) songs(deck.album); else if (k == SOFT + 2) flip(); else if (k == LEFT) deck.previous(); else if (k == RIGHT) deck.next();
            else if (k == UP || k == DOWN) ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, k == UP ? android.media.AudioManager.ADJUST_RAISE : android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI);
            changed(); return;
        }
        boolean stack = look() == Scene.HIFI;     // the rack is a stack, so up and down go one by one
        if (k == LEFT) move(stack ? -5 : -1); else if (k == RIGHT) move(stack ? 5 : 1); else if (k == UP) move(stack ? -1 : -5); else if (k == DOWN) move(stack ? 1 : 5);
        else if (k == OK) { if (row().isEmpty()) { if (!allowed()) setup = new Setup(Setup.ASK, false); else scan(); } else openTape(current(), null, 0); }
        else if (k == SOFT) show(onMixes ? mixMenu(current().folder) : menu()); else if (k == POUND) { if (onMixes || !albums.isEmpty()) showShelf(!onMixes, true); } else if (k == SOFT + 2) nowPlaying(); else if (k == STAR) { if (!onMixes && current() != null) findFor(current()); }
        else if (k > 0 && k < 10) jump(k); else if (k == BACK) { if (onMixes) showShelf(false, true); else moveTaskToBack(true); }
        changed();
    }
    private long taughtAt, windAt; private boolean held;
    private final Runnable menuAlone = new Runnable() { @Override public void run() { int k = soft.waited(SystemClock.uptimeMillis()); if (k >= 0) key(SOFT + k); } };
    private final Runnable teachMenu = new Runnable() { @Override public void run() { if (setup != null) setup.teach(SoftKeys.MENU); changed(); } };
    private boolean softKey(int c, KeyEvent e) {
        boolean press = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0; long t = SystemClock.uptimeMillis();
        if (setup != null && setup.waiting()) {
            if (!SoftKeys.teachable(c)) return false;
            if (press && c == SoftKeys.MENU) { if (t - taughtAt > 400) h.postDelayed(teachMenu, 200); } else if (press) { h.removeCallbacks(teachMenu); taughtAt = t; setup.teach(c); changed(); } return true;
        }
        String n = KeyEvent.keyCodeToString(c); if (!soft.mine(c, n)) return false; if (press && t - taughtAt < 400) return true;
        if (press) { int k = soft.press(c, n, t); if (k >= 0) key(SOFT + k); else if (k == SoftKeys.WAIT) h.postDelayed(menuAlone, 200); } return true;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(), k = map(c); boolean down = e.getAction() == KeyEvent.ACTION_DOWN, first = e.getRepeatCount() == 0;
        if (softKey(c, e)) return true; if (k < 0) return super.dispatchKeyEvent(e);
        if ((k == LEFT || k == RIGHT) && open && !covered() && coming == null && view == null) {     // a short press changes the song, holding it winds the tape
            if (down && first) held = false;
            else if (down) { long t = SystemClock.uptimeMillis(); held = true; winding = k == RIGHT ? 1 : -1; if (t - windAt > 140) { windAt = t; deck.wind(winding * 3000); } changed(); }
            else { if (winding != 0) { winding = 0; changed(); } if (!held) key(k); held = true; } return true;
        }
        if (!down) { if (winding != 0) { winding = 0; changed(); } return true; }
        if (first || k >= UP && k <= RIGHT) key(k); return true;
    }
    private static int map(int c) {
        if (c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9) return c - KeyEvent.KEYCODE_0; if (c >= KeyEvent.KEYCODE_NUMPAD_0 && c <= KeyEvent.KEYCODE_NUMPAD_9) return c - KeyEvent.KEYCODE_NUMPAD_0;
        switch (c) {
            case KeyEvent.KEYCODE_DPAD_UP: return UP; case KeyEvent.KEYCODE_DPAD_DOWN: return DOWN; case KeyEvent.KEYCODE_DPAD_LEFT: return LEFT; case KeyEvent.KEYCODE_DPAD_RIGHT: return RIGHT;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: return OK; case KeyEvent.KEYCODE_BACK: return BACK;
            case KeyEvent.KEYCODE_STAR: case KeyEvent.KEYCODE_NUMPAD_MULTIPLY: return STAR; case KeyEvent.KEYCODE_POUND: return POUND; default: return -1;
        }
    }

    // ---------------------------------------------------------------- lists
    void songs(final Album a) {
        final List<Album.Song> l = isPlaying(a) && deck.loaded() ? deck.order : Deck.arrange(a, prefs.mixed());
        Page p = new Page() {
            @Override void fill() {
                title = a.title; sub = Mixes.is(a) ? count(l.size(), "song") : a.artist; soft = new String[]{Mixes.is(a) ? "Edit" : "Find cover", "Play", ""}; int n = Album.sideA(l);
                for (int i = 0; i < l.size(); i++) {
                    if (n < l.size() && (i == 0 || i == n)) { Row r = add(i == 0 ? "Side A" : "Side B"); r.head = true; } final int k = i; Album.Song s = l.get(i); Row r = add(s.title).value(s.length > 0 ? Album.clock(s.length) : ""); if (!s.artist.isEmpty() && !s.artist.equals(a.artist)) r.small(s.artist); r.mark = isPlaying(a) && Mixes.spot(l, deck.song()) == i; r.song = s; r.heart = mixes.favourite(s);
                    r.does(new Runnable() { @Override public void run() { if (open && coming == null) { pages.clear(); if (isPlaying(a) && deck.order == l) deck.play(k); else start(a, l, k); shownSide = deck.side(); scene.side(shownSide); } else { goTo(index(a)); openTape(a, l, k); } changed(); } });
                }
            }
            @Override void left() { if (!Mixes.is(a)) findFor(a); else if (mixes.find(a.folder) != null && !mixes.find(a.folder).songs.isEmpty()) { closePage(); show(editSongs(a.folder)); } }
            @Override void star() { favourite(rows.get(sel).song, a); } @Override void pound() { addTo(rows.get(sel).song, a); }
        };
        p.refill(); if (p.rows.isEmpty()) return; for (int i = 0; i < p.rows.size(); i++) if (p.rows.get(i).mark) p.sel = i; pages.add(p); changed();
    }
    private Runnable flips(final String k, final boolean d) { return new Runnable() { @Override public void run() { prefs.set(k, !prefs.is(k, d)); page().refill(); } }; }
    private void allSongs(StringBuilder s) { int n = 0; for (Album a : albums) n += a.songs.size(); s.append(count(albums.size(), "tape")).append(", ").append(count(n, "song")); }
    static String count(int n, String w) { return n + " " + w + (n == 1 ? "" : "s"); }
    Page menu() {
        return new Page() { @Override void fill() {
            title = "Tapedeck"; soft = new String[]{"", "Choose", ""};
            add("Theme").value(LOOKS[look()]).does(new Runnable() { @Override public void run() { show(themes()); } });
            add("Cover art").small("Find missing covers, or pick one yourself").does(new Runnable() { @Override public void run() { show(coverPage()); } });
            add("Song order").value(prefs.mixed() ? "Mixed up" : "In order").does(new Runnable() { @Override public void run() { prefs.set("mixed", !prefs.mixed()); deck.reorder(); refill(); } });
            add("When a tape ends").value(new String[]{"Stop", "Play it again", "Next tape"}[prefs.end()]).does(new Runnable() { @Override public void run() { prefs.set("end", (prefs.end() + 1) % 3); deck.endChanged(); refill(); } });
            add("Sort tapes by").value(prefs.is("byArtist", false) ? "Artist" : "Album").does(new Runnable() { @Override public void run() { prefs.set("byArtist", !prefs.is("byArtist", false)); List<Album> l = new ArrayList<Album>(albums); Library.sort(l, prefs.is("byArtist", false)); place(l); } });
            add("Opening a tape").value(prefs.is("quick", false) ? "Quick" : "Full show").does(new Runnable() { @Override public void run() { prefs.set("quick", !prefs.is("quick", false)); scene.quick(prefs.is("quick", false)); refill(); } });
            StringBuilder s = new StringBuilder(); allSongs(s); add("Look for new music").small(scanning ? "Looking\u2026" : s.toString()).does(new Runnable() { @Override public void run() { if (!allowed()) { setup = new Setup(Setup.ASK, false); return; } scan(); refill(); } });
            add("Set up the soft keys").does(new Runnable() { @Override public void run() { setup = new Setup(Setup.KEYS, true); } });
            add("Soft key labels").value(prefs.is("phoneLabels", false) ? "Phone's" : "Tapedeck's").does(flips("phoneLabels", false));
            add("How it works").does(new Runnable() { @Override public void run() { setup = new Setup(Setup.TIPS, true); } });
            add("About").small("Version " + VERSION + ". Part of T9Tools by riddlesdumbapps").does(new Runnable() { @Override public void run() { show(about()); } });
        } };
    }
    Page themes() {
        Page p = new Page() { @Override void fill() {
            title = "Theme"; soft = new String[]{"", "Use this", ""}; String[] w = {"Neon lights and a shiny floor, late at night", "A wooden rack of tapes and a metal deck with needles. Up and down go from tape to tape", "Bright and simple, with a colour that suits each album"};
            for (int i = 0; i < 3; i++) { final int k = i; Row r = add(LOOKS[i]).small(w[i]).value(look() == i ? "Now" : "").does(new Runnable() { @Override public void run() { prefs.set("look", k); scene.theme(k); pages.clear(); bars(); changed(); } }); }
        } };
        p.refill(); p.sel = look(); return p;
    }
    private Page about() {
        return new Page() { @Override void fill() {
            title = "About"; soft = new String[]{"", "", ""}; String[][] t = {{"Tapedeck " + VERSION, "Part of T9Tools by riddlesdumbapps"}, {"Your music stays yours", "No account, no ads and nothing collected. The internet is only used to look for covers when you ask, and only the album's and artist's names are sent."}, {"Covers", "Album names come from MusicBrainz and pictures from the Cover Art Archive. Covers belong to their artists and labels."}, {"Lettering", "Rubik, Righteous, DM Serif Display, Bebas Neue, Monoton, Caveat and Barlow (SIL Open Font License), and Permanent Marker (Apache License)."}};
            for (String[] x : t) add(x[0]).small(x[1]).does(new Runnable() { @Override public void run() { } });
        } };
    }

    // ---------------------------------------------------------------- mixtapes
    /** After a change to the mixtape in `folder` (null for any of them): the shelf, the deck and the lists catch up. */
    private void mixesChanged(String folder, boolean saved) {
        for (Album a : mixes.list) if (folder == null || a.folder.equals(folder)) { scene.reprint(a); if (view != null && view.folder.equals(a.folder)) scene.order(a, viewSongs); }
        if (!saved) note("Couldn't save it. Is the phone's storage full?"); deck.edited(); if (onMixes) scene.albums(mixes.list); if (page() != null) page().refill(); changed();
    }
    /** Keeps the shelf on the same tape when others come or go. */
    private void stayOn(String folder) { List<Album> l = mixes.list; int n = Scene.at(onMixes ? at : otherAt, Math.max(1, l.size())); for (int i = 0; i < l.size(); i++) if (l.get(i).folder.equals(folder)) n = i; if (onMixes) { at = n; scene.albums(l); scene.go(at, true); } else otherAt = n; }
    private String shownMix() { List<Album> l = mixes.list; return l.get(Scene.at(onMixes ? at : otherAt, l.size())).folder; }
    /** One press puts a song on the Favourites tape, another takes it off. */
    void favourite(Album.Song s, Album from) {
        if (s == null) return; Album f = mixes.find(Mixes.FAVOURITES); boolean off = mixes.favourite(s); note(off ? "Taken off Favourites" : "Added to Favourites"); mixesChanged(f.folder, off ? mixes.remove(f, s) : mixes.add(f, s, from));
    }
    /** The list of mixtapes to put a song on, with the last one used already chosen. Without any mixtapes yet, straight on to making the first. */
    void addTo(final Album.Song s, final Album from) {
        if (s == null) return; if (mixes.list.size() < 2) { newMix(s, from); return; }
        Page p = new Page() { @Override void fill() {
            title = "Add to a mixtape"; sub = s.title; soft = new String[]{"", "Add", ""}; add("New mixtape").does(new Runnable() { @Override public void run() { newMix(s, from); } });
            for (final Album a : mixes.list) { if (Mixes.fixed(a)) continue; Row r = add(a.title).value(Mixes.spot(a.songs, s) >= 0 ? "On it" : count(a.songs.size(), "song")); r.album = a; r.does(new Runnable() { @Override public void run() { if (Mixes.spot(a.songs, s) >= 0) { note("It's already on " + a.title); return; } closePage(); put(a, s, from); } }); }
        } };
        p.refill(); String last = prefs.text("lastMix"); p.sel = 1; for (int i = 1; i < p.rows.size(); i++) if (p.rows.get(i).album.folder.equals(last)) p.sel = i; pages.add(p); changed();
    }
    private void put(Album a, Album.Song s, Album from) { prefs.set("lastMix", a.folder); note("Added to " + a.title); mixesChanged(a.folder, mixes.add(a, s, from)); }
    /** Makes a mixtape, with a first song when there is one. */
    private void newMix(final Album.Song s, final Album from) {
        askName("Name your mixtape", "", mixes.freeName(), new Words() { @Override public void go(String t, String w) {
            String stay = shownMix(); Album a = mixes.create(t); stayOn(s == null ? a.folder : stay); if (s != null) { if (page() != null && page().title.equals("Add to a mixtape")) closePage(); put(a, s, from); } else { pages.clear(); mixesChanged(a.folder, mixes.rename(a, t)); }
        } });
    }
    AlertDialog asking;
    /** One line to type on. Left empty, it uses the name shown in grey. */
    private void askName(String title, String now, final String or, final Words w) {
        final EditText e = new EditText(this); e.setSingleLine(true); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS); e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE); e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)}); e.setHint(or); e.setText(now); e.setSelection(e.length());
        FrameLayout v = new FrameLayout(this); int q = Math.round(16 * getResources().getDisplayMetrics().density); v.setPadding(q, q / 2, q, 0); v.addView(e);
        final Runnable go = new Runnable() { private boolean done; @Override public void run() { if (done) return; done = true; String t = e.getText().toString().trim(); w.go(t.isEmpty() ? or : t, ""); changed(); } };
        asking = new AlertDialog.Builder(this).setTitle(title).setView(v).setPositiveButton("Save", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int i) { go.run(); } }).setNegativeButton("Cancel", null).show();
        final AlertDialog d = asking; e.setOnEditorActionListener(new TextView.OnEditorActionListener() { @Override public boolean onEditorAction(TextView x, int a, KeyEvent k) { if (k != null && k.getAction() != KeyEvent.ACTION_DOWN) return true; d.dismiss(); go.run(); return true; } }); e.requestFocus();
    }
    /** What can be done with the mixtape in the middle of the shelf. */
    private Page mixMenu(final String folder) {
        return new Page() { @Override void fill() {
            final Album a = mixes.find(folder); if (a == null) return; title = a.title; sub = count(a.songs.size(), "song"); soft = new String[]{"", "Choose", ""};
            if (!a.songs.isEmpty()) add("Change the songs").small("Take songs off, or put them in another order").does(new Runnable() { @Override public void run() { show(editSongs(folder)); } });
            if (!Mixes.fixed(a)) add("Rename").does(new Runnable() { @Override public void run() { askName("Rename mixtape", a.title, a.title, new Words() { @Override public void go(String t, String w) { mixesChanged(folder, mixes.rename(mixes.find(folder), t)); } }); } });
            add("New mixtape").small("An empty tape. Press # while a song plays to add to it").does(new Runnable() { @Override public void run() { newMix(null, null); } });
            if (!Mixes.fixed(a)) add("Delete this mixtape").does(new Runnable() { @Override public void run() { show(delete(folder)); } });
            add("Tapedeck menu").small("Theme, cover art, song order and more").does(new Runnable() { @Override public void run() { show(menu()); } });
        } };
    }
    private Page delete(final String folder) {
        return new Page() { @Override void fill() {
            final Album a = mixes.find(folder); if (a == null) return; title = "Delete " + a.title + "?"; sub = "The songs stay on your SD card."; soft = new String[]{"", "Choose", ""};
            add("Keep it").does(new Runnable() { @Override public void run() { closePage(); } });
            add("Delete it").does(new Runnable() { @Override public void run() { pages.clear(); boolean ok = mixes.delete(a); stayOn(null); mixesChanged(folder, ok); note(ok ? a.title + " is deleted" : "Couldn't save it. Is the phone's storage full?"); } });
        } };
    }
    /** OK picks a song up, up and down carry it, OK puts it down. */
    Page editSongs(final String folder) {
        return new Page() {
            private List<Album.Song> l; private boolean held, dirty;
            @Override void fill() {
                Album a = mixes.find(folder); if (a == null) return; if (!held && !dirty) l = new ArrayList<Album.Song>(a.songs); title = a.title; sub = held ? "Up and down move it. OK puts it down." : "OK picks a song up to move it."; soft = new String[]{held ? "" : "Take off", held ? "Put down" : "Move", ""};
                for (int i = 0; i < l.size(); i++) { final Album.Song s = l.get(i); Row r = add(i + 1 + ".  " + s.title).value(held && i == sel ? "Moving" : ""); r.song = s; r.does(new Runnable() { @Override public void run() { held = !held; if (!held) keep(); refill(); } }); }
            }
            @Override void move(int d, boolean round) { if (!held) { super.move(d, round); return; } int to = sel + d; if (to < 0 || to >= l.size()) return; Collections.swap(l, sel, to); dirty = true; sel = to; refill(); }
            private void keep() { if (!dirty) return; dirty = false; Album a = mixes.find(folder); if (a != null) mixesChanged(folder, mixes.songs(a, l)); }
            @Override void gone() { held = false; keep(); }
            @Override void left() { if (held || sel >= l.size()) return; Album.Song s = l.get(sel); Album a = mixes.find(folder); note("Took off " + s.title); mixesChanged(folder, mixes.remove(a, s)); if (rows.isEmpty()) closePage(); }
        };
    }

    // ---------------------------------------------------------------- covers
    /** Finds out which tapes have no cover, for the ones not looked at yet. */
    private boolean checking;
    void checkCovers() {
        if (checking) return; final List<Album> l = new ArrayList<Album>(); for (Album a : albums) if (a.coverState == 0) l.add(a); if (l.isEmpty()) return; checking = true;
        new Thread("covers") { @Override public void run() { for (Album a : l) { android.graphics.Bitmap b = art.cover(a, 32); if (b != null) b.recycle(); } h.post(new Runnable() { @Override public void run() { checking = false; if (page() != null) page().refill(); changed(); } }); } }.start();
    }
    List<Album> missing() { List<Album> l = new ArrayList<Album>(); for (Album a : albums) if (a.coverState == 2 && !a.title.equals("Loose songs")) l.add(a); return l; }
    Page coverPage() {
        checkCovers();
        return new Page() { @Override void fill() {
            title = "Cover art"; soft = new String[]{"", "Choose", ""}; final List<Album> m = missing(); sub = checking ? "Checking your covers\u2026" : m.isEmpty() ? albums.isEmpty() ? "" : "Every tape has its cover." : m.size() + " of your " + count(albums.size(), "tape") + (m.size() == 1 ? " has" : " have") + " no cover.";
            add("Find missing covers").small("Looks online for " + (m.size() == 1 ? "1 tape" : count(m.size(), "tape"))).does(new Runnable() { @Override public void run() { if (checking) note("Still checking your covers"); else if (m.isEmpty()) note("No covers are missing"); else find(m); } });
            add("Pick for one tape").does(new Runnable() { @Override public void run() { show(pick()); } });
            add("Ask me before saving").value(prefs.is("ask", true) ? "On" : "Off").does(flips("ask", true));
            add("Only on Wi-Fi").value(prefs.is("wifi", true) ? "On" : "Off").does(flips("wifi", true));
            add("Save in the album folder too").small("As cover.jpg, next to the songs, for other players to use").value(beside() ? "On" : "Off").does(new Runnable() { @Override public void run() { if (beside()) { prefs.set("beside", false); prefs.set("tree", (String) null); refill(); } else if (Build.VERSION.SDK_INT < 30) pickTree(); else if (Covers.allFiles()) saveBeside(); else show(allFiles()); } });
        } };
    }
    private Page pick() { return new Page() { @Override void fill() { title = "Pick a tape"; soft = new String[]{"", "Find cover", ""}; for (final Album a : albums) { Row r = add(a.title).small(a.artist.isEmpty() ? " " : a.artist).value(a.coverState == 2 ? "No cover" : "").does(new Runnable() { @Override public void run() { findFor(a); } }); r.album = a; } } }; }
    void findFor(Album a) { find(new ArrayList<Album>(Collections.singletonList(a))); }
    private void find(List<Album> l) {
        if (!Covers.online(this, false)) { note("There's no internet right now"); return; }
        if (!Covers.online(this, prefs.is("wifi", true))) { note("Not on Wi-Fi. You can change that under Menu, Cover art"); return; } hunt = new Hunt(this, l); changed();
    }
    /** Whether covers also go into the album folders. Android 11 and later need one switch in the settings for that, older ones a chosen folder. */
    boolean beside() { return Build.VERSION.SDK_INT < 30 ? prefs.text("tree") != null : prefs.is("beside", false) && Covers.allFiles(); }
    private boolean askedFiles;
    private Page allFiles() {
        return new Page() { @Override void fill() {
            title = "One switch to turn on"; soft = new String[]{"", "Open", ""};
            add("Open the phone's settings").small("Android only lets an app add files to your music folders if you allow it there. Press OK on the switch so it's on, then press Back to return. Tapedeck only ever adds a cover.jpg, and never changes or deletes your files.").does(new Runnable() { @Override public void run() { askedFiles = true; try { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, android.net.Uri.parse("package:" + getPackageName()))); } catch (ActivityNotFoundException e) { try { startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)); } catch (ActivityNotFoundException x) { askedFiles = false; note("This phone doesn't offer that switch"); } } } });
        } };
    }
    /** Back from the settings: turns it on if the switch was. */
    private void filesReturned() { if (!askedFiles) return; askedFiles = false; if (!Covers.allFiles()) { note("The switch is still off"); return; } if (page() != null && page().title.equals("One switch to turn on")) closePage(); saveBeside(); }
    /** Turns it on, and puts the covers found earlier into their folders as well. */
    private void saveBeside() {
        prefs.set("beside", true); if (page() != null) page().refill(); final List<Album> l = new ArrayList<Album>(albums);
        new Thread("covers beside") { @Override public void run() { int n = 0; for (Album a : l) if (art.saved(a).exists() && Covers.beside(a, art.saved(a))) n++; final int c = n; h.post(new Runnable() { @Override public void run() { note(c == 0 ? "New covers will be saved there too" : "Saved " + count(c, "cover") + " in your album folders"); } }); } }.start();
    }
    private void pickTree() { try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION), 2); } catch (ActivityNotFoundException e) { note("This phone can't choose a folder"); } }
    @Override protected void onActivityResult(int code, int r, Intent d) {
        if (code != 2 || r != RESULT_OK || d == null || d.getData() == null) return; try { getContentResolver().takePersistableUriPermission(d.getData(), Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION); prefs.set("tree", d.getData().toString()); } catch (SecurityException e) { note("That folder can't be used"); } if (page() != null) page().refill(); changed();
    }
    /** Lets the user change the words that are looked for. */
    void askWords(String title, String artist, final Words w) {
        LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); int q = Math.round(16 * getResources().getDisplayMetrics().density); v.setPadding(q, q / 2, q, 0); final EditText[] e = new EditText[2]; String[] names = {"Album", "Artist"}, now = {title, artist};
        for (int i = 0; i < 2; i++) { TextView t = new TextView(this); t.setText(names[i]); v.addView(t); e[i] = new EditText(this); e[i].setSingleLine(true); e[i].setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS); e[i].setText(now[i]); e[i].setSelection(e[i].length()); v.addView(e[i]); }
        new AlertDialog.Builder(this).setTitle("Look for").setView(v).setPositiveButton("Search", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int i) { w.go(e[0].getText().toString().trim(), e[1].getText().toString().trim()); changed(); } }).setNegativeButton("Cancel", null).show();
    }
    interface Words { void go(String title, String artist); }

    // ---------------------------------------------------------------- the first start, and the explanations
    final class Setup {
        static final int HELLO = 0, KEYS = 1, ASK = 2, TIPS = 3; int step, tip, key; final boolean again; boolean refused, asked; private final int[] taught = new int[3];
        final String[][] tips = {{"Flick through your tapes", "Left and right go from tape to tape, up and down skip five. Number keys jump to a letter: 2 for A, B and C."}, {"OK takes a tape out", "Up and down pick a song, and OK again plays it. Until then, what you're listening to plays on."}, {"Every tape has two sides", "It turns over by itself halfway. Flip shows the other side. While a tape plays, left and right change the song. Hold them to wind."}, {"Make a mixtape", "While a song plays, press # to put it on a mixtape, or * to add it to your Favourites. Among your tapes, # takes you to your mixtapes and back."}, {"Close the phone", "The music keeps playing. Among your tapes, 0 pauses it and Now playing takes you back to it."}};
        Setup(int s, boolean again) { step = s; this.again = again; }
        boolean waiting() { return step == KEYS; }
        String[] words() { if (step == HELLO) return new String[]{"", "Start", ""}; if (step == KEYS) return new String[]{"", "", ""}; if (step == ASK) return new String[]{"", refused ? "Open settings" : "Allow", ""}; return new String[]{tip > 0 ? "Previous" : "", tip == tips.length - 1 ? "Done" : "Next", ""}; }
        void key(int k) {
            if (step == HELLO) { if (k == OK) step = KEYS; else if (k == BACK) moveTaskToBack(true); }
            else if (step == KEYS) { if (k == OK) teach(0); else if (k == BACK) { if (key > 0) key--; else if (again) setup = null; else step = HELLO; } }
            else if (step == ASK) { if (k == OK) { if (refused) { asked = true; try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } catch (ActivityNotFoundException ignored) { } } else askAllowed(); } else if (k == BACK) { if (prefs.is("ready", false)) setup = null; else moveTaskToBack(true); } }
            else { if (k == BACK && again) setup = null; else if (k == LEFT || k == SOFT || k == UP || k == BACK) tip = Math.max(0, tip - 1); else if (k == OK || k == RIGHT || k == DOWN) { if (++tip == tips.length) { tip--; prefs.set("ready", true); setup = null; } } }
        }
        void teach(int code) {
            if (step != KEYS || code != 0 && !SoftKeys.teachable(code)) return; for (int i = 0; i < key; i++) if (code != 0 && taught[i] == code) return; taught[key++] = code; if (key < 3) return;
            for (int i = 0; i < 3; i++) { soft.learned[i] = taught[i]; prefs.set("soft" + i, taught[i]); } key = 0; if (again) setup = null; else if (allowed()) granted(); else step = ASK;
        }
        void granted() { if (prefs.is("ready", false)) setup = null; else { step = TIPS; tip = 0; scan(); } }
        void refused() { refused = !shouldShowRequestPermissionRationale(Build.VERSION.SDK_INT >= 33 ? Manifest.permission.READ_MEDIA_AUDIO : Manifest.permission.READ_EXTERNAL_STORAGE); }
        /** Back from the phone's settings. */
        void returned() { if (step == ASK && allowed()) granted(); }
    }

    // ---------------------------------------------------------------- the bars at the top and bottom, the same way as in the other T9Tools apps
    private boolean hidden, focused, darkIcons; private String told;
    /** Dark clock and signal on the light looks. */
    private boolean light() { return look() == Scene.DAYLIGHT || look() == Scene.HIFI && open && !covered() && view == null && (coming == null || comingPlay); }
    boolean ownLabels() { return !prefs.is("phoneLabels", false); }
    private boolean hide() { return ownLabels(); }
    private void bars() {
        hidden = hide(); darkIcons = light(); Window w = getWindow(); w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS); w.setStatusBarColor(0); w.setNavigationBarColor(new int[]{0xFF080414, 0xFF1B0F08, 0xFF23222B}[look()]); int f = View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | (darkIcons ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0); if (hidden) f |= View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY; w.getDecorView().setSystemUiVisibility(f);
    }
    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); focused = on; told = null; if (on) { bars(); tell(); } }
    private void tell() { if (!focused || KeyEvent.keyCodeFromString("KEYCODE_MULTIFUNC_LEFT") <= 0) return; String[] w = ownLabels() ? new String[]{"", "", ""} : softWords(); String all = w[0] + "\n" + w[1] + "\n" + w[2]; if (all.equals(told)) return; told = all; send(w); }
    private void send(String[] w) { try { sendBroadcast(new Intent("android.intent.action.CHANGE_NAV_BAR").putExtra("left", w[0]).putExtra("center", w[1]).putExtra("right", w[2]).putExtra("from_package", getPackageName())); } catch (SecurityException ignored) { } }

    // ---------------------------------------------------------------- the 3D window
    private final class Picture extends GLSurfaceView implements GLSurfaceView.Renderer {
        private long last; private final Runnable again = new Runnable() { @Override public void run() { requestRender(); } };
        Picture(Context c) {
            super(c); setEGLContextClientVersion(2); setPreserveEGLContextOnPause(true);
            setEGLConfigChooser(new GLSurfaceView.EGLConfigChooser() { @Override public EGLConfig chooseConfig(EGL10 e, EGLDisplay d) {
                for (int samples : new int[]{4, 2, 0}) for (int depth : new int[]{24, 16}) { int[] a = {EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8, EGL10.EGL_DEPTH_SIZE, depth, 0x3040, 4, EGL10.EGL_SAMPLE_BUFFERS, samples > 0 ? 1 : 0, EGL10.EGL_SAMPLES, samples, EGL10.EGL_NONE}; EGLConfig[] r = new EGLConfig[1]; int[] n = new int[1]; if (e.eglChooseConfig(d, a, r, 1, n) && n[0] > 0) return r[0]; }
                throw new IllegalArgumentException("No 3D on this phone");
            } });
            setRenderer(this); setRenderMode(RENDERMODE_WHEN_DIRTY); setFocusable(false);
        }
        @Override public void onSurfaceCreated(GL10 g, EGLConfig c) { scene.created(new PhoneGl()); last = 0; }
        @Override public void onSurfaceChanged(GL10 g, int w, int h) { scene.size(w, h); }
        @Override public void onDrawFrame(GL10 g) { long t = System.nanoTime(); float dt = (t - last) / 1e9f; last = t; boolean more = scene.frame(dt > .12f || dt < 0 ? 1 / 60f : dt); if (more) { if (scene.calm) postDelayed(again, 30); else requestRender(); } }
    }
}
