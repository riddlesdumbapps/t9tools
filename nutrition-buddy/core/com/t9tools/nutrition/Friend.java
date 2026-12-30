package com.t9tools.nutrition;

import java.util.*;

/**
 * What makes the coach text like a friend, shared by the T9Tools coach apps. It keeps track of the contact between the two (when you were
 * last around, what was sent, whether to try once more or to leave you be) and picks words that suit the moment without repeating itself.
 * The words are in Words. It's kept apart from the log, because reminders are written down while the app is closed. Nothing leaves the phone.
 */
final class Friend {
    /** Days without a reply or anything logged before the coach says goodbye, and how many of its messages must have gone unanswered. */
    static final int PATIENCE = 5, TRIES = 4;
    private static final int DAY = 1440, REMEMBER = 120;
    int seen, reply, since, sent, tried, follow, who, followed, turn, was; boolean off, told; int closed = -1, ketoRun, ketoMile, fastRun, fastMile, mile, countDay, counted;       // times are in local minutes. off: said goodbye. told: the app has mentioned it. was: what to turn back on
    final List<Chat.Msg> box = new ArrayList<Chat.Msg>();       // sent while the app was closed, for the chat
    private final List<Integer> used = new ArrayList<Integer>(), topics = new ArrayList<Integer>();

    // ---------------------------------------------------------------- keeping in touch
    void start(int now) { if (since == 0) since = now; }
    /** You opened the app. That's enough to not send a follow-up. */
    void opened(int now) { start(now); seen = now; follow = 0; }
    /** You wrote back, or logged something. */
    void answered(int now) { opened(now); reply = now; tried = 0; }
    /** You turned the coach on by hand. */
    void back(int now) { off = told = false; was = 0; since = now; answered(now); }
    /** Whole days since you were last around. */
    int quiet(int now) { return Math.max(0, now - Math.max(seen, Math.max(reply, since))) / DAY; }
    /** Time to stop? last: the latest thing in the log. days: how long is unusual for this person. */
    boolean enough(int now, int last, int days) { return tried >= TRIES && now - Math.max(Math.min(last, now), Math.max(reply, since)) >= days * DAY; }
    /** How many messages there were today. */
    int count(int now) { return countDay == (now - Dates.mod(now, DAY)) / DAY ? counted : 0; }
    void counts(int now) { counted = count(now) + 1; countDay = (now - Dates.mod(now, DAY)) / DAY; }
    void leave() { off = true; told = false; follow = 0; }
    void sent(int now, int w, String text) { sent = now; tried++; Chat.Msg m = new Chat.Msg(); m.who = w; m.at = now; m.text = text; box.add(m); if (box.size() > 8) box.remove(0); }
    /** Sets up one more try for later: the same day if there's still some of it left, or else late the next morning. next: when the usual message comes again. */
    void again(int now, int w, int gap, int next) {
        follow = 0; int today = now - Dates.mod(now, DAY), at = Math.max(now + gap, today + 570); if (followed == today / DAY || quiet(now) >= 3) return;
        if (at > today + 1230) at = today + DAY + 690; if (at < next - 90) { follow = at; who = w; }
    }
    /** Is the follow-up that was set still wanted? Once a day at most, and never after you've been back. */
    boolean due(int now) { int f = follow; boolean ok = !off && f > 0 && now >= f - 1 && now - f <= 120 && seen < sent && reply < sent; if (f > 0 && now >= f - 1) { follow = 0; if (ok) followed = (now - Dates.mod(now, DAY)) / DAY; } return ok; }

