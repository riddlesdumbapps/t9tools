package com.t9tools.atlas;

/** The Material You colours shared by the T9Tools apps, grown from one seed (see t9tools-look/Material.java). */
final class Look {
    static final String[] HUES = {"From phone", "Blue", "Teal", "Green", "Yellow", "Orange", "Rose", "Purple", "Grey"};
    private static final int[] SEEDS = {0, 0xFF1A66D0, 0xFF00796F, 0xFF3A7D32, 0xFF8A6A00, 0xFFB4541A, 0xFFB83265, 0xFF7446B8, 0xFF77777A};
    final int surface, card, text, soft, primary, onPrimary, tonal, onTonal, pick, onPick, faint, track, alert, onAlert, good;
    final boolean dark;

    Look(int hueChoice, int phone, boolean dark) {
        int seed = hueChoice > 0 && hueChoice < SEEDS.length ? SEEDS[hueChoice] : phone != 0 && lch(phone)[1] >= 6 ? phone : SEEDS[1];
        this.dark = dark; double[] s = lch(seed);
        double hue = s[2], c = s[1] < 6 ? 4 : Math.max(38, Math.min(s[1], 56)), low = c < 10 ? 3 : 17, paper = c < 10 ? 1 : 4;
        surface = tone(dark ? 7 : 94, paper, hue); card = tone(dark ? 15 : 99, paper, hue); text = tone(dark ? 92 : 10, paper, hue); soft = tone(dark ? 78 : 34, paper * 1.7, hue);
        primary = tone(dark ? 82 : 40, c, hue); onPrimary = tone(dark ? 18 : 100, c, hue); tonal = tone(dark ? 28 : 88, low, hue); onTonal = tone(dark ? 90 : 18, low + 6, hue);
        pick = tone(dark ? 36 : 80, c, hue); onPick = tone(dark ? 97 : 8, low, hue); faint = tone(dark ? 50 : 66, paper * 1.7, hue); track = tone(dark ? 32 : 86, low * .7, hue);
        alert = tone(dark ? 30 : 90, 30, .5); onAlert = tone(dark ? 90 : 30, 45, .5); good = tone(dark ? 75 : 42, 40, 2.5);
    }

    // ---------------------------------------------------------------- colour: hue and strength from OKLab, lightness from CIE L*, as in Launchpad
    private static final double STRENGTH = 370;
    private static double line(int v) { double x = v / 255.0; return x <= 0.04045 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4); }
    /** Lightness, strength and hue. */
    static double[] lch(int p) {
        double r = line(p >> 16 & 255), g = line(p >> 8 & 255), b = line(p & 255), y = 0.2126 * r + 0.7152 * g + 0.0722 * b;
        double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b), m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b), s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
        double a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s, k = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s;
        return new double[]{y > 216 / 24389.0 ? 116 * Math.cbrt(y) - 16 : y * 24389 / 27, Math.hypot(a, k) * STRENGTH, Math.atan2(k, a)};
    }
    /** The colour with this lightness (0-100) and hue, as strong as asked or as strong as a screen can show. */
    static int tone(double light, double c, double hue) {
        double want = light > 8 ? Math.pow((light + 16) / 116, 3) : light * 27 / 24389;
        for (; ; c -= 1) {
            if (c < 0) c = 0;
            double a = c / STRENGTH * Math.cos(hue), k = c / STRENGTH * Math.sin(hue), lo = 0, hi = 1.05, r = 0, g = 0, b = 0;
            for (int i = 0; i < 22; i++) {
                double o = (lo + hi) / 2, l = o + 0.3963377774 * a + 0.2158037573 * k, m = o - 0.1055613458 * a - 0.0638541728 * k, s = o - 0.0894841775 * a - 1.2914855480 * k; l = l * l * l; m = m * m * m; s = s * s * s;
                r = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s; g = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s; b = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s;
                if (0.2126 * r + 0.7152 * g + 0.0722 * b < want) lo = o; else hi = o;
            }
            if (c == 0 || Math.min(r, Math.min(g, b)) > -0.002 && Math.max(r, Math.max(g, b)) < 1.002) return 0xFF000000 | code(r) << 16 | code(g) << 8 | code(b);
        }
    }
    private static int code(double v) { v = Math.max(0, Math.min(1, v)); return (int) Math.round(255 * (v <= 0.0031308 ? 12.92 * v : 1.055 * Math.pow(v, 1 / 2.4) - 0.055)); }
}
