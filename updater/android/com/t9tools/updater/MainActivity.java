package com.t9tools.updater;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.net.*;
import android.os.*;
import android.view.*;
import java.io.*;
import java.util.*;

/** The thin Android layer: keys in, drawing out, and questions about the phone. The screens are in App, the updating is in Work. */
public class MainActivity extends Activity implements Host {
    private App app; private Screen view; boolean front;
    /** The app while it's open. */
    static MainActivity live;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); app = new App(this); live = this; if (Work.job != null && !Work.job.over()) app.job = Work.job; view = new Screen(this); setContentView(view); theme(); view.requestFocus(); Daily.schedule(this);
    }
    @Override protected void onDestroy() { super.onDestroy(); if (live == this) live = null; }
    @Override protected void onResume() { super.onResume(); front = true; icons.clear(); app.resume(); Daily.seen(this); Work.front(this); }
    @Override protected void onPause() { super.onPause(); front = false; if (told != null && !told.equals("\n\n")) send(new String[]{"", "", ""}); told = null; }     // leaves the phone's bar clean for what opens next
    void progress() {
        Job j = Work.job; boolean done = j != null && j.over(); if (done) icons.clear(); app.progress(j);
        if (j != null && !done) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    // ---- The keys. The three under the screen work the same way as in Launchpad and the other apps.
    @Override public boolean softKeys() { return KeyEvent.keyCodeFromString("KEYCODE_MULTIFUNC_LEFT") > 0; }
    private final Handler later = new Handler(Looper.getMainLooper());
    private final Runnable menuAlone = new Runnable() { @Override public void run() { if (app.soft.waited(SystemClock.uptimeMillis()) >= 0) app.key(App.SOFT + 2); } };      // a Menu key of its own opens the settings
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(), k = map(c); boolean down = e.getAction() == KeyEvent.ACTION_DOWN, first = e.getRepeatCount() == 0; String n = KeyEvent.keyCodeToString(c);
        if (app.soft.mine(c, n)) { if (down && first) { int s = app.soft.press(c, n, SystemClock.uptimeMillis()); if (s >= 0) app.key(App.SOFT + s); else if (s == SoftKeys.WAIT) later.postDelayed(menuAlone, 200); } return true; }
        if (k < 0) return super.dispatchKeyEvent(e); if (down && (first || k == App.UP || k == App.DOWN)) app.key(k); return true;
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


    // ---- Updating
    @Override public String list() { return Phone.saved(this); }
    @Override public long checked() { return Phone.checked(this); }
    @Override public int code(String p) { return Phone.code(this, p); }
    @Override public String version(String p) { android.content.pm.PackageInfo i = Phone.info(this, p); return i == null || i.versionName == null ? "" : i.versionName; }
    private final Map<String, Boolean> ours = new HashMap<>();
    @Override public boolean ours(String p) { android.content.pm.PackageInfo i = Phone.info(this, p); if (i == null) return true; String k = p + i.lastUpdateTime; Boolean b = ours.get(k); if (b == null) ours.put(k, b = Trust.signed(p, Phone.signer(this, p))); return b; }
    @Override public boolean fits(Catalog.Entry e) { return Phone.fits(e); }
    @Override public String self() { return getPackageName(); }
    @Override public void check() { final Context c = getApplicationContext(); new Thread("check") { @Override public void run() { final String w = Net.check(c); later.post(new Runnable() { @Override public void run() { if (!isDestroyed()) app.checkedNow(w); } }); } }.start(); }
    @Override public boolean metered() { return ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).isActiveNetworkMetered(); }
    @Override public boolean mayInstall() { return getPackageManager().canRequestPackageInstalls(); }
    @Override public void openMayInstall() { if (!start(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())))) start(new Intent(android.provider.Settings.ACTION_SECURITY_SETTINGS)); }
    @Override public void start(String[] p) { Work.begin(this, p); }
    @Override public void stop() { Work.stop(); }
    @Override public void answer() { Work.ask(this); }
    @Override public void open(String p) { Intent i = getPackageManager().getLaunchIntentForPackage(p); if (i != null) start(i); else start(new Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS)); }
    @Override public void schedule() { Daily.schedule(this); }
    private boolean start(Intent i) { try { startActivity(i); return true; } catch (RuntimeException e) { return false; } }

    // ---- Notifications
    private static final String POST = "android.permission.POST_NOTIFICATIONS"; private static final int NOTE = 7;
    @Override public void askNotices() { if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(POST) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{POST}, NOTE); else if (!Work.notices(this).areNotificationsEnabled()) app.noticesOff(); }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { if (code == NOTE && r.length > 0 && r[0] != PackageManager.PERMISSION_GRANTED) app.noticesOff(); }
    @Override public void openNotices() { start(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())); }

    // ---- The rest of Host
    private int accent = -1;
    @Override public int accent() { if (accent == -1) { accent = 0; if (Build.VERSION.SDK_INT >= 31) try { accent = getColor(android.R.color.system_accent1_600); } catch (RuntimeException e) { /* not on this phone */ } } return accent; }
    @Override public long now() { return System.currentTimeMillis(); }
    @Override public boolean h24() { return android.text.format.DateFormat.is24HourFormat(this); }
    @Override public String load() { return Phone.read(Phone.settings(this)); }
    @Override public void save(String d) { try { Phone.write(Phone.settings(this), d); } catch (IOException e) { /* the settings stay as they were */ } }
    @Override public void exit() { finish(); }
    @Override public void redraw() { if (view == null) return; if (app.page() != page || !app.onPhone() != hidden) theme(); tell(); view.invalidate(); }

    // ---- The bar at the bottom. Hidden while the app shows its own soft key labels, or given our words when the user prefers the phone's.
    private boolean hidden, focused; private String told;
    @Override public boolean phoneBar() { if (!softKeys()) return false; WindowInsets i = getWindow().getDecorView().getRootWindowInsets(); return i == null || i.getStableInsetBottom() > 0; }
    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); focused = on; told = null; if (on) { theme(); tell(); } }
    private void tell() { if (!focused || !softKeys()) return; String[] w = app.phoneWords(); String all = w[0] + "\n" + w[1] + "\n" + w[2]; if (all.equals(told)) return; told = all; send(w); }
    private void send(String[] w) { try { sendBroadcast(new Intent("android.intent.action.CHANGE_NAV_BAR").putExtra("left", w[0]).putExtra("center", w[1]).putExtra("right", w[2]).putExtra("from_package", getPackageName())); } catch (SecurityException e) { /* not a phone that listens */ } }
    private int page; private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private void theme() {
        page = app.page(); hidden = !app.onPhone(); Window w = getWindow(); w.setStatusBarColor(page); w.setNavigationBarColor(page); w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(page));
        int f = View.SYSTEM_UI_FLAG_LAYOUT_STABLE; if (!app.dark()) f |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR; if (hidden) f |= View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY; w.getDecorView().setSystemUiVisibility(f);
    }
    /** The apps' own icons, drawn once at the size they're shown. */
    private final Map<String, Bitmap> icons = new HashMap<>();
    private Bitmap picture(String p, int px) {
        String k = p + px; if (icons.containsKey(k)) return icons.get(k); Bitmap b = null;
        try { Drawable d = getPackageManager().getApplicationIcon(p); b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, px, px); d.draw(new Canvas(b)); } catch (PackageManager.NameNotFoundException | RuntimeException e) { b = null; } icons.put(k, b); return b;
    }
    private static final ColorFilter GREY; static { ColorMatrix m = new ColorMatrix(); m.setSaturation(0); GREY = new ColorMatrixColorFilter(m); }
    private final Paint image = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);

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
            setFocusable(true); setFocusableInTouchMode(true);
            // no grey tint over the screen while it holds the focus (Android 8 and up)
            try { View.class.getMethod("setDefaultFocusHighlightEnabled", boolean.class).invoke(this, false); } catch (Exception ignored) { }
        }
        @Override protected void onSizeChanged(int w, int h, int b, int a) {
            k = Math.max(0.1f, Math.min(w / 240f, h / 290f)); ox = (w - 240 * k) / 2;
        }
        @Override protected void onDraw(Canvas canvas) {
            c = canvas; c.drawColor(page);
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
        private void font(float size, boolean bold) { text.setTextSize(size); text.setTypeface(bold ? app.you() ? medium : Typeface.DEFAULT_BOLD : Typeface.DEFAULT); }
        @Override public float measure(String s, float size, boolean bold) { font(size, bold); return text.measureText(s); }
        @Override public void text(String s, float x, float y, float size, boolean bold, int col, int align) {
            font(size, bold); text.setColor(col);
            float w = align == LEFT ? 0 : text.measureText(s);
            c.drawText(s, align == CENTER ? x - w / 2 : x - w, y, text);
        }
        @Override public boolean icon(String pkg, float x, float y, float z, boolean grey) {
            Bitmap b = picture(pkg, Math.round(z * k)); if (b == null) return false; r.set(x, y, x + z, y + z); image.setColorFilter(grey ? GREY : null); c.drawBitmap(b, null, r, image); return true;
        }
        @Override public void clip(float x, float y, float w, float h) { c.save(); c.clipRect(x, y, x + w, y + h); }
        @Override public void unclip() { c.restore(); }
    }
}
