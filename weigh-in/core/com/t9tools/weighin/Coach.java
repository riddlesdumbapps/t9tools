package com.t9tools.weighin;

import java.util.*;

/** Picks one thing worth saying after a weigh-in. Safety first, then wins, then the ordinary days. */
final class Coach {
    static final int GOOD = 0, INFO = 1, CARE = 2;
    static final class Msg {
        final int tone; final String title, body;
        Msg(int tone, String title, String body) { this.tone = tone; this.title = title; this.body = body; }
    }

    private final Store s; private final Stats st; private final int day, today; private final double w;
    /** Stats from before this weigh-in was added. */
    private final Stats was;
    private boolean tooFast;

    private Coach(Store s, Stats was, Stats st, int day) {
        this.s = s; this.was = was; this.st = st; this.day = day; this.today = st.today; this.w = s.kg.get(day);
    }

    static Msg respond(Store s, Stats was, Stats now, int day) {
        Coach c = new Coach(s, was, now, day);
        if (day != now.lastDay()) return new Msg(INFO, "Filled in", s.fmtU(c.w) + " is saved for "
                + Dates.nice(day, now.today) + ". Every filled gap makes your trend and forecast better.");
        Msg m = c.main();
        String e = c.etaNews();
        return e == null ? m : new Msg(m.tone, m.title, m.body + "\n\n" + e);
    }

    /** True (and remembered) when this topic has not come up for `gap` days. */
    private boolean due(String topic, int gap) {
        Integer at = s.memo.get(topic + ".at");
        if (at != null && at != today && today - at < gap && today >= at) return false;
        s.memo.put(topic + ".at", today);
        return true;
    }
    private String pick(String... v) {
        Integer i = s.memo.get("var");
        int k = i == null ? 0 : i + 1;
        s.memo.put("var", k % 5040);
        return v[k % v.length];
    }
    private String perWeek() { return s.fmtU(Math.abs(st.weekly())) + " a week"; }

