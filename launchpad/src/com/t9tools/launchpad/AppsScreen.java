package com.t9tools.launchpad;

import android.content.Intent;
import android.net.Uri;
import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Every app, A to Z, as a list or as pages of icons ({@link AppsLook}). Typing on the keypad narrows it T9-style. */
final class AppsScreen extends ListScreen {
    private final Consumer<Slot> pick;     // null: open apps
    private String digits = "";
    boolean onlyHidden;
    private Store.Folder folder;           // set while ticking apps for a folder
    private Runnable done;

    AppsScreen(HomeActivity a) { this(a, "All Apps", null); }
    AppsScreen(HomeActivity a, String title, Consumer<Slot> pick) {
        super(a, title, null);
        this.pick = pick;
        okLabel = pick == null ? "Open" : "Choose";
        refresh();
    }

    /** Ticks apps in and out of a folder until Done. */
    static AppsScreen forFolder(HomeActivity a, Store.Folder f, Runnable done) {
        AppsScreen s = new AppsScreen(a, "Add to " + f.name, null);
        s.folder = f;
        s.done = done;
        s.okLabel = "Add";
        s.refresh();
        return s;
    }

    @Override void fill() {
        if (digits == null) return;                // called by the parent constructor
        scale = AppsLook.scale(a.store);
        Set<String> hidden = a.store.hidden();
        List<Apps.App> later = new ArrayList<>();
        boolean own = pick == null && folder == null && !onlyHidden;      // the launcher's settings are listed as if they were an app
        String ownName = Actions.ALL.get("launchpad").name;
        int ownScore = own ? T9.score(ownName, digits) : 0;
        for (Apps.App x : a.apps.all()) {
            if (ownScore > 0 && x.label.compareToIgnoreCase(ownName) > 0) { settings(ownName); ownScore = 0; }
            if (onlyHidden != hidden.contains(x.component) && pick == null) continue;
            int score = T9.scorePlain(x.plain, digits);
            if (score == 3 || digits.isEmpty()) row(x); else if (score > 0) later.add(x);
        }
        if (ownScore > 0) settings(ownName);
        for (Apps.App x : later) row(x);
        empty = digits.isEmpty() ? (onlyHidden ? "No hidden apps" : "No apps") : "No app matches " + digits;
        hint = digits.isEmpty() ? "Type to search" : "Search: " + digits + "   (Back deletes)";
    }
    private void settings(String name) { add(name, () -> a.actions.run(Slot.action("launchpad"))).icon(R.drawable.ic_home).tag("launchpad"); }
    private void row(Apps.App x) {
        if (folder != null) {
            boolean in = folder.items.contains(x.slot());
            add(x.label, () -> {
                if (!folder.items.remove(x.slot())) folder.items.add(x.slot());
                a.store.save(folder);
                refresh();
            }).icon(x.icon()).tag(x.component).ticked = in;
            return;
        }
        int n = a.badge(x.slot());
        add(x.label, () -> { if (pick != null) pick.accept(x.slot()); else a.actions.run(x.slot()); })
            .icon(x.icon()).tag(x.component).badge = n;
    }

    // --- as icons. The rows stay what they are, so searching and options work the same in both.
    private int shownPage;
    /** All Apps itself, rather than a list to choose from. */
    boolean main() { return pick == null && folder == null && !onlyHidden; }
    /** Only where apps are opened: ticking and choosing are done from the list. */
    boolean grid() { return main() && AppsLook.grid(a.store); }
    @Override void draw(Ui ui, float top, float bottom) {
        if (rows.isEmpty() || !grid()) { super.draw(ui, top, bottom); return; }
        int per = AppsLook.cols(a.store) * AppsLook.lines(a.store), pages = (rows.size() + per - 1) / per;
        float y = ui.title(title, pages > 1 ? (sel / per + 1) + "/" + pages : a.time(), top, bottom), h = ui.lineH(11) + ui.px(4);
        if (ui.t.pc) bottom -= ui.px(2);
        ui.hint(hint, bottom - h, h);
        drawGrid(ui, y + ui.px(2), bottom - h - ui.px(1));
    }
    void drawGrid(Ui ui, float y, float bottom) {
        int cols = AppsLook.cols(a.store), lines = AppsLook.lines(a.store), per = cols * lines, page = Math.max(0, sel) / per;
        if (page != shownPage) { shownPage = page; Modern.settle(this); }
        ui.page = this;
        Slot[] s = new Slot[per];
        for (int i = 0; i < per && page * per + i < rows.size(); i++) s[i] = slot(rows.get(page * per + i));
        Grid.draw(a, ui, s, cols, lines, AppsLook.text(a.store), AppsLook.icon(a.store), sel < 0 ? -1 : sel % per, Grid.NO_ADD, false, 3, y, bottom);
    }
    private static Slot slot(Row r) { return "launchpad".equals(r.tag) ? Slot.action("launchpad") : Slot.app((String) r.tag); }

