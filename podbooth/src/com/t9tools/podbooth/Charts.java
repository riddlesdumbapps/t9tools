package com.t9tools.podbooth;

import android.content.Context;
import java.io.*;
import java.util.*;
import org.json.*;

/** What's popular, and looking for shows. Popular lists and search come from Apple Podcasts; our own top picks are in picks.json. */
final class Charts {
    static final class Entry { String id = "", title = "", author = "", topic = "", about = "", art = "", feed = ""; /** Places gained since the last day's list. */ int moved; boolean entered; }
    static final int[] TOPIC = {0, 1303, 1488, 1489, 1545, 1318, 1321, 1533, 1310, 1309, 1304, 1487, 1512, 1324, 1301, 1305, 1314, 1502, 1483};
    static final String[] TOPICS = {"Everything", "Comedy", "True crime", "News", "Sports", "Technology", "Business", "Science", "Music", "TV and film", "Education", "History", "Health and fitness", "Society and culture", "Arts", "Kids and family", "Religion and spirituality", "Leisure", "Fiction"};

    /** The top 50 of a country. Keeps the last day's list, so it can say what went up and down. */
    static List<Entry> top(Context c, String land, int topic) throws IOException {
        File f = file(c, land, topic), old = new File(f.getPath() + ".old"); String s = Net.text("https://itunes.apple.com/" + land + "/rss/toppodcasts/limit=50" + (topic > 0 ? "/genre=" + topic : "") + "/json"); List<Entry> l = parse(s); if (l.isEmpty()) throw new IOException("Empty list");
        if (f.exists() && System.currentTimeMillis() - f.lastModified() > 18 * 3600000L || !old.exists() && f.exists() && System.currentTimeMillis() - f.lastModified() > 6 * 3600000L) { old.delete(); f.renameTo(old); } else if (f.exists()) { long t = f.lastModified(); write(f, s); f.setLastModified(t); return compare(l, old); } write(f, s); return compare(l, old);
    }
    /** The list as it was last seen, or null. */
    static List<Entry> kept(Context c, String land, int topic) { File f = file(c, land, topic); if (!f.exists()) return null; List<Entry> l = parse(read(f)); return l.isEmpty() ? null : compare(l, new File(f.getPath() + ".old")); }
    private static File file(Context c, String land, int topic) { File d = new File(c.getCacheDir(), "charts"); d.mkdirs(); return new File(d, land + topic); }
    private static List<Entry> compare(List<Entry> l, File old) { if (!old.exists()) return l; List<Entry> o = parse(read(old)); if (o.isEmpty()) return l; for (int i = 0; i < l.size(); i++) { int was = -1; for (int k = 0; k < o.size(); k++) if (o.get(k).id.equals(l.get(i).id)) was = k; if (was < 0) l.get(i).entered = true; else l.get(i).moved = was - i; } return l; }
    static List<Entry> parse(String s) {
        List<Entry> l = new ArrayList<>(); try { JSONObject f = new JSONObject(s).getJSONObject("feed"); JSONArray a = f.optJSONArray("entry"); if (a == null) return l;
            for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Entry e = new Entry(); e.title = label(o, "im:name"); e.author = label(o, "im:artist"); e.about = label(o, "summary"); e.id = o.getJSONObject("id").getJSONObject("attributes").optString("im:id"); e.topic = tidy(o.getJSONObject("category").getJSONObject("attributes").optString("label")); JSONArray m = o.optJSONArray("im:image"); if (m != null && m.length() > 0) e.art = big(m.getJSONObject(m.length() - 1).optString("label")); l.add(e); }
        } catch (JSONException e) { return l; } return l;
    }
    private static String tidy(String s) { return s.replace(" & ", " and "); }
    private static String label(JSONObject o, String n) { JSONObject x = o.optJSONObject(n); return x == null ? "" : Show.plain(x.optString("label")); }
    static String big(String art) { return art.replaceAll("/\\d+x\\d+bb(-\\d+)?\\.(png|jpg|jpeg|webp)$", "/400x400bb.jpg"); }
    /** Where a show's feed is. */
    static Entry find(String id) throws IOException { List<Entry> l = results(Net.text("https://itunes.apple.com/lookup?id=" + id)); if (l.isEmpty()) throw new IOException("Not found"); return l.get(0); }
    static List<Entry> search(String words, String land) throws IOException { return results(Net.text("https://itunes.apple.com/search?media=podcast&limit=40&country=" + land + "&term=" + java.net.URLEncoder.encode(words, "UTF-8"))); }
    private static List<Entry> results(String s) throws IOException {
        List<Entry> l = new ArrayList<>(); try { JSONArray a = new JSONObject(s).getJSONArray("results"); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Entry e = new Entry(); e.feed = o.optString("feedUrl"); if (e.feed.isEmpty()) continue; e.id = o.optString("collectionId"); e.title = Show.plain(o.optString("collectionName")); e.author = Show.plain(o.optString("artistName")); e.topic = tidy(o.optString("primaryGenreName")); e.art = big(o.optString("artworkUrl600", o.optString("artworkUrl100"))); l.add(e); } } catch (JSONException e) { throw new IOException("Odd answer"); } return l;
    }
    static final String PICKS = "https://t9tools.github.io/podbooth/picks.json";
    /** Our own choice: the newest list that was fetched, else the one that came with the app. */
    static List<Entry> picks(Context c) { File f = new File(c.getFilesDir(), "picks.json"); List<Entry> l = f.exists() ? picks(read(f)) : new ArrayList<>(); if (l.isEmpty()) try (InputStream i = c.getAssets().open("picks.json")) { l = picks(all(i)); } catch (IOException ignored) { } return l; }
    static boolean freshen(Context c) { File f = new File(c.getFilesDir(), "picks.json"); if (f.exists() && System.currentTimeMillis() - f.lastModified() < 20 * 3600000L) return false; try { String s = Net.text(PICKS); if (picks(s).isEmpty()) return false; write(f, s); return true; } catch (IOException e) { return false; } }
    static List<Entry> picks(String s) { List<Entry> l = new ArrayList<>(); try { JSONArray a = new JSONObject(s).getJSONArray("picks"); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Entry e = new Entry(); e.id = o.optString("apple"); e.title = o.optString("title"); e.author = o.optString("author"); e.about = o.optString("why"); e.art = o.optString("art"); e.feed = o.optString("feed"); if (!e.title.isEmpty() && (!e.id.isEmpty() || !e.feed.isEmpty())) l.add(e); } } catch (JSONException ignored) { } return l; }
    static String read(File f) { try (InputStream i = new FileInputStream(f)) { return all(i); } catch (IOException e) { return ""; } }
    static String all(InputStream i) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; for (int n; (n = i.read(b)) > 0; ) o.write(b, 0, n); return o.toString("UTF-8"); }
    static void write(File f, String s) throws IOException { File t = new File(f.getPath() + ".part"); try (OutputStream o = new FileOutputStream(t)) { o.write(s.getBytes("UTF-8")); } if (!t.renameTo(f)) { f.delete(); t.renameTo(f); } }
}
