package com.t9tools.updater;

/** What the app needs from the phone. */
interface Host {
    /** Settings, as lines of "word value". */
    String load();
    void save(String data);
    /** The list as it was last fetched, or null. */
    String list();
    /** The list of betas as it was last fetched, or null. */
    String betas();
    /** When that was, in milliseconds since 1970, or 0. */
    long checked();
    long now();
    boolean h24();
    /** Milliseconds that only ever go up, for movement. */
    long tick();
    /** The version code of an app on the phone, or 0 when it isn't there. */
    int code(String pkg);
    String version(String pkg);
    /** False when the copy on the phone was signed by somebody else, so Android won't let ours replace it. */
    boolean ours(String pkg);
    /** Can this phone run it? */
    boolean fits(Catalog.Entry e);
    String self();
    void check();
    /** Online through something that is paid for by the amount. */
    boolean metered();
    /** Has Android been told that this app may install others? */
    boolean mayInstall();
    void openMayInstall();
    void start(String[] pkgs);
    void stop();
    /** Shows Android's own question again. */
    void answer();
    void open(String pkg);
    /** The choice of how often to look has changed. */
    void schedule();
    void askNotices();
    void openNotices();
    boolean softKeys();
    boolean phoneBar();
    void exit();
    void redraw();
}
