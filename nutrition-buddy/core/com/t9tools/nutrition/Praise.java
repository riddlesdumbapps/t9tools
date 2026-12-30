package com.t9tools.nutrition;

import java.util.*;

/**
 * Congratulations: a well done at the end of a day that went to plan, or nearly, and milestones for days in a row under the carb limit or
 * finishing the fast. Nothing is ever said about a run that ended or a day that didn't work out, and eating too little is never praised.
 */
final class Praise {
    static final int NONE = 0, PART = 1, CLOSE = 2, MET = 3;
    private static final int[] KETO = {5, 10, 14, 21, 30, 60, 90, 180, 270, 365}, FAST = {3, 5, 7, 10, 14, 21, 30, 60, 90, 180, 365};
    private static int day(int now) { return (now - Dates.mod(now, 1440)) / 1440; }
    /** How a day went against the goals. Too little food is never a goal met, and one that's only partly logged looks like that too. */
    static int grade(Data d, int t) {
        double[] s = d.sum(t); double k = s[0] / Math.max(1, d.kcal), p = d.protein > 0 ? s[1] / d.protein : 1, net = d.net(t); if (k < .8) return NONE;
        boolean low = !d.keto || net <= d.ketoLimit + .05, nearly = low || net <= d.ketoLimit * 1.25;
        if (k >= .9 && k <= 1.1 && p >= .9 && low) return MET; if (k <= 1.2 && p >= .75 && nearly) return CLOSE; return d.protein > 0 && p >= .9 || d.keto && low ? PART : NONE;
    }

