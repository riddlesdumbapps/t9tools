package com.t9tools.launchpad;

/** Sets the frosted glass of quick settings and folders, on a page of that glass with an open folder as the example. */
final class FrostLook extends LookScreen {
    FrostLook(HomeActivity a) { super(a, "Frosted glass"); Frost.forget(); refresh(); }

    @Override void fill() {
        boolean quick = Frost.wanted(a.store), folders = a.store.get("folderglass", "on").equals("on");
        opacity();
        blur();
        turn("Quick settings", quick ? "On" : "Off", d -> a.store.put("quickglass", quick ? "off" : "on"));
        turn("Folders", folders ? "On" : "Off", d -> a.store.put("folderglass", folders ? "off" : "on"));
        header("Preview");
    }
    @Override boolean overPaper() { return true; }
    @Override void draw(Ui ui, float top, float bottom) {
        Frost.start(a, ui, top, bottom);
        super.draw(ui, top, bottom);
        ui.frost = false;
    }
    @Override void preview(Ui ui, float y, float stop, float full) {
        Slot[] s = new Slot[9];
        for (int i = 0; i < 9; i++) s[i] = a.store.tile(i);
        ui.page = this;
        ui.over = new int[] { Frost.ink, Frost.ink, Frost.ink };
        ui.halo = Frost.glow;
        Grid.draw(a, ui, s, 3, 3, 12, 1, -1, Grid.NO_ADD, false, 3, y, full);
        ui.over = null;
        ui.halo = 0;
    }
}
