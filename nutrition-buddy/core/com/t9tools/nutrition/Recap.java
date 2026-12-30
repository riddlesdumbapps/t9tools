package com.t9tools.nutrition;

import java.util.*;

/** The look back once a week: what went well, and one thing to try. The notification has no amounts in it. The numbers are in the chat that it opens. */
final class Recap {
    private static int day(int now) { return (now - Dates.mod(now, 1440)) / 1440; }
    private static String of(int n, int all) { return n >= all ? "every day" : n + " of " + all + " days"; }
    /** What went best in the last seven days, as something to say. Null when hardly anything was logged. */
    private static String good(Data d, History h, int t) {
        if (d.aim > 0 && Aim.on(d) && Aim.done(d, t) >= d.aimNeed && t - d.aimFrom <= 8) return "You reached your goal: " + FastNote.low(Aim.title(d)) + ". Well done" + d.chat.dear() + "!";
        List<String> l = new ArrayList<String>(); int p = d.protein > 0 ? Aim.count(d, Aim.PROTEIN, t - 7, t) : 0, w = d.water ? Aim.count(d, Aim.WATER, t - 7, t) : 0;
        if (d.keto && h.kept >= 3 && h.kept - h.over >= 4) l.add("You stayed under your carb limit on " + of(h.kept - h.over, 7) + ".");
        if (p >= 4) l.add("You reached your protein on " + of(p, 7) + "."); if (d.fasting && h.fasts >= 3 && h.fasted >= 3 && !h.eatsLight()) l.add("You finished " + h.fasted + " of your " + h.fasts + " fasts."); if (w >= 4) l.add("You drank your water on " + of(w, 7) + "."); if (h.kept >= 5) l.add("You logged your food on " + of(h.kept, 7) + ".");
        if (l.isEmpty()) return h.kept >= 2 ? "You logged " + h.kept + " days, and that's a start to build on." : null; return l.get(0) + (l.size() > 1 ? " " + l.get(1) : "");
    }
    /** What helps most, and every third week the next best, so that it isn't always the same. */
    static int week(int t) { return Dates.mod(t / 7, 3) == 2 ? 1 : 0; }
    static String note(Data d, Friend f, int now) {
        int t = day(now); History h = new History(d, now); String g = good(d, h, t); f.about(d.chat); f.fact("g", g); Aim a = Aim.suggest(d, now, week(t)); f.fact("a", FastNote.low(Aim.title(d, a.kind, a.need)));
        if (Aim.on(d) && !Aim.over(d, t)) { f.fact("aim", FastNote.low(Aim.title(d))); f.add(g != null, 1, "Your week in short{dear}: {g} And you still have your goal going: {aim}.", "Time to look back at your week{dear}. {g} Your small goal carries on: {aim}."); f.add(g == null, 1, "A quiet week in the log, and that's fine. Your small goal is still there if you like: {aim}."); return f.pick(); }
        f.add(g != null, 1, "Your week in short{dear}: {g} For next week, how about this: {a}?", "Time to look back at your week{dear}. {g} One small thing for the next one: {a}. Shall we?", "That's another week{dear}! {g} Want to try this next? {a}. Tell me what you think.");
        f.add(g == null, 1, "A quiet week in the log, and that's fine. Shall we pick one small thing for the next one?", "New week coming up{dear}. No catching up needed, just one small goal if you feel like it."); return f.pick();
    }
    /** The same week with its numbers, for the chat. */
    static String numbers(Data d, int now) {
        int t = day(now); History h = new History(d, now); if (h.whole < 2) return "There aren't enough full days in the log to add up your week yet. That's okay, the next one starts now."; StringBuilder b = new StringBuilder("On your " + h.whole + " full days you averaged " + Data.big(h.kcal) + " calories" + (d.protein > 0 ? " and " + Data.big(h.protein) + " g of protein" : "") + (d.keto ? ", with " + Keto.g(h.net) + " of net carbs" : "") + ". ");
        if (d.fasting && h.fasts > 0) b.append("Your fasts were about ").append(Fast.span(h.fastAvg)).append(" long. "); double[] w = Report.weights(d, t - 7, t + 1); if (d.link && w != null && Math.abs(w[1] - w[0]) >= .1) b.append("Your weight went from ").append(Need.weight(d, w[0])).append(" to ").append(Need.weight(d, w[1])).append(". A few days up or down is mostly water. "); return b.toString().trim();
    }
}
