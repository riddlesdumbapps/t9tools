package com.t9tools.podbooth;

import android.content.*;
import android.os.*;
import java.io.*;
import java.util.*;

/** Downloads episodes, one at a time, and carries on where it stopped. */
final class Loads {
    private static Loads one; static synchronized Loads get(Context c) { if (one == null) one = new Loads(c.getApplicationContext()); return one; } static synchronized void forget() { if (one != null) one.halt(); one = null; }
    private final Context c; private final Db db; private final Handler h = new Handler(Looper.getMainLooper()); final List<Runnable> watchers = new ArrayList<>(); private final List<Runnable> after = new ArrayList<>(); private Thread t; private volatile boolean halt; volatile long now; volatile float part; private final Set<Long> byHand = Collections.synchronizedSet(new HashSet<>()); private volatile long dropped; LoadService service;
    private Loads(Context c) { this.c = c; db = Db.get(c); }
    boolean busy() { return t != null; }
    /** The user asked for this one: also without Wi-Fi. */
    void want(Ep e) { db.load(e, Ep.WAITING, ""); byHand.add(e.id); go(); if (service == null) try { c.startForegroundService(new Intent(c, LoadService.class)); } catch (RuntimeException ignored) { } tell(); }
    void remove(Ep e) { dropped = e.id; byHand.remove(e.id); if (!e.file.isEmpty()) new File(e.file).delete(); part(e).delete(); db.load(e, Ep.NONE, ""); tell(); }
    void halt() { halt = true; }
    void go() { go(null); }
    void go(Runnable then) { if (then != null) after.add(then); halt = false; if (t != null) return; t = new Thread(this::run, "downloads"); t.setPriority(Thread.MIN_PRIORITY); t.start(); tell(); }
    private Ep next() { List<Ep> l = db.loads(Ep.WAITING); for (Ep e : l) if (byHand.contains(e.id)) return e; return Net.free(c) && !l.isEmpty() ? l.get(0) : null; }
    private void run() {
        PowerManager.WakeLock w = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "podbooth:download"); w.acquire(3600000L);
        try { for (Ep e; !halt && (e = next()) != null; ) { now = e.id; part = 0; dropped = 0; h.post(this::tell); int tries = 0; while (true) try { fetch(e); break; } catch (IOException x) { if (halt || dropped == e.id) break; if (++tries >= 4) { if (Net.online(c)) db.load(e, Ep.FAILED, ""); else halt = true; break; } SystemClock.sleep(2000L * tries); } now = 0; h.post(this::tell); } } finally { now = 0; if (w.isHeld()) w.release(); }
        h.post(() -> { t = null; boolean more = !halt && next() != null; List<Runnable> a = new ArrayList<>(after); after.clear(); if (more) go(); for (Runnable r : a) r.run(); tell(); });
    }
    private File home() { File[] l = c.getExternalFilesDirs("episodes"); File f = new Prefs(c).card() && l.length > 1 && l[1] != null ? l[1] : l.length > 0 && l[0] != null ? l[0] : new File(c.getFilesDir(), "episodes"); f.mkdirs(); return f; }
    static boolean hasCard(Context c) { File[] l = c.getExternalFilesDirs("episodes"); return l.length > 1 && l[1] != null; }
    private File part(Ep e) { return new File(home(), e.id + ".part"); }
    private void fetch(Ep e) throws IOException {
        File p = part(e); long have = p.length();
        try (Net.Answer a = Net.open(e.url, have, null, null)) {
            if (a.code == 416) { p.delete(); throw new IOException("again"); } if (a.in == null) throw new IOException("Answer " + a.code); boolean on = a.code == 206; if (!on) have = 0; long all = a.length > 0 ? have + a.length : e.size; if (a.length > 0 && home().getUsableSpace() < a.length + (80L << 20)) { db.load(e, Ep.FAILED, ""); h.post(() -> { full = true; tell(); }); halt = true; return; }
            byte[] b = new byte[65536]; long done = have, said = 0; try (OutputStream o = new FileOutputStream(p, on)) { for (int n; (n = a.in.read(b)) > 0; ) { if (halt || dropped == e.id) return; o.write(b, 0, n); done += n; part = all > 0 ? Math.min(1, (float) done / all) : 0; long t = SystemClock.elapsedRealtime(); if (t - said > 700) { said = t; h.post(this::tell); } } }
            if (a.length > 0 && done < all) throw new IOException("Cut off"); String x = e.url.toLowerCase(Locale.ROOT).contains(".m4a") ? ".m4a" : ".mp3"; File f = new File(home(), e.id + x); if (!p.renameTo(f)) throw new IOException("No room"); if (dropped == e.id) { f.delete(); return; } db.load(e, Ep.HERE, f.getPath()); byHand.remove(e.id);
        }
    }
    boolean full; void tell() { for (Runnable r : new ArrayList<>(watchers)) r.run(); if (service != null) service.show(); }
}
