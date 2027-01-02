package com.t9tools.atlas;

import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * What BC Transit says right now: delays, cancelled trips and notices (GTFS-realtime). Reads only the fields Atlas needs
 * from the protobuf messages, so no library is needed. Plain Java, tested on a computer.
 */
final class BusLive implements BusData.Live {
    static final int SCHEDULED = 0, SKIPPED = 1, NO_DATA = 2, CANCELED = 3, DELETED = 7;
    private static final class Stop { int seq = -1, rel, arrDelay, depDelay; boolean arr, dep; long arrTime, depTime; String id = ""; }
    private static final class Trip { String id = "", date = ""; int rel, delay; boolean hasDelay; final List<Stop> stops = new ArrayList<>(); }
    static final class Notice { String title = "", text = ""; final List<String> routes = new ArrayList<>(), stops = new ArrayList<>(); final List<long[]> when = new ArrayList<>(); boolean all;
        String line() { String s = text.replace('\n', ' '); return title.isEmpty() ? s : s.isEmpty() || s.equals(title) ? title : title + ": " + s; }
        boolean now(long t) { if (when.isEmpty()) return true; for (long[] w : when) if (t >= w[0] && (w[1] == 0 || t < w[1])) return true; return false; } }
    /** When BC Transit made this, in seconds. */
    long made; private final Map<String, Trip> trips = new HashMap<>();
    int size() { return trips.size(); }

    // ---------------------------------------------------------------- protobuf
    private static final class In {
        final byte[] b; int p; final int end; int field, wire; In(byte[] b, int p, int end) { this.b = b; this.p = p; this.end = end; }
        boolean next() { if (p >= end) return false; long k = num(); field = (int) (k >>> 3); wire = (int) k & 7; return true; }
        long num() { long v = 0; for (int s = 0; s < 64; s += 7) { if (p >= end) throw new IllegalStateException("cut off"); byte x = b[p++]; v |= (long) (x & 127) << s; if (x >= 0) return v; } throw new IllegalStateException("bad number"); }
        private int len() { long n = num(); if (n < 0 || n > end - p) throw new IllegalStateException("cut off"); return (int) n; }
        In in() { int n = len(); In i = new In(b, p, p + n); p += n; return i; }
        String str() { int n = len(); p += n; return new String(b, p - n, n, StandardCharsets.UTF_8); }
        void skip() { switch (wire) { case 0: num(); break; case 1: p += 8; break; case 2: { int n = len(); p += n; break; } case 5: p += 4; break; default: throw new IllegalStateException("bad field"); } if (p > end) throw new IllegalStateException("cut off"); }
    }
    private static long header(In i) { long t = 0; while (i.next()) if (i.field == 3 && i.wire == 0) t = i.num(); else i.skip(); return t; }

