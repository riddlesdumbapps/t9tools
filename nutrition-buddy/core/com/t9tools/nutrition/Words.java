package com.t9tools.nutrition;

import java.util.*;

/**
 * What the coach texts, worked out from the log, the day and the time. Messages can show on the lock screen, so they never mention calories.
 * Nothing here praises eating little or going without for longer, and what's said about the body during a fast comes from FastNote and Fast.
 */
final class Words {
    static final String WHERE = "Settings, under Nutrition Buddy";
    private static int day(int now) { return (now - Dates.mod(now, 1440)) / 1440; }
    static int last(Data d, int now) { int t = d.ate <= now ? d.ate : Integer.MIN_VALUE; for (int i = d.log.size() - 1; i >= 0; i--) if (d.log.get(i).at <= now) return Math.max(t, d.log.get(i).at); return t; }
    /** Someone who only uses the fasting timer has nothing to log, so for them looking at the app counts too. */
    private static boolean enough(Data d, Friend f, int now) { int l = last(d, now); return f.enough(now, d.fasting ? Math.max(l, f.seen) : l, Friend.PATIENCE); }
    private static String[] done(Data d, Friend f, int now, String t) { f.sent(now, 0, t); return new String[]{d.chat.sender(Coach.JOB), t}; }
    private static String[] bye(Data d, Friend f, int now) { String t = f.goodbye(d.chat, WHERE); f.leave(); return done(d, f, now, t); }
    /** When the next message is planned. */
    private static int next(Data d, int now) { Plan.Event e = Plan.next(d, now); return e == null ? Integer.MAX_VALUE : e.at; }

    private static boolean lately(Friend f, int now) { return f.sent > 0 && now >= f.sent && now - f.sent < 45; }
    /** The first message of the day has keto in mind, when that's on. */
    private static boolean carries(Data d, Friend f, int now) { return d.keto && f.count(now) == 0; }
    private static final String[] TAIL = {"Something low-carb to start with, and you're set.", "Eggs, fish or a bit of cheese would keep it low-carb.", "Keep the first plate low-carb and the rest of the day gets easier.", "And your carbs? One low-carb plate at a time."}, WAITING = {"You've got a low-carb meal to look forward to.", "Nice time to think of something low-carb for later.", "Keto's still on your side, too.", "Got something low-carb ready for after?"};

