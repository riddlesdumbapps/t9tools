package com.t9tools.launchpad;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

/**
 * Modern: a whole page of frosted glass, with the home screen blurred behind it as under Android's own panel. The blur
 * is made once, when the page opens, from a copy that is smaller the wider the blur is. The phone's own wallpaper can't be read, so there the glass is
 * a stronger tint, and blurred only if Android does it.
 */
final class Frost {
    /** Percent, on the same curve as the glass on the home screen. */
    static int glass(Store s) { return Integer.parseInt(s.get("frost", "40")); }
    /** Percent, spreading as far as on the home screen. Half is as it was before it could be set. */
    static int blur(Store s) { return Integer.parseInt(s.get("frostblur", "50")); }
    /** How many times smaller the copy is: a slight blur needs the detail, a wide one hides that it is gone. */
    private static int smaller(float spread) { return spread == 0 ? 1 : spread < 8 ? 2 : 4; }

    // What is drawn on the glass follows from what is behind it. Worked out once for each picture and opacity.
    /** Words straight on the glass, and a glow around them where it is needed to read them, or 0. */
    static int ink, glow;
    /** The see-through panel behind a tile or a row, and words on it. */
    static int card, cardInk, cardSoft;
    private static String knownFor = "";
    private static Bitmap knownPic;

    private static Bitmap pic;
    private static Theme madeFor;
    private static int madeBy;                     // the blur it has
    private Frost() { }

    static boolean wanted(Store s) { return s.get("quickglass", "on").equals("on"); }
    static boolean on(HomeActivity a) { return a.ui.t != null && a.ui.t.m != null && wanted(a.store); }
    /** The same for folders, which have their own setting. */
    static boolean folders(HomeActivity a) { return a.ui.t != null && a.ui.t.m != null && a.store.get("folderglass", "on").equals("on"); }
    /** The next page shows the home screen as it is then. */
    static void forget() { pic = knownPic = null; knownFor = ""; }

    /** Set while a page is drawn without its glass, which is then drawn separately. */
    static boolean bare;
    /** Draws the glass, and has cards let it through until ui.frost is cleared. Does nothing where it is off. */
    static void begin(HomeActivity a, Ui ui, float top, float bottom) {
        if (on(a)) start(a, ui, top, bottom);
    }
    static void start(HomeActivity a, Ui ui, float top, float bottom) {
        ui.frost = true;
        boolean phone = Paper.mode(a, a.store).equals(Paper.PHONE);
        if (!phone) picture(a, ui, top, bottom);
        inks(a, ui, phone);
        if (!bare) ground(a, ui, top, bottom);
    }
    static void ground(HomeActivity a, Ui ui, float top, float bottom) {
        boolean phone = Paper.mode(a, a.store).equals(Paper.PHONE);
        if (!phone) {
            picture(a, ui, top, bottom);
            ui.c.drawBitmap(pic, null, new Rect(0, 0, ui.w, ui.h), new Paint(Paint.FILTER_BITMAP_FLAG));
        }
        ui.box(0, 0, ui.w, ui.h, clear(ui.t.m.surface, Paper.tint(glass(a.store))));
    }
    private static void picture(HomeActivity a, Ui ui, float top, float bottom) {
        if (pic == null || madeFor != ui.t || madeBy != blur(a.store) || madeW != ui.w || madeH != ui.h) make(a, ui, top, bottom);
    }
    private static int madeW, madeH;
    static int clear(int color, float much) { return Math.round(much * 255) << 24 | color & 0xFFFFFF; }

    private static void make(HomeActivity a, Ui ui, float top, float bottom) {
        int blur = blur(a.store);
        float spread = Paper.spread(blur, ui.w);
        int k = smaller(spread);
        Bitmap b = Bitmap.createBitmap(Math.max(1, ui.w / k), Math.max(1, ui.h / k), Bitmap.Config.ARGB_8888);
        Canvas real = ui.c;
        boolean moving = ui.animating;
        ui.c = new Canvas(b);
        ui.c.drawColor(ui.t.bg);
        ui.c.scale(b.getWidth() / (float) ui.w, b.getHeight() / (float) ui.h);
        if (Paper.mode(a, a.store).equals(Paper.OWN)) Paper.draw(ui);
        a.stack.get(0).draw(ui, top, bottom);
        ui.c = real;
        ui.animating = moving;
        pic = blur == 0 ? b : Paper.soften(b, spread / k);
        madeFor = ui.t; madeBy = blur; madeW = ui.w; madeH = ui.h;
    }

    private static void inks(HomeActivity a, Ui ui, boolean phone) {
        int percent = glass(a.store), back = phone ? Paper.behind(a, ui, false, 0, 0, ui.h) : 0;
        String key = percent + "/" + System.identityHashCode(ui.t) + "/" + phone + back;
        if (key.equals(knownFor) && (phone || knownPic == pic)) return;
        knownFor = key; knownPic = phone ? null : pic;
        int[] px = { back };
        if (!phone) {
            int w = pic.getWidth(), h = pic.getHeight(), step = Math.max(1, w / 120), n = 0;       // every pixel of a small copy, some of a large one
            int[] all = new int[w * h];
            pic.getPixels(all, 0, w, 0, 0, w, h);
            px = new int[((h + step - 1) / step) * ((w + step - 1) / step)];
            for (int y = 0; y < h; y += step) for (int x = 0; x < w; x += step) px[n++] = all[y * w + x];
        }
        work(ui.t.m, px, Paper.tint(percent), phone);
    }
    /** @param px everything that can be behind the glass */
    static void work(Modern m, int[] px, float tint, boolean guess) {
        long r = 0, g = 0, b = 0;
        int dark = px[0], light = px[0];
        double low = 2, high = -1;
        for (int p : px) {
            r += p >> 16 & 255; g += p >> 8 & 255; b += p & 255;
            double l = Modern.light(p);
            if (l < low) { low = l; dark = p; }
            if (l > high) { high = l; light = p; }
        }
        int n = px.length, middle = android.graphics.Color.rgb((int) (r / n), (int) (g / n), (int) (b / n));
        ink = Paper.ink(m.text, PcIcons.mix(middle, m.surface, tint) | 0xFF000000, 4.5);
        boolean white = android.graphics.Color.luminance(ink) > .5;
        int worst = PcIcons.mix(white ? light : dark, m.surface, tint) | 0xFF000000;       // where these words are hardest to read
        glow = guess || Paper.contrast(ink, worst) < 4.5 ? 0xD0000000 | (white ? 0 : 0xFFFFFF) : 0;
        int color = white == m.dark ? m.card : white ? 0xFF101114 : 0xFFFFFFFF;
        float much = Math.max(guess ? .4f : 0, .2f + .6f * tint);          // as see-through as asked, but never so much that words get lost
        while (much < .95f && Paper.contrast(ink, PcIcons.mix(worst, color, much) | 0xFF000000) < 4.6) much += .02f;
        card = clear(color, much);
        cardInk = ink;
        cardSoft = Paper.contrast(m.soft, PcIcons.mix(worst, color, much) | 0xFF000000) >= 4.6 ? m.soft : ink;
    }
}
