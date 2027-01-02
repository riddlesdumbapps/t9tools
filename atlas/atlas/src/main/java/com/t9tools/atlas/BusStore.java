package com.t9tools.atlas;

import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import app.organicmaps.sdk.Framework;
import app.organicmaps.sdk.util.ConnectionState;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** BC Transit's schedules on the phone, and its live times while a bus page is open. Nothing about the user is sent, only which system. */
final class BusStore {
    private BusStore() { }
    /** Tests can put another address in the preference BusSite, such as a copy on this computer. Nothing in the app sets it. */
    private static final String SITE = "https://bct.tmix.se/";

    /** One download. Some cover several towns. The box is where its stops are, la and lo the middle of most of them; kb is about how big the download is. */
    static final class Area {
        final int id, kb; final String name, towns; final double s, n, w, e, la, lo;
        volatile boolean busy; volatile int got; volatile String trouble = ""; volatile BusData data; boolean tried; // tried: reading the file, once
        BusLive live; List<BusLive.Notice> notices = new ArrayList<>(); long liveAt, noticesAt, askedAt; boolean asking; private boolean refreshed;
        Area(int id, String name, String towns, int kb, double s, double n, double w, double e, double la, double lo) { this.id = id; this.name = name; this.towns = towns; this.kb = kb; this.s = s; this.n = n; this.w = w; this.e = e; this.la = la; this.lo = lo; }
        File file() { return new File(dir(), id + ".bus"); }
        boolean here() { return file().exists(); }
        /** How far outside the box a spot is, in metres. 0 inside. */
        double away(double la, double lo) { return BusData.far(la, lo, (int) (Math.max(s, Math.min(n, la)) * 1e6), (int) (Math.max(w, Math.min(e, lo)) * 1e6)); }
        int left() { return data == null ? 999 : data.lastDay - data.today(now()); }
        /** The live times, if they're fresh enough to believe. */
        BusLive fresh() { return live != null && now() - liveAt < 150 && Math.abs(now() - live.made) < 300 ? live : null; }
    }
    static final List<Area> ALL = new ArrayList<>();
    private static void area(int id, String n, String t, int kb, double s, double no, double w, double e, double la, double lo) { ALL.add(new Area(id, n, t, kb, s, no, w, e, la, lo)); }
    static {
        area(10, "Cowichan Valley", "Duncan, Lake Cowichan, Ladysmith", 267, 48.416, 48.998, -124.219, -123.364, 48.783, -123.691);
        area(11, "Port Alberni", "", 86, 49.218, 49.277, -124.850, -124.783, 49.250, -124.802);
        area(12, "Campbell River", "", 136, 49.870, 50.064, -125.286, -125.129, 50.000, -125.241);
        area(13, "Fraser Valley", "Abbotsford, Mission, Chilliwack, Agassiz, Hope", 1755, 49.004, 49.383, -122.895, -121.420, 49.067, -122.273);
        area(14, "Vernon & Shuswap", "Vernon, Salmon Arm", 291, 49.940, 50.932, -119.488, -118.963, 50.270, -119.271);
        area(15, "South Okanagan", "Penticton, Osoyoos, Princeton", 392, 49.020, 49.887, -120.510, -119.448, 49.486, -119.585);
        area(16, "Creston Valley", "", 11, 49.088, 49.182, -116.554, -116.466, 49.100, -116.513);
        area(17, "Mount Waddington", "Port Hardy, Port McNeill", 24, 50.571, 50.731, -127.587, -127.011, 50.688, -127.414);
        area(18, "Sunshine Coast", "Gibsons, Sechelt", 197, 49.392, 49.514, -123.912, -123.475, 49.430, -123.650);
        area(20, "West Kootenay", "Nelson, Castlegar, Trail", 488, 49.071, 50.297, -118.140, -116.898, 49.402, -117.567);
        area(21, "East Kootenay", "Cranbrook, Kimberley, Elk Valley, Columbia Valley", 143, 49.490, 50.698, -116.135, -114.871, 49.516, -115.761);
        area(22, "Prince George", "Prince George, Bulkley-Nechako", 845, 53.817, 54.785, -127.167, -122.738, 53.916, -122.787);
        area(23, "Prince Rupert", "Prince Rupert, Port Edward", 126, 54.218, 54.331, -130.353, -130.267, 54.312, -130.314);
        area(26, "Terrace & Kitimat", "Terrace, Kitimat, Hazeltons", 367, 53.966, 55.352, -128.710, -127.167, 54.510, -128.611);
        area(27, "Dawson Creek", "", 19, 55.739, 55.776, -120.257, -120.210, 55.758, -120.235);
        area(28, "Fort St. John", "", 71, 56.232, 56.267, -120.874, -120.803, 56.245, -120.842);
        area(29, "Powell River", "", 125, 49.654, 49.981, -124.761, -124.178, 49.847, -124.521);
        area(31, "Smithers", "", 14, 54.682, 55.019, -127.333, -127.047, 54.773, -127.148);
        area(32, "Quesnel", "", 81, 52.939, 53.106, -123.584, -121.515, 52.978, -122.476);
        area(33, "Williams Lake", "", 21, 52.108, 52.168, -122.167, -121.992, 52.130, -122.142);
        area(34, "100 Mile House", "", 14, 51.631, 51.743, -121.379, -121.290, 51.643, -121.296);
        area(35, "Clearwater", "", 28, 50.655, 51.679, -120.372, -119.728, 51.641, -120.040);
        area(36, "Revelstoke", "", 42, 50.955, 51.021, -118.231, -118.161, 50.994, -118.198);
        area(37, "Merritt", "", 25, 50.102, 50.177, -120.883, -120.749, 50.114, -120.790);
        area(38, "Ashcroft", "Ashcroft, Cache Creek, Clinton", 6, 50.714, 51.093, -121.584, -121.279, 50.802, -121.323);
        area(39, "Salt Spring Island", "", 29, 48.769, 48.915, -123.572, -123.446, 48.860, -123.506);
        area(41, "Nanaimo", "Nanaimo, Parksville, Qualicum Beach", 1796, 48.775, 49.464, -124.726, -123.702, 49.208, -124.001);
        area(43, "Squamish", "", 232, 49.696, 49.774, -123.158, -123.099, 49.736, -123.141);
        area(44, "Whistler", "", 166, 50.077, 50.159, -123.044, -122.927, 50.116, -122.961);
        area(45, "Comox Valley", "Courtenay, Comox, Cumberland", 170, 49.464, 49.873, -125.148, -124.726, 49.684, -124.983);
        area(46, "Kamloops", "", 1327, 50.634, 50.860, -120.423, -120.079, 50.674, -120.353);
        area(47, "Kelowna", "Kelowna, West Kelowna, Lake Country", 1577, 49.752, 50.074, -119.790, -119.347, 49.879, -119.476);
        area(48, "Victoria", "", 12800, 48.337, 48.698, -123.795, -123.286, 48.450, -123.404);
        area(50, "Pemberton Valley", "", 19, 50.114, 50.333, -122.961, -122.656, 50.315, -122.803);
        area(51, "West Coast", "Tofino, Ucluelet", 49, 48.938, 49.154, -125.909, -125.525, 49.073, -125.783);
        ALL.sort((a, b) -> a.name.compareTo(b.name));
    }
    static Area area(int id) { for (Area a : ALL) if (a.id == id) return a; return null; }
    static long now() { return System.currentTimeMillis() / 1000; }
    private static File dir() { File d = new File(App.me.getFilesDir(), "buses"); d.mkdirs(); return d; }
    private static final ExecutorService work = Executors.newSingleThreadExecutor(), net = Executors.newSingleThreadExecutor(); private static final Handler ui = new Handler(Looper.getMainLooper());
    /** Told on the main thread whenever something here changed. */
    static Runnable changed = () -> { };
    private static void tell() { ui.post(() -> changed.run()); }

