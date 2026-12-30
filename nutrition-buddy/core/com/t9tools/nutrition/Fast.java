package com.t9tools.nutrition;

import java.util.*;

/**
 * Fasting stages and the coach. The hours are typical, not exact. Where they come from:
 * the fed state lasts up to about four hours (StatPearls; Lumen Learning, metabolic states of the body); after that the liver's
 * stored sugar does most of the work and is mostly used by about 24 hours (StatPearls NBK534877; Physiol Rev 2018, PMC6170977);
 * the switch to fat and ketones usually starts somewhere past 12 hours (Anton et al., Obesity 2018) and depends on the person and
 * the last meal, a low-carb one bringing ketones sooner (PMC11998415); hunger follows mealtimes and eases again (Natalucci 2005);
 * more salt and water are lost early on (PMC7221140); thinking holds steady in short fasts (Psychol Bull 2025).
 * Nobody has shown at what hour autophagy picks up in people, so the app says so and gives it no stage.
 * Fasting windows stop at 22 hours. In the eating window every message is about eating well, and none hurries anyone.
 */
final class Fast {
    static final int N = 7;
    static final int[] FROM = {0, 2, 4, 8, 12, 16, 20};
    static final String[] STAGE = {"Digesting", "Settling down", "Using stored sugar", "Drawing on more fat", "The switch begins", "Deeper into fat", "The long stretch"};
    /** From the orange that stands for carbs to the purple that stands for fat, the way the body's fuel changes. */
    static final int[] COLOR = {0xFFF47230, 0xFFE66A50, 0xFFD5626E, 0xFFBF5B8C, 0xFFA555AA, 0xFF8850C6, 0xFF6A4CE2};
    static final String[] ABOUT = {
        "Your body is using the food from your last meal.",
        "Blood sugar and insulin are easing back down after your meal.",
        "Digestion is winding down, so your liver releases sugar it had put aside.",
        "Insulin is low now, and your body is letting more fat out of storage.",
        "Stored sugar is running lower, and your liver starts turning more fat into ketones.",
        "Fat is covering more of your energy, and ketones often keep rising.",
        "Your liver's stored sugar is getting low. It's a good time to plan your next meal."};
    static final String[] BODY = {
        "Food is broken down and its sugar moves into your blood. Insulin helps your cells take it in, and some is stored in your liver and muscles for later.",
        "The rush from your meal is passing. Your blood sugar and insulin come back down while the last of the food is absorbed.",
        "About four hours after eating, your body changes from storing energy to spending it. Your liver releases stored sugar to keep your blood sugar steady.",
        "With insulin low, fat cells release more fat and your muscles burn it. Your liver still supplies sugar, and makes some new sugar as well.",
        "Many people begin what scientists call the metabolic switch somewhere past 12 hours. Your liver turns fat into ketones, a fuel your brain can use too.",
        "Fat does more of the work and stored sugar does less. How far along you are depends on your last meal, how active you are, and you.",
        "The sugar stored in your liver is mostly used up by about 24 hours. Your body makes what it still needs, partly from protein, so a good meal matters soon."};
    static final String[] FEEL = {
        "Full and comfortable, and maybe a little sleepy after a big meal.",
        "Mostly normal. This is a quiet stage.",
        "A little hungry around your usual mealtime. It tends to come in waves and ease off again.",
        "Often you're asleep for this one. If you're awake, your stomach may rumble.",
        "Some people feel clear and steady, others feel hungry or a bit cranky. Both are normal.",
        "Hunger may come and go. You could feel chilly, tired or a little headachy.",
        "Tired, cold or low on energy is common. Take things a little slower."};
    static final String[] HELP = {
        "Enjoy your meal. Protein and fibre help you stay full for longer.",
        "Have a glass of water and carry on with your day.",
        "Water, black coffee or plain tea. A walk or something to do helps too.",
        "Sleep, if it's night. If it's day, keep a drink close by.",
        "Keep drinking, since you lose more water and salt now. Stand up slowly.",
        "Water, an easy pace, and a thought about what you'd like to eat.",
        "Plan a gentle meal with protein. Stopping early is always fine."};
    static final String CARE = "Dizzy, shaky or unwell? Please eat. The timer can wait.";

