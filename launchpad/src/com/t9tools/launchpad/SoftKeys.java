package com.t9tools.launchpad;

/**
 * Turns raw key events into softkey presses.
 *
 * On the Sonim X320 one press of a softkey can send two key codes: the softkey's own vendor code and
 * KEYCODE_MENU, in either order. The MENU half is an echo and must not trigger anything. A MENU on its own
 * (older Sonims, other phones) counts as the left softkey, after a short wait to be sure it stands alone.
 */
final class SoftKeys {
    static final int NONE = -1, LEFT = 0, CENTER = 1, RIGHT = 2;
    static final int SOFT_LEFT = 1, SOFT_RIGHT = 2, MENU = 82;     // KeyEvent.KEYCODE_*
    static final int ECHO_MS = 400, MENU_WAIT_MS = 200;

    interface Out {
        void soft(int slot);
        /** Call {@link #menuAlone} after this delay unless {@link #cancelMenu} comes first. */
        void waitForMenu(int ms);
        void cancelMenu();
    }

    /** Codes learned in setup, or 0. */
    final int[] learned = new int[3];
    private final Out out;
    private long lastSoft = -10_000;
    private boolean menuPending;

    SoftKeys(Out out) { this.out = out; }

    int slotOf(int code, String name) {
        for (int i = 0; i < 3; i++) if (learned[i] != 0 && learned[i] == code) return i;
        if (code == SOFT_LEFT) return LEFT;
        if (code == SOFT_RIGHT) return RIGHT;
        switch (name) {                            // vendor codes: numbers differ per phone, names don't
            case "KEYCODE_MULTIFUNC_LEFT": return LEFT;
            case "KEYCODE_MULTIFUNC_CENTER": return CENTER;
            case "KEYCODE_MULTIFUNC_RIGHT": return RIGHT;
        }
        return NONE;
    }

    /** Returns true when the event belonged to a softkey and is dealt with. */
    boolean feed(int code, String name, boolean down, long now) {
        if (code == MENU) {
            if (now - lastSoft < ECHO_MS || down) return true;
            menuPending = true;
            out.waitForMenu(MENU_WAIT_MS);
            return true;
        }
        int slot = slotOf(code, name);
        if (slot == NONE) return false;
        lastSoft = now;
        if (menuPending) { menuPending = false; out.cancelMenu(); }
        if (!down) out.soft(slot);
        return true;
    }

    void menuAlone() {
        if (!menuPending) return;
        menuPending = false;
        int slot = slotOf(MENU, "KEYCODE_MENU");
        out.soft(slot == NONE ? LEFT : slot);
    }

    void reset() { menuPending = false; out.cancelMenu(); }
}
