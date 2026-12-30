package com.t9tools.launchpad;

/** Sets how All Apps looks: a list or a grid, each in four sizes. */
final class AppsLook extends LookScreen {
    private static final int[] COLS = { 3, 3, 2, 2 }, LINES = { 4, 3, 3, 2 };
    private static final float[] TEXT = { 12, 13.5f, 16, 20 }, ICON = { 1, 1.15f, 1.3f, 1.8f };

    static boolean grid(Store s) { return s.get("appsview", "list").equals("grid"); }
    /** Each view remembers its own size. */
    private static int listSize(Store s) { return at(s.get("appslist", "large")); }
    private static int gridSize(Store s) { return at(s.get("appsgrid", "medium")); }
    static float scale(Store s) { return SCALE[listSize(s)]; }
    static int cols(Store s) { return COLS[gridSize(s)]; }
    static int lines(Store s) { return LINES[gridSize(s)]; }
    static float text(Store s) { return TEXT[gridSize(s)]; }
    static float icon(Store s) { return ICON[gridSize(s)]; }
    static String name(Store s) { return (grid(s) ? "Grid, " + NAMES[gridSize(s)] : "List, " + NAMES[listSize(s)]).toLowerCase(java.util.Locale.ROOT).replaceFirst("[gl]", grid(s) ? "G" : "L"); }

    private final AppsScreen shown;
    AppsLook(HomeActivity a) {
        super(a, "All Apps");
        shown = new AppsScreen(a);
        refresh();
    }

    @Override void fill() {
        boolean grid = grid(a.store);
        turn("View", grid ? "Grid" : "List", d -> a.store.put("appsview", grid ? "list" : "grid"));
        if (grid) sizes(gridSize(a.store), "appsgrid"); else sizes(listSize(a.store), "appslist");
        header("Preview");
        if (shown == null) return;                 // called by the parent constructor
        shown.refresh();
        shown.sel = -1;                            // nothing is highlighted in it
    }
    @Override void preview(Ui ui, float y, float stop, float full) {
        if (grid(a.store)) shown.drawGrid(ui, y, full); else shown.drawRows(ui, y, stop);
    }
}
