package com.t9tools.launchpad;

import android.view.KeyEvent;
import java.util.ArrayDeque;

/** Shows what each button sends. Useful on phones Launchpad hasn't been tried on. */
final class KeyTestScreen extends Screen {
    private final ArrayDeque<String> log = new ArrayDeque<>();
    private long lastBack;
    KeyTestScreen(HomeActivity a) { super(a); }

    @Override boolean raw(KeyEvent e) {
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (e.getRepeatCount() > 0) return true;
        int k = e.getKeyCode();
        log.addFirst((down ? "\u25BC " : "\u25B2 ") + k + " " + KeyEvent.keyCodeToString(k).replace("KEYCODE_", "") + "  s" + e.getScanCode());
        while (log.size() > 14) log.removeLast();
        if (k == KeyEvent.KEYCODE_BACK && !down) {
            if (e.getEventTime() - lastBack < 700) a.pop();
            lastBack = e.getEventTime();
        }
        a.changed();
        return true;
    }
    @Override void draw(Ui ui, float top, float bottom) {
        Theme t = ui.t;
        float y = ui.title("Key test", "", top, bottom) + ui.px(5);
        ui.text("Press any button. Back twice to leave.", ui.px(8), y, 12, t.dim, false, Ui.L, ui.w - ui.px(16));
        y += ui.lineH(12) + ui.px(6);
        for (String s : log) {
            if (y + ui.lineH(13) > bottom) break;
            ui.text(s, ui.px(8), y, 13, t.fg, false, Ui.L, ui.w - ui.px(16));
            y += ui.lineH(13);
        }
    }
    @Override boolean key(int code) { return true; }
    @Override String softLabel(int slot) { return ""; }
}
