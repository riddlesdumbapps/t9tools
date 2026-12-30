package com.t9tools.launchpad;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything in {@link Store} as a small JSON file. Files go to Download/Launchpad, where they outlive the app. */
final class Backup {
    static final class Saved {
        final Uri uri; final String name; final long when;
        Saved(Uri uri, String name, long when) { this.uri = uri; this.name = name; this.when = when; }
    }
    static final class Bad extends Exception { Bad(String s) { super(s); } }
    private static final int VERSION = 1, LIMIT = 1 << 20;
    static final String FOLDER = "Download/Launchpad";
    private Backup() { }

    static String fileName() { return "Launchpad " + new SimpleDateFormat("yyyy-MM-dd HH.mm", Locale.US).format(new Date()) + ".json"; }

    // --- what a file holds
    /** About this phone rather than the setup: left out, and left alone when restoring. */
    private static boolean ours(String k) { return !k.startsWith("asked_") && !k.equals("pttcode") && !k.equals("setup") && !k.equals("filled") && !k.equals("layout2"); }

    static String write(Store s) {
        try {
            JSONObject set = new JSONObject();
            for (Map.Entry<String, ?> e : s.p.getAll().entrySet()) if (ours(e.getKey())) {
                Object v = e.getValue();
                set.put(e.getKey(), v instanceof Set ? new JSONArray((Set<?>) v) : v);
            }
            return new JSONObject().put("app", "Launchpad").put("version", VERSION).put("phone", Build.MODEL).put("settings", set).toString(1);
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    /** Replaces the whole setup. Nothing is touched unless the file is good; odd values in it are skipped. */
    static void read(Store s, String text) throws Bad {
        JSONObject o, set;
        try {
            o = new JSONObject(text);
            if (!"Launchpad".equals(o.optString("app"))) throw new Bad("That is not a Launchpad backup");
            set = o.getJSONObject("settings");
        } catch (JSONException e) { throw new Bad("That is not a Launchpad backup"); }
        if (o.optInt("version") > VERSION) throw new Bad("That backup is from a newer Launchpad. Update first.");
        boolean samePhone = Build.MODEL.equals(o.optString("phone"));

        SharedPreferences.Editor e = s.p.edit();
        for (String k : s.p.getAll().keySet()) if (ours(k) && (samePhone || !k.startsWith("softcode"))) e.remove(k);
        int folders = 0;
        for (java.util.Iterator<String> i = set.keys(); i.hasNext(); ) {
            String k = i.next();
            Object v = set.opt(k);
            if (k.startsWith("folder_")) try {
                int id = Integer.parseInt(k.substring(7));
                if (id < 1 || id >= 100000) continue;
                folders = Math.max(folders, id);
            } catch (NumberFormatException x) { continue; }
            if (!good(k, v)) continue;
            if (k.startsWith("softcode")) { if (samePhone) e.putInt(k, (Integer) v); }
            else if (k.equals("hidden")) {
                Set<String> h = new HashSet<>();
                JSONArray a = (JSONArray) v;
                for (int n = 0; n < a.length(); n++) h.add(a.optString(n));
                e.putStringSet(k, h);
            } else if (k.equals("folders")) folders = Math.max(folders, (Integer) v);
            else e.putString(k, (String) v);
        }
        e.putInt("folders", folders).putBoolean("filled", true).putBoolean("layout2", true);
        if (!e.commit()) throw new Bad("Couldn't save the settings");
    }
    /** The settings with fixed choices, and what each may be. */
    private static final String[][] CHOICES = {
        { "text", "1", "1.15" }, { "icons", "simple", "own" }, { "modicons", "simple", "own" }, { "clock", "auto", "12", "24" }, { "softbar", "own", "phone" },
        { "digits", "pad", "dialer", "tile", "off" }, { "hold", "350", "500", "800" }, { "ptthold", "2000", "2500", "3000", "4000" }, { "modpaper", Paper.NONE, Paper.PHONE, Paper.OWN }, { "modblur", "0", "1", "2" },
        { "modblurring", "0", "10", "20", "30", "40", "50", "60", "70", "80", "90", "100" },
        { "modglass", "0", "10", "20", "30", "40", "50", "60", "70", "80", "90", "100" }, { "modlight", "auto", "light", "dark" }, { "sounds", "off", "soft", "on" },
        { "appsview", "list", "grid" }, { "appslist", "small", "medium", "large", "huge" }, { "appsgrid", "small", "medium", "large", "huge" },
        { "modanim", "on", "none" }, { "appmotion", "phone", "zoom", "fade", "none" }, { "motquick", "shade", "zoom", "fade", "up", "slide", "none" }, { "motapps", "shade", "zoom", "fade", "up", "slide", "none" }, { "motnotes", "shade", "zoom", "fade", "up", "slide", "none" }, { "motother", "shade", "zoom", "fade", "up", "slide", "none" }, { "motfolder", "tile", "none" }, { "pcmotion", "on", "none" }, { "motionspeed", "fast", "normal", "slow" },
        { "quickview", "tiles", "list" }, { "modquick", "tiles", "list" }, { "quicktiles", "small", "medium", "large", "huge" }, { "quicktext", "small", "medium", "large", "huge" }, { "quickglass", "on", "off" }, { "folderglass", "on", "off" }, { "frost", "0", "10", "20", "30", "40", "50", "60", "70", "80", "90", "100" },
        { "frostblur", "0", "10", "20", "30", "40", "50", "60", "70", "80", "90", "100" },
        { "notetext", "on", "off" },
        { "glance", Glance.OFF, Glance.ALARM, Glance.EVENT, Glance.FIRST },
    };
    private static boolean good(String k, Object v) {
        if (k.equals("folders") || k.matches("softcode[0-2]")) return v instanceof Integer && (Integer) v >= 0 && (Integer) v < 100000;
        if (k.equals("hidden")) return v instanceof JSONArray;
        if (!(v instanceof String)) return false;
        for (String[] c : CHOICES) if (c[0].equals(k)) return Arrays.asList(c).indexOf(v) > 0;
        if (k.equals("modpic")) return v.equals("") || Arrays.asList(Paper.PICS).contains(v);
        if (k.equals("modcolor")) return Arrays.asList(Modern.COLORS).contains(v);
        if (k.equals("theme")) return Arrays.asList(Theme.ALL).contains(v);
        if (k.matches("tile[0-8]|key([0-9]|1[01])|soft[0-2]|ptt")) return ((String) v).isEmpty() || Slot.parse((String) v) != null;
        if (k.startsWith("folder_")) try { return new JSONObject((String) v).getJSONArray("items") != null; } catch (JSONException e) { return false; }
        return k.equals("quicklist");
    }

    // --- files
    static boolean canSave() { return Build.VERSION.SDK_INT >= 29; }
    /** Needs no permission: Android lets an app add its own files to Download. */
    static void save(Context c, Store s) throws IOException {
        ContentResolver r = c.getContentResolver();
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, fileName());
        v.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, FOLDER);
        Uri u;
        try { u = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v); }
        catch (RuntimeException e) { throw new IOException(e); }
        if (u == null) throw new IOException("no file");
        try { save(c, s, u); }
        catch (IOException e) { r.delete(u, null, null); throw e; }
    }
    static void save(Context c, Store s, Uri to) throws IOException {
        try (OutputStream o = c.getContentResolver().openOutputStream(to, "wt")) {
            if (o == null) throw new IOException("no file");
            o.write(write(s).getBytes(StandardCharsets.UTF_8));
        } catch (RuntimeException e) { throw new IOException(e); }
    }
    static String load(Context c, Uri from) throws IOException {
        try (InputStream in = c.getContentResolver().openInputStream(from)) {
            if (in == null) throw new FileNotFoundException();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) { b.write(buf, 0, n); if (b.size() > LIMIT) throw new IOException("too big"); }
            return new String(b.toByteArray(), StandardCharsets.UTF_8);
        } catch (RuntimeException e) { throw new IOException(e); }
    }
    /** Backups this installation made, newest first. After a reinstall Android hides older ones, but the file picker finds them. */
    static List<Saved> list(Context c) {
        List<Saved> out = new ArrayList<>();
        if (!canSave()) return out;
        String[] cols = { MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATE_MODIFIED };
        try (Cursor q = c.getContentResolver().query(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cols, MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?",
                new String[] { "Launchpad %.json" }, MediaStore.MediaColumns.DATE_MODIFIED + " DESC")) {
            while (q != null && q.moveToNext() && out.size() < 20)
                out.add(new Saved(android.content.ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, q.getLong(0)), q.getString(1), q.getLong(2) * 1000));
        } catch (RuntimeException e) { /* the file picker still works */ }
        return out;
    }

    // --- pages
    static ListScreen page(HomeActivity a) {
        return new ListScreen(a, "Backup and restore", l -> {
            l.intro = "Keeps your tiles, folders, keys and settings in a file.\n\nResetting the phone erases its files too, so copy the backup to a computer first.";
            l.add("Back up now", () -> a.saveBackup()).icon(R.drawable.ic_download).sub(canSave() ? "Saves to " + FOLDER : "Choose where to save it").tag("save");
            l.header("Restore");
            for (Saved x : list(a)) l.add(android.text.format.DateFormat.format(a.hours24() ? "EEE MMM d, HH:mm" : "EEE MMM d, h:mm a", new Date(x.when)).toString(), () -> ask(a, x.uri))
                .icon(R.drawable.ic_history).tag(x.uri);
            l.add("Choose a file", a::pickBackup).icon(R.drawable.ic_folder).sub("For a backup not listed here").tag("pick");
        });
    }
    static void ask(HomeActivity a, Uri from) {
        a.confirm("Restore this backup?", "It replaces your current tiles, folders, keys and settings.", "Restore", () -> {
            try {
                read(a.store, load(a, from));
                a.restored();
            } catch (Bad e) { a.pop(); a.toast(e.getMessage()); }
            catch (IOException e) { a.pop(); a.toast("Couldn't read that file"); }
        });
    }
}
