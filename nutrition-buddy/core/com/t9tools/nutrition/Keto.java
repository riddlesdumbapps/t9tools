package com.t9tools.nutrition;

import java.util.*;

/**
 * Keto mode. Keto usually means 20 to 50 g of carbohydrate a day, and most people take two to four days at that level to
 * enter ketosis (StatPearls; Cleveland Clinic). An app can't measure ketones, so the wording is always "likely".
 * Net carbs are carbs minus fibre. Canadian and American labels count fibre as carbs; where a label doesn't (fibre is
 * larger than carbs), nothing is taken off.
 */
final class Keto {
    static final int MIN = 20, MAX = 50;
    static double net(double carbs, double fiber) {
        if (Double.isNaN(carbs)) return 0;
        return Double.isNaN(fiber) || fiber > carbs ? carbs : carbs - fiber;
    }
    static String g(double v) { return (v < 9.95 && Math.abs(v - Math.rint(v)) >= .05 ? String.format(Locale.US, "%.1f", v) : "" + Math.round(v)) + " g"; }

    /** protein, fat in grams: the carb limit, about 22% protein, and fat for the rest. */
    static int[] macros(int kcal, int limit) {
        int p = (int) Math.round(kcal * .22 / 4 / 5) * 5; return new int[]{p, (int) Math.round((kcal - p * 4 - limit * 4) / 9.0 / 5) * 5};
    }
    static String stage(double net, int limit, int days) {
        if (net > limit) return "Over your limit today";
        return days <= 0 ? "Ready to start" : days == 1 ? "Day 1 under your limit" : days + " days in a row";
    }
    static String about(double net, int limit, int days) {
        if (net > limit) return "This is likely enough to pause ketosis for now.";
        if (days < 2) return "Your body is still using stored sugar.";
        if (days <= 4) return "Most people enter ketosis after two to four days at this level.";
        return "You've been low long enough that you're likely in ketosis. Only a ketone test can say for sure.";
    }
    static String coach(double net, int limit, int days, double fiber, int hour, int n) {
        double left = limit - net;
        if (left < 0) return "It happens to everyone, and one day doesn't undo your progress. Enjoy it, then go back to low-carb meals. Most people are back on track within a few days.";
        if (left < limit * .25 && hour < 21) return "You have " + g(left) + " left. Eggs, meat, fish, cheese and leafy greens will keep you under.";
        if (days <= 0) return "Log your meals and I'll keep count of your net carbs. Clearing the bread and sweets out of sight makes the first days easier.";
        String[] t;
        if (days <= 7) t = new String[]{"Tired, headachy or crampy? That's common in the first week and usually passes. Rest, and drink plenty of water.",
                "You lose more water and salt at first. Water and a cup of broth can help, unless you've been told to limit salt.",
                "Take exercise a little easier this week while your body adjusts.", "Hungry? Add some fat or protein to your meals, like avocado, olive oil or an extra egg.",
                "You're in the part most people find hardest, and you're doing it. Well done.", "Your body is learning to use fat as its main fuel. That takes a few days, so be patient with it.", "Every low-carb meal is a step. You don't have to do them all at once."};
        else if (days % 30 == 0) return days + " days! That takes real commitment. It's worth asking your doctor for a check-up, including your cholesterol, if you plan to keep going.";
        else t = new String[]{"You're doing great. Watch for hidden carbs in sauces, dressings and drinks.", "Fibre keeps things moving. Broccoli, spinach, avocado and chia seeds are low in net carbs.",
                "Olive oil, nuts, avocado and fish are kinder to your heart than lots of butter and bacon.", "Eating out? Swap the fries or rice for a salad or vegetables.", "Keep a low-carb snack handy, like nuts or cheese, for when a craving hits.",
                "Look how many low-carb days you've put together. That's real care for yourself.", "If a craving shows up, give it ten minutes and a glass of water. It often moves on.", "You don't have to plan the whole week. The next meal is enough.", "Your body has learned a new way to run. You taught it that.", "Berries and cream, a few almonds or a square of dark chocolate can be a nice treat that fits."};
        if (days > 3 && hour >= 17 && fiber < 8) return "You've had " + g(fiber) + " of fibre today. Some leafy greens, broccoli or avocado with dinner would help.";
        return t[Dates.mod(n, t.length)];
    }
    /** The part of a serving that still fits, or null when hardly any does. */
    static String part(double room, double item) {
        double f = item <= 0 ? 1 : room / item;
        return room < 1 || f < .2 ? null : f < .33 ? "a quarter" : f < .5 ? "a third" : f < .75 ? "half" : "three quarters";
    }
    /** Everyday foods for "What fits me now", looked up in the offline list. */
    static final String[] IDEAS = {"egg, whole, boiled", "cheese, cheddar", "chicken breast, baked", "salmon, baked", "avocado, raw", "spinach, raw", "broccoli, cooked", "cauliflower, cooked", "almonds", "olives, green", "cucumber, raw", "celery, raw", "tuna, canned",
            "ground beef, cooked", "bacon, cooked", "turkey, breast", "shrimp, cooked", "mushrooms, raw", "lettuce, raw", "zucchini, cooked", "pecans", "strawberries, raw", "yogurt, greek, plain", "cream cheese", "pork chop", "asparagus, cooked", "cabbage, cooked", "walnuts", "cottage cheese", "raspberries, raw"};
}
