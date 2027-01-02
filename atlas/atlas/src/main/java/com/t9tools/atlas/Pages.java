package com.t9tools.atlas;

import android.content.Context;
import android.content.Intent;
import android.location.GnssStatus;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import app.organicmaps.sdk.DownloadResourcesLegacyActivity;
import app.organicmaps.sdk.Framework;
import app.organicmaps.sdk.Router;
import app.organicmaps.sdk.bookmarks.data.MapObject;
import app.organicmaps.sdk.bookmarks.data.Metadata;
import app.organicmaps.sdk.downloader.CountryItem;
import app.organicmaps.sdk.downloader.MapManager;
import app.organicmaps.sdk.downloader.UpdateInfo;
import app.organicmaps.sdk.editor.OhState;
import app.organicmaps.sdk.editor.OpeningHours;
import app.organicmaps.sdk.editor.data.Timetable;
import app.organicmaps.sdk.routing.*;
import app.organicmaps.sdk.search.SearchEngine;
import app.organicmaps.sdk.search.SearchListener;
import app.organicmaps.sdk.search.SearchResult;
import app.organicmaps.sdk.settings.RoadType;
import app.organicmaps.sdk.settings.UnitLocale;
import app.organicmaps.sdk.sound.TtsPlayer;
import app.organicmaps.sdk.util.Config;
import app.organicmaps.sdk.util.ConnectionState;
import app.organicmaps.sdk.util.LocationUtils;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

final class Pages {
    private Pages() { }
    static final String[] NEAR = {"Food", "Gas", "Groceries", "Coffee", "Parking", "Pharmacy", "Toilet", "ATM", "Hotel", "Hospital", "Charging station", "Park"};
    /** What the engine calls the same kinds of place. */
    static final String[] KIND = {"Where to eat", "Gas station", "Groceries", "Cafe", "Parking", "Pharmacy", "Toilet", "ATM", "Hotel", "Hospital", "Charging station", "Park"};

    // ------------------------------------------------------------------------------------------------ the map
    static final class Map extends Page {
        private long waiting;
        Map(MainActivity a) { super(a); }
        @Override boolean map() { return true; }
        private String need;      // the map that should be here but isn't on the phone
        @Override void shown() { if (a.picker != null && a.top() == this) a.redraw(); }
        void got() { waiting = 0; }
        private String missing() {
            if (!a.ready || !a.drawn || Framework.nativeGetDrawScale() < 9 || Framework.nativeIsDownloadedMapAtScreenCenter()) return null;
            double[] c = Framework.nativeGetScreenRectCenter(); String id = MapManager.nativeFindCountry(c[0], c[1]); return id == null || id.isEmpty() ? null : id;
        }
        @Override String[] soft() { return a.picker != null ? new String[]{"", "This spot", "Cancel"} : new String[]{"Search", need == null ? "Choose" : "Get map", "Menu"}; }
        @Override void key(int k) {
            if (!a.drawn) { if (k == BACK) a.pop(); return; }
            switch (k) {
                case BACK: if (a.picker != null) { a.picker = null; a.redraw(); } else a.pop(); break;
                case STAR: app.organicmaps.sdk.Map.zoomOut(); a.later.postDelayed(a::redraw, 350); break;
                case POUND: app.organicmaps.sdk.Map.zoomIn(); a.later.postDelayed(a::redraw, 350); break;
                case 0: a.moved = false; a.follow(); break;
                case SOFT: if (a.picker == null) a.push(new Search(a, "")); break;
                case SOFT + 2: if (a.picker != null) { a.picker = null; a.redraw(); } else a.push(new Menu(a)); break;
                case OK: case SOFT + 1: if (need != null && a.picker == null) { Maps.get(a, need); break; } choose(); break;
                default: if (k >= 1 && k <= 9 && a.picker == null) Menu.run(a, k);
            }
        }
        /** Picks what's under the cross. If nothing is there, the spot itself. */
        private void choose() {
            double[] c = Framework.nativeGetScreenRectCenter(); long me = waiting = System.nanoTime(); app.organicmaps.sdk.Map.onClick(a.midX(), a.midY());
            a.later.postDelayed(() -> { if (waiting != me || a.top() != this) return; waiting = 0; String s = MainActivity.spot(c[0], c[1]); a.found(new Places.Place(s, "", c[0], c[1]).object()); }, 900);
        }
        @Override void draw(G g) {
            if (!a.drawn) { g.rect(0, 0, G.W, g.H, g.look.surface); g.text("Opening the map\u2026", 120, g.H / 2, 15, false, g.look.soft, G.CENTER); return; }
            need = a.picker == null ? missing() : null; boolean me = a.following() && !a.moved;
            if (!me || a.picker != null) cross(g, 120, (g.H - G.BAR) / 2);
            String t = null, s = ""; if (a.picker != null) { t = "Move to the spot"; s = "Then press OK"; } else if (need != null) { CountryItem i = CountryItem.fill(need); boolean busy = Maps.busy(i.status); t = i.name; s = busy ? "Downloading, " + Math.round(i.progress) + "%" : "This map isn't on the phone \u00b7 " + Places.size(i.totalSize); } else if (a.finding()) { t = "Finding you\u2026"; s = "Quicker outside or by a window"; }
            if (t != null) { g.panel(8, 7, 224, 40, 13, g.look.card); g.text(g.fit(t, 204, 15, true), 18, 24, 15, true, g.look.text, G.LEFT); g.text(g.fit(s, 204, 12.5f, false), 18, 39, 12.5f, false, g.look.soft, G.LEFT); }
        }
        static void cross(G g, float x, float y) { for (int i = 0; i < 2; i++) { int c = i == 0 ? 0xE6FFFFFF : g.look.dark ? 0xFF0B3C91 : g.look.primary; float w = i == 0 ? 4.2f : 2; g.ring(x, y, 7, w, c); g.line(x - 15, y, x - 7, y, w, c); g.line(x + 7, y, x + 15, y, w, c); g.line(x, y - 15, x, y - 7, w, c); g.line(x, y + 7, x, y + 15, w, c); } }
    }

