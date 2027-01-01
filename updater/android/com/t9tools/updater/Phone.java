package com.t9tools.updater;

import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** What's on the phone, and the app's own small files. */
final class Phone {
    static PackageInfo info(Context c, String pkg) { try { return c.getPackageManager().getPackageInfo(pkg, 0); } catch (PackageManager.NameNotFoundException e) { return null; } }
    static int code(Context c, String pkg) { PackageInfo p = info(c, pkg); return p == null ? 0 : p.versionCode; }
    @SuppressWarnings("deprecation")
    static String signer(Context c, String pkg) { try { return cert(c.getPackageManager().getPackageInfo(pkg, PackageManager.GET_SIGNATURES)); } catch (PackageManager.NameNotFoundException e) { return ""; } }
    /** SHA-256 of the one certificate it was signed with. An app with more than one isn't ours. */
    @SuppressWarnings("deprecation")
    static String cert(PackageInfo p) {
        if (p == null || p.signatures == null || p.signatures.length != 1) return "";
        try { return hex(MessageDigest.getInstance("SHA-256").digest(p.signatures[0].toByteArray())); } catch (Exception e) { return ""; }
    }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16)); return s.toString(); }
    static boolean fits(Catalog.Entry e) {
        if (Build.VERSION.SDK_INT < e.sdk) return false; if (e.abi.isEmpty()) return true;
        for (String a : Build.SUPPORTED_ABIS) if ((" " + e.abi + " ").contains(" " + a + " ")) return true; return false;
    }

    private static File list(Context c) { return new File(c.getFilesDir(), "updates.txt"); }
    static String saved(Context c) { return read(list(c)); }
    static void saveList(Context c, String t) throws IOException { write(list(c), t); c.getSharedPreferences("state", 0).edit().putLong("checked", System.currentTimeMillis()).apply(); }
    private static File betaList(Context c) { return new File(c.getFilesDir(), "betas.txt"); }
    static String betas(Context c) { return read(betaList(c)); }
    static void saveBetas(Context c, String t) throws IOException { if (t == null) betaList(c).delete(); else write(betaList(c), t); }
    /** Every app on offer, with the betas if they were asked for. */
    static Catalog all(Context c) { return Catalog.join(saved(c), wantsBetas(c) ? betas(c) : null); }
    static boolean wantsBetas(Context c) { String s = read(settings(c)); return s != null && ("\n" + s).contains("\nbetas 1"); }
    static long checked(Context c) { return c.getSharedPreferences("state", 0).getLong("checked", 0); }
    static File settings(Context c) { return new File(c.getFilesDir(), "settings.txt"); }
    static String read(File f) { try (InputStream i = new android.util.AtomicFile(f).openRead()) { return Net.text(i, 1 << 20); } catch (IOException e) { return null; } }
    static void write(File f, String t) throws IOException {
        android.util.AtomicFile a = new android.util.AtomicFile(f); FileOutputStream o = a.startWrite();
        try { o.write(t.getBytes(StandardCharsets.UTF_8)); a.finishWrite(o); } catch (IOException e) { a.failWrite(o); throw e; }
    }
    /** How often to look: 0 every day, 1 every week, 2 never. */
    static int often(Context c) { String s = read(settings(c)); if (s != null) for (String l : s.split("\n")) if (l.startsWith("often ")) try { return Integer.parseInt(l.substring(6).trim()); } catch (NumberFormatException e) { return 0; } return 0; }
}
