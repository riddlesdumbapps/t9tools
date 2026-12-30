package com.t9tools.launchpad;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;

/**
 * Drawing helpers. Sizes are in units of 1/240 of the screen width, so the 480x854 screen of the X320 and a
 * 240x320 one get the same proportions. Positions are in pixels.
 */
final class Ui {
    static final int L = -1, C = 0, R = 1;
    final Context ctx;
    Canvas c;
    Theme t;
    float u = 2, big = 1;          // big: text size setting
    int w, h;
    boolean simpleIcons;
    /** Drawing on the Old PC desktop rather than in a window. */
    boolean desk;
    /** Set while drawing by anything that is still moving, so that another frame follows. */
    boolean animating;
    /** Over a wallpaper: a soft glow of this colour around text, or 0. */
    int halo;
    /** Over a wallpaper: the ink for the names in each row of tiles, or null for the theme's own. */
    int[] over;
    /** On a page of frosted glass: cards let it show through. */
    boolean frost;
    /** The page being drawn, which is what a gliding highlight belongs to. */
    Object page;
    private final TextPaint p = new TextPaint();
    private final Paint shape = new Paint();
    private final Rect r = new Rect();

    Ui(Context ctx) { this.ctx = ctx; }

    float px(float units) { return Math.round(units * u); }

    private void font(float size, boolean strong) { t.apply(p, size * u * big, strong); }
    float lineH(float size) { font(size, false); return (float) Math.ceil(p.getFontSpacing()); }
    float width(String s, float size, boolean strong) { font(size, strong); return p.measureText(s); }

