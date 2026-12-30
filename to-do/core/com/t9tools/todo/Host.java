package com.t9tools.todo;

/** What the app needs from the phone. */
interface Host {
    String load();
    void save(String data);
    long millis();
    /** The date and time, in milliseconds since 1970. */
    long now();
    /** Does the phone show 15:00 rather than 3:00 PM? */
    boolean h24();
    /** The phone's own accent colour, or 0. */
    int accent();
    /** A reminder was set: ask for permission to show notifications if that's still needed. Reports back through App.noticesOff(). */
    void askNotices();
    void openNotices();
    /** Opens the phone's messaging app with the message filled in. False when there isn't one. */
    boolean text(String message);
    boolean shareElsewhere(String message);
    void copy(String message);
    String paste();
    /** Shows a real text box so the phone's own T9 keyboard works; it reports through App.typed(). */
    void openEditor(String initial);
    void closeEditor();
    /** Does this phone say it has soft keys, the way the Sonim X320 does? */
    boolean softKeys();
    /** Does it have a label bar of its own at the bottom of the screen? */
    boolean phoneBar();
    void exit();
    void redraw();
}
