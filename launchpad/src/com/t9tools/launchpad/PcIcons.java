package com.t9tools.launchpad;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Icons for the Old PC theme: soft shading, dark outlines and a drop shadow, as on desktops of the early 2000s.
 * All original drawings, made on a 48x48 sheet. Glyphs without a drawing of their own are given a glossy
 * version of their plain shape.
 */
final class PcIcons {
    private final Canvas c;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private PcIcons(Canvas c) { this.c = c; }

    /** @param open for a folder, drawn opened */
    static Bitmap make(int glyph, Drawable plain, int px, boolean open) {
        Bitmap art = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(art);
        c.save();
        c.scale(px / 48f, px / 48f);
        boolean own = new PcIcons(c).draw(glyph, open);
        c.restore();
        if (!own) gloss(c, plain, px, tint(glyph));
        return shadow(art);
    }

    /** The same soft shadow under everything, an app's own icon too. */
    static Bitmap shadow(Bitmap art) {
        int px = art.getWidth();
        Bitmap out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint blur = new Paint();
        blur.setMaskFilter(new BlurMaskFilter(Math.max(1, px / 30f), BlurMaskFilter.Blur.NORMAL));
        int[] at = new int[2];
        Bitmap a = art.extractAlpha(blur, at);
        Paint q = new Paint();
        q.setColor(0x70000000);
        c.drawBitmap(a, at[0] + px / 40f, at[1] + px / 32f, q);
        c.drawBitmap(art, 0, 0, null);
        a.recycle();
        return out;
    }

    private static int tint(int g) {
        if (g == R.drawable.ic_check || g == R.drawable.ic_add || g == R.drawable.ic_play_arrow || g == R.drawable.ic_battery_saver || g == R.drawable.ic_android) return 0xFF3FA535;
        if (g == R.drawable.ic_clear || g == R.drawable.ic_do_not_disturb_on || g == R.drawable.ic_call_missed || g == R.drawable.ic_clear_all) return 0xFFD8402C;
        if (g == R.drawable.ic_star || g == R.drawable.ic_vibration) return 0xFFF2B01E;
        if (g == R.drawable.ic_voicemail || g == R.drawable.ic_snooze) return 0xFF8658B8;
        return 0xFF3C7FDC;
    }
    static int mix(int a, int b, float f) {
        int r = 0;
        for (int s = 0; s < 32; s += 8) r |= Math.round((a >>> s & 255) * (1 - f) + (b >>> s & 255) * f) << s;
        return r;
    }
    private static void gloss(Canvas c, Drawable d, int px, int color) {
        int in = px / 12;
        Bitmap m = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        d.setBounds(in, in, px - in, px - in);
        d.draw(new Canvas(m));
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setColorFilter(new android.graphics.PorterDuffColorFilter(mix(color, 0xFF000000, 0.55f), PorterDuff.Mode.SRC_IN));
        float e = Math.max(1, px / 32f);
        for (int i = 0; i < 8; i++) c.drawBitmap(m, (float) Math.cos(i * Math.PI / 4) * e, (float) Math.sin(i * Math.PI / 4) * e, q);
        Paint g = new Paint();
        g.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        g.setShader(new LinearGradient(0, in, 0, px - in, new int[] { mix(color, 0xFFFFFFFF, 0.7f), color, mix(color, 0xFF000000, 0.2f) }, null, Shader.TileMode.CLAMP));
        new Canvas(m).drawRect(0, 0, px, px, g);
        c.drawBitmap(m, 0, 0, null);
        m.recycle();
    }

