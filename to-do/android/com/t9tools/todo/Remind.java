package com.t9tools.todo;

import android.app.*;
import android.content.*;
import android.os.Build;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;

/**
 * Reminders as notifications. run() is the whole of it: show what's due, take away what no longer applies, and wake up for the next one. It's safe to call at any time, and it is
 * called after every change to the lists, when the app opens, at the time of a reminder, and after a restart, an update or a clock change. So a reminder that came due while the
 * phone was off is shown once it's back on.
 */
public final class Remind extends BroadcastReceiver {
    static final String ID = "reminder";
    private static final String RING = "com.t9tools.todo.RING", DONE = "com.t9tools.todo.DONE", LATER = "com.t9tools.todo.LATER", CHANNEL = "reminders", SHOWN = "shown";
    private static final int FLAGS = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    @Override public void onReceive(Context c, Intent i) {
        boolean done = DONE.equals(i.getAction());
        if (done || LATER.equals(i.getAction())) {
            long id = i.getLongExtra(ID, 0); notices(c).cancel(tag(id), 1);
            if (MainActivity.live != null) { MainActivity.live.fromNotice(id, done); return; }
            Store s = load(c); Store.Item x = s == null ? null : s.byId(id); if (x == null) return;
            long now = System.currentTimeMillis(); if (done) s.tick(x, true, now); else s.later(x, now);
            AtomicFile f = file(c); FileOutputStream o = null;
            try { o = f.startWrite(); o.write(s.save().getBytes("UTF-8")); f.finishWrite(o); } catch (IOException e) { if (o != null) f.failWrite(o); }
        }
        run(c);
    }
    static AtomicFile file(Context c) { return new AtomicFile(new File(c.getFilesDir(), "lists.txt")); }
    private static Store load(Context c) { try { return Store.load(new String(file(c).readFully(), "UTF-8")); } catch (IOException e) { return null; } }
    private static NotificationManager notices(Context c) { return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); }
    private static String tag(long id) { return "r" + id; }

    static void run(Context c) {
        Store s = load(c); if (s == null) return;
        SharedPreferences p = c.getSharedPreferences("reminders", 0); Set<String> was = p.getStringSet(SHOWN, new HashSet<String>()), shown = new HashSet<String>();
        long now = System.currentTimeMillis(), next = Long.MAX_VALUE; List<Store.Item> due = new ArrayList<Store.Item>();
        for (Store.TodoList l : s.lists) for (Store.Item i : l.items) {
            if (i.at == 0 || i.done) continue; long t = When.millis(i.at); String k = tag(i.id);
            if (was.contains(k)) shown.add(k); else if (t <= now) { due.add(i); shown.add(k); } else next = Math.min(next, t);
        }
        for (String k : was) if (!shown.contains(k)) notices(c).cancel(k, 1);     // ticked off, moved to later or deleted
        if (!shown.equals(was)) p.edit().putStringSet(SHOWN, shown).commit();
        for (Store.Item i : due) show(c, i, s.listOf(i).name);
        AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE); PendingIntent ring = PendingIntent.getBroadcast(c, 0, new Intent(c, Remind.class).setAction(RING), FLAGS);
        m.cancel(ring); if (next == Long.MAX_VALUE) return;
        try { m.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, ring); }
        catch (SecurityException e) { m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, ring); }      // may be a few minutes late
    }
    /** Android 8 and up sorts notifications into channels. Newer calls are looked up by name because this is built against an older Android. */
    private static Notification.Builder builder(Context c) {
        if (Build.VERSION.SDK_INT >= 26) try {
            Class<?> k = Class.forName("android.app.NotificationChannel");
            Object ch = k.getConstructor(String.class, CharSequence.class, int.class).newInstance(CHANNEL, "Reminders", 4);      // 4: makes a sound and shows on top
            k.getMethod("enableVibration", boolean.class).invoke(ch, true);
            NotificationManager.class.getMethod("createNotificationChannel", k).invoke(notices(c), ch);
            return Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(c, CHANNEL);
        } catch (Exception e) { /* fall through */ }
        return new Notification.Builder(c).setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL);
    }
    /** False when the user has turned this app's notifications off. */
    static boolean allowed(Context c) {
        try { return (Boolean) NotificationManager.class.getMethod("areNotificationsEnabled").invoke(notices(c)); } catch (Exception e) { return true; }
    }
    private static PendingIntent button(Context c, String action, long id) { return PendingIntent.getBroadcast(c, 0, new Intent(c, Remind.class).setAction(action).setData(android.net.Uri.parse("reminder:" + id)).putExtra(ID, id), FLAGS); }
    private static void show(Context c, Store.Item i, String list) {
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).setData(android.net.Uri.parse("reminder:" + i.id)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(ID, i.id), FLAGS);
        String t = "A little reminder from your list " + list; int icon = c.getResources().getIdentifier("note", "drawable", c.getPackageName());
        Notification n = builder(c).setSmallIcon(icon).setColor(App.BLUE).setContentTitle(i.text).setContentText(t).setStyle(new Notification.BigTextStyle().bigText(t)).setCategory(Notification.CATEGORY_REMINDER)
                .setWhen(When.millis(i.at)).setShowWhen(true).setContentIntent(open).setAutoCancel(true).addAction(icon, "Done", button(c, DONE, i.id)).addAction(icon, "In 1 hour", button(c, LATER, i.id)).build();
        try { notices(c).notify(tag(i.id), 1, n); } catch (RuntimeException e) { /* not allowed */ }
    }
}
