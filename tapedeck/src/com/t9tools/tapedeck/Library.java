package com.t9tools.tapedeck;

import android.content.Context;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import org.json.*;

/** Finds the music: every folder with songs inside a "music" folder, on the SD card first and then the phone itself. */
final class Library {
    private static final Set<String> SOUND = new HashSet<String>(Arrays.asList("mp3", "m4a", "aac", "flac", "ogg", "oga", "opus", "wav", "mp4", "mka", "amr", "3gp"));
    private static final Set<String> PICTURE = new HashSet<String>(Arrays.asList("jpg", "jpeg", "png", "webp"));
    private static final String[] BEST = {"cover", "folder", "front", "albumart", "album", "artwork"};
    private final Context c;
    Library(Context c) { this.c = c.getApplicationContext(); }

    static String ext(String n) { int i = n.lastIndexOf('.'); return i < 0 ? "" : n.substring(i + 1).toLowerCase(Locale.ROOT); }
    private static String bare(String n) { int i = n.lastIndexOf('.'); return i <= 0 ? n : n.substring(0, i); }

    /** The top folders of the SD card and the phone's own storage, SD card first. */
    List<File> storages() {
        List<File> l = new ArrayList<File>(); File main = Environment.getExternalStorageDirectory();
        try {
            for (File f : c.getExternalFilesDirs(null)) {
                if (f == null) continue; String p = f.getAbsolutePath(); int i = p.indexOf("/Android/"); if (i <= 0) continue;
                File r = new File(p.substring(0, i)); if (!r.equals(main) && !l.contains(r)) l.add(r);
            }
        } catch (RuntimeException ignored) { }
        if (main != null) l.add(main);
        return l;
    }
    List<File> musicFolders() {
        List<File> l = new ArrayList<File>();
        for (File s : storages()) {
            boolean any = false; File[] in = s.listFiles();
            if (in != null) for (File f : in) if (f.getName().equalsIgnoreCase("music") && f.isDirectory()) { l.add(f); any = true; }
            // some phones won't list the top of a card but do open a folder asked for by name
            if (!any) for (String n : new String[]{"Music", "music", "MUSIC"}) { File f = new File(s, n); if (f.isDirectory()) { l.add(f); break; } }
        }
        return l;
    }

