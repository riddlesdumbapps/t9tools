package com.t9tools.nutrition;

import java.util.*;

/**
 * The messages that go with the fasting and eating windows, and the words for keto. Everything is worked out again from the hours and the log
 * each time, so eating, changing the hours or turning the timer off changes what comes next. Nothing is sent in quiet hours, and
 * nothing ever asks anyone to fast past the end of their window. How many there are in a day is up to Plan.
 */
final class FastNote {
    static final int STAGE = 0, MORNING = 1, NEAR = 3, GOAL = 4, CLOSE = 6;      // GOAL: the eating window opens
    /** at: when to show it. nr: its place in this fast, so that two in one fast don't match. */
    static final class Event { int at, kind, nr; Event(int a, int k) { at = a; kind = k; } }

    static boolean open(Data d, int at) { int m = Dates.mod(at, 1440); return d.noteFrom == d.noteTo || (d.noteFrom < d.noteTo ? m >= d.noteFrom && m <= d.noteTo : m >= d.noteFrom || m <= d.noteTo); }
    /** This time, or when quiet hours end. */
    static int wait(Data d, int at) { return open(d, at) ? at : at + Dates.mod(d.noteFrom - Dates.mod(at, 1440), 1440); }

    /** Everything for the fast that started last and for the next one. */
    static List<Event> plan(Data d, int now) {
        List<Event> all = new ArrayList<Event>(); if (!d.fasting || d.level == Plan.OFF) return all;
        Window w = Window.at(d, now); one(d, all, w.start, w.from, w.early); one(d, all, w.next, w.next, false);
        Collections.sort(all, new Comparator<Event>() { @Override public int compare(Event a, Event b) { return a.at - b.at; } }); return all;
    }
    /** The eating window opens, and it closes soon. With Quiet it's only the second, and with Chatty there's also some company along the way. */
    private static void one(Data d, List<Event> all, int start, int from, boolean early) {
        List<Event> r = new ArrayList<Event>(); int end = start + d.fastLen(), next = start + 1440, goal = wait(d, end); boolean close = open(d, start - 30);
        if (close) r.add(new Event(start - 30, CLOSE)); if (!early && goal <= next - 90 && (d.level != Plan.QUIET || !close)) r.add(new Event(goal, GOAL));
        if (!early && d.level == Plan.CHATTY) {
            int missed = Integer.MIN_VALUE, st = Integer.MIN_VALUE; for (int i = 2; i < Fast.N; i++) { int a = from + Fast.FROM[i] * 60; if (a > end - 30) break; if (open(d, a)) { if (st == Integer.MIN_VALUE && i > 2) st = a; } else missed = wait(d, a); }
            int first = missed != Integer.MIN_VALUE && missed <= end - 90 ? missed : st <= end - 90 ? st : Integer.MIN_VALUE; if (first != Integer.MIN_VALUE) r.add(new Event(first, first == missed ? MORNING : STAGE));
            if (open(d, end - 60) && end - 60 >= from + 240 && (first == Integer.MIN_VALUE || end - 60 - first >= 90)) r.add(new Event(end - 60, NEAR));
        }
        Collections.sort(r, new Comparator<Event>() { @Override public int compare(Event a, Event b) { return a.at - b.at; } });
        for (int i = 0; i < r.size(); i++) r.get(i).nr = i; all.addAll(r);
    }

