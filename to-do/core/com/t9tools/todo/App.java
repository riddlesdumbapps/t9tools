package com.t9tools.todo;

import java.util.*;

/** Every screen, driven by D-pad, OK, Back and the number keys. Text goes through the phone's own keyboard. */
final class App implements Guide.Owner {
    static final String VERSION = "1.7";
    static final int UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, OK = 14, BACK = 15, STAR = 16, POUND = 17;
    static final int LIST = 0, LISTS = 1, SHARE = 2, MENU = 4, EDIT = 5, MOVE = 6, SETTINGS = 7, REMIND = 8, DATE = 9, TIME = 10;
    static final int INK = 0xFF000000, SUB = 0xFF444444, OLD = 0xFF6E6E6E, WHITE = 0xFFFFFFFF, LINE = 0xFFC8C8C8, HAIR = 0xFFE7E7E7,
            BLUE = 0xFF1B64BE, WASH = 0xFFE8F1FD, GREEN = 0xFF0B7A20, AMBER = 0xFFB34700, RED = 0xFFC22727;

    final Guide guide = new Guide(this, "To-Do"); final SoftKeys soft = new SoftKeys();
    final Host host;
    Store s;
    int screen = LIST, row, bar = -1, from;
    float scroll;
    private long lastTick;
    private final List<float[]> taps = new ArrayList<float[]>();

    App(Host h) {
        host = h; String raw = h.load(); s = Store.load(raw); if (raw == null) s.tour = true;
        System.arraycopy(s.keys, 0, soft.learned, 0, 3);
        if (s.lists.isEmpty()) screen = LISTS;
        else cur().tidy();
        if (s.tour) { if (s.soft == 0) guide.setUp(true); else guide.tour(); }
    }
    Store.TodoList cur() { return s.lists.get(s.open); }
    private void saved() { if (!guide.touring()) host.save(s.save()); }
    boolean editing() { return screen == EDIT && !guide.on(); }
    void resume() {
        if (screen == LIST && !s.lists.isEmpty() && dlg == null && !guide.on()) {
            // finished things drop to the bottom when you come back, but the cursor stays on what it was on
            Store.Item at = row < cur().items.size() ? cur().items.get(row) : null;
            cur().tidy(); if (at != null) row = at.done ? 0 : cur().items.indexOf(at);
        }
        host.redraw();
    }
    private void go(int scr) { screen = scr; row = 0; bar = -1; scroll = 0; }
    /** The open list was changed, which also makes it the most recent. */
    private void changed() { s.touch(cur()); saved(); }
    private void allLists() { s.sort(); go(LISTS); row = s.open; }
    private void pin(Store.TodoList l) { l.pinned = !l.pinned; s.sort(); saved(); }
    private void openList(int i) { s.open = i; cur().tidy(); go(LIST); saved(); }

    // ---------------------------------------------------------------- dialogs
    static final int A_NONE = 0, A_DELITEM = 1, A_DELLIST = 2, A_ADDALL = 4, A_RING = 5, A_NOTICES = 6;
    static final class Dialog { String title, body; String[] buttons; int sel, act; boolean care; }
    Dialog dlg;
    private Store.TodoList incoming;
    private Dialog box(int act, String title, String body, String... b) {
        dlg = new Dialog(); dlg.act = act; dlg.title = title; dlg.body = body; dlg.buttons = b; return dlg;
    }
    private void info(String t, String b) { box(A_NONE, t, b, "OK"); }

    private void dialogKey(int k) {
        Dialog d = dlg;
        if (k >= SOFT) { int i = k - SOFT, n = d.buttons.length; if (n == 1 && i != 1) return; if (n == 2 && i != 1) d.sel = i / 2; if (n > 2) d.sel = i; k = OK; }
        if (k == LEFT || k == UP) d.sel = Math.max(0, d.sel - 1);
        else if (k == RIGHT || k == DOWN) d.sel = Math.min(d.buttons.length - 1, d.sel + 1);
        else if (k == BACK) { dlg = null; }
        else if (k == OK) {
            dlg = null;
            if (d.sel == 0) return;
            if (d.act == A_RING) { if (rang != null && s.listOf(rang) != null) { if (d.sel == 1) s.tick(rang, true, host.now()); else s.later(rang, host.now()); changed(); } }
            else if (d.act == A_NOTICES) host.openNotices();
            else if (d.act == A_DELITEM) { cur().items.remove(row); row = Math.max(0, Math.min(row, cur().items.size() - 1)); changed(); }
            else if (d.act == A_DELLIST) { s.lists.remove(s.open); s.open = Math.max(0, s.open - 1); go(LISTS); saved(); }
            else if (d.act == A_ADDALL) {
                if (d.sel == 2) { s.lists.add(new Store.TodoList(incoming.name.isEmpty() ? "New list" : incoming.name)); s.open = s.lists.size() - 1; }
                for (Store.Item i : incoming.items) s.add(cur(), i.text);
                go(LIST); changed();
            }
        }
    }

    // ---------------------------------------------------------------- typing
    static final int E_ADD = 0, E_ITEM = 1, E_NEW = 2, E_NAME = 3;
    int edit; String typed = ""; int pick = -1;
    List<String> hints = new ArrayList<String>();
    private static final String[] COMMON = ("Apples,Avocados,Bacon,Bagels,Baking soda,Bananas,Batteries,Beans,Beef,Berries,Bread,Broccoli,Butter,Carrots,Cat food,Celery,Cereal,Cheese,Chicken,"
            + "Chips,Coffee,Cream,Cream cheese,Cucumber,Deodorant,Dish soap,Dog food,Eggs,Fish,Flour,Garbage bags,Garlic,Ground beef,Ham,Honey,Ice cream,Jam,Juice,Ketchup,Laundry soap,Lemons,Lettuce,"
            + "Light bulbs,Margarine,Mayo,Milk,Mushrooms,Mustard,Noodles,Nuts,Oats,Olive oil,Onions,Oranges,Paper towels,Pasta,Pasta sauce,Peanut butter,Pepper,Peppers,Pickles,Pizza,Pork,Potatoes,"
            + "Rice,Salad,Salmon,Salsa,Salt,Sausages,Shampoo,Soap,Soup,Sour cream,Spinach,Sugar,Tea,Tissues,Toilet paper,Tomatoes,Toothpaste,Tortillas,Tuna,Yogurt").split(",");

    private void startEdit(int kind, String initial) {
        from = screen; edit = kind; screen = EDIT; pick = -1;
        host.openEditor(initial); typed(initial);
    }
    /** The text box changed. */
    void typed(String t) {
        typed = t; pick = -1; hints.clear();
        if (edit == E_ADD) {
            final String q = t.trim().toLowerCase(Locale.US);
            List<String> own = new ArrayList<String>(s.used.keySet());
            Collections.sort(own, new Comparator<String>() {
                @Override public int compare(String a, String b) { return s.used.get(b) - s.used.get(a); }
            });
            for (String x : own) hint(x, q);
            if (q.length() >= 2) for (String x : COMMON) hint(x, q);
        }
        host.redraw();
    }
    private void hint(String x, String q) {
        String l = x.toLowerCase(Locale.US);
        if (hints.size() >= 30 || l.equals(q) || !(l.startsWith(q) || l.contains(" " + q))) return;
        Store.Item i = cur().find(x);
        if (i != null && !i.done) return;
        for (String h : hints) if (h.equalsIgnoreCase(x)) return;
        hints.add(x);
    }
    private void editKey(int k) {
        if (k == UP) pick = Math.max(-1, pick - 1);
        else if (k == DOWN) pick = Math.min(hints.size() - 1, pick + 1);
        else if (k == BACK) endEdit();
        else if (k == OK) {
            String t = pick >= 0 ? hints.get(pick) : Store.clean(typed, edit == E_ADD || edit == E_ITEM ? 120 : 24);
            if (t.isEmpty()) { endEdit(); return; }
            if (edit == E_ADD) {
                boolean isNew = s.add(cur(), t);
                changed(); endEdit();
                Store.Item i = cur().find(Store.cap(Store.clean(t, 120)));
                if (i != null) row = cur().items.indexOf(i);
                if (!isNew) info("Already on the list", Store.cap(t));
                return;
            }
            if (edit == E_ITEM) cur().items.get(row).text = Store.cap(t);
            else if (edit == E_NAME) cur().name = Store.cap(t);
            else { s.lists.add(new Store.TodoList(Store.cap(t))); from = LIST; s.open = s.lists.size() - 1; row = 0; }
            changed(); endEdit();
        }
    }
    private void endEdit() {
        host.closeEditor(); screen = from; bar = -1;
    }