    /** Things worth knowing, for each stage. The coach and the notifications take turns through them. */
    static final String[][] FACT = {{
        "Your body is topping up its stores right now. That's the energy you'll use later.",
        "Your blood sugar usually peaks within an hour or two of eating. It's all part of a normal meal.",
        "A meal with protein and fibre leaves your stomach more slowly, which can make the next stretch easier.",
        "Nothing to do in this part. Your body is busy so you don't have to be.",
        "Your muscles and liver both keep a supply of sugar. This meal is filling them up.",
        "A short walk after eating helps your muscles soak up some of that sugar."},{
        "Insulin is on its way back down. That's what lets your body use its stores later.",
        "Your small intestine is still taking in the last of your meal. You're well fed for now.",
        "Not much to feel in this stage. Your body is quietly getting ready to change over.",
        "Thirst can feel a lot like hunger. A glass of water is a good way to find out.",
        "Your blood sugar is gliding back to where it started. Smooth work, body.",
        "You're between storing energy and spending it. The change comes at around four hours."},{
        "Your liver is feeding your blood a steady trickle of sugar. It does this every night while you sleep.",
        "That rumbling is often your gut sweeping itself clean between meals. It isn't always hunger.",
        "Your hunger hormone rises around your usual mealtimes, and then falls again even if you don't eat.",
        "You're running on your own supply now. Your body is good at this.",
        "Your blood sugar stays steady here because your liver is looking after it.",
        "Your brain is getting everything it needs from the sugar your liver kept for you."},{
        "Your fat cells are releasing more fuel now, and your muscles are happy to use it.",
        "Your liver has started making some new sugar of its own, so your blood sugar stays steady.",
        "This stage often passes overnight. Sleep is the easiest way to fast.",
        "Hunger tends to be lowest in the morning, thanks to your body clock. A nice bit of help.",
        "Low insulin is the signal here. It tells your body it's fine to open up the fat stores.",
        "Ketones begin to creep up around now. It's only a little, and it's a sign that more fat is being used."},{
        "Your liver is turning fat into ketones. Your brain and muscles can both run on them.",
        "The switch isn't sudden. It's more like a dimmer, with sugar fading down and fat coming up.",
        "When the switch happens varies a lot. After a big carb meal it can take much longer, and that's fine.",
        "Research on healthy adults finds they think about as clearly in a short fast as after a meal.",
        "Your body lets go of extra water and salt around now. Keep a drink close, and stand up slowly.",
        "This is where your body shows how flexible it is. It has two kinds of fuel, and it's using both.",
        "Moving around uses up stored sugar a little faster. Even an easy walk counts."},{
        "Fat is doing more of the lifting now, and your stored sugar is getting a rest.",
        "Ketones are often higher by now, but everyone's different. You can't feel the number, and you don't need to.",
        "You may have read about autophagy, the body's own recycling. Nobody knows yet when it picks up in people, so I won't put an hour on it.",
        "Feeling a bit chilly is common here. A warm cup of tea is allowed, and it's lovely.",
        "Your hunger probably came and went a few times already. That's your body clock, not a problem.",
        "You're using energy you saved from earlier meals. That's exactly what it's for."},{
        "Your liver's sugar store is running low. Your body is covering the gap with fat, ketones and a little protein.",
        "Your body burns slightly less energy when a fast gets long. That's one reason a longer fast isn't always better.",
        "Protein in your next meal helps your muscles recover from a stretch like this.",
        "After this long, a smaller and gentler meal first often sits better than a big one.",
        "Your body has done a lot of quiet work today. Food is how you thank it."}};

