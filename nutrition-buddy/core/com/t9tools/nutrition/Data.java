package com.t9tools.nutrition;

import java.util.*;

/** The food log, goals and saved foods. The save file is the same CSV that Export makes. */
final class Data {
    static final String[] MEALS = {"Breakfast", "Lunch", "Dinner", "Snack"};
    static final class Entry {
        int at, meal; long code; String name = "", unit = "1 serving"; boolean ml;
        double count = 1, grams = 100, kcal, protein, carbs, fat, fiber = Double.NaN, sugar = Double.NaN, sodium = Double.NaN;
        private String line;      // this food as a line of the save file. An entry isn't changed once it's in the log, so it's only written out once
        int day() { return (at - Dates.mod(at, 1440)) / 1440; }
        String amount() { return unit.equals("g") || unit.equals("ml") ? num(count) + " " + unit : count == 1 ? unit : num(count) + " x " + unit; }
        double net() { return Keto.net(carbs, fiber); }
        /** The food again, so it can be logged or changed without looking it up. */
        Food food() {
            Food f = new Food(); f.name = name; f.code = code; f.ml = ml;
            double k = grams > 0 ? 100 / grams : 1;
            f.kcal = (float) (kcal * k); f.protein = (float) (protein * k); f.carbs = (float) (carbs * k); f.fat = (float) (fat * k);
            f.fiber = (float) (fiber * k); f.sugar = (float) (sugar * k); f.sodium = (float) (sodium * k);
            if (!unit.equals("g") && !unit.equals("ml") && count > 0) f.portion(unit, (float) (grams / count));
            return f;
        }
    }
    final List<Entry> log = new ArrayList<Entry>();
    final List<Food> own = new ArrayList<Food>();
    int kcal = 2000, protein = 125, carbs = 225, fat = 65, fastStart = 1200, fastEnd = 720, ketoLimit = 20, ketoFrom = 0, oldProtein = 0, oldFat = 0;
    boolean keto = false, fasting = false, coach = true, online = true, dark = false, tour = false, mealOk = false;      // mealOk: said yes to sending meal photos to Google
    int[] times = {}; boolean offered = false;       // times someone chose for the meal check-ins, up to three, in minutes after midnight, earliest first. None: the app picks them
    boolean hoursSet = false; int level = Plan.OFF, noteFrom = 360, noteTo = 1230, wrap = 0, wrapAt = 1230, recap = 0;      // notifications (see Plan): how many, never before 6:00 am or after 8:30 pm; the end of the day, 2 for off; the weekday of the weekly look back, -1 for none
    boolean water = false; int glasses = 8; final TreeMap<Integer, Integer> drunk = new TreeMap<Integer, Integer>();      // water: a goal in glasses, and how many on each day
    int aim = 0, aimFrom = 0, aimNeed = 0;      // one small goal for a week (see Aim)
    int sex = 0, born = 0, height = 0, active = 0, want = 0; double kg = 0; boolean metric = false;      // for working out a calorie goal (see Need). born: a year, height: cm
    boolean link = true; TreeMap<Integer, Double> kilos = new TreeMap<Integer, Double>();      // weights from Weigh-In, by day. They stay there: they're read again each time and never saved here
    boolean you = false; int hue = 0; Chat chat = new Chat();       // you: the Material You look, in light or dark. hue: its colour, 0 follows the phone
    boolean goals = false;      // these came with goals. A table made somewhere else has none
    int looks = 0;      // how often the fasting screen was opened, so the coach always has something new to say
    int bar = 0;        // 0: the app shows the soft key labels, 1: the phone's own bar does
    int soft = 0; final int[] keys = {0, 0, 0};      // soft keys: 0 not asked yet, 1 has them, 2 has none; and the key codes the user taught
    int ate = Integer.MIN_VALUE;     // "I just ate", without saying what

    static String num(double v) { double r = Math.round(v * 100) / 100.0; return r == Math.rint(r) ? "" + (long) r : ("" + r); }
    static String big(double v) { return String.format(Locale.US, "%,d", Math.round(v)); }

