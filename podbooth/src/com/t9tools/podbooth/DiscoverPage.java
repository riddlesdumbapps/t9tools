package com.t9tools.podbooth;

import android.graphics.*;
import java.util.*;

/** Top picks under the lamp, and what's popular below. */
final class DiscoverPage extends Page {
    static int topic; private static String landNow = ""; private static List<Charts.Entry> picks, top; private static int topOf = -1, pick; private int at = -1; private float scroll, slide; private boolean getting; private String trouble;
    DiscoverPage(MainActivity m) { super(m); if (picks == null) picks = Charts.picks(m); load(); new Thread(() -> { if (Charts.freshen(m)) m.main.post(() -> { picks = Charts.picks(m); pick = 0; m.redraw(); }); }, "picks").start(); }
    static void forget() { picks = top = null; topOf = -1; topic = pick = 0; }
    private void load() {
        final int t = topic; final String land = m.prefs.land(); if (topOf != t || !land.equals(landNow)) { top = Charts.kept(m, land, t); topOf = t; landNow = land; } getting = true; trouble = null;
        new Thread(() -> { List<Charts.Entry> l = null; String w = null; try { l = Charts.top(m, land, t); } catch (Exception e) { w = Net.online(m) ? "The list couldn't be read" : "No internet right now"; } final List<Charts.Entry> r = l; final String x = w; m.main.post(() -> { if (topic != t) return; getting = false; if (r != null) top = r; else trouble = x; m.redraw(); }); }, "chart").start();
    }
    void topic(int t) { topic = t; at = 0; scroll = 0; load(); }
    @Override void draw(Canvas k) {
        q.room(k, "discover", 255); q.shade(k, "Discover", 26, 78, 33, true); int n = picks.size();
        if (n > 0) { float x = 430 - 17 * n; arrow(k, x - 8, 62, -1); for (int i = 0; i < n; i++) { float w = i == pick ? 24 : 10; q.box(k, x, 57, w, 10, 5, i == pick ? Look.AMBER : 0x73FFF3DF); x += w + 7; } arrow(k, x + 2, 62, 1); slide = ease(slide, 0, m.dt, 12); Charts.Entry e = picks.get(pick); k.save(); k.translate(slide * 480, 0);
            k.save(); k.rotate(-2.2f, 124, 222); q.p.setShader(null); q.p.setColor(0x80000000); k.drawRoundRect(32, 132, 228, 330, 3, 3, q.p); if (at < 0) q.ring(k, 26, 124, 196, 196, 2); q.cover(k, m.cover(e.art, e.title), 26, 124, 196, 2); q.p.setColor(-1); q.p.setShader(new RadialGradient(124, 110, 250, new int[]{0x50FFD9A0, 0x10FFB060, 0x70100400}, new float[]{0, .45f, 1}, Shader.TileMode.CLAMP)); k.drawRect(26, 124, 222, 320, q.p); q.p.setShader(null); k.restore();
            q.box(k, 240, 110, 226, 222, 14, at < 0 ? 0xE6301208 : 0xD1180A05); q.say(k, "Top pick", 254, 138, 18, true, Look.AMBER, 0); float h = q.lines(k, e.title, 254, 148, 202, 26, true, Look.CREAM, 3, 1.02f); q.lines(k, e.about, 254, 156 + h, 202, 19, false, 0xFFF3DFC4, h > 62 ? 3 : 5, 1.18f); k.restore(); }
        String name = topic == 0 ? "Trending in " + Prefs.name(m.prefs.land()) : "Trending in " + name(topic).toLowerCase(Locale.ROOT); int all = top == null ? 0 : top.size(), first = (int) ((scroll + 30) / 75) + 1; String c = all == 0 ? "" : first + " to " + Math.min(all, first + 4) + " of " + all; float cw = c.isEmpty() ? 0 : q.right(k, c, 452, 394, 18, false, Look.DIM); q.say(k, name, 28, 394, 23, true, Look.CREAM, 410 - cw);
        if (all == 0) { q.lines(k, getting ? "Getting the list" : trouble == null ? "Nothing here" : trouble, 30, 426, 410, 23, true, Look.CREAM, 2, 1.1f); if (trouble != null) q.say(k, "Press OK to try again.", 30, 484, 20, false, Look.DIM, 0); return; }
        float goal = goal(); scroll = ease(scroll, goal, m.dt, 16); k.save(); k.clipRect(12, 405, 468, 788); k.translate(0, 407 - scroll);
        for (int i = Math.max(0, (int) (scroll / 75)); i < Math.min(all, (int) (scroll / 75) + 7); i++) {
            Charts.Entry e = top.get(i); float y = i * 75; boolean on = i == at; if (on) q.hot(k, 18, y, 444, 73, 12); q.cover(k, m.cover(e.art, e.title), 25, y + 8.5f, 56, 5); q.led(k, "" + (i + 1), 108, y + 48, i > 98 ? 17 : i > 8 ? 20 : 24, 0, on ? -1 : Look.LED);
            String g = e.entered ? "New" : e.moved != 0 ? "" + Math.abs(e.moved) : ""; float w = 0; if (!g.isEmpty()) { int ink = on ? -1 : e.entered ? Look.AMBER : e.moved > 0 ? Look.GREEN : Look.DIM; w = q.right(k, g, 450, y + 44, 18, true, ink); if (!e.entered) { tri(k, 450 - w - 13, y + 37.5f, e.moved > 0, ink); w += 20; } w += 12; }
            q.say(k, e.title, 136, y + 33, 22, true, Look.CREAM, 314 - w); q.say(k, topic == 0 ? e.topic : e.author, 136, y + 58, 18, false, on ? Look.WARM : Look.DIM, 314 - w);
        } k.restore();
    }
    static String name(int t) { for (int i = 0; i < Charts.TOPIC.length; i++) if (Charts.TOPIC[i] == t) return Charts.TOPICS[i]; return ""; }
    private void tri(Canvas k, float x, float y, boolean up, int colour) { Path h = new Path(); float d = up ? -5 : 5; h.moveTo(x, y + d); h.lineTo(x + 6.5f, y - d); h.lineTo(x - 6.5f, y - d); h.close(); q.p.setShader(null); q.p.setColor(colour); k.drawPath(h, q.p); }
    private void arrow(Canvas k, float x, float y, int way) { Path h = new Path(); h.moveTo(x + way * 6, y); h.lineTo(x - way * 4, y - 7); h.lineTo(x - way * 4, y + 7); h.close(); q.p.setShader(null); q.p.setColor(Look.CREAM); k.drawPath(h, q.p); }
    private float goal() { return top == null ? 0 : Math.max(0, Math.min(top.size() * 75 - 375, (at - 2) * 75)); }
    @Override int moving() { return slide != 0 || top != null && !top.isEmpty() && scroll != goal() ? 16 : 0; }
    @Override String[] soft() { return new String[]{"Search", top == null && at >= 0 && !getting ? "Try again" : "Open", "Topics"}; }
    @Override boolean key(int c, boolean again) {
        int all = top == null ? 0 : top.size();
        switch (c) {
            case UP: if (at >= 0) at--; return true; case DOWN: if (at < all - 1) at++; else if (all == 0) at = 0; return true;
            case LEFT: case RIGHT: if (!picks.isEmpty()) { int d = c == RIGHT ? 1 : -1; pick = (pick + d + picks.size()) % picks.size(); slide = d * .35f; } return true;
            case OK: if (at < 0) { if (!picks.isEmpty()) open(m, picks.get(pick)); } else if (at < all) open(m, top.get(at)); else if (!getting) load(); return true;
            case SOFTL: m.go(new TypePage(m)); return true; case SOFTR: m.go(Lists.topics(m, this)); return true;
        } return false;
    }
    static void open(MainActivity m, Charts.Entry e) { Show s = m.db.byApple(e.id); if (s == null && !e.feed.isEmpty()) s = m.db.byFeed(e.feed); m.go(s != null ? new ShowPage(m, s) : new ShowPage(m, e)); }
}
