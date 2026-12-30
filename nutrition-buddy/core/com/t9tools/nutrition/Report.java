package com.t9tools.nutrition;

import java.util.*;

/**
 * A stretch of days added up for My progress. Averages only use days that look complete (the same rule as History), so half a day never pulls them down,
 * and never today, which isn't over yet. It goes through the log once, so it's kept and only made again when the log or the days change.
 */
final class Report {
    static final int KCAL = 0, PROTEIN = 1, CARBS = 2, FAT = 3, NET = 4, FASTED = 5, WATER = 6;
    static final class Day { boolean any, whole; int n, fast, water; final double[] v = new double[4]; double net; }
    static final class Item { String name; int n; double kcal, protein, net; }
    static final class Bar { int from, to; double v = Double.NaN; String label = ""; boolean today; }
    final Data d; final int from, to, today; final Day[] days;      // from up to, and not including, to
    int logged, full, fasts, fasted, fastAvg, watered, under, streak; final double[] avg = new double[5]; double glasses;
    final double[] listed = new double[3], extra = new double[3], meal = new double[4], week = new double[7]; final int[] weekN = new int[7]; int mealN, first = -1, last = -1;       // extra: fibre, sugar and sodium a day. listed: the share of calories from foods that say
    final Map<String, Item> foods = new HashMap<String, Item>();

    Report(Data data, int a, int b, int t) {
        d = data; from = a; to = Math.max(a, b); today = t; days = new Day[to - from]; int[] kinds = new int[days.length], early = new int[days.length], late = new int[days.length]; double[][] ex = new double[days.length][3], by = new double[days.length][4]; double[] known = new double[3]; double all = 0;
        for (int i = 0; i < days.length; i++) { days[i] = new Day(); early[i] = -1; }
        for (Data.Entry e : d.between(from, to)) {
            int i = e.day() - from; Day x = days[i]; double k = z(e.kcal); x.any = true; x.n++; kinds[i] |= 1 << e.meal; x.v[0] += k; x.v[1] += z(e.protein); x.v[2] += z(e.carbs); x.v[3] += z(e.fat); x.net += e.net(); by[i][e.meal] += k; int m = Dates.mod(e.at, 1440); if (k >= 10) { if (early[i] < 0) early[i] = m; late[i] = m; }
            if (from + i >= today) continue; double[] q = {e.fiber, e.sugar, e.sodium}; all += k; for (int j = 0; j < 3; j++) if (!Double.isNaN(q[j])) { ex[i][j] += q[j]; known[j] += k; }
            Item f = foods.get(e.name); if (f == null) { foods.put(e.name, f = new Item()); f.name = e.name; } f.n++; f.kcal += k; f.protein += z(e.protein); f.net += e.net();
        }
        int run = 0, fs = 0, ls = 0, fn = 0;
        for (int i = 0; i < days.length; i++) {
            Day x = days[i]; int day = from + i; x.whole = x.v[0] >= d.kcal * .5 || x.n >= 3 && Integer.bitCount(kinds[i]) >= 2; x.water = d.water(day); if (d.fasting && x.any) x.fast = d.fastOn(day); if (day >= today) continue;
            if (x.any) { logged++; run++; streak = Math.max(streak, run); if (d.keto && x.net <= d.ketoLimit + .05) under++; } else run = 0; if (x.water > 0) { watered++; glasses += x.water; } if (x.fast >= 240) { fasts++; fastAvg += x.fast; if (x.fast >= d.fastLen() - 30) fasted++; }
            if (!x.whole) continue; full++; for (int j = 0; j < 4; j++) { avg[j] += x.v[j]; meal[j] += by[i][j]; } avg[4] += x.net; for (int j = 0; j < 3; j++) extra[j] += ex[i][j]; int w = Dates.dow(day); week[w] += x.v[0]; weekN[w]++; if (early[i] >= 0) { fn++; fs += early[i]; ls += late[i]; }
        }
        if (full > 0) { for (int j = 0; j < 5; j++) avg[j] /= full; for (int j = 0; j < 4; j++) meal[j] /= full; for (int j = 0; j < 3; j++) extra[j] /= full; } if (fasts > 0) fastAvg /= fasts; if (watered > 0) glasses /= watered; for (int i = 0; i < 7; i++) if (weekN[i] > 0) week[i] /= weekN[i];
        for (int j = 0; j < 3; j++) listed[j] = all > 0 ? known[j] / all : 0; if (fn > 0) { first = fs / fn; last = ls / fn; }
    }
    private static double z(double v) { return Double.isNaN(v) ? 0 : v; }

