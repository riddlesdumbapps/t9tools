package com.t9tools.launchpad;

import android.content.Intent;
import android.provider.Settings;
import java.util.function.IntConsumer;

/** Launchpad settings, and the pages shared with first-time setup. */
final class SettingsScreens {
    static final String[] SOFT = { "Left softkey", "Middle softkey", "Right softkey" };

    static ListScreen main(HomeActivity a) {
        return new ListScreen(a, "Launchpad settings", l -> {
            l.add("Theme", () -> a.push(theme(a, a::pop))).icon(R.drawable.ic_palette).value(Theme.name(a.store.theme()));
            l.add("Quick launch keys", () -> a.push(keys(a))).icon(R.drawable.ic_dialpad).sub("Hold a number to open something");
            l.add("PTT button", () -> a.push(ptt(a))).icon(R.drawable.ic_mic).sub("Hold the side button to open something").value(Ptt.slot(a.store) == null ? "Off" : "On");
            l.add("Softkeys", () -> a.push(softkeys(a))).icon(R.drawable.ic_keyboard).sub("What they do, and which keys they are");
            l.add("Home screen tiles", () -> a.push(tiles(a))).icon(R.drawable.ic_home);
            l.add("All Apps", () -> a.push(new AppsLook(a))).icon(R.drawable.ic_apps).sub("List or grid, and how big").value(AppsLook.name(a.store));
            l.add("Quick settings page", () -> a.push(QuickScreen.options(a))).icon(R.drawable.ic_tune).sub("What it shows, tiles or list, and size");
            l.add("Backup and restore", () -> a.push(Backup.page(a))).icon(R.drawable.ic_download).sub("Keep your setup safe in a file");
            l.add("Notification access", a::askNotificationAccess).icon(R.drawable.ic_notifications).value(NoteService.allowed(a) ? "On" : "Off");
            l.add("Contact access", a::askContacts).icon(R.drawable.ic_person).value(a.contacts.allowed() ? "On" : "Off").sub("Finds people as you dial");
            l.add("Default home app", a::askDefaultHome).icon(R.drawable.ic_check).value(a.isDefaultHome() ? "Launchpad" : "Not set");
            l.header("Display");
            if (a.store.theme().equals(Theme.MODERN)) {
                l.add("Modern colour", () -> a.push(colors(a))).value(Modern.COLOR_NAMES[java.util.Arrays.asList(Modern.COLORS).indexOf(a.store.get("modcolor", Modern.WALLPAPER))]);
                l.add("Wallpaper", () -> a.push(paper(a))).value(paperName(a));
                l.add("Frosted glass", () -> a.push(new FrostLook(a))).value(Frost.glass(a.store) + "%").sub("How clear and how blurred it is");
                choice(a, l, "Modern background", "modlight", "auto", new String[] { "auto", "light", "dark" }, new String[] { "Same as phone", "Light", "Dark" });
            }
            l.add("Animations", () -> a.push(motions(a))).value(motionKey(a) == null ? "" : moves(a) ? "On" : "Off").sub("What moves when pages and apps open");
            l.add("Glance line", () -> a.push(glance(a))).value(GLANCE[java.util.Arrays.asList(MODES).indexOf(a.glance.mode())]).sub("Your next alarm or event, under the date");
            choice(a, l, "Notification summary", "notetext", "on", new String[] { "on", "off" }, new String[] { "On", "Off" });
            l.rows.get(l.rows.size() - 1).sub("Who wrote, next to the icons under the clock");
            choice(a, l, "Text size", "text", "1", new String[] { "1", "1.15" }, new String[] { "Normal", "Large" });
            choice(a, l, "App icons", a.iconsKey(), "simple", new String[] { "simple", "own" }, a.iconsKey().equals("modicons") ? new String[] { "Match theme", "App's own" } : new String[] { "No colour", "In colour" });
            choice(a, l, "Clock", "clock", "auto", new String[] { "auto", "12", "24" }, new String[] { "Same as phone", "12 hour", "24 hour" });
            choice(a, l, "Softkey labels", "softbar", "own", new String[] { "own", "phone" }, new String[] { "Launchpad's", "Phone's" });
            choice(a, l, "Theme sounds", "sounds", "off", new String[] { "off", "soft", "on" }, new String[] { "Off", "Soft", "Normal" });
            l.rows.get(l.rows.size() - 1).sub(Sounds.has(a.store.theme()) ? "Silent when the phone is on vibrate" : "In Nostalgic and Old PC");
            l.header("Keypad");
            choice(a, l, "Tap a number to", "digits", "pad", new String[] { "pad", "dialer", "tile", "off" },
                new String[] { "Dial", "Open phone app", "Open that tile", "Do nothing" });
            choice(a, l, "Hold time", "hold", "500", new String[] { "350", "500", "800" }, new String[] { "Short", "Normal", "Long" });
            l.header("More");
            l.add("Hidden apps", () -> { AppsScreen s = new AppsScreen(a, "Hidden apps", null); s.onlyHidden = true; s.refresh(); a.push(s); }).icon(R.drawable.ic_lock)
                .value(String.valueOf(a.store.hidden().size()));
            l.add("Key test", () -> a.push(new KeyTestScreen(a))).icon(R.drawable.ic_keyboard).sub("See what each button sends");
            l.add("Run setup again", () -> a.push(Setup.welcome(a))).icon(R.drawable.ic_edit);
            l.add("About", () -> a.push(about(a))).icon(R.drawable.ic_info);
        });
    }

