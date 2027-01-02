package com.t9tools.podbooth;

import android.graphics.*;
import java.util.*;

/** A plain list on the booth's wall: menus, settings, results. */
abstract class ListPage extends Page {
    static final class Row { String name, small = "", value = ""; String art, artName; Runnable does, left, right; boolean tick; Row(String n, Runnable d) { name = n; does = d; } Row small(String s) { small = s; return this; } Row value(String s) { value = s; return this; } Row art(String a, String n) { art = a; artName = n; return this; } Row soft(Runnable l) { left = l; return this; } }
    String title = "", empty = "", sub = ""; final List<Row> rows = new ArrayList<>(); int at; private float scroll; String leftName = "", okName = "Open"; String rightName = "";
    ListPage(MainActivity m) { super(m); } abstract void fill(); @Override void refresh() { rows.clear(); fill(); at = Math.max(0, Math.min(at, rows.size() - 1)); } ListPage ready() { refresh(); return this; }
    Row add(String n, Runnable d) { Row r = new Row(n, d); rows.add(r); return r; }
    private float tall(int i) { return rows.get(i).small.isEmpty() && rows.get(i).art == null ? 60 : 76; } private float top(int i) { float y = 0; for (int k = 0; k < i; k++) y += tall(k); return y; }
    private float goal() { if (rows.isEmpty()) return 0; return Math.max(0, Math.min(top(rows.size()) - 680, top(at) - 300)); }
    @Override void draw(Canvas k) {
        q.room(k, "chart", 255); float w = sub.isEmpty() ? 0 : q.wide(sub, 19, false) + 16; q.shade(k, android.text.TextUtils.ellipsize(title, tp(), 428 - w, android.text.TextUtils.TruncateAt.END).toString(), 26, 78, 31, true); if (w > 0) q.right(k, sub, 454, 76, 19, false, Look.CREAM);
        if (rows.isEmpty()) { q.lines(k, empty, 34, 124, 412, 23, false, Look.CREAM, 8, 1.25f); return; } scroll = ease(scroll, goal(), m.dt, 16); k.save(); k.clipRect(12, 100, 468, 788); k.translate(0, 104 - scroll);
        for (int i = 0; i < rows.size(); i++) { float y = top(i), h = tall(i); if (y > scroll + 700 || y + h < scroll) continue; Row r = rows.get(i); boolean on = i == at; if (on) q.hot(k, 20, y, 440, h - 3, 12); float x = 36; if (r.art != null) { q.cover(k, m.cover(r.art, r.artName), 30, y + 8.5f, 56, 5); x = 100; } float v = r.value.isEmpty() ? 0 : q.right(k, r.value, 446, y + h / 2 + 5, 19, false, on ? Look.WARM : Look.AMBER) + 14; if (r.small.isEmpty()) q.say(k, r.name, x, y + h / 2 + 6, 23, true, Look.CREAM, 446 - x - v); else { q.say(k, r.name, x, y + 33, 22, true, Look.CREAM, 446 - x - v); q.say(k, r.small, x, y + 58, 18, false, on ? Look.WARM : Look.DIM, 446 - x - v); } }
        k.restore();
    }
    private android.text.TextPaint tp() { q.wide("", 31, true); return q.t; }
    @Override int moving() { return !rows.isEmpty() && scroll != goal() ? 16 : 0; }
    @Override String[] soft() { return new String[]{rows.isEmpty() || rows.get(at).left == null ? "" : leftName, rows.isEmpty() ? "" : okName, rightName}; }
    void right() { }
    @Override boolean key(int c, boolean again) { switch (c) { case UP: if (at > 0) at--; else if (!again) at = Math.max(0, rows.size() - 1); return true; case DOWN: if (at < rows.size() - 1) at++; else if (!again) at = 0; return true; case LEFT: at = Math.max(0, at - 8); return true; case RIGHT: at = Math.max(0, Math.min(rows.size() - 1, at + 8)); return true; case OK: if (!rows.isEmpty() && !again) rows.get(at).does.run(); return true; case SOFTL: if (!rows.isEmpty() && rows.get(at).left != null) rows.get(at).left.run(); return true; case SOFTR: right(); return true; } return false; }
}
