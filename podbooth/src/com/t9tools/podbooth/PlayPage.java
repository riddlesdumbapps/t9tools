package com.t9tools.podbooth;

import android.graphics.*;

/** The tape machine. */
final class PlayPage extends Page {
    private float turnL, turnR, lit, l, r; private final float[] v = new float[2]; private final Shader sheen; private final Paint atop = new Paint(Paint.ANTI_ALIAS_FLAG); private float push; private long wound;
    PlayPage(MainActivity m) { super(m); lit = m.player.playing() ? 1 : 0; sheen = new SweepGradient(0, 0, new int[]{0x28FFFFFF, 0x30000010, 0x60000008, 0x10FFFFFF, 0x38000010, 0x9CFFE6C8, 0x30FFFFFF, 0x40000008, 0x28FFFFFF}, new float[]{0, .1f, .22f, .36f, .5f, .64f, .74f, .88f, 1}); }
    private static float radius(float f) { return (float) Math.sqrt(42 * 42 + f * (92 * 92 - 42 * 42)); }
    private void reel(Canvas k, float x, float y, float pack, float turn) {
        Paint d = q.pic; k.save(); k.translate(x, y); k.drawBitmap(q.pic("base"), null, new RectF(-110, -110, 110, 110), d); k.drawCircle(0, 0, 103, shadow()); float s = pack / 100; k.drawBitmap(q.pic("pack"), null, new RectF(-110 * s, -110 * s, 110 * s, 110 * s), d);
        atop.setShader(sheen); atop.setXfermode(null); atop.setAlpha(70); k.save(); k.rotate(18); k.drawCircle(0, 0, pack, atop); k.restore();
        int n = k.saveLayer(-112, -112, 112, 112, null); k.save(); k.rotate(-turn); k.drawBitmap(q.pic("reel"), null, new RectF(-110, -110, 110, 110), d); k.restore(); atop.setAlpha(255); atop.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)); k.drawRect(-112, -112, 112, 112, atop); k.restoreToCount(n); k.restore();
    }
    private Paint shadow() { q.p.setShader(null); q.p.setStyle(Paint.Style.FILL); q.p.setColor(0x70101218); return q.p; }
    /** The tape from a reel's edge to a roller, straight, as a real one runs. */
    private void line(Canvas k, float cx, float cy, float rad, float px, float py, int side) { double dx = px - cx, dy = py - cy, d = Math.hypot(dx, dy), a = Math.atan2(dy, dx) + side * Math.acos(rad / d); q.p.setStyle(Paint.Style.STROKE); q.p.setStrokeWidth(2.6f); q.p.setColor(0xFF3A1E10); k.drawLine((float) (cx + rad * Math.cos(a)), (float) (cy + rad * Math.sin(a)), px, py, q.p); q.p.setStyle(Paint.Style.FILL); }
    private void needle(Canvas k, float x, float v) { k.save(); k.clipRect(x + 4, 449, x + 130, 515); float cx = x + 67, cy = 517; double a = Math.toRadians(-90 - 48 + 96 * v); q.p.setStrokeWidth(2.4f); q.p.setColor(0x30000000); k.drawLine(cx + 2, cy + 2, cx + 2 + (float) Math.cos(a) * 54, cy + 2 + (float) Math.sin(a) * 54, q.p); q.p.setStrokeWidth(1.8f); q.p.setColor(0xFF1A100A); k.drawLine(cx, cy, cx + (float) Math.cos(a) * 54, cy + (float) Math.sin(a) * 54, q.p); k.restore(); }
    private static final int[] LAMPS = {0xFF2BE85C, 0xFF2BE85C, 0xFF2BE85C, 0xFFFFA62B, 0xFFFF3A20};
    @Override void draw(Canvas k) {
        Player p = m.player; boolean on = p.playing() && !p.loading(); lit = ease(lit, p.playing() ? 1 : 0, m.dt, 7); q.room(k, "nightoff", 255); if (lit > 0) q.room(k, "night", Math.round(255 * lit));
        long len = p.length(), pos = p.position(); float f = len <= 0 ? 0 : Math.max(0, Math.min(1, (float) pos / len)), a = radius(1 - f), b = radius(f); push = ease(push, on ? 1 : 0, m.dt, 5); boolean wind = System.currentTimeMillis() - wound < 400; float go = wind ? m.winding * 900 : push * 44 * p.speed(); turnL = (turnL + m.dt * go * 92 / a) % 360; turnR = (turnR + m.dt * go * 92 / b) % 360;
        line(k, 125, 232, a, 35, 366, 1); line(k, 355, 232, b, 445, 366, -1); reel(k, 125, 232, a, turnL + 12); reel(k, 355, 232, b, turnR + 55);
        p.levels(v); l += (v[0] - l) * Math.min(1, m.dt * 11); r += (v[1] - r) * Math.min(1, m.dt * 11); needle(k, 24, l); needle(k, 322, r); float top = Math.max(l, r); for (int i = 0; i < 5; i++) if (on && top > .12f + i * .19f) q.glow(k, 190 + i * 25, 510, 4, LAMPS[i]);
        long s = pos / 1000; q.led(k, String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60), 240, 482, 20, 0, Look.LED);
        Ep e = p.ep; if (e == null) { q.lines(k, "Nothing on the machine", 34, 570, 412, 28, true, Look.CREAM, 2, 1.05f); q.lines(k, "Pick an episode from your shelf or from Discover.", 34, 614, 412, 21, false, Look.DIM, 3, 1.2f); return; }
        q.cover(k, m.cover(e), 28, 552, 92, 5); boolean x = Math.abs(p.speed() - 1) > .01f; String sp = trim(p.speed()); if (x) { float w = q.right(k, "\u00d7", 452, 577, 18, true, Look.LED); q.led(k, sp, 450 - w, 577, 17, 1, Look.LED); }
        float h = q.lines(k, e.title, 136, 550, x ? 262 : 314, q.wide(e.title, 29, true) > (x ? 262 : 314) * 1.9f ? 24 : 28, true, Look.CREAM, 2, 1.03f); q.say(k, e.showTitle, 136, 550 + h + 24, 19, false, Look.DIM, 314);
        q.bar(k, 28, 663, 424, f, false); q.p.setColor(0xC0FFF3DF); if (len > 0) for (Player.Part c : p.parts) if (c.at > 0) k.drawRect(28 + 424f * c.at / len - 1.5f, 660, 28 + 424f * c.at / len + 1.5f, 674, q.p); q.p.setColor(Look.CREAM); k.drawCircle(28 + 424 * f, 667, 9, q.p);
        q.say(k, Ep.clock(pos), 28, 699, 18, false, Look.CREAM, 0); q.right(k, "-" + Ep.clock(len - pos), 452, 699, 18, false, Look.CREAM); int c = p.part(); String mid = p.loading() ? "Getting ready" : p.message != null ? "Stopped" : p.sleepLeft() > 0 ? "Sleeps in " + Ep.minutes(p.sleepLeft() / 1000) : Player.SLEEP[p.sleep] < 0 ? "Stops after this one" : c >= 0 && !p.parts.get(c).name.isEmpty() ? p.parts.get(c).name : e.here() ? "Downloaded" : ""; String cut = android.text.TextUtils.ellipsize(mid, measure(18), 250, android.text.TextUtils.TruncateAt.END).toString(); q.mid(k, cut, 240, 699, 18, q.plain, Look.DIM);
        if (p.message != null) q.lines(k, p.message, 28, 716, 424, 19, false, Look.AMBER, 2, 1.15f); else { float n = q.chip(k, "*", "Mark this spot", 28, 727); q.chip(k, "#", p.parts.size() > 1 ? "Next part" : "Up next", n, 727); }
    }
    private android.text.TextPaint measure(float s) { q.wide("", s, false); return q.t; }
    static String trim(float s) { return String.format(java.util.Locale.US, "%.1f", s); }
    @Override int moving() { Player p = m.player; return p.playing() || lit > 0 && lit < 1 || push > .01f || l > .01f || System.currentTimeMillis() - wound < 400 ? 16 : 0; }
    @Override String[] soft() { return m.player.has() ? new String[]{"Episodes", m.player.playing() ? "Pause" : "Play", "Sound"} : new String[]{"My shows", "", "Discover"}; }
    /** Left and Right: a tap jumps, holding winds the tape. */
    void wind(int way) { wound = System.currentTimeMillis(); m.player.seek(m.player.position() + way * 5000); }
    @Override boolean key(int c, boolean again) {
        Player p = m.player; if (!p.has()) { if (c == SOFTL) m.go(new ShelfPage(m)); else if (c == SOFTR) m.go(new DiscoverPage(m)); return c != BACK; }
        switch (c) {
            case OK: if (!again) p.toggle(); return true; case LEFT: p.skip(-15); m.note("Back 15 seconds"); return true; case RIGHT: p.skip(m.prefs.forward()); m.note("Forward " + m.prefs.forward() + " seconds"); return true; case UP: m.volume(1); return true; case DOWN: m.volume(-1); return true;
            case STAR: m.db.mark(p.ep, p.position()); m.note("Marked " + Ep.clock(p.position()) + ". Find it in Menu, on My shows."); return true; case POUND: if (p.parts.size() > 1) { int b = p.part(); p.nextPart(); int n = p.part(); m.note(n > b ? p.parts.get(n).name.isEmpty() ? "Part " + (n + 1) : p.parts.get(n).name : "That was the last part"); } else m.go(Lists.queue(m)); return true;
            case SOFTL: if (p.show != null) m.go(new ShowPage(m, p.show)); return true; case SOFTR: m.go(new SoundPage(m)); return true;
        } return false;
    }
}
