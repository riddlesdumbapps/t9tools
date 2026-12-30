package com.t9tools.todo;

import java.util.*;

/**
 * Days and times for reminders. A moment is kept the way it reads on a clock, as year month day hour minute in one number (202612311730),
 * so 9 in the morning stays 9 in the morning after a flight or a clock change.
 */
final class When {
    static final String[] DAYS = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"},
            MONTHS = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};

    static long of(Calendar c) { return ((c.get(Calendar.YEAR) * 100L + c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)) * 10000 + c.get(Calendar.HOUR_OF_DAY) * 100 + c.get(Calendar.MINUTE); }
    static long of(long millis) { return of(calendar(millis)); }
    static Calendar calendar(long millis) { Calendar c = new GregorianCalendar(); c.setTimeInMillis(millis); return c; }
    static Calendar read(long w) {
        Calendar c = new GregorianCalendar(); c.clear();
        c.set((int) (w / 100000000), (int) (w / 1000000 % 100) - 1, (int) (w / 10000 % 100), (int) (w / 100 % 100), (int) (w % 100)); return c;
    }
    static long millis(long w) { return read(w).getTimeInMillis(); }
    /** So many days from now, at this time. */
    static long day(long now, int days, int hour, int minute) {
        Calendar c = calendar(now); c.add(Calendar.DAY_OF_MONTH, days); return of(c) / 10000 * 10000 + hour * 100 + minute;
    }
    static boolean real(long w) { return w > 200001010000L && w < 999912312359L && of(read(w)) == w; }

    static String time(int hour, int minute, boolean h24) {
        String m = (minute < 10 ? "0" : "") + minute; return h24 ? hour + ":" + m : (hour + 11) % 12 + 1 + ":" + m + (hour < 12 ? " AM" : " PM");
    }
    static String time(long w, boolean h24) { return time((int) (w / 100 % 100), (int) (w % 100), h24); }
    /** Whole days from now, counted on the calendar. */
    static int daysAway(long w, long now) { return (int) Math.round((millis(w / 10000 * 10000) - millis(of(now) / 10000 * 10000)) / 86400000.0); }
    /** "Today, 3:00 PM", "Friday, 9:00 AM", "Jan 14, 9:00 AM". */
    static String label(long w, long now, boolean h24) {
        int d = daysAway(w, now); Calendar c = read(w); String day;
        if (d == 0) day = "Today"; else if (d == 1) day = "Tomorrow"; else if (d == -1) day = "Yesterday"; else if (d > 1 && d < 7) day = DAYS[c.get(Calendar.DAY_OF_WEEK) - 1];
        else { day = MONTHS[c.get(Calendar.MONTH)].substring(0, 3) + " " + c.get(Calendar.DAY_OF_MONTH); if (c.get(Calendar.YEAR) != calendar(now).get(Calendar.YEAR)) day += " " + c.get(Calendar.YEAR); }
        return day + ", " + time(w, h24);
    }
    static String longDay(Calendar c) { return DAYS[c.get(Calendar.DAY_OF_WEEK) - 1] + ", " + MONTHS[c.get(Calendar.MONTH)] + " " + c.get(Calendar.DAY_OF_MONTH); }
}
