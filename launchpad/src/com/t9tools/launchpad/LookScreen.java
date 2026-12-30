package com.t9tools.launchpad;

/** Sets how a page looks, with the real thing in view under the controls. */
abstract class LookScreen extends ListScreen {
    static final String[] SIZES = { "small", "medium", "large", "huge" }, NAMES = { "Small", "Medium", "Large", "Extra large" };
    /** How much larger lists are drawn in each size. */
    static final float[] SCALE = { 1, 1.25f, 1.5f, 1.9f };
    static int at(String size) { return Math.max(0, java.util.Arrays.asList(SIZES).indexOf(size)); }

    LookScreen(HomeActivity a, String title) {
        super(a, title, null);
        hint = "Left and right to change";
        okLabel = "Change";
    }
    /** Draws the page from y. What is below stop is cut off; full is where it would end on its own page. */
    abstract void preview(Ui ui, float y, float stop, float full);

    /** A row that goes through its values with left and right, or with OK. */
    void turn(String label, String now, java.util.function.IntConsumer set) {
        Row r = add(label, () -> { set.accept(1); a.reload(); }).value("\u2039 " + now + " \u203A");
        r.adjust = d -> { set.accept(d); a.reload(); };
    }
    /** How see-through the frosted glass is, for quick settings and folders alike. */
    void opacity() { int g = Frost.glass(a.store); turn("Glass opacity", g + "%", d -> a.store.put("frost", String.valueOf(Math.max(0, Math.min(100, g + 10 * d))))); }
    /** How blurred the home screen behind the frosted glass is. */
    void blur() {
        if (!Paper.mode(a, a.store).equals(Paper.PHONE)) {
            int b = Frost.blur(a.store);
            turn("Glass blur", b + "%", d -> a.store.put("frostblur", String.valueOf(Math.max(0, Math.min(100, b + 10 * d)))));
        } else if (Paper.phoneBlurs(a)) add("Glass blur", () -> a.push(new GlassScreen(a))).value(Paper.blur(a.store) + "% \u203A").sub("The same as the wallpaper's");
        else add("Glass blur", () -> a.push(SettingsScreens.paper(a))).value("Off \u203A").sub("Not with the phone's own wallpaper");      // an app can't read that picture
    }
    void sizes(int now, String key) { turn("Size", NAMES[now], d -> a.store.put(key, SIZES[(now + d + SIZES.length) % SIZES.length])); }

    @Override void draw(Ui ui, float top, float bottom) {
        super.draw(ui, top, bottom);
        float side = ui.px(ui.t.pc ? 2 : 0), y = end + ui.px(2), stop = bottom - side - ui.lineH(11) - ui.px(4);
        ui.c.save();
        ui.c.clipRect(side, y, ui.w - side, stop);
        preview(ui, y, stop, y + stop - begin);
        ui.c.restore();
    }
}
