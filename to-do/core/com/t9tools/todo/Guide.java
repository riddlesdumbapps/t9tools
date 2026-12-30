package com.t9tools.todo;

import java.util.*;

/**
 * Shared by the T9Tools apps: the labels above the three soft keys, the screen that sets those keys up, and the tour that
 * shows people around. The tour draws the app's real screens with made-up data, so it always matches the app.
 */
final class Guide {
    /** What the app does for the guide. */
    interface Owner {
        boolean phoneHasSoft();
        /** 1: has soft keys, 2: has none. */
        void softDone(int state, int[] codes, boolean first);
        void tourBegin();
        int tourSteps();
        /** Puts the right screen up and says what to point at. */
        Step tourShow(int i);
        void tourEnd();
    }
    static final class Step {
        final String title, text; int[] ids = {}; float[] box; boolean keys;
        Step(String t, String x) { title = t; text = x; }
        /** Points at rows or buttons by their number. */
        Step at(int... i) { ids = i; return this; }
        Step area(float[] b) { box = b; return this; }
        /** Points at the soft key labels. */
        Step keys() { keys = true; return this; }
    }
    static final float BAR = 27;
    static final int UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, OK = 14, BACK = 15, SOFT = 20;
    static final int OFF = 0, ASK = 1, PRESS = 2, TOUR = 3;
    private static final int INK = 0xFF000000, SUB = 0xFF444444, WHITE = 0xFFFFFFFF, LINE = 0xFFC8C8C8, BLUE = 0xFF1B64BE, GREEN = 0xFF0B7A20;

    private final Owner app; private final String name; int mode = OFF, step; private int row; private boolean first; private Step now;
    private final int[] teach = new int[3]; private final List<float[]> taps = new ArrayList<float[]>();
    Guide(Owner a, String appName) { app = a; name = appName; }
    boolean on() { return mode != OFF; }
    boolean touring() { return mode == TOUR; }
    boolean waitingForKey() { return mode == PRESS; }

    void setUp(boolean firstStart) { mode = ASK; first = firstStart; row = 0; step = 0; }
    void tour() { mode = TOUR; app.tourBegin(); step = 0; now = app.tourShow(0); }
    /** Leaves at once, for example when something is shared to the app. */
    void quit() { if (mode == TOUR) app.tourEnd(); mode = OFF; }
    private void done(int state) { mode = OFF; app.softDone(state, teach.clone(), first); }

    void key(int k) {
        if (mode == ASK) {
            if (k == UP) row = 0; else if (k == DOWN) row = 1;
            else if (k == SOFT || k == SOFT + 2 || (k == OK || k == SOFT + 1) && row == 0) { mode = PRESS; step = 0; Arrays.fill(teach, 0); }
            else if (k == OK || k == SOFT + 1) { Arrays.fill(teach, 0); done(2); }
            else if (k == BACK) { if (first) { Arrays.fill(teach, 0); done(app.phoneHasSoft() ? 1 : 2); } else mode = OFF; }
        } else if (mode == PRESS) {
            if (k == BACK) { mode = ASK; row = 0; } else if (k == OK) taught(0);
        } else {
            if (k == BACK || k == SOFT + 2 && !now.keys) { quit(); return; }
            if ((k == LEFT || k == UP || k == SOFT && !now.keys)) { if (step > 0) now = app.tourShow(--step); }
            else if (k == OK || k == RIGHT || k == DOWN || k >= SOFT && k <= SOFT + 2) { if (step == app.tourSteps() - 1) quit(); else now = app.tourShow(++step); }
        }
    }
    /** Any key pressed while the setup is waiting for one. */
    void teachKey(int code) {
        if (mode != PRESS || !SoftKeys.teachable(code)) return;
        for (int i = 0; i < step; i++) if (teach[i] == code) return;
        taught(code);
    }
    private void taught(int code) { teach[step++] = code; if (step == 3) done(teach[0] == 0 && teach[1] == 0 && teach[2] == 0 ? 2 : 1); }
    /** False when the tap wasn't on anything here. */
    void tap(float x, float y) {
        if (mode == TOUR && y < taps.get(0)[1]) { key(OK); return; }
        for (float[] t : taps) if (x >= t[0] && y >= t[1] && x <= t[0] + t[2] && y <= t[1] + t[3]) { int c = (int) t[4]; if (c >= 1000) key(SOFT + c - 1000); else { row = c; key(OK); } return; }
    }

