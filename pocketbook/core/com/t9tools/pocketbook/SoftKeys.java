package com.t9tools.pocketbook;

/**
 * Works out which of the three keys under the screen was pressed. Same rules as Launchpad: the Sonim X320 names its keys
 * MULTIFUNC_LEFT, _CENTER and _RIGHT, and often sends a stray MENU along with them that has to be ignored.
 */
final class SoftKeys {
    static final int NOT_SOFT = -1, IGNORE = -2, WAIT = -3, MENU = 82;
    /** Key codes the user taught the app, or 0. */
    final int[] learned = {0, 0, 0};
    private long last = -10000; private boolean pending;

    /** 0 left, 1 middle, 2 right, or one of the constants. After WAIT, call waited() about 200 ms later. */
    int press(int code, String name, long now) {
        int s = slot(code, name);
        if (code == MENU) {
            if (now - last < 400) return IGNORE;
            pending = true; return WAIT;
        }
        if (s >= 0) { last = now; pending = false; }
        return s;
    }
    /** MENU came alone, so it was a real key. Returns its place, or IGNORE if a soft key turned up in the meantime. */
    int waited(long now) {
        if (!pending) return IGNORE;
        pending = false; last = now; int s = slot(MENU, ""); return s < 0 ? 0 : s;
    }
    boolean mine(int code, String name) { return code == MENU || slot(code, name) >= 0; }
    private int slot(int code, String name) {
        for (int i = 0; i < 3; i++) if (learned[i] != 0 && learned[i] == code) return i;
        if (name == null) name = "";
        if (code == 1 || name.endsWith("MULTIFUNC_LEFT")) return 0;
        if (name.endsWith("MULTIFUNC_CENTER")) return 1;
        if (code == 2 || name.endsWith("MULTIFUNC_RIGHT")) return 2;
        return NOT_SOFT;
    }
    /** Keys that already have a job can't become soft keys: numbers, arrows, OK, Back, Home, call and volume. */
    static boolean teachable(int c) { return c > 0 && !(c >= 3 && c <= 28) && c != 66 && c != 160 && !(c >= 144 && c <= 153); }
}
