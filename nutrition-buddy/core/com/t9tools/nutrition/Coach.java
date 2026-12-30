package com.t9tools.nutrition;

import java.util.*;

/**
 * The coach, and what it says in the chat. There's one, with one name, one conversation and one switch. It always knows about food, and it
 * learns about fasting and keto when those are turned on. What it says about the body comes from Fast and Keto. When someone doesn't feel well, the answer is always to eat, and nobody is ever pushed to go on.
 */
final class Coach {
    /** What a notification was about. The conversation is the same one either way. */
    static final int FOOD = 0, FASTING = 1, KETO = 2, WEEK = 3;
    static final String JOB = "Nutrition Buddy";
    /** Said once in the chat when fasting or keto is turned on. */
    static final String[] LEARNS = {"", "I see you've turned on the fasting timer, so I'll keep an eye on that with you too. Tell me if you're hungry or don't feel well, and remember that you can stop and eat any time. My messages will follow your fasting hours now, and there won't be more of them.", "Keto's on, so I'll watch your net carbs with you from now on, along with everything else. Ask me what's left for the day, or what to do about a craving. It's all in the same chat, and there won't be more messages."};
    static boolean mid(Data d, int now) { if (!d.fasting) return false; Window w = Window.at(d, now); return w.fasting && now - w.from >= 120; }
    private static int day(int now) { return (now - Dates.mod(now, 1440)) / 1440; }

