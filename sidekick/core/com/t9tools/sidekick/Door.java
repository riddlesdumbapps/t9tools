package com.t9tools.sidekick;

import java.io.*;
import java.net.*;

/**
 * A tiny web page the phone shows on its own Wi-Fi, so a long key can be pasted from a tablet or computer instead of typed on a keypad.
 * It only runs while that screen is open, and only takes a key together with the four numbers on the phone's screen.
 */
final class Door implements Runnable {
    interface Owner { /** From a background thread. Either may be empty. */ void keys(String gemini, String tavily); /** Someone opened the page. */ void opened(); }
    private final ServerSocket in; private final String code; private final Owner owner; private int wrong; private volatile boolean shut;
    Door(InetAddress on, int port, String code, Owner o) throws IOException { in = new ServerSocket(port, 8, on); this.code = code; owner = o; Thread t = new Thread(this, "door"); t.setDaemon(true); t.start(); }
    int port() { return in.getLocalPort(); }
    void close() { shut = true; try { in.close(); } catch (IOException e) { /* already */ } }
    @Override public void run() { while (!shut) try { Socket s = in.accept(); try { s.setSoTimeout(4000); if (!shut) serve(s); } catch (IOException e) { /* that visitor left */ } finally { s.close(); } } catch (IOException e) { if (!shut) try { Thread.sleep(100); } catch (InterruptedException x) { return; } } }

