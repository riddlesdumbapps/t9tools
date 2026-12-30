package com.t9tools.sidekick;
import android.app.*; import android.os.*; import android.view.*; import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*; import java.io.*; import java.util.*; import java.util.concurrent.*;
import static org.junit.Assert.*;
/** The real app and the real voices, on a simulated Android 14 phone. Only the processor is different. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34, qualifiers = "w320dp-h569dp-xhdpi", shadows = {BoxTest.Track.class})
public class BoxTest {
  static final ByteArrayOutputStream heard = new ByteArrayOutputStream(); static volatile int calls;
  @Implements(android.media.AudioTrack.class) public static class Track extends ShadowAudioTrack { @Implementation protected int native_write_short(short[] b, int o, int n, int f, boolean w) { synchronized (heard) { for (int i = 0; i < n; i++) { heard.write(b[o + i]); heard.write(b[o + i] >> 8); } calls++; } return n; } }
  static int wait(BlockingQueue<Integer> q, int s) throws Exception { Integer i = q.poll(s, TimeUnit.SECONDS); return i == null ? -1 : i; }
  @Before public void abi() { ShadowLog.stream = System.out; ReflectionHelpersX.abi(); synchronized (heard) { heard.reset(); } }
  @Test public void speaks() throws Exception {
    final BlockingQueue<Integer> q = new LinkedBlockingQueue<>(); android.content.Context c = RuntimeEnvironment.getApplication(); Voicebox v = new Voicebox(c, new Voicebox.Done() { public void done(int t, int code) { q.add(t * 1000 + code); } });
    File h = new File(c.getNoBackupFilesDir(), "voices"); int n = 1; for (String who : new String[]{"hfc_female", "joe"}) { synchronized (heard) { heard.reset(); } long t = System.nanoTime(); v.say("It closes at 6:00 pm today. It opens again at 8:00 am.", who, n, false); assertEquals("finished " + who, n * 1000, wait(q, 40)); System.out.println(who + " " + heard.size() / 44100. + " s of sound, first run took " + (System.nanoTime() - t) / 1000000 + " ms, files " + Arrays.toString(h.list())); assertTrue(heard.size() > 44100 * 3); try (FileOutputStream o = new FileOutputStream("app-" + who + ".pcm")) { heard.writeTo(o); } n++; assertEquals("only one voice is kept, nothing half done", 3, h.list().length); }
    // hushing: no more sound and no "finished"
    synchronized (heard) { heard.reset(); } StringBuilder b = new StringBuilder(); for (int i = 0; i < 30; i++) b.append("This is a sentence that goes on for a little while. "); v.say(b.toString(), "joe", 50, false); v.stop(); v.say("Yes.", "joe", 51, false); assertEquals(51000, wait(q, 20)); assertTrue("old words stopped " + heard.size(), heard.size() < 44100 * 6); assertNull(q.poll(500, TimeUnit.MILLISECONDS));
    // after two starts that never finished, it's left alone until it's picked by hand
    v.drop(); File trying = new File(h, "trying"); try (FileOutputStream o = new FileOutputStream(trying)) { o.write(1); o.write(1); } v.say("Yes.", "joe", 60, false); assertEquals(60302, wait(q, 20)); v.say("Yes.", "joe", 61, true); assertEquals(61000, wait(q, 20)); assertFalse(trying.exists());
    v.say("Yes.", "nobody", 70, false); assertEquals(70301, wait(q, 20)); v.say("...", "joe", 71, false); assertEquals(71303, wait(q, 20)); v.quit();
  }
  static void press(Activity a, int... k) { for (int c : k) { a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, c)); a.dispatchKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, c)); ShadowLooper.idleMainLooper(); } }
  @Test public void wholeApp() throws Exception {
    android.content.Context c = RuntimeEnvironment.getApplication(); try (FileOutputStream o = c.openFileOutput("sidekick.json", 0)) { o.write("{\"town\":\"x\",\"asked\":true,\"tour\":false}".getBytes()); }
    MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get(); java.lang.reflect.Field f = MainActivity.class.getDeclaredField("app"); f.setAccessible(true); App p = (App) f.get(a); if (p.guide.on()) p.guide.quit(); p.dlg = null; assertTrue(a.ownVoices()); ShadowLooper.idleMainLooper(2, TimeUnit.SECONDS);
    press(a, 22, 20,20,20,20,20,20,20,20,20,20,20, 23); assertEquals(App.READERS, p.screen); press(a, 20, 23); assertTrue(p.talking); long end = System.currentTimeMillis() + 40000; while (p.talking && System.currentTimeMillis() < end) { Thread.sleep(50); ShadowLooper.idleMainLooper(); } assertFalse("finishes", p.talking); assertNull("no trouble: " + (p.dlg == null ? "" : p.dlg.body), p.dlg); assertTrue(heard.size() > 44100 * 2);
    press(a, 23); assertEquals(App.SETTINGS, p.screen); assertEquals("v:joe", p.s.reader); press(a, 23, 19, 23); assertTrue(p.talking); press(a, 4); assertFalse(p.talking); a.onTrimMemory(20); Thread.sleep(300);
  }
  static class ReflectionHelpersX { static void abi() { org.robolectric.util.ReflectionHelpers.setStaticField(Build.class, "SUPPORTED_ABIS", new String[]{"arm64-v8a"}); } }
}
