package com.t9tools.nutrition;

import java.util.*;

/**
 * The coach as someone who texts you, shared by the T9Tools coach apps: the messages, the short replies to choose from, both names,
 * and what the coach remembers. Nothing here is worked out by an AI and nothing leaves the phone. What the coach answers is in App.
 */
final class Chat {
    static final class Msg { int who, at; boolean me; String text; private String shown; }
    /** go: opens something in the app instead of being sent as a message. */
    static final class Reply { final String text; final int act; final boolean go; Reply(String t, int a, boolean g) { text = t; act = a; go = g; } }
    /** Replies every app understands. The app's own start at 100. */
    static final int NAME = 1, NO_NAME = 2, THANKS = 3, BYE = 4, BACK = 5;
    static final int YOU = 1, COACH = 2, LONGEST = 14, KEEP = 24;

    // ---- kept with the app's data
    String you = "", name = ""; boolean met; String mood = ""; int moodDay, turn, felt; final List<Msg> log = new ArrayList<Msg>();
    // ---- only while it's on screen
    int who, row, asking; final List<Reply> replies = new ArrayList<Reply>(); private float scroll, most; private int fresh = -1; String typed = ""; private int lastKey = -1, lap; private long lastAt;

    // ---------------------------------------------------------------- the notification, worded as a text message. The words are in Words
    String sender(String job) { return name.isEmpty() ? up(job) : name + ", " + job; }
    static String join(String[] w) { char c = w[0].charAt(w[0].length() - 1); return w[0] + (c == '.' || c == '!' || c == '?' ? " " : ". ") + w[1]; }
    static String up(String t) { return Character.toUpperCase(t.charAt(0)) + t.substring(1); }
    /** ", Sam" for the end of a sentence, or nothing. */
    String dear() { return you.isEmpty() ? "" : ", " + you; }

    // ---------------------------------------------------------------- talking
    void open(int w) { who = w; row = 0; scroll = 0; asking = 0; fresh = -1; replies.clear(); }
    Msg last() { for (int i = log.size() - 1; i >= 0; i--) if (log.get(i).who == who) return log.get(i); return null; }
    void says(String t, int at) { Msg m = last(); if (m != null && !m.me && m.text.equals(t)) return; add(false, t, at); if (fresh < 0) fresh = log.size() - 1; }
    /** Puts what was sent while the app was closed into the chat, at the time it came. */
    void deliver(Friend f) { int w = who; for (Msg m : f.box) { who = m.who; Msg l = last(); if (l == null || l.at != m.at || !l.text.equals(m.text)) add(false, m.text, m.at); } who = w; f.box.clear(); fresh = -1; }
    /** Before 2.2 there were three coaches, each with a chat of its own. This makes them one, in the order things were said. */
    void merge() {
        boolean many = false; for (Msg m : log) { many |= m.who != 0; m.who = 0; } if (!many) return;
        Collections.sort(log, new Comparator<Msg>() { @Override public int compare(Msg a, Msg b) { return a.at < b.at ? -1 : a.at > b.at ? 1 : 0; } }); while (log.size() > KEEP) log.remove(0);
    }
    /** Something you told the coach by typing it. */
    void tells(String t, int at) { fresh = -1; scroll = 0; add(true, t, at); fresh = log.size() - 1; }
    private void add(boolean me, String t, int at) {
        Msg m = new Msg(); m.who = who; m.me = me; m.text = t; m.at = at; log.add(m); int n = 0; for (Msg x : log) if (x.who == who) n++;
        if (n > KEEP) for (int i = 0; i < log.size(); i++) if (log.get(i).who == who) { log.remove(i); if (fresh > i) fresh--; break; }
    }
    void offer(Reply... r) { replies.clear(); replies.addAll(Arrays.asList(r)); row = 0; }
    static Reply say(String t, int act) { return new Reply(t, act, false); }
    static Reply go(String t, int act) { return new Reply(t, act, true); }
    /** One of these, a different one each time. */
    String pick(String... v) { return v[Dates.mod(turn++, v.length)]; }
    /** Remembers how someone said they were, to ask about it another day. */
    void remember(String m, int day) { mood = m; moodDay = day; }
    /** What was said on another day, once, or null. */
    String recall(int day) {
        if (mood.isEmpty() || day == moodDay) return null; String m = mood; int ago = day - moodDay; mood = "";
        return ago < 0 || ago > 4 ? null : (ago == 1 ? "Yesterday" : "The other day") + " you told me " + m + ". I hope today feels a bit lighter.";
    }
    static String greet(int now) { int h = Dates.mod(now, 1440) / 60; return h >= 4 && h < 12 ? "Good morning" : h >= 12 && h < 17 ? "Good afternoon" : h >= 17 && h < 22 ? "Good evening" : "Hi there"; }
    /** Starts a chat the user opened by hand. Says nothing new when they were just here. */
    boolean greeted(int now) { Msg m = last(); if (m != null && now - m.at < 180 && now >= m.at) return false; says(greet(now) + dear() + ". " + pick("How are things today?", "Good to see you. What's on your mind?", "I was hoping you'd stop by. How's it going?", "There you are! How are you doing?", "I was just thinking about you. What's new?", "Hey, thanks for coming by. How's your day been?", "Always happy to see you here. What's up?"), now); return true; }
    /** The first chat asks for a name. True while that's still open. */
    boolean meet(int now) { if (!you.isEmpty()) met = true; if (met) return false; says("By the way, what should I call you?", now); offer(go("Type my name", NAME), say("No name needed", NO_NAME)); return true; }

