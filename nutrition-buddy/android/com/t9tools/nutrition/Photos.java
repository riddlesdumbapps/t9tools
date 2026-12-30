package com.t9tools.nutrition;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import java.io.*;

/** Makes a small upright JPEG for Gemini. A new file is made from the pixels alone, so the place and time stored in a saved photo never leave the phone. Nothing is written to storage. */
final class Photos {
    private static final int LONGEST = 1280, QUALITY = 85;

    /** One camera picture, cut to the part that's on screen, so only what the person sees is sent. box is the width of the picture on screen divided by its height. */
    static byte[] frame(byte[] nv21, int w, int h, int turn, float box) {
        float a = turn % 180 == 90 ? 1 / box : box; int cw = w, ch = h; if (w > h * a) cw = Math.round(h * a); else ch = Math.round(w / a);
        cw = Math.max(16, cw & ~1); ch = Math.max(16, ch & ~1); int x = (w - cw) / 2 & ~1, y = (h - ch) / 2 & ~1;
        ByteArrayOutputStream o = new ByteArrayOutputStream(); if (!new YuvImage(nv21, ImageFormat.NV21, w, h, null).compressToJpeg(new Rect(x, y, x + cw, y + ch), 92, o)) return null;
        byte[] b = o.toByteArray(); return finish(BitmapFactory.decodeByteArray(b, 0, b.length), turn);
    }
    /** A picture the person chose. Null when it can't be read. */
    static byte[] saved(Context c, Uri u) {
        try {
            BitmapFactory.Options f = new BitmapFactory.Options(); f.inJustDecodeBounds = true; InputStream in = c.getContentResolver().openInputStream(u); if (in == null) return null; try { BitmapFactory.decodeStream(in, null, f); } finally { in.close(); }
            if (f.outWidth <= 0 || f.outHeight <= 0) return null; int k = 1; while (Math.max(f.outWidth, f.outHeight) / (k * 2) >= LONGEST) k *= 2;
            f = new BitmapFactory.Options(); f.inSampleSize = k; Bitmap b; in = c.getContentResolver().openInputStream(u); if (in == null) return null; try { b = BitmapFactory.decodeStream(in, null, f); } finally { in.close(); }
            return finish(b, turned(c, u));
        } catch (Exception e) { return null; } catch (OutOfMemoryError e) { return null; }
    }
    /** How far a saved photo has to be turned to stand upright. */
    private static int turned(Context c, Uri u) {
        try {
            InputStream in = c.getContentResolver().openInputStream(u); if (in == null) return 0;
            try {       // Android 7 and up can read this from a stream; the library this is built with is older
                Object e = Class.forName("android.media.ExifInterface").getConstructor(InputStream.class).newInstance(in); int o = (Integer) e.getClass().getMethod("getAttributeInt", String.class, int.class).invoke(e, "Orientation", 1);
                return o == 3 ? 180 : o == 6 ? 90 : o == 8 ? 270 : 0;
            } finally { in.close(); }
        } catch (Exception e) { return 0; }
    }
    private static byte[] finish(Bitmap b, int turn) {
        if (b == null) return null; float k = Math.min(1, LONGEST / (float) Math.max(b.getWidth(), b.getHeight())); Matrix m = new Matrix(); m.postScale(k, k); m.postRotate(turn);
        Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true); ByteArrayOutputStream o = new ByteArrayOutputStream(); boolean ok = r.compress(Bitmap.CompressFormat.JPEG, QUALITY, o); if (r != b) b.recycle(); r.recycle(); return ok ? o.toByteArray() : null;
    }
}
