package com.t9tools.nutrition;

import com.google.zxing.*;
import com.google.zxing.common.*;
import java.util.*;

/** Finds a grocery barcode in a grey picture, whichever way round it is. Uses ZXing (Apache 2.0). */
final class Barcode {
    private final MultiFormatReader reader = new MultiFormatReader();
    private byte[] turned = new byte[0]; private long last; private int times;

    Barcode() {
        Map<DecodeHintType, Object> h = new EnumMap<DecodeHintType, Object>(DecodeHintType.class);
        h.put(DecodeHintType.POSSIBLE_FORMATS, Arrays.asList(BarcodeFormat.EAN_13, BarcodeFormat.UPC_A, BarcodeFormat.EAN_8, BarcodeFormat.UPC_E));
        h.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        reader.setHints(h);
    }
    /**
     * A number once it has been read the same way often enough, otherwise 0. Three in a row for a full barcode; five for the
     * short 8-digit kind, because a blurry full barcode can pass for a short one.
     */
    long steady(byte[] y, int w, int h) {
        long c = read(y, w, h);
        if (c == 0) { if (last < 100000000L) times = 0; return 0; }
        times = c == last ? times + 1 : 1; last = c;
        return times >= (c < 100000000L ? 5 : 3) ? c : 0;
    }
    void reset() { last = 0; times = 0; }
    long read(byte[] y, int w, int h) {
        long c = one(y, w, h); if (c != 0) return c;
        if (turned.length < w * h) turned = new byte[w * h];
        for (int r = 0; r < h; r++) for (int x = 0, i = r * w; x < w; x++, i++) turned[x * h + h - 1 - r] = y[i];
        return one(turned, h, w);
    }
    /** A real short barcode has blank space on both sides. Part of a long one has more bars there. */
    private static boolean alone(byte[] y, int w, int h, ResultPoint[] p) {
        if (p == null || p.length < 2) return false;
        int a = (int) Math.min(p[0].getX(), p[1].getX()), b = (int) Math.max(p[0].getX(), p[1].getX()), r = Math.max(2, Math.min(h - 3, (int) p[0].getY())), n = b - a;
        if (n < 30) return false;
        int lo = 255, hi = 0; for (int x = Math.max(1, a); x <= Math.min(w - 2, b); x++) { int v = smooth(y, w, x, r); lo = Math.min(lo, v); hi = Math.max(hi, v); }
        int mid = lo + (hi - lo) * 6 / 10;
        for (int d = n / 11 + 1; d < n / 7; d++) { if (a - d < 1 || b + d > w - 2) return false; if (smooth(y, w, a - d, r) < mid || smooth(y, w, b + d, r) < mid) return false; }
        return true;
    }
    private static int smooth(byte[] y, int w, int x, int r) { int s = 0; for (int j = -2; j <= 2; j++) for (int i = -1; i <= 1; i++) s += y[(r + j) * w + x + i] & 255; return s / 15; }
    private long one(byte[] y, int w, int h) {
        LuminanceSource s = new PlanarYUVLuminanceSource(y, w, h, 0, 0, w, h, false);
        for (int k = 0; k < 2; k++) try {
            Result r = reader.decodeWithState(new BinaryBitmap(k == 0 ? new HybridBinarizer(s) : new GlobalHistogramBinarizer(s)));
            if (r.getText().length() < 12 && !alone(y, w, h, r.getResultPoints())) continue;
            return Long.parseLong(r.getText());
        } catch (ReaderException e) { /* try the other way */ } catch (RuntimeException e) { /* damaged picture */ } finally { reader.reset(); }
        return 0;
    }
}