    /** A row that goes through its values both ways with left and right, or onwards with OK. */
    private static void turn(HomeActivity a, ListScreen l, String label, String key, String now, String[] ids, String[] names) {
        int i = Math.max(0, java.util.Arrays.asList(ids).indexOf(now)), n = ids.length;
        java.util.function.IntConsumer set = d -> { a.store.put(key, ids[(i + d + n) % n]); a.reload(); };
        l.add(label, () -> set.accept(1)).tag(key).value("\u2039 " + names[i] + " \u203A").adjust = set;
    }
    /** Where this theme keeps whether its own pages move, or null if they never do. */
    private static String motionKey(HomeActivity a) { return a.ui.t.m != null ? "modanim" : a.ui.t.pc ? "pcmotion" : null; }
    private static boolean moves(HomeActivity a) { return motionKey(a) != null && !a.store.get(motionKey(a), "on").equals("none"); }
    /** Opening an app has its own animation in every theme; in Modern so does each kind of page. */
    static ListScreen motions(HomeActivity a) {
        return new ListScreen(a, "Animations", l -> {
            boolean on = moves(a), modern = a.ui.t.m != null;
            l.hint = "Left and right to change";
            l.okLabel = "Change";
            l.intro = "";
            if (motionKey(a) != null) {
                turn(a, l, "Animations", motionKey(a), on ? "on" : "none", new String[] { "on", "none" }, new String[] { "On", "Off" });
                if (!on) { l.intro = "Nothing moves. This uses the least battery."; return; }
                turn(a, l, "Animation speed", "motionspeed", Modern.speed(a.store), Modern.SPEEDS, Modern.SPEED_NAMES);
                l.header("When these open");
            }
            turn(a, l, "Apps", "appmotion", a.store.get("appmotion", "phone"), Modern.APP_MOTIONS, Modern.APP_MOTION_NAMES);
            if (modern) for (int i = 0; i < Modern.MOVERS.length; i++) {
                String k = Modern.MOVERS[i];
                String[] ids = Modern.MOTIONS, names = Modern.MOTION_NAMES;
                if (k.equals("motfolder")) { ids = new String[] { "tile", "none" }; names = new String[] { "From their tile", "None" }; }
                turn(a, l, Modern.MOVER_NAMES[i], k, Modern.motion(a.store, k), ids, names);
            }
        });
    }