    /** Up and Down go through the replies, and further up through older messages. Returns the reply that was chosen. */
    Reply key(int k, int now) {
        if (k == Guide.UP) { if (row > 0) row--; else scroll = Math.min(most, scroll + 50); }
        else if (k == Guide.DOWN) { if (scroll > 0) scroll = Math.max(0, scroll - 50); else row = Math.max(0, Math.min(replies.size() - 1, row + 1)); }
        else if (k >= 1 && k <= 9 && k <= replies.size()) { row = k - 1; return key(Guide.OK, now); }
        else if (k == Guide.OK && row < replies.size()) { Reply r = replies.get(row); if (!r.go) { fresh = -1; scroll = 0; add(true, r.text, now); fresh = log.size() - 1; } return r; }
        return null;
    }

    // ---------------------------------------------------------------- typing a name on the number keys
    private static final String[] KEYS = {" ", "-'.", "abc\u00e1\u00e0\u00e2\u00e4\u00e7", "def\u00e9\u00e8\u00ea\u00eb", "ghi\u00ed\u00ee\u00ef", "jkl", "mno\u00f1\u00f3\u00f4\u00f6", "pqrs", "tuv\u00fa\u00f9\u00fb\u00fc", "wxyz"};
    void ask(int what) { asking = what; typed = what == YOU ? you : name; lastKey = -1; }
    /** 0: still typing, 1: saved, -1: left without saving. ms: a clock, to tell a second press from a second letter. */
    int type(int k, long ms) {
        if (k <= 9) {
            String l = KEYS[k]; boolean same = k == lastKey && ms - lastAt < 1100 && l.length() > 1 && !typed.isEmpty(); lap = same ? (lap + 1) % l.length() : 0; if (same) typed = typed.substring(0, typed.length() - 1);
            if (typed.length() < LONGEST && !(k < 2 && typed.isEmpty())) { char c = l.charAt(lap); typed += typed.isEmpty() || " -".indexOf(typed.charAt(typed.length() - 1)) >= 0 ? Character.toUpperCase(c) : c; lastKey = k; lastAt = ms; } else lastKey = -1;
        } else if (k == Guide.RIGHT) lastKey = -1;
        else if (k == Guide.BACK && !typed.isEmpty()) { typed = typed.substring(0, typed.length() - 1); lastKey = -1; }
        else if (k == Guide.BACK) { asking = 0; return -1; }
        else if (k == Guide.OK) { String t = typed.trim(); if (asking == YOU) { you = t; met = true; } else name = t; asking = 0; return 1; }
        return 0;
    }

