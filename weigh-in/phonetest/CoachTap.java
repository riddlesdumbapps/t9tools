package com.t9tools.weighin;
import android.app.*; import android.content.*; import android.view.*; import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.android.controller.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;
import java.io.*; import java.util.*;
import static org.junit.Assert.*;
/** The real alarm, notification and activity on a simulated Android 14 phone: tapping the coach's message opens the chat, whether the app was closed or open. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34, qualifiers = "w320dp-h569dp-xhdpi") @GraphicsMode(GraphicsMode.Mode.NATIVE)
public class CoachTap {
  static Object get(Object o, String n) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
  static void write(Context c, String t) throws Exception { android.util.AtomicFile f = Remind.file(c); FileOutputStream o = f.startWrite(); o.write(t.getBytes("UTF-8")); f.finishWrite(o); }
  static Notification ring(Context c, Intent i, int id) { NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); m.cancelAll(); new Remind().onReceive(c, i.setAction("com.t9tools.weighin.DAILY")); return Shadows.shadowOf(m).getNotification(id); }
  static void check(Context c, Intent alarm, int id, String who) throws Exception {
    Notification n = ring(c, alarm, id); assertNotNull(who + " shows", n); String title = "" + n.extras.getCharSequence("android.title"), text = "" + n.extras.getCharSequence("android.text"); System.out.println(title + " | " + text); assertTrue(title.toLowerCase().contains(who)); assertNotNull("face", n.getLargeIcon());
    Intent go = Shadows.shadowOf(n.contentIntent).getSavedIntent(); assertEquals(text, go.getStringExtra("said"));
    ActivityController<MainActivity> a = Robolectric.buildActivity(MainActivity.class, go).setup(); App p = (App) get(a.get(), "app"); assertEquals("closed app opens on the chat", App.CHAT, p.screen); assertTrue(p.s.chat.last().at > 0); boolean in = false; for (Chat.Msg m : p.s.chat.log) in |= m.text.equals(text); assertTrue("with the message in it", in);
    View v = a.get().getWindow().getDecorView(); android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(480, 806, android.graphics.Bitmap.Config.ARGB_8888); v.measure(View.MeasureSpec.makeMeasureSpec(480, 1 << 30), View.MeasureSpec.makeMeasureSpec(806, 1 << 30)); v.layout(0, 0, 480, 806); v.draw(new android.graphics.Canvas(b)); try (FileOutputStream o = new FileOutputStream("out/phone_" + who.replace(' ', '_') + ".png")) { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
    a.get().dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)); a.get().dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK)); ShadowLooper.idleMainLooper(); assertEquals("Back goes home", 0, p.screen); a.pause(); a.resume(); assertEquals("only once", 0, p.screen);
    a.pause(); a.newIntent(go); a.resume(); assertEquals("open app goes to the chat too", App.CHAT, p.screen); a.pause(); a.stop(); a.destroy();
    a = Robolectric.buildActivity(MainActivity.class, new Intent(Intent.ACTION_MAIN)).setup(); assertEquals("a normal start is the main screen", 0, ((App) get(a.get(), "app")).screen); a.pause(); a.stop(); a.destroy();
  }
  static Intent last(Context c) { List<ShadowAlarmManager.ScheduledAlarm> l = Shadows.shadowOf((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).getScheduledAlarms(); return l.isEmpty() ? null : Shadows.shadowOf(l.get(l.size() - 1).operation).getSavedIntent(); }
  /** No answer: one more message. No answer for days: goodbye, no alarms, and back when asked. */
  static void silence(Context c, Intent alarm, Intent again, int id) throws Exception {
    int now = Remind.now(); NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); Friend f = new Friend(); f.since = now - 400; f.sent = now - 180; f.follow = now; Remind.notes(c, f.pack()); m.cancelAll(); new Remind().onReceive(c, again); Notification n = Shadows.shadowOf(m).getNotification(id); assertNotNull("follow-up", n); System.out.println(">> " + n.extras.getCharSequence("android.text")); assertEquals(0, Friend.unpack(Remind.notes(c)).follow);
    m.cancelAll(); new Remind().onReceive(c, again); assertNull("only one", Shadows.shadowOf(m).getNotification(id));
    f = new Friend(); f.since = f.seen = f.reply = now - 6 * 1440; f.tried = 6; Remind.notes(c, f.pack()); n = ring(c, alarm, id); System.out.println("bye: " + n.extras.getCharSequence("android.text")); assertTrue(Friend.unpack(Remind.notes(c)).off); assertNull("nothing planned any more", last(c)); assertNull("and quiet from here", ring(c, alarm, id));
    ActivityController<MainActivity> a = Robolectric.buildActivity(MainActivity.class, Shadows.shadowOf(n.contentIntent).getSavedIntent()).setup(); App p = (App) get(a.get(), "app"); assertEquals(App.CHAT, p.screen); assertNull(p.dlg); assertEquals(Chat.BACK, p.s.chat.replies.get(0).act); assertNull("still off", last(c)); ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(2));
    a.get().dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER)); a.get().dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER)); assertFalse("back", Friend.unpack(Remind.notes(c)).off); assertNotNull("reminders are set again", last(c)); a.pause(); a.stop(); a.destroy();
  }
  @Test public void tap() throws Exception { Context c = RuntimeEnvironment.getApplication(); Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions("android.permission.POST_NOTIFICATIONS");
    write(c, "#setup,1\n#remind,1\n#remindat,480\n#coach,1\n#you,1\n"); check(c, new Intent(), 1, "weigh-in coach"); silence(c, new Intent(), new Intent("com.t9tools.weighin.AGAIN"), 1);
  }
}