    private static final String[] MODES = { Glance.OFF, Glance.ALARM, Glance.EVENT, Glance.FIRST }, GLANCE = { "Off", "Next alarm", "Next event", "Whichever is first" };
    static ListScreen glance(HomeActivity a) {
        ListScreen s = new ListScreen(a, "Glance line", l -> {
            l.intro = "One line under the date on the home screen. It hides when nothing is coming up in the next week.";
            for (int i = 0; i < MODES.length; i++) {
                String m = MODES[i];
                l.add(GLANCE[i], () -> pickGlance(a, m)).tag(m).ticked = m.equals(a.glance.mode());
            }
            if (!a.glance.allowed() && (a.glance.mode().equals(Glance.EVENT) || a.glance.mode().equals(Glance.FIRST)))
                l.add("Allow calendar", () -> a.askCalendar()).icon(R.drawable.ic_event).sub("Needed to show events").tag("allow");
        });
        s.sel = java.util.Arrays.asList(MODES).indexOf(a.glance.mode());
        return s;
    }
    private static void pickGlance(HomeActivity a, String m) {
        a.store.put("glance", m);
        if ((m.equals(Glance.EVENT) || m.equals(Glance.FIRST)) && !a.glance.allowed()) { a.askCalendar(); a.refreshAll(); }
        else a.pop();
    }

    /** A row that steps through its values with OK. */
    private static void choice(HomeActivity a, ListScreen l, String label, String key, String def, String[] ids, String[] names) {
        int i = Math.max(0, java.util.Arrays.asList(ids).indexOf(a.store.get(key, def)));
        l.add(label, () -> { a.store.put(key, ids[(i + 1) % ids.length]); a.reload(); }).value(names[i]);
    }

    /** Each theme is previewed as it is highlighted; Back returns to the old one. */
    static ListScreen theme(HomeActivity a, Runnable next) {
        String before = a.store.theme();
        ListScreen s = new ListScreen(a, "Theme", l -> {
            for (String id : Theme.ALL)
                l.add(Theme.name(id), () -> { a.setThemeId(id); next.run(); }).tag(id)
                    .sub(id.equals(Theme.MINIMAL) ? "Black on white" : id.equals(Theme.DARK) ? "White on black" : id.equals(Theme.MODERN) ? "Material You: soft, round and colourful" : id.equals(Theme.OLD_PC) ? "A desktop from the year 2000" : "Green screen, block letters");
        }) {
            @Override void move(int to) { super.move(to); a.setThemeId((String) rows.get(to).tag); }
            @Override boolean key(int code) {
                if (code == android.view.KeyEvent.KEYCODE_BACK) a.setThemeId(before);
                return super.key(code);
            }
        };
        s.sel = java.util.Arrays.asList(Theme.ALL).indexOf(before);
        return s;
    }

    private static final String[] PAPERS = { Paper.NONE, Paper.PHONE, Paper.OWN }, PAPER_NAMES = { "None", "Phone's", "My picture" };
    private static String paperName(HomeActivity a) {
        String mode = Paper.mode(a, a.store);
        int i = java.util.Arrays.asList(Paper.PICS).indexOf(Paper.pic(a.store));
        return mode.equals(Paper.OWN) && i >= 0 ? Paper.PIC_NAMES[i] : PAPER_NAMES[java.util.Arrays.asList(PAPERS).indexOf(mode)];
    }
    static ListScreen paper(HomeActivity a) {
        return new ListScreen(a, "Wallpaper", l -> {
            String now = Paper.mode(a, a.store);
            l.intro = "Shows behind the clock and the icons.";
            boolean ours = now.equals(Paper.OWN) && !Paper.pic(a.store).isEmpty();
            l.add("Wallpapers", () -> a.push(new GalleryScreen(a))).icon(R.drawable.ic_palette).sub(ours ? paperName(a) : "Ten that come with Launchpad").tag("gallery").ticked = ours;
            l.add("Choose a picture", a::pickPaper).icon(R.drawable.ic_photo).sub("From your gallery or files").tag(Paper.OWN).ticked = now.equals(Paper.OWN) && !ours;
            l.add("Phone's wallpaper", () -> setPaper(a, Paper.PHONE)).icon(R.drawable.ic_phone).sub("The one set in phone settings").tag(Paper.PHONE).ticked = now.equals(Paper.PHONE);
            l.add("None", () -> setPaper(a, Paper.NONE)).icon(R.drawable.ic_clear).sub("A plain background").tag(Paper.NONE).ticked = now.equals(Paper.NONE);
            if (!now.equals(Paper.NONE)) l.add("Adjust the glass", () -> a.push(new GlassScreen(a))).icon(R.drawable.ic_tune).sub(now.equals(Paper.OWN) || Paper.phoneBlurs(a) ? "Opacity and blur" : "Opacity").tag("glass");
        });
    }
    /** A new wallpaper brings its colours with it, and goes straight on to the glass in front of it. */
    static void setPaper(HomeActivity a, String mode) {
        a.store.put("modpaper", mode);
        if (!mode.equals(Paper.NONE)) a.store.put("modcolor", Modern.WALLPAPER);
        a.reload();
        if (!mode.equals(Paper.NONE)) a.push(new GlassScreen(a));
    }

