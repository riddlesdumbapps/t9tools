package com.t9tools.tapedeck;

import android.content.Context;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import java.io.File;
import java.util.*;

/** Draws the paper: jackets, spines and tape labels, with colours taken from the album's cover. */
final class Art {
    private final Context c; private final Typeface righteous, serif, bebas, monoton, marker, caveat, barlow; private final Bitmap noise;
    Art(Context x) {
        c = x.getApplicationContext();
        righteous = face("righteous"); serif = face("serif"); bebas = face("bebas"); monoton = face("monoton"); marker = face("marker"); caveat = face("caveat"); barlow = face("barlow");
        Random r = new Random(7); int[] p = new int[128 * 128]; for (int i = 0; i < p.length; i++) { int v = r.nextInt(256); p[i] = 0x16000000 | v * 0x10101; }
        noise = Bitmap.createBitmap(p, 128, 128, Bitmap.Config.ARGB_8888);
    }
    private Typeface face(String n) { try { return Typeface.createFromAsset(c.getAssets(), "fonts/" + n + ".ttf"); } catch (RuntimeException e) { return Typeface.DEFAULT_BOLD; } }

    // ---------------------------------------------------------------- covers
    static String hash(String s) { long h = 1125899906842597L; for (int i = 0; i < s.length(); i++) h = 31 * h + s.charAt(i); return Long.toHexString(h); }
    /** A cover the app found online, or the user picked. */
    File saved(Album a) { return new File(new File(c.getFilesDir(), "covers"), hash(a.key()) + ".jpg"); }
    /** The album's cover as a square, or null if it has none anywhere. */
    Bitmap cover(Album a, int size) {
        if (Mixes.is(a)) { a.coverState = 1; return null; }      // a mixtape always has its handwritten jacket
        Bitmap b = null; File f = saved(a);
        if (f.exists()) b = decode(f.getPath(), null, size);
        if (b == null && a.picture != null) b = decode(a.picture, null, size);
        if (b == null) for (int i = 0; i < Math.min(2, a.songs.size()) && b == null; i++) {
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try { r.setDataSource(a.songs.get(i).path); byte[] d = r.getEmbeddedPicture(); if (d != null) b = decode(null, d, size); } catch (Exception ignored) { } finally { try { r.release(); } catch (Exception ignored) { } }
        }
        a.coverState = b == null ? 2 : 1;
        return b;
    }
    static Bitmap decode(String path, byte[] d, int size) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
            if (d != null) BitmapFactory.decodeByteArray(d, 0, d.length, o); else BitmapFactory.decodeFile(path, o);
            if (o.outWidth <= 0) return null;
            int s = 1; while (Math.min(o.outWidth, o.outHeight) / (s * 2) >= size) s *= 2;
            o.inJustDecodeBounds = false; o.inSampleSize = s;
            Bitmap b = d != null ? BitmapFactory.decodeByteArray(d, 0, d.length, o) : BitmapFactory.decodeFile(path, o); if (b == null) return null;
            // square: a cover that is nearly square is stretched a touch, anything else loses its edges
            int w = b.getWidth(), h = b.getHeight(), q = Math.min(w, h); float ratio = (float) w / h;
            Rect from = ratio > .92f && ratio < 1.09f ? new Rect(0, 0, w, h) : new Rect((w - q) / 2, (h - q) / 2, (w + q) / 2, (h + q) / 2);
            Bitmap out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(out); k.drawColor(0xFF000000);
            k.drawBitmap(b, from, new Rect(0, 0, size, size), new Paint(Paint.FILTER_BITMAP_FLAG)); b.recycle(); return out;
        } catch (OutOfMemoryError | RuntimeException e) { return null; }
    }

    // ---------------------------------------------------------------- the look of one album
    static final class Look { int bg, ink, c1, c2, c3, style; Typeface face; boolean blank; Bitmap cover; }
    private static final int[][] TAPE = {{0xFFE4572E, 0xFFF3A712, 0xFF2A9D8F}, {0xFFD8327F, 0xFFFF7A4A, 0xFFFFC861}, {0xFF3F7DE0, 0xFF35B6C9, 0xFFF3C13A}, {0xFF7A3FC0, 0xFFE0468A, 0xFFFF9A5A}};
    Look look(Album a) {
        Look k = new Look(); k.cover = cover(a, 512); int h = Math.abs(hash(a.key()).hashCode());
        if (k.cover == null) { k.blank = true; k.bg = 0xFFF3EAD6; k.ink = 0xFF27356B; int[] t = TAPE[h % TAPE.length]; k.c1 = t[0]; k.c2 = t[1]; k.c3 = t[2]; if (Mixes.fixed(a)) { k.c1 = 0xFFE0395E; k.c2 = 0xFFFF7D93; k.c3 = 0xFFFFC861; } k.face = marker; k.style = 9; return k; }
        colours(k); k.style = h % 4;
        Typeface[] f = {righteous, serif, bebas, k.style == 0 && plain(a.title) && a.title.length() <= 16 ? monoton : righteous}; k.face = f[h / 4 % 4];
        if (!latin(a.title)) k.face = Typeface.DEFAULT_BOLD;
        return k;
    }
    private static boolean plain(String s) { for (int i = 0; i < s.length(); i++) { char x = s.charAt(i); if (!(x >= 'a' && x <= 'z' || x >= 'A' && x <= 'Z' || x == ' ' || x >= '0' && x <= '9')) return false; } return true; }
    private static boolean latin(String s) { for (int i = 0; i < s.length(); i++) { char x = s.charAt(i); if (x > 0xFF && !(x >= 0x2013 && x <= 0x2026)) return false; } return true; }
    static float light(int c) { float[] v = {Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f}; for (int i = 0; i < 3; i++) v[i] = v[i] <= .04f ? v[i] / 12.92f : (float) Math.pow((v[i] + .055) / 1.055, 2.4); return .2126f * v[0] + .7152f * v[1] + .0722f * v[2]; }
    static float contrast(int a, int b) { float x = light(a) + .05f, y = light(b) + .05f; return x > y ? x / y : y / x; }
    static int mix(int a, int b, float t) { return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t)); }
    private static float far(int a, int b) { int r = Color.red(a) - Color.red(b), g = Color.green(a) - Color.green(b), l = Color.blue(a) - Color.blue(b); return (float) Math.sqrt(2 * r * r + 4 * g * g + 3 * l * l) / 3; }
    /** Sorts the cover's pixels into seven groups and picks paper, ink and three stripe colours from them. */
    static void colours(Look k) {
        final int S = 40; Bitmap s = Bitmap.createScaledBitmap(k.cover, S, S, true); int[] p = new int[S * S]; s.getPixels(p, 0, S, 0, 0, S, S);
        int n = 7; int[] m = new int[n]; m[0] = p[S * (S - 2) + S / 2];
        for (int i = 1; i < n; i++) { float best = -1; for (int j = 0; j < p.length; j += 3) { float d = 1e9f; for (int q = 0; q < i; q++) d = Math.min(d, far(p[j], m[q])); if (d > best) { best = d; m[i] = p[j]; } } }
        float[] count = new float[n];
        for (int round = 0; round < 7; round++) {
            float[][] sum = new float[n][4]; Arrays.fill(count, 0);
            for (int j = 0; j < p.length; j++) { int at = 0; float best = 1e9f; for (int q = 0; q < n; q++) { float d = far(p[j], m[q]); if (d < best) { best = d; at = q; } } float[] v = sum[at]; v[0] += Color.red(p[j]); v[1] += Color.green(p[j]); v[2] += Color.blue(p[j]); v[3]++; count[at] += 1 + 1.5f * (j / S) / S; }    // the bottom of the cover meets the paper, so it counts for more
            for (int q = 0; q < n; q++) if (sum[q][3] > 0) m[q] = Color.rgb((int) (sum[q][0] / sum[q][3]), (int) (sum[q][1] / sum[q][3]), (int) (sum[q][2] / sum[q][3]));
        }
        int bg = 0; for (int q = 1; q < n; q++) if (count[q] > count[bg]) bg = q; k.bg = m[bg];
        float l = light(k.bg); if (l > .22f && l < .42f) k.bg = mix(k.bg, 0xFF000000, .35f);      // mid tones make both light and dark words hard to read
        int ink = 0; float top = 0; for (int q = 0; q < n; q++) { float d = contrast(m[q], k.bg); if (d > top && count[q] > 12) { top = d; ink = m[q]; } }
        int end = light(k.bg) > .3f ? 0xFF14121C : 0xFFFFF8EA; for (float t = 0; contrast(ink, k.bg) < 6 && t < 1; t += .1f) ink = mix(ink, end, .25f); if (contrast(ink, k.bg) < 5) ink = end; k.ink = ink;
        List<Integer> acc = new ArrayList<Integer>(); final float[] hsv = new float[3];
        for (int pass = 0; pass < 3; pass++) {
            int pick = 0; float best = 0;
            for (int q = 0; q < n; q++) { if (count[q] < 8) continue; Color.colorToHSV(m[q], hsv); float v = (hsv[1] * hsv[2] + .1f) * (float) Math.pow(count[q], .25) * Math.min(1, far(m[q], k.bg) / 90); for (int x : acc) v *= Math.min(1, far(m[q], x) / 80); if (v > best) { best = v; pick = m[q]; } }
            if (best < .12f) { int base = acc.isEmpty() ? k.ink : acc.get(0); Color.colorToHSV(base, hsv); if (hsv[1] < .15f) pick = mix(k.bg, k.ink, .75f - .22f * pass); else { hsv[0] = (hsv[0] + 28 * (pass + 1)) % 360; hsv[2] = Math.max(.6f, hsv[2]); pick = Color.HSVToColor(hsv); } }
            else { Color.colorToHSV(pick, hsv); if (hsv[1] > .25f) { hsv[1] = Math.min(1, hsv[1] * 1.12f); hsv[2] = Math.min(1, hsv[2] * 1.08f); pick = Color.HSVToColor(hsv); } }
            for (int i = 0; contrast(pick, k.bg) < 1.5f && i < 4; i++) pick = mix(pick, k.ink, .25f);
            acc.add(pick);
        }
        k.c1 = acc.get(0); k.c2 = acc.get(1); k.c3 = acc.get(2);
    }

    // ---------------------------------------------------------------- drawing helpers
    private static Paint fill(int c) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); p.setColor(c); return p; }
    private static Paint ink(Typeface f, float z, int c) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); p.setTypeface(f); p.setTextSize(z); p.setColor(c); return p; }
    private static int fade(int c, float a) { return c & 0xFFFFFF | Math.round(a * 255) << 24; }
    private static void stripes(Canvas g, float x, float y, float w, float h, int... cs) { for (int i = 0; i < cs.length; i++) g.drawRect(x, y + i * h / cs.length, x + w, y + (i + 1) * h / cs.length + .5f, fill(cs[i])); }
    private void grain(Canvas g, float w, float h) { Paint p = new Paint(); p.setShader(new BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)); p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.OVERLAY)); g.drawRect(0, 0, w, h, p); }
    static String cut(Paint p, String s, float w) { if (p.measureText(s) <= w) return s; int n = p.breakText(s, true, w - p.measureText("\u2026"), null); if (n > 0 && n < s.length() && Character.isHighSurrogate(s.charAt(n - 1))) n--; return s.substring(0, Math.max(0, n)).trim() + "\u2026"; }
    /** Splits into at most `max` lines that fit, or null. */
    static List<String> wrap(Paint p, String s, float w, int max) {
        List<String> l = new ArrayList<String>(); String line = "";
        for (String x : s.trim().split("\\s+")) { if (p.measureText(x) > w) return null; String t = line.isEmpty() ? x : line + " " + x; if (p.measureText(t) <= w) line = t; else { l.add(line); line = x; } }
        l.add(line); return l.size() <= max ? l : null;
    }
    private static float one(Paint p, String s, float w, float big, float small) { p.setTextSize(big); float z = big; while (z > small && p.measureText(s) > w) p.setTextSize(z -= 2); return z; }
    private static void badge(Canvas g, float x, float y, float s, int back, int front, String t, Typeface f) { g.drawRoundRect(new RectF(x, y, x + s, y + s), s * .2f, s * .2f, fill(back)); Paint p = ink(f, s * .9f, front); p.setTextAlign(Paint.Align.CENTER); g.drawText(t, x + s / 2, y + s * .82f, p); }

    /** A heart `s` wide around x, y. */
    static Path heart(float x, float y, float s) { float h = s / 2; Path p = new Path(); p.moveTo(x, y + h * .9f); p.cubicTo(x - h * .45f, y + h * .5f, x - h, y + h * .15f, x - h, y - h * .3f); p.cubicTo(x - h, y - h * .98f, x - h * .22f, y - h * 1.05f, x, y - h * .4f); p.cubicTo(x + h * .22f, y - h * 1.05f, x + h, y - h * .98f, x + h, y - h * .3f); p.cubicTo(x + h, y + h * .15f, x + h * .45f, y + h * .5f, x, y + h * .9f); p.close(); return p; }

    // ---------------------------------------------------------------- the paper in the case, 700 x 1090, kept as 512 x 1024
    Bitmap jacket(Album a, Look k) {
        Bitmap b = Bitmap.createBitmap(512, 1024, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); int w = 700, h = 1090; g.scale(512f / w, 1024f / h);
        if (k.blank) { blank(g, a, k, w, h); grain(g, w, h); return b; }
        g.drawColor(k.bg); g.drawBitmap(k.cover, null, new RectF(0, 0, w, w), fill(0xFF000000)); int y0 = 700;
        if (k.style == 0) {
            g.save(); g.clipRect(0, y0, w, h); int[] cs = {k.c1, k.c2, k.ink};
            for (int i = 0; i < 3; i++) { float o = 430 + i * 62; Path p = new Path(); p.moveTo(o, h); p.lineTo(o + 390, y0); p.lineTo(o + 432, y0); p.lineTo(o + 42, h); p.close(); g.drawPath(p, fill(cs[i])); }
            g.restore(); g.drawRect(0, y0, w, y0 + 7, fill(k.c1));
        } else if (k.style == 1) stripes(g, 0, y0, w, 72, k.c1, k.c2, k.c3);
        else if (k.style == 2) { g.drawRect(0, y0, w, y0 + 18, fill(k.c1)); for (int i = 0; i < 7; i++) g.drawRect(0, h - 22 - i * 20, w, h - 11 - i * 21.2f, fill(fade(i % 2 == 1 ? k.c2 : k.c1, 1 - i * .1f))); }
        else { Paint p = fill(k.c1); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); g.drawRect(30, y0 + 30, w - 30, h - 30, p); int[] cs = {k.c1, k.c2, k.c3}; for (int i = 0; i < 3; i++) g.drawCircle(560 + i * 30, 1005, 22, fill(fade(cs[i], .85f))); }
        float L = k.style == 3 ? 62 : 40, top = k.style == 1 ? y0 + 92 : k.style == 3 ? y0 + 52 : y0 + 38, bottom = k.style == 2 ? h - 180 : k.style == 3 ? 992 : h - 84, room = w - 2 * L;
        Paint t = ink(k.face, 112, k.ink); List<String> ls = null; float z = k.style == 0 ? 100 : 112, space = bottom - top - 60;
        for (; z >= 40; z -= 3) { t.setTextSize(z); int fits = Math.max(1, (int) (space / (z * 1.02f))); ls = wrap(t, a.title, k.style == 0 ? room - 70 : room, Math.min(3, fits)); if (ls != null && (ls.size() < 3 || z < 72)) break; }
        if (ls == null) { t.setTextSize(z = 44); ls = Collections.singletonList(cut(t, a.title, room)); }
        if (k.face == monoton) t.setShadowLayer(16, 0, 0, k.c1);
        float used = ls.size() * z * 1.0f + 58, y = top + Math.max(0, (bottom - top - used) * .42f) + z * .84f;
        for (String s : ls) { g.drawText(s, L, y, t); y += z; }
        Paint q = ink(barlow, 44, fade(k.ink, .92f)); g.drawText(cut(q, a.artist, k.style == 0 ? 420 : room), L + 2, y - z + 58, q);
        long min = a.length() / 60000; String foot = "STEREO" + (min > 0 ? "  \u00b7  " + min + " MIN" : ""); Paint s = ink(barlow, 25, fade(k.ink, .75f));
        if (k.style != 2) g.drawText(foot, L + 2, k.style == 3 ? 1024 : 1052, s);
        Paint e = new Paint(); e.setShader(new LinearGradient(0, 0, 30, 0, 0x59000000, 0, Shader.TileMode.CLAMP)); g.drawRect(0, 0, 30, h, e); grain(g, w, h); return b;
    }
    private void blank(Canvas g, Album a, Look k, int w, int h) {
        g.drawColor(k.bg); stripes(g, 0, 0, w, 150, k.c1, k.c2, k.c3); g.drawRoundRect(new RectF(36, 34, 168, 190), 18, 18, fill(k.bg)); if (Mixes.fixed(a)) g.drawPath(heart(102, 102, 92), fill(k.c1)); else { Paint p = ink(bebas, 124, k.ink); p.setTextAlign(Paint.Align.CENTER); g.drawText("A", 102, 146, p); }
        Paint l = fill(0x472B3A67); l.setStrokeWidth(2.5f); for (int y = 300; y < 960; y += 66) g.drawLine(44, y, w - 44, y, l);
        Paint t = ink(marker, 92, k.ink); List<String> ls = null; float z = 92; for (; z >= 46; z -= 4) { t.setTextSize(z); ls = wrap(t, a.title, w - 110, 2); if (ls != null) break; } if (ls == null) ls = Collections.singletonList(cut(t, a.title, w - 110));
        g.save(); g.translate(50, 288); g.rotate(-1.4f); float y = 0; for (String s : ls) { g.drawText(s, 0, y, t); y += 118; }
        Paint u = fill(k.c1); u.setStyle(Paint.Style.STROKE); u.setStrokeWidth(9); u.setStrokeCap(Paint.Cap.ROUND); float ww = Math.min(w - 120, t.measureText(ls.get(ls.size() - 1))); Path q = new Path(); y -= 118; q.moveTo(4, y + 24); q.quadTo(ww / 2, y + 10, ww, y + 28); g.drawPath(q, u); g.restore();
        Paint n = ink(caveat, 50, 0xFF3A4678); int first = ls.size() > 1 ? 554 : 422, lines = (960 - first) / 66 + 1;
        for (int i = 0; i < Math.min(lines, a.songs.size()); i++) g.drawText(cut(n, i == lines - 1 && a.songs.size() > lines ? "and " + (a.songs.size() - i) + " more" : (i + 1) + ".  " + a.songs.get(i).title, w - 120), 60, first + i * 66, n);
        Paint f = ink(barlow, 28, 0xBF2B3A67); g.drawText("DATE", 44, 1040, f); g.drawText("NOISE REDUCTION   IN   OUT", 370, 1040, f); stripes(g, 0, 1062, w, 28, k.c1, k.c2, k.c3);
    }
    /** The narrow edge, 1090 x 170, kept as 1024 x 128. */
    Bitmap spine(Album a, Look k) {
        Bitmap b = Bitmap.createBitmap(1024, 128, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); int w = 1090, h = 170; g.scale(1024f / w, 128f / h); g.drawColor(k.bg); float x = 190;
        if (k.blank) { stripes(g, 0, 0, 130, h, k.c1, k.c2, k.c3); x = 160; } else g.drawBitmap(k.cover, new Rect(77, 169, 77 + 287, 169 + 287), new RectF(0, 0, h, h), fill(0xFF000000));
        int[] cs = {k.c1, k.c2, k.c3}; for (int i = 0; i < 3; i++) g.drawRect(w - 96 + i * 28, 0, w - 68 + i * 28, h, fill(cs[i]));
        Paint t = ink(k.face == monoton ? righteous : k.face, 82, k.ink); float room = a.artist.isEmpty() ? w - 120 - x : 560; one(t, a.title, room, 82, 50); String s = cut(t, a.title, room); g.drawText(s, x, h / 2 + t.getTextSize() * .34f, t); float tw = t.measureText(s);
        Paint q = ink(barlow, 46, fade(k.ink, .85f)); float left = w - 116 - x - tw - 26; if (left > 110) g.drawText(cut(q, a.artist, left), x + tw + 26, h / 2 + 17, q);
        grain(g, w, h); return b;
    }
    // ---------------------------------------------------------------- the tape itself
    static final int BLACK = 0, WHITE = 1, CLEAR = 2, SMOKE = 3;
    static final int[] SHELL = {0xFF26252A, 0xFFDAD8C8, 0xFFD3DAE0, 0xFF4B4A55};
    /** Which plastic a tape is made of: a mix of black, off-white and see-through, always the same one for the same album. */
    static int shell(Album a) { int h = hash(a.key()).hashCode(); h ^= h >>> 16; h *= 0x45d9f3b; h ^= h >>> 15; int k = (h & 0x7FFFFFFF) % 6; return k < 2 ? BLACK : k < 4 ? WHITE : k == 4 ? CLEAR : SMOKE; }

    /** What is printed on one side of the tape, 1004 x 638, kept as 1024 x 512. Everything that isn't ink stays see-through. The shape's own holes cut out the reels and window. */
    Bitmap label(Album a, Look k, int side, List<Album.Song> songs, boolean day) {
        Bitmap b = Bitmap.createBitmap(1024, 512, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); int w = 1004, h = 638; g.scale(1024f / w, 512f / h); String letter = side == 0 ? "A" : "B";
        if (k.blank) { paper(g, a, k, letter, songs, w); return b; }
        boolean pale = shell(a) == WHITE || day && shell(a) == CLEAR; int ink = pale ? 0xFF211E24 : 0xFFF1EEE4;
        // the edge of the sunken panel and the ribs to hold it by, pressed into the plastic
        groove(g, new RectF(58, 15, w - 58, 498), 22, pale); for (int i = 0; i < 7; i++) for (int s = 0; s < 2; s++) { float x = (s == 0 ? 72 : w - 72 - 84) + i * 14; groove(g, new RectF(x, 528, x + 5, 600), 2, pale); }
        Paint t = ink(k.face == monoton ? righteous : k.face, 52, ink); float room = a.artist.isEmpty() ? 840 : 540; one(t, a.title, room, 52, 34); String s = cut(t, a.title, room); g.drawText(s, 82, 70, t);
        Paint q = ink(barlow, 34, ink); q.setTextAlign(Paint.Align.RIGHT); g.drawText(cut(q, a.artist, 840 - 24 - t.measureText(s)), w - 82, 68, q); g.drawRect(82, 86, w - 82, 89, fill(ink));
        Paint n = ink(bebas, 104, ink); n.setTextAlign(Paint.Align.CENTER); g.drawText(letter, 150, 342, n);
        Paint f = ink(barlow, 24, ink); f.setTextAlign(Paint.Align.CENTER); long ms = 0; for (Album.Song x : songs) ms += x.length; g.drawText("STEREO", 854, 298, f); if (ms >= 60000) g.drawText(ms / 60000 + " MIN", 854, 328, f);
        // the songs, two in a row; a long list goes on under the window
        int c = songs.size(); float line = size(c, 46, 24, 138, 106); int top = (int) (138 / line), under = (int) (106 / line);
        Paint l = ink(barlow, line * .96f, ink); int fits = 2 * (top + under), rows = Math.max(1, Math.min(top + under, (c + 1) / 2));
        for (int i = 0; i < Math.min(c, fits); i++) { int row = i % rows, col = i / rows; float y = row < top ? 92 + (row + .84f) * line : 386 + (row - top + .84f) * line; song(g, l, i == fits - 1 && c > fits ? "and " + (c - i) + " more" : songs.get(i).title, i == fits - 1 && c > fits ? "" : "" + (i + 1), 82 + col * 428, y, 412); }
        return b;
    }
    /** The largest writing, in line height, that fits c songs in two columns above and under the window. */
    private static float size(int c, float big, float small, float above, float below) { float z = big; while (z > small && ((int) (above / z) + (int) (below / z)) * 2 < c) z -= .5f; return z; }
    private static void song(Canvas g, Paint l, String s, String n, float x, float y, float room) { float in = l.getTextSize() * (n.length() > 2 ? 1.25f : n.length() > 1 ? 1.0f : .72f); l.setTextScaleX(1); g.drawText(n, x, y, l); float w = l.measureText(s); if (w > room - in) l.setTextScaleX(Math.max(.8f, (room - in) / w * .995f)); g.drawText(cut(l, s, room - in), x + in, y, l); l.setTextScaleX(1); }
    private static void groove(Canvas g, RectF r, float round, boolean pale) { Paint p = fill(pale ? 0x38000000 : 0x90000000); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); g.drawRoundRect(r, round, round, p); p.setColor(pale ? 0x60FFFFFF : 0x22FFFFFF); r.offset(2, 2.5f); g.drawRoundRect(r, round, round, p); }
    /** A home-made tape has a paper label, filled in by hand. */
    private void paper(Canvas g, Album a, Look k, String letter, List<Album.Song> songs, int w) {
        float x = 48, y = 30, W = w - 96, H = 440; g.drawColor(0xFFF1E8D3); stripes(g, x, y + H - 22, W, 22, k.c1, k.c2, k.c3);
        badge(g, x + 22, y + 12, 72, k.c1, 0xFFFFFFFF, letter, bebas); Paint t = ink(marker, 66, k.ink); one(t, a.title, W - 160, 66, 40); g.drawText(cut(t, a.title, W - 160), x + 122, y + 76, t);
        Paint l = fill(0x4D25283A); l.setStrokeWidth(2); int c = songs.size(); float line = size(c, 48, 26, 112, 68); int rows = (int) (112 / line), under = (int) (68 / line), fits = (rows + under) * 2; Paint n = ink(caveat, line * 1.1f, 0xFF2F3B70); n.setFakeBoldText(true);
        g.drawLine(x + 120, y + 92, x + W - 24, y + 92, l); int each = Math.max(1, Math.min(rows + under, (c + 1) / 2));
        for (int i = 0; i < Math.min(c, fits); i++) { boolean more = i == fits - 1 && c > fits; song(g, n, more ? "and " + (c - i) + " more" : songs.get(i).title, more ? "" : i + 1 + ".", x + 24 + i / each * 440, y + (i % each < rows ? 94 + (i % each + .78f) * line : 346 + (i % each - rows + .78f) * line), 420); }
        grain(g, w, 638);
    }
    // ---------------------------------------------------------------- things in the other looks
    /** A light wall colour that suits the album. */
    static int tint(Look k) { if (k.blank) return 0xFFE9DCC0; float[] v = new float[3]; Color.colorToHSV(k.bg, v); if (v[1] < .2f || v[2] < .2f) Color.colorToHSV(k.c1, v); if (v[1] < .1f) v[0] = 40; v[1] = .24f; v[2] = .93f; return Color.HSVToColor(v); }
    static Bitmap shadow() { int n = 64; int[] p = new int[n * n]; for (int i = 0; i < p.length; i++) p[i] = Math.round(255 * edge(i % n, n) * edge(i / n, n)) << 24; return Bitmap.createBitmap(p, n, n, Bitmap.Config.ARGB_8888); }
    private static float edge(int i, int n) { float x = Math.min(i, n - 1 - i) / (n * .3f); x = Math.min(1, x); return x * x * (3 - 2 * x); }
    /** Wood with the grain running up and down. */
    static Bitmap wood() {
        int w = 256, h = 512; Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.drawColor(0xFF7E4825); Random r = new Random(5); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < 420; i++) { float x = r.nextFloat() * w, a = r.nextFloat() * .24f; p.setColor(r.nextBoolean() ? fade(0xFF281206, a) : fade(0xFFD28C50, a * .7f)); p.setStrokeWidth(.6f + r.nextFloat() * 2.2f); Path q = new Path(); q.moveTo(x, 0); for (int y = 0; y <= h; y += 32) q.lineTo(x + (float) Math.sin(y * .009f + x * .015f) * 3, y); g.drawPath(q, p); } return b;
    }
    static Bitmap metal() {
        int w = 512, h = 1024; Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.drawColor(0xFFC4C0B8); Random r = new Random(9); Paint p = new Paint();
        for (int i = 0; i < 6000; i++) { p.setColor(r.nextBoolean() ? fade(0xFFFFFFFF, r.nextFloat() * .12f) : fade(0xFF2A2620, r.nextFloat() * .07f)); float x = r.nextInt(w) - 150, y = r.nextInt(h); g.drawRect(x, y, x + 60 + r.nextInt(300), y + 1, p); }
        p.setShader(new LinearGradient(0, 0, w, h, new int[]{0x30FFFFFF, 0x00FFFFFF, 0x22000000}, null, Shader.TileMode.CLAMP)); g.drawRect(0, 0, w, h, p); return b;
    }
    /** The lit face of a needle meter. */
    Bitmap meters() {
        int w = 512, h = 318; Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.drawColor(0xFFC4C0B8); g.drawRoundRect(new RectF(0, 0, w, h), 34, 34, fill(0xFF201812)); Paint f = fill(0xFFFFFFFF); f.setShader(new RadialGradient(w / 2, h * .7f, w * .62f, 0xFFFFEFC2, 0xFFF0CE8C, Shader.TileMode.CLAMP)); g.drawRoundRect(new RectF(11, 11, w - 11, h - 11), 25, 25, f);
        float x = w / 2, y = h - 33, R = 218; Paint l = fill(0xFF2A1D14); l.setStyle(Paint.Style.STROKE); l.setStrokeWidth(5); RectF o = new RectF(x - R, y - R, x + R, y + R); g.drawArc(o, -136, 70, false, l); l.setColor(0xFFC2281A); l.setStrokeWidth(9); g.drawArc(o, -66, 20, false, l);
        for (int i = 0; i <= 10; i++) { double a = Math.toRadians(-136 + i * 9); float s = i % 2 == 0 ? 30 : 18, c = (float) Math.cos(a), n = (float) Math.sin(a); l.setColor(i > 7 ? 0xFFC2281A : 0xFF2A1D14); l.setStrokeWidth(5); g.drawLine(x + c * R, y + n * R, x + c * (R + s), y + n * (R + s), l); }
        Paint t = ink(barlow, 58, 0xFF2A1D14); t.setTextAlign(Paint.Align.CENTER); g.drawText("VU", x, y - 82, t); return b;
    }
    /** The brown tape wound on the reels. */
    static Bitmap wound() {
        Bitmap b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.drawColor(0xFF2A1712); Random r = new Random(3); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1);
        for (float q = 128; q > 20; q -= .9f) { p.setColor(Color.argb(r.nextInt(90), 120 + r.nextInt(60), 70 + r.nextInt(30), 50)); g.drawCircle(128, 128, q, p); }
        Paint s = new Paint(); s.setShader(new SweepGradient(128, 128, new int[]{0x26000000, 0x55FFDCBE, 0x26000000, 0x33FFDCBE, 0x26000000, 0x55FFDCBE, 0x26000000}, null)); g.drawRect(0, 0, 256, 256, s); return b;
    }
}
