package com.t9tools.launchpad;

import android.media.AudioManager;
import android.service.notification.StatusBarNotification;
import android.view.KeyEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Status row, clock, notification icons and the nine tiles. */
final class HomeScreen extends Screen {
    int sel = 4;
    private boolean moving;
    HomeScreen(HomeActivity a) { super(a); }

    private Slot[] tiles() {
        Slot[] s = new Slot[9];
        for (int i = 0; i < 9; i++) s[i] = a.store.tile(i);
        return s;
    }

    private boolean covered;                       // an open folder is in the place of the tiles
    /** All but the tiles, for a folder that is opened in their place. */
    void above(Ui ui, float top, float bottom) {
        covered = true;
        try { draw(ui, top, bottom); } finally { covered = false; }
    }
    /** The place of the tiles as last drawn, in whole pixels, which an open folder fills. */
    android.graphics.RectF place(Ui ui) {
        Theme t = ui.t;
        float x = t.m != null ? ui.px(3) : t.pc ? ui.px(2) : t.pixel ? OldPhone.room(ui) : 0, y = gridTop, end = gridBottom;
        if (t.m != null) { y -= ui.px(3); end += ui.px(2); }
        return new android.graphics.RectF(Math.round(x), Math.round(y), ui.w - Math.round(x), Math.round(end));
    }
    private void grid(Ui ui, float side, float top, float bottom) {
        gridTop = top;
        gridBottom = bottom;
        if (!covered) Grid.draw(a, ui, tiles(), sel, -1, moving, side, top, bottom);
    }

    @Override void draw(Ui ui, float top, float bottom) {
        Theme t = ui.t;
        boolean tall = bottom - top > ui.px(340);
        if (t.pc) { desktop(ui, top, bottom, tall); return; }
        ui.page = this;
        if (t.m != null) { modern(ui, top, bottom, tall); return; }
        if (t.pixel) { phone(ui, top, bottom, tall); return; }
        float y = top + ui.px(3);
        status(ui, y, t.fg, ui.px(7));
        y += ui.px(17);
        if (tall) {
            ui.text(a.time(), ui.w / 2f, y, 42, t.fg, false, Ui.C, 0);
            y += ui.lineH(42) - ui.px(3);
            ui.text(a.date(), ui.w / 2f, y, 13, t.dim, false, Ui.C, ui.w);
            y += ui.lineH(13) + ui.px(3);
            y += glance(ui, y - ui.px(2), t.fg, ui.w);
        } else {
            float hh = ui.lineH(26);
            ui.text(a.time(), ui.px(8), y, 26, t.fg, false, Ui.L, 0);
            ui.middle(a.date(), ui.w - ui.px(8), y + hh / 2, 12, t.dim, false, Ui.R, ui.w * 0.5f);
            y += hh;
            y += glance(ui, y - ui.px(2), t.fg, ui.w);
        }
        notes(ui, y, t.fg, 16);
        y += ui.px(20);
        ui.box(0, y, ui.w, ui.px(1), t.fg);
        grid(ui, 3, y + ui.px(2), bottom - ui.px(1));
    }

    // --- Old PC: a desktop with a clock window, a balloon for notifications and a tray above the taskbar
    private float gridTop, gridBottom;                         // where the tiles were last drawn, for folders to open from
    private void desktop(Ui ui, float top, float bottom, boolean tall) {
        float tray = ui.px(17), y = top + ui.px(4), pad = ui.px(5);
        List<StatusBarNotification> list = a.news();
        ui.desk = true;
        if (tall) {
            float more = a.glance.line() == null ? 0 : ui.lineH(13) + ui.px(5);
            OldPc.clock(ui, pad, y, ui.w - 2 * pad, ui.px(80), more, a.time(), a.date());
            y += ui.px(80);
            if (more > 0) glance(ui, y + ui.px(.5f), 0xFF16326E, ui.w - 4 * pad);
            y += more + ui.px(3);
        } else {
            ui.middle(a.time(), ui.px(8), y + ui.px(13), 26, OldPc.WHITE, false, Ui.L, 0);
            ui.middle(a.date(), ui.w - ui.px(8), y + ui.px(13), 12, OldPc.WHITE, false, Ui.R, ui.w * 0.5f);
            y += ui.px(26);
            y += glance(ui, y, OldPc.WHITE, ui.w) + ui.px(2);
        }
        if (!list.isEmpty()) {
            OldPc.balloon(ui, pad, y, ui.w - 2 * pad, ui.px(21));
            notes(ui, y + ui.px(1.5f), OldPc.LINK, 16);
        }
        y += ui.px(tall || !list.isEmpty() ? 24 : 0);
        OldPc.tray(ui, bottom - tray, tray);
        status(ui, bottom - tray + ui.px(1.5f), OldPc.WHITE, ui.px(7));
        grid(ui, 3, y, bottom - tray - ui.px(1));
        ui.desk = false;
    }
    /** Where the tile with this folder is, or the middle of the taskbar when it was opened some other way. */
    android.graphics.RectF tileOf(String folder, Ui ui, float bottom) {
        for (int i = 0; i < 9; i++) if (Slot.folder(folder).equals(a.store.tile(i))) {
            float m = ui.px(ui.t.m != null ? SIDE : 3), cw = (ui.w - 2 * m) / 3, ch = (gridBottom - gridTop) / 3, x = m + i % 3 * cw, y = gridTop + i / 3 * ch;
            return new android.graphics.RectF(x, y, x + cw, y + ch);
        }
        return new android.graphics.RectF(ui.w / 3f, bottom - ui.px(20), ui.w * 2 / 3f, bottom);
    }

