package com.t9tools.podbooth;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;

/** Keeps a download going when the phone is closed. */
public final class LoadService extends Service {
    private Loads l;
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int f, int id) { l = Loads.get(this); l.service = this; NotificationChannel n = new NotificationChannel("load", "Downloads", NotificationManager.IMPORTANCE_LOW); n.setShowBadge(false); ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(n); put(); show(); return START_NOT_STICKY; }
    private void put() {
        Ep e = l.now == 0 ? null : Db.get(this).ep(l.now); Notification b = new Notification.Builder(this, "load").setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(e == null ? "Downloading" : e.title).setContentText(e == null ? "" : e.showTitle).setProgress(100, Math.round(l.part * 100), l.part == 0).setOngoing(true).setShowWhen(false).setContentIntent(PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)).build();
        try { if (Build.VERSION.SDK_INT >= 29) startForeground(3, b, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC); else startForeground(3, b); } catch (RuntimeException ignored) { }
    }
    void show() { if (!l.busy()) { stopForeground(STOP_FOREGROUND_REMOVE); l.service = null; stopSelf(); } else put(); }
    @Override public void onDestroy() { if (l != null && l.service == this) l.service = null; super.onDestroy(); }
}
