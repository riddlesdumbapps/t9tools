package com.t9tools.weighin;

import java.util.*;

/**
 * What the coach texts, worked out from the log, the day and the time. Messages can show on the lock screen, so they never mention a weight.
 * Someone under the healthy range, losing too fast or with a goal that's too low is never cheered on about the scale.
 */
final class Words {
    static final String WHERE = "Settings, under Coach";
    /** Is it fine to be glad about the way the trend is going? */
    static boolean safe(Store s, Stats st) {
        if (st.n == 0) return true; if (s.heightCm > 0 && Stats.cat(s.bmi(st.n < 3 ? st.last() : st.now())) == 0) return false;
        return !(st.pace.clear && st.pace.perDay < 0 && st.pace.span >= 13 && -st.weekly() > Math.max(0.9, st.now() * 0.01)) && !(s.goalKg > 0 && st.lowGoal() && st.dir() < 0);
    }
    /** Days between weigh-ins that are normal for this person: 1 for daily, about 7 for weekly. */
    static int rhythm(Stats st) { if (st.n < 4) return 1; int k = Math.min(8, st.n - 1); int[] g = new int[k]; for (int i = 0; i < k; i++) g[i] = st.day[st.n - 1 - i] - st.day[st.n - 2 - i]; Arrays.sort(g); return g[k / 2]; }
    static int patience(Stats st) { return Math.max(Friend.PATIENCE, Math.min(21, rhythm(st) * 2)); }

    /** {sender, message} for the daily reminder, or null when there's nothing to send. Ends with a goodbye after a long silence. */
    static String[] daily(Store s, Friend f, int now) {
        int today = (now - Dates.mod(now, 1440)) / 1440; f.start(now); if (s.kg.containsKey(today)) return null; if (!s.coach) return Reminder.text(s, today);
        Stats st = new Stats(s, today); String t; int last = st.n == 0 ? Integer.MIN_VALUE : st.lastDay() * 1440 + 720;
        if (f.enough(now, last, patience(st))) { t = f.goodbye(s.chat, WHERE); f.leave(); } else { t = message(s, st, f, now); f.again(now, 0, 180, (today + 1) * 1440 + s.remindAt); }
        f.sent(now, 0, t); return new String[]{s.chat.sender(App.JOB), t};
    }
    /** One more try, a few hours after a message that got no answer. */
    static String[] followUp(Store s, Friend f, int now) {
        if (!f.due(now) || !s.coach) return null; int today = (now - Dates.mod(now, 1440)) / 1440; if (s.kg.containsKey(today)) return null;
        f.about(s.chat); int p = Friend.part(now); boolean same = f.sent / 1440 == today; Stats st = new Stats(s, today); boolean safe = safe(s, st);
        f.add(true, 3, "Me again{dear}! Only checking you saw my message. No rush.", "Did my last message get buried? It happens. I'm here whenever.", "Still thinking of you over here. How's it going?", "No reply needed, but if you've got a minute, I'd love to hear how you are.", "I know, I know, two messages. I just like hearing from you.", "Hope everything's okay. Say hi when you get a chance.");
        f.add(safe, 3, "In case today ran away with you: your scale's still there, and so am I.", "Quick follow-up{dear}. Want to get today's weigh-in done together?", "Did you get a chance to step on? If not, it's not too late.", "Still up for a weigh-in? It's fine if the answer's no.");
        f.add(same && p == 1, 3, "How's the day treating you? I didn't hear back, so I thought I'd check.", "Lunch done? There's still time for a quick weigh-in if you want one.", "Halfway through the day! Got a minute for me?");
        f.add(same && p == 2, 3, "Long day? I didn't hear from you, so I'm just checking in.", "Before you put your feet up, how did today go?", "If today was one of those days, leave the scale and just tell me how you're doing.");
        f.add(!same, 5, "Didn't catch you yesterday. How are you today?", "We missed each other yesterday! New day, fresh start{dear}.", "Yesterday got away from us, and that's fine. How's this morning?");
        String t = f.pick(); f.sent(now, 0, t); return new String[]{s.chat.sender(App.JOB), t};
    }

