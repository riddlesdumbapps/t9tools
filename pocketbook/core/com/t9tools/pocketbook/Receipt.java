package com.t9tools.pocketbook;

import java.util.*;
import java.util.regex.*;

/** Finds the total, date and store in the rough text of a scanned receipt. */
final class Receipt {
    long total;                 // cents, 0 when not found
    boolean sure;               // the sums on the receipt agree, or the same total shows up twice
    int day = Integer.MIN_VALUE;
    boolean twoWays;            // the date could be read two ways, like 12/11, or took some guessing
    String store = "", category = "";

    private static final Pattern MONEY = Pattern.compile("(\\d{1,3}(?:,\\d{3})+|\\d{1,6})\\s?[.,]\\s?(\\d{2})(?!\\d|[.,/%:]\\d)");
    private static final String[] MON = {"jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"};
    /** Shop name in letters only, how to write it, usual category. */
    private static final String[][] KNOWN = {{"saveonfoods", "Save-On-Foods", "Groceries"}, {"superstore", "Superstore", "Groceries"}, {"walmart", "Walmart", "Groceries"}, {"costco", "Costco", "Groceries"}, {"safeway", "Safeway", "Groceries"}, {"nofrills", "No Frills", "Groceries"}, {"sobeys", "Sobeys", "Groceries"}, {"freshco", "FreshCo", "Groceries"}, {"loblaws", "Loblaws", "Groceries"}, {"yourindependent", "Your Independent Grocer", "Groceries"}, {"wholesaleclub", "Wholesale Club", "Groceries"},
        {"canadiantire", "Canadian Tire", "Household"}, {"homedepot", "Home Depot", "Household"}, {"dollarama", "Dollarama", "Household"}, {"ikea", "IKEA", "Household"}, {"homehardware", "Home Hardware", "Household"}, {"rona", "RONA", "Household"},
        {"shoppersdrug", "Shoppers Drug Mart", "Health"}, {"londondrugs", "London Drugs", "Health"}, {"rexall", "Rexall", "Health"}, {"pharmasave", "Pharmasave", "Health"},
        {"petrocanada", "Petro-Canada", "Gas and travel"}, {"esso", "Esso", "Gas and travel"}, {"chevron", "Chevron", "Gas and travel"}, {"husky", "Husky", "Gas and travel"}, {"shell", "Shell", "Gas and travel"},
        {"timhortons", "Tim Hortons", "Eating out"}, {"mcdonald", "McDonald's", "Eating out"}, {"starbucks", "Starbucks", "Eating out"}, {"subway", "Subway", "Eating out"}, {"dairyqueen", "Dairy Queen", "Eating out"}, {"wendys", "Wendy's", "Eating out"},
        {"winners", "Winners", "Clothing"}, {"marks", "Mark's", "Clothing"}, {"oldnavy", "Old Navy", "Clothing"}};

    static Receipt read(String text, int today) {
        Receipt r = new Receipt(); if (text == null) return r;
        int two = text.indexOf("@@");       // the photo was looked at twice: the first for the money, both for the date
        if (two >= 0) {
            r = read(text.substring(0, two), today); Receipt q = read(text.substring(two + 2), today);
            if (q.day != Integer.MIN_VALUE && q.cost < r.cost) { r.day = q.day; r.cost = q.cost; r.twoWays = q.twoWays; }
            if (r.total == 0) r.total = q.total; else if (q.sure && q.total == r.total) r.sure = true;
            if (r.category.isEmpty() && !q.category.isEmpty() || r.store.isEmpty()) { r.store = q.store; r.category = q.category; }
            return r;
        }
        List<String> lines = new ArrayList<String>(); for (String l : text.split("\n")) if (!l.trim().isEmpty()) lines.add(l.trim());
        int zero = 0, eight = 0; for (char c : text.toCharArray()) if (c == '0') zero++; else if (c == '8') eight++;
        r.findTotal(lines); r.findDay(lines, today);
        // hardly any zeros but plenty of eights: this till prints its zeros with a slash, so an 8 in the date is a maybe
        if (r.day != Integer.MIN_VALUE && eight >= 5 && zero * 2 < eight) { int[] p = Dates.parts(r.day); if (p[2] % 10 == 8 && p[2] > 8 || p[1] == 8) r.twoWays = true; } r.findStore(lines);
        return r;
    }

