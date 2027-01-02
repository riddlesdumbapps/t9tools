package com.t9tools.podbooth;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import java.io.*;
import java.util.*;

/** Brushes, letters and pictures. Everything is drawn on a sheet of 480 x 854. */
final class Look {
    static final int W = 480, H = 854, CREAM = 0xFFFFF3DF, DIM = 0xFFCDB89C, WARM = 0xFFFFE3CC, AMBER = 0xFFFFB347, HOT = 0xFFE2541B, GLOW = 0xFFFF7A33, LED = 0xFFFF5A2A, BROWN = 0xFF2C1A10, SOFTBROWN = 0xFF553A26, GREEN = 0xFF7FE08A;
    final Typeface plain, bold, marker, seg; final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); final RectF r = new RectF(); private final Context c;
    private final LinkedHashMap<String, Bitmap> pics = new LinkedHashMap<>(16, .75f, true); private final Shader sel = new LinearGradient(12, 0, 468, 0, 0xFFD9481A, 0xFFE8692A, Shader.TileMode.CLAMP), bar = new LinearGradient(28, 0, 452, 0, HOT, AMBER, Shader.TileMode.CLAMP);
    Look(Context c) { this.c = c; plain = f("rubik"); bold = f("rubikb"); marker = f("marker"); seg = f("seg"); }
    private Typeface f(String n) { return Typeface.createFromAsset(c.getAssets(), "fonts/" + n + ".ttf"); }
    Bitmap pic(String n) { Bitmap b = pics.get(n); if (b != null) return b; try (InputStream i = c.getAssets().open("rooms/" + n + ".webp")) { b = BitmapFactory.decodeStream(i); } catch (IOException e) { throw new RuntimeException(e); } pics.put(n, b); if (pics.size() > 14) { Iterator<String> i = pics.keySet().iterator(); i.next(); i.remove(); } return b; }
    void room(Canvas k, String n, int alpha) { pic.setAlpha(alpha); k.drawBitmap(pic(n), null, new RectF(0, 0, W, H), pic); pic.setAlpha(255); }

    private void face(float size, Typeface f, int colour) { t.setTypeface(f); t.setTextSize(size); t.setColor(colour); t.clearShadowLayer(); t.setTextAlign(Paint.Align.LEFT); }
    /** Words on one line, cut short with dots when they don't fit. y is the line they stand on. Returns how wide they are. */
    float say(Canvas k, String s, float x, float y, float size, Typeface f, int colour, float most) { face(size, f, colour); if (most > 0 && t.measureText(s) > most) s = TextUtils.ellipsize(s, t, most, TextUtils.TruncateAt.END).toString(); k.drawText(s, x, y, t); return t.measureText(s); }
    float say(Canvas k, String s, float x, float y, float size, boolean b, int colour, float most) { return say(k, s, x, y, size, b ? bold : plain, colour, most); }
    float right(Canvas k, String s, float x, float y, float size, boolean b, int colour) { float w = wide(s, size, b); say(k, s, x - w, y, size, b, colour, 0); return w; }
    void mid(Canvas k, String s, float x, float y, float size, Typeface f, int colour) { face(size, f, colour); k.drawText(s, x - t.measureText(s) / 2, y, t); }
    float wide(String s, float size, boolean b) { face(size, b ? bold : plain, 0); return t.measureText(s); }
    void shade(Canvas k, String s, float x, float y, float size, boolean b) { face(size, b ? bold : plain, CREAM); t.setShadowLayer(8, 0, 2, 0xFF000000); k.drawText(s, x, y, t); k.drawText(s, x, y, t); t.clearShadowLayer(); }
    void led(Canvas k, String s, float x, float y, float size, int align, int colour) { face(size, seg, colour); t.setShadowLayer(9, 0, 0, colour & 0xFFFFFF | 0xC0000000); float w = t.measureText(s); k.drawText(s, align < 0 ? x : align == 0 ? x - w / 2 : x - w, y, t); t.clearShadowLayer(); }
    private final Map<String, StaticLayout> laid = new LinkedHashMap<String, StaticLayout>(32, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, StaticLayout> e) { return size() > 40; } };
    /** Words over several lines; y is their top. Returns their height. */
    float lines(Canvas k, CharSequence s, float x, float y, float w, float size, boolean b, int colour, int most, float gap) { String key = s + "|" + w + size + b + colour + most; StaticLayout l = laid.get(key); if (l == null) { face(size, b ? bold : plain, colour); l = StaticLayout.Builder.obtain(s, 0, s.length(), new TextPaint(t), (int) w).setLineSpacing(0, gap).setIncludePad(false).setMaxLines(most).setEllipsize(TextUtils.TruncateAt.END).build(); laid.put(key, l); } k.save(); k.translate(x, y); l.draw(k); k.restore(); return l.getHeight(); }

    void box(Canvas k, float x, float y, float w, float h, float round, int colour) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(colour); k.drawRoundRect(x, y, x + w, y + h, round, round, p); }
    void hot(Canvas k, float x, float y, float w, float h, float round) { p.setStyle(Paint.Style.FILL); p.setColor(0x50000000); p.setShader(null); k.drawRoundRect(x, y + 3, x + w, y + h + 4, round, round, p); p.setColor(-1); p.setShader(sel); k.drawRoundRect(x, y, x + w, y + h, round, round, p); p.setShader(null); }
    /** The glowing frame round what is chosen. */
    void ring(Canvas k, float x, float y, float w, float h, float round) { p.setShader(null); p.setStyle(Paint.Style.STROKE); for (int i = 6; i > 0; i--) { p.setStrokeWidth(3 + i * 4); p.setColor(0x12FF7A33); k.drawRoundRect(x - 1, y - 1, x + w + 1, y + h + 1, round, round, p); } p.setStrokeWidth(3); p.setColor(GLOW); k.drawRoundRect(x - 1.5f, y - 1.5f, x + w + 1.5f, y + h + 1.5f, round, round, p); p.setStyle(Paint.Style.FILL); }
    void bar(Canvas k, float x, float y, float w, float part, boolean onHot) { box(k, x, y, w, 8, 4, onHot ? 0x47000000 : 0x2BFFECD2); if (part > 0) { p.setColor(onHot ? CREAM : -1); p.setShader(onHot ? null : bar); k.drawRoundRect(x, y, x + Math.max(8, w * part), y + 8, 4, 4, p); p.setShader(null); } }
    void cover(Canvas k, Bitmap b, float x, float y, float s, float round) {
        box(k, x + 1, y + 3, s, s, round, 0x60000000); BitmapShader h = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); Matrix m = new Matrix(); m.setScale(s / b.getWidth(), s / b.getHeight()); m.postTranslate(x, y); h.setLocalMatrix(m); if (android.os.Build.VERSION.SDK_INT >= 33) h.setFilterMode(BitmapShader.FILTER_MODE_LINEAR); pic.setShader(h); k.drawRoundRect(x, y, x + s, y + s, round, round, pic); pic.setShader(null);
    }
    /** A key and what it does. Returns where the next one can start. */
    float chip(Canvas k, String key, String does, float x, float y) { float w = wide(does, 18, false) + 50; box(k, x, y, w, 34, 17, 0x73000000); box(k, x + 5, y + 5, 24, 24, 12, CREAM); mid(k, key, x + 17, y + (key.equals("*") ? 27 : 23), key.equals("*") ? 22 : 16, bold, 0xFF2A140A); say(k, does, x + 37, y + 23.5f, 18, false, CREAM, 0); return x + w + 10; }
    void glow(Canvas k, float x, float y, float r, int colour) { p.setStyle(Paint.Style.FILL); p.setColor(-1); p.setShader(new RadialGradient(x, y, r * 3, colour & 0xFFFFFF | 0x80000000, colour & 0xFFFFFF, Shader.TileMode.CLAMP)); k.drawCircle(x, y, r * 3, p); p.setShader(null); p.setColor(colour); k.drawCircle(x, y, r, p); p.setColor(0xA0FFFFFF); k.drawCircle(x, y, r * .45f, p); }
}
