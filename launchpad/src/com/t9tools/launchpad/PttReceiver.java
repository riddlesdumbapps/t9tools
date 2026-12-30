package com.t9tools.launchpad;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

/** Broadcasts about the push-to-talk button. Off in the manifest until something is assigned to it. */
public final class PttReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (a == null) return;
        long now = SystemClock.elapsedRealtime();
        switch (a) {
            case Ptt.SONIM_DOWN: case Ptt.DOWN: Ptt.log("Message: pressed"); Ptt.down(c, now); break;
            case Ptt.SONIM_UP: case Ptt.UP: Ptt.log("Message: let go"); Ptt.up(c, now); break;
        }
    }
}
