package com.t9tools.pocketbook;

import java.util.*;

/**
 * Reads what's been logged and offers something useful to say. Everything here is plain arithmetic on the user's own
 * entries: no judging, no advice on investing or borrowing, and nothing said twice in a row for the sake of it.
 */
final class Coach {
    static final int NOWHERE = 0, BUDGETS = 1, CATEGORY = 2, ENTRIES = 3, MONTHS = 4;
    static final class Tip {
        final String title, text; int go; Data.Cat cat;
        Tip(String t, String x) { title = t; text = x; }
        Tip to(int g, Data.Cat c) { go = g; cat = c; return this; }
    }
    /** Things that can usually wait a bit. Nobody should be told to spend less on rent or groceries. */
    private static final List<String> CAN_WAIT = Arrays.asList("eating out", "fun", "clothing", "gifts");
    private static final List<String> FIXED = Arrays.asList("rent or mortgage", "bills", "phone and internet");
    private static boolean in(List<String> l, Data.Cat c) { return l.contains(c.name.toLowerCase(Locale.US)); }
    private static boolean card(Data.Cat c) { return !c.income && !c.counts && c.name.toLowerCase(Locale.US).contains("card"); }
    private static boolean saving(Data.Cat c) { return !c.income && c.name.toLowerCase(Locale.US).contains("saving"); }
    private static String days(int n) { return n == 1 ? "1 day" : n + " days"; }
    private static String month(Data d, int m) { return d.monthStart == 1 ? App.MONTHS[m % 12] : "last month"; }

