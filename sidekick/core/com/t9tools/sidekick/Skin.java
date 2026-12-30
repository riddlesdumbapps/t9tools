package com.t9tools.sidekick;

/**
 * The Material You look. From one colour it works out a whole family by lightness, the way Android does, so writing always stands out from
 * what's behind it. Screens ask for a colour by its job, and older parts of the app that name plain colours are given the nearest job.
 */
final class Skin implements Gfx {
    static final int PRIMARY = 0x01000001, ON_PRIMARY = 0x01000002, PC = 0x01000003, ON_PC = 0x01000004, SC = 0x01000005, ON_SC = 0x01000006, SURFACE = 0x01000007, BOX = 0x01000008, BOX2 = 0x01000009, ON = 0x0100000A, ON_V = 0x0100000B, LINE = 0x0100000C, ERROR = 0x0100000D, TC = 0x0100000E, ON_TC = 0x0100000F, SHOW = 0x01000010;
    static final String[] NAMES = {"Match phone", "Ocean", "Lavender", "Rose", "Coral", "Sunset", "Honey", "Forest", "Lagoon", "Slate"};
    private static final double[] HUE = {0, 272, 306, 352, 32, 58, 86, 142, 205, 265}, CH = {0, 50, 48, 48, 52, 50, 50, 44, 38, 8};
    private final int[] c = new int[17]; final int key; private Gfx g;

    /** seed: the phone's own colour, used when color is 0. */
    Skin(int color, int seed, boolean dark) {
        key = color * 2 + (dark ? 1 : 0) + seed * 31; double h, k; if (color == 0 && seed != 0) { double[] l = lab(seed); h = Math.toDegrees(Math.atan2(l[2], l[1])); k = Math.min(52, Math.hypot(l[1], l[2])); } else { if (color <= 0 || color >= HUE.length) color = 1; h = HUE[color]; k = CH[color]; }
        double s = Math.min(k, 16), n = Math.min(k, 5), nv = Math.min(k, 8), t = Math.min(k, 24); boolean d = dark;
        int[] v = {0, tone(h, k, d ? 80 : 40), tone(h, k, d ? 20 : 100), tone(h, d ? k : k * .7, d ? 30 : 90), tone(h, k * .6, d ? 90 : 10), tone(h, s, d ? 30 : 90), tone(h, s, d ? 90 : 10), tone(h, n, d ? 6 : 98), tone(h, n, d ? 13 : 94), tone(h, n, d ? 20 : 97), tone(h, n, d ? 90 : 10), tone(h, nv, d ? 80 : 32), tone(h, nv, d ? 34 : 80), tone(35, 70, d ? 80 : 40), tone(h + 60, t, d ? 30 : 90), tone(h + 60, t, d ? 90 : 10), tone(h, k, 80)};
        System.arraycopy(v, 0, c, 0, 17);
    }
    int get(int id) { return c[id & 0xFF]; }
    Skin on(Gfx to) { g = to; return this; }

