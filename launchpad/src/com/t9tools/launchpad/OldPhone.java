package com.t9tools.launchpad;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Paint;
import android.graphics.Shader;

/** What makes the Nostalgic theme look like a green dot-matrix phone screen of the late nineties. */
final class OldPhone {
    static final int UNLIT = 0xFF91AF3B, SEAM = 0xFF97B741;
    private static final String[] MAST = { "#####", "#.#.#", ".###.", "..#..", "..#..", "..#..", "..#.." };
    private static final String[] CELL = { ".###.", "##.##", "#...#", "#...#", "#...#", "#...#", "#####" };
    // Status symbols, drawn by hand on the same dots as the bold text beside them.
    private static final String[] WIFI = { ".#########.", "###########", "##.......##", "...#####...", "..#######..", "..##...##..", "...........", "....###....", "....###...." };
    private static final String[] WIFI_LOW = { "...........", "...........", "...........", "...#####...", "..#######..", "..##...##..", "...........", "....###....", "....###...." };
    private static final String[] BLUETOOTH = { "...###..", "...####.", "##.##.##", ".######.", "..####..", ".######.", "##.##.##", "...####.", "...###.." };
    private static final String[] PLANE = { "....#....", "...###...", "...###...", ".#######.", "#########", "##.###.##", "...###...", "..#####..", "..##.##.." };
    private static final String[] VIBRATE = { "....#####....", "....#####....", "##..#...#..##", "##..#...#..##", "##..#...#..##", "##..#...#..##", "##..#####..##", "....##.##....", "....#####...." };
    private static final String[] MUTE = { "....##.......", "...###.......", "######.##..##", "######..####.", "######...##..", "######..####.", "######.##..##", "...###.......", "....##......." };
    private static final String[] ALARM = { "##.......##", "#..#####..#", "..#######..", ".####.####.", ".####.####.", ".####...##.", "..#######..", "...#####...", "..##...##.." };
    private static String[] sprite(int glyph) {
        return glyph == R.drawable.ic_wifi || glyph == R.drawable.ic_wifi_2_bar ? WIFI : glyph == R.drawable.ic_wifi_1_bar ? WIFI_LOW : glyph == R.drawable.ic_bluetooth ? BLUETOOTH
            : glyph == R.drawable.ic_airplanemode_active ? PLANE : glyph == R.drawable.ic_vibration ? VIBRATE : glyph == R.drawable.ic_volume_off ? MUTE : ALARM;
    }
    /** Draws a status symbol standing on base, with dots of the given size. Returns its width. */
    static float symbol(Ui ui, int glyph, float x, float base, float d) {
        String[] s = sprite(glyph);
        x = Math.round(x);
        float y = Math.round(base) - s.length * d;
        for (int r = 0; r < s.length; r++) for (int c = 0; c < s[r].length(); c++) if (s[r].charAt(c) == '#') ui.box(x + c * d, y + r * d, d, d, ui.t.fg);
        return s[0].length() * d;
    }

    /** Dots across each step of a meter, from the bottom up. */
    private static final int[] STEPS = { 1, 1, 2, 2, 3, 3 };
    private OldPhone() { }

    private static final Paint seams = new Paint();
    private static float made;
    /** The seams between the dots of the screen, faint enough to read through. */
    static void screen(Ui ui, float w, float h) {
        if (made != ui.u) {
            made = ui.u;
            int n = Math.max(2, Math.round(2 * ui.u));
            Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
            for (int i = 0; i < n; i++) { b.setPixel(i, n - 1, SEAM); b.setPixel(n - 1, i, SEAM); }
            seams.setShader(new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
        }
        ui.c.drawRect(0, 0, w, h, seams);
    }

    static float dot(Ui ui) { return Math.max(2, Math.round(2.5f * ui.u)); }
    /** A sealed envelope, 24 dots square: what a message looked like then. */
    static void envelope(int[] a, int ink) {
        for (int y = 4; y < 20; y++) for (int x = 0; x < 24; x++) {
            int fold = Math.min(x, 23 - x) * 9 / 12 + 5;
            if (x < 2 || x > 21 || y < 6 || y > 17 || y == fold || y == fold + 1) a[y * 24 + x] = ink;
        }
    }

    /** Room a meter needs at its edge of the screen. */
    static float room(Ui ui) { return 5 * dot(ui) + ui.px(4); }

    /** How many of the six steps are lit for a signal of 0 to 4. */
    static int signalSteps(int level) { return level <= 0 ? 0 : level == 1 ? 2 : level == 2 ? 3 : level == 3 ? 5 : 6; }
    static int batterySteps(int percent) { return percent <= 0 ? 0 : Math.min(6, (percent * 6 + 99) / 100); }

    /** A stepped meter standing on its symbol, along the left or right edge. */
    static void meter(Ui ui, boolean left, int lit, float top, float bottom) {
        float d = dot(ui), x = left ? ui.px(2) : ui.w - ui.px(2) - 5 * d;
        String[] sign = left ? MAST : CELL;
        float y = bottom - sign.length * d;
        for (int r = 0; r < sign.length; r++) for (int c = 0; c < 5; c++) if (sign[r].charAt(c) == '#') cell(ui, x + c * d, y + r * d, d, ui.t.fg);
        y -= 2 * d;
        int gap = 2, each = (int) ((y - top) / d / STEPS.length) - gap;
        for (int s = 0; s < STEPS.length; s++) {
            y -= each * d;
            for (int r = 0; r < each; r++) for (int c = 0; c < STEPS[s]; c++)
                cell(ui, left ? x + c * d : x + (4 - c) * d, y + r * d, d, s < lit ? ui.t.fg : UNLIT);
            y -= gap * d;
        }
    }
    private static void cell(Ui ui, float x, float y, float d, int color) { ui.box(x, y, d - 1, d - 1, color); }
}
