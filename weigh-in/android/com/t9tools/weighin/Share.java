package com.t9tools.weighin;

import android.content.*;
import android.content.pm.PackageManager;
import android.database.*;
import android.net.Uri;
import android.os.Binder;

/** Lets Nutrition Buddy show the weights kept here. Read only, on this phone only, and only for apps signed with the same key as this one. */
public final class Share extends ContentProvider {
    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri u, String[] a, String b, String[] c, String d) {
        Context x = getContext(); if (x == null || !ours(x, Binder.getCallingUid())) return null;
        String t = Remind.read(x, false); if (t == null) t = Remind.read(x, true);
        MatrixCursor m = new MatrixCursor(new String[]{"weights"}, 1); m.addRow(new Object[]{(t == null ? new Store() : Store.fromCsv(t, true)).share()}); return m;
    }
    /** Is the app that asks signed with the same key? Apps that share a uid always share their key too, so one of them is enough. */
    private static boolean ours(Context x, int uid) {
        PackageManager m = x.getPackageManager(); String[] names = m.getPackagesForUid(uid); return names != null && names.length > 0 && m.checkSignatures(names[0], x.getPackageName()) == PackageManager.SIGNATURE_MATCH;
    }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String a, String[] b) { return 0; }
    @Override public int update(Uri u, ContentValues v, String a, String[] b) { return 0; }
}
