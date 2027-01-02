package com.t9tools.podbooth;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** Cover pictures: from memory, else from the phone, else from the internet. Until one is there, a box with the show's name on it. */
final class Covers {
    static final int SIZE = 392; private static Covers one; static synchronized Covers get(Context c) { if (one == null) one = new Covers(c.getApplicationContext()); return one; }
    static synchronized void forget() { one = null; }
    private final File dir; private final ExecutorService work = Executors.newFixedThreadPool(3, r -> { Thread t = new Thread(r, "covers"); t.setPriority(Thread.MIN_PRIORITY); return t; }); private final Handler h = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> here = new LruCache<String, Bitmap>(24 << 20) { @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); } }; private final Map<String, List<Runnable>> asked = new HashMap<>(); private final Map<String, Long> missed = new HashMap<>(); private final Typeface bold;
    private Covers(Context c) { dir = new File(c.getFilesDir(), "covers"); dir.mkdirs(); bold = Typeface.createFromAsset(c.getAssets(), "fonts/rubikb.ttf"); work.execute(this::tidy); }

    /** Main thread. Returns the cover or the stand-in; `then` runs when the real one has arrived. With standIn false it returns null instead. */
    Bitmap cover(String url, String name, Runnable then, boolean standIn) {
        if (url.startsWith("http")) { Bitmap b = here.get(url); if (b != null) return b; Long m = missed.get(url); if (m == null || SystemClock.elapsedRealtime() - m > 60000) ask(url, then); } if (!standIn) return null;
        String k = "name:" + name; Bitmap b = here.get(k); if (b == null) here.put(k, b = label(name)); return b;
    }
    private void ask(final String url, Runnable then) {
        List<Runnable> l = asked.get(url); if (l != null) { if (then != null && !l.contains(then) && l.size() < 20) l.add(then); return; } l = new ArrayList<>(); if (then != null) l.add(then); asked.put(url, l);
        work.execute(() -> { Bitmap b = null; try { b = fetch(url); } catch (Exception | OutOfMemoryError ignored) { } final Bitmap r = b; h.post(() -> { List<Runnable> w = asked.remove(url); if (r != null) here.put(url, r); else missed.put(url, SystemClock.elapsedRealtime()); if (w != null && r != null) for (Runnable x : w) x.run(); }); });
    }
    private Bitmap fetch(String url) throws IOException {
        File f = new File(dir, Integer.toHexString(url.hashCode()) + "_" + url.length()); if (f.exists()) { Bitmap b = BitmapFactory.decodeFile(f.getPath()); if (b != null) { f.setLastModified(System.currentTimeMillis()); return b; } }
        byte[] d = Net.bytes(url, 14 << 20); BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(d, 0, d.length, o); int s = Math.min(o.outWidth, o.outHeight); if (s <= 0) throw new IOException("Not a picture"); o.inJustDecodeBounds = false; o.inSampleSize = Math.max(1, Integer.highestOneBit(s / SIZE)); Bitmap in = BitmapFactory.decodeByteArray(d, 0, d.length, o); if (in == null) throw new IOException("Not a picture");
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888); int q = Math.min(in.getWidth(), in.getHeight()), x = (in.getWidth() - q) / 2, y = (in.getHeight() - q) / 2; Canvas c = new Canvas(b); c.drawColor(0xFFF4EAD5); c.drawBitmap(in, new Rect(x, y, x + q, y + q), new Rect(0, 0, SIZE, SIZE), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG)); in.recycle();
        File t = new File(f.getPath() + ".part" + Thread.currentThread().getId()); try (OutputStream w = new FileOutputStream(t)) { b.compress(Bitmap.CompressFormat.JPEG, 90, w); } t.renameTo(f); return b;
    }
    private void tidy() { File[] l = dir.listFiles(); if (l == null || l.length < 300) return; Arrays.sort(l, (a, b) -> Long.compare(a.lastModified(), b.lastModified())); for (int i = 0; i < l.length - 220; i++) l[i].delete(); }
    private static final int[][] INKS = {{0xFF0D3B47, 0xFFF4EAD5}, {0xFFE4572E, 0xFFFFF3DC}, {0xFFF3A712, 0xFF5A1A10}, {0xFF2B0A3D, 0xFFFFD166}, {0xFF386641, 0xFFF1F5DC}, {0xFF14213D, 0xFFFCA311}, {0xFFF4EAD5, 0xFF9B2226}};
    private Bitmap label(String name) {
        Bitmap b = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); int[] k = INKS[Math.abs(name.hashCode() % INKS.length)]; c.drawColor(k[0]); android.text.TextPaint p = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG); p.setColor(k[1]); c.drawRect(28, 32, SIZE - 28, 40, p); c.drawRect(28, SIZE - 40, SIZE - 28, SIZE - 32, p);
        p.setTypeface(bold); String n = name.isEmpty() ? "Podcast" : name; float s = 64; android.text.StaticLayout l; do { p.setTextSize(s); l = android.text.StaticLayout.Builder.obtain(n, 0, n.length(), p, SIZE - 56).setLineSpacing(0, .95f).build(); s -= 5; } while (s > 26 && (l.getHeight() > 270 || wide(n, p) > SIZE - 56)); c.save(); c.translate(28, 62); c.clipRect(0, 0, SIZE, 276); l.draw(c); c.restore(); return b;
    }
    private static float wide(String n, Paint p) { float w = 0; for (String x : n.split(" ")) w = Math.max(w, p.measureText(x)); return w; }
}
