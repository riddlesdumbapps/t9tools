package com.t9tools.updater;

import java.util.*;

/** How the updating is going. Filled in by the part that does the work, read by the screens. */
final class Job {
    static final int WAITING = 0, LOADING = 1, INSTALLING = 2, ASKING = 3, DONE = 4, FAILED = 5, STOPPED = 6;
    static final class Item {
        final String pkg, name; final long size; volatile int state; volatile long got; volatile String why = "";
        /** It wasn't on the phone before. */
        boolean fresh;
        Item(String p, String n, long s) { pkg = p; name = n; size = s; }
        boolean over() { return state >= DONE; }
    }
    final List<Item> items = new ArrayList<Item>();
    volatile boolean stop;

    Item find(String pkg) { for (Item i : items) if (i.pkg.equals(pkg)) return i; return null; }
    Item now() { for (Item i : items) if (!i.over() && i.state != WAITING) return i; for (Item i : items) if (!i.over()) return i; return null; }
    boolean over() { return now() == null; }
    int count(int state) { int n = 0; for (Item i : items) if (i.state == state) n++; return n; }
    int place() { int n = 1; for (Item i : items) if (i.over()) n++; return Math.min(n, items.size()); }
    /** 0 to 1 for the whole lot, by size, so one big app doesn't look stuck behind small ones. */
    float part() {
        double all = 0, got = 0; for (Item i : items) { double w = i.size + 300000; all += w; got += i.over() ? w : i.state >= INSTALLING ? i.size : Math.min(i.got, i.size); }
        return all == 0 ? 0 : (float) (got / all);
    }
}
