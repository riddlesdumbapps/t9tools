package com.t9tools.tapedeck;

import android.content.*;
import android.graphics.Bitmap;
import android.net.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

/** Looks for covers: MusicBrainz knows which album it is, the Cover Art Archive has the pictures. Both are free. Only the album's and artist's names are sent. */
final class Covers {
    static final class Found { String id, title, artist, year; int score; byte[] jpg; Bitmap picture; }
    static String search = "https://musicbrainz.org/ws/2/release-group", pictures = "https://coverartarchive.org/release-group/"; static long pause = 1100;
    private final Context c; private final Art art; private long last; volatile boolean stop;
    Covers(Context c, Art a) { this.c = c.getApplicationContext(); art = a; }

    static boolean online(Context c, boolean wifiOnly) {
        ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE); Network n = m.getActiveNetwork(); NetworkCapabilities k = n == null ? null : m.getNetworkCapabilities(n);
        return k != null && k.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && (!wifiOnly || k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || k.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET));
    }
    /** "Album (Deluxe Edition) [2011 Remaster]" is easier to find as "Album". */
    static String plain(String s) { String t = s.replaceAll("(?i)[\\(\\[][^\\)\\]]*(edition|remaster|deluxe|version|explicit|bonus|expanded|anniversary|disc|disk|cd ?\\d|mono|stereo|19\\d\\d|20\\d\\d)[^\\)\\]]*[\\)\\]]", " ").replaceAll("(?i)\\b(cd|disc|disk) ?\\d+$", " ").replace('_', ' ').replaceAll("\\s+", " ").trim(); return t.isEmpty() ? s : t; }
    private static String quote(String s) { return "\"" + s.replace("\\", " ").replace("\"", " ").trim() + "\""; }

    /** Up to six likely albums, best first. Pictures are fetched one by one afterwards. */
    List<Found> albums(String title, String artist) throws IOException {
        boolean who = !artist.isEmpty() && !artist.equals("Various artists") && !artist.equals("Songs without a folder"); List<Found> l = ask("releasegroup:" + quote(plain(title)) + (who ? " AND artist:" + quote(artist) : ""));
        if (l.isEmpty()) l = ask(plain(title).replaceAll("[^\\p{L}\\p{N} ]", " ") + (who ? " " + artist.replaceAll("[^\\p{L}\\p{N} ]", " ") : ""));
        return l;
    }
    private List<Found> ask(String q) throws IOException {
        List<Found> l = new ArrayList<Found>();
        try {
            byte[] b = get(search + "?fmt=json&limit=6&query=" + URLEncoder.encode(q, "UTF-8"), true); if (b == null) return l; JSONArray a = new JSONObject(new String(b, "UTF-8")).optJSONArray("release-groups"); if (a == null) return l;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i); Found f = new Found(); f.id = o.getString("id"); f.title = o.optString("title"); f.score = o.optInt("score"); String d = o.optString("first-release-date"); f.year = d.length() >= 4 ? d.substring(0, 4) : ""; StringBuilder s = new StringBuilder();
                JSONArray w = o.optJSONArray("artist-credit"); for (int k = 0; w != null && k < w.length(); k++) s.append(w.getJSONObject(k).optString("name")).append(w.getJSONObject(k).optString("joinphrase")); f.artist = s.toString(); l.add(f);
            }
        } catch (JSONException e) { throw new IOException(e); }
        return l;
    }
    /** False when there is no picture for this one. */
    boolean fetch(Found f) throws IOException { byte[] b = get(pictures + f.id + "/front-500", false); if (b == null) return false; f.picture = Art.decode(null, b, 480); f.jpg = b; return f.picture != null; }
    static boolean sure(Found f, String title, String artist) { return f.score >= 90 && squash(f.title).equals(squash(plain(title))) && (artist.isEmpty() || squash(f.artist).contains(squash(artist)) || squash(artist).contains(squash(f.artist))); }
    private static String squash(String s) { return Album.sortable(s).replaceAll("[^\\p{L}\\p{N}]", ""); }

    /** Which site didn't answer last, and how, for the screen that says so. */
    volatile String why = "";
    static long rest = 1500;
    /** Null means "not there". These are free, busy sites that often turn down or drop a first request, so each one gets four goes. */
    private byte[] get(String url, boolean slowly) throws IOException {
        for (int go = 1; ; go++) try { return once(url, slowly); } catch (InterruptedIOException e) { if (stop || !(e instanceof SocketTimeoutException)) throw e; why(url, "no answer in time"); if (go == 4) throw e; nap(go); }
            catch (Refused e) { why(url, "answer " + e.code); if (go == 4 || e.code < 500 && e.code != 429 && e.code != 408) throw e; nap(go); }
            catch (IOException e) { why(url, "no connection"); if (stop || go == 4) throw e; nap(go); }
    }
    private void why(String url, String s) { why = (url.startsWith(search) ? "Album list: " : "Pictures: ") + s; }
    private void nap(int go) throws IOException { try { for (long w = rest * go; w > 0 && !stop; w -= 100) Thread.sleep(Math.min(w, 100)); } catch (InterruptedException e) { throw new InterruptedIOException(); } if (stop) throw new InterruptedIOException(); }
    private static final class Refused extends IOException { final int code; Refused(int c) { super("Answer " + c); code = c; } }
    /** MusicBrainz asks for at most one question a second. */
    private byte[] once(String url, boolean slowly) throws IOException {
        if (slowly) { long w = last + pause - System.currentTimeMillis(); if (w > 0) try { Thread.sleep(w); } catch (InterruptedException e) { throw new InterruptedIOException(); } last = System.currentTimeMillis(); }
        for (int hop = 0; hop < 7; hop++) {
            if (stop) throw new InterruptedIOException(); HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
            try {
                h.setInstanceFollowRedirects(false); h.setConnectTimeout(10000); h.setReadTimeout(20000); h.setRequestProperty("User-Agent", "Tapedeck/" + MainActivity.VERSION + " ( https://github.com/riddlesdumbapps )"); h.setRequestProperty("Accept", slowly ? "application/json" : "image/*"); int r = h.getResponseCode();
                if (r >= 300 && r < 400) { String to = h.getHeaderField("Location"); if (to == null) return null; url = new URL(new URL(url), to).toString(); if (url.startsWith("http://") && !url.contains("//localhost") && !url.contains("//127.")) url = "https" + url.substring(4); continue; }
                if (r == 404 || r == 400) return null; if (r != 200) throw new Refused(r);
                ByteArrayOutputStream o = new ByteArrayOutputStream(); InputStream in = h.getInputStream(); byte[] b = new byte[16384]; int n; while ((n = in.read(b)) > 0) { o.write(b, 0, n); if (o.size() > 12000000 || stop) throw new InterruptedIOException("Too big"); } return o.toByteArray();
            } finally { h.disconnect(); }
        }
        return null;
    }

    /** Set by the tests. */
    static Boolean pretend;
    static boolean allFiles() { return pretend != null ? pretend : android.os.Build.VERSION.SDK_INT >= 30 && android.os.Environment.isExternalStorageManager(); }
    /** Adds the cover to the album's folder as cover.jpg, unless something with that name is there. True if it did. */
    static boolean beside(Album a, File from) {
        File t = new File(a.folder, "cover.jpg"); if (a.title.equals("Loose songs") || t.exists() || !new File(a.folder).isDirectory()) return false; boolean made = false;
        try (InputStream in = new FileInputStream(from)) { if (!t.createNewFile()) return false; made = true; try (OutputStream o = new FileOutputStream(t)) { byte[] b = new byte[16384]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); } return true; } catch (IOException e) { if (made) t.delete(); return false; }
    }
    /** Keeps the cover inside the app, and in the album's folder too if the user has allowed that. */
    void keep(Album a, byte[] jpg, String tree, boolean beside) throws IOException {
        File f = art.saved(a), t = new File(f.getPath() + ".new"); f.getParentFile().mkdirs(); try (FileOutputStream o = new FileOutputStream(t)) { o.write(jpg); } if (!t.renameTo(f)) throw new IOException("Couldn't save"); a.version++; a.coverState = 1; if (beside) beside(a, f);
        if (tree != null) try { folder(a, jpg, Uri.parse(tree)); } catch (Exception ignored) { /* the copy inside the app is enough */ }
    }
    /** "…/music/Artist/Album" seen from the chosen "music" folder is "Artist/Album". Null when the album is somewhere else. */
    static String inside(String folder, String treeId) { int i = treeId.indexOf(':'); String base = "/" + (i < 0 ? treeId : treeId.substring(i + 1)).toLowerCase(Locale.ROOT); String vol = i < 0 ? "" : treeId.substring(0, i); if (!vol.isEmpty() && !vol.equals("primary") && !folder.contains(vol)) return null; int at = folder.toLowerCase(Locale.ROOT).indexOf(base + "/"); return at < 0 ? null : folder.substring(at + base.length() + 1); }
    private void folder(Album a, byte[] jpg, Uri tree) throws Exception {
        String id = DocumentsContract.getTreeDocumentId(tree), in = inside(a.folder, id); if (in == null) return; Uri dir = DocumentsContract.buildDocumentUriUsingTree(tree, id + "/" + in), file = DocumentsContract.createDocument(c.getContentResolver(), dir, "image/jpeg", "cover.jpg"); if (file == null) return;
        try (OutputStream o = c.getContentResolver().openOutputStream(file)) { o.write(jpg); }
    }
}
