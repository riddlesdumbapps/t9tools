package com.t9tools.weighin;

/** Weight over time: weigh-ins, trend, forecast with its likely range, and the goal line. */
final class Chart {
    static final int BLUE = 0xFF257DE0, SKY = 0xFF84B9F3, ORANGE = 0xFFF47230, PEACH = 0xFFFDE3D6, VIOLET = 0xFF6A4CE2,
            INK = 0xFF000000, SUB = 0xFF444444, GRID = 0xFFE7E7E7;
    static final int[] DAYS = {30, 91, 182, 365, 0};
    static final String[] NAMES = {"1 month", "3 months", "6 months", "1 year", "All time"};

    static void legend(Gfx g, float x, float y, boolean forecast, boolean goal) {
        float s = 11.5f;
        g.dot(x + 4, y - 4, 2.6f, SKY); x += 10;
        g.text("Weigh-in", x, y, s, false, INK, Gfx.LEFT); x += g.measure("Weigh-in", s, false) + 8;
        g.line(x, y - 4, x + 12, y - 4, 2, BLUE); x += 15;
        g.text("Trend", x, y, s, false, INK, Gfx.LEFT); x += g.measure("Trend", s, false) + 8;
        if (forecast) {
            dash(g, x, y - 4, x + 14, y - 4, 2, ORANGE); x += 17;
            g.text("Forecast", x, y, s, false, INK, Gfx.LEFT);
        }
    }

