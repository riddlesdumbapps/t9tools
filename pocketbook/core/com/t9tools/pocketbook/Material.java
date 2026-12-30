package com.t9tools.pocketbook;

/**
 * The Material You look, shared by the T9Tools apps: soft tonal surfaces, round shapes and one family of colours grown from a
 * single seed. Like Dark, it passes every drawing call on with other colours, and it rounds corners and drops thin outlines on the
 * way. The parts that need another shape (rows, buttons, soft key labels, dialogs) ask Material.of(g) and draw with the roles below.
 * The colours are worked out the same way as in Launchpad's Modern theme, so the apps and the launcher match.
 */
final class Material implements Gfx {
    /** Themes, in the order Left and Right go through them. */
    static final String[] THEMES = {"Minimal Light", "Minimal Dark", "Material You", "Material You Dark"};
    static final String[] HUES = {"From phone", "Blue", "Teal", "Green", "Yellow", "Orange", "Rose", "Purple", "Grey"};
    private static final int[] SEEDS = {0, 0xFF1A66D0, 0xFF00796F, 0xFF3A7D32, 0xFF8A6A00, 0xFFB4541A, 0xFFB83265, 0xFF7446B8, 0xFF77777A};
    static int theme(boolean you, boolean dark) { return (you ? 2 : 0) + (dark ? 1 : 0); }

    private static final int BLACK = 0x000000, PAPER = 0xFFFFFF, BLUE = 0x1B64BE, WASH = 0xE8F1FD, LINE = 0xC8C8C8, EDGE = 0x8A8A8A, HAIR = 0xE7E7E7;
    /** Roles, named as in Material Design. Card is what rows sit on, pick is the highlight, tonal is for quiet buttons. */
    final int surface, card, text, soft, primary, onPrimary, tonal, onTonal, pick, onPick, faint, track, alert, onAlert;
    final boolean dark; private final int seed; private Gfx g;

    Material(int seed, boolean dark) {
        this.seed = seed; this.dark = dark; double[] s = lch(seed);
        double hue = s[2], c = s[1] < 6 ? 4 : Math.max(38, Math.min(s[1], 56)), low = c < 10 ? 3 : 17, paper = c < 10 ? 1 : 4;
        surface = tone(dark ? 7 : 94, paper, hue); card = tone(dark ? 15 : 99, paper, hue); text = tone(dark ? 92 : 10, paper, hue); soft = tone(dark ? 78 : 34, paper * 1.7, hue);
        primary = tone(dark ? 82 : 40, c, hue); onPrimary = tone(dark ? 18 : 100, c, hue); tonal = tone(dark ? 28 : 88, low, hue); onTonal = tone(dark ? 90 : 18, low + 6, hue);
        pick = tone(dark ? 36 : 80, c, hue); onPick = tone(dark ? 97 : 8, low, hue); faint = tone(dark ? 50 : 66, paper * 1.7, hue); track = tone(dark ? 32 : 86, low * .7, hue);
        alert = tone(dark ? 30 : 90, 30, .5); onAlert = tone(dark ? 90 : 30, 45, .5);
    }
    /** The look for these settings, or the last one when nothing changed. phone: the phone's own accent colour, or 0. */
    static Material get(Material old, int hue, int phone, boolean dark) {
        int k = hue > 0 && hue < SEEDS.length ? SEEDS[hue] : phone != 0 && lch(phone)[1] >= 6 ? phone : SEEDS[1];
        return old != null && old.seed == k && old.dark == dark ? old : new Material(k, dark);
    }
    Material on(Gfx g) { this.g = g; return this; }
    /** Null in the Minimal themes. */
    static Material of(Gfx g) { return g instanceof Material ? (Material) g : null; }

