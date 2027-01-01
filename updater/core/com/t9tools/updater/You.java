package com.t9tools.updater;

/**
 * The Material You look: soft tonal surfaces, round shapes and one family of colours grown from a single seed, the same way as Launchpad's Modern theme.
 * Like Dark, it passes drawing calls on with its own colours in place of the plain ones, so shared screens such as the guide need little of their own.
 * Colours it doesn't know, such as its own roles below, go through untouched.
 */
final class You implements Gfx {
    static final String[] COLORS = {"From phone", "Blue", "Teal", "Green", "Yellow", "Orange", "Rose", "Purple", "Grey"};
    private static final int[] SEEDS = {0, 0xFF1A66D0, 0xFF00796F, 0xFF3A7D32, 0xFF8A6A00, 0xFFB4541A, 0xFFB83265, 0xFF7446B8, 0xFF77777A};

    /** Roles, named as in Material Design. Card is what rows sit on; pick is the highlight. */
    final int surface, card, text, soft, primary, onPrimary, tonal, onTonal, pick, onPick, faint, alert;
    final boolean dark; private final int color, accent;
    private Gfx g;

    /** Accent is the phone's own colour, or 0 when it doesn't have one. */
    You(int color, int accent, boolean dark) {
        this.color = color; this.accent = accent; this.dark = dark;
        int seed = color > 0 && color < SEEDS.length ? SEEDS[color] : accent != 0 && lch(accent)[1] >= 6 ? accent : SEEDS[1];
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
    }
    boolean same(int color, int accent, boolean dark) { return this.color == color && this.accent == accent && this.dark == dark; }
    You on(Gfx g) { this.g = g; return this; }

    // --- colour: hue and strength from OKLab, where blues stay blue as they get lighter; lightness from CIE L*,
    // which is what decides whether text can be read
    private static final double STRENGTH = 370;    // brings OKLab's small numbers into a 0-100 range
    private static double line(int v) { double x = v / 255.0; return x <= 0.04045 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4); }
    private static final double[] LINES = new double[256];
    static { for (int i = 0; i < 256; i++) LINES[i] = line(i); }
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
            if (c == 0 || Math.min(r, Math.min(g, b)) > -0.002 && Math.max(r, Math.max(g, b)) < 1.002) return 0xFF000000 | code(r) << 16 | code(g) << 8 | code(b);
        }
    }
    private static int code(double v) {
        v = Math.max(0, Math.min(1, v));
        return (int) Math.round(255 * (v <= 0.0031308 ? 12.92 * v : 1.055 * Math.pow(v, 1 / 2.4) - 0.055));
    }

    // --- the plain colours, and what they are here
    private int fill(int c, int white) {
        switch (c & 0xFFFFFF) {
            case 0xFFFFFF: return white;
            case 0x000000: return (c >>> 24) < 255 ? c : text;
            case 0xE8F1FD: case 0xF0F0F0: return tonal;
            case 0x1B64BE: case 0x0B7A20: return primary;
            case 0x9A9A9A: return faint;
            default: return c;
        }
    }
    private int ink(int c) {
        switch (c & 0xFFFFFF) {
            case 0xFFFFFF: return onPrimary;
            case 0x000000: return text;
            case 0x444444: case 0x6E6E6E: return soft;
            case 0x8A8A8A: case 0xC8C8C8: return faint;
            case 0xE7E7E7: return tonal;
            case 0x1B64BE: case 0x0B7A20: case 0xF47230: return primary;
            case 0xB34700: case 0xC22727: return alert;
            default: return c;
        }
    }
    @Override public float width() { return g.width(); }
    @Override public float height() { return g.height(); }
    @Override public void rect(float x, float y, float w, float h, int c) { g.rect(x, y, w, h, fill(c, surface)); }
    @Override public void round(float x, float y, float w, float h, float r, int c) { g.round(x, y, w, h, r, fill(c, card)); }
    @Override public void outline(float x, float y, float w, float h, float r, float s, int c) { g.outline(x, y, w, h, r, s, ink(c)); }
    @Override public void line(float a, float b, float x, float y, float s, int c) { g.line(a, b, x, y, s, ink(c)); }
    @Override public void path(float[] p, int n, float s, int c) { g.path(p, n, s, ink(c)); }
    @Override public void fill(float[] p, int n, int c) { g.fill(p, n, fill(c, surface)); }
    @Override public void dot(float x, float y, float r, int c) { g.dot(x, y, r, fill(c, surface)); }
    @Override public void text(String s, float x, float y, float z, boolean b, int c, int a) { g.text(s, x, y, z, b, ink(c), a); }
    @Override public float measure(String s, float z, boolean b) { return g.measure(s, z, b); }
    @Override public boolean icon(String p, float x, float y, float z, boolean q) { return g.icon(p, x, y, z, q); }
    @Override public void clip(float x, float y, float w, float h) { g.clip(x, y, w, h); }
    @Override public void unclip() { g.unclip(); }

    // --- shapes
    /** A row: its own card, or the highlight. The same sizes as in Weigh-In, Nutrition Buddy and Pocketbook. */
    void row(float y, float h, boolean on) { g.round(4, y + 1, g.width() - 8, h - 2, on ? Math.min(14, h / 2 - 1) : 8, on ? pick : card); }
    void button(float x, float y, float w, float h, String t, boolean on) {
        g.round(x, y, w, h, h / 2, on ? primary : tonal); float z = 13.5f; while (g.measure(t, z, true) > w - 10) z -= .5f;
        g.text(t, x + w / 2, y + h / 2 + z * .355f, z, true, on ? onPrimary : onTonal, CENTER);
    }
}
