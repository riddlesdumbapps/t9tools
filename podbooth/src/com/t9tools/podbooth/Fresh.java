package com.t9tools.podbooth;

import android.app.job.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Looks for new episodes. Only reads as much of a feed as is new. */
final class Fresh {
    private static final ExecutorService work = Executors.newFixedThreadPool(3, r -> { Thread t = new Thread(r, "feeds"); t.setPriority(Thread.MIN_PRIORITY); return t; }); private static final Handler h = new Handler(Looper.getMainLooper()); static final List<Runnable> watchers = new ArrayList<>(); private static int busy; static long last;
    interface Done { void done(Show s, String trouble); }
    static boolean busy() { return busy > 0; }
    /** Reads one show's feed and keeps what it says. For any thread but the main one. */
    static void read(Context c, Show s, boolean all) throws Exception {
        Db db = Db.get(c); boolean known = s.id > 0 && !all; final Set<String> have = new HashSet<>(); if (known) for (Ep e : db.of(s.id, false)) have.add(e.guid); if (have.isEmpty()) known = false;
        try (Net.Answer a = Net.open(s.feed, -1, known ? s.etag : null, known ? s.modified : null)) {
            if (a.code == 304) { s.checked = System.currentTimeMillis(); db.save(s); return; } if (a.in == null) throw new IOException("Answer " + a.code); Show n = new Show(); n.title = ""; List<Ep> l; try { l = Feed.read(a.in, n, known ? have::contains : null); } catch (org.xmlpull.v1.XmlPullParserException x) { throw new IOException("Not a feed"); }
            if (!n.title.isEmpty()) s.title = n.title; if (!n.author.isEmpty()) s.author = n.author; if (!n.about.isEmpty()) s.about = n.about; if (!n.art.isEmpty()) s.art = n.art; if (!n.link.isEmpty()) s.link = n.link; s.etag = a.etag == null ? "" : a.etag; s.modified = a.modified == null ? "" : a.modified; s.checked = System.currentTimeMillis(); if (s.title.isEmpty()) s.title = "Podcast"; db.save(s); db.merge(s, l);
        }
    }
    static String say(Context c, Exception x) { return !Net.online(c) ? "No internet right now" : x instanceof java.net.SocketTimeoutException ? "The show's server is slow. Try again." : "The show's list couldn't be read"; }
    static void one(Context c, Show s, Done d) { busy++; work.execute(() -> { String t = null; try { read(c, s, s.checked == 0); } catch (Exception x) { t = say(c, x); } final String r = t; h.post(() -> { busy--; if (d != null) d.done(s, r); tell(); }); }); }
    /** All shows on the shelf. */
    static void all(Context c, Runnable then) {
        List<Show> l = Db.get(c).shelf(); last = SystemClock.elapsedRealtime(); if (l.isEmpty()) { if (then != null) h.post(then); return; } final int[] left = {l.size()}; busy++; tell();
        for (Show s : l) work.execute(() -> { try { read(c, s, false); } catch (Exception ignored) { } h.post(() -> { if (--left[0] == 0) { busy--; auto(c); tell(); if (then != null) then.run(); } }); });
    }
    /** Lines up the newest episode of each show, when that's wanted. */
    static void auto(Context c) { if (!new Prefs(c).auto()) return; Db db = Db.get(c); Set<Long> had = new HashSet<>(); boolean any = false; for (Ep e : db.fresh(100)) if (had.add(e.show) && e.load == Ep.NONE) { db.load(e, Ep.WAITING, ""); any = true; } if (any && Net.free(c)) Loads.get(c).go(); }
    static void tell() { for (Runnable r : new ArrayList<>(watchers)) r.run(); }

    /** Runs a few times a day by itself. */
    static void plan(Context c) { JobScheduler j = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE); if (j.getPendingJob(1) == null) j.schedule(new JobInfo.Builder(1, new ComponentName(c, Job.class)).setPeriodic(5 * 3600000L, 2 * 3600000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setRequiresBatteryNotLow(true).setPersisted(true).build()); }
    public static final class Job extends JobService {
        private boolean stopped;
        @Override public boolean onStartJob(JobParameters p) { all(this, () -> { if (stopped) return; if (!Net.free(this) || Db.get(this).loads(Ep.WAITING).isEmpty()) { jobFinished(p, false); return; } Loads.get(this).go(() -> { if (!stopped) jobFinished(p, false); }); }); return true; }
        @Override public boolean onStopJob(JobParameters p) { stopped = true; Loads.get(this).halt(); return false; }
    }
}