    static final String[] CHEER = {
        "You're doing really well. One hour at a time is all this takes.",
        "Look at that timer. You did that.",
        "This is your fast, at your pace. You're handling it nicely.",
        "A quiet kind of strength got you here. Keep going, gently.",
        "If a craving shows up, give it ten minutes. They usually get bored and leave.",
        "You've already done the hardest part, which was starting.",
        "Every hour counts, and you've stacked up quite a few of them.",
        "Glad you stopped by. You're right where you want to be.",
        "Getting busy with your hands helps. Dishes, a puzzle, a guitar, anything.",
        "Nice and steady. That's how this gets done.",
        "You made a plan and you're keeping it. That feels good, doesn't it?",
        "Sip something warm and take a slow breath. You've got this.",
        "It's normal to think about food. It doesn't mean anything is wrong, or that you can't do this.",
        "Some fasts feel easy and some don't. Showing up for either one is a win.",
        "You're stronger than a grumbling stomach. It's mostly just talking anyway.",
        "Fresh air works wonders. Even five minutes outside can reset how you feel.",
        "Be proud of this one. Nobody else has to know, but I do.",
        "Little by little, you're showing yourself what you can do.",
        "Checking in is a good habit. How are you feeling? If the answer is fine, carry on.",
        "Think of something you're looking forward to today. It doesn't have to be a meal.",
        "You're not behind and you're not late. You're exactly this far along, and that's great.",
        "Hunger is a wave. You don't have to fight it, just float for a few minutes.",
        "Good company makes time fly. Maybe call someone you like.",
        "This gets easier with practice, and you're practising right now.",
        "Your next meal is going to taste wonderful.",
        "You could stop any time you like, and you're choosing to be here. That's real willpower.",
        "Keep your water close and your plans light. You're doing fine.",
        "Today's fast doesn't have to be perfect. It only has to be yours.",
        "Remember why you started. It's still a good reason.",
        "A little patience, a little water, a little pride. That's the recipe.",
        "You've handled harder things than this. Keep it gentle and keep going.",
        "Put on a song you love. By the end of it you'll be a few minutes closer.",
        "Well done for looking after yourself today.",
        "There's no race here. The clock moves for you while you live your day.",
        "I like how you're doing this. Calm and one step at a time.",
        "If today is a tough day, a shorter fast is still a good fast.",
        "Halfway or nearly there, it all counts the same. Good work.",
        "Your body knows what to do. You can relax and let it work.",
        "Take a moment to notice how far you've come. Nice, right?",
        "That's it. Just like that. Keep going at your own speed."};
    static final String[] NIGHT = {
        "Sleep does most of the work from here. Have a good night.",
        "The best fasting trick there is? A good night's rest.",
        "The kitchen's closed and you're cozy. Sleep well.",
        "Hunger is often loudest in the evening and quieter by morning. Bed is a good plan.",
        "Every hour asleep is an hour of your fast. Sweet dreams.",
        "Can't sleep because you're hungry? Then eat something small. Rest matters more than the timer.",
        "You've done enough for today. Your body will take it from here.",
        "Put the phone down, pull the blanket up. You're doing great."};
    static final String[] NEAR = {
        "Less than an hour to go. A good time to think about what you'd like to eat.",
        "You can see the finish from here. What sounds good for your meal?",
        "Almost there. You've been wonderful company.",
        "The last little stretch. Maybe start getting your meal ready.",
        "So close now. Something with protein and vegetables makes a lovely landing.",
        "Nearly done, and look how calmly you did it.",
        "A few more minutes and it's time to enjoy your food. You earned a nice plate.",
        "The end is in sight. If you'd rather eat now, that's a fine finish too."};
    /** The eating window, just opened and nothing logged yet. */
    static final String[] DONE = {
        "You reached your goal! Well done. Eat whenever you're ready, and enjoy it.",
        "You did it! There's no prize for going longer, so enjoy a good meal.",
        "Goal met. Sit down, slow down, and enjoy every bite.",
        "That's a full fast, start to finish. Time for something tasty.",
        "Look at you! You set a goal and you got there. Go and have something nice.",
        "All done. Protein, some vegetables and a glass of water make a great first meal.",
        "You made it. Eat slowly at first and let your stomach wake up.",
        "Finished! Be proud, and then be fed.",
        "Your body did its part and you did yours. Lunch, dinner or breakfast, it's time.",
        "That's the goal behind you. The next good thing to do is eat.",
        "Your fasting window is over. Ease into a healthy meal, with no rush at all.",
        "Welcome to your eating window. Something small first, then the rest when you feel like it.",
        "Time to eat! Eggs, soup, yogurt or fish are gentle ways to begin.",
        "Your body has been running on its own supply. Now it's happy to get something from you."};
    /** The middle of the eating window. */
    static final String[] EATING = {
        "This is your time to eat, so enjoy it. Food is fuel, and it's also one of the nice parts of the day.",
        "Protein with each meal helps your muscles and keeps you full for longer.",
        "Have you had some colour on your plate today? Vegetables and berries bring fibre and vitamins.",
        "No need to squeeze everything in. Eat when you're hungry, and stop when you're comfortable.",
        "Water still matters while you're eating. Have a glass with your meal.",
        "Eating enough now makes your next fast feel easier. Be generous with the good stuff.",
        "Slow down if you can. It takes a little while for your stomach to tell your brain it's full.",
        "Your muscles and liver are filling their stores again. That's the energy for your next fast.",
        "A treat fits in here too. Enjoy it, and carry on with your day.",
        "Beans, nuts, greens and seeds are full of fibre, and fibre keeps hunger quiet later on.",
        "A shared meal counts double. Eat with someone you like if you get the chance.",
        "How did your last fast feel? If it was hard, a shorter window is a smart change, not a step back.",
        "You're doing this with care, and it shows. Enjoy your food.",
        "Skipped a meal? Your window is still open. Your body does best when it gets enough.",
        "A short walk after eating helps your body use the sugar from your meal.",
        "Good fasting starts with good eating. You're in the right place."};
    /** Less than an hour of it left. */
    static final String[] CLOSING = {
        "Your eating window closes soon. If you're still hungry, have something filling, like protein or a bit of healthy fat.",
        "The last part of your eating window. Finish up comfortably, there's no need to hurry.",
        "Nearly time to rest your stomach. A glass of water is a nice way to end the meal.",
        "Eat until you're satisfied, not stuffed. You'll sleep better too.",
        "If dinner runs a little late tonight, that's fine. The fast will wait for you.",
        "One last check. Did you get enough to eat today? If not, now's a lovely time."};
    /** When the log shows no food since before the last eating window. */
    static final String[] MISSED = {
        "I don't see any food from your last eating window. If you didn't eat, please have something before you go on. If you did, you're all set.",
        "Did you get to eat today? Nothing was logged. If you haven't, please eat now, and let this fast start later.",
        "Nothing was logged before this fast. That's fine if you ate. If you didn't, a meal comes first."};
    static final String[] GENTLE = {
        "This is a long one, so be kind to yourself. Keep drinking water, and if you feel dizzy, shaky or unwell, eat now. Stopping early is fine.",
        "You've come a long way today. Take it slow, sip some water, and stop if your body asks you to.",
        "Long fasts are optional, always. If you feel good, carry on. If you don't, a meal is the right answer.",
        "How are you really doing? If you're weak, light-headed or your heart is racing, please eat now.",
        "You have nothing to prove. You've already done more than most people do. Rest, drink, and eat whenever you need to.",
        "Go easy with driving, ladders and heavy work this far in. If you feel off, eat first.",
        "A long stretch like this isn't one for every day. Plan a proper meal, with protein, for the end of it.",
        "Your well-being comes before the timer. If you're feeling fine, you're nearly through."};
    static final String[] OVER = {
        "It's been over a day. Please have something to eat now, and start gently. If eating feels hard, talk to someone you trust or a doctor.",
        "More than a day without food is too long to do on your own. Please eat something small now. If you already did, choose I just ate.",
        "Please eat something now, even a little. If that feels difficult, reach out to someone you trust or a doctor. You don't have to handle it alone."};
    static final String[] LOWCARB = {
        "Eating low-carb gives you a head start. Ketones tend to come up sooner after a low-carb meal.",
        "Your stored sugar starts out lower on keto, so your body is already used to burning fat. Nice teamwork.",
        "Keto and fasting both make you lose more water and salt. A cup of broth helps, unless you've been told to limit salt.",
        "Fasting on keto can feel smoother, because your body already knows how to use fat.",
        "When you do eat, eggs, fish, avocado or greens will keep you low-carb and full."};