    private Msg main() {
        double bmi = s.bmi(st.n < 3 ? w : st.now());
        boolean under = s.heightCm > 0 && Stats.cat(bmi) == 0;
        boolean losing = st.pace.clear && st.pace.perDay < 0;
        boolean cheer = !under && !(s.goalKg > 0 && st.dir() < 0 && st.lowGoal());

        if (st.n == 1) return new Msg(INFO, "Day one",
                "First weigh-in saved: " + s.fmtU(w) + ". Weigh in at the same time each day, ideally in the morning. "
                + "I need 5 weigh-ins over 10 days before I can forecast anything.");

        // --- Concern ---
        if (under && (losing || s.goalKg <= 0 || st.dir() < 0) && due("under", 4))
            return new Msg(CARE, "Checking in", "Your BMI is about " + Store.one(bmi) + ", which is under the healthy range"
                    + (losing ? ", and your weight is still dropping" : "")
                    + ". Please don't aim lower. This is worth talking over with a doctor.");
        double fast = Math.max(0.9, st.now() * 0.01);
        tooFast = losing && st.pace.span >= 13 && -st.weekly() > fast;
        if (tooFast && due("fast", 5))
            return new Msg(CARE, "That's quick", "You're losing about " + perWeek()
                    + ". One to two pounds (0.5 to 1 kg) a week is the usual advice, since faster loss can cost muscle and is harder to keep off. "
                    + "Consider eating a bit more. If you aren't trying to lose this fast, see a doctor.");

        // --- A single odd reading ---
        double expect = was.n == 0 ? w : was.now() + (was.pace.clear ? was.pace.perDay * Math.min(14, day - was.lastDay()) : 0);
        double off = w - expect, odd = Math.max(2.5 * was.noise, was.now() * 0.012);
        int gap = was.n == 0 ? 0 : day - was.lastDay();
        if (was.n >= 5 && gap >= 0 && gap <= 7 && Math.abs(off) > odd && due("jump", 2))
            return off > 0
                ? new Msg(INFO, "Up today", "That's " + s.fmtU(off) + " above your trend. A jump this size overnight is mostly water: salt, a big meal, "
                    + "a hard workout or poor sleep. Your trend is " + s.fmtU(st.now()) + ". Carry on as normal.")
                : new Msg(INFO, "Down today", "That's " + s.fmtU(-off) + " under your trend. A drop this size is mostly water, so don't be surprised if some comes back. "
                    + "Your trend is " + s.fmtU(st.now()) + ".");

        // --- Wins ---
        boolean solid = st.pace.ok;
        if (cheer && solid && s.goalKg > 0) {
            if (st.status == Stats.REACHED && !st.maintaining()) {
                if (!s.memo.containsKey("goal.hit")) {
                    s.memo.put("goal.hit", today);
                    return new Msg(GOOD, "You made it!", "Your trend has reached " + s.fmtU(s.goalKg) + ". Not a lucky day on the scale: the real thing. "
                            + "Congratulations! Keep weighing in and I'll help you hold it.");
                }
            } else if (!st.maintaining() && !tooFast) {
                int hit = 0;
                for (int p = 75; p >= 25; p -= 25)
                    if (st.progress * 100 >= p) { if (!s.memo.containsKey("pct" + p)) { if (hit == 0) hit = p; s.memo.put("pct" + p, today); } else break; }
                if (hit > 0) return new Msg(GOOD, hit == 50 ? "Halfway there!" : hit + "% of the way!",
                        s.fmtU(Math.abs(st.now() - (s.startKg > 0 ? s.startKg : st.kg[0]))) + " done, " + s.fmtU(st.toGo()) + " to go. "
                        + (hit == 75 ? "The last stretch is often the slowest. You know what works now, so keep doing it." : "What you're doing is working. Keep it going."));
                double step = s.lb ? 5 * Store.LB : 2.5;
                int k = (int) (Math.abs(st.now() - (s.startKg > 0 ? s.startKg : st.kg[0])) / step);
                Integer kk = s.memo.get("lost.k");
                if (st.progress > 0 && k > (kk == null ? 0 : kk)) {
                    s.memo.put("lost.k", k);
                    return new Msg(GOOD, "Milestone!", "Your trend is " + s.fmtU(k * step) + (st.dir() < 0 ? " down" : " up")
                            + " from where you started. That's real, steady progress. Well done!");
                }
            }
        }
        // Never cheer a crash diet on, even between warnings.
        if (tooFast) return new Msg(INFO, "Saved", "Your trend is " + s.fmtU(st.now()) + ", dropping about " + perWeek() + ". "
                + pick("That's still quicker than advised. Eating enough matters.", "Easing off a little will make it easier to keep off.",
                       "If you feel tired, dizzy or unwell, talk to a doctor."));
        int streak = st.streak();
        if (cheer && (streak == 7 || streak == 14 || streak == 30 || streak == 50 || streak % 100 == 0 && streak > 0 || streak == 365))
            if (due("streak", 2)) return new Msg(GOOD, streak + " days in a row!",
                    "Showing up daily is the habit that makes the rest easier, and it keeps your forecast sharp. Nice work.");
        if (gap > 4) return new Msg(INFO, "Welcome back", "It's been " + gap + " days. No harm done, today counts. "
                + (Math.abs(w - was.now()) < 0.7 ? "You're right about where you left off." : "You're " + s.fmtU(Math.abs(w - was.now()))
                + (w > was.now() ? " above" : " below") + " your last trend. A few daily weigh-ins will show what's real."));

        if (!solid) {
            int need = Math.max(5 - st.pace.n, 0), days = Math.max(10 - st.pace.span, 0);
            String until = need > 0 ? need + " more weigh-in" + (need == 1 ? "" : "s") + (days > 0 ? " over " + days + " days" : "")
                    : "About " + days + " more day" + (days == 1 ? "" : "s");
            return new Msg(INFO, "Saved", pick("Too early to read much into the numbers. ", "Good start. Early swings are mostly water. ",
                    "Another one logged. ") + until + " until your first forecast.");
        }

        // --- The overall direction ---
        double d = w - was.last();
        String trend = "Your trend is " + s.fmtU(st.now()) + ". ";
        if (s.goalKg <= 0 || st.maintaining() || st.status == Stats.REACHED) {
            if (st.status == Stats.AWAY)
                return new Msg(CARE, "Drifting a little", "Your trend is " + s.fmtU(Math.abs(st.now() - s.goalKg)) + (st.now() > s.goalKg ? " above" : " below")
                        + " the weight you want to hold. Small corrections now beat big ones later.");
            if (st.status == Stats.REACHED)
                return new Msg(GOOD, "Holding strong", trend + pick("Maintaining is a skill of its own, and you're doing it.", "Right where you want to be.", "Steady as she goes."));
            return new Msg(INFO, "Saved", trend + (st.pace.clear ? "You're " + (losing ? "losing" : "gaining") + " about " + perWeek() + "."
                    : "You're holding steady.") + (s.goalKg <= 0 && cheer ? " Set a goal and I can forecast when you'll get there." : ""));
        }
        if (!cheer) return new Msg(INFO, "Saved", trend + "Your goal is under the healthy BMI range for your height, so I won't cheer you toward it or forecast it. "
                + "A doctor can help you pick a safer one.");
        boolean goodDay = d * st.dir() > 0.05, badDay = d * st.dir() < -0.05;
        switch (st.status) {
            case Stats.AWAY:
                if (due("away", 4)) return new Msg(CARE, "Heads up", "Over the last few weeks you've been " + (losing ? "losing" : "gaining") + " about "
                        + perWeek() + ", away from your goal. It happens. Pick one small thing to change this week, like "
                        + (st.dir() < 0 ? new String[]{"evening snacks", "sugary drinks", "a daily walk"}[today / 4 % 3] : new String[]{"an extra snack", "a bigger breakfast", "a glass of milk with meals"}[today / 4 % 3]) + ".");
                return goodDay ? new Msg(GOOD, "Right direction", "Today moved the right way. String a few of these together and the trend will turn.")
                        : new Msg(INFO, "Saved", trend + pick("One day at a time. Tomorrow is a fresh weigh-in.", "Logging on the tough days takes grit. Good on you."));
            case Stats.STEADY:
                if (st.pace.span >= 20 && due("plateau", 7)) return new Msg(INFO, "Holding steady", "Your trend hasn't really moved in about "
                        + st.pace.span / 7 + " weeks. Plateaus are normal" + (st.progress < 0.05 ? ". " : ": a " + (st.dir() < 0 ? "lighter" : "heavier")
                        + " body needs a different amount of food. ") + "If you want it moving again, a small change is enough.");
                return new Msg(INFO, "Saved", trend + pick("It's holding steady for now.", "No clear move up or down lately. Consistency will show itself.",
                        "Flat stretches are part of it. Keep going."));
            default:
                if (badDay) return new Msg(INFO, "Still on track", s.fmtU(Math.abs(d)) + (d > 0 ? " up" : " down") + " since last time, but "
                        + pick("your trend is still heading the right way at about " + perWeek() + ".",
                               "one day doesn't undo weeks of work. Your trend is " + s.fmtU(st.now()) + ".",
                               "ups and downs are normal from day to day. Stay the course."));
                if (goodDay && bestYet()) return new Msg(GOOD, st.dir() < 0 ? "New low!" : "New high!",
                        s.fmtU(w) + pick(" is your best yet. Keep it up!", " is a number you haven't seen since you started logging. Great work!", ". Your effort is showing."));
                return new Msg(GOOD, pick("Nice work", "On track", "Looking good", "Keep going"), trend
                        + pick("You're moving about " + perWeek() + " in the right direction.", "Only " + s.fmtU(st.toGo()) + " to go.",
                               "Slow and steady is what lasts.", "You're " + Math.round(st.progress * 100) + "% of the way to your goal."));
        }
    }
    // ---------------------------------------------------------------- for the chat
    /** "How am I doing?" The same safety rules as after a weigh-in: never cheers on a goal or a pace that's too low or too fast. */
    static String sofar(Store s, Stats st, String dear) {
        if (st.n == 0) return "There's nothing to go on yet. Log your first weigh-in and I'll start keeping track with you.";
        String trend = "Your trend is " + s.fmtU(st.now()) + ". ", week = s.fmtU(Math.abs(st.weekly())) + " a week"; boolean losing = st.pace.clear && st.pace.perDay < 0;
        if (s.heightCm > 0 && Stats.cat(s.bmi(st.n < 3 ? st.last() : st.now())) == 0) return trend + "That's under the healthy range for your height" + (losing ? ", and it's still dropping" : "") + ". Please don't aim lower. I'd feel better if you talked it over with a doctor.";
        if (losing && st.pace.span >= 13 && -st.weekly() > Math.max(0.9, st.now() * 0.01)) return trend + "It's dropping about " + week + ", which is quicker than usually advised. Eating enough matters. If you aren't trying to lose this fast, or you feel unwell, please see a doctor.";
        if (st.status == Stats.LOW_GOAL || s.goalKg > 0 && st.dir() < 0 && st.lowGoal()) return trend + "Your goal is under the healthy range for your height, so I won't push you toward it. A doctor can help you pick a safer one.";
        if (st.today - st.lastDay() > 14) return "It's been a while since your last weigh-in, so I can't say much yet. A few fresh ones and I'll have a proper answer.";
        if (!st.pace.ok) return trend + "I need a few more weigh-ins before I can say where it's heading. Early ups and downs are mostly water.";
        if (s.goalKg <= 0) return trend + (st.pace.clear ? "You're " + (losing ? "losing" : "gaining") + " about " + week + "." : "You're holding steady.") + " You're also checking in with yourself, and that counts for a lot.";
        switch (st.status) {
            case Stats.REACHED: return trend + "That's your goal" + dear + ", and you're holding it. Not many people manage that. Be proud.";
            case Stats.ON_TRACK: return trend + "You're moving about " + week + " in the right direction, with " + s.fmtU(st.toGo()) + " to go. At this pace that's around " + Dates.nice(st.eta, st.today) + ". Good steady work" + dear + ".";
            case Stats.STEADY: return trend + "It hasn't moved much lately. Flat stretches are part of every chart, so don't read too much into it.";
            case Stats.AWAY: return trend + "It's been drifting away from your goal lately. That happens to everyone. Pick one small thing this week, not ten.";
            default: return trend + "It's a slow road, and slow still counts" + dear + ".";
        }
    }
    static final String[] TIPS = {
        "Try weighing in at about the same time each day. Mornings, before breakfast, give the steadiest numbers.",
        "A salty dinner can add a pound or two of water overnight. It leaves again by itself.",
        "Look at the trend line, not today's dot. The line is the part that tells the truth.",
        "Short on sleep? It makes most people hungrier the next day. An early night is a good plan.",
        "A ten minute walk after a meal is small, free and does you good. Bring a friend if you can.",
        "New shoes, sore muscles, a hard workout? They can all push the scale up for a few days.",
        "Keep a glass of water where you can see it. We tend to drink what's in sight.",
        "Missed a few days? Don't try to make up for them. Just carry on from today.",
        "Protein at breakfast keeps many people full for longer. Eggs, yogurt or beans all work.",
        "Notice something that isn't a number this week. Looser jeans, better sleep, easier stairs."};
    private boolean bestYet() {
        for (int i = 0; i < st.n - 1; i++) if ((w - st.kg[i]) * st.dir() <= 0.04) return false;
        return true;
    }

