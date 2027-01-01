package com.t9tools.updater;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;
import java.util.*;

/** Looks for new versions once a day or week, and says so once per version. Android picks the moment, so it costs next to no battery. */
public final class Daily extends JobService {
    private static final int ID = 1; static final int NOTE = 2; static final String CHANNEL = "updates";

    static void schedule(Context c) {
        JobScheduler s = (JobScheduler) c.getSystemService(JOB_SCHEDULER_SERVICE); int o = Phone.often(c); if (o > 1) { s.cancel(ID); return; }
        long every = (o == 0 ? 1 : 7) * 86400000L; JobInfo p = s.getPendingJob(ID); if (p != null && p.getIntervalMillis() == every) return;
        s.schedule(new JobInfo.Builder(ID, new ComponentName(c, Daily.class)).setPeriodic(every).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
    }
    @Override public boolean onStartJob(final JobParameters p) {
        new Thread("check") { @Override public void run() { boolean bad = Net.check(Daily.this) != null; if (!bad) tell(Daily.this); jobFinished(p, bad); } }.start(); return true;
    }
    @Override public boolean onStopJob(JobParameters p) { return true; }

    /** One notification for everything that's new, and only when something is newer than last time. */
    static void tell(Context c) {
        Catalog l = Catalog.parse(Phone.saved(c)); if (l == null) return; List<String> names = new ArrayList<>(); Set<String> now = new HashSet<>();
        for (Catalog.Entry e : l.apps) { int v = Phone.code(c, e.pkg); if (v > 0 && v < e.code && Phone.fits(e) && Trust.signed(e.pkg, Phone.signer(c, e.pkg))) { names.add(e.name + " " + e.version); now.add(e.pkg + ":" + e.code); } }
        SharedPreferences s = c.getSharedPreferences("state", 0); Set<String> told = s.getStringSet("told", new HashSet<String>());
        if (names.isEmpty()) { Work.notices(c).cancel(NOTE); return; } if (told.containsAll(now) || MainActivity.live != null && MainActivity.live.front) return;
        s.edit().putStringSet("told", now).apply(); NotificationManager m = Work.notices(c); m.createNotificationChannel(new NotificationChannel(CHANNEL, "New versions", NotificationManager.IMPORTANCE_DEFAULT));
        StringBuilder b = new StringBuilder(); for (String n : names) b.append(b.length() > 0 ? ", " : "").append(n);
        m.notify(NOTE, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.note).setColor(App.BLUE).setContentTitle(names.size() == 1 ? "An update is ready" : names.size() + " updates are ready").setContentText(b).setStyle(new Notification.BigTextStyle().bigText(b)).setContentIntent(Work.open(c)).setAutoCancel(true).build());
    }
    static void seen(Context c) { Work.notices(c).cancel(NOTE); Work.notices(c).cancel(NOTE + 1); }
    /** This app has replaced itself, which closed it. */
    public static final class Replaced extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            schedule(c); if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) return; NotificationManager m = Work.notices(c); m.createNotificationChannel(new NotificationChannel(CHANNEL, "New versions", NotificationManager.IMPORTANCE_DEFAULT));
            m.notify(NOTE + 1, new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.note).setColor(App.BLUE).setContentTitle("T9Tools is up to date").setContentText("It's now version " + App.VERSION).setContentIntent(Work.open(c)).setAutoCancel(true).build());
        }
    }
}
