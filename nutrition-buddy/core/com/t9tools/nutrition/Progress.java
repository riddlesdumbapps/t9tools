package com.t9tools.nutrition;

import java.util.*;

/**
 * My progress. Left and right go through the pages, 1 to 5 choose how far back, up and down read on. OK steps into the chart, where left and right go from bar
 * to bar and OK opens that day, week or month. Back always takes one step out. There's only a page for fasting, net carbs, water or weight when that's in use.
 */
final class Progress {
    static final int OVER = 0, CAL = 1, FAST = 2, NET = 3, WATER = 4, WEIGHT = 5, FOODS = 6, PATTERN = 7, MORE = 8, ALL = 4;
    static final String[] NAME = {"Overview", "Calories and macros", "Fasting", "Net carbs", "Water", "Weight", "Foods", "Patterns", "More nutrients"}, SPAN = {"Week", "Month", "3 mo", "Year", "All"};
    private static final String[] BEFORE = {"the week before", "the month before", "the 3 months before", "the year before", ""}; private static final int[] DAYS = {7, 30, 91, 365, 0};
    private final App a; int page = OVER, period = 0, pick = -1; private final List<int[]> into = new ArrayList<int[]>(); private float scroll; private int shown = -1, shownSpan = -1;
    Progress(App app) { a = app; }

    int[] pages() { Data s = a.s; int n = 0; int[] r = new int[9]; for (int i = 0; i < 9; i++) if (i == FAST ? s.fasting : i == NET ? s.keto : i == WATER ? s.water : i == WEIGHT ? s.link && s.kilos.size() > 1 : true) r[n++] = i; return Arrays.copyOf(r, n); }
    private int at() { int[] p = pages(); for (int i = 0; i < p.length; i++) if (p[i] == page) return i; return 0; }
    void open(int p) { page = p; page = pages()[at()]; into.clear(); pick = -1; scroll = 0; }
    /** Back from the chat, just as it was. */
    void back() { pick = -1; }
    boolean chart() { return page == CAL || page == FAST || page == NET || page == WATER; }

    // ---------------------------------------------------------------- the numbers, kept until something changes
    private Report now, prev; private long made; private int madeFor;
    private int[] range() { int t = a.today(); if (!into.isEmpty()) return into.get(into.size() - 1); if (period < ALL) return new int[]{t - DAYS[period], t + 1}; List<Data.Entry> l = a.s.log; int first = l.isEmpty() ? t - 7 : l.get(0).day(); if (!a.s.drunk.isEmpty()) first = Math.min(first, a.s.drunk.firstKey()); return new int[]{Math.min(first, t - 7), t + 1}; }
    Report report() {
        int[] q = range(); int t = a.today(); long key = q[0] * 200003L + q[1] * 31L + t; if (now != null && made == key && madeFor == a.changes && now.d == a.s) return now; made = key; madeFor = a.changes; now = new Report(a.s, q[0], q[1], t);
        prev = into.isEmpty() && period < ALL ? new Report(a.s, q[0] - DAYS[period], q[0], t) : null; return now;
    }
    private int what() { return page == FAST ? Report.FASTED : page == NET ? Report.NET : page == WATER ? Report.WATER : Report.KCAL; }
    List<Report.Bar> bars() { return report().bars(what()); }