    // ---------------------------------------------------------------- drawing
    private static final int INK = 0xFF000000, SUB = 0xFF444444, WHITE = 0xFFFFFFFF, LINE = 0xFFC8C8C8, BLUE = 0xFF1B64BE, WASH = 0xFFE8F1FD, GREEN = 0xFF0B7A20, LIGHT = 0xFFFFFFFE;
    private static final float Z = 14, LH = 17.5f;
    private static float fit(Gfx g, String t, float w, float z, boolean b) { while (g.measure(t, z, b) > w && z > 8) z -= .25f; return z; }
    /** A row to choose from, with the number key that says it. The arrow means it opens something. */
    private static void option(Gfx g, int nr, String t, float y, float h, boolean on, boolean go) {
        Material m = Material.of(g); float W = g.width(); if (m != null) m.row(y, h, on); else if (on) g.rect(0, y, W, h, BLUE); else g.line(8, y + h, W - 8, y + h, .5f, 0xFFE7E7E7);
        g.text("" + nr, 10, y + h / 2 + 4.5f, 11.5f, false, on ? WHITE : SUB, Gfx.LEFT); g.text(t, 24, y + h / 2 + 5, fit(g, t, W - 52, 14, false), false, on ? WHITE : INK, Gfx.LEFT); if (go) g.text("\u203a", W - 16, y + h / 2 + 5.5f, 17, true, on ? WHITE : BLUE, Gfx.CENTER);
    }
    void draw(Gfx g, String job, String sub, float bottom, int now, List<float[]> taps) {
        Material mt = Material.of(g); float W = g.width(), top = 40, rh = 27, list = bottom - replies.size() * rh - 3, end = list;
        // the messages, from the last one up
        g.clip(0, top, W, end - top); List<Msg> l = new ArrayList<Msg>(); List<List<String>> t = new ArrayList<List<String>>(); float all = 8; float from = 0; boolean[] stamp;
        for (Msg m : log) if (m.who == who) l.add(m); stamp = new boolean[l.size()];
        for (int i = 0; i < l.size(); i++) { Msg m = l.get(i); if (fresh >= 0 && fresh < log.size() && log.get(fresh) == m) from = all; stamp[i] = i == 0 || Math.abs(m.at - l.get(i - 1).at) > 45; if (m.shown == null) m.shown = m.text.replaceAll("\\b([A-Z][a-z][a-z]) (\\d)", "$1\u00a0$2"); t.add(App.wrap(g, m.shown, W - 66, Z)); all += t.get(i).size() * LH + 12 + (stamp[i] ? 20 : 0) + (i > 0 && l.get(i - 1).me == m.me ? 3 : 7); }
        most = Math.max(0, all - (end - top)); if (fresh >= 0) { scroll = Math.max(0, Math.min(most, all - from - (end - top))); fresh = -1; } scroll = Math.max(0, Math.min(most, scroll));
        float y = all < end - top ? top + 8 : end - all + scroll + 8;
        for (int i = 0; i < l.size(); i++) {
            Msg m = l.get(i); if (stamp[i]) { g.text(when(m.at, now), W / 2, y + 13, 11.5f, false, SUB, Gfx.CENTER); y += 20; } y += i > 0 && l.get(i - 1).me == m.me ? 3 : 7;
            float w = 0, h = t.get(i).size() * LH + 12; for (String x : t.get(i)) w = Math.max(w, g.measure(x, Z, false)); w += 22; float x = m.me ? W - 8 - w : 8; boolean tail = i == l.size() - 1 || l.get(i + 1).me != m.me || stamp[i + 1];
            int back = m.me ? BLUE : mt != null ? WHITE : WASH; g.round(x, y, w, h, 12, back); if (tail) g.round(m.me ? x + w - 13 : x, y + h - 13, 13, 13, 3, back);
            for (int j = 0; j < t.get(i).size(); j++) { if (m.me && mt != null) mt.raw(t.get(i).get(j), x + 11, y + 18 + j * LH, Z, mt.onPrimary); else g.text(t.get(i).get(j), x + 11, y + 18 + j * LH, Z, false, m.me ? WHITE : INK, Gfx.LEFT); } y += h;
        }
        if (most > 0) { float v = end - top, b = Math.max(14, v * v / all); g.round(W - 3, top + (v - b) * (1 - scroll / most), 2, b, 1, 0xFF9A9A9A); }
        g.unclip();
        // who it is
        g.rect(0, 0, W, top, WHITE); face(g, 22, 20, 14); String n = name.isEmpty() ? up(job) : name; g.text(n, 43, 18, fit(g, n, W - 51, 16, true), true, INK, Gfx.LEFT); if (!name.isEmpty()) sub = up(job) + (sub.isEmpty() ? "" : " \u00b7 " + sub); g.text(sub, 43, 33, fit(g, sub, W - 51, 12, false), false, SUB, Gfx.LEFT); g.line(0, top, W, top, .8f, LINE);
        // what you can say
        g.rect(0, end, W, bottom - end, WHITE); g.line(0, end, W, end, .8f, LINE); for (int i = 0; i < replies.size(); i++) { float q = list + 2 + i * rh; option(g, i + 1, replies.get(i).text, q, rh, i == row, replies.get(i).go); taps.add(new float[]{0, q, W, rh, i}); }
    }
    static void face(Gfx g, float x, float y, float r) { Material m = Material.of(g); if (m != null) m.face(x, y, r); else Material.face(g, x, y, r, GREEN, LIGHT); }
    private static String when(int at, int now) {
        int d = (at - Dates.mod(at, 1440)) / 1440, t = (now - Dates.mod(now, 1440)) / 1440, m = Dates.mod(at, 1440), h = m / 60;
        return (d == t ? "Today" : d == t - 1 ? "Yesterday" : Dates.nice(d, t)) + ", " + ((h + 11) % 12 + 1) + ":" + (m % 60 < 10 ? "0" : "") + m % 60 + (h < 12 ? " am" : " pm");
    }
    void drawName(Gfx g, String job) {
        float W = g.width(); g.text(asking == YOU ? "Your name" : "Your buddy's name", 8, 20, 17, true, INK, Gfx.LEFT); g.line(0, 28, W, 28, .8f, LINE);
        g.round(8, 40, W - 16, 38, 6, WASH); g.outline(8, 40, W - 16, 38, 6, 2.2f, BLUE); float z = fit(g, typed, W - 44, 20, false), w = g.measure(typed, z, false); g.text(typed, 20, 66, z, false, INK, Gfx.LEFT); g.rect(21 + w, 48, 1.6f, 22, BLUE);
        float y = 90; String[] p = {asking == YOU ? "This is what your buddy will call you." : "Leave it empty to just have your " + job + ".", "Press a key again for its next letter. 0 is a space and Back erases.", "It stays on this phone."};
        for (String x : p) { for (String l : App.wrap(g, x, W - 20, 13.5f)) { y += 17.5f; g.text(l, 10, y, 13.5f, false, SUB, Gfx.LEFT); } y += 6; }
    }

