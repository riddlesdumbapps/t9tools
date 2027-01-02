package com.t9tools.atlas;

import app.organicmaps.sdk.MapAppearance;
import app.organicmaps.sdk.util.Config;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** The map's own colours. "Modern" and its night version are in the APK where the engine looks for them; the other looks are copied
 *  to files/styles, which the engine reads first. They are made by looks/looks.py and looks/icons.py. */
final class MapLook {
    static final String[] NAMES = {"Modern", "Bright", "High contrast", "Paper atlas"};
    private static final String[] IDS = {"", "bright", "contrast", "paper"};
    private static final String[] FILES = {"drules_proto_default_light.bin", "symbols/hdpi/light/symbols.png", "symbols/xhdpi/light/symbols.png"};
    private static boolean stale;     // the files have changed since the engine last read them

    static int chosen() { int i = App.me.prefs.getInt("map", 0); return i < 0 || i >= IDS.length ? 0 : i; }
    /** Puts the chosen look in place. Called once the engine knows its folder, and after a change. */
    static void prepare() {
        File dir = new File(Config.getStoragePath(), "styles");
        String want = IDS[chosen()] + " " + BuildConfig.VERSION_CODE; if (want.equals(App.me.prefs.getString("mapReady", ""))) return;
        clear(dir); stale = true;
        if (chosen() > 0) try { for (String f : FILES) copy("looks/" + IDS[chosen()] + "/" + f, new File(dir, f)); } catch (IOException e) { clear(dir); App.me.prefs.edit().putInt("map", 0).remove("mapReady").apply(); return; }
        App.me.prefs.edit().putString("mapReady", want).apply();
    }
    /** Loads the right colours. The engine only looks at the files again when it goes from light to dark or back. */
    static void show(boolean dark) {
        MapAppearance m = dark ? MapAppearance.Dark : MapAppearance.Light; boolean same = MapAppearance.get() == m;
        if (same && (dark || !stale)) return;
        if (same) MapAppearance.set(MapAppearance.Dark); MapAppearance.set(m); if (!dark) stale = false;
    }
    private static void copy(String from, File to) throws IOException {
        File d = to.getParentFile(); if (d == null || !d.isDirectory() && !d.mkdirs()) throw new IOException("no folder");
        try (InputStream i = App.me.getAssets().open(from); FileOutputStream o = new FileOutputStream(to)) { byte[] b = new byte[65536]; for (int n; (n = i.read(b)) > 0; ) o.write(b, 0, n); }
    }
    private static void clear(File f) { File[] l = f.listFiles(); if (l != null) for (File x : l) clear(x); f.delete(); }
    private MapLook() { }
}
