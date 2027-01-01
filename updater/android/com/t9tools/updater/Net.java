package com.t9tools.updater;

import android.content.Context;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Everything that goes online: the list, and the files it names. Nothing is ever sent. */
final class Net {
    static String LIST = "https://raw.githubusercontent.com/riddlesdumbapps/t9tools/main/updates.txt", BETAS = "https://raw.githubusercontent.com/riddlesdumbapps/t9tools/main/betas.txt", PICTURES = "https://raw.githubusercontent.com/riddlesdumbapps/t9tools/main/updater/store/";
    /** Something went wrong, in words for the user. */
    static final class Trouble extends IOException { Trouble(String m) { super(m); } }
    interface Progress { void at(long got); boolean stop(); }

    private static HttpURLConnection open(String url, long from) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection(); h.setConnectTimeout(20000); h.setReadTimeout(30000); h.setUseCaches(false); h.setRequestProperty("User-Agent", "T9Tools"); h.setRequestProperty("Accept-Encoding", "identity");
        if (from > 0) h.setRequestProperty("Range", "bytes=" + from + "-"); return h;
    }
    static String text(InputStream i, int most) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; for (int n; (n = i.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > most) throw new IOException("too long"); } return new String(o.toByteArray(), StandardCharsets.UTF_8);
    }
    /** One of the store's pictures, from the phone when it's there. Its name has a piece of its checksum in it. */
    static File picture(Context c, String name) throws IOException {
        File d = new File(c.getFilesDir(), "store"), f = new File(d, name); if (f.length() > 0) return f; d.mkdirs(); File part = File.createTempFile("get", ".part", d); HttpURLConnection h = null;
        try {
            h = open(PICTURES + name, 0); int r = h.getResponseCode(); if (r != 200) throw answer(r);
            try (InputStream i = h.getInputStream(); FileOutputStream o = new FileOutputStream(part)) { byte[] b = new byte[16384]; long got = 0; for (int n; (n = i.read(b)) > 0; ) { if ((got += n) > 2 << 20) throw new IOException("too big"); o.write(b, 0, n); } }
            if (!name.contains("-" + sha(part).substring(0, 8) + ".")) throw new IOException("not that picture"); if (!part.renameTo(f) && f.length() == 0) throw new IOException("couldn't save it"); return f;
        } finally { part.delete(); if (h != null) h.disconnect(); }
    }
    /** Throws away pictures the list no longer names. */
    private static void tidy(Context c, String list) { File[] fs = new File(c.getFilesDir(), "store").listFiles(); long old = System.currentTimeMillis() - 3600000; if (fs != null) for (File f : fs) if (!list.contains(" " + f.getName()) && f.lastModified() < old) f.delete(); }
    private static Trouble answer(int c) { return new Trouble(c == 429 || c == 403 || c >= 500 ? "GitHub is busy right now. Try again in a few minutes." : c == 404 ? "GitHub doesn't have it right now. Try again later." : "GitHub answered with an error (" + c + "). Try again later."); }

    /** Fetches the list and keeps it. Null when that worked, or what went wrong. */
    static String check(Context c) {
        try {
            String t = list(LIST), b = null; if (Catalog.parse(t) == null) throw new Trouble(SIGN_IN);
            if (Phone.wantsBetas(c)) { b = list(BETAS); if (!Catalog.whole(b)) throw new Trouble(SIGN_IN); }
            Phone.saveBetas(c, b); Phone.saveList(c, t); tidy(c, t + b); return null;
        } catch (Trouble e) { return e.getMessage(); } catch (IOException e) { return offline(c); }
    }
    private static final String SIGN_IN = "The answer wasn't the list. Does this Wi-Fi need you to sign in first?";
    private static String list(String url) throws IOException {
        HttpURLConnection h = open(url, 0); try { int r = h.getResponseCode(); if (r != 200) throw answer(r); try (InputStream i = h.getInputStream()) { return text(i, 1 << 20); } } finally { h.disconnect(); }
    }
    static String offline(Context c) {
        android.net.NetworkInfo n = ((android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE)).getActiveNetworkInfo();
        return n == null || !n.isConnected() ? "You're not online. Turn on Wi-Fi or mobile data." : "Couldn't reach GitHub. Check your connection and try again.";
    }

    /** Brings a file in, going on from where an earlier try stopped, and checks it byte for byte against the list. */
    static void fetch(Context c, String url, File to, long size, String sha, Progress p) throws IOException {
        File part = new File(to.getPath() + ".part"); if (part.length() > size) part.delete(); IOException last = null;
        for (int go = 0; go < 4 && part.length() < size; go++) {
            if (p.stop()) return; if (go > 0) try { Thread.sleep(1500L << go); } catch (InterruptedException e) { return; }
            HttpURLConnection h = null;
            try {
                long from = part.length(); h = open(url, from); int r = h.getResponseCode(); if (r == 416) { part.delete(); continue; } if (r != 200 && r != 206) throw answer(r); boolean on = r == 206; if (!on) from = 0;
                try (InputStream i = h.getInputStream(); FileOutputStream o = new FileOutputStream(part, on)) {
                    byte[] b = new byte[65536]; long got = from; for (int n; (n = i.read(b)) > 0; ) { got += n; if (got > size) throw new Trouble("The download wasn't what it should be, so it was thrown away. Try again later."); o.write(b, 0, n); p.at(got); if (p.stop()) return; }
                }
            } catch (Trouble e) { if (e.getMessage().startsWith("The download")) { part.delete(); throw e; } last = e; }
            catch (IOException e) { last = new Trouble(c.getCacheDir().getUsableSpace() < 2 << 20 ? "The phone's storage is full." : offline(c) + " What's already downloaded is kept."); }
            finally { if (h != null) h.disconnect(); }
        }
        if (part.length() != size) { if (last != null) throw last; throw new Trouble("The download stopped early. Try again."); }
        if (!sha(part).equals(sha)) { part.delete(); throw new Trouble("The download wasn't what it should be, so it was thrown away. Try again later."); }
        to.delete(); if (!part.renameTo(to)) throw new Trouble("Couldn't save the download.");
    }
    static String sha(File f) throws IOException {
        try (InputStream i = new FileInputStream(f)) { MessageDigest d = MessageDigest.getInstance("SHA-256"); byte[] b = new byte[65536]; for (int n; (n = i.read(b)) > 0; ) d.update(b, 0, n); return Phone.hex(d.digest()); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }
}
