package com.t9tools.nutrition;

import java.util.*;

/**
 * Everything someone can say to Nutrition Buddy, in one list, whatever they have turned on. Fasting and keto add questions and move some of them up, but there's
 * one conversation: the first few replies are the ones that fit this moment best, and the rest are sorted by what someone needs.
 */
final class Asks {
    static final int SEARCH = 100, SCAN = 101, DAY = 102, NOTYET = 103, IDEA = 104, YDAY = 105, IDEA2 = 106, STILL = 107, MORE = 108, WELL = 110, HUNGRY = 111, ILL = 112, FAST = 113, FACT = 114, WAIT = 115, EAT = 116, DID = 117,
            CARBS = 120, CRAVE = 121, ROUGH = 122, FITS = 123, TRICK = 124, GOOD = 130, SOSO = 131, LOW = 132, AIM = 133, AIMYES = 134, AIMNEXT = 135, SHOW = 136, FIND = 137, GROUP = 140, NEXT = 145, HELP = 146;
    static final String[] GROUPS = {"How am I doing?", "What should I eat?", "I don't feel great", "Explain something"};

    static final class Ask { final int act, group, need; final String text, words; final boolean go; Ask(int a, int g, String t, int n, String w, boolean o) { act = a; group = g; text = t; need = n; words = w; go = o; } }
    private static final int ANY = 0, KETO = 1, FASTING = 2, FED = 3, WATER = 4, WEIGHT = 5, EMPTY = 6, EATEN = 7, MID = 8;
    private static final List<Ask> ALL = new ArrayList<Ask>();
    private static void ask(int act, int group, String text, int need, String words) { ALL.add(new Ask(act, group, text, need, words, false)); }
    private static void open(int act, int group, String text, int need, String words) { ALL.add(new Ask(act, group, text, need, words, true)); }
    private static void say(int act, int group, int need, String words) { ask(act, group, Advice.ask(act), need, words); }
    static {
        ask(DAY, 0, "How's my day going?", ANY, "today calories left goal so far"); say(Advice.WEEK, 0, ANY, "average calories seven days progress report"); ask(YDAY, 0, "How was yesterday?", ANY, "last day"); say(Advice.PROTEIN, 0, ANY, "muscle meat eggs"); ask(CARBS, 0, "How many carbs left?", KETO, "net limit today"); say(Advice.KETOSIS, 0, KETO, "ketones burning fat test"); say(Advice.SOURCES, 0, KETO, "where from hidden");
        say(Advice.FASTS, 0, FASTING, "window hours average"); ask(DID, 0, "How was my last fast?", FED, "long window hours"); say(Advice.FIBRE, 0, ANY, "fiber vegetables"); say(Advice.WATER, 0, WATER, "drink glasses thirsty"); say(Advice.WEIGHT, 0, WEIGHT, "scale pounds lost weigh trend"); ask(AIM, 0, "My goal this week", ANY, "small habit target challenge"); say(Advice.PATTERN, 0, ANY, "habits weekend weekdays when most trends"); open(SHOW, 0, "Show my progress", ANY, "report chart graph history month year");
        ask(IDEA, 1, "What should I eat?", ANY, "meal idea dinner lunch breakfast snack recipe"); open(FITS, 1, "What fits my carbs now", KETO, "low carb foods list"); say(Advice.FIRST, 1, FASTING, "break end first meal"); say(Advice.OUT, 1, ANY, "restaurant takeout party fast food"); say(Advice.MUCH, 1, ANY, "overate binge over full"); say(Advice.LITTLE, 1, ANY, "no appetite not enough small"); say(Advice.MOVE, 1, ANY, "exercise gym run training sport workout"); say(Advice.DRINKS, 1, ANY, "alcohol wine beer party"); open(SEARCH, 1, "Log some food", ANY, "add search"); open(SCAN, 1, "Scan a barcode", ANY, "camera label package");
        ask(NOTYET, 2, "I haven't eaten yet", EMPTY, "nothing skipped empty"); ask(STILL, 2, "I'm still hungry", EATEN, "starving food more"); ask(HUNGRY, 2, "I'm really hungry", MID, "starving fast break stop"); ask(CRAVE, 2, "I've got a craving", ANY, "sweet chocolate sugar snack chips"); ask(ILL, 2, "I don't feel well", MID, "sick dizzy shaky faint weak"); ask(ROUGH, 2, "I'm feeling rough", FED, "sick ill unwell flu dizzy nausea"); say(Advice.TIRED, 2, ANY, "energy sleep exhausted weak sleepy"); say(Advice.HEAD, 2, ANY, "head pain migraine water salt"); say(Advice.STOMACH, 2, ANY, "belly constipated bloated diarrhea nausea gut"); say(Advice.STRESS, 2, ANY, "emotional sad bored anxious comfort eating"); say(Advice.STUCK, 2, ANY, "plateau scale not losing pounds"); say(Advice.SLIP, 2, KETO, "too many cheated bread over limit");
        say(Advice.CALS, 3, ANY, "how many should need target maintenance"); say(Advice.MACROS, 3, ANY, "protein carbs fat numbers"); say(Advice.NET, 3, KETO, "what fibre count sugar alcohol"); say(Advice.FAT, 3, KETO, "butter oil cholesterol"); say(Advice.SALT, 3, ANY, "sodium broth cramps electrolytes blood pressure"); say(Advice.SWEET, 3, ANY, "sweetener stevia sugar free diet soda"); say(Advice.SAFE, 3, KETO, "doctor medicine diabetes risk"); ask(FACT, 3, "What's my body doing?", FASTING, "stage autophagy ketones burning"); say(Advice.SIPS, 3, FASTING, "coffee tea drink allowed milk"); say(Advice.LONGER, 3, FASTING, "more hours eighteen twenty"); open(HELP, 3, "Work out my calorie goal", ANY, "how many calculate height weight need");
    }
    static boolean fits(Data d, Ask a, int now) {
        switch (a.need) { case KETO: return d.keto; case FASTING: return d.fasting; case FED: return !Coach.mid(d, now) && (a.act != DID || d.fasting); case WATER: return d.water; case WEIGHT: return d.link && d.kilos.size() > 1; case MID: return Coach.mid(d, now); case EMPTY: return new Today(d, now).empty && !Coach.mid(d, now); case EATEN: return !new Today(d, now).empty && !Coach.mid(d, now); default: return true; }
    }
    static Chat.Reply reply(Ask a) { return a.go ? Chat.go(a.text, a.act) : Chat.say(a.text, a.act); }
    static Chat.Reply reply(int act) { for (Ask a : ALL) if (a.act == act) return reply(a); return Chat.say(Advice.ask(act), act); }