    @Override boolean key(int code) {
        int d = pad(code);
        if (d >= 0 && d <= 9) { search(digits + d); return true; }
        if (code == KeyEvent.KEYCODE_BACK && !digits.isEmpty()) { search(digits.substring(0, digits.length() - 1)); return true; }
        if (Grid.isArrow(code) && grid()) { if (!rows.isEmpty()) sel = FolderScreen.gridStep(sel, code, rows.size(), AppsLook.cols(a.store)); return true; }
        if (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) {   // a page at a time
            if (!rows.isEmpty()) sel = Math.max(0, Math.min(rows.size() - 1, sel + (code == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 1) * Math.max(1, seen - 1)));
            return true;
        }
        if (code == KeyEvent.KEYCODE_BACK && done != null) { done.run(); return true; }
        return super.key(code);
    }
    private void search(String s) {
        digits = s;
        for (Row r : rows) r.tag = null;           // jump to the best match instead of keeping the selection
        sel = 0;
        refresh();
    }

    @Override boolean holds(int code) { return code == KeyEvent.KEYCODE_DPAD_CENTER && pick == null && folder == null; }
    @Override void held(int code) { options(); }
    @Override String softLabel(int slot) {
        if (folder != null) return slot == SoftKeys.RIGHT ? "Done" : slot == SoftKeys.LEFT || current() == null ? "" : current().ticked ? "Remove" : "Add";
        if (slot == SoftKeys.RIGHT) return main() ? grid() ? "List" : "Grid" : "";
        return slot == SoftKeys.LEFT && pick == null && !rows.isEmpty() ? "Options" : super.softLabel(slot);
    }
    @Override void soft(int slot) {
        if (slot == SoftKeys.LEFT) options();
        else if (slot == SoftKeys.RIGHT) {
            if (done != null) done.run();
            else if (main()) { a.store.put("appsview", grid() ? "list" : "grid"); refresh(); }
        }
        else super.soft(slot);
    }

    private void options() {
        if (pick != null || folder != null || current() == null) return;
        if ("launchpad".equals(current().tag)) { current().ok.run(); return; }
        Apps.App x = a.apps.find((String) current().tag);
        if (x == null) return;
        a.push(new ListScreen(a, x.label, l -> {
            l.add("Put on home screen", () -> a.push(SettingsScreens.tilePicker(a, x.slot(), () -> a.popTo(this)))).icon(R.drawable.ic_home);
            l.add("Set as quick launch", () -> a.push(SettingsScreens.keyPicker(a, k -> {
                a.store.key(k, x.slot()); a.toast("Hold " + padName(k) + " to open " + x.label); a.popTo(this); }))).icon(R.drawable.ic_dialpad);
            l.add("Add to folder", () -> a.push(folderPicker(x))).icon(R.drawable.ic_folder);
            boolean h = a.store.hidden().contains(x.component);
            l.add(h ? "Show in All Apps" : "Hide from All Apps", () -> { a.store.hide(x.component, !h); a.popTo(this); }).icon(R.drawable.ic_clear);
            l.add("App info", () -> a.appInfo(x.pkg())).icon(R.drawable.ic_info);
            l.add("Uninstall", () -> a.actions.start(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", x.pkg(), null)))).icon(R.drawable.ic_delete);
            l.header("All Apps");
            l.add("View and size", () -> { a.popTo(this); a.push(new AppsLook(a)); }).icon(R.drawable.ic_text_fields).value(AppsLook.name(a.store));
        }));
    }
    private Screen folderPicker(Apps.App x) {
        return new ListScreen(a, "Which folder?", l -> {
            for (Store.Folder f : a.store.folders()) l.add(f.name, () -> {
                if (!f.items.contains(x.slot())) f.items.add(x.slot());
                a.store.save(f); a.toast("Added to " + f.name); a.popTo(this);
            }).icon(R.drawable.ic_folder);
            l.empty = "No folders yet. Hold OK on a home screen tile to make one.";
        });
    }
}
