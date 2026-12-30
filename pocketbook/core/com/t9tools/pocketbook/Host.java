package com.t9tools.pocketbook;

/** What the app needs from the phone. */
interface Host {
    int today();
    String load();
    void save(String data);
    void openEditor(String initial);
    void closeEditor();
    void openCamera();
    void closeCamera();
    void light();
    /** Takes the picture and reads it. Ends in App.read(). */
    void photo();
    void stopReading();
    /** Ends in App.exported(). */
    void export(String name, String csv);
    /** Ends in App.picked(). */
    void pickCsv();
    /** Sets or cancels the daily notification. Calls App.remindBlocked() if the phone won't allow it. */
    void remind(boolean on);
    /** Does this phone say it has soft keys, the way the Sonim X320 does? */
    boolean softKeys();
    /** Does it have a label bar of its own at the bottom of the screen? */
    boolean phoneBar();
    /** Local time as minutes since 1970-01-01 00:00. */
    int now();
    /** The coach's own notes (see Friend), which the reminders also write while the app is closed. Read again each time. */
    String friend();
    void friend(String notes);
    /** The phone's own accent colour, which follows its wallpaper on newer Androids, or 0. */
    int accent();
    void exit();
    void redraw();
}
