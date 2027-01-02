package com.t9tools.podbooth;

import android.graphics.*;
import java.util.*;

/** The shelf of shows, nine at a time, on the keys 1 to 9. */
final class ShelfPage extends Page {
    List<Show> list = new ArrayList<>(); private int at; private boolean carry; private float slide; private final float[] up = new float[9];
    ShelfPage(MainActivity m) { super(m); refresh(); }
    @Override void refresh() { if (carry) return; long was = at < list.size() ? list.get(at).id : 0; list = m.db.shelf(); for (int i = 0; i < list.size(); i++) if (list.get(i).id == was) at = i; at = Math.max(0, Math.min(at, list.size() - 1)); }
    private static final float[] PX = {94.5f, 240.5f, 386.5f}, PY = {225, 405.5f, 586};
    @Override void draw(Canvas k) {
        q.room(k, "library", 255); int page = at / 9; slide = ease(slide, page, m.dt, 11);
        for (int g = (int) Math.floor(slide); g <= Math.ceil(slide); g++) { k.save(); k.clipRect(10, 44, 470, 600); k.translate((g - slide) * 470, 0); for (int i = g * 9; i < Math.min(list.size(), g * 9 + 9); i++) if (i != at) box(k, i); if (at / 9 == g && !list.isEmpty()) box(k, at); k.restore(); }
        for (int i = 0; i < 9; i++) { float x = PX[i % 3], y = PY[i / 3]; q.p.setColor(-1); q.p.setShader(new LinearGradient(0, y - 8, 0, y + 8, 0xFFE9BE6C, 0xFFB07F33, Shader.TileMode.CLAMP)); k.drawRoundRect(x - 15.5f, y - 8, x + 15.5f, y + 8, 3, 3, q.p); q.p.setShader(null); q.mid(k, "" + (i + 1), x, y + 5.5f, 15, q.bold, 0xFF2A140A); int n = page * 9 + i; if (n < list.size() && list.get(n).fresh > 0) q.glow(k, x + 26, y, 3.4f, 0xFFFFC46B); }
        if (list.isEmpty()) { q.say(k, "Your shelf is empty", 28, 656, 29, true, Look.CREAM, 424); q.lines(k, "Shows you follow stand here, each on its own number key. Press OK to find some.", 28, 672, 424, 20, false, Look.DIM, 3, 1.2f); return; }
        Show s = list.get(at); q.say(k, s.title, 28, 656, 29, true, Look.CREAM, 424); float x = 28; if (carry) q.say(k, "Arrows move it. OK puts it down.", x, 688, 19, false, Look.AMBER, 424);
        else { if (s.fresh > 0) { x += q.say(k, s.fresh > 99 ? "99+ new" : s.fresh + " new", x, 688, 19, true, Look.AMBER, 0); x += q.say(k, "  \u2022  ", x, 688, 19, false, Look.DIM, 0); } q.say(k, s.count + (s.count == 1 ? " episode" : " episodes"), x, 688, 19, false, Look.DIM, 0); if (list.size() > 9) q.right(k, "Shelf " + (page + 1) + " of " + ((list.size() + 8) / 9), 452, 688, 19, false, Look.DIM); }
        if (!carry) q.say(k, Fresh.busy() ? "Looking for new episodes" : "Press 1 to 9 to open a show", 28, 718, 19, false, Look.DIM, 424); mini(k, 28, 736, 424);
    }
    private void box(Canvas k, int i) {
        int n = i % 9, c = n % 3, r = n / 3; boolean on = i == at; up[n] = ease(up[n], on ? 1 : 0, m.dt, 16); float u = up[n], s = 127 + 20 * u, x = PX[c] + (c - 1) * -1.5f - s / 2, y = PY[r] - 9.5f - s - (carry && on ? 8 : 0); Show w = list.get(i);
        q.p.setShader(null); q.p.setColor(0x55000000); k.drawRoundRect(x + 4, y + 6, x + s + 7, y + s + 2, 4, 4, q.p); if (on) q.ring(k, x, y, s, s, 4); q.cover(k, m.cover(w), x, y, s, 2);
        if (!on) { q.p.setColor(-1); q.p.setShader(new LinearGradient(0, y, 0, y + s, 0x22120800, 0x66120800, Shader.TileMode.CLAMP)); k.drawRect(x, y, x + s, y + s, q.p); q.p.setShader(null); } q.p.setColor(0x40FFFFFF); k.drawRect(x, y, x + s, y + 1, q.p);
    }
    @Override int moving() { if (slide != at / 9) return 16; for (int i = 0; i < 9; i++) if (up[i] != (i == at % 9 ? 1 : 0) && at / 9 * 9 + i < list.size()) return 16; return m.player.playing() ? 60 : 0; }
    @Override String[] soft() { return carry ? new String[]{"", "Put down", ""} : new String[]{"Menu", list.isEmpty() ? "Discover" : "Open", "Discover"}; }
    private void step(int d) { int n = at + d; if (Math.abs(d) == 3 && n >= list.size() && at / 3 < (list.size() - 1) / 3) n = list.size() - 1; if (n < 0 || n >= list.size()) return; if (carry) { Show s = list.remove(at); list.add(n, s); } at = n; }
    void carry() { carry = !list.isEmpty(); }
    @Override boolean key(int c, boolean again) {
        if (c >= 1 && c <= 9 && !carry) { int n = at / 9 * 9 + c - 1; if (n < list.size()) { at = n; m.go(new ShowPage(m, list.get(n))); } else m.note("Nothing on key " + c + " yet"); return true; }
        switch (c) { case UP: step(-3); return true; case DOWN: step(3); return true; case LEFT: step(-1); return true; case RIGHT: step(1); return true;
            case OK: if (carry) { carry = false; m.db.arrange(list); } else if (list.isEmpty()) m.go(new DiscoverPage(m)); else m.go(new ShowPage(m, list.get(at))); return true;
            case BACK: if (carry) { carry = false; refresh(); return true; } return false; case SOFTL: if (!carry) m.go(Lists.menu(m, this, list.isEmpty() ? null : list.get(at))); return true; case SOFTR: if (!carry) m.go(new DiscoverPage(m)); return true; } return false;
    }
}
