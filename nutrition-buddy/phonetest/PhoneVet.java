package com.t9tools.nutrition;
import android.app.*; import android.content.*; import android.graphics.Bitmap; import android.graphics.Canvas; import android.widget.FrameLayout; import android.graphics.SurfaceTexture; import android.hardware.Camera; import android.view.*; import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.android.controller.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;
import com.google.zxing.*; import com.google.zxing.common.*; import java.io.*; import java.util.*;
import static org.junit.Assert.*;
/** What the 3.0 review changed in the Android layer, on a simulated Android 14 phone: the spare copy of the log, the alarms, the camera and how little is redrawn. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34, qualifiers = "w320dp-h569dp-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PhoneVet {
  public static class Act extends MainActivity { int layouts; @Override public void onWindowAttributesChanged(WindowManager.LayoutParams p) { layouts++; super.onWindowAttributesChanged(p); } }
  static Object get(Object o, String n) throws Exception { Class<?> k = o.getClass(); if (o instanceof MainActivity) k = MainActivity.class; java.lang.reflect.Field f = k.getDeclaredField(n); f.setAccessible(true); return f.get(o); }
  static Context c() { return RuntimeEnvironment.getApplication(); }
  static void write(String name, String t) throws Exception { try (FileOutputStream o = new FileOutputStream(new File(c().getFilesDir(), name))) { o.write(t.getBytes("UTF-8")); } }
  static final String SET = "#goal,1900,120,210,63\n#fasting,on,16,on,1200,720,set\n#look,you,2\n#soft,1,0,0,0,\n#remind,asked,540,780\n#fastnote,on,on,3,on,360,1230,asked,4,on\n#ketonote,off,630,asked\n#chat,v1.Sam%09%091%09%090%093\n#food,0,Soup,,g,1 serving (200 g),200,50,3,5,2,1,,\n";
  static String log() { int t = Remind.now() / 1440; return "date,time,meal,food,count,unit,grams,calories,protein_g,carbs_g,fat_g,fiber_g,sugar_g,sodium_mg,barcode,liquid\r\n" + Dates.iso(t - 1) + ",12:00,Lunch,Toast,1,1 slice,30,80,3,14,1,1,1,100,,\r\n" + SET; }
  static List<String> alarms() { List<String> r = new ArrayList<String>(); for (ShadowAlarmManager.ScheduledAlarm a : Shadows.shadowOf((AlarmManager) c().getSystemService(Context.ALARM_SERVICE)).getScheduledAlarms()) r.add(Shadows.shadowOf(a.operation).getSavedIntent().getIntExtra("slot", -1) + " at " + a.triggerAtTime / 60000); Collections.sort(r); return r; }
  static ActivityController<Act> open() { return Robolectric.buildActivity(Act.class).setup(); }
  static void shut(ActivityController<Act> a) { a.pause(); a.stop(); a.destroy(); }
  static void waitFor(File f) throws Exception { for (int i = 0; i < 100 && !f.exists(); i++) Thread.sleep(50); }

  /** A log saved by 2.2 opens as it was, a spare copy is made, and that copy steps in when the log is damaged. */
  @Test public void upgradeAndRepair() throws Exception {
    write("log.csv", log()); ActivityController<Act> a = open(); App p = (App) get(a.get(), "app"); assertEquals(1, p.s.log.size()); assertEquals(1900, p.s.kcal); assertEquals("Sam", p.s.chat.you); assertEquals(1, p.s.own.size()); assertEquals(2, p.s.times.length); assertEquals(Plan.NORMAL, p.s.level); assertTrue(p.s.fasting && p.s.you); assertFalse(p.guide.on());
    File bak = new File(c().getFilesDir(), "log.bak"); waitFor(bak); Thread.sleep(200); assertTrue("spare copy", bak.exists()); shut(a);
    for (String broken : new String[]{"", "\0\0\0\0\0\0"}) { assertEquals(1, Data.fromCsv(Remind.read(c(), true)).log.size()); write("log.csv", broken); a = open(); p = (App) get(a.get(), "app"); assertEquals("from the spare copy", 1, p.s.log.size()); assertFalse(p.guide.on()); assertTrue(p.dlg.title.contains("repaired")); shut(a); a = open(); assertNull("told once", ((App) get(a.get(), "app")).dlg); assertEquals(1, ((App) get(a.get(), "app")).s.log.size()); shut(a); }
    write("log.csv", ""); Remind.notes(c(), ""); new Remind().onReceive(c(), new Intent(Intent.ACTION_BOOT_COMPLETED)); assertFalse("reminders too", alarms().isEmpty());
  }
  /** Saving the log moves only the alarms that changed, and ends with the same ones as starting over. */
  @Test public void alarmsFollowTheLog() throws Exception {
    write("log.csv", log()); ActivityController<Act> a = open(); App p = (App) get(a.get(), "app"); p.dlg = null; assertFalse(alarms().isEmpty()); Random r = new Random(3);
    for (int i = 0; i < 40; i++) { Data d = p.s; int w = r.nextInt(5); if (w == 0) d.hours(r.nextInt(96) * 15, 960); else if (w == 1) d.times = new int[]{r.nextInt(700), 700 + r.nextInt(700)}; else if (w == 2) d.level = r.nextInt(4); else if (w == 3) d.ate = Remind.now() - r.nextInt(600); else d.keto = r.nextBoolean(); a.get().save(d.toCsv()); List<String> quick = alarms(); Remind.set(c(), d); assertEquals("round " + i, alarms(), quick); }
    shut(a);
  }
  /** With notifications turned off nothing is counted as sent, and a message that fails doesn't stop the next ones. */
  @Test public void quietWhenNotAllowed() throws Exception {
    write("log.csv", log()); NotificationManager m = (NotificationManager) c().getSystemService(Context.NOTIFICATION_SERVICE); int now = Remind.now(); write("log.csv", log().replace(",540,780", "," + Dates.mod(now, 1440)).replace("#fasting,on", "#fasting,off").replace(",360,1230,", ",0,0,")); Intent i = new Intent("com.t9tools.nutrition.DAILY").putExtra("slot", 0).putExtra("at", now); Friend f = new Friend(); f.since = f.seen = Remind.now() - 100; Remind.notes(c(), f.pack());
    Shadows.shadowOf(m).setNotificationsEnabled(false); new Remind().onReceive(c(), i); assertEquals(0, Friend.unpack(Remind.notes(c())).tried); assertEquals(0, Shadows.shadowOf(m).size()); assertFalse("still set up for later", alarms().isEmpty());
    Shadows.shadowOf(m).setNotificationsEnabled(true); new Remind().onReceive(c(), i); assertTrue(Friend.unpack(Remind.notes(c())).tried + Shadows.shadowOf(m).size() > 0);
  }
  /** Android starts the camera while it draws the screen. When that fails, the app says so instead of crashing. */
  static void cantStart(int screen) throws Exception {
    Shadows.shadowOf((Application) c()).grantPermissions("android.permission.CAMERA"); ShadowCamera.clearCameraInfo(); write("log.csv", log()); ActivityController<Act> a = open(); App p = (App) get(a.get(), "app"); p.dlg = null; p.screen = screen; a.get().openCamera(); org.robolectric.shadows.ShadowLooper.idleMainLooper(); final Scanner s = (Scanner) get(a.get(), "cam"); assertNotNull(s);
    FrameLayout root = (FrameLayout) s.view.getParent(); final boolean[] once = {false}; View start = new View(a.get()) { @Override protected void onDraw(Canvas k) { if (!once[0]) { once[0] = true; s.onSurfaceTextureAvailable(new SurfaceTexture(1), 480, 600); } } }; start.setWillNotDraw(false); root.addView(start, 2, new FrameLayout.LayoutParams(-1, -1));
    View v = a.get().getWindow().getDecorView(); v.measure(View.MeasureSpec.makeMeasureSpec(480, 1 << 30), View.MeasureSpec.makeMeasureSpec(806, 1 << 30)); v.layout(0, 0, 480, 806); v.draw(new Canvas(Bitmap.createBitmap(480, 806, Bitmap.Config.ARGB_8888))); assertTrue(once[0]); ShadowLooper.idleMainLooper(); assertEquals("No camera", p.dlg.title); assertNull(get(a.get(), "cam")); shut(a);
  }
  @Test public void noCameraForBarcode() throws Exception { cantStart(App.SCAN); }
  @Test public void noCameraForMeal() throws Exception { cantStart(App.MEAL); }
  /** Key presses and the clock don't make Android lay out the window again. */
  @Test public void redrawIsCheap() throws Exception {
    write("log.csv", log()); ActivityController<Act> a = open(); Act x = a.get(); ((App) get(x, "app")).dlg = null; x.redraw(); int was = x.layouts; for (int i = 0; i < 25; i++) x.redraw(); assertEquals("layouts for 25 redraws", 0, x.layouts - was); shut(a);
  }
  /** Three looks at the same barcode find it, one picture at a time, and a camera that breaks says so. */
  @Test public void camera() throws Exception {
    Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions("android.permission.CAMERA"); Camera.CameraInfo ci = new Camera.CameraInfo(); ci.facing = 0; ci.orientation = 90; ShadowCamera.addCameraInfo(0, ci); final List<Long> got = new ArrayList<Long>(); final int[] broke = {0}; final byte[][] photo = {null};
    ActivityController<Act> a = open(); Scanner s = new Scanner(a.get(), false, new Scanner.Found() { public void code(long k) { got.add(k); } public void broken() { broke[0]++; } public void photo(byte[] j) { photo[0] = j; } });
    for (int again = 0; again < 2; again++) { got.clear(); s.onSurfaceTextureAvailable(new SurfaceTexture(1), 480, 610); Camera cam = (Camera) get(s, "cam"); int w = (Integer) get(s, "pw"), h = (Integer) get(s, "ph"); byte[] d = new byte[w * h * 3 / 2]; Arrays.fill(d, (byte) 200); BitMatrix m = new MultiFormatWriter().encode("0068100902426", BarcodeFormat.EAN_13, w * 3 / 4, h / 3); for (int y = 0; y < m.getHeight(); y++) for (int q = 0; q < m.getWidth(); q++) if (m.get(q, y)) d[(y + h / 3) * w + q + w / 8] = 20;
      for (int i = 0; i < 8 && got.isEmpty(); i++) { s.onPreviewFrame(d, cam); s.onPreviewFrame(d, cam); for (int k = 0; k < 100 && (Boolean) get(s, "busy"); k++) { Thread.sleep(10); ShadowLooper.idleMainLooper(); } } System.out.println("barcode at " + w + "x" + h + ": " + got); assertEquals(1, got.size()); assertEquals(68100902426L, (long) got.get(0)); if (again == 0) s.onSurfaceTextureDestroyed(null); else s.close(); s.onPreviewFrame(d, cam); }      // the picture goes and comes back, then the app is done with it
    s.close(); s.onSurfaceTextureAvailable(new SurfaceTexture(1), 480, 610); assertNull("stays off once closed", get(s, "cam")); ShadowLooper.idleMainLooper();
    assertEquals(0, broke[0]); shut(a);
  }
}
