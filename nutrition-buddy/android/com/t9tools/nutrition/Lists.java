package com.t9tools.nutrition;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** The food lists on the phone, their updates, and single online lookups. */
final class Lists {
    static final String[] FILE = {"ca.pack", "us.pack"}, ZIP = {"foods-CA.zip", "foods-US.zip"};
    static final String MANIFEST = "https://github.com/CodeJetNet/food-data/releases/latest/download/manifest.json";
    static final String AGENT = "NutritionBuddy/" + App.VERSION + " (Android; T9Tools by riddlesdumbapps)";
    interface Say { void say(String s); }
    private final Context c; final Pack[] packs = new Pack[2]; volatile boolean full;      // full: no room to unpack the American list
    Lists(Context c) { this.c = c; }

    private static Pack map(FileInputStream in, long at, long n) throws IOException { try { return new Pack(in.getChannel().map(FileChannel.MapMode.READ_ONLY, at, n)); } finally { in.close(); } }
    private Pack open(File f) { if (!f.exists()) return null; try { return map(new FileInputStream(f), 0, f.length()); } catch (Exception e) { f.delete(); return null; } }
    /** The Canadian list is read straight from the app. Quick, so it can run before the first screen. */
    void first() {
        try { AssetFileDescriptor a = c.getAssets().openFd(FILE[0]); packs[0] = map(a.createInputStream(), a.getStartOffset(), a.getLength()); } catch (Exception e) { /* handled as "setting up" */ }
        Pack p = open(new File(c.getFilesDir(), FILE[0])); if (p != null && (packs[0] == null || p.built > packs[0].built)) packs[0] = p;
        packs[1] = open(new File(c.getFilesDir(), FILE[1]));
    }
    /** The American list is squeezed inside the app and unpacked once. */
    void second() { synchronized (Lists.class) { unpack(); } }      // never two at once on the same file, when the app is closed and opened again quickly
    private void unpack() {
        try {
            DataInputStream d = new DataInputStream(c.getAssets().open(FILE[1])); int built; try { d.readInt(); d.readInt(); built = d.readInt(); } finally { d.close(); }
            if (packs[1] == null) packs[1] = open(new File(c.getFilesDir(), FILE[1])); if (packs[1] != null && packs[1].built >= built) return;
            if (c.getFilesDir().getUsableSpace() < 80000000L) { full = packs[1] == null; return; }
            File t = new File(c.getFilesDir(), "us.new"); InputStream in = c.getAssets().open(FILE[1]);
            try { copy(in, t, null, 0); } finally { in.close(); }
            swap(1, t);
        } catch (Exception e) { new File(c.getFilesDir(), "us.new").delete(); }
    }
    private void swap(int i, File t) throws IOException {
        if (open(t) == null) throw new IOException("bad list");
        File f = new File(c.getFilesDir(), FILE[i]);
        if (!t.renameTo(f)) throw new IOException("couldn't save");
        packs[i] = open(f);
    }
    private static void copy(InputStream in, File to, Say say, long total) throws IOException {
        OutputStream o = new FileOutputStream(to); byte[] b = new byte[1 << 16]; long got = 0; int n, shown = -1;
        try { while ((n = in.read(b)) > 0) { o.write(b, 0, n); got += n; if (got > 900000000L) throw new IOException("too big"); if (say != null && total > 0) { int p = (int) (got * 100 / total); if (p != shown) say.say("Downloading, " + p + "%"); shown = p; } } } finally { o.close(); }
    }
    private static HttpURLConnection get(String u) throws IOException {
        if (!u.startsWith("https://")) throw new IOException("not secure");
        HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection(); h.setConnectTimeout(12000); h.setReadTimeout(30000); h.setRequestProperty("User-Agent", AGENT); return h;
    }
    private static String text(HttpURLConnection h) throws IOException {
        InputStream in = h.getInputStream(); try { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; int n; while ((n = in.read(b)) > 0 && o.size() < 2000000) o.write(b, 0, n); return o.toString("UTF-8"); } finally { in.close(); h.disconnect(); }
    }

