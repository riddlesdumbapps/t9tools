package com.t9tools.atlas;

import android.location.Location;
import androidx.lifecycle.Lifecycle;
import app.organicmaps.sdk.util.ConnectionState;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Buses: stops near you, the next buses at a stop, and where a bus goes. The schedules are BC Transit's (see BusStore). */
final class BusPages {
    private BusPages() { }
    private static final int SHOWN = 20;

    // ---------------------------------------------------------------- words
    static String clock(BusData d, long t) { Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC")); c.setTimeInMillis((t + d.zone) * 1000); java.text.DateFormat f = android.text.format.DateFormat.getTimeFormat(App.me); f.setTimeZone(TimeZone.getTimeZone("UTC")); return f.format(c.getTime()); }
    /** "4 min" within the hour, "2:15 PM" later today, "Mon 7:05 AM" after that. */
    static String when(BusData d, long t) {
        long now = BusStore.now(), s = t - now; if (s < 60) return "Now"; if (s < 3600) return s / 60 + " min"; int days = d.today(t) - d.today(now); String c = clock(d, t);
        return days == 0 || days == 1 && s < 6 * 3600 ? c : LocalDate.ofEpochDay(d.today(t)).format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())) + " " + c;
    }
    static String date(int day) { return LocalDate.ofEpochDay(day).format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())); }
    /** Without AM or PM, for a bus that leaves within the hour. */
    private static String brief(BusData d, long t) { return clock(d, t).replaceAll("(?i)[\\s\\u00a0\\u202f]*[ap]\\.?m\\.?$", ""); }
    static String how(BusData d, BusData.Bus b) {
        switch (b.state) {
            case BusData.Bus.CANCELLED: return "Cancelled \u00b7 was " + clock(d, b.plan); case BusData.Bus.SKIPS: return "Not stopping \u00b7 was " + clock(d, b.plan);
            case BusData.Bus.LIVE: int l = b.late(); return (l >= 1 ? l + " min late" : l <= -1 ? -l + " min early" : "On time") + (b.when - BusStore.now() < 3600 ? " \u00b7 " + brief(d, b.when) : "");
            default: return "Scheduled" + (b.when - BusStore.now() < 3600 ? " \u00b7 " + brief(d, b.when) : "");
        }
    }
    static boolean off(BusData.Bus b) { return b.state == BusData.Bus.CANCELLED || b.state == BusData.Bus.SKIPS; }

    // ---------------------------------------------------------------- shared by every bus page
    /** A list that keeps its times right while it's on screen, and fetches live times if it wants them. */
    private static abstract class Ticking extends Page.Listing {
        private final Runnable tick = this::tick; private final Runnable news = () -> { if (a.top() == this) refresh(); };
        Ticking(MainActivity a, String t) { super(a, t); }
        /** The system to get live times for, or null. */
        BusStore.Area live() { return null; }
        @Override void shown() { BusStore.changed = news; BusStore.open(); super.shown(); a.later.removeCallbacks(tick); a.later.post(tick); }
        @Override void gone() { a.later.removeCallbacks(tick); if (BusStore.changed == news) BusStore.changed = () -> { }; }
        /** What a row is about, so the same one stays selected while the list changes around it. */
        Object about(Page.Row r) { return null; }
        @Override void refresh() {
            Object was = sel > 0 && row() != null && rows.subList(0, sel).stream().anyMatch(x -> x.act != null) ? about(row()) : null; super.refresh(); if (was == null) return; // at the very top it stays at the top
            for (int i = 0; i < rows.size(); i++) if (was.equals(about(rows.get(i)))) { sel = i; a.redraw(); return; }
        }
        private void tick() {
            if (a.top() != this || !a.getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) return; // shown() starts it again when Atlas is back
            BusStore.live(live()); refresh(); a.later.postDelayed(tick, 10000);
        }
    }
    private static final int BADGE = 42;
    /** The route number in the route's own colour, as on the bus. */
    static void badge(G g, BusData d, int route, float x, float y, float w, boolean faded) {
        int c = d.routeColor[route], ink = d.routeInk[route]; if (Math.abs(light(c) - light(ink)) < 100) ink = light(c) > 140 ? 0xFF111111 : 0xFFFFFFFF; // some are the same colour twice
        String s = d.routeShort[route].isEmpty() ? "Bus" : d.routeShort[route]; float z = 15; while (z > 9 && g.measure(s, z, true) > w - 6) z -= .5f;
        g.round(x - 1, y - 1, w + 2, 24, 7, g.look.card); g.round(x, y, w, 22, 6, c); g.text(s, x + w / 2, y + 11 + z * .355f, z, true, ink, G.CENTER); if (faded) g.round(x, y, w, 22, 6, 0x66000000 | g.look.card & 0xFFFFFF);
    }
    private static int light(int c) { return ((c >> 16 & 255) * 299 + (c >> 8 & 255) * 587 + (c & 255) * 114) / 1000; }

    // ---------------------------------------------------------------- the first page: saved stops, then the closest
    static void start(MainActivity a) { BusStore.open(); a.push(new Stops(a)); if (!BusStore.any()) a.push(new Get(a)); }

    static final class Stops extends Ticking {
        private final Map<Page.Row, BusStore.Spot> spots = new IdentityHashMap<>(); private final Map<Page.Row, BusData.Bus> buses = new IdentityHashMap<>();
        Stops(MainActivity a) { super(a, "Buses"); }
        @Override void shown() { super.shown(); BusStore.keepFresh(); }
        @Override BusStore.Area live() { for (Page.Row r : rows) { BusStore.Spot s = spots.get(r); if (s != null) return s.area; } return null; }
        @Override Object about(Page.Row r) { BusStore.Spot s = spots.get(r); return s == null ? null : s.area.id + " " + s.id; }
        @Override String empty() { return BusStore.opening() ? "Opening the schedules\u2026" : !BusStore.any() ? "No schedules on the phone yet.\n\nPress Schedules to download your town's." : "No bus stops within 2 km.\n\nMove the map somewhere else and open Buses again, or press Schedules to add a town."; }
        private void add(List<Page.Row> r, BusStore.Spot s, String far) {
            List<BusData.Bus> n = s.area.data.next(s.stop, BusStore.now(), 4, s.area.fresh()); BusData.Bus b = null; for (BusData.Bus x : n) if (!off(x)) { b = x; break; }
            Page.Row w = new Page.Row(s.name).value(far).sub(b == null ? s.area.left() < 0 ? "Schedule needs an update" : "No buses in the next week" : when(s.area.data, b.when) + " \u00b7 " + s.area.data.head(b.row, b.trip)).does(() -> a.push(new Stop(a, s)));
            spots.put(w, s); if (b != null) buses.put(w, b); r.add(w);
        }
        @Override void fill(List<Page.Row> r) {
            spots.clear(); buses.clear(); if (!BusStore.any()) return; double[] c = BusStore.where(a); boolean here = !a.moved && App.me.gps().getSavedLocation() != null;
            for (BusStore.Area x : BusStore.ALL) if (x.data != null && x.left() < 0) r.add(new Page.Row("Update " + x.name).sub(x.busy ? "Downloading\u2026" : "Its schedule ended " + date(x.data.lastDay)).does(() -> Get.ask(a, x)));
            List<BusStore.Spot> k = BusStore.saved(); if (!k.isEmpty()) { r.add(Page.Row.head("Saved stops")); for (BusStore.Spot s : k) add(r, s, c == null ? "" : Places.far(BusData.far(c[0], c[1], (int) (s.lat * 1e6), (int) (s.lon * 1e6)))); }
            if (c == null) return; List<BusStore.Spot> n = BusStore.near(c[0], c[1], 2000, 15); n.removeIf(x -> k.stream().anyMatch(y -> y.area == x.area && y.id.equals(x.id))); if (!n.isEmpty()) { r.add(Page.Row.head(here ? "Near you" : "Near the middle of the map")); for (BusStore.Spot s : n) add(r, s, Places.far(s.far)); }
        }
        @Override float h(Page.Row r) { return r.head ? 22 : 43; }
        @Override void row(G g, Page.Row r, float y, float h, boolean on, int n) {
            BusData.Bus b = buses.get(r); if (b == null) { super.row(g, r, y, h, on, n); return; }
            Look l = g.look; BusData d = spots.get(r).area.data; int main = on ? l.onPick : l.text, quiet = on ? l.onPick : l.soft; g.round(4, y + 1, 231, h - 2, on ? 13 : 8, on ? l.pick : l.card); if (n > 0) g.text("" + n, 13, y + 17, 11.5f, false, quiet, G.CENTER);
            float vw = r.value.isEmpty() ? 0 : g.measure(r.value, 13, false) + 8; g.text(g.fit(r.label, 204 - vw, 14.5f, false), 22, y + 17, 14.5f, false, main, G.LEFT); if (vw > 0) g.text(r.value, 227, y + 17, 13, false, quiet, G.RIGHT);
            g.c.save(); g.c.translate(22, y + 21); g.c.scale(.78f, .78f); badge(g, d, d.tripRoute[b.trip], 0, 0, 38, false); g.c.restore();
            String t = when(d, b.when); g.text(t, 57, y + 34, 13, true, b.state == BusData.Bus.LIVE && !on ? l.good : main, G.LEFT); float x = 57 + g.measure(t, 13, true) + 6; g.text(g.fit(d.head(b.row, b.trip), 227 - x, 12.5f, false), x, y + 34, 12.5f, false, quiet, G.LEFT);
        }
        @Override String[] soft() { return new String[]{BusStore.any() ? "Stop no." : "", row() == null ? "" : "Open", "Schedules"}; }
        @Override void key(int k) { if (k == SOFT) { if (BusStore.any()) a.push(new Number(a)); } else if (k == SOFT + 2) a.push(new Get(a)); else super.key(k); }
    }

    // ---------------------------------------------------------------- typing the number on a stop's sign
    static final class Number extends Ticking {
        private String typed = ""; Number(MainActivity a) { super(a, "Stop number"); numbers = false; }
        @Override String empty() { return typed.isEmpty() ? "Type the number on the bus stop's sign." : BusStore.opening() ? "Opening the schedules\u2026" : "No stop with that number in the schedules on this phone."; }
        @Override void fill(List<Page.Row> r) { if (!typed.isEmpty()) for (BusStore.Spot s : BusStore.numbered(typed, 30)) r.add(new Page.Row(s.name).sub(s.id + " \u00b7 " + s.area.name).does(() -> a.swap(new Stop(a, s)))); }
        @Override String[] soft() { return new String[]{"", row() == null ? "" : "Open", typed.isEmpty() ? "" : "Clear"}; }
        @Override void key(int k) {
            if (k >= 0 && k <= 9) { if (typed.length() < 8) typed += k; sel = -1; refresh(); } else if (k == SOFT + 2) { typed = ""; refresh(); }
            else if (k == BACK && !typed.isEmpty()) { typed = typed.substring(0, typed.length() - 1); sel = -1; refresh(); } else super.key(k);
        }
        @Override float top0(G g) { Look l = g.look; g.round(5, 6, 230, 32, 16, l.card); g.text(typed.isEmpty() ? "Stop number" : typed, 20, 28, 18, !typed.isEmpty(), typed.isEmpty() ? l.faint : l.text, G.LEFT); return 42; }
    }

    // ---------------------------------------------------------------- one stop
    static final class Stop extends Ticking {
        private final BusStore.Spot s; private final Map<Page.Row, BusData.Bus> buses = new IdentityHashMap<>();
        Stop(MainActivity a, BusStore.Spot s) { super(a, s.name); this.s = s; numbers = false; }
        @Override Object about(Page.Row r) { BusData.Bus b = buses.get(r); return b == null ? null : b.day + " " + b.row; }
        @Override BusStore.Area live() { return s.area; }
        @Override String empty() { return s.area.left() < 0 ? "This schedule ended " + date(s.area.data.lastDay) + ".\n\nGo back and update it." : "No buses here in the next week."; }
        @Override void fill(List<Page.Row> r) {
            buses.clear(); BusData d = s.area.data; if (d == null) return; Integer now = d.stop(s.id); if (now == null) return; // an update can move stops around in the file
            Set<String> routes = new HashSet<>(); List<BusData.Bus> n = d.next(now, BusStore.now(), SHOWN, s.area.fresh()); for (BusData.Bus b : n) routes.add(d.routeId[d.tripRoute[b.trip]]);
            List<BusLive.Notice> w = BusStore.notices(s.area, now, routes); int day = d.today(BusStore.now()), was = day;
            if (!w.isEmpty()) r.add(new Page.Row(w.size() == 1 ? "1 notice from BC Transit" : w.size() + " notices from BC Transit").sub(w.get(0).line()).does(() -> a.push(new Notices(a, w))));
            for (BusData.Bus b : n) {
                if (b.day > was && b.when - BusStore.now() > 6 * 3600) { was = b.day; r.add(Page.Row.head(LocalDate.ofEpochDay(was).format(DateTimeFormatter.ofPattern(was == day + 1 ? "'Tomorrow,' EEEE" : "EEEE, MMM d", Locale.getDefault())))); }
                Page.Row x = new Page.Row(d.head(b.row, b.trip)).does(() -> { if (s.area.data == d) a.push(new Trip(a, s.area, b)); }); buses.put(x, b); r.add(x);
            }
            if (s.area.left() < 7 && !r.isEmpty()) r.add(new Page.Row("Schedule ends " + date(d.lastDay)).sub("Press OK to update it").does(() -> Get.ask(a, s.area)));
        }
        @Override float top0(G g) {
            Look l = g.look; g.text(g.fit(title, 216, 16.5f, true), 12, 20, 16.5f, true, l.text, G.LEFT); boolean live = s.area.fresh() != null; String far = Places.away(s.lat, s.lon);
            g.text("Stop " + s.id + (far.isEmpty() ? "" : " \u00b7 " + far), 12, 36, 12.5f, false, l.soft, G.LEFT); String t = live ? "Live" : "Schedule only"; if (live) g.dot(222 - g.measure(t, 12.5f, true), 32, 3.2f, l.good); g.text(t, 228, 36, 12.5f, live, live ? l.good : l.soft, G.RIGHT); return 43;
        }
        @Override float h(Page.Row r) { return r.head ? 22 : 41; }
        @Override void row(G g, Page.Row r, float y, float h, boolean on, int n) {
            BusData.Bus b = buses.get(r); if (b == null) { super.row(g, r, y, h, on, 0); return; }
            Look l = g.look; BusData d = s.area.data; int main = on ? l.onPick : l.text, quiet = on ? l.onPick : l.soft; boolean out = off(b); g.round(4, y + 1, 231, h - 2, on ? 13 : 8, on ? l.pick : l.card);
            badge(g, d, d.tripRoute[b.trip], 9, y + 9.5f, BADGE, out); g.text(g.fit(r.label, 170, 14.5f, false), 58, y + 17, 14.5f, false, main, G.LEFT);
            String t = out ? "" : b.when - BusStore.now() < 3600 ? when(d, b.when) : clock(d, b.when); g.text(t, 228, y + 34.5f, 16, true, b.state == BusData.Bus.LIVE && !on ? l.good : main, G.RIGHT);
            g.text(g.fit(how(d, b), 166 - g.measure(t, 16, true), 12.5f, out), 58, y + 34, 12.5f, out, out && !on ? l.onAlert : quiet, G.LEFT);
        }
        @Override String[] soft() { return new String[]{BusStore.isSaved(s) ? "Saved \u2713" : "Save", row() == null ? "" : buses.containsKey(row()) ? "Its stops" : "Open", "Map"}; }
        @Override void key(int k) {
            if (k == SOFT) { boolean on = !BusStore.isSaved(s); BusStore.save(s, on); a.say(on ? "Saved. It's at the top of Buses." : "Not saved any more"); a.redraw(); }
            else if (k == SOFT + 2) a.card(new Places.Place(title, "Bus stop " + s.id, s.lat, s.lon).object()); else super.key(k);
        }
    }
    static final class Notices extends Page {
        private final List<BusLive.Notice> l; private float y0, all;
        Notices(MainActivity a, List<BusLive.Notice> l) { super(a); this.l = l; }
        @Override String[] soft() { return new String[]{"", all > 0 ? "Next" : "", ""}; }
        @Override void key(int k) { if (k == DOWN) y0 = Math.min(Math.max(0, all), y0 + 60); else if (k == UP) y0 = Math.max(0, y0 - 60); else if (k == OK || k == SOFT + 1) y0 = y0 >= all ? 0 : Math.min(Math.max(0, all), y0 + 200); else { super.key(k); return; } a.redraw(); }
        @Override void draw(G g) {
            Look k = g.look; g.rect(0, 0, G.W, g.H, k.surface); float top = 30, view = g.H - G.BAR - top; g.c.save(); g.c.clipRect(0, top, G.W, top + view); float y = top - y0;
            for (BusLive.Notice n : l) { if (!n.title.isEmpty()) y = g.para(n.title, 12, y + 4, 214, 15.5f, true, k.primary, G.LEFT, 6); if (!n.text.isEmpty() && !n.text.equals(n.title)) y = g.para(n.text, 12, y + 4, 214, 14, false, k.text, G.LEFT, 60); y += 16; }
            g.c.restore(); float was = all; all = Math.max(0, y + y0 - top - view); g.text("From BC Transit", 12, 21, 17, true, k.text, G.LEFT); if (all > 0) g.round(237, top + (view - 30) * Math.min(1, y0 / all), 2, 30, 1, k.faint); if (was > 0 != all > 0) a.later.post(a::redraw);
        }
    }

    // ---------------------------------------------------------------- where one bus goes
    static final class Trip extends Ticking {
        private final BusStore.Area area; private final BusData d; private final BusData.Bus from; private final int route;
        Trip(MainActivity a, BusStore.Area area, BusData.Bus b) { super(a, ""); this.area = area; d = area.data; from = b; route = d.tripRoute[b.trip]; numbers = false; }
        @Override BusStore.Area live() { return area; }
        @Override void fill(List<Page.Row> r) {
            BusLive live = area.data == d ? area.fresh() : null;
            for (int i = from.row; i < d.tripStart[from.trip + 1]; i++) {
                BusData.Bus b = new BusData.Bus(); b.day = from.day; b.row = i; b.trip = from.trip; b.plan = b.when = d.base(b.day) + d.rowMin[i] * 60L; if (live != null) live.fix(d, b); int s = d.rowStop[i];
                r.add(new Page.Row(d.stopName[s]).value(off(b) ? b.state == BusData.Bus.SKIPS ? "Skipped" : "Cancelled" : b.state == BusData.Bus.GONE ? "Left" : clock(d, b.when)).sub(i == from.row ? "You get on here" : i == d.tripStart[from.trip + 1] - 1 ? "Last stop" : "").does(() -> { if (area.data == d) a.push(new Stop(a, new BusStore.Spot(area, s))); }));
            }
        }
        @Override float top0(G g) { badge(g, d, route, 9, 6, BADGE, false); g.text(g.fit(d.head(from.row, from.trip), 174, 15.5f, true), 58, 22.5f, 15.5f, true, g.look.text, G.LEFT); return 35; }
        @Override String[] soft() { return new String[]{"", "This stop", "On map"}; }
        @Override void key(int k) { if (k == SOFT + 2 && sel >= 0) { int s = d.rowStop[from.row + sel]; a.card(new Places.Place(d.stopName[s], "Bus stop " + d.stopId[s], d.lat[s] / 1e6, d.lon[s] / 1e6).object()); } else super.key(k); }
    }

    // ---------------------------------------------------------------- downloading schedules
    static final class Get extends Ticking {
        private final Map<Page.Row, BusStore.Area> areas = new IdentityHashMap<>(); 
        Get(MainActivity a) { super(a, "Bus schedules"); }
        @Override Object about(Page.Row r) { return areas.get(r); }
        static String size(int kb) { return kb < 1000 ? Math.max(10, kb / 10 * 10) + " KB" : String.format(Locale.US, "%.1f MB", kb / 1024f); }
        static void ask(MainActivity a, BusStore.Area x) {
            if (x.busy) return; if (!ConnectionState.INSTANCE.isConnected()) { a.push(new Page.Ask(a, "No internet right now", "A schedule is downloaded once. After that it works without internet.", "OK", null)); return; }
            Runnable go = () -> { BusStore.get(x); if (!(a.top() instanceof Get)) a.push(new Get(a)); }; if (ConnectionState.INSTANCE.isWifiConnected() || x.kb < 300) go.run(); else a.push(new Page.Ask(a, "Use mobile data?", "You're not on Wi-Fi. This is " + size(x.kb) + ".", "Download", go));
        }
        private void add(List<Page.Row> r, BusStore.Area x) {
            Page.Row w = new Page.Row(x.name); boolean old = x.data != null && x.left() < 0;
            if (x.busy) { w.value(x.got == 0 ? "Starting" : x.got / 1024 >= x.kb ? "Saving" : Math.min(99, x.got / 10 / Math.max(1, x.kb)) + "%"); w.part = Math.min(1, x.got / 1024f / x.kb); } else if (!x.here()) w.value(size(x.kb)); else if (x.data != null) w.value(old ? "Ended " + date(x.data.lastDay) : "\u2713 to " + date(x.data.lastDay));
            w.sub(!x.trouble.isEmpty() && !x.busy ? x.trouble : x.towns).does(() -> tap(x)); areas.put(w, x); r.add(w);
        }
        private void tap(BusStore.Area x) { if (!x.busy) ask(a, x); }
        @Override void fill(List<Page.Row> r) {
            areas.clear(); double[] c = BusStore.where(a); List<BusStore.Area> on = new ArrayList<>(), close = new ArrayList<>(), rest = new ArrayList<>();
            for (BusStore.Area x : BusStore.ALL) if (x.here() || x.busy) on.add(x); else if (c != null && x.away(c[0], c[1]) < 15000) close.add(x); else rest.add(x);
            if (c != null) close.sort(Comparator.comparingDouble(x -> BusData.far(c[0], c[1], (int) (x.la * 1e6), (int) (x.lo * 1e6)))); // a commuter bus from another town comes after the town itself
            if (!on.isEmpty()) { r.add(Page.Row.head("On the phone")); for (BusStore.Area x : on) add(r, x); } if (!close.isEmpty()) { r.add(Page.Row.head(a.moved ? "Near the middle of the map" : "Near you")); for (BusStore.Area x : close) add(r, x); }
            r.add(Page.Row.head("All of B.C.")); for (BusStore.Area x : rest) add(r, x);
            int m = BusStore.liveMode(); r.add(Page.Row.head("Live times")); r.add(new Page.Row("Get live times").sub("Uses data while a bus page is open").value(new String[]{"Always", "On Wi-Fi", "Never"}[m]).does(() -> { App.me.prefs.edit().putInt("buslive", (m + 1) % 3).apply(); refresh(); }));
            r.add(new Page.Row("About these times").does(() -> a.push(new Page.Ask(a, "About these times", "Schedules and live times come from BC Transit's open data, as they are. Buses can be early, late or cancelled.\n\nAtlas is not made or checked by BC Transit. TransLink in Metro Vancouver isn't included.", "OK", null))));
        }
        @Override String[] soft() { BusStore.Area x = areas.get(row()); return new String[]{"", row() == null ? "" : x == null ? "Choose" : x.busy ? "" : x.here() ? "Update" : "Download", x != null && x.here() && !x.busy ? "Remove" : ""}; }
        @Override void key(int k) { BusStore.Area x = areas.get(row()); if (k == SOFT + 2) { if (x != null && x.here() && !x.busy) a.push(new Page.Ask(a, "Remove this schedule?", x.name + "\n\nYour saved stops come back if you download it again.", "Remove", () -> { BusStore.remove(x); refresh(); })); } else super.key(k); }
    }

    /** The bus stop at a place picked on the map, if its schedule is on the phone. */
    static BusStore.Spot at(Places.Place p) { List<BusStore.Spot> l = BusStore.near(p.lat, p.lon, 40, 1); return l.isEmpty() ? null : l.get(0); }
}