    // ---- total
    private static long last(String l) { Matcher m = MONEY.matcher(l); long v = 0; while (m.find()) v = Long.parseLong(m.group(1).replaceAll("[ ,]", "")) * 100 + Long.parseLong(m.group(2)); return v > 99999999 ? 0 : v; }
    /** "14396" on a total line, where the reader lost the dot. */
    private static long bare(String l) { Matcher m = Pattern.compile("(?<![\\d.*#])(\\d{3,6})(?![\\d.])\\W*\\w?\\W*$").matcher(l); return m.find() ? Long.parseLong(m.group(1)) : 0; }
    private static String letters(String l) { return l.toLowerCase(Locale.US).replace('0', 'o').replace('1', 'l').replace('|', 'l').replace('5', 's').replaceAll("[^a-z]", ""); }
    private static boolean like(String l, String word) {
        if (l.contains(word)) return true;
        // one wrong letter is fine in a word of five or more
        if (word.length() >= 5) for (int i = 0; i + word.length() <= l.length(); i++) { int bad = 0; for (int k = 0; k < word.length() && bad < 2; k++) if (l.charAt(i + k) != word.charAt(k)) bad++; if (bad < 2) return true; }
        return false;
    }
    private void findTotal(List<String> lines) {
        long sub = 0, tax = 0, best = 0, paid = 0, most = 0; int bestScore = -1; boolean taxes = false; List<Long> items = new ArrayList<Long>(), all = new ArrayList<Long>(); boolean before = true;
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i), w = letters(l); long v = last(l); if (v > 0) { all.add(v); }
            boolean subt = like(w, "subtotal") || w.contains("subtot") || like(w, "sustotal");
            boolean saving = w.contains("saving") || w.contains("saved") || w.contains("discount") || w.contains("points") || w.contains("itemssold") || w.contains("change") || w.contains("tendered") || w.contains("rounding");
            boolean cash = w.startsWith("cash") || w.contains("change") || w.contains("tender");
            if (subt) { if (v == 0) v = bare(l); if (v > 0) sub = v; before = false; continue; }
            if (w.matches(".*(gst|pst|hst|qst|tps|tvq).*") || w.contains("tax") && !like(w, "total")) { if (v > 0) { tax += v; taxes = true; } before = false; continue; }
            int score = saving ? -1 : w.contains("grandtotal") || w.contains("amountdue") || w.contains("balancedue") || w.contains("totaldue") ? 4 : like(w, "total") || w.contains("tota") ? 3 : -1;
            if (score > 0) {
                before = false; if (v == 0 && i + 1 < lines.size() && letters(lines.get(i + 1)).length() < 4) v = last(lines.get(i + 1)); if (v == 0) { v = bare(l); score = 1; }
                if (v > 0 && score >= bestScore) { best = v; bestScore = score; }
            } else if (!saving && w.matches(".*(visa|mastercard|interac|debit|amex|credit).*") && v > 0) paid = v;
            else if (v > 0 && before) items.add(v);
            if (v > 0 && !cash && !saving) most = Math.max(most, v);
        }
        long sum = 0; for (long v : items) sum += v;
        long want = sub > 0 ? sub + tax : 0;
        Set<Long> seen = new HashSet<Long>(); long twice = 0; for (long v : all) if (!seen.add(v)) twice = Math.max(twice, v);
        if (best > 0) { total = best; sure = best == paid || want > 0 && taxes && want == best || sum > 0 && sum + tax == best; }
        if (!sure) {      // the total line was unclear, so see what the rest of the receipt says
            if (paid > 0 && (paid == want || paid == sum + tax || best == 0)) { total = paid; sure = paid == want || paid == sum + tax; }
            else if (best == 0) { total = paid > 0 ? paid : want > 0 ? want : most; }
            else if (paid > 0 && paid != best && all.indexOf(best) >= 0 && best < sub) total = paid;
        }
        if (!sure && total > 0 && total == twice && total >= sub) sure = true;
    }

    // ---- date
    // Tills print dates many ways and in rough type: a zero with a slash looks like an 8, and O or l stand in for digits.
    // So every possible reading gets a cost, and the cheapest one that makes sense wins.
    private static final String D = "[0-9OoQlI|!SsBZz]", SEP = "\\s?[/\\\\-]\\s?|\\s?[.,'_~]\\s?", END = "(?![0-9]|[./-][0-9])", TIME = "\\s?(?=[0-2OoQ]?" + D + "[:.]" + D + "{2})";
    private static final Pattern[] NUMERIC = {
        Pattern.compile("(?<![0-9])(" + D + "{4})(?:" + SEP + ")(" + D + "{1,2})(?:" + SEP + ")(" + D + "{1,2})(?:" + END + "|" + TIME + ")"),
        Pattern.compile("(?<![0-9])(" + D + "{1,2})(?:" + SEP + ")(" + D + "{1,2})(?:" + SEP + ")(" + D + "{4})(?:" + END + "|" + TIME + ")"),
        Pattern.compile("(?<![0-9]|[0-9][./-])(" + D + "{1,2})(\\s?[/\\\\-]\\s?|[.'])(" + D + "{1,2})(?:\\s?[/\\\\-]\\s?|[.'])(" + D + "{2})(?:" + END + "|" + TIME + ")"),
        // no separators, or lost ones: only next to a time or the word "date"
        Pattern.compile("(?<![0-9])(" + D + "{4})\\s?(" + D + "{2})\\s?(" + D + "{2})(?![0-9])"),
        Pattern.compile("(?<![0-9])(" + D + "{2})\\s(" + D + "{2})\\s(" + D + "{2,4})(?![0-9])"),
        Pattern.compile("(?<![0-9])(" + D + "{2})[71lI|](" + D + "{2})[71lI|](" + D + "{4}|" + D + "{2})(?![0-9])")};
    /** Letters that rough print turns into something else. */
    private static final String[] LOOKS = {"a4", "b86h", "ce", "do0", "ec", "f", "g96", "hn", "i1l|", "j", "k", "l1i|", "mn", "nmh", "o0qd8", "pf", "qg", "rn", "s5", "t7f", "uvo", "vyu", "w", "x", "yv", "z2"};
    private static final Pattern[] MD = new Pattern[24], DM = new Pattern[24];
    static {
        for (int i = 0; i < 24; i++) {
            String m = MON[i % 12].replace("o", "[o0]"); if (i >= 12) { StringBuilder b = new StringBuilder(); for (char c : MON[i % 12].toCharArray()) b.append('[').append(LOOKS[c - 'a']).append(']'); m = b.toString(); }
            String gap = "[\\s.,'\u2019/-]*"; int f = Pattern.CASE_INSENSITIVE;
            MD[i] = Pattern.compile("(?<![a-z])" + m + "[a-z]{0,6}" + gap + "(" + D + "{1,3})(?:st|nd|rd|th)?[\\s.,'\u2019/-]+(" + D + "{4}|" + D + "{2})(?![0-9:])", f);
            DM[i] = Pattern.compile("(?<![0-9])(" + D + "{1,2})" + gap + m + "[a-z]{0,6}" + gap + "(" + D + "{4}|" + D + "{2})(?!:)(?=[^0-9]|" + D + "{2}:|$)", f);
        }
    }
    private int cost = 99, ago;
    /** True when a date was found without any guesswork. */
    boolean dated() { return day != Integer.MIN_VALUE && cost == 0; }

    private void findDay(List<String> lines, int today) {
        for (String raw : lines) {
            String l = raw.replaceAll("2[0oO]?82[0oO]?6(?=\\D|$)", "2026").replaceAll("(?<=[2][0oO])8(?=2\\d(\\D|$))", ""); String w = l.toLowerCase(Locale.US); int extra = w.matches(".*(return|expir|valid|until|before|since|birth|earn).*") ? 4 : 0;
            boolean near = w.contains("date") || Pattern.compile("[0-9oO]{1,2}(:[0-9oO]{2}|[:.]\\s?[0-9oO]{2}\\s?([:.][0-9oO]{2}|[ap]\\.?m|$))").matcher(w).find();
            for (int i = 0; i < NUMERIC.length; i++) {
                if (i > 2 && !near) break;
                Matcher m = NUMERIC[i].matcher(l); int at = 0;
                while (m.find(at)) {
                    at = m.start() + 1; String a = m.group(1), b = m.group(i == 2 ? 3 : 2), c = m.group(i == 2 ? 4 : 3); if (!mostly(a + b + c)) continue;
                    int add = extra + (i > 2 ? 1 : 0) + (i == 2 && !near && m.group(2).trim().matches("[.']") ? 3 : 0);
                    if (a.length() == 4) reading(a, b, c, add, today);
                    else { if (c.length() == 2) reading(a, b, c, add, today); reading(c, a, b, add, today); reading(c, b, a, add, today); }
                }
            }
            for (int i = 0; i < 24; i++) {
                String mo = i % 12 + 1 + ""; int add = extra + (i >= 12 ? 1 : 0);
                Matcher m = MD[i].matcher(l); while (m.find()) if (mostly(m.group(1) + m.group(2))) { String x = m.group(1); reading(m.group(2), mo, x.length() == 3 ? x.replaceAll("1[lI|]|[lI|]1", "1") : x, add + (x.length() == 3 ? 1 : 0), today); }
                m = DM[i].matcher(l); while (m.find()) if (mostly(m.group(1) + m.group(2))) reading(m.group(2), mo, m.group(1), add, today);
            }
        }
    }
    private static boolean mostly(String s) { int n = 0; for (char c : s.toCharArray()) if (c >= '0' && c <= '9') n++; return n * 2 >= s.length(); }
    private static String digits(String s) { return s.replaceAll("[OoQ]", "0").replaceAll("[lI|!]", "1").replaceAll("[Ss]", "5").replace('B', '8').replaceAll("[Zz]", "2"); }
    /** One order of year, month and day, trying the digits as they are and then with the usual mix-ups. */
    private void reading(String y, String m, String d, int add, int today) {
        y = digits(y); m = digits(m); d = digits(d); if (m.length() > 2 || d.length() > 2) return;
        for (int[] a : mixups(y)) for (int[] b : mixups(m)) for (int[] c : mixups(d)) {
            int k = add + a[1] + b[1] + c[1]; if (k > 5) continue; int yr = y.length() == 2 ? 2000 + a[0] : a[0]; if (!Dates.valid(yr, b[0], c[0])) continue;
            int x = Dates.of(yr, b[0], c[0]), g = today - x; if (g < 0) continue;
            if (g > 366) { if (y.length() < 4 || k > add || g > 2200) continue; k += 3; } else if (g > 150) k++;
            if (k < cost || k == cost && g < ago) { if (day != Integer.MIN_VALUE && x != day && k == cost) twoWays = true; if (k < cost) twoWays = false; day = x; cost = k; ago = g; }
            else if (k == cost && x != day) twoWays = true;
        }
    }
    /** {value, cost}: 8 for 0 is the common one. */
    private static List<int[]> mixups(String s) {
        List<int[]> r = new ArrayList<int[]>(); r.add(new int[]{0, 0});
        for (char c : s.toCharArray()) { List<int[]> n = new ArrayList<int[]>(); String alt = c == '8' ? "801 " : c == '6' || c == '9' ? c + "02 " : c == '7' ? "712 " : c == '0' ? "083 " : c + ""; for (int[] q : r) { n.add(new int[]{q[0] * 10 + c - '0', q[1]}); if (alt.length() > 2) n.add(new int[]{q[0] * 10 + alt.charAt(1) - '0', q[1] + alt.charAt(2) - '0'}); } r = n; }
        return r;
    }

    // ---- store
    private void findStore(List<String> lines) {
        for (int i = 0; i < Math.min(12, lines.size()); i++) { String w = letters(lines.get(i)); for (String[] k : KNOWN) if (k[0].length() < 6 ? Arrays.asList(lines.get(i).toLowerCase(Locale.US).split("[^a-z]+")).contains(k[0]) : like(w, k[0])) { store = k[1]; category = k[2]; return; } }
        for (int i = 0; i < Math.min(5, lines.size()); i++) {
            String l = lines.get(i).replaceAll("[^A-Za-z0-9&'. -]", " ").replaceAll("(?<![A-Za-z0-9&])[A-Za-z](?![A-Za-z0-9])", " ").replaceAll("#?\\d{2,}.*", "").replaceAll("\\s+", " ").trim(); String w = letters(l);
            if (w.length() < 4 || w.length() < l.replace(" ", "").length() * .75 || w.matches(".*(welcome|receipt|thank|avenue|street|phone|invoice|copy).*") || last(lines.get(i)) > 0) continue;
            int longest = 0; for (String x : l.split(" ")) longest = Math.max(longest, x.length()); if (longest < 4) continue;
            store = calm(l.length() > 28 ? l.substring(0, 28).trim() : l); return;
        }
    }
    static String calm(String s) { StringBuilder r = new StringBuilder(); boolean up = true; for (char c : s.toLowerCase(Locale.US).toCharArray()) { r.append(up ? Character.toUpperCase(c) : c); up = !(Character.isLetterOrDigit(c) || c == '\''); } return r.toString(); }
}
