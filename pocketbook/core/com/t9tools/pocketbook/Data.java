package com.t9tools.pocketbook;

import java.util.*;

/** Everything that is saved, kept as one CSV that also opens in a spreadsheet. Money is always whole cents. */
final class Data {
    static final class Entry { int day; long cents; String cat = "", note = "";
        private String date, rest, under;      // this entry in the save file. An entry isn't changed once it's in the log, except when its category gets another name
    }
    static final class Cat {
        String name; boolean income, counts = true, filler; long budget;       // filler: not in the file, only there so the list isn't empty
        Cat(String n, boolean in, boolean c) { name = n; income = in; counts = c; }
    }
    boolean plan;       // these came with categories and budgets. A table made somewhere else has none
    static final String OTHER = "Other", OTHER_IN = "Other income";
    final List<Entry> log = new ArrayList<Entry>();     // oldest first
    final List<Cat> cats = new ArrayList<Cat>();
    long budget; boolean dark, nudge = true; int monthStart = 1; final int[] keys = {0, 0, 0};
    boolean coach = true, tour; int bar;        // 0: the app shows the soft key labels, 1: the phone's own bar does
    boolean you; int hue; Chat chat = new Chat();       // you: the Material You look, in light or dark. hue: its colour, 0 follows the phone
    int soft;       // soft keys: 0 not asked yet, 1 has them, 2 has none
    boolean remind, offered; int remindAt = 1200;       // daily notification, in minutes after midnight

    static Data fresh() {
        Data d = new Data();
        for (String n : new String[]{"Groceries", "Eating out", "Gas and travel", "Bills", "Credit card payment", "Phone and internet", "Household", "Health", "Fun", "Rent or mortgage", "Clothing", "Gifts", "Savings", OTHER}) d.cats.add(new Cat(n, false, !n.equals("Credit card payment") && !n.equals("Savings")));
        for (String n : new String[]{"Paycheque", "Refund", OTHER_IN}) d.cats.add(new Cat(n, true, true));
        return d;
    }

    // ---- categories
    Cat cat(String n) { for (Cat c : cats) if (c.name.equalsIgnoreCase(n)) return c; return null; }
    Cat cat(Entry e) { return cat(e.cat); }
    List<Cat> side(boolean income) { List<Cat> r = new ArrayList<Cat>(); for (Cat c : cats) if (c.income == income) r.add(c); return r; }
    /** New ones go above "Other", so the lists end the same way. */
    Cat addCat(String n, boolean income) {
        Cat c = new Cat(n, income, true); int at = cats.size(), i = cats.indexOf(cat(income ? OTHER_IN : OTHER)); if (i >= 0) at = i; cats.add(at, c); return c;
    }
    void rename(Cat c, String n) { for (Entry e : log) if (e.cat.equalsIgnoreCase(c.name)) e.cat = n; c.name = n; }
    int used(Cat c) { int n = 0; for (Entry e : log) if (e.cat.equalsIgnoreCase(c.name)) n++; return n; }
    /** Where entries go when their category is deleted: "Other", or when that has another name now, the last one of the same kind. Null when this is the only one left. */
    Cat home(Cat c) { Cat o = cat(c.income ? OTHER_IN : OTHER); if (o != null && o != c && o.income == c.income) return o; List<Cat> l = side(c.income); l.remove(c); return l.isEmpty() ? null : l.get(l.size() - 1); }
    void remove(Cat c) { Cat to = home(c); if (to == null) return; for (Entry e : log) if (e.cat.equalsIgnoreCase(c.name)) e.cat = to.name; cats.remove(c); }
    /** Still the categories every phone starts with, and no budgets? */
    boolean untouched() {
        List<Cat> f = fresh().cats; if (budget != 0 || f.size() != cats.size()) return false;
        for (int i = 0; i < f.size(); i++) { Cat a = f.get(i), b = cats.get(i); if (!a.name.equals(b.name) || a.counts != b.counts || a.income != b.income || b.budget != 0) return false; } return true;
    }
    /** Moves a category one place among its own kind. */
    void shift(Cat c, int d) { List<Cat> l = side(c.income); int i = l.indexOf(c) + d; if (i < 0 || i >= l.size()) return; int a = cats.indexOf(c), b = cats.indexOf(l.get(i)); Collections.swap(cats, a, b); }

    // ---- months, which can start on any day from 1 to 28. A month is year * 12 + month - 1.
    int month(int day) { int[] p = Dates.parts(day); return p[0] * 12 + p[1] - 1 - (p[2] < monthStart ? 1 : 0); }
    int first(int month) { return Dates.of(month / 12, month % 12 + 1, monthStart); }

