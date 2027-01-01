package com.t9tools.updater;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** The store's pictures: fetched once, kept on the phone, and made the exact size they're shown at, away from the screen's own thread. */
final class Pics {
    private final Context c; private final Runnable ready; private final Handler main = new Handler(Looper.getMainLooper()); private final ExecutorService work = Executors.newFixedThreadPool(3);
    private final LruCache<String, Bitmap> kept = new LruCache<String, Bitmap>(40 << 20) { @Override protected int sizeOf(String k, Bitmap b) { return b.getWidth() * b.getHeight() * 4; } };
    private final Set<String> busy = new HashSet<>(); private final Map<String, Long> failed = new HashMap<>();
    Pics(Context c, Runnable ready) { this.c = c.getApplicationContext(); this.ready = ready; }

    /** The picture at this many pixels, or null while it's on its way. Main thread only. */
    Bitmap get(final String name, final int w, final int h) {
        final String k = name + " " + w; Bitmap b = kept.get(k); if (b != null) return b; if (w < 1 || h < 1 || busy.contains(k)) return null; Long f = failed.get(name); if (f != null && SystemClock.elapsedRealtime() - f < 15000) return null;
        busy.add(k); work.execute(new Runnable() { @Override public void run() { Bitmap got = null; try { got = make(name, w, h); } catch (IOException | RuntimeException | OutOfMemoryError e) { /* tried again later */ } final Bitmap g = got;
            main.post(new Runnable() { @Override public void run() { busy.remove(k); if (g == null) failed.put(name, SystemClock.elapsedRealtime()); else { kept.put(k, g); failed.remove(name); } if (g != null) ready.run(); } }); } });
        return null;
    }
    /** Online again, perhaps. */
    void retry() { failed.clear(); }
    private Bitmap make(String name, int w, int h) throws IOException {
        Bitmap b; if (name.equals("lid")) try (InputStream i = c.getAssets().open("lid.webp")) { b = BitmapFactory.decodeStream(i); } else { File f = Net.picture(c, name); b = BitmapFactory.decodeFile(f.getPath()); if (b == null) f.delete(); }
        if (b == null) throw new IOException("not a picture");
        while (b.getWidth() >= w * 2 && b.getHeight() >= h * 2) b = Bitmap.createScaledBitmap(b, b.getWidth() / 2, b.getHeight() / 2, true);     // by halves, so small text stays smooth
        if (b.getWidth() != w || b.getHeight() != h) b = Bitmap.createScaledBitmap(b, w, h, true); Bitmap q = b.copy(Bitmap.Config.HARDWARE, false); return q == null ? b : q;
    }
    void close() { work.shutdownNow(); }
}
