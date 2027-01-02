package com.t9tools.podbooth;

import android.content.Context;
import android.net.*;
import java.io.*;
import java.net.*;
import java.util.zip.GZIPInputStream;

/** Fetching things. Follows redirects itself, because podcast links hop through many trackers, also between http and https. */
final class Net {
    static final String NAME = "Podbooth/0.1 (Android podcast player; T9Tools)";
    /** Tests send everything to a local stand-in through this. */ interface Detour { String to(String url); } static Detour detour;
    static final class Answer implements Closeable { HttpURLConnection c; InputStream in; int code; String url, etag, modified; long length; @Override public void close() { try { if (in != null) in.close(); } catch (IOException ignored) { } c.disconnect(); } }

    static Answer open(String url, long from, String etag, String modified) throws IOException {
        String u = url.trim(); if (u.startsWith("feed://")) u = "http://" + u.substring(7);
        for (int hop = 0; hop < 14; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(detour == null ? u : detour.to(u)).openConnection(); c.setInstanceFollowRedirects(false); c.setConnectTimeout(15000); c.setReadTimeout(30000); c.setRequestProperty("User-Agent", NAME);
            if (from >= 0) { c.setRequestProperty("Accept-Encoding", "identity"); if (from > 0) c.setRequestProperty("Range", "bytes=" + from + "-"); } else c.setRequestProperty("Accept-Encoding", "gzip");
            if (etag != null && !etag.isEmpty()) c.setRequestProperty("If-None-Match", etag); if (modified != null && !modified.isEmpty()) c.setRequestProperty("If-Modified-Since", modified);
            int code = c.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) { String to = c.getHeaderField("Location"); c.disconnect(); if (to == null) throw new IOException("lost"); u = new URL(new URL(u), to).toString(); continue; }
            Answer a = new Answer(); a.c = c; a.code = code; a.url = u; a.etag = c.getHeaderField("ETag"); a.modified = c.getHeaderField("Last-Modified"); a.length = c.getContentLengthLong();
            if (code == 200 || code == 206) { a.in = new BufferedInputStream(c.getInputStream(), 32768); if ("gzip".equalsIgnoreCase(c.getContentEncoding())) a.in = new GZIPInputStream(a.in, 32768); } return a;
        }
        throw new IOException("Too many redirects");
    }
    static byte[] bytes(String url, int most) throws IOException {
        try (Answer a = open(url, -1, null, null)) { if (a.in == null) throw new IOException("Answer " + a.code); ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; for (int n; (n = a.in.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > most) throw new IOException("Too big"); } return o.toByteArray(); }
    }
    static String text(String url) throws IOException { return new String(bytes(url, 4 << 20), "UTF-8"); }
    static boolean online(Context c) { NetworkCapabilities n = caps(c); return n != null && n.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET); }
    /** On Wi-Fi, or anything else that isn't counted. */
    static boolean free(Context c) { NetworkCapabilities n = caps(c); return n != null && n.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED); }
    private static NetworkCapabilities caps(Context c) { ConnectivityManager m = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE); try { return m.getNetworkCapabilities(m.getActiveNetwork()); } catch (RuntimeException e) { return null; } }
}
