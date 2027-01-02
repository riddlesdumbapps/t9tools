package com.t9tools.atlas;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * One bus system's schedule. read() turns BC Transit's GTFS zip into one small file, and open() loads that file.
 * Plain Java without Android, so it's tested on a computer with the real schedules.
 */
final class BusData {
    private static final int MAGIC = 0x41425331; // "ABS1"
    int zone;                       // seconds from UTC, see zone()
    int firstDay, lastDay;          // the days the schedule covers, counted from 1970
    String[] stopId, stopName; int[] lat, lon;                          // degrees * 1e6
    String[] routeId, routeShort, routeLong; int[] routeColor, routeInk;
    byte[][] runs;                  // per service: one bit per day from firstDay
    String[] tripId; char[] tripRoute, tripService, tripHead; int[] tripStart; // tripStart has one more, the end of the last
    String[] heads;
    char[] rowStop, rowMin, rowSeq, rowHead; byte[] rowFlag;            // one row per trip per stop, in travel order
    private int[] at, order; private Map<String, Integer> stops, trips, routes;
    static final int NO_PICKUP = 1;

    // ---------------------------------------------------------------- times
    /**
     * B.C. stopped changing its clocks in 2026: Pacific time is UTC-7 and the Cranbrook area UTC-6 all year. A phone with older
     * time zone rules would be an hour off in winter, so the offsets are fixed here instead of asking the phone.
     */
    static int zone(String tz) { return 3600 * ("America/Edmonton".equals(tz) ? -6 : -7); }
    int today(long now) { return (int) Math.floorDiv(now + zone, 86400L); }
    /** When minute 0 of that day's schedule is. Trips after midnight have minutes past 1440. */
    long base(int day) { return day * 86400L - zone; }
    boolean runs(int service, int day) { int d = day - firstDay; byte[] b = runs[service]; return d >= 0 && d >> 3 < b.length && (b[d >> 3] >> (d & 7) & 1) != 0; }

    // ---------------------------------------------------------------- finding things
    Integer stop(String id) { return stops.get(id); }
    Integer trip(String id) { return trips.get(id); }
    Integer route(String id) { return routes.get(id); }
    /** The trip this row belongs to. */
    int tripOf(int row) { int lo = 0, hi = tripId.length - 1; while (lo < hi) { int m = (lo + hi + 1) >>> 1; if (tripStart[m] <= row) lo = m; else hi = m - 1; } return lo; }
    String head(int row, int trip) { String h = heads[rowHead[row]]; return h.isEmpty() ? heads[tripHead[trip]] : h; }
    static double far(double la, double lo, int a, int o) {
        double y = (a / 1e6 - la) * 111195, x = (o / 1e6 - lo) * 111195 * Math.cos(Math.toRadians(la)); return Math.hypot(x, y);
    }
    /** The closest stops where a bus can be boarded, closest first. */
    int[] near(double la, double lo, double within, int most) {
        List<Integer> l = new ArrayList<>(); double[] d = new double[stopId.length];
        for (int i = 0; i < d.length; i++) { d[i] = far(la, lo, lat[i], lon[i]); if (d[i] <= within && boards(i)) l.add(i); }
        l.sort((a, b) -> Double.compare(d[a], d[b])); int[] r = new int[Math.min(most, l.size())]; for (int i = 0; i < r.length; i++) r[i] = l.get(i); return r;
    }
    private boolean last(int row, int trip) { return row == tripStart[trip + 1] - 1; }
    boolean boards(int stop) { for (int i = at[stop]; i < at[stop + 1]; i++) { int r = order[i]; if ((rowFlag[r] & NO_PICKUP) == 0 && !last(r, tripOf(r))) return true; } return false; }

    static final class Bus {
        static final int PLAN = 0, LIVE = 1, CANCELLED = 2, SKIPS = 3, GONE = 4;
        int day, row, trip, state; long plan, when;
        /** Minutes behind the schedule, below zero when early. */
        int late() { return Math.round((when - plan) / 60f); }
    }
    /** What the live feed says about one stop of one trip. Fills in when and state. */
    interface Live { void fix(BusData d, Bus b); }