    // ---------------------------------------------------------------- milestones
    /** Days in a row under the carb limit. Today only counts once the day is as good as over. */
    static int keto(Data d, int t, boolean tonight) { if (!d.keto || d.any(t) && d.net(t) > d.ketoLimit + .05) return 0; int n = 0, i = tonight && d.any(t) ? t : t - 1; while (n < 4000 && i >= d.ketoFrom && d.any(i) && d.net(i) <= d.ketoLimit + .05) { n++; i--; } return n; }
    /** Days in a row on which the fast was finished. done: today's just was, even though no meal is logged yet. */
    static int fasts(Data d, int t, boolean done) { if (!d.fasting) return 0; int n = 0, i = t; if (done || reached(d, t)) n++; i--; while (n < 4000 && reached(d, i)) { n++; i--; } return n; }
    private static boolean reached(Data d, int t) { return d.fastOn(t) >= d.fastLen() - 30; }
    /** Has it been very little food lately? Then a well done would be for the wrong thing. */
    private static boolean little(Data d, int now) { int n = 0; double s = 0; for (int i = 1; i <= 4; i++) { double k = d.sum(day(now) - i)[0]; if (k > 0) { n++; s += k; } } return n >= 2 && s / n < d.kcal * .6 || new History(d, now).eatsLight(); }
    private static int mile(int[] m, int n) { int r = 0; for (int x : m) if (x <= n) r = x; return n >= 730 ? n / 365 * 365 : r; }
    static String span(int n) { return n == 7 ? "a whole week" : n == 14 ? "two weeks" : n == 21 ? "three weeks" : n == 30 ? "a whole month" : n == 60 ? "two months" : n == 90 ? "three months" : n == 180 ? "half a year" : n == 270 ? "nine months" : n == 365 ? "a whole year" : n > 365 ? n / 365 + " years" : n + " days"; }
    /** The title of the one that was said last. */
    static String title(Friend f) { return Chat.up(span(Math.max(f.mile, 1))) + "!"; }
    /** A milestone that was just reached and not mentioned yet, or null. It's mentioned once. */
    static String milestone(Data d, Friend f, int now, boolean tonight, boolean done) {
        int t = day(now), k = keto(d, t, tonight), a = fasts(d, t, done); if (k == 0 && a == 0 || little(d, now)) return null;
        if (k > 0) { int from = (tonight && d.any(t) ? t : t - 1) - k + 1, m = mile(KETO, k); if (from != f.ketoRun) { f.ketoRun = from; f.ketoMile = 0; } if (m > f.ketoMile) { f.ketoMile = m; if (k - m <= 2) { f.mile = m; return keto(d, f, m); } } }
        if (a > 0) { int from = (done || reached(d, t) ? t : t - 1) - a + 1, m = mile(FAST, a); if (from != f.fastRun) { f.fastRun = from; f.fastMile = 0; } if (m > f.fastMile) { f.fastMile = m; if (a - m <= 2) { f.mile = m; return fast(d, f, m); } } }
        return null;
    }
    private static String keto(Data d, Friend f, int m) {
        f.about(d.chat); f.fact("n", span(m));
        f.add(m == 5, 1, "{n} in a row under your carb limit{dear}! You're most likely in ketosis now. That was the hard part, and you did it.", "Congratulations{dear}! {n} of keto in a row. Your body's probably running mostly on fat by now, and that's all your doing.", "{n} of keto, one after the other! The first stretch is the toughest, and it's behind you.");
        f.add(m > 5 && m < 30, 1, "{n} in a row under your carb limit{dear}! Congratulations, that takes real care.", "Guess who's kept it low-carb for {n} straight? You{dear}! I'm so proud of you.", "{n} of keto without a break. Take a second to enjoy that, you've earned it.", "Congratulations! {n} in a row. This is turning into your thing.");
        f.add(m == 30, 1, "{n} of keto{dear}! Every single day under your limit. Congratulations, that's huge.", "It's official: {n} on keto, day after day. Do something nice for yourself today{dear}.", "{n}! Do you remember day one? Look how far you've come{dear}. Congratulations!");
        f.add(m > 30, 1, "{n} of keto in a row{dear}! Congratulations. I don't know many people who could do that.", "{n} under your carb limit, day after day. That's something to celebrate{dear}!", "Wow, {n} of keto! You've made it part of your life. If you haven't had a check-up in a while, it's a nice time for one.");
        return f.pick();
    }
    private static String fast(Data d, Friend f, int m) {
        f.about(d.chat); f.fact("n", span(m)); boolean lng = d.fastLen() > 18 * 60;
        f.add(!lng, 1, "{n} in a row of reaching your fasting goal{dear}! Congratulations.", "You've finished your fast every day for {n}. Well done{dear}, that's a real rhythm.", "Congratulations! {n} of fasts, all finished, at your own pace.", "{n} of meeting your fasting goal. I'm proud of you{dear}. Eating well in between is part of it, too.", "Look at that, {n} straight of finishing what you started. Be proud{dear}!");
        f.add(lng, 1, "{n} in a row of reaching your fasting goal{dear}! Well done. If you ever want a shorter day, take one, it won't undo this.", "Congratulations, {n} of finished fasts. Please keep eating well in between, and rest when you need to.");
        return f.pick();
    }