    /** Returns true when a forecast was drawn. cursor = index of the picked weigh-in, or -1. */
    static boolean draw(Gfx g, float x, float y, float w, float h, Stats st, int range, int cursor) {
        Store s = st.s;
        int first = st.day[0], end = Math.max(st.today, st.lastDay());
        int start = DAYS[range] == 0 ? first : Math.max(first, end - DAYS[range]);
        if (end - start < 14) start = end - 14;
        int span = end - start, stop = end;
        boolean fc = st.status == Stats.ON_TRACK;
        if (fc) {
            int need = st.eta - end;
            stop = end + (need < span * 0.6 ? need + Math.max(2, span / 12) : (int) (span * 0.35));
        }
        double lo = 1e9, hi = -1e9;
        for (int i = 0; i < st.n; i++) if (st.day[i] >= start) {
            lo = Math.min(lo, Math.min(st.kg[i], st.trend[i])); hi = Math.max(hi, Math.max(st.kg[i], st.trend[i]));
        }
        if (hi < lo) { lo = hi = st.now(); }
        double edge = st.now();
        if (fc) {
            edge = toward(st, stop, st.pace.perDay);
            lo = Math.min(lo, edge); hi = Math.max(hi, edge);
        }
        double base = Math.max(1.5, hi - lo);
        boolean goalIn = s.goalKg > 0 && Math.max(hi, s.goalKg) - Math.min(lo, s.goalKg) <= base * 2.1;
        if (goalIn) { lo = Math.min(lo, s.goalKg); hi = Math.max(hi, s.goalKg); }
        double mid = (lo + hi) / 2, half = Math.max(0.8, (hi - lo) / 2) * 1.1;
        lo = mid - half; hi = mid + half;

        // y scale in the user's unit
        double ulo = s.show(lo), uhi = s.show(hi), step = 100;
        double[] steps = {0.5, 1, 2, 5, 10, 20, 50};
        int want = Math.max(4, (int) (h / 34));
        for (double q : steps) if ((uhi - ulo) / q <= want) { step = q; break; }
        float fs = 11.5f, left = 0;
        for (double v = Math.ceil(ulo / step) * step; v <= uhi + 1e-9; v += step) left = Math.max(left, g.measure(lab(v, step), fs, false));
        left += 5;
        float px = x + left, pw = w - left - 5, ph = h - 16;
        for (double v = Math.ceil(ulo / step) * step; v <= uhi + 1e-9; v += step) {
            float yy = y + (float) ((uhi - v) / (uhi - ulo)) * ph;
            g.line(px, yy, x + w, yy, 0.6f, GRID);
            g.text(lab(v, step), px - 4, yy + 4, fs, false, SUB, Gfx.RIGHT);
        }
        View vw = new View(px, y, pw, ph, start, stop, lo, hi);
        xAxis(g, vw, y + h - 2, start, stop, fs, x + w);
        g.line(px, y + ph, x + w, y + ph, 0.8f, 0xFFC2C2C2);

        g.clip(px - 3, y - 3, x + w - px + 6, ph + 6);
        if (fc) {
            float x0 = vw.x(st.lastDay()), y0 = vw.y(st.now());
            int N = 12; float[] p = new float[(N + 1) * 4];
            for (int i = 0; i <= N; i++) {
                double d = st.lastDay() + (stop - st.lastDay()) * i / (double) N;
                p[i * 2] = vw.x(d); p[i * 2 + 1] = vw.y(toward(st, d, st.hi * st.dir()));
                int j = 2 * N + 1 - i;
                p[j * 2] = vw.x(d); p[j * 2 + 1] = vw.y(toward(st, d, Math.max(0, st.lo) * st.dir()));
            }
            g.fill(p, 2 * N + 2, PEACH);
            double cut = Math.min(stop, st.lastDay() + st.toGo() / Math.abs(st.pace.perDay));
            dash(g, x0, y0, vw.x(cut), vw.y(toward(st, cut, st.pace.perDay)), 1.8f, ORANGE);
        }
        if (goalIn) g.line(px, vw.y(s.goalKg), x + w, vw.y(s.goalKg), 1.3f, VIOLET);

        int a = 0; while (a < st.n - 1 && st.day[a] < start) a++;
        int shown = st.n - a;
        float r = shown > 200 ? 1.1f : shown > 70 ? 1.6f : 2.4f;
        for (int i = a; i < st.n; i++) if (st.day[i] >= start) g.dot(vw.x(st.day[i]), vw.y(st.kg[i]), r, SKY);
        int b = Math.max(0, a - 1);
        float[] p = new float[(st.n - b) * 2];
        boolean dense = shown > 400; int m = 0;      // with years on screen, the line skips steps too small to see
        for (int i = b; i < st.n; i++) { float dx = vw.x(st.day[i]); if (dense && m > 0 && i < st.n - 1 && dx - p[m * 2 - 2] < 0.4f) continue; p[m * 2] = dx; p[m * 2 + 1] = vw.y(st.trend[i]); m++; }
        if (m > 1) g.path(p, m, 2f, BLUE);
        g.unclip();

        if (s.goalKg > 0) {
            String t = "Goal " + s.fmt(s.goalKg);
            float tw = g.measure(t, fs, true), ty;
            if (goalIn) { ty = vw.y(s.goalKg) - 4; if (ty < y + 9) ty = vw.y(s.goalKg) + 12; }
            else { boolean below = s.goalKg < lo; ty = below ? y + ph - 4 : y + 10; t += below ? " (lower)" : " (higher)"; tw = g.measure(t, fs, true); }
            // sit on the side with less data near the goal line
            boolean onLeft = goalIn ? st.dir() < 0 || st.n < 2 : s.goalKg < lo ;
            float tx = onLeft ? px + 3 : x + w - tw - 2;
            g.round(tx - 2, ty - 10, tw + 4, 13, 2, 0xE6FFFFFF);
            g.text(t, tx, ty, fs, true, VIOLET, Gfx.LEFT);
        }
        if (cursor >= 0 && cursor < st.n && st.day[cursor] >= start) {
            float cx = vw.x(st.day[cursor]);
            g.line(cx, y, cx, y + ph, 1, INK);
            g.dot(cx, vw.y(st.trend[cursor]), 3.6f, 0xFFFFFFFF); g.dot(cx, vw.y(st.trend[cursor]), 2.6f, BLUE);
            g.dot(cx, vw.y(st.kg[cursor]), 4.4f, 0xFFFFFFFF); g.dot(cx, vw.y(st.kg[cursor]), 3.4f, INK);
        }
        return fc;
    }
    private static String lab(double v, double step) { return step < 1 ? Store.one(v) : "" + Math.round(v); }
    /** Weight on day d at a given daily pace, never past the goal. */
    private static double toward(Stats st, double d, double perDay) {
        double k = st.now() + perDay * (d - st.lastDay());
        return st.dir() < 0 ? Math.max(k, st.s.goalKg) : Math.min(k, st.s.goalKg);
    }
    private static final class View {
        final float px, py, pw, ph; final double a, b, lo, hi;
        View(float px, float py, float pw, float ph, double a, double b, double lo, double hi) {
            this.px = px; this.py = py; this.pw = pw; this.ph = ph; this.a = a; this.b = b; this.lo = lo; this.hi = hi;
        }
        float x(double d) { return px + 3 + (float) ((d - a) / (b - a)) * (pw - 3); }
        float y(double k) { return py + (float) ((hi - k) / (hi - lo)) * ph; }
    }
    private static void xAxis(Gfx g, View v, float y, int start, int stop, float fs, float right) {
        int span = stop - start; float lastEnd = -99;
        if (span <= 75) {
            int k = span <= 16 ? 5 : span <= 32 ? 10 : span <= 50 ? 14 : 21;
            for (int d = start; d <= stop; d += k) lastEnd = tick(g, v, d, Dates.md(d), y, fs, right, lastEnd);
        } else {
            int m = span <= 130 ? 1 : span <= 260 ? 2 : span <= 480 ? 3 : span <= 800 ? 6 : 12 * (1 + span / 1900);
            int[] p = Dates.parts(start); int mi = p[0] * 12 + p[1] - 1;
            if (p[2] > 1) mi++;
            while (mi % m != 0) mi++;
            for (; ; mi += m) {
                int d = Dates.of(mi / 12, mi % 12 + 1, 1);
                if (d > stop) break;
                String t = m >= 12 ? "" + mi / 12 : span > 400 || mi % 12 == 0 && m > 1 ? Dates.MON[mi % 12] + " \u2019" + (mi / 12 % 100 < 10 ? "0" : "") + mi / 12 % 100 : Dates.MON[mi % 12];
                lastEnd = tick(g, v, d, t, y, fs, right, lastEnd);
            }
        }
    }
    private static float tick(Gfx g, View v, int d, String t, float y, float fs, float right, float lastEnd) {
        float tw = g.measure(t, fs, false), cx = v.x(d), tx = Math.max(v.px, Math.min(right - tw, cx - tw / 2));
        if (tx < lastEnd + 6) return lastEnd;
        g.line(cx, v.py + v.ph, cx, v.py + v.ph + 3, 0.8f, 0xFFC2C2C2);
        g.text(t, tx, y, fs, false, SUB, Gfx.LEFT);
        return tx + tw;
    }
    static void dash(Gfx g, float x1, float y1, float x2, float y2, float sw, int c) {
        double len = Math.hypot(x2 - x1, y2 - y1);
        for (double t = 0; t < len; t += 7) {
            double u = Math.min(len, t + 4);
            g.line(x1 + (float) ((x2 - x1) * t / len), y1 + (float) ((y2 - y1) * t / len),
                    x1 + (float) ((x2 - x1) * u / len), y1 + (float) ((y2 - y1) * u / len), sw, c);
        }
    }
}
