package com.t9tools.weighin;
import android.content.*; import android.content.pm.*; import android.database.Cursor; import android.net.Uri; import org.junit.*; import org.junit.runner.*; import org.robolectric.*; import org.robolectric.annotation.*; import org.robolectric.shadows.*;
import static org.junit.Assert.*;
/** Nutrition Buddy reads the weights through this, on a simulated Android 14 phone. Only an app signed with the same key gets them, and nothing can be changed. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 34)
public class ShareVet {
  static final Uri U = Uri.parse("content://com.t9tools.weighin.weights");
  static void app(Context c, String name, int uid, String key) { PackageInfo p = new PackageInfo(); p.packageName = name; p.applicationInfo = new ApplicationInfo(); p.applicationInfo.packageName = name; p.applicationInfo.uid = uid; p.signatures = new Signature[]{new Signature(key)}; ShadowPackageManager m = Shadows.shadowOf(c.getPackageManager()); m.installPackage(p); m.setPackagesForUid(uid, name); }
  static String ask(Context c) { Cursor q = Robolectric.setupContentProvider(Share.class, "com.t9tools.weighin.weights").query(U, null, null, null, null); if (q == null) return null; assertTrue(q.moveToFirst()); String t = q.getString(0); q.close(); return t; }
  @Test public void sharing() throws Exception { Context c = RuntimeEnvironment.getApplication(); int me = android.os.Process.myUid(); ShadowPackageManager m = Shadows.shadowOf(c.getPackageManager()); PackageInfo own = m.getInternalMutablePackageInfo(c.getPackageName()); own.signatures = new Signature[]{new Signature("aa11")};
    m.setPackagesForUid(me, c.getPackageName()); app(c, "com.t9tools.nutrition", 10201, "aa11"); app(c, "com.other", 10202, "bb22");
    Store s = new Store(); int t = Remind.now() / 1440; s.kg.put(t - 2, 81.234); s.kg.put(t, 80.5); s.goalKg = 70; android.util.AtomicFile f = Remind.file(c); java.io.FileOutputStream o = f.startWrite(); o.write(s.toCsv(false).getBytes("UTF-8")); f.finishWrite(o);
    ShadowBinder.setCallingUid(10202); assertNull("another app gets nothing", ask(c)); ShadowBinder.setCallingUid(10201); String got = ask(c); System.out.println(got); assertEquals("lb\n" + (t - 2) + ",81.23\n" + t + ",80.50", got); assertFalse("no goal", got.contains("70"));
    Share x = Robolectric.setupContentProvider(Share.class, "com.t9tools.weighin.weights"); assertNull(x.insert(U, new ContentValues())); assertEquals(0, x.delete(U, null, null)); assertEquals(0, x.update(U, new ContentValues(), null, null)); assertEquals(got, ask(c)); ShadowBinder.reset(); }
}