    /** The most useful things to know right now, best first. Always at least one. */
    static List<Tip> tips(Data d, int today) {
        List<Tip> r = new ArrayList<Tip>(); int m = d.month(today), a = d.first(m), len = d.first(m + 1) - a, at = today - a + 1, left = len - at + 1; double gone = at / (double) len;
        if (d.log.isEmpty()) { r.add(new Tip("Glad you're here", "Add what you spend as it happens, even roughly. After a week or so I'll have more useful things to say.")); return r; }
        long spent = d.spent(m), in = d.income(m), expect = d.planned(true), whole = d.whole(); long[] b = d.against(m); String next = Dates.md(d.first(m + 1));

        int tight = 0; for (int q = m - 1; q >= m - 3; q--) if (d.income(q) > 0 && d.spent(q) > d.income(q)) tight++;
        if (tight == 3) r.add(new Tip("Money's been tight", "More has gone out than come in for three months running. That's stressful, and it happens to a lot of people. A non-profit credit counsellor can look it over with you for free.").to(MONTHS, null));

        int last = d.log.get(d.log.size() - 1).day;
        if (today - last >= 4) r.add(new Tip("Welcome back", "The last thing you added was on " + Dates.nice(last, today) + ". If you've missed a few, rough amounts are fine."));

        if (b[1] > 0 && b[0] > b[1]) {
            Data.Cat w = null; for (Data.Cat c : d.cats) if (in(CAN_WAIT, c) && d.sum(m, c) > 0 && (w == null || d.sum(m, c) > d.sum(m, w))) w = c;
            r.add(new Tip("A bit over this month", "You're " + Data.neat(b[0] - b[1]) + " past what you planned, with " + days(left) + " to go. " + (w == null ? "Essentials come first. Anything that can wait until " + next + " will help." : w.name + " is the easiest place to ease off until " + next + ".")).to(BUDGETS, null));
        }
        for (Tip t : bills(d, today, m)) r.add(t);

        // one category at a time: over, running ahead, or well above normal
        Data.Cat ahead = null, over = null, more = null; double worst = 0; long most = 0, extra = 0;
        for (Data.Cat c : d.cats) {
            if (c.income || !c.counts) continue; long u = d.sum(m, c), usual = d.usual(c, m);
            if (c.budget > 0) { if (u > c.budget) { if (u - c.budget > most) { most = u - c.budget; over = c; } } else if (ahead(d, c, m, u, at, gone) && u / (double) c.budget - gone > worst) { worst = u / (double) c.budget - gone; ahead = c; } }
            else if (usual > 0 && !in(FIXED, c) && u > usual * 1.3 && u - usual >= 3000 && u - usual > extra) { extra = u - usual; more = c; }
        }
        if (ahead != null) { long u = d.sum(m, ahead); r.add(new Tip(ahead.name + " is going quickly", "You've used " + Data.neat(u) + " of " + Data.neat(ahead.budget) + " with " + days(left) + " to go. " + last(ahead, ahead.budget - u, left, next)).to(ENTRIES, ahead)); }
        if (over != null) { long usual = d.usual(over, m); r.add(new Tip(over.name + " went over", "It's " + Data.neat(most) + " past its budget. " + (usual > over.budget * 1.1 ? "You usually spend about " + Data.about(usual) + " here, so a bigger budget may be more realistic." : "One month doesn't undo anything. If it keeps happening, the budget may just be too small.")).to(CATEGORY, over)); }
        if (more != null) r.add(new Tip("More than usual", more.name + " is at " + Data.neat(d.sum(m, more)) + ". Most months it's about " + Data.about(d.usual(more, m)) + ". If you expected that, all good.").to(ENTRIES, more));

        if (expect > 0 && in == 0 && at >= 16) r.add(new Tip("Any income to add?", "You expect " + Data.neat(expect) + " this month and nothing is in yet. Once you add it, I can tell you what's left over."));
        if (expect > 0 && whole > expect) r.add(new Tip("Your plan is a little full", "Your budgets add up to " + Data.neat(whole - expect) + " more than you expect to bring in. Try trimming the one that matters least to you.").to(BUDGETS, null));
        else if (expect > 0 && whole > 0 && (expect - whole) * 20 > expect) r.add(new Tip(Data.neat(expect - whole) + " left to plan", "That's income without a budget yet. Money tends to stick around longer once you've decided what it's for, like savings or a card payment.").to(BUDGETS, null));

        if (whole == 0 && d.log.size() >= 8) {
            Data.Cat big = null; for (Data.Cat c : d.cats) if (!c.income && c.counts && !in(FIXED, c) && d.sum(m, c) > 0 && (big == null || d.sum(m, c) > d.sum(m, big))) big = c;
            if (big != null) { long usual = d.usual(big, m); r.add(new Tip("Ready for a first budget?", "Start with just one. " + big.name + " is " + (usual > 0 ? "usually about " + Data.about(usual) + " a month" : "at " + Data.neat(d.sum(m, big)) + " so far") + ", so pick an amount that feels doable.").to(CATEGORY, big)); }
        }
        // how last month went, for the first few days of a new one
        if (at <= 6 && d.spent(m - 1) > 0) {
            long s1 = d.spent(m - 1), i1 = d.income(m - 1); long[] b1 = d.against(m - 1); String n = month(d, m - 1);
            r.add(new Tip("How " + n + " went", "You spent " + Data.neat(s1) + (i1 > 0 ? " and brought in " + Data.neat(i1) : "") + ". " + (b1[1] > 0 && b1[0] <= b1[1] ? "That's " + Data.neat(b1[1] - b1[0]) + " under your budget. Well done." : i1 > s1 ? Data.neat(i1 - s1) + " was left over. Nice." : "It's a new month, so everything starts fresh.")).to(MONTHS, null));
        }
        // good news
        int first = d.month(d.log.get(0).day);
        if (at >= 5 && first < m) {
            long then = 0; int from = d.first(m - 1); for (Data.Entry e : d.in(m - 1, null)) if (e.day < from + at) { Data.Cat c = d.cat(e); if (!c.income && c.counts) then += e.cents; }
            if (then > 0 && spent * 10 <= then * 9 && then - spent >= 2000) r.add(new Tip("Spending less than last month", "By this point last month it was " + Data.neat(then) + ". Now it's " + Data.neat(spent) + ". Whatever you changed, it's showing.").to(MONTHS, null));
        }
        long put = 0; for (Data.Cat c : d.cats) if (saving(c)) put += d.sum(m, c);
        if (put > 0) r.add(new Tip(Data.neat(put) + " put aside", "That went into savings this month. Small, regular amounts add up."));
        if (b[1] > 0 && b[0] <= b[1] && ahead == null && over == null) r.add(new Tip("You're on track", Data.neat(b[1] - b[0]) + " left for " + days(left) + (left > 1 && (b[1] - b[0]) / left >= 200 ? ", or about " + Data.about((b[1] - b[0]) / left) + " a day." : ".")));
        if (r.isEmpty()) r.add(d.log.size() < 8 ? new Tip("Good start", "Keep adding things as they happen. The more I can see, the more useful I get.") : new Tip("All quiet", "Nothing needs your attention right now. " + (in > spent ? "You have " + Data.neat(in - spent) + " more in than out this month." : "Keep adding things as they happen.")));
        return r.size() > 5 ? r.subList(0, 5) : r;
    }
    /** How to make the rest last, or kinder words when there's next to nothing left. */
    private static String last(Data.Cat c, long rest, int left, String next) {
        boolean wait = in(CAN_WAIT, c); if (rest / left >= (wait ? 150 : 400)) return "About " + Data.about(rest / left) + " a day would make it last.";
        return wait ? "That's most of it, so this may be a good one to pause until " + next + "." : "If you need more, that's okay. Budgets can change when life does.";
    }
    /** More of a budget is used than the calendar explains. Bills that come once a month are left out. */
    private static boolean ahead(Data d, Data.Cat c, int m, long used, int at, double gone) {
        return c.budget > 0 && !in(FIXED, c) && c.counts && at >= 4 && gone < .85 && used <= c.budget && used >= c.budget / 2 && used / (double) c.budget > gone + .2 && d.in(m, c).size() >= 2;
    }
    /** Something that came at about the same time, for about the same amount, in each of the last two months. */
    static List<Tip> bills(Data d, int today, int m) {
        List<Tip> r = new ArrayList<Tip>();
        for (Data.Cat c : d.cats) if (!c.income && !saving(c)) for (int q = m; q <= m + 1; q++) {
            List<Data.Entry> a = d.in(q - 1, c), b = d.in(q - 2, c); if (a.isEmpty() || b.isEmpty() || a.size() > 2 || b.size() > 2) continue;
            Data.Entry x = null, y = null; for (Data.Entry e : a) for (Data.Entry f : b) if ((in(FIXED, c) || card(c) ? near(e.cents, f.cents) : Math.abs(e.cents - f.cents) * 50 <= e.cents) && Math.abs(e.day - d.first(q - 1) - (f.day - d.first(q - 2))) <= 4) { x = e; y = f; }
            if (x == null) continue; boolean paid = false; for (Data.Entry e : d.in(q, c)) if (near(e.cents, x.cents)) paid = true;
            int due = Math.min(d.first(q + 1) - 1, d.first(q) + x.day - d.first(q - 1)); if (paid || due - today > 7 || today - due > 7) continue;
            String amount = x.cents == y.cents ? Data.neat(x.cents) : "about " + Data.about(x.cents);
            if (due < today) r.add(new Tip(c.name + ": did it go through?", "It's usually around " + Dates.md(due) + ", for " + amount + ". If it's paid, add it so your month stays right."));
            else r.add(new Tip(c.name + " is coming up", "It was " + amount + " in each of the last two months, usually around " + (due == today ? "today" : Dates.md(due)) + ". Worth keeping that much aside."));
            break;
        }
        return r.size() > 2 ? r.subList(0, 2) : r;
    }
    private static boolean near(long a, long b) { return Math.abs(a - b) * 100 <= Math.max(a, b) * 15; }