    /** Average on weekdays or at weekends, or -1. */
    double part(boolean weekend) { double s = 0; int n = 0; for (int i = 0; i < 7; i++) if ((i == 0 || i == 6) == weekend) { s += week[i] * weekN[i]; n += weekN[i]; } return n < 2 ? -1 : s / n; }
    /** The most often logged, or the ones that add the most. by: 0 times, 1 calories, 2 protein, 3 net carbs. */
    List<Item> top(final int by, int most) {
        List<Item> l = new ArrayList<Item>(foods.values()); Collections.sort(l, new Comparator<Item>() { @Override public int compare(Item a, Item b) { int c = Double.compare(worth(b, by), worth(a, by)); return c != 0 ? c : a.name.compareTo(b.name); } });
        while (!l.isEmpty() && (l.size() > most || worth(l.get(l.size() - 1), by) <= 0)) l.remove(l.size() - 1); return l;
    }
    static double worth(Item i, int by) { return by == 0 ? i.n : by == 1 ? i.kcal : by == 2 ? i.protein : i.net; }

    // ---------------------------------------------------------------- bars
    private double value(int what, int a, int b) {
        double s = 0; int n = 0; boolean one = b - a == 1; for (int t = Math.max(a, from); t < Math.min(b, to); t++) { if (!one && t >= today) continue; Day x = days[t - from]; double v;
            if (what == FASTED) { if (x.fast < 240) continue; v = x.fast; } else if (what == WATER) { if (x.water == 0) continue; v = x.water; } else { if (one ? !x.any : !x.whole) continue; v = what == NET ? x.net : x.v[what]; } s += v; n++; }
        return n == 0 ? Double.NaN : s / n;
    }
    /** One for each day up to a month, for each week up to about three, then for each month, and for each year when it's been long. Days are as they were, the rest are averages. */
    List<Bar> bars(int what) {
        List<Bar> l = new ArrayList<Bar>(); int len = to - from;
        if (len <= 32) for (int t = from; t < to; t++) add(l, what, t, t + 1, len <= 8 ? t == today ? "Today" : Dates.DOW[Dates.dow(t)] : (t - from) % 7 == 0 ? Dates.md(t) : "");
        else if (len <= 100) for (int b = Math.min(to, today), n = 0; b > from + 3; b -= 7, n++) { Bar x = make(what, Math.max(from, b - 7), b); x.label = n % 4 == 0 ? Dates.md(x.from) : ""; l.add(0, x); }
        else { int t = from, months = len / 30; boolean years = months > 30; while (t < to) { int[] p = Dates.parts(t); int e = Math.min(to, years ? Dates.of(p[0] + 1, 1, 1) : p[1] == 12 ? Dates.of(p[0] + 1, 1, 1) : Dates.of(p[0], p[1] + 1, 1)); String m = Dates.md(t).substring(0, 3); add(l, what, t, e, years ? "" + p[0] : months > 13 ? p[1] % 6 == 1 ? m : "" : m.substring(0, 1)); t = e; } }
        return l;
    }
    private Bar make(int what, int a, int b) { Bar x = new Bar(); x.from = a; x.to = b; x.v = value(what, a, b); x.today = b - a == 1 && a == today; return x; }
    private void add(List<Bar> l, int what, int a, int b, String t) { Bar x = make(what, a, b); x.label = t; l.add(x); }

    /** The first and the last weight between these days, each averaged over a few weigh-ins so that one odd morning doesn't count. Null without two. */
    static double[] weights(Data d, int a, int b) {
        List<Double> l = new ArrayList<Double>(d.kilos.subMap(a, Math.max(a, b)).values()); int n = l.size(); if (n < 2) return null; int k = Math.max(1, Math.min(3, n / 3)); double x = 0, y = 0; for (int i = 0; i < k; i++) { x += l.get(i); y += l.get(n - 1 - i); } return new double[]{x / k, y / k};
    }
}