    static int stage(int min) { int s = 0; for (int i = 0; i < N; i++) if (min >= FROM[i] * 60) s = i; return s; }
    static String hm(int min) { return min / 60 + "h " + (min % 60 < 10 ? "0" : "") + min % 60 + "m"; }
    /** "2h 10m", "45 min" or "3 hours", for sentences. */
    static String span(int min) { return min < 60 ? min + " min" : min % 60 == 0 ? min / 60 + (min == 60 ? " hour" : " hours") : min / 60 + "h " + min % 60 + "m"; }
    static String clock(int at) { int m = Dates.mod(at, 1440), h = m / 60; return (h % 12 == 0 ? 12 : h % 12) + ":" + (m % 60 < 10 ? "0" : "") + m % 60 + (h < 12 ? " AM" : " PM"); }

    /**
     * What the coach says on the n-th look at the fasting screen. n goes up by one each time the screen is opened, so it never says the
     * same thing twice in a row: knowledge about this stage takes turns with encouragement. Safety always comes first.
     */
    static String coach(Data d, int now) {
        Window w = Window.at(d, now); int n = d.looks, last = d.lastMeal(now), since = last == Integer.MIN_VALUE ? 0 : now - last;
        if (!w.fasting) {
            if (since >= 1440 && since < 2880) return at(OVER, n);
            if (w.next - now <= 60) return at(fits(CLOSING, d, now), n);
            return !w.ate && now - w.end < 180 ? at(DONE, n) : at(fits(EATING, d, now), n);
        }
        int min = now - w.from, left = w.end - now, hour = Dates.mod(now, 1440) / 60, st = stage(min);
        if (last != Integer.MIN_VALUE && last < w.end - 1440 && since < 4320 && Dates.mod(n, 3) == 0) return at(MISSED, n / 3);
        if (left <= 60) return at(NEAR, n);
        if (min >= 18 * 60) return at(GENTLE, n);
        if (d.keto && min >= 240 && Dates.mod(n, 6) == 4) return at(LOWCARB, n / 6);
        if (Dates.mod(n, 2) == 0) return at(FACT[st], n / 2);
        return min >= 120 && (hour >= 21 || hour < 5) ? at(NIGHT, n / 2) : at(CHEER, n / 2);
    }
    /** Leaves out the lines that ask if there's been enough food, when the log says there has. */
    static String[] fits(String[] v, Data d, int now) {
        if (!new Today(d, now).full) return v; List<String> l = new ArrayList<String>(); for (String t : v) if (!t.contains("ating enough") && !t.contains("enough to eat") && !t.contains("enough today") && !t.contains("Skipped a meal") && !t.contains("still hungry") && !t.contains("protein now")) l.add(t); return l.toArray(new String[0]);
    }
    static String at(String[] v, int n) { return v[Dates.mod(n, v.length)]; }

    /** After a meal ends a fast. whole: they reached the end of their window. Null when there's nothing worth saying. */
    static String[] ended(int min, boolean whole, int n) {
        if (whole && min >= 360) return new String[]{at(new String[]{"You did it!", "A full fast!", "Well done!"}, n), "You fasted for " + hm(min) + ". " + at(new String[]{"Enjoy your meal.", "Eat slowly and savour it.", "That took patience. Enjoy every bite."}, n)};
        if (min >= 360) return new String[]{at(new String[]{"Nice effort", "That counts", "Good for you"}, n), "You went " + hm(min) + ". " + at(new String[]{"It all counts, and listening to your body does too. Enjoy your meal.", "Eating when you need to is a good decision. Enjoy it.", "Every fast is practice for the next one. Now enjoy your food."}, n)};
        return null;
    }
}
