package com.t9tools.nutrition;

/**
 * Where someone is in their day: in the fasting window or the eating window they chose. The hours decide which one it is.
 * The log only adjusts it. Food early in a fast makes the stages count again from then, and food in the second half means the
 * fast finished early, which is fine. Someone who never logs a meal still gets the right window.
 */
final class Window {
    static final int MIN = 8 * 60, MAX = 22 * 60;
    boolean fasting, early, ate;      // early: they ate before the end. ate: something was logged since the eating window opened
    int start, end, next, from;       // this fast, when the next one starts, and what the stages count from

    static Window at(Data d, int now) {
        Window w = new Window(); int len = d.fastLen(); w.start = now - Dates.mod(now - d.fastStart, 1440); w.end = w.start + len; w.next = w.start + 1440; w.from = w.start;
        int last = d.lastMeal(now); w.early = last >= w.start && d.ateBetween(w.start + len / 2, Math.min(now, w.end - 1)); w.fasting = now < w.end && !w.early;
        if (w.fasting && last > w.start) w.from = last;
        w.ate = !w.fasting && (w.early || last >= w.end); return w;
    }

    /** {title, text} for food at this moment, worked out before it's added to the log. Null when there's nothing worth saying. */
    static String[] food(Data d, int at) {
        Window w = at(d, at); int run = at - w.from;
        if (w.fasting && at - w.start >= d.fastLen() / 2) return Fast.ended(run, false, d.looks);
        if (w.fasting) return at - w.start >= 60 && w.from == w.start ? new String[]{"That's okay", "Your stages count from now. Your eating window still opens at " + Reminder.clock(d.fastEnd) + "."} : null;
        if (w.ate || at - w.end > 360) return null;
        int last = d.lastMeal(at); return Fast.ended(w.end - Math.max(w.start, last), true, d.looks);
    }
}
