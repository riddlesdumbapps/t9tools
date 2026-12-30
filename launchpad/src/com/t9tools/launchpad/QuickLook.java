package com.t9tools.launchpad;

/** Sets how quick settings look: tiles as in Android's own panel or a list, each in four sizes, and the frosted glass behind them. */
final class QuickLook extends LookScreen {
    /** Modern starts with tiles and the other themes with a list, and each keeps its own choice. */
    private static String key(HomeActivity a) { return a.ui.t.m != null ? "modquick" : "quickview"; }
    static boolean tiles(HomeActivity a) { return a.store.get(key(a), a.ui.t.m != null ? "tiles" : "list").equals("tiles"); }
    static int tileSize(Store s) { return at(s.get("quicktiles", "medium")); }
    private static int listSize(Store s) { return at(s.get("quicktext", "medium")); }
    static float scale(Store s) { return SCALE[listSize(s)]; }

    private final QuickScreen shown;
    QuickLook(HomeActivity a) {
        super(a, "Quick settings");
        shown = new QuickScreen(a);
        refresh();
    }

    @Override void fill() {
        boolean tiles = tiles(a), glass = Frost.wanted(a.store);
        turn("View", tiles ? "Tiles" : "List", d -> a.store.put(key(a), tiles ? "list" : "tiles"));
        if (tiles) sizes(tileSize(a.store), "quicktiles"); else sizes(listSize(a.store), "quicktext");
        if (a.ui.t.m != null) turn("Frosted glass", glass ? "On" : "Off", d -> a.store.put("quickglass", glass ? "off" : "on"));
        if (Frost.on(a)) { opacity(); blur(); }
        header("Preview");
        if (shown == null) return;                 // called by the parent constructor
        shown.refresh();
        shown.sel = -1;
    }
    @Override boolean overPaper() { return Frost.on(a); }
    @Override void draw(Ui ui, float top, float bottom) {
        Frost.begin(a, ui, top, bottom);
        super.draw(ui, top, bottom);
        ui.frost = false;
    }
    @Override void preview(Ui ui, float y, float stop, float full) {
        if (tiles(a)) shown.drawTiles(ui, y, stop); else shown.drawRows(ui, y, stop);
    }
}