    // ---------------------------------------------------------------- keys
    void key(int k) {
        int[] p = pages(); int i = at(); page = p[i]; if (k >= 1 && k <= 5) { period = k - 1; into.clear(); pick = -1; scroll = 0; return; }
        List<Report.Bar> l = chart() ? bars() : new ArrayList<Report.Bar>(); pick = Math.min(pick, l.size() - 1);
        if (k == App.LEFT || k == App.RIGHT) { int d = k == App.LEFT ? -1 : 1; if (pick >= 0) pick = Math.max(0, Math.min(l.size() - 1, pick + d)); else { page = p[Dates.mod(i + d, p.length)]; scroll = 0; } }
        else if (k == App.UP) scroll = Math.max(0, scroll - 45); else if (k == App.DOWN) scroll += 45;
        else if (k == App.BACK) { if (pick >= 0) pick = -1; else if (!into.isEmpty()) { into.remove(into.size() - 1); scroll = 0; } else a.leaveProgress(); }
        else if (k == App.OK && !l.isEmpty()) {
            if (pick < 0) { pick = l.size() - 1; while (pick > 0 && Double.isNaN(l.get(pick).v)) pick--; scroll = 0; }
            else { Report.Bar b = l.get(pick); if (b.to - b.from == 1) a.openDay(b.from); else { into.add(new int[]{b.from, Math.min(b.to, a.today() + 1)}); pick = -1; scroll = 0; } }
        }
    }
    void next() { key(1 + (into.isEmpty() ? (period + 1) % 5 : period)); }
    /** What to ask the buddy from here. */
    int question() { return page == FAST ? Advice.FASTS : page == NET ? Advice.SOURCES : page == WATER ? Advice.WATER : page == WEIGHT ? Advice.WEIGHT : page == FOODS ? Advice.PROTEIN : page == PATTERN ? Advice.PATTERN : page == MORE ? Advice.FIBRE : Advice.WEEK; }
    static int page(int question) { switch (question) { case Advice.FASTS: case Asks.DID: return FAST; case Advice.SOURCES: case Advice.KETOSIS: case Advice.SLIP: return NET; case Advice.WATER: return WATER; case Advice.WEIGHT: return WEIGHT; case Advice.PATTERN: return PATTERN; case Advice.FIBRE: case Advice.SALT: return MORE; case Advice.PROTEIN: case Asks.YDAY: return CAL; default: return OVER; } }

    // ---------------------------------------------------------------- drawing
    private Gfx g; private float W; private boolean dry;
    private void text(String t, float x, float y, float z, boolean b, int c, int al) { if (!dry) g.text(t, x, y, z, b, c, al); }
    private float para(String t, float y, float z, int c) { for (String l : App.wrap(g, t, W - 20, z)) { y += z + 4; text(l, 10, y, z, false, c, Gfx.LEFT); } return y; }
    private float head(String t, float y) { text(t, 10, y + 19, 14, true, App.INK, Gfx.LEFT); return y + 25; }
    private static String range(int x, int y) { return y - x == 1 ? Dates.DOW[Dates.dow(x)] + ", " + Dates.md(x) : Dates.md(x) + " to " + Dates.md(y - 1); }

