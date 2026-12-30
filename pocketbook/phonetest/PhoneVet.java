package com.t9tools.pocketbook;
import android.app.*; import android.content.*; import android.graphics.*; import android.hardware.Camera; import android.view.*; import android.widget.FrameLayout; import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.android.controller.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;
import java.io.*; import java.util.*; import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;
/** What the 2.0 review changed in the Android layer, on a simulated Android 14 phone: the spare copy of the log, notifications, midnight and the camera. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34, qualifiers = "w320dp-h569dp-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PhoneVet {
  static Object get(Object o, String n) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
  static void put(Object o, String n, Object v) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); f.set(o, v); }
  static Context c() { return RuntimeEnvironment.getApplication(); }
  static NotificationManager notes() { return (NotificationManager) c().getSystemService(Context.NOTIFICATION_SERVICE); }
  static void write(String name, String t) throws Exception { try (FileOutputStream o = new FileOutputStream(new File(c().getFilesDir(), name))) { o.write(t.getBytes("UTF-8")); } }
  static int today() { return Remind.now() / 1440; }
  /** A file as 1.5 writes it. */
  static String log() { return "Date,Type,Category,Amount,Note\r\n" + Dates.iso(today() - 1) + ",Spending,Groceries,52.10,\"Superstore, downtown\"\r\n" + Dates.iso(today()) + ",Transfer,Credit card payment,200.00,\r\n#category,Spending,Groceries,450.00\r\n#category,Transfer,Credit card payment,0.00\r\n#category,Spending,Other,0.00\r\n#category,Income,Paycheque,3200.00\r\n#category,Income,Other income,0.00\r\n#budget,0.00\r\n#month,1\r\n#reminders,on\r\n#look,you,2\r\n#chat,v1.Sam%09Penny%091%09%090%093%0A0%090%09" + (Remind.now() - 900) + "%09Hello_Sam\r\n#dark,off\r\n#daily,on,1200,asked\r\n#coach,on\r\n#soft,1,\r\n#keys,0,0,0\r\n"; }
  static List<String> alarms() { List<String> r = new ArrayList<String>(); for (ShadowAlarmManager.ScheduledAlarm a : Shadows.shadowOf((AlarmManager) c().getSystemService(Context.ALARM_SERVICE)).getScheduledAlarms()) r.add(Shadows.shadowOf(a.operation).getSavedIntent().getAction()); return r; }
  static ActivityController<MainActivity> open() { return Robolectric.buildActivity(MainActivity.class).setup(); }
  static App app(ActivityController<MainActivity> a) throws Exception { return (App) get(a.get(), "app"); }
  static void shut(ActivityController<MainActivity> a) { a.pause(); a.stop(); a.destroy(); }
  @Before public void allow() { Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions("android.permission.POST_NOTIFICATIONS", "android.permission.CAMERA"); }

  /** A log saved by 1.5 opens as it was, a spare copy is made, and that copy steps in when the log is damaged. */
  @Test public void upgradeAndRepair() throws Exception {
    String was = log(); write("log.csv", was); ActivityController<MainActivity> a = open(); App p = app(a); assertEquals(2, p.s.log.size()); assertEquals(45000, p.s.cat("Groceries").budget); assertEquals("Sam", p.s.chat.you); assertEquals("Penny", p.s.chat.name); assertEquals("Superstore, downtown", p.s.log.get(0).note); assertTrue(p.s.you && p.s.remind && p.s.coach && p.s.hue == 2 && p.s.remindAt == 1200); assertFalse(p.guide.on()); assertNull(p.dlg); assertEquals("not a letter of it changes", was, p.s.toCsv());
    File bak = new File(c().getFilesDir(), "log.bak"); for (int i = 0; i < 100 && !bak.exists(); i++) Thread.sleep(50); Thread.sleep(200); assertTrue("spare copy", bak.exists()); shut(a);
    for (String broken : new String[]{"", "\0\0\0\0\0\0"}) { write("log.csv", broken); a = open(); p = app(a); assertEquals("from the spare copy", 2, p.s.log.size()); assertFalse(p.guide.on()); assertTrue(p.dlg.title.contains("repaired")); shut(a); a = open(); assertNull("told once", app(a).dlg); assertEquals(2, app(a).s.log.size()); shut(a); }
    write("log.csv", ""); Remind.set(c(), false, 0); new Remind().onReceive(c(), new Intent(Intent.ACTION_BOOT_COMPLETED)); assertFalse("reminders too", alarms().isEmpty());
  }
  /** With notifications turned off, nothing is counted as sent. */
  @Test public void quietWhenNotAllowed() throws Exception {
    write("log.csv", log()); Intent i = new Intent("com.t9tools.pocketbook.DAILY"); Friend f = new Friend(); f.since = f.seen = f.reply = Remind.now() - 9 * 1440; f.tried = 3; Remind.notes(c(), f.pack());
    Shadows.shadowOf(notes()).setNotificationsEnabled(false); for (int k = 0; k < 3; k++) new Remind().onReceive(c(), i); Friend n = Friend.unpack(Remind.notes(c())); assertEquals("counted as unanswered", 3, n.tried); assertFalse("said goodbye unseen", n.off); assertEquals(0, n.box.size()); assertFalse("still set up for later", alarms().isEmpty());
    Shadows.shadowOf(notes()).setNotificationsEnabled(true); notes().createNotificationChannel(new NotificationChannel("daily", "Daily reminder", NotificationManager.IMPORTANCE_NONE)); new Remind().onReceive(c(), i); assertEquals("only the daily ones turned off", 3, Friend.unpack(Remind.notes(c())).tried);
    notes().deleteNotificationChannel("daily"); new Remind().onReceive(c(), i); assertEquals(4, Friend.unpack(Remind.notes(c())).tried); assertEquals(1, Shadows.shadowOf(notes()).size());
  }
  /** Whatever a category is called, the reminder comes and the next one is set. */
  @Test public void oddName() throws Exception {
    int t = today(), m = new Data().month(t); Data d = new Data(); int due = Math.min(27, t - d.first(m)); StringBuilder b = new StringBuilder("Date,Type,Category,Amount,Note\r\n"); for (int q = 2; q > 0; q--) b.append(Dates.iso(d.first(m - q) + due)).append(",Spending,Car {x,115.00,\r\n"); b.append("#category,Spending,Car {x,0\r\n#daily,on,1200,asked\r\n#look,you,2\r\n#soft,1,\r\n"); write("log.csv", b.toString());
    Friend f = new Friend(); f.start(Remind.now()); Remind.notes(c(), f.pack()); for (int i = 0; i < 40; i++) { Remind.set(c(), false, 0); f = Friend.unpack(Remind.notes(c())); f.answered(Remind.now()); f.box.clear(); Remind.notes(c(), f.pack()); notes().cancelAll(); new Remind().onReceive(c(), new Intent("com.t9tools.pocketbook.DAILY")); assertEquals("shown", 1, Shadows.shadowOf(notes()).size()); assertFalse("next one set", alarms().isEmpty()); }
  }
  /** Opening the app takes the coach's notification away: the message is in the chat. */
  @Test public void openingClears() throws Exception { write("log.csv", log()); new Remind().onReceive(c(), new Intent("com.t9tools.pocketbook.DAILY")); assertEquals(1, Shadows.shadowOf(notes()).size()); String said = "" + Shadows.shadowOf(notes()).getNotification(1).extras.getCharSequence("android.text"); ActivityController<MainActivity> a = open(); assertEquals("gone", 0, Shadows.shadowOf(notes()).size()); boolean in = false; for (Chat.Msg m : app(a).s.chat.log) in |= m.text.equals(said); assertTrue("in the chat", in); shut(a); }
  /** At midnight the open app draws once, by itself. The rest of the day it doesn't. Closed, it does nothing. */
  @Test public void midnight() throws Exception {
    write("log.csv", log()); ActivityController<MainActivity> a = open(); android.os.Handler h = (android.os.Handler) get(a.get(), "later"); Runnable r = (Runnable) get(a.get(), "midnight"); assertTrue(h.hasCallbacks(r)); assertTrue("not before midnight", ShadowLooper.shadowMainLooper().getNextScheduledTaskTime().toMillis() > 0); r.run(); assertTrue("and the night after", h.hasCallbacks(r)); a.pause(); assertFalse(h.hasCallbacks(r)); a.resume(); assertTrue(h.hasCallbacks(r)); shut(a); assertFalse(h.hasCallbacks(r));
  }

  // ---------------------------------------------------------------- the camera
  static void info() { Camera.CameraInfo ci = new Camera.CameraInfo(); ci.facing = 0; ci.orientation = 90; ShadowCamera.addCameraInfo(0, ci); }
  /** Android starts the camera while it draws the screen. When that fails, the app says so instead of crashing. */
  @Test public void noCamera() throws Exception {
    ShadowCamera.clearCameraInfo(); write("log.csv", log()); final ActivityController<MainActivity> a = open(); App p = app(a); p.dlg = null; p.key(App.SOFT); ShadowLooper.idleMainLooper(); assertEquals(App.SCAN, p.screen); final Snap s = (Snap) get(a.get(), "cam"); assertNotNull(s);
    FrameLayout root = (FrameLayout) s.view.getParent(); final boolean[] once = {false}; View start = new View(a.get()) { @Override protected void onDraw(Canvas k) { if (!once[0]) { once[0] = true; s.onSurfaceTextureAvailable(new SurfaceTexture(1), 480, 600); } } }; start.setWillNotDraw(false); root.addView(start, 2, new FrameLayout.LayoutParams(-1, -1));
    View v = a.get().getWindow().getDecorView(); v.measure(View.MeasureSpec.makeMeasureSpec(480, 1 << 30), View.MeasureSpec.makeMeasureSpec(806, 1 << 30)); v.layout(0, 0, 480, 806); v.draw(new Canvas(Bitmap.createBitmap(480, 806, Bitmap.Config.ARGB_8888))); assertTrue(once[0]); ShadowLooper.idleMainLooper(); assertEquals("No camera", p.dlg.title); assertEquals(App.HOME, p.screen); shut(a);
  }
  static final class Told implements Snap.Got { int photos, broke; byte[] last; public void photo(byte[] j) { photos++; last = j; } public void broken() { broke++; } }
  /** One photo per press, nothing after closing, and no endless wait for a camera that breaks or never answers. */
  @Test public void camera() throws Exception {
    info(); write("log.csv", log()); ActivityController<MainActivity> a = open(); Told t = new Told(); Snap s = new Snap(a.get(), t); s.onSurfaceTextureAvailable(new SurfaceTexture(1), 480, 610); assertTrue((Boolean) get(s, "open")); s.shoot(); s.shoot(); ShadowLooper.idleMainLooper(3, TimeUnit.SECONDS); assertEquals("one photo", 1, t.photos); assertNotNull(t.last); s.close(); ShadowLooper.idleMainLooper(20, TimeUnit.SECONDS); assertEquals(1, t.photos); s.close(); s.light();
    t = new Told(); s = new Snap(a.get(), t); s.shoot(); ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS); s.close(); ShadowLooper.idleMainLooper(20, TimeUnit.SECONDS); assertEquals("left before the camera started", 0, t.photos); s.onSurfaceTextureAvailable(new SurfaceTexture(1), 480, 610); assertNull("doesn't start after that", get(s, "cam"));
    t = new Told(); s = new Snap(a.get(), t); s.onSurfaceTextureAvailable(new SurfaceTexture(1), 480, 610); put(s, "taking", true); put(s, "taking", false); s.shoot(); put(s, "shot", true); ShadowLooper.idleMainLooper(13, TimeUnit.SECONDS); assertEquals("never hands over its photo", 1, t.photos); assertNull(t.last); s.close();
    shut(a);
  }
  /** Scan, take, leave, scan again: the second camera isn't closed by the first. */
  @Test public void scanTwice() throws Exception {
    info(); write("log.csv", log()); ActivityController<MainActivity> a = open(); App p = app(a); p.dlg = null; for (int i = 0; i < 3; i++) { p.key(App.SOFT); Snap one = (Snap) get(a.get(), "cam"); p.key(App.OK); ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS); p.key(App.BACK); assertNull(get(a.get(), "cam")); p.key(App.SOFT); Snap two = (Snap) get(a.get(), "cam"); assertNotSame(one, two); ShadowLooper.idleMainLooper(10, TimeUnit.SECONDS); assertSame("still the second", two, get(a.get(), "cam")); assertEquals(App.SCAN, p.screen); p.key(App.BACK); assertEquals(App.HOME, p.screen); }
    p.key(App.SOFT); a.pause(); assertNull("off when the app is left", get(a.get(), "cam")); a.resume(); assertNotNull(get(a.get(), "cam")); shut(a);
  }
}
