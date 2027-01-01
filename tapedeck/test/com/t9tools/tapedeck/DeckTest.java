package com.t9tools.tapedeck;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.Manifest;
import android.app.NotificationManager;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.net.*;
import android.view.*;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import org.robolectric.shadows.util.DataSource;

/** Drives the real app with key presses on a simulated 480x854 Android 14 phone with an SD card. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w320dp-h569dp-port-hdpi-notouch-12key-dpad")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DeckTest {
    static final int OK = KeyEvent.KEYCODE_DPAD_CENTER, UP = KeyEvent.KEYCODE_DPAD_UP, DOWN = KeyEvent.KEYCODE_DPAD_DOWN, LEFT = KeyEvent.KEYCODE_DPAD_LEFT, RIGHT = KeyEvent.KEYCODE_DPAD_RIGHT, BACK = KeyEvent.KEYCODE_BACK, SL = KeyEvent.KEYCODE_SOFT_LEFT, SR = KeyEvent.KEYCODE_SOFT_RIGHT;
    static PcGl gl; File card, music; MainActivity a; ActivityController<MainActivity> ctl; Application app;
    static class Application { ShadowApplication s; Context c; }

    @Before public void phone() throws Exception {
        if (gl == null) gl = new PcGl(); app = new Application(); app.c = RuntimeEnvironment.getApplication(); app.s = shadowOf(RuntimeEnvironment.getApplication());
        String dir = app.c.getExternalFilesDirs(null)[0].getPath(); card = new File(dir.substring(0, dir.indexOf("/Android/"))); music = new File(card, "music"); music.mkdirs();
        ShadowMediaPlayer.setMediaInfoProvider(new ShadowMediaPlayer.MediaInfoProvider() { public ShadowMediaPlayer.MediaInfo get(DataSource d) { return new ShadowMediaPlayer.MediaInfo(240000, 5); } });
        for (File f : new File("test/covers").listFiles()) { String n = f.getName().replace(".jpg", ""); File d = album(n, n.split(" - ")[1], n.split(" - ")[0], 10); Files.copy(f.toPath(), new File(d, "cover.jpg").toPath()); }
        album("Road Mix 86", null, null, 6);
    }
    @After public void away() { Deck.forget(); }
    static final String[] WORDS = {"Pier at Midnight", "Headlights", "Window Seat", "Fern & Echo", "Cardboard Moon", "Tin Foil Suns", "Long Way Home", "Ice Machine", "Low Tide", "Last Stop, First Light", "Oxbow", "Interference"};
    File album(String folder, String title, String artist, int n) throws Exception {
        File d = new File(music, folder); d.mkdirs(); for (int i = 0; i < n; i++) { File f = new File(d, String.format("%02d - %s.mp3", i + 1, WORDS[i % WORDS.length])); Files.write(f.toPath(), new byte[]{1, 2, 3}); if (title != null) { meta(f, MediaMetadataRetriever.METADATA_KEY_TITLE, WORDS[i % WORDS.length]); meta(f, MediaMetadataRetriever.METADATA_KEY_ALBUM, title); meta(f, MediaMetadataRetriever.METADATA_KEY_ARTIST, artist); meta(f, MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER, (i + 1) + "/" + n); } meta(f, MediaMetadataRetriever.METADATA_KEY_DURATION, "240000"); } return d;
    }
    static void meta(File f, int k, String v) { ShadowMediaMetadataRetriever.addMetadata(DataSource.toDataSource(f.getPath()), k, v); }
    void start(boolean ready) throws Exception {
        if (ready) { app.s.grantPermissions(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_IMAGES); new Prefs(app.c).set("ready", true); }
        ctl = Robolectric.buildActivity(MainActivity.class).setup(); a = ctl.get(); a.scene.created(gl); a.scene.size(480, 854); a.hud.measure(View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(854, View.MeasureSpec.EXACTLY)); a.hud.layout(0, 0, 480, 854);
        if (ready) for (int i = 0; i < 200 && !a.scanned; i++) { Thread.sleep(10); run(.03f); } run(1);
    }
    /** Lets time pass, in 30 pictures a second, giving the drawing thread a moment to keep up. */
    void run(float sec) throws Exception { for (int i = 0; i < Math.max(1, Math.round(sec * 30)); i++) { a.scene.frame(1 / 30f); shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(33)); } }
    /** Waits for real background work. */
    void settle() throws Exception { for (int i = 0; i < 40; i++) { Thread.sleep(15); run(.03f); } }
    void down(int c, int repeat) { long t = android.os.SystemClock.uptimeMillis(); a.dispatchKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, c, repeat)); }
    void up(int c) { long t = android.os.SystemClock.uptimeMillis(); a.dispatchKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, c, 0)); }
    void press(int... cs) throws Exception { for (int c : cs) { down(c, 0); up(c); run(.05f); } }
    void shot(String n) throws Exception {
        a.scene.frame(0); Bitmap b = Bitmap.createBitmap(gl.pixels(), 480, 854, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true); for (int i = 0; i < 2; i++) { Canvas c = new Canvas(b); a.hud.draw(c); if (i == 0) { shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(1)); b = Bitmap.createBitmap(gl.pixels(), 480, 854, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true); } }
        for (int i = 0; i < 12; i++) { shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofMillis(33)); a.hud.draw(new Canvas(Bitmap.createBitmap(480, 854, Bitmap.Config.ARGB_8888))); } b = Bitmap.createBitmap(gl.pixels(), 480, 854, Bitmap.Config.ARGB_8888).copy(Bitmap.Config.ARGB_8888, true); a.hud.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("out/shots/" + n + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
    static float[] bars() { float[] v = new float[22]; for (int i = 0; i < 22; i++) v[i] = (float) (.55 + .35 * Math.sin(i * 1.3) - i * .012); return v; }

    @Test public void firstStart() throws Exception {
        start(false); shot("s0"); assertEquals("Start", a.softWords()[1]); press(OK); shot("s1"); press(SL, KeyEvent.KEYCODE_F1); run(.5f); press(SR); run(.5f); assertEquals(MainActivity.Setup.ASK, a.setup.step); assertEquals(KeyEvent.KEYCODE_F1, a.soft.learned[1]); shot("s2");
        press(OK); app.s.grantPermissions(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_IMAGES); a.onRequestPermissionsResult(1, new String[0], new int[0]); for (int i = 0; i < 5; i++) { shot("t" + i); assertNotNull(a.setup); press(OK); } assertNull(a.setup); settle(); assertEquals(9, a.albums.size()); assertTrue(a.prefs.is("ready", false));
    }
    @Test public void library() throws Exception {
        start(true); assertEquals(9, a.albums.size()); Album r = null; for (Album x : a.albums) if (x.title.equals("Road Mix 86")) r = x; assertEquals("Pier at Midnight", r.songs.get(0).title); assertEquals("", r.artist); assertNull(r.picture);
        assertEquals("Citrus Motel", a.albums.get(0).title); assertEquals("The Tan Lines", a.albums.get(0).artist); assertNotNull(a.albums.get(0).picture);
        File d = album("Big Box/CD 1", "Big Box", "Someone", 3); album("Big Box/CD 2", "Big Box", "Someone", 2); Files.copy(new File("test/covers").listFiles()[0].toPath(), new File(d.getParentFile(), "front.JPG").toPath()); album("Artist Folder/Some Album", null, null, 2); Files.write(new File(music, "stray.mp3").toPath(), new byte[]{1}); new File(music, "Empty").mkdirs(); Files.write(new File(music, "Road Mix 86/._junk.mp3").toPath(), new byte[]{1});
        a.scan(); settle(); Map<String, Album> m = new HashMap<String, Album>(); for (Album x : a.albums) m.put(x.title, x); assertEquals(m.keySet().toString(), 12, a.albums.size()); assertEquals(5, m.get("Big Box").songs.size()); assertTrue(m.get("Big Box").songs.get(3).path.contains("CD 2")); assertNotNull(m.get("Big Box").picture); assertEquals(1, m.get("Loose songs").songs.size()); assertEquals(6, m.get("Road Mix 86").songs.size()); assertNotNull(m.get("Some Album"));
        assertTrue(Library.same(a.albums, sorted(new Library(app.c).load()))); assertTrue(Library.natural("track 9", "track 10") < 0); assertEquals(2, Library.disc("Disc 2")); assertEquals(0, Library.disc("Discovery"));
        // the card is taken out: the tapes stay on the shelf
        delete(music); a.scan(); settle(); assertEquals(12, a.albums.size()); assertNotNull(a.note);
    }
    static List<Album> sorted(List<Album> l) { Library.sort(l, false); return l; }
    static void delete(File f) { File[] in = f.listFiles(); if (in != null) for (File x : in) delete(x); f.delete(); }
    @Test public void browse() throws Exception {
        start(true); settle(); shot("browse0"); press(RIGHT, RIGHT, RIGHT); run(.12f); shot("moving"); run(1); settle(); assertEquals(3, a.at); shot("browse3"); press(KeyEvent.KEYCODE_7); assertEquals("Paper Planets", a.current().title); press(KeyEvent.KEYCODE_7); assertEquals("Road Mix 86", a.current().title); run(1); settle(); shot("blank"); press(KeyEvent.KEYCODE_9); assertNotNull(a.note); run(.3f); shot("note");
        press(DOWN, DOWN); assertEquals(8, a.at); press(UP, UP, UP); assertEquals(0, a.at); assertEquals("", a.softWords()[2]); press(SR); assertNull(a.page()); a.songs(a.current()); shot("songs"); press(BACK, SL); shot("menu"); press(BACK); assertNull(a.page());
    }
    @Test public void playing() throws Exception {
        start(true); settle(); press(RIGHT, RIGHT, RIGHT); run(.6f); settle(); press(OK); assertTrue(a.open); assertFalse(a.deck.playing()); run(.6f); shot("opening"); run(1.2f); settle(); assertFalse("opening a tape doesn't play it", a.deck.playing()); assertNotNull(a.view); shot("look"); press(DOWN, DOWN); assertEquals(2, a.pick); press(SR); assertEquals(5, a.pick); assertEquals(1, a.shownSide); run(1); press(UP); assertEquals(4, a.pick); assertEquals(0, a.shownSide); run(1); press(UP, UP, UP, UP, UP); assertEquals(0, a.pick); press(OK); run(.5f); settle(); assertNull(a.view); assertTrue(a.deck.playing()); assertEquals(0, a.deck.at); assertEquals(a.current(), a.deck.album); assertEquals(5, a.deck.sideA); run(30); a.scene.levels(bars()); shot("deck");
        MediaPlayer now = player(); press(RIGHT); assertEquals(1, a.deck.at); run(.5f); press(LEFT); assertEquals(0, a.deck.at); run(10); press(LEFT); assertEquals(0, a.deck.at); assertTrue(a.deck.position() < 1500);
        down(RIGHT, 0); for (int i = 1; i < 12; i++) { down(RIGHT, i); run(.1f); } assertTrue(a.scene != null); up(RIGHT); assertEquals(0, a.deck.at); assertTrue("" + a.deck.position(), a.deck.position() > 15000);
        // looking at the other side doesn't touch the music
        long was = a.deck.position(); press(SR); assertTrue(a.peeking()); run(.35f); shot("flipping"); run(.8f); shot("peek"); assertEquals(0, a.deck.at); assertTrue(a.deck.playing()); assertTrue(a.deck.position() >= was); press(OK); assertEquals(5, a.deck.at); assertFalse(a.peeking()); assertEquals(1, a.shownSide);
        press(OK); assertFalse(a.deck.playing()); assertEquals("Play", a.softWords()[1]); press(OK); assertTrue(a.deck.playing()); press(SL); shot("songs-playing"); press(BACK);
        assertTrue(a.open); press(BACK); run(.2f); assertFalse(a.open); assertTrue(a.deck.playing()); press(RIGHT); run(1); settle(); shot("browse-playing"); 
        assertEquals("Now playing", a.softWords()[2]); press(KeyEvent.KEYCODE_0); assertFalse(a.deck.playing()); assertFalse(a.open); run(.3f); shot("browse-paused"); press(KeyEvent.KEYCODE_0); assertTrue(a.deck.playing()); press(RIGHT, RIGHT, SR); assertTrue(a.isPlaying(a.current())); assertTrue(a.open); run(2.5f); assertNull(a.view); assertEquals(1, a.scene.opened(), 0); assertTrue(a.deck.playing()); assertEquals(5, a.deck.at);
        // started, with the notification and the media buttons
        Intent sv = app.s.getNextStartedService(); assertNotNull("no service", sv);
        PlayService ps = Robolectric.buildService(PlayService.class, sv).create().startCommand(0, 1).get(); assertSame(ps, a.deck.service); android.app.Notification no = shadowOf(ps).getLastForegroundNotification(); assertEquals(a.deck.song().title, no.extras.getString("android.title")); assertEquals(3, no.actions.length);
        ps.onStartCommand(new Intent().setAction("toggle"), 0, 2); run(.2f); assertFalse(a.deck.playing());
        // paused: an ordinary notification that can be cleared, and stays away until music plays again
        assertClearable(ps); ps.onStartCommand(new Intent().setAction("away"), 0, 3); assertEquals(0, notes().getActiveNotifications().length); assertTrue(shadowOf(ps).isStoppedBySelf()); assertTrue(a.deck.loaded()); a.deck.resume(); run(.1f); assertTrue(a.deck.playing()); app.c.sendBroadcast(new Intent(AudioManager.ACTION_AUDIO_BECOMING_NOISY)); run(.1f); assertFalse(a.deck.playing());
    }
    MediaPlayer player() throws Exception { java.lang.reflect.Field f = Deck.class.getDeclaredField("now"); f.setAccessible(true); return (MediaPlayer) f.get(a.deck); }
    @Test public void sidesTurnByThemselves() throws Exception {
        start(true); settle(); press(OK); run(2); settle(); press(OK); run(.5f); settle(); a.deck.play(4); run(.3f); assertEquals(0, a.shownSide); shot("last-on-a"); a.deck.onCompletion(player()); run(.2f); assertEquals(5, a.deck.at); assertTrue(a.deck.playing()); assertEquals(1, a.shownSide); run(1); a.scene.levels(bars()); shot("side-b");
        a.deck.play(9); run(.3f); a.deck.onCompletion(player()); run(.3f); assertFalse(a.deck.playing()); assertEquals(0, a.deck.at);
        a.prefs.set("end", Prefs.NEXT); a.deck.play(9); run(.3f); Album was = a.deck.album; a.deck.onCompletion(player()); run(.3f); assertTrue(a.deck.playing()); assertNotSame(was, a.deck.album); assertEquals(a.deck.album, a.current()); run(.4f); shot("putting-away"); run(3.5f); settle(); a.scene.levels(bars()); shot("next-tape");
        // left and found again
        a.deck.play(3); run(20); String f = a.deck.album.folder; ctl.pause().stop().destroy(); Deck.forget(); start(true); assertTrue(a.deck.loaded()); assertEquals(f, a.deck.album.folder); assertEquals(3, a.deck.at); assertFalse(a.deck.playing()); assertTrue("" + a.deck.position(), a.deck.position() > 15000); assertEquals(f, a.current().folder);
    }
    @Test public void covers() throws Exception {
        final List<String> asked = new ArrayList<String>(); HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); final String base = "http://127.0.0.1:" + s.getAddress().getPort(); final byte[] pic = Files.readAllBytes(new File("test/covers/Radio Cassidy - Static Hearts.jpg").toPath()), pic2 = Files.readAllBytes(new File("test/covers/Juniper Vale - Slow Rivers.jpg").toPath());
        s.createContext("/", new HttpHandler() { public void handle(HttpExchange x) throws IOException {
            String u = x.getRequestURI().toString(); synchronized (asked) { asked.add(u + " " + x.getRequestHeaders().getFirst("User-Agent")); } boolean first; synchronized (asked) { first = times(asked, u.substring(0, Math.min(6, u.length())).startsWith("/ws") ? "/ws" : u) == 1; } if (first && !u.startsWith("/rg/none")) { x.sendResponseHeaders(503, -1); x.close(); return; } byte[] b = null; if (u.startsWith("/ws")) b = "{\"release-groups\":[{\"id\":\"aa\",\"score\":100,\"title\":\"Road Mix\",\"first-release-date\":\"1986-05-01\",\"artist-credit\":[{\"name\":\"The Vans\",\"joinphrase\":\" & \"},{\"name\":\"Co\"}]},{\"id\":\"none\",\"score\":70,\"title\":\"Nope\"},{\"id\":\"bb\",\"score\":60,\"title\":\"Road Mix 86\"}]}".getBytes(); else if (u.startsWith("/rg/aa")) { x.getResponseHeaders().set("Location", base + "/img1"); x.sendResponseHeaders(307, -1); x.close(); return; } else if (u.startsWith("/rg/bb")) b = pic2; else if (u.startsWith("/img1")) b = pic;
            if (b == null) x.sendResponseHeaders(404, -1); else { x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); } x.close(); } }); s.start();
        Covers.search = base + "/ws"; Covers.pictures = base + "/rg/"; Covers.pause = 0; Covers.rest = 20;
        start(true); settle(); a.show(a.coverPage()); settle(); assertEquals(1, a.missing().size()); shot("cover-menu"); ShadowConnectivityManager cm = shadowOf((ConnectivityManager) app.c.getSystemService(Context.CONNECTIVITY_SERVICE)); NetworkCapabilities nc = ShadowNetworkCapabilities.newInstance(); shadowOf(nc).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET); shadowOf(nc).addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR); Network net = ((ConnectivityManager) app.c.getSystemService(Context.CONNECTIVITY_SERVICE)).getActiveNetwork(); cm.setNetworkCapabilities(net, nc);
        press(OK); assertNull(a.hunt); assertTrue(a.note.contains("Wi-Fi")); shadowOf(nc).addTransportType(NetworkCapabilities.TRANSPORT_WIFI); cm.setNetworkCapabilities(net, nc); press(OK); assertNotNull(a.hunt); settle(); assertEquals(Hunt.CHOOSE, a.hunt.state); assertEquals(2, a.hunt.found.size()); assertEquals("The Vans & Co", a.hunt.found.get(0).artist); press(RIGHT); shot("cover-pick"); press(OK); settle(); assertNull(a.hunt); assertEquals(0, a.missing().size()); Album r = null; for (Album x : a.albums) if (x.title.equals("Road Mix 86")) r = x; assertTrue(a.art.saved(r).exists()); assertEquals(1, r.coverState);
        assertEquals("each busy page was asked for again", 2, times(asked, "/ws")); assertEquals("busy once itself, then once where it points to", 3, times(asked, "/rg/aa")); assertTrue(asked.get(0).contains("https://github.com/riddlesdumbapps"));
        System.out.println(asked); assertTrue(asked.get(0).contains("Tapedeck/")); press(BACK, BACK); a.goTo(a.albums.indexOf(r)); run(1); settle(); shot("cover-done");
        // into the album's folder too, after the switch in the settings; a file that is already there stays as it is
        File beside = new File(r.folder, "cover.jpg"); assertFalse(beside.exists()); a.show(a.coverPage()); Covers.pretend = false; press(DOWN, DOWN, DOWN, DOWN, OK); assertFalse(a.beside()); shot("files"); press(OK); assertEquals(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, app.s.getNextStartedActivity().getAction()); ctl.pause().resume(); assertTrue(a.note.contains("still off")); assertFalse(a.beside()); press(OK); Covers.pretend = true; ctl.pause().resume(); settle(); assertTrue(a.beside()); assertEquals("Cover art", a.page().title); assertArrayEquals(Files.readAllBytes(a.art.saved(r).toPath()), Files.readAllBytes(beside.toPath())); shot("files-on"); assertFalse(Covers.beside(r, new File("test/covers/Juniper Vale - Slow Rivers.jpg"))); press(BACK); Covers.pretend = null;
        s.stop(0); a.findFor(r); settle(); assertEquals(Hunt.TROUBLE, a.hunt.state); shot("cover-trouble"); press(BACK); assertNull(a.hunt);
        assertEquals("Artist/Album", Covers.inside("/storage/ABCD-1234/Music/Artist/Album", "ABCD-1234:Music")); assertNull(Covers.inside("/storage/emulated/0/Music/X", "ABCD-1234:Music")); assertEquals("Rumble", Covers.plain("Rumble (Deluxe Edition) [2004 Remaster]"));
    }
    static int times(List<String> l, String start) { int n = 0; for (String s : l) if (s.startsWith(start)) n++; return n; }
    /** Picking another tape while one plays takes it out of its case once, not twice. */
    @Test public void anotherTapeOpensOnce() throws Exception {
        start(true); settle(); press(OK); run(2); settle(); press(OK); run(.3f); settle(); assertTrue(a.deck.playing()); Album was = a.deck.album; press(BACK); run(1.5f); press(RIGHT); run(1); settle(); press(OK); int opened = 0; float before = a.scene.opened(); boolean rising = false;
        for (int i = 0; i < 180; i++) { run(.03f); float o = a.scene.opened(); if (o > before && !rising) { rising = true; opened++; } if (o < before) rising = false; before = o; } assertEquals(1, opened); assertEquals(1, a.scene.opened(), 0);
        // only looking: the other album plays on, even over the end of a song, until OK
        assertSame(was, a.deck.album); assertTrue(a.deck.playing()); assertEquals(a.current(), a.view); shot("look-while-playing"); press(KeyEvent.KEYCODE_0); assertFalse(a.deck.playing()); assertNotNull(a.view); press(KeyEvent.KEYCODE_0); assertTrue(a.deck.playing()); a.deck.onCompletion(player()); run(.3f); assertEquals(1, a.deck.at); assertNotNull(a.view); assertEquals(1, a.scene.opened(), 0); press(BACK); run(1.5f); assertSame(was, a.deck.album); assertTrue(a.deck.playing()); press(OK); run(2); settle(); press(DOWN, OK); run(.5f); settle(); assertEquals(1, a.scene.opened(), 0); assertEquals(1, a.deck.at); assertNull(a.view); assertNotSame(was, a.deck.album); assertEquals(a.current(), a.deck.album); assertTrue(a.deck.playing());
    }
    /** All four kinds of plastic, both sides, short and long song lists. */
    @Test public void shells() throws Exception {
        File lo = album("Long One", "The Long One", "Various Hands", 34); Files.copy(new File("test/covers/Juniper Vale - Slow Rivers.jpg").toPath(), new File(lo, "cover.jpg").toPath()); album("Mid One", "Middle Distance", "Nine Volts", 22); start(true); settle(); boolean[] seen = new boolean[4]; Set<String> want = new HashSet<String>(Arrays.asList("The Long One", "Middle Distance", "Road Mix 86"));
        for (int i = 0; i < a.albums.size(); i++) { Album x = a.albums.get(i); int k = Art.shell(x); assertEquals(k, Art.shell(x)); if (seen[k] && !want.contains(x.title)) continue; seen[k] = true; a.goTo(i); run(1); settle(); press(OK); run(2); settle(); if (want.contains(x.title)) shot("look-" + x.title.replace(' ', '-')); press(OK); run(1); a.scene.levels(bars()); shot("shell-" + k + "-" + x.title.replace(' ', '-')); if (k == Art.CLEAR) { press(SR); run(.35f); shot("shell-turning"); run(1); press(BACK); run(.45f); shot("shell-away"); run(1); } else { press(BACK); run(1.5f); } }
    }
    void themed(int look, String n) throws Exception {
        album("Long One", "The Long One", "Various Hands", 34); start(true); settle(); a.show(a.themes()); assertEquals(0, a.page().sel); for (int i = 0; i < look; i++) press(DOWN); shot(n + "-themes"); press(OK); assertNull(a.page()); assertEquals(look, a.look()); int one = look == Scene.HIFI ? DOWN : RIGHT;
        run(.5f); settle(); shot(n + "-shelf0"); press(one); run(.12f); shot(n + "-moving"); run(1); settle(); assertEquals(1, a.at); press(one, one); run(1); settle(); shot(n + "-shelf"); press(OK); run(.5f); shot(n + "-opening1"); run(.35f); shot(n + "-opening2"); run(1); settle(); assertNotNull(a.view); shot(n + "-look");
        press(OK); run(.3f); shot(n + "-into"); run(1.5f); settle(); assertTrue(a.deck.playing()); run(1); a.scene.levels(bars()); run(.03f); a.scene.levels(bars()); shot(n + "-deck"); press(SR); run(.35f); shot(n + "-flip"); run(1); press(SL); shot(n + "-songs"); press(BACK, BACK); run(.4f); shot(n + "-closing"); run(1); press(one); run(1); settle(); shot(n + "-shelf-playing"); press(OK); run(2); settle(); shot(n + "-look2"); press(BACK); run(1.5f);
        for (Album x : a.albums) if (x.title.equals("Road Mix 86")) a.goTo(a.albums.indexOf(x)); run(1); settle(); shot(n + "-blank"); press(OK); run(2); settle(); press(OK); run(1.5f); a.scene.levels(bars()); shot(n + "-blank-deck"); press(BACK); run(1.5f); press(SL); shot(n + "-menu"); assertEquals(MainActivity.LOOKS[look], a.page().rows.get(0).value);
    }
    @Test public void hifi() throws Exception { themed(Scene.HIFI, "hifi"); }
    @Test public void daylight() throws Exception { themed(Scene.DAYLIGHT, "day"); }
    NotificationManager notes() { return (NotificationManager) app.c.getSystemService(Context.NOTIFICATION_SERVICE); }
    void assertClearable(PlayService ps) { assertTrue(shadowOf(ps).isForegroundStopped()); assertTrue(shadowOf(ps).getNotificationShouldRemoved()); int n = 0; for (android.service.notification.StatusBarNotification b : notes().getActiveNotifications()) if (b.getId() == PlayService.PAUSED) { n++; assertTrue(b.isClearable()); } assertEquals(1, n); }
    /** Every way the music can stop leaves a notification that can be cleared, and nothing running. */
    @Test public void quietWhenPaused() throws Exception {
        start(true); settle(); press(OK); run(2); settle(); press(OK); run(.5f); settle(); assertTrue(a.deck.playing()); Intent sv = app.s.getNextStartedService();
        // paused before the service got going
        a.deck.pause(); PlayService ps = Robolectric.buildService(PlayService.class, sv).create().startCommand(0, 1).get(); assertClearable(ps);
        // another app takes the sound for a moment and never gives it back
        a.deck.resume(); run(.2f); assertFalse(shadowOf(ps).isForegroundStopped()); AudioManager.OnAudioFocusChangeListener f = shadowOf((AudioManager) app.c.getSystemService(Context.AUDIO_SERVICE)).getLastAudioFocusRequest().audioFocusRequest.getOnAudioFocusChangeListener(); f.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT); assertFalse(a.deck.playing()); assertTrue(a.deck.waiting()); f.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN); assertTrue(a.deck.playing()); f.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT);
        shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(61)); assertFalse(a.deck.waiting()); assertClearable(ps); assertTrue(shadowOf(ps).isStoppedBySelf()); assertNull(player());
        // it still plays on from the same place
        a.deck.seek(30000); a.deck.resume(); run(.3f); settle(); assertTrue(a.deck.playing()); assertTrue("" + a.deck.position(), a.deck.position() >= 30000); a.deck.pause(); run(3);
        // paused on screen: not one new picture in five seconds
        final int[] asked = {0}; final Scene.Ears real = a.scene.ears; a.scene.ears = new Scene.Ears() { public void landed() { real.landed(); } public void ask() { asked[0]++; } }; shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(5)); assertEquals(0, asked[0]); assertFalse(a.scene.frame(.03f)); a.scene.ears = real;
        // closed: no player, and after the last minute nothing left to do
        ctl.pause(); assertNull(player()); shadowOf(android.os.Looper.getMainLooper()).idleFor(Duration.ofSeconds(120)); assertEquals(Duration.ZERO, shadowOf(android.os.Looper.getMainLooper()).getNextScheduledTaskTime());
        ctl.resume(); run(.2f); press(OK); run(.3f); settle(); assertTrue(a.deck.playing());
    }
    @Test public void menuPages() throws Exception {
        start(true); press(SL); for (int i = 0; i < 10; i++) press(DOWN); shot("menu-end"); press(OK); shot("about"); press(BACK, BACK); press(SL, DOWN, DOWN, OK); assertTrue(a.prefs.mixed()); press(DOWN, OK, OK); assertEquals(Prefs.NEXT, a.prefs.end()); press(DOWN, OK); assertTrue(a.prefs.is("byArtist", false)); assertEquals("Deep End Summer", a.albums.get(1).title); press(DOWN, DOWN, DOWN, OK); assertNotNull(a.setup); press(BACK); assertNull(a.setup); press(BACK); assertNull(a.page());
    }
    @Test public void manyTapes() throws Exception {
        for (int i = 0; i < 60; i++) album("Box " + i, i % 3 == 0 ? "A Very Long Album Title That Keeps On Going Number " + i : i % 3 == 1 ? "\u6771\u4eac " + i : "Supercalifragilisticexpialidocious" + i, i % 2 == 0 ? "" : "An Orchestra With an Extremely Long Name", 1 + i % 4); start(true); int base = PcGl.live; for (int i = 0; i < 69; i++) { press(RIGHT); if (i % 9 == 0) settle(); } run(1); settle(); assertEquals(69, a.at); assertEquals(0, Scene.at(a.at, 69)); assertTrue("textures " + PcGl.live, PcGl.live - base < 80); for (int i = 0; i < 40; i++) { a.goTo(i * 13 % 69); run(.1f); }
        for (int i = 0; i < 69; i++) if (a.albums.get(i).title.startsWith("A Very")) { a.goTo(i); break; } run(1); settle(); shot("long"); for (int i = 0; i < 69; i++) if (a.albums.get(i).title.startsWith("Superc")) { a.goTo(i); break; } run(1); settle(); shot("long2"); press(OK); run(2); settle(); press(OK); run(.5f); settle(); shot("long-deck"); press(SR); assertNotNull(a);
    }
    static final int STAR = KeyEvent.KEYCODE_STAR, POUND = KeyEvent.KEYCODE_POUND;
    /** Types a name in the box that is open and presses Save. Null leaves it empty. */
    void name(String t) throws Exception { assertTrue(a.asking.isShowing()); if (t != null) a.asking.boxes[0].setText(t); askOk(); run(.1f); assertFalse(a.asking.isShowing()); }
    void askOk() { long t = android.os.SystemClock.uptimeMillis(); a.asking.dispatchKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, OK, 0)); a.asking.dispatchKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, OK, 0)); }
    /** The page for typing can be read in every look, says what to do, and stays clear of the keyboard. */
    void readable(String n) throws Exception {
        View v = ((ViewGroup) a.asking.findViewById(android.R.id.content)).getChildAt(0); v.measure(View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(854, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 480, 854); Bitmap b = Bitmap.createBitmap(480, 854, Bitmap.Config.ARGB_8888); v.draw(new Canvas(b)); try (FileOutputStream o = new FileOutputStream("out/shots/" + n + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        for (android.widget.EditText e : a.asking.boxes) { int back = b.getPixel(e.getLeft() + 240, e.getTop() + 6); assertEquals(Ask.BOX[a.look()], back); assertTrue(Art.contrast(e.getCurrentTextColor(), back) > 7); int h = e.getCurrentHintTextColor(); assertTrue(Art.contrast(Art.mix(back, h | 0xFF000000, (h >>> 24) / 255f), back) > 4.5f); }
        ViewGroup g = (ViewGroup) v; assertTrue("" + g.getChildAt(g.getChildCount() - 1).getBottom(), g.getChildAt(g.getChildCount() - 1).getBottom() < 600);
    }
    @Test public void typing() throws Exception {
        start(true); settle(); press(OK); run(2); settle(); press(OK); run(.5f); settle();
        for (int i = 0; i < 3; i++) { a.prefs.set("look", i); a.scene.theme(i); run(.2f); press(POUND); if (a.page() != null) press(UP, OK); readable("ask-empty-" + i); a.asking.boxes[0].setText("Summer Nights"); readable("ask-typed-" + i); askOk(); askOk(); run(.1f); assertEquals(i + 2, a.mixes.list.size()); if (a.page() != null) press(BACK); }
        // the keyboard's own OK, Back, and the two boxes of the cover search
        press(POUND, UP, OK); a.asking.boxes[0].setText("By Keyboard"); a.asking.boxes[0].onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE); run(.1f); assertNotNull(mix("By Keyboard")); assertFalse(a.asking.isShowing());
        int n = a.mixes.list.size(); press(POUND, UP, OK); a.asking.boxes[0].setText("No"); a.asking.onBackPressed(); run(.1f); assertFalse(a.asking.isShowing()); assertEquals(n, a.mixes.list.size());
        final String[] got = new String[2]; a.askWords("Road Mix 86", "", new MainActivity.Words() { public void go(String t, String w) { got[0] = t; got[1] = w; } }); readable("ask-cover"); a.asking.boxes[1].setText("The Vans"); askOk(); assertEquals("Road Mix 86", got[0]); assertEquals("The Vans", got[1]);
    }
    static String titles(List<Album.Song> l) { StringBuilder b = new StringBuilder(); for (Album.Song s : l) b.append(s.title.charAt(0)); return b.toString(); }
    Album mix(String t) { for (Album x : a.mixes.list) if (x.title.equals(t)) return x; return null; }
    /** From a song that is playing to a mixtape that plays, and everything that can be done to it, with the keypad alone. */
    @Test public void mixtapes() throws Exception {
        start(true); settle(); press(OK); run(2); settle(); press(OK); run(.5f); settle(); assertTrue(a.deck.playing()); Album from = a.deck.album; MediaPlayer now = player();
        press(STAR); assertTrue(a.mixes.favourite(a.deck.song())); shot("mix-deck-fav"); press(STAR); assertFalse(a.mixes.favourite(a.deck.song())); press(STAR);
        press(POUND); assertNull(a.page()); name("Road Trip"); assertEquals("P", titles(mix("Road Trip").songs)); assertEquals(from.artist, mix("Road Trip").songs.get(0).artist); assertTrue(a.open); assertTrue(a.deck.playing()); assertSame("the music isn't touched", now, player());
        // the next songs: two presses each
        press(RIGHT, POUND); assertEquals("Add to a mixtape", a.page().title); shot("mix-add"); press(OK); assertNull(a.page()); press(POUND, OK); assertEquals("twice does nothing", 2, mix("Road Trip").songs.size()); assertNotNull(a.page()); press(UP, OK); name(null); assertEquals("H", titles(mix("Mixtape 1").songs)); assertNull(a.page());
        press(RIGHT, POUND, DOWN); assertEquals("PHW".charAt(2), a.deck.song().title.charAt(0)); press(OK); press(RIGHT, STAR); assertEquals("PF", titles(mix("Favourites").songs)); assertEquals("PHW", titles(mix("Road Trip").songs));
        // while only looking at a tape, and in the list of songs
        press(BACK); run(1.5f); press(RIGHT); run(1); settle(); press(OK); run(2); settle(); press(DOWN, STAR); assertEquals("PFH", titles(mix("Favourites").songs)); shot("mix-look"); assertSame(from, a.deck.album); press(BACK); run(1.5f); a.songs(a.current()); press(DOWN, DOWN, STAR); shot("mix-songs"); assertEquals("PFHW", titles(mix("Favourites").songs)); press(STAR, BACK);
        // the other shelf
        long was = a.at; press(POUND); run(.1f); shot("mix-sliding"); run(1.5f); settle(); assertTrue(a.onMixes); assertEquals(3, a.row().size()); assertEquals("Favourites", a.current().title); shot("mix-shelf0"); while (!a.current().title.equals("Road Trip")) press(RIGHT); run(1); settle(); shot("mix-shelf1"); press(STAR); assertNull(a.hunt);
        press(OK); run(2); settle(); shot("mix-open"); press(OK); run(.5f); settle(); assertEquals("Road Trip", a.deck.album.title); assertTrue(a.deck.playing()); run(1); a.scene.levels(bars()); shot("mix-playing"); assertEquals(from.folder, a.deck.pictured().folder);
        // taking the playing song off lets it finish, then it's gone
        press(SL); assertEquals("Edit", a.softWords()[0]); press(SL); assertEquals("Take off", a.softWords()[0]); shot("mix-edit"); now = player(); press(SL); assertSame(now, player()); assertEquals("HW", titles(mix("Road Trip").songs)); assertEquals("PHW", titles(a.deck.order)); assertEquals("Pier at Midnight", a.deck.song().title); a.deck.onCompletion(player()); run(.3f); assertEquals("HW", titles(a.deck.order)); assertEquals("Headlights", a.deck.song().title); assertEquals(0, a.deck.at);
        // carrying a song
        press(OK, DOWN); shot("mix-carry"); assertEquals("WH", a.page().rows.get(0).text.substring(4, 5) + a.page().rows.get(1).text.substring(4, 5)); press(OK); assertEquals("WH", titles(mix("Road Trip").songs)); assertEquals("WH", titles(a.deck.order)); assertEquals("Headlights", a.deck.song().title); assertEquals(1, a.deck.at); press(UP, OK, DOWN, BACK); assertEquals("left while carrying", "HW", titles(mix("Road Trip").songs)); press(BACK); run(1.5f); assertFalse(a.open);
        // on to the next mixtape by itself, and now playing finds its way between the shelves
        a.prefs.set("end", Prefs.NEXT); press(POUND); run(1); assertFalse(a.onMixes); assertEquals(was, a.at); press(SR); run(2); settle(); assertTrue(a.onMixes); assertTrue(a.open); assertEquals("Road Trip", a.current().title); a.deck.play(1); run(.3f); a.deck.onCompletion(player()); run(4); settle(); assertEquals("Favourites", a.deck.album.title); assertEquals("Favourites", a.current().title); a.scene.levels(bars()); shot("mix-fav-playing"); press(BACK); run(1.5f);
        // its own menu
        while (!a.current().title.equals("Mixtape 1")) press(RIGHT); press(SL); shot("mix-menu"); press(DOWN, OK); shadowOf(android.os.Looper.getMainLooper()).idle(); a.asking.boxes[0].onEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_DONE); assertNotNull(mix("Mixtape 1")); press(OK); name("Kitchen"); assertEquals("Kitchen", a.page().title); press(DOWN, DOWN, OK); shot("mix-delete"); press(OK); assertNotNull(mix("Kitchen")); press(OK, DOWN, OK); assertNull(mix("Kitchen")); assertNull(a.page()); assertEquals(2, a.row().size()); run(1);
        press(SL); while (!a.page().rows.get(a.page().sel).text.equals("New mixtape")) press(DOWN); press(OK); name("Empty One"); assertEquals("Empty One", a.current().title); run(1); settle(); shot("mix-empty"); press(OK); assertFalse(a.open); assertNotNull(a.note);
        // the folder of an album gets another name, and the app is started again
        File f = new File(from.folder), g = new File(f.getParentFile(), "Moved"); assertTrue(f.renameTo(g)); for (File x : g.listFiles()) if (x.getName().endsWith(".mp3")) { int i = Integer.parseInt(x.getName().substring(0, 2)) - 1; meta(x, MediaMetadataRetriever.METADATA_KEY_TITLE, WORDS[i]); meta(x, MediaMetadataRetriever.METADATA_KEY_DURATION, "240000"); } a.scan(); settle(); assertTrue(mix("Road Trip").songs.get(0).path, a.mixes.list.size() == 3);
        a.deck.load(mix("Road Trip"), 1, 0, true); run(1); ctl.pause().stop().destroy(); Deck.forget(); start(true); settle(); assertEquals(3, a.mixes.list.size()); assertEquals("HW", titles(mix("Road Trip").songs)); assertTrue(a.onMixes); assertEquals("Road Trip", a.current().title); assertEquals("Window Seat", a.deck.song().title); assertFalse(a.deck.playing());
        press(BACK); assertFalse(a.onMixes); run(1); press(OK, OK); run(1);
        // the tape in the deck is deleted: it plays on, and nothing breaks
        a.deck.resume(); a.mixes.delete(mix("Road Trip")); press(STAR); a.deck.next(); a.deck.next(); run(.5f);
        // a file that can't be read is set aside
        Files.write(new File(app.c.getFilesDir(), "mixtapes.json").toPath(), "oops".getBytes()); Mixes m = new Mixes(app.c); assertEquals(1, m.list.size()); m.create("x"); m.rename(m.list.get(1), "y"); assertTrue(new File(app.c.getFilesDir(), "mixtapes.json.old").exists()); assertEquals(2, new Mixes(app.c).list.size());
    }
    void mixThemed(int look, String n) throws Exception {
        start(true); settle(); a.prefs.set("look", look); a.scene.theme(look); int one = look == Scene.HIFI ? DOWN : RIGHT; Album x = a.albums.get(1), y = a.albums.get(4); Album m = a.mixes.create("Summer Nights"); for (int i = 0; i < 9; i++) { a.mixes.add(a.mixes.find(m.folder), (i % 2 == 0 ? x : y).songs.get(i), i % 2 == 0 ? x : y); a.mixes.add(a.mixes.find(Mixes.FAVOURITES), y.songs.get(i), y); } run(.5f); settle(); shot(n + "-mix-albums"); press(POUND); run(1.5f); settle(); shot(n + "-mix-shelf"); press(one); run(1); settle(); shot(n + "-mix-shelf2"); press(OK); run(2); settle(); shot(n + "-mix-look"); press(OK); run(1.5f); press(STAR); run(4); a.scene.levels(bars()); run(.03f); a.scene.levels(bars()); shot(n + "-mix-deck"); press(SR); run(1); shot(n + "-mix-peek"); press(BACK); run(1.5f); settle(); shot(n + "-mix-playing");
    }
    @Test public void mixHifi() throws Exception { mixThemed(Scene.HIFI, "hifi"); }
    @Test public void mixDaylight() throws Exception { mixThemed(Scene.DAYLIGHT, "day"); }
    @Test public void mixMidnight() throws Exception { mixThemed(Scene.MIDNIGHT, "night"); }
    @Test public void empty() throws Exception { delete(music); start(true); shot("empty"); assertEquals("Look again", a.softWords()[1]); press(OK, LEFT, RIGHT, SR, KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_STAR); assertNull(a.page()); }
    @Test public void sound() {
        Levels.Bars b = new Levels.Bars(44100); byte[] last = null; for (int i = 0; i < 44100; i++) { byte[] r = b.add((float) (.5 * Math.sin(2 * Math.PI * 1000 * i / 44100))); if (r != null) last = r; } int top = 0; for (int i = 1; i < 22; i++) if ((last[i] & 255) > (last[top] & 255)) top = i; assertTrue("band " + top, top >= 11 && top <= 13); assertTrue((last[top] & 255) > 200); assertTrue((last[2] & 255) < 40);
        List<Album.Song> l = new ArrayList<Album.Song>(); for (int i : new int[]{5, 1, 1, 1, 2}) { Album.Song s = new Album.Song(); s.length = i * 60000; l.add(s); } assertEquals(1, Album.sideA(l)); assertEquals(1, Album.sideA(l.subList(0, 1)));
    }
}
