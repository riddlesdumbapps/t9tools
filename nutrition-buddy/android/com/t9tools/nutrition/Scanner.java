package com.t9tools.nutrition;

import android.app.Activity;
import android.graphics.*;
import android.hardware.Camera;
import android.view.*;
import java.util.*;
import java.util.concurrent.*;

/** Live camera picture, for reading barcodes or for a photo of a meal. Uses the older camera API because every keypad phone supports it. */
@SuppressWarnings("deprecation")
final class Scanner implements TextureView.SurfaceTextureListener, Camera.PreviewCallback {
    interface Found { void code(long c); void broken(); /** What was on screen, as a JPEG. Null if it went wrong. */ void photo(byte[] jpeg); }
    private final Activity act; private final Found found; final TextureView view;
    private Camera cam; private int pw, ph, turn; private volatile boolean busy, open; private boolean lit;
    private final Barcode reader = new Barcode(); private ExecutorService work;      // one thread for as long as the camera is on

    private final boolean meal; private volatile boolean snap;
    Scanner(Activity a, boolean forMeal, Found f) { act = a; meal = forMeal; found = f; view = new TextureView(a); view.setSurfaceTextureListener(this); }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) {
        if (over) return;
        try {
            int id = 0; Camera.CameraInfo ci = new Camera.CameraInfo();
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) { Camera.getCameraInfo(i, ci); if (ci.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { id = i; break; } }
            Camera.getCameraInfo(id, ci); cam = Camera.open(id);
            if (cam == null) { broken(); return; }
            Camera.Parameters p = cam.getParameters();
            Camera.Size best = null; long goal = meal ? 1280 * 960 : 1280 * 720;
            for (Camera.Size s : p.getSupportedPreviewSizes()) if (best == null || off(s, goal) < off(best, goal)) best = s;
            pw = best.width; ph = best.height; p.setPreviewSize(pw, ph); p.setPreviewFormat(ImageFormat.NV21);
            List<String> fm = p.getSupportedFocusModes(); boolean auto = false;
            if (fm != null) { if (fm.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE); else if (fm.contains(Camera.Parameters.FOCUS_MODE_AUTO)) { p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO); auto = true; } }
            if (!meal && p.isZoomSupported()) { List<Integer> z = p.getZoomRatios(); int k = 0; while (k < p.getMaxZoom() && z.get(k) < 150) k++; p.setZoom(k); }
            try { cam.setParameters(p); } catch (RuntimeException e) { Camera.Size s = cam.getParameters().getPreviewSize(); pw = s.width; ph = s.height; }
            int rot = new int[]{0, 90, 180, 270}[act.getWindowManager().getDefaultDisplay().getRotation()];
            turn = ci.facing == Camera.CameraInfo.CAMERA_FACING_FRONT ? (720 - (ci.orientation + rot) % 360) % 360 : (ci.orientation - rot + 360) % 360;
            cam.setDisplayOrientation(turn); shape(w, h); cam.setPreviewTexture(t);
            cam.setErrorCallback(new Camera.ErrorCallback() { @Override public void onError(int e, Camera c) { if (cam == c) broken(); } });      // another app took the camera, or it crashed
            work = Executors.newSingleThreadExecutor(); buffer = new byte[pw * ph * 3 / 2]; cam.setPreviewCallbackWithBuffer(this);
            cam.startPreview(); open = true; if (!meal) next(); if (auto) focus();
        } catch (Exception e) { release(); broken(); }
    }
    /** Android starts the camera while it draws the screen, and taking the picture off the screen right then crashes the app. So this waits until the drawing is done. */
    private void broken() { main.post(new Runnable() { @Override public void run() { if (!over) found.broken(); } }); }
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper()); private boolean over;      // over: the app is done with this one
    private byte[] buffer;
    /** Asks for one picture. Android hands over none until it's asked, so nothing is copied that nobody looks at. */
    private void next() { if (!open) return; try { cam.addCallbackBuffer(buffer); } catch (RuntimeException e) { /* camera is closing */ } }
    private final Runnable again = new Runnable() { @Override public void run() { next(); } };
    private static final int REST = 40;      // a short breath between looks for a barcode, in milliseconds
    /** How far a picture size is from what's wanted. A meal looks best in 4:3, which is about the shape of the box on screen. */
    private long off(Camera.Size s, long goal) { return Math.abs((long) s.width * s.height - goal) + (meal && Math.abs(s.width * 3 - s.height * 4) > 64 ? goal : 0); }
    private void focus() {
        if (!open) return;
        try { cam.autoFocus(new Camera.AutoFocusCallback() { @Override public void onAutoFocus(boolean ok, Camera c) { view.postDelayed(new Runnable() { @Override public void run() { focus(); } }, 1200); } }); } catch (RuntimeException e) { /* camera is closing */ }
    }
    /** Fills the box without stretching the picture. */
    private void shape(int w, int h) {
        float a = turn % 180 == 90 ? ph / (float) pw : pw / (float) ph, v = w / (float) h; Matrix m = new Matrix();
        if (a < v) m.setScale(1, v / a, w / 2f, h / 2f); else m.setScale(a / v, 1, w / 2f, h / 2f);
        view.setTransform(m);
    }
    @Override public void onPreviewFrame(final byte[] d, final Camera c) {
        if (d == null || busy || !open || d.length < pw * ph * 3 / 2) return; final int w = pw, h = ph;
        if (meal) {
            if (!snap) return;
            snap = false; busy = true; final int t = turn; final float box = view.getWidth() / (float) Math.max(1, view.getHeight());
            work.execute(new Runnable() { @Override public void run() {
                byte[] r = null; try { r = Photos.frame(d, w, h, t, box); } catch (RuntimeException e) { /* told below */ } catch (OutOfMemoryError e) { /* told below */ }
                final byte[] jpeg = r; act.runOnUiThread(new Runnable() { @Override public void run() { busy = false; if (open) found.photo(jpeg); } });
            } }); return;
        }
        busy = true;
        work.execute(new Runnable() { @Override public void run() {
            long r = 0; try { r = reader.steady(d, w, h); } catch (RuntimeException e) { /* next frame */ }
            final long code = r; act.runOnUiThread(new Runnable() { @Override public void run() { busy = false; if (!open) return; if (code != 0) found.code(code); if (open) view.postDelayed(again, REST); } });
        } });
    }
    /** The next picture from the camera is the photo. */
    void snap() { if (meal && open && !busy && !snap) { snap = true; next(); } }
    void light() {
        if (!open) return;
        try { Camera.Parameters p = cam.getParameters(); List<String> f = p.getSupportedFlashModes(); if (f == null || !f.contains(Camera.Parameters.FLASH_MODE_TORCH)) return; lit = !lit; p.setFlashMode(lit ? Camera.Parameters.FLASH_MODE_TORCH : Camera.Parameters.FLASH_MODE_OFF); cam.setParameters(p); } catch (RuntimeException e) { /* no light */ }
    }
    void close() { over = true; release(); }
    private void release() {
        open = false; view.removeCallbacks(again); if (work != null) work.shutdown(); Camera c = cam; cam = null; if (c == null) return;
        try { c.setErrorCallback(null); c.setPreviewCallbackWithBuffer(null); c.stopPreview(); } catch (RuntimeException e) { /* already stopped */ }
        c.release();
    }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) { if (open) shape(w, h); }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture t) { release(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture t) { }
}
