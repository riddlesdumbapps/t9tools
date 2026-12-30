package com.t9tools.launchpad;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Build;
import android.os.SystemClock;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Modern theme: soft tonal surfaces, round shapes and one family of colours, all grown from a single seed. The
 * seed is the wallpaper's main colour unless another is picked in settings.
 */
final class Modern {
    static final String WALLPAPER = "wallpaper";
    static final String[] COLORS = { WALLPAPER, "blue", "teal", "green", "yellow", "orange", "rose", "purple", "grey" };
    static final String[] COLOR_NAMES = { "From wallpaper", "Blue", "Teal", "Green", "Yellow", "Orange", "Rose", "Purple", "Grey" };
    private static final int[] SEEDS = { 0, 0xFF1A66D0, 0xFF00796F, 0xFF3A7D32, 0xFF8A6A00, 0xFFB4541A, 0xFFB83265, 0xFF7446B8, 0xFF77777A };
    private static final int BLUE = SEEDS[1];

    /** Roles, named as in Material Design. Card is what rows sit on; pick is the highlight. */
    final boolean dark;
    final int surface, card, text, soft, primary, onPrimary, tonal, onTonal, pick, onPick, faint, alert, inverse, onInverse;

    Modern(int seed, boolean dark) {
        this.dark = dark;
        double[] s = lch(seed);
        double hue = s[2], c = s[1] < 6 ? 4 : Math.max(38, Math.min(s[1], 56)), low = c < 10 ? 3 : 17, paper = c < 10 ? 1 : 4;
        surface = tone(dark ? 7 : 94, paper, hue);
        card = tone(dark ? 15 : 99, paper, hue);
        text = tone(dark ? 92 : 10, paper, hue);
        soft = tone(dark ? 78 : 34, paper * 1.7, hue);
        primary = tone(dark ? 82 : 40, c, hue);
        onPrimary = tone(dark ? 18 : 100, c, hue);
        tonal = tone(dark ? 28 : 88, low, hue);
        onTonal = tone(dark ? 90 : 18, low + 6, hue);
        pick = tone(dark ? 36 : 80, c, hue);
        onPick = tone(dark ? 97 : 8, low, hue);
        faint = tone(dark ? 45 : 72, paper * 1.7, hue);
        alert = dark ? 0xFFFFB4AB : 0xFFB3261E;
        inverse = tone(dark ? 90 : 20, paper, hue);
        onInverse = tone(dark ? 10 : 96, paper, hue);
    }
    static Modern of(Context c, Store s) {
        String color = s.get("modcolor", WALLPAPER), light = s.get("modlight", "auto");
        int i = java.util.Arrays.asList(COLORS).indexOf(color);
        boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return new Modern(i <= 0 ? wallpaper(c, s) : SEEDS[i], light.equals("auto") ? night : light.equals("dark"));
    }

    /** The wallpaper's strongest colour; failing that the phone's own accent, and failing that blue. */
    private static int wallpaper(Context c, Store s) {
        int k = Paper.seed(c, s);
        if (k != 0) return k;
        if (Build.VERSION.SDK_INT >= 31) try {
            k = c.getColor(android.R.color.system_accent1_600);
            if (lch(k)[1] >= 6) return k;
        } catch (RuntimeException e) { /* not on this phone */ }
        return BLUE;
    }

