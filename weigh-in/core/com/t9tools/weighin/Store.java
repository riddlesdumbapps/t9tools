package com.t9tools.weighin;

import java.util.*;

/** All user data. Weights are held in kg; one weigh-in per day. The save file is the same CSV the user exports. */
final class Store {
    static final double LB = 0.45359237;
    static final double MIN_KG = 20, MAX_LB = 900, MAX_KG = 400;

    final TreeMap<Integer, Double> kg = new TreeMap<Integer, Double>();
    /** Small notes the coach keeps so it does not repeat itself. */
    final TreeMap<String, Integer> memo = new TreeMap<String, Integer>();
    boolean lb = true, feet = true, coach = true, setup = false, dark = false, tour = false;
    boolean you = false; int hue = 0;       // you: the Material You look, in light or dark. hue: its colour, 0 follows the phone
    Chat chat = new Chat();
    boolean remind = false, offered = false; int remindAt = 480;       // daily notification, in minutes after midnight
    int bar = 0;        // 0: the app shows the soft key labels, 1: the phone's own bar does
    int soft = 0; final int[] keys = {0, 0, 0};      // soft keys: 0 not asked yet, 1 has them, 2 has none; and the key codes the user taught
    double heightCm = 0, goalKg = 0, startKg = 0;

    double show(double k) { return lb ? k / LB : k; }
    double toKg(double shown) { return lb ? shown * LB : shown; }
    String unit() { return lb ? "lb" : "kg"; }
    static String one(double v) { return fixed(v, 1); }
    /** The same as String.format("%.<places>f"), many times faster. Anything unusual, or right between two answers, goes to the real one. */
    static String fixed(double v, int places) {
        double x = Math.abs(v) * TEN[places] + .5; long n = (long) x;
        if (!(x < 1e12) || Math.abs(x - Math.rint(x)) < 1e-3) return String.format(Locale.US, "%." + places + "f", v);
        String t = Long.toString(n); while (t.length() <= places) t = "0" + t; int p = t.length() - places;
        return (v < 0 ? "-" : "") + t.substring(0, p) + "." + t.substring(p);
    }
    private static final double[] TEN = {1, 10, 100, 1000, 10000};
    String fmt(double k) { return one(show(k)); }
    String fmtU(double k) { return fmt(k) + "\u00a0" + unit(); }
    String signed(double k) {
        String s = one(Math.abs(show(k)));
        return s.equals("0.0") ? s : (k < 0 ? "\u2212" : "+") + s;
    }
    String height() {
        if (heightCm <= 0) return "Not set";
        if (!feet) return (Math.round(heightCm * 10) % 10 == 0 ? "" + Math.round(heightCm) : one(heightCm)) + " cm";
        int in = (int) Math.round(heightCm / 2.54);
        return in / 12 + " ft " + in % 12 + " in";
    }
    double bmi(double k) { return heightCm <= 0 ? 0 : k / (heightCm * heightCm / 10000); }
    double kgAtBmi(double b) { return b * heightCm * heightCm / 10000; }

    /** Picking a goal marks where the journey starts, for the progress bar. */
    void setGoal(double k, double from) { goalKg = k; startKg = from; forgetGoalMemos(); }
    void forgetGoalMemos() {
        for (Iterator<String> i = memo.keySet().iterator(); i.hasNext(); ) {
            String s = i.next();
            if (s.startsWith("goal") || s.startsWith("pct") || s.startsWith("eta") || s.startsWith("lost")) i.remove();
        }
    }

