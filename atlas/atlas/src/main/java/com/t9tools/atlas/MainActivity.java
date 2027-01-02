package com.t9tools.atlas;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;
import app.organicmaps.sdk.*;
import app.organicmaps.sdk.bookmarks.data.MapObject;
import app.organicmaps.sdk.downloader.MapManager;
import app.organicmaps.sdk.location.LocationListener;
import app.organicmaps.sdk.location.LocationState;
import app.organicmaps.sdk.routing.RoutingController;
import app.organicmaps.sdk.util.LocationUtils;
import app.organicmaps.sdk.widget.placepage.PlacePageData;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** The window: the map at the back, our own screens drawn over it, and every key sent to the screen on top. */
public final class MainActivity extends FragmentActivity implements MapRenderingListener, PlacePageActivationListener, LocationListener, RoutingController.Container, MapManager.StorageCallback {
    static MainActivity live;
    private FrameLayout root; private Screen view; EditText box; private MapView map; private MapController control;
    final ArrayList<Page> pages = new ArrayList<>(); final Handler later = new Handler(Looper.getMainLooper()); final SoftKeys keys = new SoftKeys();
    Look look; boolean ready, drawn; private boolean resumed, quiet, practice; private int storage = -1; private Uri asked;
    /** Set while a page wants the next place that's found, instead of a card about it. */
    Picker picker; interface Picker { void got(MapObject o); }

