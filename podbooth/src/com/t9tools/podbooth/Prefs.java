package com.t9tools.podbooth;

import android.content.*;
import java.util.*;

/** The settings. */
final class Prefs {
    final SharedPreferences p; private final android.telephony.TelephonyManager tel; Prefs(Context c) { tel = (android.telephony.TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE); p = c.getSharedPreferences("podbooth", Context.MODE_PRIVATE); }
    boolean is(String k, boolean d) { return p.getBoolean(k, d); } void set(String k, boolean v) { p.edit().putBoolean(k, v).apply(); }
    int num(String k, int d) { return p.getInt(k, d); } void set(String k, int v) { p.edit().putInt(k, v).apply(); }
    String text(String k, String d) { return p.getString(k, d); } void set(String k, String v) { p.edit().putString(k, v).apply(); }
    float speed() { return p.getFloat("speed", 1f); } void speed(float v) { p.edit().putFloat("speed", v).apply(); }
    /** Louder voices, 0 to 8. */ int voice() { return num("voice", 0); }
    /** Shorter silent gaps, 0 to 3. */ int gaps() { return num("gaps", 0); }
    /** Fetch new episodes by themselves, on Wi-Fi. */ boolean auto() { return is("auto", true); }
    boolean clean() { return is("clean", true); } int forward() { return num("forward", 30); } boolean card() { return is("card", false); }
    static final String[] LANDS = {"ca", "us", "gb", "ie", "au", "nz", "de", "fr", "es", "it", "nl", "se", "no", "dk", "in", "za", "mx", "br", "jp"};
    /** The country of the popular list. */
    String land() { String l = text("land", ""); if (!l.isEmpty()) return l; String n = tel == null ? null : tel.getNetworkCountryIso(); l = (n == null || n.isEmpty() ? Locale.getDefault().getCountry() : n).toLowerCase(Locale.ROOT); return Arrays.asList(LANDS).contains(l) ? l : "ca"; }
    static String name(String land) { return new Locale("", land).getDisplayCountry(Locale.ENGLISH); }
}