    /** One of these, by the coach's own turn, so it changes from chat to chat. */
    String pickFrom(String... v) { return chat.pick(v); }
    String toCsv(boolean forExport) {
        StringBuilder b = new StringBuilder(4096 + kg.size() * (forExport ? 48 : 28)); b.append("date,weight_lb,weight_kg,trend_lb,trend_kg,bmi\r\n");
        Stats st = forExport ? new Stats(this, 0) : null;
        int i = 0;
        for (Map.Entry<Integer, Double> e : kg.entrySet()) {
            double k = e.getValue();
            b.append(Dates.iso(e.getKey())).append(',').append(fixed(k / LB, 1)).append(',').append(fixed(k, 4));
            if (forExport) {
                b.append(',').append(fixed(st.trend[i] / LB, 2)).append(',').append(fixed(st.trend[i], 2)).append(',');
                if (heightCm > 0) b.append(one(bmi(k)));
            }
            b.append("\r\n");
            i++;
        }
        b.append("#unit,").append(unit()).append("\r\n#height_unit,").append(feet ? "ft" : "cm")
         .append("\r\n#coach,").append(coach ? "on" : "off").append("\r\n");
        if (heightCm > 0) b.append(String.format(Locale.US, "#height_cm,%.2f\r\n", heightCm));
        if (goalKg > 0) b.append(String.format(Locale.US, "#goal_kg,%.4f\r\n", goalKg));
        if (startKg > 0) b.append(String.format(Locale.US, "#start_kg,%.4f\r\n", startKg));
        if (!forExport) {
            b.append("#chat,").append(chat.pack()).append("\r\n#you,").append(you ? 1 : 0).append("\r\n#hue,").append(hue).append("\r\n#dark,").append(dark ? 1 : 0).append("\r\n#setup,").append(setup ? 1 : 0).append("\r\n#tour,").append(tour ? 1 : 0).append("\r\n#remind,").append(remind ? 1 : 0).append("\r\n#remindat,").append(remindAt).append("\r\n#offered,").append(offered ? 1 : 0).append("\r\n#bar,").append(bar).append("\r\n#soft,").append(soft).append("\r\n#key0,").append(keys[0]).append("\r\n#key1,").append(keys[1]).append("\r\n#key2,").append(keys[2]).append("\r\n");
            for (Map.Entry<String, Integer> e : memo.entrySet())
                b.append("#memo.").append(e.getKey()).append(',').append(e.getValue()).append("\r\n");
        }
        return b.toString();
    }

