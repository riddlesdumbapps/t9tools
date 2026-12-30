package com.t9tools.nutrition;

import java.util.*;
import java.util.regex.Pattern;

/**
 * What the last four weeks in the log show, for the coach: protein, carbs and where they come from, light days, streaks, weekends and fasts.
 * A day only counts for averages when it looks complete, so a half-kept log is never held against anyone.
 */
final class History {
    static final class Day { boolean any, whole, over, listed, salted; double kcal, protein, net, fat, fiber, sodium; }
    final int t, dow, goal, proteinGoal, limit; final Day[] days = new Day[29]; final Day today, y;      // days[1] is yesterday
    int whole, under, shortOn, light, big, kept, over; double kcal, protein, net, before = -1, fiber = -1, sodium = -1;      // the last seven days; whole: how many were complete
    final int streak, best, kday; int back; boolean weekend;        // kday: which day of keto this is. back: days back under the limit after going over
    String source, swap, meal, ysource, yswap, pfood, lowfood; final List<String> top = new ArrayList<String>(); final List<Double> topNet = new ArrayList<Double>();
    int fasts, fasted, fastAvg, lastFast;      // fasts in the last seven days, how many were finished, and yesterday's

    History(Data d, int now) {
        t = (now - Dates.mod(now, 1440)) / 1440; dow = Dates.dow(t); goal = d.kcal; proteinGoal = d.protein; limit = d.ketoLimit; kday = d.keto ? Math.max(1, t - d.ketoFrom + 1) : 0; streak = d.keto ? d.ketoDays(t) : 0;
        for (int i = 0; i < days.length; i++) days[i] = day(d, t - i, i == 0 ? now : Integer.MAX_VALUE); today = days[0]; y = days[1];
        // averages
        int f = 0, s = 0, prev = 0; double fs = 0, ss = 0, was = 0;
        for (int i = 1; i <= 7; i++) { Day x = days[i]; if (x.any) { kept++; if (x.over) over++; } if (!x.whole) continue; whole++; kcal += x.kcal; protein += x.protein; net += x.net; if (x.protein < d.protein * .75) shortOn++; if (x.kcal < goal * .6) light++; if (x.kcal > goal * 1.1) big++; if (!x.over) under++; if (x.listed) { f++; fs += x.fiber; } if (x.salted) { s++; ss += x.sodium; } }
        for (int i = 8; i <= 14; i++) if (days[i].whole && t - i >= d.ketoFrom) { prev++; was += days[i].net; }
        if (whole > 0) { kcal /= whole; protein /= whole; net /= whole; } if (prev >= 3) before = was / prev; if (f >= 3) fiber = fs / f; if (s >= 2) sodium = ss / s;
        // carbs: streaks, weekends and what they come from
        int b = 0, run = 0, we = 0, wen = 0, wd = 0, wdn = 0;
        for (int i = 28; i >= 1; i--) { Day x = days[i]; if (x.any && !x.over && t - i >= d.ketoFrom) { run++; if (i > streak) b = Math.max(b, run); } else run = 0; if (x.any && t - i >= d.ketoFrom) { int w = Dates.dow(t - i); if (w == 0 || w == 6) { wen++; if (x.over) we++; } else { wdn++; if (x.over) wd++; } } }
        best = b; weekend = we >= 2 && wen >= 3 && we * 2 >= wen && we * wdn >= 2 * wd * wen; for (int i = 1; i <= 4; i++) if (days[i].over) { if (streak >= i - 1 && streak <= i && i > 1) back = streak; break; }
        Map<String, Double> sum = new HashMap<String, Double>(); double[] by = new double[4]; double all = 0; List<String> p = new ArrayList<String>(), l = new ArrayList<String>(); double worst = 4, ynet = 0; Set<String> plain = new HashSet<String>();
        for (Data.Entry e : d.between(t - 28, t)) {
            int ago = t - e.day(); double n = e.net(); if (ago <= 7 && n > 0) { Double q = sum.get(e.name); sum.put(e.name, (q == null ? 0 : q) + n); all += n; if (days[ago].over || !d.keto) by[e.meal] += n; }
            if (ago == 1) ynet += n; if (ago == 1 && n > worst) { worst = n; ysource = Friend.plain(e.name, true); yswap = swap(e.name); }
            if (e.protein >= 15 && e.protein * 4 >= e.kcal * .25 && e.kcal <= 700 && (!d.keto || n <= 6)) p.add(Friend.plain(e.name, true)); if (n <= 4 && e.kcal >= 80 && !Double.isNaN(e.carbs)) l.add(Friend.plain(e.name, true));
        }
        if (worst < ynet * .4) ysource = yswap = null; pfood = Friend.most(p, 2); lowfood = Friend.most(l, 3); List<Map.Entry<String, Double>> m = new ArrayList<Map.Entry<String, Double>>(sum.entrySet());
        Collections.sort(m, new Comparator<Map.Entry<String, Double>>() { @Override public int compare(Map.Entry<String, Double> a, Map.Entry<String, Double> c) { int r = Double.compare(c.getValue(), a.getValue()); return r != 0 ? r : a.getKey().compareTo(c.getKey()); } });
        for (int i = 0; i < m.size() && i < 3; i++) if (m.get(i).getValue() >= 3) { top.add(m.get(i).getKey()); topNet.add(m.get(i).getValue()); }
        if (!top.isEmpty() && topNet.get(0) >= Math.max(6, all * .15)) { source = Friend.plain(top.get(0), true); swap = swap(top.get(0)); } int k = 0; for (int i = 1; i < 4; i++) if (by[i] > by[k]) k = i; double sumBy = by[0] + by[1] + by[2] + by[3]; if (sumBy > 0 && by[k] >= sumBy * .5) meal = new String[]{"breakfast", "lunch", "dinner", "snack time"}[k];
        if (d.fasting) { int total = 0; for (int i = 0; i < 7; i++) { int q = d.fastOn(t - i); if (q < 240) continue; fasts++; total += q; if (q >= d.fastLen() - 30) fasted++; if (i == 1) lastFast = q; } if (fasts > 0) fastAvg = total / fasts; }
    }
    private static Day day(Data d, int t, int now) {
        Day r = new Day(); double f = 0, s = 0; int meals = 0, n = 0;
        for (Data.Entry e : d.on(t)) { if (e.at > now) continue; n++; meals |= 1 << e.meal; double k = Double.isNaN(e.kcal) ? 0 : e.kcal; r.kcal += k; if (!Double.isNaN(e.protein)) r.protein += e.protein; if (!Double.isNaN(e.fat)) r.fat += e.fat; r.net += e.net(); if (!Double.isNaN(e.fiber)) { r.fiber += e.fiber; f += k; } if (!Double.isNaN(e.sodium)) { r.sodium += e.sodium; s += k; } }
        r.any = n > 0; r.whole = r.kcal >= d.kcal * .5 || n >= 3 && Integer.bitCount(meals) >= 2; r.over = d.keto && t >= d.ketoFrom && r.net > d.ketoLimit + .05; r.listed = r.whole && f >= r.kcal * .7; r.salted = r.whole && s >= r.kcal * .7; return r;
    }
    boolean proteinLow() { return y.whole && proteinGoal > 0 && y.protein < proteinGoal * .75; }
    boolean proteinOften() { return whole >= 4 && proteinGoal > 0 && shortOn * 2 > whole; }
    boolean eatsLight() { return whole >= 3 && light * 2 > whole && kcal < goal * .75 || whole == 2 && light == 2; }
    boolean creeping() { return before >= 0 && whole >= 3 && net >= before + 4; }