    // ---- entries and sums
    void add(Entry e) { int i = log.size(); while (i > 0 && log.get(i - 1).day > e.day) i--; log.add(i, e); }
    /** The place of the first entry on or after this day. The log is always in order, so a day or a month is found without going through years of it. */
    private int from(int day) { int lo = 0, hi = log.size(); while (lo < hi) { int m = (lo + hi) >>> 1; if (log.get(m).day < day) lo = m + 1; else hi = m; } return lo; }
    /** Everything from day a up to, but not on, day b. A view of the log, so only for looking. */
    List<Entry> between(int a, int b) { return log.subList(from(a), Math.max(from(a), from(b))); }
    List<Entry> on(int day) { return new ArrayList<Entry>(between(day, day + 1)); }
    boolean any(int day) { int i = from(day); return i < log.size() && log.get(i).day == day; }
    /** The latest day with something in the log, today at the latest. */
    int last(int today) { int i = from(today + 1); return i == 0 ? Integer.MIN_VALUE : log.get(i - 1).day; }
    private List<Entry> part(int month) { return between(first(month), first(month + 1)); }
    /** Newest first. */
    List<Entry> in(int month, Cat only) {
        List<Entry> p = part(month), r = new ArrayList<Entry>(only == null ? p.size() : 10);
        for (int i = p.size() - 1; i >= 0; i--) { Entry e = p.get(i); if (only == null || e.cat.equalsIgnoreCase(only.name)) r.add(e); }
        return r;
    }
    long sum(int month, Cat c) { long t = 0; for (Entry e : part(month)) if (e.cat.equalsIgnoreCase(c.name)) t += e.cents; return t; }
    long spent(int month) { long t = 0; for (Entry e : part(month)) { Cat c = cat(e); if (!c.income && c.counts) t += e.cents; } return t; }
    long income(int month) { long t = 0; for (Entry e : part(month)) if (cat(e).income) t += e.cents; return t; }
    /** What the budgets for spending add up to, or for income what is expected in a month. */
    long planned(boolean income) { long t = 0; for (Cat c : cats) if (c.income == income) t += c.budget; return t; }
    /** The budget for the whole month: the user's own amount, or the category budgets added up. */
    long whole() { return budget > 0 ? budget : planned(false); }
    /** {used, budget}: all spending against the user's own whole-month amount; or budgeted categories against their total; or spending against expected income. */
    long[] against(int month) {
        if (budget > 0) return new long[]{spent(month), budget};
        long u = 0, b = 0; for (Cat c : cats) if (!c.income && c.budget > 0) { u += sum(month, c); b += c.budget; }
        return b == 0 && planned(true) > 0 ? new long[]{spent(month), planned(true)} : new long[]{u, b};
    }
    /** Average of up to three finished months before this one, or 0 if there aren't any. */
    long usual(Cat c, int month) {
        if (log.isEmpty()) return 0; int start = month(log.get(0).day), n = 0; long t = 0;
        for (int m = month - 1; m >= month - 3 && m >= start; m--) { t += sum(m, c); n++; }
        return n == 0 ? 0 : t / n;
    }
    /** What spending at this shop was filed under last time. Money that came back from it doesn't count. */
    Cat lastFor(String note) { if (!note.isEmpty()) for (int i = log.size() - 1; i >= 0; i--) if (log.get(i).note.equalsIgnoreCase(note)) { Cat c = cat(log.get(i)); if (!c.income) return c; } return null; }
    boolean has(int day, long cents, String note, Entry not) { for (Entry e : between(day, day + 1)) if (e != not && e.cents == cents && (note.isEmpty() || e.note.isEmpty() || e.note.equalsIgnoreCase(note))) return true; return false; }

