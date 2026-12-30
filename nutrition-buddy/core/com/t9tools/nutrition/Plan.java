package com.t9tools.nutrition;

import java.util.*;

/**
 * When Nutrition Buddy writes. There's one plan for everything: food, fasting, keto and water share it, and turning one of those on changes what the messages
 * are about, not how many there are. Every message counts towards the day's limit, also a second try, and someone who's gone quiet gets one a day at most.
 */
final class Plan {
    static final int OFF = 0, QUIET = 1, NORMAL = 2, CHATTY = 3;
    static final String[] LEVEL = {"Off", "Quiet", "Normal", "Chatty"};
    /** The most in one day. */
    static final int[] CAP = {0, 1, 4, 5};
    static final int MEAL = 0, NUDGE = 1, WRAP = 2, RECAP = 3, FAST = 4;
    static final class Event { final int at, kind; FastNote.Event fast; Event(int a, int k) { at = a; kind = k; }
        String what() { return kind == MEAL ? new String[]{"breakfast check-in", "lunch check-in", "dinner check-in"}[Reminder.part(Dates.mod(at, 1440))] : kind == NUDGE ? "how your day's going" : kind == WRAP ? "a well done, if you met your goals" : kind == RECAP ? "your week" : FastNote.WHAT[fast.kind]; } }
    static final int[] USUAL = {540, 780, 1140};

    /** The times for the meal check-ins: the ones chosen, or the usual ones. During a fasting routine its own two messages do that job. */
    static int[] meals(Data d) {
        int[] t = d.times.length > 0 ? d.times : d.fasting ? new int[0] : USUAL; if (d.level == OFF) return new int[0];
        return d.level == QUIET && t.length > 1 ? new int[]{t[t.length - 1]} : t;
    }
    /** A look at how the day's going: 4 pm, or the middle of the eating window with Chatty. */
    private static int nudge(Data d) { if (!d.fasting) return 960; if (d.level == NORMAL) return -1; int eat = 1440 - d.fastLen(); return eat < 300 ? -1 : Dates.mod(d.fastEnd + (eat / 2 + 7) / 15 * 15, 1440); }
    /** Late afternoon, and out of the way of the message that the eating window closes. */
    private static int recap(Data d) { int c = Dates.mod(d.fastStart - 30, 1440); return d.fasting && Math.abs(1050 - c) < 60 ? c - 90 : 1050; }
    private static boolean room(List<Event> l, int at, int gap) { for (Event e : l) if (Math.abs(e.at - at) < gap) return false; return true; }

    /** Everything from today on, for the next day or two. */
    static List<Event> all(Data d, int now) {
        List<Event> l = new ArrayList<Event>(); if (d.level == OFF) return l; int today = now - Dates.mod(now, 1440); boolean quiet = d.level == QUIET;
        for (int i = -1; i < 3; i++) if (d.coach && d.recap >= 0 && Dates.dow(today / 1440 + i) == d.recap && FastNote.open(d, recap(d))) l.add(new Event(today + i * 1440 + recap(d), RECAP));
        for (FastNote.Event e : FastNote.plan(d, now)) { if (quiet && taken(l, e.at) || !room(l, e.at, 45)) continue; Event x = new Event(e.at, FAST); x.fast = e; l.add(x); }
        for (int i = -1; i < 3; i++) { int t = today + i * 1440;
            for (int m : meals(d)) if (!(quiet && taken(l, t + m)) && room(l, t + m, d.times.length > 0 ? 45 : 90) && (d.times.length > 0 || FastNote.open(d, m)) && (d.level == CHATTY || !Coach.mid(d, t + m))) l.add(new Event(t + m, MEAL));
            if (quiet) continue; int n = nudge(d); if (d.coach && n >= 0 && FastNote.open(d, n) && room(l, t + n, 90)) l.add(new Event(t + n, NUDGE));
            if (Praise.on(d)) l.add(new Event(t + Praise.at(d), WRAP)); }
        Collections.sort(l, new Comparator<Event>() { @Override public int compare(Event a, Event b) { return a.at != b.at ? a.at - b.at : a.kind - b.kind; } });
        List<Event> r = new ArrayList<Event>();      // unusual hours can push two together: the one that matters more stays
        for (Event e : l) { Event last = r.isEmpty() ? null : r.get(r.size() - 1); if (last == null || e.at - last.at >= 45) r.add(e); else if (RANK[e.kind] > RANK[last.kind]) r.set(r.size() - 1, e); } return r;
    }
    private static final int[] RANK = {2, 1, 3, 4, 5};
    private static boolean taken(List<Event> l, int at) { for (Event e : l) if (e.at / 1440 == at / 1440) return true; return false; }
    static Event next(Data d, int now) { for (Event e : all(d, now)) if (e.at > now) return e; return null; }
    /** The one that was due, or null if things have changed since it was set up. */
    static Event due(Data d, int at, int now) { if (now - at > 60 || now < at - 1) return null; for (Event e : all(d, now)) if (e.at == at) return e; return null; }
    /** How many more there can be today. */
    static int left(Data d, Friend f, int now) { return (f.quiet(now) >= 2 ? Math.min(1, CAP[d.level]) : CAP[d.level]) - f.count(now); }

    /** What the setting means, for the screen that changes it. */
    static String about(Data d) {
        switch (d.level) { case OFF: return "No notifications. You can still text your buddy any time with the 0 key."; case QUIET: return "One message a day at most, at the most useful moment.";
            case NORMAL: return "Usually two or three a day, and never more than four. They skip anything you've already done."; default: return "Up to five a day" + (d.fasting ? ", with news and encouragement during your fast too." : ", for more company along the way."); }
    }
}
