package com.t9tools.launchpad;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

/** The Old PC theme's furniture: desktop picture, windows, taskbar and balloons, in the spirit of the year 2000. */
final class OldPc {
    static final int BLUE = 0xFF2A5FC4, PICK = 0xFF2F66C0, CREAM = 0xFFECE9DA, WHITE = 0xFFFFFFFF, TASK = 0xFF2358CC, LINK = 0xFF2459B8;
    private OldPc() { }

    private static final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static void fade(Ui ui, RectF r, float radius, int... colors) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        p.setShader(new LinearGradient(0, r.top, 0, r.bottom, colors, null, Shader.TileMode.CLAMP));
        ui.c.drawRoundRect(r, radius, radius, p);
        p.setShader(null);
    }
    private static void rim(Ui ui, RectF r, float radius, float w, int color) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setColor(color);
        ui.c.drawRoundRect(r.left + w / 2, r.top + w / 2, r.right - w / 2, r.bottom - w / 2, radius, radius, p);
    }

    // --- desktop
    private static Bitmap paper;
    static void desktop(Ui ui) {
        if (paper == null || paper.getWidth() != ui.w || paper.getHeight() != ui.h) paper = paint(ui.w, ui.h);
        ui.c.drawBitmap(paper, 0, 0, null);
    }
    static void forget() { paper = null; }
    /** Rolling fields under a morning sky. Drawn once for each screen size. */
    private static Bitmap paint(int w, int h) {
        Bitmap b = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setDither(true);
        q.setShader(new LinearGradient(0, 0, 0, h * 0.75f, new int[] { 0xFF1F5CC0, 0xFF4B8FE4, 0xFFB5D8F8 }, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, q);
        float[][] puffs = { { .12f, .30f, .20f }, { .27f, .28f, .15f }, { .38f, .31f, .11f }, { .74f, .43f, .20f }, { .90f, .41f, .16f }, { .60f, .455f, .12f }, { .2f, .53f, .13f }, { .32f, .54f, .09f }, { .84f, .12f, .12f }, { .95f, .13f, .1f } };
        for (float[] s : puffs) {
            float r = s[2] * w;
            c.save();
            c.translate(s[0] * w, s[1] * h);
            c.scale(1, 0.45f);
            q.setShader(new RadialGradient(0, 0, r, new int[] { 0xE0FFFFFF, 0x90FFFFFF, 0x00FFFFFF }, new float[] { 0, 0.45f, 1 }, Shader.TileMode.CLAMP));
            c.drawCircle(0, 0, r, q);
            c.restore();
        }
        hill(c, q, w, h, .66f, .60f, .70f, 0xFF9CC58A, 0xFF5E9A5C);
        hill(c, q, w, h, .76f, .74f, .64f, 0xFF9AD15A, 0xFF4F9A2E);
        hill(c, q, w, h, .72f, .86f, .84f, 0xFF7CC23C, 0xFF2E7A1C);
        // one tree, on the far slope
        float x = w * .335f, y = h * .622f, s = w / 240f;
        q.setShader(null);
        q.setColor(0xFF5A3E22); c.drawRect(x - s, y, x + s, y + 9 * s, q);
        q.setShader(new RadialGradient(x - 3 * s, y - 6 * s, 14 * s, 0xFF6DB23C, 0xFF255F1B, Shader.TileMode.CLAMP));
        c.drawCircle(x, y - 3 * s, 8.5f * s, q);
        c.drawCircle(x - 5 * s, y, 5.5f * s, q);
        c.drawCircle(x + 5 * s, y + s, 5.5f * s, q);
        return b;
    }
    private static void hill(Canvas c, Paint q, int w, int h, float a, float m, float z, int top, int low) {
        Path s = new Path();
        s.moveTo(0, a * h);
        s.cubicTo(w * .33f, (m - .03f) * h, w * .66f, (m + .01f) * h, w, z * h);
        s.lineTo(w, h); s.lineTo(0, h); s.close();
        q.setShader(new LinearGradient(0, Math.min(a, z) * h - h * .04f, 0, h, top, low, Shader.TileMode.CLAMP));
        c.drawPath(s, q);
    }

    // --- windows
    /** A window with a title bar and an empty white page. Returns where the page starts. */
    static float window(Ui ui, RectF r, String title, String right, float size) {
        float th = ui.lineH(size) + ui.px(6), e = ui.px(2), round = ui.px(6);
        ui.c.save();
        Path s = new Path();
        s.addRoundRect(r, new float[] { round, round, round, round, 0, 0, 0, 0 }, Path.Direction.CW);
        ui.c.clipPath(s);
        ui.box(r.left, r.top, r.width(), r.height(), 0xFF1B4FC0);
        RectF bar = new RectF(r.left, r.top, r.right, r.top + th);
        fade(ui, bar, 0, 0xFF7FB2FA, 0xFF2E6BE0, 0xFF2A62DA, 0xFF3676EE, 0xFF1C49AE);
        ui.box(r.left + e, r.top + th, r.width() - 2 * e, r.height() - th - e, WHITE);
        ui.c.restore();
        // the close button, for looks: Back closes a page
        float b = th - ui.px(6), x = r.right - ui.px(4) - b, y = r.top + ui.px(3);
        RectF k = new RectF(x, y, x + b, y + b);
        fade(ui, k, ui.px(2), 0xFFF2A088, 0xFFDD4A26, 0xFFB8300F);
        rim(ui, k, ui.px(2), Math.max(1, ui.u / 2), WHITE);
        p.setStrokeWidth(ui.px(1.5f)); p.setColor(WHITE); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
        float i = b * .3f;
        ui.c.drawLine(x + i, y + i, x + b - i, y + b - i, p); ui.c.drawLine(x + b - i, y + i, x + i, y + b - i, p);
        float end = x - ui.px(5), mid = r.top + th / 2;
        if (!right.isEmpty()) { ui.middle(right, end, mid, 12, WHITE, false, Ui.R, 0); end -= ui.width(right, 12, false) + ui.px(6); }
        shadowed(ui, title, r.left + ui.px(7), mid, size, 0xFF0E2C74, end - r.left - ui.px(7));
        return r.top + th;
    }
    private static void shadowed(Ui ui, String s, float x, float y, float size, int under, float max) {
        ui.middle(s, x + ui.px(.5f), y + ui.px(.5f), size, under, true, Ui.L, max);
        ui.middle(s, x, y, size, WHITE, true, Ui.L, max);
    }
    /** The strip under a folder's title that says where you are. */
    static float address(Ui ui, float y, String path) {
        float h = ui.lineH(12) + ui.px(7), x = ui.px(8) + ui.width("Address", 12, false);
        ui.box(ui.px(2), y, ui.w - ui.px(4), h, CREAM);
        ui.box(ui.px(2), y + h - ui.px(1), ui.w - ui.px(4), ui.px(1), 0xFFC9C5AE);
        ui.middle("Address", ui.px(5), y + h / 2, 12, 0xFF6B6857, false, Ui.L, 0);
        ui.box(x, y + ui.px(2), ui.w - x - ui.px(5), h - ui.px(5), WHITE);
        ui.outline(x, y + ui.px(2), ui.w - x - ui.px(5), h - ui.px(5), 0xFF8FA6CC);
        ui.glyph(R.drawable.ic_folder, x + ui.px(9), y + h / 2, 13, 0);
        ui.middle(path, x + ui.px(18), y + h / 2, 12, 0xFF000000, false, Ui.L, ui.w - x - ui.px(25));
        return y + h;
    }

    /** The highlight around a tile: tinted glass with a light edge. */
    static void pick(Ui ui, float x, float y, float w, float h, boolean desk) {
        RectF r = new RectF(x, y, x + w, y + h);
        if (desk) fade(ui, r, ui.px(4), 0xB06AA2F2, 0xC01E4FB4); else fade(ui, r, ui.px(4), 0xFFE9F1FE, 0xFFBFD5F8);
        rim(ui, r, ui.px(4), ui.px(1), desk ? 0xFFE4EEFF : PICK);
    }

    // --- taskbar
    static void taskbar(Ui ui, float y, float h) {
        RectF r = new RectF(0, y, ui.w, y + h);
        fade(ui, r, 0, 0xFF5A93F2, 0xFF2A62DA, 0xFF2358CC, 0xFF1B46AC);
        ui.box(0, y, ui.w, Math.max(1, ui.px(.5f)), 0xFF9CC2FB);
    }
    /** The row above the taskbar that holds signal, battery and the like. */
    static void tray(Ui ui, float y, float h) {
        fade(ui, new RectF(0, y, ui.w, y + h), 0, 0xFF3FA4EE, 0xFF1583D6, 0xFF0F6FBE);
        ui.box(0, y, ui.w, Math.max(1, ui.px(.5f)), 0xFFA8DBFF);
    }
    /** The softkey labels, as a green button, a task and a tray. */
    static void labels(Ui ui, String l, String m, String r, float size, float side, float y, float h) {
        taskbar(ui, y, h);
        float edge = ui.px(6), mid = y + h / 2, over = ui.px(8);
        if (!r.isEmpty()) {
            float x = ui.w - Math.min(side, ui.width(r, size, false)) - edge - over;
            fade(ui, new RectF(x, y, ui.w, y + h), 0, 0xFF5FB8F6, 0xFF1B8ADE, 0xFF1478C8);
            ui.box(x, y, ui.px(1), h, 0xFF0F3F96);
        }
        if (!l.isEmpty()) {
            float x = Math.min(side, ui.width(l, size, false)) + edge + over;
            RectF b = new RectF(-over, y + ui.px(.5f), x, y + h);
            fade(ui, b, ui.px(7), 0xFF8ED07E, 0xFF44A53A, 0xFF37962F, 0xFF23701F);
            rim(ui, b, ui.px(7), Math.max(1, ui.px(.5f)), 0xFF1D5A1A);
        }
        if (!m.isEmpty()) {
            float half = Math.min(ui.w * .3f, ui.width(m, size, true) / 2) + ui.px(6);
            RectF b = new RectF(ui.w / 2f - half, y + ui.px(2), ui.w / 2f + half, y + h - ui.px(2));
            fade(ui, b, ui.px(3), 0xFF1D47A6, 0xFF3A74E4);
            rim(ui, b, ui.px(3), Math.max(1, ui.px(.5f)), 0xFF163A8C);
        }
    }

    // --- small things
    static void badge(Ui ui, float x, float y, float w, float h) {
        RectF r = new RectF(x, y, x + w, y + h);
        fade(ui, r, h / 2, 0xFFF58A70, 0xFFC42A10);
        rim(ui, r, h / 2, ui.px(1), WHITE);
    }
    static void balloon(Ui ui, float x, float y, float w, float h) {
        RectF r = new RectF(x, y, x + w, y + h);
        fade(ui, r, ui.px(5), 0xFFFFFFF0, 0xFFFFFBD2);
        rim(ui, r, ui.px(5), ui.px(1), 0xFF5A5636);
    }
    static void thumb(Ui ui, float top, float bottom, float y, float h) {
        float w = ui.px(5), x = ui.w - ui.px(2) - w;
        ui.box(x, top, w, bottom - top, 0xFFEFF2FA);
        RectF r = new RectF(x, y, x + w, y + h);
        fade(ui, r, ui.px(1.5f), 0xFFD0DEFB, 0xFFA9C2F4);
        rim(ui, r, ui.px(1.5f), Math.max(1, ui.px(.5f)), 0xFF7C9BDD);
    }
    static void heading(Ui ui, float x, float y, float w) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        p.setShader(new LinearGradient(x, 0, x + w, 0, 0xFF6E9BE4, 0x006E9BE4, Shader.TileMode.CLAMP));
        ui.c.drawRect(x, y, x + w, y + ui.px(1), p);
        p.setShader(null);
    }
    /** The clock on the desktop: a little window with hands, digits and the date as its title. More is room for a strip below. */
    static void clock(Ui ui, float x, float y, float w, float h, float more, String time, String date) {
        float top = window(ui, new RectF(x, y, x + w, y + h + more), date, "", 13), e = ui.px(2);
        fade(ui, new RectF(x + e, top, x + w - e, y + h - e), 0, 0xFFFFFFFF, 0xFFE6EDF9);
        if (more > 0) { ui.box(x + e, y + h - e, w - 2 * e, more, CREAM); ui.box(x + e, y + h - e, w - 2 * e, ui.px(.5f), 0xFFC9C5AE); }
        float mid = (top + y + h - e) / 2, r = (y + h - e - top) / 2 - ui.px(4), cx = x + e + ui.px(7) + r;
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF7C9BDD); ui.c.drawCircle(cx, mid, r, p);
        p.setColor(WHITE); ui.c.drawCircle(cx, mid, r - ui.px(1.5f), p);
        java.util.Calendar now = java.util.Calendar.getInstance();
        for (int i = 0; i < 12; i++) hand(ui, cx, mid, i * 30, r * .74f, r * .86f, ui.px(i % 3 == 0 ? 2 : 1), 0xFF5478BE);
        float min = now.get(java.util.Calendar.MINUTE);
        hand(ui, cx, mid, now.get(java.util.Calendar.HOUR) * 30 + min / 2, 0, r * .48f, ui.px(2.5f), 0xFF16326E);
        hand(ui, cx, mid, min * 6, 0, r * .68f, ui.px(1.5f), 0xFF16326E);
        float left = cx + r;
        ui.middle(time, (left + x + w - e) / 2, mid, 40, 0xFF16326E, false, Ui.C, x + w - left);
    }
    private static void hand(Ui ui, float cx, float cy, float deg, float from, float to, float w, int color) {
        float s = (float) Math.sin(Math.toRadians(deg)), k = -(float) Math.cos(Math.toRadians(deg));
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(w); p.setColor(color);
        ui.c.drawLine(cx + s * from, cy + k * from, cx + s * to, cy + k * to, p);
    }
}
