package com.t9tools.tapedeck;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.util.*;

/** Everything written on the screen: names, times, lists and the soft key labels. Drawn as if the screen were 480 x 854. */
final class Hud extends View {
    private static final int WHITE = 0xFFFFFFFF, PINK = 0xFFFF3FA4, VIOLET = 0xFFA14BFF, BLUE = 0xFF35D6FF, NIGHT = 0xFF080414, AMBER = 0xFFFFC861;
    private final MainActivity m; private final Typeface plain, bold; private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG), p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF r = new RectF(); private Canvas c; private float alpha = 1, bottom = 802;
    // ---- colours of the three looks. Drawing code names Midnight's colours, and a() changes them for the others.
    private static final int ON = 0xFFFEFEFE, DARK = 0x241A13;     // ON stays white in every look
    private static final int[][] FROM = {{0x080414, 0x1D1733, 0x3A3158, 0x211C2D, 0xFF3FA4, 0x35D6FF, 0xFFC861, 0x2A243C}, {0x1B0F08, 0x1B0F08, 0x523420, 0x3B2516, 0xF0793A, 0xF0A03C, 0xFFC861, 0x4A2F1C}, {0xF3E9D8, 0xFFFFFF, 0xE8E2D6, 0xFFFFFF, 0xD9404F, 0x2468A8, 0xA8320F, 0xD8D0C2}};
    private static final int[][] HOTS = {{PINK, VIOLET}, {0xFFD9531F, 0xFFBE3A24}, {0xFFD8404F, 0xFFC23F78}}, KEYS = {{PINK, VIOLET}, {0xFFE0592A, 0xFFD24A22}, {0xFF23222B, 0xFF23222B}}, RUNS = {{BLUE, PINK}, {0xFFD9531F, 0xFFB3200F}, {0xFF23222B, 0xFFD8404F}}, PAGES = {{0xFF150B30, NIGHT}, {0xFF35200F, 0xFF150B06}, {0xFFFCF6EA, 0xFFF1E5D1}}; private static final int[] INK = {0xFFFFFF, 0xFFF3E0, 0x23222B};
    private Shader HOT, RUN, PAGE; private int look = -1, ink = 0xFFFFFF;
    private void dress() { int l = m.look(); ink = INK[l]; if (l == look) return; look = l; HOT = across(0, 480, HOTS[l]); RUN = across(24, 456, RUNS[l]); PAGE = new LinearGradient(0, 0, 0, 854, PAGES[l], null, Shader.TileMode.CLAMP); }
    private static Shader across(float x0, float x1, int[] c) { return new LinearGradient(x0, 0, x1, 0, c, null, Shader.TileMode.CLAMP); }
    Hud(MainActivity a) {
        super(a); m = a; plain = Typeface.createFromAsset(a.getAssets(), "fonts/rubik.ttf"); bold = Typeface.createFromAsset(a.getAssets(), "fonts/rubikb.ttf"); setFocusable(true); setFocusableInTouchMode(true);
        if (android.os.Build.VERSION.SDK_INT >= 26) setDefaultFocusHighlightEnabled(false);
    }
    // ---- fading between the shelf and the deck
    private float deckIn; private long lastDraw, shown = -1; private boolean landed;
    void opening() { landed = false; } void landed() { landed = true; } void closing() { landed = false; }
    /** Redraws only when the clock on screen moves on. */
    void second() { long s = m.deck.position() / 1000; if (s != shown) invalidate(); }

    // ---- pencils
    private int a(int col) { int q = col & 0xFFFFFF; if (q == 0xFFFFFF) col = col & 0xFF000000 | ink; else if (look > 0) for (int i = 0; i < 8; i++) if (q == FROM[0][i]) { col = col & 0xFF000000 | FROM[look][i]; break; } return col & 0xFFFFFF | Math.round((col >>> 24) * alpha) << 24; }
    private void box(float x, float y, float w, float h, float q, int col) { p.setShader(null); p.setColor(a(col)); r.set(x, y, x + w, y + h); c.drawRoundRect(r, q, q, p); }
    private void box(float x, float y, float w, float h, float q, Shader s) { p.setColor(a(WHITE)); p.setShader(s); r.set(x, y, x + w, y + h); c.drawRoundRect(r, q, q, p); p.setShader(null); }
    private float width(String s, float z, boolean b) { t.setTypeface(b ? bold : plain); t.setTextSize(z); return t.measureText(s); }
    private void text(String s, float x, float y, float z, boolean b, int col, Paint.Align al) { t.setTypeface(b ? bold : plain); t.setTextSize(z); t.setColor(a(col)); t.setTextAlign(al); c.drawText(s, x, y, t); t.setTextAlign(Paint.Align.LEFT); }
    /** One line, made smaller before it is cut short. */
    private void fit(String s, float x, float y, float room, float big, float small, boolean b, int col, Paint.Align al) { float z = big; while (z > small && width(s, z, b) > room) z--; width(s, z, b); text(Art.cut(t, s, room), x, y, z, b, col, al); }
    private float para(String s, float x, float y, float room, float z, float step, int max, boolean b, int col, Paint.Align al) {
        width(s, z, b); String line = ""; List<String> l = new ArrayList<String>(); for (String w : s.split(" ")) { String q = line.isEmpty() ? w : line + " " + w; if (line.isEmpty() || t.measureText(q) <= room) line = q; else { l.add(line); line = w; } } l.add(line);
        for (int i = 0; i < l.size() && i < max; i++) { String q = l.get(i); if (i == max - 1 && l.size() > max) q = q + "\u2026"; width(s, z, b); text(Art.cut(t, q, room), x, y, z, b, col, al); y += step; } return y;
    }
    private static final Paint.Align L = Paint.Align.LEFT, C = Paint.Align.CENTER, R = Paint.Align.RIGHT;

    @Override protected void onDraw(Canvas k) {
        c = k; dress(); float[] f = Scene.fit(getWidth(), getHeight()); k.save(); k.translate(f[0], f[1]); k.scale(f[2], f[2]); alpha = 1; bottom = Math.min(802, m.ownLabels() ? 802 : getHeight() / f[2]);
        long now = SystemClock.uptimeMillis(); float dt = Math.min(.05f, (now - lastDraw) / 1000f); lastDraw = now; float to = m.open && landed ? 1 : 0; boolean quick = m.prefs.is("quick", false);
        if (to != deckIn) { deckIn = to > deckIn ? Math.min(1, deckIn + dt * 4) : Math.max(0, deckIn - dt * 6); if (deckIn != to) postInvalidateOnAnimation(); }
        if (m.setup != null) setup(m.setup); else if (m.hunt != null) hunt(m.hunt); else if (m.page() != null) page(m.page());
        else { if (!m.open) { alpha = 1 - deckIn; if (look == Scene.HIFI) { float o = m.scene.opened(); alpha *= Math.max(0, 1 - o * 4); if (o > 0) postInvalidateOnAnimation(); } shelf(); } if (deckIn > 0) { alpha = deckIn; if (m.view != null) look(); else { if (look == Scene.HIFI) { float up = m.scene.plate(); alpha *= Math.max(0, up * 3 - 2); if (up < 1) postInvalidateOnAnimation(); } deck(); } } }
        alpha = 1; ink = INK[look]; if (m.note != null && now < m.noteUntil) note(m.note); if (m.ownLabels()) labels(m.softWords()); k.restore();
    }
    private void labels(String[] w) {
        ink = INK[look]; if (m.covered() || look == Scene.HIFI) box(0, 802, 480, 60, 0, NIGHT);
        for (int i = 0; i < 3; i++) { if (w[i].isEmpty()) continue; float z = 22, tw; while ((tw = width(w[i], z, true)) > 122 && z > 15) z -= .5f; float bw = Math.max(104, tw + 28), x = i == 0 ? 8 : i == 1 ? 240 - bw / 2 : 472 - bw; if (i == 1) { p.setShader(null); Shader s = across(x, x + bw, KEYS[look]); box(x, 808, bw, 38, 19, s); } else box(x, 808, bw, 38, 19, 0xFF211C2D); text(w[i], x + bw / 2, 834.5f, z, true, i == 1 ? ON : WHITE, C); }
    }
    private void note(String s) { width(s, 21, false); float w = Math.min(440, t.measureText(s) + 44); boolean two = t.measureText(s) > 396; float h = two ? 84 : 54, y = 44; box(240 - w / 2, y, w, h, 18, new int[]{0xF2322850, 0xF24A2E1A, 0xF223222B}[look]); para(s, 240, y + 34, 396, 21, 28, 2, false, ON, C); }

    // ---------------------------------------------------------------- the row of tapes
    private void shelf() {
        Album a = m.current();
        if (a == null) {
            if (m.scanning || !m.scanned) { text("Looking for your music\u2026", 240, 380, 28, true, WHITE, C); return; }
            text("No tapes yet", 240, 270, 36, true, WHITE, C); para("Make a folder called Music on your SD card, and inside it a folder for each album. Every album becomes a tape.", 240, 325, 400, 24, 34, 8, false, 0xDDFFFFFF, C); return;
        }
        Album.Song s = m.deck.song(); boolean on = s != null; float y = on ? 645 : 660; int n = m.row().size(); shelves(); boolean none = a.songs.isEmpty() || a.coverState == 2; String line = a.songs.isEmpty() ? "Press " + (Mixes.fixed(a) ? "*" : "#") + (look == Scene.HIFI ? " in a song to add it here" : " while a song plays to add it here.") : none ? "No cover yet. Press * to find one." : MainActivity.count(a.songs.size(), "song") + (a.length() > 60000 ? "  \u00b7  " + a.length() / 60000 + " min" : "") + "  \u00b7  " + (Scene.at(m.at, n) + 1) + " of " + n;
        if (look == Scene.HIFI) {      // the jacket and the spines already say the name; the shelf's edge says the rest
            fit(line, 24, 431, 272, 19, 14, true, none ? AMBER : 0xF0FFFFFF, L); if (on) inDeck(751); return;
        }
        if (look == Scene.DAYLIGHT) y += 5; fit(a.title, 240, y, 440, 35, 24, true, WHITE, C); if (a.artist.isEmpty()) y -= 34; else fit(a.artist, 240, y + 38, 440, 25, 20, false, 0xEBFFFFFF, C);
        fit(line, 240, y + 73, 440, 20, 16, false, none ? AMBER : 0xB8FFFFFF, C);
        if (on) inDeck(740);
    }
    /** Which of the two shelves is on screen, and the key that goes to the other. */
    private void shelves() {
        String[] w = {"Albums", "Mixtapes"}; int on = m.onMixes ? 1 : 0;
        if (look == Scene.HIFI) { float q = width(w[1 - on], 18, true) + 52, l = 456 - q; box(l, 410, q, 30, 15, 0xFF1D1733); badge("#", l + 17, 425); text(w[1 - on], l + 36, 431.5f, 18, true, WHITE, L); return; }      // on the shelf's edge, clear of the jacket
        float y = 40, h = 34, a = width(w[on], 18, true) + 36, b = width(w[1 - on], 18, true) + 54, x = 240 - (a + b) / 2; box(x, y, a + b, h, 17, 0xE01D1733);
        float xa = on == 0 ? x : x + b, xb = on == 0 ? x + a : x; box(xa, y, a, h, 17, HOT); text(w[on], xa + a / 2, y + 23.5f, 18, true, ON, C); badge("#", xb + 20, y + h / 2); text(w[1 - on], xb + 37, y + 23.5f, 18, true, WHITE, L);
    }
    /** A round key. */
    private void badge(String k, float x, float y) { box(x - 12, y - 12, 24, 24, 12, 0xFFFFFFFF); boolean star = k.equals("*"); text(k, x, y + (star ? 13.5f : 6.5f), star ? 27 : 18, true, 0xFF1D1733, C); }
    private void heart(float x, float y, float s, boolean full, int col) { p.setShader(null); p.setColor(a(col)); if (!full) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); } c.drawPath(Art.heart(x, y, s), p); p.setStyle(Paint.Style.FILL); }
    /** The two keys that keep the song that is playing. */
    private void keep(float y) {
        int was = ink; ink = INK[look]; boolean on = m.mixes.favourite(m.deck.song()); box(24, y, 196, 42, 21, 0xE01D1733); badge("*", 45, y + 21); heart(75, y + 21, 21, on, on ? PINK : WHITE); text("Favourite", 94, y + 27.5f, 19, true, WHITE, L);
        box(230, y, 226, 42, 21, 0xE01D1733); badge("#", 251, y + 21); text("Add to mixtape", 272, y + 27.5f, 19, true, WHITE, L); ink = was;
    }
    /** What the deck is playing while other tapes are on screen, and the key that pauses it. */
    private void inDeck(float y) {
        ink = INK[look];
        boolean on = m.deck.playing(); String key = on ? "Pause" : "Play"; float w = width(key, 18, true) + 50, x = 450 - w; box(24, y, 432, 44, 22, 0xE01D1733); if (on) bars(44, y + 22, false); else { box(46, y + 14, 5, 16, 1, 0xB0FFFFFF); box(56, y + 14, 5, 16, 1, 0xB0FFFFFF); }
        fit(m.deck.song().title, 76, y + 29, x - 86, 20, 17, false, on ? WHITE : 0xC8FFFFFF, L); box(x, y + 6, w, 32, 16, 0xFF3A3158); box(x + 5, y + 10, 24, 24, 12, 0xFFFFFFFF); text("0", x + 17, y + 28.5f, 18, true, 0xFF1D1733, C); text(key, x + 37, y + 28.5f, 18, true, WHITE, L);
    }
    /** A tiny still picture of moving bars, meaning "this is playing". */
    private void bars(float x, float y, boolean hot) { bars(x, y, hot, false); }
    private void bars(float x, float y, boolean hot, boolean onHot) { int col = onHot ? ON : hot ? PINK : BLUE; float[] h = {9, 18, 12, 15}; for (int i = 0; i < 4; i++) box(x + i * 5.5f, y + 9 - h[i], 3.5f, h[i], 1, col); }

    // ---------------------------------------------------------------- a tape that is out to look at
    private void look() {
        List<Album.Song> l = m.viewSongs; int cut = Album.sideA(l), side = m.pick < cut ? 0 : 1, from = side == 0 ? 0 : cut, to = side == 0 ? cut : l.size(), n = to - from; long ms = 0; for (int i = from; i < to; i++) ms += l.get(i).length;
        if (look == Scene.HIFI) { box(8, 420, 464, m.deck.loaded() ? 320 : 366, 12, 0xFFF4E8CF); ink = DARK; }      // a paper card on the table
        text("Side " + (side == 0 ? "A" : "B"), 24, 452, 32, true, WHITE, L); text(MainActivity.count(n, "song") + (ms >= 60000 ? "  \u00b7  " + ms / 60000 + " min" : ""), 456, 451, 20, false, 0xC8FFFFFF, R);
        boolean on = m.deck.loaded(); int rows = on ? 6 : 7, at = m.pick - from, first = Math.max(0, Math.min(n - rows, at - rows / 2)); float y = 468;
        for (int i = first; i < Math.min(n, first + rows); i++, y += 45) {
            Album.Song s = l.get(from + i); boolean hot = i == at; if (hot) box(14, y, 452, 43, 12, HOT); String time = s.length > 0 ? Album.clock(s.length) : ""; float w = time.isEmpty() ? 0 : width(time, 19, false) + 14;
            text(i + 1 + "", 46, y + 29.5f, 20, false, hot ? ON : 0xC0FFFFFF, R); fit(s.title, 58, y + 29.5f, 394 - w - (m.mixes.favourite(s) ? 26 : 0), 23, 18, hot, hot ? ON : WHITE, L); if (w > 0) text(time, 452, y + 29, 19, false, hot ? ON : 0xC0FFFFFF, R); if (m.mixes.favourite(s)) heart(452 - w - 8, y + 22, 17, true, hot ? ON : PINK);
        }
        if (n > rows) { float all = rows * 45 - 2, h = Math.max(30, all * rows / n); box(471, 468 + (all - h) * first / (n - rows), 4, h, 2, 0x70FFFFFF); }
        if (on) inDeck(look == Scene.HIFI ? 749 : 744);
    }

    // ---------------------------------------------------------------- the deck
    private void deck() {
        Deck d = m.deck; if (!d.loaded()) return; Album.Song s = d.song(); long pos = d.position(), len = d.length(); shown = pos / 1000; boolean peek = m.peeking(); int hf = look == Scene.HIFI ? 1 : 0, side = peek ? m.shownSide : d.side(), from = side == 0 ? 0 : d.sideA, n = side == 0 ? d.sideA : d.order.size() - d.sideA;
        if (hf == 1) ink = DARK;
        if (peek) { text("Side " + (side == 0 ? "A" : "B"), 24, 454 + 136 * hf, 35, true, WHITE, L); fit(MainActivity.count(n, "song") + ". OK plays this side.", 24, 489 + 134 * hf, 432, 22, 18, false, 0xD9FFFFFF, L); }
        else { fit(s.title, 24, 454 + 136 * hf, 432, 35, 25, true, WHITE, L); String w = s.artist.isEmpty() ? d.album.artist : s.artist; fit(w.isEmpty() ? d.album.title : w + "  \u00b7  " + d.album.title, 24, 489 + 134 * hf, 432, 22, 18, false, 0xD9FFFFFF, L); }
        float q = len <= 0 ? 0 : Math.max(0, Math.min(1, (float) pos / len)); box(24, 639 + 9 * hf, 432, 8, 4, 0x2EFFFFFF); if (q > 0) { c.save(); c.clipRect(24, 630, 24 + 432 * q, 670); box(24, 639 + 9 * hf, 432, 8, 4, RUN); c.restore(); } p.setShader(null); p.setColor(a(WHITE)); c.drawCircle(24 + 432 * q, 643 + 9 * hf, 9, p);
        text(Album.clock(pos), 24, 679 + 10 * hf, 20, false, WHITE, L); text(len > 0 ? "-" + Album.clock(len - pos) : "", 456, 679 + 10 * hf, 20, false, WHITE, R); int i = d.at - (d.side() == 0 ? 0 : d.sideA) + 1, of = d.side() == 0 ? d.sideA : d.order.size() - d.sideA; text("Side " + (d.side() == 0 ? "A" : "B") + "  \u00b7  " + i + " of " + of, 240, 679 + 10 * hf, 20, true, WHITE, C);
        keep(748); if (peek) { fit("Playing: " + s.title, 24, 722 + 8 * hf, 432, 20, 17, false, 0xCCFFFFFF, L); return; }
        Album.Song x = d.after(); if (x == null) return; boolean turns = d.at + 1 == d.sideA; String lead = turns ? "Next, on side B: " : "Next: "; text(lead, 24, 722 + 8 * hf, 20, false, 0xCCFFFFFF, L); float w = width(lead, 20, false); fit(x.title, 24 + w, 722 + 8 * hf, 432 - w, 20, 17, true, 0xE6FFFFFF, L);
    }

    // ---------------------------------------------------------------- lists
    private float rowHeight(MainActivity.Row q) { if (q.head) return 44; if (q.small == null) return 64; width(q.small, 19, false); int n = lines(q.small, q.value.isEmpty() ? 408 : 290); return 60 + 24 * n; }
    private int lines(String s, float room) { width(s, 19, false); int n = 1; String line = ""; for (String w : s.split(" ")) { String k = line.isEmpty() ? w : line + " " + w; if (line.isEmpty() || t.measureText(k) <= room) line = k; else { n++; line = w; } } return n; }
    private void page(MainActivity.Page g) {
        box(0, 0, 480, 860, 0, PAGE); fit(g.title, 20, 78, 440, 32, 24, true, WHITE, L); float top = 98; if (!g.sub.isEmpty()) { fit(g.sub, 20, 110, 440, 21, 18, false, 0xD0FFFFFF, L); top = 126; }
        float view = bottom - top - 4, y = 0, a0 = 0, a1 = 0; for (int i = 0; i < g.rows.size(); i++) { float h = rowHeight(g.rows.get(i)); if (i == g.sel) { a0 = i > 0 && g.rows.get(i - 1).head ? y - 52 : y; a1 = y + h; } y += h + 8; }
        float total = y, max = Math.max(0, total - view); if (a0 - 30 < g.scroll) g.scroll = a0 - 30; if (a1 + 40 > g.scroll + view) g.scroll = a1 + 40 - view; g.scroll = Math.max(0, Math.min(max, g.scroll));
        c.save(); c.clipRect(0, top, 480, bottom); y = top + 2 - g.scroll;
        for (int i = 0; i < g.rows.size(); i++) {
            MainActivity.Row q = g.rows.get(i); float h = rowHeight(q); if (y + h > top && y < bottom) {
                if (q.head) text(q.text, 26, y + 33, 21, true, BLUE, L);
                else {
                    boolean on = i == g.sel; if (on) box(14, y, 452, h, 14, HOT); else box(14, y, 452, h, 14, 0x12FFFFFF); float x = 32, vw = q.value.isEmpty() ? 0 : width(q.value, 21, false); if (q.mark) { bars(30, y + h / 2, !on, on); x = 62; }
                    if (q.heart) { heart(448 - vw - (vw > 0 ? 22 : 8), y + h / 2, 18, true, on ? ON : PINK); } float room = 448 - x - (vw > 0 ? vw + 16 : 0) - (q.heart ? 28 : 0), base = q.small == null ? y + h / 2 + 8.5f : y + 34; fit(q.text, x, base, room, 24, 19, on, on ? ON : WHITE, L); if (vw > 0) text(q.value, 448, y + h / 2 + 7.5f, 21, false, on ? ON : 0xD0FFFFFF, R);
                    if (q.small != null) para(q.small, x, y + 61, q.value.isEmpty() ? 408 : 290, 19, 24, 9, false, on ? ON : 0xC8FFFFFF, L);
                }
            } y += h + 8;
        }
        c.restore(); if (max > 0) { float h = Math.max(30, view * view / total); box(471, top + (view - h) * g.scroll / max, 4, h, 2, 0x70FFFFFF); }
    }

    // ---------------------------------------------------------------- looking for covers
    private void hunt(Hunt g) {
        box(0, 0, 480, 860, 0, PAGE); String[] head = {"Looking online\u2026", "Is this the right cover?", "No cover found", "That didn't work", "All done"}; fit(head[g.state], 20, 78, 440, 32, 24, true, WHITE, L);
        if (g.state == Hunt.DONE) { para(g.saved == 0 ? "No new covers this time." : "Saved " + MainActivity.count(g.saved, "new cover") + ".", 20, 122, 440, 24, 32, 4, false, 0xE0FFFFFF, L); return; }
        if (g.tapes.size() > 1) text("Tape " + (g.at + 1) + " of " + g.tapes.size(), 20, 110, 21, false, 0xD0FFFFFF, L);
        if (g.state == Hunt.CHOOSE) {
            for (int i = 0; i < g.found.size(); i++) { int d = i - g.pick; if (Math.abs(d) > 1) continue; float s = d == 0 ? 336 : 250, x = d == 0 ? 72 : d < 0 ? -214 : 444, y = d == 0 ? 146 : 189; Bitmap b = g.found.get(i).picture; alpha = d == 0 ? 1 : .5f; p.setShader(null); p.setColor(a(WHITE)); r.set(x, y, x + s, y + s); c.drawBitmap(b, null, r, p); alpha = 1; }
            p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); p.setColor(0xFFFF4FAE); r.set(65, 139, 415, 489); c.drawRoundRect(r, 10, 10, p); p.setStyle(Paint.Style.FILL);
            Covers.Found f = g.found.get(g.pick); fit(f.title, 240, 545, 440, 30, 22, true, WHITE, C); fit(f.artist + (f.year.isEmpty() ? "" : "  \u00b7  " + f.year), 240, 580, 440, 22, 18, false, 0xE0FFFFFF, C);
            text(g.found.size() > 1 ? "Left and right for other covers  \u00b7  " + (g.pick + 1) + " of " + g.found.size() : g.more ? "Looking for more\u2026" : "", 240, 616, 19, false, 0xB0FFFFFF, C);
            box(24, 648, 432, 2, 1, 0x20FFFFFF); fit("For your tape: " + g.tape().title, 240, 688, 432, 20, 17, false, 0xD0FFFFFF, C); return;
        }
        fit(g.title, 240, 330, 430, 32, 22, true, WHITE, C); fit(g.artist, 240, 368, 430, 23, 18, false, 0xD9FFFFFF, C); String w = g.state == Hunt.LOOKING ? "This takes a few seconds for each tape." : g.state == Hunt.NOTHING ? "Try other words, or put a picture named cover.jpg in the album's folder." : "The cover library didn't answer after a few tries. Check the internet and try again."; para(w, 240, 430, 390, 22, 31, 4, false, 0xC0FFFFFF, C); if (g.state == Hunt.TROUBLE) fit(g.why(), 240, 590, 430, 18, 15, false, 0x90FFFFFF, C);
    }

    // ---------------------------------------------------------------- the first start
    private void setup(MainActivity.Setup g) {
        box(0, 0, 480, 860, 0, PAGE);
        if (g.step == MainActivity.Setup.HELLO) { cassette(240, 250, 1.35f); text("Tapedeck", 240, 470, 46, true, WHITE, C); para("Your albums as cassettes, right on your keypad phone.", 240, 520, 380, 25, 35, 4, false, 0xE0FFFFFF, C); text("Press OK to start", 240, 690, 22, false, 0xB0FFFFFF, C); return; }
        if (g.step == MainActivity.Setup.KEYS) {
            text("Soft keys", 240, 150, 36, true, WHITE, C); para("Press the " + new String[]{"left", "middle", "right"}[g.key] + " key right under the screen.", 240, 210, 400, 26, 36, 3, false, WHITE, C);
            for (int i = 0; i < 3; i++) { float x = 60 + i * 125; if (i == g.key) box(x, 330, 110, 54, 14, HOT); else box(x, 330, 110, 54, 14, i < g.key ? 0xFF2D7D5A : 0xFF2A243C); if (i < g.key) { p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5); p.setColor(WHITE); Path q = new Path(); q.moveTo(x + 43, 357); q.lineTo(x + 52, 367); q.lineTo(x + 69, 346); c.drawPath(q, p); p.setStyle(Paint.Style.FILL); } }
            para("If your phone doesn't have that key, press OK.", 240, 460, 380, 22, 31, 3, false, 0xC0FFFFFF, C); return;
        }
        if (g.step == MainActivity.Setup.ASK) { cassette(240, 230, 1.1f); text("Finding your music", 240, 420, 34, true, WHITE, C); para(g.refused ? "Tapedeck can't see your music yet. In the phone's settings, choose Permissions, then Music and audio, then Allow." : "Tapedeck needs your OK to read the songs and cover pictures on your SD card. If it asks about photos, choose Allow all: those are your covers. Your music stays on the phone.", 240, 468, 410, 23, 33, 6, false, 0xE0FFFFFF, C); return; }
        String[] w = g.tips[g.tip]; picture(g.tip); fit(w[0], 240, 470, 440, 34, 26, true, WHITE, C); para(w[1], 240, 520, 410, 24, 34, 6, false, 0xE6FFFFFF, C); for (int i = 0; i < g.tips.length; i++) box(240 - g.tips.length * 11 + i * 22, 762, 12, 12, 6, i == g.tip ? PINK : 0x40FFFFFF);
    }
    private void cassette(float x, float y, float s) {
        c.save(); c.translate(x, y); c.scale(s, s); box(-100, -63, 200, 126, 12, new LinearGradient(0, -63, 0, 63, new int[]{0xFFFFE27A, 0xFFFF8A4A, 0xFFFF3F9A}, null, Shader.TileMode.CLAMP)); box(-70, -28, 140, 50, 25, 0xFF1A0A2C); box(-22, -17, 44, 28, 4, 0xFF5A2C1C); for (int i = -1; i < 2; i += 2) { p.setColor(0xFFFFF6E6); c.drawCircle(i * 45, -3, 18, p); p.setColor(0xFF1A0A2C); c.drawCircle(i * 45, -3, 9, p); }
        Path q = new Path(); q.moveTo(-54, 63); q.lineTo(-46, 38); q.lineTo(46, 38); q.lineTo(54, 63); q.close(); p.setColor(0xFF3A1058); c.drawPath(q, p); c.restore();
    }
    /** The four explanations each get a small drawing. */
    private void picture(int i) {
        if (i == 0) { int[] col = {0xFF35B6C9, 0xFFFF7A4A, 0xFFFF3F9A, 0xFFFFC861, 0xFF7A3FC0}; for (int k : new int[]{0, 4, 1, 3, 2}) { float d = k - 2, w = d == 0 ? 160 : 70, h = d == 0 ? 250 : 215, x = 240 + d * 72 + (d == 0 ? 0 : Math.signum(d) * 34) - w / 2; box(x, 250 - h / 2, w, h, 8, col[k]); box(x + 10, 250 + h / 2 - 52, w - 20, 8, 4, 0x90FFFFFF); box(x + 10, 250 + h / 2 - 34, (w - 20) * .6f, 8, 4, 0x70FFFFFF); } }
        else if (i == 1) { box(170, 120, 140, 215, 8, 0xFF2A243C); cassette(240, 262, 1.25f); }
        else if (i == 2) { cassette(240, 250, 1.35f); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7); p.setStrokeCap(Paint.Cap.ROUND); p.setShader(null); p.setColor(BLUE); r.set(50, 130, 430, 370); c.drawArc(r, 200, 140, false, p); c.drawArc(r, 20, 140, false, p); p.setStyle(Paint.Style.FILL); }
        else if (i == 3) { cassette(240, 250, 1.35f); p.setColor(NIGHT); c.drawPath(Art.heart(352, 168, 96), p); p.setColor(HOTS[look][0]); c.drawPath(Art.heart(352, 168, 78), p); }
        else { box(150, 150, 180, 230, 26, 0xFF2A243C); box(172, 172, 136, 80, 10, 0xFF0D0620); bars(222, 212, true); p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(6); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(PINK); for (int k = 0; k < 3; k++) { r.set(330 - 20 - k * 26, 265 - 40 - k * 26, 330 + 40 + k * 26, 265 + 40 + k * 26); c.drawArc(r, -40, 80, false, p); } p.setStyle(Paint.Style.FILL); }
    }
}