    // ---------------------------------------------------------------- keys
    void key(int k) {
        if (guide.on()) guide.key(k);
        else if (dlg != null) dialogKey(k);
        else if (k >= SOFT) softPress(k - SOFT);
        else switch (screen) {
            case LIST: listKey(k); break;
            case LISTS: listsKey(k); break;
            case SHARE: shareKey(k); break;
            case MENU: menuKey(k); break;
            case EDIT: editKey(k); break;
            case SETTINGS: settingsKey(k); break;
            case REMIND: remindKey(k); break;
            case DATE: dateKey(k); break;
            case TIME: timeKey(k); break;
            default: moveKey(k);
        }
        host.redraw();
    }
    void tap(float x, float y) {
        if (guide.on()) { guide.tap(x, y); host.redraw(); return; }
        for (int i = taps.size() - 1; i >= 0; i--) {
            float[] t = taps.get(i);
            if (x < t[0] || y < t[1] || x > t[0] + t[2] || y > t[1] + t[3]) continue;
            int c = (int) t[4]; if (c >= 2000) { key(SOFT + c - 2000); return; }
            if (dlg != null) dlg.sel = c;
            else if (screen == LIST) { if (c >= 1000) bar = c - 1000; else { bar = -1; row = c; } }
            else if (screen == SHARE) { if (c >= 1000) { row = 3; bar = c - 1000; } else row = c; }
            else if (screen == EDIT) pick = c;
            else if (screen == DATE) { day.set(Calendar.DAY_OF_MONTH, c); clampDay(); }
            else if (screen == TIME) { part = c; typedDigit = -1; host.redraw(); return; }
            else row = c;
            key(OK); return;
        }
    }
    /** Ticks or unticks. Two presses closer than a quarter second are one bouncy key, not two. */
    private void tick(Store.Item i) {
        long now = host.millis();
        if (now - lastTick < 250 && now >= lastTick) return;
        lastTick = now; s.tick(i, !i.done, host.now()); changed();
    }

