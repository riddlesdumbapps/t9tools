package com.t9tools.launchpad;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything the user has configured. */
final class Store {
    static final class Folder {
        String id, name;
        boolean list;
        final List<Slot> items = new ArrayList<>();
        private String from;                       // what it was read from
    }

    final SharedPreferences p;
    Store(Context c) { p = c.getSharedPreferences("launchpad", Context.MODE_PRIVATE); }

    // --- tiles 1-9, number keys (0-9, * = 10, # = 11) and softkeys
    Slot tile(int i) { return Slot.parse(p.getString("tile" + i, "")); }
    void tile(int i, Slot s) { put("tile" + i, s == null ? "" : s.toString()); }

    /** What holding a key does, or null if the user has not chosen anything. */
    Slot key(int k) { return Slot.parse(p.getString("key" + k, "")); }
    void key(int k, Slot s) { put("key" + k, s == null ? "" : s.toString()); }
    /** As {@link #key}, but unset keys 1-9 use the tile in the same position, and # opens the launcher's settings. */
    Slot keyOrDefault(int k) {
        Slot s = key(k);
        if (s != null) return s;
        return k >= 1 && k <= 9 ? tile(k - 1) : k == 11 ? Slot.action("launchpad") : null;
    }

    Slot soft(int slot) {
        String def = slot == SoftKeys.LEFT ? "act|notes|" : slot == SoftKeys.RIGHT ? "act|apps|" : "";
        return Slot.parse(p.getString("soft" + slot, def));
    }
    void soft(int slot, Slot s) { put("soft" + slot, s == null ? "" : s.toString()); }
    /** Sets a softkey. If another one already does this, the two trade places. Returns the other one, or -1. */
    int softOrSwap(int slot, Slot s) {
        Slot before = soft(slot);
        soft(slot, s);
        if (s != null && !s.equals(before)) for (int i = 0; i < 3; i++)
            if (i != slot && s.equals(soft(i))) { soft(i, before); return i; }
        return -1;
    }
    int softCode(int slot) { return p.getInt("softcode" + slot, 0); }
    void softCode(int slot, int code) { p.edit().putInt("softcode" + slot, code).apply(); }

    // --- folders
    Folder folder(String id) {
        String s = p.getString("folder_" + id, null);
        if (s == null) return null;
        try {
            JSONObject o = new JSONObject(s);
            Folder f = new Folder();
            f.id = id;
            f.name = o.optString("name", "Folder");
            f.list = o.optBoolean("list");
            JSONArray a = o.getJSONArray("items");
            for (int i = 0; i < a.length(); i++) { Slot x = Slot.parse(a.getString(i)); if (x != null) f.items.add(x); }
            return f;
        } catch (JSONException e) { return null; }
    }
    private final java.util.Map<String, Folder> known = new java.util.HashMap<>();
    /** As {@link #folder}, for drawing: read once until it is saved again. Not to be changed, as it is shared. */
    Folder look(String id) {
        String s = p.getString("folder_" + id, null);
        Folder f = known.get(id);
        if (f != null && f.from.equals(s)) return f;
        f = folder(id);
        if (f == null) { known.remove(id); return null; }
        f.from = s;
        known.put(id, f);
        return f;
    }
    void save(Folder f) {
        try {
            JSONArray a = new JSONArray();
            for (Slot s : f.items) a.put(s.toString());
            put("folder_" + f.id, new JSONObject().put("name", f.name).put("list", f.list).put("items", a).toString());
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }
    Folder newFolder(String name) {
        int n = p.getInt("folders", 0) + 1;
        p.edit().putInt("folders", n).apply();
        Folder f = new Folder();
        f.id = String.valueOf(n);
        f.name = name;
        save(f);
        return f;
    }
    List<Folder> folders() {
        List<Folder> out = new ArrayList<>();
        for (int i = 1; i <= p.getInt("folders", 0); i++) { Folder f = folder(String.valueOf(i)); if (f != null) out.add(f); }
        return out;
    }
    /** Deletes the folder and clears every tile, key and softkey that pointed at it. */
    void deleteFolder(String id) {
        Slot s = Slot.folder(id);
        for (int i = 0; i < 9; i++) if (s.equals(tile(i))) tile(i, null);
        for (int i = 0; i < 12; i++) if (s.equals(key(i))) key(i, null);
        for (int i = 0; i < 3; i++) if (s.equals(soft(i))) soft(i, null);
        p.edit().remove("folder_" + id).apply();
    }

    // --- quick settings page: what it shows, in order. Built-in rows by name, added ones as slots.
    /** Brightness first: phones like the X320 have no light sensor, so it is what people come here to change. */
    static final String[] QUICK = { "brightness", "flash", "sound", "ringvol", "mediavol", "dnd", "wifi", "bluetooth", "data", "airplane", "location", "saver", "settings" };
    List<String> quick() {
        String s = p.getString("quicklist", null);
        if (s == null) return new ArrayList<>(java.util.Arrays.asList(QUICK));
        List<String> out = new ArrayList<>();
        for (String x : s.split("\n")) if (!x.isEmpty()) out.add(x);
        return out;
    }
    /** Null goes back to the default. */
    void quick(List<String> l) { if (l == null) p.edit().remove("quicklist").apply(); else put("quicklist", String.join("\n", l)); }

    // --- settings
    String theme() { return p.getString("theme", Theme.MINIMAL); }
    String get(String k, String def) { return p.getString(k, def); }
    boolean flag(String k) { return p.getBoolean(k, false); }
    void flag(String k, boolean v) { p.edit().putBoolean(k, v).apply(); }
    void put(String k, String v) { p.edit().putString(k, v).apply(); }
    int holdMs() { return Integer.parseInt(get("hold", "500")); }

    Set<String> hidden() { return new HashSet<>(p.getStringSet("hidden", new HashSet<>())); }
    void hide(String component, boolean hide) {
        Set<String> h = hidden();
        if (hide) h.add(component); else h.remove(component);
        p.edit().putStringSet("hidden", h).apply();
    }
}
