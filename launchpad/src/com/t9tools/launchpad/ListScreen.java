package com.t9tools.launchpad;

import android.text.StaticLayout;
import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A titled, scrolling list. Menus, settings, pickers, All Apps and notifications are all one of these. */
class ListScreen extends Screen {
    static final class Row {
        String label, sub = "", value = "";
        Ic icon;
        boolean strong, header, ticked;
        int badge;                                 // notifications waiting, 0 for no dot
        Runnable ok;
        java.util.function.IntConsumer adjust;   // left and right, as -1 and +1
        Object tag;
        Row(String label, Runnable ok) { this.label = label; this.ok = ok; }
        Row sub(String s) { sub = s == null ? "" : s; return this; }
        Row value(String s) { value = s == null ? "" : s; return this; }
        Row icon(Ic i) { icon = i; return this; }
        Row icon(int res) { return icon(Ic.glyph(res)); }
        Row tag(Object o) { tag = o; return this; }
        /** A message shown under the label, wrapped over several lines. Its parts are paragraphs, oldest first. */
        List<String> body;
        /** The most lines of it to show, or 0 for all. The oldest parts go first, then the end of the last one. */
        int lines;
        /** Whether something was left out when it was last laid out. */
        boolean cut;
        private Ui.Fit name;                       // the label of an enlarged row
        private Ui.Fit fit(Ui ui, float size, float width) {
            if (name == null || laidFor != width * ui.big * size || laidIn != ui.t) {
                laidFor = width * ui.big * size; laidIn = ui.t;
                name = ui.fit(label, size, 15, width);
            }
            return name;
        }
        private StaticLayout head, text;
        private float laidFor;
        private Theme laidIn;
        Row body(List<String> parts, int most) { body = parts; lines = most; return this; }
        private void lay(Ui ui, float width) {
            if (head != null && laidFor == width * ui.big && laidIn == ui.t) return;
            laidFor = width * ui.big; laidIn = ui.t;
            float time = value.isEmpty() ? 0 : ui.width(value, 12, false) + ui.px(6);
            head = ui.wrap(label, 15, true, 0, width - time, lines == 0 ? Integer.MAX_VALUE : 3);
            cut = lines != 0 && ui.wrap(label, 15, true, 0, width - time).getLineCount() > 3;
            text = null;
            int from = 0;
            if (!body.isEmpty()) do {
                text = ui.wrap(String.join("\n", body.subList(from, body.size())), 13, false, 0, width);
                if (lines == 0 || text.getLineCount() <= lines) break;
                cut = true;
            } while (++from < body.size());
            if (from > 0 && from == body.size()) text = ui.wrap(body.get(from - 1), 13, false, 0, width, lines);
        }
    }

    String title;
    String intro = "";
    String empty = "Nothing here";
    String hint = "";
    String okLabel = "Select";
    /** Set when the page is a step of first-time setup: replaces the intro and adds a Next row. */
    String stepIntro;
    Runnable stepNext;
    final List<Row> rows = new ArrayList<>();
    int sel;
    /** Enlarges rows that have no second line. Names too long for one line then take two. */
    float scale = 1;
    /** How many whole rows fitted when last drawn, and where the page and its rows began and ended. */
    int seen = 8;
    float begin, end;
    private int first;
    private float skip, spare, step;                   // how far a row taller than the page is scrolled, and how far it can be
    private final Consumer<ListScreen> filler;

    ListScreen(HomeActivity a, String title, Consumer<ListScreen> filler) { super(a); this.title = title; this.filler = filler; refresh(); }

    Row add(String label, Runnable ok) { Row r = new Row(label, ok); rows.add(r); return r; }
    void header(String label) { add(label, null).header = true; }

    void fill() { if (filler != null) filler.accept(this); }
    @Override void refresh() {
        Object tag = current() == null ? null : current().tag;
        rows.clear();
        if (stepNext != null) add("Next", stepNext).icon(R.drawable.ic_chevron_right);
        fill();
        if (stepIntro != null) intro = stepIntro;
        if (tag != null) for (int i = 0; i < rows.size(); i++) if (tag.equals(rows.get(i).tag)) sel = i;
        sel = Math.max(0, Math.min(sel, rows.size() - 1));
        if (current() != null && current().header) sel = next(sel, 1);
    }
    Row current() { return sel >= 0 && sel < rows.size() ? rows.get(sel) : null; }