    // ------------------------------------------------------------------------------------------------ menu
    static final class Menu extends Page.Listing {
        Menu(MainActivity a) { super(a, "Menu"); }
        static void run(MainActivity a, int n) {
            switch (n) {
                case 1: a.push(new Search(a, "")); break; case 2: a.push(new Near(a)); break; case 3: special(a, "home"); break; case 4: special(a, "work"); break; case 5: a.push(new Kept(a, "saved")); break;
                case 6: a.push(new Kept(a, "recent")); break; case 7: a.push(new Maps(a, null)); break; case 8: BusPages.start(a); break; case 9: a.push(new Settings(a)); break; case 10: a.push(new Gps(a)); break;
            }
        }
        /** Straight to directions when it's set, otherwise asks where it is. */
        static void special(MainActivity a, String key) {
            Places.Place p = Places.one(key); if (p != null) { a.push(new Route(a, p)); return; }
            a.push(new Page.Ask(a, key.equals("home") ? "Where's home?" : "Where's work?", "Look it up once, and " + (key.equals("home") ? "3" : "4") + " on the map will always take you there.", "Look it up", () -> set(a, key), "On the map", () -> { a.picker = o -> keep(a, key, o); a.home(); }));
        }
        static void set(MainActivity a, String key) { a.picker = o -> keep(a, key, o); a.push(new Search(a, "")); }
        private static void keep(MainActivity a, String key, MapObject o) { Places.setOne(key, Places.of(o)); a.home(); a.say(key.equals("home") ? "Home is set. Press 3 to go there." : "Work is set. Press 4 to go there."); }
        @Override void fill(List<Row> r) {
            Places.Place h = Places.one("home"), w = Places.one("work"); int n = 1; String[] t = {"Search", "Nearby", "Go home", "Go to work", "Saved places", "Recent", "My maps", "Buses", "Settings", "GPS check"};
            String[] s = {"", "Food, gas, parking and more", h == null ? "Not set yet" : h.name, w == null ? "Not set yet" : w.name, "", "", "Download and update", "BC Transit stops and times", "", ""};
            for (int i = 0; i < t.length; i++) { int k = n++; r.add(new Row(t[i]).sub(s[i]).does(() -> run(a, k))); }
        }
        @Override float h(Row r) { return r.sub.isEmpty() ? 28 : 39; }
        @Override float top0(G g) { super.top0(g); g.text("Numbers work from the map too", 228, 20.5f, 11.5f, false, g.look.soft, G.RIGHT); return 30; }
    }
    static final class Near extends Page.Listing {
        Near(MainActivity a) { super(a, "Nearby"); }
        @Override void fill(List<Row> r) { for (int i = 0; i < NEAR.length; i++) { String n = NEAR[i], kind = KIND[i]; r.add(new Row(n).does(() -> a.push(new Search(a, n + " ", kind)))); } }
    }
    static final class Kept extends Page.Listing {
        private final String key; private List<Places.Place> l;
        Kept(MainActivity a, String k) { super(a, k.equals("saved") ? "Saved places" : "Recent"); key = k; }
        @Override String empty() { return key.equals("saved") ? "Places you save are kept here.\n\nOpen a place and press Save." : "Places you look up will be listed here."; }
        @Override void fill(List<Row> r) { l = Places.list(key); for (Places.Place p : l) r.add(new Row(p.name).sub(p.about).value(Places.away(p.lat, p.lon)).does(() -> a.card(p.object()))); }
        @Override String[] soft() { return new String[]{row() == null ? "" : "Directions", row() == null ? "" : "Open", row() == null ? "" : key.equals("saved") ? "Remove" : "Clear"}; }
        @Override void key(int k) {
            if (k == SOFT && row() != null) a.push(new Route(a, l.get(sel)));
            else if (k == SOFT + 2 && row() != null) { if (key.equals("saved")) { Places.Place p = l.get(sel); a.push(new Page.Ask(a, "Remove this place?", p.name, "Remove", () -> { Places.save(p, false); refresh(); })); } else a.push(new Page.Ask(a, "Clear recent places?", "Saved places stay.", "Clear", () -> { Places.clearRecent(); refresh(); })); }
            else super.key(k);
        }
    }

    // ------------------------------------------------------------------------------------------------ search
    static final class Search extends Page.Listing implements SearchListener {
        String query; private SearchResult[] found = {}; private long stamp; private boolean busy, left; private final Runnable run = this::run;
        private final String kind, label; // set when looking for a kind of place, until other words are typed
        Search(MainActivity a, String q) { this(a, q, null); }
        Search(MainActivity a, String q, String kind) { super(a, "Search"); query = label = q; this.kind = kind; numbers = false; }
        private boolean nearby() { return kind != null && query.trim().equals(label.trim()); }
        @Override boolean typing() { return true; }
        @Override void shown() { SearchEngine.INSTANCE.removeListener(this); SearchEngine.INSTANCE.addListener(this); if (!query.isEmpty() && found.length == 0) run(); refresh(); }
        @Override void gone() { a.later.removeCallbacks(run); SearchEngine.INSTANCE.removeListener(this); }
        void typed(String t) { query = t; found = new SearchResult[0]; sel = -1; a.later.removeCallbacks(run); busy = !t.trim().isEmpty(); if (busy) a.later.postDelayed(run, 260); else SearchEngine.INSTANCE.cancel(); refresh(); }
        private void run() {
            if (!a.ready || query.trim().isEmpty()) return; busy = true; stamp = System.nanoTime(); Location l = App.me.gps().getSavedLocation();
            SearchEngine.INSTANCE.search(a, nearby() ? kind + " " : query, nearby(), stamp, l != null, l == null ? 0 : l.getLatitude(), l == null ? 0 : l.getLongitude()); a.redraw();
        }
        @Override public void onResultsUpdate(SearchResult[] r, long t) { if (t != stamp) return; found = r; refresh(); }
        @Override public void onResultsEnd(long t) { if (t != stamp) return; busy = false; refresh(); }
        @Override String empty() { return busy ? "Looking\u2026" : "Nothing found on the maps on this phone.\n\nTry fewer words, or only the street name. Is the map for that area downloaded?"; }
        @Override void fill(List<Row> r) {
            if (query.trim().isEmpty()) { List<Places.Place> l = Places.list("recent"); int n = 0; for (Places.Place p : l) { if (n++ == 6) break; r.add(new Row(p.name).sub(p.about).value(Places.away(p.lat, p.lon)).does(() -> { a.pop(); a.found(p.object()); })); } return; }
            boolean real = false; for (SearchResult s : found) real |= s.type == SearchResult.TYPE_RESULT; // places first: guesses only help when there are none
            for (int i : order()) {
                SearchResult s = found[i]; int at = i; if (s.type != SearchResult.TYPE_RESULT) { if (!real) r.add(new Row(s.suggestion == null || s.suggestion.isEmpty() ? s.name : s.suggestion.trim()).sub("Search for this").does(() -> { a.setBox(s.suggestion); typed(s.suggestion); })); continue; }
                SearchResult.Description d = s.description; String kind = d.localizedFeatureType == null ? "" : d.localizedFeatureType, sub = d.region == null || d.region.isEmpty() ? kind : kind.isEmpty() ? d.region : kind + " \u00b7 " + d.region;
                if (d.openNow == SearchResult.OPEN_NOW_NO) sub = "Closed now \u00b7 " + sub;
                r.add(new Row(s.getTitle(a)).sub(sub).value(d.distance != null && d.distance.isValid() && App.me.gps().getSavedLocation() != null ? d.distance.toString(a) : "").does(() -> pick(at, s, kind)));
            }
        }
        /** Nearby lists the closest first; the engine would put well known places further away on top. */
        private Integer[] order() {
            Integer[] o = new Integer[found.length]; for (int i = 0; i < o.length; i++) o[i] = i; Location l = App.me.gps().getSavedLocation(); if (!nearby() || l == null && !a.moved) return o;
            double[] c = a.moved || l == null ? Framework.nativeGetScreenRectCenter() : new double[]{l.getLatitude(), l.getLongitude()}; float[] d = new float[1], far = new float[o.length];
            for (int i = 0; i < o.length; i++) { Location.distanceBetween(c[0], c[1], found[i].lat, found[i].lon, d); far[i] = d[0]; }
            java.util.Arrays.sort(o, (x, y) -> Float.compare(far[x], far[y])); return o;
        }
        private void pick(int i, SearchResult s, String kind) {
            String about = s.description.region == null ? kind : s.description.region; Places.Place p = new Places.Place(s.getTitle(a), about.isEmpty() ? kind : about, s.lat, s.lon); boolean card = a.picker == null;
            // a search opened from the menu, or from another search, leaves nothing to step back through but the results
            a.found(p.object()); if (card) { Places.used(p); SearchEngine.INSTANCE.showResult(i); }
        }
        @Override String[] soft() { return new String[]{query.isEmpty() ? "Nearby" : "Clear", row() == null ? "" : "Open", a.picker == null ? "Saved" : "On map"}; }
        @Override void key(int k) {
            if (k == SOFT) { if (query.isEmpty()) a.swap(new Near(a)); else { a.setBox(""); typed(""); } }
            else if (k == SOFT + 2) { if (a.picker == null) a.swap(new Kept(a, "saved")); else a.home(); }
            else if (k == BACK) { a.picker = null; a.pop(); }
            else if (k >= UP) super.key(k);
        }
        @Override float top0(G g) {
            Look l = g.look; g.round(5, 6, 230, 32, 16, l.card); g.ring(21, 20.5f, 5, 1.8f, l.primary); g.line(24.8f, 24.3f, 29, 28.5f, 1.8f, l.primary);
            if (query.trim().isEmpty() && !rows.isEmpty()) { g.text("Recent", 12, 53, 13, true, l.primary, G.LEFT); return 58; } return 42;
        }
        @Override void draw(G g) { super.draw(g); if (query.trim().isEmpty() && rows.isEmpty()) { g.rect(0, 42, G.W, g.H - 42, g.look.surface); g.para("Type a place, a shop or an address.\n\nIt works without internet wherever you have the map.", 120, 64, 200, 15, false, g.look.soft, G.CENTER, 8); } }
    }