    // ---------------------------------------------------------------- keeping it, as one word that any CSV line can hold
    String pack() {
        StringBuilder b = new StringBuilder(); b.append(you).append('\t').append(name).append('\t').append(met ? 1 : 0).append('\t').append(mood).append('\t').append(moodDay).append('\t').append(turn).append('\t').append(felt);
        for (Msg m : log) b.append('\n').append(m.who).append('\t').append(m.me ? 1 : 0).append('\t').append(m.at).append('\t').append(m.text);
        StringBuilder r = new StringBuilder("v1."); for (char c : b.toString().toCharArray()) if (c == ' ') r.append('_'); else if ("%,;\"#_\t\n\r".indexOf(c) >= 0) r.append('%').append((char) ('0' + c / 16)).append("0123456789ABCDEF".charAt(c % 16)); else r.append(c); return r.toString();
    }
    static Chat unpack(String t) {
        Chat r = new Chat(); try {
            if (!t.startsWith("v1.")) return r; StringBuilder b = new StringBuilder(); for (int i = 3; i < t.length(); i++) { char c = t.charAt(i); if (c == '%') { b.append((char) Integer.parseInt(t.substring(i + 1, i + 3), 16)); i += 2; } else b.append(c == '_' ? ' ' : c); }
            String[] l = b.toString().split("\n"), h = l[0].split("\t", -1); r.you = h[0]; r.name = h[1]; r.met = h[2].equals("1"); r.mood = h[3]; r.moodDay = Integer.parseInt(h[4]); r.turn = Integer.parseInt(h[5]); if (h.length > 6) r.felt = Integer.parseInt(h[6]);
            for (int i = 1; i < l.length; i++) { String[] p = l[i].split("\t", -1); Msg m = new Msg(); m.who = Integer.parseInt(p[0]); m.me = p[1].equals("1"); m.at = Integer.parseInt(p[2]); m.text = p[3]; r.log.add(m); }
        } catch (RuntimeException e) { /* keeps what could be read */ } return r;
    }
    /** Backups leave the conversation out: it's between you and your coach. */
    static String without(String csv) { StringBuilder b = new StringBuilder(); for (String l : csv.split("\r\n")) if (!l.startsWith("#chat,")) b.append(l).append("\r\n"); return b.toString(); }
}