    void add(Entry e) {
        int i = log.size(); while (i > 0 && log.get(i - 1).at > e.at) i--;
        log.add(i, e);
    }
    /** The place of the first food at or after this time. The log is always in order of time, so a day is found without going through years of it. */
    private int from(int at) { int lo = 0, hi = log.size(); while (lo < hi) { int m = (lo + hi) >>> 1; if (log.get(m).at < at) lo = m + 1; else hi = m; } return lo; }
    private List<Entry> part(int day) { return log.subList(from(day * 1440), from((day + 1) * 1440)); }
    List<Entry> on(int day) { return new ArrayList<Entry>(part(day)); }
    /** From the first of these days up to, and not including, the last. */
    List<Entry> between(int day, int end) { return new ArrayList<Entry>(log.subList(from(day * 1440), from(end * 1440))); }
    boolean any(int day) { return !part(day).isEmpty(); }
    /** calories, protein, carbs, fat for a day. */
    double[] sum(int day) {
        double[] t = new double[4];
        for (Entry e : part(day)) { t[0] += z(e.kcal); t[1] += z(e.protein); t[2] += z(e.carbs); t[3] += z(e.fat); }
        return t;
    }
    double net(int day) { double n = 0; for (Entry e : part(day)) n += e.net(); return n; }
    int water(int day) { Integer n = drunk.get(day); return n == null ? 0 : n; }
    void drink(int day, int by) { int n = Math.max(0, Math.min(30, water(day) + by)); if (n == 0) drunk.remove(day); else drunk.put(day, n); }
    double fiber(int day) { double n = 0; for (Entry e : part(day)) n += z(e.fiber); return n; }
    /** Days in a row with food logged and net carbs within the limit, since keto was turned on. Today counts once something is logged. */
    int ketoDays(int today) {
        int c = 0, d = today; if (!any(d)) d--;
        while (d >= ketoFrom && any(d) && net(d) <= ketoLimit + .05) { c++; d--; }
        return c;
    }
    private static double z(double v) { return Double.isNaN(v) ? 0 : v; }
    /** The fasting window, in minutes. */
    int fastLen() { return Dates.mod(fastEnd - fastStart, 1440); }
    void hours(int start, int len) { len = Math.max(Window.MIN, Math.min(Window.MAX, len)); fastStart = Dates.mod(start, 1440); fastEnd = Dates.mod(start + len, 1440); }
    /** The last time anything with real calories was eaten. Black coffee and water don't end a fast. */
    int lastMeal(int now) {
        int t = ate <= now ? ate : Integer.MIN_VALUE;
        for (int i = from(now + 1) - 1; i >= 0; i--) if (log.get(i).kcal >= 10) return Math.max(t, log.get(i).at);
        return t;
    }
    private int lastMealLogged(int at) { for (int i = from(at + 1) - 1; i >= 0; i--) if (log.get(i).kcal >= 10) return log.get(i).at; return Integer.MIN_VALUE; }
    /** Anything with real calories between these times, both included? */
    boolean ateBetween(int a, int b) { if (ate >= a && ate <= b) return true; for (int i = from(a); i < log.size() && log.get(i).at <= b; i++) if (log.get(i).kcal >= 10) return true; return false; }
    /** Longest stretch without food that ended on this day, in minutes; 0 if none. */
    int fastOn(int day) {
        int best = 0, prev = lastMealLogged(day * 1440 - 1);
        for (Entry e : part(day)) if (e.kcal >= 10) {
            if (prev != Integer.MIN_VALUE) { int g = e.at - prev; if (g <= 36 * 60) best = Math.max(best, g); }
            prev = e.at;
        }
        return best;
    }
    Food ownByCode(long c) { if (c > 0) for (Food f : own) if (f.code == c) return f; return null; }