    // --- Modern: a large clock with everything that belongs to it lined up on the left, as on today's phones
    @Override boolean overPaper() { return true; }
    private static final int SIDE = 5;             // space beside the tiles, in units
    private void modern(Ui ui, float top, float bottom, boolean tall) {
        Theme t = ui.t;
        String paper = Paper.mode(a, a.store);
        boolean own = paper.equals(Paper.OWN), glassy = !paper.equals(Paper.NONE);
        int glass = Paper.glass(a.store), blur = Paper.blur(a.store);
        Glance.Line g = a.glance.line();
        Map<String, StatusBarNotification> byApp = new LinkedHashMap<>();
        for (StatusBarNotification n : a.news()) byApp.putIfAbsent(n.getPackageName(), n);

        // Heights first: the grid's place decides how big its icons are, and their edge is what the clock lines up with.
        float y = top + ui.px(glassy ? 6 : 4), status = y, clock = y + ui.px(18), d = ui.px(tall ? 22 : 17);
        float date = clock + (tall ? ui.lineH(54) - ui.px(5) : ui.lineH(28)), glance = date + (tall ? ui.lineH(15) + ui.px(2) : 0);
        float notes = glance + (g == null ? 0 : ui.lineH(13) + ui.px(3)), end = notes + (tall || !byApp.isEmpty() ? d + ui.px(tall ? 5 : 2) : 0);
        float side = SIDE, edge = ui.px(3);
        gridTop = end + ui.px(glassy ? 7 : 0);
        gridBottom = bottom - ui.px(glassy ? 5 : 2);
        float x = Grid.left(a, ui, tiles(), side, gridTop, gridBottom), wide = ui.w - 2 * x;

        int fg = t.fg, dim = t.dim, accent = t.m.primary;
        if (glassy) {
            Paper.pane(ui, own, blur, glass, edge, top + ui.px(2), ui.w - 2 * edge, end + ui.px(1) - top - ui.px(2));
            if (!covered) Paper.pane(ui, own, blur, glass, edge, end + ui.px(4), ui.w - 2 * edge, gridBottom + ui.px(2) - end - ui.px(4));
            int back = Paper.behind(a, ui, own, glass, top, end);
            fg = Paper.ink(fg, back, 4.5); dim = Paper.ink(dim, back, 4.5); accent = Paper.ink(accent, back, 3);
            ui.halo = halo(fg, glass);
        }
        status(ui, status, fg, x);
        if (tall) {
            ui.flush(a.time(), x, clock, 54, accent, true, 0);
            ui.flush(a.date(), x, date, 15, fg, true, wide);
        } else {
            ui.flush(a.time(), x, clock, 28, accent, true, 0);
            ui.middle(a.date(), ui.w - x, clock + ui.lineH(28) / 2, 12, fg, true, Ui.R, ui.w * 0.5f);
        }
        if (g != null) {
            float mid = glance + ui.lineH(13) / 2;
            ui.glyph(g.icon, x + ui.px(6), mid, 14, accent);
            ui.middle(g.text, x + ui.px(18), mid, 13, dim, false, Ui.L, wide - ui.px(18));
        }
        float cx = x + d / 2;
        int i = 0, most = a.summary().isEmpty() ? 7 : MOST;
        for (StatusBarNotification n : byApp.values()) {
            if (i++ == most) { String more = "+" + (byApp.size() - most); ui.middle(more, cx - d / 2, notes + d / 2, 12, dim, true, Ui.L, 0); cx += ui.width(more, 12, true) + ui.px(4); break; }
            Modern.circle(ui, cx, notes + d / 2, d / 2, t.m.tonal);
            ui.icon(NoteService.icon(a, n), cx, notes + d / 2, tall ? 13 : 11, t.m.onTonal);
            cx += d + ui.px(4);
        }
        ticker(ui, cx - d / 2 + ui.px(2), ui.w - x, notes + d / 2, fg);
        if (glassy && !covered) {
            ui.over = new int[3];
            float ch = (gridBottom - gridTop) / 3;
            for (int r = 0; r < 3; r++) ui.over[r] = Paper.ink(t.fg, Paper.behind(a, ui, own, glass, gridTop + (r + .6f) * ch, gridTop + (r + 1) * ch), 4.5);
            ui.halo = halo(ui.over[0], glass);
        }
        grid(ui, side, gridTop, gridBottom);
        ui.halo = 0;
        ui.over = null;
    }
    /** The clearer the glass, the stronger the glow that keeps words apart from the picture. */
    private static int halo(int ink, int glass) {
        int strength = Math.max(0, Math.min(200, Math.round((60 - Paper.tint(glass) * 100) * 4)));
        return strength == 0 ? 0 : strength << 24 | (android.graphics.Color.luminance(ink) > 0.5 ? 0 : 0xFFFFFF);
    }