    private void serve(Socket s) throws IOException {
        InputStream i = new BufferedInputStream(s.getInputStream()); String first = line(i); int len = 0; for (int n = 0; n < 100; n++) { String h = line(i); if (h.isEmpty()) break; if (h.toLowerCase(java.util.Locale.US).startsWith("content-length:")) try { len = Integer.parseInt(h.substring(15).trim()); } catch (NumberFormatException e) { len = 0; } }
        if (first.startsWith("GET / ")) { page(s, "200 OK", form("", "", "", "")); owner.opened(); return; }
        if (!first.startsWith("POST /key ") || len <= 0 || len > 4000) { page(s, "404 Not Found", "<h1>Nothing here</h1><p><a href=/>Start again</a></p>"); return; }
        byte[] b = new byte[len]; int got = 0; while (got < len) { int r = i.read(b, got, len - got); if (r < 0) return; got += r; }
        String c = "", g = "", t = ""; for (String kv : new String(b, "UTF-8").split("&")) { int e = kv.indexOf('='); if (e < 0) continue; String k = kv.substring(0, e), v; try { v = URLDecoder.decode(kv.substring(e + 1), "UTF-8").replaceAll("\\s", ""); } catch (IllegalArgumentException x) { v = ""; } if (k.equals("c")) c = v; else if (k.equals("g")) g = v; else if (k.equals("t")) t = v; }
        if (wrong >= 8) { page(s, "403 Forbidden", "<h1>Let's start over</h1><p>That was a few tries. On your phone, press Back until you leave this setup. Then open it again for a new code.</p>"); return; }
        if (!c.equals(code)) { wrong++; page(s, "200 OK", form("That code doesn't match the one on your phone. Your key is still here, so just try the code again.", "", g, t)); return; }
        if (g.isEmpty() && t.isEmpty()) { page(s, "200 OK", form("The key box is empty. Copy your key in step 1, then paste it in step 2.", c, "", "")); return; }
        if (!g.isEmpty() && !good(g) || !t.isEmpty() && !good(t)) { page(s, "200 OK", form("That doesn't look like a whole key. Go back to Google's page, press its copy button, and paste it here again.", c, "", "")); return; }
        page(s, "200 OK", "<h1>Sent to your phone</h1><p>Now look at your phone. It checks the key and tells you if it worked.</p><p>If it did, you can close this page. If not, <a href=/>start again here</a>.</p>"); owner.keys(g, t);
    }
    static boolean good(String k) { return k.matches("[A-Za-z0-9._-]{20,300}"); }
    private static String line(InputStream i) throws IOException { StringBuilder b = new StringBuilder(); int c; while ((c = i.read()) >= 0 && c != '\n') { if (c != '\r') b.append((char) c); if (b.length() > 8000) throw new IOException(); } return b.toString(); }
    private static String safe(String v) { return v.replace("&", "&amp;").replace("<", "&lt;").replace("\"", "&quot;"); }
    private static String form(String say, String c, String g, String t) {
        return "<h1>Connect Sidekick to Gemini</h1>" + (say.isEmpty() ? "<p>There are three steps. Leave your phone open beside you while you do them.</p>" : "<p class=say>" + say + "</p>")
            + "<form method=post action=/key autocomplete=off>"
            + "<section><h2><b>1</b> Get your free key</h2><p>A key is like a long password that lets Sidekick listen and answer with Gemini.</p><p><a class=go href=https://aistudio.google.com/apikey target=_blank rel=noreferrer>Open Google's key page</a></p>"
            + "<ul><li>It opens in a new tab. Sign in with your Google account, and accept the terms if it asks.<li>If there's already a key in the list, you can use that one. If not, press <strong>Create API key</strong>.<li>If it asks for a name or a project, keep what it suggests and press <strong>Create key</strong>.<li>Press <strong>Copy key</strong>, or the small copy picture beside the key.<li>Come back to this tab.</ul><p class=sm>You don't need a credit card. If Google offers to set up billing, skip it.</p></section>"
            + "<section><h2><b>2</b> Paste your key</h2><label>Press and hold in this box, then choose Paste<input name=g autocapitalize=off autocorrect=off spellcheck=false value=\"" + safe(g) + "\"></label><p class=sm>It's one long line of letters and numbers.</p></section>"
            + "<section><h2><b>3</b> Type the code from your phone</h2><label>The four numbers on your phone's screen<input name=c inputmode=numeric maxlength=4 class=code value=\"" + safe(c) + "\"></label><button>Send to my phone</button></section>"
            + "<details" + (t.isEmpty() ? "" : " open") + "><summary>Extra: more web searches (you can skip this)</summary><p>Sidekick already searches the web for free, with a small limit. If you ever run into it, make a free account at <a href=https://app.tavily.com target=_blank rel=noreferrer>app.tavily.com</a> and paste its key here for up to 1,000 searches a month.</p><label>Tavily key<input name=t autocapitalize=off spellcheck=false value=\"" + safe(t) + "\"></label></details></form>"
            + "<p class=sm>On the free plan, Google may use what you ask, including recordings of your voice, to improve its products, and people may review it. It's best to leave out private things.</p>";
    }
    private static void page(Socket s, String status, String body) throws IOException {
        byte[] b = ("<!DOCTYPE html><html lang=en><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><title>Connect Sidekick</title><style>body{font:18px/1.5 sans-serif;max-width:32em;margin:auto;padding:1em;color:#000;background:#fff}h1{font-size:1.5em}h2{font-size:1.2em;margin:.2em 0 .6em}h2 b{display:inline-block;width:1.7em;line-height:1.7em;text-align:center;border-radius:50%;background:#1b64be;color:#fff;margin-right:.3em}section{border:1px solid #c8c8c8;border-radius:10px;padding:1em;margin:1em 0}ul{padding-left:1.2em}li{margin:.5em 0}.go{display:inline-block;font-weight:bold;color:#fff;background:#1b64be;border-radius:6px;padding:.7em 1.2em;text-decoration:none}.code{font-size:1.6em;letter-spacing:.3em;max-width:7em}label{display:block;margin:1em 0;font-weight:bold}input{display:block;width:100%;box-sizing:border-box;font:inherit;padding:.6em;margin-top:.3em;border:2px solid #1b64be;border-radius:6px}button{font:inherit;font-weight:bold;color:#fff;background:#1b64be;border:0;border-radius:6px;padding:.7em 1.2em;margin:1em 0}.say{background:#fde3d6;padding:.6em;border-radius:6px}.sm{font-size:.85em;color:#444}</style>" + body).getBytes("UTF-8");
        OutputStream o = s.getOutputStream(); o.write(("HTTP/1.1 " + status + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: " + b.length + "\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; form-action 'self'\r\nConnection: close\r\n\r\n").getBytes("UTF-8")); o.write(b); o.flush();
    }
}
