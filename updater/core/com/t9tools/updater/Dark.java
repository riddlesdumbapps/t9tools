package com.t9tools.updater;

/**
 * Dark mode: passes every drawing call on with a dark colour in place of the light one. What a colour turns into depends
 * on its job. White paint is background, so it goes dark; white writing sits on blue buttons, so it stays white.
 */
final class Dark implements Gfx {
    static final int PAGE = 0xFF121212, CARD = 0xFF1E1E1E, INK = 0xFFF2F2F2;
    private final Gfx g;
    Dark(Gfx g) { this.g = g; }

    /** Filled shapes. */
    private static int fill(int c, int white) {
        int r;
        switch (c & 0xFFFFFF) {
            case 0xFFFFFF: r = white; break;
            case 0x000000: if ((c >>> 24) < 255) return 0xB8000000; r = INK; break;
            case 0xE8F1FD: r = 0x1C2E45; break;
            case 0xF0F0F0: r = 0x2C2C2C; break;
            case 0xE7E7E7: case 0xE9E9E9: r = 0x3A3A3A; break;
            case 0xE3DEFA: r = 0x37305A; break;
            case 0xFDE3D6: r = 0x4A2C1B; break;
            case 0xB0B0B0: case 0x9A9A9A: r = 0x7A7A7A; break;
            case 0x1B64BE: r = 0x2670CE; break;
            case 0x257DE0: r = 0x4A97EE; break;
            case 0x6A4CE2: r = 0x8F78F2; break;
            case 0x006C10: case 0x0B7A20: r = 0x158A35; break;
            default: return c;
        }
        return c & 0xFF000000 | r & 0xFFFFFF;
    }
    /** Writing, lines and outlines. */
    private static int ink(int c) {
        int r;
        switch (c & 0xFFFFFF) {
            case 0x000000: r = INK; break;
            case 0x444444: r = 0xBDBDBD; break;
            case 0x6E6E6E: r = 0x9E9E9E; break;
            case 0xA8A8A8: case 0xBDBDBD: r = 0x7E7E7E; break;
            case 0xE7E7E7: r = 0x333333; break;
            case 0xC8C8C8: case 0xC2C2C2: r = 0x4C4C4C; break;
            case 0x1B64BE: r = 0x7DB4F5; break;
            case 0x257DE0: r = 0x5AA2F2; break;
            case 0x6A4CE2: r = 0xB3A2FF; break;
            case 0x006C10: case 0x0B7A20: r = 0x6FD083; break;
            case 0xB34700: r = 0xFFAB73; break;
            case 0xC22727: r = 0xFF8A80; break;
            default: return c;
        }
        return c & 0xFF000000 | r & 0xFFFFFF;
    }
    @Override public float width() { return g.width(); }
    @Override public float height() { return g.height(); }
    @Override public void rect(float x, float y, float w, float h, int c) { g.rect(x, y, w, h, fill(c, PAGE)); }
    @Override public void round(float x, float y, float w, float h, float r, int c) { g.round(x, y, w, h, r, fill(c, CARD)); }
    @Override public void outline(float x, float y, float w, float h, float r, float s, int c) { g.outline(x, y, w, h, r, s, ink(c)); }
    @Override public void line(float a, float b, float x, float y, float s, int c) { g.line(a, b, x, y, s, ink(c)); }
    @Override public void path(float[] p, int n, float s, int c) { g.path(p, n, s, ink(c)); }
    @Override public void fill(float[] p, int n, int c) { g.fill(p, n, fill(c, PAGE)); }
    @Override public void dot(float x, float y, float r, int c) { g.dot(x, y, r, fill(c, PAGE)); }
    @Override public void text(String s, float x, float y, float z, boolean b, int c, int a) { g.text(s, x, y, z, b, ink(c), a); }
    @Override public float measure(String s, float z, boolean b) { return g.measure(s, z, b); }
    @Override public boolean icon(String p, float x, float y, float z, boolean q) { return g.icon(p, x, y, z, q); }
    @Override public void clip(float x, float y, float w, float h) { g.clip(x, y, w, h); }
    @Override public void unclip() { g.unclip(); }
}