    // ---------------------------------------------------------------- looking through the folders
    private Map<String, Album.Song> known = new HashMap<String, Album.Song>(), indexed;
    /** Slow the first time. Songs seen before, and not changed since, are not opened again. */
    List<Album> scan(List<Album> before) {
        known.clear(); if (before != null) for (Album a : before) for (Album.Song s : a.songs) known.put(s.path, s);
        indexed = index();
        Map<String, Album> found = new LinkedHashMap<String, Album>();
        for (File m : musicFolders()) walk(m, m, 0, found);
        if (found.isEmpty()) for (Album.Song s : indexed.values()) {     // the folders can't be opened, so go by what Android has listed
            String p = s.path.toLowerCase(Locale.ROOT); if (!p.contains("/music/")) continue;
            File d = new File(s.path).getParentFile(); add(found, d, d.getName().equalsIgnoreCase("music"), s);
        }
        List<Album> l = new ArrayList<Album>();
        for (Album a : found.values()) { if (a.songs.isEmpty()) continue; name(a); l.add(a); }
        return l;
    }
    private void walk(File d, File top, int depth, Map<String, Album> out) {
        File[] in = d.listFiles(); if (in == null) return; Arrays.sort(in);
        List<File> pics = new ArrayList<File>(), dirs = new ArrayList<File>(); boolean loose = d.equals(top);
        File home = !loose && disc(d.getName()) > 0 && !d.getParentFile().equals(top) ? d.getParentFile() : d;
        for (File f : in) {
            String n = f.getName(); if (n.startsWith(".")) continue;
            String e = ext(n);
            if (SOUND.contains(e)) { if (f.isFile()) add(out, home, loose, song(f, home == d ? 0 : disc(d.getName()))); }
            else if (PICTURE.contains(e)) pics.add(f);
            else if (depth < 5 && f.isDirectory()) dirs.add(f);
        }
        Album a = out.get(home.getPath());
        for (File f : dirs) walk(f, top, depth + 1, out);
        if (a == null) a = out.get(home.getPath());
        if (a != null && !loose && a.picture == null) a.picture = best(pics);
    }
    /** "CD 1", "Disc 2": parts of one album. 0 when the name is something else. */
    static int disc(String n) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)(cd|dis[ck]|side|part|vol(ume)?)[ ._-]*(\\d{1,2}|[ab])").matcher(n.trim());
        if (!m.matches()) return 0; String x = m.group(3).toLowerCase(Locale.ROOT); return x.equals("a") ? 1 : x.equals("b") ? 2 : Integer.parseInt(x);
    }
    private static String best(List<File> pics) {
        for (String b : BEST) for (File f : pics) if (bare(f.getName()).toLowerCase(Locale.ROOT).startsWith(b)) return f.getPath();
        File big = null; for (File f : pics) if (big == null || f.length() > big.length()) big = f;
        return big == null ? null : big.getPath();
    }
    private void add(Map<String, Album> out, File d, boolean loose, Album.Song s) {
        Album a = out.get(d.getPath()); if (a == null) { a = new Album(); a.folder = d.getPath(); a.title = loose ? "Loose songs" : d.getName(); out.put(d.getPath(), a); }
        a.songs.add(s);
    }
    private Album.Song song(File f, int disc) {
        Album.Song k = known.get(f.getPath()); long t = f.lastModified(), z = f.length();
        if (k != null && k.stamp == t && k.size == z) return k;
        Album.Song s = indexed.get(f.getPath());
        if (s == null || s.length <= 0 || s.title == null) { long id = s == null ? -1 : s.id; s = read(f); s.id = id; }
        s.path = f.getPath(); s.stamp = t; s.size = z; if (disc > 0 && s.track < 1000) s.track += disc * 1000;
        return s;
    }
    /** What Android already knows, which is much faster than opening every song. */
    private Map<String, Album.Song> index() {
        Map<String, Album.Song> m = new LinkedHashMap<String, Album.Song>();
        String[] p = {MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.TRACK, MediaStore.Audio.Media.DURATION};
        try (Cursor q = c.getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, p, null, null, null)) {
            if (q != null) while (q.moveToNext()) {
                Album.Song s = new Album.Song(); s.id = q.getLong(0); s.path = q.getString(1); if (s.path == null) continue;
                s.title = tidy(q.getString(2)); s.artist = tidy(q.getString(3)); s.album = tidy(q.getString(4)); s.track = q.getInt(5); s.length = q.getLong(6);
                if (s.title.isEmpty()) s.title = bare(new File(s.path).getName());
                m.put(s.path, s);
            }
        } catch (RuntimeException ignored) { }     // no permission yet
        return m;
    }
    private static Album.Song read(File f) {
        Album.Song s = new Album.Song(); MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(f.getPath());
            s.title = tidy(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)); s.artist = tidy(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST));
            s.album = tidy(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM));
            s.length = number(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            s.track = (int) (number(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)) + 1000 * number(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)));
        } catch (Exception ignored) { } finally { try { r.release(); } catch (Exception ignored) { } }
        if (s.title == null || s.title.isEmpty()) s.title = bare(f.getName());
        return s;
    }
    private static long number(String s) { if (s == null) return 0; int i = 0; while (i < s.length() && Character.isDigit(s.charAt(i))) i++; try { return i == 0 ? 0 : Long.parseLong(s.substring(0, i)); } catch (NumberFormatException e) { return 0; } }
    private static String tidy(String s) { return s == null || s.trim().equalsIgnoreCase("<unknown>") ? "" : s.trim(); }

    /** Works out the album's name, artist and song order from its songs and its folder. */
    static void name(Album a) {
        final boolean loose = a.title.equals("Loose songs"); String folder = a.title;
        String al = most(a.songs, true), ar = most(a.songs, false);
        // "Artist - Album" and "01 - Song" are how people name things when there are no tags
        if (!loose) {
            if (!al.isEmpty() && !al.equalsIgnoreCase(folder) || !al.isEmpty() && ar.length() > 0) a.title = al;
            else { int i = folder.indexOf(" - "); if (i > 0 && i < folder.length() - 3) { a.title = folder.substring(i + 3).trim(); if (ar.isEmpty()) ar = folder.substring(0, i).trim(); } }
        }
        a.artist = !ar.isEmpty() ? ar : loose ? "Songs without a folder" : some(a.songs) ? "Various artists" : "";
        java.util.regex.Pattern num = java.util.regex.Pattern.compile("^(\\d{1,3})\\s*[-._ )]+\\s*(.{2,})$");
        int numbered = 0; for (Album.Song s : a.songs) if (num.matcher(s.title).matches()) numbered++;
        if (numbered == a.songs.size() && numbered > 1) for (Album.Song s : a.songs) {
            java.util.regex.Matcher m = num.matcher(s.title); if (m.matches()) { if (s.track % 1000 == 0) s.track += Integer.parseInt(m.group(1)); s.title = m.group(2).trim(); }
        }
        Collections.sort(a.songs, new Comparator<Album.Song>() { @Override public int compare(Album.Song x, Album.Song y) {
            if (!loose && x.track != y.track && x.track % 1000 != 0 && y.track % 1000 != 0) return Integer.compare(x.track, y.track);
            return natural(x.path, y.path);
        } });
    }
    private static boolean some(List<Album.Song> l) { for (Album.Song s : l) if (!s.artist.isEmpty()) return true; return false; }
    private static String most(List<Album.Song> l, boolean album) {
        Map<String, Integer> n = new HashMap<String, Integer>(); String best = ""; int top = 0;
        for (Album.Song s : l) { String v = album ? s.album : s.artist; if (v == null || v.isEmpty()) continue; Integer k = n.get(v); int q = k == null ? 1 : k + 1; n.put(v, q); if (q > top) { top = q; best = v; } }
        return top * 2 > l.size() || top == l.size() ? best : "";
    }
    /** So that "Track 10" comes after "Track 9". */
    static int natural(String a, String b) {
        int i = 0, j = 0; a = a.toLowerCase(Locale.ROOT); b = b.toLowerCase(Locale.ROOT);
        while (i < a.length() && j < b.length()) {
            char x = a.charAt(i), y = b.charAt(j);
            if (x >= '0' && x <= '9' && y >= '0' && y <= '9') {
                int p = i, q = j; while (i < a.length() && a.charAt(i) >= '0' && a.charAt(i) <= '9') i++; while (j < b.length() && b.charAt(j) >= '0' && b.charAt(j) <= '9') j++;
                int d = new java.math.BigInteger(a.substring(p, i)).compareTo(new java.math.BigInteger(b.substring(q, j))); if (d != 0) return d;
            } else { if (x != y) return x - y; i++; j++; }
        }
        return (a.length() - i) - (b.length() - j);
    }
    static void sort(List<Album> l, final boolean byArtist) {
        Collections.sort(l, new Comparator<Album>() { @Override public int compare(Album x, Album y) {
            int d = byArtist ? Album.sortable(x.artist).compareTo(Album.sortable(y.artist)) : 0;
            if (d == 0) d = natural(Album.sortable(x.title), Album.sortable(y.title)); return d != 0 ? d : x.folder.compareTo(y.folder);
        } });
    }

    // ---------------------------------------------------------------- remembered between starts, so the shelf is there at once
    private AtomicFile file() { return new AtomicFile(new File(c.getFilesDir(), "tapes.json")); }
    static JSONArray pack(Album.Song s) { return new JSONArray().put(s.path).put(s.title).put(s.artist).put(s.album).put(s.track).put(s.id).put(s.length).put(s.stamp).put(s.size); }
    static Album.Song unpack(JSONArray q) throws JSONException { Album.Song s = new Album.Song(); s.path = q.getString(0); s.title = q.getString(1); s.artist = q.getString(2); s.album = q.getString(3); s.track = q.getInt(4); s.id = q.getLong(5); s.length = q.getLong(6); s.stamp = q.getLong(7); s.size = q.getLong(8); return s; }
    void save(List<Album> l) {
        AtomicFile f = file(); FileOutputStream o = null;
        try {
            JSONArray all = new JSONArray();
            for (Album a : l) {
                JSONArray ss = new JSONArray(); for (Album.Song s : a.songs) ss.put(pack(s));
                all.put(new JSONObject().put("f", a.folder).put("t", a.title).put("a", a.artist).put("p", a.picture).put("s", ss));
            }
            o = f.startWrite(); o.write(all.toString().getBytes("UTF-8")); f.finishWrite(o);
        } catch (Exception e) { if (o != null) f.failWrite(o); }
    }
    List<Album> load() {
        List<Album> l = new ArrayList<Album>();
        try {
            JSONArray all = new JSONArray(new String(file().readFully(), "UTF-8"));
            for (int i = 0; i < all.length(); i++) {
                JSONObject j = all.getJSONObject(i); Album a = new Album(); a.folder = j.getString("f"); a.title = j.getString("t"); a.artist = j.optString("a"); a.picture = j.has("p") ? j.getString("p") : null;
                JSONArray ss = j.getJSONArray("s");
                for (int k = 0; k < ss.length(); k++) a.songs.add(unpack(ss.getJSONArray(k)));
                l.add(a);
            }
        } catch (Exception ignored) { }
        return l;
    }
    static boolean same(List<Album> x, List<Album> y) {
        if (x.size() != y.size()) return false;
        for (int i = 0; i < x.size(); i++) {
            Album a = x.get(i), b = y.get(i); if (!a.folder.equals(b.folder) || !a.title.equals(b.title) || !a.artist.equals(b.artist) || a.songs.size() != b.songs.size() || !String.valueOf(a.picture).equals(String.valueOf(b.picture))) return false;
            for (int k = 0; k < a.songs.size(); k++) if (!a.songs.get(k).path.equals(b.songs.get(k).path) || !a.songs.get(k).title.equals(b.songs.get(k).title)) return false;
        }
        return true;
    }
}
