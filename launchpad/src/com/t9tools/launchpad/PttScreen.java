package com.t9tools.launchpad;

import android.view.KeyEvent;

/** Shows what the push-to-talk button really sends, also while the phone was closed, and learns its key code. */
final class PttScreen extends Screen {
    PttScreen(HomeActivity a) { super(a); }

    /** Whether this could be the button: any key without a job of its own on a keypad phone. */
    static boolean candidate(Store store, KeyEvent e) {
        int k = e.getKeyCode();
        String n = KeyEvent.keyCodeToString(k);
        for (int i = 0; i < 3; i++) if (store.softCode(i) == k) return false;     // softkeys learned in setup
        if (pad(k) >= 0 || Grid.isArrow(k) || KeyEvent.isModifierKey(k) || e.isPrintingKey() || k == KeyEvent.KEYCODE_SOFT_LEFT || k == KeyEvent.KEYCODE_SOFT_RIGHT || n.contains("SOFT") || n.contains("MULTIFUNC")) return false;
        switch (k) {
            case KeyEvent.KEYCODE_UNKNOWN: case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_HOME: case KeyEvent.KEYCODE_MENU: case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_DEL: case KeyEvent.KEYCODE_CLEAR: case KeyEvent.KEYCODE_CALL: case KeyEvent.KEYCODE_ENDCALL:
            case KeyEvent.KEYCODE_VOLUME_UP: case KeyEvent.KEYCODE_VOLUME_DOWN: case KeyEvent.KEYCODE_POWER: case KeyEvent.KEYCODE_CAMERA: return false;
        }
        return true;
    }
    static String name(KeyEvent e) {
        return "Key " + e.getKeyCode() + " " + KeyEvent.keyCodeToString(e.getKeyCode()).replace("KEYCODE_", "").replace(String.valueOf(e.getKeyCode()), "")
            + (e.getAction() == KeyEvent.ACTION_UP ? " let go" : e.getRepeatCount() > 0 ? " still down" : " pressed");
    }
    @Override void refresh() { Ptt.onLog = () -> { if (a.top() == this) a.changed(); }; }
    @Override boolean raw(KeyEvent e) {
        if (!Ptt.isKey(a.store, e) && !candidate(a.store, e)) return false;
        if (e.getRepeatCount() < 2) Ptt.log(name(e));
        if (!Ptt.isKey(a.store, e)) a.store.put("pttcode", String.valueOf(e.getKeyCode()));
        Ptt.key(a, e);
        a.changed();
        return true;
    }
    @Override void draw(Ui ui, float top, float bottom) {
        Theme t = ui.t;
        float x = ui.px(8), y = ui.title("Button check", a.time(), top, bottom) + ui.px(5);
        android.text.StaticLayout l = ui.wrap(Ptt.log.isEmpty() ? "Hold the PTT button for a moment, then let go. Then close the phone, hold it again and open the phone.\n\nIf nothing shows up here, the phone is not passing the button to Launchpad."
            : "Newest first. Try it with the phone closed too.", 13, false, t.dim, ui.w - 2 * x);
        ui.draw(l, x, y);
        y += l.getHeight() + ui.px(6);
        for (String s : Ptt.log) {
            if (y + ui.lineH(12) > bottom) break;
            ui.text(s, x, y, 12, t.fg, false, Ui.L, ui.w - 2 * x);
            y += ui.lineH(12) + ui.px(1);
        }
    }
    @Override boolean key(int code) {
        if (code == KeyEvent.KEYCODE_BACK) a.pop();
        return true;
    }
}
