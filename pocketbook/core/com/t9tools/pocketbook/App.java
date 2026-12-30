package com.t9tools.pocketbook;

import java.util.*;

/** Every screen, driven by the D-pad, number keys and the three soft keys. Text goes through the phone's own keyboard. */
final class App implements Guide.Owner {
    static final String VERSION = "2.0";
    static final int UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, OK = 14, BACK = 15, STAR = 16, POUND = 17, SOFT = 20;      // SOFT + 0, 1, 2
    static final int HOME = 0, ADD = 1, PICK = 2, EDIT = 3, NAME = 4, SCAN = 5, READ = 6, REPORT = 7, LIST = 8, MORE = 9, CATS = 10, CAT = 11, COACH = 12, WORDS = 13, CHAT = 14;
    static final int INK = 0xFF000000, SUB = 0xFF444444, WHITE = 0xFFFFFFFF, LINE = 0xFFC8C8C8, HAIR = 0xFFE7E7E7, TRACK = 0xFFE9E9E9,
            BLUE = 0xFF1B64BE, WASH = 0xFFE8F1FD, GREEN = 0xFF0B7A20, AMBER = 0xFFB34700, ORANGE = 0xFFF47230;
    static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
    static final long MOST = 999999999;     // $9,999,999.99

    final Guide guide = new Guide(this, "Pocketbook"); final Host host; Data s; final SoftKeys soft = new SoftKeys();
    int screen = HOME, row, bar = -1, month; float scroll; String typed = "";
    private final List<float[]> taps = new ArrayList<float[]>();

    App(Host h) { host = h; String raw = h.load(); s = Data.fromCsv(raw); if (raw == null) s.tour = s.you = true; accent = h.accent(); System.arraycopy(s.keys, 0, soft.learned, 0, 3); month = s.month(today()); seen = today(); logged = s.log.size(); if (s.tour) { if (s.soft == 0) guide.setUp(true); else guide.tour(); } }
    /** The tour always shows the 18th, so its made-up month looks the same on any day. */
    int today() { int t = host.today(); if (!guide.touring()) return t; int[] p = Dates.parts(t); return Dates.of(p[0], p[1], 18); }
    private int seen; private boolean late;
    /** After midnight: new tips, and the first day of a month moves on to that month. A list or an entry that's open stays until it's closed, and so does a month that was picked by hand, unless the app comes back to the main screen. */
    private void newDay(boolean back) {
        int t = today(); if (t == seen) return; int was = s.month(seen), now = s.month(t); seen = t; tips = null; if (now == was || month != was && !(back && screen == HOME)) return;
        if (screen == REPORT || screen == LIST || screen == EDIT || screen == NAME || screen == PICK || screen == WORDS) { late = true; return; } month = now; if (screen == HOME) { row = 0; bar = -1; scroll = 0; }
    }
    /** Midnight passed while the app was open. */
    void clock() { if (!guide.on()) newDay(false); host.redraw(); }
    /** The log couldn't be read, so the app started from its spare copy. */
    void recovered() { if (guide.on()) return; saved(); if (dlg == null) info("Your log was repaired", "It couldn't be read, so I went back to the last spare copy. Anything you added after that copy was made may be missing."); }
    void resume() { accent = host.accent(); if (guide.on()) { host.redraw(); return; } tips = null; newDay(true);
        touch();
        if (!s.offered && screen == HOME && dlg == null && !s.log.isEmpty()) { s.offered = true; saved(); box(A_REMIND, "A daily reminder?", "I can send one notification a day so nothing gets forgotten. It would come at " + Reminder.clock(s.remindAt) + ", and you can change the time or turn it off under More.", "No thanks", "Yes please").sel = 1; }
        host.redraw();
    }
    private int logged;
    private void saved() { tips = null; if (guide.touring()) return; host.save(s.toCsv()); if (logged >= 0 && s.log.size() != logged) replied(); logged = s.log.size(); }
    /** The coach heard from you: a reply, or something in the log. */
    private void replied() { if (guide.touring()) return; Friend f = Friend.unpack(host.friend()); f.answered(host.now()); host.friend(f.pack()); }
    /** Said goodbye after days without an answer. Only turning the coach on again brings it back. */
    boolean gone;
    private void touch() {
        Friend f = Friend.unpack(host.friend()); int now = host.now(); if (!f.box.isEmpty()) { s.chat.deliver(f); saved(); } f.opened(now); gone = f.off; boolean tell = f.off && !f.told && dlg == null && screen == HOME;      // on another screen it waits for the next time
        if (f.off && !f.told && s.coach) { f.was = s.remind ? 1 : 0; s.coach = s.remind = false; saved(); host.remind(false); } if (tell) f.told = true; host.friend(f.pack());
        if (tell) box(A_BACK, "Your coach is taking a break", "You were away for a while, so it stopped texting. Would you like it back?", "Not now", "Yes please").sel = 1;
    }
    private void coachOn() { Friend f = Friend.unpack(host.friend()); boolean bell = f.off && f.was == 1; f.back(host.now()); host.friend(f.pack()); gone = false; s.coach = true; if (bell) s.remind = true; saved(); if (bell) host.remind(true); }
    private void go(int scr) { if (scr == HOME && late) { late = false; month = s.month(today()); } screen = scr; row = 0; bar = -1; scroll = 0; typed = ""; }
    private void go(int scr, int r) { go(scr); row = r; }
    boolean editing() { return screen == NAME && !guide.on(); }
    boolean scanning() { return screen == SCAN && !guide.on(); }

    // ---------------------------------------------------------------- dialogs
    static final int A_NONE = 0, A_DEL = 1, A_RESTORE = 2, A_ABOUT = 3, A_CATDEL = 4, A_UNREAD = 5, A_REMIND = 6, A_COACH = 7, A_BACK = 8;
    static final class Dialog { String title, body; String[] buttons; int sel, act; boolean care, coach; }
    Dialog dlg; private Data incoming;
    private Dialog box(int act, String t, String b, String... btn) { dlg = new Dialog(); dlg.act = act; dlg.title = t; dlg.body = b; dlg.buttons = btn; return dlg; }
    private void info(String t, String b) { box(A_NONE, t, b, "OK"); }
    /** A number that changes when categories or budgets are added. */
    private long plans() { return s.cats.size() + 1000 * (s.budget + s.planned(false) + s.planned(true)); }
    private void dialogKey(int k) {
        Dialog d = dlg;
        if (k == SOFT || k == SOFT + 2) { if (d.buttons.length < 2) return; d.sel = k == SOFT ? 0 : 1; k = OK; }
        if (k == LEFT || k == UP) d.sel = 0;
        else if (k == RIGHT || k == DOWN) d.sel = d.buttons.length - 1;
        else if (k == BACK) { dlg = null; incoming = null; }
        else if (k == OK || k == SOFT + 1) {
            dlg = null; boolean yes = d.sel == 1;
            if (d.act == A_COACH) { if (!yes) openChat(null, 0, HOME); }
            else if (d.act == A_BACK) { if (yes) { coachOn(); openChat(null, 0, HOME); welcome(); } }
            else if (d.act == A_DEL && yes) { s.log.remove(edit); saved(); go(editFrom); }
            else if (d.act == A_REMIND && yes) { s.remind = true; saved(); host.remind(true); }
            else if (d.act == A_CATDEL && yes) { s.remove(cat); saved(); go(CATS); }
            else if (d.act == A_UNREAD) { if (yes) go(ADD); else openScan(); }
            else if (d.act == A_RESTORE && !yes) incoming = null;
            else if (d.act == A_RESTORE) {
                boolean plan = incoming.plan && s.untouched() && s.log.isEmpty(); long was = plans(); int c = s.merge(incoming); boolean more = plan || plans() != was; incoming = null; saved(); month = s.month(today()); go(HOME);
                info("Restored", c > 0 ? c + (c == 1 ? " entry was" : " entries were") + " added." + (plan ? " Your categories and budgets are back too." : "") : more ? "Your categories and budgets are back." : "Everything in that file was already here.");
            }
        }
    }

    // ---------------------------------------------------------------- keys
    /** Labels above the three soft keys, or "" where a key does nothing. */
    String[] labels() {
        String[] l = words(); if (dlg == null && !softOn() && screen != HOME && screen != REPORT && !l[0].isEmpty()) l[0] = "# " + l[0]; return l;      // without soft keys, # does what the left one would
    }
    private String[] words() {
        if (dlg != null) return dlg.buttons.length < 2 ? new String[]{"", dlg.buttons[0], ""} : new String[]{dlg.buttons[0], "OK", dlg.act == A_COACH ? "" : dlg.buttons[1]};
        switch (screen) {
            case HOME: return softOn() ? new String[]{"Scan", "Add", "More"} : new String[]{"* Scan", "Add", "# More"};
            case ADD: return new String[]{income ? "Spending" : "Money in", "Next", "Cancel"};
            case PICK: return new String[]{"New", "Choose", "Back"};
            case EDIT: return new String[]{edit == null ? "Retake" : "Delete", "Save", "Cancel"};
            case NAME: return new String[]{"", "Save", "Cancel"};
            case SCAN: return new String[]{"Light", "Take photo", "Cancel"};
            case READ: return new String[]{"", "", "Cancel"};
            case REPORT: return softOn() ? new String[]{"Spending", "Income", "Months"} : new String[]{"1 Spending", "2 Income", "3 Months"};
            case LIST: return new String[]{"", "Open", "Back"};
            case CATS: return typed.isEmpty() ? new String[]{"New", "Open", "Back"} : new String[]{"", "Save", "Cancel"};
            case CAT: return new String[]{"Delete", "Save", "Back"};
            case CHAT: return s.chat.asking > 0 ? new String[]{"", "Save", "Cancel"} : new String[]{"", s.chat.replies.isEmpty() ? "" : s.chat.replies.get(s.chat.row).go ? "Open" : "Send", "Back"};
            case COACH: return new String[]{"Text me", tips().get(Math.min(row, tips().size() - 1)).go > 0 ? "Show me" : "", "Back"}; case WORDS: return new String[]{"", "", "Back"};
            default: return new String[]{"", "Select", "Back"};
        }
    }
    void key(int k) {
        if (guide.on()) guide.key(k);
        else if (dlg != null) dialogKey(k);
        else {
            int then = month; newDay(false); if (screen == HOME && month != then && (k >= UP && k <= OK || k == SOFT + 1 && bar >= 0)) { host.redraw(); return; }      // what was picked a moment ago isn't on screen any more
            int was = screen;
            // on most screens the middle and right soft keys do what OK and Back do
            if (k == SOFT + 2 && screen != HOME && screen != REPORT) k = BACK_NOW;
            switch (screen) {
                case HOME: homeKey(k); break;
                case ADD: addKey(k); break;
                case PICK: pickKey(k); break;
                case EDIT: editKey(k); break;
                case NAME: nameKey(k); break;
                case SCAN: if (back(k)) { host.closeCamera(); go(HOME); } else if (k == SOFT || k == POUND) host.light(); else if (k == OK || k == SOFT + 1 || k == 5) { go(READ); host.photo(); } break;
                case READ: if (back(k)) { host.stopReading(); go(HOME); } break;
                case REPORT: reportKey(k); break;
                case LIST: listKey(k); break;
                case MORE: moreKey(k); break;
                case CATS: catsKey(k); break;
                case CAT: catKey(k); break;
                case CHAT: chatKey(k); break;
                case WORDS: if (back(k) || k == OK) go(EDIT, 4); else if (k == UP) scroll -= 60; else if (k == DOWN) scroll += 60; break;
                default: coachKey(k);
            }
            backToCoach(was);
        }
        host.redraw();
    }
    /** Cancel, even when a number is half typed. */
    private static final int BACK_NOW = 30;
    private static boolean back(int k) { return k == BACK || k == BACK_NOW; }
    void tap(float x, float y) {
        if (guide.on()) { guide.tap(x, y); host.redraw(); return; }
        for (int i = taps.size() - 1; i >= 0; i--) {
            float[] t = taps.get(i); if (x < t[0] || y < t[1] || x > t[0] + t[2] || y > t[1] + t[3]) continue;
            int c = (int) t[4]; if (c >= 1000) { key(SOFT + c - 1000); return; }
            if (dlg != null) dlg.sel = c; else if (screen == CHAT) s.chat.row = c; else { bar = -1; row = c; } key(OK); return;
        }
    }
    static String type(String t, int k) {
        if (k == STAR) return t.indexOf('.') >= 0 ? t : (t.isEmpty() ? "0" : t) + ".";
        int p = t.indexOf('.'); if (p >= 0) return t.length() - p > 2 ? t : t + k;
        if (t.equals("0")) t = ""; return t.length() >= 7 ? t : t + k;
    }
    static String erase(String t) { return t.isEmpty() ? t : t.substring(0, t.length() - 1); }
    private static boolean number(int k) { return k <= 9 || k == STAR; }