    // ---------------------------------------------------------------- shapes, in the roles' own colours
    /** A list row: its own card, or the highlight. */
    void row(float y, float h, boolean on) { g.round(4, y + 1, g.width() - 8, h - 2, on ? Math.min(14, h / 2 - 1) : 8, on ? pick : card); }
    void button(float x, float y, float w, float h, String t, float z, boolean on) {
        g.round(x, y, w, h, h / 2, on ? primary : tonal); while (g.measure(t, z, true) > w - 12) z -= .25f; g.text(t, x + w / 2, y + h / 2 + z * .355f, z, true, on ? onPrimary : onTonal, CENTER);
    }
    /** Soft key labels: three buttons that never change size or place. The middle one is filled, or the tab that's open. */
    void bar(String[] l, int hot, float y, float h) {
        float W = g.width(), gap = 3, w = (W - 4 * gap) / 3; g.rect(0, y, W, h, surface);
        for (int i = 0; i < 3; i++) if (!l[i].isEmpty()) button(gap + i * (w + gap), y + 2, w, h - 5, l[i], 13.5f, hot >= 0 ? i == hot : i == 1);
    }
    /** What a dialog sits on, with a face or a mark beside its title. Returns where the title starts. */
    float sheet(float x, float y, float w, float h, boolean coach, boolean care) {
        g.round(x, y, w, h, 18, card); if (!coach && !care) return x + 14;
        if (coach) face(g, x + 22, y + 18, 11, primary, onPrimary); else { g.dot(x + 22, y + 18, 11, alert); g.text("!", x + 22, y + 23.5f, 15, true, onAlert, CENTER); }
        return x + 39;
    }
    void face(float x, float y, float r) { face(g, x, y, r, primary, onPrimary); }
    /** Writing in a role's own colour. */
    void raw(String t, float x, float y, float z, int c) { g.text(t, x, y, z, false, c, LEFT); }
    /** The coach. */
    static void face(Gfx g, float x, float y, float r, int back, int fore) {
        g.dot(x, y, r, back); g.dot(x - r * .34f, y - r * .22f, r * .13f, fore); g.dot(x + r * .34f, y - r * .22f, r * .13f, fore);
        float[] p = new float[18]; for (int i = 0; i < 9; i++) { double a = Math.PI * (.16 + .085 * i); p[i * 2] = x + r * .52f * (float) Math.cos(a); p[i * 2 + 1] = y + r * .5f * (float) Math.sin(a); } g.path(p, 9, r * .15f, fore);
    }

    // ---------------------------------------------------------------- every other drawing call
    private int fill(int c, int white) {
        int a = c >>> 24, r;
        switch (c & 0xFFFFFF) {
            case PAPER: r = white; break; case BLACK: if (a < 255) return c; r = text; break; case WASH: r = tonal; break; case BLUE: r = primary; break; case 0xF0F0F0: r = surface; break;
            case 0xE7E7E7: case 0xE9E9E9: r = track; break; case 0xB0B0B0: case 0x9A9A9A: r = faint; break; default: return dark ? Dark.fill(c, white) : c;
        }
        return a << 24 | r & 0xFFFFFF;
    }
    private int ink(int c) {
        switch (c & 0xFFFFFF) {
            case BLACK: return text; case 0x444444: case 0x6E6E6E: return soft; case 0xA8A8A8: case 0xBDBDBD: case EDGE: return faint; case HAIR: case LINE: case 0xC2C2C2: return track;
            case BLUE: return primary; case PAPER: return onPick; default: return dark ? Dark.ink(c) : c;
        }
    }
    private static float softer(float r) { return r >= 5 && r <= 7 ? r * 2.3f : r; }
    @Override public float width() { return g.width(); }
    @Override public float height() { return g.height(); }
    @Override public void rect(float x, float y, float w, float h, int c) { g.rect(x, y, w, h, fill(c, surface)); }
    @Override public void round(float x, float y, float w, float h, float r, int c) { g.round(x, y, w, h, Math.min(softer(r), Math.min(w, h) / 2), fill(c, card)); }
    /** Quiet outlines go, since the surfaces already differ. The one around what's picked stays. */
    @Override public void outline(float x, float y, float w, float h, float r, float s, int c) { int k = c & 0xFFFFFF; if (k != LINE && k != EDGE) g.outline(x, y, w, h, Math.min(softer(r), Math.min(w, h) / 2), s, ink(c)); }
    /** Lines from edge to edge only divide the screen, and here the surfaces do that. */
    @Override public void line(float a, float b, float x, float y, float s, int c) { if (a > 0 || x < g.width() || b != y || (c & 0xFFFFFF) != LINE) g.line(a, b, x, y, s, ink(c)); }
    @Override public void path(float[] p, int n, float s, int c) { g.path(p, n, s, (c & 0xFFFFFF) == PAPER ? onPrimary : ink(c)); }
    @Override public void fill(float[] p, int n, int c) { g.fill(p, n, fill(c, card)); }
    @Override public void dot(float x, float y, float r, int c) { g.dot(x, y, r, fill(c, card)); }
    /** The one big number on a screen carries the colour. */
    @Override public void text(String s, float x, float y, float z, boolean b, int c, int a) { g.text(s, x, y, z, b, b && z >= 25 && (c & 0xFFFFFF) == BLACK ? primary : ink(c), a); }
    @Override public float measure(String s, float z, boolean b) { return g.measure(s, z, b); }
    @Override public void clip(float x, float y, float w, float h) { g.clip(x, y, w, h); }
    @Override public void unclip() { g.unclip(); }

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
