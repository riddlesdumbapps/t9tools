package com.t9tools.atlas;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.annotation.NonNull;
import app.organicmaps.sdk.OrganicMaps;
import app.organicmaps.sdk.location.AndroidNativeProvider;
import app.organicmaps.sdk.location.BaseLocationProvider;
import app.organicmaps.sdk.location.LocationHelper;
import app.organicmaps.sdk.location.LocationProviderFactory;
import app.organicmaps.sdk.util.ConnectionState;

/** Starts the map engine (CoMaps, Apache 2.0). Everything on screen is ours. */
public final class App extends Application {
    static App me;
    OrganicMaps engine;
    SharedPreferences prefs;

    @Override public void onCreate() {
        super.onCreate(); me = this; prefs = getSharedPreferences("maps", MODE_PRIVATE);
        engine = new OrganicMaps(this, "web", BuildConfig.APPLICATION_ID, BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME, BuildConfig.APPLICATION_ID + ".files", new LocationProviderFactory() {
            // The phone has no Google services, so GPS comes straight from Android.
            @Override public boolean isGoogleLocationAvailable(@NonNull Context c) { return false; }
            @Override public BaseLocationProvider getProvider(@NonNull Context c, @NonNull BaseLocationProvider.Listener l) { return new AndroidNativeProvider(c, l); }
        });
        ConnectionState.INSTANCE.initialize(this);
        NotificationChannel ch = new NotificationChannel("directions", "Directions", NotificationManager.IMPORTANCE_LOW); ch.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }
    LocationHelper gps() { return engine.getLocationHelper(); }
}
