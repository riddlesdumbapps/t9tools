package com.t9tools.launchpad;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.ComponentName;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.LruCache;

/** An icon that is drawn to suit the theme: a built-in glyph, an app's icon, or a notification's small icon. */
final class Ic {
    final int glyph;           // R.drawable id or 0
    final String component;    // app icon, or null
    final Drawable shape;      // single-colour drawable such as a notification icon, or null
    private final String shapeKey;

    private Ic(int glyph, String component, Drawable shape, String key) {
        this.glyph = glyph; this.component = component; this.shape = shape; this.shapeKey = key;
    }
    static Ic glyph(int res) { return new Ic(res, null, null, null); }
    static Ic app(String component, int guess) { return new Ic(guess, component, null, null); }
    /** Modern: a game is shown by its own icon in the theme's colour, as one controller for all of them tells nobody which is which. */
    Ic named() { return component != null && glyph == R.drawable.ic_sports_esports ? new Ic(0, component, null, null) : this; }
    static Ic shape(Drawable d, String key) { return d == null ? glyph(R.drawable.ic_notifications) : new Ic(0, null, d, key); }

    private static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(12 << 20) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    static void clearCache() { cache.evictAll(); }

    /** Styles for {@link #bitmap}: Old PC's coloured icons, and the same with folders open. */
    static final int PC = 1, PC_OPEN = 2;

    /** @param simple draw apps as plain glyphs instead of their own icon
     *  @param pc 0, PC or PC_OPEN */
    Bitmap bitmap(Context c, int px, int color, boolean pixel, boolean simple, int pc) {
        if (px <= 0) px = 1;
        String key = glyph + "/" + component + "/" + shapeKey + "/" + px + "/" + color + pixel + simple + pc;
        Bitmap b = cache.get(key);
        if (b == null) { b = pc != 0 && shape == null ? coloured(c, px, simple, pc == PC_OPEN) : make(c, px, color, pixel, simple); cache.put(key, b); }
        return b;
    }

    /** Our own drawing where there is one; apps we don't know keep their own icon. */
    private Bitmap coloured(Context c, int px, boolean simple, boolean open) {
        Drawable d = component != null && !(simple && glyph != 0) ? appIcon(c) : null;
        if (d != null) return PcIcons.shadow(render(d, px, 0));
        int g = glyph != 0 ? glyph : R.drawable.ic_android;
        return PcIcons.make(g, c.getDrawable(g).mutate(), px, open);
    }

    private Bitmap make(Context c, int px, int color, boolean pixel, boolean simple) {
        boolean plain = pixel || simple;
        Drawable d = null;
        boolean mask = true;                       // use only the drawable's shape
        boolean layer = false;                     // adaptive layers have a wide empty border to trim
        if (component != null && !(plain && glyph != 0)) {
            d = appIcon(c);
            mask = false;
            if (plain && Build.VERSION.SDK_INT >= 33 && d instanceof AdaptiveIconDrawable) {
                Drawable m = ((AdaptiveIconDrawable) d).getMonochrome();
                if (m != null) { d = m; mask = true; layer = true; }
            }
        } else if (shape != null) d = shape;
        if (d == null) { d = c.getDrawable(glyph != 0 ? glyph : R.drawable.ic_android); mask = true; }

        if (simple && !pixel && !mask) return colourless(d, px, color);

        int cells = 24;
        // Pixel look: work on a 24-dot grid, then enlarge by a whole number of screen pixels.
        int size = pixel ? cells : px;
        Bitmap b = render(d, size, layer ? size / 4 : 0);
        int[] a = new int[size * size];
        b.getPixels(a, 0, size, 0, 0, size, size);
        if (pixel && glyph == R.drawable.ic_message) { java.util.Arrays.fill(a, 0); OldPhone.envelope(a, color); }
        else if (mask) for (int i = 0; i < a.length; i++) {
            int al = Color.alpha(a[i]);
            a[i] = pixel ? (al > 110 ? color : 0) : (color & 0xFFFFFF) | al << 24;
        } else if (pixel) posterize(a, size, color);
        b.setPixels(a, 0, size, 0, 0, size, size);
        if (!pixel) return b;
        int scale = Math.max(1, Math.round(px / (float) cells));
        Bitmap big = Bitmap.createScaledBitmap(b, cells * scale, cells * scale, false);
        if (big == b) return b;
        b.recycle();
        return big;
    }