    /** The next buses at a stop, soonest first, looking up to a week ahead. */
    List<Bus> next(int stop, long now, int most, Live live) {
        List<Bus> l = new ArrayList<>(); int t = today(now);
        for (int day = t - 1; day <= Math.min(lastDay, t + 7); day++) {
            if (day > t && l.size() >= most) break;
            for (int i = at[stop]; i < at[stop + 1]; i++) {
                int r = order[i], trip = tripOf(r); if ((rowFlag[r] & NO_PICKUP) != 0 || last(r, trip) || !runs(tripService[trip], day)) continue;
                Bus b = new Bus(); b.day = day; b.row = r; b.trip = trip; b.plan = b.when = base(day) + rowMin[r] * 60L;
                if (b.plan < now - 3 * 3600) continue; if (live != null && b.plan < now + 6 * 3600) live.fix(this, b); if (b.when >= now - 30 && b.state != Bus.GONE) l.add(b);
            }
        }
        l.sort((a, b) -> a.when != b.when ? Long.compare(a.when, b.when) : a.row - b.row);
        return l.size() > most ? new ArrayList<>(l.subList(0, most)) : l;
    }

    // ---------------------------------------------------------------- the small file
    void write(OutputStream to) throws IOException {
        DataOutputStream o = new DataOutputStream(new BufferedOutputStream(to, 1 << 16));
        o.writeInt(MAGIC); o.writeInt(zone); o.writeInt(firstDay); o.writeInt(lastDay);
        put(o, stopId); put(o, stopName); put(o, lat); put(o, lon); put(o, routeId); put(o, routeShort); put(o, routeLong); put(o, routeColor); put(o, routeInk);
        o.writeInt(runs.length); for (byte[] b : runs) { o.writeInt(b.length); o.write(b); }
        put(o, tripId); put(o, tripRoute); put(o, tripService); put(o, tripHead); put(o, tripStart); put(o, heads);
        put(o, rowStop); put(o, rowMin); put(o, rowSeq); put(o, rowHead); o.writeInt(rowFlag.length); o.write(rowFlag); o.writeInt(MAGIC); o.flush();
    }
    static BusData open(File f) throws IOException {
        byte[] all = new byte[(int) f.length()]; try (DataInputStream i = new DataInputStream(new FileInputStream(f))) { i.readFully(all); }
        ByteBuffer b = ByteBuffer.wrap(all); BusData d = new BusData();
        try {
            if (b.getInt() != MAGIC) throw new IOException("not a schedule"); d.zone = b.getInt(); d.firstDay = b.getInt(); d.lastDay = b.getInt();
            d.stopId = strings(b); d.stopName = strings(b); d.lat = ints(b); d.lon = ints(b); d.routeId = strings(b); d.routeShort = strings(b); d.routeLong = strings(b); d.routeColor = ints(b); d.routeInk = ints(b);
            d.runs = new byte[b.getInt()][]; for (int i = 0; i < d.runs.length; i++) d.runs[i] = bytes(b);
            d.tripId = strings(b); d.tripRoute = chars(b); d.tripService = chars(b); d.tripHead = chars(b); d.tripStart = ints(b); d.heads = strings(b);
            d.rowStop = chars(b); d.rowMin = chars(b); d.rowSeq = chars(b); d.rowHead = chars(b); d.rowFlag = bytes(b); if (b.getInt() != MAGIC) throw new IOException("cut off");
        } catch (RuntimeException e) { throw new IOException("damaged schedule", e); }
        d.index(); return d;
    }
    private void index() {
        at = new int[stopId.length + 1]; for (char s : rowStop) at[s + 1]++; for (int i = 0; i < stopId.length; i++) at[i + 1] += at[i];
        int[] p = at.clone(); order = new int[rowStop.length]; for (int i = 0; i < order.length; i++) order[p[rowStop[i]]++] = i;
        stops = map(stopId); trips = map(tripId); routes = map(routeId);
    }
    private static Map<String, Integer> map(String[] s) { Map<String, Integer> m = new HashMap<>(s.length * 2); for (int i = 0; i < s.length; i++) m.put(s[i], i); return m; }
    private static void put(DataOutputStream o, String[] s) throws IOException { o.writeInt(s.length); for (String x : s) { byte[] b = x.getBytes(StandardCharsets.UTF_8); o.writeShort(b.length); o.write(b); } }
    private static void put(DataOutputStream o, int[] v) throws IOException { ByteBuffer b = ByteBuffer.allocate(v.length * 4); b.asIntBuffer().put(v); o.writeInt(v.length); o.write(b.array()); }
    private static void put(DataOutputStream o, char[] v) throws IOException { ByteBuffer b = ByteBuffer.allocate(v.length * 2); b.asCharBuffer().put(v); o.writeInt(v.length); o.write(b.array()); }
    private static String[] strings(ByteBuffer b) { String[] s = new String[b.getInt()]; for (int i = 0; i < s.length; i++) { int n = b.getShort() & 0xFFFF; s[i] = new String(b.array(), b.position(), n, StandardCharsets.UTF_8); b.position(b.position() + n); } return s; }
    private static int[] ints(ByteBuffer b) { int[] v = new int[b.getInt()]; b.asIntBuffer().get(v); b.position(b.position() + v.length * 4); return v; }
    private static char[] chars(ByteBuffer b) { char[] v = new char[b.getInt()]; b.asCharBuffer().get(v); b.position(b.position() + v.length * 2); return v; }
    private static byte[] bytes(ByteBuffer b) { byte[] v = new byte[b.getInt()]; b.get(v); return v; }

