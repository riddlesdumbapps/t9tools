package com.t9tools.updater;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.wifi.WifiManager;
import android.os.*;
import java.io.*;

/**
 * Does the updating, one app after the other: download, check, hand to Android. A foreground service, so it goes on with the phone closed.
 * Android decides whether to ask the user; if it does, the question is shown as soon as the app is in front.
 */
public final class Work extends Service {
    static final String PKGS = "pkgs", SESSION = "session", CHANNEL = "working";
    private static final int NOTE = 1;
    /** The work in hand or just finished. Main thread only, except for the volatile parts of its items. */
    static Job job;
    /** Android's question, while there is one. */
    static Intent question; private static boolean shown;
    private static final Handler main = new Handler(Looper.getMainLooper());
    private final Object turn = new Object(); private static Work live; private int result = WAIT, session = -1; private String words = "";
    private static final int WAIT = 99;

    static void begin(Context c, String[] pkgs) { c.startForegroundService(new Intent(c, Work.class).putExtra(PKGS, pkgs)); }
    static void stop() { if (job == null) return; job.stop = true; Work w = live; if (w != null) synchronized (w.turn) { w.turn.notifyAll(); } }

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        foreground(); String[] p = i == null ? null : i.getStringArrayExtra(PKGS); if (live != null) return START_NOT_STICKY;
        Catalog l = Catalog.parse(Phone.saved(this)); if (p == null || l == null) { stopSelf(); return START_NOT_STICKY; }
        final Job j = new Job(); final java.util.List<Catalog.Entry> es = new java.util.ArrayList<>();
        for (String x : p) { Catalog.Entry e = l.find(x); if (e == null) continue; Job.Item t = new Job.Item(x, e.name, e.size); t.fresh = Phone.code(this, x) == 0; j.items.add(t); es.add(e); }
        if (es.isEmpty()) { stopSelf(); return START_NOT_STICKY; }
        live = this; job = j; tell(); new Thread("work") { @Override public void run() { work(j, es); } }.start(); return START_NOT_STICKY;
    }
    private void work(Job j, java.util.List<Catalog.Entry> es) {
        PowerManager.WakeLock w = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "t9tools:update"); w.acquire(60 * 60000L);
        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE); WifiManager.WifiLock wl = wm == null ? null : wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "t9tools:update"); if (wl != null) wl.acquire();
        try { for (int i = 0; i < es.size(); i++) one(j, j.items.get(i), es.get(i)); }
        finally { if (wl != null && wl.isHeld()) wl.release(); if (w.isHeld()) w.release(); main.post(new Runnable() { @Override public void run() { live = null; question = null; tell(); stopForeground(STOP_FOREGROUND_REMOVE); done(j); stopSelf(); } }); }
    }
    /** How it went, for when the phone was closed in the meantime. */
    private void done(Job j) {
        int ok = j.count(Job.DONE), bad = j.count(Job.FAILED); if (ok + bad == 0 || MainActivity.live != null && MainActivity.live.front) return; boolean fresh = false; for (Job.Item t : j.items) fresh |= t.fresh && t.state == Job.DONE; String why = null, name = null; for (Job.Item t : j.items) { if (t.state == Job.FAILED) why = t.name + ": " + t.why; if (t.state == Job.DONE) name = t.name; }
        notices(this).createNotificationChannel(new NotificationChannel("done", "When updating is done", NotificationManager.IMPORTANCE_LOW));
        notices(this).notify(Daily.NOTE + 1, new Notification.Builder(this, "done").setSmallIcon(R.drawable.note).setColor(App.BLUE).setContentTitle(ok == 0 ? "That didn't work" : ok == 1 ? name + (fresh ? " is installed" : " is up to date") : ok + (fresh ? " apps are ready" : " apps are up to date")).setContentText(why).setContentIntent(open(this)).setAutoCancel(true).build());
    }
    private void set(Job.Item t, int state) { t.state = state; changed(); }
    private long said; private void changed() { main.post(new Runnable() { @Override public void run() { tell(); } }); }
    private static void tell() { Work w = live; if (w != null) w.note(); if (MainActivity.live != null) MainActivity.live.progress(); }

    private void one(final Job j, final Job.Item t, Catalog.Entry e) {
        if (j.stop) { set(t, Job.STOPPED); return; } File dir = new File(getCacheDir(), "apk"); dir.mkdirs(); File f = new File(dir, e.pkg + "-" + e.code + "-" + e.sha.substring(0, 8) + ".apk");
        File[] old = dir.listFiles(); if (old != null) for (File x : old) if (x.getName().startsWith(e.pkg + "-") && !x.getName().startsWith(f.getName())) x.delete();
        try {
            set(t, Job.LOADING); if (getCacheDir().getUsableSpace() < e.size * 5 / 2 + (20 << 20)) throw new Net.Trouble("There isn't enough room on the phone. It needs about " + Catalog.size(e.size * 5 / 2 + (20 << 20)) + " free.");
            if (f.length() != e.size || !Net.sha(f).equals(e.sha)) { f.delete(); Net.fetch(this, e.url, f, e.size, e.sha, new Net.Progress() {
                @Override public void at(long got) { t.got = got; long n = SystemClock.elapsedRealtime(); if (n - said > 400) { said = n; changed(); } } @Override public boolean stop() { return j.stop; } }); }
            if (j.stop) { set(t, Job.STOPPED); return; }
            t.got = t.size; verify(f, e); set(t, Job.INSTALLING); install(j, t, e, f); f.delete();
            set(t, Job.DONE);
        } catch (Stopped x) { set(t, Job.STOPPED); } catch (IOException x) { t.why = x instanceof Net.Trouble ? x.getMessage() : "Something went wrong while saving it. Is the phone's storage full?"; set(t, Job.FAILED); } catch (RuntimeException x) { t.why = "Android wouldn't install it (" + x.getClass().getSimpleName() + ")."; set(t, Job.FAILED); }
    }
    private static final class Stopped extends IOException { }
    /** The file must be the app it says it is, signed by its own maker and newer than what's here. Android checks the key again by itself. */
    @SuppressWarnings("deprecation")
    private void verify(File f, Catalog.Entry e) throws IOException { String w = wrong(this, getPackageManager().getPackageArchiveInfo(f.getPath(), PackageManager.GET_SIGNATURES), e); if (w != null) { f.delete(); throw new Net.Trouble(w); } }
    static String wrong(Context c, PackageInfo p, Catalog.Entry e) {
        if (p == null || !e.pkg.equals(p.packageName) || p.versionCode != e.code) return "The download wasn't the app it should be, so it was thrown away.";
        if (!Trust.signed(e.pkg, Phone.cert(p))) return "The download wasn't signed by the app's maker, so it was thrown away.";
        int now = Phone.code(c, e.pkg); if (now > 0 && !Trust.signed(e.pkg, Phone.signer(c, e.pkg))) return "The copy on your phone came from somewhere else, so Android won't let this one replace it."; return now >= e.code ? "Your phone already has this version or a newer one." : null;
    }

    private void install(Job j, Job.Item t, Catalog.Entry e, File f) throws IOException {
        PackageInstaller pi = getPackageManager().getPackageInstaller(); PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(e.pkg); sp.setSize(f.length()); sp.setInstallReason(PackageManager.INSTALL_REASON_USER);
        if (Build.VERSION.SDK_INT >= 31) sp.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);      // no question where Android agrees
        if (Build.VERSION.SDK_INT >= 33) sp.setPackageSource(PackageInstaller.PACKAGE_SOURCE_STORE);
        for (PackageInstaller.SessionInfo s : pi.getMySessions()) try { pi.abandonSession(s.getSessionId()); } catch (RuntimeException x) { /* already gone */ }
        int id = pi.createSession(sp); synchronized (turn) { result = WAIT; session = id; }
        try {
            try (PackageInstaller.Session s = pi.openSession(id)) {
                try (InputStream i = new FileInputStream(f); OutputStream o = s.openWrite("app", 0, f.length())) { byte[] b = new byte[65536]; for (int n; (n = i.read(b)) > 0; ) o.write(b, 0, n); s.fsync(o); }
                Intent a = new Intent(this, Answer.class).setAction("answer").setPackage(getPackageName()).putExtra(SESSION, id);
                s.commit(PendingIntent.getBroadcast(this, id, a, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
            }
            long until = SystemClock.elapsedRealtime() + 15 * 60000L;
            synchronized (turn) { while (result == WAIT && !(j.stop && t.state == Job.ASKING) && SystemClock.elapsedRealtime() < until) try { turn.wait(5000); } catch (InterruptedException x) { break; } }
        } catch (IOException | RuntimeException x) { try { pi.abandonSession(id); } catch (RuntimeException y) { /* gone */ } throw x; }
        int r = result; main.post(new Runnable() { @Override public void run() { question = null; } });
        if (r == PackageInstaller.STATUS_SUCCESS) return; if (r == WAIT) { try { pi.abandonSession(id); } catch (RuntimeException x) { /* gone */ } if (j.stop) throw new Stopped(); throw new Net.Trouble("Android didn't get an answer in time. Try again when you're ready."); }
        throw new Net.Trouble(why(r, words));
    }
    static String why(int r, String m) {
        switch (r) {
            case PackageInstaller.STATUS_FAILURE_ABORTED: return "It was cancelled. Nothing has changed.";
            case PackageInstaller.STATUS_FAILURE_STORAGE: return "There isn't enough room on the phone.";
            case PackageInstaller.STATUS_FAILURE_BLOCKED: return "This phone blocked it. " + m;
            case PackageInstaller.STATUS_FAILURE_CONFLICT: return "It clashes with the copy on your phone. " + m;
            case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE: return "This version doesn't run on your phone.";
            default: return "Android wouldn't install it. " + m;
        }
    }
    /** What Android has to say about an install. */
    public static final class Answer extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            Work w = live; int id = i.getIntExtra(SESSION, -1), s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE); if (w == null || id != w.session) return;
            if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                question = i.getParcelableExtra(Intent.EXTRA_INTENT); shown = false; Job.Item t = job.now(); if (t != null) t.state = Job.ASKING; tell(); if (MainActivity.live != null && MainActivity.live.front) ask(MainActivity.live); return;
            }
            String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE); synchronized (w.turn) { w.words = m == null ? "" : m; w.result = s; w.turn.notifyAll(); }
        }
    }
    /** Shows Android's question. */
    static void ask(Activity a) { Intent q = question; if (q == null) return; shown = true; try { a.startActivity(q); } catch (RuntimeException e) { /* the button stays */ } }
    /** The app is in front again: a question that came while it was away is shown now. */
    static void front(Activity a) { if (question != null && !shown) ask(a); }

    // ---- the notification that goes with it
    static NotificationManager notices(Context c) { return (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE); }
    static PendingIntent open(Context c) { return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }
    private int asked = -1;
    private Notification build() {
        NotificationManager m = notices(this); m.createNotificationChannel(new NotificationChannel(CHANNEL, "While updating", NotificationManager.IMPORTANCE_LOW)); m.createNotificationChannel(new NotificationChannel("question", "Android's questions", NotificationManager.IMPORTANCE_DEFAULT));
        Job.Item t = job == null ? null : job.now(); boolean q = t != null && t.state == Job.ASKING;
        return new Notification.Builder(this, q ? "question" : CHANNEL).setSmallIcon(R.drawable.note).setColor(App.BLUE).setContentTitle(t == null ? "T9Tools" : q ? "Android needs your OK" : (t.fresh ? "Installing " : "Updating ") + t.name).setContentText(q ? "Open T9Tools to go on with " + t.name : job == null || job.items.size() < 2 ? null : job.place() + " of " + job.items.size())
            .setProgress(q ? 0 : 100, job == null ? 0 : Math.round(job.part() * 100), false).setOngoing(true).setOnlyAlertOnce(!q || asked == session).setContentIntent(open(this)).build();
    }
    private void foreground() { if (Build.VERSION.SDK_INT >= 29) startForeground(NOTE, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC); else startForeground(NOTE, build()); }
    private void note() { if (job == null || job.over()) return; Notification n = build(); Job.Item t = job.now(); if (t != null && t.state == Job.ASKING) asked = session; notices(this).notify(NOTE, n); }
}
