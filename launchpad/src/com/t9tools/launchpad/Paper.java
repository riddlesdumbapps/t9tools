package com.t9tools.launchpad;

import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * The picture behind the Modern home screen, and the panes of glass in front of it. It can be one that comes with
 * Launchpad (drawn by tools/make_wallpapers.py) or the person's own. A picture picked in Launchpad is
 * copied, cut to the screen, into the app's own files. The phone's own wallpaper is shown by Android underneath our
 * window: an app may not read that picture, so it can be tinted, and blurred only if Android itself does it.
 */
final class Paper {
    static final String NONE = "none", PHONE = "phone", OWN = "own";
    /** The pictures that come with Launchpad. The store keeps these names: add new ones at the end, never rename. */
    static final String[] PICS = { "ridge", "dunes", "aurora", "moonlight", "silk", "pines", "paper", "nebula", "citrus", "eclipse" };
    static final String[] PIC_NAMES = { "Misty ridges", "Desert dunes", "Northern lights", "Moonlit sea", "Silk", "Pine forest", "Paper waves", "Nebula", "Citrus", "Eclipse" };
    private static final int[] PIC_RES = { R.drawable.paper_ridge, R.drawable.paper_dunes, R.drawable.paper_aurora, R.drawable.paper_moonlight, R.drawable.paper_silk,
        R.drawable.paper_pines, R.drawable.paper_paper, R.drawable.paper_nebula, R.drawable.paper_citrus, R.drawable.paper_eclipse };
    static int res(int i) { return PIC_RES[i]; }
    /** Which of our own pictures is chosen, or "" for a picture of the person's. */
    static String pic(Store s) { return s.get("modpic", ""); }
    /** How much smaller the copy is that colours are taken from. */
    private static final int SMALL = 4;
    /** Spread (sigma) of a full blur, as a share of the width. */
    private static final float MOST = 1 / 8f;
    private static Bitmap full, small, blurred;
    private static long stamp;
    private static int seed, blurredBy = -1;
    private Paper() { }

    private static File file(Context c) { return new File(c.getFilesDir(), "wallpaper.jpg"); }
    /** What is shown now: a missing picture counts as none. */
    static String mode(Context c, Store s) {
        String m = s.get("modpaper", NONE);
        return m.equals(OWN) && !load(c, s) ? NONE : m;
    }
    static int glass(Store s) { return Integer.parseInt(s.get("modglass", "50")); }
    /** Percent. 0.5.0 had three steps under another name; they become the nearest percentages. */
    static int blur(Store s) {
        String old = s.get("modblur", "");
        return Integer.parseInt(s.get("modblurring", old.equals("0") ? "0" : old.equals("2") ? "50" : "30"));
    }
    /** How far a blur spreads, in pixels. The first steps are small, because the eye notices those the most. */
    static float spread(int blur, int width) { return width * MOST * (float) Math.pow(blur / 100.0, 1.6); }
    /** How much of the glass's own colour covers the picture, 0 to 1. Gentle at first for the same reason. */
    static float tint(int glass) { return (float) Math.pow(glass / 100.0, 1.6); }
    /** Whether Android can blur the phone's own wallpaper behind our window. Many phones have this switched off. */
    static boolean phoneBlurs(Context c) {
        if (Build.VERSION.SDK_INT < 31) return false;
        try { return c.getSystemService(android.view.WindowManager.class).isCrossWindowBlurEnabled(); } catch (RuntimeException e) { return false; }
    }

    /** Lets go of the pictures. They are read again when next wanted. */
    static void forget() { full = small = blurred = null; stamp = 0; blurredBy = -1; bands.clear(); }
    private static long broken;                    // a file that is not a picture, so that it is not tried on every frame