    // ---- CSV
    private static String q(String s) { if (s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) s = s.replaceAll("[\r\n]+", " ").trim(); /* a pasted name can hold a line break, which would end the row */ return s.indexOf(',') < 0 && s.indexOf('"') < 0 && !s.startsWith("#") ? s : '"' + s.replace("\"", "\"\"") + '"'; }
    private static String n(double v) { return Double.isNaN(v) ? "" : num(v); }
    private static String line(Entry e) {
        StringBuilder b = new StringBuilder(128);
        int m = Dates.mod(e.at, 1440);
        b.append(Dates.iso(e.day())).append((m < 600 ? ",0" : ",") + m / 60 + (m % 60 < 10 ? ":0" : ":") + m % 60 + ",").append(MEALS[e.meal]).append(',').append(q(e.name)).append(',').append(num(e.count)).append(',').append(q(e.unit)).append(',').append(num(e.grams));
        for (double v : new double[]{e.kcal, e.protein, e.carbs, e.fat, e.fiber, e.sugar, e.sodium}) b.append(',').append(n(v));
        b.append(',').append(e.code > 0 ? "" + e.code : "").append(',').append(e.ml ? "ml" : "").append("\r\n");
        return b.toString();
    }
    String toCsv() {
        StringBuilder b = new StringBuilder("date,time,meal,food,count,unit,grams,calories,protein_g,carbs_g,fat_g,fiber_g,sugar_g,sodium_mg,barcode,liquid\r\n");
        b.ensureCapacity(log.size() * 110 + 4000); for (Entry e : log) { if (e.line == null) e.line = line(e); b.append(e.line); }
        b.append("#goal,").append(kcal).append(',').append(protein).append(',').append(carbs).append(',').append(fat)
         .append("\r\n#fasting,").append(fasting ? "on" : "off").append(',').append(Math.round(fastLen() / 60f)).append(',').append(coach ? "on" : "off").append(',').append(fastStart).append(',').append(fastEnd).append(',').append(hoursSet ? "set" : "new")
         .append("\r\n#keto,").append(keto ? "on" : "off").append(',').append(ketoLimit).append(',').append(coach ? "on" : "off").append(',').append(ketoFrom).append(',').append(oldProtein).append(',').append(oldFat)
         .append("\r\n#online,").append(online ? "on" : "off").append("\r\n#look,").append(you ? "you" : "minimal").append(',').append(hue).append("\r\n#coach,").append(coach ? "on" : "off").append("\r\n#chat,").append(chat.pack()).append("\r\n#dark,").append(dark ? "on" : "off").append("\r\n#soft,").append(soft).append(',').append(keys[0]).append(',').append(keys[1]).append(',').append(keys[2]).append(',').append(tour ? "tour" : "").append(bar == 1 ? ",phone" : "").append("\r\n#remind,").append(offered ? "asked" : "new"); for (int x : times) b.append(',').append(x);
        b.append("\r\n#notes,").append(level).append(',').append(noteFrom).append(',').append(noteTo).append(',').append(wrap).append(',').append(wrapAt).append(',').append(recap).append("\r\n#looks,").append(looks)
         .append("\r\n#water,").append(water ? "on" : "off").append(',').append(glasses).append("\r\n#link,").append(link ? "on" : "off").append("\r\n"); if (aim > 0) b.append("#aim,").append(aim).append(',').append(aimFrom).append(',').append(aimNeed).append("\r\n");
        if (born > 0 || height > 0 || kg > 0 || sex > 0 || metric) b.append("#body,").append(sex).append(',').append(born).append(',').append(height).append(',').append(active).append(',').append(want).append(',').append(num(kg)).append(',').append(metric ? "metric" : "us").append("\r\n");
        for (Map.Entry<Integer, Integer> e : drunk.entrySet()) b.append("#drunk,").append(Dates.iso(e.getKey())).append(',').append(e.getValue()).append("\r\n"); if (mealOk) b.append("#meal,ok\r\n");
        if (ate != Integer.MIN_VALUE) b.append("#ate,").append(ate).append("\r\n");
        for (Food f : own) {
            b.append("#food,").append(f.code).append(',').append(q(f.name)).append(',').append(q(f.brand)).append(',').append(f.ml ? "ml" : "g").append(',')
             .append(f.portion.isEmpty() ? "" : q(f.portion.get(0))).append(',').append(f.portion.isEmpty() ? "" : num(f.grams.get(0)));
            for (float v : new float[]{f.kcal, f.protein, f.carbs, f.fat, f.fiber, f.sugar, f.sodium}) b.append(',').append(Float.isNaN(v) ? "" : String.format(Locale.US, "%.3f", v));
            b.append("\r\n");
        }
        return b.toString();
    }
    static List<String> split(String line) {
        List<String> r = new ArrayList<String>(16); if (line.indexOf('"') < 0) { int a = 0, b; while ((b = line.indexOf(',', a)) >= 0) { r.add(line.substring(a, b)); a = b + 1; } r.add(line.substring(a)); return r; }
        StringBuilder c = new StringBuilder(); boolean in = false;
        for (int i = 0; i < line.length(); i++) {
            char x = line.charAt(i);
            if (in) { if (x == '"') { if (i + 1 < line.length() && line.charAt(i + 1) == '"') { c.append('"'); i++; } else in = false; } else c.append(x); }
            else if (x == '"') in = true;
            else if (x == ',') { r.add(c.toString()); c.setLength(0); }
            else c.append(x);
        }
        r.add(c.toString()); return r;
    }
    private static double d(List<String> p, int i) { try { String t = p.get(i).trim(); return t.isEmpty() ? Double.NaN : Double.parseDouble(t); } catch (RuntimeException e) { return Double.NaN; } }
    static int parseDay(String s) {
        String[] p = s.trim().split("[-/]"); if (p.length != 3) return Integer.MIN_VALUE;
        try { int a = Integer.parseInt(p[0]), b = Integer.parseInt(p[1]), c = Integer.parseInt(p[2]); int[] v = a > 31 ? new int[]{a, b, c} : new int[]{c, a, b}; return Dates.valid(v[0], v[1], v[2]) ? Dates.of(v[0], v[1], v[2]) : Integer.MIN_VALUE; }
        catch (NumberFormatException e) { return Integer.MIN_VALUE; }
    }
    static Data fromCsv(String t) {
        Data r = new Data(); if (t == null) return r; int one = -1, day = Integer.MIN_VALUE; String date = null; boolean food = true, fast = true, low = true, plan = false, fnote = false, knote = false;      // before 2.2 there were three coaches, each with its own switch
        for (String line : t.replace("\uFEFF", "").split("\r\n|\n|\r")) {
            List<String> p = split(line);
            try {
                String k = p.get(0);
                if (k.equals("#goal")) { r.goals = true; r.kcal = lim(d(p, 1), 1200, 9999, 2000); r.protein = lim(d(p, 2), 0, 2500, 125); r.carbs = lim(d(p, 3), 0, 2500, 225); r.fat = lim(d(p, 4), 0, 2500, 65); }
                else if (k.equals("#fasting")) { r.fasting = p.get(1).equals("on"); fast = !p.get(3).equals("off"); int a = 1200, l = lim(d(p, 2), 8, 22, 16) * 60;      // before 1.7 there was only a number of hours
                    if (p.size() > 5) { a = lim(d(p, 4), 0, 1439, a); l = Dates.mod(lim(d(p, 5), 0, 1439, 720) - a, 1440); r.hoursSet = p.size() > 6 && p.get(6).equals("set"); } r.hours(a, l); }
                else if (k.equals("#keto")) { r.keto = p.get(1).equals("on"); r.ketoLimit = lim(d(p, 2), Keto.MIN, Keto.MAX, 20); low = !p.get(3).equals("off"); r.ketoFrom = lim(d(p, 4), 0, 99999, 0); r.oldProtein = lim(d(p, 5), 0, 2500, 0); r.oldFat = lim(d(p, 6), 0, 2500, 0); }
                else if (k.equals("#meal")) r.mealOk = p.get(1).equals("ok");
                else if (k.equals("#look")) { r.you = p.get(1).equals("you"); r.hue = lim(d(p, 2), 0, Material.HUES.length - 1, 0); }
                else if (k.equals("#foodcoach")) food = !p.get(1).equals("off");
                else if (k.equals("#coach")) one = p.get(1).equals("off") ? 0 : 1;
                else if (k.equals("#chat")) { r.chat = Chat.unpack(p.get(1)); r.chat.merge(); }
                else if (k.equals("#dark")) r.dark = p.get(1).equals("on");
                else if (k.equals("#remind")) { r.offered = p.get(1).equals("asked"); TreeSet<Integer> q = new TreeSet<Integer>(); for (int i = 2; i < p.size() && q.size() < 3; i++) q.add(Math.max(0, Math.min(1439, Integer.parseInt(p.get(i).trim())))); r.times = new int[q.size()]; int i = 0; for (int x : q) r.times[i++] = x; }
                else if (k.equals("#notes")) { plan = true; r.level = lim(d(p, 1), 0, 3, 0); r.noteFrom = lim(d(p, 2), 0, 1439, 360); r.noteTo = lim(d(p, 3), 0, 1439, 1230); r.wrap = lim(d(p, 4), 0, 2, 0); r.wrapAt = lim(d(p, 5), 1080, 1410, 1230); r.recap = lim(d(p, 6), -1, 6, 0); }
                else if (k.equals("#looks")) r.looks = lim(d(p, 1), 0, 999999, 0);
                else if (k.equals("#fastnote")) { fnote = p.get(1).equals("on"); r.noteFrom = lim(d(p, 5), 0, 1439, 360); r.noteTo = lim(d(p, 6), 0, 1439, 1230); r.looks = lim(d(p, 8), 0, 999999, 0); }      // before 4.0, food, fasting and keto each had notifications of their own
                else if (k.equals("#ketonote")) { knote = p.get(1).equals("on"); if (p.size() > 5) { r.wrap = lim(d(p, 4), 0, 2, 0); r.wrapAt = lim(d(p, 5), 1080, 1410, 1230); } }
                else if (k.equals("#water")) { r.water = p.get(1).equals("on"); r.glasses = lim(d(p, 2), 1, 20, 8); }
                else if (k.equals("#drunk")) { int t1 = parseDay(p.get(1)), n = lim(d(p, 2), 0, 30, 0); if (t1 != Integer.MIN_VALUE && n > 0) r.drunk.put(t1, n); }
                else if (k.equals("#link")) r.link = !p.get(1).equals("off");
                else if (k.equals("#aim")) { r.aim = lim(d(p, 1), 0, Aim.KINDS, 0); r.aimFrom = lim(d(p, 2), 0, 99999, 0); r.aimNeed = lim(d(p, 3), 1, 7, 3); }
                else if (k.equals("#body")) { r.sex = lim(d(p, 1), 0, 3, 0); r.born = lim(d(p, 2), 0, 2200, 0); r.height = lim(d(p, 3), 0, 250, 0); r.active = lim(d(p, 4), 0, 3, 0); r.want = lim(d(p, 5), -1, 1, 0); double w = d(p, 6); r.kg = w >= 20 && w <= 400 ? w : 0; r.metric = p.get(7).equals("metric"); }
                else if (k.equals("#soft")) { r.soft = Integer.parseInt(p.get(1)); for (int i = 0; i < 3; i++) r.keys[i] = Integer.parseInt(p.get(i + 2)); r.tour = p.get(5).equals("tour"); r.bar = p.size() > 6 && p.get(6).equals("phone") ? 1 : 0; }
                else if (k.equals("#online")) r.online = !p.get(1).equals("off");
                else if (k.equals("#ate")) r.ate = Integer.parseInt(p.get(1));
                else if (k.equals("#food")) {
                    Food f = new Food(); f.own = true; f.code = Long.parseLong(p.get(1)); f.name = p.get(2); f.brand = p.get(3); f.ml = p.get(4).equals("ml");
                    if (!Double.isNaN(d(p, 6))) f.portion(p.get(5), (float) d(p, 6));
                    f.kcal = (float) d(p, 7); f.protein = (float) d(p, 8); f.carbs = (float) d(p, 9); f.fat = (float) d(p, 10); f.fiber = (float) d(p, 11); f.sugar = (float) d(p, 12); f.sodium = (float) d(p, 13);
                    if (!f.name.isEmpty() && !Float.isNaN(f.kcal)) r.own.add(f);
                } else if (!k.startsWith("#")) {
                    if (!k.equals(date)) { date = k; day = parseDay(k); } if (day == Integer.MIN_VALUE) continue;
                    String[] hm = p.get(1).split(":"); Entry e = new Entry(); e.at = day * 1440 + Integer.parseInt(hm[0].trim()) * 60 + Integer.parseInt(hm[1].trim().substring(0, 2));
                    for (int i = 0; i < 4; i++) if (MEALS[i].equalsIgnoreCase(p.get(2))) e.meal = i;
                    e.name = p.get(3); e.count = d(p, 4); e.unit = p.get(5); e.grams = d(p, 6); e.kcal = d(p, 7); e.protein = d(p, 8); e.carbs = d(p, 9); e.fat = d(p, 10); e.fiber = d(p, 11); e.sugar = d(p, 12); e.sodium = d(p, 13);
                    double c = d(p, 14); e.code = Double.isNaN(c) ? 0 : (long) c; e.ml = p.size() > 15 && p.get(15).equals("ml");
                    if (e.name.isEmpty() || Double.isNaN(e.kcal) || !(e.count > 0) || !(e.grams > 0)) continue;
                    r.add(e);
                }
            } catch (RuntimeException e) { /* skip a damaged line, keep the rest */ }
        }
        if (!plan) { if (r.times.length > 0 || fnote && r.fasting || knote && r.keto) r.level = Plan.NORMAL; else if (r.wrap == 1) r.level = Plan.QUIET; if (Arrays.equals(r.times, new int[]{540, 780, 1140})) r.times = new int[0]; }      // the usual times are the automatic ones now
        r.coach = one >= 0 ? one == 1 : food || fast && r.fasting || low && r.keto; return r;
    }
    private static int lim(double v, int lo, int hi, int def) { return Double.isNaN(v) ? def : (int) Math.max(lo, Math.min(hi, v)); }
}