    /** About once a week, or when the date has moved a lot, say when the goal is likely. */
    private String etaNews() {
        if (st.status != Stats.ON_TRACK || tooFast) return null;
        Integer at = s.memo.get("eta.at"), old = s.memo.get("eta.day");
        int moved = old == null ? 0 : st.eta - old;
        boolean week = at == null || at == today || today - at >= 7 || today < at;
        boolean big = at != null && today - at >= 5 && Math.abs(moved) > Math.max(14, (st.eta - today) / 3);
        if (!week && !big) return null;
        boolean again = at != null && at == today;
        s.memo.put("eta.at", today); s.memo.put("eta.day", st.eta);
        // While the data is thin, give a window instead of a date that will jump about.
        boolean vague = st.etaHi == Stats.NONE || st.etaHi - st.etaLo > Math.max(45, (st.eta - today) * 0.6);
        String r = "At this pace you'd reach " + s.fmtU(s.goalKg) + (vague ? st.etaHi == Stats.NONE ? " no sooner than " + Dates.nice(st.etaLo, today)
                : " between " + Dates.nice(st.etaLo, today) + " and " + Dates.nice(st.etaHi, today) : " around " + Dates.nice(st.eta, today));
        if (old != null && !again && !vague && Math.abs(moved) >= 3) r += ", " + Math.abs(moved) + " days " + (moved < 0 ? "sooner" : "later") + " than my last estimate";
        return r + ".";
    }
}