    void draw(Gfx gg, float H) {
        g = gg; W = g.width(); int[] p = pages(); int i = at(); page = p[i]; Report r = report(); a.title(NAME[page], i + 1 + " of " + p.length); float y0 = 28.5f, top = y0 + 25;
        if (into.isEmpty()) { float x = 6, w = (W - 12) / 5; for (int j = 0; j < 5; j++) { boolean on = j == period; String t = SPAN[j]; float z = 12, all = g.measure(j + 1 + " ", 10, false) + g.measure(t, z, on), at = x + (w - all) / 2; if (on) g.round(x + 1, y0 + 3, w - 2, 19, 9, App.WASH); g.text("" + (j + 1), at, y0 + 16.5f, 10, false, App.SUB, Gfx.LEFT); g.text(t, at + g.measure(j + 1 + " ", 10, false), y0 + 16.5f, z, on, App.INK, Gfx.LEFT); a.tapped(x, y0, w, 25, j); x += w; } }
        else { int[] q = range(); g.text(range(q[0], q[1]), W / 2, y0 + 17, 13, true, App.INK, Gfx.CENTER); }
        g.line(0, top, W, top, .5f, App.HAIR); float view = H - 20 - top; if (shown != page || shownSpan != period) { shown = page; shownSpan = period; scroll = 0; }
        dry = true; float all = body(r, top) - top + 8; dry = false; scroll = Math.max(0, Math.min(scroll, Math.max(0, all - view)));
        g.clip(0, top, W, view); body(r, top - scroll); if (all > view + 1) { float b = Math.max(14, view * view / all); g.round(W - 3, top + (view - b) * scroll / (all - view), 2, b, 1, 0xFF9A9A9A); } g.unclip();
        a.footer(pick >= 0 ? "\u2039 \u203a: choose \u00b7 OK: open \u00b7 Back: done" : "\u2039 \u203a: page \u00b7 1 to 5: how far back" + (chart() ? " \u00b7 OK: look closer" : ""));
    }
    private float body(Report r, float y) {
        switch (page) { case OVER: return over(r, y); case CAL: return calories(r, y); case FAST: return fasting(r, y); case NET: return carbs(r, y); case WATER: return water(r, y); case WEIGHT: return weight(r, y); case FOODS: return foods(r, y); case PATTERN: return patterns(r, y); default: return nutrients(r, y); }
    }
    /** How this compares with the same stretch before it, or nothing when there's too little to go by. */
    private String than(double v, double was, String unit, boolean enough) { if (prev == null || !enough) return ""; double d = v - was; return Math.abs(d) < Math.max(was * .03, .5) ? "About the same as " + BEFORE[period] : num(Math.abs(d)) + unit + (d > 0 ? " more" : " less") + " than " + BEFORE[period]; }
    private static String num(double v) { return v < 10 && Math.abs(v - Math.rint(v)) > .04 ? Data.num(Math.round(v * 10) / 10.0) : Data.big(v); }
    private String avg(int i, String unit) { return than(now.avg[i], prev == null ? 0 : prev.avg[i], unit, prev != null && prev.full >= 3 && now.full >= 3); }
    /** A name, a number and up to two lines about it. */
    private float fact(String n, String v, float y, String... more) {
        float vw = g.measure(v, 14, true); text(a.fit(n, W - 26 - vw, 13.5f, false), 10, y + 17, 13.5f, false, App.INK, Gfx.LEFT); text(v, W - 10, y + 17, 14, true, App.INK, Gfx.RIGHT); y += 18; for (String t : more) if (!t.isEmpty()) for (String l : App.wrap(g, t, W - 20, 12)) { y += 15; text(l, 10, y, 12, false, App.SUB, Gfx.LEFT); }
        y += 7; if (!dry) g.line(8, y, W - 8, y, .5f, App.HAIR); return y;
    }
    private float over(Report r, float y) {
        Data s = a.s; int t = a.today(), n = Math.min(r.to, t) - r.from; if (r.logged == 0 && r.watered == 0) return para("Your progress fills in as you log. Come back after a day or two, and there will be something to see.", y + 6, 14, App.SUB);
        y = fact("Days logged", r.logged + " of " + n, y, r.streak > 2 ? "Longest run: " + r.streak + " days in a row" : ""); if (r.full == 0) y = para("The averages start once there's a full day in the log.", y + 3, 13, App.SUB) + 6;
        else { y = fact("Calories a day", Data.big(r.avg[0]), y, "Your goal is " + Data.big(s.kcal), avg(0, "")); if (s.protein > 0) y = fact("Protein a day", Data.big(r.avg[1]) + " g", y, "Your goal is " + s.protein + " g", avg(1, " g")); if (s.keto) y = fact("Net carbs a day", Keto.g(r.avg[4]), y, "Under your limit on " + r.under + " of " + r.logged + (r.logged == 1 ? " day" : " days")); }
        if (s.fasting && r.fasts > 0) y = fact("Fasts", Fast.span(r.fastAvg), y, "Finished " + r.fasted + " of " + r.fasts); if (s.water && r.watered > 0) y = fact("Water a day", num(r.glasses) + (num(r.glasses).equals("1") ? " glass" : " glasses"), y, "Your goal is " + s.glasses);
        if (s.link && s.kilos.size() > 1) { double[] w = Report.weights(s, r.from, r.to); y = fact("Weight", Need.weight(s, s.kilos.lastEntry().getValue()), y, w == null ? "" : Math.abs(w[1] - w[0]) < .1 ? "Steady over this time" : Need.weight(s, Math.abs(w[1] - w[0])) + (w[1] < w[0] ? " down" : " up") + " over this time"); }
        if (Aim.on(s) && !Aim.over(s, t)) { y = head("This week's goal", y + 3); text(Aim.title(s), 10, y + 9, 13.5f, false, App.INK, Gfx.LEFT); if (!dry) a.meter(10, y + 17, W - 20, 7, Aim.done(s, t) / (double) s.aimNeed, App.GREEN); text(Aim.how(s, t), 10, y + 39, 12, false, App.SUB, Gfx.LEFT); y += 46; }
        if (r.full >= 7) { y = head("What stands out", y + 3); y = para(Advice.pattern(r, false), y - 6, 13, App.INK); } text("Averages use your " + r.full + " full days.", 10, y + 20, 12, false, App.SUB, Gfx.LEFT); return r.full > 1 ? y + 24 : y;
    }
    private float calories(Report r, float y) {
        Data s = a.s; y = chart(y, s.kcal, App.GREEN, "Goal: " + Data.big(s.kcal) + " calories"); if (r.full == 0) return para("Averages start once there's a full day in the log.", y, 13, App.SUB);
        y = fact("Average a day", Data.big(r.avg[0]), y, avg(0, "")); int in = 0; for (int i = 0; i < r.days.length; i++) if (r.from + i < r.today && r.days[i].whole && Math.abs(r.days[i].v[0] - s.kcal) <= s.kcal * .1) in++; y = fact("Close to your goal", in + (in == 1 ? " day" : " days"), y, "Within 10%, out of " + r.full + " full days");
        int[] goal = {s.protein, s.keto ? s.ketoLimit : s.carbs, s.fat}; for (int i = 0; i < 3; i++) { double v = i == 1 && s.keto ? r.avg[4] : r.avg[i + 1]; String n = i == 1 && s.keto ? "Net carbs" : App.MACROS[i]; if (!dry) g.dot(14, y + 13, 3.5f, App.MACRO[i]); text(n, 23, y + 17, 13.5f, false, App.INK, Gfx.LEFT); text(Data.big(v) + " of " + goal[i] + " g", W - 10, y + 17, 13.5f, true, App.INK, Gfx.RIGHT); if (!dry) a.meter(10, y + 23, W - 20, 6, goal[i] == 0 ? 0 : v / goal[i], App.MACRO[i]); y += 32; String c = i == 0 ? avg(1, " g") : ""; if (!c.isEmpty()) { text(c, 10, y + 11, 12, false, App.SUB, Gfx.LEFT); y += 15; } }
        double k = r.avg[1] * 4 + r.avg[2] * 4 + r.avg[3] * 9; return k <= 0 ? y : para("Of your calories, " + Math.round(r.avg[1] * 400 / k) + "% come from protein, " + Math.round(r.avg[2] * 400 / k) + "% from carbs and " + Math.round(r.avg[3] * 900 / k) + "% from fat.", y + 2, 13, App.SUB);
    }
    private float fasting(Report r, float y) {
        Data s = a.s; y = chart(y, s.fastLen(), App.BLUE, "Your fast: " + Fast.span(s.fastLen())); if (r.fasts == 0) return para("Fasts show up here once your meals are in the log. I measure the time between them.", y, 13, App.SUB);
        y = fact("Average fast", Fast.span(r.fastAvg), y); y = fact("Finished", r.fasted + " of " + r.fasts, y, "Half an hour early still counts"); int best = 0, run = 0, most = 0; for (Report.Day d : r.days) { best = Math.max(best, Math.min(d.fast, 1320)); run = d.fast >= s.fastLen() - 30 ? run + 1 : 0; most = Math.max(most, run); }
        if (most > 1) y = fact("Most in a row", most + " days", y); return para("Each bar is the longest time without food that ended that day. Shorter ones count too.", y + 1, 12.5f, App.SUB);
    }
    private float carbs(Report r, float y) {
        Data s = a.s; y = chart(y, s.ketoLimit, App.C_CARB, "Limit: " + s.ketoLimit + " g"); if (r.logged == 0) return para("Days with nothing logged aren't counted.", y, 13, App.SUB);
        if (r.full > 0) y = fact("Average a day", Keto.g(r.avg[4]), y, avg(4, " g")); y = fact("Under your limit", r.under + " of " + r.logged + " days", y); List<Report.Item> l = r.top(3, 5); if (l.isEmpty()) return y; y = head("Where they came from", y + 3); double all = 0; for (Report.Item i : r.foods.values()) all += i.net; return list(l, 3, all, App.C_CARB, y);
    }
    private float water(Report r, float y) { Data s = a.s; y = chart(y, s.glasses, App.C_PRO, "Goal: " + s.glasses + " glasses"); if (r.watered == 0) return para("Press 9 on the main screen each time you have a glass.", y, 13, App.SUB); int met = 0; for (int i = 0; i < r.days.length; i++) if (r.from + i < r.today && r.days[i].water >= s.glasses) met++; y = fact("Average a day", num(r.glasses), y, than(r.glasses, prev == null ? 0 : prev.glasses, "", prev != null && prev.watered >= 3 && r.watered >= 3)); return fact("Goal reached", met + (met == 1 ? " day" : " days"), y, "Out of " + r.watered + (r.watered == 1 ? " day" : " days") + " with water logged"); }
    private float weight(Report r, float y) {
        Data s = a.s; SortedMap<Integer, Double> m = s.kilos.subMap(r.from, r.to); if (m.size() < 2) { y = fact("Latest", Need.weight(s, s.kilos.lastEntry().getValue()), y, Dates.nice(s.kilos.lastKey(), a.today())); return para("There are fewer than two weigh-ins in this time. Choose a longer one with the number keys.", y + 2, 13, App.SUB); }
        double lo = Double.MAX_VALUE, hi = 0; for (double v : m.values()) { lo = Math.min(lo, v); hi = Math.max(hi, v); } double pad = Math.max(.7, (hi - lo) * .15); lo -= pad; hi += pad; float h = 112, x0 = 10, w = W - 20, top = y + 16; int first = m.firstKey(), last = m.lastKey(); float[] line = new float[Math.min(400, m.size()) * 2]; int n = 0, i = 0, step = Math.max(1, (m.size() + 399) / 400);
        for (Map.Entry<Integer, Double> e : m.entrySet()) if (i++ % step == 0 && n < line.length / 2) { line[n * 2] = x0 + w * (e.getKey() - first) / Math.max(1, last - first); line[n * 2 + 1] = top + (float) ((hi - e.getValue()) / (hi - lo)) * h; n++; }
        if (!dry) { g.line(8, top + h, W - 8, top + h, .8f, 0xFF9A9A9A); if (n > 1) g.path(line, n, 2.2f, App.C_FAT); if (n <= 31) for (i = 0; i < n; i++) g.dot(line[i * 2], line[i * 2 + 1], 2.6f, App.C_FAT); } text(Dates.md(first), 8, top + h + 14, 11.5f, false, App.SUB, Gfx.LEFT); text(Dates.md(last), W - 8, top + h + 14, 11.5f, false, App.SUB, Gfx.RIGHT); y = top + h + 20;
        double[] c = Report.weights(s, r.from, r.to); y = fact("Latest", Need.weight(s, s.kilos.lastEntry().getValue()), y); if (c != null) y = fact("Change", Math.abs(c[1] - c[0]) < .1 ? "Steady" : Need.weight(s, Math.abs(c[1] - c[0])) + (c[1] < c[0] ? " down" : " up"), y, "From the first few weigh-ins to the last few"); if (r.full >= 3) y = fact("Calories in this time", Data.big(r.avg[0]), y, "Average a day"); return para("From Weigh-In. Single days are mostly water, so go by the line.", y + 1, 12.5f, App.SUB);
    }
    private float foods(Report r, float y) {
        if (r.foods.isEmpty()) return para("The foods you log show up here, with what they add.", y + 6, 14, App.SUB); double[] all = new double[4]; for (Report.Item i : r.foods.values()) for (int j = 0; j < 4; j++) all[j] += Report.worth(i, j);
        String[] n = {"What you have most often", "Where your calories come from", "Where your protein comes from", "Where your net carbs come from"}; int[] c = {App.GREEN, App.GREEN, App.C_PRO, App.C_CARB}; for (int j = 0; j < (a.s.keto ? 4 : 3); j++) { List<Report.Item> l = r.top(j, 5); if (l.isEmpty()) continue; y = list(l, j, all[j], c[j], head(n[j], y + (j == 0 ? 0 : 5))); } return y;
    }
    private float list(List<Report.Item> l, int by, double all, int c, float y) {
        double most = Report.worth(l.get(0), by); for (Report.Item i : l) { double v = Report.worth(i, by); String t = by == 0 ? i.n + (i.n == 1 ? " time" : " times") : Math.round(v / Math.max(1e-9, all) * 100) + "%"; float vw = g.measure(t, 13, true); text(a.fit(i.name, W - 30 - vw, 13, false), 10, y + 13, 13, false, App.INK, Gfx.LEFT); text(t, W - 10, y + 13, 13, true, App.INK, Gfx.RIGHT); if (!dry) a.meter(10, y + 18, W - 20, 5, v / most, c); y += 29; } return y;
    }
    private float patterns(Report r, float y) {
        if (r.full < 7) return para(Advice.pattern(r, false), y + 6, 14, App.SUB); y = head("Calories by day of the week", y); double mx = a.s.kcal; for (double v : r.week) mx = Math.max(mx, v); float h = 78, cw = (W - 16) / 7, base = y + 14 + h; for (int i = 0; i < 7; i++) { int d = (i + 1) % 7; float cx = 8 + cw * (i + .5f), b = (float) (r.week[d] / mx) * h; boolean we = d == 0 || d == 6; if (!dry && b > 1) g.round(cx - 10, base - b, 20, b, 3, we ? App.C_FAT : App.GREEN); text(Dates.DOW[d], cx, base + 14, 11.5f, false, App.SUB, Gfx.CENTER); if (b > 1) text(Data.big(r.week[d]), cx, base - b - 4, 10.5f, false, App.INK, Gfx.CENTER); } if (!dry) g.line(8, base, W - 8, base, .8f, 0xFF9A9A9A); y = base + 20;
        double wd = r.part(false), we = r.part(true); if (wd > 0 && we > 0) { y = fact("Weekdays", Data.big(wd), y); y = fact("Weekends", Data.big(we), y); } y = head("Calories by meal", y + 3); double all = 0; for (double v : r.meal) all += v; for (int i = 0; i < 4; i++) { text(Data.MEALS[i] + (i == 3 ? "s" : ""), 10, y + 13, 13, false, App.INK, Gfx.LEFT); text(Data.big(r.meal[i]) + " \u00b7 " + Math.round(r.meal[i] / Math.max(1, all) * 100) + "%", W - 10, y + 13, 13, true, App.INK, Gfx.RIGHT); if (!dry) a.meter(10, y + 18, W - 20, 5, r.meal[i] / Math.max(1, all), App.GREEN); y += 29; }
        if (r.first >= 0) { y = fact("First bite, usually", Reminder.clock(r.first / 15 * 15), y); y = fact("Last bite, usually", Reminder.clock(r.last / 15 * 15), y); } return y;
    }
    private float nutrients(Report r, float y) {
        if (r.full == 0) return para("Fibre, sugar and sodium show up here after your first full day.", y + 6, 14, App.SUB); String[] n = {"Fibre", "Sugar", "Sodium"}, u = {" g", " g", " mg"}, t = {"Around 25 to 35 g a day is a common goal for adults.", "This counts all sugar, also what's in fruit and milk. It's the added kind that's worth keeping low.", "Most health advice is to stay under 2,300 mg a day."};
        for (int i = 0; i < 3; i++) { boolean some = r.listed[i] >= .3; y = fact(n[i] + " a day", some ? Data.big(r.extra[i]) + u[i] : "Not enough listed", y, some ? t[i] : "", "Listed on foods that make up " + Math.round(r.listed[i] * 100) + "% of your calories" + (some && r.listed[i] < .9 ? ", so the real number is higher." : ".")); }
        return para("Many labels and older entries leave these out.", y + 1, 12.5f, App.SUB);
    }