    /** One line of text with its top at y. Too long is cut with an ellipsis. */
    void text(String s, float x, float y, float size, int color, boolean strong, int align, float max) {
        font(size, strong);
        p.setColor(color);
        if (max > 0 && p.measureText(s) > max) s = TextUtils.ellipsize(s, p, max, TextUtils.TruncateAt.END).toString();
        float dx = align == L ? 0 : align == R ? -p.measureText(s) : -p.measureText(s) / 2;
        float tx = Math.round(x + dx), ty = Math.round(y - p.getFontMetrics().ascent);
        if (halo != 0) p.setShadowLayer(px(2.5f), 0, 0, halo);
        c.drawText(s, tx, ty, p);
        if (halo != 0 && frost) c.drawText(s, tx, ty, p);      // clear glass over a busy picture: a stronger glow
        p.clearShadowLayer();
        if (t.pixel && strong) c.drawText(s, tx + p.getTextSize() / 14f, ty, p);      // bold: every stroke one dot wider
    }
    /** Pixel theme: the size of one dot of text, and where text centred on y stands. */
    float dot(float size) { font(size, true); return p.getTextSize() / 14f; }
    float baseline(float y, float size) {
        font(size, true);
        Paint.FontMetrics f = p.getFontMetrics();
        return Math.round(y - (f.descent - f.ascent) / 2 - f.ascent);
    }
    /** Text whose first letter's ink, rather than the space in front of it, starts at x. */
    void flush(String s, float x, float y, float size, int color, boolean strong, float max) {
        font(size, strong);
        if (s.isEmpty()) return;
        p.getTextBounds(s, 0, 1, r);
        text(s, x - r.left, y, size, color, strong, L, max);
    }
    /** Text with its visible height centred on y. */
    void middle(String s, float x, float y, float size, int color, boolean strong, int align, float max) {
        font(size, strong);
        Paint.FontMetrics f = p.getFontMetrics();
        text(s, x, y - (f.descent - f.ascent) / 2, size, color, strong, align, max);
    }
    StaticLayout wrap(String s, float size, boolean strong, int color, float width) { return wrap(s, size, strong, color, width, Integer.MAX_VALUE); }
    /** Text over as many lines as it needs, up to a limit; what is left out ends in an ellipsis. */
    StaticLayout wrap(String s, float size, boolean strong, int color, float width, int lines) {
        font(size, strong);
        TextPaint q = new TextPaint(p);
        q.setColor(color);
        return StaticLayout.Builder.obtain(s, 0, s.length(), q, Math.max(1, (int) width))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).build();
    }
    /** A name on one or two lines, as large as asked or as large as fits, and how large that is. */
    static final class Fit { final String[] lines; final float size; Fit(String[] l, float s) { lines = l; size = s; } }
    Fit fit(String s, float size, float least, float wide) {
        for (; ; size -= .5f) {
            String[] l = Grid.lines(this, s, wide, size);
            boolean fits = true;
            for (String x : l) fits &= width(x, size, false) <= wide;
            if (fits || size - .5f < least) return new Fit(l, size);
        }
    }
    void draw(StaticLayout l, float x, float y) { c.save(); c.translate(x, y); l.draw(c); c.restore(); }

    void box(float x, float y, float bw, float bh, int color) {
        shape.setStyle(Paint.Style.FILL);
        shape.setAntiAlias(false);
        shape.setColor(color);
        c.drawRect(x, y, x + bw, y + bh, shape);
    }
    /** The highlight behind the selected item. Square in the pixel theme, rounded otherwise. */
    void highlight(float x, float y, float bw, float bh) {
        if (t.pixel) { box(x, y, bw, bh, t.hi); return; }
        shape.setStyle(Paint.Style.FILL);
        shape.setAntiAlias(true);
        shape.setColor(t.hi);
        float round = px(t.m != null ? 16 : t.pc ? 2 : 5);
        c.drawRoundRect(x, y, x + bw, y + bh, round, round, shape);
    }
    void outline(float x, float y, float bw, float bh, int color) {
        float s = px(1);
        box(x, y, bw, s, color); box(x, y + bh - s, bw, s, color);
        box(x, y, s, bh, color); box(x + bw - s, y, s, bh, color);
    }
    /**
     * The top of a page: its name, something small on the right, and a line. Returns where the page itself starts.
     * In Old PC this is the title bar of a window that fills the screen down to bottom.
     */
    float title(String s, String right, float top, float bottom) {
        if (t.pc) return OldPc.window(this, new android.graphics.RectF(0, top, w, bottom), s, right, 15);
        if (t.m != null) {
            float y = top + px(5), h = lineH(20);
            int was = halo;
            if (frost) halo = Frost.glow;
            text(s, px(12), y, 20, frost ? Frost.ink : t.fg, true, L, w - px(32) - width(right, 13, true));
            middle(right, w - px(12), y + h / 2, 13, frost ? Frost.ink : t.dim, true, R, 0);
            halo = was;
            return y + h + px(2);
        }
        float pad = px(8), y = top + px(3), h = lineH(16);
        text(s, pad, y, 16, t.fg, true, L, w - pad * 3 - width(right, 12, false));
        middle(right, w - pad, y + h / 2, 12, t.dim, false, R, 0);
        y += h + px(3);
        box(0, y, w, px(1), t.fg);
        return y;
    }

    /** The name of a folder, smaller than a page's as the home screen is still above it. Returns where its contents start. */
    float name(String s, String right) {
        float pad = px(t.m != null ? 11 : 8), size = t.m != null ? 15 : 14, y = px(t.m != null ? 4 : 1), h = lineH(size);
        int was = halo;
        if (frost) halo = Frost.glow;
        text(s, pad, y, size, frost ? Frost.ink : t.fg, true, L, w - pad * 3 - width(right, 12, true));
        middle(right, w - pad, y + h / 2, 12, frost ? Frost.ink : t.dim, true, R, 0);
        halo = was;
        y += h + px(1);
        if (t.m == null) box(0, y, w, px(1), t.fg);
        return y;
    }

    /** The line of help along the bottom of a page. */
    void hint(String s, float y, float h) {
        if (t.pc) {
            box(px(2), y, w - px(4), h, OldPc.CREAM);
            box(px(2), y, w - px(4), px(1), 0xFFC9C5AE);
        } else if (t.m == null) box(0, y, w, px(1), t.dim);
        int was = halo;
        if (frost) halo = Frost.glow;
        text(s, w / 2f, y + px(3), 11, frost ? Frost.ink : t.dim, false, C, w - px(8));
        halo = was;
    }

    /** Icon centred on a point. In Old PC it has its own colours and ignores the one given. */
    void icon(Ic ic, float cx, float cy, float size, int color) { icon(ic, cx, cy, size, color, t.pc ? Ic.PC : 0); }
    /** As {@link #glyph}, but always in the one colour given. */
    void flat(int res, float cx, float cy, float size, int color) { icon(Ic.glyph(res), cx, cy, size, color, 0); }
    void icon(Ic ic, float cx, float cy, float size, int color, int pc) {
        if (t.m != null) ic = ic.named();
        android.graphics.Bitmap b = ic.bitmap(ctx, (int) px(size), color, t.pixel, simpleIcons, pc);
        r.set(0, 0, b.getWidth(), b.getHeight());
        r.offset(Math.round(cx - b.getWidth() / 2f), Math.round(cy - b.getHeight() / 2f));
        c.drawBitmap(b, null, r, null);
    }
    void glyph(int res, float cx, float cy, float size, int color) { icon(Ic.glyph(res), cx, cy, size, color); }
}
