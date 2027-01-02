package com.t9tools.podbooth;

import android.graphics.Canvas;
import java.util.*;

/** The booth: what's on air and what's new. */
final class HomePage extends Page {
    private List<Ep> list = new ArrayList<>(); private int at; private float scroll, lit; private boolean shows;
    HomePage(MainActivity m) { super(m); lit = m.player.playing() ? 1 : 0; refresh(); }
    @Override void refresh() { Ep was = at < list.size() && at > 0 ? list.get(at) : null; List<Ep> l = new ArrayList<>(); Ep now = m.player.ep; if (now != null) l.add(now); List<Ep> b = m.db.begun(6); if (now == null && !b.isEmpty()) l.add(b.get(0)); for (Ep e : m.db.fresh(25)) { boolean in = false; for (Ep x : l) in |= x.id == e.id; if (!in) l.add(e); } for (Ep e : b) { boolean in = false; for (Ep x : l) in |= x.id == e.id; if (!in) l.add(e); } list = l; shows = m.db.num("SELECT count(*) FROM show WHERE followed=1") > 0; at = 0; if (was != null) for (int i = 0; i < l.size(); i++) if (l.get(i).id == was.id) at = i; }
    private boolean big(int i) { return i == 0 && !list.isEmpty() && (m.player.is(list.get(0)) || list.get(0).begun()); }
    private float top(int i) { boolean b = big(0); return b ? i == 0 ? 0 : 130 + (i - 1) * 56 : 38 + i * 56; }
    @Override void draw(Canvas k) {
        lit = ease(lit, m.player.playing() ? 1 : 0, m.dt, 7); q.room(k, "boothoff", 255); if (lit > 0) q.room(k, "booth", Math.round(255 * lit));
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY); q.shade(k, h < 5 ? "Good night" : h < 12 ? "Good morning" : h < 18 ? "Good afternoon" : "Good evening", 32, 514, 31, true);
        q.box(k, 12, 531, 456, 266, 16, 0x50000000); q.box(k, 12, 528, 456, 266, 16, 0xE0160B07); q.p.setStyle(android.graphics.Paint.Style.STROKE); q.p.setStrokeWidth(1); q.p.setColor(0x29FFBE78); k.drawRoundRect(12, 528, 468, 794, 16, 16, q.p); q.p.setStyle(android.graphics.Paint.Style.FILL);
        if (list.isEmpty()) { q.lines(k, shows ? "You're all caught up" : "Welcome to Podbooth", 34, 556, 412, 28, true, Look.CREAM, 2, 1.05f); q.lines(k, shows ? "New episodes of your shows turn up here. Discover has more to hear." : "Press OK to find your first show. Shows you follow go on your shelf, and their new episodes turn up here.", 34, 600, 412, 21, false, Look.DIM, 5, 1.2f); return; }
        float full = top(list.size() - 1) + (big(list.size() - 1) ? 96 : 56); goal = Math.max(0, Math.min(full - 246, at == 0 ? 0 : top(at) - 112)); scroll = ease(scroll, goal, m.dt, 16);
        k.save(); k.clipRect(12, 536, 468, 786); k.translate(0, 538 - scroll);
        for (int i = 0; i < list.size(); i++) {
            Ep e = list.get(i); float y = top(i); if (y > scroll + 260 || y + 100 < scroll) continue; boolean on = i == at; android.graphics.Bitmap c = m.cover(e);
            if (big(i)) { if (on) q.hot(k, 22, y, 436, 96, 12); else q.box(k, 22, y, 436, 96, 12, 0x24FFC88C); q.cover(k, c, 34, y + 10, 76, 5); boolean live = m.player.is(e) && m.player.playing(); float w = q.right(k, e.left(), 446, y + 30, 18, true, on ? Look.WARM : Look.DIM); q.say(k, live ? m.player.loading() ? "Getting ready" : "On air now" : "Carry on listening", 124, y + 30, 18, true, on ? Look.WARM : Look.AMBER, 310 - w); q.say(k, e.title, 124, y + 59, 24, true, Look.CREAM, 322); long l = m.player.is(e) ? m.player.length() : e.secs * 1000L; q.bar(k, 124, y + 74, 322, l <= 0 ? 0 : (float) (m.player.is(e) ? m.player.position() : e.pos) / l, on); }
            else { if (i == (big(0) ? 1 : 0)) q.say(k, e.begun() ? "Started" : "New", 34, y - 9, 18, true, Look.AMBER, 0); if (on) q.hot(k, 22, y, 436, 55, 10); q.cover(k, c, 34, y + 4.5f, 46, 4); String s = e.begun() ? e.left() : Ep.minutes(e.secs); float w = q.right(k, s, 446, y + 34, 18, false, on ? Look.WARM : Look.DIM); q.say(k, e.title, 92, y + 25, 21, true, Look.CREAM, 340 - w); q.say(k, e.showTitle, 92, y + 46, 17, false, on ? Look.WARM : Look.DIM, 340 - w); }
        }
        k.restore(); if (full > 250) { float s = 234 * 234 / full; q.box(k, 462, 544 + (234 - s) * scroll / Math.max(1, full - 246), 3, s, 1.5f, 0x80FFC88C); }
    }
    private float goal; @Override int moving() { return lit != (m.player.playing() ? 1 : 0) || !list.isEmpty() && scroll != goal ? 16 : m.player.playing() ? 1000 : 0; }
    @Override String[] soft() { return new String[]{"My shows", list.isEmpty() ? "Discover" : m.player.is(list.get(at)) && m.player.playing() ? "Open" : "Play", list.isEmpty() ? "" : "Discover"}; }
    @Override boolean key(int c, boolean again) {
        switch (c) {
            case UP: if (at > 0) at--; return true; case DOWN: if (at < list.size() - 1) at++; return true;
            case OK: if (list.isEmpty()) m.go(new DiscoverPage(m)); else m.play(list.get(at)); return true; case SOFTL: m.go(new ShelfPage(m)); return true; case SOFTR: m.go(new DiscoverPage(m)); return true;
            case STAR: if (!list.isEmpty()) m.go(new EpisodeMenu(m, list.get(at), null)); return true; case LEFT: if (!again) m.go(new ShelfPage(m)); return true; case RIGHT: if (!again) m.go(new DiscoverPage(m)); return true;
        } return false;
    }
}
