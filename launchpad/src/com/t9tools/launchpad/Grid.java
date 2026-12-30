package com.t9tools.launchpad;

import android.view.KeyEvent;

/** Drawing and D-pad movement for a page of slots: 3x3 on the home screen and in folders, and other sizes in All Apps. */
final class Grid {
    /** @param slots exactly nine, null for an empty place
     *  @param side space left free at each side, in units
     *  @param add the empty place that always shows Add, or -1 to show it only on the highlighted one */
    static void draw(HomeActivity a, Ui ui, Slot[] slots, int sel, int add, boolean moving, float side, float top, float bottom) {
        draw(a, ui, slots, 3, 3, 12, 1, sel, add, moving, side, top, bottom);
    }
    static final int NO_ADD = -2;
    /** Modern: roundness of the highlight, and room under the names. Together they keep a name of full width, down to its
     *  tails, inside the round corners. */
    static final int ROUND = 12, UNDER = 6;
    /** @param size of the names; smaller where one would not fit
     *  @param large how much bigger icons may get than on the home screen
     *  @param sel the highlighted place, or -1
     *  @param add as above, or NO_ADD to leave empty places blank */
    static void draw(HomeActivity a, Ui ui, Slot[] slots, int cols, int rows, float size, float large, int sel, int add, boolean moving, float side, float top, float bottom) {
        Theme t = ui.t;
        float m = ui.px(side), cw = (ui.w - 2 * m) / cols, ch = (bottom - top) / rows, wide = cw - ui.px(6), line = ui.lineH(size), under = ui.px(t.m != null ? UNDER : 4);
        if (t.m != null && sel >= 0) {                         // one highlight for the whole page, gliding between places
            float[] at = Modern.glide(ui, ui.page, m + sel % cols * cw, top + sel / cols * ch);
            Modern.round(ui, at[0] + ui.px(1), at[1] + ui.px(1), cw - ui.px(2), ch - ui.px(2), ui.px(ROUND), t.hi);
            if (ui.over != null) Modern.ring(ui, at[0] + ui.px(1), at[1] + ui.px(1), cw - ui.px(2), ch - ui.px(2), ui.px(ROUND), t.m.primary);   // a picture can be any colour
        }
        for (int row = 0; row < rows; row++) {
            // Over a wallpaper names take whichever ink can be read there.
            int over = ui.over != null ? ui.over[row] : t.fg, glow = ui.halo;
            if (ui.over != null) ui.halo = ui.halo >>> 24 << 24 | (android.graphics.Color.luminance(over) > 0.5 ? 0 : 0xFFFFFF);
            Ui.Fit[] names = new Ui.Fit[cols];
            int lines = 1;
            for (int c = 0; c < cols; c++) {
                int i = row * cols + c;
                String name = a.actions.name(slots[i]);
                names[c] = slots[i] == null ? new Ui.Fit(new String[] { "Add" }, size) : ui.fit(name == null ? "Missing" : name, size, Math.min(size, 12), wide);
                lines = Math.max(lines, names[c].lines.length);
            }
            // A second line needs room for a fair-sized icon above it; very small screens keep one.
            if (lines == 2 && ch - 2 * line - ui.px(12) < ui.px(26)) lines = 1;
            // Icons line up across the row, whether or not every name in it needs two lines.
            float icon = Math.min(46 * large, (ch - lines * line - ui.px(12)) / ui.u);
            if (t.pixel) icon = 24 * Math.max(1, (int) (icon * ui.u / 24)) / ui.u;      // whole dots only
            float y = top + row * ch, text = y + ch - lines * line - under, cy = (y + text) / 2 + ui.px(1);
            for (int c = 0; c < cols; c++) {
                int i = row * cols + c;
                float x = m + c * cw, g = ui.px(1), cx = x + cw / 2;
                boolean on = i == sel;
                if (on && t.pc) OldPc.pick(ui, x + g, y + g, cw - 2 * g, ch - 2 * g, ui.desk);
                else if (on && t.m == null) ui.highlight(x + g, y + g, cw - 2 * g, ch - 2 * g);
                int fg = on || ui.desk ? t.on : over, dim = on || ui.desk ? t.on : t.dim;
                Slot s = slots[i];
                if (s == null) {
                    if (add == NO_ADD) continue;
                    if (on || i == add) {
                        if (t.m != null) Modern.spot(ui, Ic.glyph(R.drawable.ic_add), cx, cy, Math.min(ui.px(50), text - y - ui.px(5)), on ? t.m.primary : t.m.tonal, on ? t.m.onPrimary : t.m.onTonal);
                        else ui.glyph(R.drawable.ic_add, cx, cy, icon * 0.6f, fg);
                        label(ui, "Add", size, cx, text, on, fg, wide);
                    } else if (t.m != null) Modern.circle(ui, cx, cy, ui.px(2), t.m.faint);
                    else ui.box(cx - ui.px(2), cy - ui.px(2), ui.px(4), ui.px(4), dim);
                    continue;
                }
                if (t.m != null) {
                    Store.Folder f = s.is(Slot.FOLDER) ? a.store.look(s.arg) : null;
                    float d = Math.min(ui.px(50 * large), text - y - ui.px(5));
                    int back = on ? t.m.primary : t.m.tonal, fore = on ? t.m.onPrimary : t.m.onTonal;
                    if (f != null) Modern.folder(a, ui, f, cx, cy, d, back, fore); else Modern.spot(ui, a.actions.icon(s), cx, cy, d, back, fore);
                } else ui.icon(a.actions.icon(s), cx, cy, icon, fg, !t.pc ? 0 : on && s.is(Slot.FOLDER) ? Ic.PC_OPEN : Ic.PC);
                String[] n = names[c].lines;
                if (lines == 1 && n.length == 2) n = new String[] { n[0] + " " + n[1] };
                for (int k = 0; k < n.length; k++) label(ui, n[k], names[c].size, cx, text + k * line, on, fg, wide);
                badge(ui, a.badge(s), on, x + cw, y);
                if (moving && on) ui.outline(x + ui.px(5), y + ui.px(5), cw - ui.px(10), ch - ui.px(10), t.pc ? t.hi : t.on);
            }
            ui.halo = glow;
        }
    }
    /** Modern: where the round spots of the first column start, for other things to line up with. */
    static float left(HomeActivity a, Ui ui, Slot[] slots, float side, float top, float bottom) {
        float cw = (ui.w - 2 * ui.px(side)) / 3f, ch = (bottom - top) / 3f, wide = cw - ui.px(6), line = ui.lineH(12);
        int lines = 1;
        for (int c = 0; c < 3; c++) { String n = a.actions.name(slots[c]); if (slots[c] != null) lines = Math.max(lines, lines(ui, n == null ? "Missing" : n, wide).length); }
        if (lines == 2 && ch - 2 * line - ui.px(12) < ui.px(26)) lines = 1;
        return ui.px(side) + (cw - Math.min(ui.px(50), ch - lines * line - ui.px(5 + UNDER))) / 2;
    }
    private static void label(Ui ui, String s, float size, float cx, float y, boolean on, int fg, float wide) {
        if (ui.t.pc && on) {                       // the name itself is marked, as on an old desktop
            float w = Math.min(wide, ui.width(s, size, false)) + ui.px(4);
            ui.box(cx - w / 2, y, w, ui.lineH(size), ui.t.hi);
        } else if (ui.desk) for (int i = 1; i <= 2; i++) ui.text(s, cx + i * ui.px(.5f), y + i * ui.px(.5f), size, 0xA0001030, false, Ui.C, wide);
        int glow = ui.halo;
        if (on) ui.halo = 0;
        ui.text(s, cx, y, size, fg, false, Ui.C, wide);
        ui.halo = glow;
    }
    static void badge(Ui ui, int n, boolean on, float right, float y) {
        if (n <= 0) return;
        Theme t = ui.t;
        int glow = ui.halo;
        ui.halo = 0;
        String b = n > 99 ? "99+" : String.valueOf(n);
        float bw = Math.max(ui.px(15), ui.width(b, 11, true) + ui.px(7)), bh = ui.px(15), bx = right - bw - ui.px(6), by = y + ui.px(5);
        if (t.pc) { OldPc.badge(ui, bx, by, bw, bh); on = false; }
        else if (t.m != null) { bx -= ui.px(3); Modern.round(ui, bx, by, bw, bh, bh / 2, t.m.alert); on = false; }
        else ui.box(bx, by, bw, bh, on ? t.on : t.fg);
        ui.middle(b, bx + bw / 2, by + bh / 2, 11, t.m != null ? t.m.dark ? 0xFF690005 : 0xFFFFFFFF : on ? t.fg : t.bg, true, Ui.C, 0);
        ui.halo = glow;
    }

    /** A name on one line if it fits, else split between words over two. Anything still too long is cut when drawn. */
    static String[] lines(Ui ui, String name, float wide) { return lines(ui, name, wide, 12); }
    static String[] lines(Ui ui, String name, float wide, float size) {
        if (ui.width(name, size, false) <= wide) return new String[] { name };
        int cut = name.indexOf(' ');
        if (cut < 0) return new String[] { name };
        for (int k = cut; k > 0; k = name.indexOf(' ', k + 1)) if (ui.width(name.substring(0, k), size, false) <= wide) cut = k;
        return new String[] { name.substring(0, cut), name.substring(cut + 1).trim() };
    }

    /** New position 0-8 after a D-pad key, wrapping within the row or column. */
    static int step(int sel, int code) {
        int r = sel / 3, c = sel % 3;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_UP: r = (r + 2) % 3; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: r = (r + 1) % 3; break;
            case KeyEvent.KEYCODE_DPAD_LEFT: c = (c + 2) % 3; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: c = (c + 1) % 3; break;
        }
        return r * 3 + c;
    }
    static boolean isArrow(int code) { return code >= KeyEvent.KEYCODE_DPAD_UP && code <= KeyEvent.KEYCODE_DPAD_RIGHT; }
}
