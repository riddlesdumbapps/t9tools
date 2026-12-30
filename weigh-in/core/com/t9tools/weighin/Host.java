package com.t9tools.weighin;

/** What the app needs from the phone. */
interface Host {
    int today();
    String load();
    void save(String data);
    /** Ends in App.exported(). */
    void export(String fileName, String csv, boolean share);
    /** Ends in App.picked(). */
    void pickCsv();
    /** Does this phone say it has soft keys, the way the Sonim X320 does? */
    boolean softKeys();
    /** Does it have a label bar of its own at the bottom of the screen? */
    boolean phoneBar();
    /** Sets or cancels the daily notification. Calls App.remindBlocked() if the phone won't allow it. */
    void remind(boolean on);
    /** The coach's own notes (see Friend), which the reminders also write while the app is closed. Read again each time. */
    String friend();
    void friend(String notes);
    /** Local time as minutes since 1970-01-01 00:00. */
    int now();
    /** The phone's own accent colour, which follows its wallpaper on newer Androids, or 0. */
    int accent();
    /** Everything was erased: spare copies have to go too. */
    void erased();
    void exit();
    void redraw();
}
