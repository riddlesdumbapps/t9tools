package com.t9tools.launchpad;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Icon;
import android.os.BatteryManager;
import android.os.Process;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.view.KeyEvent;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPackageManager;

/** Drives the real launcher with key events on a simulated 480x854 Android 14 screen. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w320dp-h569dp-port-hdpi-notouch-12key-dpad")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class LauncherTest {
    static final int OK = KeyEvent.KEYCODE_DPAD_CENTER, UP = KeyEvent.KEYCODE_DPAD_UP, DOWN = KeyEvent.KEYCODE_DPAD_DOWN,
        LEFT = KeyEvent.KEYCODE_DPAD_LEFT, RIGHT = KeyEvent.KEYCODE_DPAD_RIGHT, BACK = KeyEvent.KEYCODE_BACK,
        SL = KeyEvent.KEYCODE_SOFT_LEFT, SR = KeyEvent.KEYCODE_SOFT_RIGHT;
    ActivityController<HomeActivity> ctl;
    HomeActivity a;

    @Before public void phone() {
        String[][] apps = { { "com.android.camera2", "Camera", "FF607D8B" }, { "com.android.gallery3d", "Gallery", "FF4CAF50" },
            { "com.android.calculator2", "Calculator", "FF3F51B5" }, { "com.android.calendar", "Calendar", "FF2196F3" },
            { "com.android.deskclock", "Clock", "FF212121" }, { "com.android.music", "Music", "FFE91E63" }, { "org.example.bus", "Bus Times", "FFFF9800" },
            { "com.android.browser", "Browser", "FF009688" }, { "ca.riddlesdumbapps.dumbsnake", "Dumb Snake", "FF8BC34A" },
            { "com.android.mms", "Messaging", "FF03A9F4" }, { "org.example.eptt", "PTT", "FF795548" }, { "org.example.notes", "Notes", "FFFFC107" },
            { "org.example.duo", "Duolingo", "FF58CC02" }, { "org.example.zello", "Zello", "FFFF6D00" },
            { "org.example.nutrition", "Nutrition Buddy", "FF43A047" } };
        ShadowPackageManager pm = shadowOf(RuntimeEnvironment.getApplication().getPackageManager());
        for (String[] x : apps) {
            ComponentName c = new ComponentName(x[0], x[0] + ".Main");
            android.content.pm.PackageInfo pi = new android.content.pm.PackageInfo();
            pi.packageName = x[0];
            pi.applicationInfo = new android.content.pm.ApplicationInfo();
            pi.applicationInfo.packageName = x[0];
            pi.applicationInfo.name = x[1];
            pi.applicationInfo.nonLocalizedLabel = x[1];
            android.content.pm.ActivityInfo ai = new android.content.pm.ActivityInfo();
            ai.packageName = x[0]; ai.name = c.getClassName(); ai.nonLocalizedLabel = x[1]; ai.exported = true; ai.applicationInfo = pi.applicationInfo;
            pi.activities = new android.content.pm.ActivityInfo[] { ai };
            pi.activities = null; pm.installPackage(pi); pm.addOrUpdateActivity(ai);
            IntentFilter f = new IntentFilter(Intent.ACTION_MAIN);
            f.addCategory(Intent.CATEGORY_LAUNCHER); f.addCategory(Intent.CATEGORY_DEFAULT);
            if (x[1].equals("Gallery")) f.addCategory(Intent.CATEGORY_APP_GALLERY);
            if (x[1].equals("Music")) f.addCategory(Intent.CATEGORY_APP_MUSIC);
            if (x[1].equals("Calendar")) f.addCategory(Intent.CATEGORY_APP_CALENDAR);
            if (x[1].equals("Calculator")) f.addCategory(Intent.CATEGORY_APP_CALCULATOR);
            pm.addIntentFilterForActivity(c, f);
            android.graphics.drawable.Drawable d = icon((int) Long.parseLong(x[2], 16), x[1].charAt(0));
            if (x[1].equals("Zello")) d = new android.graphics.drawable.AdaptiveIconDrawable(new android.graphics.drawable.ColorDrawable(0xFFFF6D00), new android.graphics.drawable.InsetDrawable(logo(), 0.3f));
            pm.addActivityIcon(c, d);
        }
        SystemClock.setCurrentTimeMillis(1798288080000L);   // a fixed time for screenshots
        Intent bat = new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_LEVEL, 84).putExtra(BatteryManager.EXTRA_SCALE, 100);
        RuntimeEnvironment.getApplication().sendStickyBroadcast(bat);
        NoteService.live = null; NoteService.onChange = null; Ptt.reset();
    }
    static android.graphics.drawable.Drawable logo() {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setShape(android.graphics.drawable.GradientDrawable.OVAL); g.setStroke(14, 0xFFFFFFFF); g.setSize(96, 96);
        return g;
    }
    static BitmapDrawable icon(int color, char ch) {
        Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        android.graphics.Paint p = new android.graphics.Paint(1);
        p.setColor(color); c.drawRoundRect(4, 4, 92, 92, 20, 20, p);
        p.setColor(-1); p.setTextSize(64); p.setTextAlign(android.graphics.Paint.Align.CENTER); p.setFakeBoldText(true);
        c.drawText("" + ch, 48, 71, p);
        return new BitmapDrawable(RuntimeEnvironment.getApplication().getResources(), b);
    }

    void open(boolean setupDone) {
        if (setupDone) new Store(RuntimeEnvironment.getApplication()).flag("setup", true);
        ctl = Robolectric.buildActivity(HomeActivity.class).setup();
        a = ctl.get();
        a.onWindowFocusChanged(true);
        a.status.signal = 3; a.status.network = "LTE"; a.status.noSim = false; a.status.noService = false; a.status.wifi = 3; a.status.bluetooth = true;
        if (a.status.battery < 0) a.status.battery = 84;
        idle(10);
    }
    static void idle(long ms) { ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS); }
    void ev(int code, int action) {
        long t = SystemClock.uptimeMillis();
        a.dispatchKeyEvent(new KeyEvent(t, t, action, code, 0));
    }
    void press(int... codes) { for (int k : codes) { ev(k, 0); idle(40); ev(k, 1); idle(70); } }
    void hold(int code) { ev(code, 0); idle(700); ev(code, 1); idle(70); }
    void digits(String s) { for (char c : s.toCharArray()) press(KeyEvent.KEYCODE_0 + c - '0'); }
    void type(String s) { a.entry.setText(s); press(SR); }
    Intent started() { idle(20); return shadowOf(a).getNextStartedActivity(); }
    ListScreen list() { return (ListScreen) a.top(); }
    void choose(String label) {
        for (int i = 0; i < list().rows.size(); i++) if (list().rows.get(i).label.equals(label)) {
            while (list().sel != i) press(DOWN);
            press(OK); return;
        }
        fail("No row " + label + " in " + labels());
    }
    java.util.List<String> labels() { java.util.List<String> l = new java.util.ArrayList<>(); for (ListScreen.Row r : list().rows) l.add(r.label); return l; }
    Bitmap shot(String name) {
        if (a.store.theme().equals("modern")) { still(name); idle(300); }
        if (a.zoomed() >= 0) idle(400);            // let a folder finish opening
        return still(name);
    }
    Bitmap still(String name) {
        View v = a.getWindow().getDecorView();
        int w = Integer.getInteger("shot.w", 480), h = Integer.getInteger("shot.h", 854);
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File dir = new File(System.getProperty("shots", "out/shots")); dir.mkdirs();
        try (FileOutputStream o = new FileOutputStream(new File(dir, name + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        catch (java.io.IOException e) { throw new AssertionError(e); }
        return b;
    }

    NoteService service;
    int nid;
    void notesOn() {
        android.provider.Settings.Secure.putString(a.getContentResolver(), "enabled_notification_listeners", new ComponentName(a, NoteService.class).flattenToString());
        service = Robolectric.buildService(NoteService.class).create().get();
        service.onListenerConnected();
        idle(10);
    }
    PendingIntent pi(String action) { return PendingIntent.getBroadcast(a, ++nid, new Intent(action), PendingIntent.FLAG_MUTABLE); }
    void note(String pkg, String title, String text, int icon, int flags, Notification.Action... acts) {
        Notification.Builder b = new Notification.Builder(a, "c").setSmallIcon(Icon.createWithResource(a, icon)).setContentTitle(title).setContentText(text)
            .setContentIntent(pi("open." + title)).setWhen(System.currentTimeMillis() - 5 * 60000);
        for (Notification.Action x : acts) b.addAction(x);
        Notification n = b.build();
        n.flags |= flags;
        shadowOf(service).addActiveNotification(new StatusBarNotification(pkg, pkg, ++nid, null, 10000, 0, 0, n, Process.myUserHandle(), System.currentTimeMillis()));
        service.onNotificationPosted(null);
        idle(10);
    }
    void sampleNotes() {
        notesOn();
        RemoteInput in = new RemoteInput.Builder("r").setLabel("Reply").build();
        note("com.android.mms", "Sam", "Are you still coming by at six? I can pick up food on the way.", R.drawable.ic_message, Notification.FLAG_AUTO_CANCEL,
            new Notification.Action.Builder((Icon) null, "Reply", pi("reply")).addRemoteInput(in).build(),
            new Notification.Action.Builder((Icon) null, "Mark as read", pi("read")).build());
        note("com.android.calendar", "Dentist", "Tomorrow, 9:30 AM", R.drawable.ic_event, Notification.FLAG_AUTO_CANCEL);
        note("com.android.music", "Now playing", "Track 4", R.drawable.ic_music_note, Notification.FLAG_ONGOING_EVENT);
        idle(1100);                                // updates are read once a second where they are only counted
    }

    // ------------------------------------------------------------------ tests

    @Test public void setupFlow() {
        open(false);
        assertEquals("Welcome", list().title); shot("setup1-welcome");
        press(BACK); assertEquals("Welcome", list().title);
        press(OK); assertEquals("Theme", list().title); shot("setup2-theme");
        press(DOWN); assertEquals("dark", a.store.theme()); press(UP); assertEquals("minimal", a.store.theme());
        press(OK); assertTrue(a.top() instanceof LearnScreen); shot("setup3-learn");
        // X320: vendor code plus an echoed MENU, both orders
        ev(777, 0); ev(KeyEvent.KEYCODE_MENU, 0); idle(30); ev(777, 1); ev(KeyEvent.KEYCODE_MENU, 1); idle(500);
        assertEquals(777, a.store.softCode(SoftKeys.LEFT));
        ev(777, 0); ev(777, 1); idle(500);
        assertEquals("same key twice is refused", 0, a.store.softCode(SoftKeys.RIGHT));
        ev(KeyEvent.KEYCODE_MENU, 0); ev(778, 0); idle(30); ev(KeyEvent.KEYCODE_MENU, 1); ev(778, 1); idle(500);
        assertEquals(778, a.store.softCode(SoftKeys.RIGHT));
        press(OK);
        assertEquals("Softkeys", list().title); shot("setup4-softkeys");
        ctl.newIntent(new Intent(Intent.ACTION_MAIN)); assertEquals("Home key keeps your place", "Softkeys", list().title);
        choose("Left softkey"); choose("More actions"); choose("Flashlight");
        assertEquals("Softkeys", list().title); assertEquals("act|flash|", a.store.soft(0).toString());
        choose("Next"); assertEquals("Home screen tiles", list().title); shot("setup5-tiles");
        choose("Tile 1"); choose("App"); choose("Notes");
        assertEquals("Home screen tiles", list().title); assertEquals("Notes", a.actions.name(a.store.tile(0)));
        choose("Next"); shot("setup6-keys");
        press(KeyEvent.KEYCODE_9); assertEquals("Hold 9", list().current().label);
        while (list().sel != 0) press(UP);
        press(OK); assertEquals("Permissions", list().title); shot("setup7-access");
        choose("Finish"); assertEquals("You're all set", list().title); shot("setup8-tips"); press(OK);
        assertTrue(a.top() instanceof HomeScreen); assertTrue(a.store.flag("setup")); assertEquals(1, a.stack.size());
        // learned codes now drive the softkeys, once per press
        ev(778, 0); ev(KeyEvent.KEYCODE_MENU, 0); idle(50); ev(778, 1); ev(KeyEvent.KEYCODE_MENU, 1); idle(500);
        assertTrue(a.top() instanceof AppsScreen); assertEquals(2, a.stack.size());
    }

    @Test public void homeInEveryTheme() {
        open(true); sampleNotes();
        for (String t : Theme.ALL) { a.setThemeId(t); shot("home-" + t); }
        a.setThemeId("minimal"); a.store.put("text", "1.15");  a.reload(); shot("home-large-simple");
        a.store.tile(4, null); a.home(); shot("home-empty-tile");
    }

    @Test public void dpadAndHolds() {
        open(true);
        HomeScreen h = (HomeScreen) a.top();
        assertEquals(4, h.sel);
        press(UP, LEFT); assertEquals(0, h.sel); press(LEFT); assertEquals(2, h.sel); press(UP); assertEquals(8, h.sel);
        press(OK); assertEquals(android.provider.Settings.ACTION_SETTINGS, started().getAction());
        hold(KeyEvent.KEYCODE_7); assertEquals("com.android.gallery3d", started().getComponent().getPackageName());
        a.store.key(5, Slot.app("com.android.calculator2/.Main"));
        hold(KeyEvent.KEYCODE_5); assertEquals("com.android.calculator2", started().getComponent().getPackageName());
        assertNull("release after a hold does nothing", started()); assertEquals(1, a.stack.size());
        hold(KeyEvent.KEYCODE_STAR); assertEquals("Hold *", list().title);   // unset: offers to set it
        choose("Action"); choose("All Apps"); assertTrue(a.top() instanceof HomeScreen);
        hold(KeyEvent.KEYCODE_STAR); assertTrue(a.top() instanceof AppsScreen); press(BACK);
        // move tile 9 to 8
        hold(OK); shot("tile-options"); choose("Move"); press(LEFT); press(OK);
        assertEquals("system", a.store.tile(7).arg); assertEquals(Slot.FOLDER, a.store.tile(8).type);
        hold(OK); choose("Remove from tile"); assertNull(a.store.tile(7));
        press(OK); assertEquals("Tile 8", list().title); shot("picker");
        choose("Folder"); choose("New folder"); shot("ask"); a.dispatchKeyEvent(new KeyEvent(0, 0, 0, SL, 0)); a.dispatchKeyEvent(new KeyEvent(0, 0, 1, SL, 0));
        assertNull(a.entry);
        choose("New folder"); a.entry.setText("Ab"); a.entry.setSelection(2); press(BACK); assertEquals("Back deletes a letter", "A", a.entry.getText().toString());
        press(BACK); assertNotNull(a.entry); press(BACK); assertNull("Back on an empty box closes it", a.entry);
        choose("New folder"); a.entry.setText("Games"); press(OK);
        assertTrue(a.top() instanceof HomeScreen); assertEquals("Games", a.actions.name(a.store.tile(7)));
        press(OK); assertTrue(a.top() instanceof FolderScreen); shot("folder-empty");
        press(BACK); assertTrue(a.top() instanceof HomeScreen); press(BACK); assertEquals(1, a.stack.size());
    }

    @Test public void softkeysDefault() {
        open(true);
        press(SR); assertTrue(a.top() instanceof AppsScreen); assertEquals("Grid", a.top().softLabel(2)); press(DOWN, DOWN); String at = list().current().label;
        press(SR); assertTrue(((AppsScreen) a.top()).grid()); assertEquals("List", a.top().softLabel(2)); assertEquals("same app stays selected", at, list().current().label); press(SR); assertFalse(((AppsScreen) a.top()).grid()); press(BACK); assertTrue(a.top() instanceof HomeScreen);
        press(SL); assertTrue(a.top() instanceof NotesScreen); shot("notes-no-access"); press(BACK); idle(500);
        press(KeyEvent.KEYCODE_MENU); idle(300); assertTrue("MENU alone is the left softkey", a.top() instanceof NotesScreen);
    }

    @Test public void allAppsAndSearch() {
        open(true); press(SR); shot("apps");
        assertEquals("Browser", labels().get(0)); assertEquals(16, labels().size());
        digits("287"); assertEquals("[Bus Times]", labels().toString()); shot("apps-search");
        press(BACK, BACK, BACK); assertEquals(16, labels().size());
        digits("7625"); assertEquals("later words match", "[Dumb Snake]", labels().toString());
        press(SL); shot("app-options"); choose("Set as quick launch"); press(KeyEvent.KEYCODE_7);
        assertEquals("ca.riddlesdumbapps.dumbsnake/.Main", a.store.key(7).arg);
        press(SL); choose("Hide from All Apps"); press(BACK, BACK, BACK, BACK); assertFalse(labels().contains("Dumb Snake")); assertEquals(15, labels().size());
    }

    /** All Apps as a list and as a grid, in every size, set from its own menu or from settings. */
    @Test public void allAppsLooks() {
        open(true); sampleNotes();
        a.actions.run(Slot.action("launchpad")); choose("All Apps");
        assertEquals("\u2039 List \u203A", list().rows.get(0).value); assertEquals("\u2039 Large \u203A", list().rows.get(1).value); shot("look-list");
        press(DOWN, RIGHT); assertEquals("huge", a.store.get("appslist", "")); press(RIGHT); assertEquals("small", a.store.get("appslist", "")); press(LEFT, UP, OK);
        assertEquals("grid", a.store.get("appsview", "")); assertEquals("each view has its own size", "\u2039 Medium \u203A", list().rows.get(1).value);
        press(DOWN, LEFT); assertEquals("small", a.store.get("appsgrid", "")); assertEquals("huge", a.store.get("appslist", "")); press(UP);
        press(DOWN); assertEquals("the preview can't be selected", 1, list().sel); press(DOWN); assertEquals(0, list().sel); shot("look-grid");
        press(SR); assertTrue("nothing there", a.top() instanceof AppsLook); press(BACK); assertEquals("Launchpad settings", list().title); assertEquals("Grid, small", list().current().value);
        String[] sizes = { "small", "medium", "large", "huge" }; int[] cols = { 3, 3, 2, 2 }, pages = { 12, 9, 6, 4 };
        for (String t : Theme.ALL) for (int i = 0; i < 4; i++) {
            a.home(); a.setThemeId(t); a.store.put("appslist", sizes[i]); a.store.put("appsgrid", sizes[i]);
            a.store.put("appsview", "list"); press(SR); press(DOWN); shot("look-list-" + t + "-" + i);
            assertTrue(list().seen > 3); press(RIGHT); assertTrue(list().sel > 1 && list().sel <= list().seen);
            while (list().sel != 15) press(DOWN); shot("look-end-" + t + "-" + i);
            a.home(); a.store.put("appsview", "grid"); press(SR); press(RIGHT); assertEquals(1, list().sel); shot("look-grid-" + t + "-" + i);
            press(DOWN); assertEquals(1 + cols[i], list().sel);
            while (list().sel < 15) press(RIGHT); shot("look-last-" + t + "-" + i); press(RIGHT); assertEquals(0, list().sel); press(LEFT); assertEquals(15, list().sel);
        }
        // the grid can be searched, opened and changed like the list
        a.home(); a.setThemeId("minimal"); a.store.put("appsgrid", "medium"); press(SR); digits("287"); assertEquals("[Bus Times]", labels().toString()); shot("look-grid-search");
        press(OK); assertEquals("org.example.bus", started().getComponent().getPackageName());
        press(SL); assertEquals("Bus Times", list().title); shot("look-options"); choose("View and size"); assertEquals("All Apps", list().title); assertTrue(a.top() instanceof AppsLook);
        press(OK, BACK); assertTrue(a.top() instanceof AppsScreen); assertFalse(((AppsScreen) a.top()).grid());
        digits("999"); shot("look-none"); a.store.put("appsview", "grid"); a.refreshAll(); press(UP, DOWN, LEFT, RIGHT, SL); assertTrue(a.top() instanceof AppsScreen); shot("look-grid-none");
        // choosing an app for something is always done from the list
        a.home(); hold(KeyEvent.KEYCODE_STAR); choose("App"); assertFalse(((AppsScreen) a.top()).grid()); shot("look-choose");
        String file = Backup.write(a.store); a.store.put("appsview", "list"); a.store.put("appsgrid", "small");
        try { Backup.read(a.store, file); } catch (Backup.Bad e) { throw new AssertionError(e); }
        assertEquals("Grid, medium", AppsLook.name(a.store));
    }

    /** Larger names are never cut: they take two lines, and shrink only if that is still not enough. */
    @Test public void enlargedNamesFit() {
        open(true);
        for (String t : Theme.ALL) for (float big : new float[] { 1, 1.15f }) for (String n : new String[] { "Authenticator", "Nutrition Buddy", "Google Play Store", "Configuration", "Phone" }) {
            Ui ui = new Ui(a); ui.t = new Theme(a, t); ui.w = 480; ui.u = 2; ui.big = big;
            for (float s : new float[] { 18.75f, 22.5f, 28.5f }) {
                Ui.Fit f = ui.fit(n, s, 15, 290);
                assertTrue(f.lines.length <= 2 && f.size <= s && f.size >= 15);
                for (String l : f.lines) assertTrue(t + " " + l + " " + s, ui.width(l, f.size, false) <= 290);
            }
        }
    }

    @Test public void oldPcFoldersOpenAndClose() {
        open(true); a.store.put("notetext", "off"); sampleNotes(); a.setThemeId("oldpc");      // the line that scrolls has its own test
        HomeScreen h = (HomeScreen) a.top(); h.sel = 7;
        a.store.tile(1, Slot.app("org.example.zello/.Main"));
        Bitmap before = still("pc-0"); String minute = a.time();
        ev(OK, 0); ev(OK, 1);
        assertTrue(a.top() instanceof FolderScreen);
        float last = -1;
        for (int i = 1; i <= 4; i++) { float z = a.zoomed(); assertTrue(z > last && z < 1); last = z; still("pc-" + i); idle(50); }
        idle(100); assertEquals(-1, a.zoomed(), 0); still("pc-5");
        press(DOWN); shot("pc-list-off"); press(SL); shot("pc-folder-list"); press(SL);
        ev(BACK, 0); ev(BACK, 1); assertTrue(a.top() instanceof HomeScreen);
        assertTrue(a.zoomed() > 0.9f); idle(80); assertTrue(a.zoomed() < 0.5f); still("pc-close");
        ev(RIGHT, 0); ev(RIGHT, 1); assertEquals("keys work while it closes", 8, h.sel); press(LEFT);
        idle(200); assertTrue("back where it started", nearly(before, still("pc-6")) || !minute.equals(a.time()));
        press(OK); a.home(); assertTrue(a.zoomed() >= 0); idle(300);
        press(SR); assertTrue(a.top() instanceof AppsScreen); assertEquals("only folders zoom", -1, a.zoomed(), 0); shot("pc-apps");
        press(BACK); press(SL); shot("pc-notes"); press(BACK);
        hold(KeyEvent.KEYCODE_POUND); shot("pc-settings"); a.home(); idle(300);
        digits("604"); shot("pc-dial"); press(BACK, BACK, BACK); a.toast("Added to Tools"); shot("pc-toast");
        a.ask("Folder name", "Games", false, s -> { }); shot("pc-ask");
        for (String t : new String[] { "minimal", "dark", "nostalgic" }) { a.home(); a.setThemeId(t); h.sel = 7; press(OK); assertEquals(-1, a.zoomed(), 0); }
    }

    /** Stands in for the phone's Download folder. */
    public static class FakeDownloads extends android.content.ContentProvider {
        static final java.util.List<android.content.ContentValues> FILES = new java.util.ArrayList<>();
        static File file(long id) { return new File(RuntimeEnvironment.getApplication().getCacheDir(), "dl" + id); }
        @Override public boolean onCreate() { return true; }
        @Override public android.net.Uri insert(android.net.Uri u, android.content.ContentValues v) { FILES.add(v); return android.content.ContentUris.withAppendedId(u, FILES.size()); }
        @Override public android.database.Cursor query(android.net.Uri u, String[] cols, String s, String[] args, String o) {
            android.database.MatrixCursor c = new android.database.MatrixCursor(cols);
            for (int i = FILES.size(); i > 0; i--) c.addRow(new Object[] { (long) i, FILES.get(i - 1).getAsString("_display_name"), System.currentTimeMillis() / 1000 });
            return c;
        }
        @Override public android.os.ParcelFileDescriptor openFile(android.net.Uri u, String mode) throws java.io.FileNotFoundException {
            return android.os.ParcelFileDescriptor.open(file(android.content.ContentUris.parseId(u)), mode.startsWith("w") ? android.os.ParcelFileDescriptor.MODE_WRITE_ONLY | android.os.ParcelFileDescriptor.MODE_CREATE | android.os.ParcelFileDescriptor.MODE_TRUNCATE : android.os.ParcelFileDescriptor.MODE_READ_ONLY);
        }
        @Override public String getType(android.net.Uri u) { return null; }
        @Override public int delete(android.net.Uri u, String s, String[] a) { return 0; }
        @Override public int update(android.net.Uri u, android.content.ContentValues v, String s, String[] a) { return 0; }
    }

    static java.util.Map<String, Object> settingsOf(Store s) { java.util.Map<String, Object> m = new java.util.TreeMap<>(s.p.getAll()); m.keySet().removeIf(k -> k.startsWith("asked_")); return m; }

    @Test public void backupAndRestore() throws Exception {
        FakeDownloads.FILES.clear();
        Robolectric.buildContentProvider(FakeDownloads.class).create("media");
        open(true); a.setThemeId("oldpc");
        a.store.key(4, new Slot(Slot.CALL, "604-555-0111", "Mom \u2665")); a.store.softCode(0, 777); a.store.hide("org.example.zello/.Main", true); a.store.put("glance", "alarm"); a.store.put("sounds", "soft");
        Store.Folder f = a.store.newFolder("Games"); f.items.add(Slot.app("ca.riddlesdumbapps.dumbsnake/.Main")); f.list = true; a.store.save(f);
        a.store.tile(0, Slot.folder(f.id)); a.store.quick(java.util.Arrays.asList("flash", "wifi"));
        java.util.Map<String, Object> before = settingsOf(a.store);
        hold(KeyEvent.KEYCODE_POUND); choose("Backup and restore"); shot("backup-empty"); choose("Back up now");
        assertEquals(1, FakeDownloads.FILES.size()); assertTrue(FakeDownloads.FILES.get(0).getAsString("_display_name").matches("Launchpad \\d{4}-\\d\\d-\\d\\d \\d\\d\\.\\d\\d\\.json"));
        assertEquals("Download/Launchpad", FakeDownloads.FILES.get(0).getAsString("relative_path"));
        assertEquals("[Back up now, Restore, " + labels().get(2) + ", Choose a file]", labels().toString()); idle(2500); shot("backup");
        String file = Backup.load(a, android.net.Uri.parse("content://media/external/downloads/1"));
        assertFalse("nothing about permissions", file.contains("asked_"));

        // a reset, then restoring from the first page of setup
        a.store.p.edit().clear().commit(); Setup.defaults(a); a.home(); a.reload(); a.push(Setup.welcome(a));
        choose("Restore a backup"); choose(labels().get(2)); shot("backup-ask"); choose("Restore");
        assertEquals("only the permissions are left", "Permissions", list().title); choose("Finish"); a.home(); idle(2500);
        assertEquals(before, settingsOf(a.store)); assertEquals("oldpc", a.store.theme()); shot("backup-restored");
        assertEquals("the next folder gets a new number", "3", a.store.newFolder("x").id);

        // another phone keeps its own softkeys
        a.store.softCode(0, 901); Backup.read(a.store, file.replace("\"phone\": \"", "\"phone\": \"X")); assertEquals(901, a.store.softCode(0));
        // odd files
        java.util.Map<String, Object> now = settingsOf(a.store);
        for (String bad : new String[] { "", "hello", "[]", "{}", "{\"app\":\"Launchpad\"}", "{\"app\":\"Launchpad\",\"version\":99,\"settings\":{}}" }) {
            try { Backup.read(a.store, bad); fail(bad); } catch (Backup.Bad e) { assertEquals(now, settingsOf(a.store)); }
        }
        Backup.read(a.store, "{\"app\":\"Launchpad\",\"version\":1,\"settings\":{\"text\":\"huge\",\"hold\":7,\"theme\":\"pink\",\"folder_1\":\"{\",\"folder_x\":\"{}\",\"folders\":\"9\",\"hidden\":\"a\",\"tile0\":\"act|apps|\",\"junk\":\"1\"}}");
        a.restored(); assertEquals("minimal", a.store.theme()); assertEquals("apps", a.store.tile(0).arg); assertFalse(a.store.p.contains("junk")); assertEquals(500, a.store.holdMs()); shot("backup-odd");

        a.pickBackup(); Intent i = shadowOf(a).getNextStartedActivityForResult().intent; assertEquals(Intent.ACTION_OPEN_DOCUMENT, i.getAction());
        a.onActivityResult(4, -1, new Intent().setData(android.net.Uri.parse("content://media/external/downloads/1"))); choose("Restore"); assertEquals("oldpc", a.store.theme());
    }

    @Test public void themeSounds() {
        open(true); a.setThemeId("nostalgic"); press(DOWN); assertEquals("off at first", "", a.sounds.last);
        hold(KeyEvent.KEYCODE_POUND); while (!list().current().label.equals("Theme sounds")) press(DOWN);
        press(OK); assertEquals("Soft", list().current().value); press(OK); assertEquals("Normal", list().current().value); shot("sounds");
        press(UP); assertEquals("beep", a.sounds.last); a.home(); press(KeyEvent.KEYCODE_5); assertEquals("key_5", a.sounds.last); press(KeyEvent.KEYCODE_STAR); assertEquals("key_star", a.sounds.last); a.home();
        a.setThemeId("oldpc"); press(UP); assertEquals("tick", a.sounds.last); ((HomeScreen) a.top()).sel = 7; press(OK); assertEquals("open", a.sounds.last);
        press(BACK); assertEquals("close", a.sounds.last); press(SR); assertEquals("click", a.sounds.last); a.toast("Hi"); assertEquals("pop", a.sounds.last);
        a.sounds.last = ""; a.getSystemService(android.media.AudioManager.class).setRingerMode(android.media.AudioManager.RINGER_MODE_VIBRATE); press(DOWN); assertEquals("quiet on vibrate", "", a.sounds.last);
        a.getSystemService(android.media.AudioManager.class).setRingerMode(android.media.AudioManager.RINGER_MODE_NORMAL);
        for (String t : new String[] { "minimal", "dark" }) { a.setThemeId(t); press(DOWN, UP); assertEquals("", a.sounds.last); }
    }

    public static class FakeCalendar extends FakeContacts {
        @Override public android.database.Cursor query(android.net.Uri u, String[] cols, String s, String[] args, String o) {
            android.database.MatrixCursor c = new android.database.MatrixCursor(cols);
            long now = System.currentTimeMillis(), h = 3600000;
            c.addRow(new Object[] { "Cancelled", now + h, now + 2 * h, 0, 2, 0 });
            c.addRow(new Object[] { "Declined", now + h, now + 2 * h, 0, 1, 2 });
            c.addRow(new Object[] { "Lunch with Sam at the harbour", now + 2 * h, now + 3 * h, 0, 1, 1 });
            return c;
        }
    }
    @Test public void glanceLine() throws Exception {
        long now = System.currentTimeMillis(), h = 3600000, real = now, today;
        java.util.Calendar noon = java.util.Calendar.getInstance(); noon.set(java.util.Calendar.HOUR_OF_DAY, 12); noon.set(java.util.Calendar.MINUTE, 0); noon.set(java.util.Calendar.SECOND, 0); noon.set(java.util.Calendar.MILLISECOND, 0);
        now = noon.getTimeInMillis(); today = now - 12 * h;
        Glance.Event past = new Glance.Event("past", now - 3 * h, now - 2 * h, false), day = new Glance.Event("day", today, today + 24 * h, true), soon = new Glance.Event("soon", now + h, now + 2 * h, false);
        assertEquals("soon", Glance.next(java.util.Arrays.asList(past, day, soon), now).title); assertEquals("day", Glance.next(java.util.Arrays.asList(past, day), now).title); assertNull(Glance.next(java.util.Arrays.asList(past), now));
        assertEquals("a trip that began before counts as today", today, Glance.next(java.util.Arrays.asList(new Glance.Event("trip", today - 48 * h, today + 48 * h, true)), now).begin);
        assertEquals("starting now still shows", "x", Glance.next(java.util.Arrays.asList(new Glance.Event("x", now - 60000, now + h, false)), now).title);

        now = real; open(true); assertNull("off at first", a.glance.line());
        hold(KeyEvent.KEYCODE_POUND); choose("Glance line"); shot("glance"); choose("Next alarm"); assertEquals("Launchpad settings", list().title);
        a.home(); assertNull(a.glance.line());
        a.status.alarmAt = today + 36 * h; assertTrue(a.glance.line().text, a.glance.line().text.startsWith("Tomorrow ")); a.status.alarmAt = now + 3 * h;
        for (String t : Theme.ALL) { a.setThemeId(t); shot("glance-alarm-" + t); }
        a.setThemeId("minimal"); Robolectric.buildContentProvider(FakeCalendar.class).create("com.android.calendar");
        a.push(SettingsScreens.main(a)); choose("Glance line"); choose("Whichever is first"); assertEquals("asks for the calendar", android.Manifest.permission.READ_CALENDAR, shadowOf(a).getLastRequestedPermission().requestedPermissions[0]);
        shot("glance-allow"); assertEquals("Allow calendar", labels().get(4)); assertEquals("the alarm still works", R.drawable.ic_alarm, a.glance.line().icon);
        grant(android.Manifest.permission.READ_CALENDAR); a.onRequestPermissionsResult(2, new String[] { android.Manifest.permission.READ_CALENDAR }, new int[] { 0 });
        for (int i = 0; i < 100 && a.glance.line().icon != R.drawable.ic_event; i++) { Thread.sleep(20); idle(5); }
        assertTrue(a.glance.line().text, a.glance.line().text.endsWith("Lunch with Sam at the harbour")); assertEquals(4, labels().size());
        a.home(); sampleNotes(); for (String t : Theme.ALL) { a.setThemeId(t); shot("glance-event-" + t); }
        a.status.alarmAt = now + h; assertEquals(R.drawable.ic_alarm, a.glance.line().icon); a.store.put("glance", "event"); assertEquals(R.drawable.ic_event, a.glance.line().icon);
    }

    @Test public void modern() {
        open(true); sampleNotes(); a.setThemeId("modern"); shot("mod-home"); assertFalse(a.moving());
        Slot was = a.store.soft(SoftKeys.LEFT); String key = "text"; a.store.put("soft0", "act|launchpad|"); a.reload(); shot("keys-long"); a.store.put(key, "1.15"); a.reload(); shot("keys-long-large"); a.store.put("soft0", was.toString()); a.reload(); shot("keys-large"); a.store.put(key, "1"); a.reload();
        HomeScreen h = (HomeScreen) a.top();
        press(DOWN); assertEquals(7, h.sel); still("mod-glide0"); idle(50); assertTrue(a.moving()); still("mod-glide1"); idle(200); still("mod-glide2"); assertFalse(a.moving());
        ev(OK, 0); ev(OK, 1); for (int i = 0; i < 4; i++) { idle(45); still("mod-open" + i); assertTrue(a.moving()); } shot("mod-folder"); assertFalse(a.moving());
        press(SL); shot("mod-folder-list"); press(SL); ev(BACK, 0); ev(BACK, 1); idle(90); still("mod-close"); assertTrue(a.top() instanceof HomeScreen); shot("mod-back");
        press(SR); shot("mod-apps"); digits("2"); shot("mod-search"); press(BACK, BACK);
        press(SL); shot("mod-notes"); press(SL); shot("mod-note"); a.home();
        a.actions.run(Slot.action("quick")); shot("mod-quick"); a.home(); digits("604"); shot("mod-dial"); a.home(); a.toast("Added to Tools"); shot("mod-toast"); idle(2500);
        a.ask("Folder name", "Games", false, s -> { }); shot("mod-ask"); press(SL);
        hold(KeyEvent.KEYCODE_POUND); shot("mod-settings"); assertTrue(labels().contains("Modern colour"));
        choose("Modern background"); assertEquals("light", a.store.get("modlight", "auto")); choose("Modern background"); shot("mod-settings-dark");
        choose("Modern colour"); assertEquals("From wallpaper", list().current().label); press(DOWN); assertEquals("blue", a.store.get("modcolor", "")); shot("mod-colors"); press(BACK); assertEquals("back undoes it", "wallpaper", a.store.get("modcolor", ""));
        a.home(); a.store.put("glance", "alarm"); a.status.alarmAt = System.currentTimeMillis() + 3600000;
        for (String c : Modern.COLORS) for (String l : new String[] { "light", "dark" }) { a.store.put("modcolor", c); a.store.put("modlight", l); a.reload(); shot("mod-" + c + "-" + l); }
        a.store.put("icons", "own"); a.reload(); assertEquals("Modern keeps its matching icons", "simple", a.store.get(a.iconsKey(), "simple")); shot("mod-icons-kept"); a.store.put("modicons", "own"); a.reload(); shot("mod-own-icons"); a.store.put("modicons", "simple"); a.setThemeId("minimal"); press(SR); choose("Launchpad settings"); assertFalse(labels().contains("Modern colour"));
    }
    /** Pictures to try as wallpapers: 0 sunset over hills, wide; 1 forest; 2 a city at night; 3 grey fog. */
    static Bitmap scene(int kind) {
        int w = kind == 0 ? 1600 : 900, h = kind == 0 ? 1000 : 1400;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        android.graphics.Paint p = new android.graphics.Paint(1);
        java.util.Random r = new java.util.Random(4);
        int[][] sky = { { 0xFF2B2A5C, 0xFF9A3F6B, 0xFFF08A4B, 0xFFFFD27A }, { 0xFFDDEBB8, 0xFF7FB069, 0xFF2F6B3A }, { 0xFF060A1C, 0xFF101C44, 0xFF23386E }, { 0xFFE4E4E4, 0xFFAAAAAA, 0xFF777777 } };
        p.setShader(new android.graphics.LinearGradient(0, 0, 0, h, sky[kind], null, android.graphics.Shader.TileMode.CLAMP)); c.drawRect(0, 0, w, h, p); p.setShader(null);
        if (kind == 0) { p.setColor(0xFFFFF0C0); c.drawCircle(w * .52f, h * .62f, 70, p); }
        for (int layer = 0; layer < 3 && kind != 2; layer++) {
            android.graphics.Path s = new android.graphics.Path(); s.moveTo(0, h);
            for (int x = 0; x <= w; x += 20) s.lineTo(x, h * (.66f + layer * .1f) + (float) (Math.sin(x / 170.0 + layer * 2) * 60 + Math.sin(x / 61.0 + layer) * 22));
            s.lineTo(w, h); s.close(); p.setColor(new int[][] { { 0xFF8A3B62, 0xFF54285A, 0xFF24163A }, { 0xFF4C8C4A, 0xFF2C6034, 0xFF153A20 }, { 0 }, { 0xFF999999, 0xFF707070, 0xFF484848 } }[kind][layer]); c.drawPath(s, p);
        }
        if (kind == 1) for (int i = 0; i < 40; i++) { p.setColor(0x40F4FFC8); c.drawCircle(r.nextInt(w), r.nextInt(h * 2 / 3), 12 + r.nextInt(46), p); }
        if (kind == 2) for (int x = 0; x < w; x += 90) { int top = h - 300 - r.nextInt(600); p.setColor(0xFF0B1024); c.drawRect(x, top, x + 84, h, p); for (int y = top + 20; y < h; y += 34) for (int k = 0; k < 3; k++) if (r.nextInt(3) > 0) { p.setColor(r.nextInt(4) == 0 ? 0xFF7FD4FF : 0xFFFFC766); c.drawRect(x + 12 + k * 24, y, x + 26 + k * 24, y + 16, p); } }
        return b;
    }
    void picture(int kind) throws Exception {
        try (FileOutputStream o = new FileOutputStream(FakeDownloads.file(50 + kind))) { scene(kind).compress(Bitmap.CompressFormat.JPEG, 90, o); }
        a.push(SettingsScreens.paper(a)); choose("Choose a picture");
        Intent i = shadowOf(a).getNextStartedActivityForResult().intent; assertEquals(Intent.ACTION_GET_CONTENT, i.getAction()); assertEquals("image/*", i.getType());
        a.onActivityResult(6, -1, new Intent().setData(android.net.Uri.parse("content://media/external/downloads/" + (50 + kind))));
        for (int n = 0; n < 200 && !(a.top() instanceof GlassScreen); n++) { Thread.sleep(20); idle(5); }
        assertTrue(a.top() instanceof GlassScreen);
    }
    static double hue(int p) { return Math.floorMod(Math.round(Math.toDegrees(Modern.lch(p)[2])), 360); }
    /** Draws twice over a dirty canvas, as a phone that keeps the last frame does. Nothing of it may be left. */
    void noTrails() {
        android.view.View v = ((android.view.ViewGroup) ((android.view.ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0)).getChildAt(0); android.graphics.Bitmap clean = android.graphics.Bitmap.createBitmap(v.getWidth(), v.getHeight(), android.graphics.Bitmap.Config.ARGB_8888), dirty = clean.copy(clean.getConfig(), true);
        v.draw(new android.graphics.Canvas(clean)); dirty.eraseColor(0xFFFF00FF); v.draw(new android.graphics.Canvas(dirty));
        assertTrue("the last frame shows through", clean.sameAs(dirty));
    }
    boolean phonePaper() { return (a.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) != 0; }
    @Test public void modernWallpaper() throws Exception {
        Robolectric.buildContentProvider(FakeDownloads.class).create("media");
        open(true); shot("paper-size"); a.setThemeId("modern"); sampleNotes(); a.store.put("modcolor", "rose"); a.reload();
        String[] name = { "sunset", "forest", "night", "fog" };
        for (int k = 0; k < 4; k++) {
            picture(k); if (k == 0) shot("glass-page");
            assertEquals("its colours come along", "wallpaper", a.store.get("modcolor", ""));
            double u = hue(a.getTheme() == null ? 0 : new Theme(a, "modern").m.primary);
            if (k == 0) assertTrue("sunset is red to orange: " + u, u < 80 || u > 330); if (k == 1) assertTrue("forest is green: " + u, u > 100 && u < 170); if (k == 2) assertTrue("night is blue: " + u, u > 230 && u < 300);
            press(OK); a.home(); shot("paper-" + name[k]); a.store.put("modlight", "dark"); a.reload(); shot("paper-" + name[k] + "-dark"); a.store.put("modlight", "auto");
            for (String g : new String[] { "0", "10", "20", "80", "100" }) { a.store.put("modglass", g); a.reload(); shot("paper-" + name[k] + "-" + g); }
            a.store.put("modblurring", "0"); a.store.put("modglass", "0"); a.reload(); shot("paper-" + name[k] + "-clear"); a.store.put("modblurring", "20"); a.store.put("modglass", "30"); for (int q = 0; q <= 100; q += 10) { a.store.put("modblurring", "" + q); a.reload(); shot("blur-" + name[k] + "-" + q); } a.store.put("modblurring", "20"); a.store.put("modglass", "50"); a.reload();
        }
        assertFalse(phonePaper()); picture(0);
        assertEquals("[Opacity, Blur]", glass().toString()); press(LEFT); assertEquals("40", a.store.get("modglass", "")); press(RIGHT, RIGHT); assertEquals("60", a.store.get("modglass", ""));
        for (int i = 0; i < 8; i++) press(RIGHT); assertEquals("100", a.store.get("modglass", "")); press(DOWN, RIGHT); assertEquals("30", a.store.get("modblurring", "")); for (int i = 0; i < 9; i++) press(RIGHT); assertEquals(100, Paper.blur(a.store)); for (int i = 0; i < 12; i++) press(LEFT); assertEquals(0, Paper.blur(a.store)); press(RIGHT, RIGHT, RIGHT, RIGHT, RIGHT);
        a.store.p.edit().remove("modblurring").commit(); a.store.put("modblur", "2"); assertEquals("the 0.5.0 choice carries over", 50, Paper.blur(a.store)); a.refreshAll(); press(UP); for (int i = 0; i < 6; i++) press(LEFT); press(DOWN); shot("glass-strong"); press(OK); shot("paper-page"); a.home();
        ((HomeScreen) a.top()).sel = 7; press(OK); shot("paper-folder"); a.home(); idle(400);
        // the phone's own: shown by Android, not blurred by us
        a.push(SettingsScreens.paper(a)); choose("Phone's wallpaper"); assertTrue(phonePaper()); assertEquals("[Opacity]", glass().toString()); shot("glass-phone"); assertEquals("see-through from the start, or old frames stay", android.graphics.PixelFormat.TRANSLUCENT, a.getWindow().getAttributes().format); noTrails(); press(OK); choose("None"); assertFalse(phonePaper()); assertEquals("none", a.store.get("modpaper", ""));
        choose("Phone's wallpaper"); a.setThemeId("dark"); assertFalse("only in Modern", phonePaper()); a.home(); a.setThemeId("modern");
        // a backup made with a picture, restored where there is none
        a.store.put("modpaper", "own"); new File(a.getFilesDir(), "wallpaper.jpg").delete(); a.reload(); assertEquals("none", Paper.mode(a, a.store)); shot("paper-missing");
        a.pickPaper(); shadowOf(a).getNextStartedActivityForResult(); a.onActivityResult(6, -1, new Intent().setData(android.net.Uri.parse("content://media/external/downloads/99")));
        Thread.sleep(200); idle(20); assertTrue(a.top() instanceof HomeScreen); shot("paper-bad");
    }
    /** The ten that come with the theme: each opens, lends its colour, survives a backup and leaves the person's own picture alone. */
    @Test public void modernGallery() throws Exception {
        open(true); a.setThemeId("modern"); sampleNotes(); shot("gal-size");
        a.push(SettingsScreens.paper(a)); choose("Wallpapers"); shot("gallery"); GalleryScreen g = (GalleryScreen) a.top();
        press(LEFT); assertEquals("wraps", 9, g.sel); shot("gallery-end"); press(DOWN); assertEquals(9, g.sel); press(RIGHT); assertEquals(0, g.sel); press(UP); assertEquals(0, g.sel);
        press(DOWN, DOWN, RIGHT, DOWN); assertEquals("short last row", 9, g.sel); press(RIGHT);
        java.util.Set<Integer> hues = new java.util.HashSet<>(); File mine = new File(a.getFilesDir(), "wallpaper.jpg"); long was = mine.lastModified();
        for (int i = 0; i < 10; i++) {
            assertEquals(i, g.sel); press(OK); assertTrue(a.top() instanceof GlassScreen); assertEquals("own", Paper.mode(a, a.store)); assertEquals(Paper.PICS[i], Paper.pic(a.store));
            press(OK); assertSame(g, a.top()); if (i == 4) shot("gallery-used"); hues.add((int) hue(Paper.seed(a, a.store)) / 30);
            Screen top = a.stack.remove(2), mid = a.stack.remove(1); a.refreshAll(); shot("gal-" + Paper.PICS[i]); a.store.put("modlight", "dark"); a.reload(); shot("gal-" + Paper.PICS[i] + "-dark"); a.store.put("modlight", "auto"); a.stack.add(mid); a.stack.add(top); a.reload();
            press(RIGHT);
        }
        assertTrue("a good spread of colours " + hues, hues.size() >= 6); assertEquals(was, mine.lastModified());
        press(LEFT, OK, OK, BACK); assertTrue(labels().contains("Wallpapers")); shot("gal-page"); assertEquals("Eclipse", list().rows.get(0).sub); assertTrue(list().rows.get(0).ticked); assertFalse(list().rows.get(1).ticked);
        String saved = Backup.write(a.store); a.store.put("modpic", "dunes"); Backup.read(a.store, saved); assertEquals("eclipse", Paper.pic(a.store));
        Backup.read(a.store, saved.replace("eclipse", "../../x")); assertEquals("only names we know", "", Paper.pic(a.store));
    }
    /** A launcher left alone draws nothing, repeats of the same signal or battery cost nothing, and off screen it does nothing. */
    int drawn(long ms) {
        View v = a.getWindow().getDecorView(); Canvas c = new Canvas(Bitmap.createBitmap(480, 854, Bitmap.Config.ARGB_8888)); int n = 0;
        for (long t = 0; t < ms; t += 50) { idle(50); if (a.asked != seen) { seen = a.asked; v.draw(c); n++; } }
        return n;
    }
    int seen;
    @Test public void idleCostsNothing() {
        android.content.Context app = RuntimeEnvironment.getApplication();
        java.util.function.BiConsumer<Integer, Boolean> battery = (level, plugged) -> { app.sendBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_LEVEL, level).putExtra(BatteryManager.EXTRA_SCALE, 100).putExtra(BatteryManager.EXTRA_PLUGGED, plugged ? 1 : 0)); idle(50); };
        open(true); sampleNotes();
        battery.accept(84, false);
        for (String t : Theme.ALL) for (String paper : new String[] { "none", "own", "phone" }) {
            if (!t.equals("modern") && !paper.equals("none")) continue;
            a.store.put("modpic", "aurora"); a.store.put("modpaper", paper); a.setThemeId(t); a.home(); String what = t + " " + paper; drawn(30000);       // until the summary has gone round
           
            press(RIGHT, DOWN); assertTrue(what + " draws when a key is pressed", drawn(1000) > 0);
            ((HomeScreen) a.top()).sel = 7; press(OK); int zoom = drawn(1000); assertTrue(what + " folder opens, then rests: " + zoom, zoom >= 1 && zoom < 12); a.home(); drawn(1000);
            assertEquals(what + " at rest", 0, drawn(20000));
            for (int i = 0; i < 20; i++) battery.accept(84, false); assertEquals(what + " same battery", 0, drawn(100));
            battery.accept(83, false); assertEquals(1, drawn(100)); battery.accept(84, false); drawn(100);
        }
        // the filling meter while charging: one redraw at a time, however many keys were pressed
        a.setThemeId("nostalgic"); battery.accept(50, true); for (int i = 0; i < 10; i++) { press(RIGHT); drawn(50); }
        int n = drawn(60000); assertTrue("charging " + n, n > 50 && n <= 101); battery.accept(84, false); drawn(1000);
        // a burst of notification updates
        a.store.put("notetext", "off"); a.refreshAll(); drawn(1000);
        n = 0; for (int i = 0; i < 50; i++) { NoteService.onChange.run(); n += drawn(50); } n += drawn(1500); assertEquals("the same notifications said again", 0, n);
        for (int i = 0; i < 50; i++) { note("com.example.n" + i, "New " + i, "Text", R.drawable.ic_event, 0); n += drawn(40); } n += drawn(1500); assertTrue("burst of new ones " + n, n >= 2 && n <= 5);
        a.actions.run(Slot.action("notes")); n = 0; for (int i = 0; i < 50; i++) { NoteService.onChange.run(); n += drawn(50); } n += drawn(500); assertTrue("burst where they are read " + n, n >= 5 && n <= 14); a.home(); drawn(1000);
        NoteService.onChange.run(); ctl.pause().stop(); drawn(50); assertNull(NoteService.onChange); battery.accept(20, false); assertEquals("off screen", 0, drawn(20000));
        ctl.start().resume(); assertTrue("draws again when it comes back", drawn(100) > 0);
    }
    java.util.List<String> glass() { java.util.List<String> l = new java.util.ArrayList<>(); for (ListScreen.Row r : ((GlassScreen) a.top()).list.rows) l.add(r.label); return l; }
    /** The first ink on the left lines up: signal bars, clock, date, notification spots and the first column of icons. */
    @Test public void modernLinesUp() {
        for (String time : new String[] { "11:11", "4:44" }) {
            open(true); sampleNotes(); a.setThemeId("modern"); a.store.put("modcolor", "blue"); a.store.put("glance", "alarm"); a.status.alarmAt = System.currentTimeMillis() + 3600000; a.reload();
            ((HomeScreen) a.top()).sel = 4; Bitmap b = shot("lines-up"); int bg = b.getPixel(1, 400);
            java.util.List<Integer> lefts = new java.util.ArrayList<>(); int run = 480; boolean in = false;
            for (int y = 0; y < 400; y++) {
                int x = 0; while (x < 480 && PcIcons.mix(b.getPixel(x, y), bg, 0) == b.getPixel(x, y) && Math.abs(light(b.getPixel(x, y)) - light(bg)) < .03) x++;
                if (x < 240) { run = Math.min(run, x); in = true; } else if (in) { lefts.add(run); run = 480; in = false; }
            }
            int lo = java.util.Collections.min(lefts), hi = java.util.Collections.max(lefts);
            assertTrue("left edges " + lefts, lefts.size() >= 5 && hi - lo <= 3); ctl.pause().stop().destroy();
        }
    }
    static double light(int p) { double[] v = { android.graphics.Color.red(p) / 255.0, android.graphics.Color.green(p) / 255.0, android.graphics.Color.blue(p) / 255.0 }; for (int i = 0; i < 3; i++) v[i] = v[i] <= .04045 ? v[i] / 12.92 : Math.pow((v[i] + .055) / 1.055, 2.4); return .2126 * v[0] + .7152 * v[1] + .0722 * v[2]; }
    /** The same picture, give or take the odd smoothed pixel: Android's software drawing does not repeat those exactly. */
    static boolean nearly(Bitmap a, Bitmap b) {
        int n = 0;
        for (int y = 0; y < a.getHeight(); y++) for (int x = 0; x < a.getWidth(); x++) if (a.getPixel(x, y) != b.getPixel(x, y)) n++;
        return n <= 40;
    }
    static void readable(String what, int a, int b, double least) { double x = light(a), y = light(b), r = (Math.max(x, y) + .05) / (Math.min(x, y) + .05); assertTrue(what + " contrast " + r, r >= least); }
    /** Whatever the wallpaper, text can be read and the highlight stands out. */
    @Test public void modernIsReadableInAnyColour() {
        assertEquals(0xFFFFFFFF, Modern.tone(100, 0, 0)); assertEquals(0xFF000000, Modern.tone(0, 0, 0));
        for (int hue = 0; hue < 360; hue += 10) for (float sat : new float[] { 0, .3f, 1 }) for (float val : new float[] { .1f, .5f, 1 }) for (boolean dark : new boolean[] { false, true }) {
            Modern m = new Modern(android.graphics.Color.HSVToColor(new float[] { hue, sat, val }), dark);
            String w = hue + "/" + sat + "/" + val + (dark ? " dark" : " light");
            readable(w + " text", m.text, m.surface, 7); readable(w + " soft", m.soft, m.surface, 4.5); readable(w + " card", m.soft, m.card, 4.5); readable(w + " picked", m.onPick, m.pick, 4.5);
            readable(w + " tonal", m.onTonal, m.tonal, 4.5); readable(w + " primary", m.onPrimary, m.primary, 4.5); readable(w + " clock", m.primary, m.surface, 3); readable(w + " highlight", m.pick, m.surface, 1.4);
        }
    }

    @Test public void nostalgicMeters() {
        open(true); sampleNotes(); a.setThemeId("nostalgic");
        int[] bars = { 0, 2, 3, 5, 6 };
        for (int i = 0; i < 5; i++) assertEquals(bars[i], OldPhone.signalSteps(i));
        assertEquals(0, OldPhone.batterySteps(0)); assertEquals(1, OldPhone.batterySteps(1)); assertEquals(3, OldPhone.batterySteps(50)); assertEquals(6, OldPhone.batterySteps(100));
        a.status.carrier = "Telus"; a.status.signal = 4; shot("nokia-full");
        a.status.carrier = "Rogers Wireless"; a.status.signal = 2; a.status.battery = 12; shot("nokia-low");
        a.status.noSim = true; a.status.battery = 40; a.status.charging = true; shot("nokia-nosim");
        a.status.noSim = false; a.status.charging = false; a.status.alarm = true; a.status.ringer = 1; shot("nokia-busy"); a.status.airplane = true; a.status.ringer = 0; a.status.wifi = 1; shot("nokia-plane"); a.status.airplane = false; a.home(); press(SR); shot("nokia-apps"); press(BACK); ((HomeScreen) a.top()).sel = 7; press(OK); shot("nokia-folder");
    }

    @Test public void folders() {
        open(true);
        HomeScreen h = (HomeScreen) a.top(); h.sel = 7;
        press(OK); assertTrue(a.top() instanceof FolderScreen); shot("folder-icons");
        press(SL); shot("folder-list"); assertTrue(a.store.folder("1").list);
        press(DOWN, DOWN, OK); // third item
        assertNotNull(a.store.folder("1"));
        a.home(); press(OK); press(SL); assertFalse(a.store.folder("1").list);
        Store.Folder f = a.store.folder("1"); int n = f.items.size();
        press(SR); choose("Add apps"); choose("Apps"); choose("Dumb Snake"); choose("Notes"); choose("Notes"); shot("folder-tick"); press(SR);
        assertTrue(a.top() instanceof FolderScreen); assertEquals(n + 1, a.store.folder("1").items.size());
        for (Apps.App x : a.apps.all()) if (!a.store.folder("1").items.contains(x.slot())) { f = a.store.folder("1"); f.items.add(x.slot()); a.store.save(f); }
        a.refreshAll(); assertTrue(a.store.folder("1").items.size() > 9); shot("folder-page2");
        press(SR); choose("Rename folder"); type("Kit"); assertEquals("Kit", a.store.folder("1").name);
        assertTrue(a.top() instanceof FolderScreen);
        press(SR); choose("Delete folder"); shot("confirm"); choose("Delete");
        assertTrue(a.top() instanceof HomeScreen); assertNull(a.store.tile(7));
    }

    @Test public void longNamesTakeTwoLines() {
        open(true);
        Ui ui = new Ui(a); ui.t = new Theme(a, "minimal"); ui.w = 480; ui.u = 2;
        assertArrayEquals(new String[] { "Nutrition", "Buddy" }, Grid.lines(ui, "Nutrition Buddy", 146));
        assertArrayEquals(new String[] { "Calculator" }, Grid.lines(ui, "Calculator", 146));
        assertArrayEquals(new String[] { "My Very", "Long App Name Here" }, Grid.lines(ui, "My Very Long App Name Here", 120));
        Store.Folder f = a.store.folder("1"); f.items.add(0, Slot.app("org.example.nutrition/.Main")); a.store.save(f);
        a.store.tile(1, Slot.app("org.example.nutrition/.Main"));
        for (String t : Theme.ALL) { a.setThemeId(t); a.home(); shot("two-home-" + t); a.push(new FolderScreen(a, "1")); shot("two-folder-" + t); }
        a.setThemeId("minimal"); a.store.put("text", "1.15"); a.reload(); shot("two-folder-large");
    }

    @Test public void folderGridSteps() {
        for (int n = 1; n <= 20; n++) for (int s = 0; s < n; s++) for (int k : new int[] { UP, DOWN, LEFT, RIGHT }) {
            int t = FolderScreen.gridStep(s, k, n);
            assertTrue(n + " " + s + " " + k + " -> " + t, t >= 0 && t < n);
        }
        assertEquals(6, FolderScreen.gridStep(0, UP, 7)); assertEquals(4, FolderScreen.gridStep(1, UP, 7)); assertEquals(0, FolderScreen.gridStep(6, DOWN, 7));
        assertEquals(6, FolderScreen.gridStep(5, DOWN, 7));
    }

    static final String LONG = "Hi all, a few notes before Saturday. The trail opens at eight, so please be at the lower lot by quarter to. Bring water, a warm layer and something to eat, as there is nothing for sale at the top. If it rains we will take the forest road instead, which is longer but not as slippery. ";
    /** Whole messages by default, very long ones on request, and every line of those can be reached with the arrows. */
    @Test public void wholeNotifications() {
        open(true); sampleNotes();
        String mail = LONG + LONG + LONG + "Last words here.";
        shadowOf(service).addActiveNotification(big("org.example.mail", "Trail group", LONG.substring(0, 60), mail));
        Notification.MessagingStyle chat = new Notification.MessagingStyle(new android.app.Person.Builder().setName("Me").build());
        for (int i = 1; i <= 14; i++) chat.addMessage("Message number " + i + (i % 3 == 0 ? " with quite a few more words in it than the others have" : ""), 1000L * i, new android.app.Person.Builder().setName("Kim").build());
        Notification c = new Notification.Builder(a, "c").setSmallIcon(Icon.createWithResource(a, R.drawable.ic_chat)).setContentTitle("Kim").setStyle(chat).build(); c.when = System.currentTimeMillis();
        shadowOf(service).addActiveNotification(new StatusBarNotification("org.example.zello", "org.example.zello", 78, null, 10078, 0, 0, c, Process.myUserHandle(), System.currentTimeMillis())); sync();

        for (String t : Theme.ALL) {
            a.setThemeId(t); a.home(); press(SL); shot("whole-" + t); NotesScreen s = (NotesScreen) a.top();
            ListScreen.Row sam = s.rows.stream().filter(r -> r.label.equals("Sam")).findFirst().get(); assertFalse(t + " fits", sam.cut); assertEquals("Are you still coming by at six? I can pick up food on the way.", sam.body.get(0));
            while (!s.current().label.equals("Kim")) press(DOWN); shot("whole-chat-" + t); assertTrue(s.current().cut);
            while (!s.current().label.equals("Trail group")) press(UP); shot("whole-long-" + t); assertTrue(t + " is cut", s.current().cut); assertTrue(s.hint, s.hint.startsWith("Right: read all"));
            press(RIGHT); assertSame(s, a.top()); shot("whole-open-" + t); assertFalse(s.current().cut); assertTrue(s.hint.startsWith("Left")); int at = s.sel, n = 0;
            while (s.sel == at && n < 20) { press(DOWN); n++; if (s.sel == at) shot("whole-end-" + t); } assertTrue(t + " scrolls " + n, n >= 2 && n < 20);
            while (s.sel != at) press(UP); shot("whole-back-" + t); int m = 0; while (s.sel == at && m < 20) { press(UP); shot("tmp"); m++; } assertEquals(t + " as far up as down", n, m);
            while (s.sel != at) press(DOWN); press(LEFT); shot("tmp"); assertTrue(s.current().cut); press(SL); shot("whole-details-" + t); assertEquals(mail.trim(), list().rows.get(0).body.get(0)); a.home();
        }
    }
    StatusBarNotification big(String pkg, String title, String text, String all) {
        Notification n = new Notification.Builder(a, "c").setSmallIcon(Icon.createWithResource(a, R.drawable.ic_mail)).setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(all)).setContentIntent(pi("open." + title)).build();
        n.when = System.currentTimeMillis();
        return new StatusBarNotification(pkg, pkg, 77, null, 10077, 0, 0, n, Process.myUserHandle(), System.currentTimeMillis());
    }
    /** Games keep their own icon in Modern, in its colour; the other themes keep the controller. */
    @Test public void gameIcons() {
        open(true); Ic game = a.apps.find("ca.riddlesdumbapps.dumbsnake/.Main").icon(), pad = Ic.glyph(R.drawable.ic_sports_esports);
        assertEquals(R.drawable.ic_sports_esports, game.glyph); assertEquals(0, game.named().glyph); Ic calc = a.apps.find("com.android.calculator2/.Main").icon(); assertSame(calc, calc.named());
        Bitmap own = game.named().bitmap(a, 48, 0xFF123456, false, true, 0); assertFalse(own.sameAs(pad.bitmap(a, 48, 0xFF123456, false, true, 0)));
        for (int y = 0; y < 48; y++) for (int x = 0; x < 48; x++) { int p = own.getPixel(x, y); if (android.graphics.Color.alpha(p) > 250) assertEquals("only the theme's colour", 0x123456, p & 0xFFFFFF); }
        Store.Folder f = a.store.folder("1"); f.items.add(0, Slot.app("ca.riddlesdumbapps.dumbsnake/.Main")); f.items.add(1, Slot.app("org.example.zello/.Main")); a.store.save(f);
        a.store.tile(0, Slot.app("ca.riddlesdumbapps.dumbsnake/.Main")); for (String t : Theme.ALL) { a.setThemeId(t); a.home(); shot("game-home-" + t); a.push(new FolderScreen(a, "1")); shot("game-folder-" + t); }
        a.home(); press(SR); shot("game-apps");
    }
    void cast(String action) { RuntimeEnvironment.getApplication().sendBroadcast(new Intent(action)); idle(5); }
    Intent opened() { idle(5); return shadowOf(RuntimeEnvironment.getApplication()).getNextStartedActivity(); }
    /** The side button: nothing on a short press, whatever way the phone reports it, and the chosen app after a long one. */
    @Test public void pttButton() {
        android.app.Application app = RuntimeEnvironment.getApplication(); android.content.pm.PackageManager pm = app.getPackageManager();
        ComponentName rec = new ComponentName(app, PttReceiver.class), act = new ComponentName(app, PttActivity.class);
        open(true); assertNotEquals("off until used", 1, pm.getComponentEnabledSetting(rec)); cast(Ptt.SONIM_DOWN); idle(5000); assertNull(opened());
        a.push(SettingsScreens.main(a)); choose("PTT button"); assertEquals(1, list().rows.size()); shot("ptt-off"); choose("Opens"); choose("App"); choose("Music");
        assertEquals("PTT button", list().title); assertEquals("Music", list().rows.get(0).value); shot("ptt-on"); a.setThemeId("modern"); shot("ptt-on-modern"); assertEquals(1, pm.getComponentEnabledSetting(rec)); assertEquals(1, pm.getComponentEnabledSetting(act));
        assertEquals("[Opens, Hold for, Needed once, in the phone's settings, Phone settings, If it doesn't work, Button check]", labels().toString());
        a.home(); while (opened() != null) { }
        for (int round = 0; round < 2; round++) {                        // the second time with the phone closed
            for (String[] way : new String[][] { { Ptt.SONIM_DOWN, Ptt.SONIM_UP }, { Ptt.DOWN, Ptt.UP } }) {
                for (int ms : new int[] { 50, 1000, 2300 }) { cast(way[0]); idle(ms); cast(way[1]); idle(4000); assertNull(ms + " ms does nothing", opened()); }
                for (int i = 0; i < 6; i++) { cast(way[0]); idle(300); cast(way[1]); idle(200); } assertNull("many short ones don't add up", opened());
                cast(way[0]); idle(2400); assertNull(opened()); idle(200); Intent i = opened(); assertNotNull("opens while still held", i); assertEquals("com.android.music", i.getComponent().getPackageName()); idle(3000); cast(way[1]); assertNull("only once", opened());
                for (int r = 0; r < 12; r++) { cast(way[0]); idle(400); } cast(way[1]); assertNotNull("repeats count as one hold", opened()); assertNull(opened());
                cast(way[0]); idle(1000); idle(4000); assertNotNull("the end got lost", opened()); cast(way[0]); idle(100); cast(way[1]); idle(4000); assertNull(opened());
            }
            if (round == 0) ctl.pause().stop();
        }
        assertNull("nothing keeps the phone awake", org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock() == null || !org.robolectric.shadows.ShadowPowerManager.getLatestWakeLock().isHeld() ? null : "held");
        ctl.start().resume(); a.store.put("ptthold", "3000"); cast(Ptt.DOWN); idle(2700); cast(Ptt.UP); assertNull(opened()); cast(Ptt.DOWN); idle(3100); cast(Ptt.UP); assertNotNull(opened()); a.store.put("ptthold", "2500");
        // as a key: learned on the check page
        a.push(SettingsScreens.ptt(a)); choose("Button check"); shot("ptt-check"); Ptt.log.clear(); a.changed(); shot("ptt-check-empty"); ev(295, 0); idle(100); ev(295, 1); assertEquals("295", a.store.get("pttcode", "")); shot("ptt-check-key"); press(OK, SL, DOWN, KeyEvent.KEYCODE_5); assertTrue(a.top() instanceof PttScreen); assertEquals("other keys are not taken for it", "295", a.store.get("pttcode", "")); press(BACK); a.home(); assertNull(opened());
        long t = SystemClock.uptimeMillis(); a.dispatchKeyEvent(new KeyEvent(t, t, 0, 295, 0)); idle(2600); a.dispatchKeyEvent(new KeyEvent(t, t + 2600, 1, 295, 0)); assertNotNull(opened()); assertNull(opened());
        // as an app the phone opens: a tap and a hold
        ActivityController<PttActivity> p = Robolectric.buildActivity(PttActivity.class).setup(); t = SystemClock.uptimeMillis(); p.get().dispatchKeyEvent(new KeyEvent(t - 200, t, 1, 295, 0)); assertTrue(p.get().isFinishing()); assertNull(opened());
        p = Robolectric.buildActivity(PttActivity.class).setup(); idle(4100); assertTrue("no news of the button: nothing opens", p.get().isFinishing()); assertNull(opened());
        p = Robolectric.buildActivity(PttActivity.class).setup(); t = SystemClock.uptimeMillis() - 300; for (int r = 1; r < 50; r++) { p.get().dispatchKeyEvent(new KeyEvent(t, SystemClock.uptimeMillis(), 0, 295, r)); idle(50); } assertNotNull(opened()); p.get().dispatchKeyEvent(new KeyEvent(t, SystemClock.uptimeMillis(), 1, 295, 0)); assertTrue(p.get().isFinishing()); assertNull(opened());
        // things the launcher does itself
        Ptt.assign(a, a.store, Slot.folder("1")); cast(Ptt.DOWN); idle(2600); cast(Ptt.UP); Intent i = opened(); assertEquals(HomeActivity.class.getName(), i.getComponent().getClassName()); ctl.newIntent(i); assertTrue(a.top() instanceof FolderScreen); a.home();
        ctl.newIntent(i); assertTrue("not a second time", a.top() instanceof HomeScreen);
        Ptt.assign(a, a.store, Slot.action("ringer")); cast(Ptt.DOWN); idle(2600); cast(Ptt.UP); assertNull(opened()); assertEquals(android.media.AudioManager.RINGER_MODE_VIBRATE, a.getSystemService(android.media.AudioManager.class).getRingerMode());
        String saved = Backup.write(a.store); assertTrue(saved.contains("ringer")); assertFalse(saved.contains("pttcode"));
        Ptt.assign(a, a.store, null); assertNotEquals(1, pm.getComponentEnabledSetting(rec)); cast(Ptt.DOWN); idle(4000); assertNull(opened());
    }
    /** Apps whose names give nothing away still get the right picture, from what they do. */
    @Test public void iconsByJob() {
        ShadowPackageManager pm = shadowOf(RuntimeEnvironment.getApplication().getPackageManager());
        String[][] odd = { { "com.vendor.tunes", "Melodia", Intent.CATEGORY_APP_MUSIC }, { "com.vendor.agenda", "Agenda", Intent.CATEGORY_APP_CALENDAR } };
        for (String[] x : odd) {
            ComponentName c = new ComponentName(x[0], x[0] + ".Main"); android.content.pm.ActivityInfo ai = new android.content.pm.ActivityInfo();
            ai.packageName = x[0]; ai.name = c.getClassName(); ai.nonLocalizedLabel = x[1]; ai.exported = true; ai.applicationInfo = new android.content.pm.ApplicationInfo(); ai.applicationInfo.packageName = x[0];
            android.content.pm.PackageInfo pi = new android.content.pm.PackageInfo(); pi.packageName = x[0]; pi.applicationInfo = ai.applicationInfo; pm.installPackage(pi); pm.addOrUpdateActivity(ai);
            IntentFilter f = new IntentFilter(Intent.ACTION_MAIN); f.addCategory(Intent.CATEGORY_LAUNCHER); f.addCategory(Intent.CATEGORY_DEFAULT); f.addCategory(x[2]); pm.addIntentFilterForActivity(c, f); pm.addActivityIcon(c, icon(0xFFE91E63, 'M'));
        }
        open(true); assertEquals(0, Apps.guess("com.vendor.tunes Melodia"));
        assertEquals(R.drawable.ic_music_note, a.apps.find("com.vendor.tunes/.Main").glyph); assertEquals(R.drawable.ic_event, a.apps.find("com.vendor.agenda/.Main").glyph);
        a.store.tile(0, Slot.app("com.vendor.tunes/.Main")); a.store.tile(2, Slot.app("com.vendor.agenda/.Main")); a.store.put("icons", "own"); a.setThemeId("modern"); shot("icons-by-job");
    }
    /** The feed of notifications with a rank for some apps' ones, as Android gives them. The rest have none. */
    public static class Ranked extends NoteService {
        static final java.util.Map<String, Integer> IMPORTANCE = new java.util.HashMap<>();
        @Override public RankingMap getCurrentRanking() {
            java.util.List<Ranking> l = new java.util.ArrayList<>();
            for (StatusBarNotification n : getActiveNotifications()) if (IMPORTANCE.containsKey(n.getPackageName())) {
                Ranking r = new Ranking();
                org.robolectric.util.ReflectionHelpers.setField(r, "mKey", n.getKey()); org.robolectric.util.ReflectionHelpers.setField(r, "mShowBadge", true);
                org.robolectric.util.ReflectionHelpers.setField(r, "mImportance", IMPORTANCE.get(n.getPackageName())); l.add(r);
            }
            return new RankingMap(l.toArray(new Ranking[0]));
        }
    }
    /** Silent notifications and players' controls are listed, but not counted: not beside Notifs, not on their app, not on its folder. */
    @Test public void silentOnesAreNotCounted() {
        add("com.t9tools.pigeon", "Main", "Pigeon", null, icon(0xFF00695C, 'P')); add("com.t9tools.tapedeck", "Main", "Tapedeck", Intent.CATEGORY_APP_MUSIC, icon(0xFFE91E63, 'M'));
        open(true); notesOn(); service = Robolectric.buildService(Ranked.class).create().get(); service.onListenerConnected();
        Slot pigeon = Slot.app("com.t9tools.pigeon/.Main"), deck = Slot.app("com.t9tools.tapedeck/.Main"), all = Slot.action("notes"), folder = Slot.folder("1");
        Store.Folder f = a.store.folder("1"); f.items.add(pigeon); a.store.save(f); a.store.tile(0, pigeon); a.store.tile(2, deck);
        HomeScreen h = (HomeScreen) a.top();
        Ranked.IMPORTANCE.clear(); Ranked.IMPORTANCE.put("com.t9tools.pigeon", 2);
        note("com.t9tools.pigeon", "Pigeon", "Background connection enabled", R.drawable.ic_wifi, Notification.FLAG_ONGOING_EVENT); idle(1100);
        assertEquals("still listed", 1, a.notes().size()); assertEquals(0, a.badge(pigeon)); assertEquals(0, a.badge(folder)); assertEquals(0, a.badge(all)); assertEquals("Notifications", h.softLabel(0));
        Notification play = new Notification.Builder(a, "c").setSmallIcon(Icon.createWithResource(a, R.drawable.ic_music_note)).setContentTitle("Track 4").setStyle(new Notification.MediaStyle().setMediaSession(new android.media.session.MediaSession(a, "t").getSessionToken())).build();
        shadowOf(service).addActiveNotification(new StatusBarNotification("com.t9tools.tapedeck", "com.t9tools.tapedeck", ++nid, null, 10000, 0, 0, play, Process.myUserHandle(), System.currentTimeMillis())); sync();
        assertEquals(2, a.notes().size()); assertEquals("a player, whatever its rank", 0, a.badge(deck)); assertEquals("Notifications", h.softLabel(0));
        note("com.android.calendar", "Dentist", "Tomorrow", R.drawable.ic_event, 0); idle(1100);
        assertEquals("one without a rank counts", 1, a.badge(all)); assertEquals("Notifs (1)", h.softLabel(0));
        for (String t : Theme.ALL) { a.setThemeId(t); a.home(); shot("silent-" + t); }
        press(SL); assertEquals("news first, then one line for each silent one", "[Dentist, Silent, Pigeon, Tapedeck: Track 4]", labels().toString());
        assertEquals("Notifications (1)", list().title); assertEquals("news is met first", 0, list().sel); shot("silent-list"); press(DOWN); assertEquals(2, list().sel); assertNull(list().current().body);
        press(RIGHT); assertEquals("opens up", "[Background connection enabled]", list().current().body.toString()); shot("silent-list-open"); press(LEFT); assertNull(list().current().body); assertEquals(2, list().sel); a.home();
        press(SL); a.setThemeId("nostalgic"); shot("silent-list-nostalgic"); a.setThemeId("minimal"); shot("silent-list-minimal"); a.home();
        Ranked.IMPORTANCE.put("com.t9tools.pigeon", 4); service.onNotificationRankingUpdate(null); idle(1100);
        assertEquals("once it makes a sound it counts", 1, a.badge(pigeon)); assertEquals(1, a.badge(folder)); assertEquals("Notifs (2)", h.softLabel(0));
        for (int i = 0; i <= 2; i++) assertTrue(NoteService.silent(i)); assertFalse(NoteService.silent(-1000)); assertFalse(NoteService.silent(3)); Ranked.IMPORTANCE.clear();
    }
    private Notification chat(String title, String category, String... said) {
        Notification.MessagingStyle m = new Notification.MessagingStyle(new android.app.Person.Builder().setName("Me").build());
        for (String t : said) m.addMessage(t, System.currentTimeMillis(), t.startsWith("me:") ? null : new android.app.Person.Builder().setName(title).build());
        return new Notification.Builder(a, "c").setSmallIcon(Icon.createWithResource(a, R.drawable.ic_chat)).setContentTitle(title).setCategory(category).setStyle(m).build();
    }
    private void post(String pkg, Notification n) { shadowOf(service).addActiveNotification(new StatusBarNotification(pkg, pkg, ++nid, null, 10000, 0, 0, n, Process.myUserHandle(), System.currentTimeMillis())); sync(); }
    /** Next to the icons under the clock: who wrote. It scrolls a little while where it doesn't fit, then rests. */
    @Test public void summaryScrolls() {
        System.setProperty("shot.h", "853");
        try { ticker(); } finally { System.clearProperty("shot.h"); }
    }
    private void ticker() {
        org.robolectric.shadows.ShadowTelephony.ShadowSms.setDefaultSmsPackage("com.android.mms");
        add("com.t9tools.pigeon", "Main", "Pigeon", null, icon(0xFF00695C, 'P'));
        open(true); notesOn(); service = Robolectric.buildService(Ranked.class).create().get(); service.onListenerConnected(); Ranked.IMPORTANCE.clear(); Ranked.IMPORTANCE.put("com.android.music", 2);
        note("com.android.music", "Now playing", "Track 4", R.drawable.ic_music_note, 0); idle(1100);
        assertEquals("silent ones have no icon there", 0, a.news().size()); assertEquals("", a.summary());
        note("com.android.mms", "Nicole", "Are you there?", R.drawable.ic_message, 0); idle(1100); assertEquals("1 SMS from Nicole", a.summary());
        for (String t : Theme.ALL) { a.setThemeId(t); a.home(); drawn(100); assertEquals(t + ": it fits, so nothing moves", 0, drawn(5000)); shot("tick-short-" + t); }
        post("com.t9tools.pigeon", chat("Maya Lopez", Notification.CATEGORY_MESSAGE, "Hi", "me: Hello", "Lunch?", "Noon?")); assertEquals("1 SMS from Nicole  \u2022  2 Pigeon messages from Maya Lopez", a.summary());
        note("com.android.calendar", "Dentist", "Tomorrow, 9:30 AM", R.drawable.ic_event, 0); note("com.android.deskclock", "Timer", "4:32", R.drawable.ic_schedule, Notification.FLAG_ONGOING_EVENT); idle(1100);
        assertTrue(a.summary(), a.summary().endsWith("Calendar: Dentist")); assertEquals("what is going on has its icon only", 4, a.news().size());
        for (String paper : new String[] { "none", "own" }) for (String t : Theme.ALL) {
            if (paper.equals("own") && !t.equals("modern")) continue;
            a.store.put("modpic", "aurora"); a.store.put("modpaper", paper); a.setThemeId(t); a.home(); drawn(30000); String what = t + "-" + paper;
            a.homeScreen().roll(); a.changed(); assertTrue("first it rests", drawn(1000) <= 2); Bitmap start = shot("tick-" + what + "-0");
            int n = drawn(3000); assertTrue(what + " scrolls " + n, n > 20); Bitmap mid = still("tick-" + what + "-1"); assertFalse(start.sameAs(mid));
            android.graphics.RectF r = a.homeScreen().place(a.ui); for (int y = (int) r.top + 4; y < 853; y += 3) for (int x = 0; x < 480; x += 3) assertEquals("only the line moves", start.getPixel(x, y), mid.getPixel(x, y));
            int all = 0; while (drawn(1000) > 0) assertTrue("stops in the end", ++all < 60); assertEquals(what + " at rest", 0, drawn(20000)); shot("tick-" + what + "-2");
        }
        // it starts again when we come back, not when a folder closes
        press(SR); drawn(500); press(BACK); assertTrue(drawn(3000) > 20); drawn(60000);
        a.homeScreen().sel = 7; press(OK); drawn(1000); press(BACK); drawn(1000); assertEquals(0, drawn(5000));
        a.onWindowFocusChanged(false); a.onWindowFocusChanged(true); a.changed(); assertTrue(drawn(3000) > 20); press(SR); drawn(1000); assertEquals("not behind another page", 0, drawn(5000)); a.home(); drawn(60000);
        a.push(SettingsScreens.main(a)); drawn(500); choose("Notification summary"); assertEquals("off", a.store.get("notetext", "")); assertEquals("", a.summary()); shot("tick-settings"); a.home(); drawn(1000); shot("tick-off"); assertEquals(0, drawn(5000));
    }
    /** Pigeon is a pigeon in every theme, in the theme's colour. */
    @Test public void pigeonIcon() {
        add("com.t9tools.pigeon", "Main", "Pigeon", Intent.CATEGORY_APP_MESSAGING, icon(0xFF00695C, 'P'));
        open(true); Ic ic = a.apps.find("com.t9tools.pigeon/.Main").icon(); assertEquals(R.drawable.ic_pigeon, ic.glyph);
        Store.Folder f = a.store.folder("1"); f.items.add(0, Slot.app("com.t9tools.pigeon/.Main")); a.store.save(f); a.store.tile(0, Slot.app("com.t9tools.pigeon/.Main"));
        for (String t : Theme.ALL) { a.setThemeId(t); a.home(); ((HomeScreen) a.top()).sel = 0; a.refreshAll(); idle(400); shot("pigeon-" + t); }
        press(SR); shot("pigeon-apps");
    }
    /** Tapedeck is a cassette in every theme; other music players keep the note. */
    @Test public void tapedeckIcon() {
        add("com.t9tools.tapedeck", "Main", "Tapedeck", Intent.CATEGORY_APP_MUSIC, icon(0xFFE91E63, 'M')); add("com.vendor.tunes", "Main", "Melodia", Intent.CATEGORY_APP_MUSIC, icon(0xFFE91E63, 'M'));
        open(true); Slot deck = Slot.app("com.t9tools.tapedeck/.Main");
        Ic ic = a.apps.find("com.t9tools.tapedeck/.Main").icon(); assertEquals(R.drawable.ic_cassette, ic.glyph); assertSame("Modern too", ic, ic.named());
        assertEquals(R.drawable.ic_music_note, a.apps.find("com.vendor.tunes/.Main").glyph);
        Bitmap b = ic.bitmap(a, 48, 0xFF123456, false, true, 0); for (int y = 0; y < 48; y++) for (int x = 0; x < 48; x++) { int p = b.getPixel(x, y); if (android.graphics.Color.alpha(p) > 250) assertEquals("only the theme's colour", 0x123456, p & 0xFFFFFF); }
        a.store.tile(0, deck); a.store.tile(2, Slot.app("com.vendor.tunes/.Main")); for (String t : Theme.ALL) { a.setThemeId(t); a.home(); shot("deck-home-" + t); }
        press(SR); shot("deck-apps");
    }
    void add(String pkg, String cls, String label, String category, android.graphics.drawable.Drawable d) {
        ShadowPackageManager pm = shadowOf(RuntimeEnvironment.getApplication().getPackageManager()); ComponentName c = new ComponentName(pkg, pkg + "." + cls);
        android.content.pm.ActivityInfo ai = new android.content.pm.ActivityInfo(); ai.packageName = pkg; ai.name = c.getClassName(); ai.nonLocalizedLabel = label; ai.exported = true; ai.applicationInfo = new android.content.pm.ApplicationInfo(); ai.applicationInfo.packageName = pkg; ai.applicationInfo.nonLocalizedLabel = label;
        android.content.pm.PackageInfo pi = new android.content.pm.PackageInfo(); pi.packageName = pkg; pi.applicationInfo = ai.applicationInfo; pm.installPackage(pi); pm.addOrUpdateActivity(ai);
        IntentFilter f = new IntentFilter(Intent.ACTION_MAIN); f.addCategory(Intent.CATEGORY_LAUNCHER); f.addCategory(Intent.CATEGORY_DEFAULT); if (category != null) f.addCategory(category); pm.addIntentFilterForActivity(c, f); pm.addActivityIcon(c, d);
    }
    /** A folder shows a dot for the apps in it, and they show their own inside, as icons and as a list. */
    @Test public void folderDots() {
        org.robolectric.shadows.ShadowTelephony.ShadowSms.setDefaultSmsPackage("com.android.mms");
        open(true); sampleNotes();
        Slot mms = Slot.app("com.android.mms/.Main"), cal = Slot.app("com.android.calendar/.Main"), folder = Slot.folder("1");
        assertEquals(0, a.badge(folder));
        Store.Folder f = a.store.folder("1"); f.items.add(1, mms); f.items.add(2, Slot.action("messages")); f.items.add(3, cal); a.store.save(f);
        int both = a.badge(Slot.action("messages")); assertEquals(1, both); assertEquals("each notification once", 2, a.badge(folder)); assertEquals("calendar", 1, a.badge(cal)); assertEquals("ongoing ones too", 1, a.badge(Slot.app("com.android.music/.Main")));
        for (String t : Theme.ALL) {
            a.setThemeId(t); a.home(); shot("dots-home-" + t); ((HomeScreen) a.top()).sel = 7; press(OK); shot("dots-folder-" + t); press(SL); shot("dots-list-" + t); assertEquals(1, ((FolderScreen) a.top()).list.rows.get(1).badge); press(SL); a.home();
        }
        note("com.android.calendar", "Lunch", "Noon", R.drawable.ic_event, 0); idle(1100); assertEquals(3, a.badge(folder));
    }
    /** Android reports removals through this callback; the simulated service does not. */
    void sync() { service.onNotificationRemoved(null); idle(1100); }

    @Test public void notifications() {
        open(true); sampleNotes();
        assertEquals(3, a.notes().size()); assertEquals(1, a.badge(Slot.app("com.android.mms/.Main")));
        press(SL); shot("notes"); a.setThemeId("nostalgic"); shot("notes-nostalgic"); a.setThemeId("minimal");
        press(SL); shot("note-details");
        assertEquals("Are you still", list().intro.split("\n")[1].substring(0, 13));
        choose("Reply"); type("On my way");
        idle(20);
        java.util.List<Intent> sent = shadowOf(RuntimeEnvironment.getApplication()).getBroadcastIntents();
        Intent r = null; for (Intent i : sent) if ("reply".equals(i.getAction())) r = i;
        assertNotNull("reply sent", r); assertEquals("On my way", RemoteInput.getResultsFromIntent(r).getCharSequence("r").toString());
        assertTrue(a.top() instanceof NotesScreen);
        press(DOWN, KeyEvent.KEYCODE_STAR); sync(); assertEquals("cleared one", 2, a.notes().size());
        assertEquals("Now playing", list().current().label);
        press(KeyEvent.KEYCODE_STAR); sync(); assertEquals("ongoing stays", 2, a.notes().size());
        press(UP, OK); sync(); assertEquals("opened and auto-cancelled", 1, a.notes().size());
        boolean opened = false; for (Intent i : shadowOf(RuntimeEnvironment.getApplication()).getBroadcastIntents()) opened |= "open.Sam".equals(i.getAction());
        assertTrue(opened);
        note("com.android.calendar", "Dentist", "Tomorrow", R.drawable.ic_event, Notification.FLAG_AUTO_CANCEL); idle(1100); a.home(); press(SL); assertEquals("Clear all", a.top().softLabel(2)); int had = a.notes().size();
        press(SR); shot("notes-clear"); press(OK); assertEquals("asks first", had, a.notes().size()); press(SR); choose("Clear all"); sync(); assertTrue(a.top() instanceof NotesScreen); assertEquals(0, a.badge(Slot.app("com.android.calendar/.Main"))); assertEquals("", a.top().softLabel(2)); shot("notes-cleared");
        a.home(); press(SL); press(KeyEvent.KEYCODE_POUND); sync(); assertEquals("clear all spares nothing clearable", 0, a.badge(Slot.app("com.android.calendar/.Main")));
    }

    @Test public void groupHeadersHidden() {
        open(true); notesOn();
        Notification head = new Notification.Builder(a, "c").setSmallIcon(R.drawable.ic_message).setGroup("g").setGroupSummary(true).build();
        Notification kid = new Notification.Builder(a, "c").setSmallIcon(R.drawable.ic_message).setGroup("g").build();
        StatusBarNotification h = new StatusBarNotification("p", "p", 1, null, 1, 0, 0, head, Process.myUserHandle(), 1), k = new StatusBarNotification("p", "p", 2, null, 1, 0, 0, kid, Process.myUserHandle(), 1);
        assertEquals(1, NoteService.withoutHeaders(new StatusBarNotification[] { h, k }).size());
        assertEquals("a header on its own is shown", 1, NoteService.withoutHeaders(new StatusBarNotification[] { h }).size());
    }

    /** Stands in for the phone's contacts. */
    public static class FakeContacts extends android.content.ContentProvider {
        static final Object[][] ROWS = { { "Ana Lopez", "(604) 555-0142" }, { "Jo\u00e3o Silva", "+1 778-555-0199" }, { "Mom", "604-555-0111" },
            { "Mom", "+1 604 555 0111" }, { "Sam Jones", "250-555-6400" }, { "Zed Office", "1-800-555-0100" } };
        @Override public boolean onCreate() { return true; }
        @Override public android.database.Cursor query(android.net.Uri u, String[] cols, String s, String[] args, String o) {
            android.database.MatrixCursor c = new android.database.MatrixCursor(cols);
            for (int i = 0; i < ROWS.length; i++) c.addRow(new Object[] { ROWS[i][0], ROWS[i][1], 2, null, i == 2 ? 1 : 0, (long) i + 1, "k" + i });
            return c;
        }
        @Override public String getType(android.net.Uri u) { return null; }
        @Override public android.net.Uri insert(android.net.Uri u, android.content.ContentValues v) { return null; }
        @Override public int delete(android.net.Uri u, String s, String[] a) { return 0; }
        @Override public int update(android.net.Uri u, android.content.ContentValues v, String s, String[] a) { return 0; }
    }
    void grant(String p) { shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(p); }
    void contactsOn() throws Exception {
        Robolectric.buildContentProvider(FakeContacts.class).create("com.android.contacts");
        grant(android.Manifest.permission.READ_CONTACTS);
        a.contacts.load();
        for (int i = 0; i < 100 && a.contacts.find("604").isEmpty(); i++) { Thread.sleep(20); idle(5); }
    }
    String found(String typed) { StringBuilder b = new StringBuilder(); for (Contacts.Person p : a.contacts.find(typed)) b.append(p.name.split(" ")[0]).append(' '); return b.toString().trim(); }

    @Test public void findingContacts() throws Exception {
        open(true); contactsOn();
        assertEquals("first name, last name, surname", "Jo\u00e3o Ana Sam", found("56")); assertEquals("whole name", "Jo\u00e3o", found("5626")); 
        assertEquals("name first, then number", "Sam", found("564")); assertEquals("last name", "Ana", found("567"));
        assertEquals("starts of numbers, favourite first, no doubles", "Mom Ana", found("604")); assertEquals("Mom Ana", found("1604")); assertEquals("Mom Ana", found("+1604"));
        assertEquals("inside a number", "Jo\u00e3o", found("0199")); assertEquals("", found("*604#9"));
        assertEquals("Mom", a.contacts.owner("16045550111").name); assertNull(a.contacts.owner("604555"));
    }

    @Test public void dialWithContacts() throws Exception {
        open(true); contactsOn(); grant(android.Manifest.permission.CALL_PHONE);
        digits("604"); shot("dial-contacts"); assertEquals("Save", a.top().softLabel(1));
        press(DOWN, DOWN); shot("dial-selected"); assertEquals("View", a.top().softLabel(1));
        press(UP, OK); assertEquals("tel:604-555-0111", started().getData().toString().replace("%20", " ")); assertTrue(a.top() instanceof HomeScreen);
        digits("604"); press(OK); assertEquals("OK calls what was typed", "tel:604", started().getData().toString());
        digits("604"); press(DOWN, KeyEvent.KEYCODE_CALL); assertEquals("tel:604-555-0111", started().getData().toString());
        digits("604"); press(DOWN, SL); assertEquals("smsto:604-555-0111", started().getData().toString());
        digits("604"); press(DOWN); press(SR); shot("dial-more"); choose("Call by holding a key"); press(KeyEvent.KEYCODE_4); assertTrue(a.top() instanceof DialScreen);
        a.home(); hold(KeyEvent.KEYCODE_4); assertEquals("tel:604-555-0111", started().getData().toString());
        digits("604"); press(DOWN); digits("5"); assertEquals("typing returns to the number", "Save", a.top().softLabel(1)); a.home();
        digits("2365550123"); shot("dial-new"); a.soft(SoftKeys.CENTER);
        Intent i = started(); assertEquals(Intent.ACTION_INSERT, i.getAction()); assertEquals("2365550123", i.getStringExtra("phone")); assertTrue(a.top() instanceof DialScreen);
        press(SR); choose("Add to a contact"); assertEquals(Intent.ACTION_INSERT_OR_EDIT, started().getAction());
        a.setThemeId("nostalgic"); a.home(); digits("56"); shot("dial-nostalgic");
    }

    @Test public void dialling() {
        open(true); digits("5551234"); assertTrue(a.top() instanceof DialScreen); shot("dial");
        press(BACK); grant(android.Manifest.permission.CALL_PHONE);
        press(KeyEvent.KEYCODE_CALL);
        Intent i = started(); assertEquals(Intent.ACTION_CALL, i.getAction()); assertEquals("tel:555123", i.getData().toString());
        digits("911"); press(OK); assertEquals("emergency goes to the dialer", Intent.ACTION_DIAL, started().getAction());
        digits("4"); press(BACK); assertTrue(a.top() instanceof HomeScreen);
        digits("44"); press(DOWN, OK);             // without permission the first row asks for it
        assertTrue(a.top() instanceof DialScreen); assertNotNull(shadowOf(a).getLastRequestedPermission());
        press(DOWN, KeyEvent.KEYCODE_CALL); assertEquals("tel:44", lastCall());
    }
    String lastCall() { String s = null; for (Intent i; (i = started()) != null; ) if (i.getData() != null) s = i.getData().toString(); return s; }

    @Test public void settings() {
        open(true); a.actions.run(Slot.action("launchpad")); shot("settings");
        choose("Text size"); assertEquals("1.15", a.store.get("text", "1")); shot("settings-large"); choose("Text size");
        choose("Theme"); press(DOWN, DOWN); shot("theme-nostalgic"); press(BACK); assertEquals("minimal", a.store.theme());
        choose("Quick launch keys"); shot("quicklaunch"); press(BACK);
        choose("Softkeys"); shot("softkeys"); press(BACK);
        choose("Key test"); press(OK, 777, SL); shot("keytest"); press(BACK, BACK); assertEquals("Launchpad settings", list().title);
        choose("About"); shot("about");
    }

    void insets(boolean visible) {
        int st = android.view.WindowInsets.Type.statusBars(), nav = android.view.WindowInsets.Type.navigationBars();
        android.graphics.Insets top = android.graphics.Insets.of(0, 48, 0, 0), bottom = android.graphics.Insets.of(0, 0, 0, 60);
        android.view.WindowInsets.Builder b = new android.view.WindowInsets.Builder().setInsetsIgnoringVisibility(st, top).setInsetsIgnoringVisibility(nav, bottom)
            .setVisible(st, visible).setVisible(nav, visible);
        if (visible) b.setInsets(st, top).setInsets(nav, bottom);
        a.getWindow().getDecorView().findViewById(android.R.id.content).dispatchApplyWindowInsets(b.build());
    }
    /** Rows of the screenshot that hold any ink. */
    static boolean ink(Bitmap b, int from, int to) {
        for (int y = from; y < to; y++) for (int x = 0; x < b.getWidth(); x++) if ((b.getPixel(x, y) & 0xFF) < 128) return true;
        return false;
    }
    /** Seen on a real X320 with 0.1.0: hidden bars left a gap at the top and took the softkey labels away. */
    @Test public void hiddenBarsLeaveNoGap() {
        open(true); insets(false); Bitmap b = shot("hidden-bars");
        assertTrue("status row at the very top", ink(b, 0, 40)); assertTrue("labels at the very bottom", ink(b, 820, 854));
        assertEquals(0, a.getWindow().getDecorView().getSystemUiVisibility() & View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        insets(true); b = shot("visible-bars");
        assertFalse(ink(b, 0, 48)); assertFalse(ink(b, 794, 854)); assertTrue("labels sit above a bar that stays", ink(b, 756, 794));
        a.store.put("softbar", "phone"); a.reload(); idle(10);
        Intent last = null;
        for (Intent i : shadowOf(RuntimeEnvironment.getApplication()).getBroadcastIntents()) if ("android.intent.action.CHANGE_NAV_BAR".equals(i.getAction())) last = i;
        assertNotNull(last); assertEquals("Notifications", last.getStringExtra("left")); assertEquals("All Apps", last.getStringExtra("right"));
        insets(false); b = shot("phone-bar-missing"); assertTrue("never without labels", ink(b, 820, 854));
    }

    /** On a real X320 the phone's own panel never opened, so this is our own page. */
    @Test public void quickSettings() {
        open(true); a.store.soft(1, Slot.action("quick"));
        android.media.AudioManager am = a.getSystemService(android.media.AudioManager.class);
        a.store.softCode(1, 901); a.reload();
        press(901); assertTrue(a.top() instanceof QuickScreen); shot("quick");
        choose("Sound"); assertEquals(android.media.AudioManager.RINGER_MODE_VIBRATE, am.getRingerMode()); choose("Sound"); assertEquals(android.media.AudioManager.RINGER_MODE_NORMAL, am.getRingerMode());
        while (!list().current().label.equals("Media volume")) press(DOWN);
        am.setStreamVolume(3, 5, 0); a.valuesChanged();
        int v = am.getStreamVolume(3); press(LEFT); assertEquals(v - 1, am.getStreamVolume(3)); press(RIGHT, RIGHT); assertEquals(v + 1, am.getStreamVolume(3)); shot("quick-volume");
        assertEquals("Media volume", list().current().label);
        while (!list().current().label.equals("Brightness")) press(UP);
        shadowOf(a.getSystemService(android.app.AppOpsManager.class)).setMode("android:write_settings", Process.myUid(), a.getPackageName(), android.app.AppOpsManager.MODE_ERRORED);
        press(RIGHT); shot("quick-allow"); assertEquals("Brightness", list().title); choose("Continue");
        assertEquals(android.provider.Settings.ACTION_MANAGE_WRITE_SETTINGS, started().getAction()); assertTrue(a.top() instanceof QuickScreen);
        shadowOf(a.getSystemService(android.app.AppOpsManager.class)).setMode("android:write_settings", Process.myUid(), a.getPackageName(), android.app.AppOpsManager.MODE_ALLOWED);
        press(RIGHT); int b1 = bright(); press(RIGHT); assertTrue(bright() > b1); for (int i = 0; i < 12; i++) press(LEFT); assertTrue(bright() >= 1);
        choose("Do not disturb"); assertEquals("Do not disturb", list().title); press(BACK);
        shadowOf(a.getSystemService(NotificationManager.class)).setNotificationPolicyAccessGranted(true);
        choose("Do not disturb"); idle(300); assertEquals("On", list().current().value); choose("Do not disturb"); idle(300); assertEquals("Off", list().current().value);
        choose("Wi-Fi"); assertEquals(android.provider.Settings.ACTION_WIFI_SETTINGS, started().getAction());
        press(BACK); assertTrue(a.top() instanceof HomeScreen);
    }
    @Test public void editingQuickSettings() {
        open(true); a.actions.run(Slot.action("quick"));
        assertEquals("Brightness", list().current().label); assertTrue(list().current().adjust != null);
        press(SR); assertEquals("Edit quick settings", list().title); shot("quick-edit");
        press(DOWN, DOWN); assertEquals("Sound", list().current().label);
        press(SL); press(UP, UP, UP); shot("quick-move"); press(OK);
        assertEquals("[sound, brightness, flash]", a.store.quick().subList(0, 3).toString()); assertEquals("Sound", list().current().label);
        press(DOWN, DOWN, OK); assertFalse("OK hides it", a.store.quick().contains("flash"));
        assertEquals("hidden ones stay available below", "Flashlight", labels().get(a.store.quick().size()));
        choose("Flashlight"); assertEquals("shown again at the end", "flash", a.store.quick().get(a.store.quick().size() - 1));
        choose("Add app or action"); choose("App"); choose("Dumb Snake"); assertEquals("Edit quick settings", list().title);
        press(BACK); assertTrue(a.top() instanceof QuickScreen); assertEquals("Dumb Snake", labels().get(labels().size() - 1)); shot("quick-edited");
        choose("Dumb Snake"); assertEquals("ca.riddlesdumbapps.dumbsnake", started().getComponent().getPackageName());
        press(SR); choose("Reset to default"); assertEquals("brightness", a.store.quick().get(0)); assertEquals(13, a.store.quick().size());
        a.store.quick(new java.util.ArrayList<>()); press(SR); assertTrue(a.top() instanceof QuickScreen); assertTrue(list().rows.isEmpty()); shot("quick-none"); press(OK, DOWN); a.setThemeId("modern"); press(OK, DOWN, RIGHT); shot("quick-none-modern"); press(SR); assertEquals("Edit quick settings", list().title); a.push(SettingsScreens.main(a)); choose("Quick settings page"); shot("quick-options"); choose("View and size"); assertTrue(a.top() instanceof QuickLook);
    }
    /** Quick settings as tiles and as a list, in every theme and size, with the frosted glass of Modern. */
    @Test public void quickLooks() {
        open(true); sampleNotes();
        String[] sizes = { "small", "medium", "large", "huge" };
        a.setThemeId("modern"); a.actions.run(Slot.action("quick")); assertTrue("Modern starts with tiles", QuickLook.tiles(a)); shot("qs-plain");
        for (String dark : new String[] { "light", "dark" }) for (String pic : new String[] { "aurora", "citrus" }) {
            a.home(); a.store.put("modpic", pic); a.store.put("modpaper", "own"); a.store.put("modlight", dark); a.reload(); a.actions.run(Slot.action("quick")); shot("qs-" + pic + "-" + dark);
        }
        a.home(); a.store.put("modpaper", "phone"); a.reload(); a.actions.run(Slot.action("quick")); shot("qs-phone"); a.home(); a.store.put("modpaper", "own"); a.store.put("modlight", "light"); a.reload();
        // moving: two columns, bars over the whole width that left and right change
        a.actions.run(Slot.action("quick")); assertEquals("Brightness", list().current().label);
        press(DOWN, RIGHT); assertEquals("Sound", list().current().label); shot("qs-lit"); press(DOWN); assertEquals("Ringer volume", list().current().label); press(DOWN); assertEquals("Media volume", list().current().label);
        android.media.AudioManager am = a.getSystemService(android.media.AudioManager.class); am.setStreamVolume(3, 5, 0); a.valuesChanged();
        press(RIGHT); assertEquals(6, am.getStreamVolume(3)); shot("qs-bar"); press(DOWN); assertEquals("keeps its column past a bar", "Wi-Fi", list().current().label); press(LEFT); assertEquals("Do not disturb", list().current().label);
        press(UP, UP, UP); assertEquals("Flashlight", list().current().label); press(UP, UP); assertEquals("wraps around", "Battery saver", list().current().label); press(RIGHT, OK); assertEquals(android.provider.Settings.ACTION_SETTINGS, started().getAction());
        // the page that sets it
        press(SL); assertTrue(a.top() instanceof QuickLook); assertEquals("[View, Size, Frosted glass, Glass opacity, Glass blur, Preview]", labels().toString()); shot("qs-look");
        press(DOWN, RIGHT); assertEquals("large", a.store.get("quicktiles", "")); press(DOWN, OK); assertFalse(Frost.on(a)); shot("qs-look-flat"); press(OK); assertTrue(Frost.on(a)); press(DOWN, DOWN, DOWN, OK); assertFalse(QuickLook.tiles(a)); shot("qs-look-list"); press(OK);
        for (String t : Theme.ALL) for (int i = 0; i < 4; i++) for (String v : new String[] { "tiles", "list" }) {
            a.home(); a.setThemeId(t); a.store.put(t.equals("modern") ? "modquick" : "quickview", v); a.store.put("quicktiles", sizes[i]); a.store.put("quicktext", sizes[i]); a.actions.run(Slot.action("quick"));
            press(DOWN); shot("qs-" + t + "-" + v + "-" + i); press(UP); shot("qs-top"); press(UP); shot("qs-end-" + t + "-" + v + "-" + i); press(DOWN); assertEquals(0, list().sel);
        }
        // words stay readable on the glass, whatever is behind it and however clear it is
        for (int s : new int[] { 0xFF1A66D0, 0xFF8A6A00, 0xFFB83265, 0xFF77777A }) for (boolean dark : new boolean[] { false, true }) for (int g = 0; g <= 100; g += 10)
            for (int[] behind : new int[][] { { 0xFF000000 }, { 0xFFFFFFFF }, { 0xFFFF0000 }, { 0xFF0000FF }, { 0xFF808080 }, { 0xFF102030, 0xFFE0D0C0 }, { 0xFF203040, 0xFF406080, 0xFFFFFFFF }, { 0xFF000000, 0xFFFFFFFF } }) {
                Modern m = new Modern(s, dark); float tint = Paper.tint(g); Frost.work(m, behind, tint, false); String what = dark + " " + g + "% " + Integer.toHexString(behind[0]);
                for (int p : behind) {
                    int glass = PcIcons.mix(p, m.surface, tint) | 0xFF000000, card = PcIcons.mix(glass, Frost.card, (Frost.card >>> 24) / 255f) | 0xFF000000;
                    assertTrue("title " + what, Frost.glow != 0 || Paper.contrast(Frost.ink, glass) >= 4.5); assertTrue("tile " + what + " " + Paper.contrast(Frost.cardInk, card), Paper.contrast(Frost.cardInk, card) >= 4.4); assertTrue(what, Paper.contrast(Frost.cardSoft, card) >= 4.4);
                }
            }
    }
    /** Modern: an open folder lets the home screen through, blurred, unless that is turned off. */
    @Test public void frostedFolders() {
        System.setProperty("shot.h", "853");
        try {
            open(true); sampleNotes(); a.setThemeId("modern");
            for (String paper : new String[] { "none", "aurora", "citrus", "phone" }) for (String light : new String[] { "light", "dark" }) {
                a.store.put("modpic", paper); a.store.put("modpaper", paper.equals("none") || paper.equals("phone") ? paper : "own"); a.store.put("modlight", light); a.reload(); a.home(); idle(400); still("fo-x"); ((HomeScreen) a.top()).sel = 7;
                ev(OK, 0); ev(OK, 1); still("fo-x"); idle(60); still("fo-" + paper + "-" + light + "-1"); idle(60); still("fo-" + paper + "-" + light + "-2"); idle(400); Bitmap glass = shot("fo-" + paper + "-" + light);
                assertFalse(a.ui.frost); press(SL); shot("fo-" + paper + "-" + light + "-list"); press(SL);
                a.store.put("folderglass", "off"); a.reload(); Bitmap flat = shot("fo-flat"); assertFalse(glass.sameAs(flat));
                int bg = a.ui.t.bg | 0xFF000000; assertEquals("plain when off", bg, flat.getPixel(9, 700)); a.store.put("folderglass", "on"); a.reload();
            }
            a.home(); a.push(SettingsScreens.main(a)); choose("Frosted glass"); assertTrue(a.top() instanceof FrostLook); a.store.put("modpaper", "own"); a.store.put("modpic", "aurora"); a.reload(); Frost.forget(); shot("fr-page"); press(LEFT); assertEquals("30", a.store.get("frost", ""));
            for (int i = 0; i < 5; i++) press(LEFT); assertEquals("0", a.store.get("frost", "")); shot("fr-page-0"); for (int i = 0; i < 12; i++) press(RIGHT); assertEquals("100", a.store.get("frost", "")); shot("fr-page-100");
            choose("Folders"); assertEquals("off", a.store.get("folderglass", "")); choose("Folders"); press(BACK); assertEquals("100%", list().current().value);
            for (String pic : new String[] { "aurora", "citrus", "ridge" }) for (String light : new String[] { "light", "dark" }) for (String g : new String[] { "0", "20", "40", "70" }) {
                a.home(); a.store.put("modpic", pic); a.store.put("modlight", light); a.store.put("frost", g); a.reload(); String n = "fr-" + pic + "-" + light + "-" + g;
                a.actions.run(Slot.action("quick")); idle(400); shot(n + "-q"); a.home(); idle(400); ((HomeScreen) a.top()).sel = 7; press(OK); idle(400); shot(n + "-f");
            }
            a.push(SettingsScreens.main(a));
            a.setThemeId("minimal"); assertFalse(labels().contains("Frosted glass")); a.home(); ((HomeScreen) a.top()).sel = 7; press(OK); shot("fo-minimal");
        } finally { System.clearProperty("shot.h"); }
    }
    /** Modern: quick settings come down like a shade, other pages in the way that is set, each page drawn only once for it. */
    @Test public void motions() {
        System.setProperty("shot.h", "853");       // as Android itself lays the window out here, or its size would keep changing
        try { moves(); } finally { System.clearProperty("shot.h"); }
    }
    private void rest() { still("mo-rest"); assertFalse(a.moving()); }
    private void moves() {
        open(true); sampleNotes(); a.store.put("modpic", "aurora"); a.store.put("modpaper", "own"); a.setThemeId("modern"); a.store.soft(1, Slot.action("quick")); a.store.softCode(1, 901); a.reload(); still("mo-0");
        int n = a.snaps; ev(901, 0); ev(901, 1); assertTrue(a.top() instanceof QuickScreen); float last = -1;
        for (int i = 1; i <= 4; i++) { idle(45); still("mo-shade-" + i); assertTrue(a.shown01() > last); last = a.shown01(); }
        assertEquals("home and the page, once each", n + 2, a.snaps); idle(150); rest(); Bitmap done = still("mo-shade-5"); a.refreshAll(); assertTrue(done.sameAs(still("mo-shade-5")));
        ev(BACK, 0); ev(BACK, 1); idle(60); still("mo-shade-out"); assertTrue(a.moving()); assertTrue(a.top() instanceof HomeScreen); idle(200); rest();
        // All Apps and notifications start without one, on their own
        press(SR); rest(); assertTrue(a.top() instanceof AppsScreen); ev(BACK, 0); rest(); ev(BACK, 1); ev(SL, 0); ev(SL, 1); rest(); assertTrue(a.top() instanceof NotesScreen); a.home(); rest();
        a.push(SettingsScreens.main(a)); idle(20); still("mo-x"); assertTrue("other pages move", a.moving()); idle(400); choose("Animations"); idle(400); shot("mo-page");
        assertEquals("[Animations, Animation speed, When these open, Apps, Quick settings, All Apps, Notifications, Folders, Other pages]", labels().toString());
        choose("All Apps"); assertEquals("shade", a.store.get("motapps", "")); press(LEFT, LEFT); assertEquals("slide", a.store.get("motapps", "")); a.home(); idle(400);
        for (String m : Modern.MOTIONS) {
            a.store.put("motapps", m); a.reload(); idle(400);
            ev(SR, 0); ev(SR, 1); idle(50); still("mo-" + m + "-1"); assertEquals(m, !m.equals("none"), a.moving()); idle(50); still("mo-" + m + "-2"); idle(300); rest();
            ev(DOWN, 0); ev(DOWN, 1); idle(20); still("mo-key"); assertTrue("the highlight glides", a.moving()); idle(400);
            ev(BACK, 0); ev(BACK, 1); idle(50); still("mo-" + m + "-out"); assertEquals(!m.equals("none"), a.moving()); idle(300);
        }
        a.actions.run(Slot.action("quick")); idle(50); still("mo-x"); assertTrue("quick settings keep theirs", a.moving()); a.home(); idle(400);
        a.store.put("motfolder", "none"); a.reload(); ((HomeScreen) a.top()).sel = 7; press(OK); assertTrue(a.top() instanceof FolderScreen); rest(); a.home(); rest(); a.store.put("motfolder", "tile");
        // apps: Android moves them, we only say how
        press(OK); a.home(); Slot cal = Slot.app("com.android.calculator2/.Main"); int still = Intent.FLAG_ACTIVITY_NO_ANIMATION; while (started() != null) { }
        for (String m : Modern.APP_MOTIONS) {
            a.store.put("appmotion", m); a.actions.run(cal); org.robolectric.shadows.ShadowActivity.IntentForResult r = shadowOf(a).getNextStartedActivityForResult();
            assertEquals(m, m.equals("none"), (r.intent.getFlags() & still) != 0); assertEquals(m, m.equals("zoom") || m.equals("fade"), r.options != null);
        }
        a.store.put("appmotion", "phone"); a.home(); idle(400);
        // all of them off
        a.push(SettingsScreens.motions(a)); idle(400); press(OK); assertEquals("[Animations]", labels().toString()); shot("mo-off"); a.home(); a.actions.run(cal); assertTrue((started().getFlags() & still) != 0);
        ev(DOWN, 0); ev(DOWN, 1); rest(); ev(UP, 0); ev(UP, 1);
        a.actions.run(Slot.action("quick")); still("mo-x"); assertFalse("none is none", a.moving()); a.home(); ((HomeScreen) a.top()).sel = 7; press(OK); rest(); a.home();
        // a key ends it at once, so that nobody waits for it
        a.store.put("modanim", "on"); a.store.put("motapps", "zoom"); a.reload(); ev(SR, 0); ev(SR, 1); idle(30); still("mo-x"); assertTrue(a.moving()); ev(DOWN, 0); ev(DOWN, 1); assertEquals(1, list().sel); assertTrue(a.shown01() < 0); idle(400);
        // speed: the same frame comes sooner or later
        a.home(); idle(400); a.push(SettingsScreens.motions(a)); idle(400); choose("Animation speed"); assertEquals("slow", a.store.get("motionspeed", "")); assertEquals("Animation speed", list().current().label); press(LEFT, LEFT); assertEquals("fast", a.store.get("motionspeed", "")); shot("mo-speed"); a.home(); idle(800);
        for (String v : Modern.SPEEDS) { a.store.put("motionspeed", v); a.reload(); a.actions.run(Slot.action("quick")); idle(10); still("mo-x"); idle(200); still("mo-x"); assertEquals(v, !v.equals("fast"), a.moving()); idle(100); still("mo-x"); assertEquals(v, v.equals("slow"), a.moving()); a.home(); idle(500); rest(); }
        a.store.put("motionspeed", "normal"); a.reload();
        // coming back from an app
        a.onWindowFocusChanged(false); a.home(); assertTrue(a.shown01() < 0); a.onWindowFocusChanged(true);
        a.store.put("modpaper", "phone"); a.reload(); a.actions.run(Slot.action("quick")); idle(90); still("mo-phone"); a.home(); idle(400);
        drawn(1000); a.actions.run(Slot.action("quick")); int frames = drawn(1000); assertTrue("rests afterwards: " + frames, frames > 2 && frames < 9); assertEquals(0, drawn(20000));
        a.setThemeId("oldpc"); a.store.put("pcmotion", "none"); a.reload(); a.home(); ((HomeScreen) a.top()).sel = 7; press(OK); assertEquals(-1, a.zoomed(), 0);
        for (String t : new String[] { "minimal", "dark", "nostalgic" }) { a.home(); a.setThemeId(t); press(SR); assertTrue(a.shown01() < 0); a.home(); a.push(SettingsScreens.motions(a)); assertEquals("[Apps]", labels().toString()); shot("mo-minimal"); }
    }
    int bright() { return android.provider.Settings.System.getInt(a.getContentResolver(), "screen_brightness", -1); }

    @Test public void longLabelsFit() {
        open(true); a.store.soft(1, Slot.action("quick")); a.reload(); shot("labels"); a.setThemeId("nostalgic"); shot("labels-nostalgic");
    }

    @Test public void allAppsOnTheLeft() {
        open(true); hold(KeyEvent.KEYCODE_POUND); assertEquals("Launchpad settings", list().title);
        choose("Softkeys"); choose("Left softkey"); shot("softkey-picker"); choose("All Apps");
        assertEquals("apps", a.store.soft(0).arg); assertEquals("they trade places", "notes", a.store.soft(2).arg); shot("softkeys-swapped");
        a.home(); press(SL); assertTrue(a.top() instanceof AppsScreen);
        choose("Launchpad settings"); assertEquals("Launchpad settings", list().title);
    }

    /** One long press whose MENU half comes late must not be taken for the next softkey. */
    @Test public void slowSoftkeyPressInSetup() {
        open(true); a.push(new LearnScreen(a, SoftKeys.LEFT, a::home));
        ev(777, 0); shot("learn-gotit"); idle(900); ev(KeyEvent.KEYCODE_MENU, 0); ev(777, 1); idle(200); ev(KeyEvent.KEYCODE_MENU, 1); idle(100); assertEquals(0, a.store.softCode(2));
        idle(400); assertEquals(777, a.store.softCode(0)); assertEquals(0, a.store.softCode(2)); shot("learn-right");
        ev(778, 0); idle(50); ev(778, 1); idle(400); assertEquals(778, a.store.softCode(2)); shot("learn-middle");
    }

    @Test @Config(qualifiers = "w240dp-h320dp-port-mdpi-notouch-12key-dpad") public void smallScreen() {
        System.setProperty("shot.w", "240"); System.setProperty("shot.h", "320");
        try { open(true); sampleNotes(); a.store.tile(1, Slot.app("org.example.nutrition/.Main")); shot("small-home"); a.setThemeId("nostalgic"); shot("small-nostalgic"); press(SR); shot("small-apps"); a.store.put("appsview", "grid"); a.refreshAll(); shot("small-grid"); a.store.put("appsgrid", "small"); a.refreshAll(); shot("small-grid-4"); a.push(new AppsLook(a)); shot("small-look"); a.store.put("appsview", "list"); a.home(); a.setThemeId("oldpc"); shot("small-oldpc"); a.setThemeId("modern"); shot("small-modern"); press(SR); shot("small-modern-apps"); a.home(); a.setThemeId("oldpc"); a.store.put("glance", "alarm"); a.status.alarmAt = System.currentTimeMillis() + 3600000; shot("small-glance-oldpc"); a.setThemeId("nostalgic"); shot("small-glance-nostalgic"); a.setThemeId("dark"); shot("small-glance-dark"); for (String t : Theme.ALL) { a.setThemeId(t); a.home(); idle(400); ((HomeScreen) a.top()).sel = 7; press(OK); idle(400); shot("small-folder-" + t); } }
        finally { System.clearProperty("shot.w"); System.clearProperty("shot.h"); }
    }

    @Test public void t9() {
        assertEquals(3, T9.score("Messages", "637")); assertEquals(2, T9.score("Google Maps", "627")); assertEquals(2, T9.score("YouTube", "88"));
        assertEquals(0, T9.score("Camera", "23")); assertEquals(3, T9.score("Café", "2233")); assertEquals(3, T9.score("F-Droid", "33"));
    }

    @Test public void noColourInLightAndDark() {
        open(true); sampleNotes();
        for (String t : new String[] { "minimal", "dark" }) {
            a.setThemeId(t); a.home();
            for (int page = 0; page < 2; page++) {
                Bitmap b = shot("grey-" + t + page);
                for (int y = 0; y < b.getHeight(); y++) for (int x = 0; x < b.getWidth(); x++) {
                    int p = b.getPixel(x, y), r = p >> 16 & 255, g = p >> 8 & 255, bl = p & 255;
                    if (r != g || g != bl) fail(t + " has colour " + Integer.toHexString(p) + " at " + x + "," + y);
                }
                press(SR);
            }
        }
    }

    @Test public void messagesInTheCenter() {
        open(true); assertEquals("messages", a.store.tile(4).arg); assertEquals(4, ((HomeScreen) a.top()).sel);
        // an untouched 0.1.0 layout is updated, a customised one is not
        Slot[] n = new Slot[9]; for (int i = 0; i < 9; i++) n[i] = a.store.tile(i);
        int[] old = { 1, 4, 3, 5, 6, 0, 2, 7, 8 };
        for (int i = 0; i < 9; i++) a.store.tile(i, n[old[i]]);
        a.store.flag("layout2", false); Setup.defaults(a); assertEquals("messages", a.store.tile(4).arg); assertEquals("dial", a.store.tile(1).arg);
        for (int i = 0; i < 9; i++) a.store.tile(i, n[old[i]]);
        a.store.tile(0, null); a.store.flag("layout2", false); Setup.defaults(a); assertEquals("com.android.gallery3d", a.apps.find(a.store.tile(4).arg).pkg());
    }

    @Test public void slotsSurviveStorage() {
        Slot s = Slot.parse(new Slot(Slot.CALL, "+1 555", "A|B").toString());
        assertEquals("A B", s.label); assertEquals("+1 555", s.arg); assertNull(Slot.parse(""));
    }

    // --- found in the review for 1.0
    /** Quick settings with nothing on the page, seen in the preview as a list. */
    @Test public void emptyQuickSettings() {
        open(true); a.store.quick(new java.util.ArrayList<>());
        for (String t : Theme.ALL) for (String v : new String[] { "tiles", "list" }) {
            a.home(); a.setThemeId(t); a.store.put(t.equals("modern") ? "modquick" : "quickview", v);
            a.actions.run(Slot.action("quick")); shot("rv-quick-empty"); press(DOWN, UP, OK, LEFT); press(SL); shot("rv-look-empty-" + t); press(DOWN, UP);
        }
    }
    /** A number without a name used to be thrown away. */
    @Test public void numberWithoutName() {
        open(true); a.push(new SlotPicker(a, "Tile 1", s -> { a.store.tile(0, s); a.home(); }));
        choose("Call a number"); type("6045550199"); assertNotNull("asks for a name", a.entry); shot("rv-name"); press(SR);
        assertEquals(new Slot(Slot.CALL, "6045550199", ""), a.store.tile(0)); assertEquals("6045550199", a.actions.name(a.store.tile(0)));
        a.ask("Folder name", "", false, s -> fail("a folder needs a name")); press(SR); assertNull(a.entry);
    }
    /** Closing the flip or taking a call halfway through a reply. */
    @Test public void typedTextIsKept() {
        open(true); String[] got = { null }; a.ask("Reply", "", false, s -> got[0] = s); a.entry.setText("On my way");
        a.onWindowFocusChanged(false); ctl.pause().stop(); idle(50); ctl.start().resume(); a.onWindowFocusChanged(true); idle(50);
        assertNotNull(a.entry); assertEquals("On my way", a.entry.getText().toString()); press(SR); assertEquals("On my way", got[0]);
        a.ask("Reply", "", false, s -> { }); ctl.newIntent(new Intent(Intent.ACTION_MAIN)); assertNull("the Home key still leaves it", a.entry);
    }
    /** Contacts that can't be read are asked for again on the next key, not in a loop. */
    @Test public void brokenContactsDontLoop() throws Exception {
        java.util.concurrent.atomic.AtomicInteger asked = new java.util.concurrent.atomic.AtomicInteger();
        BrokenContacts.asked = asked;
        android.content.pm.ProviderInfo pi = new android.content.pm.ProviderInfo(); pi.authority = "com.android.contacts"; pi.exported = true;
        Robolectric.buildContentProvider(BrokenContacts.class).create(pi);
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(android.Manifest.permission.READ_CONTACTS);
        open(true); digits("6"); for (int i = 0; i < 20; i++) { Thread.sleep(10); idle(50); }
        assertEquals(1, asked.get()); digits("0"); Thread.sleep(50); idle(50); assertEquals(2, asked.get());
    }
    public static class BrokenContacts extends android.content.ContentProvider {
        static java.util.concurrent.atomic.AtomicInteger asked;
        @Override public boolean onCreate() { return true; }
        @Override public android.database.Cursor query(android.net.Uri u, String[] c, String s, String[] v, String o) { asked.incrementAndGet(); throw new IllegalStateException("broken"); }
        @Override public String getType(android.net.Uri u) { return null; }
        @Override public android.net.Uri insert(android.net.Uri u, android.content.ContentValues v) { return null; }
        @Override public int delete(android.net.Uri u, String s, String[] v) { return 0; }
        @Override public int update(android.net.Uri u, android.content.ContentValues v, String s, String[] w) { return 0; }
    }
    /** The blur of the frosted glass: a wider one has less detail, none has all of it, and it is where people look for it. */
    @Test public void glassBlur() throws Exception {
        System.setProperty("shot.h", "853");
        try {
            open(true); sampleNotes(); a.store.put("modpic", "aurora"); a.store.put("modpaper", "own"); a.store.put("frost", "20"); a.setThemeId("modern");
            assertEquals("starts as it was before", 50, Frost.blur(a.store));
            double last = 1e9;
            for (int b = 0; b <= 100; b += 10) {
                a.home(); a.store.put("frostblur", "" + b); a.reload(); idle(400); ((HomeScreen) a.top()).sel = 7; press(OK); idle(400); Bitmap f = shot("bl-folder-" + b);
                long d = 0; for (int y = 60; y < 780; y += 2) for (int x = 1; x < 14; x++) d += Math.abs((f.getPixel(x, y) >> 8 & 255) - (f.getPixel(x - 1, y) >> 8 & 255));
                a.home(); a.actions.run(Slot.action("quick")); idle(400); shot("bl-quick-" + b);
                Bitmap g = Bitmap.createBitmap(480, 853, Bitmap.Config.ARGB_8888); a.ui.c = new Canvas(g); Frost.ground(a, a.ui, 0, 800);
                double busy = 0; for (int y = 1; y < 800; y += 3) for (int x = 1; x < 480; x += 3) busy += Math.abs(Modern.light(g.getPixel(x, y)) - Modern.light(g.getPixel(x - 1, y)));
                assertTrue("less detail at " + b + "%: " + busy + " after " + last, busy < last); last = busy;
            }
            a.home(); a.push(SettingsScreens.main(a)); choose("Frosted glass"); assertEquals("[Glass opacity, Glass blur, Quick settings, Folders, Preview]", labels().toString());
            press(DOWN, LEFT); assertEquals("90", a.store.get("frostblur", "")); press(RIGHT, RIGHT); assertEquals("100", a.store.get("frostblur", "")); assertEquals("\u2039 100% \u203A", list().current().value); shot("bl-settings");
            String saved = Backup.write(a.store); a.store.put("frostblur", "0"); Backup.read(a.store, saved); assertEquals(100, Frost.blur(a.store));
            Backup.read(a.store, saved.replace("\"frostblur\": \"100\"", "\"frostblur\": \"7000\"")); assertEquals("odd values are skipped", 50, Frost.blur(a.store));
            a.store.put("modpaper", "phone"); a.reload(); a.home(); a.push(new FrostLook(a)); press(DOWN); assertEquals("Off \u203A", list().current().value); shot("bl-phone"); press(OK); assertEquals("Wallpaper", list().title);
        } finally { System.clearProperty("shot.h"); }
    }
    /** A folder opens in the place of the tiles: all above them stays as it is, in every theme, as icons and as a list. */
    @Test public void foldersLeaveTheClock() {
        for (String h : new String[] { "853", "640" }) { System.setProperty("shot.h", h); try { inPlace(h); } finally { System.clearProperty("shot.h"); } }
    }
    private void inPlace(String size) {
        open(true); a.store.put("notetext", "off"); sampleNotes(); a.store.put("glance", "alarm"); a.status.alarmAt = System.currentTimeMillis() + 3600000;      // the line that scrolls has its own test
        for (String t : new String[] { "minimal", "dark", "nostalgic", "oldpc", "modern", "aurora", "phone" }) {
            boolean paper = t.equals("aurora") || t.equals("phone");
            if (paper) { a.store.put("modpic", "aurora"); a.store.put("modpaper", t.equals("phone") ? "phone" : "own"); }
            a.setThemeId(paper ? "modern" : t); a.home(); idle(400); HomeScreen h = (HomeScreen) a.top(); h.sel = 7; idle(400);
            String minute = a.time(); shot("in-" + t + size + "-home"); Bitmap home = shot("in-" + t + size + "-home"); android.graphics.RectF r = h.place(a.ui);
            press(OK); idle(400); shot("in-" + t + size); Bitmap icons = shot("in-" + t + size); assertEquals("same place", r, h.place(a.ui));
            assertTrue(t + " leaves room for the rest: " + r, r.top > 100 && r.height() > 200);
            press(SL); idle(400); Bitmap list = shot("in-" + t + size + "-list"); press(SL);
            if (!minute.equals(a.time())) continue;         // the clock itself has moved on
            for (Bitmap b : new Bitmap[] { icons, list }) {
                assertFalse(b.sameAs(home));
                for (int y = 0; y < r.top - 2; y++) for (int x = 0; x < 480; x++) assertEquals(t + " above the folder at " + x + "," + y, home.getPixel(x, y), b.getPixel(x, y));
            }
            assertFalse("all put back", a.ui.frost); assertEquals(480, a.ui.w);
            a.home(); idle(400); assertTrue(t + " after closing", nearly(home, shot("in-x")) || !minute.equals(a.time()));
        }
    }
    /** Modern: the widest name there can be stays inside the round corners of the highlight. */
    @Test public void namesStayInTheHighlight() {
        open(true); a.setThemeId("modern"); a.store.put("appsview", "grid");
        Store.Folder f = a.store.folder("1"); f.name = "WWWWgggg WWWgggggggggggggWWW"; a.store.save(f); a.store.tile(0, Slot.folder("1")); a.store.tile(4, Slot.folder("1")); a.reload();
        HomeScreen h = (HomeScreen) a.top();
        for (int k : new int[] { 0, 4 }) {
            h.sel = k; idle(400); shot("hl-x"); Bitmap b = shot("hl-" + k);
            android.graphics.RectF p = h.place(a.ui); float u = a.ui.u, m = 5 * u, cw = (480 - 2 * m) / 3, top = p.top + 3 * u, ch = (p.bottom - 2 * u - top) / 3;
            float x0 = m + k % 3 * cw + u, y1 = top + (k / 3 + 1) * ch - u, x1 = x0 + cw - 2 * u, q = Grid.ROUND * u; int bg = a.ui.t.bg | 0xFF000000, seen = 0;
            for (int y = (int) (y1 - q); y < y1; y++) for (int x = (int) x0; x < x1; x++) {
                float cx = Math.max(x0 + q - x - .5f, x + .5f - x1 + q), cy = y + .5f - y1 + q;
                if (cx > 0 && cy > 0 && Math.hypot(cx, cy) > q + 1.5) { seen++; assertEquals("outside the corner at " + x + "," + y, bg, b.getPixel(x, y)); }
            }
            assertTrue(seen > 50);
        }
    }
    /** Drawing must not ask Android for the notifications each time, and odd backups must not make endless work. */
    @Test public void cheapAndSafe() throws Exception {
        open(true); sampleNotes(); press(SL); assertTrue(a.top() instanceof NotesScreen);
        NoteService was = NoteService.live; NoteService.live = null;      // whatever is drawn now comes from what is known
        assertEquals("Options", a.top().softLabel(0)); assertEquals("Clear all", a.top().softLabel(2)); NoteService.live = was;
        String s = Backup.write(a.store).replace("\"folder_1\"", "\"folder_2000000000\""); Backup.read(a.store, s); assertTrue(a.store.folders().size() <= 1); assertTrue(a.store.p.getInt("folders", 0) < 100000);
    }
    /** A folder changed on one page shows its change on the others straight away. */
    @Test public void foldersStayFresh() {
        open(true); Store.Folder f = a.store.folder("1"); assertEquals("Tools", a.store.look("1").name); assertSame(a.store.look("1"), a.store.look("1"));
        f.name = "Work"; a.store.save(f); assertEquals("Work", a.store.look("1").name); assertEquals("Work", a.actions.name(Slot.folder("1")));
        a.store.deleteFolder("1"); assertNull(a.store.look("1")); assertNull(a.actions.name(Slot.folder("1")));
    }
}
