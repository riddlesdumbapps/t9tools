package com.t9tools.podbooth;

import android.graphics.*;
import java.util.*;

/** What can be done with an episode: a small list over the page it belongs to. */
final class EpisodeMenu extends Page {
    private final Ep e; private final ShowPage from; private final List<String> names = new ArrayList<>(); private final List<Runnable> does = new ArrayList<>(); private int at; private float rise = 1;
    EpisodeMenu(MainActivity m, Ep x, ShowPage from) {
        super(m); e = m.db.ep(x.id); this.from = from; if (e == null) return;
        if (e.here()) add("Delete the download", () -> { if (m.player.is(e) && m.player.playing()) m.note("It's playing right now"); else { m.loads.remove(e); m.note("Download deleted"); } }); else if (e.load == Ep.WAITING) add("Stop the download", () -> m.loads.remove(e)); else add("Download", () -> { m.loads.want(e); m.note("It comes in by itself. You can carry on."); });
        if (e.queue > 0) add("Take out of up next", () -> { m.db.unqueue(e); m.note("Taken out"); }); else { add("Play next", () -> { m.db.queue(e, true); m.note("It plays after this one"); }); add("Add to up next", () -> { m.db.queue(e, false); m.note("Added to up next"); }); }
        add(e.done ? "Mark as not heard" : "Mark as heard", () -> { if (m.player.is(e) && m.player.playing()) m.note("It's playing right now"); else { m.db.done(e, !e.done); if (e.done && m.prefs.clean() && e.load == Ep.HERE) m.loads.remove(e); } }); add("About this episode", () -> m.go(new AboutPage(m, e)));
        if (from == null) add("All episodes of this show", () -> { Show s = m.db.show(e.show); if (s != null) m.go(new ShowPage(m, s)); }); else { add(m.prefs.is("oldest" + from.s.id, false) ? "Newest first" : "Oldest first", from::turn); if (!m.about(from.s).isEmpty()) add("About this show", () -> m.go(new AboutPage(m, from.s))); }
    }
    private void add(String n, Runnable r) { names.add(n); does.add(r); }
    @Override boolean over() { return true; }
    @Override void draw(Canvas k) { rise = ease(rise, 0, m.dt, 16); q.p.setShader(null); q.p.setColor((int) (170 * (1 - rise)) << 24 | 0x0A0402); k.drawRect(0, 0, 480, 854, q.p); float h = 74 + names.size() * 58, y = 798 - h + rise * h; q.box(k, 12, y, 456, h, 18, 0xFF24120A); q.p.setStyle(Paint.Style.STROKE); q.p.setStrokeWidth(1.5f); q.p.setColor(0x50FFBE78); k.drawRoundRect(12, y, 468, y + h, 18, 18, q.p); q.p.setStyle(Paint.Style.FILL); q.say(k, e == null ? "" : e.title, 34, y + 42, 20, true, Look.AMBER, 412); for (int i = 0; i < names.size(); i++) { float t = y + 62 + i * 58; if (i == at) q.hot(k, 22, t, 436, 54, 12); q.say(k, names.get(i), 38, t + 35, 23, true, Look.CREAM, 404); } }
    @Override int moving() { return rise > 0 ? 16 : 0; } @Override String[] soft() { return new String[]{"", "Choose", ""}; }
    @Override boolean key(int c, boolean again) { switch (c) { case UP: at = (at + names.size() - 1) % Math.max(1, names.size()); return true; case DOWN: at = (at + 1) % Math.max(1, names.size()); return true; case OK: m.back(); if (at < does.size()) does.get(at).run(); return true; } return c != BACK; }
}