    // --- Nostalgic: laid out like the idle screen of an old phone, with the meters down the sides
    private void phone(Ui ui, float top, float bottom, boolean tall) {
        Theme t = ui.t;
        Status s = a.status;
        float room = OldPhone.room(ui), mid = top + ui.px(13), x = room + ui.px(3), wide = ui.w - 2 * room;
        OldPhone.meter(ui, true, s.airplane || s.noSim || s.noService ? 0 : OldPhone.signalSteps(s.signal), top + ui.px(6), bottom - ui.px(4));
        int lit = OldPhone.batterySteps(s.battery);
        if (s.charging && lit < 6) {               // the bars run upwards while it charges
            lit += (int) (android.os.SystemClock.uptimeMillis() / 600 % (7 - lit));
            a.redrawIn(600);
        }
        OldPhone.meter(ui, false, lit, top + ui.px(6), bottom - ui.px(4));

        // Same size and weight as the clock at the other end of the row.
        float dot = ui.dot(19), base = ui.baseline(mid, 19);
        if (!s.airplane && !s.noSim && !s.noService && !s.network.isEmpty()) { ui.middle(s.network, x, mid, 19, t.fg, true, Ui.L, 0); x += ui.width(s.network, 19, true) + 3 * dot; }
        for (int g : small(s)) x += OldPhone.symbol(ui, g, x, base, dot) + 3 * dot;
        ui.middle(a.time(), ui.w - room - ui.px(3), mid, 19, t.fg, true, Ui.R, 0);
        float y = top + ui.px(26);
        if (tall) {
            String big = s.battery >= 0 && s.battery <= 15 && !s.charging ? "Battery low" : s.airplane ? "Airplane mode" : s.noSim ? "Insert SIM card"
                : s.noService ? "No service" : s.carrier.isEmpty() ? "Launchpad" : s.carrier;
            y += ui.px(4);
            ui.middle(big, ui.w / 2f, y + ui.lineH(26) / 2, ui.width(big, 26, true) > wide ? 19 : 26, t.fg, true, Ui.C, wide);
            y += ui.lineH(26);
            ui.text(a.date() + (s.battery < 0 ? "" : "  " + s.battery + "%"), ui.w / 2f, y, 13, t.fg, false, Ui.C, wide);
            y += ui.lineH(13) + ui.px(4);
            y += glance(ui, y - ui.px(3), t.fg, wide);
            notes(ui, y, t.fg, 24);
            y += ui.px(27);
        } else y += glance(ui, y, t.fg, wide);
        if (!tall && !a.news().isEmpty()) { notes(ui, y, t.fg, 12); y += ui.px(18); }
        grid(ui, room / ui.u, y, bottom - ui.px(1));
    }
    /** The small symbols that are on now, apart from signal and battery. */
    private static List<Integer> small(Status s) {
        List<Integer> l = new java.util.ArrayList<>();
        if (s.airplane) l.add(R.drawable.ic_airplanemode_active);
        if (s.wifi >= 0) l.add(s.wifi >= 3 ? R.drawable.ic_wifi : s.wifi == 2 ? R.drawable.ic_wifi_2_bar : R.drawable.ic_wifi_1_bar);
        if (s.bluetooth) l.add(R.drawable.ic_bluetooth);
        if (s.ringer != AudioManager.RINGER_MODE_NORMAL) l.add(s.ringer == AudioManager.RINGER_MODE_VIBRATE ? R.drawable.ic_vibration : R.drawable.ic_volume_off);
        if (s.alarm) l.add(R.drawable.ic_alarm);
        return l;
    }