    private static String message(Store s, Stats st, Friend f, int now) {
        int today = st.today, p = Friend.part(now), dow = Dates.dow(today), n = st.n, gap = n == 0 ? 0 : today - st.lastDay(), run = st.streak(), usual = rhythm(st); int[] d = Dates.parts(today); boolean safe = safe(s, st), fine = safe && st.status == Stats.ON_TRACK && n >= 5;
        f.about(s.chat); f.fact("run", "" + run); f.fact("gap", gap + " days"); f.fact("next", nth(n + 1)); f.fact("day", DAYS[dow]);
        f.missing(now);
        // anything goes
        f.add(true, 1, Reminder.ALL);
        f.add(true, 2, "No big speech today. Just hop on if you feel like it, and then go have a good one.", "You and me and the scale, ten seconds. What do you say?", "Shoes off, deep breath, step on. I'll be right here.", "Whatever it says, we'll look at it together.", "I'm in your corner today, same as every day.", "Remember, it's only a number, and you're a whole person.", "Fancy a weigh-in? I'll keep you company.", "Got a sec? Your chart and I were just talking about you. Only good things.", "How are you doing today? And I mean you, not the scale.", "One small thing for yourself today. This could be it.", "You've got this. It's a tiny job, and you're good at it.", "Your turn on the scale, whenever suits you.");
        f.add(p == 0, 3, "Kettle on? That's just enough time for a weigh-in.", "Before breakfast gives the steadiest number, if you haven't eaten yet.", "New day! Want to get the weigh-in out of the way so you can forget about it?", "Let's start the day with something easy. Step on, type it in, done.", "How did you sleep? If it wasn't great, don't read much into the scale today.", "Hair a mess, eyes half closed? Perfect, the scale doesn't look up.");
        f.add(p == 1, 3, "Haven't seen you on the scale today, so I thought I'd say hi.", "Afternoon numbers run a little higher than morning ones. Totally normal, so don't let it bug you.", "Quick break? Come and tell me how it's going.", "If the morning got away from you, now works too.");
        f.add(p >= 2, 3, "Before you settle in for the night, got a second for the scale?", "Evening numbers are always a bit higher after a day of eating and drinking. Don't let it surprise you.", "However today went, you made it. Want to round it off with a weigh-in?", "Nothing logged yet today, and that's okay. There's still time if you want it.");
        // the day
        f.add(dow == 1, 3, "Monday again! Let's ease into the week together.", "Weekends make the scale jumpy, so be nice to yourself today.", "New week. You don't have to do it perfectly, just show up a few times.");
        f.add(dow == 5, 3, "It's Friday! One quick weigh-in, then go enjoy yourself.", "You made it to Friday{dear}. Proud of you for that alone.");
        f.add(dow == 6 || dow == 0, 3, "Happy {day}! No alarm, no hurry. Whenever you're up for it.", "Weekend plans? Get the scale out of the way first and don't think about it again.", "Slow {day}, I hope. The scale can wait until after your coffee, or not. Up to you.");
        f.add(dow == 3, 2, "Halfway through the week already. How are you holding up?");
        f.add(d[1] == 1 && d[2] == 1, 30, "Happy new year{dear}! No resolutions needed. You were already doing fine.", "New year, same you, and that's a good thing. Here's to a kind one{dear}.");
        f.add(d[1] == 12 && (d[2] == 25 || d[2] == 26), 30, "Merry Christmas if you're celebrating{dear}! The scale can have the day off if you want.", "It's a day for good food and good people. If you skip the weigh-in today, I'll completely understand.");
        f.add(d[2] == 1 && d[1] != 1, 5, "First of the month! A nice clean page. Want to put the first dot on it?");
        // the log
        f.add(n == 0, 30, "Ready to put your very first dot on the chart? It's only a starting point.", "We haven't had a first weigh-in yet. No rush, but I'm excited to get going with you.", "The first one's the hardest, and it takes ten seconds. I'll be right here.");
        f.add(n > 0 && n < 5, 7, "I'm still getting to know your pattern. One more dot would really help me out.", "You've started, and that's the hard part. Shall we add another?", "Early days! Expect some ups and downs, they mean nothing yet.");
        f.add(gap == 1 && run == 1, 4, "Good to see you yesterday. Two days in a row?", "Yesterday's done and logged. Want to add today's?", "You showed up yesterday. That's how it starts.");
        f.add(gap == 1 && n > 2 && st.day[n - 1] - st.day[n - 2] > Math.max(3, usual * 2), 9, "It was so nice having you back yesterday{dear}. Same again today?", "You came back yesterday, and that's the bit most people find hard. Well done.");
        f.add(run >= 3 && gap == 1, 6, "{run} days in a row! I'm quietly impressed. Okay, not that quietly.", "You've been so steady lately, {run} days running. How do you feel about it?", "{run} days straight. That's a real habit you're building{dear}.", "You keep turning up for yourself. {run} days now, and I noticed.");
        f.add(run >= 14 && gap == 1, 6, "{run} days in a row. If you ever want a day off, you've more than earned one.");
        f.add(gap >= 2 && gap <= 3 && usual == 1, 6, "Skipped a day or two? Doesn't matter one bit. Want to pick it up today?", "Your chart has a little gap in it, and it looks fine. Add a dot if you fancy.", "It's been {gap} since your last one. All good, I'm just saying hi.");
        f.add(gap >= 4 && gap > usual + 1, 9, "It's been {gap} since your last weigh-in. No catching up needed, today is as good a day as any.", "Long time no scale! Honestly, coming back is the brave part. I'm here for it.", "I know the first one after a break can feel big. It's only information, and I've got your back.", "Your chart picks up right where you are. Shall we?");
        f.add(usual >= 3 && gap >= usual, 7, "It's about that time again, going by your usual rhythm. Fancy a weigh-in?", "You usually check in about now. How's your week been?");
        f.add((n + 1) % 25 == 0 && n > 0, 20, "Today would be your {next} weigh-in. Look at you{dear}!", "Psst, your next weigh-in is your {next}. That deserves a little dance.");
        f.add(fine, 6, "Whatever you've been doing lately, it's working. Keep being you.", "I had a look at your trend today and it made me smile.", "You're heading the way you wanted to. Nice and steady{dear}.", "Your last few weeks look good. That's all you, you know.");
        f.add(safe && n >= 10 && st.status == Stats.STEADY, 5, "Things have been level for a bit. That's not failing, that's your body settling in.", "Flat stretches are boring, I know. They pass. How are you feeling otherwise?");
        f.add(safe && n >= 10 && st.status == Stats.AWAY, 5, "The last little while's been bumpy, and that's life. I'm not going anywhere.", "Tough few weeks? You don't have to fix everything today. One small thing is plenty.", "Progress isn't a straight line for anybody. Be as kind to yourself as you'd be to me.");
        f.add(safe && gap == 1 && n > 5 && st.last() - st.now() > Math.max(.4, st.noise), 7, "If yesterday's number annoyed you, blame salt and water. Today's another day.", "Yesterday was just one dot. Don't let it boss you around.");
        f.add(!safe, 12, "How are you feeling lately? Eating okay? That matters more to me than any number.", "No need to chase anything today. Have a proper meal, and be good to yourself.", "I care more about how you are than what the scale says. How are things?", "You're allowed to skip the scale today. Rest and a good meal count for more.");
        int ago = today - s.chat.moodDay; f.add(!s.chat.mood.isEmpty() && (ago == 1 || ago == 2), 14, "You've been on my mind since we last talked. Feeling any better?", "How are you holding up after the other day? Come and tell me.", "Checking in on you, not the scale. Is today a bit easier?");
        return f.text(now);
    }
    static final String[] DAYS = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    static String nth(int n) { int t = n % 100, u = n % 10; return n + (t > 10 && t < 14 ? "th" : u == 1 ? "st" : u == 2 ? "nd" : u == 3 ? "rd" : "th"); }