    static final String[] WHAT = {"a new stage of your fast", "a morning update", "", "nearly there", "your eating window opens", "", "your eating window closes soon"};
    static String[] text(Data d, Event e) {
        Window w = Window.at(d, e.at); int m = e.at - w.from, st = Fast.stage(m), day = (w.start - Dates.mod(w.start, 1440)) / 1440, n = day * 5 + e.nr, h = m / 60; String hours = h + " hours in";
        switch (e.kind) {
            case MORNING: { int c = Dates.mod(e.at, 1440); return new String[]{c >= 240 && c < 720 ? "Good morning! " + hours : hours + " already", (c >= 240 && c < 720 ? "While you slept, you reached \u201c" : "During your quiet hours you reached \u201c") + low(Fast.STAGE[st]) + "\u201d. " + Fast.ABOUT[st]}; }
            case NEAR: return new String[]{"Less than an hour to go", Fast.at(NEARLY, day)};
            case GOAL: return new String[]{"Your fasting window is over", d.keto && Dates.mod(day, 3) == 0 ? "Ease into a healthy meal. Eggs, fish, avocado or greens are gentle and low in carbs." : Fast.at(OPENS, day)};
            case CLOSE: return new String[]{"Your fast starts at " + Reminder.clock(d.fastStart), Fast.at(Fast.fits(CLOSES, d, e.at), day)};
            default: return new String[]{hours + ": " + low(Fast.STAGE[st]), Fast.ABOUT[st] + " " + (h >= 18 ? Fast.CARE : Fast.at(SMALL, n))};
        }
    }
    static String low(String s) { return Character.toLowerCase(s.charAt(0)) + s.substring(1); }
    static final String[] OPENS = {
        "Ease into a healthy meal, and take your time. You did well.",
        "Your eating window is open. Start with something light, and enjoy it.",
        "Well done! A bit of protein and some vegetables are a kind way to begin.",
        "You made it! Small bites first, and let your stomach catch up.",
        "Time to refuel. What have you been looking forward to?",
        "Your body did good work. Now give it something good to work with.",
        "Soup, eggs or yogurt are gentle first bites. The rest can follow.",
        "Sit down for this one if you can. You earned a proper meal.",
        "Nicely done. Drink some water, then enjoy your food.",
        "That's another fast finished. Be proud, and then be fed."};
    static final String[] CLOSES = {
        "Half an hour left in your eating window. If you're still hungry, have something filling.",
        "Half an hour to go. Finish up comfortably, there's no need to hurry.",
        "Your eating window closes in half an hour. Did you get enough today? If not, now's a good time.",
        "Half an hour left. A little protein now can make the night easier.",
        "Half an hour to enjoy the last of dinner. A glass of water rounds it off nicely.",
        "Your eating window is winding down. Running late with dinner? That's fine too."};
    private static final String[] SMALL = {"Nicely done.", "You're doing great.", "Keep that water close.", "One step further.", "Look at you go.", "Steady and strong.", "Proud of you."};
    private static final String[] NEARLY = {"What sounds good for your meal? Now's a nice time to plan it.", "You can see the finish from here. Well done for getting this far.", "The last little stretch. Maybe start getting your meal ready.",
        "So close! Something with protein and vegetables makes a lovely landing.", "Nearly done, and you did it calmly. Your meal is going to taste great."};

    // ---- keto
    static final String[][] OFF = {
        {"One day is just one day", "You went a little over today, and that's okay. Low-carb at your next meal and you're on your way back."},
        {"Still on your side", "A few extra carbs don't undo your progress. Pick it up again whenever you're ready."},
        {"Enjoyed something today?", "Good. Most people are back in ketosis within a few days. No need to make up for it."},
        {"Tomorrow is wide open", "Today went over your limit. It happens to everyone who does keto for real."}};
    static final String[][] KFAST = {
        {"Keto and fasting together", "Your body is good at using fat already, which can make a fast feel smoother. Water and a little salt help."},
        {"Planning your next meal?", "Eggs, fish, avocado and greens make a gentle, low-carb way to end your fast."},
        {"A quiet advantage", "After low-carb meals, ketones tend to rise sooner in a fast. Your body had a head start."},
        {"How are you feeling?", "Fasting and keto both use up water and salt. If you feel light-headed, drink something, and eat if it doesn't pass."}};
    static final String[][] FIRST = {
        {"The first days are the hardest", "Your body is learning to run on fat. Be patient with it, and with yourself."},
        {"Feeling a bit foggy?", "That's common in the first week and usually passes. Water, rest and a cup of broth can help."},
        {"You're teaching your body something new", "It usually takes two to four low-carb days to reach ketosis. You're on your way."},
        {"A craving is only a visitor", "It'll leave on its own. A few nuts or some cheese can help it along."},
        {"Make it easy on yourself", "Keep low-carb food where you can see it. The rest can live in the back of the cupboard."},
        {"Water, then more water", "You lose more of it when you start keto. A bottle nearby makes a real difference."},
        {"Every low-carb meal counts", "Each one uses up a bit more stored sugar. That's how ketosis begins."},
        {"Simple is good", "Eggs, meat, greens, cheese. It doesn't have to be fancy to work."}};
    static final String[][] KETO = {
        {"Look at you, keeping it low", "Keto takes thought, and you've been giving it some. Nice work."},
        {"Sneaky carbs", "Sauces, dressings and drinks are where they like to hide. A quick scan tells you."},
        {"Greens are your friends", "Spinach, broccoli and zucchini bring fibre and barely any carbs."},
        {"A good day for salmon", "Or sardines, or tuna. Fish is a tasty way to get good fats."},
        {"Fibre keeps things moving", "Avocado, chia seeds and leafy greens all help, and they're low in net carbs."},
        {"Eating out later?", "Swap the fries or rice for a salad or vegetables, and enjoy the company."},
        {"Steady does it", "You don't have to think about the whole month. Just the next meal."},
        {"Olive oil on everything", "It's kinder to your heart than lots of butter, and it makes vegetables taste great."},
        {"Bored of eggs?", "Try them baked in half an avocado, or turned into egg salad. Same food, new mood."},
        {"You've made this a habit", "It used to take effort. Notice how much more natural it is now."},
        {"Snack drawer check", "Nuts, olives, cheese or jerky without sugar. Future you will be grateful."},
        {"Take a sip", "Keto uses up more water. A glass now is a small kindness to yourself."},
        {"Leg cramps?", "Water and salt can help, unless you've been told to limit salt. If they stay, ask a pharmacist."},
        {"Keto friendly comfort food", "Cauliflower mash, a bunless burger, chicken with crispy skin. Cozy still counts."},
        {"You read labels now", "That's a skill, and it'll be useful for the rest of your life."},
        {"Something crunchy?", "Celery, cucumber or a handful of almonds will do the trick."},
        {"Low-carb doesn't mean low fun", "Berries and cream make a lovely dessert, and a small bowl usually fits."},
        {"How's your energy?", "Many people feel more even through the day on keto. Notice what it's like for you."},
        {"Cook once, eat twice", "A little extra chicken or beef tonight makes tomorrow's low-carb lunch easy."},
        {"Be proud of the quiet wins", "Passing on the bread basket is one of them. Nobody claps, but I noticed."},
        {"Variety helps", "Different vegetables bring different good things. Try one you haven't had this week."},
        {"Doing this for a reason", "Whatever yours is, it's a good one. You're looking after it today."},
        {"A gentle check", "If you're planning to stay on keto for months, your doctor can keep an eye on your cholesterol with you."}};