    private void status(Ui ui, float y, int fg, float inset) {
        Status s = a.status;
        float x = inset, mid = y + ui.px(7), step = ui.px(16);
        if (s.airplane) { ui.flat(R.drawable.ic_airplanemode_active, x + ui.px(6), mid, 13, fg); x += step; }
        else if (s.noSim) { ui.middle("No SIM", x, mid, 11, fg, false, Ui.L, 0); x += ui.width("No SIM", 11, false) + ui.px(5); }
        else {
            for (int i = 0; i < 4; i++) {          // signal bars, hollow stubs where there is none
                float bh = ui.px(4 + i * 3), bx = x + i * ui.px(4);
                boolean lit = !s.noService && i < s.signal;
                ui.box(bx, mid + ui.px(6) - (lit ? bh : ui.px(2)), ui.px(3), lit ? bh : ui.px(2), fg);
            }
            x += ui.px(19);
            String net = s.noService ? "No service" : s.network;
            if (!net.isEmpty()) { ui.middle(net, x, mid, 11, fg, true, Ui.L, 0); x += ui.width(net, 11, true) + ui.px(5); }
        }
        if (s.wifi >= 0) {
            ui.flat(s.wifi >= 3 ? R.drawable.ic_wifi : s.wifi == 2 ? R.drawable.ic_wifi_2_bar : R.drawable.ic_wifi_1_bar, x + ui.px(7), mid, 14, fg);
            x += ui.px(18);
        }
        if (s.bluetooth) { ui.flat(R.drawable.ic_bluetooth, x + ui.px(5), mid, 13, fg); x += step; }
        if (s.ringer != AudioManager.RINGER_MODE_NORMAL) {
            ui.flat(s.ringer == AudioManager.RINGER_MODE_VIBRATE ? R.drawable.ic_vibration : R.drawable.ic_volume_off, x + ui.px(6), mid, 13, fg); x += step;
        }
        if (s.alarm) ui.flat(R.drawable.ic_alarm, x + ui.px(6), mid, 13, fg);

        // battery, from the right edge
        if (ui.t.m != null) {                      // a rounded one, filled from the left
            float w = ui.px(22), h = ui.px(11), x0 = ui.w - inset - w, r = h * .4f;
            Modern.round(ui, x0, mid - h / 2, w, h, r, ui.t.m.faint);
            if (s.battery < 0) return;
            ui.c.save();
            ui.c.clipRect(x0, 0, x0 + w * s.battery / 100f, ui.h);
            Modern.round(ui, x0, mid - h / 2, w, h, r, s.battery <= 15 && !s.charging ? ui.t.m.alert : fg);
            ui.c.restore();
            ui.middle((s.charging ? "+" : "") + s.battery + "%", x0 - ui.px(4), mid, 12, fg, true, Ui.R, 0);
            return;
        }
        float bw = ui.px(20), bh = ui.px(11), bx = ui.w - ui.px(9) - bw, by = mid - bh / 2;
        ui.outline(bx, by, bw, bh, fg);
        ui.box(bx + bw, by + ui.px(3), ui.px(2), bh - ui.px(6), fg);
        if (s.battery >= 0) {
            float in = ui.px(2);
            ui.box(bx + in, by + in, (bw - 2 * in) * s.battery / 100f, bh - 2 * in, ui.t.pc ? s.battery <= 15 ? 0xFFFF6A4A : 0xFF8CF078 : fg);
            ui.middle((s.charging ? "+" : "") + s.battery + "%", bx - ui.px(4), mid, 12, fg, true, Ui.R, 0);
        }
    }

