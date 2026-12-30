package com.t9tools.launchpad;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;

/**
 * "Launchpad PTT" in the phone's list of apps for the button, for phones that can only open an app with it. Nothing is
 * drawn. While the button stays down its repeats arrive here, which tells a hold from a tap; without them nothing opens.
 */
public final class PttActivity extends Activity {
    private final Runnable leave = this::finish;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ptt.log("Phone opened Launchpad PTT");
        getWindow().getDecorView().postDelayed(leave, Ptt.holdMs(new Store(this)) + 1500);
    }
    @Override protected void onNewIntent(android.content.Intent i) { super.onNewIntent(i); Ptt.log("Phone opened Launchpad PTT again"); }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getRepeatCount() < 2 || e.getAction() == KeyEvent.ACTION_UP) Ptt.log(PttScreen.name(e));
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BACK || !Ptt.isKey(new Store(this), e) && !PttScreen.candidate(new Store(this), e)) { finish(); return true; }
        if (!Ptt.isKey(new Store(this), e)) new Store(this).put("pttcode", String.valueOf(k));
        Ptt.key(this, e);
        if (e.getAction() == KeyEvent.ACTION_UP) finish();
        return true;
    }
    @Override protected void onStop() { super.onStop(); if (!isFinishing()) finish(); }
    @Override protected void onDestroy() { super.onDestroy(); getWindow().getDecorView().removeCallbacks(leave); }
    @Override public void finish() { super.finish(); overridePendingTransition(0, 0); }
}
