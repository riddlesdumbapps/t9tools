package com.t9tools.nutrition;

import java.util.*;

/**
 * One small goal for a week. The buddy suggests one that fits what the last week looked like, always a step up from it and never a leap, and never one
 * about eating less or fasting longer. A goal that wasn't reached is simply over: nothing is said about it that could sting.
 */
final class Aim {
    static final int LOG = 1, ENOUGH = 2, PROTEIN = 3, FIBRE = 4, CARBS = 5, FAST = 6, WATER = 7, KINDS = 7;
    final int kind, need; Aim(int k, int n) { kind = k; need = Math.max(2, Math.min(7, n)); }
    private static int day(int now) { return (now - Dates.mod(now, 1440)) / 1440; }
    private static String days(int n) { return n == 1 ? "1 day" : n == 7 ? "every day" : n + " days"; }
    /** "Reach your protein on 4 days", the way it's shown and said. */
    static String title(Data d, int kind, int need) {
        String on = need == 7 ? " every day" : " on " + need + " days";
        switch (kind) { case LOG: return "Log your food" + on; case ENOUGH: return "Eat enough" + on; case PROTEIN: return "Reach your protein" + on; case FIBRE: return "Get " + fibre(d) + " g of fibre" + on; case CARBS: return "Stay under your carbs" + on; case FAST: return "Finish your fast" + on; default: return "Drink your water" + on; }
    }
    private static int fibre(Data d) { return d.keto ? 15 : 25; }
    static boolean fits(Data d, int kind) { return kind == PROTEIN ? d.protein > 0 : kind == CARBS ? d.keto : kind == FAST ? d.fasting : kind != WATER || d.water; }
    /** Did this day do it? Close counts. */
    static boolean met(Data d, int kind, int t) {
        switch (kind) { case LOG: return d.any(t); case ENOUGH: return d.sum(t)[0] >= d.kcal * .75; case PROTEIN: return d.any(t) && d.sum(t)[1] >= d.protein * .9; case FIBRE: return d.fiber(t) >= fibre(d) * .95; case CARBS: return d.any(t) && d.net(t) <= d.ketoLimit + .05; case FAST: return d.fastOn(t) >= d.fastLen() - 30; default: return d.water(t) >= d.glasses; }
    }
    /** On how many of these days, from a up to and not including b. */
    static int count(Data d, int kind, int a, int b) { int n = 0; for (int t = a; t < b; t++) if (met(d, kind, t)) n++; return n; }

    static boolean on(Data d) { return d.aim > 0 && fits(d, d.aim); }
    static boolean over(Data d, int today) { return on(d) && today >= d.aimFrom + 7; }
    static int done(Data d, int today) { return count(d, d.aim, d.aimFrom, Math.min(today + 1, d.aimFrom + 7)); }
    static String title(Data d) { return title(d, d.aim, d.aimNeed); }
    /** "2 of 4 days, with 3 to go" */
    static String how(Data d, int today) { int n = done(d, today), left = d.aimFrom + 7 - today; return n >= d.aimNeed ? "Done, on " + days(n) + "!" : n + " of " + d.aimNeed + " days" + (left > 0 ? ", " + (left == 1 ? "last day" : left + " days left") : ""); }
    static void set(Data d, Aim a, int today) { d.aim = a.kind; d.aimNeed = a.need; d.aimFrom = today; }

    /** What would help most, by the last seven days. skip: how many were turned down just now. */
    static Aim suggest(Data d, int now, int skip) {
        int t = day(now); History h = new History(d, now); List<Aim> l = new ArrayList<Aim>(); int logged = count(d, LOG, t - 7, t);
        if (logged < 5) l.add(new Aim(LOG, Math.max(3, logged + 1)));
        if (h.eatsLight()) l.add(new Aim(ENOUGH, Math.max(3, count(d, ENOUGH, t - 7, t) + 2)));
        if (d.keto && h.over >= 2) l.add(up(d, CARBS, t)); if (d.protein > 0 && h.shortOn >= 2) l.add(up(d, PROTEIN, t));
        if (d.water && count(d, WATER, t - 7, t) < 5) l.add(up(d, WATER, t)); if (h.fiber >= 0 && h.fiber < (d.keto ? 12 : 22)) l.add(up(d, FIBRE, t));
        if (d.fasting && d.fastLen() <= 960 && !h.eatsLight() && h.fasts >= 3 && h.fasted < h.fasts && h.fasted >= 2) l.add(up(d, FAST, t));
        if (d.protein > 0 && l.size() < 3 && !has(l, PROTEIN)) l.add(up(d, PROTEIN, t)); if (l.size() < 3 && !has(l, LOG)) l.add(new Aim(LOG, 7)); return l.get(Dates.mod(skip, l.size()));
    }
    private static boolean has(List<Aim> l, int k) { for (Aim a : l) if (a.kind == k) return true; return false; }
    private static Aim up(Data d, int kind, int t) { int n = count(d, kind, t - 7, t); return new Aim(kind, Math.max(3, Math.min(6, n + 1))); }
    /** Why this one, and how to start. */
    static String why(Data d, int kind) {
        switch (kind) {
            case LOG: return "The more days I can see, the better I can help. Even one meal counts."; case ENOUGH: return "Your days have been small lately, and your body needs more than that. One extra snack is a good start.";
            case PROTEIN: return "It keeps you full and looks after your muscles. " + (d.keto ? "Eggs, fish or chicken at every meal gets you most of the way." : "Something with protein at every meal gets you most of the way."); case FIBRE: return d.keto ? "Leafy greens, avocado and chia seeds do it for few carbs." : "Oats, beans, berries and vegetables all help. Add it slowly.";
            case CARBS: return "Pick the meal where they usually sneak in, and plan that one."; case FAST: return "Only if you feel well, and any day you stop early is fine."; default: return "Keep a glass where you can see it, and press 9 on the main screen each time.";
        }
    }
    /** For a message: a word about it, once it's going. Days are fine to mention, amounts aren't. */
    static void say(Data d, Friend f, int now) {
        int t = day(now); if (!on(d) || over(d, t) || t <= d.aimFrom) return; int n = done(d, t), left = d.aimFrom + 7 - t; boolean today = met(d, d.aim, t); f.fact("aim", FastNote.low(title(d))); f.fact("an1", n + " of " + d.aimNeed);
        f.add(n >= d.aimNeed, 14, "You already reached this week's goal{dear}. The rest of the week is a bonus!", "This week's goal is done, with days to spare. Well done{dear}!");
        f.add(n > 0 && n < d.aimNeed && today, 12, "Today counts for this week's goal. That's {an1} days now, well done{dear}!", "Another day towards your goal{dear}. {an1} so far.");
        f.add(n < d.aimNeed && !today && d.aimNeed - n <= left, 12, "Your small goal this week: {aim}. Today could be one of them.", "Remember this week's goal? You're at {an1} days, and today's still open.");
    }
}