    // ---------------------------------------------------------------- choosing words
    private static final class Topic { int weight; String[] lines; Topic(int w, String[] l) { weight = w; lines = l; } }
    private final List<Topic> pool = new ArrayList<Topic>(); private final Map<String, String> facts = new HashMap<String, String>();
    /** Starts a new message. */
    Friend about(Chat c) { pool.clear(); facts.clear(); facts.put("dear", c.dear()); facts.put("hi", c.you.isEmpty() ? "" : " " + c.you); return this; }
    /** A fact that lines can use as {key}. Lines that need one that's missing are left out. */
    void fact(String k, String v) { if (v != null && !v.isEmpty()) facts.put(k, v); }
    /** A subject to talk about when it fits. The higher the weight, the more likely it comes up. */
    void add(boolean fits, int weight, String... lines) { if (fits && lines.length > 0) pool.add(new Topic(weight, lines)); }
    void add(boolean fits, int weight, String[][] pairs) { String[] l = new String[pairs.length]; for (int i = 0; i < l.length; i++) l[i] = Chat.join(pairs[i]); add(fits, weight, l); }
    private String fill(String t) {
        int a; while ((a = t.indexOf('{')) >= 0) { int b = t.indexOf('}', a); String v = facts.get(t.substring(a + 1, b)); if (v == null) return null; if (a > 2 && ".!?".indexOf(t.charAt(a - 2)) >= 0 && t.charAt(a - 1) == ' ') v = Chat.up(v); t = t.substring(0, a) + v + t.substring(b + 1); }
        return t.isEmpty() ? null : Chat.up(t);
    }
    boolean any() { for (Topic t : pool) if (!fresh(t).isEmpty()) return true; return false; }
    /** One line, on a subject that suits, that hasn't been used lately. Null only when there's nothing to choose from. */
    String pick() {
        Random r = new Random(turn++ * 7919L + since); r.nextInt(); List<Topic> l = new ArrayList<Topic>(); int all = 0; Topic pick = null;
        for (Topic t : pool) if (!fresh(t).isEmpty()) { l.add(t); all += weight(t); }
        if (all > 0) { int n = r.nextInt(all); for (Topic t : l) { n -= weight(t); if (n < 0) { pick = t; break; } } }
        String line = null;
        if (pick != null) { List<String> f = fresh(pick); line = f.get(r.nextInt(f.size())); mark(topics, pick.lines[0].hashCode(), 7); }
        else { int old = Integer.MAX_VALUE; for (Topic t : pool) for (String x : t.lines) if (fill(x) != null) { int i = used.indexOf(x.hashCode()); if (i < old) { old = i; line = x; } } }     // everything's been said: the one from longest ago
        if (line == null) return null; mark(used, line.hashCode(), REMEMBER); return fill(line);
    }
    private int weight(Topic t) { return topics.contains(t.lines[0].hashCode()) ? Math.max(1, t.weight) : t.weight * 4; }       // not the same subject again and again
    private List<String> fresh(Topic t) { List<String> r = new ArrayList<String>(); for (String x : t.lines) if (!used.contains(x.hashCode())) { String y = fill(x); if (y != null && !repeats(y)) r.add(x); } return r; }
    /** What was said a moment ago, by the message that opened the chat. None of its sentences are said again. */
    String heard = "";
    private boolean repeats(String t) { if (!heard.isEmpty()) for (String x : t.split("(?<=[.!?]) ")) if (x.length() > 15 && heard.contains(x)) return true; return false; }
    private static void mark(List<Integer> l, int h, int most) { l.remove((Object) h); l.add(h); while (l.size() > most) l.remove(0); }

    private static final String[][] HELLO = {
        {"Morning{dear}!", "Good morning{dear}.", "Hey{hi}, good morning!", "Morning! Hope you slept okay.", "Hi{hi}!", "Hello, hello!", "Hey you."},
        {"Hey{hi}!", "Hi{hi}.", "Hope your day's going well{dear}.", "Afternoon{dear}!", "Hey, quick one.", "Hello, hello!", "Only me!"},
        {"Evening{dear}!", "Good evening{dear}.", "Hope today was kind to you{dear}.", "Hey{hi}.", "Hi{hi}!", "Only me!"},
        {"Hey{hi}.", "Hi{hi}, it's getting late, so I'll be quick.", "Late one tonight!", "Only me."}};
    /** These already say hello, or would sound odd after one. */
    private static final String GREETS = "(Happy|Merry|Good|New |Me again|Monday|Hi\\b|Hey|Hello|Psst|It's (Fri|been)|Long time|Haven't|Still|You made it|Did my|I know, I know|How did you sleep|It was so).*";
    /** 0 morning, 1 afternoon, 2 evening, 3 night. */
    static int part(int now) { int h = Dates.mod(now, DAY) / 60; return h >= 4 && h < 12 ? 0 : h >= 12 && h < 17 ? 1 : h >= 17 && h < 22 ? 2 : 3; }
    /** The whole text message. Friends don't say hello every time, and neither does this. */
    String text(int now) {
        String t = pick(); Random r = new Random(turn * 104729L + since); r.nextInt(); if (t == null || t.matches(GREETS) || r.nextInt(100) >= 38) return t;
        List<String> l = new ArrayList<String>(); String[] v = HELLO[part(now)]; boolean named = !facts.get("hi").isEmpty() && t.contains(facts.get("hi").trim());
        for (String h : v) if (!topics.contains(h.hashCode()) && !(named && h.contains("{"))) l.add(h); if (l.isEmpty()) return t;
        String h = l.get(r.nextInt(l.size())); mark(topics, h.hashCode(), 7); return fill(h) + " " + t;
    }
    /** A name from the log, the way you'd say it: "Eggs, scrambled, large" is "eggs". Null when it doesn't read well. */
    static String plain(String n, boolean low) {
        if (n == null) return null; int i = n.indexOf(','); if (i > 0) n = n.substring(0, i); i = n.indexOf('('); if (i > 0) n = n.substring(0, i); n = n.trim();
        if (n.length() < 3 || n.length() > 22 || !n.matches("[\\p{L}][\\p{L} '&.-]*")) return null; if (n.split(" ").length > 3) return null; return low ? n.toLowerCase(Locale.US) : n;
    }
    /** The one that comes up most, if it's there at least this often. */
    static String most(List<String> l, int least) { Map<String, Integer> c = new HashMap<String, Integer>(); String b = null; int n = least - 1; for (String x : l) if (x != null) { Integer q = c.get(x); int k = q == null ? 1 : q + 1; c.put(x, k); if (k > n) { n = k; b = x; } } return b; }

