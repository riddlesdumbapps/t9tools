package com.t9tools.launchpad;

import android.graphics.RectF;
import android.view.KeyEvent;
import java.util.Collections;

/**
 * A folder, as pages of 3x3 icons or as a list, always ending in an Add place. The view is remembered per folder.
 * It opens in the place of the home screen's tiles; the clock and all else above them stays in view.
 */
final class FolderScreen extends Screen {
    final String id;
    private Store.Folder f;
    private int sel;
    private boolean moving;
    private int shownPage;
    final ListScreen list;

    FolderScreen(HomeActivity a, String id) {
        super(a);
        this.id = id;
        Frost.forget();
        f = a.store.folder(id);
        list = new ListScreen(a, "", l -> {
            for (int i = 0; i < f.items.size(); i++) {
                Slot s = f.items.get(i);
                String n = a.actions.name(s);
                int b = a.badge(s);
                l.add(n == null ? "Missing" : n, null).icon(a.actions.icon(s)).badge = b;
            }
            l.add("Add", null).icon(R.drawable.ic_add);
        });
    }

    @Override void refresh() {
        Store.Folder x = a.store.folder(id);
        if (x == null) return;
        f = x;
        sel = Math.max(0, Math.min(sel, f.items.size()));
        list.refresh();
        list.sel = sel;
    }

    @Override boolean overPaper() { return true; }
    /** While {@link Frost#bare}, only the folder itself, without what is behind and around it. */
    @Override void draw(Ui ui, float top, float bottom) {
        HomeScreen home = (HomeScreen) a.stack.get(0);
        boolean bare = Frost.bare, glass = Frost.folders(a);
        if (!bare) home.above(ui, top, bottom);
        RectF r = home.place(ui);
        ui.c.save();
        if (ui.t.m != null && !bare) { ui.c.save(); ui.c.clipPath(Modern.sheet(ui, r)); }
        if (glass) Frost.start(a, ui, top, bottom); else if (ui.t.m != null && !bare) ui.box(r.left, r.top, r.width(), r.height(), ui.t.bg);
        if (ui.t.m != null && !bare) { ui.c.restore(); edge(ui, r); }
        int wide = ui.w;
        ui.c.translate(r.left, r.top);             // from here on the folder is all there is
        ui.w = (int) r.width();
        page(ui, r.height());
        ui.w = wide;
        ui.c.restore();
        ui.frost = false;
    }
    /** Modern: the rim of the sheet. */
    void edge(Ui ui, RectF r) {
        if (Frost.folders(a)) Paper.rim(ui, Frost.glass(a.store), r.left, r.top, r.width(), r.height());
        else Modern.ring(ui, r.left, r.top, r.width(), r.height(), ui.px(Modern.SHEET), ui.px(1), ui.t.m.faint);
    }
    private void page(Ui ui, float bottom) {
        Theme t = ui.t;
        int pages = f.list ? 1 : f.items.size() / 9 + 1, page = sel / 9;
        String at = pages > 1 ? (page + 1) + "/" + pages : "";
        float y;
        if (t.pc) {
            y = OldPc.window(ui, new RectF(0, 0, ui.w, bottom), f.name, at, 14);
            if (bottom > ui.px(230)) y = OldPc.address(ui, y, "Desktop\\" + f.name);      // not where it would make the icons small
            bottom -= ui.px(2);
        } else y = ui.name(f.name, at);
        if (f.list) { list.drawRows(ui, y + ui.px(2), bottom - ui.px(t.m != null ? 4 : 0)); return; }
        if (page != shownPage) { shownPage = page; Modern.settle(this); }
        ui.page = this;
        Slot[] s = new Slot[9];
        for (int i = 0; i < 9 && page * 9 + i < f.items.size(); i++) s[i] = f.items.get(page * 9 + i);
        if (ui.frost) { ui.over = new int[] { Frost.ink, Frost.ink, Frost.ink }; ui.halo = Frost.glow; }
        Grid.draw(a, ui, s, sel % 9, page == f.items.size() / 9 && !moving ? f.items.size() % 9 : -1, moving, t.pixel ? 0 : t.m != null ? 2 : t.pc ? 1 : 3, y + ui.px(t.m != null ? 0 : 2), bottom - ui.px(t.m != null ? 2 : 1));
        ui.over = null;
        ui.halo = 0;
    }

    @Override boolean holds(int code) { return !moving && (pad(code) >= 0 || code == KeyEvent.KEYCODE_DPAD_CENTER); }
    @Override void held(int code) { if (code == KeyEvent.KEYCODE_DPAD_CENTER) a.push(options()); else a.quickLaunch(pad(code)); }

