package com.t9tools.launchpad;

import android.app.AlarmManager;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.telephony.PhoneStateListener;
import android.telephony.ServiceState;
import android.telephony.SignalStrength;
import android.telephony.TelephonyDisplayInfo;
import android.telephony.TelephonyManager;

/** Live values for the status row. Only listens while the launcher is on screen. */
@SuppressWarnings("deprecation")   // PhoneStateListener works on every version this app supports
final class Status {
    int battery = -1, signal, wifi = -1, ringer = AudioManager.RINGER_MODE_NORMAL;   // wifi: -1 off, else 0-4
    boolean charging, airplane, bluetooth, alarm, noSim, noService, wifiData;
    long alarmAt;                                  // when the next alarm rings, 0 for none
    String network = "", carrier = "";

    private final Context c;
    private final Runnable changed, detail;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final TelephonyManager tm;
    private boolean running, nr;

    /** @param detail called for news that only the quick settings page could show, such as a volume */
    Status(Context c, Runnable changed, Runnable detail) { this.c = c; this.changed = changed; this.detail = detail; tm = c.getSystemService(TelephonyManager.class); }

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context x, Intent i) {
            if (Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) { battery(i); ifNew(); return; }     // often only the voltage has moved
            read();
            if (i.getAction() != null && i.getAction().startsWith("android.intent.action.TIME")) { seen = all(); changed.run(); }      // the clock
            else if (!ifNew()) detail.run();
        }
    };
    private String seen = "";
    private String all() { return battery + " " + charging + signal + wifi + wifiData + ringer + airplane + bluetooth + noSim + noService + alarmAt + network + "/" + carrier; }
    /** Phones report signal and battery every few seconds, mostly without a change anyone could see. Those must not cost a redraw. */
    private boolean ifNew() {
        String now = all();
        if (now.equals(seen)) return false;
        seen = now;
        changed.run();
        return true;
    }
    private final ConnectivityManager.NetworkCallback net = new ConnectivityManager.NetworkCallback() {
        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities nc) {
            int level = level(nc);
            boolean ok = nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            main.post(() -> { if (wifi != level || wifiData != ok) { wifi = level; wifiData = ok; ifNew(); } });
        }
        @Override public void onLost(Network n) { main.post(() -> { wifi = -1; ifNew(); }); }
    };
    private static int level(NetworkCapabilities nc) {
        int s = Build.VERSION.SDK_INT >= 29 ? nc.getSignalStrength() : -55;
        return s >= -55 ? 4 : s >= -66 ? 3 : s >= -77 ? 2 : s >= -88 ? 1 : s <= -127 ? 4 : 0;
    }
    private PhoneStateListener phone;
    private final class Phone extends PhoneStateListener {
        @Override public void onSignalStrengthsChanged(SignalStrength s) { signal = s.getLevel(); ifNew(); }
        @Override public void onServiceStateChanged(ServiceState s) {
            noService = s.getState() != ServiceState.STATE_IN_SERVICE;
            read(); ifNew();
        }
        @Override public void onDataConnectionStateChanged(int state, int type) { read(); ifNew(); }
        @Override public void onDisplayInfoChanged(TelephonyDisplayInfo d) {
            int o = d.getOverrideNetworkType();
            nr = o == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA || o == TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED;
            read(); ifNew();
        }
    }

    void start() {
        if (running) return;
        running = true;
        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        f.addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED);
        f.addAction("android.bluetooth.adapter.action.STATE_CHANGED");
        f.addAction("android.intent.action.SIM_STATE_CHANGED");
        f.addAction("android.media.VOLUME_CHANGED_ACTION");
        f.addAction("android.net.wifi.WIFI_STATE_CHANGED");
        f.addAction(android.app.NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED);
        f.addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        f.addAction(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        Intent sticky = Build.VERSION.SDK_INT >= 33 ? c.registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED) : c.registerReceiver(receiver, f);
        if (sticky != null && Intent.ACTION_BATTERY_CHANGED.equals(sticky.getAction())) battery(sticky);
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        wifi = -1;
        try {                                      // now if we can, or the symbol would blink each time we come back
            Network n = cm.getActiveNetwork();
            NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
            if (nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) { wifi = level(nc); wifiData = nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED); }
            cm.registerNetworkCallback(
                new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), net);
        } catch (RuntimeException e) { /* no Wi-Fi icon */ }
        if (tm != null) {
            phone = new Phone();
            listen(PhoneStateListener.LISTEN_SIGNAL_STRENGTHS);
            listen(PhoneStateListener.LISTEN_SERVICE_STATE);
            listen(PhoneStateListener.LISTEN_DATA_CONNECTION_STATE);
            if (Build.VERSION.SDK_INT >= 31) listen(PhoneStateListener.LISTEN_DISPLAY_INFO_CHANGED);
        }
        read();
        seen = all();
    }
    private int events;
    /** Added one at a time, so that one the phone refuses doesn't take the others with it. */
    private void listen(int event) {
        try { tm.listen(phone, events | event); events |= event; }
        catch (RuntimeException e) { /* that value stays at its default */ }
    }

    void stop() {
        if (!running) return;
        running = false;
        c.unregisterReceiver(receiver);
        try { c.getSystemService(ConnectivityManager.class).unregisterNetworkCallback(net); } catch (RuntimeException e) { /* was never registered */ }
        if (tm != null) tm.listen(phone, PhoneStateListener.LISTEN_NONE);
        events = 0;
    }

    private void battery(Intent i) {
        int max = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        battery = max <= 0 ? -1 : i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / max;
        charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    }

    private void read() {
        airplane = Settings.Global.getInt(c.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, 0) != 0;
        ringer = c.getSystemService(AudioManager.class).getRingerMode();
        AlarmManager.AlarmClockInfo next = c.getSystemService(AlarmManager.class).getNextAlarmClock();
        alarm = next != null;
        alarmAt = next == null ? 0 : next.getTriggerTime();
        BluetoothManager bm = c.getSystemService(BluetoothManager.class);
        try { bluetooth = bm != null && bm.getAdapter() != null && bm.getAdapter().isEnabled(); }
        catch (SecurityException e) { bluetooth = false; }
        if (tm == null) { noSim = true; return; }
        int sim = tm.getSimState();
        noSim = sim == TelephonyManager.SIM_STATE_ABSENT;
        carrier = tm.getNetworkOperatorName() == null ? "" : tm.getNetworkOperatorName();
        try { network = nr ? "5G" : typeName(tm.getDataNetworkType()); } catch (SecurityException e) { network = nr ? "5G" : ""; }
    }

    static String typeName(int t) {
        switch (t) {
            case TelephonyManager.NETWORK_TYPE_NR: return "5G";
            case TelephonyManager.NETWORK_TYPE_LTE: return "LTE";
            case TelephonyManager.NETWORK_TYPE_HSPAP: case TelephonyManager.NETWORK_TYPE_HSPA: case TelephonyManager.NETWORK_TYPE_HSDPA:
            case TelephonyManager.NETWORK_TYPE_HSUPA: case TelephonyManager.NETWORK_TYPE_UMTS: case TelephonyManager.NETWORK_TYPE_EVDO_A: return "3G";
            case TelephonyManager.NETWORK_TYPE_EDGE: case TelephonyManager.NETWORK_TYPE_GPRS: case TelephonyManager.NETWORK_TYPE_GSM: return "2G";
            default: return "";
        }
    }
}
