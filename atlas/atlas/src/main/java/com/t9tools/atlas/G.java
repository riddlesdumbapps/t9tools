package com.t9tools.atlas;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.List;

/** Drawing in units of 1/240 of the screen's width, like the other T9Tools apps, so sizes match between them. */
final class G {
    static final int LEFT = 0, CENTER = 1, RIGHT = 2; static final float W = 240, BAR = 27;
    Canvas c; Look look; float k = 1, H; private final Context x;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF r = new RectF(); private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    G(Context x) { this.x = x; stroke.setStyle(Paint.Style.STROKE); stroke.setStrokeCap(Paint.Cap.ROUND); text.setLinearText(true); }
    void rect(float x, float y, float w, float h, int col) { fill.setColor(col); c.drawRect(x, y, x + w, y + h, fill); }
    void round(float x, float y, float w, float h, float q, int col) { fill.setColor(col); r.set(x, y, x + w, y + h); c.drawRoundRect(r, q, q, fill); }
    /** A panel that floats over the map, with a soft edge so it stands out on any map colour. */
    void panel(float x, float y, float w, float h, float q, int col) {
        for (int i = 3; i > 0; i--) round(x - i * .8f, y - i * .5f, w + i * 1.6f, h + i * 1.5f, q + i, 0x12000000); round(x, y, w, h, q, col);
    }
    void line(float a, float b, float x, float y, float s, int col) { stroke.setColor(col); stroke.setStrokeWidth(s); c.drawLine(a, b, x, y, stroke); }
    void ring(float x, float y, float q, float s, int col) { stroke.setColor(col); stroke.setStrokeWidth(s); c.drawCircle(x, y, q, stroke); }
    void dot(float x, float y, float q, int col) { fill.setColor(col); c.drawCircle(x, y, q, fill); }
    private void font(float z, boolean b) { text.setTextSize(z); text.setTypeface(b ? medium : Typeface.DEFAULT); }
    float measure(String s, float z, boolean b) { font(z, b); return text.measureText(s); }
    void text(String s, float x, float y, float z, boolean b, int col, int align) { font(z, b); text.setColor(col); float w = align == LEFT ? 0 : text.measureText(s); c.drawText(s, align == LEFT ? x : align == CENTER ? x - w / 2 : x - w, y, text); }
    /** Cuts off what doesn't fit, with dots. */
    String fit(String s, float w, float z, boolean b) {
        font(z, b); if (text.measureText(s) <= w) return s; int n = text.breakText(s, true, w - text.measureText("\u2026"), null); return s.substring(0, n).trim() + "\u2026";
    }
    List<String> wrap(String t, float w, float z, boolean b, int most) {
        List<String> o = new ArrayList<>(); font(z, b);
        for (String p : t.split("\n")) {
            String l = "";
            for (String q : p.split(" ")) { String n = l.isEmpty() ? q : l + " " + q; if (text.measureText(n) <= w || l.isEmpty()) l = n; else { o.add(l); l = q; } }
            o.add(l);
        }
        if (o.size() > most) { String l = o.get(most - 1) + " " + o.get(most); o = new ArrayList<>(o.subList(0, most)); o.set(most - 1, fit(l.length() > 200 ? l.substring(0, 200) : l, w, z, b)); }
        return o;
    }
    /** Writes a paragraph from y down and returns where it ends. */
    float para(String t, float x, float y, float w, float z, boolean b, int col, int align, int most) { for (String l : wrap(t, w, z, b, most)) { y += z * 1.28f; text(l, x, y, z, b, col, align); } return y; }
    void button(float x, float y, float w, float h, String t, float z, boolean on) {
        round(x, y, w, h, h / 2, on ? look.primary : look.tonal); while (z > 9 && measure(t, z, true) > w - 10) z -= .25f; text(t, x + w / 2, y + h / 2 + z * .355f, z, true, on ? look.onPrimary : look.onTonal, CENTER);
    }
    /** The three labels, right above the keys they belong to. The middle one is also OK. */
    void bar(String[] l) {
        float gap = 3, w = (W - 4 * gap) / 3, y = H - BAR; rect(0, y, W, BAR + 1, look.surface);
        for (int i = 0; i < 3; i++) if (!l[i].isEmpty()) button(gap + i * (w + gap), y + 2, w, BAR - 5, l[i], 13.5f, i == 1);
    }
    void icon(int id, float x, float y, float s, int col) {
        if (id == 0) return; Drawable d = this.x.getDrawable(id); if (d == null) return; d = d.mutate(); d.setTint(col); d.setBounds(0, 0, Math.round(s * k), Math.round(s * k));
        c.save(); c.translate(x, y); c.scale(1 / k, 1 / k); d.draw(c); c.restore();
    }
}
