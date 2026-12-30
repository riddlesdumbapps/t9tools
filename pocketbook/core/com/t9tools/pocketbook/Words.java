package com.t9tools.pocketbook;

import java.util.*;

/** What the coach texts, worked out from the log, the day and the time. Messages can show on the lock screen, so they never mention an amount. */
final class Words {
    static final String WHERE = "More, under Coach";
    private static int day(int now) { return (now - Dates.mod(now, 1440)) / 1440; }

    /** {sender, message} for the daily notification. Ends with a goodbye after a long silence. */
    static String[] daily(Data d, Friend f, int now) {
        int today = day(now); f.start(now); if (!d.coach) return Reminder.text(d, today); String t; int last = d.last(today);
        if (f.enough(now, last == Integer.MIN_VALUE ? last : last * 1440 + 720, Friend.PATIENCE)) { t = f.goodbye(d.chat, WHERE); f.leave(); } else { t = message(d, f, now); if (d.on(today).isEmpty()) f.again(now, 0, 180, (today + 1) * 1440 + d.remindAt); }
        f.sent(now, 0, t); return new String[]{d.chat.sender(App.JOB), t};
    }
    /** One more try, a few hours after a message that got no answer. */
    static String[] followUp(Data d, Friend f, int now) {
        if (!f.due(now) || !d.coach) return null; int today = day(now), p = Friend.part(now); if (!d.on(today).isEmpty()) return null; boolean same = f.sent / 1440 == today; f.about(d.chat);
        f.add(true, 3, "Me again{dear}! Only checking you saw my message. No rush.", "Did my last message get buried? It happens. I'm here whenever.", "No reply needed, but if you've got a minute, I'd love to hear how it's going.", "I know, I know, two messages. I just like hearing from you.", "Hope everything's okay. Say hi when you get a chance.");
        f.add(true, 3, "Got any receipts hiding in a pocket? I'll wait.", "Quick follow-up{dear}. Anything to write down? \"Nothing\" is a great answer too.", "Even if you only tell me about one thing, that's one less to remember.");
        f.add(same && p == 1, 3, "How's the day going? If you've been to the shops, tell me while it's fresh.", "Lunch out today? Pop it in and forget about it.");
        f.add(same && p == 2, 3, "Long day? One quick entry and you're off the hook.", "Before you put your feet up, did anything come or go today?");
        f.add(!same, 5, "Didn't catch you last night. Anything from yesterday to add?", "We missed each other yesterday! Want to jot it down now, before it's gone?", "Yesterday got away from us, and that's fine. Do you remember what you spent, roughly?");
        String t = f.pick(); f.sent(now, 0, t); return new String[]{d.chat.sender(App.JOB), t};
    }

