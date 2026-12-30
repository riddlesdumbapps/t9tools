package com.t9tools.tapedeck;

import android.content.*;

/** Everything the user has chosen, and where the tape was left. */
final class Prefs {
    static final int STOP = 0, AGAIN = 1, NEXT = 2;
    final SharedPreferences p;
    Prefs(Context c) { p = c.getSharedPreferences("deck", Context.MODE_PRIVATE); }
    boolean is(String k, boolean d) { return p.getBoolean(k, d); }
    void set(String k, boolean v) { p.edit().putBoolean(k, v).apply(); }
    int num(String k, int d) { return p.getInt(k, d); }
    void set(String k, int v) { p.edit().putInt(k, v).apply(); }
    String text(String k) { return p.getString(k, null); }
    void set(String k, String v) { p.edit().putString(k, v).apply(); }
    boolean mixed() { return is("mixed", false); }
    int end() { return num("end", STOP); }
    void last(String folder, String song, long pos) { p.edit().putString("folder", folder).putString("song", song).putLong("pos", pos).apply(); }
}
