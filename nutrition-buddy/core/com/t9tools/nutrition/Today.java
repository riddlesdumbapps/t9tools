package com.t9tools.nutrition;

/** What the log says about today, so that every reply of the coach's fits it. All of them ask here instead of guessing. */
final class Today {
    final int h, goal, unlisted, protein, fasted; final long kcal, left; final double net, carbs;
    final boolean empty, past, full, low, late, fast, far, keto, over;

    Today(Data d, int now) {
        int t = (now - Dates.mod(now, 1440)) / 1440; h = Dates.mod(now, 1440) / 60; double[] s = d.sum(t); int miss = 0; for (Data.Entry e : d.on(t)) if (Double.isNaN(e.carbs)) miss++;
        goal = d.kcal; kcal = Math.round(s[0]); left = goal - kcal; unlisted = miss; keto = d.keto; net = d.net(t); carbs = d.ketoLimit - net; protein = (int) Math.max(0, Math.round(d.protein - s[1]));
        fasted = now - Window.at(d, now).from; fast = Coach.mid(d, now); far = fast && fasted >= 18 * 60;
        empty = d.on(t).isEmpty(); past = left <= 0; full = left <= goal * .1;      // full: close to the goal, or past it
        low = !empty && kcal < goal * .6 * Math.max(0, Math.min(1, (h - 6) / 16.0));      // light for this time of day
        late = empty && h < 4;      // just after midnight the log starts over, but the person hasn't
        over = keto && carbs < -.05;
    }
    String had() { return past ? "You've had " + Data.big(kcal) + " calories today, which covers your goal of " + Data.big(goal) : "You've had " + Data.big(kcal) + " of your " + Data.big(goal) + " calories today"; }
    /** Is there still a good amount of protein to go, late enough in the day to mention it? */
    boolean needsProtein() { return h >= 12 && protein >= 25 && !full; }
}
