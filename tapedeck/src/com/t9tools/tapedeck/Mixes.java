package com.t9tools.tapedeck;

import android.content.Context;
import android.util.AtomicFile;
import java.io.*;
import java.util.*;
import org.json.*;

/**
 * The user's mixtapes, Favourites first and then the newest. A mixtape is an Album whose folder is "mix:" and a number. It only remembers where its songs are; the files are never touched.
 * Other threads draw from these, so a tape is never changed: every change puts a new Album with a higher version in its place, in a new list.
 */
final class Mixes {
    static final String MARK = "mix:", FAVOURITES = "mix:favourites";
    volatile List<Album> list = new ArrayList<Album>(); private final Context c; private boolean broken;
    Mixes(Context x) { c = x.getApplicationContext(); load(); }

    static boolean is(Album a) { return a != null && a.folder.startsWith(MARK); }
    static boolean fixed(Album a) { return a != null && a.folder.equals(FAVOURITES); }
    Album find(String folder) { for (Album a : list) if (a.folder.equals(folder)) return a; return null; }
    /** Where a song is on a list, or -1. */
    static int spot(List<Album.Song> l, Album.Song s) { if (s != null) for (int i = 0; i < l.size(); i++) if (l.get(i).path.equals(s.path)) return i; return -1; }
    boolean favourite(Album.Song s) { Album a = find(FAVOURITES); return a != null && spot(a.songs, s) >= 0; }

    // ---------------------------------------------------------------- changes. Each one is saved at once; false means it couldn't be saved.
    boolean add(Album to, Album.Song s, Album from) { List<Album.Song> l = new ArrayList<Album.Song>(to.songs); if (spot(l, s) < 0) l.add(copy(s, from)); return put(to, to.title, l); }
    boolean remove(Album to, Album.Song s) { List<Album.Song> l = new ArrayList<Album.Song>(to.songs); int i = spot(l, s); if (i >= 0) l.remove(i); return put(to, to.title, l); }
    boolean songs(Album to, List<Album.Song> l) { return put(to, to.title, l); }
    boolean rename(Album a, String t) { return put(a, t, a.songs); }
    boolean delete(Album a) { List<Album> l = new ArrayList<Album>(); for (Album x : list) if (!x.folder.equals(a.folder)) l.add(x); list = l; return save(); }
    Album create(String title) { long n = System.currentTimeMillis(); while (find(MARK + n) != null) n++; Album a = tape(MARK + n, title); List<Album> l = new ArrayList<Album>(list); l.add(1, a); list = l; return a; }
    /** "Mixtape 1", or the first number that isn't taken. */
    String freeName() { for (int i = 1; ; i++) { boolean taken = false; for (Album a : list) taken |= a.title.equalsIgnoreCase("Mixtape " + i); if (!taken) return "Mixtape " + i; } }

    private static Album tape(String folder, String title) { Album a = new Album(); a.folder = folder; a.title = title; a.coverState = 1; return a; }
    private boolean put(Album old, String title, List<Album.Song> songs) { swap(old, title, songs); return save(); }
    private void swap(Album old, String title, List<Album.Song> songs) {
        Album a = tape(old.folder, title); a.version = old.version + 1; a.songs.addAll(songs); List<Album> l = new ArrayList<Album>(list); for (int i = 0; i < l.size(); i++) if (l.get(i).folder.equals(a.folder)) l.set(i, a); list = l;
    }
    /** A song with the artist written on it, because on a mixtape the album no longer says who it is. */
    private static Album.Song copy(Album.Song s, Album from) {
        Album.Song n = new Album.Song(); n.path = s.path; n.title = s.title; n.artist = s.artist; n.album = s.album; n.track = s.track; n.id = s.id; n.length = s.length; n.stamp = s.stamp; n.size = s.size;
        if (n.artist.isEmpty() && from != null && !is(from) && !from.artist.equals("Various artists") && !from.artist.equals("Songs without a folder")) n.artist = from.artist; return n;
    }

    /** The shelf was read again: songs whose folder was moved or renamed are found back by name, size and length. True when something changed. */
    boolean follow(List<Album> shelf) {
        Map<String, Album.Song> byPath = new HashMap<String, Album.Song>(), byName = new HashMap<String, Album.Song>(); Map<Album.Song, Album> home = new HashMap<Album.Song, Album>();
        for (Album a : shelf) for (Album.Song s : a.songs) { byPath.put(s.path, s); byName.put(name(s), byName.containsKey(name(s)) ? null : s); home.put(s, a); }
        boolean any = false;
        for (Album m : list) {
            List<Album.Song> l = new ArrayList<Album.Song>(); boolean moved = false;
            for (Album.Song s : m.songs) { Album.Song n = byPath.get(s.path); if (n == null) n = byName.get(name(s)); if (n != null && !(n.path.equals(s.path) && n.title.equals(s.title) && n.id == s.id)) { s = copy(n, home.get(n)); moved = true; } if (spot(l, s) < 0) l.add(s); }
            if (moved) { swap(m, m.title, l); any = true; }
        }
        if (any) save(); return any;
    }
    private static String name(Album.Song s) { return new File(s.path).getName() + "\n" + s.size + "\n" + s.length; }

    // ---------------------------------------------------------------- kept in the app's own storage
    private AtomicFile file() { return new AtomicFile(new File(c.getFilesDir(), "mixtapes.json")); }
    private boolean save() {
        AtomicFile f = file(); FileOutputStream o = null;
        try {
            if (broken) { File was = f.getBaseFile(); was.renameTo(new File(was.getPath() + ".old")); broken = false; }      // one that couldn't be read is set aside, not overwritten
            JSONArray all = new JSONArray(); for (Album a : list) { JSONArray ss = new JSONArray(); for (Album.Song s : a.songs) ss.put(Library.pack(s)); all.put(new JSONObject().put("f", a.folder).put("t", a.title).put("s", ss)); }
            o = f.startWrite(); o.write(all.toString().getBytes("UTF-8")); f.finishWrite(o); return true;
        } catch (Exception e) { if (o != null) f.failWrite(o); return false; }
    }
    private void load() {
        List<Album> l = new ArrayList<Album>();
        try {
            JSONArray all = new JSONArray(new String(file().readFully(), "UTF-8"));
            for (int i = 0; i < all.length(); i++) { JSONObject j = all.getJSONObject(i); Album a = tape(j.getString("f"), j.getString("t")); JSONArray ss = j.getJSONArray("s"); for (int k = 0; k < ss.length(); k++) a.songs.add(Library.unpack(ss.getJSONArray(k))); l.add(a); }
        } catch (FileNotFoundException e) { /* none made yet */ } catch (Exception e) { broken = true; }
        boolean fav = false; for (Album a : l) fav |= fixed(a); if (!fav) l.add(0, tape(FAVOURITES, "Favourites")); list = l;
    }
}