    /** The next alarm or event, centred. Returns the height it took, 0 if there is nothing to show. */
    private float glance(Ui ui, float y, int fg, float wide) {
        Glance.Line g = a.glance.line();
        if (g == null) return 0;
        float h = ui.lineH(13), icon = Math.max(ui.px(14), ui.t.pixel ? 24 : 0), gap = ui.px(5);
        float text = Math.min(ui.width(g.text, 13, false), wide - icon - gap - ui.px(8)), x = (ui.w - icon - gap - text) / 2;
        ui.flat(g.icon, x + icon / 2, y + h / 2, 14, fg);
        ui.middle(g.text, x + icon + gap, y + h / 2, 13, fg, false, Ui.L, text + 1);
        return h + ui.px(3);
    }

    private void notes(Ui ui, float y, int fg, int size) {
        List<StatusBarNotification> list = a.news();
        if (list.isEmpty()) return;
        Map<String, StatusBarNotification> byApp = new LinkedHashMap<>();
        for (StatusBarNotification n : list) byApp.putIfAbsent(n.getPackageName(), n);
        String said = a.summary();
        int show = Math.min(!said.isEmpty() ? MOST : size > 16 ? 5 : 7, byApp.size());
        String more = byApp.size() > show ? "+" + (byApp.size() - show) : "";
        float edge = ui.t.pixel ? OldPhone.room(ui) + ui.px(4) : ui.px(ui.t.pc ? 11 : 8), gap = ui.px(4);
        float step = Math.max(ui.px(size + 7), ui.t.pixel ? 28 : 0), count = more.isEmpty() ? 0 : ui.width(more, 12, true) + ui.px(4), icons = step * show + count, words = said.isEmpty() ? 0 : gap + ui.width(said, SAID, false);
        float x = Math.max(said.isEmpty() ? 0 : edge, (ui.w - icons - words) / 2) + step / 2, mid = y + ui.px(size / 2 + 1);
        int i = 0;
        for (StatusBarNotification n : byApp.values()) {
            if (i++ == show) break;
            boolean text = ui.t.pixel && n.getPackageName().equals(a.smsApp());
            ui.icon(text ? Ic.glyph(R.drawable.ic_message) : NoteService.icon(a, n), x, mid, size, fg, 0);
            x += step;
        }
        if (!more.isEmpty()) ui.middle(more, x - step / 2 + ui.px(2), mid, 12, fg, true, Ui.L, 0);
        ticker(ui, x - step / 2 + count + gap, ui.w - edge, mid, fg);
    }

    // --- the line beside the notification icons that says what they are about
    /** Icons shown beside it, and the size of its letters. */
    private static final int MOST = 3, SAID = 13;
    /** Rests before it moves, how far it goes in a second in units, and how often it comes round. Then it stays put, for the battery. */
    private static final int REST_MS = 1200, SPEED = 45, ROUNDS = 2;
    private long rolled;
    /** Has the line go round again, as there is something new or the home screen has come back. */
    void roll() { rolled = android.os.SystemClock.uptimeMillis(); }
    private void ticker(Ui ui, float x, float right, float mid, int fg) {
        String said = a.summary();
        float room = right - x, wide = ui.width(said, SAID, false);
        if (said.isEmpty()) return;
        x = Math.round(x);
        long time = android.os.SystemClock.uptimeMillis() - rolled - REST_MS;
        float round = wide + ui.px(30), speed = ui.px(SPEED) / 1000;
        if (wide <= room || time >= ROUNDS * round / speed || Modern.still()) { ui.middle(said, x, mid, SAID, fg, false, Ui.L, room); return; }
        float off = Math.max(0, time) * speed % round;
        if (ui.t.pixel) {                          // by whole dots
            float dot = Math.max(1, ui.dot(SAID));
            off = (int) (off / dot) * dot;
            a.rollIn(time < 0 ? -time : (long) Math.ceil(dot / speed));
        } else a.rollIn(time < 0 ? -time : 0);
        ui.c.save();
        ui.c.clipRect(x, mid - ui.px(14), right, mid + ui.px(14));
        ui.middle(said, x - off, mid, SAID, fg, false, Ui.L, 0);
        if (off + room > round) ui.middle(said, x - off + round, mid, SAID, fg, false, Ui.L, 0);       // it follows itself
        ui.c.restore();
    }

