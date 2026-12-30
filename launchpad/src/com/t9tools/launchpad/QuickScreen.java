package com.t9tools.launchpad;

import android.app.NotificationManager;
import android.content.Intent;
import android.location.LocationManager;
import android.media.AudioManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * The launcher's own quick settings. The phone's pull-down panel can't be relied on: on the X320 the request to
 * open it is accepted and nothing happens. Android lets an app change some of these itself; for the rest
 * (Wi-Fi, Bluetooth, mobile data, airplane mode) the row shows the state and opens the phone's page.
 */
final class QuickScreen extends ListScreen {
    QuickScreen(HomeActivity a) { super(a, "Quick settings", null); live = true; Frost.forget(); }

    static String name(HomeActivity a, String id) {
        switch (id) {
            case "brightness": return "Brightness";
            case "flash": return "Flashlight";
            case "sound": return "Sound";
            case "dnd": return "Do not disturb";
            case "ringvol": return "Ringer volume";
            case "mediavol": return "Media volume";
            case "wifi": return "Wi-Fi";
            case "bluetooth": return "Bluetooth";
            case "data": return "Mobile data";
            case "airplane": return "Airplane mode";
            case "location": return "Location";
            case "saver": return "Battery saver";
            case "settings": return "All phone settings";
        }
        String n = a.actions.name(Slot.parse(id));     // something the user added
        return n == null ? "Missing" : n;
    }
    static Ic icon(HomeActivity a, String id) {
        switch (id) {
            case "brightness": return Ic.glyph(R.drawable.ic_wb_sunny);
            case "flash": return Ic.glyph(R.drawable.ic_flashlight_on);
            case "sound": {
                int r = a.status.ringer;
                return Ic.glyph(r == AudioManager.RINGER_MODE_NORMAL ? R.drawable.ic_volume_up : r == AudioManager.RINGER_MODE_VIBRATE ? R.drawable.ic_vibration : R.drawable.ic_volume_off);
            }
            case "dnd": return Ic.glyph(R.drawable.ic_do_not_disturb_on);
            case "ringvol": return Ic.glyph(R.drawable.ic_notifications);
            case "mediavol": return Ic.glyph(R.drawable.ic_music_note);
            case "wifi": return Ic.glyph(R.drawable.ic_wifi);
            case "bluetooth": return Ic.glyph(R.drawable.ic_bluetooth);
            case "data": return Ic.glyph(R.drawable.ic_signal_cellular_alt);
            case "airplane": return Ic.glyph(R.drawable.ic_airplanemode_active);
            case "location": return Ic.glyph(R.drawable.ic_place);
            case "saver": return Ic.glyph(R.drawable.ic_battery_saver);
            case "settings": return Ic.glyph(R.drawable.ic_settings);
        }
        Slot s = Slot.parse(id);
        return s == null ? Ic.glyph(R.drawable.ic_android) : a.actions.icon(s);
    }

    @Override void fill() {
        scale = QuickLook.scale(a.store);
        for (String id : a.store.quick()) {
            Row r = add(name(a, id), null).icon(icon(a, id)).tag(id);
            wire(r, id);
        }
        empty = "Nothing here. Press Edit to choose what to show.";
    }
    @Override void refresh() { super.refresh(); hints(); }
    private void hints() { hint = current() == null ? "" : current().adjust != null ? "Left and right to change" : current().value.endsWith(PAGE) ? "Opens the phone's settings" : ""; }
    /** Marks rows that lead to one of the phone's own pages. */
    private static final String PAGE = " \u203A";