    @Override boolean key(int code) {
        int n = f.items.size();
        if (code == KeyEvent.KEYCODE_BACK) { if (moving) moving = false; else a.pop(); return true; }
        if (code == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (moving) moving = false;
            else if (sel == n) add();
            else a.actions.run(f.items.get(sel));
            return true;
        }
        if (Grid.isArrow(code)) {
            int places = moving ? n : n + 1;       // the Add place can be reached but not moved past
            int to = f.list ? listStep(code, places) : gridStep(sel, code, places);
            if (moving && to != sel) { f.items.add(to, f.items.remove(sel)); a.store.save(f); list.refresh(); }
            sel = to;
            list.sel = sel;
            return true;
        }
        int k = pad(code);
        if (k >= 1 && k <= 9) {                    // 1-9 match the places on the visible page
            int i = f.list ? k - 1 : sel / 9 * 9 + k - 1;
            if (i < n) { sel = i; list.sel = i; a.actions.run(f.items.get(i)); }
        }
        return true;
    }
    private int listStep(int code, int n) {
        return code == KeyEvent.KEYCODE_DPAD_UP ? (sel + n - 1) % n : code == KeyEvent.KEYCODE_DPAD_DOWN ? (sel + 1) % n : sel;
    }
    /** Left and right run through every item and page; up and down stay in the column. */
    static int gridStep(int sel, int code, int n) { return gridStep(sel, code, n, 3); }
    static int gridStep(int sel, int code, int n, int cols) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return (sel + n - 1) % n;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return (sel + 1) % n;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (sel >= cols) return sel - cols;
                int last = (n - 1) / cols * cols + sel;  // same column, last row that has it
                return last < n ? last : Math.max(sel, last - cols);
            default:
                if (sel + cols < n) return sel + cols;
                return sel / cols < (n - 1) / cols ? n - 1 : sel % cols;
        }
    }

    private void add() {
        a.push(new ListScreen(a, "Add to " + f.name, l -> {
            l.add("Apps", () -> a.push(AppsScreen.forFolder(a, f, () -> a.popTo(this)))).icon(R.drawable.ic_apps).sub("Tick as many as you like");
            l.add("Something else", () -> a.push(new SlotPicker(a, "Add to " + f.name, s -> {
                if (s != null && !f.items.contains(s)) { f.items.add(s); a.store.save(f); }
                a.popTo(this);
            }).forFolder())).icon(R.drawable.ic_tune).sub("Flashlight, a contact to call...");
        }));
    }

    Screen options() {
        return new ListScreen(a, f.name, l -> {
            l.add("Add apps", () -> { a.pop(); add(); }).icon(R.drawable.ic_add);
            l.add(f.list ? "Show as icons" : "Show as list", () -> { a.pop(); toggle(); }).icon(R.drawable.ic_apps);
            if (sel < f.items.size()) {
                String n = a.actions.name(f.items.get(sel));
                if (n == null) n = "missing app";
                l.add("Move " + n, () -> { a.pop(); moving = true; }).icon(R.drawable.ic_open_in_new).sub("Use the arrows, then OK");
                l.add("Remove " + n, () -> { f.items.remove(sel); a.store.save(f); a.pop(); }).icon(R.drawable.ic_clear);
                l.add("Sort A to Z", () -> {
                    Collections.sort(f.items, (x, y) -> String.valueOf(a.actions.name(x)).compareToIgnoreCase(String.valueOf(a.actions.name(y))));
                    a.store.save(f); a.pop();
                }).icon(R.drawable.ic_arrow_downward);
            }
            l.add("Rename folder", () -> a.ask("Folder name", f.name, false, s -> { f.name = s; a.store.save(f); a.popTo(this); })).icon(R.drawable.ic_edit);
            l.add("Delete folder", () -> a.confirm("Delete " + f.name + "?", "The apps in it stay on the phone.", "Delete", () -> {
                a.store.deleteFolder(id);
                a.popTo(this);
                a.pop();
            })).icon(R.drawable.ic_delete);
        });
    }
    private void toggle() { f.list = !f.list; a.store.save(f); list.refresh(); list.sel = sel; }

    @Override String softLabel(int slot) {
        if (moving) return slot == SoftKeys.CENTER ? "Done" : "";
        return slot == SoftKeys.LEFT ? (f.list ? "Icons" : "List") : slot == SoftKeys.RIGHT ? "Options" : sel == f.items.size() ? "Add" : "Open";
    }
    @Override void soft(int slot) {
        if (slot == SoftKeys.CENTER) { a.ok(); return; }
        if (moving) return;
        if (slot == SoftKeys.LEFT) toggle(); else a.push(options());
    }
    @Override String spoken() { return sel == f.items.size() ? "Add to " + f.name : String.valueOf(a.actions.name(f.items.get(sel))); }
}