    // ---------------------------------------------------------------- reading GTFS
    private interface Line { void got(String[] v); }
    /** Reads the named columns of one file, in the order asked. A column that isn't there gives "". Returns false without the file. */
    private static boolean table(ZipFile z, String name, Line to, String... cols) throws IOException {
        ZipEntry e = z.getEntry(name); if (e == null) return false;
        try (BufferedReader r = new BufferedReader(new InputStreamReader(z.getInputStream(e), StandardCharsets.UTF_8), 1 << 16)) {
            String l = r.readLine(); if (l == null) return true; if (l.startsWith("\uFEFF")) l = l.substring(1);
            List<String> head = new ArrayList<>(); split(l, head); int[] want = new int[cols.length]; for (int i = 0; i < want.length; i++) { want[i] = -1; for (int j = 0; j < head.size(); j++) if (head.get(j).trim().equals(cols[i])) want[i] = j; }
            List<String> v = new ArrayList<>(); String[] out = new String[cols.length];
            while ((l = r.readLine()) != null) {
                if (l.isEmpty()) continue; while (odd(l)) { String m = r.readLine(); if (m == null) break; l += " " + m; } // a line break inside quotes
                split(l, v); for (int i = 0; i < want.length; i++) out[i] = want[i] < 0 || want[i] >= v.size() ? "" : v.get(want[i]).trim(); to.got(out);
            }
        }
        return true;
    }
    private static boolean odd(String l) { boolean q = false; for (int i = l.indexOf('"'); i >= 0; i = l.indexOf('"', i + 1)) q = !q; return q; }
    private static void split(String l, List<String> v) {
        v.clear(); int i = 0, n = l.length();
        while (true) {
            if (i < n && l.charAt(i) == '"') {
                StringBuilder b = new StringBuilder(); i++;
                while (i < n) { char c = l.charAt(i++); if (c != '"') b.append(c); else if (i < n && l.charAt(i) == '"') { b.append('"'); i++; } else break; }
                v.add(b.toString()); i = l.indexOf(',', i);
            } else { int e = l.indexOf(',', i); v.add(l.substring(i, e < 0 ? n : e)); i = e; }
            if (i < 0) return; i++;
        }
    }
    /** "25:07:00" is 1507: the service day goes on after midnight. Seconds are dropped, so nobody is told a later time than the real one. */
    private static int minutes(String t) { int a = t.indexOf(':'), b = t.indexOf(':', a + 1); return a < 1 ? -1 : Integer.parseInt(t.substring(0, a)) * 60 + Integer.parseInt(t.substring(a + 1, b < 0 ? t.length() : b)); }
    private static int day(String d) { return (int) LocalDate.of(Integer.parseInt(d.substring(0, 4)), Integer.parseInt(d.substring(4, 6)), Integer.parseInt(d.substring(6, 8))).toEpochDay(); }
    private static int color(String s, int or) { try { return s.length() == 6 ? 0xFF000000 | Integer.parseInt(s, 16) : or; } catch (NumberFormatException e) { return or; } }
    private static int index(Map<String, Integer> m, List<String> l, String s) { Integer i = m.get(s); if (i == null) { m.put(s, i = l.size()); l.add(s); } return i; }

