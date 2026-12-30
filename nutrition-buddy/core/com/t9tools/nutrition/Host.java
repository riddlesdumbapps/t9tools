package com.t9tools.nutrition;

/** What the app needs from the phone. */
interface Host {
    /** Local time as minutes since 1970-01-01 00:00. */
    int now();
    String load();
    void save(String data);
    /** Food lists, best first. Entries may be null while one is still being set up. */
    Pack[] packs();
    void background(Runnable work, Runnable then);
    void openEditor(String initial);
    void closeEditor();
    /** For barcodes, or for a photo while App.MEAL is on screen. */
    void openCamera();
    void closeCamera();
    void light();
    /** Takes the picture that's on screen. Ends in App.photo(). */
    void snap();
    /** Lets the user choose a saved picture. Ends in App.photo(). */
    void pickPhoto();
    /** The Gemini key, kept encrypted by the phone. Empty when there is none. */
    String key();
    void setKey(String key);
    /** Opens the page for the key on this phone's Wi-Fi. Returns its address, or null without Wi-Fi. Ends in App.gotKey(). */
    String openDoor(String code);
    void closeDoor();
    /** The text on the clipboard, or null. */
    String paste();
    Meal.Net net();
    /** Runs this on the screen's own thread. */
    void ui(Runnable r);
    /** Like background, but on a thread of its own, so waiting for the internet never holds up a search. */
    void online(Runnable work, Runnable then);
    /** Ends in App.lookedUp(). */
    void lookUp(long code);
    /** Which list: 0 Canadian, 1 American. Reports through App.progress() and App.refreshed(). */
    void refresh(int which);
    /** Ends in App.exported(). */
    void export(String name, String csv);
    /** Ends in App.picked(). */
    void pickCsv();
    /** Does this phone say it has soft keys, the way the Sonim X320 does? */
    boolean softKeys();
    /** Does it have a label bar of its own at the bottom of the screen? */
    boolean phoneBar();
    /** Sets the daily reminders to the times in the settings, or cancels them. Calls App.remindBlocked() if the phone won't allow them. */
    void remind(boolean on);
    /** Shows a notification right away, so people can see what they look like. */
    void show(String title, String text);
    /** The coach's own notes (see Friend), which the reminders also write while the app is closed. Read again each time. */
    String friend();
    void friend(String notes);
    /** The weights kept in Weigh-In: "lb" or "kg" on the first line, for how to show them, and then a day and a weight in kilograms on each. Null when that app isn't here or doesn't share them. Runs in the background. */
    String weights();
    /** The phone's own accent colour, which follows its wallpaper on newer Androids, or 0. */
    int accent();
    void exit();
    void redraw();
}
