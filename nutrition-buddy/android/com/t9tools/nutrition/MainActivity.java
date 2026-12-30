package com.t9tools.nutrition;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.util.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** The thin Android layer: keys in, drawing out, the text box, the camera, files and the network. Everything else is in App. */
public class MainActivity extends Activity implements Host {
    private App app;
    private Screen view;
    private EditText box;
    private boolean quiet;
    private long okAt, closedAt;
    private boolean held, waiting;
    private Lists lists; private Scanner cam; private boolean away, reading, spare; private Boolean lit;
    private static volatile boolean updating;      // one food list update at a time, also when the app was closed and opened again meanwhile
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private static final int PICK = 1, CREATE = 2, CAMERA = 3, NOTE = 4, PHOTO = 5;
    private static final Uri DOWNLOADS = Uri.parse("content://media/external/downloads");
    private String pendingCsv;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        lists = new Lists(getApplicationContext()); lists.first();
        app = new App(this); if (spare) { app.recovered(); spare = false; }
        if (b == null && (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) opened = getIntent();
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
        box.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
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
        new Thread() { @Override public void run() {
            lists.second(); runOnUiThread(new Runnable() { @Override public void run() { app.noRoom = lists.full; redraw(); } });
        } }.start();
    }
    @Override protected void onResume() { super.onResume(); away = false; app.resume(); if (!app.guide.on()) Remind.set(this, app.s); reminder(); ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancelAll(); if (app.editing()) keyboard(); if (app.scanning() && !reading) openCamera(); tick(); keep(); }
    @Override protected void onPause() { super.onPause(); if (told != null && !told.equals("\n\n")) send(new String[]{"", "", ""}); told = null; /* leaves the phone's bar clean for what opens next */ away = true; view.removeCallbacks(minute); closeCamera(); closeDoor(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); opened = i; }
    /** Tapping the coach's message opens the chat with it. With the coach off, it opens the screen the reminder is about. */
    private void reminder() {
        Intent i = opened; opened = null; int kind = i == null ? 0 : i.getIntExtra("reminder", 0); String said = kind == 0 ? null : i.getStringExtra("said");
        if (said != null) app.fromCoach(i.getIntExtra("who", 0), said, i.getIntExtra("at", now())); else if (kind > 1) app.fromNote(kind == 3); else if (kind == 1) app.fromReminder();
    }
    private Intent opened;      // what the app was opened with, looked at in onResume
    @Override public void show(String title, String text) { if (Remind.allowed(this)) Remind.show(this, app.s, new String[]{title, text}, 1, 0); else blocked(); }
    /** Asks Weigh-In, which only answers apps signed with the same key. */
    @Override public String weights() {
        android.database.Cursor c = null;
        try { c = getContentResolver().query(android.net.Uri.parse("content://com.t9tools.weighin.weights"), null, null, null, null); return c != null && c.moveToFirst() ? c.getString(0) : null; }
        catch (RuntimeException e) { return null; } finally { if (c != null) c.close(); }      // not installed, an older one, or signed by someone else
    }