    private void listKey(int k) {
        int n = cur().items.size();
        if (k == STAR) { startEdit(E_ADD, ""); return; }
        if (k == POUND) { openShare(); return; }
        if (k == 0) { openMenu(); return; }
        if (k == BACK) { if (bar >= 0) bar = -1; else allLists(); return; }
        if (bar >= 0) {
            if (k == LEFT) bar = Math.max(0, bar - 1);
            else if (k == RIGHT) bar = Math.min(2, bar + 1);
            else if (k == UP) bar = -1;
            else if (k == OK) { if (bar == 0) startEdit(E_ADD, ""); else if (bar == 1) openShare(); else openMenu(); }
            return;
        }
        if (k == LEFT) bar = 0;
        else if (k == RIGHT) bar = 1;
        else if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) { if (row < n - 1) row++; else bar = 1; }
        else if (k == OK) { if (n == 0) startEdit(E_ADD, ""); else tick(cur().items.get(row)); }
    }
    private void listsKey(int k) {
        int n = s.lists.size();
        if (k == BACK) host.exit();
        else if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) row = Math.min(n + 1, row + 1);
        else if (k == STAR) startEdit(E_NEW, "");
        else if (k == POUND && row < n) { Store.TodoList l = s.lists.get(row); pin(l); row = s.lists.indexOf(l); }
        else if (k == OK) { if (row < n) openList(row); else if (row == n) startEdit(E_NEW, ""); else go(SETTINGS); }
    }
    static final int S_THEME = 0, S_COLOR = 1, S_SOFT = 2, S_BAR = 3, S_TOUR = 4, S_ABOUT = 5;
    private static final String[] SET = {"Theme", "Colour", "Soft keys", "Soft key labels", "Tutorial", "About"};
    /** The colour is only for Material You. */
    private int[] settings() { return s.you() ? new int[]{0, 1, 2, 3, 4, 5} : new int[]{0, 2, 3, 4, 5}; }
    private void settingsKey(int k) {
        if (k == BACK) { go(LISTS); row = s.lists.size() + 1; } else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(settings().length - 1, row + 1);
        else if (k == OK || k == LEFT || k == RIGHT) setting(settings()[row], k);
    }
    private static int step(int v, int k, int n) { return (v + (k == LEFT ? n - 1 : 1)) % n; }
    private void setting(int what, int k) {
        if (what == S_THEME) { s.look = step(s.look, k, Store.LOOKS.length); saved(); }
        else if (what == S_COLOR) { s.color = step(s.color, k, You.COLORS.length); saved(); }
        else if (what == S_BAR) switchBar();
        else if (k == OK) { if (what == S_SOFT) guide.setUp(false); else if (what == S_TOUR) guide.tour(); else info("To-Do " + VERSION, "Part of T9Tools by riddlesdumbapps\n\nNo ads, no account, no internet. Your lists stay on this phone unless you share them."); }
    }

    // ---------------------------------------------------------------- soft keys and the tour
    static final int SOFT = 20;      // SOFT + 0, 1, 2: left, middle, right
    boolean softOn() { return s.soft == 1 || s.soft == 0 && host.softKeys(); }
    /** A soft key was pressed, so there clearly are some. */
    void softSeen() { if (!softOn() && !guide.on()) { s.soft = 1; saved(); } }
    // Whose bar the words go on. The app's own by default, and the phone's empty one is hidden. Or the phone's, if the user likes that better.
    /** The phone's own bar should be on screen. */
    boolean phoneBar() { return s.bar == 1 && softOn() && host.phoneBar(); }
    /** The words are on the phone's bar, so the app doesn't draw them. While typing, that bar belongs to the keyboard. */
    private boolean onPhone() { return phoneBar() && !editing(); }
    private float barHeight() { return softOn() && !onPhone() ? Guide.BAR : 0; }
    private int hot() { return dlg != null ? -1 : screen == LIST ? bar : screen == SHARE && row == 3 ? bar : -1; }
    /** In Material You the key that does the same as OK is the filled one. */
    private int filled() { return you == null || hot() >= 0 || dlg == null && (screen == LIST || screen == SHARE) ? hot() : dlg != null && dlg.buttons.length == 3 ? dlg.sel : 1; }
    /** For the phone's bar. All empty when the app shows its own. */
    String[] phoneWords() {
        if (!onPhone()) return new String[]{"", "", ""};
        String[] l = labels(); if (guide.on()) return guide.words(l); int h = hot(); if (h >= 0 && !l[h].isEmpty()) l[h] = "[" + l[h] + "]"; return l;
    }
    private void switchBar() {
        s.bar = 1 - s.bar; saved();
        if (s.bar == 1 && !phoneBar()) info("They'll stay in the app", softOn() ? "This phone doesn't seem to have a label bar of its own, so there's nowhere else to put them." : "Turn on Soft keys first, and then the words can go on the phone's own bar.");
    }
    void teachKey(int code) { guide.teachKey(code); host.redraw(); }
    @Override public boolean phoneHasSoft() { return host.softKeys(); }
    @Override public void softDone(int state, int[] codes, boolean first) {
        s.soft = state; System.arraycopy(codes, 0, s.keys, 0, 3); System.arraycopy(codes, 0, soft.learned, 0, 3); saved();
        if (first) afterSetup(); else info(state == 1 ? "All set" : "Soft keys are off", state == 1 ? "The words at the bottom of the screen show what each key does. You can set them up again here any time." : "Everything still works with the arrows, OK and the number keys. You can turn them on again here.");
    }
    private void copyLook(Store from, Store to) { to.soft = from.soft; System.arraycopy(from.keys, 0, to.keys, 0, 3); to.look = from.look; to.color = from.color; to.bar = from.bar; }
    /** Labels while a question is showing. */
    private static String[] choices(String[] b) { return b.length == 1 ? new String[]{"", b[0], ""} : b.length == 2 ? new String[]{b[0], "OK", b[1]} : b; }
    private void afterSetup() { guide.tour(); }
    String[] labels() {
        if (dlg != null) return choices(dlg.buttons);
        switch (screen) {
            case LIST: return new String[]{"Add", "Share", "More"};
            case LISTS: return new String[]{row < s.lists.size() ? s.lists.get(row).pinned ? "Unpin" : "Pin" : "", "Open", "New list"};
            case SHARE: return new String[]{"Text it", "Copy", "Other"};
            case MOVE: return new String[]{"Up", "Done", "Down"};
            case DATE: return new String[]{"\u2039 Month", "Next", "Month \u203a"};
            case TIME: return new String[]{host.h24() ? "" : "AM / PM", "Set", "Day"};
            case EDIT: return new String[]{"", edit == E_ADD ? "Add" : "Save", "Cancel"};
            default: return new String[]{"", "Choose", "Back"};
        }
    }
    private void softPress(int i) {
        if (screen == LIST) { if (i == 0) startEdit(E_ADD, ""); else if (i == 1) openShare(); else openMenu(); }
        else if (screen == LISTS) { if (i == 0) listsKey(POUND); else if (i == 1) listsKey(OK); else startEdit(E_NEW, ""); }
        else if (screen == SHARE) send(i);
        else if (screen == MOVE) moveKey(i == 0 ? UP : i == 1 ? OK : DOWN);
        else if (screen == DATE) dateKey(i == 0 ? STAR : i == 1 ? OK : POUND);
        else if (screen == TIME) { if (i == 0) { if (!host.h24()) hour = (hour + 12) % 24; } else timeKey(i == 1 ? OK : BACK); }
        else if (screen == REMIND) { if (i > 0) remindKey(i == 1 ? OK : BACK); }
        else if (i == 1) { if (screen == EDIT) editKey(OK); else if (screen == MENU) menuKey(OK); else settingsKey(OK); }
        else if (i == 2) { if (screen == EDIT) endEdit(); else if (screen == MENU) menuKey(BACK); else settingsKey(BACK); }
    }
    private Store real;
    @Override public void tourBegin() {
        real = s; real.tour = false; host.save(real.save()); s = new Store(); copyLook(real, s); dlg = null;
        s.lists.add(new Store.TodoList("Groceries")); for (String x : new String[]{"Milk", "Eggs", "Apples", "Coffee"}) cur().items.add(new Store.Item(x)); cur().items.get(3).done = true;
        Store.TodoList l = new Store.TodoList("Around the house"); l.items.add(new Store.Item("Water the plants")); l.items.add(new Store.Item("Call Mom")); s.lists.add(l);
        l = new Store.TodoList("Camping trip"); l.pinned = true; l.items.add(new Store.Item("Tent")); s.lists.add(l);
    }
    @Override public void tourEnd() { s = real; dlg = null; go(s.lists.isEmpty() ? LISTS : LIST); }
    @Override public int tourSteps() { return 12; }
    @Override public Guide.Step tourShow(int i) {
        boolean k = softOn(); go(LIST); for (int q = 0; q < s.lists.size(); q++) if (s.lists.get(q).name.equals("Groceries")) s.open = q; edit = E_ADD; hints.clear(); typed = "";
        switch (i) {
            case 0: return new Guide.Step("A quick look around", "This is a made-up list, so nothing here is yours. Your own lists are safe.");
            case 1: return new Guide.Step("Tick things off", "Up and down choose something. OK ticks it when it's done, and OK again brings it back.").at(0);
            case 2: if (k) return new Guide.Step("Your three keys", "These words match the keys right under the screen, and they change as you go. Here you can add something, share the list, or see more choices.").keys();
                return new Guide.Step("Your shortcuts", "The * key adds something, # shares the list and 0 shows more choices.").at(1000, 1001, 1002);
            case 3: screen = EDIT; typed("ba"); return new Guide.Step("Adding something", "Type it and press OK. Ideas show up as you type, including things you've added before. Press Down to pick one.").at(0, 1, 2, 3).area(new float[]{3, 31, 234, 42});
            case 4: go(SHARE); row = 3; bar = -1; draw0(); return new Guide.Step("Share a list", "This is just how your list will look as a text. Choose " + (k ? "Text it" : "Text it below") + " and pick who it's for. Nothing goes out until you press send in your messages.").area(message);
            case 5: go(SHARE); row = 3; bar = -1; return new Guide.Step("Make it yours", "Ask for a reply adds a friendly line at the end. Show what's done adds the things already ticked off.").at(1, 2);
            case 6: openMenu(); return new Guide.Step("More choices", "Set a reminder for the item you were on, or edit, move or delete it. You can also paste a list someone sent you.").at(0, 1, 2, 3);
            case 7: openRemind(cur().items.get(0)); return new Guide.Step("Get a reminder", "Pick one of these, or any day and time you like. Your phone lets you know when it's time, even with the app closed.").at(0, 1, 2, 3, 4);
            case 8: go(LISTS); s.sort(); row = 0; return new Guide.Step("All your lists", "Press Back from a list to get here. The ones you used last come first, and pinned lists stay on top.").at(0, 1, 2);
            case 9: go(LISTS); row = 3; return new Guide.Step("Start another", "Make as many as you like: groceries, work, a trip, or just today.").at(3);
            case 10: go(SETTINGS); return new Guide.Step("Settings", "Themes, your soft keys and this tutorial are here whenever you want them.").at(0, 1, 2);
            default: return new Guide.Step("That's everything", "Start with one small thing. Your lists stay on this phone unless you share them.");
        }
    }
    private void draw0() { if (g != null) { g.clip(0, 0, 0, 0); H = high(); drawShare(); g.unclip(); } }

    // menu
    static final int M_EDIT = 0, M_MOVE = 1, M_DEL = 2, M_PIN = 3, M_PASTE = 4, M_CLEAR = 5, M_RESET = 6, M_NAME = 7, M_LISTS = 8, M_DROP = 9, M_REMIND = 10;
    private int[] menu = {}; private int back;
    private void openMenu() {
        Store.TodoList l = cur(); int n = l.items.size(); boolean it = n > 0, done = l.left() < n;
        List<Integer> m = new ArrayList<Integer>();
        if (it) { if (!l.items.get(row).done) m.add(M_REMIND); m.add(M_EDIT); if (n > 1) m.add(M_MOVE); m.add(M_DEL); }
        m.add(M_PASTE);
        if (done) { m.add(M_CLEAR); m.add(M_RESET); }
        m.add(M_LISTS); m.add(M_PIN); m.add(M_NAME); m.add(M_DROP);
        menu = new int[m.size()]; for (int i = 0; i < menu.length; i++) menu[i] = m.get(i);
        back = row; go(MENU);
    }
    private String label(int m) {
        String it = back < cur().items.size() ? cur().items.get(back).text : "";
        switch (m) {
            case M_REMIND: return cur().items.get(back).at > 0 ? "Change reminder" : "Remind me";
            case M_EDIT: return "Edit " + it;
            case M_MOVE: return "Move " + it;
            case M_DEL: return "Delete " + it;
            case M_PASTE: return "Paste a list";
            case M_CLEAR: return "Remove ticked items";
            case M_RESET: return "Untick everything";
            case M_NAME: return "Rename this list";
            case M_LISTS: return "All lists";
            case M_PIN: return cur().pinned ? "Unpin this list" : "Pin this list to the top";
            default: return "Delete this list";
        }
    }
    private void menuKey(int k) {
        if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) row = Math.min(menu.length - 1, row + 1);
        else if (k == BACK) { go(LIST); row = back; }
        else if (k == OK) {
            int m = menu[row]; Store.TodoList l = cur();
            go(LIST); row = Math.min(back, Math.max(0, l.items.size() - 1));
            switch (m) {
                case M_REMIND: openRemind(l.items.get(row)); break;
                case M_EDIT: startEdit(E_ITEM, l.items.get(row).text); break;
                case M_MOVE: screen = MOVE; break;
                case M_DEL: box(A_DELITEM, "Delete this?", l.items.get(row).text, "Keep", "Delete"); break;
                case M_PASTE: received(host.paste()); break;
                case M_CLEAR: for (Iterator<Store.Item> i = l.items.iterator(); i.hasNext(); ) if (i.next().done) i.remove(); row = 0; changed(); break;
                case M_RESET: for (Store.Item i : l.items) if (i.done) s.tick(i, false, host.now()); row = 0; changed(); break;
                case M_NAME: startEdit(E_NAME, l.name); break;
                case M_LISTS: allLists(); break;
                case M_PIN: pin(l); break;
                default: box(A_DELLIST, "Delete " + l.name + "?", l.items.size() == 0 ? "This list is empty." : "It has " + l.items.size() + (l.items.size() == 1 ? " item." : " items.") + " This can't be undone.", "Keep", "Delete").care = true;
            }
        }
    }
    private void moveKey(int k) {
        List<Store.Item> v = cur().items;
        int to = k == UP ? row - 1 : k == DOWN ? row + 1 : row;
        if (to != row && to >= 0 && to < v.size()) { Collections.swap(v, row, to); row = to; }
        if (k == OK || k == BACK) { screen = LIST; changed(); }
    }

    /** Text pasted in, or shared to the app from Messages. */
    void received(String t) {
        guide.quit();
        if (screen == EDIT) { host.closeEditor(); go(LIST); }
        if (t == null || t.trim().isEmpty()) { info("Nothing to paste", "Copy a list from a message first, then come back and choose Paste a list."); host.redraw(); return; }
        if (s.lists.isEmpty()) { s.lists.add(new Store.TodoList("Groceries")); s.open = 0; }
        go(LIST);
        incoming = Message.parse(t); int n = incoming.items.size();
        if (n == 0) info("No list found", "That message doesn't have anything to add.");
        else {
            StringBuilder b = new StringBuilder(); for (Store.Item i : incoming.items) b.append(b.length() == 0 ? "" : ", ").append(i.text);
            String x = b.length() > 130 ? b.substring(0, 127).trim() + "..." : b.toString();
            box(A_ADDALL, "Add " + n + (n == 1 ? " item?" : " items?"), x, "Cancel", "Add here", "New list").sel = 1;
        }
        host.redraw();
    }

    // ---------------------------------------------------------------- reminders
    private Store.Item target, rang; private Calendar day = When.calendar(0); private int hour, minute, part, typedDigit = -1;
    private String[] soonName = {}; private long[] soon = {};       // the quick choices; 0 is "pick a day and time", -1 is "remove"

    private void openRemind(Store.Item i) {
        target = i; long now = host.now(); Calendar c = When.calendar(now); int h = c.get(Calendar.HOUR_OF_DAY), wd = c.get(Calendar.DAY_OF_WEEK);
        List<String> n = new ArrayList<String>(); List<Long> w = new ArrayList<Long>();
        n.add("In 1 hour"); w.add(When.of(now + 3600000L));
        if (h < 17) { n.add("This evening"); w.add(When.day(now, 0, 18, 0)); }
        n.add("Tomorrow morning"); w.add(When.day(now, 1, 9, 0));
        n.add("Tomorrow evening"); w.add(When.day(now, 1, 18, 0));
        int monday = (Calendar.MONDAY - wd + 7) % 7; if (monday == 0) monday = 7;
        if (monday > 1) { n.add("Monday morning"); w.add(When.day(now, monday, 9, 0)); }
        n.add("Pick a day and time"); w.add(0L);
        if (i.at > 0) { n.add("Remove reminder"); w.add(-1L); }
        soonName = n.toArray(new String[0]); soon = new long[w.size()]; for (int q = 0; q < soon.length; q++) soon[q] = w.get(q);
        go(REMIND);
    }
    /** Back to the list, on the item the reminder is for. */
    private void toTarget() { go(LIST); row = Math.max(0, cur().items.indexOf(target)); }
    private void setReminder(long at) {
        if (at > 0 && When.millis(at) <= host.now()) { info("That time has gone by", "It's already " + When.time(When.of(host.now()), host.h24()) + ". Pick a time a little later."); return; }
        s.remind(target, at); toTarget(); changed(); if (at > 0) host.askNotices();
    }
    private void remindKey(int k) {
        if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) row = Math.min(soon.length - 1, row + 1);
        else if (k == BACK) toTarget();
        else if (k == OK) {
            if (soon[row] != 0) { setReminder(Math.max(0, soon[row])); return; }
            long now = host.now(); boolean keep = target.at > 0 && When.millis(target.at) > now; Calendar c = keep ? When.read(target.at) : When.calendar(now + 3600000L);
            day = c; hour = c.get(Calendar.HOUR_OF_DAY); minute = keep ? c.get(Calendar.MINUTE) : 0; fresh = !keep; go(DATE);
        }
    }
    private boolean fresh;      // no time chosen yet, so suggest one that suits the day
    private void clampDay() {
        Calendar a = When.calendar(host.now()), b = When.calendar(host.now()); b.add(Calendar.YEAR, 10);
        if (day.before(a)) day = a; else if (day.after(b)) day = b;
    }
    private void dateKey(int k) {
        if (k == BACK) { openRemind(target); for (int i = 0; i < soon.length; i++) if (soon[i] == 0) row = i; }
        else if (k == OK) {
            if (fresh) { boolean today = When.daysAway(When.of(day), host.now()) == 0; Calendar n = When.calendar(host.now() + 3600000L); hour = today ? n.get(Calendar.HOUR_OF_DAY) : 9; minute = 0; if (today && hour == 0) { hour = 23; minute = 59; } }
            go(TIME); part = 0; typedDigit = -1;
        } else {
            if (k == LEFT || k == RIGHT) day.add(Calendar.DAY_OF_MONTH, k == LEFT ? -1 : 1);
            else if (k == UP || k == DOWN) day.add(Calendar.DAY_OF_MONTH, k == UP ? -7 : 7);
            else if (k == STAR || k == POUND) day.add(Calendar.MONTH, k == STAR ? -1 : 1);
            clampDay();
        }
    }
    private void timeKey(int k) {
        int parts = host.h24() ? 2 : 3;
        if (k >= 0 && k <= 9) { digit(k); fresh = false; return; }
        typedDigit = -1;
        if (k == BACK) { go(DATE); return; }
        if (k == OK) { setReminder(When.of(day) / 10000 * 10000 + hour * 100 + minute); return; }
        if (k == LEFT) part = Math.max(0, part - 1);
        else if (k == RIGHT) part = Math.min(parts - 1, part + 1);
        else {
            fresh = false; boolean up = k == UP;
            if ((k == STAR || k == POUND) && parts == 3) hour = hour % 12 + (k == POUND ? 12 : 0);
            else if (k != UP && k != DOWN) return;
            else if (part == 0) hour = (hour + (up ? 1 : 23)) % 24;
            else if (part == 1) minute = up ? (minute / 5 * 5 + 5) % 60 : ((minute + 4) / 5 * 5 + 55) % 60;
            else hour = (hour + 12) % 24;
        }
    }
    /** Typing 9 3 0 or 1 1 4 5 fills in the hour, then the minutes, moving along by itself. */
    private void digit(int d) {
        if (part == 2) part = 0;
        if (part == 1) {
            if (typedDigit >= 0) { minute = typedDigit * 10 + d; typedDigit = -1; if (!host.h24()) part = 2; }
            else if (d > 5) { minute = d; if (!host.h24()) part = 2; }
            else { minute = d * 10; typedDigit = d; }
            return;
        }
        boolean h24 = host.h24(); int pm = hour >= 12 ? 12 : 0, two = typedDigit * 10 + d;
        if (typedDigit < 0) {
            if (d > (h24 ? 2 : 1)) { hour = h24 ? d : d + pm; part = 1; } else { typedDigit = d; if (h24) hour = d; else if (d == 1) hour = 1 + pm; }
        } else if (h24 ? two < 24 : two > 0 && two <= 12) { hour = h24 ? two : two % 12 + pm; typedDigit = -1; part = 1; }
        else { boolean spill = typedDigit > 0; typedDigit = -1; part = 1; if (spill) digit(d); }      // 1 3 0 means half past one
    }
    /** The phone couldn't or mayn't show notifications. */
    void noticesOff() { if (dlg == null && !guide.on()) box(A_NOTICES, "Notifications are off", "Your reminder is saved, but your phone can't show it until notifications are allowed for To-Do.", "Not now", "Open settings").sel = 1; host.redraw(); }
    /** The lists as they really are, also while the tour shows made-up ones. */
    private Store mine() { return guide.touring() ? real : s; }
    /** Done or Later was pressed on the notification itself. */
    void fromNotice(long id, boolean done) {
        Store m = mine(); Store.Item i = m.byId(id); if (i == null) return;
        if (done) m.tick(i, true, host.now()); else m.later(i, host.now());
        if (dlg != null && dlg.act == A_RING && rang == i) dlg = null;
        host.save(m.save()); host.redraw();
    }
    /** The notification was opened: go to what it's about. */
    void openNotice(long id) {
        guide.quit(); if (screen == EDIT) { host.closeEditor(); go(LIST); }
        Store.Item i = s.byId(id); if (i == null) return; Store.TodoList l = s.listOf(i);
        dlg = null; s.open = s.lists.indexOf(l); l.tidy(); go(LIST); row = l.items.indexOf(i); saved();
        if (!i.done) { rang = i; box(A_RING, "Time for this one", i.text, "Close", "Done", "In 1 hour").sel = 1; }
        host.redraw();
    }
    private void bell(float x, float y, int c) {
        g.path(new float[]{x, y + 7.4f, x + 1.3f, y + 5.8f, x + 1.3f, y + 3.4f, x + 2.2f, y + 1.6f, x + 4, y + .9f, x + 5.8f, y + 1.6f, x + 6.7f, y + 3.4f, x + 6.7f, y + 5.8f, x + 8, y + 7.4f, x, y + 7.4f}, 10, 1.1f, c);
        g.line(x + 2.9f, y + 9.1f, x + 5.1f, y + 9.1f, 1.2f, c); g.line(x + 4, y - .3f, x + 4, y + .9f, 1.2f, c);
    }
    private void drawRemind() {
        title("Remind me", null, SUB); String[] r = new String[soon.length];
        for (int i = 0; i < r.length; i++) r[i] = soon[i] > 0 ? When.time(soon[i], host.h24()) : null;
        rows(soonName, r, "OK: choose \u00b7 Back: return", target.at > 0 ? r.length - 1 : -1);
    }
    private void drawDate() {
        long now = host.now(); Calendar c = (Calendar) day.clone(); int at = c.get(Calendar.DAY_OF_MONTH), days = c.getActualMaximum(Calendar.DAY_OF_MONTH), first = c.getFirstDayOfWeek();
        title("Pick a day", softOn() ? null : "* # month", SUB);
        g.text(When.MONTHS[c.get(Calendar.MONTH)] + " " + c.get(Calendar.YEAR), W / 2, 48, 15, true, INK, Gfx.CENTER);
        c.set(Calendar.DAY_OF_MONTH, 1); int lead = (c.get(Calendar.DAY_OF_WEEK) - first + 7) % 7;
        float x0 = 8, cw = (W - 16) / 7, y0 = 72, rh = Math.min(32, (H - 22 - y0) / 6); if (you != null) g.round(5, 54, W - 10, 20 + 6 * rh, 13, WHITE);
        for (int i = 0; i < 7; i++) g.text(When.DAYS[(first - 1 + i) % 7].substring(0, 1), x0 + cw * (i + .5f), 67, 12, true, SUB, Gfx.CENTER);
        int today = When.daysAway(When.of(day), now);     // how far the chosen day is from today
        for (int d = 1; d <= days; d++) {
            int q = lead + d - 1; float x = x0 + cw * (q % 7), y = y0 + rh * (q / 7); boolean on = d == at; int away = today + d - at;
            if (on) g.round(x + 1.5f, y + 1, cw - 3, rh - 2, you != null ? (rh - 2) / 2 : 5, BLUE); else if (away == 0) g.outline(x + 2.5f, y + 2, cw - 5, rh - 4, you != null ? (rh - 4) / 2 : 5, 1.2f, BLUE);
            g.text(String.valueOf(d), x + cw / 2, y + rh / 2 + 5, 14.5f, on || away == 0, on ? WHITE : away < 0 ? you != null ? you.faint : 0xFFA8A8A8 : INK, Gfx.CENTER);
            if (away >= 0) taps.add(new float[]{x, y, cw, rh, d});
        }
        float end = y0 + 6 * rh; if (H - 20 - end > 24) g.text(When.longDay(day), W / 2, end + 21, 15, true, INK, Gfx.CENTER);
        footer("Arrows: move \u00b7 OK: next");
    }
    private void drawTime() {
        boolean h24 = host.h24(); title("Pick a time", null, SUB);
        g.text(When.longDay(day), W / 2, 52, 15, true, INK, Gfx.CENTER);
        String[] v = {String.valueOf(h24 ? hour : (hour + 11) % 12 + 1), (minute < 10 ? "0" : "") + minute, hour < 12 ? "AM" : "PM"};
        int n = h24 ? 2 : 3; float bw = 62, gap = 12, x0 = (W - n * bw - (n - 1) * gap) / 2, y = 82, h = 52;
        for (int i = 0; i < n; i++) {
            float x = x0 + i * (bw + gap); boolean on = i == part; float q = you != null ? 16 : 6; int c = on ? hi() : you != null ? you.card : WHITE;
            g.round(x, y, bw, h, q, c); if (you == null && !on) g.outline(x, y, bw, h, q, .8f, 0xFF8A8A8A);
            g.text(v[i], x + bw / 2, y + (i == 2 ? 34 : 37), i == 2 ? 23 : 31, true, on ? onHi() : INK, Gfx.CENTER);
            if (on) for (int s = -1; s < 2; s += 2) { float m = x + bw / 2, t = s < 0 ? y - 6 : y + h + 6; g.path(new float[]{m - 6, t, m, t + s * 5, m + 6, t}, 3, 2, BLUE); }
            taps.add(new float[]{x, y, bw, h, i});
        }
        for (int s = 0; s < 2; s++) g.dot(x0 + bw + gap / 2, y + 19 + s * 14, 2.2f, INK);
        g.text(h24 ? "Type the time, like 1530" : "Type the time, like 330", W / 2, y + h + 32, 13.5f, false, SUB, Gfx.CENTER);
        g.text("Up and down change it too", W / 2, y + h + 49, 13.5f, false, SUB, Gfx.CENTER);
        float ty = y + h + 78; List<String> ls = wrap(g, target.text, W - 40, 15);
        for (int i = 0; i < ls.size() && ty < H - 24; i++, ty += 19) g.text(i == 2 ? "..." : ls.get(i), W / 2, ty, 15, false, INK, Gfx.CENTER);
        footer(h24 ? "OK: set the reminder" : "OK: set \u00b7 * AM \u00b7 # PM");
    }

    // share
    private float shareMax;
    private void openShare() {
        if (cur().left() == 0) { info(cur().items.isEmpty() ? "Nothing to share yet" : "All done", cur().items.isEmpty() ? "Add something to the list first." : "Everything is ticked off, so there's nothing left to send."); return; }
        back = row; go(SHARE); row = 3; bar = 0;
    }
    private void shareKey(int k) {
        if (k == BACK) { go(LIST); row = back; return; }
        if (k == UP) { if (row > 0) row--; else scroll = Math.max(0, scroll - 34); if (row == 0 && shareMax <= 0) row = 1; }
        else if (k == DOWN) { if (row == 0 && scroll < shareMax - 0.5f) scroll = Math.min(shareMax, scroll + 34); else row = Math.min(3, row + 1); }
        else if (row == 1 && (k == OK || k == LEFT || k == RIGHT)) { s.replyLine = !s.replyLine; saved(); }
        else if (row == 2 && (k == OK || k == LEFT || k == RIGHT)) { s.showDone = !s.showDone; saved(); }
        else if (k == POUND) send(0);
        else if (row == 3) {
            if (k == LEFT) bar = Math.max(0, bar - 1);
            else if (k == RIGHT) bar = Math.min(2, bar + 1);
            else if (k == OK) send(bar);
        }
    }
    private void send(int how) {
        String m = Message.build(cur(), s.replyLine, s.showDone);
        boolean ok = true;
        if (how == 0) ok = host.text(m); else if (how == 2) ok = host.shareElsewhere(m); else host.copy(m);
        if (!ok) { info("Couldn't open it", "No app on this phone could take the message. Choose Copy, then paste it into a text."); return; }
        go(LIST);
        if (how == 1) info("Copied", "Now paste it into any message.");
    }

    // ---------------------------------------------------------------- drawing
    private Gfx g; private float W, H; private You you, look;      // you: the Material You look, or null in the plain ones
    private You material() { if (look == null || !look.same(s.color, host.accent(), s.dark())) look = new You(s.color, host.accent(), s.dark()); return look; }
    /** For the parts of the screen the app doesn't draw itself. */
    int page() { return s.you() ? material().surface : s.dark() ? Dark.PAGE : WHITE; }
    int ink() { return s.you() ? material().text : s.dark() ? Dark.INK : INK; }
    /** The chosen row, and what's written on it. */
    private int hi() { return you != null ? you.pick : BLUE; }
    private int onHi() { return you != null ? you.onPick : WHITE; }
    private float top() { return you != null ? 32 : 28.5f; }
    /** What a row sits on. */
    private void row(float y, float h, boolean on) {
        if (you == null) { if (on) g.rect(0, y, W, h, BLUE); else g.line(8, y + h, W - 8, y + h, 0.5f, HAIR); }
        else you.row(y, h, on);
    }
    void draw(Gfx gg) {
        you = s.you() ? material().on(gg) : null; g = you != null ? you : s.dark() ? new Dark(gg) : gg; W = g.width(); H = high(); taps.clear();
        if (guide.on() && !guide.touring()) { guide.drawSetup(g); return; }
        g.rect(0, 0, W, H, WHITE);
        switch (screen) {
            case LIST: case MOVE: drawList(); break;
            case LISTS: drawLists(); break;
            case SHARE: drawShare(); break;
            case MENU: drawMenu(); break;
            case SETTINGS: drawSettings(); break;
            case REMIND: drawRemind(); break;
            case DATE: drawDate(); break;
            case TIME: drawTime(); break;
            default: drawEdit();
        }
        if (guide.touring()) { guide.drawTour(g, taps, labels(), softOn(), !onPhone() && softOn()); return; }
        H = g.height() - barHeight();
        if (dlg != null) { taps.clear(); drawDialog(); }
        if (barHeight() > 0) { int n = taps.size(); Guide.bar(g, labels(), filled(), taps); for (int i = n; i < taps.size(); i++) taps.get(i)[4] += 1000; }
    }
    /** The height to draw in. The soft key labels take the place of the hint or buttons at the bottom. */
    private float high() {
        if (!softOn()) return g.height(); float h = g.height() - barHeight();
        return screen == LIST || screen == MOVE ? h + 38 : screen == SHARE ? h + 40 : screen == EDIT ? h : h + 20;
    }
    private void drawSettings() {
        title("Settings", null, SUB); int[] w = settings(); String[] a = new String[w.length], v = new String[w.length]; row = Math.min(row, w.length - 1);
        for (int i = 0; i < w.length; i++) {
            a[i] = SET[w[i]]; v[i] = w[i] == S_THEME ? Store.LOOKS[s.look] : w[i] == S_COLOR ? You.COLORS[s.color] : w[i] == S_SOFT ? softOn() ? "On" : "Off" : w[i] == S_BAR ? s.bar == 1 ? "Phone's" : "App's" : null;
            if (i == row && v[i] != null && w[i] != S_SOFT) v[i] = "\u2039 " + v[i] + " \u203a";
        }
        rows(a, v, "OK: choose \u00b7 Back: return", -1);
    }
    private String fit(String t, float w, float size, boolean bold) {
        if (g.measure(t, size, bold) <= w) return t;
        while (t.length() > 1 && g.measure(t + "...", size, bold) > w) t = t.substring(0, t.length() - 1);
        return t.trim() + "...";
    }
    private void title(String t, String right, int rc) {
        float rw = right == null ? 0 : g.measure(right, 13, true) + 10;
        if (you != null) { g.text(fit(t, W - 24 - rw, 17, true), 12, 21, 17, true, INK, Gfx.LEFT); if (right != null) g.text(right, W - 12, 20.5f, 13, true, you.primary, Gfx.RIGHT); return; }
        g.text(fit(t, W - 16 - rw, 17, true), 8, 20, 17, true, INK, Gfx.LEFT);
        if (right != null) g.text(right, W - 8, 20, 13, true, rc, Gfx.RIGHT);
        g.line(0, 28, W, 28, 0.8f, LINE);
    }
    private void footer(String t) {
        g.rect(0, H - 20, W, 20, WHITE); if (you == null) g.line(0, H - 20, W, H - 20, 0.8f, LINE);
        g.text(t, W / 2, H - 6, 12, false, SUB, Gfx.CENTER);
    }
    private void button(float x, float y, float w, float h, String t, boolean on) {
        if (you != null) { you.button(x, y, w, h, t, on); return; }
        g.round(x, y, w, h, 5, on ? BLUE : WHITE);
        if (!on) g.outline(x, y, w, h, 5, 0.8f, 0xFF8A8A8A);
        float z = 13.5f; while (g.measure(t, z, true) > w - 6) z -= 0.5f;
        g.text(t, x + w / 2, y + h / 2 + 4.8f, z, true, on ? WHITE : INK, Gfx.CENTER);
    }
    private void box(float x, float y, boolean done, boolean on) {
        if (you != null) {
            if (!done) { g.outline(x + 1, y + 1, 13, 13, 6.5f, 1.6f, on ? you.onPick : you.soft); return; }
            g.dot(x + 7.5f, y + 7.5f, 7.5f, on ? you.onPick : you.primary); g.path(new float[]{x + 4.2f, y + 7.8f, x + 6.7f, y + 10.4f, x + 11, y + 5.2f}, 3, 1.8f, on ? you.pick : you.onPrimary);
        } else if (done) {
            g.round(x, y, 15, 15, 3.5f, on ? WHITE : GREEN);
            g.path(new float[]{x + 3.6f, y + 7.8f, x + 6.5f, y + 10.8f, x + 11.6f, y + 4.6f}, 3, 2.1f, on ? BLUE : WHITE);
        } else { g.round(x, y, 15, 15, 3.5f, WHITE); g.outline(x + 0.7f, y + 0.7f, 13.6f, 13.6f, 3, 1.4f, on ? WHITE : INK); }
    }
    /** One tick-box row, as tall as its text needs. */
    private float rowHeight(Store.Item i, float left) { return (you != null ? 14 : 12) + 18 * wrap(g, i.text, room(left), 15).size() + (i.at > 0 && !i.done ? 14 : 0); }
    private float room(float left) { return W - left - (you != null ? 16 : 10); }
    private void itemRow(Store.Item i, float y, float h, boolean on, float left) {
        row(y, h, on);
        box(left - 23, y + 7.5f, i.done, on);
        float ty = y + 20;
        for (String l : wrap(g, i.text, room(left), 15)) {
            g.text(l, left, ty, 15, false, on ? onHi() : i.done ? OLD : INK, Gfx.LEFT);
            if (i.done) g.line(left - 1, ty - 5, left + g.measure(l, 15, false) + 1, ty - 5, 1, on ? onHi() : OLD);
            ty += 18;
        }
        if (i.at > 0 && !i.done) {
            long now = host.now(); boolean gone = When.millis(i.at) <= now; String w = When.label(i.at, now, host.h24()); int c = on ? onHi() : gone ? SUB : BLUE;
            if (gone) w = "Was for " + (w.startsWith("Today") || w.startsWith("Yesterday") ? Character.toLowerCase(w.charAt(0)) + w.substring(1) : w);
            bell(left, ty - 13.5f, c); g.text(w, left + 13, ty - 4, 12, false, c, Gfx.LEFT);
        }
    }
    /** Keeps the chosen row in view, with a peek at its neighbours. */
    private void follow(float top, float h, float view, float total) {
        if (top - 22 < scroll) scroll = top - 22;
        if (top + h + 22 > scroll + view) scroll = Math.min(top, top + h + 22 - view);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, total - view)));
    }
    private void scrollbar(float y0, float view, float total) {
        if (total <= view + 1) return;
        float bh = Math.max(14, view * view / total);
        g.round(W - 3, y0 + (view - bh) * scroll / (total - view), 2, bh, 1, 0xFF9A9A9A);
    }

    private void drawList() {
        Store.TodoList l = cur(); int n = l.items.size(), left = l.left();
        title(l.name, n == 0 ? null : left == 0 ? "All done!" : left + " left", left == 0 ? GREEN : SUB);
        float y0 = top(), bh = 28, by = H - bh - 5, view = by - 5 - y0, in = you != null ? 38 : 32;
        if (n == 0) {
            g.text("Nothing here yet", W / 2, y0 + view / 2 - 6, 16, true, INK, Gfx.CENTER);
            g.text("Press OK to add something", W / 2, y0 + view / 2 + 14, 13.5f, false, SUB, Gfx.CENTER);
        } else {
            float[] top = new float[n + 1];
            for (int i = 0; i < n; i++) top[i + 1] = top[i] + rowHeight(l.items.get(i), in);
            row = Math.min(row, n - 1);
            follow(top[row], top[row + 1] - top[row], view, top[n]);
            g.clip(0, y0, W, view);
            for (int i = 0; i < n; i++) {
                float y = y0 + top[i] - scroll, h = top[i + 1] - top[i];
                if (y > y0 + view || y + h < y0) continue;
                itemRow(l.items.get(i), y, h, i == row && bar < 0, in);
                taps.add(new float[]{0, y, W, h, i});
            }
            scrollbar(y0, view, top[n]);
            g.unclip();
        }
        g.rect(0, by - 5, W, H - by + 5, WHITE); if (you == null) g.line(0, by - 5, W, by - 5, 0.8f, LINE); if (softOn()) return;
        if (screen == MOVE) { g.text("Up/down moves it \u00b7 OK when done", W / 2, by + 18, 13, true, INK, Gfx.CENTER); return; }
        String[] b = {"* Add", "# Share", "0 More"}; float bw = (W - 20) / 3;
        for (int i = 0; i < 3; i++) { float x = 6 + i * (bw + 4); button(x, by, bw, bh, b[i], bar == i); taps.add(new float[]{x, by, bw, bh, 1000 + i}); }
    }
    private void rows(String[] name, String[] right, String foot, int red) {
        float rh = you != null ? 35 : 31, y0 = top(), view = H - 20 - y0, side = you != null ? 18 : 10, dy = you != null ? 1.5f : 0;
        follow(row * rh, rh, view, name.length * rh);
        g.clip(0, y0, W, view);
        for (int i = 0; i < name.length; i++) {
            float y = y0 + i * rh - scroll; boolean on = i == row;
            row(y, rh, on);
            float rw = right == null || right[i] == null ? 0 : g.measure(right[i], 13, false) + 8;
            float in = 0;
            if (screen == LISTS && i < s.lists.size() && s.lists.get(i).pinned) {   // a little pushpin
                int c = on ? onHi() : BLUE; float px = side + 5, py = y + 9 + dy; in = 14;
                g.line(px - 4, py + 1.3f, px + 4, py + 1.3f, 2.6f, c); g.line(px, py + 2, px, py + 7, 4.8f, c); g.line(px - 5, py + 7.7f, px + 5, py + 7.7f, 2.6f, c); g.line(px, py + 8, px, py + 14, 1.3f, c);
            }
            g.text(fit(name[i], W - 2 * side - rw - in, 15, false), side + in, y + 20.5f + dy, 15, false, on ? onHi() : i == red ? RED : INK, Gfx.LEFT);
            if (rw > 0) g.text(right[i], W - side, y + 20.5f + dy, 13, false, on ? onHi() : SUB, Gfx.RIGHT);
            taps.add(new float[]{0, y, W, rh, i});
        }
        scrollbar(y0, view, name.length * rh);
        g.unclip();
        footer(foot);
    }
    private void drawLists() {
        title("To-Do", null, SUB);
        int n = s.lists.size(); String[] a = new String[n + 2], b = new String[n + 2];
        for (int i = 0; i < n; i++) { Store.TodoList l = s.lists.get(i); a[i] = l.name; b[i] = l.items.isEmpty() ? "Empty" : l.left() == 0 ? "All done" : l.left() + " left"; }
        a[n] = "+ New list"; a[n + 1] = "Settings";
        row = Math.min(row, n + 1);
        rows(a, b, row < n ? "OK: open \u00b7 #: " + (s.lists.get(row).pinned ? "unpin" : "pin to the top") : row == n ? "OK: name a new list" : "OK: themes, soft keys, tutorial", -1);
    }
    private void drawMenu() {
        title(cur().name, null, SUB);
        String[] a = new String[menu.length]; String[] v = new String[menu.length];
        for (int i = 0; i < a.length; i++) { a[i] = label(menu[i]); if (menu[i] == M_REMIND && cur().items.get(back).at > 0) { long at = cur().items.get(back).at; v[i] = When.label(at, host.now(), host.h24()).replaceFirst(", .*", ""); } }
        rows(a, v, "OK: choose \u00b7 Back: return", menu.length - 1);
    }

    private float[] message = {10, 34, 220, 120};
    private void drawShare() {
        String m = Message.build(cur(), s.replyLine, s.showDone); int p = Message.parts(m);
        title("Share " + cur().name, p == 1 ? "1 text" : p + " texts", SUB);
        float bh = 28, by = H - bh - 6, rh = 25, ty = by - 6 - 2 * rh, y0 = top(), view = ty - y0 - 1;
        // the message exactly as it will arrive
        List<String> ls = wrap(g, m, W - 40, 13.5f); float lh = 16.5f, total = ls.size() * lh + 26;
        shareMax = Math.max(0, total - view); scroll = Math.min(scroll, shareMax);
        g.clip(0, y0, W, view);
        float y = y0 + 6 - scroll;
        g.round(10, y, W - 20, total - 12, 9, 0xFFF0F0F0); message = new float[]{6, y - 3, W - 12, Math.min(total - 6, ty - y)};
        if (row == 0) g.outline(10, y, W - 20, total - 12, 9, 2, BLUE);
        for (int i = 0; i < ls.size(); i++) g.text(ls.get(i), 20, y + 18 + i * lh, 13.5f, false, INK, Gfx.LEFT);
        scrollbar(y0, view, total);
        g.unclip();
        if (you == null) g.line(0, ty, W, ty, 0.8f, LINE);
        String[] a = {"Ask for a reply", "Show what's done"}; boolean[] v = {s.replyLine, s.showDone};
        for (int i = 0; i < 2; i++) {
            float q = ty + i * rh; boolean on = row == i + 1;
            float side = you != null ? 18 : 10; if (you != null) row(q, rh, on); else if (on) g.rect(0, q, W, rh, BLUE);
            g.text(a[i], side, q + 17.5f, 14, false, on ? onHi() : INK, Gfx.LEFT);
            g.text(on ? "\u2039 " + (v[i] ? "On" : "Off") + " \u203a" : v[i] ? "On" : "Off", W - side, q + 17.5f, 14, true, on ? onHi() : INK, Gfx.RIGHT);
            taps.add(new float[]{0, q, W, rh, i + 1});
        }
        if (softOn()) { if (you == null) g.line(0, by - 6, W, by - 6, 0.8f, LINE); return; }
        String[] b = {"Text it", "Copy", "Other"}; float bw = (W - 20) / 3;
        for (int i = 0; i < 3; i++) { float x = 6 + i * (bw + 4); button(x, by, bw, bh, b[i], row == 3 && bar == i); taps.add(new float[]{x, by, bw, bh, 1000 + i}); }
    }

    /** Where the phone's own text box goes: x, y, width, height. */
    static final float[] FIELD = {8, 35, 224, 34};
    private void drawEdit() {
        String[] t = {"Add to " + (s.lists.isEmpty() ? "" : cur().name), "Edit", "New list", "Rename list"};
        title(t[edit], null, SUB);
        float fr = you != null ? 12 : 5; g.round(FIELD[0], FIELD[1], FIELD[2], FIELD[3], fr, pick < 0 ? WASH : WHITE);
        g.outline(FIELD[0], FIELD[1], FIELD[2], FIELD[3], fr, pick < 0 ? 2.2f : 0.8f, pick < 0 ? BLUE : LINE);
        if (guide.touring()) g.text(typed, 16, 58, 17, false, INK, Gfx.LEFT);
        String help = edit != E_ADD ? "OK: save" : !typed.trim().isEmpty() || pick >= 0 ? "OK: add it" : hints.isEmpty() ? "Type something, then OK" : "Type, or pick below";
        g.text(fit(help, W - 16, 13, false), 10, 84, 13, false, SUB, Gfx.LEFT);
        float y = 91, rh = 27;
        int fit = Math.max(1, (int) ((H - 20 - y) / rh)), first = Math.max(0, Math.min(pick - fit + 2, hints.size() - fit));
        for (int i = first; i < Math.min(hints.size(), first + fit); i++, y += rh) {
            boolean on = i == pick; row(y, rh, on);
            g.text("+", you != null ? 18 : 14, y + 18.5f, 15, true, on ? onHi() : BLUE, Gfx.CENTER);
            g.text(fit(hints.get(i), W - 44, 15, false), you != null ? 30 : 26, y + 18.5f, 15, false, on ? onHi() : INK, Gfx.LEFT);
            taps.add(new float[]{0, y, W, rh, i});
        }
        footer(typed.isEmpty() ? "Back: cancel" : "Back: erase a letter");
    }

    private void drawDialog() {
        g.rect(0, 0, W, H, 0x8C000000);
        Dialog d = dlg; float m = 8, w = W - 16, in = 12, lh = 18, bh = 28;
        List<String> ls = wrap(g, d.body, w - 2 * in, 14);
        int most = (int) ((H - 90) / lh); if (ls.size() > most) { ls = new ArrayList<String>(ls.subList(0, most)); ls.set(most - 1, "..."); }
        float h = 40 + ls.size() * lh + 42, y = (H - h) / 2;
        g.round(m, y, w, h, you != null ? 18 : 7, WHITE);
        if (d.care && you == null) { g.round(m, y, w, 29, 7, AMBER); g.rect(m, y + 14, w, 15, AMBER); }
        g.text(fit(d.title, w - 2 * in, 15.5f, true), m + in, y + 20, 15.5f, true, d.care ? you != null ? AMBER : WHITE : INK, Gfx.LEFT);
        for (int i = 0; i < ls.size(); i++) g.text(ls.get(i), m + in, y + 47 + i * lh, 14, false, INK, Gfx.LEFT);
        int n = d.buttons.length; float bw = (w - 16 - 5 * (n - 1)) / n;
        for (int i = 0; i < n; i++) { float x = m + 8 + i * (bw + 5); button(x, y + h - bh - 8, bw, bh, d.buttons[i], d.sel == i); taps.add(new float[]{x, y + h - bh - 8, bw, bh, i}); }
    }
    static List<String> wrap(Gfx g, String t, float w, float size) {
        List<String> out = new ArrayList<String>();
        for (String para : t.split("\n", -1)) {
            String line = "";
            for (String word : para.split(" ")) {
                while (g.measure(word, size, false) > w && word.length() > 2) {
                    if (!line.isEmpty()) { out.add(line); line = ""; }
                    int c = word.length(); while (c > 1 && g.measure(word.substring(0, c), size, false) > w) c--;
                    out.add(word.substring(0, c)); word = word.substring(c);
                }
                String next = line.isEmpty() ? word : line + " " + word;
                if (g.measure(next, size, false) > w && !line.isEmpty()) { out.add(line); line = word; } else line = next;
            }
            out.add(line);
        }
        return out;
    }
}