    // ------------------------------------------------------------------------------------------------ one place
    static final class Card extends Page {
        private MapObject o; final Places.Place p; private String hours = "", phone = "", site = "", raw = "";
        Card(MainActivity a, MapObject o) { super(a); this.o = o; p = Places.of(o); details(); }
        @Override boolean map() { return true; }
        /** The engine's full details about the same place, a moment later. */
        void more(MapObject m) { if (Math.abs(m.getLat() - p.lat) > .003 || Math.abs(m.getLon() - p.lon) > .003) return; o = m; details(); a.redraw(); }
        private void details() {
            phone = first(o.getMetadata(Metadata.MetadataType.FMD_PHONE_NUMBER)); site = o.getMetadata(Metadata.MetadataType.FMD_WEBSITE); raw = o.getMetadata(Metadata.MetadataType.FMD_OPEN_HOURS); if (raw == null) raw = ""; if (site == null) site = ""; hours = "";
            if (!raw.isEmpty()) try { Timetable[] t = OpeningHours.nativeTimetablesFromString(raw); if (t != null && t.length > 0) { OhState s = OpeningHours.nativeCurrentState(t); long now = System.currentTimeMillis() / 1000;
                if (s.state == OhState.State.Open) hours = s.nextTimeClosed > now && s.nextTimeClosed - now < 86400 ? "Open until " + clock(s.nextTimeClosed) : "Open now"; else if (s.state == OhState.State.Closed) hours = s.nextTimeOpen > now && s.nextTimeOpen - now < 86400 ? "Closed, opens " + clock(s.nextTimeOpen) : "Closed now"; } } catch (RuntimeException e) { /* hours written in a way nobody can read */ }
        }
        private String clock(long s) { return android.text.format.DateFormat.getTimeFormat(a).format(new Date(s * 1000)); }
        private static String first(String s) { return s == null ? "" : s.split(";")[0].trim(); }
        @Override float bottom() { return 92; }
        @Override String[] soft() { return new String[]{Places.saved(p) ? "Saved \u2713" : "Save", "Directions", "More"}; }
        @Override void gone() { Framework.nativeDeactivatePopup(); }
        @Override void key(int k) {
            if (k == OK || k == SOFT + 1) a.push(new Route(a, p)); else if (k == SOFT) { boolean on = !Places.saved(p); Places.save(p, on); a.say(on ? "Saved" : "Not saved any more"); a.redraw(); } else if (k == SOFT + 2) a.push(new More(a, this));
            else if (k == STAR) app.organicmaps.sdk.Map.zoomOut(); else if (k == POUND) app.organicmaps.sdk.Map.zoomIn(); else super.key(k);
        }
        @Override void draw(G g) {
            Look l = g.look; float y = g.H - G.BAR - bottom(); g.panel(0, y, 240, bottom() + 20, 16, l.card); String d = Places.away(p.lat, p.lon); float dw = d.isEmpty() ? 0 : g.measure(d, 13.5f, true) + 8;
            g.text(g.fit(p.name, 216 - dw, 17, true), 12, y + 23, 17, true, l.text, G.LEFT); if (dw > 0) g.text(d, 228, y + 22, 13.5f, true, l.primary, G.RIGHT);
            List<String> w = new ArrayList<>(); if (!hours.isEmpty()) w.add(hours); String sub = o.getSubtitle(); if (!sub.isEmpty() && !sub.equals(p.about)) w.add(sub); if (!p.about.isEmpty() && !p.about.equals(p.name)) w.add(p.about); if (!phone.isEmpty()) w.add(phone);
            float z = y + 24; for (int i = 0; i < Math.min(3, w.size()); i++) { z += 18; g.text(g.fit(w.get(i), 216, 13.5f, false), 12, z, 13.5f, false, w.get(i).equals(hours) ? hours.startsWith("Open") ? l.good : l.onAlert : l.soft, G.LEFT); }
        }
    }
    static final class More extends Page.Listing {
        private final Card c; More(MainActivity a, Card c) { super(a, c.p.name); this.c = c; }
        @Override void fill(List<Row> r) {
            BusStore.Spot bus = BusPages.at(c.p); if (bus != null) r.add(new Row("Next buses").sub(bus.name).does(() -> a.push(new BusPages.Stop(a, bus))));
            if (!c.phone.isEmpty()) r.add(new Row("Call").sub(c.phone).does(() -> a.open(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(c.phone))))));
            r.add(new Row("Text this place").sub("Name and a map link").does(() -> { String u = String.format(Locale.US, "https://www.openstreetmap.org/?mlat=%.5f&mlon=%.5f#map=17/%.5f/%.5f", c.p.lat, c.p.lon, c.p.lat, c.p.lon); a.open(new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).putExtra("sms_body", c.p.name + (c.p.about.isEmpty() ? "" : ", " + c.p.about) + "\n" + u)); }));
            r.add(new Row("This is home").does(() -> { Places.setOne("home", c.p); a.pop(); a.say("Home is set. Press 3 on the map to go there."); })); r.add(new Row("This is work").does(() -> { Places.setOne("work", c.p); a.pop(); a.say("Work is set. Press 4 on the map to go there."); }));
            r.add(new Row("What's around here").does(() -> a.push(new Near(a))));
            if (!c.raw.isEmpty()) r.add(new Row("Opening hours").sub(c.raw).does(() -> a.push(new Page.Ask(a, "Opening hours", c.raw.replace("; ", "\n").replace(";", "\n"), "OK", null))));
            if (!c.site.isEmpty()) r.add(new Row("Website").sub(c.site).does(() -> a.open(new Intent(Intent.ACTION_VIEW, Uri.parse(c.site.startsWith("http") ? c.site : "https://" + c.site)))));
            r.add(new Row("Map numbers").sub(String.format(Locale.US, "%.5f, %.5f", c.p.lat, c.p.lon)).does(() -> { }));
        }
    }

    // ------------------------------------------------------------------------------------------------ directions: choosing
    static final class Route extends Page {
        final Places.Place to; private Places.Place from; private Router how; private String trouble = ""; private String[] missing = {}; private boolean started;
        Route(MainActivity a, Places.Place to) { super(a); this.to = to; how = Router.values()[Math.min(2, App.me.prefs.getInt("how", 0))]; }
        @Override boolean map() { return true; }
        @Override float top() { return 36; }
        @Override float bottom() { return 84; }
        @Override void shown() { if (!started) located(); }
        

        void located() { if (started || !a.drawn) return; MapObject me = from != null ? from.object() : App.me.gps().getMyPosition(); if (me == null) { a.gpsOn(); return; } build(me); }
        private void build(MapObject me) { started = true; trouble = ""; missing = new String[0]; RoutingController.get().prepare(me, to.object(), how); a.redraw(); }
        private void again() { RoutingController.get().cancel(); started = false; located(); a.redraw(); }
        void built() { trouble = ""; Places.used(to); }
        void failed(int code, String[] m) {
            missing = m == null ? new String[0] : m; if (code == ResultCodes.NEED_MORE_MAPS && RoutingController.get().isBuilt()) { missing = new String[0]; return; }
            trouble = missing.length > 0 ? "This way needs " + (missing.length == 1 ? "the map of " + MapManager.nativeGetName(missing[0]) : missing.length + " more maps") + "." : code == ResultCodes.NO_POSITION ? "Still finding where you are." : code == ResultCodes.START_POINT_NOT_FOUND ? "There's no road close to where you are." : code == ResultCodes.END_POINT_NOT_FOUND ? "There's no road close to that place." : RoutingOptions.hasAnyOptions(how) ? "No way there with what you're avoiding. Change that in Options." : "Couldn't find a way there" + (how == Router.Vehicle ? "." : " like that. Try driving.");
        }
        @Override String[] soft() {
            boolean ok = RoutingController.get().isBuilt() && started; return new String[]{ok ? "Steps" : "", missing.length > 0 ? missing.length == 1 ? "Get map" : "Get maps" : ok ? from == null ? "Start" : "Practise" : "", "Options"};
        }
        @Override void key(int k) {
            boolean ok = RoutingController.get().isBuilt() && started;
            if (k == LEFT || k == RIGHT || k >= 1 && k <= 3) { how = Router.values()[k <= 3 ? k - 1 : (how.ordinal() + (k == LEFT ? 2 : 1)) % 3]; App.me.prefs.edit().putInt("how", how.ordinal()).apply(); again(); }
            else if (k == OK || k == SOFT + 1) { if (missing.length > 0) { String[] m = missing; Maps.get(a, m); } else if (ok) a.go(from != null); }
            else if (k == SOFT && ok) a.push(new Steps(a)); else if (k == SOFT + 2) a.push(new Choices(a, this)); else if (k == STAR) app.organicmaps.sdk.Map.zoomOut(); else if (k == POUND) app.organicmaps.sdk.Map.zoomIn();
            else if (k == BACK) { RoutingController.get().cancel(); a.pop(); }
        }
        @Override void draw(G g) {
            Look l = g.look; g.panel(0, -12, 240, 46, 14, l.surface); String[] n = {"Drive", "Walk", "Bike"}; float w = 76;
            for (int i = 0; i < 3; i++) { boolean on = how.ordinal() == i; float x = 4 + i * (w + 2); if (on) g.round(x, 4, w, 26, 13, l.pick); g.text("" + (i + 1), x + 12, 21, 11, false, on ? l.onPick : l.soft, G.CENTER); g.text(n[i], x + w / 2 + 5, 22, 15, on, on ? l.onPick : l.text, G.CENTER); }
            float y = g.H - G.BAR - bottom(); g.panel(0, y, 240, bottom() + 20, 16, l.card); RoutingController rc = RoutingController.get(); RoutingInfo i = rc.getCachedRoutingInfo();
            if (!trouble.isEmpty()) { g.text(g.fit("To " + to.name, 216, 13, false), 12, y + 20, 13, false, l.soft, G.LEFT); g.para(trouble, 12, y + 24, 216, 15, true, l.text, G.LEFT, 3); return; }
            if (!started) { g.text("Finding where you are\u2026", 12, y + 26, 17, true, l.text, G.LEFT); g.para(a.granted() ? "Quicker outside or by a window. Or pick where to start in Options." : "Atlas isn't allowed to see where the phone is. Press 0 on the map to change that.", 12, y + 32, 216, 13, false, l.soft, G.LEFT, 3); return; }
            if (!rc.isBuilt() || i == null) { g.text("Finding the best way\u2026", 12, y + 28, 17, true, l.text, G.LEFT); g.text(g.fit("To " + to.name, 216, 13.5f, false), 12, y + 50, 13.5f, false, l.soft, G.LEFT); return; }
            String t = Places.time(i.totalTimeInSeconds), at = "There by " + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(System.currentTimeMillis() + i.totalTimeInSeconds * 1000L));
            g.text(t, 12, y + 31, 25, true, l.primary, G.LEFT); g.text(i.distToTarget.toString(a), 228, y + 29, 17, true, l.text, G.RIGHT); g.text(g.fit("To " + to.name, 216, 14, false), 12, y + 52, 14, false, l.text, G.LEFT);
            g.text(g.fit(at + (from == null ? "" : ", starting from " + from.name), 216, 13, false), 12, y + 71, 13, false, l.soft, G.LEFT);
        }
        void startAt(Places.Place p) { from = p; again(); }
    }
    /** What to avoid, and where to start. */
    static final class Choices extends Page.Listing {
        private final Route r0; private boolean changed;
        Choices(MainActivity a, Route r) { super(a, "Options"); r0 = r; }
        @Override void fill(List<Row> r) {
            r.add(new Row("Start somewhere else").sub(r0.from == null ? "Now: where you are" : "Now: " + r0.from.name).does(() -> { a.picker = o -> { Places.Place p = Places.of(o); while (a.top() != r0 && a.pages.size() > 1) { Page t = a.top(); a.pages.remove(t); t.gone(); } r0.startAt(p); a.push(new Page.Ask(a, "Starting from", p.name + "\n\nThis is for looking ahead, or for a practice drive that shows how directions work.", "OK", null)); }; a.push(new Search(a, "")); }));
            if (r0.from != null) r.add(new Row("Start where I am").does(() -> { r0.from = null; changed = true; a.pop(); }));
            RoadType[] t = {RoadType.Toll, RoadType.Motorway, RoadType.Ferry, RoadType.Dirty}; String[] n = {"Avoid tolls", "Avoid highways", "Avoid ferries", "Avoid gravel roads"};
            for (int i = 0; i < t.length; i++) { RoadType y = t[i]; boolean on = RoutingOptions.hasOption(y, r0.how); r.add(new Row(n[i]).value(on ? "Yes" : "No").does(() -> { if (on) RoutingOptions.removeOption(y, r0.how); else RoutingOptions.addOption(y, r0.how); changed = true; refresh(); })); }
        }
        @Override void gone() { if (changed && !a.pages.contains(this)) a.later.post(r0::again); else if (changed) a.later.post(r0::again); changed = false; }
    }
    static final class Steps extends Page.Listing {
        private int[] icons = {}; Steps(MainActivity a) { super(a, "Steps"); numbers = false; }
        @Override String[] soft() { return new String[]{"", "See on map", ""}; }
        @Override void fill(List<Row> r) {
            RoutePlan p = Framework.nativeGetRoutePlan(Locale.getDefault().getLanguage()); if (p == null) return; RoutingInfo now = RoutingController.get().isNavigating() ? RoutingController.get().getCachedRoutingInfo() : null; List<Integer> ic = new ArrayList<>();
            for (RouteStepInfo s : p.steps) { if (now != null && now.currentStep != null && s.sequence < now.currentStep) continue; String t = s.textualInstruction == null || s.textualInstruction.isEmpty() ? s.toFormattedRoadName : s.textualInstruction; ic.add(s.getTurnDrawableRes());
                r.add(new Row(t).value(s.formattedDistance == null ? "" : s.formattedDistance.toString(a)).does(() -> { Framework.nativePreviewTurn(s.index); a.pop(); })); }
            icons = new int[ic.size()]; for (int i = 0; i < icons.length; i++) icons[i] = ic.get(i);
        }
        private G m; @Override void draw(G g) { m = g; super.draw(g); }
        @Override float h(Row r) { return m == null ? 46 : 27 + 18 * m.wrap(r.label, 190, 14.5f, false, 3).size(); }
        @Override void row(G g, Row r, float y, float h, boolean on, int n) {
            Look l = g.look; g.round(4, y + 1, 231, h - 2, on ? 13 : 8, on ? l.pick : l.card); int c = on ? l.onPick : l.text, i = rows.indexOf(r); if (i < icons.length) g.icon(icons[i], 9, y + 8, 22, on ? l.onPick : l.primary);
            float z = g.para(r.label, 38, y + 3, 190, 14.5f, false, c, G.LEFT, 3); g.text(r.value, 38, z + 16, 12.5f, true, on ? l.onPick : l.primary, G.LEFT);
        }
    }

    // ------------------------------------------------------------------------------------------------ directions: on the way
    static final class Nav extends Page {
        final Places.Place to; private final boolean practice;
        Nav(MainActivity a, Places.Place to, boolean p) { super(a); this.to = to; practice = p; a.moved = false; }
        @Override boolean map() { return true; }
        @Override float top() { return 74; }
        @Override float bottom() { return 42; }
        @Override String[] soft() { return new String[]{"Steps", a.moved ? "Back to me" : TtsPlayer.isEnabled() ? "Mute" : "Unmute", "Stop"}; }
        @Override void key(int k) {
            if (k == SOFT) a.push(new Steps(a)); else if (k == SOFT + 2 || k == BACK) a.push(new Page.Ask(a, "Stop directions?", "You can pick the place again under Recent.", "Stop", a::stopRoute, "Keep going", () -> { }));
            else if (k == OK || k == SOFT + 1) { if (a.moved) { a.moved = false; Framework.nativeClearPreviewedTurn(); a.follow(); } else { if (!TtsPlayer.isReady()) a.say("This phone has no voice set up. Look in the phone's settings for text-to-speech."); else TtsPlayer.setEnabled(!TtsPlayer.isEnabled()); a.redraw(); } }
            else if (k == 0) { a.moved = false; Framework.nativeClearPreviewedTurn(); a.follow(); } else if (k == STAR) app.organicmaps.sdk.Map.zoomOut(); else if (k == POUND) app.organicmaps.sdk.Map.zoomIn();
        }
        @Override void shown() { if (Framework.nativeIsPreviewingTurn()) a.moved = true; }
        @Override void draw(G g) {
            Look l = g.look; RoutingInfo i = RoutingController.get().getCachedRoutingInfo(); g.panel(4, 4, 232, 70, 15, l.primary); int on = l.onPrimary;
            if (i == null) { g.text("Getting started\u2026", 120, 45, 17, true, on, G.CENTER); return; }
            boolean walk = RoutingController.get().getLastRouterType() == Router.Pedestrian, off = i.routingSessionState == RoutingInfo.RoutingSessionState.RouteRebuilding || i.routingSessionState == RoutingInfo.RoutingSessionState.RouteNeedsRebuild;
            if (off) { g.text("Finding a new way\u2026", 120, 45, 18, true, on, G.CENTER); }
            else if (i.distToTurn == null || !i.distToTurn.isValid()) { g.text(practice ? "Getting started\u2026" : "Waiting for GPS\u2026", 120, 45, 18, true, on, G.CENTER); }
            else {
                g.icon(walk ? i.pedestrianTurnDirection.getTurnRes() : i.carDirection.getTurnRes(), 10, 12, 44, on); if (CarDirection.isRoundAbout(i.carDirection) && i.exitNum > 0) g.text("" + i.exitNum, 32, 39, 13, true, on, G.CENTER);
                g.text(i.distToTurn.toString(a), 62, 35, 25, true, on, G.LEFT); String n = Places.road(i.getNextRoadName()); if (n.isEmpty()) n = i.carDirection == CarDirection.REACHED_YOUR_DESTINATION && to != null ? to.name : "";
                int then = walk || !i.nextCarDirection.containsNextTurn() ? 0 : i.nextCarDirection.getTurnRes(); if (then != 0) { g.text("then", 186, 28, 12, false, on, G.CENTER); g.icon(then, 201, 10, 26, on); }
                List<String> w = g.wrap(n, 168, 15, true, 2); if (w.size() == 1) g.text(g.fit(w.get(0), 168, 16, true), 62, 58, 16, true, on, G.LEFT); else { g.text(w.get(0), 62, 52, 13.5f, true, on, G.LEFT); g.text(g.fit(w.get(1), 168, 13.5f, true), 62, 67, 13.5f, true, on, G.LEFT); }
            }
            float y = g.H - G.BAR - bottom(); g.panel(0, y, 240, bottom() + 20, 14, l.card); g.text(Places.time(i.totalTimeInSeconds), 12, y + 20, 17, true, l.text, G.LEFT); g.text(i.distToTarget.toString(a), 228, y + 20, 15, true, l.text, G.RIGHT);
            g.text("There by " + DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(System.currentTimeMillis() + i.totalTimeInSeconds * 1000L)), 12, y + 36, 12.5f, false, l.soft, G.LEFT); if (practice) g.text("Practice drive", 228, y + 36, 12.5f, true, l.primary, G.RIGHT);
            if (i.speedLimitMps > 0) { int v = (int) Math.round(i.speedLimitMps * (UnitLocale.getUnits() == UnitLocale.UNITS_FOOT ? 2.23694 : 3.6)); g.round(8, 84, 30, 36, 5, 0xFFFFFFFF); g.text("MAX", 23, 95, 8, true, 0xFF111111, G.CENTER); g.text("" + v, 23, 113, v > 99 ? 13.5f : 16, true, i.isSpeedCamLimitExceeded() ? 0xFFC62828 : 0xFF111111, G.CENTER); }
            if (a.moved) Map.cross(g, 120, (top() + g.H - G.BAR - bottom()) / 2);
        }
    }

    // ------------------------------------------------------------------------------------------------ maps on the phone
    static final class Maps extends Page.Listing {
        private final String root; private List<CountryItem> items = new ArrayList<>();
        Maps(MainActivity a, String root) { super(a, root == null ? "My maps" : root.equals(CountryItem.getRootId()) ? "Get a map" : MapManager.nativeGetName(root)); this.root = root; }
        static boolean busy(int s) { return s == CountryItem.STATUS_PROGRESS || s == CountryItem.STATUS_APPLYING || s == CountryItem.STATUS_ENQUEUED; }
        static double[] where() { Location l = App.me.gps().getSavedLocation(); return l != null ? new double[]{l.getLatitude(), l.getLongitude()} : Framework.nativeGetScreenRectCenter(); }
        static void get(MainActivity a, String... ids) {
            long n = 0; for (String s : ids) { CountryItem i = CountryItem.fill(s); if (busy(i.status)) { a.push(new Maps(a, null)); return; } n += Math.max(0, i.totalSize - i.size); }
            long size = n; if (!ConnectionState.INSTANCE.isConnected()) { a.push(new Page.Ask(a, "No internet right now", "A map has to be downloaded once. After that it works without internet.", "OK", null)); return; }
            Runnable go = () -> { for (String s : ids) { if (!MapManager.nativeHasSpaceToDownloadCountry(s)) { a.push(new Page.Ask(a, "Not enough room", "This map needs " + Places.size(size) + " on the phone.", "OK", null)); return; } MapManager.startDownload(s); } a.awake2(); if (!(a.top() instanceof Maps)) a.push(new Maps(a, null)); else ((Maps) a.top()).refresh(); };
            if (ConnectionState.INSTANCE.isWifiConnected()) go.run(); else a.push(new Page.Ask(a, "Use mobile data?", "You're not on Wi-Fi. This is " + Places.size(size) + ".", "Download", () -> { MapManager.nativeEnableDownloadOn3g(); go.run(); }));
        }
        @Override String empty() { return "No maps on the phone yet."; }
        @Override void fill(List<Row> r) {
            items = new ArrayList<>(); if (!a.drawn) return; double[] c = where(); List<CountryItem> l = new ArrayList<>(), all = new ArrayList<>(); MapManager.nativeListItems(root, c[0], c[1], a.located(), root == null, l);
            if (root == null) { r.add(new Row("Get a map").sub("Download an area to use without internet").does(() -> a.push(new Maps(a, CountryItem.getRootId())))); items.add(null); UpdateInfo u = MapManager.nativeGetUpdateInfo(CountryItem.getRootId()); if (u != null && u.filesCount > 0) { r.add(new Row("Update " + (u.filesCount == 1 ? "1 map" : u.filesCount + " maps")).sub(Places.size(u.totalSize)).does(() -> MapManager.startUpdate(CountryItem.getRootId()))); items.add(null); } }
            for (CountryItem i : l) { if (i.id.startsWith("World")) continue; i.update(); all.add(i); } /* the overview comes with the app */ Collections.sort(all); int was = -1;
            for (CountryItem i : all) {
                if (root != null && root.equals(CountryItem.getRootId()) && i.category != was) { was = i.category; r.add(Row.head(was == CountryItem.CATEGORY_NEAR_ME ? "Near you" : was == CountryItem.CATEGORY_DOWNLOADED ? "On the phone" : "All countries")); items.add(null); }
                Row w = new Row(i.name); items.add(i); boolean group = i.isExpandable();
                if (busy(i.status)) { w.part = Math.max(0, Math.min(1, i.progress / 100)); w.value(i.status == CountryItem.STATUS_ENQUEUED ? "Waiting" : Math.round(i.progress) + "%"); } else if (i.status == CountryItem.STATUS_FAILED) w.value("Try again"); else if (group) w.value("\u203a"); else w.value(i.status == CountryItem.STATUS_DONE ? "\u2713 " + Places.size(i.totalSize) : i.status == CountryItem.STATUS_UPDATABLE ? "Update" : Places.size(i.totalSize));
                if (!group && i.directParentName != null && !i.directParentName.isEmpty() && !CountryItem.getRootId().equals(i.directParentName) && !CountryItem.getRootId().equals(i.directParentId) && i.directParentId != null && !i.directParentId.isEmpty() && (root == null || root.equals(CountryItem.getRootId()))) w.sub(i.directParentName); else if (group && i.childCount > 0) w.sub(i.childCount + " of " + i.totalChildCount + " parts on the phone");
                r.add(w.does(() -> act(i)));
            }
        }
        /** Left and Right go a letter at a time, since there are over 200 countries. */
        private void letter(int d) {
            int n = rows.size(), j = sel; char c = first(j);
            do j += d; while (j >= 0 && j < n && (rows.get(j).act == null || items.get(j) == null || items.get(j).category == CountryItem.CATEGORY_NEAR_ME || first(j) == c));
            if (d < 0 && j >= 0) { char e = first(j); while (j > 0 && rows.get(j - 1).act != null && first(j - 1) == e) j--; } if (j >= 0 && j < n) { sel = j; a.redraw(); }
        }
        private char first(int j) { return j < 0 || j >= rows.size() || rows.get(j).label.isEmpty() ? ' ' : Character.toUpperCase(rows.get(j).label.charAt(0)); }
        @Override float top0(G g) { float y = super.top0(g); if (root != null && rows.size() > 30) g.text("\u25c2 \u25b8 next letter", 228, 20.5f, 11.5f, false, g.look.soft, G.RIGHT); return y; }
        private CountryItem at() { return sel >= 0 && sel < items.size() ? items.get(sel) : null; }
        private void act(CountryItem i) {
            if (i.isExpandable()) a.push(new Maps(a, i.id)); else if (busy(i.status)) a.push(new Page.Ask(a, "Stop this download?", i.name, "Stop", () -> MapManager.nativeCancel(i.id)));
            else if (i.status == CountryItem.STATUS_DONE) { MapManager.nativeListItems(null, 0, 0, false, true, new ArrayList<>()); a.home(); Framework.nativeStopLocationFollow(); a.moved = true; Framework.nativeShowCountry(i.id, false); a.later.postDelayed(a::redraw, 900); }
            else if (i.status == CountryItem.STATUS_UPDATABLE) MapManager.startUpdate(i.id); else if (i.status == CountryItem.STATUS_FAILED) { MapManager.retryDownload(i.id); refresh(); } else get(a, i.id);
        }
        @Override String[] soft() { CountryItem i = at(); boolean here = i != null && !i.isExpandable() && (i.status == CountryItem.STATUS_DONE || i.status == CountryItem.STATUS_UPDATABLE); String ok = i == null ? "Open" : i.isExpandable() ? "Open" : busy(i.status) ? "Stop" : here ? i.status == CountryItem.STATUS_DONE ? "See it" : "Update" : "Download"; return new String[]{"", row() == null ? "" : ok, here ? "Remove" : i != null && !i.isExpandable() && i.status == CountryItem.STATUS_FAILED ? "Forget" : ""}; }
        @Override void key(int k) { CountryItem i = at(); if ((k == LEFT || k == RIGHT) && root != null) { letter(k == RIGHT ? 1 : -1); return; } if (k == SOFT + 2) { if (soft()[2].equals("Forget")) { MapManager.nativeCancel(i.id); refresh(); } else if (!soft()[2].isEmpty()) a.push(new Page.Ask(a, "Remove this map?", i.name + "\n\nIt frees " + Places.size(i.totalSize) + ". You can download it again.", "Remove", () -> { MapManager.nativeDelete(i.id); refresh(); })); } else super.key(k); }
    }

    // ------------------------------------------------------------------------------------------------ GPS
    static final class Gps extends Page {
        private LocationManager m; private int seen, used; private float best; private long since; private int first = -1;
        private final GnssStatus.Callback cb = new GnssStatus.Callback() {
            @Override public void onSatelliteStatusChanged(GnssStatus s) { seen = s.getSatelliteCount(); used = 0; best = 0; for (int i = 0; i < seen; i++) { if (s.usedInFix(i)) used++; best = Math.max(best, s.getCn0DbHz(i)); } a.redraw(); }
            @Override public void onFirstFix(int ms) { first = ms; a.redraw(); }
        };
        Gps(MainActivity a) { super(a); }
        @Override void shown() { if (m != null || !a.granted()) return; since = System.currentTimeMillis(); m = (LocationManager) a.getSystemService(Context.LOCATION_SERVICE); try { m.registerGnssStatusCallback(cb, a.later); } catch (SecurityException e) { m = null; } a.gpsOn(); }
        @Override void gone() { if (m != null) m.unregisterGnssStatusCallback(cb); m = null; }
        @Override String[] soft() { return new String[]{"", a.granted() ? LocationUtils.areLocationServicesTurnedOn(a) ? "Show me" : "Turn on" : "Allow", ""}; }
        @Override void key(int k) { if (k == OK || k == SOFT + 1) { if (!a.granted()) a.ask(); else if (!LocationUtils.areLocationServicesTurnedOn(a)) a.follow(); else { a.home(); a.moved = false; a.follow(); } } else super.key(k); }
        private float line(G g, float y, String n, String v) { g.round(4, y, 232, 28, 8, g.look.card); g.text(n, 13, y + 19, 14, false, g.look.soft, G.LEFT); g.text(v, 227, y + 19, 14.5f, true, g.look.text, G.RIGHT); return y + 30; }
        @Override void draw(G g) {
            Look l = g.look; g.rect(0, 0, G.W, g.H, l.surface); g.text("GPS check", 12, 21, 17, true, l.text, G.LEFT); Location p = App.me.gps().getSavedLocation(); boolean on = a.granted() && LocationUtils.areLocationServicesTurnedOn(a);
            String big = !a.granted() ? "Not allowed" : !on ? "Location is off" : p == null ? "Looking for you\u2026" : p.getAccuracy() <= 15 ? "Working well" : p.getAccuracy() <= 50 ? "Working" : "Only a rough idea";
            float y = g.para(big, 12, 32, 216, 21, true, l.primary, G.LEFT, 2) + 12;
            y = line(g, y, "Satellites in view", "" + seen); y = line(g, y, "Satellites used", "" + used); y = line(g, y, "Strongest signal", best == 0 ? "\u2013" : Math.round(best) + " dB"); y = line(g, y, "Accurate to", p == null ? "\u2013" : Places.far(Math.max(10, p.getAccuracy())));
            y = line(g, y, "First position took", first < 0 ? "\u2013" : Math.round(first / 1000f) + " s"); y = line(g, y, "Comes from", p == null || p.getProvider() == null ? "\u2013" : p.getProvider()); if (p != null) y = line(g, y, "Speed", UnitLocale.getUnits() == UnitLocale.UNITS_FOOT ? Math.round(p.getSpeed() * 2.23694) + " mph" : Math.round(p.getSpeed() * 3.6) + " km/h");
            g.para(used < 4 ? "GPS needs at least 4 satellites. Stand outside with the flip open and the sky in view. The first time can take a few minutes." : "You can go back to the map.", 12, y + 4, 216, 13, false, l.soft, G.LEFT, 5);
        }
    }

    // ------------------------------------------------------------------------------------------------ settings
    static final class Settings extends Page.Listing {
        Settings(MainActivity a) { super(a, "Settings"); }
        private void put(String k, int v) { App.me.prefs.edit().putInt(k, v).apply(); a.theme(); refresh(); }
        @Override void fill(List<Row> r) {
            int t = App.me.prefs.getInt("theme", 2), h = App.me.prefs.getInt("hue", 0); boolean miles = UnitLocale.getUnits() == UnitLocale.UNITS_FOOT, say = TtsPlayer.isEnabled(), ready = TtsPlayer.isReady(), road = Config.TTS.getAnnounceStreets();
            r.add(new Row("Distances in").value(miles ? "Miles" : "Kilometres").does(() -> { UnitLocale.setUnits(miles ? UnitLocale.UNITS_METRIC : UnitLocale.UNITS_FOOT); refresh(); }));
            r.add(new Row("Spoken directions").value(!ready ? "No voice" : say ? "On" : "Off").does(() -> { if (!ready) a.say("This phone has no voice set up. Look in the phone's settings for text-to-speech."); else { TtsPlayer.setEnabled(!say); if (!say) TtsPlayer.INSTANCE.speak("Spoken directions are on"); } refresh(); }));
            r.add(new Row("Say street names").value(road ? "Yes" : "No").does(() -> { Config.TTS.setAnnounceStreets(!road); refresh(); }));
            r.add(new Row("Look").value(new String[]{"Light", "Dark", "Dark at night"}[t]).does(() -> put("theme", (t + 1) % 3))); r.add(new Row("Map colours").value(MapLook.NAMES[MapLook.chosen()]).does(() -> { App.me.prefs.edit().putInt("map", (MapLook.chosen() + 1) % MapLook.NAMES.length).apply(); MapLook.prepare(); a.theme(); refresh(); })); r.add(new Row("Menu colour").value(Look.HUES[h]).does(() -> put("hue", (h + 1) % Look.HUES.length)));
            r.add(new Row("Set home").sub(name("home")).does(() -> Menu.set(a, "home"))); r.add(new Row("Set work").sub(name("work")).does(() -> Menu.set(a, "work")));
            r.add(new Row("Set up soft keys").does(() -> a.push(new Teach(a)))); r.add(new Row("Keys").does(() -> a.push(new Page.Ask(a, "Keys on the map", "Arrows move the map\n# closer, * further away\n0 where you are\nOK what's at the cross\n1 to 9 same as in the menu", "OK", null))));
            r.add(new Row("About").does(() -> a.push(new Page.Ask(a, "Atlas " + BuildConfig.VERSION_NAME, "Part of T9Tools by riddlesdumbapps.\n\nMap data \u00a9 OpenStreetMap contributors.\nBuilt on the open source CoMaps engine (Apache 2.0). Not made or checked by the CoMaps team.", "OK", null))));
        }
        private String name(String k) { Places.Place p = Places.one(k); return p == null ? "Not set yet" : p.name; }
        @Override String[] soft() { return new String[]{"", "Change", ""}; }
    }
    static final class Teach extends Page {
        private int step; private final int[] got = new int[3]; Teach(MainActivity a) { super(a); }
        @Override String[] soft() { return new String[]{"", "", ""}; }
        void teach(int c) { for (int i = 0; i < step; i++) if (got[i] == c) return; next(c); }
        private void next(int c) { got[step++] = c; if (step < 3) { a.redraw(); return; } for (int i = 0; i < 3; i++) { a.keys.learned[i] = got[i]; App.me.prefs.edit().putInt("soft" + i, got[i]).apply(); } a.pop(); a.say("Soft keys are set"); }
        @Override void key(int k) { if (k == OK) next(0); else super.key(k); }
        @Override void draw(G g) { Look l = g.look; g.rect(0, 0, G.W, g.H, l.surface); g.text("Soft keys", 12, 21, 17, true, l.text, G.LEFT); float y = g.para("Press the " + new String[]{"left", "middle", "right"}[Math.min(2, step)] + " key under the screen", 120, 60, 200, 18, true, l.text, G.CENTER, 3) + 24; for (int i = 0; i < 3; i++) g.round(28 + i * 64, y, 56, 28, 14, i == step ? l.primary : i < step ? l.good : l.card); g.para("No key there? OK skips it.\nBack leaves things as they are.", 120, y + 44, 200, 13.5f, false, l.soft, G.CENTER, 4); }
    }

    // ------------------------------------------------------------------------------------------------ the first time
    static final class Welcome extends Page {
        private int step; private String note = ""; private int total, done; Welcome(MainActivity a) { super(a); }
        @Override String[] soft() { return step == 0 ? new String[]{"", "Start", ""} : step == 1 ? new String[]{"", total > 0 && done > 0 && note.isEmpty() ? "" : "Download", "Later"} : new String[]{"", "Pick a map", "Later"}; }
        @Override void key(int k) {
            if (k == BACK || k == SOFT + 2 && step > 0) { end(false); return; } if (k != OK && k != SOFT + 1) return;
            if (step == 0) { if (!a.granted()) a.ask(); int n = DownloadResourcesLegacyActivity.nativeGetBytesToDownload(); total = Math.max(0, n); step = total > 0 ? 1 : 2; a.redraw(); } else if (step == 1) { if (done == 0 || !note.isEmpty()) world(); } else end(true);
        }
        private void end(boolean maps) { App.me.prefs.edit().putBoolean("met", true).apply(); a.pop(); a.follow(); if (maps) a.push(new Maps(a, CountryItem.getRootId())); }
        private int sofar; private void world() {
            if (!ConnectionState.INSTANCE.isConnected()) { note = "There's no internet right now."; a.redraw(); return; } note = ""; done = Math.max(1, sofar);
            int r = DownloadResourcesLegacyActivity.nativeStartNextFileDownload(new DownloadResourcesLegacyActivity.Listener() {
                @Override public void onProgress(int b) { a.runOnUiThread(() -> { done = sofar + b; a.redraw(); }); }
                @Override public void onFinish(int e) { a.runOnUiThread(() -> { if (e == DownloadResourcesLegacyActivity.ERR_DOWNLOAD_SUCCESS) { sofar = done; world(); } else { note = e == DownloadResourcesLegacyActivity.ERR_NOT_ENOUGH_FREE_SPACE ? "The phone's storage is too full." : "That didn't finish. Try again in a moment."; a.redraw(); } }); }
            });
            if (r == DownloadResourcesLegacyActivity.ERR_NO_MORE_FILES) { Framework.nativeReloadWorldMaps(); step = 2; a.redraw(); } else if (r != DownloadResourcesLegacyActivity.ERR_FILE_IN_PROGRESS && r != DownloadResourcesLegacyActivity.ERR_DOWNLOAD_SUCCESS) { note = "That didn't start. Try again in a moment."; a.redraw(); }
        }
        @Override void draw(G g) {
            Look l = g.look; g.rect(0, 0, G.W, g.H, l.surface); float cy = 82; g.round(78, cy - 40, 84, 80, 24, l.tonal); g.dot(120, cy - 9, 17, l.primary); android.graphics.Path p = new android.graphics.Path(); p.moveTo(104.5f, cy - 2); p.lineTo(135.5f, cy - 2); p.lineTo(120, cy + 24); p.close(); android.graphics.Paint q = new android.graphics.Paint(1); q.setColor(l.primary); g.c.drawPath(p, q); g.dot(120, cy - 9, 6.5f, l.tonal);
            String[] t = {"Maps that work without internet", "First, the whole world", "Now your own area"}; String[] b = {"Download your area once. Searching and directions then work anywhere, and nothing you look up leaves the phone.", "An overview with countries and big cities, " + Places.size(Math.max(1, total)) + ". Wi-Fi is best.", "Streets, shops and directions come from the map of your area. Pick the one near you."};
            float y = g.para(t[step], 120, 138, 210, 19, true, l.text, G.CENTER, 3); y = g.para(b[step], 120, y + 10, 208, 14.5f, false, l.soft, G.CENTER, 8);
            if (step == 1 && done > 0) { g.round(24, y + 18, 192, 6, 3, l.track); g.round(24, y + 18, Math.max(6, 192f * Math.min(done, total) / Math.max(1, total)), 6, 3, l.primary); } if (!note.isEmpty()) g.para(note, 120, y + 30, 208, 14, true, l.onAlert, G.CENTER, 3);
        }
    }
}
