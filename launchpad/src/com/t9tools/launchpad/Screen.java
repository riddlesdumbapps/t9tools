package com.t9tools.launchpad;

import android.view.KeyEvent;

/** One page of the launcher. Pages sit on a stack in {@link HomeActivity}, which feeds them keys. */
abstract class Screen {
    final HomeActivity a;
    Screen(HomeActivity a) { this.a = a; }

    /** Rebuilt whenever a value in {@link Status} changes, not just redrawn. */
    boolean live;
    /** Shows notifications themselves, so it needs every update, not only those that change how many there are. */
    boolean notes;

    abstract void draw(Ui ui, float top, float bottom);

    /** Whether the wallpaper shows behind this page. */
    boolean overPaper() { return false; }

    /** A short press, or a repeat of a D-pad key. OK is always DPAD_CENTER, delete always BACK. */
    abstract boolean key(int code);
    /** Whether holding this key means something here. If so, a short press is reported on release. */
    boolean holds(int code) { return false; }
    void held(int code) { }

    /** No softkey says Back: these phones have a key for that. A page gives a softkey something of its own to do or leaves it empty. */
    String softLabel(int slot) { return ""; }
    void soft(int slot) {
        if (slot == SoftKeys.CENTER) key(KeyEvent.KEYCODE_DPAD_CENTER);
    }
    /** Sees every key event first; for learning and testing keys. */
    boolean raw(KeyEvent e) { return false; }

    /** Data or settings changed, or the page came back into view. */
    void refresh() { }
    /** What a screen reader should say for the current selection. */
    String spoken() { return ""; }

    /** Number for a key that can hold a quick launch: 0-9, * = 10, # = 11, else -1. */
    static int pad(int code) {
        if (code >= KeyEvent.KEYCODE_0 && code <= KeyEvent.KEYCODE_9) return code - KeyEvent.KEYCODE_0;
        return code == KeyEvent.KEYCODE_STAR ? 10 : code == KeyEvent.KEYCODE_POUND ? 11 : -1;
    }
    static String padName(int k) { return k == 10 ? "*" : k == 11 ? "#" : String.valueOf(k); }
}
