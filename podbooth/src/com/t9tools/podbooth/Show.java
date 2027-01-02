package com.t9tools.podbooth;

/** A podcast: one on the shelf, or one that is only being looked at. */
final class Show {
    long id; String feed = "", title = "", author = "", about = "", art = "", link = "", apple = "";
    boolean followed; long since, checked; int place; float speed; String etag = "", modified = "";
    /** Episodes not heard yet that came out after following, filled in by Db.shelf(). */ int fresh; int count;
    static String plain(String s) { return s == null ? "" : s.replaceAll("\\s+", " ").trim(); }
}