    private void wire(Row r, String id) {
        Status s = a.status;
        AudioManager am = a.getSystemService(AudioManager.class);
        NotificationManager nm = a.getSystemService(NotificationManager.class);
        switch (id) {
            case "brightness": r.ok = () -> brighten(10); adjustable(r, brightness() + "%", d -> brighten(d * 10)); break;
            case "flash": r.ok = () -> a.actions.run(Slot.action("flash")); r.value(onOff(a.actions.torchOn())); break;
            case "sound":
                r.ok = () -> a.actions.run(Slot.action("ringer"));
                r.value(s.ringer == AudioManager.RINGER_MODE_NORMAL ? "Ring" : s.ringer == AudioManager.RINGER_MODE_VIBRATE ? "Vibrate" : "Silent");
                break;
            case "dnd": {
                boolean on = nm.getCurrentInterruptionFilter() > NotificationManager.INTERRUPTION_FILTER_ALL;
                r.ok = () -> dnd(nm, !on);
                r.value(onOff(on));
                break;
            }
            case "ringvol": volume(r, am, AudioManager.STREAM_RING); break;
            case "mediavol": volume(r, am, AudioManager.STREAM_MUSIC); break;
            case "wifi": {
                WifiManager wm = a.getApplicationContext().getSystemService(WifiManager.class);
                page(r, Settings.ACTION_WIFI_SETTINGS, s.wifi >= 0 ? "Connected" : onOff(wm != null && wm.isWifiEnabled()));
                break;
            }
            case "bluetooth": page(r, Settings.ACTION_BLUETOOTH_SETTINGS, onOff(s.bluetooth)); break;
            case "data": page(r, Settings.ACTION_DATA_ROAMING_SETTINGS, mobileData()); break;
            case "airplane": page(r, Settings.ACTION_AIRPLANE_MODE_SETTINGS, onOff(s.airplane)); break;
            case "location": {
                LocationManager lm = a.getSystemService(LocationManager.class);
                page(r, Settings.ACTION_LOCATION_SOURCE_SETTINGS, lm != null && Build.VERSION.SDK_INT >= 28 ? onOff(lm.isLocationEnabled()) : "");
                break;
            }
            case "saver": page(r, Settings.ACTION_BATTERY_SAVER_SETTINGS, onOff(a.getSystemService(android.os.PowerManager.class).isPowerSaveMode())); break;
            case "settings": page(r, Settings.ACTION_SETTINGS, ""); break;
            default: r.ok = () -> a.actions.run(Slot.parse(id));
        }
    }
    private void page(Row r, String action, String state) { r.ok = () -> open(action); r.value(state + PAGE); }

    @Override String softLabel(int slot) { return slot == SoftKeys.LEFT ? "View" : slot == SoftKeys.RIGHT ? "Edit" : super.softLabel(slot); }
    @Override void soft(int slot) { if (slot == SoftKeys.LEFT) a.push(new QuickLook(a)); else if (slot == SoftKeys.RIGHT) a.push(new QuickEditScreen(a)); else super.soft(slot); }
    static Screen options(HomeActivity a) {
        return new ListScreen(a, "Quick settings page", l -> {
            l.add("Choose and order", () -> a.push(new QuickEditScreen(a))).icon(R.drawable.ic_edit).sub("What the page shows");
            l.add("View and size", () -> a.push(new QuickLook(a))).icon(R.drawable.ic_text_fields).sub(a.ui.t.m != null ? "Tiles or list, and frosted glass" : "Tiles or list");
        });
    }

    // --- as tiles: two side by side, with whatever is set by degrees as a bar over the whole width
    private static final int[] ACROSS = { 2, 2, 2, 1 };
    private static final float[] TILE = { 36, 42, 66, 52 }, BAR = { 28, 34, 44, 52 }, NAME = { 12.5f, 13.5f, 16, 21 }, STATE = { 11, 11.5f, 13, 15 }, ICON = { 17, 20, 25, 32 };
    private int column;                            // where up and down stay after passing something wide
    private float scrolled;