    /** What Nutrition Buddy gets: the unit, and then a day and a weight in kg on each line. No goal, height or notes. */
    String share() { StringBuilder b = new StringBuilder(8 + kg.size() * 14).append(unit()); for (Map.Entry<Integer, Double> e : kg.entrySet()) b.append('\n').append(e.getKey()).append(',').append(String.format(Locale.US, "%.2f", e.getValue())); return b.toString(); }
    /** Reads our own files and most other apps' CSVs (needs a date column and a weight column). */
    static Store fromCsv(String text, boolean defaultLb) {
        Store s = new Store();
        s.lb = defaultLb;
        if (text == null) return s;
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        String[] lines = text.split("\r\n|\n|\r");
        int cDate = -1, cW = -1;
        boolean wLb = defaultLb, header = false;
        String sep = ",";
        List<String[]> rows = new ArrayList<String[]>();
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            if (!header && !line.replace("\"", "").startsWith("#")) {
                if (line.indexOf(',') < 0 || line.split(";").length > line.split(",").length)
                    sep = line.indexOf(';') >= 0 ? ";" : line.indexOf('\t') >= 0 ? "\t" : ",";
                header = true;
                String[] h = split(line, sep);
                int best = 0, when = 0;
                for (int i = 0; i < h.length; i++) { int q = dated(h[i].toLowerCase(Locale.US)); if (q > when) { when = q; cDate = i; } }
                for (int i = 0; i < h.length; i++) {
                    String c = h[i].toLowerCase(Locale.US);
                    if (i == cDate || c.matches(".*(trend|bmi|goal|fat|muscle|bone|water|hydration|lean).*")) continue;
                    boolean isKg = c.contains("kg") || c.contains("kilo"), isLb = c.contains("lb") || c.contains("pound");
                    int score = isKg ? 3 : isLb ? 2 : c.contains("weight") ? 1 : 0;
                    if (score > best) { best = score; cW = i; wLb = isLb || (!isKg && defaultLb); }
                }
                if (cDate >= 0) continue;           // that was a header row
                cDate = 0; cW = 1;                  // no header: date, weight
            }
            rows.add(split(line, sep));
        }
        boolean dayFirst = false;
        for (String[] r : rows) if (cDate >= 0 && r.length > cDate && iso(r[cDate]) == Integer.MIN_VALUE) {
            String[] p = r[cDate].split("[/.\\- T]");
            if (p.length >= 3 && p[0].length() <= 2 && num(p[0]) > 12) dayFirst = true;
        }
        for (String[] r : rows) {
            if (r[0].startsWith("#")) { if (r.length > 1) s.setting(r[0].substring(1), r[1]); continue; }
            if (cW < 0 || r.length <= Math.max(cDate, cW)) continue;
            int d = date(r[cDate], dayFirst);
            double w = num(r[cW].replace(',', '.'));
            if (d == Integer.MIN_VALUE || !(w > 0)) continue;
            double k = wLb ? w * LB : w;
            if (k >= MIN_KG && k <= MAX_LB * LB) s.kg.put(d, k);
        }
        return s;
    }
    private void setting(String k, String v) {
        double n = num(v);
        if (k.equals("unit")) lb = !v.equals("kg");
        else if (k.equals("height_unit")) feet = !v.equals("cm");
        else if (k.equals("coach")) coach = !v.equals("off");
        else if (k.equals("dark")) dark = v.equals("1");
        else if (k.equals("chat")) chat = Chat.unpack(v);
        else if (k.equals("you")) you = v.equals("1");
        else if (k.equals("hue")) hue = n >= 0 && n < Material.HUES.length ? (int) n : 0;
        else if (k.equals("setup")) setup = v.equals("1");
        else if (k.equals("remind")) remind = v.trim().equals("1");
        else if (k.equals("offered")) offered = v.trim().equals("1");
        else if (k.equals("remindat")) try { remindAt = Math.max(0, Math.min(1439, Integer.parseInt(v.trim()))); } catch (NumberFormatException e) { /* leave it */ }
        else if (k.equals("bar")) bar = v.trim().equals("1") ? 1 : 0;
        else if (k.equals("tour")) tour = v.equals("1");
        else if (k.equals("soft") || k.matches("key[012]")) try { int q = Integer.parseInt(v.trim()); if (k.equals("soft")) soft = q; else keys[k.charAt(3) - '0'] = q; } catch (NumberFormatException e) { /* leave it */ }
        else if (Double.isNaN(n)) return;
        else if (k.equals("height_cm") && n >= 90 && n <= 250) heightCm = n;
        else if (k.equals("goal_kg") && n >= MIN_KG && n <= MAX_LB * LB) goalKg = n;
        else if (k.equals("start_kg") && n >= MIN_KG && n <= MAX_LB * LB) startKg = n;
        else if (k.startsWith("memo.")) memo.put(k.substring(5), (int) n);
    }
    private static String[] split(String line, String sep) {
        String[] p = (sep.equals(",") && line.indexOf('"') >= 0)
                ? line.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)", -1) : line.split(sep, -1);
        for (int i = 0; i < p.length; i++) p[i] = p[i].replace("\"", "").trim();
        return p;
    }
    private static double num(String s) {
        try { return Double.parseDouble(s.trim().split(" ")[0]); } catch (Exception e) { return Double.NaN; }
    }
    /** How much a column's name looks like the date: "date" before "timestamp", and "last updated" only when there's nothing better. */
    private static int dated(String c) { return c.equals("date") || c.equals("day") ? 5 : c.startsWith("date") ? 4 : c.contains("update") ? 1 : c.contains("date") ? 3 : c.contains("time") ? 2 : 0; }
    /** 2026-12-25, the way this app writes it. */
    private static int iso(String s) {
        if (s.length() != 10 || s.charAt(4) != '-' || s.charAt(7) != '-') return Integer.MIN_VALUE; int n = 0;
        for (int i = 0; i < 10; i++) if (i != 4 && i != 7) { int c = s.charAt(i) - '0'; if (c < 0 || c > 9) return Integer.MIN_VALUE; n = n * 10 + c; }
        int y = n / 10000, m = n / 100 % 100, d = n % 100; return Dates.valid(y, m, d) ? Dates.of(y, m, d) : Integer.MIN_VALUE;
    }
    private static int date(String s, boolean dayFirst) {
        int quick = iso(s); if (quick != Integer.MIN_VALUE) return quick;
        String[] p = s.trim().split("[/.\\- T]");
        if (p.length < 3) return Integer.MIN_VALUE;
        double a = num(p[0]), b = num(p[1]), c = num(p[2]);
        if (Double.isNaN(a) || Double.isNaN(b) || Double.isNaN(c)) return Integer.MIN_VALUE;
        int y, m, d;
        if (a > 31) { y = (int) a; m = (int) b; d = (int) c; }
        else { y = (int) c; if (y < 100) y += 2000; m = (int) (dayFirst ? b : a); d = (int) (dayFirst ? a : b); }
        return Dates.valid(y, m, d) ? Dates.of(y, m, d) : Integer.MIN_VALUE;
    }
}