    private static String message(Data d, Friend f, int now) {
        int today = day(now), p = Friend.part(now), dow = Dates.dow(today), last = d.last(today), gap = last == Integer.MIN_VALUE ? 0 : today - last, run = Coach.streak(d, today - 1); List<Data.Entry> t = d.on(today), y = d.on(today - 1); int[] c = Dates.parts(today);
        int m = d.month(today), a = d.first(m), len = d.first(m + 1) - a, at = today - a + 1, left = len - at; long[] b = d.against(m); boolean none = t.isEmpty(), old = d.log.size() >= 8; double gone = at / (double) len, spent = b[1] > 0 ? b[0] / (double) b[1] : 0;
        f.about(d.chat); f.fact("run", "" + run); f.fact("gap", gap + " days"); f.fact("day", DAYS[dow]); f.fact("n", t.size() + " things"); f.fact("left", left == 1 ? "1 day" : left + " days");
        List<String> same = new ArrayList<String>(), all = new ArrayList<String>(); for (Data.Entry e : d.between(today - 60, today)) if (!d.cat(e).income) { String n = Friend.plain(e.note, false); all.add(n); if (Dates.dow(e.day) == dow) same.add(n); }
        f.fact("often", Friend.most(all, 4)); f.fact("weekly", Friend.most(same, 3)); if (!none) f.fact("latest", Friend.plain(t.get(t.size() - 1).note, false)); if (!y.isEmpty()) f.fact("before", Friend.plain(y.get(y.size() - 1).note, false));
        boolean paid = false; for (Data.Entry e : t) paid |= d.cat(e).income; for (Data.Entry e : y) paid |= d.cat(e).income;
        String bill = null; for (Coach.Tip x : Coach.bills(d, today, m)) if (bill == null) bill = x.title; if (bill != null) { String n = bill.replaceAll("( is coming up|: did it go through\\?)$", ""); f.fact(bill.endsWith("up") ? "coming" : "due", n.toLowerCase(Locale.US)); }
        f.missing(now);
        if (none) {
            f.add(p > 0, 1, Reminder.QUIET);
            f.add(p > 0, 2, "What did today cost you? Roughly is fine, I'm not an accountant.", "If you spent nothing today, tell me that too. I love hearing it.", "What did you get up to today? Shops, lunch, nothing at all?", "Today counts even if it was only a coffee. Pop it in.");
            f.add(true, 2, "Coffee? Parking? A little treat? Tell me everything.", "Two minutes with your Pocketbook and then you're done thinking about money for today.", "Turn out your pockets! Any receipts?", "You look after so much already. Let me look after the numbers.", "No judging here, ever. Just you, me and a few numbers.", "Money's easier with company, and that's what I'm here for.", "One small entry at a time. That's all this ever is.", "Whatever you bought, I'm sure you had your reasons. Let's just write it down.", "Knowing where it goes is half the battle, and you're good at this part.");
            f.add(p == 0, 3, "Anything from yesterday you didn't get to? Now's a good time.", "New day, clean slate. Any plans to spend today, or is it a quiet one?", "Coffee on the way? Add it now and you won't have to remember it tonight.", "What's the day got in store? If it involves the shops, I'll be here after.", "Good time to set a little plan. What do you actually need today?", "Anything due today that you've been meaning to pay?", "Yesterday's receipts still in your bag? Let's get them done before the day starts.");
            f.add(p == 1, 3, "Lunch out or lunch from home? If it was out, pop it in.", "Halfway through the day and nothing down yet. Quiet day, or busy one?");
            f.add(p >= 2, 3, "The day's nearly done. Anything to add before you relax?", "How was today? Money-wise and otherwise, I'm all ears.", "Let's close the book on today. Did anything come in or go out?", "Nothing's down for today yet. Was it a no-spend day? Those deserve a high five.");
            f.add(p == 0, 5, "It's {day}, so is it a {weekly} day? Tell me after.", "Off to {weekly} today, by any chance?"); f.add(p > 0, 5, "It's {day}, and that's often a {weekly} day for you. Did you go?", "Did you end up at {weekly} today? If so, tell me before you forget.");
            f.add(p > 0, 4, "Any {often} today, or did you skip it?", "Quick guess: {often}? If I'm right, pop it in.");
        } else {
            f.add(true, 6, "Saw you've been keeping track today. Is that everything, or is there more?", "You're already on it today, so I'll keep it short. Did we miss anything?", "Nice, today's already in there. You make my job easy{dear}.", "You beat me to it today! Anything else before we call it done?", "Look at you, all up to date. Have a good rest of your day.", "Today's taken care of. Go do something nice for yourself.", "I came to remind you, but you've already done it. I'll see myself out!", "You're on top of it today. Did anything sneak past you, like parking or a snack?", "Two of us keeping an eye on things works pretty well, I think.", "All good over here. How was the rest of your day?");
            f.add(true, 3, "Some people spend years avoiding this. You did it before I even asked.", "It might feel small, but writing it down is how money stops being scary.", "I hope you know you're good at this now.", "Whatever tomorrow brings, today's in the book.", "Little by little, you're building a really clear picture.", "Thanks for keeping me in the loop{dear}. Anything on your mind?", "Nothing for me to nag about, so I'll just say well done.");
            f.add(true, 6, "I see {latest} made it into the log. Anything after that?", "Got {latest}, thanks. Was that the last one for today?"); f.add(t.size() >= 3, 6, "{n} down today already. Busy one! How are you doing?", "That was a busy day, {n} in the log. You kept up with all of it.");
        }
        f.add(dow == 1, 3, "New week! Nothing to fix from last week, we just carry on.", "Monday. Let's keep it simple this week, one small entry at a time.");
        f.add(dow == 5, 3, "It's Friday! Have fun tonight, and tell me about it after.", "You made it through the week{dear}. If there's a treat tonight, you've earned it.");
        f.add(dow == 0 || dow == 6, 3, "Happy {day}! Weekends are when the little things slip by, so jot them down as you go.", "Out and about this weekend? Keep the receipts and we'll sort them out together.", "Hope you're having a good {day}. Anything to add?");
        f.add(c[1] == 1 && c[2] == 1, 30, "Happy new year{dear}! Whatever last year looked like, this one's a fresh page.", "New year, new page, same good company. Glad you're here{dear}.");
        f.add(c[1] == 12 && c[2] >= 20 && c[2] <= 26, 12, "It's an expensive time of year for nearly everyone. Be easy on yourself.", "Presents, food, travel, it all piles up in December. Just jot it down, and enjoy your people.");
        f.add(at == 1 && old, 20, "New month, everything starts from zero. How do you want this one to go?", "It's a brand new month! Whatever happened in the last one is done.");
        f.add(left >= 1 && left <= 3 && old, 10, "Nearly at the end of the month, {left} to go. You've stuck with it, and that's worth a lot.", "Almost through the month. How are you feeling about it?");
        f.add(d.log.isEmpty(), 30, "Shall we start with something small? Tell me the last thing you bought, even a coffee.", "Ready when you are{dear}. One thing you spent today is all we need to get going.", "First one's the hardest, and it takes ten seconds. I'll help with the rest.");
        f.add(!old && !d.log.isEmpty(), 6, "I'm still getting to know how your month works. Every little thing you add helps.", "You've made a start, and that's the hard part. What's next on the list?");
        f.add(gap == 1 && y.size() >= 4, 6, "Yesterday was a busy one! Hope today's been calmer.", "You logged a lot yesterday, thank you. How's today looking?"); f.add(gap == 1, 4, "Yesterday ended with {before}. What about today?");
        f.add(none && gap >= 2 && gap <= 3, 6, "It's been a couple of quiet days. No spending, or no time? Either's fine.", "Anything from the last day or two? A rough guess is plenty.");
        f.add(gap >= 4, 9, "It's been {gap} since your last entry. Don't try to catch up, just start from today.", "Haven't seen anything in a while, and that's no trouble. Want to pick it up again?", "If you've been putting this off, I get it. One entry, and it stops hanging over you.");
        f.add(run >= 3 && gap <= 1, 6, "{run} days in a row of keeping track. Do you know how rare that is?", "You've been so good at this lately, {run} days running. I'm proud of you{dear}.", "{run} days without missing one. Future you says thanks.");
        f.add(b[1] > 0 && at >= 5 && spent <= gone - .05, 6, "I had a look at your month, and you're doing really well. Breathe easy.", "Your month's looking comfortable. Whatever you're doing, it's working{dear}.", "Good news from your budget today: nothing to worry about.");
        f.add(b[1] > 0 && spent > 1, 6, "It's been a fuller month than planned. It happens, and it's nothing we can't sort out.", "Tight month? You're facing it instead of looking away, and that takes guts.", "Whatever the numbers say this month, they don't say anything about you.");
        f.add(paid, 7, "Something came in! Nice. Want to decide together what it's for?", "Payday's a good feeling. Put a little aside first, even a tiny bit, and enjoy the rest.");
        f.add(true, 9, "Heads up{dear}, your {coming} usually comes around about now. I didn't want it to surprise you.", "Just a nudge, {coming} should be along in the next few days.");
        f.add(true, 9, "Did your {due} go through? I haven't seen it in the log yet.", "Your {due} is usually in by now. If it's paid, pop it in and it's off your mind.");
        int ago = today - d.chat.moodDay; f.add(!d.chat.mood.isEmpty() && (ago == 1 || ago == 2), 14, "You've been on my mind since we last talked. Feeling any better?", "How are you holding up after the other day? Come and tell me.", "Never mind the log for a second. Are you doing okay?");
        return f.text(now);
    }
    static final String[] DAYS = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};

    // ---------------------------------------------------------------- in the chat, where amounts are fine
    /** Follows a notification that was opened, with what the log says. */
    static String next(Data d, Friend f, int now) {
        int today = day(now), last = d.last(today), gap = last == Integer.MIN_VALUE ? 0 : today - last, run = Coach.streak(d, today - 1), m = d.month(today); List<Data.Entry> t = d.on(today), y = d.on(today - 1); long st = out(d, t), sy = out(d, y); long[] b = d.against(m); int left = d.first(m + 1) - today;
        f.about(d.chat); f.fact("run", "" + run); f.fact("gap", gap + " days"); if (st > 0) f.fact("today", Data.neat(st)); if (sy > 0) f.fact("yesterday", Data.neat(sy)); if (b[1] > b[0] && left > 0 && (b[1] - b[0]) / left >= 200) f.fact("daily", Data.about((b[1] - b[0]) / left));
        if (d.log.isEmpty()) { f.add(true, 1, "We're only getting started. Add the last thing you bought, even roughly, and we'll take it from there."); return f.pick(); }
        if (!t.isEmpty()) { f.add(true, 4, "Today's at {today} so far. If anything else comes up, just type the amount here."); f.add(true, 3, "You've got about {daily} a day to play with until the month's out. Today's looking good."); f.add(true, 1, "Today's looking good. If anything else comes up, just type the amount here.", "You're all caught up as far as I can tell. How are you feeling about it?"); return f.pick(); }
        f.add(gap >= 4, 8, "It's been {gap}, and that's no trouble. Rough amounts are fine, or just start again from today."); f.add(run >= 3, 4, "You've added something {run} days in a row before today. That's a really good habit.");
        f.add(gap == 1, 4, "Yesterday came to {yesterday}. What about today?", "I've got {yesterday} down for yesterday. If that's missing something, add it, and then tell me about today."); f.add(gap >= 2 && gap < 4, 4, "Nothing from me to chase. If yesterday was a no-spend day, that's lovely.");
        f.add(true, 3, "There's about {daily} a day left in your budget this month, so you've got room to breathe."); f.add(true, 2, "Just type an amount here and I'll take you to it.", "Coffee, parking, a snack? Little ones are easy to forget.", "It only takes a few seconds, and then the day is done.", "Tell me the first thing that comes to mind. We can tidy it up later.");
        return f.pick();
    }
    private static long out(Data d, List<Data.Entry> l) { long t = 0; for (Data.Entry e : l) { Data.Cat c = d.cat(e); if (!c.income && c.counts) t += e.cents; } return t; }
    /** "How was my week?" */
    static String week(Data d, int today) {
        long now = 0, was = 0; int quiet = 0, blank = 0; Map<String, Long> by = new HashMap<String, Long>(); boolean before = !d.log.isEmpty() && d.log.get(0).day <= today - 13;
        for (int i = 0; i < 14; i++) { List<Data.Entry> l = d.on(today - i); long o = out(d, l); if (i >= 7) { was += o; continue; } now += o; if (o == 0) quiet++; if (l.isEmpty()) blank++; for (Data.Entry e : l) { Data.Cat c = d.cat(e); if (!c.income && c.counts) { Long q = by.get(c.name); by.put(c.name, (q == null ? 0 : q) + e.cents); } } }
        if (now == 0) return "I don't have any spending down for the past week. If that's right, wow. If not, add what you remember and we'll go from there.";
        String top = null; for (Map.Entry<String, Long> e : by.entrySet()) if (top == null || e.getValue() > by.get(top)) top = e.getKey();
        String r = "You spent " + Data.neat(now) + " in the last seven days, most of it on " + top.toLowerCase(Locale.US) + ". "; if (by.size() == 1) r = "You spent " + Data.neat(now) + " in the last seven days, all of it on " + top.toLowerCase(Locale.US) + ". ";
        if (blank >= 3) return r + "There are " + blank + " days with nothing written down. If those were quiet days, lovely. If not, add what you remember.";
        if (before && was > 0 && now * 10 <= was * 9) return r + "That's " + Data.neat(was - now) + " less than the week before. Nicely done" + d.chat.dear() + ".";
        if (before && was > 0 && now * 10 >= was * 13) return r + "It's more than the week before, and some weeks are just like that. No need to panic.";
        return r + (quiet >= 2 ? "And " + quiet + " days with nothing at all, which is great." : "Pretty normal, and you wrote it all down. That's the part that matters.");
    }
}