    /** Which rows share a line. A tile with nobody next to it takes the whole line. */
    private List<int[]> lines() {
        int across = ACROSS[QuickLook.tileSize(a.store)];
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            boolean two = across == 2 && rows.get(i).adjust == null && i + 1 < rows.size() && rows.get(i + 1).adjust == null;
            out.add(two ? new int[] { i, ++i } : new int[] { i });
        }
        return out;
    }
    private int lineOf(List<int[]> lines, int row) {
        for (int i = 0; i < lines.size(); i++) if (lines.get(i)[lines.get(i).length - 1] >= row) return i;
        return 0;
    }
    @Override boolean key(int code) {
        if (!Grid.isArrow(code) || rows.isEmpty() || !QuickLook.tiles(a)) return super.key(code);
        List<int[]> lines = lines();
        int at = lineOf(lines, sel);
        int[] line = lines.get(at);
        boolean side = code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT;
        if (side && line.length == 1) return super.key(code);          // changes a bar
        if (side) column = 1 - (sel - line[0]);
        else {
            if (line.length == 2) column = sel - line[0];
            line = lines.get(Math.floorMod(at + (code == KeyEvent.KEYCODE_DPAD_UP ? -1 : 1), lines.size()));
        }
        move(line[Math.min(column, line.length - 1)]);
        return true;
    }

    @Override boolean overPaper() { return Frost.on(a); }
    @Override void draw(Ui ui, float top, float bottom) {
        Frost.begin(a, ui, top, bottom);
        if (rows.isEmpty() || !QuickLook.tiles(a)) super.draw(ui, top, bottom);
        else {
            float y = ui.title(title, a.time(), top, bottom), h = ui.lineH(11) + ui.px(4);
            if (ui.t.pc) bottom -= ui.px(2);
            if (!hint.isEmpty()) ui.hint(hint, bottom - h, h);
            drawTiles(ui, y + ui.px(2), bottom - h);
        }
        ui.frost = false;
    }
    void drawTiles(Ui ui, float top, float bottom) {
        int size = QuickLook.tileSize(a.store);
        List<int[]> lines = lines();
        float gap = ui.px(4), edge = ui.px(8), wide = ui.w - 2 * edge;
        float tile = Math.max(ui.px(TILE[size]), ui.lineH(NAME[size]) + ui.lineH(STATE[size]) + ui.px(size == 2 ? 18 : 6)), bar = Math.max(ui.px(BAR[size]), ui.lineH(NAME[size]) + ui.px(6));
        float total = gap, from = 0, to = 0;
        int now = sel < 0 ? -1 : lineOf(lines, sel);
        for (int i = 0; i < lines.size(); i++) {
            float h = rows.get(lines.get(i)[0]).adjust != null ? bar : tile;
            if (i == now) { from = total; to = total + h; }
            total += h + gap;
        }
        float room = bottom - top;
        // The line next to the selected one stays partly in view, to show that there is more.
        scrolled = now < 0 ? 0 : Math.max(0, Math.min(total - room, Math.max(to + ui.px(16) - room, Math.min(scrolled, from - ui.px(16)))));
        ui.c.save();
        ui.c.clipRect(0, top, ui.w, bottom);
        float y = top + gap - scrolled;
        for (int[] line : lines) {
            boolean slides = rows.get(line[0]).adjust != null;
            float h = slides ? bar : tile, w = (wide - (line.length - 1) * gap) / line.length;
            if (y + h + gap > top && y - gap < bottom) for (int c = 0; c < line.length; c++)
                tile(ui, rows.get(line[c]), line[c] == sel, slides, size, edge + c * (w + gap), y, w, h);
            y += h + gap;
        }
        ui.c.restore();
        if (total > room) {
            float thumb = room * room / total, at = top + (room - thumb) * scrolled / (total - room);
            if (ui.t.m != null) Modern.round(ui, ui.w - ui.px(4), at, ui.px(3), thumb, ui.px(1.5f), ui.t.m.faint);
            else if (ui.t.pc) OldPc.thumb(ui, top, bottom, at, thumb);
            else ui.box(ui.w - ui.px(3), at, ui.px(3), thumb, ui.t.fg);
        }
    }
    /** Whether a tile is lit. */
    private static boolean lit(Row r) { return r.value.startsWith("On") || r.value.startsWith("Connected") || r.value.equals("Ring"); }

    private void tile(Ui ui, Row r, boolean here, boolean slides, int size, float x, float y, float w, float h) {
        Theme t = ui.t;
        boolean lit = !slides && lit(r);
        float round = t.pixel ? 0 : t.m != null ? Math.min(h / 2, ui.px(17)) : ui.px(t.pc ? 3 : 6);
        int back = t.m == null ? t.bg : lit ? t.m.primary : ui.frost ? Frost.card : t.m.card;
        if (t.m == null && lit) back = t.hi;
        shape(ui, x, y, w, h, round, back);
        int text = ui.frost ? Frost.cardInk : t.fg, soft = ui.frost ? Frost.cardSoft : t.dim, fg = lit ? t.m != null ? t.m.onPrimary : t.on : text, dim = lit ? fg : soft;
        if (slides) {
            face(ui, r, here, true, size, x, y, w, h, text, soft);
            float full = w * degree(r);            // the filled part has its own ink
            ui.c.save();
            ui.c.clipRect(x, y, x + full, y + h);
            shape(ui, x, y, w, h, round, t.hi);
            face(ui, r, here, true, size, x, y, w, h, t.on, t.on);
            ui.c.restore();
        } else face(ui, r, here, false, size, x, y, w, h, fg, dim);
        if (t.m == null) ring(ui, x, y, w, h, round, ui.px(1), t.fg);
        else if (ui.frost && !lit) ring(ui, x, y, w, h, round, Math.max(1, ui.u / 2), t.m.dark ? 0x38FFFFFF : 0xA0FFFFFF);     // light on the edge of the glass
        if (here) {                                // a frame around it, as the colour inside already says on or off
            float g = ui.px(3);
            ring(ui, x - g, y - g, w + 2 * g, h + 2 * g, round + (round > 0 ? g : 0), ui.px(2), ui.frost ? Frost.ink : t.fg);
        }
    }
    private static void shape(Ui ui, float x, float y, float w, float h, float round, int color) {
        if (round == 0) ui.box(x, y, w, h, color); else Modern.round(ui, x, y, w, h, round, color);
    }
    private static void ring(Ui ui, float x, float y, float w, float h, float round, float thick, int color) {
        if (round > 0) { Modern.ring(ui, x, y, w, h, round, thick, color); return; }
        ui.box(x, y, w, thick, color); ui.box(x, y + h - thick, w, thick, color);
        ui.box(x, y, thick, h, color); ui.box(x + w - thick, y, thick, h, color);
    }
    /** How far a bar is filled, from "70%" or "6/15". */
    static float degree(Row r) {
        String[] p = r.value.replace("%", "/100").split("/");
        return Math.max(0, Math.min(1, Integer.parseInt(p[0]) / (float) Integer.parseInt(p[1])));
    }
    /** The words and the picture on a tile. */
    private static void face(Ui ui, Row r, boolean here, boolean slides, int size, float x, float y, float w, float h, int fg, int dim) {
        float in = ui.px(9), icon = ICON[size], name = NAME[size], left = x + in, right = x + w - in, mid = y + h / 2;
        if (slides) {
            String v = here ? "\u2039 " + r.value + " \u203A" : r.value;
            ui.icon(r.icon, left + ui.px(icon) / 2, mid, icon, fg);
            left += ui.px(icon + 7);
            ui.middle(v, right, mid, name, fg, false, Ui.R, 0);
            ui.middle(r.label, left, mid, shrunk(ui, r.label, name, right - left - ui.width(v, name, false) - ui.px(6)), fg, true, Ui.L, right - left - ui.width(v, name, false) - ui.px(6));
            return;
        }
        String label = brief(r), state = state(r);
        boolean tall = size == 2;                  // the picture above the name rather than next to it
        float nh = ui.lineH(name), sh = ui.lineH(STATE[size]);
        ui.icon(r.icon, left + ui.px(icon) / 2, tall ? y + ui.px(8) + ui.px(icon) / 2 : mid, icon, fg);
        if (tall) {
            float beside = right - left - ui.px(icon + 4), small = STATE[size];
            while (small > 10 && ui.width(state, small, false) > beside) small -= .25f;
            if (!state.isEmpty()) ui.middle(state, right, y + ui.px(8) + ui.px(icon) / 2, small, dim, false, Ui.R, beside);
            label = fitting(ui, r, label, right - left);
            ui.middle(label, left, y + h - ui.px(6) - nh / 2, shrunk(ui, label, name, right - left), fg, true, Ui.L, right - left);
            return;
        }
        left += ui.px(icon + 6);
        right += ui.px(3);
        label = fitting(ui, r, label, right - left);
        float top = state.isEmpty() ? mid : mid - sh / 2;
        ui.middle(label, left, top, shrunk(ui, label, name, right - left), fg, true, Ui.L, right - left);
        if (!state.isEmpty()) ui.middle(state, left, mid + nh / 2, STATE[size], dim, false, Ui.L, right - left);
    }
    private static String brief(Row r) { return "airplane".equals(r.tag) ? "Airplane" : "settings".equals(r.tag) ? "Settings" : r.label; }
    /** The name, or a shorter one where even small print would cut it off. */
    private static String fitting(Ui ui, Row r, String label, float wide) {
        if (ui.width(label, 11, true) <= wide) return label;
        return "dnd".equals(r.tag) ? "DND" : "saver".equals(r.tag) ? "Saver" : "data".equals(r.tag) ? "Data" : label;
    }
    private static String state(Row r) { return r.value.equals(PAGE) ? "All" + PAGE : r.value; }
    private static float shrunk(Ui ui, String s, float size, float wide) {
        while (size > 11 && ui.width(s, size, true) > wide) size -= .25f;
        return size;
    }

    @Override void move(int to) { super.move(to); hints(); }
    private static String onOff(boolean on) { return on ? "On" : "Off"; }
    private static void adjustable(Row r, String value, java.util.function.IntConsumer f) { r.adjust = f; r.value(value); }

    /** Not every phone has every page; the wireless page and then the main one are the way back in. */
    private void open(String action) {
        if (!a.tryStart(new Intent(action)) && !a.tryStart(new Intent(Settings.ACTION_WIRELESS_SETTINGS))) a.actions.start(new Intent(Settings.ACTION_SETTINGS));
    }
    private String mobileData() {
        TelephonyManager tm = a.getSystemService(TelephonyManager.class);
        try { return tm == null ? "" : onOff(tm.isDataEnabled()); } catch (RuntimeException e) { return ""; }
    }

    private void volume(Row r, AudioManager am, int stream) {
        int max = Math.max(1, am.getStreamMaxVolume(stream));
        java.util.function.IntConsumer f = d -> {
            try { am.adjustStreamVolume(stream, d > 0 ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, AudioManager.FLAG_PLAY_SOUND); }
            catch (SecurityException e) { a.toast("Turn off Do not disturb first"); }
            refresh();
        };
        r.ok = () -> f.accept(1);
        adjustable(r, am.getStreamVolume(stream) + "/" + max, f);
    }

    private void dnd(NotificationManager nm, boolean on) {
        if (!nm.isNotificationPolicyAccessGranted()) {
            allow("Do not disturb", "Android asks you to allow this once. Turn on Launchpad in the next list, then come back.",
                new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
            return;
        }
        nm.setInterruptionFilter(on ? NotificationManager.INTERRUPTION_FILTER_PRIORITY : NotificationManager.INTERRUPTION_FILTER_ALL);
        a.main.postDelayed(a::refreshAll, 150);    // Android applies it a moment later
    }

    // The setting is linear but the eye is not, so the percentage follows its square.
    private int brightness() {
        int v = Settings.System.getInt(a.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
        return (int) Math.max(0, Math.min(100, Math.round(Math.sqrt(v / 255.0) * 10) * 10));
    }
    private void brighten(int change) {
        if (!Settings.System.canWrite(a)) {
            allow("Brightness", "Android asks you to allow this once. Turn on \"modify system settings\" on the next page, then come back.",
                new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.fromParts("package", a.getPackageName(), null)));
            return;
        }
        int p = Math.max(10, Math.min(100, brightness() + change));
        Settings.System.putInt(a.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
        Settings.System.putInt(a.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, (int) Math.round(255 * (p / 100.0) * (p / 100.0)));
        refresh();
    }
    private void allow(String title, String text, Intent page) {
        a.push(new ListScreen(a, title, l -> {
            l.intro = text;
            l.add("Continue", () -> { a.pop(); a.actions.start(page); }).icon(R.drawable.ic_chevron_right);
        }));
    }
}
