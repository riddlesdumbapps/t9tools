package com.t9tools.pocketbook;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.util.AtomicFile;
import java.io.*;
import java.util.Calendar;

/** The daily notification, and a follow-up when the coach gets no answer. Wakes at the chosen time, shows it, and sets up the next one. Also runs after a restart, an update or a clock change. */
public final class Remind extends BroadcastReceiver {
    private static final String RING = "com.t9tools.pocketbook.DAILY", AGAIN = "com.t9tools.pocketbook.AGAIN", CHANNEL = "daily";

    @Override public void onReceive(Context c, Intent i) {
        String t = read(c, false); if (t == null) t = read(c, true); if (t == null) return; Data d = Data.fromCsv(t); if (!d.remind || Friend.unpack(notes(c)).off && d.coach) return;
        try { if ((RING.equals(i.getAction()) || AGAIN.equals(i.getAction())) && allowed(c)) ring(c, d, RING.equals(i.getAction())); }      // with notifications turned off, nothing is sent and nothing counts as unanswered
        catch (RuntimeException e) { android.util.Log.e("Pocketbook", "reminder", e); }      // one bad message must not stop all the next ones
        set(c, !(Friend.unpack(notes(c)).off && d.coach), d.remindAt);
    }
    private static void ring(Context c, Data d, boolean daily) {
        Friend f = Friend.unpack(notes(c)); int now = now(); String[] w = daily ? Words.daily(d, f, now) : Words.followUp(d, f, now); notes(c, f.pack()); if (w != null) show(c, d, w, now);
    }
    /** What the coach keeps track of. A file of its own, because the app may hold the log open while this writes. */
    static String notes(Context c) { return c.getSharedPreferences("coach", 0).getString("notes", ""); }
    static void notes(Context c, String t) { c.getSharedPreferences("coach", 0).edit().putString("notes", t).commit(); }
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

    /** The daily one, and the coach's follow-up when one is planned. */
    static void set(Context c, boolean on, int minutes) {
        int now = now(), day = now - Dates.mod(now, 1440), again = Friend.unpack(notes(c)).follow;
        one(c, RING, on ? day + minutes + (day + minutes <= now ? 1440 : 0) : 0, now); one(c, AGAIN, on && again > now ? again : 0, now);
    }
    /** at: local minutes, or 0 for none. */
    private static void one(Context c, String what, int at, int now) {
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, Remind.class).setAction(what), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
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
            Object ch = k.getConstructor(String.class, CharSequence.class, int.class).newInstance(CHANNEL, "Daily reminder", 3);
            NotificationManager.class.getMethod("createNotificationChannel", k).invoke(c.getSystemService(Context.NOTIFICATION_SERVICE), ch);
            return Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(c, CHANNEL);
        } catch (Exception e) { /* fall through */ }
        return new Notification.Builder(c).setPriority(Notification.PRIORITY_DEFAULT).setDefaults(Notification.DEFAULT_ALL);
    }
    /** False when the user has turned this app's notifications off, all of them or just the daily one. */
    static boolean allowed(Context c) {
        Object m = c.getSystemService(Context.NOTIFICATION_SERVICE);
        try { if (!(Boolean) NotificationManager.class.getMethod("areNotificationsEnabled").invoke(m)) return false; } catch (Exception e) { return true; }
        if (Build.VERSION.SDK_INT >= 26) try { Object ch = NotificationManager.class.getMethod("getNotificationChannel", String.class).invoke(m, CHANNEL); return ch == null || (Integer) ch.getClass().getMethod("getImportance").invoke(ch) != 0; } catch (Exception e) { /* then it's allowed */ }
        return true;
    }
    private static void show(Context c, Data d, String[] w, int at) {
        Material m = Material.get(null, d.hue, accent(c), false); int color = d.you ? m.primary : App.BLUE;
        PendingIntent open = PendingIntent.getActivity(c, 1, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("said", w[1]).putExtra("at", at), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = builder(c).setSmallIcon(c.getResources().getIdentifier("note", "drawable", c.getPackageName())).setColor(color).setLargeIcon(d.coach ? face(d.you ? m.primary : App.GREEN, 0xFFFFFFFF) : null).setContentTitle(w[0]).setContentText(w[1])
                .setStyle(new Notification.BigTextStyle().bigText(w[1])).setCategory(Notification.CATEGORY_REMINDER).setContentIntent(open).setAutoCancel(true).build();
        try { ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(1, n); } catch (RuntimeException e) { /* not allowed */ }
    }
}