    // --- colour: hue and strength from OKLab, where blues stay blue as they get lighter; lightness from CIE L*,
    // which is what decides whether text can be read
    private static final double STRENGTH = 370;    // brings OKLab's small numbers into a 0-100 range
    private static double line(int v) { double x = v / 255.0; return x <= 0.04045 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4); }
    private static final double[] LINES = new double[256];
    static { for (int i = 0; i < 256; i++) LINES[i] = line(i); }
    /** How bright a colour is, 0 to 1, for going through a whole picture. */
    static double light(int p) { return 0.2126 * LINES[p >> 16 & 255] + 0.7152 * LINES[p >> 8 & 255] + 0.0722 * LINES[p & 255]; }
    /** Lightness, strength and hue. */
    static double[] lch(int p) {
        double r = LINES[p >> 16 & 255], g = LINES[p >> 8 & 255], b = LINES[p & 255], y = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b), m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b),
            s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
        double a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s, k = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s;
        return new double[] { y > 216 / 24389.0 ? 116 * Math.cbrt(y) - 16 : y * 24389 / 27, Math.hypot(a, k) * STRENGTH, Math.atan2(k, a) };
    }
    /** The colour with this lightness (0-100) and hue, as strong as asked or as strong as a screen can show. */
    static int tone(double light, double c, double hue) {
        double want = light > 8 ? Math.pow((light + 16) / 116, 3) : light * 27 / 24389;
        for (; ; c -= 1) {
            if (c < 0) c = 0;
            double a = c / STRENGTH * Math.cos(hue), k = c / STRENGTH * Math.sin(hue), lo = 0, hi = 1.05, r = 0, g = 0, b = 0;
            for (int i = 0; i < 22; i++) {         // the OKLab lightness that is as bright as wanted
                double o = (lo + hi) / 2, l = o + 0.3963377774 * a + 0.2158037573 * k, m = o - 0.1055613458 * a - 0.0638541728 * k, s = o - 0.0894841775 * a - 1.2914855480 * k;
                l = l * l * l; m = m * m * m; s = s * s * s;
                r = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s;
                g = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s;
                b = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s;
                if (0.2126 * r + 0.7152 * g + 0.0722 * b < want) lo = o; else hi = o;
            }
            if (c == 0 || Math.min(r, Math.min(g, b)) > -0.002 && Math.max(r, Math.max(g, b)) < 1.002) return Color.rgb(code(r), code(g), code(b));
        }
    }
    private static int code(double v) {
        v = Math.max(0, Math.min(1, v));
        return (int) Math.round(255 * (v <= 0.0031308 ? 12.92 * v : 1.055 * Math.pow(v, 1 / 2.4) - 0.055));
    }

    // --- shapes
    private static final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    static void round(Ui ui, float x, float y, float w, float h, float r, int color) {
        p.setStyle(Paint.Style.FILL); p.setColor(color);
        ui.c.drawRoundRect(x, y, x + w, y + h, r, r, p);
    }
    static void ring(Ui ui, float x, float y, float w, float h, float r, int color) { ring(ui, x, y, w, h, r, ui.px(1.5f), color); }
    static void ring(Ui ui, float x, float y, float w, float h, float r, float s, int color) {
        float i = s / 2;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s); p.setColor(color);
        ui.c.drawRoundRect(x + i, y + i, x + w - i, y + h - i, r, r, p);
    }
    /** Roundness of the panes on the home screen, and of a folder open in the place of one. */
    static final int SHEET = 20;
    static Path sheet(Ui ui, RectF r) {
        Path s = new Path();
        s.addRoundRect(r, ui.px(SHEET), ui.px(SHEET), Path.Direction.CW);
        return s;
    }
    static void circle(Ui ui, float cx, float cy, float r, int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); ui.c.drawCircle(cx, cy, r, p); }
    /** A row's card: large corners where a group begins or ends, small ones inside it. */
    static void card(Ui ui, float x, float y, float w, float h, boolean first, boolean last) {
        float a = ui.px(first ? 13 : 3), b = ui.px(last ? 13 : 3);
        Path s = new Path();
        s.addRoundRect(new RectF(x, y, x + w, y + h), new float[] { a, a, a, a, b, b, b, b }, Path.Direction.CW);
        p.setStyle(Paint.Style.FILL); p.setColor(ui.frost ? Frost.card : ui.t.m.card);
        ui.c.drawPath(s, p);
    }
    /** An icon in a round spot, or an app's own icon as it is. */
    static void spot(Ui ui, Ic ic, float cx, float cy, float d, int back, int fore) {
        if (ic.component != null && !ui.simpleIcons) { ui.icon(ic, cx, cy, d * 0.94f / ui.u, fore); return; }
        circle(ui, cx, cy, d / 2, back);
        ui.icon(ic, cx, cy, d * 0.54f / ui.u, fore);
    }
    /** A folder's spot, with small versions of the first things in it. */
    static void folder(HomeActivity a, Ui ui, Store.Folder f, float cx, float cy, float d, int back, int fore) {
        circle(ui, cx, cy, d / 2, back);
        int n = Math.min(4, f.items.size());
        if (n == 0) { ui.glyph(R.drawable.ic_folder, cx, cy, d * 0.54f / ui.u, fore); return; }
        float s = d * 0.145f;
        for (int i = 0; i < n; i++) ui.icon(a.actions.icon(f.items.get(i)), cx + (i % 2 == 0 ? -s : s), cy + (n <= 2 ? 0 : i < 2 ? -s : s), d * 0.25f / ui.u, fore);
    }

    /** Softkey labels on three buttons that never change size or place, whatever they say. OK is the filled one. */
    static void labels(Ui ui, String[] said, float y, float h) {
        Modern t = ui.t.m;
        float gap = ui.px(3), w = (ui.w - 4 * gap) / 3, top = y + ui.px(1), b = h - ui.px(4);
        for (int i = 0; i < 3; i++) {
            if (said[i].isEmpty()) continue;
            boolean ok = i == 1;
            float x = gap + i * (w + gap), room = w - ui.px(8), size = 13;
            String s = said[i].equals("Notifications") ? "Notifs" : said[i];      // as it reads when there are some
            while (s.indexOf(' ') > 0 && ui.width(s, 11, true) > room) s = s.substring(0, s.lastIndexOf(' '));   // whole words, never "Launchpad s..."
            round(ui, x, top, w, b, b / 2, ok ? t.primary : t.tonal);
            while (size > 10 && ui.width(s, size, true) > room) size -= .5f;
            ui.middle(s, x + w / 2, top + b / 2, size, ok ? t.onPrimary : t.onTonal, true, Ui.C, room);
        }
    }

    // --- movement
    private static final int GLIDE_MS = 170;
    private static final class Glide { float x0, y0, x, y; long start; }
    private static final Map<Object, Glide> glides = new WeakHashMap<>();
    static float ease(float f) { float left = 1 - Math.max(0, Math.min(1, f)); return 1 - left * left * left; }
    /** How pages open. The store keeps the first names. */
    static final String[] MOTIONS = { "shade", "zoom", "fade", "up", "slide", "none" }, MOTION_NAMES = { "Pull down", "Zoom from center", "Fade", "Slide up", "Slide from right", "None" };
    /** How apps open. Android moves those itself, at its own speed, and of an app's wishes it only follows these. */
    static final String[] APP_MOTIONS = { "phone", "zoom", "fade", "none" }, APP_MOTION_NAMES = { "Phone's own", "Zoom from center", "Fade", "None" };
    /** The kinds of page that each have their own, and what they start with. */
    static final String[] MOVERS = { "motquick", "motapps", "motnotes", "motfolder", "motother" }, MOVER_NAMES = { "Quick settings", "All Apps", "Notifications", "Folders", "Other pages" };
    private static final String[] FIRST = { "shade", "none", "none", "tile", "zoom" };
    static String motion(Store s, String mover) { return s.get(mover, FIRST[java.util.Arrays.asList(MOVERS).indexOf(mover)]); }
    static final String[] SPEEDS = { "fast", "normal", "slow" }, SPEED_NAMES = { "Fast", "Normal", "Slow" };
    static final float[] PACES = { .6f, 1, 1.6f };
    static String speed(Store s) { return s.get("motionspeed", "normal"); }
    /** What the length of every animation is multiplied by. */
    static float pace = 1;
    /** Set when animations are off in our own settings. */
    static boolean off;
    /** Whether animations are off here or in the phone's settings. Android also turns them off to save battery. */
    static boolean still() { return off || !android.animation.ValueAnimator.areAnimatorsEnabled(); }
    /** Where the highlight of this page is now, on its way to x, y. On a page not seen before it is already there. */
    static float[] glide(Ui ui, Object page, float x, float y) {
        long now = SystemClock.uptimeMillis();
        Glide g = glides.get(page);
        if (g == null || still()) {
            glides.put(page, g = new Glide());
            g.x0 = g.x = x; g.y0 = g.y = y; g.start = now - (long) (GLIDE_MS * pace) - 1;
        }
        float f = ease((now - g.start) / (GLIDE_MS * pace)), px = g.x0 + (g.x - g.x0) * f, py = g.y0 + (g.y - g.y0) * f;
        if (g.x != x || g.y != y) { g.x0 = px; g.y0 = py; g.x = x; g.y = y; g.start = now; }
        if (now - g.start < GLIDE_MS * pace) ui.animating = true;
        return new float[] { px, py };
    }
    /** The next highlight on this page appears in place. */
    static void settle(Object page) { glides.remove(page); }
}