    // ---------------------------------------------------------------- the notifications: {sender, message}, or null to stay quiet
    /** Whatever the plan has for now. Everything that's sent goes through here or followUp, so the day's limit always holds. */
    static String[] send(Data d, Friend f, Plan.Event e, int now) {
        f.start(now); if (Plan.left(d, f, now) <= 0 || lately(f, now)) return null; if (d.coach && enough(d, f, now)) return bye(d, f, now); String[] r;
        switch (e.kind) { case Plan.MEAL: r = meal(d, f, Dates.mod(e.at, 1440), now); break; case Plan.NUDGE: r = nudge(d, f, now); break; case Plan.WRAP: r = evening(d, f, now); break; case Plan.RECAP: r = d.coach ? done(d, f, now, Recap.note(d, f, now)) : null; if (r != null) f.box.get(f.box.size() - 1).who = 0; break; default: r = fast(d, f, e.fast, now); }
        if (r != null) f.counts(now); return r;
    }
    /** A meal check-in. In the middle of a fast it's about the fast. With only one message a day, it's the well done as well. */
    private static String[] meal(Data d, Friend f, int at, int now) {
        String[] w = Reminder.text(d, at, now); if (w == null) return d.level == Plan.QUIET && d.coach && Friend.part(now) >= 2 ? evening(d, f, now) : null; if (!d.coach) return w;
        int kind = FastNote.kind(d, now), p = Reminder.part(at); boolean low = kind == FastNote.LOW_NOW && carries(d, f, now) && Dates.mod(day(now), 3) > 0; String well = kind == FastNote.FASTED_NOW ? null : Praise.milestone(d, f, now, false, false);
        String t = well != null ? well + new String[]{" What's for breakfast?", " What's for lunch?", " What's for dinner?"}[p] : kind == FastNote.FASTED_NOW ? waiting(d, f, p, now) : low ? low(d, f, now) : food(d, f, p, kind, now); String[] r = done(d, f, now, t); if (kind != FastNote.FASTED_NOW && d.level > Plan.QUIET) f.again(now, 0, 150, next(d, now)); return r;
    }
    /** How the day's going, when there's something worth saying. For someone who already heard from the buddy today, only if they asked for more or nothing's logged. */
    private static String[] nudge(Data d, Friend f, int now) {
        if (!d.coach || Coach.mid(d, now)) return null; History h = new History(d, now); Today x = new Today(d, now); if (d.level < Plan.CHATTY && !d.fasting && f.count(now) > 0) return null; if (x.full && !x.over) return null;
        f.about(d.chat); boolean none = !h.today.any; f.add(none && d.ate < now - 300, 40, "Nothing in the log yet today, so I'm just checking you've eaten. Have you?", "How's the day going? If you haven't had a proper meal yet, now's a good time.", "Quiet log today! Tell me one thing you had, and I'll fill in the rest of my worries myself.");
        if (!none) { Insight.say(f, d, h, now % 1440 < 720 ? 1 : 2, d.keto); f.add(x.needsProtein(), 14, "There's still room for some protein today. How about {pfood}?", "Halfway through, and protein could use a hand. Plan it into your next meal.", "If you're wondering what to have next, go for something with protein."); }
        water(d, f, now); Aim.say(d, f, now); String t = f.any() ? f.text(now) : null; return t == null ? null : done(d, f, now, t);
    }
    private static void water(Data d, Friend f, int now) { int m = Dates.mod(now, 1440); f.add(d.water && m >= 600 && d.water(day(now)) < d.glasses * Math.min(1, (m - 480) / 840.0) * .5, 12, "Had some water lately? A glass now would be well timed.", "Little water break? Your glass is missing you.", "If you're a bit tired or headachy, start with a glass of water.", "Your water's a bit behind today. One glass now and you're catching up."); }
    private static String[] fast(Data d, Friend f, FastNote.Event e, int now) {
        String[] w = FastNote.text(d, e); if (!d.coach) return w;
        if (e.kind == FastNote.GOAL) { String t = Praise.milestone(d, f, now, false, true); if (t != null) return done(d, f, now, t + " Now sit down and enjoy a good meal."); }
        return done(d, f, now, event(d, f, e, w, now));
    }
    /** The end of the day: congratulations when the goals were met, or nearly. Otherwise nothing. */
    private static String[] evening(Data d, Friend f, int now) { if (!Praise.on(d)) return null; String t = Praise.evening(d, f, now); return t == null ? null : done(d, f, now, t); }
    /** For "Show me one now". Not a real message, so it isn't counted as one. */
    static String[] sample(Data d, int now) {
        Friend f = new Friend(); f.start(now); f.turn = d.looks; Window w = Window.at(d, now); FastNote.Event e = new FastNote.Event(now, w.fasting ? FastNote.STAGE : FastNote.GOAL); if (d.fasting) return sample(d, e, now); int p = Math.min(2, Friend.part(now));
        return !d.coach ? Reminder.ALL[p][Dates.mod(d.looks, 50)] : new String[]{d.chat.sender(Coach.JOB), d.keto ? low(d, f, now) : food(d, f, p, FastNote.PLAIN, now)};
    }
    static String[] sample(Data d, FastNote.Event e, int now) { String[] w = FastNote.text(d, e); if (!d.coach) return w; Friend f = new Friend(); f.start(now); f.turn = d.looks; return new String[]{d.chat.sender(Coach.JOB), event(d, f, e, w, now)}; }
    /** One more try, a few hours after a message that got no answer. Never during a fast, and never in quiet hours. */
    static String[] followUp(Data d, Friend f, int now) {
        if (!f.due(now) || !d.coach || d.level <= Plan.QUIET || Plan.left(d, f, now) <= 0 || Coach.mid(d, now) || d.fasting && !FastNote.open(d, now) || last(d, now) >= f.sent) return null;
        int p = Friend.part(now); boolean same = f.sent / 1440 == day(now), none = d.on(day(now)).isEmpty(); f.about(d.chat);
        f.add(true, 3, "Me again{dear}! Only checking you saw my message. No rush.", "Did my last message get buried? It happens. I'm here whenever.", "No reply needed, but if you've got a minute, I'd love to hear how you are.", "I know, I know, two messages. I just like hearing from you.", "Hope everything's okay. Say hi when you get a chance.");
        f.add(none || !new Today(d, now).full, 3, "Quick follow-up{dear}. Did you get something to eat?", "Still curious what you had! One word is enough for me.", "If you haven't eaten yet, let this be your sign to have something.");
        f.add(same && none && p == 1, 4, "Didn't hear back, so I'm just making sure you've had some food today.", "How's the day going? Don't skip lunch on my account."); f.add(same && p == 2, 4, "Long day? Tell me one thing you ate and we'll call it even.", "Before you put your feet up, how did you eat today?");
        f.add(!same, 5, "Didn't catch you last night. How are you this morning?", "We missed each other yesterday! New day, clean plate{dear}.", "Yesterday got away from us, and that's fine. What's on the menu today?");
        if (d.keto) f.add(true, 4, "Hope keto's treating you well. How's your energy?", "How's the low-carb life today? Tell me the good and the bad.");
        f.counts(now); return done(d, f, now, f.pick());
    }