    // ---------------------------------------------------------------- in the chat, where numbers are fine
    /** Follows a notification that was opened, with what the log says. */
    static String next(Store s, Stats st, Friend f, int now) {
        int gap = st.n == 0 ? 0 : st.today - st.lastDay(), run = st.streak(); boolean safe = safe(s, st), in = s.kg.containsKey(st.today); f.about(s.chat); f.fact("gap", gap + " days"); f.fact("run", "" + run); f.fact("trend", st.n == 0 ? null : s.fmtU(st.now())); f.fact("last", st.n == 0 ? null : s.fmtU(st.last()));
        if (st.n >= 5 && s.goalKg > 0 && st.status == Stats.ON_TRACK) f.fact("togo", s.fmtU(st.toGo()));
        if (!safe) { f.add(true, 1, "There's nothing to chase today. Come exactly as you are, or give it a miss.", "If you do weigh in, that's fine. If you'd rather not, that's just as good. How are you feeling?", "Have you had something to eat? Do that first, and tell me how you're doing."); return f.pick(); }
        if (in) { f.add(true, 1, "I see you've already weighed in today, so you're all done. Nicely done{dear}.", "Today's is already in. Look at you, ahead of me for once.", "You've done today's already! So tell me, how are you?"); return f.pick(); }
        f.add(st.n == 0, 1, "We don't have a first weigh-in yet. Whatever it says, it's only a starting point.", "Let's get your first one down, and I'll take it from there.");
        f.add(st.n > 0 && st.n < 5, 3, "I'm still getting to know your pattern, so every weigh-in helps. There's no wrong number.", "Last time was {last}. Up or down today, it tells me something useful.");
        f.add(st.n >= 5, 2, "Your trend's at {trend} right now. Today's only adds one more dot, so no pressure.", "Last one was {last}, and your trend says {trend}. The trend's the one I listen to.", "It doesn't have to be a good number. It only has to be yours.", "Type it here or tell me what's going on, whichever you feel like.", "A pound or two either way is just water. We're looking at the long road, you and me.");
        f.add(true, 3, "You're only {togo} from your goal, and you did all of that yourself{dear}.", "{togo} to go. No hurry, you're getting there at your own pace.");
        f.add(gap > 4, 5, "It's been {gap} since your last one. No harm done, your chart picks up right where you are.", "{gap} away, and you still opened this. That's the part that counts.");
        f.add(run >= 3, 4, "{run} days in a row before today. I love how you're looking after yourself.", "You've been here {run} days running. Even if you skip today, that stays yours.");
        return f.pick();
    }
    /** "How was my week?" */
    static String week(Store s, Stats st, String dear) {
        int c = 0, first = 0; for (int i = 0; i < st.n; i++) if (st.today - st.day[i] < 7) { if (c == 0) first = i; c++; } if (c == 0) return "I didn't see you on the scale this past week, so I can't tell you much. How was it for you, though? Today's a fine day to start again.";
        String a = c == 1 ? "You weighed in once this past week. " : "You weighed in " + c + " times this past week" + (c >= 6 ? ", which is brilliant. " : ". "); if (!safe(s, st)) return a + "I'd rather hear how you're feeling and if you're eating enough. If something's off, please talk to a doctor.";
        if (c < 2 || st.n < 5) return a + "A couple more and I can tell you which way it's going" + dear + ".";
        double m = st.trend[st.n - 1] - st.trend[first]; boolean flat = Math.abs(m) < .15; String how = flat ? "Your trend barely moved, and that's perfectly fine." : "Your trend went " + (m < 0 ? "down " : "up ") + s.fmtU(Math.abs(m)) + ".";
        boolean good = s.goalKg > 0 && !flat && (m < 0) == (s.goalKg < st.now()) && Math.abs(st.toGo()) > .2; return a + how + (flat ? " A calm week is a good week." : good ? " That's the way you wanted it to go. Well done" + dear + "." : " One week never tells the whole story, so don't take it to heart.");
    }
}