    // ---------------------------------------------------------------- the end of the day
    /** What to say when the day is done, once, or null when there's nothing to congratulate. No amounts, because it's a notification. */
    static String evening(Data d, Friend f, int now) {
        int t = day(now), g = grade(d, t); if (f.closed == t) return null; String m = milestone(d, f, now, true, false); if (m == null && (g == NONE || little(d, now))) return null; f.closed = t;
        if (m != null) return m + (g == MET ? " And you met your food goals today, too." : g == CLOSE ? " And you came really close to your food goals today, too." : "");
        double[] s = d.sum(t); boolean low = d.keto && d.net(t) <= d.ketoLimit + .05, protein = d.protein > 0 && s[1] >= d.protein * .9; int yes = 1; while (yes < 400 && grade(d, t - yes) == MET) yes++; f.about(d.chat); f.fact("n", yes > 1 ? "" + yes : null);
        if (g == MET) {
            f.add(true, 3, "You met your food goals today{dear}. Congratulations! Put your feet up, you're done.", "That's a wrap, and what a day{dear}. Every goal met.", "Goals for today: done. I'm proud of you{dear}.", "Look at today's log{dear}. That's exactly what you set out to do. Well done!", "You did it! Today went just the way you planned it. Sleep well{dear}.", "Closing the book on today, and it's a good one. All your food goals, met.", "Today's goals are in the bag. Congratulations{dear}, and good night when you get there.", "You looked after yourself really well today. Goals met, day done.", "If I had a gold star, it'd be yours tonight{dear}. You hit your goals.", "Well done{dear}! You ate enough, you got your protein, and you landed right on your goals.");
            f.add(d.keto, 3, "Carbs low, protein up, goals met. That's a perfect keto day{dear}.", "You stayed under your carb limit and met your goals today. Congratulations{dear}!", "A full day of keto, done right. You can be really pleased with that.", "Another low-carb day finished, with every goal met. You make it look easy{dear}.");
            f.add(d.fasting, 2, "Good food, a good rhythm and goals met. That was a lovely day{dear}.", "You met your food goals inside your eating window. Nicely planned{dear}!"); f.add(yes > 1, 3, "That's {n} days in a row of meeting your food goals. Congratulations{dear}!", "Goals met again! {n} days running now. I'm cheering over here.");
        } else if (g == CLOSE) f.add(true, 1, "So close to your goals today{dear}, and close counts. Well done.", "You landed right beside your goals today. That's a good day in my book{dear}.", "Nearly spot on today! Be proud of that and rest up.", "Today was a near hit, and near hits add up. Nice work{dear}.", "Not perfect, and it doesn't need to be. You came really close today, congratulations.", "You did well today{dear}. A little off here or there makes no difference.", "That was a solid day. You were within a whisker of your goals.", "Good job today{dear}! You got nearly everything you were aiming for.");
        else { f.add(protein, 1, "You got your protein in today{dear}. Well done, that one takes effort.", "Protein goal, met! That's a good thing to end the day on.", "Today's win is your protein. Your muscles say good night, and thank you.", "You took care of your protein today{dear}. Well done, and rest well.", "Good job on the protein today. It keeps you strong, and you did that.", "Whatever else today was, your protein was right where you wanted it. Well done{dear}."); f.add(low, 1, "You stayed under your carb limit today. Congratulations{dear}, that's a win.", "Another low-carb day done. Well done{dear}, sleep tight.", "Carbs stayed low all day. That's the big one on keto, and you did it.", "You kept your carbs down from morning to night. Well done{dear}.", "Under your limit again today. Be pleased with that, and sleep well{dear}.", "Low-carb from start to finish today. Good job{dear}!"); if (!f.any()) return null; }      // one thing went well, and that has been said often enough lately
        return f.pick();
    }
    /** Yesterday, in the morning, when it was finished too late for the evening message. */
    static void morning(Data d, Friend f, int t) { int g = f.closed == t - 1 ? NONE : grade(d, t - 1); f.add(g == MET, 30, "I looked at yesterday, and you met your food goals. Congratulations{dear}! How are you starting today?", "Yesterday was spot on, all your goals met. Well done{dear}! What's for breakfast?"); f.add(g == CLOSE, 12, "You came really close to your goals yesterday. Nice work{dear}! What's for breakfast?"); }

    /** Is the end of the day message wanted? */
    static boolean on(Data d) { return d.coach && d.level > Plan.OFF && d.wrap != 2; }
    /** When it comes, in minutes after midnight: the time chosen, or a little later when something else is due around then. */
    static int at(Data d) {
        int t = d.wrapAt; for (int pass = 0; pass < 4; pass++) { for (int x : Plan.meals(d)) if (Math.abs(t - x) < 60) t = x + 60; if (d.fasting) { int x = Dates.mod(d.fastStart - 30, 1440); if (FastNote.open(d, x) && Math.abs(t - x) < 60) t = x + 60; } }
        return Math.min(t, 1435);
    }
}
