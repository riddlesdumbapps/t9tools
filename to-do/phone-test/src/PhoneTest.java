package com.t9tools.todo;
import android.app.*; import android.content.*; import android.os.*; import android.view.*;
import java.util.*; import org.junit.*; import org.junit.runner.RunWith; import org.robolectric.*; import org.robolectric.android.controller.ActivityController; import org.robolectric.annotation.*; import org.robolectric.shadows.*;
import static org.junit.Assert.*; import static org.robolectric.Shadows.shadowOf;
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34) @LooperMode(LooperMode.Mode.PAUSED)
public class PhoneTest {
  Application c; NotificationManager nm; AlarmManager am; ActivityController<MainActivity> ac;
  void press(int... ks) { for (int k : ks) { SystemClock.setCurrentTimeMillis(SystemClock.uptimeMillis() + 500 + 0); shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500)); ac.get().dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, k)); ac.get().dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, k)); } }
  static final int U = 19, D = 20, L = 21, R = 22, OK = 23, B = 4, ZERO = 7;
  void write(String s) throws Exception { try (java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(c.getFilesDir(), "lists.txt"))) { o.write(s.getBytes("UTF-8")); } }
  String read() throws Exception { return new String(java.nio.file.Files.readAllBytes(new java.io.File(c.getFilesDir(), "lists.txt").toPath()), "UTF-8"); }
  long now() { return System.currentTimeMillis(); }
  Store store() throws Exception { return Store.load(read()); }
  void open(Intent i) { ac = Robolectric.buildActivity(MainActivity.class, i).create().start().resume(); }
  Notification only() { List<Notification> n = shadowOf(nm).getAllNotifications(); assertEquals(1, n.size()); return n.get(0); }
  void at(long w) { ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(0)); clock = w; }
  long clock;
  @Before public void up() { c = RuntimeEnvironment.getApplication(); nm = c.getSystemService(NotificationManager.class); am = c.getSystemService(AlarmManager.class); MainActivity.live = null; shadowOf(nm).setNotificationsEnabled(true); }
  void fire() throws Exception { ShadowAlarmManager.ScheduledAlarm a = shadowOf(am).peekNextScheduledAlarm(); assertNotNull(a); shadowOf(a.operation).getSavedIntent(); new Remind().onReceive(c, shadowOf(a.operation).getSavedIntent()); }
  static String list(long at, long id) { return "todo\t1\nS\topen\t1\nS\tdark\t0\nS\tsoft\t1\nL\tGroceries\t0\t1\nI\t0\t0\tMilk\nL\tToday\t0\t2\nI\t0\t0\tCall Sam\nI\t0\t0\tCall the plumber\n" + (at > 0 ? "R\t" + at + "\t" + id + "\n" : ""); }
  long in(int minutes) { return When.of(now() + minutes * 60000L); }

  @Test public void manifest() throws Exception {
    android.content.pm.PackageInfo p = c.getPackageManager().getPackageInfo("com.t9tools.todo", android.content.pm.PackageManager.GET_PERMISSIONS | android.content.pm.PackageManager.GET_RECEIVERS);
    assertTrue(Arrays.asList(p.requestedPermissions).contains("android.permission.USE_EXACT_ALARM")); assertEquals(1, p.receivers.length); assertEquals("1.7", p.versionName);
    assertFalse(c.getPackageManager().queryBroadcastReceivers(new Intent(Intent.ACTION_BOOT_COMPLETED).setPackage("com.t9tools.todo"), 0).isEmpty());
    assertTrue(c.getResources().getIdentifier("note", "drawable", "com.t9tools.todo") != 0);
  }
  /** Keys only, from an old save file: set a reminder, be asked for permission, and an alarm is waiting. */
  @Test public void setWithKeys() throws Exception {
    write(list(0, 0)); open(new Intent()); press(D, ZERO, OK, OK); Store s = store(); Store.Item i = s.lists.get(s.open).items.get(1);
    assertTrue(i.at > 0); assertEquals(i.at + "", When.millis(i.at), shadowOf(am).peekNextScheduledAlarm().triggerAtTime);
    assertEquals("android.permission.POST_NOTIFICATIONS", shadowOf(ac.get()).getLastRequestedPermission().requestedPermissions[0]);
    ac.get().onRequestPermissionsResult(7, new String[]{"x"}, new int[]{-1}); press(OK); Intent o; while ((o = shadowOf(c).getNextStartedActivity()) != null && !"android.settings.APP_NOTIFICATION_SETTINGS".equals(o.getAction())) { } assertNotNull("settings", o);
    press(ZERO, OK, U, U, U, U, U, U, D, D, D, D, D, D, D, OK); assertEquals(0, store().lists.get(store().open).items.get(1).at); assertNull(shadowOf(am).peekNextScheduledAlarm());
  }
  @Test public void ringsOnceAndOpens() throws Exception {
    write(list(in(-1), 4)); Remind.run(c); Notification n = only(); assertEquals("Call the plumber", n.extras.getString(Notification.EXTRA_TITLE)); assertEquals("reminders", n.getChannelId()); assertEquals(2, n.actions.length); assertEquals(4, nm.getNotificationChannel("reminders").getImportance());
    nm.cancelAll(); new Remind().onReceive(c, new Intent(Intent.ACTION_BOOT_COMPLETED)); assertEquals(0, shadowOf(nm).size());
    Intent i = shadowOf(n.contentIntent).getSavedIntent(); open(i); press(OK); assertTrue(store().byId(4).done);
  }
  @Test public void futureWaits() throws Exception { write(list(in(30), 4)); new Remind().onReceive(c, new Intent(Intent.ACTION_BOOT_COMPLETED)); assertEquals(0, shadowOf(nm).size()); assertEquals(When.millis(in(30)), shadowOf(am).peekNextScheduledAlarm().triggerAtTime); }
  @Test public void buttonsWithTheAppClosed() throws Exception {
    write(list(in(-1), 4)); Remind.run(c); Notification n = only(); Intent later = shadowOf(n.actions[1].actionIntent).getSavedIntent(), done = shadowOf(n.actions[0].actionIntent).getSavedIntent(); assertNotEquals(later.getAction(), done.getAction());
    new Remind().onReceive(c, later); assertEquals(0, shadowOf(nm).size()); Store.Item i = store().lists.get(1).items.get(1); assertEquals(5, i.id); assertEquals(When.millis(i.at), shadowOf(am).peekNextScheduledAlarm().triggerAtTime);
    new Remind().onReceive(c, done); assertFalse("old notification", store().lists.get(1).items.get(1).done);
    write(list(in(-1), 9)); Remind.run(c); new Remind().onReceive(c, shadowOf(only().actions[0].actionIntent).getSavedIntent()); assertTrue(store().byId(9).done); assertEquals(0, shadowOf(nm).size());
  }
  @Test public void buttonsWithTheAppOpen() throws Exception {
    write(list(in(-1), 4)); open(new Intent()); Notification n = only(); new Remind().onReceive(c, shadowOf(n.actions[0].actionIntent).getSavedIntent()); assertTrue(store().byId(4).done); assertEquals(0, shadowOf(nm).size());
    press(OK); assertTrue("the open app has it too", store().lists.get(1).items.get(0).done && store().byId(4).done);
  }
  @Test public void tickingTakesTheNotificationAway() throws Exception { write(list(in(-1), 4)); open(new Intent()); only(); press(D, OK); assertEquals(0, shadowOf(nm).size()); assertNull(shadowOf(am).peekNextScheduledAlarm()); }
  @Test public void whileOpen() throws Exception { write(list(in(-1), 4)); open(new Intent()); ac.newIntent(shadowOf(only().contentIntent).getSavedIntent()); press(D, OK); assertEquals(5, store().lists.get(1).items.get(1).id); }
  /** Each look draws, and changes with the settings. */
  @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void looks() throws Exception {
    write(list(in(90), 4)); open(new Intent()); ac.visible(); press(B, D, D, D, OK); for (int i = 0; i < 4; i++) { View v = ac.get().getWindow().getDecorView(); v.measure(View.MeasureSpec.makeMeasureSpec(480, 1 << 30), View.MeasureSpec.makeMeasureSpec(806, 1 << 30)); v.layout(0, 0, 480, 806); android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(480, 806, android.graphics.Bitmap.Config.ARGB_8888); v.draw(new android.graphics.Canvas(b)); try (java.io.FileOutputStream o = new java.io.FileOutputStream("look" + i + ".png")) { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, o); } press(R); } assertEquals(0, store().look);
  }
}