    // --- pencils. a is the colour at the top left, b at the bottom right, edge the outline (0 for none)
    private void shape(Path s, int a, int b, int edge) {
        RectF r = new RectF();
        s.computeBounds(r, true);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        p.setShader(new LinearGradient(r.left, r.top, r.left + r.width() * 0.35f, r.bottom, a, b, Shader.TileMode.CLAMP));
        c.drawPath(s, p);
        p.setShader(null);
        if (edge != 0) stroke(s, 1.5f, edge);
    }
    private void stroke(Path s, float w, int color) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setColor(color);
        p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(Paint.Cap.ROUND);
        c.drawPath(s, p);
    }
    private static Path poly(float... v) {
        Path s = new Path();
        s.moveTo(v[0], v[1]);
        for (int i = 2; i < v.length; i += 2) s.lineTo(v[i], v[i + 1]);
        return s;
    }
    private static Path closed(float... v) { Path s = poly(v); s.close(); return s; }
    private void line(float w, int color, float... v) { stroke(poly(v), w, color); }
    private void rect(float x, float y, float w, float h, float r, int a, int b, int edge) {
        Path s = new Path();
        s.addRoundRect(new RectF(x, y, x + w, y + h), r, r, Path.Direction.CW);
        shape(s, a, b, edge);
    }
    private void dot(float x, float y, float r, int color) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        c.drawCircle(x, y, r, p);
    }
    private void ball(float x, float y, float r, int a, int b, int edge) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        p.setShader(new RadialGradient(x - r * 0.35f, y - r * 0.4f, r * 1.5f, a, b, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
        if (edge != 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(edge); c.drawCircle(x, y, r, p); }
    }
    private void arc(float x, float y, float r, float from, float sweep, float w, int color) {
        Path s = new Path();
        s.addArc(new RectF(x - r, y - r, x + r, y + r), from, sweep);
        stroke(s, w, color);
    }
    private void word(String s, float x, float y, float size, int color) {
        p.setStyle(Paint.Style.FILL); p.setColor(color); p.setTextSize(size); p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        c.drawText(s, x, y, p);
    }
    private void sheet(float x, float y, float w, float h) { rect(x, y, w, h, 1, 0xFFFFFFFF, 0xFFDCE6F5, 0xFF6E7F9C); }
    /** A small program window: blue title bar and a white page. */
    private void window(float x, float y, float w, float h) {
        rect(x, y, w, h, 2.5f, 0xFFFFFFFF, 0xFFE3EAF7, 0xFF1B3F94);
        rect(x + 0.7f, y + 0.7f, w - 1.4f, 7, 2, 0xFF5E9BF7, 0xFF1D4FC4, 0);
        rect(x + w - 7, y + 2, 4.5f, 4.5f, 1, 0xFFF39A80, 0xFFD23A18, 0);
    }
    private void clock(float x, float y, float r) {
        ball(x, y, r, 0xFFE9F0FA, 0xFF6A8CC4, 0xFF2B4676);
        dot(x, y, r * 0.8f, 0xFFFFFFFF);
        for (int i = 0; i < 12; i++) {
            double t = i * Math.PI / 6;
            dot(x + (float) Math.sin(t) * r * 0.66f, y - (float) Math.cos(t) * r * 0.66f, i % 3 == 0 ? r * 0.08f : r * 0.045f, 0xFF39507A);
        }
        line(r * 0.13f, 0xFF1E2F52, x, y, x, y - r * 0.55f);
        line(r * 0.13f, 0xFF1E2F52, x, y, x + r * 0.38f, y + r * 0.2f);
        dot(x, y, r * 0.09f, 0xFFD23A18);
    }
    private void handset(int a, int b, int edge) {
        c.save();
        c.rotate(-45, 24, 24);
        Path s = new Path();
        s.moveTo(4, 21); s.quadTo(4, 13, 13, 13); s.lineTo(35, 13); s.quadTo(44, 13, 44, 21); s.lineTo(44, 29); s.quadTo(44, 32, 41, 32);
        s.lineTo(35, 32); s.quadTo(32, 32, 32, 29); s.lineTo(32, 25); s.lineTo(16, 25); s.lineTo(16, 29); s.quadTo(16, 32, 13, 32);
        s.lineTo(7, 32); s.quadTo(4, 32, 4, 29); s.close();
        shape(s, a, b, edge);
        line(1.6f, 0xB0FFFFFF, 9, 17.5f, 13, 16, 35, 16, 39, 17.5f);
        c.restore();
    }
    private void envelope(float x, float y, float w, float h, int a, int b, int edge) {
        rect(x, y, w, h, 1.5f, a, b, edge);
        line(1.4f, edge, x + 1, y + h - 1, x + w * 0.38f, y + h * 0.48f);
        line(1.4f, edge, x + w - 1, y + h - 1, x + w * 0.62f, y + h * 0.48f);
        shape(closed(x, y + 0.5f, x + w, y + 0.5f, x + w / 2, y + h * 0.62f), 0xFFFFFFFF, b, edge);
    }
    private void bubble(float x, float y, float w, float h, boolean left, int a, int b, int edge) {
        Path s = new Path();
        s.addRoundRect(new RectF(x, y, x + w, y + h), 5, 5, Path.Direction.CW);
        float t = left ? x + 7 : x + w - 7, d = left ? -3 : 3;
        s.op(closed(t - 4, y + h - 2, t + 4, y + h - 2, t + d, y + h + 7), Path.Op.UNION);
        shape(s, a, b, edge);
    }
    private void note(int color) {
        line(3.2f, color, 20, 33, 20, 13, 36, 9, 36, 29);
        line(5, color, 20, 15, 36, 11);
        c.save(); c.rotate(-18, 16, 34); p.setStyle(Paint.Style.FILL); c.drawOval(new RectF(10, 30, 22, 38.5f), p); c.restore();
        c.save(); c.rotate(-18, 32, 30); p.setStyle(Paint.Style.FILL); c.drawOval(new RectF(26, 26, 38, 34.5f), p); c.restore();
    }
    private void speaker() {
        rect(5, 17, 9, 14, 1, 0xFFE8EBF0, 0xFF8A93A3, 0xFF4A5261);
        shape(closed(14, 17, 25, 8, 25, 40, 14, 31), 0xFFF5F7FA, 0xFF98A2B3, 0xFF4A5261);
    }
    private void pencil(float x, float y) {
        c.save(); c.translate(x, y); c.rotate(45);
        rect(-3, -22, 6, 4, 1, 0xFFF7A9B4, 0xFFD96A7C, 0xFF7A4A12);
        rect(-3, -18, 6, 17, 0, 0xFFFFE27A, 0xFFF0A818, 0xFF7A4A12);
        shape(closed(-3, -1, 3, -1, 0, 6), 0xFFFBE4C0, 0xFFE8C48C, 0xFF7A4A12);
        dot(0, 4.6f, 1.2f, 0xFF333333);
        c.restore();
    }

    private boolean draw(int g, boolean open) {
        final int navy = 0xFF1B3F94, gold = 0xFF96690F, grey = 0xFF4A5261;
        if (g == R.drawable.ic_folder) {
            Path back = closed(4, 12, 6, 9, 17, 9, 20, 13, 41, 13, 42, 15, 42, 39, 4, 39);
            shape(back, 0xFFF9DB7A, 0xFFE0A62C, gold);
            if (open) {
                sheet(12, 15, 26, 18);
                line(1.2f, 0xFF8FA6CC, 16, 20, 33, 20); line(1.2f, 0xFF8FA6CC, 16, 24, 30, 24);
                shape(closed(11, 24, 47, 24, 40, 41, 4, 41), 0xFFFFF3B8, 0xFFF1BE45, gold);
                line(1.2f, 0xC0FFFFFF, 12, 25.6f, 44, 25.6f);
            } else {
                shape(closed(3, 18, 45, 18, 43, 41, 5, 41), 0xFFFFF3B8, 0xFFF1BE45, gold);
                line(1.2f, 0xC0FFFFFF, 5, 19.7f, 43, 19.7f);
            }
        } else if (g == R.drawable.ic_message) envelope(4, 10, 40, 28, 0xFFFFFFFF, 0xFFB9D1F5, 0xFF3A5FA8);
        else if (g == R.drawable.ic_mail) {
            envelope(4, 8, 36, 26, 0xFFFFFFFF, 0xFFFBE3A6, 0xFF94702A);
            ball(35, 33, 10, 0xFF8FC1FF, 0xFF1F55BE, navy);
            word("@", 35, 37.5f, 14, 0xFFFFFFFF);
        } else if (g == R.drawable.ic_phone) handset(0xFFA6E59A, 0xFF1F8A2C, 0xFF11561A);
        else if (g == R.drawable.ic_person) {
            Path body = new Path();
            body.moveTo(6, 43); body.cubicTo(6, 30, 14, 27, 24, 27); body.cubicTo(34, 27, 42, 30, 42, 43); body.close();
            shape(body, 0xFF8DBBFF, 0xFF2455B8, navy);
            shape(closed(19, 27, 29, 27, 24, 34), 0xFFFFFFFF, 0xFFDDE6F5, 0);
            ball(24, 17, 10.5f, 0xFFFFE8CC, 0xFFE3A56E, 0xFF8A5A2E);
            Path hair = new Path();
            hair.moveTo(13.5f, 17); hair.cubicTo(12, 3, 36, 3, 34.5f, 17); hair.cubicTo(31, 13, 26, 12, 22, 12); hair.cubicTo(18, 12, 15, 14, 13.5f, 17); hair.close();
            shape(hair, 0xFF9A6238, 0xFF5E3517, 0);
        } else if (g == R.drawable.ic_camera_alt) {
            rect(14, 9, 18, 8, 2, 0xFFDDE2EA, 0xFF8A93A3, grey);
            rect(3, 14, 42, 26, 4, 0xFFF4F6F9, 0xFF8F99AA, grey);
            rect(4, 21, 40, 11, 0, 0xFF5B6474, 0xFF2C323D, 0);
            ball(24, 27, 10.5f, 0xFFD8DEE8, 0xFF5B6474, 0xFF252B35);
            ball(24, 27, 7, 0xFF9CC9FF, 0xFF12316F, 0xFF0A1B3E);
            dot(21.5f, 24, 2, 0xD0FFFFFF);
            rect(36, 16, 5, 3.5f, 1, 0xFFFFF6C2, 0xFFF0C43A, 0);
        } else if (g == R.drawable.ic_photo) {
            rect(3, 7, 42, 34, 1, 0xFFFFFFFF, 0xFFDDE3EC, 0xFF6E7F9C);
            rect(6, 10, 36, 28, 0, 0xFF5BA6F5, 0xFFD5ECFF, 0);
            ball(33, 17, 4, 0xFFFFF7B0, 0xFFFFC928, 0);
            shape(closed(6, 38, 6, 30, 16, 20, 27, 32, 32, 38), 0xFF9ADB62, 0xFF3C8A24, 0);
            shape(closed(20, 38, 32, 26, 42, 35, 42, 38), 0xFF6FBF45, 0xFF2C701A, 0);
        } else if (g == R.drawable.ic_event) {
            sheet(5, 8, 38, 34);
            rect(5, 8, 38, 10, 1, 0xFFF08B70, 0xFFC0301A, 0xFF7E1C0C);
            for (int x = 13; x < 40; x += 11) rect(x - 1.5f, 4, 4, 8, 2, 0xFFFFFFFF, 0xFF9AA5B6, grey);
            for (int y = 0; y < 3; y++) for (int x = 0; x < 5; x++) rect(9 + x * 6.4f, 21 + y * 6.6f, 4.6f, 4.6f, 0.5f, y == 1 && x == 3 ? 0xFFF08B70 : 0xFFC9D8F0, y == 1 && x == 3 ? 0xFFC0301A : 0xFFA5BCE0, 0);
        } else if (g == R.drawable.ic_music_note) {
            ball(24, 24, 20, 0xFFFFFFFF, 0xFFA9B4C6, 0xFF5D6A80);
            arc(24, 24, 14, 200, 50, 9, 0x5059B7FF); arc(24, 24, 14, 20, 50, 9, 0x50F06FC0); arc(24, 24, 14, 260, 35, 9, 0x4068D86A);
            note(navy);
        } else if (g == R.drawable.ic_cassette) {
            rect(3, 9, 42, 30, 3, 0xFF6B7486, 0xFF232936, 0xFF11151E);
            line(1.2f, 0x60FFFFFF, 6, 10.8f, 42, 10.8f);
            rect(7, 13, 34, 17, 1.5f, 0xFFFFFDF2, 0xFFE6DCC0, 0xFF6E6650);
            rect(7.7f, 13.7f, 32.6f, 3.4f, 0.5f, 0xFFF08B70, 0xFFC0301A, 0);
            rect(11, 19, 26, 9, 4.5f, 0xFF3A4252, 0xFF151922, 0xFF11151E);
            rect(20.5f, 20.5f, 7, 6, 0.5f, 0xFF9C6238, 0xFF54301A, 0);
            for (int x = 16; x < 40; x += 16) { ball(x, 23.5f, 3.4f, 0xFFFFFFFF, 0xFFB4BECE, 0); dot(x, 23.5f, 1.4f, 0xFF232936); }
            shape(closed(14, 39, 16, 32.5f, 32, 32.5f, 34, 39), 0xFF8A94A8, 0xFF3C4454, 0xFF11151E);
            dot(20, 36, 1.2f, 0xFF11151E); dot(28, 36, 1.2f, 0xFF11151E);
        } else if (g == R.drawable.ic_pigeon) {
            for (int x = 24; x < 36; x += 8) shape(closed(x, 36, x + 2.4f, 36, x + 2.4f, 41, x + 6, 44, x - 1, 44), 0xFFFF9A6B, 0xFFD2502A, 0);
            c.save();
            c.scale(2, 2);
            Path s = new Path();
            s.moveTo(12.4f, 6.4f); s.cubicTo(12.4f, 4, 14.1f, 2.3f, 16.3f, 2.3f); s.cubicTo(18.3f, 2.3f, 19.8f, 3.7f, 20.1f, 5.5f); s.lineTo(20, 8);
            s.cubicTo(20.9f, 9.3f, 21.3f, 10.7f, 21.3f, 12.2f); s.cubicTo(21.3f, 16, 18, 18.7f, 14, 18.7f); s.lineTo(9, 18.7f); s.lineTo(2, 21.6f); s.lineTo(.9f, 19.2f); s.lineTo(6, 14.2f);
            s.cubicTo(8.4f, 11.9f, 12.4f, 10.6f, 12.4f, 6.4f); s.close();
            shape(closed(19.4f, 4.9f, 23, 7, 19.4f, 8), 0xFFFFE08A, 0xFFE0952A, 0);
            shape(s, 0xFFC3D0E2, 0xFF6C7F9E, 0);
            c.save(); c.clipPath(s);               // the sheen on its neck
            shape(closed(10, 8.2f, 24, 8.2f, 24, 10.4f, 9, 10.4f), 0xFF63C79A, 0xFF2E8F78, 0);
            shape(closed(8, 10.2f, 24, 10.2f, 24, 12, 7, 12), 0xFFB08AD6, 0xFF7A54AC, 0);
            c.restore();
            Path w = new Path();
            w.moveTo(17.2f, 11.4f); w.cubicTo(17.4f, 14.8f, 13, 17, 6.4f, 16.4f); w.lineTo(3.6f, 17.6f); w.cubicTo(6.4f, 13.4f, 10.8f, 10.8f, 17.2f, 11.4f); w.close();
            shape(w, 0xFFEAF0F8, 0xFFA3B2CA, 0);
            line(.9f, 0xFF4A5A78, 8.6f, 13.6f, 10.6f, 16.2f); line(.9f, 0xFF4A5A78, 11.4f, 12.5f, 13.4f, 15.6f);
            dot(16.6f, 5.7f, 1.2f, 0xFFFF9A3C); dot(16.6f, 5.7f, .6f, 0xFF1A2233);
            c.restore();
        } else if (g == R.drawable.ic_settings) {
            Path s = new Path();
            for (int i = 0; i < 32; i++) {
                double t = (i - 0.5) * Math.PI / 16;
                float r = i % 4 < 2 ? 20.5f : 15.5f, x = 24 + (float) Math.cos(t) * r, y = 24 + (float) Math.sin(t) * r;
                if (i == 0) s.moveTo(x, y); else s.lineTo(x, y);
            }
            s.close();
            Path hole = new Path(); hole.addCircle(24, 24, 6.5f, Path.Direction.CW);
            s.op(hole, Path.Op.DIFFERENCE);
            shape(s, 0xFFEFF3F9, 0xFF7486A6, 0xFF36455F);
            arc(24, 24, 11, 0, 360, 2, 0x60FFFFFF);
        } else if (g == R.drawable.ic_public) {
            ball(24, 24, 20, 0xFFB4DEFF, 0xFF1B56B8, 0xFF12387A);
            c.save();
            Path all = new Path(); all.addCircle(24, 24, 19.2f, Path.Direction.CW); c.clipPath(all);
            Path w = new Path();
            w.moveTo(6, 16); w.cubicTo(12, 6, 22, 5, 25, 9); w.cubicTo(27, 14, 19, 14, 20, 19); w.cubicTo(22, 24, 15, 23, 13, 28); w.cubicTo(11, 24, 6, 22, 6, 16); w.close();
            w.moveTo(27, 22); w.cubicTo(32, 16, 42, 18, 45, 24); w.cubicTo(44, 34, 36, 40, 32, 42); w.cubicTo(29, 36, 33, 32, 28, 30); w.cubicTo(24, 28, 25, 24, 27, 22); w.close();
            shape(w, 0xFFA8E27A, 0xFF2F8A2C, 0);
            c.restore();
            arc(24, 24, 16.5f, 200, 60, 2.4f, 0x90FFFFFF);
        } else if (g == R.drawable.ic_calculate) {
            rect(9, 3, 30, 42, 3, 0xFFE7ECF4, 0xFF8D9AB0, grey);
            rect(13, 7, 22, 9, 1, 0xFFDDF0C8, 0xFFA7C886, 0xFF5A7040);
            word("12", 29, 14.6f, 8.5f, 0xFF24361A);
            for (int y = 0; y < 4; y++) for (int x = 0; x < 3; x++)
                rect(13 + x * 7.8f, 20 + y * 5.8f, 6, 4.2f, 1, x == 2 ? 0xFFFFC08A : 0xFFFFFFFF, x == 2 ? 0xFFE0701E : 0xFFC6D0E0, 0xFF6B768A);
        } else if (g == R.drawable.ic_place) {
            shape(closed(4, 20, 16, 15, 32, 20, 44, 15, 44, 39, 32, 44, 16, 39, 4, 44), 0xFFF4F0D4, 0xFFC9D9A2, 0xFF7C8752);
            line(2.2f, 0xFF76A8E8, 5, 36, 14, 30, 24, 34, 43, 24); line(1.4f, 0xFFE09A50, 16, 16, 20, 40);
            Path s = new Path();
            s.moveTo(27, 33); s.cubicTo(24, 25, 17, 21, 17, 13); s.cubicTo(17, 1, 37, 1, 37, 13); s.cubicTo(37, 21, 30, 25, 27, 33); s.close();
            shape(s, 0xFFFF9C86, 0xFFC4260F, 0xFF7E1408);
            dot(27, 13, 4, 0xFFFFFFFF);
        } else if (g == R.drawable.ic_flashlight_on) {
            shape(closed(2, 6, 18, 14, 14, 18, 6, 2), 0x90FFF6A0, 0xE0FFE24A, 0);
            c.save(); c.rotate(-45, 24, 24);
            rect(18, 20, 12, 26, 2, 0xFFF08B70, 0xFFB3260F, 0xFF6E1408);
            shape(closed(13, 8, 35, 8, 31, 20, 17, 20), 0xFFF08B70, 0xFFB3260F, 0xFF6E1408);
            rect(13, 4, 22, 5, 1, 0xFFFFFBD0, 0xFFFFD83A, 0xFF96690F);
            rect(21.5f, 25, 5, 7, 2, 0xFFFFFFFF, 0xFFB9C2D0, grey);
            c.restore();
        } else if (g == R.drawable.ic_notifications) {
            ball(24, 40, 4.5f, 0xFFFFE27A, 0xFFB87A10, gold);
            Path s = new Path();
            s.moveTo(5, 38); s.cubicTo(13, 31, 9, 10, 24, 7); s.cubicTo(39, 10, 35, 31, 43, 38); s.close();
            shape(s, 0xFFFFF2A8, 0xFFE8A020, gold);
            ball(24, 6, 3, 0xFFFFF2A8, 0xFFE8A020, gold);
            line(2, 0xA0FFFFFF, 18, 16, 15.5f, 24, 14.5f, 31);
        } else if (g == R.drawable.ic_apps) {
            window(3, 6, 42, 36);
            int[] k = { 0xFFF08B70, 0xFFC0301A, 0xFF9ADB62, 0xFF3C8A24, 0xFF8DBBFF, 0xFF2455B8, 0xFFFFE27A, 0xFFE8A020, 0xFFC9A2E8, 0xFF7440A8, 0xFF9EE6E0, 0xFF1E8F88 };
            for (int i = 0; i < 6; i++) rect(8 + i % 3 * 11.5f, 17 + i / 3 * 11.5f, 9, 9, 1.5f, k[i * 2], k[i * 2 + 1], 0);
        } else if (g == R.drawable.ic_android) {
            window(5, 7, 38, 34);
            line(1.6f, 0xFFA5BCE0, 11, 21, 37, 21); line(1.6f, 0xFFA5BCE0, 11, 27, 37, 27); line(1.6f, 0xFFA5BCE0, 11, 33, 28, 33);
        } else if (g == R.drawable.ic_mic) {
            line(2.6f, grey, 24, 34, 24, 42); line(3, grey, 15, 43, 33, 43); arc(24, 22, 13, 0, 180, 2.6f, grey);
            rect(16, 4, 16, 28, 8, 0xFFF4F6F9, 0xFF7F8A9C, grey);
            for (int y = 11; y < 24; y += 4) line(1.2f, 0xFF7F8A9C, 19, y, 29, y);
        } else if (g == R.drawable.ic_radio) {
            line(2, grey, 14, 16, 36, 4);
            rect(3, 15, 42, 27, 4, 0xFFF0B27A, 0xFF8E4A1C, 0xFF552A0C);
            ball(15, 28.5f, 8.5f, 0xFF77808F, 0xFF22272F, 0xFF552A0C);
            rect(27, 19, 14, 7, 1, 0xFFFFFBD0, 0xFFF3D26A, 0xFF552A0C); line(1.6f, 0xFFC0301A, 35, 20, 35, 25);
            ball(30, 34, 3.4f, 0xFFFFFFFF, 0xFFA6AFBE, 0xFF552A0C); ball(38, 34, 3.4f, 0xFFFFFFFF, 0xFFA6AFBE, 0xFF552A0C);
        } else if (g == R.drawable.ic_volume_up) {
            speaker(); for (int i = 0; i < 3; i++) arc(24, 24, 9 + i * 5.5f, -40, 80, 2.8f, 0xFF3C7FDC);
        } else if (g == R.drawable.ic_volume_off) {
            speaker(); line(4, 0xFFD8402C, 31, 18, 43, 30); line(4, 0xFFD8402C, 43, 18, 31, 30);
        } else if (g == R.drawable.ic_home) {
            rect(32, 7, 6, 12, 0, 0xFFE59A78, 0xFFA04A28, 0xFF5E2812);
            shape(closed(9, 23, 24, 10, 39, 23, 39, 43, 9, 43), 0xFFFFFDF2, 0xFFE6D7AE, 0xFF84703E);
            shape(closed(2, 25, 24, 5, 46, 25, 42.5f, 28, 24, 12, 5.5f, 28), 0xFFF08B70, 0xFFB3260F, 0xFF6E1408);
            rect(20, 28, 8.5f, 15, 0, 0xFFA8703C, 0xFF6B3F16, 0xFF452608);
            rect(12, 28, 5.5f, 6, 0, 0xFFBFE0FF, 0xFF5C97DC, 0xFF84703E); rect(31, 28, 5.5f, 6, 0, 0xFFBFE0FF, 0xFF5C97DC, 0xFF84703E);
        } else if (g == R.drawable.ic_info) {
            ball(24, 24, 20, 0xFFBFDDFF, 0xFF1F55BE, navy);
            dot(24, 14.5f, 3, 0xFFFFFFFF); line(5, 0xFFFFFFFF, 24, 22, 24, 34);
        } else if (g == R.drawable.ic_delete) {
            shape(closed(10, 14, 38, 14, 35, 44, 13, 44), 0xFFF0F4F9, 0xFF93A0B4, grey);
            for (int x = 0; x < 3; x++) line(2, 0xFF77849A, 17.5f + x * 6.5f, 20, 18.5f + x * 5.5f, 39);
            rect(7, 8, 34, 6, 2, 0xFFFFFFFF, 0xFFA6B1C3, grey); rect(19, 4, 10, 4, 1.5f, 0xFFFFFFFF, 0xFFA6B1C3, grey);
        } else if (g == R.drawable.ic_schedule || g == R.drawable.ic_history) {
            clock(24, 24, 20);
            if (g == R.drawable.ic_history) {
                Path s = new Path(); s.addPath(closed(26, 36, 35, 28, 35, 33, 46, 33, 46, 39, 35, 39, 35, 44)); shape(s, 0xFFA6E59A, 0xFF1F8A2C, 0xFF11561A);
            }
        } else if (g == R.drawable.ic_alarm) {
            line(3, grey, 14, 38, 10, 44); line(3, grey, 34, 38, 38, 44);
            ball(12, 10, 6.5f, 0xFFFFE27A, 0xFFD08A14, gold); ball(36, 10, 6.5f, 0xFFFFE27A, 0xFFD08A14, gold);
            clock(24, 26, 17);
        } else if (g == R.drawable.ic_description) {
            sheet(8, 6, 32, 38);
            for (int y = 17; y < 40; y += 5) line(1.3f, 0xFF9DB6DE, 13, y, 35, y);
            for (int x = 12; x < 38; x += 6) { dot(x, 9, 1.4f, 0xFF39507A); line(1.8f, 0xFF77849A, x, 4, x, 9); }
        } else if (g == R.drawable.ic_edit) { sheet(5, 8, 29, 35); line(1.3f, 0xFF9DB6DE, 10, 16, 25, 16); line(1.3f, 0xFF9DB6DE, 10, 22, 21, 22); pencil(24, 36); }
        else if (g == R.drawable.ic_search) {
            line(7, 0xFF7A4A12, 30, 30, 42, 42); line(4, 0xFFE0A050, 30, 30, 42, 42);
            ball(19, 19, 14.5f, 0xFFF2FAFF, 0xFF9CC6EE, 0); arc(19, 19, 14.5f, 0, 360, 4, 0xFF5B6B86); arc(19, 19, 9, 190, 70, 2.4f, 0xE0FFFFFF);
        } else if (g == R.drawable.ic_lock) {
            Path s = new Path(); s.moveTo(14, 24); s.lineTo(14, 15); s.cubicTo(14, 2, 34, 2, 34, 15); s.lineTo(34, 24);
            stroke(s, 7, grey); stroke(s, 4, 0xFFD5DCE7);
            rect(8, 21, 32, 23, 3, 0xFFFFF0A0, 0xFFE09A18, gold); dot(24, 30, 3.4f, 0xFF5E4208); line(3, 0xFF5E4208, 24, 31, 24, 38);
        } else if (g == R.drawable.ic_sports_esports) {
            Path s = new Path();
            s.moveTo(13, 14); s.lineTo(35, 14); s.cubicTo(46, 14, 48, 38, 41, 39); s.cubicTo(36, 40, 34, 31, 30, 31); s.lineTo(18, 31); s.cubicTo(14, 31, 12, 40, 7, 39); s.cubicTo(0, 38, 2, 14, 13, 14); s.close();
            shape(s, 0xFFF0F3F8, 0xFF8794AA, grey);
            line(4, 0xFF333B49, 15, 18, 15, 27); line(4, 0xFF333B49, 10.5f, 22.5f, 19.5f, 22.5f);
            dot(33, 18.5f, 2.3f, 0xFFE8B020); dot(37, 22.5f, 2.3f, 0xFFD8402C); dot(29, 22.5f, 2.3f, 0xFF3C7FDC); dot(33, 26.5f, 2.3f, 0xFF3FA535);
        } else if (g == R.drawable.ic_store) {
            arc(24, 16, 8.5f, 180, 180, 3, 0xFF7A4A12);
            shape(closed(8, 15, 40, 15, 43, 43, 5, 43), 0xFF8DBBFF, 0xFF1F55BE, navy);
            shape(closed(24, 20, 27, 27, 34, 27.5f, 28.5f, 32, 30.5f, 39, 24, 35, 17.5f, 39, 19.5f, 32, 14, 27.5f, 21, 27), 0xFFFFF7B0, 0xFFFFC928, 0);
        } else if (g == R.drawable.ic_book) {
            rect(8, 5, 32, 38, 2, 0xFFC98AE0, 0xFF6A2E92, 0xFF3F1659); rect(11, 38, 29, 5, 0, 0xFFFFFFFF, 0xFFD9D3C0, 0xFF3F1659);
            rect(16, 12, 17, 9, 0, 0xFFFFF6D0, 0xFFF0D88A, 0); line(1.6f, 0x60FFFFFF, 12, 7, 12, 36);
        } else if (g == R.drawable.ic_palette) {
            Path s = new Path();
            s.moveTo(24, 6); s.cubicTo(50, 6, 50, 32, 34, 30); s.cubicTo(25, 28, 32, 42, 22, 42); s.cubicTo(-4, 40, 0, 6, 24, 6); s.close();
            shape(s, 0xFFF9DDB0, 0xFFC98C46, 0xFF6E4418);
            dot(14, 21, 3.6f, 0xFFD8402C); dot(22, 13.5f, 3.6f, 0xFFF2C01E); dot(32, 14, 3.6f, 0xFF3FA535); dot(38, 22, 3.6f, 0xFF3C7FDC); dot(13, 31, 3.6f, 0xFF8658B8);
        } else if (g == R.drawable.ic_tune) {
            window(4, 6, 40, 36);
            float[] v = { 30, 16, 26 };
            for (int i = 0; i < 3; i++) { line(2, 0xFF8FA6CC, 10, 20 + i * 7.5f, 38, 20 + i * 7.5f); rect(v[i], 16.8f + i * 7.5f, 4.5f, 6.5f, 1, 0xFFA6E59A, 0xFF1F8A2C, 0xFF11561A); }
        } else if (g == R.drawable.ic_wb_sunny) {
            for (int i = 0; i < 8; i++) { double t = i * Math.PI / 4; line(3.6f, 0xFFF2A51E, 24 + (float) Math.cos(t) * 16, 24 + (float) Math.sin(t) * 16, 24 + (float) Math.cos(t) * 20.5f, 24 + (float) Math.sin(t) * 20.5f); }
            ball(24, 24, 11.5f, 0xFFFFF9C0, 0xFFFFB61E, 0xFFB87A10);
        } else if (g == R.drawable.ic_cloud) {
            Path s = new Path(); s.addCircle(16, 28, 10, Path.Direction.CW);
            for (float[] b : new float[][] { { 27, 21, 12 }, { 36, 30, 8.5f } }) { Path q = new Path(); q.addCircle(b[0], b[1], b[2], Path.Direction.CW); s.op(q, Path.Op.UNION); }
            s.op(closed(14, 26, 38, 26, 38, 38.4f, 14, 38), Path.Op.UNION); shape(s, 0xFFFFFFFF, 0xFFAECBF0, 0xFF5E80B4);
        } else if (g == R.drawable.ic_dialpad || g == R.drawable.ic_keyboard) {
            boolean pad = g == R.drawable.ic_dialpad;
            if (pad) rect(8, 3, 32, 42, 4, 0xFFE7ECF4, 0xFF8D9AB0, grey); else rect(2, 13, 44, 23, 3, 0xFFF7F4E8, 0xFFBDB79E, 0xFF6E6A56);
            for (int y = 0; y < (pad ? 4 : 2); y++) for (int x = 0; x < (pad ? 3 : 6); x++)
                rect((pad ? 12 + x * 8.6f : 5.5f + x * 6.4f), (pad ? 7.5f : 16.5f) + y * (pad ? 9 : 6), pad ? 6.8f : 5, pad ? 6.6f : 4.6f, 1.2f, 0xFFFFFFFF, pad ? 0xFFB9CBEA : 0xFFE0DCC8, pad ? 0xFF44598A : 0xFF8A856C);
            if (!pad) rect(13, 28.8f, 22, 4.4f, 1.2f, 0xFFFFFFFF, 0xFFE0DCC8, 0xFF8A856C);
        } else if (g == R.drawable.ic_wifi) {
            for (int i = 0; i < 3; i++) arc(24, 26, 7 + i * 6, 215, 110, 3, 0xFF3FA535);
            rect(5, 31, 38, 12, 2.5f, 0xFFE7ECF4, 0xFF8D9AB0, grey);
            for (int i = 0; i < 3; i++) dot(12 + i * 6, 37, 1.8f, 0xFF46D23A); dot(37, 37, 2.4f, 0xFF3C7FDC); dot(24, 26, 3, 0xFF2C701A);
        } else if (g == R.drawable.ic_bluetooth) {
            Path s = new Path(); s.addOval(new RectF(10, 3, 38, 45), Path.Direction.CW); shape(s, 0xFF8FC1FF, 0xFF1546B0, navy);
            line(3, 0xFFFFFFFF, 17, 17, 31, 31, 24, 38, 24, 10, 31, 17, 17, 31);
        } else if (g == R.drawable.ic_videocam) {
            shape(closed(30, 24, 45, 15, 45, 37, 30, 30), 0xFFB9C2D0, 0xFF5B6474, grey);
            rect(4, 17, 28, 22, 3, 0xFFF0F3F8, 0xFF7F8A9C, grey); ball(12, 11, 7, 0xFF8892A2, 0xFF2C323D, grey); ball(25, 11, 6, 0xFF8892A2, 0xFF2C323D, grey);
            dot(9.5f, 34, 2, 0xFFE23A20);
        } else if (g == R.drawable.ic_chat) {
            bubble(3, 5, 29, 20, true, 0xFFFFFFFF, 0xFFA9CBF7, 0xFF3A5FA8); bubble(17, 19, 28, 18, false, 0xFFFFF9C8, 0xFFF3C850, gold);
            for (int i = 0; i < 3; i++) dot(24 + i * 7, 28, 2, 0xFF7A5A10);
        } else if (g == R.drawable.ic_directions_bus) {
            rect(9, 38, 7, 7, 2, 0xFF5B6474, 0xFF22272F, 0); rect(32, 38, 7, 7, 2, 0xFF5B6474, 0xFF22272F, 0);
            rect(6, 4, 36, 37, 5, 0xFFFFE27A, 0xFFE8961E, 0xFF7A4A12); rect(10, 11, 28, 14, 1.5f, 0xFFD5ECFF, 0xFF4E87CC, 0xFF7A4A12);
            dot(13, 33, 3, 0xFFFFFFFF); dot(35, 33, 3, 0xFFFFFFFF); line(2, 0xFF7A4A12, 20, 34, 28, 34);
        } else return false;
        return true;
    }
}
