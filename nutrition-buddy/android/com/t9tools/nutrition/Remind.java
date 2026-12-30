package com.t9tools.nutrition;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.util.AtomicFile;
import java.io.*;
import java.util.Calendar;

/** The notifications: the next message in the plan (see Plan), and a follow-up when the coach gets no answer. Wakes for it, shows it, and sets up the next one. Also runs after a restart, an update or a clock change. */
public final class Remind extends BroadcastReceiver {
    private static final String RING = "com.t9tools.nutrition.DAILY", CHANNEL = "daily";

    @Override public void onReceive(Context c, Intent i) {
        String t = read(c, false); if (t == null) t = read(c, true); if (t == null) return; Data d = Data.fromCsv(t);
        try { if (RING.equals(i.getAction()) && allowed(c)) ring(c, d, i); }      // with notifications turned off, nothing is sent and nothing counts as unanswered
        catch (RuntimeException e) { android.util.Log.e("NutritionBuddy", "reminder", e); }      // one bad message must not stop all the next ones
        set(c, d);
    }
    private static void ring(Context c, Data d, Intent i) {
        Friend f = Friend.unpack(notes(c)); int now = now(), slot = i.getIntExtra("slot", -1), who = 0, kind = 1; String[] w = null;
        if (!f.off) {
            if (slot == AGAIN) { who = f.who; w = Words.followUp(d, f, now); }
            else { Plan.Event e = Plan.due(d, i.getIntExtra("at", 0), now); if (e != null) { w = Words.send(d, f, e, now); if (e.kind == Plan.FAST) { kind = 2; who = Coach.FASTING; } else if (e.kind == Plan.RECAP) who = Coach.WEEK; } }      // null when it's already done, or enough has been said today
            notes(c, f.pack());
        }
        if (w != null) show(c, d, w, kind, who);
    }
    /** What the coach keeps track of. A file of its own, because the app may hold the log open while this writes. */
    static String notes(Context c) { return c.getSharedPreferences("coach", 0).getString("notes", ""); }
    static void notes(Context c, String t) { c.getSharedPreferences("coach", 0).edit().putString("notes", t).commit(); }
    private static final int PLAN = 0, AGAIN = 5, SLOTS = 7;
    /** Local time in minutes, the way the app counts. */
    static int now() { Calendar t = Calendar.getInstance(); return Dates.of(t.get(Calendar.YEAR), t.get(Calendar.MONTH) + 1, t.get(Calendar.DAY_OF_MONTH)) * 1440 + t.get(Calendar.HOUR_OF_DAY) * 60 + t.get(Calendar.MINUTE); }
    static AtomicFile file(Context c) { return new AtomicFile(new File(c.getFilesDir(), "log.csv")); }

    private static File spare(Context c) { return new File(c.getFilesDir(), "log.bak"); }
    /** The saved log, or its spare copy. Null when there is none or it's damaged. */
    static String read(Context c, boolean spare) {
        try { String t = new String((spare ? new AtomicFile(spare(c)) : file(c)).readFully(), "UTF-8"); return t.isEmpty() || t.charAt(0) == 0 ? null : t; } catch (IOException e) { return null; }
    }
    /** Is the spare copy missing, or more than a day old? */
    static boolean keepNow(Context c) { File s = spare(c); long age = System.currentTimeMillis() - s.lastModified(); return !s.exists() || age < 0 || age > 86400000L; }
    static synchronized void keep(Context c, String log) {
        AtomicFile f = new AtomicFile(spare(c)); FileOutputStream o = null; try { o = f.startWrite(); o.write(log.getBytes("UTF-8")); f.finishWrite(o); } catch (IOException e) { if (o != null) f.failWrite(o); }
    }