    /** Returns {title, message}. The old list stays in use until the new one is complete and checked. */
    String[] update(int i, Say say) {
        File dir = c.getCacheDir(), zip = new File(dir, "list.zip"), db = new File(dir, "list.db"), tmp = new File(dir, "list.txt"), out = new File(c.getFilesDir(), "list.new");
        synchronized (Lists.class) { try {
            say.say("Checking for a newer list");
            JSONObject m = new JSONObject(text(get(MANIFEST))); String day = m.getString("builtAt").substring(0, 10); int built = Data.parseDay(day);
            if (m.optInt("schemaVersion") != 1 || built == Integer.MIN_VALUE) return new String[]{"Update needed", "The food list has changed shape, so this app needs a newer version to read it. Your current list still works."};
            if (packs[i] != null && built <= packs[i].built) return new String[]{"You're up to date", "You already have the newest list, from " + Dates.md(packs[i].built) + "."};
            JSONObject f = null; JSONArray a = m.getJSONArray("files"); for (int k = 0; k < a.length(); k++) if (a.getJSONObject(k).getString("name").equals(ZIP[i])) f = a.getJSONObject(k);
            if (f == null || !f.getString("url").toLowerCase(Locale.US).startsWith("https://github.com/codejetnet/food-data/")) throw new IOException("no file");
            if (dir.getUsableSpace() < (i == 0 ? 120L : 600L) * 1000000) return new String[]{"Not enough room", "The update needs about " + (i == 0 ? 120 : 600) + " MB free while it works. Your current list still works."};
            HttpURLConnection h = get(f.getString("url")); InputStream in = h.getInputStream(); try { copy(in, zip, say, f.getLong("bytes")); } finally { in.close(); h.disconnect(); }
            say.say("Unpacking"); ZipInputStream z = new ZipInputStream(new BufferedInputStream(new FileInputStream(zip))); try { if (z.getNextEntry() == null) throw new IOException("empty"); copy(z, db, null, 0); } finally { z.close(); } zip.delete();
            if (!md5(db).equalsIgnoreCase(f.getString("md5"))) throw new IOException("damaged download");
            int n = convert(db, tmp, out, built, i == 0, say); if (n < (i == 0 ? 50000 : 300000)) throw new IOException("too short");
            swap(i, out); return new String[]{"Food list updated", String.format(Locale.US, "%,d foods, from %s.", n, Dates.md(built))};
        } catch (UnknownHostException e) { return new String[]{"No connection", "I couldn't get online. Your current list still works, so try again when you have Wi-Fi."};
        } catch (Exception e) { return new String[]{"That didn't work", "The update didn't finish. Your current list is untouched, so you can try again later."};
        } finally { zip.delete(); SQLiteDatabase.deleteDatabase(db); tmp.delete(); out.delete(); } }
    }
    private static String md5(File f) throws Exception { MessageDigest d = MessageDigest.getInstance("MD5"); InputStream in = new FileInputStream(f); byte[] b = new byte[1 << 16]; int n; try { while ((n = in.read(b)) > 0) d.update(b, 0, n); } finally { in.close(); } StringBuilder s = new StringBuilder(); for (byte x : d.digest()) s.append(String.format("%02x", x)); return s.toString(); }
    private static double d(Cursor q, int i) { return q.isNull(i) ? Double.NaN : q.getDouble(i); }
    private static String s(Cursor q, int i) { return q.isNull(i) ? "" : q.getString(i).replace('\t', ' ').replace('\n', ' ').replace('\r', ' '); }
    /** Same steps as desktop/dump.py and MakePack. */
    private static int convert(File db, File tmp, File out, int built, boolean generic, Say say) throws IOException {
        SQLiteDatabase q = SQLiteDatabase.openDatabase(db.getPath(), null, SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
        try {
            Map<Long, StringBuilder> por = new HashMap<Long, StringBuilder>(); Map<Long, Integer> many = new HashMap<Long, Integer>();
            if (generic) { Cursor p = q.rawQuery("select food_id,description,grams from portions where description<>'Quantity not specified' and grams>0", null); try { while (p.moveToNext()) { long id = p.getLong(0); Integer k = many.get(id); if (k != null && k >= 12) continue; many.put(id, k == null ? 1 : k + 1); StringBuilder b = por.get(id); if (b == null) por.put(id, b = new StringBuilder()); else b.append('|'); b.append(p.getFloat(2)).append('=').append(s(p, 1).replace('|', ' ')); } } finally { p.close(); } }
            Pack.Writer w = new Pack.Writer(tmp, generic ? 130000 : 860000); int n = 0; try {
            // read in steps along the barcode index, so the phone never sorts or holds the whole table
            String cols = "select id,barcode,name,brand,serving_desc,serving_size,serving_unit,n1008,n1003,n1005,n1004,n1079,n2000,n1093 from foods where ";
            if (generic) { Cursor r = q.rawQuery(cols + "barcode is null order by id", null); try { while (r.moveToNext()) row(w, r, por); } finally { r.close(); } }
            String at = "";
            while (true) {
                Cursor r = q.rawQuery(cols + "barcode>? order by barcode limit 5000", new String[]{at}); int got = 0;
                try { while (r.moveToNext()) { row(w, r, por); at = r.getString(1); got++; } } finally { r.close(); }
                if (got == 0) break; n += got; say.say(String.format(Locale.US, "Sorting foods: %,d", n));
            }
            return w.finish(out, built); } finally { w.close(); }
        } finally { q.close(); }
    }
    private static void row(Pack.Writer w, Cursor r, Map<Long, StringBuilder> por) throws IOException {
        boolean gen = r.isNull(1); long code = -1; if (!gen) try { code = Long.parseLong(r.getString(1)); } catch (NumberFormatException e) { return; }
        StringBuilder p = por.get(r.getLong(0)); String ps = p == null ? "" : p.toString();
        w.add(code, s(r, 2), s(r, 3), gen ? "" : s(r, 4), gen && !ps.isEmpty() ? Double.NaN : d(r, 5), s(r, 6).equals("ml"), d(r, 7), d(r, 8), d(r, 9), d(r, 10), d(r, 11), d(r, 12), d(r, 13), ps);
    }

    /** One barcode from Open Food Facts. Null when it isn't there or has no calories. Throws when offline. */
    static Food online(long code) throws IOException {
        try {
            JSONObject j = new JSONObject(text(get("https://world.openfoodfacts.org/api/v2/product/" + String.format(Locale.US, "%013d", code) + ".json?fields=product_name,brands,serving_size,serving_quantity,nutriments")));
            JSONObject p = j.optJSONObject("product"); if (p == null) return null; JSONObject n = p.optJSONObject("nutriments"); if (n == null) return null;
            Food f = new Food(); f.name = Pack.calm(Pack.latin(p.optString("product_name", ""))); f.brand = Pack.calm((Pack.latin(p.optString("brands", "")) + " ,").split(",")[0].trim());
            double k = n.optDouble("energy-kcal_100g", n.optDouble("energy_100g", Double.NaN) / 4.184); if (f.name.isEmpty() || Double.isNaN(k) || k < 0 || k > 905) return null;
            f.kcal = (float) k; f.protein = (float) n.optDouble("proteins_100g"); f.carbs = (float) n.optDouble("carbohydrates_100g"); f.fat = (float) n.optDouble("fat_100g"); f.fiber = (float) n.optDouble("fiber_100g"); f.sugar = (float) n.optDouble("sugars_100g"); f.sodium = (float) (n.optDouble("sodium_100g") * 1000);
            double g = p.optDouble("serving_quantity", Double.NaN); String d = Pack.latin(p.optString("serving_size", "")); f.ml = d.toLowerCase(Locale.US).matches(".*\\d ?ml.*"); if (g > 0 && g < 1500) f.portion(d.isEmpty() || d.length() > 40 ? "1 serving" : d, (float) g);
            return f;
        } catch (FileNotFoundException e) { return null; } catch (JSONException e) { return null; }
    }
}