    /** Colours preview as they are highlighted, like themes. */
    static ListScreen colors(HomeActivity a) {
        String before = a.store.get("modcolor", Modern.WALLPAPER);
        ListScreen s = new ListScreen(a, "Modern colour", l -> {
            for (int i = 0; i < Modern.COLORS.length; i++)
                l.add(Modern.COLOR_NAMES[i], a::pop).tag(Modern.COLORS[i]).sub(i == 0 ? "Changes when you change your wallpaper" : "").ticked = Modern.COLORS[i].equals(before);
        }) {
            @Override void move(int to) { super.move(to); a.store.put("modcolor", (String) rows.get(to).tag); a.reload(); }
            @Override boolean key(int code) {
                if (code == android.view.KeyEvent.KEYCODE_BACK) { a.store.put("modcolor", before); a.reload(); }
                return super.key(code);
            }
        };
        s.sel = java.util.Arrays.asList(Modern.COLORS).indexOf(before);
        return s;
    }

    /** The push-to-talk button on the side: what it opens, and how long it has to be held. */
    static ListScreen ptt(HomeActivity a) {
        return new ListScreen(a, "PTT button", l -> {
            Slot s = Ptt.slot(a.store);
            String name = a.actions.name(s);
            l.intro = "Opens something when you hold the side button, also with the phone closed. Shorter presses do nothing.";
            ListScreen.Row r = l.add("Opens", () -> a.push(new SlotPicker(a, "PTT button", x -> { Ptt.assign(a, a.store, x); a.popTo(l); }).clearable("Nothing")))
                .value(s == null ? "Nothing" : name == null ? "Missing" : name);
            r.icon(s == null ? Ic.glyph(R.drawable.ic_add) : a.actions.icon(s));
            if (s == null) return;
            choice(a, l, "Hold for", "ptthold", "2500", new String[] { "2000", "2500", "3000", "4000" }, new String[] { "2 seconds", "2.5 seconds", "3 seconds", "4 seconds" });
            l.rows.get(l.rows.size() - 1).icon(R.drawable.ic_schedule);
            l.header("Needed once, in the phone's settings");
            l.add("Phone settings", () -> a.actions.start(new Intent(Settings.ACTION_SETTINGS))).icon(R.drawable.ic_settings).body(java.util.Collections.singletonList(
                "System > Programmable keys > Select PTT Key app > Launchpad PTT. Set the phone's own hold delay to its shortest."), 0);
            l.header("If it doesn't work");
            l.add("Button check", () -> a.push(new PttScreen(a))).icon(R.drawable.ic_info).sub("See what the button sends");
        });
    }

