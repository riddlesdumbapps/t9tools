package com.t9tools.updater;

import java.util.*;

/**
 * The list of apps and their newest versions, updates.txt on GitHub. Plain lines, a word and then its value, so a person can read it too:
 * app starts an app, the lines after it describe that one. Words this version doesn't know are skipped, so the list can grow.
 */
final class Catalog {
    static final class Entry {
        String pkg = "", name = "", version = "", about = "", url = "", by = "", tip = "", sha = "", date = "", abi = "";
        /** For the store: a few words on what it is, one line, a paragraph, its key, its picture, and its colours (top, bottom, text, text on a button). */
        String tag = "", line = "", intro = "", key = "", icon = ""; int[] colors = {0xFF1B62BE, 0xFF1B62BE, 0xFFFFFFFF, 0xFF1B62BE}; boolean game;
        /** Pictures as {file, caption}, and what it can do as {title, words}. */
        final List<String[]> pics = new ArrayList<String[]>(), feats = new ArrayList<String[]>(); final List<String> notes = new ArrayList<String>();
        int code, sdk; long size;
        /** Out early, for people who asked for that. */
        boolean beta;
        /** Its newest version, in words. */
        String called() { return version + (beta && !version.contains("beta") ? " beta" : ""); }
        final List<String> news = new ArrayList<String>();
        /** What a version code is called, for apps such as Pigeon whose own version name says something else. */
        final Map<Integer, String> names = new HashMap<Integer, String>();
        /** What the version on the phone is called. */
        String label(int code, String own) { String n = code == this.code ? called() : names.get(code); return n != null ? n : own; }
    }
    /** A picture's name has a piece of its checksum in it, so a new picture is a new name and an old one can be kept for good. */
    static final String FILE = "[a-z0-9-]{1,60}-[0-9a-f]{8}\\.webp";
    final List<Entry> apps = new ArrayList<Entry>();

    /** Null when this isn't a whole, sound list: a login page of a Wi-Fi network, or half a download. */
    static Catalog parse(String raw) {
        if (raw == null) return null;
        String[] ls = raw.split("\r?\n"); if (ls.length < 3 || !ls[0].equals("t9tools 1")) return null;
        Catalog c = new Catalog(); Entry e = null; boolean end = false;
        try {
            for (int i = 1; i < ls.length; i++) {
                String l = ls[i].trim(); if (l.isEmpty() || l.startsWith("#")) continue;
                int q = l.indexOf(' '); String k = q < 0 ? l : l.substring(0, q), v = q < 0 ? "" : l.substring(q + 1).trim();
                if (k.equals("end")) { end = true; break; }
                if (k.equals("app")) { e = new Entry(); e.pkg = v; c.apps.add(e); continue; }
                if (e == null) continue;
                if (k.equals("name")) e.name = v; else if (k.equals("version")) e.version = v; else if (k.equals("about")) e.about = v;
                else if (k.equals("by")) e.by = v; else if (k.equals("tip")) e.tip = v;
                else if (k.equals("url")) e.url = v; else if (k.equals("sha256")) e.sha = v.toLowerCase(Locale.US); else if (k.equals("date")) e.date = v; else if (k.equals("abi")) e.abi = v;
                else if (k.equals("code")) e.code = Integer.parseInt(v); else if (k.equals("sdk")) e.sdk = Integer.parseInt(v); else if (k.equals("size")) e.size = Long.parseLong(v);
                else if (k.equals("tag")) e.tag = v; else if (k.equals("line")) e.line = v; else if (k.equals("intro")) e.intro = v; else if (k.equals("key")) e.key = v; else if (k.equals("note")) e.notes.add(v); else if (k.equals("game")) e.game = true;
                else if (k.equals("icon")) { if (v.matches(FILE)) e.icon = v; }
                else if (k.equals("pic")) { int s = v.indexOf(' '); String f = s < 0 ? v : v.substring(0, s); if (f.matches(FILE)) e.pics.add(new String[]{f, s < 0 ? "" : v.substring(s + 1).trim()}); }
                else if (k.equals("feat")) { int s = v.indexOf('|'); e.feats.add(new String[]{s < 0 ? "" : v.substring(0, s).trim(), v.substring(s + 1).trim()}); }
                else if (k.equals("colors")) { String[] c4 = v.split(" +"); if (c4.length == 4) for (int j = 0; j < 4; j++) e.colors[j] = 0xFF000000 | Integer.parseInt(c4[j].substring(1), 16); }
                else if (k.equals("new")) e.news.add(v);
                else if (k.equals("was")) { int s = v.indexOf(' '); e.names.put(Integer.parseInt(v.substring(0, s)), v.substring(s + 1)); }
            }
        } catch (RuntimeException x) { return null; }
        if (!end) return null;
        for (Iterator<Entry> it = c.apps.iterator(); it.hasNext(); ) if (!sound(it.next())) it.remove();
        return c.apps.isEmpty() ? null : c;
    }
    private static boolean sound(Entry e) {
        return e.pkg.matches("[a-zA-Z][\\w.]{2,100}") && !e.name.isEmpty() && !e.version.isEmpty() && e.code > 0 && e.size > 0 && e.size < 400L << 20 && e.sha.matches("[0-9a-f]{64}") && Trust.from(e.pkg, e.url);
    }
    /** The list with the betas in it, from betas.txt, a list of the same kind. A beta only counts while it's newer than the finished version. New apps come first: whoever wants betas is looking for them. */
    static Catalog join(String list, String betas) {
        Catalog c = parse(list), b = parse(betas); if (c == null || b == null) return c; int first = 0;
        for (Entry e : b.apps) { e.beta = true; Entry old = c.find(e.pkg); if (old == null) c.apps.add(first++, e); else if (old.code < e.code) c.apps.set(c.apps.indexOf(old), e); }
        return c;
    }
    /** A whole list, even when there is nothing in it. */
    static boolean whole(String raw) { return raw != null && raw.startsWith("t9tools 1") && raw.trim().endsWith("\nend"); }
    Entry find(String pkg) { for (Entry e : apps) if (e.pkg.equals(pkg)) return e; return null; }

    static String size(long b) { return b < 100 << 10 ? "under 0.1 MB" : b < 10 << 20 ? String.format(Locale.US, "%.1f MB", b / 1048576.0) : Math.round(b / 1048576.0) + " MB"; }
}
