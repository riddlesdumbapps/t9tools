package com.t9tools.podbooth;

import android.graphics.*;

/** The mixing desk: four faders. */
final class SoundPage extends Page {
    private static int at; private final float[] shown = new float[4]; private static final String[] NAMES = {"Speed", "Voice", "Gaps", "Sleep"}; private static final float[] TILT = {1.2f, -.8f, .5f, -1.1f};
    SoundPage(MainActivity m) { super(m); for (int i = 0; i < 4; i++) shown[i] = part(i); }
    private float part(int i) { Player p = m.player; return i == 0 ? (p.speed() - .7f) / 1.8f : i == 1 ? p.prefs.voice() / 8f : i == 2 ? p.prefs.gaps() / 3f : p.sleep / (float) (Player.SLEEP.length - 1); }
    private String value(int i) { Player p = m.player; switch (i) { case 0: return PlayPage.trim(p.speed()); case 1: return p.prefs.voice() == 0 ? "OFF" : "+" + p.prefs.voice(); case 2: return p.prefs.gaps() == 0 ? "OFF" : "" + p.prefs.gaps(); default: long l = p.sleepLeft(); return Player.SLEEP[p.sleep] == 0 ? "OFF" : Player.SLEEP[p.sleep] < 0 ? "END" : "" + Math.max(1, (l + 59999) / 60000); } }
    @Override void draw(Canvas k) {
        Player p = m.player; q.room(k, "desk", 255); q.shade(k, "Sound", 22, 73, 31, true); if (p.has()) { String t = android.text.TextUtils.ellipsize(p.ep.title, tp(), 300, android.text.TextUtils.TruncateAt.END).toString(); q.right(k, t, 458, 70, 19, false, Look.CREAM); }
        q.p.setShader(null); q.p.setColor(0x24FFD9B0); k.drawRoundRect(16 + at * 113, 96, 125 + at * 113, 616, 6, 6, q.p); q.ring(k, 18 + at * 113, 98, 105, 516, 7);
        for (int i = 0; i < 4; i++) {
            shown[i] = ease(shown[i], part(i), m.dt, 18); float x = 16 + i * 113, sx = x + 52.5f; String v = value(i); boolean plus = v.startsWith("+"), off = v.equals("OFF"); String w = plus ? v.substring(1) : v; q.led(k, w.equals("OFF") ? "oFF" : w.equals("END") ? "End" : w, x + (plus ? 64 : 54.5f), 140, 23, 0, off ? 0x80FF5A2A : Look.LED); if (plus) q.say(k, "+", x + 30, 139, 24, true, Look.LED, 0);
            int lit = Math.round(shown[i] * 16); for (int n = 0; n < lit; n++) { int c = n < 10 ? 0xFF6BF28F : n < 13 ? 0xFFFFB85C : 0xFFFF5038; q.p.setColor(c & 0xFFFFFF | 0x30000000); k.drawRoundRect(x + 84, 527 - n * 22, x + 100, 547 - n * 22, 4, 4, q.p); q.p.setColor(c); k.drawRoundRect(x + 87, 530 - n * 22, x + 97, 544 - n * 22, 2, 2, q.p); }
            float y = 190 + 326 * (1 - shown[i]); q.p.setColor(0x80000000); k.drawRoundRect(sx - 15, y - 26, sx + 27, y + 46, 9, 9, q.p); q.p.setColor(0x50000000); k.drawRoundRect(sx - 19, y - 32, sx + 33, y + 54, 12, 12, q.p); k.drawBitmap(q.pic("cap" + i), null, new RectF(sx - 39, y - 44, sx + 39, y + 44), q.pic); q.p.setColor(-1); q.p.setShader(new LinearGradient(0, y - 34, 0, y + 34, new int[]{0x60FFFFFF, 0x10FFFFFF, 0x00FFFFFF, 0x50000000}, new float[]{0, .25f, .5f, 1}, Shader.TileMode.CLAMP)); k.drawRoundRect(sx - 19, y - 34, sx + 19, y + 34, 7, 7, q.p); q.p.setShader(null);
            k.save(); k.rotate(TILT[i], x + 54.5f, 585); q.mid(k, NAMES[i], x + 54.5f, 595, 26, q.marker, 0xFF1D1A4A); k.restore();
        }
        String a, b; switch (at) {
            case 0: a = Math.abs(p.speed() - 1) < .05f ? "Normal speed" : PlayPage.trim(p.speed()) + " times speed"; b = p.own() ? "Saved for " + p.show.title + " only." : "Used for all shows."; break;
            case 1: a = p.prefs.voice() == 0 ? "Voices as they are" : "Louder voices"; b = "Lifts quiet voices without making loud ones louder."; break; case 2: a = new String[]{"Gaps left alone", "Skips long silences", "Shorter gaps", "Hardly any gaps"}[p.prefs.gaps()]; b = "Cuts the silence between words to save time."; break;
            default: int s = Player.SLEEP[p.sleep]; a = s == 0 ? "Sleep timer off" : s < 0 ? "Stops after this episode" : "Stops in " + Ep.minutes(Math.max(60, p.sleepLeft() / 1000)); b = s > 0 ? "The sound fades out at the end." : "Move it up to stop by itself."; }
        q.say(k, a, 34, 669, 26, true, Look.CREAM, 412); q.lines(k, b, 34, 682, 412, 19, false, 0xFFE8D3B5, 2, 1.15f); q.lines(k, "Up and Down move the fader. Left and Right pick another one.", 34, 730, 412, 17.5f, false, Look.DIM, 2, 1.15f);
    }
    private android.text.TextPaint tp() { q.wide("", 19, false); return q.t; }
    @Override int moving() { for (int i = 0; i < 4; i++) if (shown[i] != part(i)) return 16; return m.player.sleepLeft() > 0 ? 1000 : 0; }
    @Override String[] soft() { return new String[]{"Reset", m.player.has() ? m.player.playing() ? "Pause" : "Play" : "", at == 0 && m.player.show != null ? m.player.own() ? "All shows" : "This show" : ""}; }
    private void move(int d) { Player p = m.player; switch (at) { case 0: p.speed(p.speed() + d * .1f); break; case 1: p.voice(p.prefs.voice() + d); break; case 2: p.gaps(p.prefs.gaps() + d); break; default: p.sleep(p.sleep + d); } }
    @Override boolean key(int c, boolean again) {
        Player p = m.player; switch (c) { case UP: move(1); return true; case DOWN: move(-1); return true; case LEFT: if (at > 0) at--; return true; case RIGHT: if (at < 3) at++; return true; case OK: if (!again) p.toggle(); return true;
            case SOFTL: if (at == 0) p.speed(1); else if (at == 1) p.voice(0); else if (at == 2) p.gaps(0); else p.sleep(0); return true; case SOFTR: if (at == 0 && p.show != null) { p.own(!p.own()); m.note(p.own() ? "This speed is for " + p.show.title : "This speed is for all shows"); } return true; } return false;
    }
}