    // ---------------------------------------------------------------- the bars
    private String value(double v) { return Double.isNaN(v) ? page == WATER ? "nothing logged" : page == FAST ? "no fast seen" : "nothing to show" : page == FAST ? Fast.span((int) Math.round(v)) : page == NET ? Keto.g(v) + " of net carbs" : page == WATER ? num(v) + (num(v).equals("1") ? " glass" : " glasses") : Data.big(v) + " calories"; }
    private float chart(float y, double goal, int color, String line) {
        List<Report.Bar> l = bars(); int n = Math.max(1, l.size()); boolean few = n <= 8; double mx = goal; for (Report.Bar b : l) if (!Double.isNaN(b.v)) mx = Math.max(mx, b.v); pick = Math.min(pick, l.size() - 1); float h = 104, top = y + 22, base = top + h, cw = (W - 16) / n, bw = Math.min(20, cw - (cw > 8 ? 3 : 1.2f));
        if (pick >= 0) { Report.Bar b = l.get(pick); String t = (b.today ? "Today so far" : range(b.from, b.to)) + ": " + value(b.v); text(a.fit(t, W - 16, 13, true), W / 2, y + 14, 13, true, App.INK, Gfx.CENTER); }
        if (!dry) {
            float right = -99; for (int i = 0; i < l.size(); i++) { Report.Bar b = l.get(i); float cx = 8 + cw * (i + .5f), bh = Double.isNaN(b.v) ? 0 : (float) (b.v / mx) * h; if (i == pick) g.round(cx - bw / 2 - 2, top - 2, bw + 4, h + 4, 3, App.WASH); if (bh > .7f) { g.round(cx - bw / 2, base - bh, bw, bh, Math.min(3, Math.min(bw, bh) / 2), i == pick ? App.BLUE == color ? App.C_FAT : App.BLUE : color); if (b.today) g.round(cx - bw / 2 + 2, base - bh + 2, bw - 4, Math.max(0, bh - 2), 2, App.WHITE); }
                float z = few ? 11 : 11.5f, w = g.measure(b.label, z, false), x = Math.max(8 + w / 2, Math.min(W - 8 - w / 2, cx)); if (!b.label.isEmpty() && (few || x - w / 2 > right + 4)) { g.text(b.label, x, base + 14, z, i == pick, App.SUB, Gfx.CENTER); right = x + w / 2; }
                if (few && pick < 0 && bh > 0) { String v = page == FAST ? Data.num(Math.round(b.v / 6) / 10.0) : page == NET ? Math.round(b.v) + "g" : num(b.v); float vz = 11; while (vz > 7 && g.measure(v, vz, false) > cw - 1) vz -= .25f; g.text(v, cx, base - bh - 4, vz, false, App.INK, Gfx.CENTER); } }
            g.line(8, base, W - 8, base, .8f, 0xFF9A9A9A); float gy = base - (float) (goal / mx) * h; for (float x = 8; x < W - 8; x += 7) g.line(x, gy, Math.min(W - 8, x + 4), gy, 1.2f, App.INK);
        }
        boolean days = l.isEmpty() || l.get(0).to - l.get(0).from == 1; text(a.fit("- -  " + line + (days ? "" : ", averaged"), W - 16, 12.5f, false), 10, base + 31, 12.5f, false, App.SUB, Gfx.LEFT); return base + 36;
    }
}
