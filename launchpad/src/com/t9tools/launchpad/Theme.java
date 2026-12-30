package com.t9tools.launchpad;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;

/** The looks. Two colours plus one shade for secondary text and lines; Old PC adds its own furniture in {@link OldPc} and Modern in {@link Modern}. */
final class Theme {
    static final String MINIMAL = "minimal", DARK = "dark", NOSTALGIC = "nostalgic", OLD_PC = "oldpc", MODERN = "modern";
    static final String[] ALL = { MINIMAL, DARK, NOSTALGIC, OLD_PC, MODERN };

    final String id;
    final int bg, fg, dim;
    /** The highlight, and text on it. */
    final int hi, on;
    /** Pixel: Nostalgic. Pc: Old PC. */
    final boolean pixel, pc;
    /** The colours of the Modern theme, null in the others. */
    final Modern m;
    final Typeface regular, bold;

    Theme(Context c, String id) {
        this.id = id;
        pixel = NOSTALGIC.equals(id);
        pc = OLD_PC.equals(id);
        m = MODERN.equals(id) ? Modern.of(c, new Store(c)) : null;
        if (m != null) {
            bg = m.surface; fg = m.text; dim = m.soft;
            regular = Typeface.create("sans-serif", Typeface.NORMAL);
            bold = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        } else if (pc) {
            bg = OldPc.WHITE; fg = 0xFF101010; dim = 0xFF55585F;
            regular = Typeface.create("sans-serif", Typeface.NORMAL);
            bold = Typeface.create("sans-serif", Typeface.BOLD);
        } else if (pixel) {
            bg = 0xFFA2C348; fg = 0xFF18240A; dim = 0xFF45591B;
            regular = bold = Typeface.createFromAsset(c.getAssets(), "pixel.ttf");
        } else {
            boolean dark = DARK.equals(id);
            bg = dark ? 0xFF000000 : 0xFFFFFFFF;
            fg = dark ? 0xFFFFFFFF : 0xFF000000;
            dim = dark ? 0xFFB0B0B0 : 0xFF595959;
            regular = Typeface.create("sans-serif", Typeface.NORMAL);
            bold = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        }
        hi = m != null ? m.pick : pc ? OldPc.PICK : fg;
        on = m != null ? m.onPick : bg;
    }

    static String name(String id) {
        return MODERN.equals(id) ? "Modern" : OLD_PC.equals(id) ? "Old PC" : NOSTALGIC.equals(id) ? "Nostalgic" : DARK.equals(id) ? "Dark" : "Minimal";
    }

    void apply(Paint p, float px, boolean strong) {
        p.setTypeface(strong ? bold : regular);
        p.setAntiAlias(!pixel);
        p.setSubpixelText(!pixel);
        // The pixel font is drawn on a 14-dot grid: only whole multiples of it stay crisp.
        p.setTextSize(pixel ? Math.max(1, Math.round(px * 1.12f / 14f)) * 14f : px);
        p.setLetterSpacing(pixel && strong ? 1 / 14f : 0);   // room for the second dot of bold strokes
    }
}