    /** Something to say right after an entry is added, or null most of the time. The entry is already in the log. */
    static Tip after(Data d, Data.Entry e, int today) {
        Data.Cat c = d.cat(e); int m = d.month(today); if (d.month(e.day) != m) return null;
        long spent = d.spent(m), in = d.income(m), sum = d.sum(m, c), was = sum - e.cents; int at = today - d.first(m) + 1, len = d.first(m + 1) - d.first(m);
        if (d.log.size() == 1) return new Tip("That's your first one", "Nice start. Little ones count too, like a coffee or parking. They're the ones people forget.");
        if (c.income) return in >= spent ? new Tip(Data.neat(e.cents) + " in", "That puts you " + Data.neat(in - spent) + " ahead this month. If some of it is for savings or a bill, setting it aside first makes it easier.")
                : new Tip(Data.neat(e.cents) + " in", "That helps. You're " + Data.neat(spent - in) + " more out than in so far this month.");
        if (saving(c)) return new Tip("Well done", "That's " + Data.neat(sum) + " put aside this month. Future you will be glad.");
        if (card(c)) { int n = 0; for (Data.Entry x : d.log) if (x.cat.equalsIgnoreCase(c.name)) n++;
            return n == 1 ? new Tip("Card payment logged", "It isn't counted as spending, because what you bought with the card already is. This way nothing counts twice.") : new Tip("Card payment logged", "That's " + Data.neat(sum) + " toward your card this month. Every payment brings it down."); }
        // far above what this category normally looks like: planned, or a slipped finger
        long t = 0; int n = 0; for (Data.Entry x : d.log) if (x != e && x.cat.equalsIgnoreCase(c.name)) { t += x.cents; n++; }
        if (n >= 5 && e.cents >= 5000 && e.cents > t / n * 4) return new Tip("That's a bigger one", c.name + " is usually about " + Data.about(t / n) + " at a time, and this was " + Data.neat(e.cents) + ". If that's right, no problem. If not, press OK on it to fix it.");
        if (ahead(d, c, m, sum, at, at / (double) len) && !ahead(d, c, m, was, at, at / (double) len)) { int left = len - at + 1; return new Tip(c.name + " is going quickly", Data.neat(c.budget - sum) + " left for " + days(left) + ". " + last(c, c.budget - sum, left, Dates.md(d.first(m + 1)))); }
        int run = streak(d, today); boolean firstToday = d.on(e.day).size() == 1;
        if (e.day == today && firstToday && (run == 7 || run == 14 || run > 0 && run % 30 == 0)) return new Tip(run + " days in a row", "You've added something every day. That habit is what makes the rest of this work.");
        return null;
    }
    static final String[] SMALL = {
        "Pick just one bill and look at what's due and when. Only that one. Knowing beats guessing.",
        "Write down everything you spend for the next three days. Don't change anything, just look.",
        "Is there a subscription you forgot about? Cancelling one is a small win that repeats every month.",
        "If a bill is going to be late, call them before it's due. Many companies will give you more time if you ask.",
        "Choose one thing that can wait until next week. If you still want it then, that's fine.",
        "Set a little aside on payday, before anything else, even five dollars. The habit matters more than the amount.",
        "Look at what's in the kitchen before the next grocery trip. There's often a meal or two already there."};
    static int streak(Data d, int today) { int n = 0; while (d.any(today - n)) n++; return n; }
}
