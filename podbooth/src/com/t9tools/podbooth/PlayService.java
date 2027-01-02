package com.t9tools.podbooth;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.os.*;

/** Keeps the sound going when the phone is closed, with the buttons in the notification. Playing and paused are two separate notifications, so the paused one can always be cleared. */
public final class PlayService extends Service {
    static final int PLAYING = 1, PAUSED = 2; static final String CH = "play"; private static final long MINUTE = 60000; private Player p; private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable idle = new Runnable() { @Override public void run() { if (p.playing()) return; if (p.waitingForCall()) { if (p.inCall()) { h.postDelayed(this, MINUTE); return; } p.pause(); } p.rest(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); } };
    private NotificationManager notes() { return (NotificationManager) getSystemService(NOTIFICATION_SERVICE); }
    @Override public void onCreate() { super.onCreate(); p = Player.get(this); p.service = this; NotificationChannel n = new NotificationChannel(CH, "Now playing", NotificationManager.IMPORTANCE_LOW); n.setShowBadge(false); notes().createNotificationChannel(n); }
    @Override public IBinder onBind(Intent i) { return null; }
    private void away() { p.pause(); p.rest(); stopForeground(STOP_FOREGROUND_REMOVE); notes().cancel(PAUSED); stopSelf(); }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null ? null : i.getAction(); if ("away".equals(a)) { if (!p.playing()) away(); return START_NOT_STICKY; } if (a == null) show(true);
        if ("toggle".equals(a)) p.toggle(); else if ("back".equals(a)) p.skip(-15); else if ("on".equals(a)) p.skip(p.prefs.forward()); if (!p.has()) away(); else if (a != null) show(); return START_NOT_STICKY;
    }
    private PendingIntent press(String a) { return PendingIntent.getService(this, a.hashCode(), new Intent(this, PlayService.class).setAction(a), PendingIntent.FLAG_IMMUTABLE); }
    private Notification.Action button(int icon, String name, String a) { return new Notification.Action.Builder(Icon.createWithResource(this, icon), name, press(a)).build(); }
    void show() { show(false); }
    private void show(boolean must) {
        boolean on = p.playing(); Ep e = p.ep;
        Notification.Builder b = new Notification.Builder(this, CH).setSmallIcon(R.drawable.ic_mic).setContentTitle(e == null ? "Podbooth" : e.title).setContentText(e == null ? "" : e.showTitle).setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).setAction("play").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)).setDeleteIntent(press("away")).setOngoing(on).setShowWhen(false).setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_TRANSPORT)
            .addAction(button(R.drawable.ic_back, "Back 15 seconds", "back")).addAction(on ? button(R.drawable.ic_pause, "Pause", "toggle") : button(R.drawable.ic_play, "Play", "toggle")).addAction(button(R.drawable.ic_on, "Forward " + p.prefs.forward() + " seconds", "on")).setStyle(new Notification.MediaStyle().setMediaSession(p.session().getSessionToken()).setShowActionsInCompactView(0, 1, 2));
        if (e != null) { Bitmap art = Covers.get(this).cover(e.picture(), e.showTitle, () -> { if (p.service == this && p.is(e)) show(); }, false); if (art != null) b.setLargeIcon(art); } if (!on) b.setTimeoutAfter(10 * MINUTE);
        boolean hold = on || p.waitingForCall(); h.removeCallbacks(idle); if (!on) h.postDelayed(idle, MINUTE);
        try { if (hold || must) { if (Build.VERSION.SDK_INT >= 29) startForeground(PLAYING, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); else startForeground(PLAYING, b.build()); } } catch (RuntimeException x) { /* not allowed from the background */ }
        if (hold) notes().cancel(PAUSED); else { stopForeground(STOP_FOREGROUND_REMOVE); if (e == null) notes().cancel(PAUSED); else notes().notify(PAUSED, b.build()); }
    }
    @Override public void onDestroy() { h.removeCallbacksAndMessages(null); if (p.service == this) p.service = null; super.onDestroy(); }
}
