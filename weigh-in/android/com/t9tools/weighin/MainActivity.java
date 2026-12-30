package com.t9tools.weighin;

import android.app.Activity;
import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.util.AtomicFile;
import android.view.*;
import java.io.*;
import java.util.*;

/** The thin Android layer: keys in, drawing out, files. Everything else is in App. */
public class MainActivity extends Activity implements Host {
    private static final int PICK = 1, CREATE = 2, NOTE = 3;
    private static final Uri DOWNLOADS = Uri.parse("content://media/external/downloads");
    private App app;
    private View view;
    private String pendingCsv;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        app = new App(this); if (spare) { app.recovered(); spare = false; }
        // a reminder that starts the app, but not one that's only being gone back to
        if (b == null && (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) opened = getIntent();
        view = new Screen(this);
        setContentView(view);
        theme();
    }
    @Override protected void onPause() { super.onPause(); if (app.pause()) Remind.set(this, true, app.s.remindAt); if (told != null && !told.equals("\n\n")) send(new String[]{"", "", ""}); told = null; }     // leaves the phone's bar clean for what opens next
    @Override protected void onResume() { super.onResume(); app.resume(); reminder(); if (app.s.remind && !app.guide.on()) Remind.set(this, true, app.s.remindAt);
        ((android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(1);      // it has done its job
        keep(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); opened = i; }
    private Intent opened;
    /** Tapping the coach's message opens the chat with it. */
    private void reminder() { Intent i = opened; opened = null; if (i == null || !i.getBooleanExtra("weigh", false)) return; String said = i.getStringExtra("said"); if (said == null) app.weighNow(); else app.fromCoach(said, i.getIntExtra("at", now())); }

    // ---- The daily reminder
    @Override public void remind(boolean on) {
        Remind.set(this, on, app.s.remindAt); if (!on) return;
        String post = "android.permission.POST_NOTIFICATIONS";      // Android 13 and up asks first
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(post) != android.content.pm.PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{post}, NOTE);
        else if (!Remind.allowed(this)) blocked();
    }
    private void blocked() { Remind.set(this, false, 0); app.remindBlocked(); }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { if (code == NOTE && r.length > 0 && r[0] != android.content.pm.PackageManager.PERMISSION_GRANTED) blocked(); }

    // ---- The three keys under the screen, handled the same way as in Launchpad and Pocketbook
    private static final boolean SOFT_KEYS = KeyEvent.keyCodeFromString("KEYCODE_MULTIFUNC_LEFT") > 0;      // asked once, because every redraw wants to know
    @Override public boolean softKeys() { return SOFT_KEYS; }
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
        if (softKey(e.getKeyCode(), e)) return true;
        int k = map(e.getKeyCode());
        if (k < 0) return super.dispatchKeyEvent(e);
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            boolean arrow = k >= App.UP && k <= App.RIGHT;
            if (e.getRepeatCount() == 0 || arrow) app.key(k);
        }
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
            case KeyEvent.KEYCODE_STAR: case KeyEvent.KEYCODE_POUND: case KeyEvent.KEYCODE_PERIOD: case KeyEvent.KEYCODE_NUMPAD_DOT:
            case KeyEvent.KEYCODE_NUMPAD_MULTIPLY: return App.POINT;
            case KeyEvent.KEYCODE_DEL: case KeyEvent.KEYCODE_CLEAR: return App.DEL;
            default: return -1;
        }
    }

    // ---- Host
    @Override public int now() { return Remind.now(); }
    @Override public int today() {
        int now = Remind.now(); return (now - Dates.mod(now, 1440)) / 1440;
    }
    private String saved; private boolean spare;      // saved: what the file holds now. spare: the log came from the spare copy
    @Override public String load() { String t = saved = Remind.read(this, false); if (t == null && (t = Remind.read(this, true)) != null) spare = true; return t; }
    /** Once a day, a spare copy of the log. The writing is done in the background. */
    private void keep() {
        if (app.guide.on() || app.s.kg.isEmpty() || !Remind.keepNow(this)) return; final String log = app.s.toCsv(false); final Context c = getApplicationContext();
        new Thread() { @Override public void run() { Remind.keep(c, log); } }.start();
    }
    @Override public void erased() { Remind.keep(this, null); }
    @Override public void save(String d) {
        if (d.equals(saved)) return;      // nothing changed, so leave the storage alone
        AtomicFile f = Remind.file(this); FileOutputStream o = null;
        try { o = f.startWrite(); o.write(d.getBytes("UTF-8")); f.finishWrite(o); saved = d; }
        catch (IOException e) {
            if (o != null) f.failWrite(o);
            android.widget.Toast.makeText(this, "Couldn't save. Is the phone's storage full?", android.widget.Toast.LENGTH_LONG).show();
        }
    }
    @Override public void exit() { finish(); }
    @Override public void redraw() { if (view == null) return; if (app.page() != page || app.s.dark != dark || hide() != hidden) theme(); tell(); view.invalidate(); }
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
    @Override public void friend(String t) { getSharedPreferences("coach", 0).edit().putString("notes", t).apply(); }      // written in the background while the app is open
    @Override public int accent() { return Remind.accent(this); }
    /** The parts the app doesn't draw itself: the bar at the top, the edges. */
    private void theme() {
        dark = app.s.dark; page = app.page(); android.view.Window w = getWindow();
        w.setStatusBarColor(page); w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(page));
        View v = w.getDecorView(); int f = v.getSystemUiVisibility(), light = 0x2000;     // dark clock and icons on a light bar
        int gone = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY, lightBar = 0x10; hidden = hide();
        f &= ~(light | lightBar | gone); if (!dark) f |= light | lightBar; if (hidden) f |= gone;
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS); w.setNavigationBarColor(page); v.setSystemUiVisibility(f);
    }

    @Override public void export(String name, String csv, boolean share) {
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
            if (c != null) try { if (c.moveToFirst()) name = c.getString(0); } finally { c.close(); }
        } catch (Exception e) {
            if (u != null) try { getContentResolver().delete(u, null, null); } catch (Exception ignored) { }
            app.exported(null); return;
        }
        if (!share) { app.exported("Downloads as " + name); return; }
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, u).putExtra(Intent.EXTRA_SUBJECT, name)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri(name, u));
        try { startActivity(Intent.createChooser(i, "Share CSV").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
        catch (Exception e) { app.exported("Downloads as " + name); }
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
            Cursor c = getContentResolver().query(DOWNLOADS, new String[]{"_id"}, "_display_name LIKE 'weigh-in%.csv'", null, "date_added DESC");
            if (c != null) try { if (c.moveToFirst()) t = read(ContentUris.withAppendedId(DOWNLOADS, c.getLong(0))); } finally { c.close(); }
        } catch (Exception ignored) { }
        app.picked(t);
    }
    @Override protected void onActivityResult(int code, int result, Intent d) {
        if (result != RESULT_OK || d == null || d.getData() == null) return;
        if (code == PICK) app.picked(read(d.getData()));
        else if (code == CREATE) {      // Android may have closed the app meanwhile, and then the backup is made again
            try { write(d.getData(), pendingCsv != null ? pendingCsv : app.s.toCsv(true)); app.exported("the place you picked"); } catch (Exception e) { app.exported(null); }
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

    // ---- Drawing
    private final class Screen extends View implements Gfx {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG),
                text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();
        private Canvas c; private float k = 1, ox;

        Screen(Context x) {
            super(x);
            stroke.setStyle(Paint.Style.STROKE); stroke.setStrokeCap(Paint.Cap.ROUND); stroke.setStrokeJoin(Paint.Join.ROUND);
            text.setLinearText(true);
        }
        @Override protected void onSizeChanged(int w, int h, int a, int b) {
            k = Math.max(0.1f, Math.min(w / 240f, h / 290f)); ox = (w - 240 * k) / 2;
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
