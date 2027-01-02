package com.t9tools.podbooth;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** The one window: a sheet to draw on, the pages on top of each other, and the keys. */
public final class MainActivity extends Activity {
    static final String VERSION = "0.1.0"; Look look; Prefs prefs; Db db; Player player; Loads loads; final Handler main = new Handler(Looper.getMainLooper()); final ArrayList<Page> pages = new ArrayList<>(); final SoftKeys soft = new SoftKeys(); final float[] levels = new float[2]; private Sheet sheet; private FrameLayout frame;
    /** Seconds since the last picture. */ float dt; int winding; private boolean front, focused; private String told, note; private long noteAt, shownAt; private Page before; private float enter = 1; private int way;
    private final Runnable changed = () -> { if (front) { for (Page p : pages) p.refresh(); redraw(); } }, drawn = this::redraw, loaded = () -> { if (!front) return; if (loads.full) { loads.full = false; note("There's no room left for downloads"); } Page p = page(); if (p != null) p.refresh(); redraw(); };
    private final Runnable played = new Runnable() { private long ep; private boolean on; @Override public void run() { long e = player.ep == null ? 0 : player.ep.id; if (e != ep || on != player.playing()) { ep = e; on = player.playing(); if (front) for (Page p : pages) p.refresh(); } if (player.message != null && front && !(page() instanceof PlayPage)) { note(player.message); player.message = null; } redraw(); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); prefs = new Prefs(this); db = Db.get(this); player = Player.get(this); loads = Loads.get(this); look = new Look(this); frame = new FrameLayout(this); frame.setBackgroundColor(0xFF1B0D06); sheet = new Sheet(this); frame.addView(sheet, new FrameLayout.LayoutParams(-1, -1)); setContentView(frame); setVolumeControlStream(AudioManager.STREAM_MUSIC); getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING); pages.add(new HomePage(this)); if ("play".equals(getIntent().getAction()) && player.has()) pages.add(new PlayPage(this)); sheet.requestFocus(); Fresh.plan(this); db.tidy();
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if ("play".equals(i.getAction()) && player.has()) playing(); }
    @Override protected void onStart() { super.onStart(); front = true; player.watchers.add(played); loads.watchers.add(loaded); Fresh.watchers.add(changed); changed.run(); if (Fresh.last == 0 || SystemClock.elapsedRealtime() - Fresh.last > 45 * 60000L) Fresh.all(this, null); }
    @Override protected void onStop() { front = false; player.watchers.remove(played); loads.watchers.remove(loaded); Fresh.watchers.remove(changed); super.onStop(); }
    @Override protected void onDestroy() { main.removeCallbacksAndMessages(null); super.onDestroy(); }

    // ---- pages
    Page page() { return pages.isEmpty() ? null : pages.get(pages.size() - 1); }
    void go(Page p) { Page was = page(); if (was != null) was.closed(); start(was, p.over() ? 0 : 1); pages.add(p); p.opened(); redraw(); }
    void swap(Page p) { Page was = page(); was.closed(); pages.remove(was); start(was, 1); pages.add(p); p.opened(); redraw(); }
    void back() { if (pages.size() < 2) { moveTaskToBack(true); return; } Page was = pages.remove(pages.size() - 1); was.closed(); start(was, was.over() ? 0 : -1); page().refresh(); page().opened(); redraw(); }
    private void start(Page was, int w) { before = w == 0 ? null : was; way = w; enter = w == 0 ? 1 : 0; }
    /** Plays an episode and shows the machine. */
    void play(Ep e) { player.play(e); playing(); askNotes(); }
    void playing() { for (int i = pages.size() - 1; i > 0; i--) if (pages.get(i) instanceof PlayPage) { if (i == pages.size() - 1) return; Page p = page(); p.closed(); while (pages.size() > i + 1) pages.remove(pages.size() - 1); start(p, 1); redraw(); return; } go(new PlayPage(this)); }
    private void askNotes() { if (Build.VERSION.SDK_INT >= 33 && !prefs.is("asked", false) && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) { prefs.set("asked", true); requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1); } }
    void note(String s) { note = s; noteAt = SystemClock.uptimeMillis(); redraw(); main.postDelayed(drawn, 2700); }
    void redraw() { if (sheet != null) sheet.postInvalidateOnAnimation(); tell(); }
    Bitmap cover(Ep e) { return cover(e.picture(), e.showTitle); } Bitmap cover(Show s) { return cover(s.art, s.title); } Bitmap cover(String art, String name) { return Covers.get(this).cover(art == null ? "" : art, name == null ? "" : name, drawn, true); }
    String about(Show s) { return s.about; }
    void volume(int d) { AudioManager a = (AudioManager) getSystemService(AUDIO_SERVICE); int most = a.getStreamMaxVolume(AudioManager.STREAM_MUSIC), now = Math.max(0, Math.min(most, a.getStreamVolume(AudioManager.STREAM_MUSIC) + d)); try { a.setStreamVolume(AudioManager.STREAM_MUSIC, now, 0); } catch (SecurityException ignored) { } note("Volume " + now + " of " + most); }

    // ---- lists from and for other apps
    void bring() { try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 7); } catch (ActivityNotFoundException e) { note("This phone has no file picker"); } }
    @Override protected void onActivityResult(int r, int ok, Intent i) { super.onActivityResult(r, ok, i); if (r == 7 && ok == RESULT_OK && i != null && i.getData() != null) bring(i.getData()); }
    void bring(Uri u) { List<Show> l; try (InputStream in = getContentResolver().openInputStream(u)) { l = Feed.opml(in); } catch (Exception e) { l = new ArrayList<>(); } if (l.isEmpty()) { note("There are no shows in that file"); return; } int n = 0; for (Show s : l) { Show k = db.byFeed(s.feed); if (k == null) k = db.save(s); if (!k.followed) { db.follow(k, true); n++; } } final int got = n; note(got + (got == 1 ? " show" : " shows") + " added. Getting their episodes."); Fresh.all(this, () -> note("Your shows are ready")); }
    void export() { List<Show> l = db.shelf(); if (l.isEmpty()) { note("Your shelf is empty"); return; } String s = Feed.opml(l); try { if (Build.VERSION.SDK_INT >= 29) { ContentValues v = new ContentValues(); v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "Podbooth shows.opml"); v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/x-opml"); v.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS); Uri u = getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v); try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(s.getBytes("UTF-8")); } note("Saved in the Download folder"); } else note("This needs Android 10"); } catch (Exception e) { note("It couldn't be saved"); } }

    // ---- keys
    private final Runnable menuAlone = () -> { int k = soft.waited(SystemClock.uptimeMillis()); if (k >= 0) softKey(k); }; private boolean held; private Page typed;
    private void softKey(int k) { key(k == 0 ? Page.SOFTL : k == 1 ? Page.OK : Page.SOFTR, false); }
    private static int map(int c) { if (c >= 7 && c <= 16) return c - 7; if (c >= 144 && c <= 153) return c - 144; switch (c) { case KeyEvent.KEYCODE_DPAD_UP: return Page.UP; case KeyEvent.KEYCODE_DPAD_DOWN: return Page.DOWN; case KeyEvent.KEYCODE_DPAD_LEFT: return Page.LEFT; case KeyEvent.KEYCODE_DPAD_RIGHT: return Page.RIGHT; case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: return Page.OK; case KeyEvent.KEYCODE_BACK: return Page.BACK; case KeyEvent.KEYCODE_STAR: case KeyEvent.KEYCODE_NUMPAD_MULTIPLY: return Page.STAR; case KeyEvent.KEYCODE_POUND: return Page.POUND; default: return -1; } }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(), k = map(c); boolean down = e.getAction() == KeyEvent.ACTION_DOWN, again = e.getRepeatCount() > 0; String n = KeyEvent.keyCodeToString(c); if (soft.mine(c, n)) { if (down && !again) { int s = soft.press(c, n, SystemClock.uptimeMillis()); if (s >= 0) softKey(s); else if (s == SoftKeys.WAIT) main.postDelayed(menuAlone, 200); } return true; }
        if (page() instanceof TypePage) { if (k == Page.BACK) { if (down) typed = page(); else if (typed == page() && !e.isCanceled()) back(); return true; } if (k == Page.OK) { if (down && !again) key(k, false); return true; } return super.dispatchKeyEvent(e); }
        if (k < 0) return super.dispatchKeyEvent(e);
        if ((k == Page.LEFT || k == Page.RIGHT) && page() instanceof PlayPage && player.has()) { if (down && !again) held = false; else if (down) { held = true; winding = k == Page.RIGHT ? 1 : -1; if (e.getRepeatCount() % 3 == 0) ((PlayPage) page()).wind(winding); redraw(); } else { if (!held) key(k, false); held = false; redraw(); } return true; }
        if (!down) return true; if (again && (k < Page.UP || k > Page.RIGHT)) return true; key(k, again); return true;
    }
    void key(int k, boolean again) { Page p = page(); if (p == null) return; if (k == 0 && !(p instanceof TypePage)) { if (player.has()) player.toggle(); else note("Nothing to play yet"); redraw(); return; } boolean did = p.key(k, again); if (!did && k == Page.BACK) back(); redraw(); }

    // ---- the phone's own bars, the same way as in the other T9Tools apps
    private void bars() { Window w = getWindow(); w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS); w.setStatusBarColor(0); w.setNavigationBarColor(0xFF140904); w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY); }
    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); focused = on; told = null; if (on) { bars(); tell(); redraw(); } }
    private void tell() { if (!focused || "".equals(told) || KeyEvent.keyCodeFromString("KEYCODE_MULTIFUNC_LEFT") <= 0) return; told = ""; try { sendBroadcast(new Intent("android.intent.action.CHANGE_NAV_BAR").putExtra("left", "").putExtra("center", "").putExtra("right", "").putExtra("from_package", getPackageName())); } catch (SecurityException ignored) { } }

    // ---- drawing
    private float scale = 1, ox, oy; float px(float v) { int w = getResources().getDisplayMetrics().widthPixels; return v * (sheet != null && sheet.getWidth() > 0 ? scale : w / 480f); }
    void put(View v, float x, float y, float w, float h) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams((int) px(w), (int) px(h)); p.leftMargin = (int) (ox + px(x)); p.topMargin = (int) (oy + px(y)); if (v.getParent() == null) frame.addView(v, p); } void take(View v) { frame.removeView(v); sheet.requestFocus(); }
    private final class Sheet extends View {
        private final Runnable next = this::invalidate; Sheet(Context c) { super(c); setFocusable(true); setFocusableInTouchMode(true); if (Build.VERSION.SDK_INT >= 26) setDefaultFocusHighlightEnabled(false); }
        @Override protected void onSizeChanged(int w, int h, int a, int b) { scale = Math.min(w / 480f, h / 854f); ox = (w - 480 * scale) / 2; oy = (h - 854 * scale) / 2; }
        @Override protected void onDraw(Canvas k) {
            long now = SystemClock.uptimeMillis(); dt = Math.max(.001f, Math.min(.05f, (now - shownAt) / 1000f)); shownAt = now; removeCallbacks(next); Page p = page(); if (p == null) return; player.levels(levels); k.save(); k.translate(ox, oy); k.scale(scale, scale); k.clipRect(0, 0, 480, 854); boolean more = false;
            if (enter < 1) { enter = Math.min(1, enter + dt / .2f); float e = 1 - (1 - enter) * (1 - enter) * (1 - enter); if (before != null) { before.draw(k); int a = k.saveLayerAlpha(0, 0, 480, 854, Math.round(255 * e)); k.translate(way * (1 - e) * 60, 0); p.draw(k); k.restoreToCount(a); } else p.draw(k); more = true; if (enter >= 1) before = null; }
            else { if (p.over() && pages.size() > 1) pages.get(pages.size() - 2).draw(k); p.draw(k); }
            keys(k, p.soft()); if (note != null) { long t = now - noteAt; if (t > 2600) note = null; else { float f = Math.min(1, Math.min(t / 130f, (2600 - t) / 250f)); note(k, Math.max(0, f)); if (t < 150 || t > 2300) more = true; } } k.restore();
            int w = more ? 16 : p.moving(); if (w > 0 && front) { if (w <= 16) postInvalidateOnAnimation(); else postDelayed(next, w); }
        }
        private final Shader foot = new LinearGradient(0, 798, 0, 854, new int[]{0x000C0502, 0xEB0C0502, 0xEB0C0502}, new float[]{0, .35f, 1}, Shader.TileMode.CLAMP);
        private void keys(Canvas k, String[] s) { Look q = look; q.p.setStyle(Paint.Style.FILL); q.p.setColor(-1); q.p.setShader(foot); k.drawRect(0, 798, 480, 854, q.p); q.p.setShader(new LinearGradient(0, 0, 0, 38, 0xBF0A0402, 0x000A0402, Shader.TileMode.CLAMP)); k.drawRect(0, 0, 480, 38, q.p); q.p.setShader(null); if (!s[0].isEmpty()) { q.box(k, 10, 808, q.wide(s[0], 20, true) + 32, 36, 18, 0xD9140B07); q.say(k, s[0], 26, 833, 20, true, Look.CREAM, 0); } if (!s[1].isEmpty()) { float w = q.wide(s[1], 20, true) + 32; q.box(k, 240 - w / 2, 808, w, 36, 18, Look.HOT); q.say(k, s[1], 256 - w / 2, 833, 20, true, -1, 0); } if (!s[2].isEmpty()) { float w = q.wide(s[2], 20, true) + 32; q.box(k, 470 - w, 808, w, 36, 18, 0xD9140B07); q.say(k, s[2], 486 - w, 833, 20, true, Look.CREAM, 0); } }
        private void note(Canvas k, float f) { Look q = look; android.text.TextPaint t = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG); t.setTypeface(q.bold); t.setTextSize(20); t.setColor(0xFF2A140A); android.text.StaticLayout l = android.text.StaticLayout.Builder.obtain(note, 0, note.length(), t, 380).setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setIncludePad(false).build(); float w = 0; for (int i = 0; i < l.getLineCount(); i++) w = Math.max(w, l.getLineWidth(i)); float h = l.getHeight() + 24, y = 44 - (1 - f) * 20; int a = k.saveLayerAlpha(0, 0, 480, 200, Math.round(255 * f)); q.box(k, 240 - w / 2 - 20, y + 3, w + 40, h, 20, 0x60000000); q.box(k, 240 - w / 2 - 20, y, w + 40, h, 20, 0xFFFFD596); k.translate(50, y + 12); l.draw(k); k.restoreToCount(a); }
    }
}
