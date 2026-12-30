package com.t9tools.pocketbook;

import android.app.Activity;
import android.graphics.*;
import android.hardware.Camera;
import android.view.*;
import java.util.*;

/** Live camera picture that can take one photo. Uses the older camera API because every keypad phone supports it. */
@SuppressWarnings("deprecation")
final class Snap implements TextureView.SurfaceTextureListener {
    interface Got { void photo(byte[] jpeg); void broken(); }
    private final Activity act; private final Got got; final TextureView view;
    private Camera cam; private int pw, ph, turn; private int tries; private boolean open, lit, taking, shot, over;

    Snap(Activity a, Got g) { act = a; got = g; view = new TextureView(a); view.setSurfaceTextureListener(this); }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) {
        if (over) return;
        try {
            int id = 0; Camera.CameraInfo ci = new Camera.CameraInfo();
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) { Camera.getCameraInfo(i, ci); if (ci.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { id = i; break; } }
            Camera.getCameraInfo(id, ci); cam = Camera.open(id);
            if (cam == null) { broken(); return; }
            cam.setErrorCallback(new Camera.ErrorCallback() { @Override public void onError(int e, Camera c) { if (cam == c) broken(); } });      // another app took the camera, or it crashed
            Camera.Parameters p = cam.getParameters();
            int rot = new int[]{0, 90, 180, 270}[act.getWindowManager().getDefaultDisplay().getRotation()];
            turn = ci.facing == Camera.CameraInfo.CAMERA_FACING_FRONT ? (720 - (ci.orientation + rot) % 360) % 360 : (ci.orientation - rot + 360) % 360;
            // about 5 megapixels is plenty for small print and quick to read
            Camera.Size pic = near(p.getSupportedPictureSizes(), 5000000, 0), pre = near(p.getSupportedPreviewSizes(), 1280 * 960, pic.width / (double) pic.height);
            p.setPictureSize(pic.width, pic.height); p.setPictureFormat(ImageFormat.JPEG); p.setJpegQuality(92); p.setRotation(turn); pw = pre.width; ph = pre.height; p.setPreviewSize(pw, ph);
            List<String> fm = p.getSupportedFocusModes();
            if (fm != null) { if (fm.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE); else if (fm.contains(Camera.Parameters.FOCUS_MODE_AUTO)) p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO); }
            try { cam.setParameters(p); } catch (RuntimeException e) { p = cam.getParameters(); p.setRotation(turn); try { cam.setParameters(p); } catch (RuntimeException f) { /* its own settings will do */ } Camera.Size s = cam.getParameters().getPreviewSize(); pw = s.width; ph = s.height; }
            cam.setDisplayOrientation(turn); shape(w, h); cam.setPreviewTexture(t); cam.startPreview(); open = true;
        } catch (Exception e) { release(); broken(); }
    }
    /** Told a moment later: Android starts the camera in the middle of drawing the screen, and taking the picture off the screen right then would crash the app. */
    private void broken() { main.post(new Runnable() { @Override public void run() { if (!over) got.broken(); } }); }
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private void photo(byte[] d) { if (!over) got.photo(d); }
    /** The size closest to the goal, keeping to a shape when one is given. */
    private static Camera.Size near(List<Camera.Size> l, long goal, double shape) {
        Camera.Size best = null; double b = 0;
        for (Camera.Size s : l) { double c = Math.abs(Math.log((double) s.width * s.height / goal)) + (shape > 0 ? 6 * Math.abs(s.width / (double) s.height - shape) : 0); if (best == null || c < b) { best = s; b = c; } }
        return best;
    }
    /** Fills the box without stretching the picture. */
    private void shape(int w, int h) {
        float a = turn % 180 == 90 ? ph / (float) pw : pw / (float) ph, v = w / (float) h; Matrix m = new Matrix();
        if (a < v) m.setScale(1, v / a, w / 2f, h / 2f); else m.setScale(a / v, 1, w / 2f, h / 2f);
        view.setTransform(m);
    }
    /** Focuses first, but never waits more than two seconds for it. */
    void shoot() {
        if (taking || over) return;
        if (!open) { if (++tries > 6) photo(null); else main.postDelayed(new Runnable() { @Override public void run() { shoot(); } }, 500); return; }     // still starting
        taking = true;
        main.postDelayed(new Runnable() { @Override public void run() { take(); } }, 2000);
        main.postDelayed(new Runnable() { @Override public void run() { photo(null); } }, 12000);      // a camera that never hands over its photo
        try { cam.autoFocus(new Camera.AutoFocusCallback() { @Override public void onAutoFocus(boolean ok, Camera c) { take(); } }); } catch (RuntimeException e) { take(); }
    }
    private void take() {
        if (shot || !open) return; shot = true;
        try { cam.takePicture(null, null, new Camera.PictureCallback() { @Override public void onPictureTaken(byte[] d, Camera c) { photo(d); } }); } catch (RuntimeException e) { photo(null); }
    }
    void light() {
        if (!open) return;
        try { Camera.Parameters p = cam.getParameters(); List<String> f = p.getSupportedFlashModes(); if (f == null || !f.contains(Camera.Parameters.FLASH_MODE_TORCH)) return; lit = !lit; p.setFlashMode(lit ? Camera.Parameters.FLASH_MODE_TORCH : Camera.Parameters.FLASH_MODE_OFF); cam.setParameters(p); } catch (RuntimeException e) { /* no light */ }
    }
    /** Nothing is told after this. */
    void close() { over = true; main.removeCallbacksAndMessages(null); release(); }
    private void release() {
        open = false; Camera c = cam; cam = null; if (c == null) return;
        try { c.setErrorCallback(null); c.stopPreview(); } catch (RuntimeException e) { /* already stopped */ }
        c.release();
    }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) { if (open) shape(w, h); }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture t) { release(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture t) { }
}
