package com.t9tools.podbooth;

import java.util.*;

/** All the plain lists. */
final class Lists {
    static ListPage menu(MainActivity m, ShelfPage shelf, Show s) {
        return new ListPage(m) { { title = "Menu"; } @Override void fill() {
            if (s != null) add("Move " + s.title, () -> { m.back(); shelf.carry(); }).small("Put it on another key"); add("Look for new episodes", () -> { Fresh.all(m, () -> m.note(m.db.fresh(100).isEmpty() ? "Nothing new right now" : "Done")); m.back(); });
            add("Up next", () -> m.go(queue(m))).value(n(m.db.queue().size())); add("Downloads", () -> m.go(downloads(m))).value(n(m.db.kept().size())); add("Marked spots", () -> m.go(marks(m))).value(n(m.db.marks().size())); add("Settings", () -> m.go(settings(m))); add("About Podbooth", () -> m.go(about(m)));
        } private String n(int i) { return i == 0 ? "" : "" + i; } }.ready();
    }
    private static String small(Ep e) { String d = e.begun() ? e.left() : Ep.minutes(e.secs); return e.showTitle + (d.isEmpty() ? "" : "  \u2022  " + d); }
    static ListPage queue(MainActivity m) { return new ListPage(m) { { title = "Up next"; okName = "Play"; leftName = "Take out"; empty = "Nothing lined up. On an episode, press Options and choose Play next or Add to up next. They play one after the other."; } @Override void fill() { for (Ep e : m.db.queue()) add(e.title, () -> m.play(e)).small(small(e)).art(e.picture(), e.showTitle).soft(() -> { m.db.unqueue(e); refresh(); }); } }.ready(); }
    static ListPage downloads(MainActivity m) {
        return new ListPage(m) { { title = "Downloads"; okName = "Play"; leftName = "Delete"; empty = "No downloads. Downloaded episodes play without internet."; } @Override void fill() {
            long all = 0; for (Ep e : m.db.kept()) { String v = e.load == Ep.FAILED ? "Failed" : m.loads.now == e.id ? Math.round(m.loads.part * 100) + "%" : e.load == Ep.WAITING ? "Waiting" : ""; if (e.load == Ep.HERE) all += new java.io.File(e.file).length(); add(e.title, () -> { if (e.load == Ep.FAILED) { m.loads.want(e); refresh(); } else m.play(e); }).small(small(e)).art(e.picture(), e.showTitle).value(v).soft(() -> { if (m.player.is(e) && m.player.playing()) m.note("It's playing right now"); else { m.loads.remove(e); refresh(); } }); }
            sub = all == 0 ? "" : all < 1000000000L ? Math.max(1, all / 1000000) + " MB" : String.format(Locale.US, "%.1f GB", all / 1e9);
        } }.ready();
    }
    static ListPage marks(MainActivity m) { return new ListPage(m) { { title = "Marked spots"; okName = "Play"; leftName = "Delete"; empty = "No marked spots. While an episode plays, press * to mark the spot, and find it again here."; } @Override void fill() { for (Db.Mark k : m.db.marks()) add(k.of.title, () -> { m.player.play(k.of, Math.max(1, k.pos - 3000)); m.playing(); }).small(k.of.showTitle).art(k.of.picture(), k.of.showTitle).value(Ep.clock(k.pos)).soft(() -> { m.db.unmark(k); refresh(); }); } }.ready(); }
    static ListPage topics(MainActivity m, DiscoverPage d) { ListPage p = new ListPage(m) { { title = "Topics"; okName = "Choose"; } @Override void fill() { for (int i = 0; i < Charts.TOPIC.length; i++) { final int t = Charts.TOPIC[i]; add(Charts.TOPICS[i], () -> { m.back(); d.topic(t); }).value(t == DiscoverPage.topic ? "Now" : ""); } } }; p.refresh(); for (int i = 0; i < Charts.TOPIC.length; i++) if (Charts.TOPIC[i] == DiscoverPage.topic) p.at = i; return p; }
    static ListPage results(MainActivity m, String words) {
        final List<Charts.Entry>[] got = new List[1]; ListPage p = new ListPage(m) { { title = words; empty = "Looking"; } @Override void fill() { if (got[0] != null) for (Charts.Entry e : got[0]) add(e.title, () -> DiscoverPage.open(m, e)).small(e.author.isEmpty() ? e.topic : e.author).art(e.art, e.title); } };
        new Thread(() -> { List<Charts.Entry> l = new ArrayList<>(); String t = null; try { l = Charts.search(words, m.prefs.land()); if (l.isEmpty()) t = "Nothing found. Press Back and try fewer or other words."; } catch (Exception e) { t = Net.online(m) ? "Apple's search didn't answer. Press Back and try again in a minute." : "No internet right now."; } final List<Charts.Entry> r = l; final String x = t; m.main.post(() -> { got[0] = r; if (x != null) p.empty = x; p.refresh(); m.redraw(); }); }, "search").start(); return p;
    }
    static ListPage settings(MainActivity m) {
        return new ListPage(m) { { title = "Settings"; okName = "Change"; } private String on(boolean b) { return b ? "On" : "Off"; } @Override void fill() {
            Prefs p = m.prefs; add("Get new episodes", () -> { p.set("auto", !p.auto()); Fresh.auto(m); refresh(); }).small("The newest of each show, on Wi-Fi").value(on(p.auto())); add("Delete after listening", () -> { p.set("clean", !p.clean()); refresh(); }).small("Only the download, not the episode").value(on(p.clean()));
            add("Jump forward", () -> { int f = p.forward(); p.set("forward", f == 15 ? 30 : f == 30 ? 45 : f == 45 ? 60 : 15); refresh(); }).small("With the Right key while playing").value(p.forward() + " s"); if (Loads.hasCard(m)) add("Keep downloads on", () -> { p.set("card", !p.card()); refresh(); }).small("For downloads from now on").value(p.card() ? "SD card" : "Phone");
            add("Trending country", () -> m.go(lands(m))).value(Prefs.name(p.land())); add("Bring shows from another app", m::bring).small("With the OPML file it saved"); add("Save a list of my shows", m::export).small("An OPML file in Download, for other apps");
        } }.ready();
    }
    private static ListPage lands(MainActivity m) { ListPage l = new ListPage(m) { { title = "Trending country"; okName = "Choose"; } @Override void fill() { for (String s : Prefs.LANDS) add(Prefs.name(s), () -> { m.prefs.set("land", s); m.back(); }).value(s.equals(m.prefs.land()) ? "Now" : ""); } }; l.refresh(); l.at = Arrays.asList(Prefs.LANDS).indexOf(m.prefs.land()); return l; }
    static Page about(MainActivity m) { return new AboutPage(m, "Podbooth " + MainActivity.VERSION, "A T9Tools app", "A podcast player for keypad phones, set in a recording booth from the 80s.\n\nKeys\n0 plays and pauses, everywhere.\nWhile playing: Left and Right jump, hold them to wind. Up and Down change the volume. * marks a spot. # goes to the next part.\nOn My shows: 1 to 9 open a show.\nOn an episode: * opens its options.\n\nWhere things come from\nTrending lists and search: Apple Podcasts. Episodes come straight from each show's own feed. Top picks are chosen by T9Tools. Podbooth has no account, no ads and no tracking of its own; the shows' own servers see a download like they do from any podcast app.\n\nMade with Media3 by Google (Apache 2.0). Letters: Rubik and DSEG (Open Font License), Permanent Marker (Apache 2.0).\n\ngithub.com/t9tools"); }
}
