package com.t9tools.atlas;

import android.location.Location;
import app.organicmaps.sdk.bookmarks.data.FeatureId;
import app.organicmaps.sdk.bookmarks.data.MapObject;
import app.organicmaps.sdk.settings.UnitLocale;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Home, work, saved and recent places. They stay on the phone. */
final class Places {
    /** "[BC 99] [99] Howe Street" becomes "Howe Street", and "[BC 99] [99]" becomes "BC 99, 99". */
    static String road(String s) {
        if (s == null) return ""; String name = s.replaceAll("\\[[^\\]]*\\]", " ").replaceAll("^[\\s:;>]+", "").replaceAll("\\s+", " ").trim();
        return name.isEmpty() ? s.replaceAll("\\]\\s*\\[", ", ").replaceAll("[\\[\\]]", "").trim() : name;
    }

    static final class Place {
        String name, about; final double lat, lon;
        Place(String n, String b, double a, double o) { name = n; about = b == null ? "" : b; lat = a; lon = o; }
        MapObject object() { return MapObject.createMapObject(FeatureId.EMPTY, MapObject.SEARCH, name, about, lat, lon); }
        boolean same(Place p) { return p != null && Math.abs(lat - p.lat) < 1e-5 && Math.abs(lon - p.lon) < 1e-5; }
    }
    private static final int RECENT = 15;
    static Place of(MapObject o) {
        String n = o.getTitle(), s = o.getSubtitle(), ad = o.getAddress(); if (n.isEmpty()) n = ad.isEmpty() ? "Spot on the map" : ad;
        return new Place(n, !ad.isEmpty() && !ad.equals(n) ? ad : s, o.getLat(), o.getLon());
    }
    static List<Place> list(String key) {
        List<Place> l = new ArrayList<>();
        try { JSONArray a = new JSONArray(App.me.prefs.getString(key, "[]")); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); l.add(new Place(o.getString("n"), o.optString("s"), o.getDouble("a"), o.getDouble("o"))); } } catch (JSONException e) { /* an unreadable list counts as empty */ }
        return l;
    }
    private static void put(String key, List<Place> l) {
        JSONArray a = new JSONArray();
        try { for (Place p : l) a.put(new JSONObject().put("n", p.name).put("s", p.about).put("a", p.lat).put("o", p.lon)); } catch (JSONException e) { return; }
        App.me.prefs.edit().putString(key, a.toString()).apply();
    }
    static Place one(String key) { List<Place> l = list(key); return l.isEmpty() ? null : l.get(0); }
    static void setOne(String key, Place p) { List<Place> l = new ArrayList<>(); if (p != null) l.add(p); put(key, l); }
    static void used(Place p) { List<Place> l = list("recent"); l.removeIf(q -> q.same(p)); l.add(0, p); while (l.size() > RECENT) l.remove(l.size() - 1); put("recent", l); }
    static boolean saved(Place p) { for (Place q : list("saved")) if (q.same(p)) return true; return false; }
    static void save(Place p, boolean on) { List<Place> l = list("saved"); l.removeIf(q -> q.same(p)); if (on) l.add(0, p); put("saved", l); }
    static void clearRecent() { put("recent", new ArrayList<>()); }

    /** How far away a place is in a straight line, or nothing while the phone doesn't know where it is. */
    static String away(double lat, double lon) {
        Location me = App.me.gps().getSavedLocation(); if (me == null) return ""; float[] d = new float[1]; Location.distanceBetween(me.getLatitude(), me.getLongitude(), lat, lon, d); return far(d[0]);
    }
    static String far(double m) {
        if (UnitLocale.getUnits() == UnitLocale.UNITS_FOOT) { double mi = m / 1609.344; return mi < .1 ? Math.round(m / .3048 / 50) * 50 + " ft" : String.format(Locale.US, mi < 10 ? "%.1f mi" : "%.0f mi", mi); }
        return m < 1000 ? Math.round(m / 10) * 10 + " m" : String.format(Locale.US, m < 10000 ? "%.1f km" : "%.0f km", m / 1000);
    }
    static String time(int s) { int m = Math.max(1, Math.round(s / 60f)); return m < 60 ? m + " min" : m / 60 + " h" + (m % 60 == 0 ? "" : " " + m % 60 + " min"); }
    static String size(long b) { return b >= 1 << 30 ? String.format(Locale.US, "%.1f GB", b / 1073741824.0) : Math.max(1, Math.round(b / 1048576.0)) + " MB"; }
}
