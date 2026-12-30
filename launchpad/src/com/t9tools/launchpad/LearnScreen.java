package com.t9tools.launchpad;

import android.view.KeyEvent;

/** "Press your left softkey": learns the code each softkey sends. Goes left, right, then middle. */
final class LearnScreen extends Screen {
    private static final int WAIT_MS = 300;        // after release, for the other half of a double event
    private final java.util.Set<Integer> down = new java.util.HashSet<>();
    private final int slot;
    private final Runnable done;
    private String message = "";
    private int best;
    private final Runnable finish = this::finish;

    LearnScreen(HomeActivity a, int slot, Runnable done) { super(a); this.slot = slot; this.done = done; }

    private static String which(int s) { return s == SoftKeys.LEFT ? "LEFT" : s == SoftKeys.RIGHT ? "RIGHT" : "MIDDLE"; }

    @Override void draw(Ui ui, float top, float bottom) {
        Theme t = ui.t;
        ui.title("Softkeys", a.store.flag("setup") ? "" : "Step 2 of 6", top, bottom);
        String s = "Press the " + which(slot) + " softkey" + (slot == SoftKeys.CENTER ? ".\n\nIf your phone doesn't have one, press OK." : ", at the " + which(slot).toLowerCase(java.util.Locale.ROOT) + " just below the screen.")
            + (message.isEmpty() ? "" : "\n\n" + message);
        if (best != 0) s = "Got it!";
        else if (slot != SoftKeys.LEFT && message.isEmpty()) s = (slot == SoftKeys.RIGHT ? "Left" : "Right") + " is done. " + s;
        ui.draw(ui.wrap(s, 17, false, t.fg, ui.w - ui.px(24)), ui.px(12), top + ui.px(40));
        float w = ui.px(60), h = ui.px(22), y = bottom - h - ui.px(4);
        for (int i = 0; i < 3; i++) {              // a little picture of the three keys
            float x = ui.px(8) + i * (ui.w - ui.px(16) - w) / 2;
            boolean set = order(i) < order(slot) || i == slot && best != 0;
            if (i == slot) ui.highlight(x, y, w, h); else ui.outline(x, y, w, h, t.dim);
            if (set) ui.flat(R.drawable.ic_check, x + w / 2, y + h / 2, 18, i == slot ? t.on : t.fg);
        }
        if (slot != SoftKeys.CENTER) ui.text("OK skips this", ui.w / 2f, y - ui.lineH(12) - ui.px(8), 12, t.dim, false, Ui.C, 0);
    }

    @Override boolean raw(KeyEvent e) {
        int k = e.getKeyCode();
        if (isNormal(k) || k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_ENDCALL || k == KeyEvent.KEYCODE_CALL) return false;
        if (e.getRepeatCount() > 0) return true;
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            down.add(k);
            // The softkey's own code beats the MENU that can come with it.
            if (best == 0 || best == KeyEvent.KEYCODE_MENU) best = k;
            a.changed();
        } else if (!down.remove(k)) return true;   // the end of the previous softkey's press
        // Wait until everything is released, so a late echo can't be taken for the next softkey.
        a.main.removeCallbacks(finish);
        a.main.postDelayed(finish, down.isEmpty() ? WAIT_MS : 2500);
        return true;
    }
    private static boolean isNormal(int k) {
        return Grid.isArrow(k) || pad(k) >= 0 || k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER
            || k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_DEL || k == KeyEvent.KEYCODE_CLEAR;
    }
    private void finish() {
        if (a.top() != this) return;
        int code = best;
        best = 0;
        down.clear();
        for (int i = 0; i < 3; i++) if (i != slot && order(i) < order(slot) && a.store.softCode(i) == code) {
            message = "That was the " + which(i).toLowerCase(java.util.Locale.ROOT) + " softkey. Try the other one.";
            a.changed();
            return;
        }
        a.store.softCode(slot, code);
        advance();
    }
    private static int order(int s) { return s == SoftKeys.LEFT ? 0 : s == SoftKeys.RIGHT ? 1 : 2; }
    private void advance() {
        a.reload();
        if (slot == SoftKeys.CENTER) done.run();
        else a.push(new LearnScreen(a, slot == SoftKeys.LEFT ? SoftKeys.RIGHT : SoftKeys.CENTER, done));
    }

    @Override boolean key(int code) {
        if (code == KeyEvent.KEYCODE_DPAD_CENTER) { a.store.softCode(slot, 0); advance(); }
        else if (code == KeyEvent.KEYCODE_BACK) a.pop();
        else { message = "That key is used for something else. Press a softkey."; a.changed(); }
        return true;
    }
    @Override String softLabel(int s) { return ""; }
    @Override void soft(int s) { }
    @Override String spoken() { return "Press the " + which(slot) + " softkey"; }
}