    /** Follows a notification in the chat. */
    static String before(Data d, Friend f, int now) {
        if (mid(d, now)) return Fast.coach(d, now); Today x = new Today(d, now);
        if (d.keto) { f.about(d.chat); Insight.tell(f, d, new History(d, now), x); String said = f.any() && Dates.mod(d.looks, 4) < 3 ? f.pick() : null; if (said != null) return said; if (x.full && !x.over) return Fast.at(new String[]{x.had() + ", and " + Keto.g(x.net) + " of net carbs. If you're still hungry, eggs, cheese or meat won't add many.", "Your calories for today are covered, and you're inside your carb limit too. How are you feeling?", "Net carbs are at " + Keto.g(x.net) + " and your calories are about where you wanted them. Nothing more to do today, unless you're hungry."}, d.looks); int t = day(now); if (Dates.mod(d.looks, 2) == 0) return Keto.coach(d.net(t), d.ketoLimit, d.ketoDays(t), d.fiber(t), x.h, d.looks); }
        return Words.next(d, f, now);
    }
    /** What someone says when asked how they are. mood: 0 good, 1 so-so, 2 not great. */
    static String feel(Data d, int mood, int now) {
        Today x = new Today(d, now); if (mood == 0) return d.chat.pick("Love to hear it", "That makes me happy", "Good") + d.chat.dear() + ". " + (x.empty ? x.h >= 11 ? "Have you had something to eat yet?" : "Have a good start to the day." : x.full ? "And you've eaten well today." : "Keep that going.");
        String r = mood == 1 ? "So-so days count too" + d.chat.dear() + ". " : "I'm sorry" + d.chat.dear() + ". That's no fun. "; History h = new History(d, now);
        if (x.fast) return r + "You're " + Fast.span(x.fasted) + " into your fast, and you can stop any time. Food may help more than waiting."; if (x.empty && x.h >= 10) return r + "Nothing's in the log yet today, so if you haven't eaten, start there. Something small is fine."; if (x.low) return r + "You've only logged " + Data.big(x.kcal) + " calories so far today, so a proper meal might lift things a bit."; if (h.eatsLight()) return r + "Your days have been small lately, and that can wear you down. Please have something filling today.";
        if (d.keto && h.kday <= 14) return r + "The first weeks of keto can do that. Water, rest and a cup of broth often help, unless you've been told to limit salt."; if (d.water && x.h >= 12 && d.water(day(now)) < d.glasses / 3) return r + "You haven't had much water today, so that's an easy first thing to try."; return r + d.chat.pick("Is it your body or just the day? Tell me below if there's something I can help with.", "Be a bit kinder to yourself today. A walk, some water or an early night can all help.", "You don't have to fix the whole day. One good meal and some rest is plenty.");
    }
    /** "How's my day going?" */
    static String day(Data d, int now) {
        Today x = new Today(d, now); int h = x.h; double[] s = d.sum(day(now)); Window w = Window.at(d, now);
        if (x.fast) return "You're " + Fast.span(x.fasted) + " into your fast" + (x.far ? ", and that's a long one. I think it's time to eat." : ", with " + Fast.span(Math.max(1, w.end - now)) + " to go. " + Fast.STAGE[Fast.stage(x.fasted)] + " is where you are now. ") + (x.empty ? x.far ? "" : "Nothing's logged since midnight, which is just what you'd expect. " : " Today's log has " + Data.big(x.kcal) + " calories so far. ").replace("  ", " ") + (x.far ? "" : ahead(d, now)); String f = d.fasting ? !w.fasting ? "Your eating window is open until " + Reminder.clock(d.fastStart) + ". " : "Your fast has just begun. " : "";
        if (x.empty) return f + "There's nothing in the log yet today. " + (d.keto ? "You have all " + d.ketoLimit + " g of net carbs and " : "You have ") + Data.big(d.kcal) + " calories to work with. " + (d.fasting ? "Start with something that has protein." : "Add one thing and I'll have more to say.");
        String a = "So far it's " + Data.big(s[0]) + " calories and " + Data.big(s[1]) + " g of protein. "; if (d.keto) a += "Net carbs are at " + Keto.g(x.net) + (x.over ? ", which is " + Keto.g(-x.carbs) + " over your limit, and that's okay. " : ", with a limit of " + d.ketoLimit + " g. ");
        if (x.left < -x.goal * .05) return a + "That's " + Data.big(-x.left) + " past your goal, and one day like that changes nothing. No need to make up for it tomorrow.";
        if (x.left <= x.goal * .05) return a + "That's right around your goal of " + Data.big(x.goal) + ". If you're still hungry, it's fine to eat a bit more.";
        if (h >= 19 && s[0] < d.kcal * .5) return a + "That's on the low side for this time of day. If something's missing, add it. If not, please have a bit more to eat.";
        if (d.protein > 0 && s[1] < d.protein * .4 && h >= 14 && !x.full) return a + "You have " + Data.big(x.left) + " left. Something with protein next would round it out nicely" + (d.fasting && !w.fasting && w.next - now <= 240 ? ", before your window closes at " + Reminder.clock(d.fastStart) : "") + ".";
        return a + "You have " + Data.big(x.left) + " left for today. " + (d.fasting && !w.fasting && w.next - now <= 240 ? "Your window closes at " + Reminder.clock(d.fastStart) + ", so plan a good last meal." : "Looking good.");
    }
    /** What to plan for when the eating window opens. */
    private static String ahead(Data d, int now) { History h = new History(d, now); return "When your window opens at " + Reminder.clock(d.fastEnd) + ", " + (h.proteinLow() ? "start with protein, because yesterday was a bit short" : d.keto ? "you have " + Keto.g(Math.max(0, d.ketoLimit - h.today.net)) + " of net carbs to work with" : "start gently, with protein and vegetables") + "."; }
    /** "I haven't eaten yet" */
    static String notYet(Data d, int now) {
        Today x = new Today(d, now); if (!x.empty) return still(d, now); if (x.far) return hungry(d, now); Window w = Window.at(d, now);
        if (d.fasting && w.fasting) return "That's all right, you're in your fast. Your eating window opens at " + Reminder.clock(d.fastEnd) + ". If you're hungry before then, eat. That's always okay.";
        if (x.late) return "It's the middle of the night, so there's no rush. If you can't sleep because you're hungry, have something small.";
        if (x.h >= 15 && !d.fasting) return "It's getting on in the day, so please have something soon, even if it's small. If eating has been hard lately, a doctor or someone you trust can help.";
        return d.chat.pick("No rush. Have something when you're hungry, and tell me about it after.", "That's fine. I'll be here when you do. Have a glass of water in the meantime.");
    }
    /** "I'm still hungry" */
    static String still(Data d, int now) {
        Today x = new Today(d, now); if (x.fast) return hungry(d, now); if (x.empty) return notYet(d, now);
        if (x.full) return x.had() + ". Your hunger still counts, though. Try a glass of water and ten minutes, and if it's still there, eat. " + d.chat.pick(snack(x));
        if (x.low) return "That makes sense. You've only logged " + Data.big(x.kcal) + " calories so far today, so have a proper meal. " + d.chat.pick(meal(x));
        return "Then have something. You have " + Data.big(x.left) + " calories left today" + (x.needsProtein() ? " and " + x.protein + " g of protein to go. " : ". ") + d.chat.pick(x.left < 400 ? snack(x) : meal(x));
    }
    private static boolean tight(Today x) { return x.keto && x.carbs < 6; }
    private static boolean morning(Today x) { return x.h >= 4 && x.h < 11; }
    private static String[] snack(Today x) { return tight(x) ? NONE_LIGHT : x.keto ? LOW_LIGHT : LIGHT; }
    private static String[] meal(Today x) { return tight(x) ? NONE : x.keto ? morning(x) ? LOW_MORNING : LOW : morning(x) ? MORNING : x.needsProtein() ? PROTEIN : MEALS; }
    /** Something to eat that fits what's left of the day. again: asked for another one, so there's no need to say why again. */
    static String idea(Data d, int now, boolean again) {
        Today x = new Today(d, now); boolean light = !x.fast && !x.empty && x.left < 400; String t = d.chat.pick(x.late && !x.fast || light ? snack(x) : x.fast ? d.keto ? LOW : MEALS : meal(x)); if (again) return t;
        if (x.far) return "You've gone a long time without food, so please eat now if you can. Start small. " + d.chat.pick(snack(x));
        if (x.fast) return "Your eating window opens at " + Reminder.clock(d.fastEnd) + ". Here's one for then, or for now if you're hungry. " + t;
        if (x.empty) return t; String c = tight(x) ? (x.over ? "Your carbs are used up for today, so this has next to none. " : "You have " + Keto.g(Math.max(0, x.carbs)) + " of net carbs left, so this has next to none. ") : "";
        if (x.full) return x.had() + ", so only if you're hungry. " + c + t;
        if (light) return "You have " + Data.big(x.left) + " calories left, so here's something light. " + c + t;
        return (x.needsProtein() ? "You still have " + x.protein + " g of protein to go. " : "You have " + Data.big(x.left) + " calories left. ") + c + t;
    }
    static String did(Data d, int now) {
        int m = d.fastOn(day(now)); if (m < 240) return "I can't tell yet. When you log your meals, I can see how long you went in between.";
        Today x = new Today(d, now); if (m >= 18 * 60) return "You went " + Fast.span(m) + ". That's a long one" + (x.full ? ", and you've eaten well since. " : ", so eat well now, with some protein. ") + "It doesn't need to be like that every day.";
        return m >= d.fastLen() - 30 ? "You went " + Fast.span(m) + ", which is the whole thing. Well done" + d.chat.dear() + "." : "You went " + Fast.span(m) + ". It all counts, and stopping when you need to is part of doing it well.";
    }
    static String well(Data d, int now) {
        Window w = Window.at(d, now); int m = now - w.from; if (!w.fasting) return "Glad to hear it" + d.chat.dear() + ".";
        return "Glad to hear it" + d.chat.dear() + ". You're " + Fast.span(m) + " in, and " + Fast.span(w.end - now) + " from the end. " + (m >= 18 * 60 ? Fast.at(Fast.GENTLE, d.looks) : Fast.ABOUT[Fast.stage(m)]);
    }
    static String fact(Data d, int now) { Window w = Window.at(d, now); int m = now - w.from; return d.chat.pick(!w.fasting ? Fast.fits(Fast.EATING, d, now) : m >= 18 * 60 ? Fast.GENTLE : Fast.FACT[Fast.stage(m)]); }
    static boolean far(Data d, int now) { Window w = Window.at(d, now); return w.fasting && now - w.from >= 18 * 60; }
    /** Calories in the log since the last eating window opened. */
    private static double before(Data d, int now) { Window w = Window.at(d, now); double s = 0; for (int t = day(now) - 2; t <= day(now); t++) for (Data.Entry e : d.on(t)) if (e.at >= w.start - (1440 - d.fastLen()) && e.at <= now && !Double.isNaN(e.kcal)) s += e.kcal; return s; }
    /** "I'm really hungry", during a fast. */
    static String hungry(Data d, int now) {
        if (far(d, now)) return "You've come a long way, and I think it's a good time to eat. Start with something small."; double had = before(d, now);
        if (had > 0 && had < d.kcal * .5) return "That makes sense. I only see " + Data.big(had) + " calories since your last eating window opened, so this is probably real hunger. Eating now is a good idea. The timer can wait.";
        if (had >= d.kcal * .9) return d.chat.pick("I hear you. You've had " + Data.big(had) + " calories since your last eating window opened, so you have plenty to run on. Hunger comes in waves, and water or tea often gets you past one. If you'd rather eat, eat. That's always okay.", "It's often loudest around your usual mealtime and then eases. You ate well before this fast, " + Data.big(had) + " calories, so it should pass. If it doesn't, please eat.");
        return d.chat.pick("That makes sense. Hunger comes in waves, and water or tea and ten minutes often gets you past one. If you'd rather eat, eat. That's always okay.", "I hear you. It's often loudest around your usual mealtime and then eases. See how you feel, and if you want to eat, please do.");
    }
    static final String ILL = "Then please eat something now. The timer can wait, and stopping is the right thing to do. Sit down, and have a drink too. If you feel faint, your heart is racing, or it doesn't pass soon after eating, please get medical help.";
    /** "How many carbs left?" */
    static String carbs(Data d, int now) {
        Today x = new Today(d, now); if (x.empty) return "All " + d.ketoLimit + " g of it. Nothing's logged yet today.";
        String more = x.unlisted > 0 ? " " + (x.unlisted == 1 ? "One food" : x.unlisted + " foods") + " in today's log didn't list carbs, so the real number may be higher." : "";
        if (x.over) return "You're " + Keto.g(-x.carbs) + " over today. " + Keto.coach(x.net, d.ketoLimit, 0, 0, 12, 0) + more;
        if (x.carbs < 1) return "You've had " + Keto.g(x.net) + " of net carbs, so that's your limit for today." + (x.full ? "" : " Eggs, meat, fish and cheese have next to none.") + more;
        return "You've had " + Keto.g(x.net) + " of net carbs, so there's " + Keto.g(x.carbs) + " left today." + (x.full ? " Your calories are covered already, so there's no need to use them up." : "") + more;
    }
    /** "I'm feeling rough". */
    static String rough(Data d, int now) {
        Today x = new Today(d, now); return (!d.keto ? "I'm sorry you're not feeling well. Rest, small sips of water and plain food are a good start." : d.ketoDays(day(now)) > 14 ? "I'm sorry. After this long it may not be the keto, so it's worth asking a doctor." : "I'm sorry. Feeling tired, headachy or crampy is common in the first week or so. Rest, water and a cup of broth can help, unless you've been told to limit salt.")
            + (x.fast ? " You're also " + Fast.span(x.fasted) + " into a fast, so please eat something now. The timer can wait." : x.empty && x.h >= 10 ? " Nothing's in the log yet today, so if you haven't eaten, please do." : x.low ? " You've only logged " + Data.big(x.kcal) + " calories so far today, so a proper meal may help too." : "")
            + " If you're being sick, confused or short of breath, or you take medicine for diabetes or blood pressure, please call a doctor today." + (d.keto ? " It's always fine to stop." : "");
    }
    /** "I've got a craving": is it hunger, and what fits what's left of the day? */
    static String crave(Data d, int now) {
        Today x = new Today(d, now); if (x.far) return hungry(d, now);
        if (x.fast) return "You're " + Fast.span(x.fasted) + " into your fast" + (before(d, now) >= d.kcal * .9 ? ", and you ate well before it, so this will probably pass. " : ", so this may be plain hunger. ") + "Water or tea and ten minutes often helps. If you'd rather eat, that's always okay" + (d.keto ? ", and eggs or cheese keep it low-carb." : ".");
        if (x.late) return "It's late, and being tired can feel a lot like a craving. Water and sleep may be all you need. If you're hungry, have something small, like " + (d.keto ? "cheese or a boiled egg." : "yogurt or a boiled egg.");
        if (x.empty) return "Nothing's in the log yet today, so this may be plain hunger. Start with a real meal" + (d.keto ? ", like eggs or leftover meat," : "") + " and see if it's still there after.";
        if (x.low) return "You've only logged " + Data.big(x.kcal) + " calories so far today, so this is probably plain hunger. " + (x.over ? "Have a proper meal, and keep it close to no carbs, like eggs, meat or fish." : "Have a proper " + (d.keto ? "low-carb " : "") + "meal first, and see if it's still there after.");
        String some = !d.keto ? d.chat.pick("have a small one of the thing you really want, sitting down. That beats three snacks that aren't it.", "fruit with yogurt covers most sweet ones, and a handful of nuts most salty ones.", "a square or two of chocolate, eaten slowly, is often enough.") : x.over ? "cheese, olives or a boiled egg are the best pick, since your carbs are used up for today." : x.carbs < 6 ? "cheese, olives or a boiled egg fit best, with " + Keto.g(Math.max(0, x.carbs)) + " of net carbs left." : "a few berries with cream fit in the " + Keto.g(x.carbs) + " of net carbs you have left.";
        if (x.full) return x.had() + ", so this is more likely a craving than hunger. They usually pass in about ten minutes. If you are hungry" + (d.keto ? ", " : " or still want it, ") + some;
        return "You have " + Data.big(x.left) + " calories left today, so there's room if you want something. For that, " + some;
    }
    /** "Got another trick?" */
    static String trick(Data d, int now) {
        Today x = new Today(d, now); if (x.far) return hungry(d, now); List<String> l = new ArrayList<String>();
        l.add("A glass of water and something for your hands to do. Most cravings are gone in about ten minutes."); l.add("Step outside for a minute if you can. And if you do have the thing, just log it. No harm done.");
        if (x.full || x.fast || x.late) { l.add("Brush your teeth, or make a cup of tea. Either one tells your head that the kitchen's closed."); l.add("Still thinking about it? Have a small one, sit down and enjoy it, then log it. One day never undoes the rest."); }
        else { l.add(!d.keto ? "Sweet or salty? For sweet, try fruit with yogurt. For salty, popcorn, olives or a few nuts." : x.over || x.carbs < 6 ? "Go for salty and rich: olives, cheese or a slice of cold meat. They have next to no carbs." : "Sweet or salty? For sweet, try a few berries with cream. For salty, olives, nuts or cheese."); if (x.needsProtein()) l.add("You still have " + x.protein + " g of protein to go today. Eggs, chicken or tuna would help with that, and with the craving."); }
        return d.chat.pick(l.toArray(new String[0]));
    }
    // ---- ideas. NONE and NONE_LIGHT have next to no carbs, LIGHT and the others like it are around 200 calories or less
    static final String[] MORNING = {"How about eggs on toast with some fruit? Quick, filling and hard to get wrong.", "Oatmeal with peanut butter and a banana will keep you going.", "Yogurt, berries and a handful of nuts, if you want something easy."};
    static final String[] LIGHT = {"Yogurt with a few berries would do it.", "A boiled egg and some cucumber is quick.", "A bowl of vegetable soup is warm and light.", "How about an apple with a little peanut butter?", "Carrots or peppers with a bit of hummus."};
    static final String[] PROTEIN = {"Chicken, rice and frozen vegetables would cover a good part of it.", "A can of tuna, some bread and whatever vegetables you've got makes a good plate.", "Chili or bean soup is warm, cheap and full of protein.", "Eggs with cottage cheese or beans on the side.", "A wrap with turkey, lettuce and tomato. You can eat it with one hand."};
    static final String[] LOW_MORNING = {"How about eggs with spinach and cheese? Ready in five minutes.", "An omelette with ham and cheese will keep you full for hours.", "Smoked salmon and cream cheese, rolled up. No cooking at all."};
    static final String[] LOW_LIGHT = {"A boiled egg with a little salt.", "Cucumber slices with cream cheese.", "A few olives and a piece of cheese.", "Celery with a little peanut butter.", "A cup of broth with an egg stirred in."};
    static final String[] NONE = {"Eggs fried in butter, with cheese on top.", "Chicken thighs or salmon with a bit of butter.", "Tuna with mayo, straight from the bowl.", "A burger patty with cheese, without the bun or the sauce.", "Cold meat and cheese. No cooking at all."};
    static final String[] NONE_LIGHT = {"A boiled egg with a little salt.", "A few olives and a small piece of cheese.", "A slice or two of cold turkey or ham.", "A cup of broth with an egg stirred in."};
    static final String[] MEALS = {
        "How about eggs on toast with some fruit? Quick, filling and hard to get wrong.",
        "A can of tuna, some bread and whatever vegetables you've got makes a good plate.",
        "Chili or bean soup is warm, cheap and full of fibre and protein. Make extra for tomorrow.",
        "Chicken, rice and frozen vegetables. Not fancy, but it does everything you need.",
        "Oatmeal with peanut butter and a banana isn't only for mornings.",
        "Yogurt, berries and a handful of nuts, if you want something light.",
        "What about leftovers with a fresh salad on the side? The easiest dinner there is.",
        "Baked potato with cheese, beans or chili on top. Very cozy.",
        "A wrap with turkey, lettuce and tomato. You can eat it with one hand."};
    static final String[] LOW = {
        "How about eggs with spinach and cheese? Ready in five minutes.",
        "Salmon or chicken thighs with broccoli and butter. Hard to beat.",
        "A burger without the bun, with a big salad. Go easy on the sweet sauces.",
        "Tuna with mayo in lettuce leaves or half an avocado.",
        "Cauliflower mash with a pork chop or some sausages. Check the label on the sausages.",
        "Stir-fried beef with peppers and mushrooms. Skip the sugary sauce.",
        "A plate of cheese, olives, nuts and cold meat. No cooking at all."};
}
