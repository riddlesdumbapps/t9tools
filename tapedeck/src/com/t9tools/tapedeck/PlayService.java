package com.t9tools.tapedeck;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.*;
import android.graphics.drawable.Icon;
import android.os.*;

/** Keeps the music going while the app is closed, and shows what's playing among the notifications. */
public class PlayService extends Service {
    /** Two separate notifications: one that Android ties to playing and won't let go of, and an ordinary one for when it's paused. Sharing a number could leave the paused one stuck. */
    static final int PLAYING = 1, PAUSED = 2; private static final String CH = "playing"; private static final long MINUTE = 60 * 1000;
    private Deck deck; private Bitmap cover; private String coverOf; private final Handler h = new Handler(Looper.getMainLooper());
    /** A minute after the music stopped, nothing of Tapedeck stays running. The paused notification needs no service. */
    private final Runnable idle = new Runnable() { @Override public void run() {
        if (deck.playing()) return;
        if (deck.waiting()) { if (deck.inCall()) { h.postDelayed(this, MINUTE); return; } deck.pause(); }      // whatever interrupted the music never gave it back
        deck.rest(); stopSelf();
    } };
    private void away() { deck.pause(); deck.rest(); stopForeground(STOP_FOREGROUND_REMOVE); notes().cancel(PLAYING); notes().cancel(PAUSED); stopSelf(); }
    private NotificationManager notes() { return (NotificationManager) getSystemService(NOTIFICATION_SERVICE); }

    @Override public void onCreate() {
        super.onCreate(); deck = Deck.get(this); deck.service = this;
        NotificationChannel n = new NotificationChannel(CH, "Now playing", NotificationManager.IMPORTANCE_LOW); n.setShowBadge(false); ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(n);
    }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null ? null : i.getAction();
        if ("away".equals(a)) { if (!deck.playing()) away(); return START_NOT_STICKY; }      // swiped or cleared
        if (a == null) show(true);     // Android insists on this soon after the start, whatever happens next
        else deck.restore();
        if ("toggle".equals(a)) deck.toggle(); else if ("next".equals(a)) deck.next(); else if ("previous".equals(a)) deck.previous();
        if (!deck.loaded()) away(); else if (a != null) show();
        return START_NOT_STICKY;
    }
    private PendingIntent press(String a) { return PendingIntent.getService(this, a.hashCode(), new Intent(this, PlayService.class).setAction(a), PendingIntent.FLAG_IMMUTABLE); }
    private Notification.Action button(int icon, String name, String a) { return new Notification.Action.Builder(Icon.createWithResource(this, icon), name, press(a)).build(); }
    void show() { show(false); }
    private void show(boolean must) {
        Album.Song s = deck.song(); boolean on = deck.playing();
        Notification.Builder b = new Notification.Builder(this, CH).setSmallIcon(R.drawable.ic_tape).setContentTitle(s == null ? "Tapedeck" : s.title).setContentText(deck.album == null ? "" : deck.album.artist.isEmpty() ? deck.album.title : deck.album.artist + " \u00b7 " + deck.album.title)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)).setDeleteIntent(press("away")).setOngoing(on).setShowWhen(false).setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_TRANSPORT)
            .addAction(button(R.drawable.ic_prev, "Previous", "previous")).addAction(on ? button(R.drawable.ic_pause, "Pause", "toggle") : button(R.drawable.ic_play, "Play", "toggle")).addAction(button(R.drawable.ic_next, "Next", "next"))
            .setStyle(new Notification.MediaStyle().setMediaSession(deck.session().getSessionToken()).setShowActionsInCompactView(0, 1, 2));
        Album of = deck.pictured(); if (of != null) picture(of); if (cover != null) b.setLargeIcon(cover);
        if (!on) b.setTimeoutAfter(10 * MINUTE);
        boolean hold = on || deck.waiting(); h.removeCallbacks(idle); if (!on) h.postDelayed(idle, MINUTE);
        try {
            if (hold || must) { if (Build.VERSION.SDK_INT >= 29) startForeground(PLAYING, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK); else startForeground(PLAYING, b.build()); }
        } catch (RuntimeException e) { /* not allowed from the background; the music itself carries on */ }
        if (hold) notes().cancel(PAUSED); else { stopForeground(STOP_FOREGROUND_REMOVE); notes().notify(PAUSED, b.build()); }
    }
    private void picture(final Album a) {
        final String k = a.folder + a.version; if (k.equals(coverOf)) return; coverOf = k; cover = null;
        new Thread("cover") { @Override public void run() { final Bitmap b = new Art(PlayService.this).cover(a, 192); h.post(new Runnable() { @Override public void run() { if (k.equals(coverOf) && b != null && deck.service == PlayService.this) { cover = b; show(); } } }); } }.start();
    }
    @Override public void onDestroy() { h.removeCallbacksAndMessages(null); if (deck.service == this) deck.service = null; super.onDestroy(); }
}
