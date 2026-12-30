package com.t9tools.launchpad;

import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/** Chooses what the quick settings page shows and in which order. Shown items come first, then the hidden ones. */
final class QuickEditScreen extends ListScreen {
    private boolean moving;
    QuickEditScreen(HomeActivity a) { super(a, "Edit quick settings", null); }

    @Override void fill() {
        List<String> shown = a.store.quick();
        for (String id : shown) item(id, true);
        for (String id : Store.QUICK) if (!shown.contains(id)) item(id, false);
        add("Add app or action", () -> a.push(new SlotPicker(a, "Add to quick settings", s -> {
            List<String> l = a.store.quick();
            if (s != null && !l.contains(s.toString())) { l.add(s.toString()); a.store.quick(l); }
            a.popTo(this);
        }))).icon(R.drawable.ic_add).tag("+add");
        add("Reset to default", () -> { a.store.quick(null); sel = 0; for (Row r : rows) r.tag = null; refresh(); a.toast("Quick settings reset"); })
            .icon(R.drawable.ic_history).tag("+reset");
        hint = moving ? "Up and down to move, OK when done" : "OK shows or hides an item";
    }
    private void item(String id, boolean on) {
        Row r = add(QuickScreen.name(a, id), () -> toggle(id)).icon(QuickScreen.icon(a, id)).tag(id);
        r.ticked = on;
    }
    private void toggle(String id) {
        List<String> l = a.store.quick();
        if (!l.remove(id)) l.add(id);
        a.store.quick(l);
        int at = sel;
        for (Row r : rows) r.tag = null;           // stay in this place rather than follow the item
        refresh();
        sel = Math.min(at, rows.size() - 1);
    }
    private boolean canMove() { return current() != null && current().ticked; }

    @Override boolean key(int code) {
        if (!moving) return super.key(code);
        if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_BACK) { moving = false; refresh(); return true; }
        int d = code == KeyEvent.KEYCODE_DPAD_UP ? -1 : code == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        List<String> l = new ArrayList<>(a.store.quick());
        if (d != 0 && sel + d >= 0 && sel + d < l.size()) {
            l.add(sel + d, l.remove(sel));
            a.store.quick(l);
            refresh();                             // the selection follows the item by its tag
        }
        return true;
    }
    @Override String softLabel(int slot) {
        if (moving) return slot == SoftKeys.CENTER ? "Done" : "";
        if (slot == SoftKeys.LEFT) return canMove() ? "Move" : "";
        if (slot == SoftKeys.CENTER && current() != null && !((String) current().tag).startsWith("+")) return current().ticked ? "Hide" : "Show";
        return slot == SoftKeys.RIGHT ? "Done" : super.softLabel(slot);
    }
    @Override void soft(int slot) {
        if (slot == SoftKeys.CENTER) a.ok();
        else if (moving) return;
        else if (slot == SoftKeys.LEFT) { if (canMove()) { moving = true; refresh(); } }
        else a.pop();
    }
}
