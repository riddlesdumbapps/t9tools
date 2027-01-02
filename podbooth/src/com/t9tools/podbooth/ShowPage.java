package com.t9tools.podbooth;

import android.graphics.*;
import java.util.*;

/** One show: its episodes on a clipboard. Also finds the feed first, when only the name is known. */
final class ShowPage extends Page {
    Show s; private Charts.Entry from; private List<Ep> list = new ArrayList<>(); private int at; private float scroll; private boolean getting, placed; private String trouble; private String about;
    ShowPage(MainActivity m, Show s) { super(m); this.s = s; about = text(s.about); list = m.db.of(s.id, oldest()); aim(); if (list.isEmpty() || System.currentTimeMillis() - s.checked > 30 * 60000L) fetch(); }
    ShowPage(MainActivity m, Charts.Entry e) { super(m); from = e; s = new Show(); s.title = e.title; s.author = e.author; s.art = e.art; s.apple = e.id; about = e.about; fetch(); }
    private String text(String h) { return Show.plain(android.text.Html.fromHtml(h, 0).toString().replace('\ufffc', ' ')); }
    private boolean oldest() { return m.prefs.is("oldest" + s.id, false); }
    void turn() { m.prefs.set("oldest" + s.id, !oldest()); placed = true; at = 0; refresh(); }
    /** Starts on the episode that is playing or half heard. */
    private void aim() { if (placed || list.isEmpty()) return; placed = true; for (int i = 0; i < list.size(); i++) if (m.player.is(list.get(i))) { at = i; return; } for (int i = 0; i < Math.min(4, list.size()); i++) if (list.get(i).begun()) { at = i; return; } }
    private void fetch() {
        getting = true; trouble = null; if (from != null && from.feed.isEmpty()) { new Thread(() -> { String f = ""; Exception x = null; try { f = Charts.find(from.id).feed; } catch (Exception e) { x = e; } final String g = f; final Exception y = x; m.main.post(() -> { if (y != null) { getting = false; trouble = Fresh.say(m, y).startsWith("No internet") ? "No internet right now" : "Apple's list doesn't say where this show is"; m.redraw(); } else { from.feed = g; fetch(); } }); }, "find").start(); return; }
        if (from != null && s.feed.isEmpty()) { Show k = m.db.byFeed(from.feed); if (k != null) { s = k; if (s.apple.isEmpty()) s.apple = from.id; list = m.db.of(s.id, oldest()); aim(); } else s.feed = from.feed; }
        Fresh.one(m, s, (x, t) -> { getting = false; trouble = t; refresh(); m.redraw(); });
    }
    @Override void refresh() { if (s.id == 0) return; long was = at < list.size() ? list.get(at).id : 0; int had = list.size(); Show n = m.db.show(s.id); if (n != null) s = n; if (!s.about.isEmpty()) about = text(s.about); list = m.db.of(s.id, oldest()); if (had == 0) aim(); else for (int i = 0; i < list.size(); i++) if (list.get(i).id == was) { at = i; break; } at = Math.max(0, Math.min(at, list.size() - 1)); }
    @Override void draw(Canvas k) {
        q.room(k, "show", 255); k.save(); k.rotate(-1.4f, 121, 159); q.box(k, 30, 70, 190, 190, 3, 0x70000000); q.cover(k, m.cover(s), 26, 64, 190, 2); q.p.setColor(-1); q.p.setShader(new LinearGradient(26, 64, 216, 254, 0x26FFFFFF, 0x40100600, Shader.TileMode.CLAMP)); k.drawRect(26, 64, 216, 254, q.p); q.p.setShader(null); k.restore();
        String n = list.isEmpty() ? "" : list.size() + (list.size() == 1 ? " episode" : " episodes"); float w = n.isEmpty() ? 0 : q.right(k, n, 450, 331, 18, false, Look.SOFTBROWN) + 14; float big = q.wide(s.title, 28, true) > 420 - w ? 23 : 28; q.say(k, s.title, 30, 331, big, true, Look.BROWN, 420 - w); q.lines(k, about.isEmpty() ? s.author : about, 30, 342, 420, 18.5f, false, Look.SOFTBROWN, 2, 1.12f);
        if (list.isEmpty()) { q.lines(k, getting ? "Getting the episodes" : trouble != null ? trouble : "No episodes here yet", 34, 420, 412, 24, true, Look.BROWN, 3, 1.1f); if (trouble != null) q.say(k, "Press OK to try again.", 34, 490, 20, false, Look.SOFTBROWN, 0); return; }
        float goal = Math.max(0, Math.min(list.size() * 76 - 396, at * 76 - 152)); scroll = Math.abs(goal - scroll) > 1200 ? goal : ease(scroll, goal, m.dt, 16); k.save(); k.clipRect(12, 394, 468, 790); k.translate(0, 396 - scroll);
        for (int i = Math.max(0, (int) (scroll / 76)); i < Math.min(list.size(), (int) (scroll / 76) + 7); i++) row(k, list.get(i), i * 76, i == at); k.restore(); if (list.size() > 5) { float h = Math.max(24, 388 * 5f / list.size()); q.box(k, 462, 398 + (388 - h) * scroll / Math.max(1, list.size() * 76 - 396), 3, h, 1.5f, 0x80553A26); }
    }
    private void row(Canvas k, Ep e, float y, boolean on) {
        boolean live = m.player.is(e); if (on) q.hot(k, 20, y + 1, 440, 74, 10); else { q.p.setShader(null); q.p.setColor(0x385A3C23); k.drawRect(20, y + 74.5f, 460, y + 76, q.p); } int ink = on ? -1 : e.done ? 0xB02C1A10 : Look.BROWN, soft = on ? Look.WARM : e.done ? 0xC0553A26 : Look.SOFTBROWN; float end = 446;
        Loads d = m.loads; if (d.now == e.id) { q.p.setStyle(Paint.Style.STROKE); q.p.setStrokeWidth(3.5f); q.p.setColor(on ? 0x50000000 : 0x40553A26); k.drawCircle(431, y + 38, 12, q.p); q.p.setColor(on ? -1 : 0xFF4D6B2C); k.drawArc(419, y + 26, 443, y + 50, -90, Math.max(8, 360 * d.part), false, q.p); q.p.setStyle(Paint.Style.FILL); end = 410; }
        else if (e.load == Ep.WAITING) end -= q.right(k, "Waiting", 446, y + 44, 17, false, soft) + 12; else if (e.load == Ep.FAILED) end -= q.right(k, "Failed", 446, y + 44, 17, true, on ? -1 : 0xFFB8320C) + 12;
        else if (live && m.player.playing()) end -= q.right(k, "On air", 446, y + 44, 17, true, on ? -1 : 0xFFB8320C) + 12; else if (e.done) { icon(k, y, on ? -1 : Look.SOFTBROWN, false); end = 406; } else if (e.here()) { icon(k, y, on ? -1 : 0xFF4D6B2C, true); end = 406; }
        else if (s.followed && e.pos == 0 && e.date > s.since) { float w = q.wide("New", 17, true) + 24; q.box(k, 446 - w, y + 25, w, 26, 13, on ? 0xFF2C1A10 : 0xFFB8320C); q.say(k, "New", 446 - w + 12, y + 44, 17, true, -1, 0); end -= w + 12; }
        q.say(k, e.title, 34, y + 33, 22, true, ink, end - 34); long l = e.secs * 1000L, p = live ? m.player.position() : e.pos; String a = Ep.day(e.date), b = Ep.minutes(e.secs);
        if (live || e.begun()) { String t = e.secs > 0 ? Ep.minutes(Math.max(60, e.secs - p / 1000)) + " left" : "Started"; float w = q.say(k, t, 34, y + 59, 18, false, soft, 0); if (l > 0) { if (on) q.bar(k, 46 + w, y + 49, 150, (float) p / l, true); else { q.box(k, 46 + w, y + 49, 150, 8, 4, 0x40553A26); q.box(k, 46 + w, y + 49, Math.max(8, 150f * p / l), 8, 4, Look.HOT); } } } else q.say(k, a + (a.isEmpty() || b.isEmpty() ? "" : "  \u2022  ") + b, 34, y + 59, 18, false, soft, end - 34);
    }
    private void icon(Canvas k, float y, int colour, boolean arrow) { Paint p = q.p; p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(colour); Path h = new Path(); float x = 418, t = y + 25; if (arrow) { h.moveTo(x + 13, t + 3); h.lineTo(x + 13, t + 16); h.moveTo(x + 7, t + 10.5f); h.lineTo(x + 13, t + 16.5f); h.lineTo(x + 19, t + 10.5f); h.moveTo(x + 4, t + 23); h.lineTo(x + 22, t + 23); } else { h.moveTo(x + 4, t + 14); h.lineTo(x + 10, t + 20); h.lineTo(x + 22, t + 6); } k.drawPath(h, p); p.setStyle(Paint.Style.FILL); p.setStrokeCap(Paint.Cap.BUTT); }
    @Override int moving() { float g = Math.max(0, Math.min(list.size() * 76 - 396, at * 76 - 152)); return scroll != g && !list.isEmpty() ? 16 : m.player.playing() && s.id != 0 && m.player.show != null && m.player.show.id == s.id ? 1000 : 0; }
    @Override String[] soft() { return new String[]{list.isEmpty() ? "" : "Options", list.isEmpty() ? getting ? "" : "Try again" : m.player.is(list.get(at)) && m.player.playing() ? "Open" : "Play", s.id == 0 ? "" : s.followed ? "Following" : "Follow"}; }
    @Override boolean key(int c, boolean again) {
        switch (c) {
            case UP: if (at > 0) at--; else if (!again && !list.isEmpty()) at = list.size() - 1; return true; case DOWN: if (at < list.size() - 1) at++; else if (!again) at = 0; return true; case LEFT: at = Math.max(0, at - 5); return true; case RIGHT: at = Math.max(0, Math.min(list.size() - 1, at + 5)); return true;
            case OK: if (list.isEmpty()) { if (!getting) fetch(); } else m.play(list.get(at)); return true; case STAR: case SOFTL: if (!list.isEmpty()) m.go(new EpisodeMenu(m, list.get(at), this)); return true;
            case SOFTR: if (s.id != 0) { m.db.follow(s, !s.followed); m.note(s.followed ? "It's on your shelf now" : "Taken off your shelf"); if (s.followed) { Fresh.auto(m); m.loads.go(); } refresh(); } return true;
        } return false;
    }
}
