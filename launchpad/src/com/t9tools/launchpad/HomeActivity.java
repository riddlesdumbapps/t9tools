package com.t9tools.launchpad;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Paint;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.ContactsContract;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.text.InputType;
import android.text.format.DateFormat;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** The launcher's only activity: holds the stack of pages, turns key events into presses, and draws. */
public class HomeActivity extends Activity implements SoftKeys.Out {
    private static final int PICK_CONTACT = 1, ASK_PERMISSION = 2, ASK_HOME = 3, OPEN_BACKUP = 4, SAVE_BACKUP = 5, PICK_PAPER = 6;

    Store store;
    Apps apps;
    Actions actions;
    Status status;
    Contacts contacts;
    Glance glance;
    final Sounds sounds = new Sounds(this);
    final Handler main = new Handler(Looper.getMainLooper());
    final List<Screen> stack = new ArrayList<>();
    Ui ui;
    private View view;
    private FrameLayout root;
    private final SoftKeys soft = new SoftKeys(this);
    private int insetTop, insetBottom, keyboard;

    // --- life cycle
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        locales = getResources().getConfiguration().getLocales();
        store = new Store(this);
        apps = new Apps(this);
        actions = new Actions(this);
        status = new Status(this, this::valuesChanged, () -> { if (!stack.isEmpty() && top().live) valuesChanged(); });
        contacts = new Contacts(this, () -> { if (!stack.isEmpty()) refreshAll(); });
        glance = new Glance(this);
        ui = new Ui(this);
        view = new LauncherView(this);
        // Fixed before the window is first shown: Android's renderer decides only then whether to wipe see-through
        // windows between frames. Switching later left old frames showing through the phone's wallpaper.
        getWindow().setFormat(android.graphics.PixelFormat.TRANSLUCENT);
        root = new FrameLayout(this);
        root.addView(view);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 27) android.app.WallpaperManager.getInstance(this).addOnColorsChangedListener(recolor, main);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            readInsets(in);
            root.setPadding(0, 0, 0, entry == null ? 0 : keyboard);      // keep the text box above the keyboard
            changed();
            return in;
        });
        Setup.defaults(this);
        stack.add(new HomeScreen(this));
        reload();
        if (!store.flag("setup")) push(Setup.welcome(this));
        live = this;
        Ptt.listen(this);
        runWaiting(getIntent());

        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(packages, f);
    }
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (i.getData() != null && getPackageName().equals(i.getData().getSchemeSpecificPart())) return;      // our own PTT entry going on or off
            main.removeCallbacks(appsChanged);     // an update is several of these in a row
            main.postDelayed(appsChanged, 300);
        }
    };
    private final Runnable appsChanged = this::appsChanged;
    private void appsChanged() { apps.invalidate(); senders.clear(); sms = null; if (started) refreshAll(); }      // else when we are next on screen
    boolean started;
    /** The launcher while Android keeps it, also when it is not on screen. */
    static HomeActivity live;
    /** What the push-to-talk button wants opened once we are in front. Only set from inside the app. */
    static Slot waiting;
    private void runWaiting(Intent i) { Slot s = waiting; waiting = null; if (s != null && i != null && i.getBooleanExtra("ptt", false) && store.flag("setup")) actions.run(s); }
    @Override protected void onStart() {
        super.onStart();
        started = true;
        status.start();
        glance.start();
        NoteService.onChange = this::notesSoon;
        NoteService.ensure(this);
        senders.clear(); sms = null;               // the phone's choice of apps may have changed while we were away
        notesSeen = "";
        notesChanged();
    }
    @Override protected void onStop() {
        super.onStop();
        started = false;
        main.removeCallbacks(notesNow);
        notesWaiting = false;
        status.stop();
        glance.stop();
        NoteService.onChange = null;
        settle();
        Frost.forget();                            // the home screen may look different when we are back
    }
    @Override protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(packages);
        main.removeCallbacksAndMessages(null);
        Ptt.onLog = null;
        if (live == this) live = null;
        actions.release();
        if (Build.VERSION.SDK_INT >= 27) android.app.WallpaperManager.getInstance(this).removeOnColorsChangedListener(recolor);
        contacts.release();
        sounds.release();
    }
    /** The Modern theme follows the phone between light and dark. */
    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        if (!c.getLocales().equals(locales)) { locales = c.getLocales(); apps.invalidate(); clockFor = ""; refreshAll(); }      // apps have other names now
        if (ui.t.m != null) reload();
    }
    private android.os.LocaleList locales;
    private final android.app.WallpaperManager.OnColorsChangedListener recolor = (c, which) -> { Paper.phoneChanged(); if (ui.t != null && ui.t.m != null) reload(); };
    @Override protected void onResume() { super.onResume(); refreshAll(); }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        closeEntry();
        homeScreen().settle();
        if (store.flag("setup")) home();           // the Home key; during setup it must not lose your place
        runWaiting(i);
    }
    @Override public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        focused = has;
        sent = "";                                 // whoever had the screen may have renamed the softkeys
        if (has) { homeScreen().roll(); bars(); soften(); if (entry != null) keyboard(); } else { cancelHold(); soft.reset(); }
    }

    // --- pages
    Screen top() { return stack.get(stack.size() - 1); }
    void push(Screen s) {
        Screen from = top();
        stack.add(s);
        if (s.notes && notesWaiting) { main.removeCallbacks(notesNow); notesNow.run(); } else s.refresh();      // not up to a second old
        animate(from, s);
        shown();
    }
    void pop() { if (stack.size() > 1) popTo(stack.get(stack.size() - 2)); else popTo(top()); }
    void popTo(Screen s) {
        Screen from = top();
        while (stack.size() > 1 && top() != s) stack.remove(stack.size() - 1);
        if (top() instanceof HomeScreen && from != top() && !(from instanceof FolderScreen)) homeScreen().roll();      // over a folder it was in view all along
        top().refresh();
        animate(from, top());
        shown();
    }
    HomeScreen homeScreen() { return (HomeScreen) stack.get(0); }
    void home() { popTo(stack.get(0)); }
    private void shown() { if (!(top() instanceof PttScreen)) Ptt.onLog = null; cancelHold(); soften(); changed(); }
    void valuesChanged() { if (stack.isEmpty()) return; if (top().live) top().refresh(); changed(); }
    private final Runnable redraw = () -> view.invalidate();
    /** Only ever one waiting: each redraw asks for the next, so extra ones would go on side by side. */
    private boolean rolling;
    private final Runnable roll = () -> view.invalidate();
    /** The next step of the scrolling line on the home screen, now or in a while. */
    void rollIn(long ms) { main.removeCallbacks(roll); if (ms > 0) main.postDelayed(roll, ms); else rolling = true; }
    void redrawIn(int ms) { main.removeCallbacks(redraw); main.postDelayed(redraw, ms); }
    void changed() { view.invalidate(); speak(); }
    void refreshAll() { top().refresh(); changed(); }

    private String lastSpoken = "";
    private void speak() {
        String s = stack.isEmpty() ? "" : top().spoken();
        if (s.equals(lastSpoken)) return;
        lastSpoken = s;
        view.setContentDescription(s);
        view.announceForAccessibility(s);
    }

    /** Settings changed: rebuild everything that depends on them. */
    private String paper = Paper.NONE;
    void reload() {
        settle();
        ui.t = new Theme(this, store.theme());
        Modern.pace = Modern.PACES[java.util.Arrays.asList(Modern.SPEEDS).indexOf(Modern.speed(store))];
        Modern.off = (ui.t.pc || ui.t.m != null) && store.get(ui.t.pc ? "pcmotion" : "modanim", "").equals("none");
        ui.big = Float.parseFloat(store.get("text", "1"));
        ui.simpleIcons = !"own".equals(store.get(iconsKey(), "simple"));
        sounds.set(store.theme(), store.get("sounds", "off"));
        for (int i = 0; i < 3; i++) soft.learned[i] = store.softCode(i);
        paper = ui.t.m == null ? Paper.NONE : Paper.mode(this, store);
        // Pictures only another look needs are let go of.
        if (paper.equals(Paper.NONE)) Paper.forget();
        if (!ui.t.pc) OldPc.forget();
        Frost.forget();
        getWindow().setBackgroundDrawable(new ColorDrawable(paper.equals(Paper.PHONE) ? 0 : ui.t.pc ? OldPc.TASK : ui.t.bg));
        showPhonePaper(paper.equals(Paper.PHONE));
        bars();
        top().refresh();
        soften();
        changed();
    }
    /** Modern keeps its own choice: its icons match its colours until someone asks for the apps' own ones there. */
    String iconsKey() { return ui.t.m != null ? "modicons" : "icons"; }
    void setThemeId(String id) { store.put("theme", id); reload(); }

    // --- system bars and softkey labels
    /** Space taken by system bars that are really on screen. Bars we have hidden must not leave a gap. */
    @SuppressWarnings("deprecation")
    private void readInsets(WindowInsets in) {
        if (Build.VERSION.SDK_INT >= 30) {
            int top = WindowInsets.Type.statusBars(), bottom = WindowInsets.Type.navigationBars(), ime = WindowInsets.Type.ime();
            insetTop = in.isVisible(top) ? in.getInsets(top).top : 0;
            insetBottom = in.isVisible(bottom) ? in.getInsets(bottom).bottom : 0;
            keyboard = Math.max(insetBottom, in.isVisible(ime) ? in.getInsets(ime).bottom : 0);
        } else {
            insetTop = in.getSystemWindowInsetTop();
            insetBottom = keyboard = in.getSystemWindowInsetBottom();
        }
    }
    /** Use the phone's own label bar? Only if chosen in settings and it is on screen, so there are always labels. */
    private boolean phoneBar() { return store.get("softbar", "own").equals("phone") && insetBottom > 0 && entry == null; }
    @SuppressWarnings("deprecation")
    private void bars() {
        boolean dark = ui.t.id.equals(Theme.DARK) || ui.t.pc || ui.t.m != null && ui.t.m.dark;
        // Not LAYOUT_STABLE: with it, Android reports hidden bars as if they still took up space.
        int f = View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        if (!"phone".equals(store.get("softbar", "own"))) f |= View.SYSTEM_UI_FLAG_HIDE_NAVIGATION;
        if (!dark) f |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(f);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        getWindow().setNavigationBarColor(ui.t.pc ? OldPc.TASK : ui.t.bg);
        getWindow().setStatusBarColor(ui.t.pc ? OldPc.TASK : ui.t.bg);
        root.requestApplyInsets();
    }
    private String label(int slot) {
        if (entry != null) return slot == SoftKeys.LEFT ? "Cancel" : slot == SoftKeys.RIGHT ? "OK" : "";
        return top().softLabel(slot);
    }
    private String sent = "";
    private boolean focused;
    /** Sonim phones let an app name the softkeys on the phone's own bar. Harmless elsewhere. */
    private void soften() {
        if (stack.isEmpty()) return;
        boolean theirs = store.get("softbar", "own").equals("phone");      // else blank it, so labels never show twice
        String l = theirs ? label(SoftKeys.LEFT) : "", c = theirs ? label(SoftKeys.CENTER) : "", r = theirs ? label(SoftKeys.RIGHT) : "", all = l + "\n" + c + "\n" + r;
        if (!focused || all.equals(sent)) return;
        sent = all;
        try {
            sendBroadcast(new Intent("android.intent.action.CHANGE_NAV_BAR").putExtra("left", l).putExtra("center", c)
                .putExtra("right", r).putExtra("from_package", getPackageName()));
        } catch (SecurityException e) { /* reserved on some phones; our own bar still works */ }
    }

    // --- keys
    private int pressed;                           // holdable key that is down
    private final Runnable hold = () -> {
        int k = pressed;
        pressed = 0;
        view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        top().held(k);
        soften(); changed();
    };
    private void cancelHold() { main.removeCallbacks(hold); pressed = 0; }

    private static int normal(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: return KeyEvent.KEYCODE_DPAD_CENTER;
            case KeyEvent.KEYCODE_DEL: case KeyEvent.KEYCODE_CLEAR: return KeyEvent.KEYCODE_BACK;
        }
        return k >= KeyEvent.KEYCODE_NUMPAD_0 && k <= KeyEvent.KEYCODE_NUMPAD_9 ? k - KeyEvent.KEYCODE_NUMPAD_0 + KeyEvent.KEYCODE_0 : k;
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (entry == null && top().raw(e)) return true;
        if (Ptt.isKey(store, e) && Ptt.slot(store) != null) { Ptt.key(this, e); return true; }
        if (soft.feed(e.getKeyCode(), KeyEvent.keyCodeToString(e.getKeyCode()), down, e.getEventTime())) return true;
        int k = normal(e.getKeyCode());
        if (down && e.getRepeatCount() == 0 && (Grid.isArrow(k) || Screen.pad(k) >= 0 || k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_BACK)) sounds.key(k);
        if (entry != null) return entryKey(e) || super.dispatchKeyEvent(e);

        boolean ours = Grid.isArrow(k) || Screen.pad(k) >= 0 || k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_BACK
            || k == KeyEvent.KEYCODE_CALL && top() instanceof DialScreen;
        if (!ours) return super.dispatchKeyEvent(e);
        if (down) {
            if (e.getRepeatCount() > 0) {          // only movement repeats
                if (Grid.isArrow(k)) press(k);
            } else if (top().holds(k)) {
                cancelHold();
                pressed = k;
                main.postDelayed(hold, store.holdMs());
            } else press(k);
        } else if (pressed == k) { cancelHold(); press(k); }
        return true;
    }
    private void press(int k) {
        settle();
        if (k == KeyEvent.KEYCODE_DPAD_CENTER) { ok(); return; }
        top().key(k);
        soften(); changed();
    }
    private long lastOk = -1000;
    /** OK, or the middle softkey standing in for it. Where one button sends both, only the first counts. */
    void ok() {
        long now = SystemClock.uptimeMillis();
        if (now - lastOk < 60) return;
        lastOk = now;
        top().key(KeyEvent.KEYCODE_DPAD_CENTER);
        soften(); changed();
    }

    @Override public void soft(int slot) {
        settle();
        sounds.key(0);
        if (entry != null) { if (slot == SoftKeys.LEFT) closeEntry(); else submitEntry(); return; }
        if (slot == SoftKeys.CENTER && top().softLabel(slot).isEmpty()) return;
        top().soft(slot);
        soften(); changed();
    }
    private final Runnable menu = soft::menuAlone;
    @Override public void waitForMenu(int ms) { main.removeCallbacks(menu); main.postDelayed(menu, ms); }
    @Override public void cancelMenu() { main.removeCallbacks(menu); }

    void quickLaunch(int k) {
        Slot s = store.keyOrDefault(k);
        if (s != null) actions.run(s);
        else push(SettingsScreens.assign(this, k, stack.get(0)));
    }

    // --- text entry
    EditText entry;
    private View entryBox;
    private Consumer<String> entryDone;

    /** Asks for a line of text with the phone's own keyboard. */
    void ask(String title, String value, boolean phone, Consumer<String> done) { ask(title, value, phone, false, done); }
    /** As {@link #ask}, but OK on an empty line counts as an answer. */
    void askOptional(String title, Consumer<String> done) { ask(title, "", false, true, done); }
    private boolean emptyCounts;
    private void ask(String title, String value, boolean phone, boolean optional, Consumer<String> done) {
        closeEntry();
        emptyCounts = optional;
        entryPressed = 0; backDeleted = false;
        entryDone = done;
        entry = new EditText(this);
        entry.setText(value);
        entry.setSelection(entry.length());
        entry.setSingleLine(phone);
        entry.setInputType(phone ? InputType.TYPE_CLASS_PHONE : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        entry.setTextColor(ui.t.fg);
        entry.setTypeface(ui.t.regular);
        entry.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 18 * ui.u);
        GradientDrawable box = new GradientDrawable();
        box.setColor(ui.t.bg);
        if (ui.t.m != null) box.setCornerRadius(12 * ui.u);
        box.setStroke(Math.round((ui.t.pc ? 1 : 2) * ui.u), ui.t.pc ? 0xFF7F9DB9 : ui.t.m != null ? ui.t.m.primary : ui.t.fg);
        entry.setBackground(box);
        int p = Math.round(10 * ui.u);
        entry.setPadding(p, p, p, p);
        FrameLayout cover = new FrameLayout(this);
        cover.setBackgroundColor(ui.t.pc ? OldPc.CREAM : ui.t.bg);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2);
        lp.setMargins(p, Math.round(40 * ui.u), p, 0);
        cover.addView(entry, lp);
        TextView name = new TextView(this);
        name.setText(title);
        name.setTextColor(ui.t.fg);
        name.setTypeface(ui.t.bold);
        name.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 16 * ui.u);
        if (ui.t.pc) {
            name.setTextColor(OldPc.WHITE);
            name.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { 0xFF7FB2FA, 0xFF2E6BE0, 0xFF1C49AE }));
        }
        name.setPadding(p, ui.t.pc ? p / 2 : p, p, ui.t.pc ? p / 2 : 0);
        cover.addView(name, new FrameLayout.LayoutParams(ui.t.pc ? -1 : -2, -2));
        entry.setContentDescription(title);
        // Leaves the softkey bar visible underneath.
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(-1, -1);
        cp.bottomMargin = Math.round(barHeight());
        root.addView(cover, cp);
        entryBox = cover;
        entry.setOnEditorActionListener((v, id, ev) -> { if (ev == null) submitEntry(); return true; });
        entry.requestFocus();
        root.requestApplyInsets();
        keyboard();
        soften(); changed();
    }
    private void keyboard() { getSystemService(InputMethodManager.class).showSoftInput(entry, 0); }
    private boolean entryKey(KeyEvent e) {
        int k = e.getKeyCode();
        boolean up = e.getAction() == KeyEvent.ACTION_UP;
        // Ignore the release of the press that opened the box.
        if (!up && e.getRepeatCount() == 0) entryPressed = k;
        else if (up && entryPressed != k) return normal(k) == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_BACK;
        if (normal(k) == KeyEvent.KEYCODE_DPAD_CENTER) { if (up) submitEntry(); return true; }
        if (k == KeyEvent.KEYCODE_BACK) {          // the X320's Back key also means "delete a letter"
            if (!up) {
                if (entry.length() == 0) return true;
                entry.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL));
                entry.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL));
                backDeleted = true;
            } else { if (!backDeleted) closeEntry(); backDeleted = false; }
            return true;
        }
        return false;
    }
    private boolean backDeleted;
    private int entryPressed;
    private void submitEntry() {
        String s = entry.getText().toString().trim();
        if (s.isEmpty() && !emptyCounts) { closeEntry(); return; }
        Consumer<String> d = entryDone;
        closeEntry();
        d.accept(s);
    }
    private void closeEntry() {
        if (entry == null) return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(entry.getWindowToken(), 0);
        root.removeView(entryBox);
        entry = null; entryBox = null; entryDone = null;
        root.setPadding(0, 0, 0, 0);
        root.requestApplyInsets();
        view.requestFocus();
        soften(); changed();
    }

    void confirm(String title, String text, String yes, Runnable r) {
        push(new ListScreen(this, title, l -> {
            l.intro = text;
            l.add("Cancel", this::pop).icon(R.drawable.ic_clear);
            l.add(yes, r).icon(R.drawable.ic_check);
        }));
    }

    // --- asking Android for things
    private Consumer<Boolean> permissionDone;
    void withPermission(String perm, Consumer<Boolean> done) {
        if (Actions.granted(this, perm) || store.flag("asked_" + perm)) { done.accept(Actions.granted(this, perm)); return; }
        permissionDone = done;
        requestPermissions(new String[] { perm }, ASK_PERMISSION);
    }
    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code != ASK_PERMISSION || permissionDone == null) return;
        Consumer<Boolean> d = permissionDone;
        permissionDone = null;
        if (results.length == 0) return;           // interrupted: ask again next time
        store.flag("asked_" + perms[0], true);
        d.accept(results[0] == PackageManager.PERMISSION_GRANTED);
    }

    void askContacts() { askFor(Manifest.permission.READ_CONTACTS, contacts::load); }
    void askCalendar() { askFor(Manifest.permission.READ_CALENDAR, glance::load); }
    /** Android stops showing its question after a refusal, so from then on this opens the settings page. */
    private void askFor(String p, Runnable then) {
        if (Actions.granted(this, p) || store.flag("asked_" + p) && !shouldShowRequestPermissionRationale(p)) { appInfo(getPackageName()); return; }
        permissionDone = ok -> { then.run(); refreshAll(); };
        requestPermissions(new String[] { p }, ASK_PERMISSION);
    }
    /** Two-letter country for writing phone numbers. */
    String country() {
        android.telephony.TelephonyManager tm = getSystemService(android.telephony.TelephonyManager.class);
        String c = tm == null ? "" : tm.getNetworkCountryIso();
        if (c == null || c.isEmpty()) c = tm == null ? "" : tm.getSimCountryIso();
        return c == null || c.isEmpty() ? Locale.getDefault().getCountry() : c.toUpperCase(Locale.ROOT);
    }

    private BiConsumer<String, String> contactDone;
    void pickContact(BiConsumer<String, String> done) {
        contactDone = done;
        try { startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), PICK_CONTACT); }
        catch (RuntimeException e) { toast("No contact picker on this phone. Use Call a number."); }
    }
    @Override protected void onActivityResult(int req, int result, Intent data) {
        if (result == RESULT_OK && data != null && data.getData() != null) {
            if (req == OPEN_BACKUP) { Backup.ask(this, data.getData()); return; }
            if (req == PICK_PAPER) { keepPaper(data.getData()); return; }
            if (req == SAVE_BACKUP) { saveBackup(data.getData()); return; }
        }
        if (req != PICK_CONTACT || result != RESULT_OK || data == null || data.getData() == null || contactDone == null) return;
        String[] cols = { ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER };
        try (Cursor c = getContentResolver().query(data.getData(), cols, null, null, null)) {
            if (c != null && c.moveToFirst() && c.getString(1) != null) contactDone.accept(c.getString(0), c.getString(1));
            else toast("That contact has no number");
        } catch (RuntimeException e) { toast("Couldn't read that contact"); }
        contactDone = null;
    }

    // --- backup files
    void saveBackup() {
        if (Backup.canSave()) { saveBackup(null); return; }
        try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, Backup.fileName()), SAVE_BACKUP); }
        catch (RuntimeException e) { toast("This phone has no file picker"); }
    }
    private void saveBackup(Uri to) {
        try {
            if (to == null) Backup.save(this, store); else Backup.save(this, store, to);
            toast(to == null ? "Saved in " + Backup.FOLDER : "Saved");
        } catch (java.io.IOException e) { toast("Couldn't save the backup"); }
        refreshAll();
    }
    /** Any type of file: phones disagree on what a .json is. */
    void pickBackup() {
        try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), OPEN_BACKUP); }
        catch (RuntimeException e) { toast("This phone has no file picker"); }
    }
    // --- the Modern theme's wallpaper
    void pickPaper() {
        Intent get = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try { startActivityForResult(get, PICK_PAPER); }
        catch (RuntimeException e) {
            try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICK_PAPER); }
            catch (RuntimeException f) { toast("This phone has no picture picker"); }
        }
    }
    private void keepPaper(Uri from) {
        toast("Preparing your picture...");
        int w = Math.max(240, view.getWidth()), h = Math.max(320, view.getHeight());
        new Thread(() -> {
            boolean ok = true;
            try { Paper.keep(this, from, w, h); } catch (java.io.IOException e) { ok = false; }
            boolean good = ok;
            main.post(() -> {
                if (isDestroyed()) return;
                if (good) { clearToast.run(); store.put("modpic", ""); SettingsScreens.setPaper(this, Paper.OWN); } else toast("Couldn't open that picture");
            });
        }, "wallpaper").start();
    }
    /** Lets Android's own wallpaper show under the window, or not. */
    private void showPhonePaper(boolean on) {
        if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        if (Build.VERSION.SDK_INT < 31) return;
        int radius = on && Paper.phoneBlurs(this) ? Math.min(150, Math.round(Paper.spread(Paper.blur(store), ui.w) * 1.75f)) : 0;
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        if (lp.getBlurBehindRadius() == radius) return;
        lp.setBlurBehindRadius(radius);
        lp.flags = radius > 0 ? lp.flags | WindowManager.LayoutParams.FLAG_BLUR_BEHIND : lp.flags & ~WindowManager.LayoutParams.FLAG_BLUR_BEHIND;
        getWindow().setAttributes(lp);
    }

    /** A backup has just replaced the settings. On a phone that is being set up, only the permissions are left to do. */
    void restored() {
        boolean first = !store.flag("setup");
        home();
        reload();
        if (first) push(Setup.access(this));
        Ptt.listen(this);
        toast("Your setup is back");
    }

    boolean isDefaultHome() {
        ResolveInfo r = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo != null && getPackageName().equals(r.activityInfo.packageName);
    }
    void askDefaultHome() {
        if (Build.VERSION.SDK_INT >= 29 && !isDefaultHome()) {
            RoleManager rm = getSystemService(RoleManager.class);
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) try {
                startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), ASK_HOME);
                return;
            } catch (RuntimeException e) { /* use the settings page */ }
        }
        if (!tryStart(new Intent(Settings.ACTION_HOME_SETTINGS))) actions.start(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
    }
    void askNotificationAccess() {
        if (NoteService.allowed(this)) { openNotificationAccess(); return; }
        push(new ListScreen(this, "Notification access", l -> {
            l.intro = "Turn on Launchpad in the next list.\n\nIf Android says it is a restricted setting: open App info below, choose \"Allow restricted settings\" from the menu at the top right, then come back.";
            l.add("Open the list", this::openNotificationAccess).icon(R.drawable.ic_notifications).value(NoteService.allowed(this) ? "On" : "Off");
            l.add("App info", () -> appInfo(getPackageName())).icon(R.drawable.ic_info);
        }) {
            @Override void refresh() { super.refresh(); if (NoteService.allowed(a) && a.top() == this) a.main.post(() -> { if (a.top() == this) a.pop(); }); }
        });
    }
    private void openNotificationAccess() {
        if (Build.VERSION.SDK_INT >= 30 && tryStart(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(this, NoteService.class).flattenToString()))) return;
        actions.start(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
    }
    /** Opens something outside the launcher, with the animation chosen for that. */
    void leave(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String how = Modern.off ? "none" : store.get("appmotion", "phone");
        int w = view.getWidth(), h = view.getHeight();
        android.app.ActivityOptions o = null;
        if (how.equals("none")) i.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        else if (how.equals("zoom")) o = android.app.ActivityOptions.makeScaleUpAnimation(view, w * 3 / 10, h * 3 / 10, w * 4 / 10, h * 4 / 10);
        else if (how.equals("fade")) o = android.app.ActivityOptions.makeScaleUpAnimation(view, 0, 0, w, h);      // full size from the start, so it only fades
        startActivity(i, o == null ? null : o.toBundle());
    }
    boolean tryStart(Intent i) {
        try { leave(i); return true; } catch (RuntimeException e) { return false; }
    }
    void appInfo(String pkg) { actions.start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))); }
    void notificationSettings(StatusBarNotification n) {
        Intent i = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, n.getPackageName())
            .putExtra(Settings.EXTRA_CHANNEL_ID, n.getNotification().getChannelId());
        if (n.getNotification().getChannelId() == null || !tryStart(i))
            actions.start(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, n.getPackageName()));
    }

    // --- shared values
    private List<StatusBarNotification> notes = new ArrayList<>();
    List<StatusBarNotification> notes() { return notes; }
    private boolean notesWaiting;
    private long notesRead = -1000;
    private final Runnable notesNow = () -> { notesWaiting = false; notesRead = SystemClock.uptimeMillis(); notesChanged(); };
    /** Downloads and music players update their notification many times a second. Reads them at most four
     *  times a second where they can be read, and once a second where they are only counted. */
    private void notesSoon() { main.post(() -> { if (notesWaiting || !started) return; notesWaiting = true; main.postAtTime(notesNow, Math.max(SystemClock.uptimeMillis(), notesRead + (top().notes ? 250 : 1000))); }); }
    private void notesChanged() {
        notes = NoteService.list(); quiet.clear(); dotless.clear(); NoteService.sort(notes, quiet, dotless);
        news = new java.util.ArrayList<>();
        for (StatusBarNotification n : notes) if (!quiet(n)) news.add(n);
        summary = NoteService.summary(this, news, smsApp());
        String now = NoteService.looks(notes) + dotless + quiet + summary, who = NoteService.keys(news);
        if (now.equals(notesSeen) && !top().notes) return;      // the same ones, said again
        notesSeen = now;
        if (!who.equals(newest)) { newest = who; homeScreen().roll(); }      // not when one only changes its words, or a countdown would never let it rest
        refreshAll(); soften();
    }
    private String notesSeen = "";
    /** The notification with this key as last read, or null. */
    StatusBarNotification note(String key) {
        for (StatusBarNotification n : notes) if (n.getKey().equals(key)) return n;
        return null;
    }

    /** Which apps' notifications count for a tile. Kept until apps change or we come back, as asking Android on every frame would be slow. */
    private final java.util.Map<String, java.util.Set<String>> senders = new java.util.HashMap<>();
    private java.util.Set<String> senders(Slot s) {
        java.util.Set<String> known = senders.get(s.toString());
        if (known != null) return known;
        java.util.Set<String> p = new java.util.HashSet<>();
        if (s.is(Slot.APP)) { ComponentName c = ComponentName.unflattenFromString(s.arg); if (c != null) p.add(c.getPackageName()); }
        else if (s.is(Slot.ACTION)) switch (s.arg) {
            case "messages": p.add(smsApp()); break;
            case "dial": case "calllog": p.add(dialer()); break;
            case "voicemail": p.add("com.android.phone"); break;
            case "contacts": p.add(owner(Actions.contacts())); break;
            case "camera": p.add(owner(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))); break;
            case "alarm": p.add(owner(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS))); break;
        }
        p.remove(null); p.remove("");
        if (p.contains(dialer())) p.add("com.android.server.telecom");      // Android itself reports missed calls on some phones
        senders.put(s.toString(), p);
        return p;
    }
    private String sms;
    /** The package of the phone's messaging app, or "". */
    String smsApp() {
        if (sms == null) { sms = android.provider.Telephony.Sms.getDefaultSmsPackage(this); if (sms == null) sms = ""; }
        return sms;
    }
    String dialer() {
        android.telecom.TelecomManager t = getSystemService(android.telecom.TelecomManager.class);
        try { return t == null ? null : t.getDefaultDialerPackage(); } catch (RuntimeException e) { return null; }
    }
    private String owner(Intent i) {
        ResolveInfo r = getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
        return r == null || r.activityInfo == null || r.activityInfo.packageName.equals("android") ? null : r.activityInfo.packageName;
    }
    /** How many notifications the app behind a tile has. A folder counts those of everything in it, each once. */
    int badge(Slot s) {
        if (s == null || notes.isEmpty()) return 0;
        if (s.equals(Slot.action("notes"))) return news.size();
        java.util.Set<String> from = s.is(Slot.FOLDER) ? new java.util.HashSet<>() : senders(s);
        if (s.is(Slot.FOLDER)) {
            Store.Folder f = store.look(s.arg);
            if (f != null) for (Slot x : f.items) from.addAll(senders(x));
        }
        int n = 0;
        if (!from.isEmpty()) for (StatusBarNotification x : notes) if (from.contains(x.getPackageName()) && !dotless.contains(x.getKey()) && !quiet(x)) n++;
        return n;
    }
    /** Notifications whose app or owner has turned dots off in Android's settings. */
    private final java.util.Set<String> dotless = new java.util.HashSet<>(), quiet = new java.util.HashSet<>();
    /** How many notifications there are, without the silent ones. */
    List<StatusBarNotification> news() { return news; }
    private List<StatusBarNotification> news = java.util.Collections.emptyList();
    /** What these are about, in one line. */
    String summary() { return store.get("notetext", "on").equals("on") ? summary : ""; }
    private String summary = "", newest = "";
    /** Silent, or a music player's controls. */
    boolean quiet(StatusBarNotification n) { return quiet.contains(n.getKey()); }
    boolean hours24() {
        String c = store.get("clock", "auto");
        return c.equals("auto") ? DateFormat.is24HourFormat(this) : c.equals("24");
    }
    private String clockFor = "", timeNow, dateNow;
    /** Written out once a minute, not for every frame. */
    private void clock() {
        boolean h24 = hours24();
        String now = System.currentTimeMillis() / 60000 + java.util.TimeZone.getDefault().getID() + h24;
        if (now.equals(clockFor)) return;
        clockFor = now;
        Date d = new Date();
        timeNow = DateFormat.format(h24 ? "HH:mm" : "h:mm", d).toString();
        dateNow = DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMMd"), d).toString();
    }
    String time() { clock(); return timeNow; }
    String date() { clock(); return dateNow; }

    private String shownToast = "";
    private final Runnable clearToast = () -> { shownToast = ""; changed(); };
    /** A short message above the softkeys, in the theme's own style. */
    void toast(String s) {
        sounds.message();
        shownToast = s;
        main.removeCallbacks(clearToast);
        main.postDelayed(clearToast, 2200);
        view.announceForAccessibility(s);
        view.invalidate();
    }

    // --- pages opening and closing: folders out of their tile in Old PC and Modern, and in Modern every other page too.
    // Both pages are drawn once, into pictures, and only those move. A key press ends it at once.
    private static final int OPEN_MS = 260, CLOSE_MS = 200;
    private FolderScreen zooming;                  // the folder on its way in or out, or null
    private HomeScreen under;
    private boolean opening;
    private long zoomStart;
    private static final String SHADE = "shade";
    private String motion;                         // how a page other than a folder is moving, or null
    private Screen front, back;                    // the page that moves, and the one that stays where it is
    private long motionStart;
    private int motionMs;
    private Bitmap frontPic, backPic;

    /** Shows the page as it will be. */
    private void settle() { zooming = null; motion = null; front = back = null; under = null; frontPic = backPic = null; }

    private void animate(Screen from, Screen to) {
        settle();
        if (!ui.t.pc && ui.t.m == null || from == to) return;
        Modern.settle(to);
        opening = stack.contains(from);
        Screen page = opening ? to : from, behind = opening ? from : to;
        boolean folder = page instanceof FolderScreen && behind instanceof HomeScreen;
        if (folder) sounds.window(opening);
        else if (page instanceof FolderScreen) return;       // shows the home screen itself, so there is nothing for it to come out of
        if (Modern.still() || !focused) return;    // not focused: coming back from an app, where the phone has its own animation
        if (folder) {
            if (ui.t.m != null && Modern.motion(store, "motfolder").equals("none")) return;
            zooming = (FolderScreen) page;
            under = (HomeScreen) behind;
            zoomStart = SystemClock.uptimeMillis();
        } else if (ui.t.m != null) {
            String how = Modern.motion(store, page instanceof QuickScreen ? "motquick" : page instanceof NotesScreen ? "motnotes" : page instanceof AppsScreen && ((AppsScreen) page).main() ? "motapps" : "motother");
            if (how.equals("none")) return;
            motion = how;
            front = page; back = behind;
            motionMs = motion.equals(SHADE) ? opening ? 280 : 200 : motion.equals("fade") ? 140 : opening ? 220 : 160;
            motionStart = SystemClock.uptimeMillis();
        }
    }
    /** Whether anything on screen is still on its way. */
    boolean moving() { return zoomed() >= 0 || shown01() >= 0 || ui.animating; }
    /** 0 at the tile, 1 when the folder fills the place of all tiles. -1 when nothing is moving. */
    float zoomed() {
        if (zooming == null) return -1;
        float f = (SystemClock.uptimeMillis() - zoomStart) / ((opening ? OPEN_MS : CLOSE_MS) * Modern.pace);
        if (f >= 1) { settle(); return -1; }
        float left = 1 - f;
        return opening ? 1 - left * left * left : left * left;
    }
    /** How much of the moving page has arrived, 0 to 1. -1 when no page is moving. */
    float shown01() {
        if (motion == null) return -1;
        float f = (SystemClock.uptimeMillis() - motionStart) / (motionMs * Modern.pace);
        if (f >= 1) { settle(); return -1; }
        return opening ? Modern.ease(f) : (1 - f) * (1 - f);
    }
    /** Pages drawn into pictures for an animation, for the test that it happens once for each. */
    int snaps;
    private Bitmap snap(Screen s, boolean ground, float top, float bottom) {
        Canvas real = ui.c;
        Bitmap b = Bitmap.createBitmap(Math.max(1, ui.w), Math.max(1, ui.h), Bitmap.Config.ARGB_8888);
        ui.c = new Canvas(b);
        if (ground) ground(s);
        Frost.bare = !ground;
        s.draw(ui, top, bottom);
        Frost.bare = false;
        ui.c = real;
        ui.animating = false;
        snaps++;
        return b;
    }
    private final Paint pic = new Paint(Paint.FILTER_BITMAP_FLAG);
    private void put(Bitmap b, float x, float y, float alpha) { pic.setAlpha(Math.round(255 * Math.max(0, Math.min(1, alpha)))); ui.c.drawBitmap(b, x, y, pic); }

    private void glass(float top, float bottom) {
        if (paper.equals(Paper.PHONE)) ui.c.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR);      // the wallpaper, not the page before
        Frost.ground(this, ui, top, bottom);
    }
    /** The page on its way in or out, over the one behind it. */
    private boolean drawMotion(float top, float bottom) {
        if (shown01() < 0) return false;
        boolean shade = motion.equals(SHADE);
        if (frontPic == null) {                    // the time this takes is not taken from the animation
            long t = SystemClock.uptimeMillis();
            backPic = snap(back, true, top, bottom);
            frontPic = snap(front, !shade, top, bottom);
            motionStart += SystemClock.uptimeMillis() - t;
        }
        float f = shown01(), w = ui.w, h = ui.h;
        if (f < 0) return false;
        Canvas c = ui.c;
        put(backPic, 0, 0, 1);
        if (!motion.equals("fade")) ui.box(0, 0, w, h, Math.round(70 * f) << 24);      // what is behind it dims
        c.save();
        if (shade) {                               // the glass stays where it is and is uncovered; the tiles come down with its edge
            float edge = h * f, round = ui.px(22) * Math.min(1, (1 - f) * 6);
            android.graphics.Path p = new android.graphics.Path();
            p.addRoundRect(0, -round, w, edge, round, round, android.graphics.Path.Direction.CW);
            c.clipPath(p);
            if (Frost.on(this)) glass(top, bottom); else c.drawColor(ui.t.bg);
            put(frontPic, 0, edge - h, 1);
        } else if (motion.equals("zoom")) {
            float k = .6f + .4f * f, round = ui.px(26) * (1 - f);
            c.scale(k, k, w / 2, h / 2);
            android.graphics.Path p = new android.graphics.Path();
            p.addRoundRect(0, 0, w, h, round, round, android.graphics.Path.Direction.CW);
            c.clipPath(p);
            put(frontPic, 0, 0, f * 1.8f);
        } else if (motion.equals("up")) put(frontPic, 0, h * (1 - f), 1);
        else if (motion.equals("slide")) put(frontPic, w * (1 - f), 0, 1);
        else put(frontPic, 0, 0, f);
        c.restore();
        ui.animating = true;
        return true;
    }

    /** The home screen with the folder's window growing out of its tile, or shrinking back into it. */
    private boolean drawZoom(float top, float bottom) {
        if (zoomed() < 0) return false;
        if (frontPic == null) {
            long t = SystemClock.uptimeMillis();
            backPic = snap(under, true, top, bottom);
            frontPic = snap(zooming, false, top, bottom);
            zoomStart += SystemClock.uptimeMillis() - t;
        }
        float f = zoomed();
        if (f < 0) return false;
        put(backPic, 0, 0, 1);
        android.graphics.RectF r = under.tileOf(zooming.id, ui, bottom);
        android.graphics.RectF to = under.place(ui);
        float x = r.left + (to.left - r.left) * f, y = r.top + (to.top - r.top) * f,
            w = r.width() + (to.width() - r.width()) * f, h = r.height() + (to.height() - r.height()) * f;
        ui.c.save();
        if (ui.t.m != null) {                      // a rounded sheet; what is on it keeps its proportions and fades in
            android.graphics.RectF sheet = new android.graphics.RectF(x, y, x + w, y + h);
            ui.c.save();
            ui.c.clipPath(Modern.sheet(ui, sheet));
            float tint = Math.max(0, 1 - f * 2);       // starts in the colour of the highlight it grows out of
            if (Frost.folders(this)) {             // the glass stays where it is, and more of it is uncovered
                glass(top, bottom);
                ui.box(x, y, w, h, Frost.clear(ui.t.hi, tint));
            } else ui.box(x, y, w, h, PcIcons.mix(ui.t.bg, ui.t.hi, tint));
            ui.c.translate(x, y);
            ui.c.scale(w / to.width(), w / to.width());
            put(frontPic, -to.left, -to.top, f * 1.6f);
            ui.c.restore();
            zooming.edge(ui, sheet);
        } else {
            ui.c.translate(x, y);
            ui.c.scale(w / to.width(), h / to.height());
            ui.c.clipRect(0, 0, to.width(), to.height());
            put(frontPic, -to.left, -to.top, 1);
        }
        ui.c.restore();
        ui.animating = true;
        return true;
    }

    // --- drawing
    private float barHeight() { return ui.lineH(14) + ui.px(ui.t.m != null ? 9 : 6); }
    /** Softkey labels, all in the largest size at which none has to be cut short. */
    private void drawLabels(float top, float bar) {
        String l = label(SoftKeys.LEFT), m = label(SoftKeys.CENTER), r = label(SoftKeys.RIGHT);
        if (ui.t.m != null) { Modern.labels(ui, new String[] { l, m, r }, top, bar); return; }
        float edge = ui.px(6), gap = ui.px(8), size = 15, side;
        boolean bold = ui.t.pixel;
        do {
            size--;
            float mid = m.isEmpty() ? 0 : ui.width(m, size, true) + gap;
            side = (ui.w - mid) / 2 - edge - gap / 2;
        } while (size > 10 && (ui.width(l, size, bold) > side || ui.width(r, size, bold) > side));
        float y = top + bar / 2 + ui.px(1);
        int fg = ui.t.pc ? OldPc.WHITE : ui.t.fg;
        if (ui.t.pc) OldPc.labels(ui, l, m, r, size, side, top, bar);
        else if (!ui.t.pixel || stack.size() > 1) ui.box(0, top, ui.w, ui.px(1), fg);
        ui.middle(l, edge, y, size, fg, ui.t.pixel, Ui.L, side);
        ui.middle(m, ui.w / 2f, y, size, fg, true, Ui.C, ui.w * 0.6f);
        ui.middle(r, ui.w - edge, y, size, fg, ui.t.pixel, Ui.R, side);
    }

    /** Times a redraw was asked for, for the test that an idle launcher asks for none. */
    int asked;
    /** What is behind a page: a plain colour, the wallpaper, or a theme's own screen. */
    private void ground(Screen s) {
        Theme t = ui.t;
        if (!(s.overPaper() || t.pc) || paper.equals(Paper.NONE)) ui.c.drawColor(t.bg);
        else if (paper.equals(Paper.OWN)) Paper.draw(ui);
        else ui.c.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR);     // nothing of the last frame may stay
        if (t.pixel && ui.u >= 1.5f) OldPhone.screen(ui, ui.w, ui.h);
        if (t.pc) OldPc.desktop(ui);
    }
    private final class LauncherView extends View {
        @Override public void invalidate() { super.invalidate(); asked++; }
        LauncherView(Context c) { super(c); setFocusable(true); setFocusableInTouchMode(true); requestFocus(); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { frontPic = backPic = null; ui.w = w; ui.h = h; ui.u = w / 240f; }
        @Override protected void onDraw(Canvas c) {
            ui.c = c;
            ui.animating = rolling = false;
            Theme t = ui.t;
            float bar = phoneBar() ? 0 : barHeight(), bottom = getHeight() - (entry == null ? insetBottom : 0) - bar;
            ground(zoomed() >= 0 ? under : shown01() >= 0 ? back : top());
            if (!drawZoom(insetTop, bottom) && !drawMotion(insetTop, bottom)) top().draw(ui, insetTop, bottom);
            if (!phoneBar()) drawLabels(bottom, bar);
            if (!shownToast.isEmpty()) {
                float h = ui.lineH(13) + ui.px(10), y = bottom - h - ui.px(6);
                if (t.m != null) Modern.round(ui, ui.px(8), y, ui.w - ui.px(16), h, ui.px(8), t.m.inverse);
                else if (t.pc) OldPc.balloon(ui, ui.px(8), y, ui.w - ui.px(16), h);
                else {
                    ui.box(ui.px(8), y, ui.w - ui.px(16), h, t.bg);
                    ui.outline(ui.px(8), y, ui.w - ui.px(16), h, t.fg);
                    ui.outline(ui.px(9), y + ui.px(1), ui.w - ui.px(18), h - ui.px(2), t.fg);
                }
                ui.middle(shownToast, ui.w / 2f, y + h / 2, 13, t.m != null ? t.m.onInverse : t.fg, false, Ui.C, ui.w - ui.px(28));
            }
            if (ui.animating || rolling) postInvalidateOnAnimation();
        }
    }
}