    // ---- the meal reminders, when fasting or keto is on
    /** In the middle of a fast nothing needs logging, so these say so. */
    static final String[][][] FASTED = {{
        {"Good morning, you're still fasting", "Nothing to log yet, so enjoy the quiet. A glass of water is a lovely way to start."},
        {"Breakfast can wait today", "You're partway through your fast and doing well. I'll keep the log warm for you."},
        {"Morning! You slept through the easy part", "Your body has been running on its own supply all night. Nicely done."},
        {"Black coffee counts as nothing", "So does plain tea. Have one if you like, your fast carries on."},
        {"A calm morning to you", "No food to log just now. See how you feel, and take it as it comes."},
        {"Your fast says good morning", "Hunger is often lower in the morning. Let that carry you a little way."},
        {"Up and at it", "Your body woke up already using stored energy. That's a good start to a day."},
        {"Nothing on the plate, plenty on the go", "You're fasting, so there's nothing to add yet. Have a good morning."}},{
        {"Your fast is still going", "Lunch isn't on the list just yet. Take a walk or get some water while others eat."},
        {"Mid-day, mid-fast", "Hunger may knock around noon. It tends to leave again on its own."},
        {"Nothing to log, lots to be proud of", "You're still going, and you're doing it at your own pace."},
        {"Lunchtime for some", "For you it's water time. If you feel unwell, eat, and log it whenever you like."},
        {"A steady afternoon", "Your body is running on what it saved. Give it water and an easy hour."},
        {"Still here with you", "No meal to add yet. Think about what would taste good when you're done."},
        {"The middle is the long bit", "Something to keep your hands busy makes it shorter. You're doing great."},
        {"Checking in, not checking up", "How do you feel? Good means carry on. Not good means it's time to eat."}},{
        {"An evening fast", "Nothing to log for now. Something warm to drink makes it cozier."},
        {"Your fast is still running", "Evenings can be the hungriest part. A walk, a show or an early night helps."},
        {"Quiet kitchen tonight", "You're in the middle of a fast and doing well. Be gentle with yourself."},
        {"No dinner to log yet", "I'll be here when there is. Until then, put your feet up."},
        {"You're keeping your promise", "To yourself, which is the best kind. If you need to eat, that's fine too."},
        {"Evening check-in", "Still fasting, still going strong. Drink some water before bed."},
        {"Let the evening carry you", "A bath, a book, a good chat. The hours go by themselves."},
        {"Soft landing ahead", "Sleep will do the next part for you. Well done today."}}};
    static final String[][] FED = {
        {"Your fast is done", "Eat when you're ready, and log it when you're finished. You earned this one."},
        {"Goal behind you, meal ahead of you", "Had something already? Add it, and the timer starts fresh."},
        {"Time for some food", "You finished your fast. A good meal is the next step, and then a quick entry."},
        {"What are you having?", "Your fast is complete, so enjoy your meal and tell your log about it."}};
    static final String[][][] LOW = {{
        {"Eggs this morning?", "A keto classic. However you had them, pop them in your log."},
        {"Good morning, low-carb hero", "What did you start with today? Add it and see what's left for later."},
        {"Bulletproof, black or with cream?", "Coffee counts if there's something in it. Add yours in a few seconds."},
        {"A fresh count of carbs", "It starts at zero every morning. Log your first bite and you're rolling."},
        {"Bacon, avocado, cheese", "Three fine ways to begin. Which one was it?"},
        {"No toast, no problem", "Tell your log what you had instead."},
        {"Yogurt with berries?", "Check the label once and scan it. After that it's quick every time."},
        {"Morning check-in", "Logging early makes it easier to stay under your limit tonight."},
        {"Not hungry yet?", "That's common on keto. Log when you eat, and enjoy your morning."},
        {"You know what works for you", "Add this morning's breakfast and keep the good thing going."}},{
        {"How was your low-carb lunch?", "Add it now, and you'll know what you've got left for dinner."},
        {"Lettuce wrap or big salad?", "Dressings can hide a few carbs, so log that too if you can."},
        {"Bunless and proud", "Whatever lunch was, it belongs in your log."},
        {"Leftover chicken for the win", "Quick, easy and low in carbs. Add it in."},
        {"Mid-day carb check", "One entry and you'll see how the rest of the day looks."},
        {"Something new for lunch?", "Scan the label before it goes in the bin. Your log does the net carbs for you."},
        {"Halfway through the day", "You're keeping an eye on things, and that's what makes keto work."},
        {"Cheese is a food group today", "Log your lunch, cheese and all."},
        {"Had a few more carbs than planned?", "Log it anyway. Knowing is more useful than guessing, and it's no big deal."},
        {"Snack or lunch?", "Nuts add up quietly. A quick entry keeps your count honest and easy."}},{
        {"What was for dinner?", "Add it and see your net carbs for the whole day."},
        {"Steak, salmon or stir-fry?", "All good answers. Your log would like to know."},
        {"Vegetables count, in a good way", "Fibre comes off your net carbs. Log your greens and see."},
        {"Finishing the day low", "One more entry and you can see how it all came together."},
        {"A square of dark chocolate?", "It might fit just fine. Log it and find out."},
        {"Cauliflower did it again", "Rice, mash or pizza crust, it can be anything. Add tonight's version."},
        {"However today went", "Log your dinner and call it done. Tomorrow's count starts at zero."},
        {"Good evening", "You looked after yourself today. Dinner is the last thing to add."},
        {"Anything left in your limit?", "Log dinner first, then see if there's room for a little something."},
        {"Tomorrow's lunch is in the pan", "If there are leftovers, you're set. Add tonight's plate now."}}};
    static final int PLAIN = 0, FASTED_NOW = 1, FED_NOW = 2, LOW_NOW = 3;
    /** What a meal reminder should be about right now. */
    static int kind(Data d, int now) { if (d.fasting) { Window w = Window.at(d, now); if (w.fasting && now - w.from >= 120) return FASTED_NOW; if (!w.fasting && !w.ate && now - w.end <= 150) return FED_NOW; } return d.keto ? LOW_NOW : PLAIN; }
    /** Words for a meal reminder that suit fasting or keto. Null means the usual ones are right. */
    static String[] meal(Data d, int part, int now, int day) {
        if (d.fasting) {
            Window w = Window.at(d, now); boolean fast = w.fasting && now - w.from >= 120, opened = !w.fasting && !w.ate && now - w.end <= 150;      // just after the start, dinner may still want logging
            if (fast) return FASTED[part][Dates.mod(day, 8)];
            if (opened) return FED[Dates.mod(day + part, FED.length)];
        }
        return d.keto ? LOW[part][Dates.mod(day, 10)] : null;
    }
}
