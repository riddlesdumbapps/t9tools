package com.t9tools.podbooth;

import java.util.*;

/** One episode. */
final class Ep {
    static final int NONE = 0, WAITING = 1, HERE = 3, FAILED = 4;
    long id, show, date, size, pos, heard; String guid = "", title = "", about = "", url = "", art = "", chapters = "", file = ""; int secs, load; boolean done; double queue;
    /** Filled in when the show is known too. */ String showTitle = "", showArt = "";
    boolean here() { return load == HERE && !file.isEmpty() && new java.io.File(file).exists(); }
    boolean begun() { return !done && pos > 5000; }
    float part() { return secs <= 0 ? 0 : Math.min(1, pos / 1000f / secs); }
    String picture() { return art.isEmpty() ? showArt : art; }
    static String minutes(long s) { if (s <= 0) return ""; long m = Math.max(1, Math.round(s / 60.0)); return m < 60 ? m + " min" : m / 60 + " h" + (m % 60 == 0 ? "" : " " + m % 60); }
    static String clock(long ms) { long s = Math.max(0, ms) / 1000; return s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.US, "%d:%02d", s / 60, s % 60); }
    String left() { return secs <= 0 ? "" : minutes(Math.max(60, secs - pos / 1000)) + " left"; }
    static String day(long date) {
        if (date <= 0) return ""; Calendar a = Calendar.getInstance(), b = Calendar.getInstance(); b.setTimeInMillis(date); boolean year = a.get(Calendar.YEAR) == b.get(Calendar.YEAR);
        if (year && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)) return "Today"; a.add(Calendar.DAY_OF_YEAR, -1); if (a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)) return "Yesterday";
        boolean near = Math.abs(System.currentTimeMillis() - date) < 300L * 86400000; return new java.text.SimpleDateFormat(near ? "MMM d" : "MMM d, yyyy", Locale.getDefault()).format(new Date(date));
    }
}
