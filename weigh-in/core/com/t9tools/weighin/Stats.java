package com.t9tools.weighin;

import java.util.*;

/**
 * The analysis. Daily weight is noisy (water, salt, food), so everything is based on a smoothed trend:
 *  - trend:    local linear regression with a Gaussian window (about a week either side)
 *  - pace:     recency-weighted regression over the last 6 weeks, with a robust standard error
 *  - forecast: trend now + pace, with a likely date range from the error of the pace
 */
final class Stats {
    static final int NO_DATA = 0, NO_GOAL = 1, LEARNING = 2, STALE = 3, REACHED = 4, STEADY = 5,
            AWAY = 6, ON_TRACK = 7, FAR = 8, LOW_GOAL = 9;
    static final int NONE = Integer.MIN_VALUE;

    static final class Pace { double perDay, se; int n, span; boolean ok, clear; }

    final Store s;
    final int today, n;
    final int[] day;
    final double[] kg, trend;
    double noise;            // typical distance of a weigh-in from the trend
    Pace pace = new Pace();
    int status = NO_DATA, eta = NONE, etaLo = NONE, etaHi = NONE;
    double lo, hi, progress; // slow/fast daily pace, and 0..1 progress from start to goal
    int needEntries, needDays;

    Stats(Store s, int today) {
        this.s = s; this.today = today;
        n = s.kg.size();
        day = new int[n]; kg = new double[n]; trend = new double[n];
        int i = 0;
        for (Map.Entry<Integer, Double> e : s.kg.entrySet()) { day[i] = e.getKey(); kg[i++] = e.getValue(); }
        if (n == 0) return;
        double ss = 0;
        for (i = 0; i < n; i++) { trend[i] = smooth(i); ss += (kg[i] - trend[i]) * (kg[i] - trend[i]); }
        noise = n < 5 ? 0 : Math.sqrt(ss / n);
        pace = pace(42, 21);
        forecast();
    }

    /** How much a weigh-in this many days away counts, worked out once. */
    private static final double[] NEAR = new double[19];
    static { final double sd = 6; for (int i = 0; i < NEAR.length; i++) { double x = i; NEAR[i] = Math.exp(-x * x / (2 * sd * sd)); } }
    private double smooth(int i) {
        final double ridge = 15;
        double sw = 0, sx = 0, sy = 0;
        int a = i, b = i;
        while (a > 0 && day[i] - day[a - 1] <= 18) a--;
        while (b < n - 1 && day[b + 1] - day[i] <= 18) b++;
        for (int j = a; j <= b; j++) {
            double x = day[j] - day[i], w = NEAR[Math.abs(day[j] - day[i])];
            sw += w; sx += w * x; sy += w * kg[j];
        }
        double mx = sx / sw, my = sy / sw, sxx = 0, sxy = 0;
        for (int j = a; j <= b; j++) {
            double x = day[j] - day[i], w = NEAR[Math.abs(day[j] - day[i])];
            sxx += w * (x - mx) * (x - mx); sxy += w * (x - mx) * (kg[j] - my);
        }
        return my - sxy / (sxx + ridge) * mx;
    }

    /** Regression slope over the last `window` days of data; recent days count more when halfLife > 0. */
    Pace pace(int window, double halfLife) {
        Pace p = new Pace();
        if (n == 0) return p;
        int end = day[n - 1], a = n - 1;
        while (a > 0 && end - day[a - 1] < window) a--;
        p.n = n - a; p.span = end - day[a];
        if (p.n < 3) return p;
        double sw = 0, sx = 0, sy = 0, sxx = 0, sxy = 0;
        for (int j = a; j < n; j++) {
            double x = day[j] - end, w = halfLife > 0 ? Math.pow(0.5, -x / halfLife) : 1;
            sw += w; sx += w * x; sy += w * kg[j];
        }
        double mx = sx / sw, my = sy / sw;
        for (int j = a; j < n; j++) {
            double x = day[j] - end, w = halfLife > 0 ? Math.pow(0.5, -x / halfLife) : 1;
            sxx += w * (x - mx) * (x - mx); sxy += w * (x - mx) * (kg[j] - my);
        }
        p.perDay = sxy / sxx;
        double v = 0;
        for (int j = a; j < n; j++) {
            double x = day[j] - end, w = halfLife > 0 ? Math.pow(0.5, -x / halfLife) : 1;
            double r = kg[j] - my - p.perDay * (x - mx);
            v += w * w * r * r * (x - mx) * (x - mx);
        }
        // small-sample correction, then widened because neighbouring days are not independent
        p.se = Math.sqrt(v * p.n / (p.n - 2)) / sxx * 1.7;
        p.ok = p.n >= 5 && p.span >= Math.min(10, window - 5);
        p.clear = p.ok && Math.abs(p.perDay) > 1.28 * p.se && Math.abs(p.perDay) * 7 > 0.001 * now();
        return p;
    }

