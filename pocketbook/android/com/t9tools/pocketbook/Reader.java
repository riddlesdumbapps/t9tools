package com.t9tools.pocketbook;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.os.*;
import android.util.Base64;
import android.webkit.*;
import android.widget.FrameLayout;

/**
 * Reads the words on a photo. Tesseract runs inside a hidden WebView from files in the app; the app has no internet
 * permission, so nothing can leave the phone. Made for one photo, then thrown away to give the memory back.
 */
final class Reader {
    interface Done { void text(String t); }
    private final Handler main = new Handler(Looper.getMainLooper()); private final Done done; private final FrameLayout root;
    private WebView web; private byte[] jpeg; private boolean over; private String first; private final int today;
    private final Runnable late = new Runnable() { @Override public void run() { finish(first); } };

    @SuppressLint("SetJavaScriptEnabled")
    Reader(Activity a, FrameLayout root, byte[] photo, int day, Done d) {
        today = day;
        this.root = root; jpeg = photo; done = d; web = new WebView(a);
        web.setFocusable(false); web.setFocusableInTouchMode(false);
        web.getSettings().setJavaScriptEnabled(true); web.getSettings().setBlockNetworkLoads(true);
        web.addJavascriptInterface(this, "Phone");
        web.setWebViewClient(new WebViewClient() {
            // Android 8 and up: running out of memory in there must not close the app
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail x) { finish(first); return true; }
        });
        root.addView(web, 0, new FrameLayout.LayoutParams(1, 1));       // behind everything
        web.loadUrl("file:///android_asset/ocr/index.html");
        main.postDelayed(late, 60000);
    }
    @JavascriptInterface public String photo() { byte[] j = jpeg; jpeg = null; return j == null ? "" : Base64.encodeToString(j, Base64.NO_WRAP); }
    /** The first look is finished. A second one gets ten more seconds, then this will do. */
    @JavascriptInterface public void part(final String t) { main.post(new Runnable() { @Override public void run() { if (over) return; first = t; main.removeCallbacks(late); main.postDelayed(late, 10000); } }); }
    /** Does this text have a clear date in it? */
    @JavascriptInterface public boolean dated(String t) { return Receipt.read(t, today).dated(); }
    @JavascriptInterface public void done(final String t) { main.post(new Runnable() { @Override public void run() { finish(t); } }); }
    private void finish(String t) { if (over) return; close(); done.text(t); }
    void close() {
        over = true; main.removeCallbacks(late); WebView w = web; web = null; if (w == null) return;
        root.removeView(w); w.removeJavascriptInterface("Phone"); w.destroy();
    }
}
