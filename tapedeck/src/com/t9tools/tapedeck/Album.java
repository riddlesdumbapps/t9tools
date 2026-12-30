package com.t9tools.tapedeck;

import java.util.*;

/** One folder of music: a tape. */
final class Album {
    static final class Song {
        String path, title, artist = "", album = ""; int track; long id = -1, length, stamp, size;
    }
    String folder, title, artist = ""; final List<Song> songs = new ArrayList<Song>();
    /** A picture found in the folder, or null. */
    String picture;
    /** Goes up when the cover changes, so the jacket is drawn again. */
    int version;
    /** What Art.cover last found: 0 not looked yet, 1 has a cover, 2 has none. */
    volatile int coverState;

    long length() { long n = 0; for (Song s : songs) n += s.length; return n; }
    String key() { return folder; }
    @Override public String toString() { return title; }

    /** Side A gets the songs up to the one that ends closest to the middle of the tape. Always at least one, and a one-song tape has no side B. */
    static int sideA(List<Song> l) {
        if (l.size() < 2) return l.size();
        long all = 0; boolean known = true; for (Song s : l) { all += s.length; known &= s.length > 0; }
        if (!known) return (l.size() + 1) / 2;
        long sum = 0, best = Long.MAX_VALUE; int at = 1;
        for (int i = 0; i < l.size() - 1; i++) { sum += l.get(i).length; long off = Math.abs(all - 2 * sum); if (off < best) { best = off; at = i + 1; } }
        return at;
    }
    /** For sorting and for jumping with the number keys: "The Lanterns" counts as L. */
    static String sortable(String s) {
        String t = java.text.Normalizer.normalize(s == null ? "" : s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
        for (String a : new String[]{"the ", "a ", "an "}) if (t.startsWith(a) && t.length() > a.length()) return t.substring(a.length());
        return t;
    }
    static String clock(long ms) { long s = Math.max(0, ms / 1000); return s >= 3600 ? s / 3600 + ":" + two(s / 60 % 60) + ":" + two(s % 60) : s / 60 + ":" + two(s % 60); }
    private static String two(long n) { return n < 10 ? "0" + n : "" + n; }
}