    // ---- The reminders
    @Override public void remind(boolean on) {
        Remind.set(this, app.s); if (!on) return;
        String post = "android.permission.POST_NOTIFICATIONS";      // Android 13 and up asks first
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(post) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{post}, NOTE);
        else if (!Remind.allowed(this)) blocked();
    }
    private void blocked() { app.remindBlocked(); Remind.set(this, app.s); }
    @Override protected void onDestroy() { super.onDestroy(); work.shutdown(); }
    /** Keeps the fasting timer moving while the app is open. Everything counts in whole minutes, so it draws once, just after each minute begins. */
    private void tick() { view.removeCallbacks(minute); view.postDelayed(minute, 60050 - System.currentTimeMillis() % 60000); }
    private final Runnable minute = new Runnable() { @Override public void run() { if (!away) { app.clock(); tick(); } } };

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
    @Override public void openEditor(String initial) {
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

    // ---- Camera
    @Override public void openCamera() {
        closeCamera();
        if (checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) { if (!asked) { asked = true; requestPermissions(new String[]{android.Manifest.permission.CAMERA}, CAMERA); } else app.noCamera("The app doesn't have permission to use the camera. You can allow it in the phone's Settings, under Apps."); return; }
        cam = new Scanner(this, app.screen == App.MEAL, new Scanner.Found() {
            @Override public void photo(byte[] j) { app.photo(j); }
            @Override public void code(long c) { app.scanned(c); }
            @Override public void broken() { closeCamera(); app.noCamera("The camera didn't start. Another app may be using it."); }
        });
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(1, 1, Gravity.TOP | Gravity.LEFT); view.cameraBox(p);
        ((FrameLayout) view.getParent()).addView(cam.view, 1, p);
    }
    private boolean asked;
    @Override public void closeCamera() {
        if (cam == null) return;
        Scanner c = cam; cam = null; c.close(); ((FrameLayout) view.getParent()).removeView(c.view);
    }
    @Override public void snap() { if (cam != null) cam.snap(); }
    @Override public void pickPhoto() {
        try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PHOTO); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, "This phone has no app for choosing photos.", Toast.LENGTH_LONG).show(); }
    }
    @Override public void light() { if (cam != null) cam.light(); }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == NOTE) { if (r.length > 0 && r[0] != android.content.pm.PackageManager.PERMISSION_GRANTED) blocked(); return; }
        if (code != CAMERA || !app.scanning()) return;
        if (r.length > 0 && r[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) { if (cam == null) openCamera(); }
        else app.noCamera("The camera wasn't allowed.");
    }

    // ---- Meal photos: the key, the page it comes in on, and Google
    private volatile byte[] chosen; private Vault vault; private String key; private Door door;
    @Override public String key() { if (key == null) { if (vault == null) vault = new Vault(this); key = vault.get(0); } return key; }
    @Override public void setKey(String k) { key(); if (vault == null) vault = new Vault(this); if (vault.put(0, k)) key = k; else Toast.makeText(this, "Couldn't save the key on this phone.", Toast.LENGTH_LONG).show(); }
    /** Only on Wi-Fi, and only while its screen is open. */
    @Override public String openDoor(String code) {
        closeDoor(); InetAddress a = wifi(); if (a == null) return null;
        for (int port = 8080; port < 8084; port++) try {
            door = new Door(a, port, code, new Door.Owner() {
                @Override public void key(final String g) { runOnUiThread(new Runnable() { @Override public void run() { app.gotKey(g); } }); }
                @Override public void opened() { runOnUiThread(new Runnable() { @Override public void run() { app.doorOpened(); } }); }
            });
            awake(); return "http://" + a.getHostAddress() + ":" + port;
        } catch (IOException e) { /* that one is taken */ }
        return null;
    }
    @Override public void closeDoor() { if (door == null) return; door.close(); door = null; awake(); }
    private static InetAddress wifi() {
        try { for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) if (n.isUp() && (n.getName().startsWith("wlan") || n.getName().startsWith("eth") || n.getName().startsWith("ap") || n.getName().startsWith("swlan"))) for (InetAddress a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a; } catch (Exception e) { /* none */ }
        return null;
    }
    @Override public String paste() { try { ClipData c = ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip(); return c == null || c.getItemCount() == 0 ? null : String.valueOf(c.getItemAt(0).coerceToText(this)); } catch (RuntimeException e) { return null; } }
    @Override public void online(final Runnable a, final Runnable b) { new Thread() { @Override public void run() { try { a.run(); } catch (RuntimeException e) { /* the screen says so */ } runOnUiThread(b); } }.start(); }
    @Override public void ui(Runnable r) { runOnUiThread(r); }
    /** The screen stays on for downloads, the key page and while Gemini looks at a photo. */
    private void awake() {
        boolean on = updating || door != null || app != null && app.looking(); if (lit != null && lit == on) return; lit = on;      // each change makes Android lay out the whole window again, so only when it's needed
        int f = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON; if (on) getWindow().addFlags(f); else getWindow().clearFlags(f);
    }
    @Override public Meal.Net net() { return new Meal.Net() { @Override public Meal.Reply send(String method, String url, String[] h, String body, int patience) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(15000); c.setReadTimeout(patience); c.setRequestProperty("Connection", "close"); /* an old connection that quietly died is never used again */ c.setInstanceFollowRedirects(false); c.setRequestMethod(method); for (int i = 0; i < h.length; i += 2) c.setRequestProperty(h[i], h[i + 1]);
            if (body != null) { byte[] b = body.getBytes("UTF-8"); c.setDoOutput(true); c.setFixedLengthStreamingMode(b.length); OutputStream o = c.getOutputStream(); o.write(b); o.close(); }
            int code = c.getResponseCode(); InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream(); if (in != null) { byte[] b = new byte[16384]; int n; while ((n = in.read(b)) > 0 && o.size() < 4000000) o.write(b, 0, n); in.close(); }
            return new Meal.Reply(code, o.toString("UTF-8"));
        } catch (RuntimeException e) { throw new IOException(e.toString()); } finally { c.disconnect(); }
    } }; }

    // ---- Food lists and the network
    @Override public Pack[] packs() { return lists.packs; }
    @Override public void background(final Runnable a, final Runnable b) {
        try { work.execute(new Runnable() { @Override public void run() { try { a.run(); } catch (RuntimeException e) { /* show what we have */ } runOnUiThread(b); } }); } catch (RejectedExecutionException e) { /* closing */ }
    }
    @Override public void lookUp(final long code) {
        new Thread() { @Override public void run() {
            Food f = null; boolean ok = true; try { f = Lists.online(code); } catch (Exception e) { ok = false; }
            final Food g = f; final boolean on = ok; runOnUiThread(new Runnable() { @Override public void run() { app.lookedUp(code, g, on); } });
        } }.start();
    }
    @Override public void refresh(final int i) {
        if (updating) { app.refreshed("Already on it", "An update is still running. I'll let you know when it's done."); return; }
        updating = true; awake();
        new Thread() { @Override public void run() {
            final String[] r = lists.update(i, new Lists.Say() { @Override public void say(final String s) { runOnUiThread(new Runnable() { @Override public void run() { app.progress(s); } }); } });
            runOnUiThread(new Runnable() { @Override public void run() { updating = false; awake(); app.refreshed(r[0], r[1]); } });
        } }.start();
    }

    // ---- Backup files
    @Override public void export(String name, String csv) {
        if (Build.VERSION.SDK_INT < 29) {       // older Android: let the user choose the place, no permission needed
            pendingCsv = csv;
            start(new Intent("android.intent.action.CREATE_DOCUMENT").addCategory(Intent.CATEGORY_OPENABLE).setType("text/csv").putExtra(Intent.EXTRA_TITLE, name), CREATE);
            return;
        }
        Uri u = null;
        try {
            ContentValues v = new ContentValues();
            v.put("_display_name", name); v.put("mime_type", "text/csv"); v.put("relative_path", "Download/");
            u = getContentResolver().insert(DOWNLOADS, v);
            write(u, csv);
            Cursor c = getContentResolver().query(u, new String[]{"_display_name"}, null, null, null);
            if (c != null) { if (c.moveToFirst()) name = c.getString(0); c.close(); }
        } catch (Exception e) {
            if (u != null) try { getContentResolver().delete(u, null, null); } catch (Exception ignored) { }
            app.exported(null); return;
        }
        app.exported("Downloads as " + name);
    }
    private void write(Uri u, String csv) throws IOException {
        OutputStream o = getContentResolver().openOutputStream(u, "wt");
        if (o == null) throw new IOException();
        try { o.write(csv.getBytes("UTF-8")); } finally { o.close(); }
    }
    private void start(Intent i, int code) {
        try { startActivityForResult(i, code); }
        catch (ActivityNotFoundException e) { if (code == CREATE) app.exported(null); else newestBackup(); }
    }
    @Override public void pickCsv() {
        start(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), PICK);
    }
    /** For phones with no file picker: the latest backup this app made. */
    private void newestBackup() {
        String t = null;
        if (Build.VERSION.SDK_INT >= 29) try {
            Cursor c = getContentResolver().query(DOWNLOADS, new String[]{"_id"}, "_display_name LIKE 'nutrition-buddy%'", null, "date_added DESC");
            if (c != null) { if (c.moveToFirst()) t = read(ContentUris.withAppendedId(DOWNLOADS, c.getLong(0))); c.close(); }
        } catch (Exception ignored) { }
        app.picked(t);
    }
    @Override protected void onActivityResult(int code, int result, Intent d) {
        if (result != RESULT_OK || d == null || d.getData() == null) return;
        if (code == PHOTO) { final Uri u = d.getData(); reading = true; online(new Runnable() { @Override public void run() { chosen = Photos.saved(MainActivity.this, u); } }, new Runnable() { @Override public void run() { reading = false; byte[] j = chosen; chosen = null; app.photo(j); } }); return; }
        if (code == PICK) app.picked(read(d.getData()));
        else if (code == CREATE && pendingCsv != null) {
            try { write(d.getData(), pendingCsv); app.exported("the place you picked"); } catch (Exception e) { app.exported(null); }
            pendingCsv = null;
        }
    }
    private String read(Uri u) {
        try {
            InputStream in = getContentResolver().openInputStream(u);
            if (in == null) return null;
            try {
                ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n;
                while ((n = in.read(b)) > 0) { o.write(b, 0, n); if (o.size() > 8000000) return null; }
                return o.toString("UTF-8");
            } finally { in.close(); }
        } catch (Exception e) { return null; }
    }

    // ---- The rest of Host
    @Override public int now() { Calendar c = Calendar.getInstance(); return Dates.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)) * 1440 + c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE); }
    private AtomicFile file() { return Remind.file(this); }
    @Override public String load() { String t = Remind.read(this, false); if (t == null && (t = Remind.read(this, true)) != null) spare = true; return t; }
    /** Once a day, a spare copy of the log. The writing is done in the background. */
    private void keep() {
        if (app.guide.on() || app.s.log.isEmpty() || !Remind.keepNow(this)) return; final String log = app.s.toCsv();
        new Thread() { @Override public void run() { Remind.keep(getApplicationContext(), log); } }.start();
    }
    @Override public void save(String d) {
        AtomicFile f = file(); FileOutputStream o = null;
        try { o = f.startWrite(); o.write(d.getBytes("UTF-8")); f.finishWrite(o); if (app != null && !app.guide.on()) Remind.update(this, app.s); }      // a meal changes what the fasting notifications have to say
        catch (IOException e) { if (o != null) f.failWrite(o); Toast.makeText(this, "Couldn't save. Is the phone's storage full?", Toast.LENGTH_LONG).show(); }
    }
    @Override public void exit() { finish(); }
    @Override public void redraw() { if (view == null) return; awake(); if (app.page() != page || app.s.dark != dark || hide() != hidden) theme(); tell(); view.invalidate(); }
    // ---- The bar at the bottom. Works the same way as in Launchpad: hidden while the app shows its own soft key labels, or given our words when the user prefers the phone's.
    private boolean hidden, focused; private String told;
    private boolean hide() { return (softKeys() || app.softOn()) && !app.phoneBar(); }
    @Override public boolean phoneBar() { WindowInsets i = getWindow().getDecorView().getRootWindowInsets(); return i == null ? softKeys() : i.getStableInsetBottom() > 0; }
    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); focused = on; told = null; if (on) { theme(); tell(); } }
    private void tell() {
        if (!focused || !softKeys()) return; String[] w = app.phoneWords(); String all = w[0] + "\n" + w[1] + "\n" + w[2]; if (all.equals(told)) return; told = all; send(w);
    }
    private void send(String[] w) {
        try { sendBroadcast(new Intent("android.intent.action.CHANGE_NAV_BAR").putExtra("left", w[0]).putExtra("center", w[1]).putExtra("right", w[2]).putExtra("from_package", getPackageName())); } catch (SecurityException e) { /* not a phone that listens */ }
    }


    private boolean dark; private int page;
    @Override public String friend() { return Remind.notes(this); }
    @Override public void friend(String t) { getSharedPreferences("coach", 0).edit().putString("notes", t).apply(); }
    @Override public int accent() { return Remind.accent(this); }
    /** The parts the app doesn't draw itself: the bar at the top, the edges and the text box. */
    private void theme() {
        dark = app.s.dark; page = app.page(); android.view.Window w = getWindow();
        w.setStatusBarColor(page); w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(page));
        View v = w.getDecorView(); int f = v.getSystemUiVisibility(), light = 0x2000;     // dark clock and icons on a light bar
        int gone = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY, lightBar = 0x10; hidden = hide();
        f &= ~(light | lightBar | gone); if (!dark) f |= light | lightBar; if (hidden) f |= gone;
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS); w.setNavigationBarColor(page); v.setSystemUiVisibility(f);
        box.setTextColor(app.ink());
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
            c = canvas; c.drawColor(app.page());
            c.save(); c.translate(ox, 0); c.scale(k, k);
            app.draw(this);
            c.restore();
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_UP) app.tap((e.getX() - ox) / k, e.getY() / k);
            return true;
        }
        void cameraBox(FrameLayout.LayoutParams p) { p.leftMargin = Math.round(ox); p.topMargin = Math.round(29 * k); p.width = Math.round(240 * k); p.height = Math.round(app.cameraHeight(getHeight() / k) * k); }
        /** Puts the real text box exactly inside the drawn one. */
        void place() {
            float[] f = App.FIELD;
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) box.getLayoutParams();
            p.leftMargin = Math.round(ox + (f[0] + 7) * k); p.topMargin = Math.round(f[1] * k);
            p.width = Math.round((f[2] - 14) * k); p.height = Math.round(f[3] * k);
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
        private final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);      // the weight Material You uses for its bold
        private void font(float size, boolean bold) { text.setTextSize(size); text.setTypeface(bold ? app.s.you ? MEDIUM : Typeface.DEFAULT_BOLD : Typeface.DEFAULT); }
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
