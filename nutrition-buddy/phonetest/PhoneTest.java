package com.t9tools.nutrition;
import android.app.*; import android.content.*; import android.graphics.*; import android.hardware.Camera; import android.net.Uri; import android.view.*; import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*; import java.io.*; import java.util.*;
import static org.junit.Assert.*;
/** The real Android layer on a simulated Android 14 phone: the camera picture, saved photos, and the answer Google gives to a key that's wrong. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34, qualifiers = "w320dp-h569dp-xhdpi", shadows = {PhoneTest.Yuv.class}) @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PhoneTest {
  /** The simulator can't make JPEGs from camera pictures, so this does it, in grey. */
  @Implements(YuvImage.class) public static class Yuv { byte[] d; int w; @Implementation protected void __constructor__(byte[] b, int f, int w, int h, int[] s) { d = b; this.w = w; }
    @Implementation protected boolean compressToJpeg(Rect r, int q, OutputStream o) { int[] p = new int[r.width() * r.height()]; for (int y = 0, i = 0; y < r.height(); y++) for (int x = 0; x < r.width(); x++) { int v = d[(y + r.top) * w + x + r.left] & 255; p[i++] = Color.rgb(v, v, v); } return Bitmap.createBitmap(p, r.width(), r.height(), Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.JPEG, q, o); } }
  static void press(Activity a, int... k) { for (int c : k) { a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, c)); a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, c)); ShadowLooper.idleMainLooper(); } }
  static Object get(Object o, String n) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
  static void set(Object o, String n, Object v) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); f.set(o, v); }
  /** Bright in one corner of the picture as the sensor sees it, dark elsewhere, no colour. */
  static byte[] nv21(int w, int h) { byte[] d = new byte[w * h * 3 / 2]; Arrays.fill(d, w * h, d.length, (byte) 128); for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) d[y * w + x] = (byte) (x < w / 2 && y < h / 2 ? 220 : 40); return d; }
  static int light(Bitmap b, double x, double y) { return Color.green(b.getPixel((int) (b.getWidth() * x), (int) (b.getHeight() * y))); }
  static void corner(byte[] j, boolean left, boolean top, String m) { Bitmap b = BitmapFactory.decodeByteArray(j, 0, j.length); for (int i = 0; i < 4; i++) { boolean l = i % 2 == 0, t = i < 2; int v = light(b, l ? .2 : .8, t ? .2 : .8); assertTrue(m + " " + i + " " + v, l == left && t == top ? v > 180 : v < 90); } }
  static Bitmap size(byte[] j) { return BitmapFactory.decodeByteArray(j, 0, j.length); }
  @Test public void frames() {
    byte[] d = nv21(1280, 960); byte[] j = Photos.frame(d, 1280, 960, 90, .75f); Bitmap b = size(j); assertEquals(.75, b.getWidth() / (double) b.getHeight(), .01); assertTrue(b.getHeight() >= 1270 && j.length < 600000); corner(j, false, true, "turned 90"); corner(Photos.frame(d, 1280, 960, 0, 1.33f), true, true, "upright"); corner(Photos.frame(d, 1280, 960, 270, .75f), true, false, "turned 270");
    b = size(Photos.frame(nv21(1280, 720), 1280, 720, 90, 1.2f)); assertEquals("only what's on screen", 1.2, b.getWidth() / (double) b.getHeight(), .02);
  }
  @Test public void savedPhoto() throws Exception {
    Context c = RuntimeEnvironment.getApplication(); Bitmap b = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888); Canvas q = new Canvas(b); q.drawColor(0xFF202020); Paint p = new Paint(); p.setColor(0xFFF0F0F0); q.drawRect(0, 0, 2000, 1500, p); File f = new File(c.getCacheDir(), "p.jpg"); try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.JPEG, 90, o); }
    byte[] j = Photos.saved(c, Uri.fromFile(f)); assertEquals(1280, size(j).getWidth()); corner(j, true, true, "saved"); File t = new File(c.getCacheDir(), "t.jpg"); try (FileOutputStream o = new FileOutputStream(t)) { o.write("hello".getBytes()); } assertNull(Photos.saved(c, Uri.fromFile(t))); assertNull(Photos.saved(c, Uri.fromFile(new File("/nowhere"))));
  }
  static int trouble(MainActivity a, String url) { try { a.net().send("POST", url, new String[]{"Content-Type", "application/json"}, "{}", 700); return 0; } catch (IOException e) { System.out.println(e); return Meal.kind(e); } }
  @Test public void badConnections() throws Exception {
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get(); final java.net.ServerSocket s = new java.net.ServerSocket(0, 5, java.net.InetAddress.getLoopbackAddress()); String at = "http://127.0.0.1:" + s.getLocalPort() + "/"; assertEquals(Meal.SLOW, trouble(a, at));
    Thread t = new Thread() { public void run() { try { s.accept().close(); while (true) { java.net.Socket c = s.accept(); c.getInputStream().read(); c.close(); } } catch (IOException e) { /* done */ } } }; t.start(); assertEquals(Meal.DROPPED, trouble(a, at)); s.close(); t.join(5000); assertEquals(Meal.OFFLINE, trouble(a, at));
    App p = (App) get(a, "app"); int on = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON; set(p, "looksAt", new Meal(a.net(), "K")); p.screen = App.WAIT; a.redraw(); assertTrue("screen stays on", (a.getWindow().getAttributes().flags & on) != 0); p.screen = App.HOME; a.redraw(); assertEquals(0, a.getWindow().getAttributes().flags & on);
  }
  @Test public void app() throws Exception {
    Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions("android.permission.CAMERA"); Camera.CameraInfo ci = new Camera.CameraInfo(); ci.facing = 0; ci.orientation = 90; ShadowCamera.addCameraInfo(0, ci);
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get(); App p = (App) get(a, "app"); if (p.guide.on()) p.guide.quit(); p.dlg = null; p.s.offered = p.s.mealOk = true; set(a, "key", "AIzaSyNotARealKey000000000000000000000");
    ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(5)); press(a, KeyEvent.KEYCODE_STAR); assertEquals(App.SCAN, p.screen); press(a, KeyEvent.KEYCODE_DPAD_CENTER); assertEquals(App.MEAL, p.screen); Scanner s = (Scanner) get(a, "cam"); assertNotNull(s); s.view.layout(0, 0, 480, 610); if (get(s, "cam") == null) s.onSurfaceTextureAvailable(new SurfaceTexture(1), 480, 610); Camera cam = (Camera) get(s, "cam"); assertNotNull(cam); int w = (Integer) get(s, "pw"), h = (Integer) get(s, "ph"); System.out.println("camera " + w + "x" + h);
    s.onPreviewFrame(nv21(w, h), cam); assertEquals("nothing before OK", App.MEAL, p.screen); press(a, KeyEvent.KEYCODE_DPAD_CENTER); s.onPreviewFrame(nv21(w, h), cam); for (int i = 0; i < 100 && p.screen == App.MEAL; i++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); } assertNull("camera is off", get(a, "cam"));
    for (int i = 0; i < 600 && p.screen == App.WAIT; i++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); } assertNotNull(p.dlg); System.out.println("Google says: " + p.dlg.title + " / " + p.dlg.body); assertTrue(p.dlg.title.contains("key")); assertTrue(p.s.log.isEmpty()); press(a, KeyEvent.KEYCODE_BACK); assertEquals(App.HOME, p.screen);
    press(a, KeyEvent.KEYCODE_STAR, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_STAR); Intent i = Shadows.shadowOf(a).getNextStartedActivityForResult().intent; assertEquals("image/*", i.getType());
  }
}
