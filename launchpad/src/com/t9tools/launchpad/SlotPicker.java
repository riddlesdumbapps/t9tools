package com.t9tools.launchpad;

import java.util.Map;
import java.util.function.Consumer;

/** Chooses what goes on a tile, a key, a softkey or in a folder. */
final class SlotPicker extends ListScreen {
    private final Consumer<Slot> done;
    private boolean inFolder, softkey;
    private String clearLabel;

    SlotPicker(HomeActivity a, String title, Consumer<Slot> done) {
        super(a, title, null);
        this.done = done;
        refresh();
    }
    SlotPicker forFolder() { inFolder = true; refresh(); return this; }
    /** Puts the launcher's own pages first, since that is what softkeys are mostly for. */
    SlotPicker forSoftkey() { softkey = true; refresh(); return this; }
    /** Adds a row that reports null. */
    SlotPicker clearable(String label) { clearLabel = label; refresh(); return this; }

    @Override void fill() {
        if (done == null) return;
        if (softkey) for (String id : new String[] { "apps", "notes", "launchpad" }) row(id);
        add(softkey ? "Open one app" : "App", () -> a.push(new AppsScreen(a, "Choose an app", done))).icon(R.drawable.ic_android);
        if (!inFolder) add("Folder", () -> a.push(folders())).icon(R.drawable.ic_folder);
        if (!softkey && !inFolder) row("apps");
        add(softkey ? "More actions" : "Action", () -> a.push(actions())).icon(R.drawable.ic_tune).sub("Flashlight, ringer, Wi-Fi, music...");
        add("Call a contact", () -> a.pickContact((name, number) -> done.accept(new Slot(Slot.CALL, number, name)))).icon(R.drawable.ic_person);
        add("Call a number", () -> number(Slot.CALL)).icon(R.drawable.ic_phone);
        add("Text a contact", () -> a.pickContact((name, number) -> done.accept(new Slot(Slot.SMS, number, name)))).icon(R.drawable.ic_message);
        if (clearLabel != null) add(clearLabel, () -> done.accept(null)).icon(R.drawable.ic_clear);
    }
    private void row(String action) {
        Actions.Def d = Actions.ALL.get(action);
        add(d.name, () -> done.accept(Slot.action(action))).icon(d.icon);
    }
    private void number(String type) {
        a.ask("Phone number", "", true, n -> a.askOptional("Name (optional)", name -> done.accept(new Slot(type, n, name))));
    }
    private Screen actions() {
        return new ListScreen(a, "Choose an action", l -> {
            for (Map.Entry<String, Actions.Def> e : Actions.ALL.entrySet())
                if (!inFolder || !e.getKey().equals("nothing"))
                    l.add(e.getValue().name, () -> done.accept(Slot.action(e.getKey()))).icon(e.getValue().icon);
        });
    }
    private Screen folders() {
        return new ListScreen(a, "Choose a folder", l -> {
            l.add("New folder", () -> a.ask("Folder name", "", false, name -> done.accept(Slot.folder(a.store.newFolder(name).id)))).icon(R.drawable.ic_add);
            for (Store.Folder f : a.store.folders()) l.add(f.name, () -> done.accept(Slot.folder(f.id))).icon(R.drawable.ic_folder);
        });
    }
}