    /** What each alarm is set to, so that saving the log only bothers Android about the ones that move. Starts empty each time the app's process does. */
    private static final int[] planned = {-1, -1, -1, -1, -1, -1, -1};
    /** After the log changed. */
    static void update(Context c, Data d) { plan(c, d); }
    /** Sets all of them again, whatever was set before. */
    static void set(Context c, Data d) { java.util.Arrays.fill(planned, -1); plan(c, d); }
    private static void plan(Context c, Data d) {
        int now = now(); Friend f = Friend.unpack(notes(c)); Plan.Event e = f.off ? null : Plan.next(d, now);
        one(c, PLAN, e == null ? 0 : e.at, now); one(c, AGAIN, !f.off && d.level > Plan.QUIET && f.follow > now ? f.follow : 0, now);
        for (int i = 1; i < SLOTS; i++) if (i != AGAIN) one(c, i, 0, now);      // the ones that 3.3 and earlier used
    }
    /** at: local minutes, or 0 for none. */
    private static void one(Context c, int slot, int at, int now) {
        if (planned[slot] == at) return; planned[slot] = at;
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p = PendingIntent.getBroadcast(c, slot, new Intent(c, Remind.class).setAction(RING).putExtra("slot", slot).putExtra("at", at), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        m.cancel(p); if (at == 0) return; int clock = Dates.mod(at, 1440);
        Calendar t = Calendar.getInstance(); t.add(Calendar.DAY_OF_MONTH, (at - clock - (now - Dates.mod(now, 1440))) / 1440);
        t.set(Calendar.HOUR_OF_DAY, clock / 60); t.set(Calendar.MINUTE, clock % 60); t.set(Calendar.SECOND, 0); t.set(Calendar.MILLISECOND, 0);
        try { m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), p); }
        catch (SecurityException e) { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.getTimeInMillis(), p); }      // may be a few minutes late
    }
    /** The phone's own accent colour, which follows its wallpaper on Android 12 and up, or 0. */
    static int accent(Context c) { try { int i = c.getResources().getIdentifier("system_accent1_600", "color", "android"); return Build.VERSION.SDK_INT < 31 || i == 0 ? 0 : c.getResources().getColor(i, null); } catch (RuntimeException e) { return 0; } }
    /** The coach's face, beside the message like the picture of any other contact. */
    private static android.graphics.Bitmap face(int back, int fore) {
        int n = 128; android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas c = new android.graphics.Canvas(b); android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(back); c.drawCircle(64, 64, 64, p); p.setColor(fore); c.drawCircle(42, 50, 8.5f, p); c.drawCircle(86, 50, 8.5f, p); p.setStyle(android.graphics.Paint.Style.STROKE); p.setStrokeWidth(9.5f); p.setStrokeCap(android.graphics.Paint.Cap.ROUND); c.drawArc(new android.graphics.RectF(31, 32, 97, 96), 29, 122, false, p); return b;
    }
    /** Android 8 and up sorts notifications into channels. Newer calls are looked up by name because this is built against an older Android. */
    static Notification.Builder builder(Context c) {
        if (Build.VERSION.SDK_INT >= 26) try {
            Class<?> k = Class.forName("android.app.NotificationChannel");
            Object ch = k.getConstructor(String.class, CharSequence.class, int.class).newInstance(CHANNEL, "Food log reminders", 3);
            NotificationManager.class.getMethod("createNotificationChannel", k).invoke(c.getSystemService(Context.NOTIFICATION_SERVICE), ch);
            return Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(c, CHANNEL);
        } catch (Exception e) { /* fall through */ }
        return new Notification.Builder(c).setPriority(Notification.PRIORITY_DEFAULT).setDefaults(Notification.DEFAULT_ALL);
    }
    /** False when the user has turned this app's notifications off. */
    static boolean allowed(Context c) {
        try { return (Boolean) NotificationManager.class.getMethod("areNotificationsEnabled").invoke(c.getSystemService(Context.NOTIFICATION_SERVICE)); } catch (Exception e) { return true; }
    }
    /** The coach has one notification, and a newer message replaces an unread one: they're all in the chat. Plain reminders keep one for each kind. */
    static void show(Context c, Data d, String[] w, int kind, int who) {
        if (w == null) return; int now = now(); boolean coach = d.coach; Material m = Material.get(null, d.hue, accent(c), false); int color = d.you ? m.primary : App.BLUE;
        Intent go = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("reminder", kind); if (coach) go.putExtra("said", w[1]).putExtra("at", now).putExtra("who", who);
        PendingIntent open = PendingIntent.getActivity(c, 8 + kind, go, PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = builder(c).setSmallIcon(c.getResources().getIdentifier("note", "drawable", c.getPackageName())).setColor(color).setLargeIcon(coach ? face(d.you ? m.primary : App.GREEN, 0xFFFFFFFF) : null).setContentTitle(w[0]).setContentText(w[1])
                .setStyle(new Notification.BigTextStyle().bigText(w[1])).setCategory(Notification.CATEGORY_REMINDER).setContentIntent(open).setAutoCancel(true).build();
        try { ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(coach ? 1 : kind, n); } catch (RuntimeException e) { /* not allowed */ }
    }
}