    static BusLive read(byte[] b) {
        BusLive l = new BusLive(); In i = new In(b, 0, b.length);
        while (i.next()) if (i.field == 1 && i.wire == 2) l.made = header(i.in()); else if (i.field == 2 && i.wire == 2) { In e = i.in(); while (e.next()) if (e.field == 3 && e.wire == 2) { Trip t = trip(e.in()); if (!t.id.isEmpty()) l.trips.put(t.id + "/" + t.date, t); } else e.skip(); } else i.skip();
        return l;
    }
    private static Trip trip(In i) {
        Trip t = new Trip();
        while (i.next()) {
            if (i.field == 1 && i.wire == 2) { In d = i.in(); while (d.next()) if (d.field == 1) t.id = d.str(); else if (d.field == 3) t.date = d.str(); else if (d.field == 4) t.rel = (int) d.num(); else d.skip(); }
            else if (i.field == 2 && i.wire == 2) t.stops.add(stop(i.in())); else if (i.field == 5 && i.wire == 0) { t.delay = (int) i.num(); t.hasDelay = true; } else i.skip();
        }
        return t;
    }
    private static Stop stop(In i) {
        Stop s = new Stop();
        while (i.next()) {
            if (i.field == 1 && i.wire == 0) s.seq = (int) i.num(); else if (i.field == 4 && i.wire == 2) s.id = i.str(); else if (i.field == 5 && i.wire == 0) s.rel = (int) i.num();
            else if ((i.field == 2 || i.field == 3) && i.wire == 2) {
                boolean arr = i.field == 2; In e = i.in(); int delay = 0; long time = 0; boolean any = false;
                while (e.next()) if (e.field == 1 && e.wire == 0) { delay = (int) e.num(); any = true; } else if (e.field == 2 && e.wire == 0) { time = e.num(); any = true; } else e.skip();
                if (arr) { s.arr = any; s.arrDelay = delay; s.arrTime = time; } else { s.dep = any; s.depDelay = delay; s.depTime = time; }
            } else i.skip();
        }
        return s;
    }
    static List<Notice> notices(byte[] b) {
        List<Notice> l = new ArrayList<>(); In i = new In(b, 0, b.length);
        while (i.next()) if (i.field == 2 && i.wire == 2) { In e = i.in(); while (e.next()) if (e.field == 5 && e.wire == 2) l.add(notice(e.in())); else e.skip(); } else i.skip();
        return l;
    }
    private static Notice notice(In i) {
        Notice n = new Notice();
        while (i.next()) {
            if (i.wire != 2) { i.skip(); continue; }
            if (i.field == 1) { In p = i.in(); long[] w = new long[2]; while (p.next()) if (p.field == 1 && p.wire == 0) w[0] = p.num(); else if (p.field == 2 && p.wire == 0) w[1] = p.num(); else p.skip(); n.when.add(w); }
            else if (i.field == 5) {
                In s = i.in(); String route = "", stop = ""; while (s.next()) if (s.field == 2 && s.wire == 2) route = s.str(); else if (s.field == 5 && s.wire == 2) stop = s.str(); else if (s.field == 4 && s.wire == 2) { In t = s.in(); while (t.next()) if (t.field == 5 && t.wire == 2) route = t.str(); else t.skip(); } else s.skip();
                if (!stop.isEmpty()) n.stops.add(stop); else if (!route.isEmpty()) n.routes.add(route); else n.all = true;
            }
            else if (i.field == 10) n.title = words(i.in()); else if (i.field == 11) n.text = words(i.in()); else i.skip();
        }
        return n;
    }
    /** English if it's there, otherwise the first one. */
    private static String words(In i) {
        String first = null; while (i.next()) if (i.field == 1 && i.wire == 2) { In t = i.in(); String s = "", lang = ""; while (t.next()) if (t.field == 1 && t.wire == 2) s = t.str(); else if (t.field == 2 && t.wire == 2) lang = t.str(); else t.skip(); if (first == null || lang.startsWith("en")) first = s; } else i.skip();
        return first == null ? "" : first.replaceAll("<[^>]*>", " ").replace("&nbsp;", " ").replace("&amp;", "&").replaceAll("[ \\t]+", " ").trim();
    }

    // ---------------------------------------------------------------- one bus at one stop
    private static String date(int day) { java.time.LocalDate d = java.time.LocalDate.ofEpochDay(day); return String.format(Locale.US, "%04d%02d%02d", d.getYear(), d.getMonthValue(), d.getDayOfMonth()); }
    @Override public void fix(BusData d, BusData.Bus b) {
        String id = d.tripId[b.trip]; Trip t = trips.get(id + "/" + date(b.day));
        if (t == null) { t = trips.get(id + "/"); if (t == null || Math.abs(b.plan - made) > 12 * 3600) return; } // without a date it can only be about now
        if (t.rel == CANCELED || t.rel == DELETED) { b.state = BusData.Bus.CANCELLED; return; }
        int seq = d.rowSeq[b.row]; Stop best = null; int at = -1, from = d.tripStart[b.trip];
        for (Stop s : t.stops) { // the last word at or before this stop also counts for the stops after it
            int q = s.seq; if (q < 0) { for (int r = from; r < d.tripStart[b.trip + 1]; r++) if (d.stopId[d.rowStop[r]].equals(s.id) && d.rowSeq[r] <= seq) q = d.rowSeq[r]; } if (q < 0 || q > seq || q < at) continue;
            if (s.rel == SKIPPED && q != seq) continue; best = s; at = q;
        }
        // BC Transit leaves out the stops a bus has passed, so news that starts after this stop means it left, maybe ahead of schedule
        if (best == null && !t.stops.isEmpty() && t.stops.get(0).seq > seq) { b.state = BusData.Bus.GONE; return; }
        if (best == null) { if (t.stops.isEmpty() && t.hasDelay) set(b, b.plan + t.delay); return; }
        if (best.rel == SKIPPED) { b.state = BusData.Bus.SKIPS; return; } if (best.rel == NO_DATA || !best.arr && !best.dep) return;
        long time = best.dep ? best.depTime : best.arrTime; int delay = best.dep ? best.depDelay : best.arrDelay;
        if (at == seq) { set(b, time > 0 ? time : b.plan + delay); return; }
        if (time > 0) for (int r = from; r < d.tripStart[b.trip + 1]; r++) if (d.rowSeq[r] == at) { delay = (int) (time - d.base(b.day) - d.rowMin[r] * 60L); break; }
        set(b, b.plan + delay);
    }
    private static void set(BusData.Bus b, long when) { if (Math.abs(when - b.plan) > 4 * 3600) return; b.when = when; b.state = BusData.Bus.LIVE; }
}