    // ---------------------------------------------------------------- about food
    private static final String[][] USUAL = {
        {"What's for breakfast? I'm living through you here.", "Did you get something to eat before the day took off?", "Coffee first, I know. What came after?", "Start the day with me? Tell me what you had.", "A good breakfast doesn't have to be fancy. What was yours?", "What did the fridge give you this morning?", "Anything in your stomach yet? If not, go get something, I'll wait.", "Fresh day, fresh page. What's the first thing on it?", "Not hungry in the mornings? That's okay. Just tell me when you do eat."},
        {"Lunchtime! Please say you're having more than a coffee.", "What's on your plate? Or in your hand, or in your car.", "Take a proper break if you can. You've earned a sit-down lunch.", "How's your day going? Have you had anything since this morning?", "Leftovers, sandwich or something new? I like hearing about all of them.", "Don't let a busy day eat your lunch. Did you get some?", "Lunch report, please! Good, bad or boring.", "Halfway through the day. Food, water, a deep breath. Which one do you need most?"},
        {"What's cooking? I can almost smell it from here.", "Dinner's the best part of the day. What did you have?", "You fed yourself today, one way or another. Tell me how it ended.", "Takeout or homemade? No wrong answers.", "Before you get comfy, what was for dinner?", "How was today? Start with the food and work backwards.", "Hope you got something warm in you tonight.", "Did you cook, or did someone cook for you? Both sound good to me.", "One last entry and the kitchen's closed. What was dinner?"}};
    private static String food(Data d, Friend f, int p, int kind, int now) {
        int t = day(now), dow = Dates.dow(t), run = 0; List<Data.Entry> on = d.on(t), y = d.on(t - 1); while (!d.on(t - 1 - run).isEmpty()) run++; int last = last(d, now), gap = last == Integer.MIN_VALUE ? 0 : t - day(last); int[] c = Dates.parts(t); double[] sum = d.sum(t - 1); boolean[] had = new boolean[4]; for (Data.Entry e : y) had[e.meal] = true;
        f.about(d.chat); f.fact("run", "" + run); f.fact("gap", gap + " days"); f.fact("day", DAYS[dow]);
        List<String> l = new ArrayList<String>(); String yes = null; double most = -1; for (Data.Entry e : d.log) if (e.meal == p && e.day() < t && e.day() >= t - 21 && e.kcal >= 20) { String n = Friend.plain(e.name, true); l.add(n); if (e.day() == t - 1 && n != null && e.kcal > most) { most = e.kcal; yes = n; } }
        f.fact("usual", Friend.most(l, 3)); f.fact("yesterday", yes); String now1 = null; most = 20; for (Data.Entry e : on) if (e.kcal >= most && now - e.at >= 60) { String n = Friend.plain(e.name, true); if (n != null) { now1 = n; most = e.kcal; } } f.fact("earlier", now1);
        f.missing(now); boolean waiting = f.sent > f.seen && day(f.sent) == t; f.add(waiting && f.quiet(now) < 2 && !new Today(d, now).full, 10, "I didn't hear from you earlier, so I'm trying again. How are you doing?", "Missed you earlier! Have you had something to eat?", "Second try{dear}! If you only tell me about one meal today, make it this one.", "Busy day? Don't forget to feed yourself in there.");
        if (kind == FastNote.FED_NOW) { f.add(true, 6, FastNote.FED); f.add(true, 6, "Your fast's behind you, so go eat something lovely. You did well.", "Kitchen's open{dear}! What are you having first?", "That's your fast done. Take your time with this meal, and tell me about it after.", "Something with protein first, and then whatever you've been dreaming about."); return f.text(now); }
        if (kind == FastNote.LOW_NOW) { boolean k = carries(d, f, now); f.add(true, k ? 16 : 5, FastNote.LOW[p]); f.add(true, k ? 12 : 4, p == 0 ? new String[]{"Eggs again, or are you feeling creative?", "Low-carb breakfast sorted? Tell me what you found."} : p == 1 ? new String[]{"What did you find for lunch that isn't a sandwich?", "Low-carb lunch is the tricky one. How did you do?"} : new String[]{"What's for dinner, low-carb legend?", "Butter, cream, cheese. Dinner's looking good on your side of the table."}); }
        else { f.add(true, 2, Reminder.ALL[p]); f.add(true, 5, USUAL[p]); }
        f.add(true, 7, p == 0 ? new String[]{"Is it a {usual} kind of morning again?", "{usual} today, or are you switching it up?"} : p == 1 ? new String[]{"{usual} for lunch, or something new today?", "I'm guessing {usual}. Am I right?"} : new String[]{"Is it {usual} tonight, or did you go another way?", "My money's on {usual} for dinner. How close am I?"});
        f.add(true, 6, p == 0 ? new String[]{"You had {yesterday} yesterday morning. How about today?", "Yesterday started with {yesterday}. What's today's story?"} : p == 1 ? new String[]{"Yesterday's lunch was {yesterday}. Can today beat it?", "{yesterday} yesterday, and today?"} : new String[]{"Last night was {yesterday}. What did tonight bring?", "Any {yesterday} left from last night, or a brand new dinner?"});
        f.add(true, 6, "How did the {earlier} treat you? Ready for the next one?", "So far I've got {earlier}. What came after that?", "I saw the {earlier}. Good choice. What's next?");
        f.add(on.isEmpty() && p == 1, 6, "Nothing down yet today. Have you eaten? That's the bit I care about.", "The morning's a blank page over here. Did you have anything?"); f.add(on.isEmpty() && p == 2, 8, "I haven't seen any food from you today. Please tell me you ate something.", "Today's log is empty, and that's fine. Just make sure you're not. Had dinner?", "If today was too busy to log, no worries at all. Tell me about dinner and we'll call it a day.");
        f.add(had[0] && had[1] && had[2], 6, "You logged every meal yesterday. That's looking after yourself, right there.", "Full house yesterday, all three meals! How's today shaping up?");
        f.add(y.isEmpty() && gap == 2, 6, "Yesterday went by without a word, and that's allowed. How about today?", "Didn't see any food from you yesterday. I hope there was plenty of it.");
        f.add(d.protein > 0 && sum[1] >= d.protein * .9 && sum[0] >= d.kcal * .6, 5, "You got plenty of good protein in yesterday. Your muscles say thanks.", "Yesterday was a strong day for protein. Nicely done.");
        f.add(!d.fasting && had[0] && had[1] && had[2] && sum[0] < d.kcal * .5, 9, "Did you get enough to eat yesterday? It looked a bit light. Have a good filling meal today, okay?", "I'd love to see a bit more food on your plate today. You need the fuel.");
        f.add(sum[0] > d.kcal * 1.15, 6, "Yesterday's done and it doesn't need fixing. Just eat like normal today.", "Hope yesterday's food was worth it! Regular day today, nothing to make up for.");
        f.add(run >= 3, 5, "{run} days in a row of telling me what you eat. I feel very trusted.", "You've logged {run} days running. That takes more patience than people think.", "{run} days of this! You must know your own habits pretty well by now.");
        f.add(gap >= 3, 9, "It's been {gap} since you logged anything. No catching up needed, just tell me about today.", "Your log's been resting, and that's fine. Want to wake it up with one meal?", "Whatever you ate while you were away is between you and the plate. Shall we start again?");
        f.add(d.log.isEmpty(), 20, "Shall we put your first meal in the log? Anything at all, even a coffee.", "I'm all set up and ready for your first meal. What did you have?");
        f.add(dow == 1, 3, "Monday! Be nice to yourself and eat something you like."); f.add(dow == 5, 3, "It's Friday{dear}! Anything fun on the menu?", "End of the week, you made it. What are you treating yourself to?"); f.add(dow == 0 || dow == 6, 3, "Weekend food is the best food. What have you got?", "Happy {day}! Eating with people today, or a quiet one?", "It's {day}, so take your time and enjoy your meal.");
        f.add(c[1] == 1 && c[2] == 1, 30, "Happy new year{dear}! No food rules today, just good company and something tasty.", "New year, and you're already good enough. What are you having today?"); f.add(c[1] == 12 && c[2] >= 24 && c[2] <= 26, 20, "It's a day for good food and good people. Enjoy every bite, and log it or don't.", "Seconds are allowed today, I checked. Have a lovely time{dear}.");
        if (p == 0) Praise.morning(d, f, t); Insight.say(f, d, new History(d, now), p, kind == FastNote.LOW_NOW); water(d, f, now); Aim.say(d, f, now); mood(d, f, t); return f.text(now);
    }
    private static void mood(Data d, Friend f, int t) { int ago = t - d.chat.moodDay; f.add(!d.chat.mood.isEmpty() && (ago == 1 || ago == 2), 14, "You've been on my mind since we last talked. Feeling any better?", "How are you holding up after the other day? Come and tell me.", "Never mind the log for a second. Are you doing okay?"); }
    static final String[] DAYS = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};

    // ---------------------------------------------------------------- about fasting
    /** At a mealtime in the middle of a fast. Nothing needs logging, and eating is always fine. */
    private static String waiting(Data d, Friend f, int p, int now) {
        Window w = Window.at(d, now); f.about(d.chat); if (now - w.from >= 720) { f.add(true, 1, "How are you feeling{dear}? If it's anything but fine, please eat. The timer can wait.", "You've come a good way. Check in with yourself: dizzy, shaky or unwell means it's time to eat.", "Water, and an honest look at how you feel. Good? Carry on. Not good? Go eat, and be proud anyway.", "No meal to log yet, and no medals for toughing it out. How are you doing, really?", "I'm right here with you. If you need to stop, stop. It all counts."); return f.pick(); }
        f.missing(now); if (carries(d, f, now)) f.add(true, 6, FastNote.KFAST); f.add(true, 4, FastNote.FASTED[p]); f.add(true, 4, "No food to log right now, so I'm only here for the company. How are you doing?", "You're partway through and doing fine. Got some water nearby?", "Everyone else is eating, I know. You're doing your own thing, and I'm with you.", "How's the hunger? If it's loud, a warm drink helps. If it's too loud, eat.", "Just popping in to say hi while you wait. What are you looking forward to eating?", "This bit goes faster with something to do. What's on your list today?"); mood(d, f, day(now)); return f.text(now);
    }
    private static String event(Data d, Friend f, FastNote.Event e, String[] w, int now) {
        String t = about(d, f, e, w, now); if (!carries(d, f, now) || now - Window.at(d, now).from >= 1080 && e.kind < FastNote.GOAL || t.contains("carb")) return t;
        String[] l = e.kind == FastNote.GOAL ? TAIL : WAITING; return t + " " + Fast.at(l, day(now));
    }
    private static String about(Data d, Friend f, FastNote.Event e, String[] w, int now) {
        Window at = Window.at(d, now); int m = now - at.from; String t = w[0], b = m >= 1080 && e.kind == FastNote.NEAR ? w[1] + " " + Fast.CARE : w[1]; if (m < 1080 && (e.kind == FastNote.STAGE || e.kind == FastNote.MORNING) && Dates.mod(day(now), 3) > 0) b = b.replace(Fast.ABOUT[Fast.stage(m)], Fast.at(Fast.FACT[Fast.stage(m)], day(now))); boolean q = t.endsWith("?") || t.endsWith("!") || t.endsWith("."); f.about(d.chat); f.fact("t", q ? t : t + "."); f.fact("b", b);
        if (m >= 1080 && e.kind != FastNote.GOAL && e.kind != FastNote.CLOSE) { f.add(true, 1, "{t} {b}", "How are you feeling{dear}? {t} {b}", "I'm keeping an eye on you{dear}. {t} {b}"); return f.pick(); }
        History h = new History(d, now); Today x = new Today(d, now); Insight.facts(f, d, h, Math.min(2, Friend.part(now))); f.fact("mealname", "your first meal"); boolean light = h.today.kcal > 0 && x.kcal < x.goal * .6;
        int y = d.fastOn(day(now) - 1); boolean did = y >= d.fastLen() - 30 && y < 1080;
        switch (e.kind) {
            case FastNote.STAGE: f.add(true, 1, "{t} {b}", "Quick update from your insides{dear}. {t} {b}", "Guess what? {t} {b}", "Something new is happening{dear}! {t} {b}", "I thought you'd like to know. {t} {b}", "You just moved along a stage. {t} {b}", "Here's a nice one. {t} {b}"); break;
            case FastNote.MORNING: f.add(true, 1, "{t} {b}", "Look what you did in your sleep{dear}. {t} {b}", "You were busy last night, and you didn't even notice. {t} {b}"); break;
            case FastNote.NEAR: f.add(true, 1, "{t} {b}", "I can nearly smell your next meal. {t} {b}", "Almost there{dear}! {b}", "The finish line's right there. {b}", "Not long now{dear}. {b}"); break;
            case FastNote.GOAL: f.add(h.proteinLow(), 4, "You did it! Start with protein today, since yesterday was a bit short. How about {pfood}?", "{t} Protein first today, because yesterday could have used more of it.", "Time to eat{dear}! Eggs, fish, chicken or tofu first. Yesterday was light on protein."); f.add(d.keto && h.y.over, 4, "{t} Yesterday ran over on carbs, so a plain low-carb first meal is a nice way back.", "All done! Eggs, fish or avocado first, and yesterday's carbs are behind you."); f.add(h.eatsLight(), 4, "{t} You've been eating lightly this week, so make this a proper meal, and have another one later.", "Time to eat, and please don't hold back. This week's been light on food."); f.add(d.keto && h.lowfood != null, 1, "{t} Something you know works: {lowfood}. {b}"); f.add(true, 1, "{t} {b}", "You did it{dear}! {b}", "And that's that, all done! {b}", "Time to eat{dear}! {b}", "Stop the clock! {b}", "I knew you'd be fine. {b}"); f.add(did, 1, "Another one finished{dear}. {b}", "Same as yesterday, right on time. {b}"); break;
            case FastNote.CLOSE: f.add(h.today.any && d.protein > 0 && h.today.protein < d.protein * .6 && !x.full, 5, "{t} There's still time for a bit of protein. How about {pfood}?", "{t} Today's been light on protein, so make that your last bite.", "Half an hour left. Some eggs, yogurt or fish now would round off a day that's short on protein."); f.add(x.full, 4, "{t} You've eaten well today, so there's nothing left to do but relax.", "{t} You're well fed for this one{dear}.", "{t} Good day of eating behind you. Put your feet up."); f.add(light && !x.full, 4, "{t} Today's been a small one for food. Please have something filling before you stop.", "{t} You haven't had much today. If there's room, eat a bit more first."); { boolean dinner = false; for (Data.Entry e2 : d.on(day(now))) dinner |= now - e2.at <= 180; f.add(!dinner && !new Today(d, now).full, 3, "Have you had dinner yet{dear}? {t} {b}", "If dinner's still on its way, now's a good time. {t} {b}", "What's for dinner tonight? {t} {b}", "Don't go to bed hungry, okay? {t} {b}"); }
                f.add(true, 1, "{t} {b}", "Little heads up{dear}. {t} {b}", "Last call from the kitchen! {t} {b}", "How was today's food? {t} {b}"); break;
        }
        return f.pick();
    }

    // ---------------------------------------------------------------- about keto
    private static String low(Data d, Friend f, int now) {
        int t = day(now), days = d.ketoDays(t), p = Friend.part(now); Window w = Window.at(d, now); boolean fast = d.fasting && w.fasting && now - w.from >= 240, over = d.net(t) > d.ketoLimit + .05, y = !d.on(t - 1).isEmpty(), yover = y && d.net(t - 1) > d.ketoLimit + .05;
        f.about(d.chat); f.fact("run", "" + days); List<String> l = new ArrayList<String>(); for (Data.Entry e : d.log) if (e.day() < t && e.day() >= t - 21 && e.kcal >= 50 && e.net() <= 5) l.add(Friend.plain(e.name, true)); f.fact("usual", Friend.most(l, 3));
        if (over) { f.add(true, 1, FastNote.OFF); f.add(true, 1, "A few extra carbs today? Welcome to the club. Next meal's a fresh start.", "Bread happens. I like you exactly the same amount.", "You went over a bit today, and the world's still turning. Low-carb at your next meal and that's it, done."); return f.text(now); }
        f.missing(now); if (!fast) Insight.say(f, d, new History(d, now), Math.min(2, p), true); if (fast) f.add(true, 6, FastNote.KFAST); f.add(true, days < 5 ? 5 : 3, days < 5 ? FastNote.FIRST : FastNote.KETO);
        f.add(true, 3, "How's keto treating you today? You can tell me the truth.", "What's your favourite low-carb thing lately? I'm collecting ideas.", "You've turned down more bread than most people I know. How are you feeling?", "Somewhere there's a doughnut with your name on it, and you walked past it. Or you didn't, and that's fine too.", "Drink something, eat something with fat and flavour, and have a good day.", "This isn't the easiest way to eat, and you're doing it anyway. I see you.", "Got something low-carb ready for when you're hungry later?", "Two things today: water, and a pinch of salt on your food if your doctor's fine with that.");
        f.add(p == 0, 3, "What's the low-carb plan for today? Even half a plan counts.", "Morning's the easy part. What have you got for later?"); f.add(p == 2, 3, "How did today go, carb-wise? Any surprises?", "Evening snacks are where the carbs hide. Cheese and olives are on your side.");
        f.add(true, 5, "You and {usual}, name a better team.", "When in doubt, {usual}. It's never let you down.", "{usual} again today? If it works, it works.");
        f.add(yover, 8, "Yesterday had a few more carbs in it, and that's life. Today's a clean start.", "However yesterday went, you didn't undo anything. Back to it when you're ready."); f.add(y && !yover, 5, "Yesterday was right on track. Whatever you did, do that again.", "You kept it low yesterday, nicely done. How are you feeling today?");
        f.add(days >= 3, 6, "{run} days in a row under your limit. You make it look easy, and I know it isn't.", "{run} days running{dear}! How's your energy?", "That's {run} days now. Do you notice a difference yet?"); f.add(days >= 7 && days % 7 == 0, 20, "{run} days in a row! That's whole weeks of saying no thanks to toast. I'm so proud of you{dear}.", "{run} days{dear}! Take a second to enjoy that one.");
        f.add(!y && !d.log.isEmpty(), 5, "I didn't see any food from you yesterday. All good? Did you eat?", "Yesterday was a mystery to me. How's keto going?"); mood(d, f, t); return f.text(now);
    }

    // ---------------------------------------------------------------- in the chat, where numbers are fine
    /** Follows a notification to log food that was opened. */
    static String next(Data d, Friend f, int now) {
        int t = day(now), n = d.on(t).size(); double[] s = d.sum(t), y = d.sum(t - 1); long left = Math.round(d.kcal - s[0]); f.about(d.chat); f.fact("n", n == 1 ? "1 thing" : n + " things");
        Today x = new Today(d, now); Insight.tell(f, d, new History(d, now), x); if (x.full) { f.fact("cal", Data.big(x.kcal)); f.fact("goal", Data.big(x.goal)); f.add(true, 3, "You've had {cal} calories today, so your goal of {goal} is about covered. How are you feeling?", "I've got {n} from you today, {cal} calories in all. Nothing more you need to do, unless you're still hungry.", "That's {cal} calories so far, with a goal of {goal}. If you're hungry, eat. If not, enjoy the rest of your day."); return f.pick(); }
        if (n > 0) { f.fact("left", left > 100 ? Data.big(left) : null); f.add(true, 3, "You've added {n} today. Is there anything else?", "Today's log is coming along nicely. What did I miss?", "I've got {n} from you today. How are you feeling, full or still hungry?"); f.add(true, 3, "You've still got about {left} calories for today, so there's plenty of room for something good."); f.add(d.protein > 0 && s[1] < d.protein * .5 && Dates.mod(now, 1440) >= 840, 3, "Something with a bit of protein next would be great. Eggs, yogurt, beans, whatever you like."); return f.pick(); }
        String big = null; double k = 100; for (Data.Entry e : d.on(t - 1)) if (e.kcal > k) { String q = Friend.plain(e.name, true); if (q != null) { big = q; k = e.kcal; } } f.fact("big", big);
        f.add(true, 3, "Nothing's in the log yet, so whenever you like. What have you had?", "Tell me one thing you had today and we'll go from there.", "What sounds good right now? Let's start with that.", "Have you eaten yet? Food first, log second."); f.add(true, 3, "Yesterday's highlight was the {big}, if you ask me. What's today's?", "I still remember that {big} from yesterday. What are we having today?");
        f.add(d.protein > 0 && y[0] > 0 && y[1] < d.protein * .5, 3, "Yesterday was a little low on protein. Eggs, chicken, beans or yogurt would be a nice place to start today."); f.add(y[0] > d.kcal * 1.15, 3, "Yesterday was a bigger day, and there's nothing to make up for. Just eat when you're hungry today."); return f.pick();
    }
    /** "How was yesterday?" */
    static String yesterday(Data d, int now) {
        int t = day(now) - 1; List<Data.Entry> l = d.on(t); if (l.isEmpty()) return "I don't have anything down for yesterday. If you remember some of it, you can still add it. If not, let it go, today's what counts.";
        double[] s = d.sum(t); boolean[] had = new boolean[4]; for (Data.Entry e : l) had[e.meal] = true; int meals = (had[0] ? 1 : 0) + (had[1] ? 1 : 0) + (had[2] ? 1 : 0); String a = "You had " + Data.big(s[0]) + " calories and " + Data.big(s[1]) + " g of protein yesterday. "; double net = d.net(t); if (d.keto) a += "Net carbs were " + Keto.g(net) + (net <= d.ketoLimit + .05 ? ", inside your limit. " : ", a bit over, and that's okay. ");
        if (s[0] < d.kcal * .5) return a + (meals < 3 && !d.fasting ? "I think a meal or two didn't make it into the log. If that really was everything, please eat a bit more today." : "That's quite low. Please have a proper, filling meal today. If eating's been hard lately, a doctor or someone you trust can help.");
        if (s[0] > d.kcal * 1.15) return a + "That's more than you'd planned, and one day like that changes nothing. Eat normally today, no skipping.";
        if (d.protein > 0 && s[1] < d.protein * .6) return a + "A good day. A little more protein today would make it even better.";
        return a + "That's a really good day" + d.chat.dear() + ". Well done.";
    }
}
