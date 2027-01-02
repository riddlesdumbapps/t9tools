package com.t9tools.atlas;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.os.IBinder;
import androidx.annotation.NonNull;
import androidx.core.app.ServiceCompat;
import app.organicmaps.sdk.Framework;
import app.organicmaps.sdk.location.LocationListener;
import app.organicmaps.sdk.routing.RoutingController;
import app.organicmaps.sdk.routing.RoutingInfo;
import app.organicmaps.sdk.sound.TtsPlayer;
import app.organicmaps.sdk.util.Config;

/** Keeps directions going, spoken too, while the phone is closed or another app is open. */
public final class NavService extends Service implements LocationListener {
    private static final int ID = 1;
    private String told = "";
    /** Without it the processor may sleep between turns once the phone is closed, and a turn would be spoken late. */
    private android.os.PowerManager.WakeLock lock;

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) {
        if (!App.me.engine.arePlatformAndCoreInitialized() || !RoutingController.get().isNavigating()) {
            // started as a foreground service, so Android insists on a notification before it may stop
            try { ServiceCompat.startForeground(this, ID, note("Directions", ""), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION); } catch (RuntimeException e) { /* stopping anyway */ }
            stopSelf(); return START_NOT_STICKY;
        }
        try { ServiceCompat.startForeground(this, ID, note("Directions", "Getting started"), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION); } catch (RuntimeException e) { stopSelf(); return START_NOT_STICKY; }
        App.me.gps().addListener(this);
        if (lock == null) { lock = getSystemService(android.os.PowerManager.class).newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "atlas:directions"); lock.acquire(12 * 3600 * 1000L); }
        return START_NOT_STICKY;
    }
    @Override public void onDestroy() { if (lock != null && lock.isHeld()) lock.release(); App.me.gps().removeListener(this); TtsPlayer.INSTANCE.stop(); super.onDestroy(); }
    @Override public void onTaskRemoved(Intent i) { MainActivity.endRoute(); stopSelf(); }

    @Override public void onLocationUpdated(@NonNull Location l) {
        RoutingController rc = RoutingController.get(); if (!rc.isNavigating()) return;
        String[] say = Framework.nativeGenerateNotifications(Config.TTS.getAnnounceStreets());
        if (say != null) TtsPlayer.INSTANCE.playTurnNotifications(say);
        if (Framework.nativeIsRouteFinished()) { MainActivity a = MainActivity.live; if (a != null) a.arrived(); else MainActivity.endRoute(); stopSelf(); return; }
        RoutingInfo r = Framework.nativeGetRouteFollowingInfo(); if (r == null) return;
        rc.updateCachedRoutingInfo(r);
        String a = r.distToTurn.toString(this), b = Places.road(r.getNextRoadName());
        if (!(a + b).equals(told)) { told = a + b; getSystemService(android.app.NotificationManager.class).notify(ID, note(a, b)); }
        if (MainActivity.live != null) MainActivity.live.redraw();
    }
    private Notification note(String title, String text) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, "directions").setSmallIcon(R.drawable.ic_note).setContentTitle(title).setContentText(text).setContentIntent(open)
            .setOngoing(true).setShowWhen(false).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_NAVIGATION).setVisibility(Notification.VISIBILITY_PUBLIC).build();
    }
}