    /** How well each one suits this moment. Only the few that are worth bringing up get points; everything else keeps its place in the list. */
    private static Map<Integer, Integer> points(Data d, int now) {
        Map<Integer, Integer> p = new HashMap<Integer, Integer>(); Today x = new Today(d, now); History h = new History(d, now); Window w = Window.at(d, now); int last = d.lastMeal(now); boolean ate = last > now - 180, week = Dates.dow(h.t) == Math.max(0, d.recap) || Dates.dow(h.t) == 1;
        if (x.fast) { p.put(HUNGRY, x.far ? 110 : 100); p.put(DAY, 80); p.put(ILL, x.fasted >= 720 ? 95 : 60); p.put(Advice.FIRST, w.end - now <= 180 ? 90 : 40); p.put(FACT, 70); p.put(Advice.SIPS, 50); }
        else {
            p.put(DAY, x.h >= 15 ? 80 : 65); p.put(IDEA, ate ? 60 : 85); p.put(SEARCH, ate ? 40 : 75); p.put(NOTYET, x.h >= 10 ? 70 : 45); p.put(STILL, ate ? 72 : 62); if (d.fasting && w.ate && ate) p.put(DID, 50); if (d.fasting && w.next - now <= 120) p.put(IDEA, 95);
            if (d.keto) { p.put(CARBS, x.carbs < d.ketoLimit * .5 ? 82 : 68); p.put(FITS, 55); p.put(CRAVE, x.h >= 14 ? 66 : 40); } if (x.past && x.left < -x.goal * .1) p.put(Advice.MUCH, 86); if (x.over || h.y.over) p.put(Advice.SLIP, x.over ? 90 : 71); if (h.proteinLow() && !x.full) p.put(Advice.PROTEIN, 78); else if (x.needsProtein()) p.put(Advice.PROTEIN, 64); if (x.low) p.put(Advice.LITTLE, 58);
        }
        if (h.eatsLight()) p.put(Advice.LITTLE, 74); if (d.keto && h.kday <= 14) { p.put(ROUGH, 63); p.put(Advice.KETOSIS, 61); p.put(Advice.SALT, 48); } if (d.keto && h.kept >= 3 && h.over >= 2) p.put(Advice.SOURCES, 67); if (h.fiber >= 0 && h.fiber < 15) p.put(Advice.FIBRE, 47); if (h.whole >= 4) p.put(Advice.WEEK, week ? 73 : 46); if (d.kcal == 2000 && d.sex == 0 && h.kept >= 3) p.put(Advice.CALS, 44); return p;
    }
    private static List<Ask> ranked(final Data d, int group, int now) {
        final Map<Integer, Integer> p = points(d, now); List<Ask> l = new ArrayList<Ask>(); for (Ask a : ALL) if ((group < 0 ? p.containsKey(a.act) : a.group == group) && fits(d, a, now)) l.add(a);
        Collections.sort(l, new Comparator<Ask>() { @Override public int compare(Ask a, Ask b) { Integer x = p.get(a.act), y = p.get(b.act); return (y == null ? 0 : y) - (x == null ? 0 : x); } }); return l;       // the sort keeps the order of the list for the rest
    }
    /** The ones that suit this moment best. */
    static List<Ask> top(Data d, int now, int most) { List<Ask> l = ranked(d, -1, now); return l.size() > most ? l.subList(0, most) : l; }
    static List<Ask> group(Data d, int group, int now) { return ranked(d, group, now); }
    /** Questions with these words in them, or about them. The ones that say it themselves come first. */
    static List<Ask> find(Data d, String t, int now) {
        String[] q = Pack.fold(t).trim().split(" +"); List<Ask> a = new ArrayList<Ask>(), b = new ArrayList<Ask>(); if (q.length == 1 && q[0].isEmpty()) return top(d, now, 8);
        for (Ask x : ALL) { if (!fits(d, x, now)) continue; boolean in = true, near = true; String one = " " + Pack.fold(x.text), two = one + " " + x.words; for (String w : q) { in &= one.contains(" " + w); near &= two.contains(" " + w); } if (in) a.add(x); else if (near) b.add(x); }
        a.addAll(b); return a;
    }
}
