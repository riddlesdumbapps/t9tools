package com.t9tools.podbooth;

import android.util.Xml;
import java.io.*;
import java.text.*;
import java.util.*;
import org.xmlpull.v1.*;

/** Reads a podcast's feed (RSS), as strictly as needed and as forgiving as possible. */
final class Feed {
    /** Stops reading once it meets episodes that are already known: big feeds hold many hundreds. */ interface Known { boolean has(String guid); }
    static List<Ep> read(InputStream in, Show s, Known known) throws IOException, XmlPullParserException {
        XmlPullParser p = Xml.newPullParser(); p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false); p.setFeature("http://xmlpull.org/v1/doc/features.html#relaxed", true); p.setInput(in, null);
        List<Ep> l = new ArrayList<>(); Ep e = null; boolean rss = false; int row = 0; String title = "", sum = "", image = "", itTitle = ""; int skip = 0;
        for (int t = p.getEventType(); t != XmlPullParser.END_DOCUMENT; ) {
            try { t = p.next(); } catch (XmlPullParserException x) { if (l.size() > 0) break; throw x; } catch (EOFException x) { if (l.size() > 0) break; throw x; }
            if (t == XmlPullParser.START_TAG) {
                String n = p.getName().toLowerCase(Locale.ROOT);
                if (n.equals("rss") || n.equals("rdf:rdf") || n.equals("channel")) { rss = true; continue; } if (!rss) throw new XmlPullParserException("Not a podcast feed");
                if (n.equals("item")) { e = new Ep(); title = sum = itTitle = ""; continue; }
                if (e == null) {
                    if (n.equals("title")) { String v = text(p); if (s.title.isEmpty() || skip++ == 0 && !v.isEmpty()) s.title = Show.plain(v); } else if (n.equals("itunes:author")) s.author = Show.plain(text(p)); else if (n.equals("description") || n.equals("itunes:summary")) { String v = text(p); if (v.length() > s.about.length() || n.equals("description")) { if (!v.isEmpty()) s.about = v; } }
                    else if (n.equals("link")) { String v = text(p); if (!v.isEmpty()) s.link = v; } else if (n.equals("itunes:image")) { String v = at(p, "href"); if (!v.isEmpty()) { s.art = v; image = v; } } else if (n.equals("image")) { String v = inside(p, "url"); if (image.isEmpty() && !v.isEmpty()) s.art = v; }
                    else if (n.equals("itunes:new-feed-url")) { String v = text(p); if (v.startsWith("http")) moved = v; }
                } else {
                    if (n.equals("title")) title = text(p); else if (n.equals("itunes:title")) itTitle = text(p); else if (n.equals("guid")) e.guid = text(p); else if (n.equals("pubdate")) e.date = date(text(p)); else if (n.equals("itunes:duration")) e.secs = seconds(text(p));
                    else if (n.equals("enclosure")) { String u = at(p, "url"), type = at(p, "type"); if (!u.isEmpty() && (e.url.isEmpty() || type.startsWith("audio"))) { if (!type.startsWith("image")) { e.url = u; try { e.size = Long.parseLong(at(p, "length")); } catch (NumberFormatException ignored) { } } } }
                    else if (n.equals("content:encoded")) e.about = text(p); else if (n.equals("description") || n.equals("itunes:summary")) { String v = text(p); if (v.length() > sum.length()) sum = v; }
                    else if (n.equals("itunes:image")) e.art = at(p, "href"); else if (n.equals("podcast:chapters")) e.chapters = at(p, "url");
                }
            } else if (t == XmlPullParser.END_TAG && e != null && p.getName().equalsIgnoreCase("item")) {
                e.title = Show.plain(title.isEmpty() ? itTitle : title); if (sum.length() > e.about.length()) e.about = sum; if (e.about.length() > 20000) e.about = e.about.substring(0, 20000); if (e.guid.isEmpty()) e.guid = e.url; if (e.title.isEmpty()) e.title = "Episode";
                if (e.url.startsWith("http")) { if (e.art.equals(s.art)) e.art = ""; l.add(e); row = known != null && known.has(e.guid) ? row + 1 : 0; if (row >= 12) break; } e = null; if (l.size() >= 3000) break;
            }
        }
        if (!rss) throw new XmlPullParserException("Not a podcast feed"); return l;
    }
    /** The feed says it lives somewhere else now. */ static volatile String moved;
    private static String at(XmlPullParser p, String n) { String v = p.getAttributeValue(null, n); return v == null ? "" : v.trim(); }
    private static String text(XmlPullParser p) throws IOException, XmlPullParserException { StringBuilder b = new StringBuilder(); int deep = 1; while (deep > 0) { int t = p.next(); if (t == XmlPullParser.TEXT) b.append(p.getText()); else if (t == XmlPullParser.START_TAG) deep++; else if (t == XmlPullParser.END_TAG) deep--; else if (t == XmlPullParser.END_DOCUMENT) break; } return b.toString().trim(); }
    private static String inside(XmlPullParser p, String want) throws IOException, XmlPullParserException { String r = ""; int deep = 1; while (deep > 0) { int t = p.next(); if (t == XmlPullParser.START_TAG) { if (p.getName().equalsIgnoreCase(want)) r = text(p); else deep++; } else if (t == XmlPullParser.END_TAG) deep--; else if (t == XmlPullParser.END_DOCUMENT) break; } return r; }
    static int seconds(String s) { try { int r = 0; for (String x : s.trim().split(":")) r = r * 60 + (int) Double.parseDouble(x.trim()); return r; } catch (NumberFormatException e) { return 0; } }
    private static final String[] DATES = {"EEE, d MMM yyyy HH:mm:ss Z", "EEE, d MMM yyyy HH:mm Z", "d MMM yyyy HH:mm:ss Z", "EEE, d MMM yyyy HH:mm:ss zzz", "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "EEE, d MMM yyyy HH:mm:ss", "yyyy-MM-dd"};
    static long date(String s) { s = s.trim().replace("GMT", "+0000").replace("UTC", "+0000").replaceAll("\\bUT$", "+0000"); for (String f : DATES) { SimpleDateFormat d = new SimpleDateFormat(f, Locale.US); d.setTimeZone(TimeZone.getTimeZone("UTC")); ParsePosition p = new ParsePosition(0); Date r = d.parse(s, p); if (r != null && (p.getIndex() == s.length() || f.endsWith("ss") || f.endsWith("dd"))) return r.getTime(); } return 0; }

    /** The list of shows another podcast app saved (OPML). */
    static List<Show> opml(InputStream in) throws IOException, XmlPullParserException {
        XmlPullParser p = Xml.newPullParser(); p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false); p.setFeature("http://xmlpull.org/v1/doc/features.html#relaxed", true); p.setInput(in, null); List<Show> l = new ArrayList<>(); Set<String> seen = new HashSet<>();
        for (int t = p.getEventType(); t != XmlPullParser.END_DOCUMENT; t = p.next()) if (t == XmlPullParser.START_TAG && p.getName().equalsIgnoreCase("outline")) { String u = at(p, "xmlUrl"); if (u.isEmpty()) u = at(p, "xmlurl"); if (u.isEmpty() || !seen.add(u)) continue; Show s = new Show(); s.feed = u; s.title = Show.plain(at(p, "title").isEmpty() ? at(p, "text") : at(p, "title")); l.add(s); } return l;
    }
    static String opml(List<Show> l) { StringBuilder b = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<opml version=\"2.0\">\n<head><title>Podbooth shows</title></head>\n<body>\n"); for (Show s : l) b.append("<outline type=\"rss\" text=\"").append(x(s.title)).append("\" title=\"").append(x(s.title)).append("\" xmlUrl=\"").append(x(s.feed)).append("\"/>\n"); return b.append("</body>\n</opml>\n").toString(); }
    private static String x(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;"); }
}
