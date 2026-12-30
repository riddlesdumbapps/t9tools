package com.t9tools.launchpad;

import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Key beeps for Nostalgic, clicks for Old PC. Off until chosen in settings, never in the other two themes, and
 * silent whenever the phone is on vibrate or silent.
 */
final class Sounds {
    private static final String[] PAD = { "key_0", "key_1", "key_2", "key_3", "key_4", "key_5", "key_6", "key_7", "key_8", "key_9", "key_star", "key_pound" };
    private static final String[] PHONE = { "beep" }, PC = { "click", "tick", "open", "close", "pop" };

    private final HomeActivity a;
    private SoundPool pool;
    private final Map<String, Integer> ids = new HashMap<>();
    private String loaded = "";
    private float volume;
    /** The last one asked for, for tests. */
    String last = "";

    Sounds(HomeActivity a) { this.a = a; }

    static boolean has(String theme) { return theme.equals(Theme.NOSTALGIC) || theme.equals(Theme.OLD_PC); }

    /** Loads what the theme needs, or lets everything go when it needs nothing. */
    void set(String theme, String level) {
        String want = has(theme) && !level.equals("off") ? theme : "";
        volume = level.equals("soft") ? 0.3f : 1;
        if (want.equals(loaded)) return;
        release();
        loaded = want;
        if (want.isEmpty()) return;
        pool = new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        if (theme.equals(Theme.NOSTALGIC)) { load(PHONE); load(PAD); } else load(PC);
    }
    private void load(String[] names) {
        for (String n : names)
            try (AssetFileDescriptor f = a.getAssets().openFd("snd/" + n + ".wav")) { ids.put(n, pool.load(f, 1)); }
            catch (IOException e) { /* that one stays silent */ }
    }
    void release() {
        if (pool != null) pool.release();
        pool = null;
        ids.clear();
        loaded = "";
    }

    private void play(String name) {
        Integer id = ids.get(name);
        if (id == null || a.getSystemService(AudioManager.class).getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return;
        last = name;
        pool.play(id, volume, volume, 1, 0, 1);
    }
    /** @param code a key, or 0 for a softkey */
    void key(int code) {
        if (loaded.equals(Theme.NOSTALGIC)) { int k = Screen.pad(code); play(k >= 0 ? PAD[k] : "beep"); }
        else if (loaded.equals(Theme.OLD_PC)) play(Grid.isArrow(code) ? "tick" : "click");
    }
    void window(boolean opens) { play(opens ? "open" : "close"); }
    void message() { play("pop"); }
}
