package com.t9tools.launchpad;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.provider.CalendarContract.Instances;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

/** The optional line under the date: the next alarm, the next calendar event, or whichever comes first. */
final class Glance {
    static final String OFF = "off", ALARM = "alarm", EVENT = "event", FIRST = "first";
    private static final long SOON = 7 * DateUtils.DAY_IN_MILLIS, STARTED = 10 * DateUtils.MINUTE_IN_MILLIS;

    static final class Event {
        final String title; final long begin, end; final boolean allDay;
        Event(String title, long begin, long end, boolean allDay) { this.title = title; this.begin = begin; this.end = end; this.allDay = allDay; }
        /** Something that lasts all day waits behind that day's timed events. */
        long order() { return allDay ? begin + DateUtils.DAY_IN_MILLIS - 1 : begin; }
    }
    static final class Line {
        final int icon; final String text;
        Line(int icon, String text) { this.icon = icon; this.text = text; }
    }

    private final HomeActivity a;
    private final Handler main = new Handler(Looper.getMainLooper());
    private List<Event> events = Collections.emptyList();
    private boolean watching;
    private long read;
    private final ContentObserver observer = new ContentObserver(main) {
        @Override public void onChange(boolean self) { main.removeCallbacks(again); main.postDelayed(again, 1000); }     // a sync reports every event it touches
    };
    private final Runnable again = () -> { read = 0; load(); };

    Glance(HomeActivity a) { this.a = a; }

    String mode() { return a.store.get("glance", OFF); }
    boolean allowed() { return Actions.granted(a, Manifest.permission.READ_CALENDAR); }
    private boolean wantsEvents() { String m = mode(); return (m.equals(EVENT) || m.equals(FIRST)) && allowed(); }

    void start() { load(); }
    void stop() {
        if (watching) a.getContentResolver().unregisterContentObserver(observer);
        watching = false;
        main.removeCallbacks(again);
        read = 0;
    }
    /** Reads the coming week in the background, when wanted and not done within the hour. */
    void load() {
        long now = System.currentTimeMillis();
        if (!wantsEvents() || Math.abs(now - read) < DateUtils.HOUR_IN_MILLIS) return;
        read = now;
        try {
            if (!watching) { a.getContentResolver().registerContentObserver(CalendarContract.CONTENT_URI, true, observer); watching = true; }
        } catch (RuntimeException e) { /* read once an hour */ }
        Context c = a.getApplicationContext();
        new Thread(() -> { List<Event> l = read(c, now); main.post(() -> { events = l; a.changed(); }); }, "calendar").start();
    }
    private static List<Event> read(Context c, long now) {
        List<Event> out = new ArrayList<>();
        Uri.Builder u = Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(u, now - DateUtils.DAY_IN_MILLIS);
        ContentUris.appendId(u, now + SOON);
        String[] cols = { Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.STATUS, Instances.SELF_ATTENDEE_STATUS };
        try (Cursor q = c.getContentResolver().query(u.build(), cols, Instances.VISIBLE + "=1", null, Instances.BEGIN + " ASC")) {
            while (q != null && q.moveToNext() && out.size() < 200) {
                if (!q.isNull(4) && q.getInt(4) == Instances.STATUS_CANCELED || q.getInt(5) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue;
                boolean all = q.getInt(3) != 0;
                String t = q.getString(0);
                out.add(new Event(t == null || t.trim().isEmpty() ? "Event" : t.trim().replace('\n', ' '),
                    all ? local(q.getLong(1)) : q.getLong(1), all ? local(q.getLong(2)) : q.getLong(2), all));
            }
        } catch (RuntimeException e) { /* no calendar on this phone */ }
        return out;
    }
    /** All-day events are stored as midnight in London; this is the same date's midnight here. */
    static long local(long utc) {
        Calendar from = Calendar.getInstance(TimeZone.getTimeZone("UTC")), to = Calendar.getInstance();
        from.setTimeInMillis(utc);
        to.clear();
        to.set(from.get(Calendar.YEAR), from.get(Calendar.MONTH), from.get(Calendar.DAY_OF_MONTH));
        return to.getTimeInMillis();
    }

    /** Null when it is off or there is nothing coming up. */
    Line line() {
        String m = mode();
        if (m.equals(OFF)) return null;
        load();
        long now = System.currentTimeMillis(), alarm = m.equals(EVENT) || a.status.alarmAt <= now ? 0 : a.status.alarmAt;
        Event e = wantsEvents() ? next(events, now) : null;
        if (alarm != 0 && (e == null || alarm <= e.order())) return new Line(R.drawable.ic_alarm, when(alarm, now, false, true));
        return e == null ? null : new Line(R.drawable.ic_event, when(e.begin, now, e.allDay, e.allDay) + "  " + e.title);
    }
    static Event next(List<Event> l, long now) {
        Event best = null;
        for (Event e : l) {
            if (e.end <= now && e.end > e.begin || !e.allDay && e.begin < now - STARTED) continue;
            // Something that began days ago counts from today.
            Event x = e.allDay && e.begin < today(now) ? new Event(e.title, today(now), e.end, true) : e;
            if (best == null || x.order() < best.order()) best = x;
        }
        return best;
    }
    private static long today(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }
    private String when(long t, long now, boolean allDay, boolean roomy) {
        // Half a day of slack, as days with a clock change are not 24 hours long.
        long days = Math.round((today(t) - today(now)) / (double) DateUtils.DAY_IN_MILLIS);
        String day = days <= 0 ? "Today" : days == 1 && roomy ? "Tomorrow" : DateFormat.format(days < 7 ? "EEE" : "MMM d", new Date(t)).toString();
        if (allDay) return day;
        String time = DateFormat.format(a.hours24() ? "HH:mm" : "h:mm a", new Date(t)).toString();
        return days <= 0 ? time : day + " " + time;
    }
}