    private static boolean load(Context c, Store s) {
        int i = java.util.Arrays.asList(PICS).indexOf(pic(s));
        if (i >= 0) {
            if (full != null && stamp == -1 - i) return true;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            Bitmap b = BitmapFactory.decodeResource(c.getResources(), PIC_RES[i], o);
            if (b == null) return false;
            android.util.DisplayMetrics d = new android.util.DisplayMetrics();
            c.getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealMetrics(d);
            use(fit(b, d.widthPixels, d.heightPixels));
            stamp = -1 - i;
            return true;
        }
        File f = file(c);
        long now = f.lastModified();
        if (now == 0) { full = null; return false; }
        if (full != null && stamp == now) return true;
        if (broken == now) return false;
        Bitmap b = BitmapFactory.decodeFile(f.getPath());
        if (b == null) { broken = now; return false; }
        use(b);
        stamp = now;
        return true;
    }
    private static final java.util.HashMap<String, Integer> bands = new java.util.HashMap<>();
    private static void use(Bitmap b) {
        bands.clear();
        full = b;
        small = Bitmap.createScaledBitmap(b, Math.max(1, b.getWidth() / SMALL), Math.max(1, b.getHeight() / SMALL), true);
        seed = strongest(small);
        blurredBy = -1;
    }