    @Override protected void onCreate(@Nullable Bundle b) {
        super.onCreate(null); live = this; root = new FrameLayout(this); view = new Screen(this); box = new EditText(this);
        box.setBackground(null); box.setPadding(0, 0, 0, 0); box.setSingleLine(); box.setGravity(Gravity.CENTER_VERTICAL); box.setVisibility(View.GONE);
        box.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); box.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        box.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int x, int y, int z) { } @Override public void onTextChanged(CharSequence s, int x, int y, int z) { }
            @Override public void afterTextChanged(Editable e) { if (!quiet && top() instanceof Pages.Search) ((Pages.Search) top()).typed(e.toString()); }
        });
        box.setOnEditorActionListener((v, id, e) -> { ok(); return true; });
        root.addView(view, new FrameLayout.LayoutParams(-1, -1)); root.addView(box, new FrameLayout.LayoutParams(1, 1)); setContentView(root);
        for (int i = 0; i < 3; i++) keys.learned[i] = App.me.prefs.getInt("soft" + i, 0);
        pages.add(new Pages.Map(this)); theme(); useKeyboard(false); view.requestFocus(); incoming(getIntent());
        later.post(this::start);
    }
    /** The engine has to be up before the map view exists. */
    private void start() {
        try { boolean wait = App.me.engine.init(() -> runOnUiThread(this::begin)); if (!wait) begin(); }
        catch (IOException e) { pages.add(new Page.Ask(this, "Storage trouble", "Atlas couldn't set up its folder. Is the phone's storage full?", "Close", this::finish)); redraw(); }
    }
    private void begin() {
        if (ready || isDestroyed()) return; ready = true; MapLook.prepare(); BusStore.open();     // buses load in the background, so a stop picked on the map knows its buses
        if (!App.me.prefs.contains("streets")) { App.me.prefs.edit().putBoolean("streets", true).apply(); if ("en".equals(java.util.Locale.getDefault().getLanguage())) app.organicmaps.sdk.util.Config.TTS.setAnnounceStreets(true); }
        Framework.nativePlacePageActivationListener(this); RoutingController.get().attach(this); storage = MapManager.nativeSubscribe(this); App.me.gps().addListener(this);
        map = new MapView(this); map.setFocusable(false);
        control = new MapController(map, App.me.gps(), this, () -> runOnUiThread(() -> Toast.makeText(this, "This phone can't draw the map", Toast.LENGTH_LONG).show()), false);
        root.addView(map, 0, new FrameLayout.LayoutParams(-1, -1)); getLifecycle().addObserver(control); mapLook();
        if (Map.isEngineCreated()) onRenderingInitializationFinished();
        if (!App.me.prefs.getBoolean("met", false)) push(new Pages.Welcome(this)); else if (!granted()) ask(); else gpsOn(); redraw();
    }
    @Override public void onRenderingCreated() { later.post(this::area); }
    @Override public void onRenderingRestored() { later.post(this::area); }
    @Override public void onRenderingInitializationFinished() { runOnUiThread(() -> {
        if (drawn) return; drawn = true; if (!RoutingController.get().isNavigating()) Framework.nativeSwitchToUsingVehicleStyle(false); mapLook();
        if (app.organicmaps.sdk.util.ConnectionState.INSTANCE.isWifiConnected()) Framework.nativeRestoreDownloadQueue(); gpsOn(); area();
        LocationState.nativeSetListener(m -> runOnUiThread(() -> { if (m == LocationState.PENDING_POSITION) gpsOn(); redraw(); }));
        if (asked != null) { Uri u = asked; asked = null; geo(u); } redraw();
    }); }

    @Override protected void onResume() {
        super.onResume(); resumed = true; if (App.me.engine.arePlatformAndCoreInitialized()) OrganicMaps.nativeSetContext(this); gpsOn(); theme(); if (top().typing()) keyboard(); top().shown(); awake(); redraw();
    }
    @Override protected void onPause() {
        super.onPause(); resumed = false; stopPan(); if (App.me.engine.arePlatformAndCoreInitialized()) OrganicMaps.nativeSetContext(getApplicationContext());
        if (told != null && !told.equals("\n\n")) send(new String[]{"", "", ""}); told = null;     // leaves the phone's bar clean for what opens next
    }
    /** GPS only runs while the map is open or directions are on. It's what uses the most battery. */
    @Override protected void onStop() { super.onStop(); if (!RoutingController.get().isNavigating()) App.me.gps().stop(); }
    @Override protected void onDestroy() {
        if (ready) { Framework.nativeRemovePlacePageActivationListener(this); RoutingController.get().detach(); MapManager.nativeUnsubscribe(storage); App.me.gps().removeListener(this); if (drawn) LocationState.nativeRemoveListener(); }
        if (live == this) live = null; super.onDestroy();
    }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); incoming(i); }
    /** A place opened from another app, such as an address in a message. */
    private void incoming(Intent i) {
        if (i == null || i.getData() == null || !"geo".equals(i.getData().getScheme()) || (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return;
        if (drawn) geo(i.getData()); else asked = i.getData();
    }
    private void geo(Uri u) {
        String s = Uri.decode(u.getSchemeSpecificPart()), q = null; int i = s.indexOf("q="); if (i >= 0) { q = s.substring(i + 2); int e = q.indexOf('&'); if (e >= 0) q = q.substring(0, e); q = q.replace('+', ' ').trim(); }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(-?\\d+(?:\\.\\d+)?),(-?\\d+(?:\\.\\d+)?)").matcher(q != null && q.matches("^-?\\d.*,.*") ? q : s); home();
        double la = 0, lo = 0; if (m.find()) { la = Double.parseDouble(m.group(1)); lo = Double.parseDouble(m.group(2)); }
        if (Math.abs(la) <= 90 && Math.abs(lo) <= 180 && (la != 0 || lo != 0)) { String n = q == null ? "" : q.replaceAll("^[^(]*\\(?", "").replace(")", ""); card(new Places.Place(n.isEmpty() ? spot(la, lo) : n, n.isEmpty() ? "" : spot(la, lo), la, lo).object()); }
        else if (q != null && !q.isEmpty()) push(new Pages.Search(this, q));
    }
    static String spot(double la, double lo) { String s = Framework.nativeGetAddress(la, lo); return s == null || s.isEmpty() ? "Spot on the map" : s; }

    // ---- Pages
    Page top() { return pages.get(pages.size() - 1); }
    void push(Page p) { stopPan(); Page t = top(); if (t.typing()) closeBox(); t.gone(); pages.add(p); changed(); }
    void pop() { stopPan(); if (pages.size() == 1) { moveTaskToBack(true); return; } Page p = top(); if (p.typing()) closeBox(); p.gone(); pages.remove(p); changed(); }
    void swap(Page p) { stopPan(); Page t = top(); if (t.typing()) closeBox(); t.gone(); pages.remove(t); pages.add(p); changed(); }
    /** Back to the map itself. */
    void home() { stopPan(); if (top().typing()) closeBox(); while (pages.size() > 1) { Page p = top(); pages.remove(p); p.gone(); } changed(); }
    private void changed() { if (top().typing()) openBox(); top().shown(); area(); mapLook(); awake(); redraw(); }
    void redraw() { if (view != null) { tell(); view.invalidate(); } }
    void awake2() { awake(); }
    /** The screen stays on while directions are running or a map is downloading. Call it after every change of either, as Android only looks at the flag. */
    private void awake() { if (RoutingController.get().isNavigating() || top() instanceof Pages.Maps && ready && MapManager.nativeIsDownloading()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
    void say(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    // ---- Where the phone is
    boolean granted() { return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED; }
    void ask() {
        ArrayList<String> p = new ArrayList<>(); p.add(Manifest.permission.ACCESS_FINE_LOCATION); p.add(Manifest.permission.ACCESS_COARSE_LOCATION); if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS);
        requestPermissions(p.toArray(new String[0]), 1);
    }
    @Override public void onRequestPermissionsResult(int c, @NonNull String[] p, @NonNull int[] r) { super.onRequestPermissionsResult(c, p, r); gpsOn(); if (granted() && drawn) follow(); top().shown(); redraw(); }
    void gpsOn() { if (ready && granted() && !practice && !App.me.gps().isActive()) App.me.gps().start(); }
    boolean located() { return App.me.gps().getSavedLocation() != null; }
    /** Goes to where the phone is, and stays with it. */
    void follow() {
        if (!granted()) { ask(); return; } if (!LocationUtils.areLocationServicesTurnedOn(this)) { push(new Page.Ask(this, "Location is off", "Atlas needs the phone's location switch on to find you.", "Settings", () -> open(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)))); return; }
        if (!drawn) return; gpsOn(); int m = LocationState.getMode();
        if (m == LocationState.NOT_FOLLOW || m == LocationState.NOT_FOLLOW_NO_POSITION) LocationState.nativeSwitchToNextMode();
        else if (m == LocationState.FOLLOW) { Location l = App.me.gps().getSavedLocation(); if (l != null && Framework.nativeGetDrawScale() < 14) Framework.nativeZoomToPoint(l.getLatitude(), l.getLongitude(), 16, true); }
        redraw();
    }
    boolean following() { if (!drawn) return true; int m = LocationState.getMode(); return m == LocationState.FOLLOW || m == LocationState.FOLLOW_AND_ROTATE; }
    boolean finding() { return drawn && granted() && App.me.gps().isActive() && !located(); }
    @Override public void onLocationUpdated(@NonNull Location l) { for (Page p : pages) if (p instanceof Pages.Route) ((Pages.Route) p).located(); redraw(); }
    @Override public void onLocationDisabled() { redraw(); }

    // ---- Places
    void card(MapObject o) { Framework.nativeStopLocationFollow(); push(new Pages.Card(this, o)); Framework.nativeZoomToPoint(o.getLat(), o.getLon(), Math.max(16, Framework.nativeGetDrawScale()), true); }
    void found(MapObject o) { if (picker != null) { Picker p = picker; picker = null; p.got(o); } else card(o); }
    @Override public void onPlacePageActivated(@NonNull PlacePageData d) { if (!(d instanceof MapObject)) return; MapObject o = (MapObject) d; runOnUiThread(() -> {
        Page t = top(); if (t instanceof Pages.Map) { ((Pages.Map) t).got(); if (!o.isMyPosition()) found(o); else found(here(o)); } else if (t instanceof Pages.Card) { ((Pages.Card) t).more(o); } }); }
    private MapObject here(MapObject o) { return new Places.Place(spot(o.getLat(), o.getLon()), "Where you are", o.getLat(), o.getLon()).object(); }
    @Override public void onPlacePageDeactivated() { }
    @Override public void onSwitchFullScreenMode() { }
    /** Gives the map back its room: the engine centres things in the part that isn't covered. */
    void area() {
        if (!drawn || view.getWidth() == 0 || control == null) return; Page p = top(); if (!p.map()) return; float k = view.g.k; int t = Math.round(p.top() * k), b = Math.round((p.bottom() + G.BAR) * k);
        Framework.nativeSetVisibleRect(0, t, view.getWidth(), view.getHeight() - b); control.updateBottomWidgetsOffset(0, b); control.updateCompassOffset(0, t); control.updateMyPositionRoutingOffset(b + Math.round(20 * k));
    }

    // ---- Routes. RoutingController does the work and reports here.
    private Pages.Route route() { for (int i = pages.size() - 1; i >= 0; i--) if (pages.get(i) instanceof Pages.Route) return (Pages.Route) pages.get(i); return null; }
    @Override public void showRoutePlan(boolean show, @Nullable Runnable done) { if (show && done != null) done.run(); }
    @Override public void onBuiltRoute() { Pages.Route r = route(); if (r != null) r.built(); redraw(); }
    @Override public void onCommonBuildError(int code, @NonNull String[] missing) { Pages.Route r = route(); if (r != null) r.failed(code, missing); redraw(); }
    @Override public void onDrivingOptionsBuildError() { Pages.Route r = route(); if (r != null) r.failed(-1, new String[0]); redraw(); }
    @Override public void updateBuildProgress(int p, Router r) { redraw(); }
    void go(boolean practise) {
        RoutingController rc = RoutingController.get(); if (!rc.isBuilt()) return; app.organicmaps.sdk.routing.JunctionInfo[] j = null;
        if (practise) { j = Framework.nativeGetRouteJunctionPoints(13.9); if (j == null || j.length == 0) return; }
        practice = practise; Pages.Nav n = new Pages.Nav(this, route() != null ? route().to : null, practise); swap(n);
        if (!practise) { rc.start(); awake(); speak(); return; }
        // The engine goes on guessing from the last real position for 2 seconds. It must be over that, or the drive ends at once for someone already there.
        app.organicmaps.sdk.routing.JunctionInfo[] way = j; App.me.gps().stop();
        later.postDelayed(() -> { if (!practice || !pages.contains(n) || !rc.isBuilt()) return; rc.start(); awake(); App.me.gps().startNavigationSimulation(way); speak(); redraw(); }, 3000);
    }
    private void speak() { if (granted()) try { startForegroundService(new Intent(this, NavService.class)); } catch (RuntimeException e) { say("Directions will stop if you leave this screen"); } }
    private void over() { if (practice) { practice = false; App.me.gps().stopNavigationSimulation(); } stopService(new Intent(this, NavService.class)); mapLook(); gpsOn(); awake(); }
    static void endRoute() { RoutingController.get().cancel(); if (live != null) live.over(); }
    void stopRoute() { endRoute(); home(); }
    void arrived() { Places.Place to = null; for (Page p : pages) if (p instanceof Pages.Nav) to = ((Pages.Nav) p).to; boolean was = practice; endRoute(); home(); push(new Page.Ask(this, was ? "End of the practice drive" : "You're here", to == null ? "" : to.name, "Done", null)); }

    // ---- Maps on the phone
    @Override public void onStatusChanged(List<MapManager.StorageCallbackData> d) { runOnUiThread(() -> {
        for (MapManager.StorageCallbackData x : d) if (x.isLeafNode && x.newStatus == app.organicmaps.sdk.downloader.CountryItem.STATUS_FAILED) say(x.errorCode == app.organicmaps.sdk.downloader.CountryItem.ERROR_OOM ? "There isn't enough room for that map" : x.errorCode == app.organicmaps.sdk.downloader.CountryItem.ERROR_NO_INTERNET ? "No internet. Atlas will carry on when it's back." : "That download didn't finish. Try it again in a moment.");
        if (top() instanceof Page.Listing) ((Page.Listing) top()).refresh(); awake(); redraw(); }); }
    @Override public void onProgress(String id, long a, long b) { runOnUiThread(() -> { if (top() instanceof Pages.Maps) ((Page.Listing) top()).refresh(); else redraw(); }); }

    // ---- Look
    private int accent = -1;
    boolean dark() { int t = App.me.prefs.getInt("theme", 2); if (t < 2) return t == 1; Location l = ready ? App.me.gps().getSavedLocation() : null; if (l != null) return !Framework.nativeIsDayTime(System.currentTimeMillis() / 1000, l.getLatitude(), l.getLongitude()); int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY); return h < 7 || h >= 19; }
    void theme() {
        if (accent == -1) { accent = 0; if (Build.VERSION.SDK_INT >= 31) try { accent = getColor(android.R.color.system_accent1_600); } catch (RuntimeException e) { /* keeps blue */ } }
        look = new Look(App.me.prefs.getInt("hue", 0), accent, dark()); Window w = getWindow(); w.setStatusBarColor(look.surface); w.setNavigationBarColor(look.surface); w.setBackgroundDrawable(new ColorDrawable(look.surface));
        int f = View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | (look.dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR); w.getDecorView().setSystemUiVisibility(f);
        box.setTextColor(look.text); box.setHintTextColor(look.faint); mapLook();
    }
    /** Never while a route is up: changing the map's colours can lose the blue line. It catches up when the route is closed. */
    private void mapLook() { if (!ready || look == null || !Map.isEngineCreated() || RoutingController.get().isPlanning() || RoutingController.get().isNavigating()) return; MapLook.show(look.dark); }
    @Override public void onConfigurationChanged(@NonNull Configuration c) { super.onConfigurationChanged(c); theme(); redraw(); }
    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); focused = on; told = null; if (on) { theme(); tell(); } }
    private boolean focused; private String told;
    /** We draw our own soft key labels, so the phone's label bar is asked to stay empty, as in the other T9Tools apps. */
    private void tell() { if (!focused || KeyEvent.keyCodeFromString("KEYCODE_MULTIFUNC_LEFT") <= 0) return; if ("\n\n".equals(told)) return; told = "\n\n"; send(new String[]{"", "", ""}); }
    private void send(String[] w) { try { sendBroadcast(new Intent("android.intent.action.CHANGE_NAV_BAR").putExtra("left", w[0]).putExtra("center", w[1]).putExtra("right", w[2]).putExtra("from_package", getPackageName())); } catch (SecurityException e) { /* not a phone that listens */ } }
    boolean open(Intent i) { try { startActivity(i); return true; } catch (RuntimeException e) { say("No app on this phone can open that"); return false; } }

    // ---- Keys
    private long okAt, taughtAt;
    private void ok() { long t = SystemClock.uptimeMillis(); if (t - okAt < 200 || !top().typing()) return; okAt = t; top().key(Page.OK); }
    private final Runnable menuAlone = () -> { int k = keys.waited(SystemClock.uptimeMillis()); if (k >= 0) top().key(Page.SOFT + k); };
    private boolean softKey(int c, KeyEvent e) {
        boolean press = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0; long t = SystemClock.uptimeMillis();
        if (top() instanceof Pages.Teach && SoftKeys.teachable(c)) { if (press && t - taughtAt > 400) { taughtAt = t; ((Pages.Teach) top()).teach(c); } return true; }
        String n = KeyEvent.keyCodeToString(c); if (!keys.mine(c, n)) return false; if (press && t - taughtAt < 400) return true;
        if (press) { int k = keys.press(c, n, t); if (k >= 0) top().key(Page.SOFT + k); else if (k == SoftKeys.WAIT) later.postDelayed(menuAlone, 200); }
        return true;
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(), k = name(c); boolean down = e.getAction() == KeyEvent.ACTION_DOWN, first = e.getRepeatCount() == 0;
        if (softKey(c, e)) return true;
        if (top().typing()) {
            if (k == Page.OK) { if (down && first) ok(); return true; } if (k == Page.UP || k == Page.DOWN) { if (down) top().key(k); return true; }
            if (k == Page.BACK) { if (down) { Editable t = box.getText(); if (t.length() > 0) { t.delete(t.length() - 1, t.length()); ime().restartInput(box); } else if (first) top().key(k); } return true; }
            return super.dispatchKeyEvent(e);
        }
        boolean arrow = k >= Page.UP && k <= Page.RIGHT;
        if (arrow && top() instanceof Pages.Map || arrow && top() instanceof Pages.Nav) { pan(k, down, first); return true; }
        if (k < 0) return super.dispatchKeyEvent(e); if (down && SystemClock.uptimeMillis() - closedAt < 250 && k == Page.OK) return true;
        if (down && (first || arrow || (k == Page.STAR || k == Page.POUND) && e.getRepeatCount() % 4 == 0)) top().key(k); return true;
    }
    private static int name(int c) {
        if (c >= KeyEvent.KEYCODE_0 && c <= KeyEvent.KEYCODE_9) return c - KeyEvent.KEYCODE_0;
        switch (c) {
            case KeyEvent.KEYCODE_DPAD_UP: return Page.UP; case KeyEvent.KEYCODE_DPAD_DOWN: return Page.DOWN; case KeyEvent.KEYCODE_DPAD_LEFT: return Page.LEFT; case KeyEvent.KEYCODE_DPAD_RIGHT: return Page.RIGHT;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: return Page.OK; case KeyEvent.KEYCODE_BACK: return Page.BACK; case KeyEvent.KEYCODE_STAR: return Page.STAR; case KeyEvent.KEYCODE_POUND: return Page.POUND; default: return -1;
        }
    }
    // ---- Moving the map: a tap moves it a little, holding the key glides and speeds up. Two arrows at once go diagonally.
    private final boolean[] held = new boolean[4]; private boolean gliding; private long last, since; private float leftX, leftY; boolean moved;
    private void pan(int k, boolean down, boolean first) {
        if (!drawn) return; int i = k - Page.UP; if (down && first) { held[i] = true; moved = true; float s = 26 * view.g.k; if (i < 2) leftY = i == 0 ? -s : s; else leftX = i == 2 ? -s : s; if (!gliding) { gliding = true; last = since = System.nanoTime(); Choreographer.getInstance().postFrameCallback(frame); } } else if (!down) held[i] = false;
    }
    private final Choreographer.FrameCallback frame = new Choreographer.FrameCallback() { @Override public void doFrame(long t) {
        if (!gliding) return; float dt = Math.min(.05f, Math.max(0, (t - last) / 1e9f)); last = t; float speed = (150 + 330 * Math.min(1, (t - since) / 1.1e9f)) * view.g.k * dt;
        float x = held[2] == held[3] ? 0 : held[2] ? -speed : speed, y = held[0] == held[1] ? 0 : held[0] ? -speed : speed;
        if (x == 0 && leftX != 0) x = Math.copySign(Math.min(Math.abs(leftX), speed * 1.6f), leftX); if (y == 0 && leftY != 0) y = Math.copySign(Math.min(Math.abs(leftY), speed * 1.6f), leftY);
        leftX = Math.abs(leftX) <= Math.abs(x) || leftX * x < 0 ? 0 : leftX - x; leftY = Math.abs(leftY) <= Math.abs(y) || leftY * y < 0 ? 0 : leftY - y;
        if (x == 0 && y == 0 && leftX == 0 && leftY == 0) { gliding = false; redraw(); return; }
        Map.onScroll(x, y); Choreographer.getInstance().postFrameCallback(this);
    } };
    void stopPan() { gliding = false; leftX = leftY = 0; java.util.Arrays.fill(held, false); }
    int midX() { return view.getWidth() / 2; } int midY() { Page p = top(); return Math.round((p.top() + view.g.H - G.BAR - p.bottom()) / 2 * view.g.k); }

    // ---- The text box, only connected to the keyboard while someone is typing
    private long closedAt; private InputMethodManager ime() { return (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); }
    private void useKeyboard(boolean on) { int f = WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM; if (on) getWindow().clearFlags(f); else getWindow().addFlags(f); }
    private final Runnable showIme = () -> { if (top().typing() && box.hasFocus()) ime().showSoftInput(box, 0); };
    void setBox(String s) { quiet = true; box.setText(s); box.setSelection(box.length()); quiet = false; }
    private void openBox() { setBox(top() instanceof Pages.Search ? ((Pages.Search) top()).query : ""); box.setHint("Place, address or shop"); view.place(); box.setVisibility(View.VISIBLE); later.postDelayed(this::keyboard, 120); }
    private void keyboard() { if (!top().typing()) return; useKeyboard(true); box.setFocusable(true); box.setFocusableInTouchMode(true); box.requestFocus(); box.post(showIme); box.postDelayed(showIme, 200); }
    private void closeBox() { closedAt = SystemClock.uptimeMillis(); ime().hideSoftInputFromWindow(box.getWindowToken(), 0); view.requestFocus(); box.setFocusable(false); box.setVisibility(View.GONE); useKeyboard(false); }

    // ---- Drawing
    final class Screen extends View {
        final G g; private int tall;
        Screen(Context x) { super(x); g = new G(x); setFocusable(true); setFocusableInTouchMode(true); setDefaultFocusHighlightEnabled(false); }
        @Override protected void onSizeChanged(int w, int h, int b, int a) { tall = w == b ? Math.max(tall, h) : h; g.k = Math.min(w / 240f, tall / 290f); g.H = h / g.k; post(() -> { place(); area(); }); }
        @Override protected void onDraw(Canvas c) { if (look == null) return; g.c = c; g.look = look; g.H = getHeight() / g.k; c.save(); c.scale(g.k, g.k); Page p = top(); p.draw(g); g.bar(p.soft()); c.restore(); }
        void place() { FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) box.getLayoutParams(); float k = g.k; p.leftMargin = Math.round(38 * k); p.topMargin = Math.round(6 * k); p.width = Math.round(186 * k); p.height = Math.round(32 * k); box.setLayoutParams(p); box.setTextSize(TypedValue.COMPLEX_UNIT_PX, 16.5f * k); }
    }
}
