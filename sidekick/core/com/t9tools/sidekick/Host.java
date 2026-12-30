package com.t9tools.sidekick;

/** What the app needs from the phone. */
interface Host {
    String load();
    void save(String data);
    /** Local time as minutes since 1970-01-01 00:00. */
    int now();
    /** Kept encrypted by the phone. 0: Gemini, 1: web search. Empty when there is none. */
    String key(int which);
    void setKey(int which, String key);
    Engine.Net net();
    void background(Runnable work);
    /** Runs on the screen's own thread. */
    void ui(Runnable then);
    /** Opens the page for a key on this phone's Wi-Fi. Returns its address, or null without Wi-Fi. Ends in App.gotKeys(). */
    String openDoor(String code);
    void closeDoor();
    /** Shows a real text box so the phone's own T9 keyboard works; it reports through App.typed(). exact: no capitals or guessing. */
    void openEditor(String initial, boolean exact);
    void closeEditor();
    /** The phone's messaging app with this filled in. */
    boolean text(String message);
    boolean browse(String url);
    String paste();
    // ---- voice
    boolean mic();
    /** Asks to use the microphone. Ends in App.micAnswer(). */
    void askMic();
    /** Voice apps on this phone that others can use, installed ones first: {id, name}. An id starting with a: opens a window of its own. */
    java.util.List<String[]> voices();
    /** Does that voice app have permission to use the microphone itself? */
    boolean canHear(String id);
    /** Rings the bell if asked, then starts listening, through Gemini when id is empty. noise is how much background sound to ignore, 0 to 2; voice apps decide that themselves. Reports through App.loud(), partial(), heard(), recorded() earTrouble() and, for a window of its own, outside(). */
    void listen(String id, boolean bell, int noise);
    /** The bell for when listening stops. */
    void bellOff();
    /** They're done talking. */
    void finishListening();
    void stopListening();
    /** Apps on this phone that can read out loud: {package, name}. */
    java.util.List<String[]> readers();
    /** Reads this out through the speaker. reader is "v:" and one of Sidekick's own voices, one of readers(), or empty for the phone's own choice. picked: they're trying this voice out. Ends in App.toldYou(); codes from 300 are Sidekick's own voices. */
    void say(String words, String reader, boolean picked);
    /** Can this phone run Sidekick's own voices? */
    boolean ownVoices();
    /** An answer is coming, so get this voice ready. */
    void warm(String reader);
    void stopSaying();
    void voiceSettings();
    /** The phone's settings page for an app. Empty: this one. */
    void appSettings(String app);
    /** The colour Android picked from the wallpaper, or 0. */
    int phoneColor();
    long millis();
    boolean softKeys();
    boolean phoneBar();
    void exit();
    void redraw();
}