    @Override boolean holds(int code) { return !moving && (pad(code) >= 0 || code == KeyEvent.KEYCODE_DPAD_CENTER); }
    @Override void held(int code) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER) a.push(options()); else a.quickLaunch(pad(code));
    }

    @Override boolean key(int code) {
        if (Grid.isArrow(code)) {
            int to = Grid.step(sel, code);
            if (moving) { Slot x = a.store.tile(sel); a.store.tile(sel, a.store.tile(to)); a.store.tile(to, x); }
            sel = to;
            return true;
        }
        if (code == KeyEvent.KEYCODE_DPAD_CENTER) {
            if (moving) { moving = false; return true; }
            Slot s = a.store.tile(sel);
            if (s == null) choose(sel); else a.actions.run(s);
            return true;
        }
        if (code == KeyEvent.KEYCODE_BACK) { moving = false; return true; }   // home is the last page
        int k = pad(code);
        if (k < 0) return false;
        switch (a.store.get("digits", "pad")) {
            case "pad": a.push(new DialScreen(a, padName(k))); break;
            case "dialer": a.actions.start(new android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.fromParts("tel", padName(k), null))); break;
            case "tile": if (k >= 1 && k <= 9) { sel = k - 1; if (a.store.tile(sel) != null) a.actions.run(a.store.tile(sel)); } break;
        }
        return true;
    }

    private void choose(int i) {
        a.push(new SlotPicker(a, "Tile " + (i + 1), s -> { a.store.tile(i, s); a.home(); }));
    }

    /** The Home key puts down a tile that is being moved. */
    void settle() { moving = false; }

    private Screen options() {
        int i = sel;
        Slot s = a.store.tile(i);
        String name = a.actions.name(s);
        return new ListScreen(a, s == null ? "Tile " + (i + 1) : name == null ? "Missing app" : name, l -> {
            if (s != null && s.is(Slot.FOLDER) && a.store.folder(s.arg) != null)
                l.add("Edit folder", () -> { a.pop(); FolderScreen f = new FolderScreen(a, s.arg); a.push(f); a.push(f.options()); }).icon(R.drawable.ic_edit);
            l.add(s == null ? "Add app, folder or action" : "Change", () -> choose(i)).icon(R.drawable.ic_add);
            if (s != null) {
                l.add("Move", () -> { a.pop(); moving = true; }).icon(R.drawable.ic_open_in_new).sub("Use the arrows, then OK");
                l.add("Remove from tile", () -> { a.store.tile(i, null); a.pop(); }).icon(R.drawable.ic_delete);
                if (s.is(Slot.APP) && a.apps.find(s.arg) != null) l.add("App info", () -> a.appInfo(a.apps.find(s.arg).pkg())).icon(R.drawable.ic_info);
            }
            l.add("Launchpad settings", () -> { a.pop(); a.push(SettingsScreens.main(a)); }).icon(R.drawable.ic_settings).sub("Or hold # on the home screen");
        });
    }

    @Override String softLabel(int slot) {
        if (moving) return slot == SoftKeys.CENTER ? "Done" : "";
        Slot s = a.store.soft(slot);
        if (s == null) return slot == SoftKeys.CENTER ? (a.store.tile(sel) == null ? "Add" : "Open") : "";
        if (s.equals(Slot.action("nothing"))) return "";
        if (s.equals(Slot.action("notes"))) { int n = a.news().size(); return n == 0 ? "Notifications" : "Notifs (" + n + ")"; }
        String name = a.actions.name(s);
        return name == null ? "" : name;
    }
    @Override void soft(int slot) {
        if (moving) { if (slot == SoftKeys.CENTER) moving = false; return; }
        Slot s = a.store.soft(slot);
        if (s != null) a.actions.run(s);
        else if (slot == SoftKeys.CENTER) a.ok();
        else a.push(new SlotPicker(a, slot == SoftKeys.LEFT ? "Left softkey" : "Right softkey", x -> { a.store.softOrSwap(slot, x); a.home(); }).forSoftkey());
    }
    @Override void refresh() { if (a.top() != this) moving = false; }
    @Override String spoken() {
        Slot s = a.store.tile(sel);
        String n = a.actions.name(s);
        int b = a.badge(s);
        return (n == null ? "Empty tile " + (sel + 1) : n) + (b > 0 ? ". " + b + " notifications" : "");
    }
}