    /** Reads, turns upright, cuts to the screen and keeps a picture. Slow: not for the main thread. */
    static void keep(Context c, Uri from, int w, int h) throws IOException {
        try {
            Bitmap b = Build.VERSION.SDK_INT >= 28 ? decode(c, from, w, h) : decodeOld(c, from, w, h);
            Bitmap out = fit(b, w, h);
            ByteArrayOutputStream jpg = new ByteArrayOutputStream();
            out.compress(Bitmap.CompressFormat.JPEG, 92, jpg);
            File part = new File(c.getFilesDir(), "wallpaper.part");
            try (FileOutputStream o = new FileOutputStream(part)) { o.write(jpg.toByteArray()); }
            if (!part.renameTo(file(c))) throw new IOException("rename");
        } catch (RuntimeException | OutOfMemoryError e) { throw new IOException(e); }
    }
    /** Fills the screen with a picture, losing what sticks out on two sides. */
    private static Bitmap fit(Bitmap b, int w, int h) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        float k = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight());
        Matrix m = new Matrix();
        m.setScale(k, k);
        m.postTranslate((w - b.getWidth() * k) / 2, (h - b.getHeight() * k) / 2);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(Color.WHITE);         // behind anything see-through
        canvas.drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        return out;
    }
    private static int shrink(int iw, int ih, int w, int h) {
        int n = 1;
        while (iw / (n * 2) >= w && ih / (n * 2) >= h || (long) iw / n * (ih / n) > 12_000_000L) n *= 2;
        return n;
    }
    private static Bitmap decode(Context c, Uri from, int w, int h) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.getContentResolver(), from), (d, info, src) -> {
            d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            d.setTargetSampleSize(shrink(info.getSize().getWidth(), info.getSize().getHeight(), w, h));
        });
    }
    private static Bitmap decodeOld(Context c, Uri from, int w, int h) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = c.getContentResolver().openInputStream(from)) { BitmapFactory.decodeStream(in, null, o); }
        o.inSampleSize = shrink(o.outWidth, o.outHeight, w, h);
        o.inJustDecodeBounds = false;
        try (InputStream in = c.getContentResolver().openInputStream(from)) {
            Bitmap b = BitmapFactory.decodeStream(in, null, o);
            if (b == null) throw new IOException("not a picture");
            return b;
        }
    }

    // --- colours
    /** The seed for the theme's colours: from our picture when that is what shows, else from the phone's wallpaper. 0 if neither has one. */
    static int seed(Context c, Store s) {
        if (mode(c, s).equals(OWN)) return seed;
        WallpaperColors w = phone(c);
        if (w != null) for (Color k : new Color[] { w.getPrimaryColor(), w.getSecondaryColor(), w.getTertiaryColor() })
            if (k != null && Modern.lch(k.toArgb())[1] >= 12) return k.toArgb();
        return 0;
    }
    private static WallpaperColors phone(Context c) {
        if (Build.VERSION.SDK_INT < 27) return null;
        try { return WallpaperManager.getInstance(c).getWallpaperColors(WallpaperManager.FLAG_SYSTEM); }
        catch (RuntimeException e) { return null; }   // no wallpaper service
    }
    /** The hue that covers the most of a picture, counting vivid places for more. A grey picture gives grey. */
    static int strongest(Bitmap b) {
        int n = 36, w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        b.getPixels(px, 0, w, 0, 0, w, h);
        double[] weight = new double[n];
        double[][] sum = new double[n][3];
        for (int p : px) {
            double[] l = Modern.lch(p);
            if (l[1] < 8 || l[0] < 8 || l[0] > 97) continue;
            int i = Math.floorMod((int) Math.floor(l[2] / (2 * Math.PI) * n), n);
            weight[i] += l[1];
            sum[i][0] += Color.red(p) * l[1]; sum[i][1] += Color.green(p) * l[1]; sum[i][2] += Color.blue(p) * l[1];
        }
        int best = -1;
        double most = px.length * 0.6;             // less colour than this in all is a grey picture
        for (int i = 0; i < n; i++) {
            double v = weight[(i + n - 1) % n] / 2 + weight[i] + weight[(i + 1) % n] / 2;
            if (v > most && weight[i] > 0) { most = v; best = i; }
        }
        return best < 0 ? 0xFF77777A : Color.rgb((int) (sum[best][0] / weight[best]), (int) (sum[best][1] / weight[best]), (int) (sum[best][2] / weight[best]));
    }

    // --- drawing
    private static final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    static void draw(Ui ui) {
        p.setAlpha(255);
        if (full != null) ui.c.drawBitmap(full, null, new Rect(0, 0, ui.w, ui.h), p);
    }
    /** A rounded pane: the picture blurred, a tint of the theme's surface, and a thin bright rim. */
    static void pane(Ui ui, boolean own, int blur, int glass, float x, float y, float w, float h) {
        if (glass == 0 && (blur == 0 || !own)) return;
        ui.c.save();
        ui.c.clipPath(Modern.sheet(ui, new RectF(x, y, x + w, y + h)));
        if (own && blur > 0 && full != null) {
            p.setAlpha(255);
            ui.c.drawBitmap(blurred(blur), null, new Rect(0, 0, ui.w, ui.h), p);
        }
        ui.box(x, y, w, h, Math.round(tint(glass) * 255) << 24 | ui.t.m.surface & 0xFFFFFF);
        ui.c.restore();
        rim(ui, glass, x, y, w, h);
    }
    static void rim(Ui ui, int glass, float x, float y, float w, float h) {
        float r = ui.px(Modern.SHEET);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(Math.max(1, ui.u / 2)); q.setColor(Math.round((ui.t.m.dark ? 0x38 : 0x80) * Math.min(1, .3f + 2 * tint(glass))) << 24 | 0xFFFFFF);
        ui.c.drawRoundRect(new RectF(x, y, x + w, y + h), r, r, q);
    }
    private static Bitmap blurred(int by) {
        if (blurredBy == by && blurred != null) return blurred;
        // A wide blur is made from a smaller copy, which is quick and looks the same. A slight one needs every pixel.
        float sigma = spread(by, full.getWidth());
        int k = sigma < 5 ? 1 : sigma < 12 ? 2 : 4, w = Math.max(1, full.getWidth() / k), h = Math.max(1, full.getHeight() / k);
        Bitmap from = k == 1 ? full : k == SMALL ? small : Bitmap.createScaledBitmap(full, w, h, true);
        blurred = soften(from, sigma / k);
        blurredBy = by;
        return blurred;
    }
    /** A copy blurred this far, in its own pixels. */
    static Bitmap soften(Bitmap from, float sigma) {
        int w = from.getWidth(), h = from.getHeight();
        float r = ((float) Math.sqrt(4 * sigma * sigma + 1) - 1) / 2;       // half the width of three boxes that spread this far
        int[] a = new int[w * h], b = new int[w * h];
        from.getPixels(a, 0, w, 0, 0, w, h);
        for (int i = 0; i < 3; i++) { pass(a, b, w, h, r); pass(b, a, h, w, r); }    // three box blurs look like a smooth one
        return Bitmap.createBitmap(a, w, h, Bitmap.Config.ARGB_8888);
    }
    /** Blurs along rows and writes the result turned on its side, so that a second pass does the columns. */
    private static void pass(int[] in, int[] out, int w, int h, float radius) {
        int r = (int) radius, part = Math.round((radius - r) * 256), n = (2 * r + 1) * 256 + 2 * part, half = n / 2;    // the box's two end pixels count in part
        for (int y = 0; y < h; y++) {
            int sr = 0, sg = 0, sb = 0;
            for (int x = -r; x <= r; x++) { int c = in[y * w + Math.max(0, Math.min(w - 1, x))]; sr += c >> 16 & 255; sg += c >> 8 & 255; sb += c & 255; }
            for (int x = 0; x < w; x++) {
                int c = in[y * w + Math.min(w - 1, x + r + 1)], e = in[y * w + Math.max(0, x - r - 1)];
                out[x * h + y] = 0xFF000000                                  // rounded, or many passes darken
                    | (sr * 256 + part * ((c >> 16 & 255) + (e >> 16 & 255)) + half) / n << 16
                    | (sg * 256 + part * ((c >> 8 & 255) + (e >> 8 & 255)) + half) / n << 8
                    | (sb * 256 + part * ((c & 255) + (e & 255)) + half) / n;
                int d = in[y * w + Math.max(0, x - r)];
                sr += (c >> 16 & 255) - (d >> 16 & 255); sg += (c >> 8 & 255) - (d >> 8 & 255); sb += (c & 255) - (d & 255);
            }
        }
    }

    /** The typical colour behind a band of the screen once the glass is in front of it. */
    static int behind(Context c, Ui ui, boolean own, int glass, float top, float bottom) {
        int back = ui.t.m.dark ? 0xFF303030 : 0xFFD0D0D0;
        String band = Math.round(top) + "-" + Math.round(bottom) + "/" + ui.h;
        Integer known = own ? bands.get(band) : null;       // the same every frame, so worked out once per picture
        if (known != null) back = known;
        else if (own && small != null) {
            int w = small.getWidth(), h = small.getHeight(), y0 = Math.max(0, Math.min(h - 1, (int) (top * h / ui.h))), y1 = Math.max(y0 + 1, Math.min(h, (int) (bottom * h / ui.h)));
            int[] a = new int[w * (y1 - y0)];
            small.getPixels(a, 0, w, 0, y0, w, y1 - y0);
            long r = 0, g = 0, b = 0;
            for (int v : a) { r += v >> 16 & 255; g += v >> 8 & 255; b += v & 255; }
            back = Color.rgb((int) (r / a.length), (int) (g / a.length), (int) (b / a.length));
            bands.put(band, back);
        } else if (!own && Build.VERSION.SDK_INT >= 27) {
            if (phoneBack == 0) { WallpaperColors k = phone(c); phoneBack = k == null ? back : k.getPrimaryColor().toArgb(); }
            back = phoneBack;
        }
        return PcIcons.mix(back | 0xFF000000, ui.t.m.surface, tint(glass));
    }
    private static int phoneBack;
    static void phoneChanged() { phoneBack = 0; }

    static double contrast(int a, int b) {
        double x = Color.luminance(a), y = Color.luminance(b);
        return (Math.max(x, y) + .05) / (Math.min(x, y) + .05);
    }
    /** White wherever it can be read, so that a pane never mixes dark and light words, else the wanted colour or near-black. */
    static int ink(int want, int back, double least) {
        boolean white = contrast(0xFFFFFFFF, back) >= 3.2;
        if (contrast(want, back) >= least && !(white && Color.luminance(want) < .5)) return want;
        return white ? 0xFFFFFFFF : 0xFF101114;
    }
}