    /** What the soft keys do while the guide is up. */
    String[] words(String[] real) { return mode != TOUR ? new String[]{"", "", ""} : now.keys ? real : new String[]{step > 0 ? "Previous" : "", step == app.tourSteps() - 1 ? "Finish" : "Next", "Leave"}; }

    // ---------------------------------------------------------------- drawing
    /** The three labels, right above the keys they belong to. `hot` is picked with the arrows, or -1. */
    static void bar(Gfx g, String[] l, int hot, List<float[]> taps) {
        if (g instanceof You) {
            You u = (You) g; float w = (g.width() - 12) / 3, y = g.height() - BAR; g.rect(0, y, g.width(), BAR, WHITE);
            for (int i = 0; i < 3; i++) if (!l[i].isEmpty()) { u.button(3 + i * (w + 3), y + 2, w, BAR - 5, l[i], hot == i); taps.add(new float[]{i * g.width() / 3, y, g.width() / 3, BAR, 1000 + i}); }
            return;
        }
        float W = g.width(), y = g.height() - BAR, cw = W / 3; g.rect(0, y, W, BAR, 0xFFF0F0F0); g.line(0, y, W, y, 0.8f, LINE);
        for (int i = 0; i < 3; i++) {
            float x = i * cw; if (i > 0 && hot != i && hot != i - 1 && !(l[i].isEmpty() && l[i - 1].isEmpty())) g.line(x, y + 7, x, y + BAR - 7, 0.8f, LINE);
            if (l[i].isEmpty()) continue; if (hot == i) g.round(x + 2, y + 3, cw - 4, BAR - 6, 5, BLUE);
            float z = 14; while (g.measure(l[i], z, true) > cw - 8) z -= .25f; g.text(l[i], x + cw / 2, y + 18.5f, z, true, hot == i ? WHITE : INK, Gfx.CENTER); taps.add(new float[]{x, y, cw, BAR, 1000 + i});
        }
    }
    private float para(Gfx g, String t, float y, float z, int c) { for (String l : App.wrap(g, t, g.width() - 24, z)) { y += z + 4; g.text(l, g.width() / 2, y, z, false, c, Gfx.CENTER); } return y; }
    void drawSetup(Gfx g) {
        boolean you = g instanceof You; float W = g.width(), H = g.height(); taps.clear(); g.rect(0, 0, W, H, WHITE);
        g.text(first ? "Welcome to " + name : "Soft keys", you ? 12 : 8, 20, 17, true, INK, Gfx.LEFT); if (!you) g.line(0, 28, W, 28, 0.8f, LINE);
        boolean tight = H < 350; float y = tight ? 34 : 52;
        if (mode == ASK) {
            y = para(g, app.phoneHasSoft() ? "This phone has three soft keys, right under the screen." : "Does your phone have soft keys? They're the two or three keys right under the screen.", y, 16, INK);
            y = para(g, app.phoneHasSoft() ? "Press each one once so " + name + " knows which is which." : "They're often blank, because what they do changes.", y + 6, 13, SUB) + (tight ? 12 : 20);
            keys(g, y, -1); y += 28 + (tight ? 12 : 22); String[] o = {app.phoneHasSoft() ? "Set them up" : "Yes, set them up", app.phoneHasSoft() ? "Don't use them" : "No, it doesn't"};
            for (int i = 0; i < 2; i++) { boolean on = row == i; if (you) ((You) g).button(20, y, W - 40, 30, o[i], on); else { g.round(20, y, W - 40, 30, 5, on ? BLUE : WHITE); if (!on) g.outline(20, y, W - 40, 30, 5, .8f, 0xFF8A8A8A); g.text(o[i], W / 2, y + 20, 14.5f, true, on ? WHITE : INK, Gfx.CENTER); } taps.add(new float[]{20, y, W - 40, 30, i}); y += 36; }
            if (!tight || !first) g.text(first ? "Up and down choose, OK picks" : "OK: choose \u00b7 Back: leave as is", W / 2, Math.min(H - 8, y + 14), 12.5f, false, SUB, Gfx.CENTER);
        } else {
            y = para(g, "Press the " + new String[]{"left", "middle", "right"}[step] + " key under the screen", y, 17, INK) + 24; keys(g, y, step);
            para(g, "No key there? OK skips it.\nBack goes back.", y + 46, 13, SUB);
        }
    }
    private void keys(Gfx g, float y, int at) {
        float cw = 56, x0 = (g.width() - 3 * cw - 16) / 2;
        for (int i = 0; i < 3; i++) { float x = x0 + i * (cw + 8); boolean ok = at > i && teach[i] != 0; float q = g instanceof You ? 14 : 6; g.round(x, y, cw, 28, q, i == at ? BLUE : ok ? GREEN : WHITE); g.outline(x, y, cw, 28, q, .8f, 0xFF8A8A8A); if (ok) g.path(new float[]{x + 21, y + 14, x + 26, y + 19, x + 35, y + 9}, 3, 2.5f, WHITE); }
    }
    /** Dims everything but the part being explained, and puts the words beside it. */
    void drawTour(Gfx g, List<float[]> rows, String[] real, boolean soft, boolean bar) {
        float W = g.width(), H = g.height() - (bar ? BAR : 0); float[] r = now.box;
        for (float[] t : rows) for (int id : now.ids) if ((int) t[4] == id) r = r == null ? new float[]{t[0], t[1], t[2], t[3]} : new float[]{Math.min(r[0], t[0]), Math.min(r[1], t[1]), Math.max(r[0] + r[2], t[0] + t[2]) - Math.min(r[0], t[0]), Math.max(r[1] + r[3], t[1] + t[3]) - Math.min(r[1], t[1])};
        int dim = 0x8C000000;
        if (r == null) g.rect(0, 0, W, H, dim);
        else {
            float x0 = Math.max(1.5f, r[0]), y0 = Math.max(1.5f, r[1]), x1 = Math.min(W - 1.5f, r[0] + r[2]), y1 = Math.min(H - 1.5f, r[1] + r[3]); r = new float[]{x0, y0, x1 - x0, y1 - y0};
            g.rect(0, 0, W, y0, dim); g.rect(0, y1, W, H - y1, dim); g.rect(0, y0, x0, y1 - y0, dim); g.rect(x1, y0, W - x1, y1 - y0, dim); g.outline(x0, y0, x1 - x0, y1 - y0, 3, 3, ORANGE);
        }
        List<String> ls = App.wrap(g, now.text, W - 40, 14); float lh = 18, h = 30 + ls.size() * lh + 25, top, y;
        if (r == null) y = (H - h) / 2; else { float below = H - r[1] - r[3], above = r[1]; y = below >= h + 8 ? r[1] + r[3] + 5 : above >= h + 8 ? above - h - 5 : below >= above ? H - h - 4 : 4; }
        if (now.keys && soft) y = H - h - 8;
        boolean you = g instanceof You; g.round(8, y, W - 16, h, you ? 16 : 7, WHITE); if (!you) g.outline(8, y, W - 16, h, 7, 1.2f, LINE);
        String n = step + 1 + " of " + app.tourSteps(); float z = 15.5f; while (g.measure(now.title, z, true) > W - 50 - g.measure(n, 12, false)) z -= .25f;
        g.text(now.title, 20, y + 21, z, true, INK, Gfx.LEFT); g.text(n, W - 20, y + 20.5f, 12, false, SUB, Gfx.RIGHT);
        for (int i = 0; i < ls.size(); i++) g.text(ls.get(i), 20, y + 41 + i * lh, 14, false, INK, Gfx.LEFT);
        g.text(step == app.tourSteps() - 1 ? "OK: finish" : "OK: next \u00b7 Back: leave", W / 2, y + h - 9, 12, false, SUB, Gfx.CENTER);
        taps.clear(); if (!bar) { taps.add(new float[]{0, H, 0, 0, 0}); return; }
        bar(g, words(real), you && !now.keys ? 1 : -1, taps); if (now.keys) g.outline(1.5f, H + 1.5f, W - 3, BAR - 3, 3, 3, ORANGE);
        if (taps.isEmpty()) taps.add(new float[]{0, H, 0, 0, 0});
    }
    private static final int ORANGE = 0xFFF47230;
}