    // ---- colour sums: lightness 0 to 100, with as much of the colour as the screen can show at that lightness
    static int tone(double hue, double chroma, double l) {
        double a = Math.cos(Math.toRadians(hue)), b = Math.sin(Math.toRadians(hue)); if (l >= 100) return 0xFFFFFFFF;
        for (double k = chroma; ; k -= .5) { double[] p = rgb(l, a * Math.max(0, k), b * Math.max(0, k)); if (k <= 0 || in(p)) return 0xFF000000 | b8(p[0]) << 16 | b8(p[1]) << 8 | b8(p[2]); }
    }
    private static boolean in(double[] p) { for (double x : p) if (x < -.0005 || x > 1.0005) return false; return true; }
    private static int b8(double x) { return (int) Math.round(255 * Math.max(0, Math.min(1, x))); }
    private static double inv(double t) { return t > 6 / 29. ? t * t * t : 3 * 36 / 841. * (t - 4 / 29.); }
    private static double enc(double x) { return x <= .0031308 ? 12.92 * x : 1.055 * Math.pow(x, 1 / 2.4) - .055; }
    private static double[] rgb(double l, double a, double b) { double y = (l + 16) / 116, X = .95047 * inv(y + a / 500), Y = inv(y), Z = 1.08883 * inv(y - b / 200); return new double[]{enc(3.2406 * X - 1.5372 * Y - .4986 * Z), enc(-.9689 * X + 1.8758 * Y + .0415 * Z), enc(.0557 * X - .2040 * Y + 1.0570 * Z)}; }
    private static double lin(int v) { double x = v / 255.; return x <= .04045 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4); }
    private static double f(double t) { return t > 216 / 24389. ? Math.cbrt(t) : (841 / 108. * t + 4 / 29.); }
    static double[] lab(int c) { double r = lin(c >> 16 & 255), g = lin(c >> 8 & 255), b = lin(c & 255), x = f((.4124 * r + .3576 * g + .1805 * b) / .95047), y = f(.2126 * r + .7152 * g + .0722 * b), z = f((.0193 * r + .1192 * g + .9505 * b) / 1.08883); return new double[]{116 * y - 16, 500 * (x - y), 200 * (y - z)}; }
    static double contrast(int a, int b) { double x = lum(a), y = lum(b); return (Math.max(x, y) + .05) / (Math.min(x, y) + .05); }
    private static double lum(int c) { return .2126 * lin(c >> 16 & 255) + .7152 * lin(c >> 8 & 255) + .0722 * lin(c & 255); }

    private int map(int x, boolean ink) {
        if (x >>> 24 == 1) return c[x & 0xFF];
        switch (x) {
            case 0xFF000000: return get(ON); case 0xFF444444: case 0xFF6E6E6E: return get(ON_V); case 0xFFFFFFFF: return get(ink ? ON_PRIMARY : SURFACE);
            case 0xFFC8C8C8: case 0xFF8A8A8A: case 0xFFE7E7E7: case 0xFFE9E9E9: case 0xFF9A9A9A: return get(LINE); case 0xFF1B64BE: case 0xFF0B7A20: return get(PRIMARY); case 0xFFE8F1FD: return get(PC); case 0xFFB34700: return get(ERROR); case 0xFFF47230: return get(SHOW); case 0xFFF0F0F0: return get(BOX); default: return x;
        }
    }
    @Override public float width() { return g.width(); }
    @Override public float height() { return g.height(); }
    @Override public void rect(float x, float y, float w, float h, int c) { g.rect(x, y, w, h, map(c, false)); }
    @Override public void round(float x, float y, float w, float h, float r, int c) { g.round(x, y, w, h, Math.min(r, Math.min(w, h) / 2), map(c, false)); }
    @Override public void outline(float x, float y, float w, float h, float r, float s, int c) { g.outline(x, y, w, h, Math.min(r, Math.min(w, h) / 2), s, map(c, false)); }
    @Override public void line(float a, float b, float x, float y, float s, int c) { g.line(a, b, x, y, s, map(c, true)); }
    @Override public void path(float[] p, int n, float s, int c) { g.path(p, n, s, map(c, true)); }
    @Override public void fill(float[] p, int n, int c) { g.fill(p, n, map(c, false)); }
    @Override public void dot(float x, float y, float r, int c) { g.dot(x, y, r, map(c, false)); }
    @Override public void text(String s, float x, float y, float z, boolean b, int c, int a) { g.text(s, x, y, z, b, map(c, true), a); }
    @Override public float measure(String s, float z, boolean b) { return g.measure(s, z, b); }
    @Override public void clip(float x, float y, float w, float h) { g.clip(x, y, w, h); }
    @Override public void unclip() { g.unclip(); }

    // ---- shapes used in more than one place
    /** The soft, wavy circle Android uses for its big buttons. */
    static void wavy(Gfx g, float x, float y, float r, float turn, int color) { int n = 120; float[] p = new float[n * 2]; for (int i = 0; i < n; i++) { double a = 2 * Math.PI * i / n, q = r * (1 + .055 * Math.cos(9 * a)); p[2 * i] = x + (float) (q * Math.cos(a + turn)); p[2 * i + 1] = y + (float) (q * Math.sin(a + turn)); } g.fill(p, n, color); }
    /** A microphone about s high. */
    static void mic(Gfx g, float x, float y, float s, int color) {
        float w = s * .36f; g.round(x - w / 2, y - s * .5f, w, s * .6f, w / 2, color); int n = 16; float[] p = new float[n * 2]; for (int i = 0; i < n; i++) { double a = Math.PI * i / (n - 1); p[2 * i] = x + (float) (Math.cos(a) * s * .33); p[2 * i + 1] = y - s * .08f + (float) (Math.sin(a) * s * .34); }
        g.path(p, n, s * .085f, color); g.round(x - s * .043f, y + s * .24f, s * .086f, s * .24f, 0, color); g.round(x - s * .19f, y + s * .42f, s * .38f, s * .086f, s * .04f, color);
    }
}