    /** Where to look for stops: the middle of the map if it was moved, otherwise where the phone is. */
    static double[] where(MainActivity a) { Location l = App.me.gps().getSavedLocation(); return l != null && !a.moved ? new double[]{l.getLatitude(), l.getLongitude()} : a.drawn ? Framework.nativeGetScreenRectCenter() : null; }

    static boolean any() { for (Area a : ALL) if (a.here()) return true; return false; }
    /** Reads the downloaded schedules that aren't open yet. */
    static void open() {
        for (Area a : ALL) if (a.data == null && !a.tried && a.here()) { a.tried = true; work.execute(() -> { try { a.data = BusData.open(a.file()); } catch (IOException | OutOfMemoryError e) { a.trouble = "Download it again"; } tell(); }); }
    }
    static boolean opening() { for (Area a : ALL) if (a.data == null && a.here() && a.trouble.isEmpty()) return true; return false; }
    static void remove(Area a) { a.file().delete(); a.data = null; a.tried = false; a.trouble = ""; a.live = null; a.notices = new ArrayList<>(); }

    static void get(Area a) {
        if (a.busy) return; a.busy = true; a.got = 0; a.trouble = ""; tell();
        work.execute(() -> {
            File zip = new File(App.me.getCacheDir(), "bus" + a.id + ".zip"), part = new File(dir(), a.id + ".part");
            try {
                HttpURLConnection c = ask("Tmix.Cap.TdExport.WebApi/gtfs/?operatorIds=" + a.id);
                try (InputStream i = c.getInputStream(); OutputStream o = new FileOutputStream(zip)) { byte[] b = new byte[1 << 16]; int n, all = 0; long told = 0; while ((n = i.read(b)) > 0) { o.write(b, 0, n); all += n; a.got = all; if (all > 80 << 20) throw new IOException("too large"); long t = System.currentTimeMillis(); if (t - told > 250) { told = t; tell(); } } } finally { c.disconnect(); }
                BusData d = BusData.read(zip); try (FileOutputStream o = new FileOutputStream(part)) { d.write(o); o.getFD().sync(); }
                if (!part.renameTo(a.file())) throw new IOException("couldn't save"); a.data = d; a.live = null; a.tried = true;
            } catch (IOException | RuntimeException | OutOfMemoryError e) { android.util.Log.w("Atlas", "bus schedule " + a.id, e); a.trouble = a.here() ? "Update didn't finish" : "Didn't finish, try again"; }
            finally { zip.delete(); part.delete(); a.busy = false; tell(); }
        });
    }
    /** On Wi-Fi, a schedule over a week old or about to run out is replaced by itself, once each time Atlas runs. */
    static void keepFresh() {
        if (!ConnectionState.INSTANCE.isWifiConnected()) return;
        for (Area a : ALL) if (!a.busy && !a.refreshed && a.data != null && (a.left() < 4 || System.currentTimeMillis() - a.file().lastModified() > 7 * 86400000L)) { a.refreshed = true; get(a); }
    }
    private static HttpURLConnection ask(String path) throws IOException { return ask(path, false); }
    private static HttpURLConnection ask(String path, boolean again) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(App.me.prefs.getString("BusSite", SITE) + path).openConnection(); c.setConnectTimeout(15000); c.setReadTimeout(30000); c.setRequestProperty("User-Agent", "Atlas/" + BuildConfig.VERSION_NAME);
        int r = c.getResponseCode(); if (r != 200) { c.disconnect(); if (r < 500 || again) throw new IOException("answer " + r); try { Thread.sleep(4000); } catch (InterruptedException e) { throw new IOException(e); } return ask(path, true); } return c; // the first try for a big schedule can get a 500
    }
    private static byte[] all(String path) throws IOException {
        HttpURLConnection c = ask(path); try (InputStream i = c.getInputStream()) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[1 << 14]; int n; while ((n = i.read(b)) > 0) { o.write(b, 0, n); if (o.size() > 20 << 20) throw new IOException("too large"); } return o.toByteArray(); } finally { c.disconnect(); }
    }

    // ---------------------------------------------------------------- live times
    static final int ALWAYS = 0, WIFI = 1, NEVER = 2;
    static int liveMode() { return App.me.prefs.getInt("buslive", ALWAYS); }
    static boolean mayLive() { int m = liveMode(); return m == ALWAYS && ConnectionState.INSTANCE.isConnected() || m == WIFI && ConnectionState.INSTANCE.isWifiConnected(); }
    /** Gets the live times every half minute on Wi-Fi and every minute without, as a busy system sends 250 KB or more each time. Notices every 5 minutes. */
    static void live(Area a) {
        if (a == null || a.data == null || a.asking || !mayLive() || now() - a.askedAt < (ConnectionState.INSTANCE.isWifiConnected() ? 30 : 60)) return; a.asking = true; a.askedAt = now();
        net.execute(() -> {
            BusLive l = null; List<BusLive.Notice> n = null;
            try { l = BusLive.read(all("gtfs-realtime/tripupdates.pb?operatorIds=" + a.id)); } catch (IOException | RuntimeException e) { android.util.Log.w("Atlas", "live times " + a.id, e); }
            if (now() - a.noticesAt > 300) try { n = BusLive.notices(all("gtfs-realtime/alerts.pb?operatorIds=" + a.id)); } catch (IOException | RuntimeException e) { android.util.Log.w("Atlas", "notices " + a.id, e); }
            BusLive gotL = l; List<BusLive.Notice> gotN = n;
            ui.post(() -> { a.asking = false; if (gotL != null) { a.live = gotL; a.liveAt = now(); } if (gotN != null) { a.notices = gotN; a.noticesAt = now(); } changed.run(); });
        });
    }
    /** Notices that are about this stop, one of its routes, or the whole system. */
    static List<BusLive.Notice> notices(Area a, int stop, Collection<String> routes) {
        List<BusLive.Notice> l = new ArrayList<>(); long t = now(); for (BusLive.Notice n : a.notices) if (n.now(t) && (n.all || n.stops.contains(a.data.stopId[stop]) || !Collections.disjoint(n.routes, routes))) l.add(n); return l;
    }

    // ---------------------------------------------------------------- stops
    /** A stop. It remembers its own details, since an update can put stops at other places in the file. */
    static final class Spot {
        final Area area; final int stop; final String id, name; final double lat, lon; double far;
        Spot(Area a, int s) { area = a; stop = s; id = a.data.stopId[s]; name = a.data.stopName[s]; lat = a.data.lat[s] / 1e6; lon = a.data.lon[s] / 1e6; }
    }
    static List<Spot> near(double la, double lo, double within, int most) {
        List<Spot> l = new ArrayList<>(); for (Area a : ALL) if (a.data != null && a.away(la, lo) <= within + 20000) for (int s : a.data.near(la, lo, within, most)) { Spot p = new Spot(a, s); p.far = BusData.far(la, lo, a.data.lat[s], a.data.lon[s]); l.add(p); }
        l.sort((a, b) -> Double.compare(a.far, b.far)); return l.size() > most ? new ArrayList<>(l.subList(0, most)) : l;
    }
    /** Stops whose number, the one on the sign, starts with these digits. */
    static List<Spot> numbered(String digits, int most) { List<Spot> l = new ArrayList<>(); for (Area a : ALL) if (a.data != null) for (int i = 0; i < a.data.stopId.length && l.size() < most; i++) if (a.data.stopId[i].startsWith(digits) && a.data.boards(i)) l.add(new Spot(a, i)); return l; }

    private static JSONArray kept() { try { return new JSONArray(App.me.prefs.getString("busstops", "[]")); } catch (JSONException e) { return new JSONArray(); } }
    /** Saved stops. One whose schedule isn't on the phone any more is left out, but not forgotten. */
    static List<Spot> saved() { List<Spot> l = new ArrayList<>(); JSONArray k = kept(); for (int i = 0; i < k.length(); i++) { JSONObject o = k.optJSONObject(i); Area a = o == null ? null : area(o.optInt("a")); if (a == null || a.data == null) continue; Integer s = a.data.stop(o.optString("s")); if (s != null) l.add(new Spot(a, s)); } return l; }
    private static boolean same(JSONObject o, Spot p) { return o != null && o.optInt("a") == p.area.id && o.optString("s").equals(p.id); }
    static boolean isSaved(Spot p) { JSONArray k = kept(); for (int i = 0; i < k.length(); i++) if (same(k.optJSONObject(i), p)) return true; return false; }
    static void save(Spot p, boolean on) {
        JSONArray k = kept(), n = new JSONArray(); for (int i = 0; i < k.length(); i++) if (!same(k.optJSONObject(i), p)) n.put(k.opt(i));
        if (on) try { n.put(new JSONObject().put("a", p.area.id).put("s", p.id)); } catch (JSONException e) { return; } App.me.prefs.edit().putString("busstops", n.toString()).apply();
    }
}