    // ---- something to have instead, by what it is. The first one that fits is used
    private static final String[][] SWAP = {
        {"pizzas?", "Eating the toppings and leaving some crust saves most of them."}, {"wraps?|tortillas?|burritos?|tacos?|quesadillas?", "The same filling in a bowl saves most of them."},
        {"bread|toast|buns?|bagels?|sandwich(es)?|muffins?|rolls?|burgers?|subs?|croissants?|crackers?", "The filling in lettuce, or on a plate, saves most of them."}, {"rice|sushi|risotto", "Cauliflower rice soaks up sauce just as well."}, {"pasta|spaghetti|noodles?|macaroni|lasagn[ae]|ramen", "Zucchini noodles, or the sauce over greens, save most of them."},
        {"fries|potato(es)?|chips|hash browns?|poutine", "A side salad or cauliflower mash fills the same spot."}, {"cereal|oats?|oatmeal|granola|porridge|pancakes?|waffles?", "Eggs, or plain Greek yogurt with nuts, make a lower-carb start."},
        {"chocolate|candy|cookies?|cakes?|ice cream|donuts?|doughnuts?|brownies?|sugar|pies?|gummies|bars?", "Berries with cream, or a square of very dark chocolate, can hit the same spot."}, {"juice|soda|cola|coke|pop|lemonade|smoothies?|pepsi|sprite|drinks?", "Sparkling water, or one without sugar, saves nearly all of them."},
        {"beers?|lager|cider|ale", "Dry wine, or a spirit with soda water, has far fewer."}, {"milk|latte|cappuccino|mocha", "A splash of cream in place of milk has far fewer."}, {"yogh?urt", "The plain Greek kind has far fewer than the sweetened ones."},
        {"bananas?|apples?|grapes?|oranges?|mango(es)?|pineapple|fruit|pears?|peach(es)?|melon", "Raspberries and strawberries are the fruit with the fewest."}, {"beans?|lentils?|chickpeas?|hummus|corn|peas", "Broccoli or leafy greens fill the same spot."}, {"sauce|ketchup|dressing|syrup|honey|jam|gravy", "Mustard, mayo, or oil and vinegar have hardly any."}};
    private static final Pattern[] IS = new Pattern[SWAP.length]; static { for (int i = 0; i < SWAP.length; i++) IS[i] = Pattern.compile("(?i)\\b(" + SWAP[i][0] + ")\\b"); }
    static String swap(String name) { for (int i = 0; i < SWAP.length; i++) if (IS[i].matcher(name).find() && !name.toLowerCase(Locale.US).contains("green bean")) return SWAP[i][1]; return "A smaller portion would bring them down."; }
}