    // ---------------------------------------------------------------- home: row 0 is the month, then what was logged
    private void homeKey(int k) {
        int now = s.month(today());
        if (k <= 9) { go(ADD); income = false; typed = type("", k); return; }
        if (k == SOFT || k == STAR) { openScan(); return; }
        if (k == SOFT + 1) { go(ADD); income = false; return; }
        if (k == SOFT + 2 || k == POUND) { go(MORE); return; }
        if (bar >= 0) {     // for phones without soft keys: the labels can be reached with Down
            if (k == LEFT) bar = Math.max(0, bar - 1); else if (k == RIGHT) bar = Math.min(2, bar + 1); else if (k == UP || k == BACK) bar = -1; else if (k == OK) homeKey(SOFT + bar);
            return;
        }
        if (k == LEFT) { month--; row = 0; }
        else if (k == RIGHT) { if (month < now) { month++; row = 0; } }
        else if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) { if (row < s.in(month, null).size() + head() - 1) row++; else bar = 1; }
        else if (k == BACK) { if (month != now) { month = now; row = 0; } else if (row > 0) row = 0; else host.exit(); }
        else if (k == OK) { if (row == 0) { reportFrom = HOME; go(REPORT); tab = 0; } else if (row < head()) go(COACH); else { List<Data.Entry> l = s.in(month, null); if (row - head() < l.size()) open(l.get(row - head()), HOME); } }
    }

    // ---------------------------------------------------------------- adding: amount, then category
    boolean income;
    private void addKey(int k) {
        if (number(k)) typed = type(typed, k);
        else if (k == BACK && !typed.isEmpty()) typed = erase(typed);
        else if (back(k)) go(HOME);
        else if (k == SOFT || k == LEFT || k == RIGHT || k == POUND) income = !income;
        else if (k == OK || k == SOFT + 1) { long c = Data.cents(typed); if (c <= 0 || c > MOST) return; amount = c; openPick(ADD, income, null); }
    }
    private long amount;

    // ---------------------------------------------------------------- choosing a category
    boolean side; private int pickFrom;
    private void openPick(int from, boolean in, Data.Cat now) { pickFrom = from; side = in; go(PICK); row = now == null ? 0 : Math.max(0, s.side(in).indexOf(now)); }
    private void pickKey(int k) {
        List<Data.Cat> l = s.side(side); int n = l.size() + 1;
        if (back(k)) { if (pickFrom == ADD) { income = side; go(ADD); typed = amountText(amount); } else go(EDIT, 1); return; }
        if (k == UP) row = row == 0 ? n - 1 : row - 1;
        else if (k == DOWN) row = row == n - 1 ? 0 : row + 1;
        else if (k == LEFT || k == RIGHT) { side = !side; row = 0; scroll = 0; }
        else if (k == SOFT || k == POUND || (k == OK || k == SOFT + 1) && row == n - 1) openName(N_NEW, "");
        else if (k == OK || k == SOFT + 1) picked(l.get(row));
        else if (k <= 9) { int i = k == 0 ? 9 : k - 1; if (i < l.size()) picked(l.get(i)); }
    }
    private void picked(Data.Cat c) {
        if (pickFrom == EDIT) { d.cat = c.name; checkCat = false; go(EDIT, 1); return; }
        Data.Entry e = new Data.Entry(); e.day = today(); e.cents = amount; e.cat = c.name; store(e, null);
    }
    /** Saves an entry, shows it in its month, and says something if a budget was just reached. */
    private void store(Data.Entry e, Data.Entry old) {
        int m = s.month(e.day); Data.Cat c = s.cat(e); long u0 = s.sum(m, c), a0 = s.against(m)[0];
        if (old != null) s.log.remove(old);
        s.add(e); saved(); late = false;
        if (old != null && editFrom == LIST) { int r = s.in(month, cat).indexOf(e); go(LIST); row = Math.max(0, r); }      // back to the list it was opened from
        else { month = m; go(HOME); row = s.in(month, null).indexOf(e) + head(); }
        if (m != s.month(today())) return;
        if (s.nudge && !c.income) {
            long u1 = s.sum(m, c); if (c.budget > 0 && say(c.name, u0, u1, c.budget)) return;
            if (s.budget > 0 && c.counts && say("Your month", a0, s.against(m)[0], s.budget)) return;
        }
        if (s.coach && old == null) { Coach.Tip t = Coach.after(s, e, today()); if (t != null) { box(A_COACH, t.title, t.text, "Reply", "OK").coach = true; dlg.sel = 1; s.chat.open(0); s.chat.says(Chat.join(new String[]{t.title, t.text}), host.now()); saved(); } }
    }
    private boolean say(String what, long was, long now, long budget) {
        int days = s.first(month + 1) - today(); String left = days == 1 ? "today, the last day of the month" : "the next " + days + " days";
        if (was <= budget && now > budget) box(A_NONE, "Budget reached", what + " is " + Data.neat(now - budget) + " over its " + Data.neat(budget) + " budget. It happens. Writing it down is what keeps you in control, and you can always change the budget if it doesn't fit your life.", "OK").coach = true;
        else if (was * 5 < budget * 4 && now * 5 >= budget * 4 && now <= budget) box(A_NONE, "Good to know", now == budget ? what + " has used all of its " + Data.neat(budget) + " budget, right on the dot." : what + " has " + Data.neat(budget - now) + " left for " + left + ".", "OK").coach = true;
        else return false;
        return true;
    }

    // ---------------------------------------------------------------- one entry: changing it, or checking a scan
    Data.Entry edit; Data.Entry d; int editFrom = HOME; boolean checkTotal, checkDay, checkStore, checkCat, noDate; String words = "";
    private void open(Data.Entry e, int from) { edit = e; editFrom = from; d = new Data.Entry(); d.day = e.day; d.cents = e.cents; d.cat = e.cat; d.note = e.note; checkTotal = checkDay = checkStore = checkCat = false; go(EDIT); }
    private long cents() { return typed.isEmpty() ? d.cents : Data.cents(typed); }
    static String amountText(long c) { return c % 100 == 0 ? "" + c / 100 : c / 100 + "." + (c % 100 < 10 ? "0" : "") + c % 100; }
    private void editKey(int k) {
        if (number(k)) { row = 0; typed = type(typed, k); return; }
        if (k == BACK && !typed.isEmpty()) { typed = erase(typed); return; }
        if (back(k)) { int m = month; go(editFrom); if (edit != null && month == m) row = editFrom == HOME ? s.in(m, null).indexOf(edit) + head() : Math.max(0, s.in(m, cat).indexOf(edit)); return; }
        if (!typed.isEmpty() && k != LEFT && k != RIGHT) { long c = Data.cents(typed); if (c > 0 && c <= MOST) { d.cents = c; checkTotal = false; } typed = ""; }
        if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) row = Math.min(edit == null ? 4 : 3, row + 1);
        else if ((k == LEFT || k == RIGHT) && row == 2) { d.day = Math.min(today(), d.day + (k == LEFT ? -1 : 1)); checkDay = noDate = false; }
        else if (k == SOFT || k == POUND) { if (edit == null) openScan(); else box(A_DEL, "Delete this entry?", Data.money(edit.cents) + " \u00b7 " + (edit.note.isEmpty() ? edit.cat : edit.note), "Keep", "Delete"); }
        else if (k == OK && row == 1) openPick(EDIT, s.cat(d).income, s.cat(d));
        else if (k == OK && row == 3) openName(N_NOTE, d.note);
        else if (k == OK && row == 4) go(WORDS);
        else if (k == OK || k == SOFT + 1) {
            if (d.cents <= 0) { row = 0; info("How much was it?", "Type the amount. The * key adds the point."); return; }
            Data.Entry e = edit == null ? new Data.Entry() : edit; Data.Entry n = new Data.Entry(); n.day = d.day; n.cents = d.cents; n.cat = d.cat; n.note = d.note; store(n, edit == null ? null : e);
        }
    }

    // ---------------------------------------------------------------- scanning a receipt
    private void openScan() { go(SCAN); host.openCamera(); }
    void noCamera(String why) { if (screen == SCAN || screen == READ) { go(HOME); info("No camera", why + " You can still type things in."); host.redraw(); } }
    /** The text on the receipt, or null when it couldn't be read. */
    void read(String text) {
        if (screen != READ) return;
        Receipt r = Receipt.read(text, today());
        if (r.total == 0 && r.store.isEmpty()) { box(A_UNREAD, "I couldn't read that one", "Lay it flat on something dark, in good light, and fill the screen with it. A faded receipt may be easier to type in.", "Try again", "Type it in"); go(HOME); dlg.sel = 0; host.redraw(); return; }
        edit = null; editFrom = HOME; d = new Data.Entry(); d.cents = r.total; d.note = r.store; d.day = r.day == Integer.MIN_VALUE ? today() : r.day;
        Data.Cat c = s.lastFor(r.store); checkCat = c == null; if (c == null) c = s.cat(r.category); if (c == null) c = s.cat(Data.OTHER); if (c == null) c = s.side(false).get(0); if (!r.category.isEmpty() && c.name.equals(r.category)) checkCat = false; d.cat = c.name;
        checkTotal = !r.sure; checkDay = !r.dated() || r.twoWays; checkStore = r.category.isEmpty() && s.lastFor(r.store) == null;
        noDate = r.day == Integer.MIN_VALUE; words = text.replace("@@", "\nA closer look:\n"); go(EDIT); host.redraw();
    }

    // ---------------------------------------------------------------- typing words
    static final int N_NEW = 0, N_NOTE = 1, N_RENAME = 2, N_NEWCAT = 3; int naming;
    private void openName(int what, String t) { naming = what; go(NAME); typed = t; host.openEditor(t); }
    void typed(String t) { if (editing()) { typed = t; host.redraw(); } }
    private void nameKey(int k) {
        boolean ok = k == OK || k == SOFT + 1; if (!ok && !back(k)) return;
        String t = typed.replaceAll("\\s+", " ").trim(); if (t.startsWith("#")) t = t.substring(1).trim();
        if (ok && t.isEmpty() && naming != N_NOTE) return;
        Data.Cat same = ok && naming != N_NOTE ? s.cat(t) : null;
        if (same != null && !(naming == N_RENAME && same == cat) && !(naming == N_NEW && same.income == side)) { info("You already have that one", "\"" + same.name + "\" is in your " + (same.income ? "income" : "spending") + " list. Try a slightly different name."); return; }
        host.closeEditor();
        if (naming == N_NOTE) { go(EDIT, 3); if (ok) { d.note = t; checkStore = false; } }
        else if (naming == N_RENAME) { if (ok) { s.rename(cat, t); saved(); } go(CAT); }
        else if (naming == N_NEWCAT) { if (ok) { cat = s.addCat(t, side); saved(); go(CAT, 1); } else go(CATS, catRow); }
        else if (!ok) openPick(pickFrom, side, null);
        else { if (same == null) { same = s.addCat(t, side); saved(); } screen = PICK; picked(same); }
    }

    // ---------------------------------------------------------------- reports
    int tab, reportFrom;
    private List<Data.Cat> shown() {
        final int m = month; List<Data.Cat> l = new ArrayList<Data.Cat>();
        if (tab < 2) for (Data.Cat c : s.side(tab == 1)) if (s.sum(m, c) > 0 || c.budget > 0) l.add(c);
        final Map<Data.Cat, Long> v = new HashMap<Data.Cat, Long>(); for (Data.Cat c : l) v.put(c, s.sum(m, c));
        Collections.sort(l, new Comparator<Data.Cat>() { @Override public int compare(Data.Cat a, Data.Cat b) { return a.counts != b.counts ? a.counts ? -1 : 1 : v.get(b).compareTo(v.get(a)); } });
        return l;
    }
    private void reportKey(int k) {
        if (back(k)) { go(reportFrom); return; }
        if (k >= SOFT && k <= SOFT + 2 || k >= 1 && k <= 3) { tab = k >= SOFT ? k - SOFT : k - 1; row = 0; scroll = 0; return; }
        if (k == LEFT) { month--; row = 0; } else if (k == RIGHT) { if (month < s.month(today())) { month++; row = 0; } }
        int n = shown().size();
        if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(Math.max(0, n - 1), row + 1);
        else if (k == OK && n > 0) { cat = shown().get(Math.min(row, n - 1)); go(LIST); }
    }
    private void listKey(int k) {
        List<Data.Entry> l = s.in(month, cat);
        if (back(k)) go(REPORT); else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(Math.max(0, l.size() - 1), row + 1);
        else if ((k == OK || k == SOFT + 1) && !l.isEmpty()) open(l.get(Math.min(row, l.size() - 1)), LIST);
    }

    // ---------------------------------------------------------------- categories and budgets
    Data.Cat cat; private int catRow;
    /** Row 0 is the whole month, then income, then spending. */
    private List<Data.Cat> all() { List<Data.Cat> l = new ArrayList<Data.Cat>(); l.add(null); l.addAll(s.side(true)); l.addAll(s.side(false)); return l; }
    private void catsKey(int k) {
        List<Data.Cat> l = all(); row = Math.min(row, l.size() - 1);
        if (number(k)) { typed = type(typed, k); return; }
        if (k == BACK && !typed.isEmpty()) { typed = erase(typed); return; }
        if (!typed.isEmpty()) { if (!back(k)) { long v = Math.min(MOST, Math.max(0, Data.cents(typed))); if (row == 0) s.budget = v; else l.get(row).budget = v; saved(); } typed = ""; if (k != UP && k != DOWN) return; }
        if (back(k)) go(MORE, 1);
        else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(l.size() - 1, row + 1);
        else if (k == SOFT || k == POUND) { catRow = row; side = l.get(row) != null && l.get(row).income; openName(N_NEWCAT, ""); }
        else if (k == OK || k == SOFT + 1) { if (row == 0) info("Whole month", s.budget > 0 ? "This is the amount you typed. Your category budgets add up to " + Data.neat(s.planned(false)) + ". To use that instead, type 0 here." : "This adds itself up from the budgets you give each category. If you would rather set your own amount, just type it here."); else { cat = l.get(row); catRow = row; go(CAT, 1); } }
    }
    // rows: name, budget or expected income, counts as spending (not for income), number key
    private int[] fields() { return cat.income ? new int[]{0, 1, 3} : new int[]{0, 1, 2, 3}; }
    private void catKey(int k) {
        int f = fields()[Math.min(row, fields().length - 1)];
        if (number(k)) { row = 1; typed = type(typed, k); return; }
        if (k == BACK && !typed.isEmpty()) { typed = erase(typed); return; }
        if (!typed.isEmpty()) { if (k != BACK_NOW) { cat.budget = Math.min(MOST, Math.max(0, Data.cents(typed))); saved(); } typed = ""; if (k == OK) return; }
        if (back(k) || k == SOFT + 1) { int i = all().indexOf(cat); go(CATS, i); }
        else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(fields().length - 1, row + 1);
        else if (k == SOFT || k == POUND) {
            if (cat.name.equalsIgnoreCase(Data.OTHER) || cat.name.equalsIgnoreCase(Data.OTHER_IN)) info("This one stays", "\"" + cat.name + "\" catches anything without a category. You can still rename it.");
            else if (s.home(cat) == null) info("This one stays", "It's the only one left in this list. You can still rename it."); else { int n = s.used(cat); box(A_CATDEL, "Delete " + cat.name + "?", n == 0 ? "Nothing is logged under it." : (n == 1 ? "Its 1 entry moves" : "Its " + n + " entries move") + " to \"" + s.home(cat).name + "\", so your totals stay right.", "Keep", "Delete"); }
        }
        else if (f == 0 && k == OK) openName(N_RENAME, cat.name);
        else if (f == 2 && (k == OK || k == LEFT || k == RIGHT)) { cat.counts = !cat.counts; saved(); }
        else if (f == 3 && (k == LEFT || k == RIGHT)) { s.shift(cat, k == LEFT ? -1 : 1); saved(); }
    }

    // ---------------------------------------------------------------- more
    static final String[] MENU = {"Reports", "Budget and categories", "Daily reminder", "Reminder time", "Budget alerts", "Coach", "Month starts on day", "Theme", "Soft keys", "Soft key labels", "Tutorial", "Save a backup", "Restore a backup", "About", "Colour", "Text your coach", "Your name", "Coach's name"};
    static final int M_REMIND = 2, M_TIME = 3, M_ALERTS = 4, M_COACH = 5, M_KEYS = 8, M_BAR = 9, M_TOUR = 10, M_SAVE = 11, M_THEME = 7, M_HUE = 14, M_CHAT = 15, M_YOU = 16, M_NAME = 17;
    private static final int[] ORDER = {0, 1, M_REMIND, M_TIME, M_ALERTS, M_COACH, M_CHAT, M_YOU, M_NAME, 6, M_THEME, M_HUE, M_KEYS, M_BAR, M_TOUR, M_SAVE, 12, 13};
    /** The rows of the menu now. Some only make sense with the coach or with Material You. */
    private int[] menu() { int n = 0; int[] r = new int[ORDER.length]; for (int x : ORDER) if (x == M_HUE ? s.you : x < M_CHAT || s.coach) r[n++] = x; return Arrays.copyOf(r, n); }
    int place(int id) { int[] m = menu(); for (int i = 0; i < m.length; i++) if (m[i] == id) return i; return 0; }
    private void moreKey(int k) {
        boolean turn = k == LEFT || k == RIGHT, ok = k == OK || k == SOFT + 1; int[] all = menu(); int id = all[Math.min(row, all.length - 1)];
        if (back(k)) go(HOME); else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(all.length - 1, row + 1);
        else if (id == 2 && (turn || ok) && gone) coachOn();
        else if (id == 2 && (turn || ok)) { s.remind = !s.remind; s.offered = true; saved(); host.remind(s.remind); }
        else if (id == 3 && (turn || ok)) { s.remindAt = Dates.mod(s.remindAt + (k == LEFT ? -15 : 15), 1440); saved(); if (s.remind) host.remind(true); }
        else if (id == 4 && (turn || ok)) { s.nudge = !s.nudge; saved(); }
        else if (id == M_COACH && (turn || ok)) { if (s.coach) { s.coach = false; saved(); } else coachOn(); }
        else if (id == 6 && (turn || ok)) { s.monthStart = Dates.mod(s.monthStart - 1 + (k == LEFT ? -1 : 1), 28) + 1; month = s.month(today()); saved(); }
        else if (id == 7 && (turn || ok)) { theme(k == LEFT ? -1 : 1); saved(); }
        else if (id == M_BAR && (turn || ok)) switchBar();
        else if (id == M_HUE && (turn || ok)) { s.hue = Dates.mod(s.hue + (k == LEFT ? -1 : 1), Material.HUES.length); saved(); }
        else if (ok) switch (id) {
            case M_CHAT: openChat(null, 0, MORE); break;
            case M_YOU: askName(Chat.YOU); break;
            case M_NAME: askName(Chat.COACH); break;
            case 0: reportFrom = MORE; go(REPORT); tab = 0; break;
            case 1: go(CATS); break;
            case M_KEYS: guide.setUp(false); break;
            case M_TOUR: guide.tour(); break;
            case M_SAVE: if (s.log.isEmpty() && s.untouched()) info("Nothing to back up yet", "Add something first."); else host.export("pocketbook-" + Dates.iso(today()) + ".csv", Chat.without(s.toCsv())); break;
            case 12: host.pickCsv(); break;
            default: info("Pocketbook " + VERSION, "Part of T9Tools by riddlesdumbapps\n\nReceipts are read on this phone by Tesseract, and the photos aren't kept. The app can't go online. The coach works from what you add. It's for keeping track, not financial advice.");
        }
    }
    void remindBlocked() { if (!s.remind) return; s.remind = false; saved(); info("Notifications are off", "The phone isn't letting Pocketbook send them. You can allow notifications in the phone's Settings, under Apps, and then turn the reminder on again."); host.redraw(); }
    void exported(String where) { if (where == null) info("Not saved", "The file wasn't saved. Everything in the app is fine."); else info("Backup saved", "Saved to " + where + ". It opens in any spreadsheet app."); host.redraw(); }
    void picked(String t) {
        if (guide.on() || screen != MORE && screen != HOME) return;      // Home, when Android closed the app while a file was being chosen
        if (t == null) info("Couldn't open it", "No file was read. Everything in the app is fine.");
        else { incoming = Data.fromCsv(t); if (incoming.log.isEmpty() && !incoming.plan) { incoming = null; info("Nothing found", "That file doesn't look like a Pocketbook backup."); } else if (incoming.log.isEmpty()) box(A_RESTORE, "Restore this file?", "It has categories and budgets, but no entries. Anything you don't have yet will be added.", "Cancel", "Restore"); else box(A_RESTORE, "Restore this file?", "It has " + incoming.log.size() + (incoming.log.size() == 1 ? " entry" : " entries") + ". Anything you don't have yet will be added.", "Cancel", "Restore"); }
        host.redraw();
    }


    // ---------------------------------------------------------------- soft keys and the tour
    boolean softOn() { return s.soft == 1 || s.soft == 0 && host.softKeys(); }
    /** A soft key was pressed, so there clearly are some. */
    void softSeen() { if (!softOn() && !guide.on()) { s.soft = 1; saved(); } }
    // Whose bar the words go on. The app's own by default, and the phone's empty one is hidden. Or the phone's, if the user likes that better.
    /** The phone's own bar should be on screen. */
    boolean phoneBar() { return s.bar == 1 && softOn() && host.phoneBar(); }
    /** The words are on the phone's bar, so the app doesn't draw them. While typing, that bar belongs to the keyboard. */
    private boolean onPhone() { return phoneBar() && !editing(); }
    private int hot() { return dlg != null ? -1 : screen == REPORT ? tab : screen == HOME ? bar : -1; }
    /** For the phone's bar. All empty when the app shows its own. */
    String[] phoneWords() {
        if (!onPhone()) return new String[]{"", "", ""};
        String[] l = labels(); if (guide.on()) return guide.words(l); int h = hot(); if (h >= 0 && !l[h].isEmpty()) l[h] = "[" + l[h] + "]"; return l;
    }
    private void switchBar() {
        s.bar = 1 - s.bar; saved();
        if (s.bar == 1 && !phoneBar()) info("They'll stay in the app", softOn() ? "This phone doesn't seem to have a label bar of its own, so there's nowhere else to put them." : "Turn on Soft keys first, and then the words can go on the phone's own bar.");
    }
    void teachKey(int code) { guide.teachKey(code); host.redraw(); }
    @Override public boolean phoneHasSoft() { return host.softKeys(); }
    @Override public void softDone(int state, int[] codes, boolean first) {
        s.soft = state; System.arraycopy(codes, 0, s.keys, 0, 3); System.arraycopy(codes, 0, soft.learned, 0, 3); saved();
        if (first) afterSetup(); else info(state == 1 ? "All set" : "Soft keys are off", state == 1 ? "The words at the bottom of the screen show what each key does. You can set them up again here any time." : "Everything still works with the arrows, OK and the number keys. You can turn them on again here.");
    }
    private void copyLook(Data from, Data to) { to.soft = from.soft; System.arraycopy(from.keys, 0, to.keys, 0, 3); to.dark = from.dark; to.you = from.you; to.hue = from.hue; to.bar = from.bar; }
    private void afterSetup() { guide.tour(); }
    private Data real;
    @Override public void tourBegin() {
        real = s; real.tour = false; host.save(real.toCsv()); s = Data.fresh(); copyLook(real, s); dlg = null; tips = null; edit = null; month = s.month(today()); int d = today();
        s.cat("Paycheque").budget = 320000; s.cat("Groceries").budget = 45000; s.cat("Eating out").budget = 12000; s.cat("Gas and travel").budget = 15000; s.cat("Rent or mortgage").budget = 115000; s.cat("Fun").budget = 6000;
        for (int q = month - 2; q <= month; q++) { int f = s.first(q); put(f, 115000, "Rent or mortgage", ""); put(f + 1, 160000, "Paycheque", ""); put(f + 3, 10240, "Groceries", "Superstore"); put(f + 5, 2350, "Eating out", "Pizza night"); put(f + 8, 5210, "Gas and travel", "Petro-Canada"); put(f + 10, 9685, "Groceries", "Save-On-Foods"); if (q < month) { put(f + 15, 160000, "Paycheque", ""); put(f + 18, 11020, "Groceries", "Superstore"); } }
        put(d - 3, 160000, "Paycheque", ""); put(d - 2, 3480, "Eating out", ""); put(d - 1, 20000, "Credit card payment", ""); put(d, 4170, "Eating out", "Dinner with Sam");
    }
    private void put(int day, long c, String cat, String note) { Data.Entry e = new Data.Entry(); e.day = day; e.cents = c; e.cat = cat; e.note = note; s.add(e); }
    @Override public void tourEnd() { s = real; dlg = null; tips = null; edit = null; d = null; cat = null; month = s.month(today()); seen = today(); go(HOME); }
    @Override public int tourSteps() { return 14; }
    @Override public Guide.Step tourShow(int i) {
        boolean k = softOn(); month = s.month(today()); income = false; go(HOME);
        switch (i) {
            case 0: return new Guide.Step("A quick look around", "These amounts are made up, so none of this is yours. Your own entries are safe.");
            case 1: return new Guide.Step("Your month", "What you've spent, what's left of your budget, and about how much that is a day. Left and right change the month.").at(0);
            case 2: return new Guide.Step(k ? "Your three keys" : "Your shortcuts", k ? "These words match the keys right under the screen, and they change as you go. Here you can scan a receipt, add something, or see more." : "These words show what you can do. The * key scans a receipt and # shows more. You can also press Down until you reach them.").keys();
            case 3: go(ADD); typed = "12.50"; return new Guide.Step("Add something", "From the first screen, just start typing the amount. The * key adds the point. " + (k ? "The left key switches to money in." : "Left and right switch to money in.")).area(new float[]{4, 31, 232, 32});
            case 4: amount = 1250; openPick(ADD, false, null); return new Guide.Step("What was it for?", "Press the number beside it and it's saved. You can also make your own categories and income sources.").at(0, 1, 2, 3);
            case 5: go(SCAN); return new Guide.Step("Or scan the receipt", "Lay it flat, fit in the date and the total, and take the photo. It's read on your phone and the photo isn't kept.").area(new float[]{0, 29, 240, 100});
            case 6: edit = null; editFrom = HOME; d = new Data.Entry(); d.day = today() - 1; d.cents = 4385; d.cat = "Groceries"; d.note = "Superstore"; checkTotal = checkCat = checkStore = noDate = false; checkDay = true; go(EDIT); return new Guide.Step("Check it over", "Anything I'm not sure about is in orange. Fix it here, then save.").at(0, 1, 2, 3);
            case 7: row = 1; return new Guide.Step("Your coach", "The coach looks at what you add and shares a tip here. OK shows the rest, and you can text back.").at(1);
            case 8: go(COACH); return new Guide.Step("Tips that fit you", "It can notice a budget going quickly, a bill coming up, or something you're doing well. OK on a tip takes you to it.").at(0);
            case 9: go(CATS); return new Guide.Step("Plan your month", "Type what you expect to bring in, then a budget for each category you like. Whole month adds itself up.").at(0, 1);
            case 10: reportFrom = HOME; go(REPORT); tab = 0; return new Guide.Step("See where it goes", "Reports show your spending, your income and how your months compare.").at(0, 1);
            case 11: go(MORE, place(M_CHAT)); return new Guide.Step("As much help as you like", "Turn the reminder, budget alerts and coach on or off here. You can also tell your coach your name, or give it one.").at(M_REMIND, M_TIME, M_ALERTS, M_COACH, place(M_CHAT), place(M_YOU), place(M_NAME));
            case 12: go(MORE, place(M_BAR)); return new Guide.Step("Find this again", "The theme, your soft keys, this tutorial and backups are all here under More.").at(place(M_THEME), place(M_KEYS), place(M_BAR), place(M_TOUR), place(M_SAVE));
            default: return new Guide.Step("That's everything", "Start with the last thing you bought. Rough numbers are fine, and a missed day is no big deal.");
        }
    }

    // ---------------------------------------------------------------- the look
    private Material mat; private int accent;
    /** The page behind everything, also for the parts the phone draws. */
    int page() { return s.you ? material().surface : s.dark ? Dark.PAGE : WHITE; }
    int ink() { return s.you ? material().text : s.dark ? Dark.INK : INK; }
    private Material material() { return mat = Material.get(mat, s.hue, accent, s.dark); }
    private void theme(int d) { int t = Dates.mod(Material.theme(s.you, s.dark) + d, 4); s.you = t > 1; s.dark = t % 2 == 1; }

    // ---------------------------------------------------------------- texting with the coach
    static final String JOB = "money coach";
    private static final int T_ADD = 100, T_MONTH = 101, T_NEXT = 102, T_SHOW = 103, T_NONE = 104, T_WORRY = 105, T_SMALL = 106, T_TIPS = 107, T_WEEK = 108;
    private int chatFrom = HOME, at; private boolean nameOnly, fromChat;
    /** The coach's notification was opened: the chat, with that message in it. Something half done is never thrown away. */
    void fromCoach(String said, int when) {
        if (dlg != null && (dlg.act == A_NONE || dlg.act == A_COACH || dlg.act == A_BACK)) dlg = null; if (!s.coach && !gone || guide.on() || dlg != null) return;
        if (screen == ADD && !typed.isEmpty() || screen == PICK || screen == EDIT || screen == NAME || screen == READ || screen == WORDS || (screen == CATS || screen == CAT) && !typed.isEmpty()) return;
        if (screen == SCAN) host.closeCamera(); month = s.month(today()); openChat(said, when, HOME); host.redraw();
    }
    private void welcome() { s.chat.says(s.chat.pick("I'm back! And so are you. No catching up needed, let's just carry on from here.", "Oh, I'm glad you're here" + s.chat.dear() + ". We start from today, nothing to make up for.", "Good to be back. How have you been?"), host.now()); if (s.chat.met) usual(); saved(); }
    private void openChat(String said, int when, int from) {
        Chat c = s.chat; int now = host.now(); chatFrom = from; nameOnly = fromChat = false; go(CHAT); c.open(0);
        if (gone) { if (said != null) c.says(said, when); c.offer(Chat.say("Come back, coach", Chat.BACK), Chat.go("Not right now", Chat.BYE)); saved(); return; }
        String back = c.recall(today());
        if (said != null) c.says(said, when); boolean hello = said != null || c.greeted(now); if (back != null && hello) c.says(back, now);
        if (!c.meet(now)) { if (said != null && back == null) { Friend f = Friend.unpack(host.friend()); c.says(Words.next(s, f, now), now); host.friend(f.pack()); } usual(); } saved();
    }
    private boolean today0() { return !s.any(today()); }
    /** What you can say most of the time. */
    private void usual() { if (today0()) s.chat.offer(Chat.go("Add something", T_ADD), Chat.say("Nothing spent today", T_NONE), Chat.say("How's my month?", T_MONTH), Chat.say("Money's stressing me out", T_WORRY)); else s.chat.offer(Chat.go("Add something", T_ADD), Chat.say("How's my month?", T_MONTH), Chat.say("How was my week?", T_WEEK), Chat.say("Money's stressing me out", T_WORRY)); }
    private void tell(int i) {
        List<Coach.Tip> l = tips(); at = Math.min(i, l.size() - 1); Coach.Tip t = l.get(at); s.chat.says(Chat.join(new String[]{t.title, t.text}), host.now()); List<Chat.Reply> r = new ArrayList<Chat.Reply>();
        if (at + 1 < l.size()) r.add(Chat.say("Anything else?", T_NEXT)); if (t.go > 0) r.add(Chat.go("Show me", T_SHOW)); r.add(Chat.go("Add something", T_ADD)); r.add(Chat.say("Thanks, coach", Chat.THANKS)); s.chat.offer(r.toArray(new Chat.Reply[0]));
    }
    private void answer(int act) {
        Chat c = s.chat; int now = host.now();
        switch (act) {
            case Chat.BACK: coachOn(); welcome(); c.meet(now); return;
            case Chat.NAME: nameOnly = false; c.ask(Chat.YOU); return;
            case Chat.NO_NAME: c.met = true; c.says("That's fine by me. You can change your mind under More.", now); usual(); return;
            case Chat.THANKS: c.says(c.pick("Any time" + c.dear() + ".", "That's what friends are for.", "You're doing the hard part. I just add it up.", "Glad to help. Talk soon" + c.dear() + ".", "Always. You've got more of a handle on this than you think.", "Hey, thank you for telling me how it's going."), now); c.offer(Chat.go("Add something", T_ADD), Chat.go("Bye for now", Chat.BYE)); return;
            case Chat.BYE: go(HOME); return;
            case T_ADD: go(ADD); income = false; return;
            case T_MONTH: if (!s.log.isEmpty()) { int m = s.month(today()); long in = s.income(m); c.says("You've spent " + Data.neat(s.spent(m)) + " so far this month" + (in > 0 ? ", and " + Data.neat(in) + " came in." : "."), now); } tell(0); return;
            case T_NEXT: tell(at + 1); return;
            case T_SHOW: go(COACH, at); coachKey(OK); fromChat = screen != COACH; if (!fromChat) go(CHAT); return;
            case T_NONE: c.says(c.pick("Nice, a quiet day. Those add up without you noticing.", "Good to know" + c.dear() + ". Nothing to write down is the easiest kind of day.", "Lovely. I'll put my pencil down, then."), now); c.offer(Chat.say("How was my week?", T_WEEK), Chat.say("How's my month?", T_MONTH), Chat.say("Thanks, coach", Chat.THANKS), Chat.go("Bye for now", Chat.BYE)); return;
            case T_WEEK: c.says(Words.week(s, today()), now); c.offer(Chat.say("How's my month?", T_MONTH), Chat.go("Add something", T_ADD), Chat.say("Thanks, coach", Chat.THANKS)); return;
            case T_WORRY: c.remember("money was weighing on you", today()); c.says("I'm sorry" + c.dear() + ", that's a heavy thing to carry. It happens to a lot of people, and it says nothing bad about you. If bills are piling up, a non-profit credit counsellor can go over it with you for free.", now); c.offer(Chat.say("What's one small step?", T_SMALL), Chat.say("How's my month?", T_MONTH), Chat.say("Thanks, coach", Chat.THANKS)); return;
            case T_SMALL: c.says(c.pick(Coach.SMALL), now); c.offer(Chat.say("Got another one?", T_SMALL), Chat.go("My budgets", T_TIPS), Chat.say("Thanks, coach", Chat.THANKS)); return;
            case T_TIPS: go(CATS); return;
            default:
        }
    }
    private void askName(int what) { nameOnly = true; go(CHAT); s.chat.ask(what); }
    private void leaveChat(int id) { s.chat.asking = 0; if (nameOnly || chatFrom == MORE) go(MORE, place(id)); else if (chatFrom == COACH) go(COACH); else go(HOME); }
    private void chatKey(int k) {
        Chat c = s.chat; if (k == SOFT + 1) k = OK;
        if (c.asking > 0) {
            int what = c.asking; if (k == BACK_NOW) { c.typed = ""; k = BACK; } int r = c.type(k, System.currentTimeMillis()); if (r == 0) return; if (nameOnly) { leaveChat(what == Chat.YOU ? M_YOU : M_NAME); saved(); return; }
            c.met = true; if (!c.you.isEmpty()) c.tells("Call me " + c.you + ".", host.now()); if (!c.you.isEmpty()) c.says("Nice to meet you" + c.dear() + ". Tell me what you spend and I'll keep an eye on the month with you.", host.now()); usual(); saved(); return;
        }
        if (back(k)) leaveChat(M_CHAT);
        else if (number(k)) { month = s.month(today()); go(ADD); income = false; typed = type("", k); }      // an amount can be typed right away
        else { Chat.Reply r = c.key(k, host.now()); if (r != null) { if (r.act != Chat.BYE || !gone) replied(); answer(r.act); saved(); } }
    }

    // ---------------------------------------------------------------- the coach's tips
    private List<Coach.Tip> tips; private int via = -1;
    private List<Coach.Tip> tips() { if (tips == null) tips = Coach.tips(s, today()); return tips; }
    /** Rows on the home screen before the entries: the month, and the coach when it's on. */
    private int head() { return s.coach && month == s.month(today()) ? 2 : 1; }
    private void coachKey(int k) {
        int n = tips().size(); if (back(k)) { go(HOME, 1); return; } if (k == SOFT || k == POUND) { openChat(null, 0, COACH); return; }
        if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(n - 1, row + 1);
        else if (k == OK || k == SOFT + 1) {
            Coach.Tip t = tips().get(Math.min(row, n - 1)); if (t.go == Coach.NOWHERE) return; month = s.month(today());
            if (t.go == Coach.BUDGETS) go(CATS); else if (t.go == Coach.CATEGORY) { cat = t.cat; go(CAT, 1); } else if (t.go == Coach.ENTRIES) { cat = t.cat; tab = 0; reportFrom = COACH; go(LIST); } else { reportFrom = COACH; go(REPORT); tab = 2; }
            via = screen;
        }
    }
    /** Back from somewhere a tip led to comes back to the tips. */
    private void backToCoach(int was) {
        tipDone(was); if (fromChat && screen == HOME) fromChat = false; if (fromChat && screen == COACH && was != COACH) { fromChat = false; go(CHAT); }
    }
    private void tipDone(int was) {
        if (via < 0) return;
        if (screen == HOME || screen == COACH) via = -1;
        else if (was == via && (was == CAT && screen == CATS || was == CATS && screen == MORE || was == LIST && screen == REPORT)) { via = -1; go(COACH); }
    }
    private float tipHeight(Coach.Tip t) { return 32 + wrap(g, t.text, W - 32, 13.5f).size() * 17 + (t.go > 0 ? 4 : 0); }
    private void drawCoach() {
        title("Coach", null); List<Coach.Tip> l = tips(); row = Math.min(row, l.size() - 1); float view = H - BAR - TOP, total = 6, top = 0, th = 0;
        for (int i = 0; i < l.size(); i++) { float h = tipHeight(l.get(i)); if (i == row) { top = total; th = h; } total += h + 6; } follow(top, th, view, total); if (row == 0) scroll = 0;
        g.clip(0, TOP, W, view); float y = TOP + 6 - scroll;
        for (int i = 0; i < l.size(); i++) { Coach.Tip t = l.get(i); float h = tipHeight(t); boolean on = i == row; card(6, y, W - 12, h, on); taps.add(new float[]{6, y, W - 12, h, i});
            float tw = W - 32 - (t.go > 0 ? 14 : 0), z = 15; while (z > 11 && g.measure(t.title, z, true) > tw) z -= .25f; g.text(fit(t.title, tw, z, true), 16, y + 20, z, true, INK, Gfx.LEFT); if (t.go > 0) g.text("\u203a", W - 18, y + 20.5f, 18, true, BLUE, Gfx.CENTER);
            float q = y + 22; for (String x : wrap(g, t.text, W - 32, 13.5f)) { q += 17; g.text(x, 16, q, 13.5f, false, INK, Gfx.LEFT); } y += h + 6; }
        scrollbar(TOP, view, total); g.unclip();
    }

    // ---------------------------------------------------------------- drawing
    static final float BAR = 27, TOP = 28.5f; static final float[] FIELD = {8, 35, 224, 34};
    private Gfx g; private float W, H;
    /** Room for the camera picture on a screen this tall. */
    float cameraHeight(float h) { return h - 29 - (onPhone() ? 0 : BAR) - 41; }
    void draw(Gfx gg) {
        g = s.you ? material().on(gg) : s.dark ? new Dark(gg) : gg; W = g.width(); H = g.height() + (onPhone() ? BAR : 0); taps.clear();       // without its own labels, the app gets that room too
        g.rect(0, 0, W, H, WHITE);
        if (guide.on() && !guide.touring()) { guide.drawSetup(g); return; }
        switch (screen) {
            case HOME: drawHome(); break; case ADD: drawAdd(); break; case PICK: drawPick(); break; case EDIT: drawEdit(); break; case NAME: drawName(); break;
            case SCAN: drawScan(); break; case READ: title("One moment", null); para("Reading your receipt...", H / 2 - 40, 16, INK, true); para("This takes a few seconds", H / 2 - 18, 13, SUB, true); break;
            case REPORT: if (tab == 2) drawMonths(); else drawReport(); break; case LIST: drawList(); break; case MORE: drawMore(); break; case CATS: drawCats(); break; case CAT: drawCat(); break; case WORDS: drawWords(); break;
            case CHAT: if (s.chat.asking > 0) s.chat.drawName(g, JOB); else s.chat.draw(g, JOB, chatSub(), H - BAR, host.now(), taps); break;
            default: drawCoach();
        }
        if (guide.touring()) { guide.drawTour(g, taps, labels(), true, !onPhone()); return; }
        if (dlg != null) { taps.clear(); drawDialog(); }
        if (!onPhone()) softBar();
    }
    private String chatSub() { int m = s.month(today()); long[] a = s.against(m); return s.log.isEmpty() ? "" : a[1] > 0 && a[0] <= a[1] ? Data.neat(a[1] - a[0]) + " left this month" : Data.neat(s.spent(m)) + " spent this month"; }
    private void softBar() {
        if (s.you) { String[] l = labels(); material(); Material.of(g).bar(l, hot(), H - BAR, BAR); for (int i = 0; i < 3; i++) if (!l[i].isEmpty()) taps.add(new float[]{i * W / 3, H - BAR, W / 3, BAR, 1000 + i}); return; }
        float y = H - BAR, cw = W / 3; g.rect(0, y, W, BAR, 0xFFF0F0F0); g.line(0, y, W, y, 0.8f, LINE); String[] l = labels();
        for (int i = 0; i < 3; i++) {
            if (l[i].isEmpty()) continue; boolean on = dlg == null && (bar == i || screen == REPORT && tab == i); float x = i * cw;
            if (on) g.round(x + 2, y + 3, cw - 4, BAR - 6, 5, BLUE); if (i > 0 && !on) g.line(x, y + 7, x, H - 7, 0.8f, LINE);
            float z = 14; while (g.measure(l[i], z, true) > cw - 8) z -= .25f; g.text(l[i], x + cw / 2, y + 18.5f, z, true, on ? WHITE : INK, Gfx.CENTER); taps.add(new float[]{x, y, cw, BAR, 1000 + i});
        }
    }
    private String fit(String t, float w, float z, boolean b) { if (g.measure(t, z, b) <= w) return t; int lo = 1, hi = Math.max(1, t.length()); while (lo < hi) { int m = (lo + hi + 1) >>> 1; if (g.measure(t.substring(0, m) + "...", z, b) <= w) lo = m; else hi = m - 1; } return t.substring(0, Math.min(lo, t.length())).trim() + "..."; }
    private void title(String t, String r) { float rw = r == null ? 0 : g.measure(r, 13, false) + 10; g.text(fit(t, W - 16 - rw, 17, true), 8, 20, 17, true, INK, Gfx.LEFT); if (r != null) g.text(r, W - 8, 20, 13, false, SUB, Gfx.RIGHT); g.line(0, 28, W, 28, 0.8f, LINE); }
    private void monthTitle() { float z = 17; String t = name(month); while (g.measure(t, z, true) > W - 56) z -= .5f; g.text(t, W / 2, 20, z, true, INK, Gfx.CENTER); g.text("\u2039", 14, 21, 20, true, BLUE, Gfx.CENTER); if (month < s.month(today())) g.text("\u203a", W - 14, 21, 20, true, BLUE, Gfx.CENTER); g.line(0, 28, W, 28, 0.8f, LINE); }
    private String name(int m) { return s.monthStart == 1 ? MONTHS[m % 12] + (m / 12 == Dates.parts(today())[0] ? "" : " " + m / 12) : Dates.md(s.first(m)) + " to " + Dates.md(s.first(m + 1) - 1); }
    private void card(float x, float y, float w, float h, boolean on) { g.round(x, y, w, h, 5, on ? WASH : WHITE); g.outline(x, y, w, h, 5, on ? 2.2f : 0.8f, on ? BLUE : LINE); }
    private void meter(float x, float y, float w, float h, double part, int c) { g.round(x, y, w, h, h / 2, TRACK); if (part > 0) g.round(x, y, Math.max(h, w * (float) Math.min(1, part)), h, h / 2, c); }
    private float para(String t, float y, float z, int c, boolean mid) { for (String l : wrap(g, t, W - 20, z)) { y += z + 4; g.text(l, mid ? W / 2 : 10, y, z, false, c, mid ? Gfx.CENTER : Gfx.LEFT); } return y; }
    private void follow(float top, float h, float view, float total) { if (top - 22 < scroll) scroll = top - 22; if (top + h + 22 > scroll + view) scroll = Math.min(top, top + h + 22 - view); scroll = Math.max(0, Math.min(scroll, Math.max(0, total - view))); }
    private void scrollbar(float y0, float view, float total) { if (total <= view + 1) return; float b = Math.max(14, view * view / total); g.round(W - 3, y0 + (view - b) * scroll / (total - view), 2, b, 1, 0xFF9A9A9A); }
    private void rowBox(float y, float h, boolean on, int id) { Material mt = Material.of(g); if (mt != null) mt.row(y, h, on); else if (on) g.rect(0, y, W, h, BLUE); else g.line(8, y + h, W - 8, y + h, 0.5f, HAIR); taps.add(new float[]{0, y, W, h, id}); }
    private void field(String n, String v, float y, float h, boolean on, int id, boolean arrows, int vc) {
        rowBox(y, h, on, id); float by = y + h / 2 + 5, nw = g.measure(n, 14, false); g.text(n, 10, by, 14, false, on ? WHITE : INK, Gfx.LEFT);
        String t = fit(v, W - 30 - nw - (on && arrows ? 22 : 0), 14, true); if (on && arrows) t = "\u2039 " + t + " \u203a"; g.text(t, W - 10, by, 14, true, on ? WHITE : vc, Gfx.RIGHT);
    }
    /** Two lines: name and amount, then a detail and the date. */
    private void entry(Data.Entry e, float y, float h, boolean on, int id, boolean cats) {
        rowBox(y, h, on, id); Data.Cat c = s.cat(e); String v = (c.income ? "+" : "") + Data.money(e.cents), n = e.note.isEmpty() ? e.cat : e.note; float vw = g.measure(v, 14, true);
        g.text(fit(n, W - 28 - vw, 14, false), 10, y + 16, 14, false, on ? WHITE : INK, Gfx.LEFT); g.text(v, W - 10, y + 16, 14, true, on ? WHITE : c.income ? GREEN : INK, Gfx.RIGHT);
        g.text(fit((cats && !e.note.isEmpty() ? e.cat + " \u00b7 " : "") + dayName(e.day) + (c.counts ? "" : " \u00b7 not spending"), W - 20, 12, false), 10, y + 31, 12, false, on ? WHITE : SUB, Gfx.LEFT);
    }
    private String dayName(int x) { int t = today(); return x == t ? "Today" : x == t - 1 ? "Yesterday" : Dates.DOW[Dates.dow(x)] + ", " + Dates.nice(x, t); }

    private void drawHome() {
        monthTitle(); List<Data.Entry> l = s.in(month, null); int hd = head(); row = Math.min(row, l.size() + hd - 1);
        long[] a = s.against(month); long spent = s.spent(month), in = s.income(month); boolean cur = month == s.month(today()), whole = s.budget > 0; long exp = s.planned(true); boolean byIncome = !whole && s.planned(false) == 0;
        float view = H - BAR - TOP, ch = a[1] > 0 ? 98 : l.isEmpty() || !cur || hd > 1 ? 66 : 82, eh = 37, th = hd > 1 ? 62 : 0, total = ch + 8 + th + (l.isEmpty() ? 60 : l.size() * eh); float top = row == 0 ? 0 : row < hd ? ch + 4 : ch + 8 + th + (row - hd) * eh; follow(top, row == 0 ? ch : row < hd ? th : eh, view, total); if (row == 0) scroll = 0;
        g.clip(0, TOP, W, view); float y = TOP - scroll + 4; boolean on = bar < 0;
        card(6, y, W - 12, ch, on && row == 0); taps.add(new float[]{6, y, W - 12, ch, 0});
        String m = Data.money(spent); float z = 27; while (g.measure(m, z, true) > W - 82) z -= 1; g.text(m, 14, y + 29, z, true, INK, Gfx.LEFT); g.text("spent", 19 + g.measure(m, z, true), y + 29, 13, false, INK, Gfx.LEFT);
        float q = y + 47;
        if (a[1] > 0) {
            boolean over = a[0] > a[1]; meter(14, y + 38, W - 28, 9, a[0] / (double) a[1], over ? ORANGE : GREEN); long left = a[1] - a[0]; int days = s.first(month + 1) - today(); String b = whole || byIncome ? "" : "Budgets: ", of = Data.neat(a[1]) + (byIncome ? " income" : "");
            String t = cur ? over ? b + Data.neat(-left) + " over " + of : b + Data.neat(left) + " left of " + of : l.isEmpty() ? "Nothing logged this month" : over ? "Finished " + Data.neat(-left) + " over. It happens" : "Finished " + Data.neat(left) + " under. Nice work!";
            z = 13.5f; while (g.measure(t, z, true) > W - 28) z -= .25f; g.text(t, 14, y + 63, z, true, over ? AMBER : INK, Gfx.LEFT);
            String u = !cur ? "of " + Data.neat(a[1]) + (byIncome ? " expected income" : " budgeted") : over ? "Fresh start on " + Dates.md(s.first(month + 1)) : days <= 1 ? "Last day of the month" : "About " + Data.about(left / days) + " a day for " + days + " days"; g.text(u, 14, y + 78, 12.5f, false, SUB, Gfx.LEFT); q = y + 92;
        } else q = y + 53;
        String t = in == 0 ? "No money in yet" : "In " + Data.neat(in) + " \u00b7 " + (in >= spent ? Data.neat(in - spent) + " left over" : Data.neat(spent - in) + " more out than in"); if (in == 0 && !cur) t = "No money in was logged"; if (cur && exp > in) t = in == 0 ? Data.neat(exp) + " still to come in" : "In " + Data.neat(in) + " of " + Data.neat(exp) + " expected"; z = 12.5f; while (g.measure(t, z, false) > W - 28) z -= .25f; g.text(t, 14, q, z, false, SUB, Gfx.LEFT); if (ch == 82) g.text("Want a budget? It's under More", 14, q + 16, 12.5f, false, SUB, Gfx.LEFT);
        y += ch + 4;
        if (hd > 1) {
            Coach.Tip tip = tips().get(0); card(6, y + 1, W - 12, 56, on && row == 1); taps.add(new float[]{6, y + 1, W - 12, 56, 1}); g.text("Coach", W - 14, y + 17, 11.5f, false, SUB, Gfx.RIGHT);
            z = 13.5f; while (z > 11 && g.measure(tip.title, z, true) > W - 68) z -= .25f; g.text(fit(tip.title, W - 68, z, true), 14, y + 17.5f, z, true, INK, Gfx.LEFT);
            List<String> x = wrap(g, tip.text, W - 28, 12.5f); g.text(x.get(0), 14, y + 34, 12.5f, false, SUB, Gfx.LEFT); if (x.size() > 1) g.text(x.size() > 2 ? fit(x.get(1) + " " + x.get(2), W - 28, 12.5f, false) : x.get(1), 14, y + 49, 12.5f, false, SUB, Gfx.LEFT); y += th;
        }
        if (l.isEmpty()) { g.text(cur ? "Nothing here yet this month" : "Nothing logged", W / 2, y + 26, 14, true, INK, Gfx.CENTER); if (cur) g.text("Just type an amount to add it", W / 2, y + 44, 13, false, SUB, Gfx.CENTER); }
        for (int i = 0; i < l.size(); i++) { float yy = y + i * eh; if (yy < H && yy + eh > TOP) entry(l.get(i), yy, eh, on && row == i + hd, i + hd, true); }
        scrollbar(TOP, view, total); g.unclip();
    }
    private void drawAdd() {
        title(income ? "Money in" : "Spending", "Today"); float y = 34; float hw = (W - 20) / 2;
        for (int i = 0; i < 2; i++) { boolean on = income == (i == 1); float x = 8 + i * (hw + 4); if (s.you) { Material.of(g).button(x, y, hw, 26, i == 0 ? "Spending" : "Money in", 13.5f, on); continue; } g.round(x, y, hw, 26, 5, on ? i == 1 ? GREEN : BLUE : WHITE); if (!on) g.outline(x, y, hw, 26, 5, .8f, LINE); g.text(i == 0 ? "Spending" : "Money in", x + hw / 2, y + 18, 13.5f, true, on ? WHITE : SUB, Gfx.CENTER); }
        float mid = 60 + (H - BAR - 60) * .42f; String t = "$" + (typed.isEmpty() ? "0" : typed); float z = 46; while (g.measure(t, z, true) > W - 30) z -= 1;
        g.text(t, W / 2, mid + z * .36f, z, true, typed.isEmpty() ? 0xFFA8A8A8 : INK, Gfx.CENTER);
        g.text("* adds the point, like 12.50", W / 2, mid + 48, 13, false, SUB, Gfx.CENTER);
    }
    private void drawPick() {
        List<Data.Cat> l = s.side(side); title(side ? "Where from?" : "What for?", pickFrom == ADD ? Data.money(amount) : null); int n = l.size() + 1; row = Math.min(row, n - 1);
        float rh = 29, view = H - BAR - TOP; follow(row * rh, rh, view, n * rh); g.clip(0, TOP, W, view);
        for (int i = 0; i < n; i++) { float y = TOP + i * rh - scroll; boolean on = i == row; rowBox(y, rh, on, i); boolean add = i == n - 1;
            if (i < 10 && !add) { g.text("" + (i + 1) % 10, 15, y + rh / 2 + 5, 13, true, on ? WHITE : BLUE, Gfx.CENTER); }
            if (add) g.text("+", 15, y + rh / 2 + 5, 15, true, on ? WHITE : BLUE, Gfx.CENTER);
            String v = add || side || l.get(i).budget == 0 ? "" : left(l.get(i)); float vw = v.isEmpty() ? 0 : g.measure(v, 12, false) + 8; g.text(fit(add ? side ? "New income source" : "New category" : l.get(i).name, W - 40 - vw, 14.5f, false), 28, y + rh / 2 + 5, 14.5f, false, on ? WHITE : INK, Gfx.LEFT); if (vw > 0) g.text(v, W - 10, y + rh / 2 + 4.5f, 12, false, on ? WHITE : SUB, Gfx.RIGHT); }
        scrollbar(TOP, view, n * rh); g.unclip();
    }
    private String left(Data.Cat c) { long v = c.budget - s.sum(s.month(today()), c); return v >= 0 ? Data.about(v) + " left" : Data.about(-v) + " over"; }
    private void drawEdit() {
        boolean scan = edit == null; title(scan ? "Check your receipt" : "Change this", null); Data.Cat c = s.cat(d); float rh = scan ? 31 : 35, y = TOP;
        String[] n = {"Amount", c.income ? "From" : "Category", "Date", scan ? "Store" : "Note"}, v = {typed.isEmpty() ? d.cents == 0 ? "Type it in" : Data.money(d.cents) : "$" + typed, d.cat, dayName(d.day), d.note.isEmpty() ? "None" : d.note}; boolean[] chk = {checkTotal, checkCat, checkDay, checkStore}; boolean any = false;
        for (int i = 0; i < 4; i++) { field(n[i], v[i], y, rh, row == i, i, i == 2, scan && chk[i] ? AMBER : INK); any |= chk[i]; y += rh; }
        if (scan) { field("See the words I read", "", y, rh, row == 4, 4, false, INK); y += rh; }
        String t = scan ? s.has(d.day, d.cents, d.note, null) ? "You may already have this one. There's an entry with the same amount and date." : checkTotal ? "I'm not sure about the amount, so please compare it with your receipt." + (noDate ? " I couldn't find the date either." : "") : noDate ? "I couldn't find a date, so I put today. Left and right change it." : any ? "The amount adds up. Please check what's in orange." : "It all adds up. Have a quick look, then save." : null;
        if (t != null) para(t, y + 4, 13.5f, INK, false);
        else para(row == 0 ? "Type a new amount to change it." : row == 1 ? "OK: choose another" : row == 2 ? "\u2039 \u203a: change the day" : "OK: add a few words", y + 4, 13, SUB, false);
    }
    private void drawName() {
        title(naming == N_NOTE ? edit == null ? "Store" : "Note" : naming == N_RENAME ? "Rename" : side ? "New income source" : "New category", null);
        g.round(FIELD[0], FIELD[1], FIELD[2], FIELD[3], 5, WASH); g.outline(FIELD[0], FIELD[1], FIELD[2], FIELD[3], 5, 2.2f, BLUE);
        para(naming == N_NOTE ? "OK: save" : side ? "Like a job, side work, or child benefit." : naming == N_RENAME ? "Everything logged under it keeps up." : "Like pets, car repairs, or hobbies.", 72, 13, SUB, false);
    }
    private void drawScan() { title("Scan a receipt", null); float ch = cameraHeight(g.height()); g.rect(0, 29, W, ch, 0xFF202020); float y = 29 + ch;
        if (guide.touring()) { g.rect(80, 36, 80, 90, 0xFFFFFFFE); int k = 0xFF202021; g.text("CORNER STORE", 120, 48, 8.5f, true, k, Gfx.CENTER); g.text("2026/12/17 14:32", 120, 58, 7.5f, false, k, Gfx.CENTER); String[][] r = {{"MILK", "6.29"}, {"BREAD", "3.99"}, {"APPLES", "4.10"}, {"TOTAL", "14.38"}}; for (int i = 0; i < 4; i++) { g.text(r[i][0], 86, 74 + i * 12, 8, i == 3, k, Gfx.LEFT); g.text(r[i][1], 154, 74 + i * 12, 8, i == 3, k, Gfx.RIGHT); } } g.text("Lay it flat on something dark", W / 2, y + 17, 13.5f, true, INK, Gfx.CENTER); g.text("Fit in the date and the total", W / 2, y + 33, 12.5f, false, SUB, Gfx.CENTER); }
    private void drawReport() {
        monthTitle(); List<Data.Cat> l = shown(); boolean in = tab == 1; long all = in ? s.income(month) : s.spent(month), before = in ? s.income(month - 1) : s.spent(month - 1); row = Math.min(row, Math.max(0, l.size() - 1));
        float hh = 44, rh = 38, view = H - BAR - TOP, total = hh + l.size() * rh; follow(hh + row * rh, rh, view, total); if (row == 0) scroll = 0; g.clip(0, TOP, W, view); float y = TOP - scroll;
        String m = Data.money(all); g.text(m, 10, y + 23, 21, true, INK, Gfx.LEFT); g.text(in ? "money in" : "spent", 15 + g.measure(m, 21, true), y + 23, 13, false, INK, Gfx.LEFT);
        String t = ""; if (in) { long yr = 0; for (int i = month - month % 12; i <= month; i++) yr += s.income(i); t = s.planned(true) > 0 ? "of " + Data.neat(s.planned(true)) + " expected" : Data.neat(yr) + " so far in " + month / 12; } else if (before > 0) t = month == s.month(today()) ? Data.neat(before) + " in all last month" : all <= before ? Data.neat(before - all) + " less than the month before" : Data.neat(all - before) + " more than the month before"; g.text(fit(t, W - 20, 12.5f, false), 10, y + 38, 12.5f, false, SUB, Gfx.LEFT);
        if (l.isEmpty()) para(in ? "No money in logged this month." : "No spending logged this month.", y + hh + 14, 14, SUB, true);
        long most = 1; for (Data.Cat c : l) if (c.counts) most = Math.max(most, s.sum(month, c));
        for (int i = 0; i < l.size(); i++) {
            Data.Cat c = l.get(i); boolean on = i == row; float yy = y + hh + i * rh; rowBox(yy, rh, on, i); long v = s.sum(month, c); String a = Data.neat(v); float aw = g.measure(a, 14, true); int ink = on ? WHITE : INK, sub = on ? WHITE : SUB;
            g.text(fit(c.name, W - 28 - aw, 14, false), 10, yy + 16, 14, false, ink, Gfx.LEFT); g.text(a, W - 10, yy + 16, 14, true, ink, Gfx.RIGHT);
            if (!c.counts) { g.text("Not counted as spending", 10, yy + 31, 12, false, sub, Gfx.LEFT); continue; }
            boolean bud = c.budget > 0, over = !in && bud && v > c.budget; String r = bud && in ? v < c.budget ? Data.neat(c.budget - v) + " to come" : v == c.budget ? "All in" : Data.neat(v - c.budget) + " extra" : bud ? over ? Data.neat(v - c.budget) + " over" : Data.neat(c.budget - v) + " left" : (all == 0 ? 0 : Math.round(v * 100.0 / all)) + "%"; float mw = W - 104;
            if (on) g.round(9, yy + 22.5f, mw + 2, 9, 4.5f, 0xFFFFFFFE); meter(10, yy + 23.5f, mw, 7, bud ? v / (double) c.budget : v / (double) most, over ? ORANGE : in ? GREEN : 0xFF257DE0); g.text(fit(r, 82, 12, over), W - 10, yy + 31, 12, over, on ? WHITE : over ? AMBER : SUB, Gfx.RIGHT);
        }
        scrollbar(TOP, view, total); g.unclip();
    }
    private void drawMonths() {
        monthTitle(); int now = s.month(today()), last = Math.min(now, month + 2), n = 6; long[] in = new long[n], out = new long[n]; long mx = 1; for (int i = 0; i < n; i++) { in[i] = s.income(last - n + 1 + i); out[i] = s.spent(last - n + 1 + i); mx = Math.max(mx, Math.max(in[i], out[i])); }
        float h = Math.min(190, H - BAR - 28 - 124), y0 = 28 + 24, base = y0 + h, cw = (W - 16) / n; g.dot(14, 40, 4, GREEN); g.text("Money in", 22, 44, 12.5f, false, INK, Gfx.LEFT); g.dot(96, 40, 4, 0xFF257DE0); g.text("Spent", 104, 44, 12.5f, false, INK, Gfx.LEFT);
        for (int i = 0; i < n; i++) { int m = last - n + 1 + i; float x = 8 + i * cw; boolean on = m == month; if (on) g.round(x + 1, y0 - 1, cw - 2, h + 19, 4, WASH); float bw = (cw - 10) / 2; long[] v = {in[i], out[i]}; for (int j = 0; j < 2; j++) { float bh = v[j] / (float) mx * (h - 6); if (v[j] > 0) { bh = Math.max(2, bh); g.round(x + 4 + j * (bw + 2), base - bh, bw, bh, Math.min(3, bh / 2), j == 0 ? GREEN : 0xFF257DE0); if (bh > 6) g.rect(x + 4 + j * (bw + 2), base - 4, bw, 4, j == 0 ? GREEN : 0xFF257DE0); } } g.text(s.monthStart == 1 ? Dates.MON[m % 12] : Dates.md(s.first(m)).replace(" ", "\u200a"), x + cw / 2, base + 14, on ? 11.5f : 11, on, on ? INK : SUB, Gfx.CENTER); }
        g.line(8, base, W - 8, base, .8f, 0xFF9A9A9A); long i1 = s.income(month), o1 = s.spent(month); float y = base + 22; String[] a = {"Money in", "Spent", i1 >= o1 ? "Left over" : "More out than in"}, b = {Data.money(i1), Data.money(o1), Data.money(Math.abs(i1 - o1))};
        for (int i = 0; i < 3; i++) { y += 19; if (i == 2) g.line(8, y - 14, W - 8, y - 14, .8f, LINE); g.text(a[i], 10, y, 14, i == 2, INK, Gfx.LEFT); g.text(b[i], W - 10, y, 14, true, INK, Gfx.RIGHT); }
    }
    private void drawList() {
        List<Data.Entry> l = s.in(month, cat); row = Math.min(row, Math.max(0, l.size() - 1)); title(cat.name, Data.neat(s.sum(month, cat))); if (l.isEmpty()) { para("Nothing logged here this month.", H / 2 - 40, 14, SUB, true); return; }
        float rh = 37, view = H - BAR - TOP; follow(row * rh, rh, view, l.size() * rh); g.clip(0, TOP, W, view); for (int i = 0; i < l.size(); i++) { float y = TOP + i * rh - scroll; if (y < H && y + rh > TOP) entry(l.get(i), y, rh, i == row, i, false); } scrollbar(TOP, view, l.size() * rh); g.unclip();
    }
    private String value(int id) {
        switch (id) {
            case M_REMIND: return s.remind ? "On" : "Off"; case M_TIME: return Reminder.clock(s.remindAt); case M_ALERTS: return s.nudge ? "On" : "Off"; case M_COACH: return s.coach ? "On" : "Off"; case 6: return "" + s.monthStart;
            case M_THEME: return Material.THEMES[Material.theme(s.you, s.dark)]; case M_HUE: return Material.HUES[s.hue]; case M_KEYS: return softOn() ? "On" : "Off"; case M_BAR: return s.bar == 1 ? "Phone's" : "App's";
            case M_YOU: return s.chat.you.isEmpty() ? "Not set" : s.chat.you; case M_NAME: return s.chat.name.isEmpty() ? "Not set" : s.chat.name; default: return "";
        }
    }
    private void drawMore() {
        title("More", null); int[] all = menu(); float rh = 31, view = H - BAR - TOP; follow(row * rh, rh, view, all.length * rh); g.clip(0, TOP, W, view);
        for (int i = 0; i < all.length; i++) { int id = all[i]; field(MENU[id], value(id), TOP + i * rh - scroll, rh, i == row, i, id >= 2 && id <= 7 || id == M_BAR || id == M_HUE, id == M_TIME && !s.remind ? SUB : INK); } scrollbar(TOP, view, all.length * rh); g.unclip();
    }
    private void drawCats() {
        title("Budget", null); List<Data.Cat> l = all(); row = Math.min(row, l.size() - 1); float rh = 30, hd = 22, sum = 37, view = H - BAR - TOP; int k = 1 + s.side(true).size(); float total = l.size() * rh + sum + 2 * hd, top = row * rh + (row >= k ? sum + 2 * hd : row > 0 ? sum + hd : 0); follow(top, row == 0 ? rh + sum : rh, view, total); g.clip(0, TOP, W, view); float y = TOP - scroll;
        long all = s.whole(), exp = s.planned(true), left = exp - all;
        for (int i = 0; i < l.size(); i++) { Data.Cat c = l.get(i); boolean on = i == row;
            if (i == 1) { g.text(s.budget > 0 ? "Your own amount. OK: more" : "Adds itself up from your budgets", 10, y + 15, 12.5f, false, SUB, Gfx.LEFT);
                String t = exp == 0 ? "Add your income to see what's left to plan" : all == 0 ? "You expect " + Data.neat(exp) + ". Now add budgets" : left >= 0 ? Data.neat(left) + " left to plan, from " + Data.neat(exp) : Data.neat(-left) + " more than the " + Data.neat(exp) + " you expect"; float z = 13; while (g.measure(t, z, exp > 0) > W - 20) z -= .25f; g.text(t, 10, y + 31, z, exp > 0, exp == 0 ? SUB : left < 0 ? AMBER : GREEN, Gfx.LEFT); y += sum; }
            if (i == 1 || i == k) { g.rect(0, y, W, hd, 0xFFF0F0F0); g.text(i == 1 ? "Income you expect each month" : "Budget for each month", 10, y + 15.5f, 13, true, SUB, Gfx.LEFT); y += hd; }
            long v = c == null ? all : c.budget; if (y < H && y + rh > TOP) field(c == null ? "Whole month" : c.name, on && !typed.isEmpty() ? "$" + typed : v > 0 ? Data.neat(v) : on && c != null ? "Type it in" : c == null || c.income || c.counts ? "\u2013" : "not spending", y, rh, on, i, false, v > 0 ? INK : SUB); y += rh; }
        scrollbar(TOP, view, total); g.unclip();
    }
    /** Exactly what came off the photo, which helps when a receipt is read wrong. */
    private void drawWords() {
        title("The words I read", null); List<String> l = wrap(g, words.trim(), W - 20, 12.5f); float lh = 16, view = H - BAR - TOP, total = l.size() * lh + 12; scroll = Math.max(0, Math.min(scroll, Math.max(0, total - view))); g.clip(0, TOP, W, view);
        for (int i = 0; i < l.size(); i++) { float y = TOP + 18 + i * lh - scroll; if (y > TOP - 4 && y < H) g.text(l.get(i), 10, y, 12.5f, false, INK, Gfx.LEFT); } scrollbar(TOP, view, total); g.unclip();
    }
    private void drawCat() {
        title(cat.name, cat.income ? "Income" : null); int[] f = fields(); row = Math.min(row, f.length - 1); float y = TOP, rh = 31; int at = s.side(cat.income).indexOf(cat);
        for (int i = 0; i < f.length; i++) { int q = f[i]; String n = q == 0 ? "Name" : q == 1 ? cat.income ? "Expect each month" : "Monthly budget" : q == 2 ? "Counts as spending" : "Number key", v = q == 0 ? cat.name : q == 1 ? !typed.isEmpty() ? "$" + typed : cat.budget > 0 ? Data.neat(cat.budget) : "None" : q == 2 ? cat.counts ? "Yes" : "No" : at < 10 ? "" + (at + 1) % 10 : "None"; field(n, v, y, rh, i == row, i, q > 1, INK); y += rh; }
        int q = f[row]; long u = s.usual(cat, s.month(today()));
        para(q == 0 ? "OK: rename it" : q == 1 && cat.income ? u > 0 ? "You usually get about " + Data.about(u) + " a month here. Type what you expect, after tax." : "Type what you expect in a month, after tax. Paid every two weeks? Two paycheques is a safe amount to plan on." : q == 1 ? u > 0 ? "You usually spend about " + Data.about(u) + " a month here. Type a budget, or 0 for none." : "Type a budget, or 0 for none. Something close to what you spend now is a good place to start." : q == 2 ? "No is for money that just moves, like paying off a card. The things you bought with it are already counted." : "The key that picks it when you add something. Left and right move it up or down the list.", y + 4, 13.5f, SUB, false);
    }
    private void drawDialog() {
        Dialog q = dlg; g.rect(0, 0, W, H, 0x8C000000); float room = H - BAR, m = 8, w = W - 16, in = 12, z = 14, lh = 18; List<String> ls = wrap(g, q.body, w - 2 * in, z); if (52 + ls.size() * lh > room - 8) { z = 12.5f; lh = 15.5f; ls = wrap(g, q.body, w - 2 * in, z); }
        boolean two = q.buttons.length > 1; Material mt = Material.of(g); float more = mt == null ? 0 : 4, h = 40 + more + ls.size() * lh + (two ? 42 : 10), y = Math.max(2, (room - h) / 2), tx = m + in; if (mt != null) tx = mt.sheet(m, y, w, h, q.coach, false); else g.round(m, y, w, h, 7, WHITE);
        if (q.coach && mt == null) { g.round(m, y, w, 29, 7, GREEN); g.rect(m, y + 14, w, 15, GREEN); } float tz = 15.5f; while (tz > 13 && g.measure(q.title, tz, true) > m + w - in - tx) tz -= .25f; g.text(fit(q.title, m + w - in - tx, tz, true), tx, y + (mt == null ? 20 : 23), tz, true, q.coach && mt == null ? WHITE : INK, Gfx.LEFT);
        for (int i = 0; i < ls.size(); i++) g.text(ls.get(i), m + in, y + 47 + more + i * lh, z, false, INK, Gfx.LEFT);
        if (two) for (int i = 0; i < 2; i++) { float bw = (w - 21) / 2, x = m + 8 + i * (bw + 5), by = y + h - 36; boolean on = q.sel == i; taps.add(new float[]{x, by, bw, 28, i}); if (mt != null) { mt.button(x, by, bw, 28, q.buttons[i], 13.5f, on); continue; } g.round(x, by, bw, 28, 5, on ? BLUE : WHITE); if (!on) g.outline(x, by, bw, 28, 5, .8f, 0xFF8A8A8A); g.text(q.buttons[i], x + bw / 2, by + 19, 13.5f, true, on ? WHITE : INK, Gfx.CENTER); }
    }
    private static final Map<String, List<String>> WRAPPED = new LinkedHashMap<String, List<String>>(32, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, List<String>> e) { return size() > 120; } };
    /** Breaks a text into lines. The answer is kept, since the same texts are drawn again and again. Callers don't change it. */
    static List<String> wrap(Gfx g, String t, float w, float z) { String k = w + " " + z + " " + t; List<String> r = WRAPPED.get(k); if (r == null) WRAPPED.put(k, r = broken(g, t, w, z)); return r; }
    private static List<String> broken(Gfx g, String t, float w, float z) {
        List<String> out = new ArrayList<String>();
        for (String para : t.split("\n", -1)) { String line = "";
            for (String word : para.split(" ")) {
                while (g.measure(word, z, false) > w && word.length() > 2) { if (!line.isEmpty()) { out.add(line); line = ""; } int c = word.length(); while (c > 1 && g.measure(word.substring(0, c), z, false) > w) c--; out.add(word.substring(0, c)); word = word.substring(c); }
                String next = line.isEmpty() ? word : line + " " + word; if (g.measure(next, z, false) > w && !line.isEmpty()) { out.add(line); line = word; } else line = next;
            }
            out.add(line); }
        return out;
    }
}
