package com.t9tools.launchpad;

import android.content.Intent;
import android.provider.AlarmClock;

/** First-time setup. Each step is an ordinary page, so Back goes to the previous one. */
final class Setup {
    static Screen welcome(HomeActivity a) {
        return new ListScreen(a, "Welcome", l -> {
            l.intro = "This is Launchpad, a home screen made for keypad phones.\n\nUse the arrows to move and OK to select.";
            l.add("Set up", () -> a.push(theme(a))).icon(R.drawable.ic_chevron_right);
            l.add("Restore a backup", () -> a.push(Backup.page(a))).icon(R.drawable.ic_history);
            l.add("Skip, use the defaults", () -> finish(a)).icon(R.drawable.ic_clear);
        }) {
            @Override boolean key(int code) {      // nothing behind this page the first time
                return code == android.view.KeyEvent.KEYCODE_BACK && !a.store.flag("setup") || super.key(code);
            }
        };
    }
    private static Screen theme(HomeActivity a) {
        ListScreen s = SettingsScreens.theme(a, () -> a.push(new LearnScreen(a, SoftKeys.LEFT, () -> a.push(softkeys(a)))));
        s.intro = "Step 1 of 6. Pick a look.";
        return s;
    }
    private static Screen softkeys(HomeActivity a) {
        ListScreen s = new ListScreen(a, "Softkeys", l -> { for (int i = 0; i < 3; i++) SettingsScreens.softRow(a, l, i); });
        return step(s, "Step 3 of 6. What should the softkeys do on the home screen?", () -> a.push(tiles(a)));
    }
    private static Screen tiles(HomeActivity a) {
        ListScreen s = SettingsScreens.tiles(a);
        return step(s, "Step 4 of 6. These nine places are your home screen. Change any of them now, or later by holding OK on a tile.", () -> a.push(keys(a)));
    }
    private static Screen keys(HomeActivity a) {
        ListScreen s = SettingsScreens.keys(a);
        return step(s, "Step 5 of 6. Hold a number key on the home screen to open something fast. Keys 1 to 9 match your tiles until you change them.", () -> a.push(access(a)));
    }
    static Screen access(HomeActivity a) {
        return new ListScreen(a, "Permissions", l -> {
            boolean home = a.isDefaultHome(), notes = NoteService.allowed(a);
            l.intro = "Step 6 of 6. Launchpad needs the first two to take over from the old home screen. The third lets it find people as you dial.";
            l.add("Make it the home app", a::askDefaultHome).icon(home ? R.drawable.ic_check : R.drawable.ic_home).value(home ? "Done" : "Not yet").tag("home");
            l.add("Notification access", a::askNotificationAccess).icon(notes ? R.drawable.ic_check : R.drawable.ic_notifications).value(notes ? "Done" : "Not yet").tag("notes");
            boolean people = a.contacts.allowed();
            l.add("Contacts", a::askContacts).icon(people ? R.drawable.ic_check : R.drawable.ic_person).value(people ? "Done" : "Optional").tag("people");
            l.add("Finish", () -> finish(a)).icon(R.drawable.ic_chevron_right).tag("finish");
        });
    }
    /** Turns a settings page into a setup step. */
    private static Screen step(ListScreen page, String intro, Runnable next) {
        page.stepIntro = intro;
        page.stepNext = next;
        page.refresh();
        page.sel = 0;
        return page;
    }

    static void finish(HomeActivity a) {
        boolean first = !a.store.flag("setup");
        a.store.flag("setup", true);
        a.home();
        if (first) a.push(tips(a));
    }

    private static Screen tips(HomeActivity a) {
        return new ListScreen(a, "You're all set", l -> {
            l.intro = "Hold OK on a tile to change it.\n\nHold # to open Launchpad settings. They're in All Apps too.\n\nHold a number to open its quick launch.\n\nThe bottom line shows what the softkeys do.";
            l.add("Go to home screen", a::pop).icon(R.drawable.ic_home);
        });
    }

    /** Fills the tiles on the very first start with whatever this phone has. */
    static void defaults(HomeActivity a) {
        Store s = a.store;
        if (s.flag("filled")) { upgrade(a); return; }
        s.flag("filled", true);
        Store.Folder f = s.newFolder("Tools");
        Slot[] tools = { a.apps.handler(new Intent(AlarmClock.ACTION_SHOW_ALARMS)), category(a, Intent.CATEGORY_APP_CALCULATOR),
            category(a, Intent.CATEGORY_APP_BROWSER), Slot.action("flash"), Slot.action("ringer"), Slot.action("wifi"), Slot.action("bluetooth"), Slot.action("launchpad") };
        for (Slot x : tools) if (x != null) f.items.add(x);
        s.save(f);
        arrange(a, Slot.folder(f.id));
    }
    /** Messages in the center, where the highlight starts, and the next most used one arrow press away. */
    private static void arrange(HomeActivity a, Slot tools) {
        Slot[] t = {
            category(a, Intent.CATEGORY_APP_MUSIC), Slot.action("dial"), category(a, Intent.CATEGORY_APP_CALENDAR),
            Slot.action("contacts"), Slot.action("messages"), Slot.action("camera"),
            category(a, Intent.CATEGORY_APP_GALLERY), tools, Slot.action("system"),
        };
        for (int i = 0; i < 9; i++) a.store.tile(i, t[i]);
        a.store.flag("layout2", true);
    }
    /** 0.1.0 started with another arrangement. Update it, but only if no tile has been touched. */
    private static void upgrade(HomeActivity a) {
        Store s = a.store;
        if (s.flag("layout2")) return;
        s.flag("layout2", true);
        Slot tools = Slot.folder("1");
        Slot[] old = {
            Slot.action("dial"), Slot.action("messages"), Slot.action("contacts"), Slot.action("camera"),
            category(a, Intent.CATEGORY_APP_GALLERY), category(a, Intent.CATEGORY_APP_MUSIC), category(a, Intent.CATEGORY_APP_CALENDAR),
            tools, Slot.action("system"),
        };
        for (int i = 0; i < 9; i++) if (!java.util.Objects.equals(old[i], s.tile(i))) return;
        arrange(a, tools);
    }
    private static Slot category(HomeActivity a, String cat) { return a.apps.handler(new Intent(Intent.ACTION_MAIN).addCategory(cat)); }
}