    // ---------------------------------------------------------------- what every coach can say
    /** When you haven't been around for a while. Never makes anyone feel guilty. */
    void missing(int now) {
        int q = quiet(now); fact("quiet", q + " days");
        add(q == 2, 14, "Haven't heard from you in a couple of days. Everything okay?", "It's been a bit quiet, so I'm just making sure you're alright.", "Busy couple of days? No need to explain, I only wanted to say hi.", "Thinking of you. Pop in whenever you've got a second{dear}.", "You've been quiet. Good quiet, I hope?");
        add(q == 3, 20, "Three days without you{dear}! Nothing to catch up on, just say hi when you can.", "Is life being a lot right now? It's fine if this has to wait.", "Still here, still on your side. One small thing today is plenty.", "If this week got away from you, join the club. We can start again from right now.", "No pressure at all. I just didn't want you to think I'd forgotten you.");
        add(q >= 4, 24, "It's been {quiet}. I'm not counting, okay, I'm counting a little. Hope you're well{dear}.", "I don't want to be the friend who texts too much. Just know the door's open.", "Whatever's keeping you busy, I hope it's something good. I'm around if you want me.", "If now isn't the time for this, that's completely fine. Look after yourself first.", "Still rooting for you, even from over here.");
    }
    /** The last message. where: how to turn the coach on again. */
    String goodbye(Chat c, String where) {
        about(c); fact("where", where);
        add(true, 1, "I'll stop texting for now, so I'm not one more thing on your list. Whenever you want company again, switch me back on in {where}. Take care{dear}.",
            "Looks like now isn't the time, and that's okay. I'm switching myself off. I'd love to hear from you one day: {where}. Be good to yourself{dear}.",
            "This is my last message for a while. You did nothing wrong, I just want to give you some space. You can switch me back on in {where} any time.",
            "I'm going to go quiet now{dear}. Everything you've logged is safe, and we can pick up right where we left off. I'm in {where} when you want me.",
            "I haven't heard from you in a while, so I'll leave you in peace. No hard feelings at all! Find me in {where} if you'd like me back.");
        return pick();
    }

    // ---------------------------------------------------------------- saved as one text
    String pack() {
        StringBuilder b = new StringBuilder("f1"); for (int v : new int[]{seen, reply, since, sent, tried, follow, who, followed, turn, was, off ? 1 : 0, told ? 1 : 0, closed, ketoRun, ketoMile, fastRun, fastMile, mile, countDay, counted}) b.append(' ').append(v);
        b.append('\n'); for (int v : used) b.append(v).append(' '); b.append('\n'); for (int v : topics) b.append(v).append(' ');
        for (Chat.Msg m : box) b.append('\n').append(m.who).append(' ').append(m.at).append(' ').append(m.text.replace('\n', ' ')); return b.toString();
    }
    static Friend unpack(String t) {
        Friend f = new Friend(); if (t == null || !t.startsWith("f1 ")) return f;
        try {
            String[] l = t.split("\n", -1), h = l[0].split(" "); int i = 1; f.seen = n(h[i++]); f.reply = n(h[i++]); f.since = n(h[i++]); f.sent = n(h[i++]); f.tried = n(h[i++]); f.follow = n(h[i++]); f.who = n(h[i++]); f.followed = n(h[i++]); f.turn = n(h[i++]); f.was = n(h[i++]); f.off = n(h[i++]) == 1; f.told = n(h[i++]) == 1; if (h.length > i + 5) { f.closed = n(h[i++]); f.ketoRun = n(h[i++]); f.ketoMile = n(h[i++]); f.fastRun = n(h[i++]); f.fastMile = n(h[i++]); f.mile = n(h[i++]); if (h.length > i + 1) { f.countDay = n(h[i++]); f.counted = n(h[i]); } }
            for (String x : l[1].trim().split(" ")) if (!x.isEmpty()) f.used.add(n(x)); for (String x : l[2].trim().split(" ")) if (!x.isEmpty()) f.topics.add(n(x));
            for (i = 3; i < l.length; i++) { String[] p = l[i].split(" ", 3); Chat.Msg m = new Chat.Msg(); m.who = n(p[0]); m.at = n(p[1]); m.text = p[2]; f.box.add(m); }
        } catch (RuntimeException e) { /* keeps what could be read */ } return f;
    }
    private static int n(String s) { return Integer.parseInt(s); }
}