    // ---- writing money
    static String money(long c) { String s = c < 0 ? "-" : ""; c = Math.abs(c); return s + "$" + group(c / 100) + "." + (c % 100 < 10 ? "0" : "") + c % 100; }
    /** Leaves off ".00". */
    static String neat(long c) { return c % 100 == 0 ? (c < 0 ? "-$" : "$") + group(Math.abs(c) / 100) : money(c); }
    /** Whole dollars, for rough figures. */
    static String about(long c) { return (c < 0 ? "-$" : "$") + group((Math.abs(c) + 50) / 100); }
    private static String group(long v) { String t = Long.toString(v); StringBuilder r = new StringBuilder(); for (int i = 0; i < t.length(); i++) { if (i > 0 && (t.length() - i) % 3 == 0) r.append(','); r.append(t.charAt(i)); } return r.toString(); }
    static long cents(String t) {
        long v = 0; int digits = 0, after = -1; boolean minus = false, up = false; t = t.trim();
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i); if (c == '$' || c == ',') continue; if (c == '-' && digits == 0 && after < 0 && !minus) { minus = true; continue; } if (c == '.' && after < 0) { after = 0; continue; }
            if (c < '0' || c > '9' || ++digits > 15) return -1; if (after < 2) v = v * 10 + c - '0'; else if (after == 2) up = c >= '5'; if (after >= 0) after++;
        }
        if (digits == 0) return after < 0 && !minus ? 0 : -1; for (int i = Math.max(0, after); i < 2; i++) v *= 10; if (up) v++; return minus ? -v : v;
    }
    private static String plain(long c) { return c / 100 + "." + (c % 100 < 10 ? "0" : "") + c % 100; }

    // ---- CSV
    private static String q(String t) { t = t.replace('\n', ' ').replace('\r', ' '); return t.indexOf(',') >= 0 || t.indexOf('"') >= 0 ? '"' + t.replace("\"", "\"\"") + '"' : t; }
    String toCsv() {
        StringBuilder b = new StringBuilder(log.size() * 48 + 6000).append("Date,Type,Category,Amount,Note\r\n");
        for (Entry e : log) {
            Cat c = cat(e); if (e.date == null) e.date = Dates.iso(e.day) + ","; if (e.under != c.name) { e.under = c.name; e.rest = "," + q(c.name) + "," + plain(e.cents) + "," + q(e.note) + "\r\n"; }
            b.append(e.date).append(type(c)).append(e.rest);
        }
        for (Cat c : cats) b.append("#category,").append(type(c)).append(',').append(q(c.name)).append(',').append(plain(c.budget)).append("\r\n");
        b.append("#budget,").append(plain(budget)).append("\r\n#month,").append(monthStart).append("\r\n#reminders,").append(nudge ? "on" : "off").append("\r\n#look,").append(you ? "you" : "minimal").append(',').append(hue).append("\r\n#chat,").append(chat.pack()).append("\r\n#dark,").append(dark ? "on" : "off")
                .append("\r\n#daily,").append(remind ? "on" : "off").append(',').append(remindAt).append(',').append(offered ? "asked" : "new").append("\r\n#coach,").append(coach ? "on" : "off").append("\r\n#soft,").append(soft).append(',').append(tour ? "tour" : "").append(bar == 1 ? ",phone" : "").append("\r\n#keys,").append(keys[0]).append(',').append(keys[1]).append(',').append(keys[2]).append("\r\n");
        return b.toString();
    }
    private static String type(Cat c) { return c.income ? "Income" : c.counts ? "Spending" : "Transfer"; }
    static List<String> split(String line) {
        List<String> r = new ArrayList<String>(6); if (line.indexOf('"') < 0) { int a = 0, b; while ((b = line.indexOf(',', a)) >= 0) { r.add(line.substring(a, b)); a = b + 1; } r.add(line.substring(a)); return r; }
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
    /** first: this table has the day before the month, like 26/12/2026. */
    private static int day(String s, boolean first) {
        String[] p = s.trim().split("[-/]"); if (p.length != 3) return Integer.MIN_VALUE;
        int a = Integer.parseInt(p[0]), b = Integer.parseInt(p[1]), c = Integer.parseInt(p[2]); int[] v = a > 31 ? new int[]{a, b, c} : first ? new int[]{c, b, a} : new int[]{c, a, b};     // spreadsheets like to rewrite dates
        return Dates.valid(v[0], v[1], v[2]) ? Dates.of(v[0], v[1], v[2]) : Integer.MIN_VALUE;
    }
    private static final java.util.regex.Pattern DAY_FIRST = java.util.regex.Pattern.compile("(?m)^\"?(1[3-9]|2\\d|3[01])[/-]\\d{1,2}[/-]\\d{4}");
    static Data fromCsv(String t) {
        if (t == null) return fresh();
        Data r = new Data(); String date = null; int on = 0; boolean first = DAY_FIRST.matcher(t).find();
        for (String line : t.replace("\uFEFF", "").split("\r\n|\n|\r")) {
            try {
                List<String> p = split(line); String k = p.get(0);
                if (k.equals("#category")) { r.plan = true; String n = p.get(2).trim(); if (n.isEmpty()) continue; Cat c = r.cat(n); if (c == null) r.cats.add(c = new Cat(n, false, true)); else { r.cats.remove(c); r.cats.add(c); } c.income = p.get(1).equals("Income"); c.counts = !p.get(1).equals("Transfer"); c.budget = Math.max(0, cents(p.get(3))); }
                else if (k.equals("#budget")) { r.plan = true; r.budget = Math.max(0, cents(p.get(1))); }
                else if (k.equals("#month")) r.monthStart = Math.max(1, Math.min(28, Integer.parseInt(p.get(1).trim())));
                else if (k.equals("#reminders")) r.nudge = !p.get(1).equals("off");
                else if (k.equals("#dark")) r.dark = p.get(1).equals("on");
                else if (k.equals("#look")) { r.you = p.get(1).equals("you"); int h = Integer.parseInt(p.get(2).trim()); r.hue = h < 0 || h >= Material.HUES.length ? 0 : h; }
                else if (k.equals("#chat")) r.chat = Chat.unpack(p.get(1));
                else if (k.equals("#daily")) { r.remind = p.get(1).equals("on"); r.remindAt = Math.max(0, Math.min(1439, Integer.parseInt(p.get(2).trim()))); r.offered = p.get(3).equals("asked"); }
                else if (k.equals("#coach")) r.coach = !p.get(1).equals("off");
                else if (k.equals("#soft")) { r.soft = Integer.parseInt(p.get(1).trim()); r.tour = p.get(2).equals("tour"); r.bar = p.size() > 3 && p.get(3).equals("phone") ? 1 : 0; }
                else if (k.equals("#keys")) for (int i = 0; i < 3; i++) r.keys[i] = Integer.parseInt(p.get(i + 1).trim());
                else if (!k.startsWith("#")) {
                    if (!k.equals(date)) { on = day(k, first); date = k; } Entry e = new Entry(); e.day = on; e.cents = cents(p.get(3)); e.cat = p.get(2).trim(); e.note = p.size() > 4 ? p.get(4).trim() : "";
                    if (e.day == Integer.MIN_VALUE || e.cents <= 0) continue;
                    if (e.cat.isEmpty()) e.cat = p.get(1).equals("Income") ? OTHER_IN : OTHER;
                    if (r.cat(e.cat) == null) r.cats.add(new Cat(e.cat, p.get(1).equals("Income"), !p.get(1).equals("Transfer")));
                    r.add(e);
                }
            } catch (RuntimeException e) { /* skip a damaged line, keep the rest */ }
        }
        boolean out = r.side(false).isEmpty(), in = r.side(true).isEmpty(); for (Cat c : fresh().cats) if (c.income ? in : out) if (r.cat(c.name) == null) { c.filler = true; r.cats.add(c); }
        return r;
    }
    private static String id(Entry e) { return e.day + "|" + e.cents + "|" + e.cat.toLowerCase(Locale.US) + "|" + e.note; }
    /** Adds what's missing here. Two equal coffees on one day stay two, and restoring twice adds nothing. */
    int merge(Data o) {
        if (log.isEmpty() && monthStart == 1) monthStart = o.monthStart;
        if (log.isEmpty() && o.plan && untouched()) { cats.clear(); cats.addAll(o.cats); budget = o.budget; for (Entry e : o.log) add(e); return o.log.size(); }      // a new phone: everything the way it was, also the order and what counts as spending
        Map<String, List<Entry>> have = new HashMap<String, List<Entry>>(); for (Entry e : log) { List<Entry> l = have.get(id(e)); if (l == null) have.put(id(e), l = new ArrayList<Entry>(2)); l.add(e); }
        List<Entry> miss = new ArrayList<Entry>(); for (Entry e : o.log) { List<Entry> l = have.get(id(e)); if (l == null || l.isEmpty()) miss.add(e); else l.remove(l.size() - 1); }
        // filed under something else here since the backup was made, or its category was renamed or deleted: the same day, amount and note is the same entry
        Map<String, Integer> rest = new HashMap<String, Integer>(); for (List<Entry> l : have.values()) for (Entry e : l) if (!e.note.isEmpty() || o.plan && (o.cat(e) == null || e.cat.equalsIgnoreCase(OTHER) || e.cat.equalsIgnoreCase(OTHER_IN))) { Integer n = rest.get(bare(e)); rest.put(bare(e), n == null ? 1 : n + 1); }
        Set<String> moved = new HashSet<String>(); List<Entry> add = new ArrayList<Entry>();
        for (Entry e : miss) { Integer n = cat(e) == null || !e.note.isEmpty() ? rest.get(bare(e)) : null; if (n != null && n > 0) { rest.put(bare(e), n - 1); if (cat(e) == null) moved.add(e.cat.toLowerCase(Locale.US)); } else add.add(e); }
        for (Entry e : add) moved.remove(e.cat.toLowerCase(Locale.US));
        for (Cat c : o.cats) { if (c.filler || moved.contains(c.name.toLowerCase(Locale.US))) continue; Cat m = cat(c.name); if (m == null) { m = addCat(c.name, c.income); m.counts = c.counts; } if (m.income == c.income && m.budget == 0) m.budget = c.budget; }
        if (budget == 0) budget = o.budget;
        for (Entry e : add) add(e); return add.size();
    }
    private static String bare(Entry e) { return e.day + "|" + e.cents + "|" + e.note; }
}
