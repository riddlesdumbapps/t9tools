package com.t9tools.atlas;

import java.util.ArrayList;
import java.util.List;

/** One screen. The one on top of the stack gets the keys and draws itself; Back always leaves it. */
abstract class Page {
    static final int STAR = 10, POUND = 11, UP = 20, DOWN = 21, LEFT = 22, RIGHT = 23, OK = 24, BACK = 25, SOFT = 30;
    final MainActivity a; Page(MainActivity a) { this.a = a; }
    /** Left, middle and right labels. The middle one is the same as OK. */
    abstract String[] soft();
    abstract void draw(G g);
    void key(int k) { if (k == BACK) a.pop(); }
    /** True while the map shows behind this page. */
    boolean map() { return false; }
    boolean typing() { return false; }
    /** Shown on top, for the first time or again. */
    void shown() { }
    void gone() { }
    /** How much of the map this page covers, in drawing units, above and below (without the soft keys). */
    float top() { return 0; }
    float bottom() { return 0; }

    static final class Row {
        final String label; String sub = "", value = ""; Runnable act; float part = -1; boolean head, strong;
        Row(String l) { label = l; }
        Row sub(String s) { sub = s == null ? "" : s; return this; }
        Row value(String s) { value = s == null ? "" : s; return this; }
        Row does(Runnable r) { act = r; return this; }
        static Row head(String l) { Row r = new Row(l); r.head = true; return r; }
    }
    /** A page that's a list. Number keys open the first nine rows straight away. */
    static abstract class Listing extends Page {
        String title; List<Row> rows = new ArrayList<>(); int sel = -1; private float scroll; boolean numbers = true;
        Listing(MainActivity a, String t) { super(a); title = t; }
        abstract void fill(List<Row> r);
        String empty() { return "Nothing here yet"; }
        void refresh() { List<Row> r = new ArrayList<>(); fill(r); rows = r; if (sel >= rows.size()) sel = rows.size() - 1; if (sel < 0 || rows.get(sel).act == null) sel = step(sel < 0 ? -1 : sel, 1); a.redraw(); }
        @Override void shown() { refresh(); }
        private int step(int from, int d) { int n = rows.size(); for (int i = 1; i <= n; i++) { int j = ((from + d * i) % n + n) % n; if (rows.get(j).act != null) return j; } return -1; }
        Row row() { return sel >= 0 && sel < rows.size() ? rows.get(sel) : null; }
        private int nth(int n) { for (int i = 0; i < rows.size(); i++) if (rows.get(i).act != null && --n == 0) return i; return -1; }
        @Override String[] soft() { return new String[]{"", row() == null ? "" : "Choose", ""}; }
        @Override void key(int k) {
            if (k == UP || k == DOWN) { if (!rows.isEmpty()) sel = step(sel < 0 ? 0 : sel, k == UP ? -1 : 1); }
            else if (k == OK || k == SOFT + 1) { Row r = row(); if (r != null) { r.act.run(); return; } }
            else if (numbers && k >= 1 && k <= 9) { int i = nth(k); if (i >= 0) { sel = i; rows.get(i).act.run(); return; } }
            else { super.key(k); return; }
            a.redraw();
        }
        float top0(G g) { g.text(g.fit(title, 216, 17, true), 12, 21, 17, true, g.look.text, G.LEFT); return 30; }
        float h(Row r) { return r.head ? 22 : (r.sub.isEmpty() ? 30 : 41) + (r.part >= 0 ? 7 : 0); }
        @Override void draw(G g) {
            g.rect(0, 0, G.W, g.H, g.look.surface); float y0 = top0(g), view = g.H - G.BAR - y0, all = 0, at = 0;
            if (rows.isEmpty()) { g.para(empty(), 120, y0 + 30, 200, 15, false, g.look.soft, G.CENTER, 8); return; }
            for (int i = 0; i < rows.size(); i++) { if (i < sel) at += h(rows.get(i)); all += h(rows.get(i)); }
            float sh = sel >= 0 ? h(rows.get(sel)) : 0, pre = sel > 0 && rows.get(sel - 1).head ? 22 : 0;
            if (at - pre < scroll) scroll = at - pre; if (at + sh > scroll + view) scroll = at + sh - view; scroll = Math.max(0, Math.min(scroll, all - view));
            g.c.save(); g.c.clipRect(0, y0, G.W, y0 + view); float y = y0 - scroll; int n = 0;
            for (int i = 0; i < rows.size(); i++) {
                Row r = rows.get(i); float h = h(r); if (r.act != null) n++;
                if (y + h > y0 && y < y0 + view) row(g, r, y, h, i == sel, numbers && r.act != null && n <= 9 ? n : 0);
                y += h;
            }
            g.c.restore();
            if (all > view) { float b = view * view / all; g.round(237, y0 + (view - b) * scroll / (all - view), 2, b, 1, g.look.faint); }
        }
        void row(G g, Row r, float y, float h, boolean on, int n) {
            Look l = g.look; if (r.head) { g.text(r.label, 12, y + 16, 13, true, l.primary, G.LEFT); return; }
            g.round(4, y + 1, 231, h - 2, on ? 13 : 8, on ? l.pick : l.card); float x = 13; int main = on ? l.onPick : l.text, quiet = on ? l.onPick : l.soft;
            if (numbers) { if (n > 0) g.text("" + n, 13, y + 19, 11.5f, false, quiet, G.CENTER); x = 22; }
            float vw = r.value.isEmpty() ? 0 : g.measure(r.value, 13, false) + 8;
            g.text(g.fit(r.label, 226 - x - vw, 15.5f, r.strong), x, y + 20.5f, 15.5f, r.strong, main, G.LEFT); if (vw > 0) g.text(r.value, 227, y + 20, 13, false, quiet, G.RIGHT);
            if (!r.sub.isEmpty()) g.text(g.fit(r.sub, 226 - x, 12.5f, false), x, y + 34.5f, 12.5f, false, quiet, G.LEFT);
            if (r.part >= 0) { g.round(x, y + h - 9, 226 - x, 4, 2, on ? l.card : l.track); g.round(x, y + h - 9, Math.max(4, (226 - x) * r.part), 4, 2, l.primary); }
        }
    }
    /** A question with a yes. Back is always no. */
    static final class Ask extends Page {
        private final String title, text, yes, other; private final Runnable go, alt;
        Ask(MainActivity a, String t, String x, String y, Runnable go) { this(a, t, x, y, go, "", null); }
        Ask(MainActivity a, String t, String x, String y, Runnable go, String other, Runnable alt) { super(a); title = t; text = x; yes = y; this.go = go; this.other = other; this.alt = alt; }
        @Override String[] soft() { return new String[]{other, yes, ""}; }
        @Override void key(int k) { if (k == OK || k == SOFT + 1) { a.pop(); if (go != null) go.run(); } else if (k == SOFT && alt != null) { a.pop(); alt.run(); } else super.key(k); }
        @Override void draw(G g) { g.rect(0, 0, G.W, g.H, g.look.surface); g.round(8, 40, 224, g.H - G.BAR - 80, 18, g.look.card); float y = g.para(title, 120, 62, 200, 18, true, g.look.text, G.CENTER, 3); g.para(text, 120, y + 10, 200, 14.5f, false, g.look.soft, G.CENTER, 12); }
    }
}