    /** The next row that can be selected, wrapping around. */
    private int next(int from, int dir) {
        int n = rows.size();
        for (int i = 1; i <= n; i++) {
            int k = Math.floorMod(from + dir * i, n);
            if (!rows.get(k).header) return k;
        }
        return from;
    }

    /** Scrolls through a row that is taller than the page. False once its end is showing. */
    private boolean read(int dir) {
        if (dir > 0 ? skip >= spare : skip <= 0) return false;
        skip = Math.max(0, Math.min(spare, skip + dir * step));
        a.changed();
        return true;
    }
    @Override boolean key(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP: if (!rows.isEmpty() && !read(-1)) move(next(sel, -1)); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (!rows.isEmpty() && !read(1)) move(next(sel, 1)); return true;
            case KeyEvent.KEYCODE_DPAD_CENTER: if (current() != null && current().ok != null) current().ok.run(); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (current() != null && current().adjust != null) current().adjust.accept(code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1);
                return true;
            case KeyEvent.KEYCODE_BACK: a.pop(); return true;
        }
        return false;
    }
    void move(int to) { skip = to < sel ? Float.MAX_VALUE : 0; sel = to; }     // a tall row is met at the end one comes from
    /** Back to the start of a row that has just changed its height. */
    void rewind() { skip = 0; }

    @Override String softLabel(int slot) { return slot == SoftKeys.CENTER ? (rows.isEmpty() ? "" : okLabel) : super.softLabel(slot); }
    @Override String spoken() {
        Row r = current();
        return r == null ? title + ". " + empty : (r.label + (r.ticked ? ", added" : "") + (r.badge > 0 ? ", " + r.badge + " notifications" : "") + ". " + r.value + " " + r.sub + (r.body == null ? "" : ". " + String.join(". ", r.body))).trim();
    }

    /** What a row's edges and the scroll bar take from the width, so that text wraps the same with and without the bar. */
    private static int edges(Ui ui) { return ui.t.m != null ? 32 : 27; }
    private boolean large(Row r) { return scale != 1 && r.sub.isEmpty(); }
    /** Icons grow more slowly than names, which are what gets read. */
    private float iconScale() { return 1 + (scale - 1) * .7f; }
    private float room(Ui ui, Row r) {
        return ui.w - ui.px(edges(ui) + (r.icon == null ? 0 : 29 * iconScale()) + (r.ticked ? 22 : 0) + (r.badge > 0 ? 28 : 0)) - (r.value.isEmpty() ? 0 : ui.width(r.value, 12 * iconScale(), false) + ui.px(6));
    }
    private float rowH(Ui ui, Row r) {
        if (r.header) return ui.lineH(11) + ui.px(8);
        if (r.body != null) {
            r.lay(ui, ui.w - ui.px(edges(ui) + (r.icon == null ? 0 : 29)));
            return r.head.getHeight() + (r.sub.isEmpty() ? 0 : ui.lineH(12)) + (r.text == null ? 0 : r.text.getHeight() + ui.px(1)) + (r.cut ? ui.lineH(12) : 0) + ui.px(9);
        }
        if (large(r)) return Math.max(ui.lineH(15 * scale) * r.fit(ui, 15 * scale, room(ui, r)).lines.length + ui.px(10), ui.px(24 * iconScale() + 6));
        return (r.sub.isEmpty() ? Math.max(ui.lineH(15) + ui.px(10), ui.px(30)) : ui.lineH(15) + ui.lineH(12) + ui.px(8));
    }

    private StaticLayout introLaid;                // kept while the highlight glides
    private Theme introIn;
    private float introFor;
    @Override void draw(Ui ui, float top, float bottom) {
        Theme t = ui.t;
        float pad = ui.px(8), y = ui.title(title, a.time(), top, bottom);
        if (t.pc) bottom -= ui.px(2);
        y += ui.px(4);
        if (!intro.isEmpty()) {
            if (introLaid == null || introIn != t || !introLaid.getText().toString().equals(intro) || introFor != ui.w * ui.big) {
                introLaid = ui.wrap(intro, 13, false, t.fg, ui.w - pad * 2);
                introIn = t; introFor = ui.w * ui.big;
            }
            ui.draw(introLaid, pad, y + ui.px(2));
            y += introLaid.getHeight() + ui.px(8);
        }
        if (!hint.isEmpty()) {
            float hh = ui.lineH(11) + ui.px(4);
            bottom -= hh;
            ui.hint(hint, bottom, hh);
        }
        if (rows.isEmpty()) {
            StaticLayout l = ui.wrap(empty, 14, false, ui.frost ? Frost.ink : t.dim, ui.w - pad * 4);
            ui.draw(l, pad * 2, y + ui.px(16));
            return;
        }
        begin = y;
        drawRows(ui, y, bottom);
    }

    /** The rows alone, scrolled so that the selection (if any, -1 is none) can be seen. */
    void drawRows(Ui ui, float y, float bottom) {
        Theme t = ui.t;
        end = y;
        if (rows.isEmpty()) return;
        measure(ui);
        // Scroll just enough to show the selected row, and the header above it when there is one.
        int from = sel < 0 ? 0 : sel > 0 && rows.get(sel - 1).header ? sel - 1 : sel;
        if (first > from) first = from;
        first = Math.min(first, rows.size() - 1);
        while (first < sel && heightOf(first, sel) > bottom - y) first++;
        while (first > 0 && heightOf(first - 1, rows.size() - 1) <= bottom - y) first--;   // no gap at the end

        float listTop = y, total = heightOf(0, rows.size() - 1), before = heightOf(0, first - 1);
        boolean bar = total > bottom - y;
        spare = sel < 0 ? 0 : Math.max(0, heightOf(sel, sel) - (bottom - y));
        skip = Math.min(skip, spare);
        step = Math.max(ui.lineH(13), Math.min(ui.lineH(13) * 6, (bottom - y) / 2));
        before += skip;
        float right = ui.w - (bar ? ui.px(t.pc ? 9 : 7) : ui.px(3));
        ui.c.save();
        ui.c.clipRect(0, listTop, ui.w, bottom);
        y -= skip;
        if (t.m != null) cards(ui, y, bottom, ui.px(bar ? 5 : 7), right - ui.px(bar ? 6 : 7));
        seen = 0;
        for (int i = first; i < rows.size() && y < bottom; i++) {
            Row r = rows.get(i);
            float hh = heightOf(i, i);
            if (y + hh <= bottom) seen++;
            drawRow(ui, r, i == sel, ui.px(3), y, right - ui.px(3), hh);
            y += hh;
        }
        end = y;
        ui.c.restore();
        if (bar) {
            float track = bottom - listTop, thumb = Math.max(ui.px(12), track * track / total);
            float at = listTop + (track - thumb) * Math.min(1, before / (total - track));
            if (t.pc) { OldPc.thumb(ui, listTop, bottom, at, thumb); return; }
            if (t.m != null) { Modern.round(ui, ui.w - ui.px(4), at, ui.px(3), thumb, ui.px(1.5f), t.m.faint); return; }
            if (t.pixel) ui.box(ui.w - ui.px(2), listTop, ui.px(1), track, t.fg);
            ui.box(ui.w - ui.px(3), at, ui.px(3), thumb, t.fg);
        }
    }
    /** Modern: a card behind every row, joined up between headers, and the highlight gliding over them. */
    private void cards(Ui ui, float y, float bottom, float x, float w) {
        float at = 0, tall = 0;            // the top of a row that is scrolled can be above the page
        for (int i = first; i < rows.size() && y < bottom; i++) {
            float h = heightOf(i, i);
            if (!rows.get(i).header) Modern.card(ui, x, y, w, h - ui.px(1), i == 0 || rows.get(i - 1).header, i == rows.size() - 1 || rows.get(i + 1).header);
            if (i == sel) { at = y; tall = h; }
            y += h;
        }
        if (tall == 0) { Modern.settle(this); return; }
        Modern.round(ui, x, Modern.glide(ui, this, 0, at)[1], w, tall - ui.px(1), ui.px(13), ui.t.hi);
    }
    /** Where each row ends if the first starts at 0. Worked out once for each time the rows are drawn. */
    private float[] ends = new float[0];
    private void measure(Ui ui) {
        if (ends.length != rows.size() + 1) ends = new float[rows.size() + 1];
        for (int i = 0; i < rows.size(); i++) ends[i + 1] = ends[i] + rowH(ui, rows.get(i));
    }
    /** The height of these rows together. */
    private float heightOf(int from, int to) { return ends[to + 1] - ends[from]; }

    private void drawRow(Ui ui, Row r, boolean on, float x, float y, float w, float h) {
        Theme t = ui.t;
        if (r.header) {
            int was = ui.halo;
            if (ui.frost) ui.halo = Frost.glow;
            ui.text(r.label, x + ui.px(5), y + ui.px(5), 11, ui.frost ? Frost.ink : t.m != null ? t.m.primary : t.pc ? OldPc.LINK : t.dim, true, Ui.L, w);
            ui.halo = was;
            if (t.pc) OldPc.heading(ui, x + ui.px(5), y + h - ui.px(2), w - ui.px(10));
            return;
        }
        if (t.m != null) { x += ui.px(5); w -= ui.px(9); }
        else if (on) ui.highlight(x, y, w, h);
        int fg = on ? t.on : ui.frost ? Frost.cardInk : t.fg, dim = on ? t.on : ui.frost ? Frost.cardSoft : t.dim;
        float left = x + ui.px(6), right = x + w - ui.px(6);
        if (r.body != null) { message(ui, r, on, left, right, y, fg, dim); return; }
        float is = large(r) ? iconScale() : 1;
        if (r.icon != null) {
            if (t.m != null) Modern.spot(ui, r.icon, left + ui.px(11 * is), y + h / 2, ui.px(24 * is), on ? t.m.primary : t.m.tonal, on ? t.m.onPrimary : t.m.onTonal);
            else ui.icon(r.icon, left + ui.px(11 * is), y + h / 2, 22 * is, fg);
            left += ui.px(29 * is);
        }
        float ly = r.sub.isEmpty() ? y + h / 2 : y + ui.px(4) + ui.lineH(15) / 2;
        if (r.ticked) {
            ui.glyph(R.drawable.ic_check, right - ui.px(9), y + h / 2, 18, fg);
            right -= ui.px(22);
        }
        if (r.badge > 0) {
            Grid.badge(ui, r.badge, on, right + ui.px(t.m != null ? 9 : 6), y + h / 2 - ui.px(12.5f));
            right -= ui.px(r.badge > 9 ? 28 : 21);
        }
        if (large(r)) {
            Ui.Fit n = r.fit(ui, 15 * scale, room(ui, r));
            float line = ui.lineH(n.size);
            if (!r.value.isEmpty()) ui.middle(r.value, right, y + h / 2, 12 * is, dim, false, Ui.R, 0);
            for (int i = 0; i < n.lines.length; i++) ui.middle(n.lines[i], left, y + h / 2 + (i - (n.lines.length - 1) / 2f) * line, n.size, fg, r.strong, Ui.L, right - left);
        } else if (!r.value.isEmpty()) {
            float vw = Math.min(ui.width(r.value, 12, false), (right - left) * 0.55f);
            ui.middle(r.value, right, ly, 12, dim, false, Ui.R, vw + 1);
            ui.middle(r.label, left, ly, 15, fg, r.strong, Ui.L, right - left - vw - ui.px(6));
        } else ui.middle(r.label, left, ly, 15, fg, r.strong, Ui.L, right - left);
        if (!r.sub.isEmpty()) ui.text(r.sub.replace('\n', ' '), left, y + ui.px(4) + ui.lineH(15), 12, dim, false, Ui.L, right - left);
    }
    /** A row with a whole message in it: its icon and time stay at the top. */
    private void message(Ui ui, Row r, boolean on, float left, float right, float y, int fg, int dim) {
        Theme t = ui.t;
        y += ui.px(4);
        float mid = y + ui.lineH(15) / 2;
        if (r.icon != null) {
            float iy = y + ui.px(11);
            if (t.m != null) Modern.spot(ui, r.icon, left + ui.px(11), iy, ui.px(24), on ? t.m.primary : t.m.tonal, on ? t.m.onPrimary : t.m.onTonal);
            else ui.icon(r.icon, left + ui.px(11), iy, 22, fg);
            left += ui.px(29);
        }
        if (!r.value.isEmpty()) ui.middle(r.value, right, mid, 12, dim, false, Ui.R, 0);
        r.head.getPaint().setColor(fg);
        ui.draw(r.head, left, y);
        y += r.head.getHeight();
        if (!r.sub.isEmpty()) { ui.text(r.sub, left, y, 12, dim, false, Ui.L, right - left); y += ui.lineH(12); }
        if (r.text != null) {
            r.text.getPaint().setColor(fg);
            ui.draw(r.text, left, y + ui.px(1));
            y += r.text.getHeight() + ui.px(1);
        }
        if (r.cut) ui.text("Read all", left, y, 12, on || t.m == null ? fg : t.m.primary, true, Ui.L, 0);
    }
}