    /**
     * An app we have no glyph for, in the theme's ink alone. Its logo layer is used without the coloured
     * background when it has one; darker and lighter parts of the logo become stronger and weaker ink.
     */
    private static Bitmap colourless(Drawable d, int px, int ink) {
        boolean layered = d instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) d).getForeground() != null;
        Bitmap b = render(layered ? ((AdaptiveIconDrawable) d).getForeground() : d, px, layered ? px / 4 : 0);
        int[] a = new int[px * px];
        b.getPixels(a, 0, px, 0, 0, px, px);
        int solid = solid(a);
        if (layered && (solid < a.length / 25 || solid > a.length * 4 / 5)) {   // empty, or a full picture
            b = render(d, px, 0);
            b.getPixels(a, 0, px, 0, 0, px, px);
        }
        // The colour covering most of the icon is its paper when the icon is a filled shape.
        int[] hist = new int[16];
        for (int p : a) if (Color.alpha(p) > 127) hist[luma(p) >> 4]++;
        int top = 0, lo = 15, hi = 0, min = Math.max(1, solid(a) / 50);
        for (int i = 0; i < 16; i++) {
            if (hist[i] > hist[top]) top = i;
            if (hist[i] >= min) { lo = Math.min(lo, i); hi = Math.max(hi, i); }
        }
        float base = top * 16 + 8, span = Math.max(1, Math.max(hi - top, top - lo) * 16);
        boolean flat = hi - lo <= 1;               // one colour: keep the silhouette
        for (int i = 0; i < a.length; i++) {
            // Main colour is solid ink; the parts drawn on it are cut out, as in our own glyphs.
            float keep = flat ? 1 : 1 - Math.min(1, Math.max(0, Math.abs(luma(a[i]) - base) - 10) / span);
            a[i] = (ink & 0xFFFFFF) | Math.round(Color.alpha(a[i]) * keep) << 24;
        }
        b.setPixels(a, 0, px, 0, 0, px, px);
        return b;
    }
    private static int solid(int[] a) { int n = 0; for (int p : a) if (Color.alpha(p) > 127) n++; return n; }

    private Drawable appIcon(Context c) {
        ComponentName cn = ComponentName.unflattenFromString(component);
        PackageManager pm = c.getPackageManager();
        try { return pm.getActivityIcon(cn); }
        catch (PackageManager.NameNotFoundException | NullPointerException e) { return null; }
    }

    private static Bitmap render(Drawable src, int size, int bleed) {
        Drawable d = src.getConstantState() == null ? src : src.getConstantState().newDrawable().mutate();
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(b);
        int iw = d.getIntrinsicWidth(), ih = d.getIntrinsicHeight(), dx = 0, dy = 0;
        if (iw > 0 && ih > 0 && iw != ih) {        // keep odd shapes in proportion
            if (iw > ih) dy = (size - size * ih / iw) / 2; else dx = (size - size * iw / ih) / 2;
        }
        d.setBounds(dx - bleed, dy - bleed, size - dx + bleed, size - dy + bleed);
        d.draw(canvas);
        return b;
    }

    private static int luma(int p) { return (Color.red(p) * 77 + Color.green(p) * 151 + Color.blue(p) * 28) >> 8; }

    /** Two-tone version of a colour icon: whatever differs from the icon's own background becomes ink. */
    private static void posterize(int[] a, int n, int ink) {
        long sum = 0; int cnt = 0;
        for (int p : a) if (Color.alpha(p) > 127) { sum += luma(p); cnt++; }
        int mean = cnt == 0 ? 128 : (int) (sum / cnt);
        int light = 0;
        for (int p : a) if (Color.alpha(p) > 127 && luma(p) > mean) light++;
        boolean lightIsPaper = light * 2 >= cnt;   // the larger area is the background
        int[] out = new int[a.length];
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            int i = y * n + x;
            if (Color.alpha(a[i]) <= 127) continue;
            boolean edge = x == 0 || y == 0 || x == n - 1 || y == n - 1
                || Color.alpha(a[i - 1]) <= 127 || Color.alpha(a[i + 1]) <= 127
                || Color.alpha(a[i - n]) <= 127 || Color.alpha(a[i + n]) <= 127;
            if (edge || (luma(a[i]) > mean) != lightIsPaper) out[i] = ink;
        }
        System.arraycopy(out, 0, a, 0, a.length);
    }
}