    static BusData read(File zip) throws IOException {
        try (ZipFile z = new ZipFile(zip)) { return new BusData().read(z); } catch (RuntimeException e) { throw new IOException("unreadable schedule", e); }
    }
    private BusData read(ZipFile z) throws IOException {
        zone = zone(""); table(z, "agency.txt", v -> zone = zone(v[0]), "agency_timezone");
        // days
        Map<String, Integer> sv = new HashMap<>(); List<String> sl = new ArrayList<>(); List<TreeSet<Integer>> on = new ArrayList<>();
        table(z, "calendar.txt", v -> { int s = index(sv, sl, v[0]); while (on.size() <= s) on.add(new TreeSet<>()); int a = day(v[8]), b = Math.min(day(v[9]), a + 800); for (int d = a; d <= b; d++) if (v[1 + Math.floorMod(d + 3, 7)].equals("1")) on.get(s).add(d); }, "service_id", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "start_date", "end_date");
        table(z, "calendar_dates.txt", v -> { int s = index(sv, sl, v[0]); while (on.size() <= s) on.add(new TreeSet<>()); if (v[2].equals("2")) on.get(s).remove(day(v[1])); else on.get(s).add(day(v[1])); }, "service_id", "date", "exception_type");
        firstDay = Integer.MAX_VALUE; lastDay = 0; for (TreeSet<Integer> t : on) if (!t.isEmpty()) { firstDay = Math.min(firstDay, t.first()); lastDay = Math.max(lastDay, t.last()); } if (lastDay == 0) throw new IOException("no days in the schedule");
        int[] end = {0}; table(z, "feed_info.txt", v -> { if (v[0].length() == 8) end[0] = day(v[0]); }, "feed_end_date"); if (end[0] >= firstDay) lastDay = Math.min(lastDay, end[0]);
        // stops and routes
        List<String> a = new ArrayList<>(), b = new ArrayList<>(); List<int[]> c = new ArrayList<>(); Map<String, Integer> stops = new HashMap<>();
        table(z, "stops.txt", v -> { if (v[2].isEmpty() || v[3].isEmpty() || !v[4].isEmpty() && !v[4].equals("0")) return; stops.put(v[0], a.size()); a.add(v[0]); b.add(v[1]); c.add(new int[]{(int) Math.round(Double.parseDouble(v[2]) * 1e6), (int) Math.round(Double.parseDouble(v[3]) * 1e6)}); }, "stop_id", "stop_name", "stop_lat", "stop_lon", "location_type");
        stopId = a.toArray(new String[0]); stopName = b.toArray(new String[0]); lat = new int[c.size()]; lon = new int[c.size()]; for (int i = 0; i < lat.length; i++) { lat[i] = c.get(i)[0]; lon[i] = c.get(i)[1]; }
        List<String> ri = new ArrayList<>(), rs = new ArrayList<>(), rl = new ArrayList<>(); List<int[]> rc = new ArrayList<>(); Map<String, Integer> routes = new HashMap<>();
        table(z, "routes.txt", v -> { routes.put(v[0], ri.size()); ri.add(v[0]); rs.add(v[1]); rl.add(v[2]); rc.add(new int[]{color(v[3], 0xFF000000), color(v[4], 0xFFFFFFFF)}); }, "route_id", "route_short_name", "route_long_name", "route_color", "route_text_color");
        routeId = ri.toArray(new String[0]); routeShort = rs.toArray(new String[0]); routeLong = rl.toArray(new String[0]); routeColor = new int[rc.size()]; routeInk = new int[rc.size()]; for (int i = 0; i < routeInk.length; i++) { routeColor[i] = rc.get(i)[0]; routeInk[i] = rc.get(i)[1]; }
        // trips
        Map<String, Integer> hm = new HashMap<>(), trips = new HashMap<>(); List<String> hl = new ArrayList<>(), ti = new ArrayList<>(); List<char[]> tv = new ArrayList<>(); index(hm, hl, "");
        table(z, "trips.txt", v -> { Integer r = routes.get(v[1]), s = sv.get(v[2]); if (r == null || s == null) return; trips.put(v[0], ti.size()); ti.add(v[0]); tv.add(new char[]{(char) (int) r, (char) (int) s, (char) index(hm, hl, v[3])}); }, "trip_id", "route_id", "service_id", "trip_headsign");
        // every stop of every trip, put in travel order
        class Rows { long[] key = new long[1 << 16]; long[] val = new long[1 << 16]; int n; } Rows q = new Rows();
        table(z, "stop_times.txt", v -> {
            Integer t = trips.get(v[0]), s = stops.get(v[3]); int m = minutes(v[2].isEmpty() ? v[1] : v[2]); if (t == null || s == null || m < 0) return; // a stop without a time of its own isn't shown
            if (q.n == q.key.length) { q.key = Arrays.copyOf(q.key, q.n * 2); q.val = Arrays.copyOf(q.val, q.n * 2); }
            q.key[q.n] = (long) t << 44 | (long) (Integer.parseInt(v[4]) & 0xFFFF) << 28 | q.n; q.val[q.n++] = (long) s << 48 | (long) m << 32 | (long) index(hm, hl, v[5]) << 16 | (v[6].equals("1") ? NO_PICKUP : 0);
        }, "trip_id", "arrival_time", "departure_time", "stop_id", "stop_sequence", "stop_headsign", "pickup_type");
        if (q.n >= 1 << 28 || hl.size() > 0xFFFF || stopId.length > 0xFFFF) throw new IOException("schedule too large"); Arrays.sort(q.key, 0, q.n);
        rowStop = new char[q.n]; rowMin = new char[q.n]; rowSeq = new char[q.n]; rowHead = new char[q.n]; rowFlag = new byte[q.n]; tripStart = new int[ti.size() + 1]; int was = 0;
        for (int i = 0; i < q.n; i++) {
            long k = q.key[i], w = q.val[(int) (k & 0xFFFFFFF)]; int t = (int) (k >>> 44); while (was < t) tripStart[++was] = i;
            rowSeq[i] = (char) (k >>> 28); rowStop[i] = (char) (w >>> 48); rowMin[i] = (char) (w >>> 32); rowHead[i] = (char) (w >>> 16); rowFlag[i] = (byte) w;
        }
        while (was < ti.size()) tripStart[++was] = q.n;
        tripId = ti.toArray(new String[0]); heads = hl.toArray(new String[0]); tripRoute = new char[tv.size()]; tripService = new char[tv.size()]; tripHead = new char[tv.size()]; for (int i = 0; i < tripRoute.length; i++) { char[] t = tv.get(i); tripRoute[i] = t[0]; tripService[i] = t[1]; tripHead[i] = t[2]; }
        runs = new byte[sl.size()][]; for (int i = 0; i < runs.length; i++) { runs[i] = new byte[(lastDay - firstDay >> 3) + 1]; if (i < on.size()) for (int d : on.get(i)) if (d <= lastDay) runs[i][d - firstDay >> 3] |= 1 << (d - firstDay & 7); }
        index(); return this;
    }
}
