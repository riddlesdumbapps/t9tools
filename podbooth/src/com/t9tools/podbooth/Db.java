package com.t9tools.podbooth;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;

/** Everything the app remembers about shows, episodes and marked spots. Safe to use from any thread. */
final class Db extends SQLiteOpenHelper {
    private static Db one;
    static synchronized Db get(Context c) { if (one == null) one = new Db(c.getApplicationContext()); return one; }
    static synchronized void forget() { if (one != null) one.close(); one = null; }
    private Db(Context c) { super(c, "podbooth.db", null, 1); setWriteAheadLoggingEnabled(true); }
    @Override public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE show(id INTEGER PRIMARY KEY,feed TEXT UNIQUE,title TEXT,author TEXT,about TEXT,art TEXT,link TEXT,apple TEXT,followed INT DEFAULT 0,since INT DEFAULT 0,checked INT DEFAULT 0,place INT DEFAULT 0,speed REAL DEFAULT 0,etag TEXT DEFAULT '',modified TEXT DEFAULT '')");
        d.execSQL("CREATE TABLE ep(id INTEGER PRIMARY KEY,show INT,guid TEXT,title TEXT,about TEXT,url TEXT,art TEXT,chapters TEXT,date INT,size INT,secs INT,pos INT DEFAULT 0,heard INT DEFAULT 0,done INT DEFAULT 0,load INT DEFAULT 0,file TEXT DEFAULT '',queue REAL DEFAULT 0,UNIQUE(show,guid))");
        d.execSQL("CREATE INDEX ep_date ON ep(show,date)"); d.execSQL("CREATE TABLE mark(id INTEGER PRIMARY KEY,ep INT,pos INT,made INT)");
    }
    @Override public void onUpgrade(SQLiteDatabase d, int a, int b) { }

    // ---- shows
    private static Show show(Cursor c) {
        Show s = new Show(); s.id = c.getLong(0); s.feed = c.getString(1); s.title = n(c.getString(2)); s.author = n(c.getString(3)); s.about = n(c.getString(4)); s.art = n(c.getString(5)); s.link = n(c.getString(6)); s.apple = n(c.getString(7)); s.followed = c.getInt(8) != 0; s.since = c.getLong(9); s.checked = c.getLong(10); s.place = c.getInt(11); s.speed = c.getFloat(12); s.etag = n(c.getString(13)); s.modified = n(c.getString(14)); return s;
    }
    private static String n(String s) { return s == null ? "" : s; }
    private static final String SHOW = "SELECT id,feed,title,author,about,art,link,apple,followed,since,checked,place,speed,etag,modified FROM show ";
    private Show oneShow(String where, String... a) { try (Cursor c = getReadableDatabase().rawQuery(SHOW + where, a)) { return c.moveToFirst() ? show(c) : null; } }
    Show show(long id) { return oneShow("WHERE id=?", "" + id); }
    Show byFeed(String f) { return oneShow("WHERE feed=?", f); }
    Show byApple(String a) { return a == null || a.isEmpty() ? null : oneShow("WHERE apple=?", a); }
    List<Show> shelf() {
        List<Show> l = new ArrayList<>(); try (Cursor c = getReadableDatabase().rawQuery(SHOW + "WHERE followed=1 ORDER BY place,id", null)) { while (c.moveToNext()) l.add(show(c)); }
        for (Show s : l) { s.fresh = (int) num("SELECT count(*) FROM ep WHERE show=? AND done=0 AND pos=0 AND date>?", "" + s.id, "" + s.since); s.count = (int) num("SELECT count(*) FROM ep WHERE show=?", "" + s.id); } return l;
    }
    long num(String q, String... a) { try (Cursor c = getReadableDatabase().rawQuery(q, a)) { return c.moveToFirst() ? c.getLong(0) : 0; } }
    /** Keeps the show, and gives it its number. */
    synchronized Show save(Show s) {
        ContentValues v = new ContentValues(); v.put("feed", s.feed); v.put("title", s.title); v.put("author", s.author); v.put("about", s.about); v.put("art", s.art); v.put("link", s.link); v.put("apple", s.apple); v.put("checked", s.checked); v.put("etag", s.etag); v.put("modified", s.modified);
        Show old = s.id > 0 ? null : byFeed(s.feed); if (old != null) { s.id = old.id; s.followed = old.followed; s.since = old.since; s.place = old.place; s.speed = old.speed; if (s.apple.isEmpty()) v.remove("apple"); }
        if (s.id > 0) getWritableDatabase().update("show", v, "id=?", new String[]{"" + s.id}); else s.id = getWritableDatabase().insert("show", null, v); return s;
    }
    /** New episodes count from about a day before following, so the newest one is offered straight away. */
    synchronized void follow(Show s, boolean on) {
        s.followed = on; if (on) { s.since = System.currentTimeMillis() - 36 * 3600000L; s.place = (int) num("SELECT coalesce(max(place),0)+1 FROM show WHERE followed=1"); } ContentValues v = new ContentValues(); v.put("followed", on ? 1 : 0); v.put("since", s.since); v.put("place", s.place); getWritableDatabase().update("show", v, "id=?", new String[]{"" + s.id});
    }
    synchronized void arrange(List<Show> l) { SQLiteDatabase d = getWritableDatabase(); d.beginTransaction(); try { for (int i = 0; i < l.size(); i++) { l.get(i).place = i + 1; d.execSQL("UPDATE show SET place=? WHERE id=?", new Object[]{i + 1, l.get(i).id}); } d.setTransactionSuccessful(); } finally { d.endTransaction(); } }
    void speed(Show s) { getWritableDatabase().execSQL("UPDATE show SET speed=? WHERE id=?", new Object[]{s.speed, s.id}); }
    /** Shows that were only looked at are forgotten after a while, unless something of theirs is kept or begun. */
    synchronized void tidy() {
        long old = System.currentTimeMillis() - 14L * 86400000; String keep = "SELECT show FROM ep WHERE pos>0 OR load=3 OR queue>0 OR id IN (SELECT ep FROM mark)";
        SQLiteDatabase d = getWritableDatabase(); d.execSQL("DELETE FROM ep WHERE show IN (SELECT id FROM show WHERE followed=0 AND checked<" + old + " AND id NOT IN (" + keep + "))"); d.execSQL("DELETE FROM show WHERE followed=0 AND checked<" + old + " AND id NOT IN (SELECT show FROM ep)");
    }

    // ---- episodes
    private static final String EP = "SELECT e.id,e.show,e.guid,e.title,'',e.url,e.art,e.chapters,e.date,e.size,e.secs,e.pos,e.heard,e.done,e.load,e.file,e.queue,s.title,s.art FROM ep e JOIN show s ON s.id=e.show ";
    private static Ep ep(Cursor c) {
        Ep e = new Ep(); e.id = c.getLong(0); e.show = c.getLong(1); e.guid = n(c.getString(2)); e.title = n(c.getString(3)); e.url = n(c.getString(5)); e.art = n(c.getString(6)); e.chapters = n(c.getString(7)); e.date = c.getLong(8); e.size = c.getLong(9); e.secs = c.getInt(10); e.pos = c.getLong(11); e.heard = c.getLong(12); e.done = c.getInt(13) != 0; e.load = c.getInt(14); e.file = n(c.getString(15)); e.queue = c.getDouble(16); e.showTitle = n(c.getString(17)); e.showArt = n(c.getString(18)); return e;
    }
    private List<Ep> eps(String where, String... a) { List<Ep> l = new ArrayList<>(); try (Cursor c = getReadableDatabase().rawQuery(EP + where, a)) { while (c.moveToNext()) l.add(ep(c)); } return l; }
    private Ep first(List<Ep> l) { return l.isEmpty() ? null : l.get(0); }
    Ep ep(long id) { return first(eps("WHERE e.id=?", "" + id)); }
    List<Ep> of(long show, boolean oldest) { return eps("WHERE e.show=? ORDER BY e.date " + (oldest ? "ASC" : "DESC") + ",e.id", "" + show); }
    /** New ones of the shows on the shelf, newest first, at most three weeks old. */
    List<Ep> fresh(int most) { return eps("WHERE s.followed=1 AND e.done=0 AND e.pos=0 AND e.date>max(s.since,?) ORDER BY e.date DESC LIMIT ?", "" + (System.currentTimeMillis() - 21L * 86400000), "" + most); }
    List<Ep> begun(int most) { return eps("WHERE e.done=0 AND e.pos>5000 ORDER BY e.heard DESC LIMIT ?", "" + most); }
    List<Ep> queue() { return eps("WHERE e.queue>0 ORDER BY e.queue"); }
    List<Ep> loads(int state) { return eps("WHERE e.load=? ORDER BY e.date DESC", "" + state); }
    List<Ep> kept() { return eps("WHERE e.load>0 ORDER BY e.load,e.date DESC"); }
    String about(long id) { try (Cursor c = getReadableDatabase().rawQuery("SELECT about FROM ep WHERE id=?", new String[]{"" + id})) { return c.moveToFirst() ? n(c.getString(0)) : ""; } }

    /** Adds the episodes that are not known yet and refreshes the ones that are. Returns how many are new. */
    synchronized int merge(Show s, List<Ep> l) {
        int fresh = 0; SQLiteDatabase d = getWritableDatabase(); d.beginTransaction();
        try { for (Ep e : l) {
            ContentValues v = new ContentValues(); v.put("title", e.title); v.put("about", e.about); v.put("url", e.url); v.put("art", e.art); v.put("chapters", e.chapters); v.put("date", e.date); v.put("size", e.size); if (e.secs > 0) v.put("secs", e.secs);
            if (d.update("ep", v, "show=? AND guid=?", new String[]{"" + s.id, e.guid}) == 0) { v.put("show", s.id); v.put("guid", e.guid); v.put("secs", e.secs); d.insert("ep", null, v); fresh++; }
        } d.setTransactionSuccessful(); } finally { d.endTransaction(); } return fresh;
    }
    private void set(Ep e, String what, Object x) { getWritableDatabase().execSQL("UPDATE ep SET " + what + "=? WHERE id=?", new Object[]{x, e.id}); }
    void pos(Ep e, long p) { e.pos = p; e.heard = System.currentTimeMillis(); getWritableDatabase().execSQL("UPDATE ep SET pos=?,heard=? WHERE id=?", new Object[]{p, e.heard, e.id}); }
    void secs(Ep e, int s) { e.secs = s; set(e, "secs", s); }
    void done(Ep e, boolean on) { e.done = on; e.pos = 0; getWritableDatabase().execSQL("UPDATE ep SET done=?,pos=0 WHERE id=?", new Object[]{on ? 1 : 0, e.id}); }
    void load(Ep e, int state, String file) { e.load = state; e.file = file; getWritableDatabase().execSQL("UPDATE ep SET load=?,file=? WHERE id=?", new Object[]{state, file, e.id}); }
    void queue(Ep e, boolean first) { e.queue = first ? num("SELECT 1") * minQueue() / 2 : num("SELECT cast(coalesce(max(queue),0) AS INT)+1 FROM ep"); set(e, "queue", e.queue); }
    private double minQueue() { try (Cursor c = getReadableDatabase().rawQuery("SELECT min(queue) FROM ep WHERE queue>0", null)) { return c.moveToFirst() && !c.isNull(0) ? c.getDouble(0) : 2; } }
    void unqueue(Ep e) { e.queue = 0; set(e, "queue", 0); }

    // ---- marked spots
    static final class Mark { long id, ep, pos; Ep of; }
    void mark(Ep e, long pos) { getWritableDatabase().execSQL("INSERT INTO mark(ep,pos,made) VALUES(?,?,?)", new Object[]{e.id, pos, System.currentTimeMillis()}); }
    void unmark(Mark m) { getWritableDatabase().execSQL("DELETE FROM mark WHERE id=?", new Object[]{m.id}); }
    List<Mark> marks() { List<Mark> l = new ArrayList<>(); try (Cursor c = getReadableDatabase().rawQuery("SELECT id,ep,pos FROM mark ORDER BY made DESC", null)) { while (c.moveToNext()) { Mark m = new Mark(); m.id = c.getLong(0); m.ep = c.getLong(1); m.pos = c.getLong(2); m.of = ep(m.ep); if (m.of != null) l.add(m); } } return l; }
}
