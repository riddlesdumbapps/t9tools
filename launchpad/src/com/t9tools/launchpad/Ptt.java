package com.t9tools.launchpad;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.KeyEvent;
import java.util.ArrayDeque;

/**
 * The push-to-talk button on the side of the phone. It is pressed by accident a lot, so it only does something after
 * a long hold, and short presses leave no trace.
 *
 * Phones report this button in different ways, and Sonim doesn't say which one the X320 uses, so all are listened for:
 * broadcasts to the app chosen for the button in the phone's settings (these also come while the phone is closed),
 * ordinary key events, and the phone opening the chosen app ({@link PttActivity}). They all end up in down() and up().
 */
final class Ptt {
    static final String SONIM_DOWN = "com.sonim.intent.action.PTT_KEY_DOWN", SONIM_UP = "com.sonim.intent.action.PTT_KEY_UP",
        DOWN = "android.intent.action.PTT.down", UP = "android.intent.action.PTT.up";
    /** A second "down" this soon is the same press: a repeat, or the same news by another way. */
    private static final int REPEAT_MS = 1500;
    private static final Handler main = new Handler(Looper.getMainLooper());
    private Ptt() { }

    // --- settings
    static Slot slot(Store s) { return Slot.parse(s.get("ptt", "")); }
    static int holdMs(Store s) { return Integer.parseInt(s.get("ptthold", "2500")); }
    static void assign(Context c, Store s, Slot x) { s.put("ptt", x == null ? "" : x.toString()); listen(c, x != null); }

    // --- listening. Costs nothing until the button is pressed, and is off altogether while nothing is assigned.
    private static BroadcastReceiver live;
    static void listen(Context c) { listen(c, slot(new Store(c)) != null); }
    static void listen(Context any, boolean on) {
        Context c = any.getApplicationContext();
        PackageManager pm = c.getPackageManager();
        int want = on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
        for (Class<?> k : new Class<?>[] { PttReceiver.class, PttActivity.class }) {
            ComponentName n = new ComponentName(c, k);
            if (pm.getComponentEnabledSetting(n) != want) pm.setComponentEnabledSetting(n, want, PackageManager.DONT_KILL_APP);
        }
        if (on == (live != null)) return;
        if (!on) { c.unregisterReceiver(live); live = null; return; }
        // The one in the manifest only gets broadcasts addressed to us; this one gets those sent to everybody.
        live = new PttReceiver();
        IntentFilter f = new IntentFilter(SONIM_DOWN);
        f.addAction(SONIM_UP); f.addAction(DOWN); f.addAction(UP);
        f.setPriority(IntentFilter.SYSTEM_HIGH_PRIORITY - 1);
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(live, f, Context.RECEIVER_EXPORTED); else c.registerReceiver(live, f);
    }

    // --- one press
    private static boolean held, done;
    private static long since, lastDown;
    private static Runnable fire;
    private static PowerManager.WakeLock awake;

    static void down(Context any, long at) {
        Context c = any.getApplicationContext();
        long now = SystemClock.elapsedRealtime();
        boolean same = held && now - lastDown < REPEAT_MS;
        lastDown = now;
        if (same) return;
        release();
        Store s = new Store(c);
        if (slot(s) == null) return;
        held = true; done = false; since = at;
        long wait = Math.max(0, at + holdMs(s) - now);
        // With the phone closed the processor would doze off before the hold is over. Let go of at the end of the press.
        try {
            awake = c.getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "launchpad:ptt");
            awake.acquire(wait + 1000);
        } catch (RuntimeException e) { awake = null; }
        fire = () -> { open(c); sleep(); };
        main.postDelayed(fire, wait);
    }
    static void up(Context c, long at) {
        if (!held) return;
        // The timer can be late on a phone that was asleep; what counts is how long the button was down.
        if (!done && at - since >= holdMs(new Store(c))) open(c.getApplicationContext());
        release();
    }
    private static void release() {
        if (fire != null) main.removeCallbacks(fire);
        fire = null; held = false;
        sleep();
    }
    private static void sleep() {
        if (awake != null && awake.isHeld()) awake.release();
        awake = null;
    }
    private static void open(Context c) {
        if (done) return;
        done = true;
        Slot s = slot(new Store(c));
        if (s == null) return;
        log("Held long enough: opening");
        // Android ignores a buzz from an app that is not on screen unless it says what it is for.
        VibrationEffect e = VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE);
        try {
            Vibrator v = c.getSystemService(Vibrator.class);
            if (Build.VERSION.SDK_INT >= 33) v.vibrate(e, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_HARDWARE_FEEDBACK));
            else v.vibrate(e, new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build());
        } catch (RuntimeException x) { /* no vibrator */ }
        run(c, s);
    }
    /** What a running launcher does itself, and what it has to come to the front for. */
    private static void run(Context c, Slot s) {
        if (s.is(Slot.APP)) {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(ComponentName.unflattenFromString(s.arg))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            try { c.startActivity(i); return; } catch (RuntimeException e) { /* moved or removed: the launcher finds it or says so */ }
        }
        boolean page = s.is(Slot.APP) || s.is(Slot.FOLDER) || s.is(Slot.ACTION) && java.util.Arrays.asList("apps", "notes", "launchpad", "quick", "theme").contains(s.arg);
        if (HomeActivity.live != null && !page) { HomeActivity.live.actions.run(s); return; }
        HomeActivity.waiting = s;
        try { c.startActivity(new Intent(c, HomeActivity.class).putExtra("ptt", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { HomeActivity.waiting = null; }
    }

    /** For tests, which share one process. */
    static void reset() { release(); live = null; last = ""; lastDown = 0; log.clear(); }

    // --- key events
    /** Named by the phone, or learned on the check page. */
    static boolean isKey(Store s, KeyEvent e) {
        int k = e.getKeyCode();
        return KeyEvent.keyCodeToString(k).contains("PTT") || k != 0 && String.valueOf(k).equals(s.get("pttcode", ""));
    }
    static void key(Context c, KeyEvent e) {
        long shift = SystemClock.elapsedRealtime() - SystemClock.uptimeMillis();       // key events count time awake
        if (e.getAction() == KeyEvent.ACTION_DOWN) down(c, e.getDownTime() + shift);
        else up(c, e.getEventTime() + shift);
    }

    // --- what the button sent lately, for the check page. In memory only.
    static final ArrayDeque<String> log = new ArrayDeque<>();
    static Runnable onLog;
    private static String last = "";
    private static long lastLog;
    static void log(String s) {
        long now = SystemClock.elapsedRealtime();
        if (s.equals(last) && now - lastLog < 150) return;     // the same broadcast, received both ways
        last = s; lastLog = now;
        log.addFirst(new java.text.SimpleDateFormat("H:mm:ss.S", java.util.Locale.ROOT).format(new java.util.Date()) + "  " + s);
        while (log.size() > 40) log.removeLast();
        if (onLog != null) onLog.run();
    }
}
