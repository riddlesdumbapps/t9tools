package com.t9tools.updater;

import java.util.*;

/**
 * The list of apps and their newest versions, updates.txt on GitHub. Plain lines, a word and then its value, so a person can read it too:
 * app starts an app, the lines after it describe that one. Words this version doesn't know are skipped, so the list can grow.
 */
final class Catalog {
    static final class Entry {
        String pkg = "", name = "", version = "", about = "", url = "", by = "", tip = "", sha = "", date = "", abi = "";
        int code, sdk; long size;
        final List<String> news = new ArrayList<String>();
        /** What a version code is called, for apps such as Pigeon whose own version name says something else. */
        final Map<Integer, String> names = new HashMap<Integer, String>();
        /** What the version on the phone is called. */
        String label(int code, String own) { String n = code == this.code ? version : names.get(code); return n != null ? n : own; }
    }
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
    Entry find(String pkg) { for (Entry e : apps) if (e.pkg.equals(pkg)) return e; return null; }

    static String size(long b) { return b < 100 << 10 ? "under 0.1 MB" : b < 10 << 20 ? String.format(Locale.US, "%.1f MB", b / 1048576.0) : Math.round(b / 1048576.0) + " MB"; }
}