    static ListScreen keys(HomeActivity a) {
        return new ListScreen(a, "Quick launch", l -> {
            l.intro = "Hold a key on the home screen to open what is set here. Keys 1 to 9 match your tiles until you change them.";
            for (int k : new int[] { 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 0, 11 }) keyRow(a, l, k);
        }) {
            /** Pressing a key jumps to its row. */
            @Override boolean key(int code) {
                int k = pad(code);
                if (k < 0) return super.key(code);
                for (int i = 0; i < rows.size(); i++) if (Integer.valueOf(k).equals(rows.get(i).tag)) sel = i;
                return true;
            }
        };
    }
    private static void keyRow(HomeActivity a, ListScreen l, int k) {
        Slot own = a.store.key(k), s = a.store.keyOrDefault(k);
        String name = a.actions.name(s);
        ListScreen.Row r = l.add("Hold " + Screen.padName(k), () -> a.push(assign(a, k, l))).tag(k)
            .value(s == null ? "Not set" : name == null ? "Missing" : own == null && k >= 1 && k <= 9 ? "Tile: " + name : name);
        if (s != null) r.icon(a.actions.icon(s)); else r.icon(R.drawable.ic_add);
    }
    static Screen assign(HomeActivity a, int k, Screen backTo) {
        return new SlotPicker(a, "Hold " + Screen.padName(k), s -> { a.store.key(k, s); a.popTo(backTo); })
            .clearable(k >= 1 && k <= 9 ? "Same as tile " + k : k == 11 ? "Launchpad settings" : "Not set");
    }
    static Screen tilePicker(HomeActivity a, Slot put, Runnable done) {
        return new ListScreen(a, "Which tile?", l -> {
            for (int i = 0; i < 9; i++) {
                int n = i;
                Slot s = a.store.tile(i);
                String name = a.actions.name(s);
                l.add("Tile " + (i + 1), () -> { a.store.tile(n, put); a.toast("Added to tile " + (n + 1)); done.run(); })
                    .value(s == null ? "Empty" : name == null ? "Missing" : name);
            }
        });
    }
    static Screen keyPicker(HomeActivity a, IntConsumer done) {
        return new ListScreen(a, "Which key?", l -> {
            l.intro = "Press the key, or choose it below.";
            for (int k : new int[] { 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 0, 11 }) {
                String n = a.actions.name(a.store.keyOrDefault(k));
                l.add("Key " + Screen.padName(k), () -> done.accept(k)).value(n == null ? "Not set" : n);
            }
        }) {
            @Override boolean key(int code) {
                if (pad(code) < 0) return super.key(code);
                done.accept(pad(code));
                return true;
            }
        };
    }

    static ListScreen softkeys(HomeActivity a) {
        return new ListScreen(a, "Softkeys", l -> {
            l.header("On the home screen");
            for (int i = 0; i < 3; i++) softRow(a, l, i);
            l.header("Buttons");
            l.add("Detect softkeys", () -> a.push(new LearnScreen(a, SoftKeys.LEFT, () -> { a.toast("Softkeys saved"); a.popTo(l); })))
                .icon(R.drawable.ic_keyboard).sub("If a softkey does nothing or the wrong thing");
        });
    }
    static void softRow(HomeActivity a, ListScreen l, int i) {
        Slot s = a.store.soft(i);
        String n = a.actions.name(s);
        l.add(SOFT[i], () -> a.push(new SlotPicker(a, SOFT[i], x -> {
                int other = a.store.softOrSwap(i, x);
                a.popTo(l);
                if (other >= 0) a.toast("Swapped with the " + SOFT[other].toLowerCase(java.util.Locale.ROOT));
            }).forSoftkey().clearable(i == SoftKeys.CENTER ? "Same as OK" : "Not set")))
            .value(s == null ? (i == SoftKeys.CENTER ? "Same as OK" : "Not set") : n == null ? "Missing" : n);
    }

    static ListScreen tiles(HomeActivity a) {
        return new ListScreen(a, "Home screen tiles", l -> {
            for (int i = 0; i < 9; i++) {
                int n = i;
                Slot s = a.store.tile(i);
                String name = a.actions.name(s);
                ListScreen.Row r = l.add("Tile " + (i + 1), () -> a.push(new SlotPicker(a, "Tile " + (n + 1), x -> { a.store.tile(n, x); a.popTo(l); }).clearable("Empty")));
                r.value(s == null ? "Empty" : name == null ? "Missing" : name);
                if (s != null) r.icon(a.actions.icon(s)); else r.icon(R.drawable.ic_add);
            }
        });
    }

    private static Screen about(HomeActivity a) {
        return new ListScreen(a, "About", l -> {
            String v = "";
            try { v = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName; } catch (android.content.pm.PackageManager.NameNotFoundException e) { /* our own package */ }
            l.intro = "Launchpad " + v + "\nBy T9Tools\n\nPixel font: Jersey 10, SIL Open Font License.\nIcons: Material Icons, Apache License 2.0.";
            l.add("App info", () -> a.appInfo(a.getPackageName())).icon(R.drawable.ic_info);
            l.add("Phone settings", () -> a.actions.start(new Intent(Settings.ACTION_SETTINGS))).icon(R.drawable.ic_settings);
        });
    }
}
