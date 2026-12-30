package com.t9tools.weighin;
import android.app.*; import android.content.*; import android.net.Uri; import android.view.*; import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.android.controller.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;
import java.io.*; import java.util.*;
import static org.junit.Assert.*;
/** What the 2.0 review changed in the Android layer, on a simulated Android 14 phone: the spare copy of the log, alarms, notifications that aren't allowed, and how little is redrawn and written. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34, qualifiers = "w320dp-h569dp-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class PhoneVet {
  public static class Act extends MainActivity { int layouts; @Override public void onWindowAttributesChanged(WindowManager.LayoutParams p) { layouts++; super.onWindowAttributesChanged(p); } }
  static Object get(Object o, String n) throws Exception { java.lang.reflect.Field f = (o instanceof MainActivity ? MainActivity.class : o.getClass()).getDeclaredField(n); f.setAccessible(true); return f.get(o); }
  static App app(ActivityController<Act> a) throws Exception { return (App) get(a.get(), "app"); }
  static Context c() { return RuntimeEnvironment.getApplication(); }
  static File file(String n) { return new File(c().getFilesDir(), n); }
  static void write(String name, String t) throws Exception { try (FileOutputStream o = new FileOutputStream(file(name))) { o.write(t.getBytes("UTF-8")); } }
  static String text(String name) throws Exception { return new String(java.nio.file.Files.readAllBytes(file(name).toPath()), "UTF-8"); }
  static List<String> alarms() { List<String> r = new ArrayList<String>(); for (ShadowAlarmManager.ScheduledAlarm a : Shadows.shadowOf((AlarmManager) c().getSystemService(Context.ALARM_SERVICE)).getScheduledAlarms()) r.add(Shadows.shadowOf(a.operation).getSavedIntent().getAction().replaceAll(".*\\.", "") + " " + a.triggerAtTime / 60000 % 1440); Collections.sort(r); return r; }
  static ActivityController<Act> open() { return Robolectric.buildActivity(Act.class).setup(); }
  static void shut(ActivityController<Act> a) { a.pause(); a.stop(); a.destroy(); }
  static void key(ActivityController<Act> a, int... k) { for (int x : k) { a.get().dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, x)); a.get().dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, x)); } }
  static void waitFor(File f) throws Exception { for (int i = 0; i < 100 && !f.exists(); i++) Thread.sleep(50); Thread.sleep(200); }
  /** A file as 1.6 writes it. */
  static String log() { int t = Remind.now() / 1440; return "date,weight_lb,weight_kg,trend_lb,trend_kg,bmi\r\n" + Dates.iso(t - 2) + ",182.0,82.5538\r\n" + Dates.iso(t - 1) + ",181.6,82.3724\r\n#unit,lb\r\n#height_unit,ft\r\n#coach,on\r\n#height_cm,180.34\r\n#goal_kg,77.1107\r\n#start_kg,82.5538\r\n#chat,v1.Sam%09Coach%091%09%090%093\r\n#you,1\r\n#hue,2\r\n#dark,0\r\n#setup,1\r\n#tour,0\r\n#remind,1\r\n#remindat,480\r\n#offered,1\r\n#bar,0\r\n#soft,1\r\n#key0,0\r\n#key1,0\r\n#key2,0\r\n#memo.var,3\r\n"; }

  /** A log saved by 1.6 opens as it was, a spare copy is made, and that copy steps in when the log is damaged. */
  @Test public void upgradeAndRepair() throws Exception {
    write("weights.csv", log()); ActivityController<Act> a = open(); App p = app(a); assertEquals(2, p.s.kg.size()); assertEquals("Sam", p.s.chat.you); assertTrue(p.s.you && p.s.remind && p.s.coach); assertEquals(2, p.s.hue); assertEquals(480, p.s.remindAt); assertFalse(p.guide.on()); assertNull(p.dlg); assertEquals("same file", log(), p.s.toCsv(false));
    File bak = file("weights.bak.csv"); waitFor(bak); assertTrue("spare copy", bak.exists()); shut(a);
    for (String broken : new String[]{"", "\0\0\0\0\0\0"}) { write("weights.csv", broken); a = open(); p = app(a); assertEquals("from the spare copy", 2, p.s.kg.size()); assertFalse(p.guide.on()); assertTrue(p.dlg.title.contains("repaired")); assertTrue(text("weights.csv").contains("181.6")); shut(a); a = open(); assertNull("told once", app(a).dlg); assertEquals(2, app(a).s.kg.size()); shut(a); }
    write("weights.csv", ""); Remind.set(c(), false, 0); assertTrue(alarms().isEmpty()); new Remind().onReceive(c(), new Intent(Intent.ACTION_BOOT_COMPLETED)); assertFalse("reminders too", alarms().isEmpty());
    // erasing takes the spare copy and the coach's notes along
    write("weights.csv", log()); a = open(); p = app(a); assertTrue(bak.exists()); p.dlg = null; p.screen = App.SETTINGS; p.row = p.at(App.R_ERASE); key(a, 23, 22, 23); assertEquals(App.SETUP, p.screen); assertFalse("no spare copy left", bak.exists()); assertEquals("", Remind.notes(c())); assertTrue(alarms().isEmpty()); assertFalse(text("weights.csv").contains("181.6")); shut(a); a = open(); assertTrue(app(a).s.kg.isEmpty()); assertNull(app(a).dlg); shut(a);
  }
  /** With notifications turned off nothing is counted as sent, and a message that fails doesn't stop the next ones. */
  @Test public void quietWhenNotAllowed() throws Exception {
    write("weights.csv", log()); NotificationManager m = (NotificationManager) c().getSystemService(Context.NOTIFICATION_SERVICE); Intent i = new Intent("com.t9tools.weighin.DAILY"); Friend f = new Friend(); f.since = f.seen = Remind.now() - 100; Remind.notes(c(), f.pack());
    Shadows.shadowOf(m).setNotificationsEnabled(false); for (int k = 0; k < 6; k++) new Remind().onReceive(c(), i); assertEquals("counted as unanswered", 0, Friend.unpack(Remind.notes(c())).tried); assertEquals(0, Shadows.shadowOf(m).size()); assertFalse("still set up for later", alarms().isEmpty());
    Shadows.shadowOf(m).setNotificationsEnabled(true); new Remind().onReceive(c(), i); assertEquals(1, Friend.unpack(Remind.notes(c())).tried); assertEquals(1, Shadows.shadowOf(m).size());
  }
  @Test public void oneBadMessage() throws Exception {
    write("weights.csv", log()); Remind.set(c(), false, 0); final Context real = c(); Context bad = new ContextWrapper(real) { @Override public android.content.res.Resources getResources() { throw new IllegalStateException("test"); } };
    try { new Remind().onReceive(bad, new Intent("com.t9tools.weighin.DAILY")); } catch (RuntimeException e) { /* 1.6 */ } assertFalse("the next reminder is set", alarms().isEmpty());
  }
  /** Key presses don't make Android lay out the window again, and nothing is written when nothing changed. */
  @Test public void cheap() throws Exception {
    write("weights.csv", log()); ActivityController<Act> a = open(); App p = app(a); Act x = a.get(); p.dlg = null; x.redraw(); int was = x.layouts; for (int i = 0; i < 25; i++) x.redraw(); assertEquals("layouts for 25 redraws", 0, x.layouts - was);
    File f = file("weights.csv"); x.save(p.s.toCsv(false)); assertTrue(f.setLastModified(1000000000000L)); x.save(p.s.toCsv(false)); assertEquals("written again", 1000000000000L, f.lastModified());
    key(a, 8, 15, 9, 23); assertEquals("a weigh-in is written at once", 3, Store.fromCsv(text("weights.csv"), true).kg.size()); assertTrue(p.dlg != null); p.dlg = null; assertTrue(f.setLastModified(1000000000000L));
    p.screen = App.SETTINGS; p.row = p.at(App.R_TIME); for (int i = 0; i < 20; i++) key(a, 22); assertEquals("holding the key", 1000000000000L, f.lastModified()); a.pause(); assertEquals((480 + 300), Store.fromCsv(text("weights.csv"), true).remindAt); assertEquals(1, alarms().size()); a.stop(); a.destroy();
  }
  /** Android closed the app while a place for the backup was being picked. */
  @Test public void exportAfterRestart() throws Exception {
    write("weights.csv", log()); ActivityController<Act> a = open(); Uri u = Uri.parse("content://test/backup.csv"); ByteArrayOutputStream o = new ByteArrayOutputStream(); Shadows.shadowOf(c().getContentResolver()).registerOutputStream(u, o);
    java.lang.reflect.Method m = MainActivity.class.getDeclaredMethod("onActivityResult", int.class, int.class, Intent.class); m.setAccessible(true); m.invoke(a.get(), 2, Activity.RESULT_OK, new Intent().setData(u)); assertTrue("an empty backup", o.toString("UTF-8").contains("181.6")); assertTrue(app(a).dlg.title.contains("saved")); shut(a);
  }
}