    double now() { return n == 0 ? 0 : trend[n - 1]; }
    double last() { return n == 0 ? 0 : kg[n - 1]; }
    int lastDay() { return day[n - 1]; }
    double weekly() { return pace.perDay * 7; }
    /** -1 when the goal is to lose, +1 when it is to gain. */
    int dir() {
        double from = s.startKg > 0 ? s.startKg : n > 0 ? kg[0] : s.goalKg;
        return s.goalKg < from ? -1 : 1;
    }
    boolean lowGoal() { return s.goalKg > 0 && s.heightCm > 0 && s.bmi(s.goalKg) < 18.45; }
    /** Goal set at (about) the starting weight: the job is staying put. */
    boolean maintaining() { return s.goalKg > 0 && Math.abs(s.goalKg - (s.startKg > 0 ? s.startKg : n > 0 ? kg[0] : s.goalKg)) < 0.5; }
    double toGo() { return Math.max(0, (s.goalKg - now()) * dir()); }

    private void forecast() {
        if (s.goalKg <= 0) { status = NO_GOAL; return; }
        if (maintaining()) {
            progress = 1;
            status = Math.abs(now() - s.goalKg) < 1.5 ? REACHED : AWAY;
            return;
        }
        double from = s.startKg > 0 ? s.startKg : kg[0];
        progress = Math.abs(s.goalKg - from) < 0.05 ? 1 : (now() - from) / (s.goalKg - from);
        progress = Math.max(0, Math.min(1, progress));
        double left = (s.goalKg - now()) * dir();
        if (left <= 0.05) { status = REACHED; progress = 1; return; }
        if (dir() < 0 && lowGoal()) { status = LOW_GOAL; return; }
        if (today - lastDay() > 21) { status = STALE; return; }
        if (!pace.ok) {
            status = LEARNING;
            needEntries = Math.max(0, 5 - pace.n);
            needDays = Math.max(0, 10 - pace.span);
            return;
        }
        if (!pace.clear) { status = STEADY; return; }
        double v = pace.perDay * dir();
        if (v < 0) { status = AWAY; return; }
        double m = 1.28 * pace.se;
        hi = v + m; lo = v - m;
        double d = left / v;
        if (d > 1095) { status = FAR; return; }
        status = ON_TRACK;
        // The trend is "as of" the last weigh-in; never promise a date that has already gone by.
        eta = Math.max(today + 1, lastDay() + (int) Math.ceil(d));
        etaLo = Math.max(today + 1, lastDay() + (int) Math.ceil(left / hi));
        double slow = lo > 0 ? left / lo : 1e9;
        etaHi = slow > 800 ? NONE : lastDay() + (int) Math.ceil(slow);
        if (etaHi != NONE && etaHi < eta) etaHi = eta;
    }

    /** Trend on any day, straight-lined between weigh-ins. NaN outside the data. */
    double trendAt(int d) {
        if (n == 0 || d < day[0] || d > day[n - 1]) return Double.NaN;
        int i = Arrays.binarySearch(day, d);
        if (i >= 0) return trend[i];
        i = -i - 1;
        double f = (d - day[i - 1]) / (double) (day[i] - day[i - 1]);
        return trend[i - 1] + f * (trend[i] - trend[i - 1]);
    }
    /** Trend change over the last `days` days, NaN when the history is too short. */
    double change(int days) { return n < 2 ? Double.NaN : now() - trendAt(lastDay() - days); }

    int streak() {
        int d = s.kg.containsKey(today) ? today : today - 1, c = 0;
        while (s.kg.containsKey(d)) { d--; c++; }
        return c;
    }
    int bestStreak() {
        int best = 0, c = 0;
        for (int i = 0; i < n; i++) { c = i > 0 && day[i] == day[i - 1] + 1 ? c + 1 : 1; best = Math.max(best, c); }
        return best;
    }
    int loggedInLast(int days) {
        int c = 0;
        for (int i = 0; i < n; i++) if (day[i] > today - days && day[i] <= today) c++;
        return c;
    }
    /** Average distance from the trend for each weekday (Sunday first). NaN when a weekday has under 3 entries. */
    double[] weekdays() {
        double[] t = new double[7]; int[] c = new int[7];
        for (int i = 0; i < n; i++) { int w = Dates.dow(day[i]); t[w] += kg[i] - trend[i]; c[w]++; }
        for (int i = 0; i < 7; i++) t[i] = c[i] < 3 ? Double.NaN : t[i] / c[i];
        return t;
    }
    static final String[] CAT = {"Underweight", "Healthy", "Overweight", "Obese"};
    static int cat(double bmi) {
        bmi = Math.round(bmi * 10) / 10.0; // judge the number the user actually sees
        return bmi < 18.5 ? 0 : bmi < 25 ? 1 : bmi < 30 ? 2 : 3;
    }
}
