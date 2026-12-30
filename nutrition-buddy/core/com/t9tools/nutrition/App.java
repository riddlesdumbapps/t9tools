package com.t9tools.nutrition;

import java.util.*;

/** Every screen, driven by D-pad, OK, Back and the number keys. Text goes through the phone's own keyboard. */
final class App implements Guide.Owner {
    static final String VERSION = "4.0";
    static final int UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, OK = 14, BACK = 15, STAR = 16, POUND = 17;
    static final int HOME = 0, FOOD = 1, SEARCH = 2, NAME = 3, SCAN = 4, MORE = 5, GOALS = 6, FAST = 7, PROGRESS = 8, FORM = 9, OWN = 10, LISTS = 11, WAIT = 12, KETO = 13, FITS = 14, SETTINGS = 15, NOTIFY = 16, STAGES = 17, FIND = 18, NEED = 19, HOURS = 20, MEAL = 21, PLATE = 22, CONNECT = 23, CHAT = 24, WATER = 25;
    static final int INK = 0xFF000000, SUB = 0xFF444444, WHITE = 0xFFFFFFFF, LINE = 0xFFC8C8C8, HAIR = 0xFFE7E7E7, TRACK = 0xFFE9E9E9,
            BLUE = 0xFF1B64BE, WASH = 0xFFE8F1FD, GREEN = 0xFF0B7A20, AMBER = 0xFFB34700,
            C_PRO = 0xFF257DE0, C_CARB = 0xFFF47230, C_FAT = 0xFF6A4CE2;
    static final int[] MACRO = {C_PRO, C_CARB, C_FAT};
    static final String[] MACROS = {"Protein", "Carbs", "Fat"};

    final Guide guide = new Guide(this, "Nutrition Buddy"); final SoftKeys soft = new SoftKeys();
    final Host host; Data s;
    int screen = HOME, row, bar = -1, day; float scroll;
    private final List<float[]> taps = new ArrayList<float[]>();

    App(Host h) {
        host = h; String raw = h.load(); s = Data.fromCsv(raw); day = today(); if (raw == null) s.tour = s.you = true; accent = h.accent(); System.arraycopy(s.keys, 0, soft.learned, 0, 3);
        if (s.tour) { if (s.soft == 0) guide.setUp(true); else guide.tour(); }
    }
    int today() { int n = host.now(); return (n - Dates.mod(n, 1440)) / 1440; }
    private int seen = Integer.MIN_VALUE;
    /** After midnight the main screen moves on to the new day, wherever the app was left. A day that was picked by hand stays, unless the app comes back to the main screen. True when it moved. */
    private boolean newDay(boolean back) {
        int t = today(), was = seen; seen = t; if (was == Integer.MIN_VALUE || t == was || day != was && !(back && screen == HOME)) return false;
        day = t; if (screen == HOME) { row = 0; bar = -1; } return true;
    }
    /** Once a minute while the app is open. */
    void clock() { if (!guide.touring()) newDay(false); host.redraw(); }
    /** The log couldn't be read, so the app started from its spare copy. */
    void recovered() { if (guide.on()) return; saved(); if (dlg == null) info("Your log was repaired", "It couldn't be read, so I went back to the last spare copy. Anything you added after that copy was made may be missing."); }
    void resume() { accent = host.accent(); if (guide.touring()) { host.redraw(); return; } newDay(true);
        if (!guide.on()) { touch(); cheer(); weigh(); }
        if (!guide.on() && !s.offered && screen == HOME && dlg == null && !s.log.isEmpty()) { s.offered = true; saved(); box(A_REMIND, "Hear from your buddy?", "I can check in at the times that help most, usually two or three times a day and never more than four. You can change that or turn it off any time.", "No thanks", "Yes please").sel = 1; }
        if (!guide.on() && screen == FAST && dlg == null) look();
        if (!guide.on() && screen == CONNECT && !checking) door();      // it was shut while the app was away
        host.redraw();
    }
    /** A reminder was opened: today's log, unless something is half done. */
    void fromReminder() { if (guide.on() || dlg != null || screen != HOME && screen != MORE && screen != SETTINGS && screen != PROGRESS) return; go(HOME); day = today(); host.redraw(); }
    /** A tap on a fasting or keto notification opens that screen. */
    void fromNote(boolean keto) { if (guide.on() || dlg != null || screen == FOOD || screen == SEARCH || screen == FIND || screen == NEED || screen == NAME || screen == SCAN || screen == MEAL || screen == PLATE || screen == CONNECT || screen == GOALS || screen == FORM || screen == WAIT) return; day = today(); if (keto && s.keto) openKeto(HOME); else if (!keto && s.fasting) openFast(HOME); else go(HOME); host.redraw(); }
    private boolean notes() { return s.level > Plan.OFF; }
    void remindBlocked() { if (!notes()) return; s.level = Plan.OFF; row = 0; saved(); info("Notifications are off", "The phone isn't letting Nutrition Buddy send them. You can allow notifications in the phone's Settings, under Apps, and then set them up again."); host.redraw(); }
    private int logged = -1; int changes;      // goes up each time something may have changed, so that what's worked out from the log is kept until then
    private void saved() { changes++; if (guide.touring()) return; host.save(s.toCsv()); if (logged >= 0 && s.log.size() != logged) replied(); logged = s.log.size(); }
    /** Weigh-In's weights, when that app is on this phone and they're linked. Nothing is copied into this app's own files. */
    private void weigh() {
        if (!s.link) { if (!s.kilos.isEmpty()) { s.kilos.clear(); changes++; } return; } final String[] got = {null};
        host.background(new Runnable() { @Override public void run() { got[0] = host.weights(); } }, new Runnable() { @Override public void run() {
            TreeMap<Integer, Double> m = new TreeMap<Integer, Double>(); if (got[0] != null) { String[] l = got[0].split("\n"); if (s.height == 0 && s.born == 0) s.metric = l[0].equals("kg"); for (int i = 1; i < l.length; i++) try { String[] p = l[i].split(","); double v = Double.parseDouble(p[1]); if (v >= 20 && v <= 400) m.put(Integer.parseInt(p[0]), v); } catch (RuntimeException e) { /* skip it */ } }
            if (guide.touring() || !s.link || m.equals(s.kilos)) return; s.kilos.clear(); s.kilos.putAll(m); changes++; host.redraw(); } });
    }
    /** The coach heard from you: a reply, or something in the log. */
    private void replied() { if (guide.touring()) return; Friend f = Friend.unpack(host.friend()); f.answered(host.now()); host.friend(f.pack()); }
    /** Said goodbye after days without an answer. Only turning the coach on again brings it back, and the notifications with them. */
    boolean gone;
    private void touch() {
        Friend f = Friend.unpack(host.friend()); int now = host.now(); if (!f.box.isEmpty()) { for (Chat.Msg m : f.box) m.who = 0; s.chat.deliver(f); saved(); } f.opened(now); gone = f.off; boolean tell = f.off && !f.told;
        if (tell) { f.told = true; s.coach = false; saved(); } host.friend(f.pack());
        if (tell && dlg == null && screen == HOME) box(A_BACK, "Your buddy is taking a break", "You were away for a while, so it stopped texting. Would you like it back?", "Not now", "Yes please").sel = 1;
    }
    /** A milestone that no message has mentioned yet is there when the app opens. It stays in the chat, too. */
    private void cheer() {
        if (!s.coach || gone || dlg != null || screen != HOME) return; Friend f = Friend.unpack(host.friend()); int now = host.now(), a = f.ketoMile, b = f.fastMile, c = f.ketoRun, e = f.fastRun; String t = Praise.milestone(s, f, now, Dates.mod(now, 1440) >= 1200, false);
        if (t != null || a != f.ketoMile || b != f.fastMile || c != f.ketoRun || e != f.fastRun) host.friend(f.pack()); if (t == null) return; s.chat.open(0); s.chat.says(t, now); saved(); box(A_NONE, Praise.title(f), t, "Thanks!").coach = true;
    }
    private void coachOn() {
        Friend f = Friend.unpack(host.friend()); f.back(host.now()); host.friend(f.pack()); boolean bell = gone; gone = false;
        s.coach = true; saved(); if (bell) host.remind(notes());
    }
    /** From the Fasting and Keto screens: the same chat as everywhere. Turns the coach on first if it's off. */
    private void askCoach() { boolean was = gone, off = !s.coach; if (off) coachOn(); openChat(0, null, 0, screen); if (off && was) { welcome(); s.chat.meet(host.now()); } }
    private void go(int scr) { screen = scr; row = 0; bar = -1; scroll = 0; typed = ""; }
    boolean editing() { return !guide.on() && (screen == SEARCH || screen == NAME || screen == FIND); }
    /** The camera is on, for a barcode or for a meal. */
    boolean scanning() { return (screen == SCAN || screen == MEAL) && !guide.on(); }

    // ---------------------------------------------------------------- dialogs
    static final int A_NONE = 0, A_DEL = 1, A_MISSING = 2, A_FASTON = 3, A_RESTORE = 4, A_OWN = 5, A_REFRESH = 6, A_LONG = 7, A_KETO = 8, A_CARBS = 9, A_ABOUT = 10, A_REMIND = 11, A_WATER = 12, A_HOURS = 14, A_MEALOK = 15, A_KEY = 16, A_READY = 17, A_ITEM = 18, A_DROP = 19, A_AGAIN = 20, A_RETAKE = 21, A_PLATE = 22, A_HELP = 23, A_FORGET = 24, A_BACK = 25;
    static final class Dialog { String title, body; String[] buttons; int sel, act; boolean care, coach; }
    Dialog dlg; private Data incoming; private int which;
    private Dialog box(int act, String t, String b, String... btn) { dlg = new Dialog(); dlg.act = act; dlg.title = t; dlg.body = b; dlg.buttons = btn; return dlg; }
    private void info(String t, String b) { box(A_NONE, t, b, "OK"); }
    private void dialogKey(int k) {
        Dialog d = dlg;
        if (k >= SOFT) { int i = k - SOFT, n = d.buttons.length; if (n == 1 && i != 1) return; if (n == 2 && i != 1) d.sel = i / 2; if (n > 2) d.sel = i; k = OK; }
        if (k == LEFT || k == UP) d.sel = Math.max(0, d.sel - 1);
        else if (k == RIGHT || k == DOWN) d.sel = Math.min(d.buttons.length - 1, d.sel + 1);
        else if (k == BACK) { dlg = null; if (d.act == A_DROP) drop(); else if (d.act == A_AGAIN) photo = null; }
        else if (k == OK) {
            dlg = null; boolean yes = d.sel == 1;
            if (d.act == A_WATER) { if (yes) { s.water = true; drink(); } }
            else if (d.act == A_REMIND) { if (yes) { noteBack = SETTINGS; go(NOTIFY); s.level = Plan.NORMAL; noted(); } }
            else if (d.act == A_MEALOK) { if (yes) { s.mealOk = true; saved(); openMeal(); } }
            else if (d.act == A_KEY) { if (yes) connect(HOME); }
            else if (d.act == A_READY || d.act == A_RETAKE) { if (yes) openMeal(); }
            else if (d.act == A_AGAIN) { if (yes) study(photo); else photo = null; }
            else if (d.act == A_ITEM) { if (d.sel == 0) { plate.remove(row); } else if (d.sel == 1) openSwap(row); }
            else if (d.act == A_DROP) { if (yes) drop(); }
            else if (d.act == A_PLATE) { if (yes) logPlate(); }
            else if (d.act == A_HELP) { if (yes) pasteKey(); }
            else if (d.act == A_FORGET) { if (d.sel == 1) { host.setKey(""); info("Key removed", "Meal photos are off until you connect again. Everything else works as before."); } else if (d.sel == 2) connect(SETTINGS); }
            else if (d.act == A_DEL && yes) { s.log.remove(edit); saved(); go(HOME); }
            else if (d.act == A_MISSING) { if (yes) openForm(scanCode); else openScan(); }
            else if (d.act == A_BACK) { if (yes) { coachOn(); openChat(0, null, 0, HOME); welcome(); } }
            else if (d.act == A_LONG && yes) { s.hours(longStart, longLen); saved(); host.remind(notes()); }
            else if (d.act == A_HOURS) { if (yes) go(HOURS); }
            else if (d.act == A_KETO && yes) { ketoOn(); learns(Coach.KETO); saved(); if (notes()) host.remind(true); info("Keto mode is on", "Your limit is " + s.ketoLimit + " g of net carbs a day. Your macro goals now suit keto, and they'll go back when you turn it off." + (s.coach ? " Nutrition Buddy will help with it too." : "")); }
            else if (d.act == A_CARBS && yes) logNow();
            else if (d.act == A_FASTON && yes) { s.fasting = s.hoursSet = true; learns(Coach.FASTING); saved(); if (notes()) host.remind(true); go(HOURS); }
            else if (d.act == A_RESTORE && yes) {
                int c = 0; Map<String, Integer> have = new HashMap<String, Integer>(); for (Data.Entry e : s.log) { String x = e.at + "|" + e.name; Integer n = have.get(x); have.put(x, n == null ? 1 : n + 1); }      // the same food twice in one minute counts as two
                for (Data.Entry e : incoming.log) { String x = e.at + "|" + e.name; Integer n = have.get(x); if (n != null && n > 0) have.put(x, n - 1); else { s.add(e); c++; } }
                Set<String> mine = new HashSet<String>(); for (Food f : s.own) mine.add(f.title() + "|" + Math.round(f.kcal));
                for (Food f : incoming.own) if (f.code == 0 ? mine.add(f.title() + "|" + Math.round(f.kcal)) : s.ownByCode(f.code) == null) s.own.add(f);
                boolean goals = incoming.goals; if (goals) { s.kcal = incoming.kcal; s.protein = incoming.protein; s.carbs = incoming.carbs; s.fat = incoming.fat; s.fastStart = incoming.fastStart; s.fastEnd = incoming.fastEnd; s.hoursSet = incoming.hoursSet; s.keto = incoming.keto; s.ketoLimit = incoming.ketoLimit; s.ketoFrom = incoming.ketoFrom; s.oldProtein = incoming.oldProtein; s.oldFat = incoming.oldFat; s.fasting |= incoming.fasting; }
                for (Map.Entry<Integer, Integer> e : incoming.drunk.entrySet()) s.drunk.put(e.getKey(), Math.max(s.water(e.getKey()), e.getValue())); if (incoming.water) { s.water = true; s.glasses = incoming.glasses; } if (incoming.aim > 0 && s.aim == 0) { s.aim = incoming.aim; s.aimFrom = incoming.aimFrom; s.aimNeed = incoming.aimNeed; }
                if (s.born == 0 && s.height == 0) { s.sex = incoming.sex; s.born = incoming.born; s.height = incoming.height; s.active = incoming.active; s.want = incoming.want; if (s.kg == 0) s.kg = incoming.kg; if (incoming.height > 0) s.metric = incoming.metric; }
                incoming = null; saved(); info("Restored", c + (c == 1 ? " food was" : " foods were") + " added to your log" + (goals ? ", and your goals are back." : ". Your goals stay as they were."));
            } else if (d.act == A_OWN) { Food f = s.own.get(row); if (d.sel == 0) { int r = row; openFood(f, null); backTo = OWN; backRow = r; } else if (yes) { s.own.remove(row); row = Math.max(0, row - 1); saved(); } }
            else if (d.act == A_REFRESH && yes) { wait("Getting the latest food list"); host.refresh(which); }
        }
    }

    // ---------------------------------------------------------------- numbers
    static String type(String t, int k, int maxInt) {
        int p = t.indexOf('.');
        if (p >= 0) return t.length() - p > 2 ? t : t + k;
        if (t.equals("0")) t = "";
        return Integer.parseInt(t + k) > maxInt ? t : t + k;
    }
    static String back(String t) { return t.isEmpty() ? t : t.substring(0, t.length() - 1); }
    static double val(String t) { try { return Double.parseDouble(t); } catch (NumberFormatException e) { return Double.NaN; } }

    // ---------------------------------------------------------------- keys
    void key(int k) {
        if (!guide.touring() && newDay(false) && screen == HOME && dlg == null && k != BACK) { host.redraw(); return; }      // what was picked a moment ago isn't on screen any more
        if (guide.on()) guide.key(k);
        else if (dlg != null) dialogKey(k);
        else if (k >= SOFT) softPress(k - SOFT);
        else switch (screen) {
            case HOME: homeKey(k); break;
            case FOOD: foodKey(k); break;
            case SEARCH: case NAME: case FIND: editKey(k); break;
            case SCAN: scanKey(k); break;
            case MEAL: mealKey(k); break;
            case PLATE: plateKey(k); break;
            case CONNECT: connectKey(k); break;
            case MORE: moreKey(k); break;
            case SETTINGS: settingsKey(k); break;
            case NOTIFY: notifyKey(k); break;
            case STAGES: stagesKey(k); break;
            case HOURS: hoursKey(k); break;
            case WATER: waterKey(k); break;
            case NEED: needKey(k); break;
            case GOALS: goalKey(k); break;
            case FAST: fastKey(k); break;
            case PROGRESS: progress.key(k); break;
            case KETO: ketoKey(k); break;
            case FITS: if (k == BACK) { go(KETO); } else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(Math.max(0, fits.size() - 1), row + 1); else if (k == OK && !fits.isEmpty()) { int r = row; openFood(fits.get(r), null); backTo = FITS; backRow = r; } break;
            case FORM: formKey(k); break;
            case OWN: if (k == BACK) go(MORE); else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(Math.max(0, s.own.size() - 1), row + 1); else if (k == OK && !s.own.isEmpty()) box(A_OWN, s.own.get(row).title(), Data.big(s.own.get(row).kcal * (s.own.get(row).grams.isEmpty() ? 1 : s.own.get(row).grams.get(0) / 100)) + " calories a serving", "Log it", "Delete"); break;
            case LISTS: listsKey(k); break;
            case CHAT: chatKey(k); break;
            default: if (k == BACK) { waiting = null; stopLooking(); go(waitBack); }
        }
        host.redraw();
    }
    void tap(float x, float y) {
        if (guide.on()) { guide.tap(x, y); host.redraw(); return; }
        for (int i = taps.size() - 1; i >= 0; i--) {
            float[] t = taps.get(i); if (x < t[0] || y < t[1] || x > t[0] + t[2] || y > t[1] + t[3]) continue;
            int c = (int) t[4]; if (c >= 2000) { key(SOFT + c - 2000); return; }
            if (dlg != null) dlg.sel = c; else if (screen == CHAT) s.chat.row = c; else if (screen == PROGRESS) { key(c + 1); return; } else if (c >= 1000) bar = c - 1000; else if (editing()) pick = c; else { bar = -1; row = c; }
            key(OK); return;
        }
    }
    // Kept apart on purpose: sharing one "came from" let the fasting screen send Back to itself.
    private int fastFrom = HOME, ketoFrom = HOME, weekFrom = HOME;
    final Progress progress = new Progress(this); private boolean fromDay;      // a day opened from My progress: Back returns there
    private void openProgress(int f, int page) { weekFrom = f; if (f == CHAT && chatFrom == PROGRESS) chatFrom = HOME; go(PROGRESS); progress.open(page); }
    void leaveProgress() { int f = weekFrom; day = today(); go(f); row = f == FAST ? 3 : f == KETO ? 2 : f == MORE ? menuAt(3) : 0; }
    void openDay(int d) { day = d; fromDay = true; go(HOME); }
    private int head() { return 2 + (s.keto ? 1 : 0) + (s.water ? 1 : 0); }
    /** One more glass, on the day that's on screen. */
    private void drink() { s.drink(day, 1); saved(); }

    // home: row 0 day totals, row 1 fasting, then the log
    private void homeKey(int k) {
        List<Data.Entry> l = s.on(day); int n = l.size() + head();
        if (k == STAR) { openScan(); return; }
        if (k == POUND) { openSearch(); return; }
        if (k == 9) { if (s.water) { drink(); row = head() - 1; bar = -1; } else box(A_WATER, "Count your water too?", "Each press of 9 on the main screen adds a glass. Your buddy keeps an eye on it, and My progress shows how it's going.", "No thanks", "Yes please").sel = 1; return; }
        if (k == 0) { if (s.coach && !gone) openChat(0, null, 0, HOME); else box(A_BACK, "Your buddy is turned off", "Would you like it back? It can answer questions about your food, and it sends the friendly reminders.", "Not now", "Yes please").sel = 1; return; }
        if (bar >= 0) {
            if (k == LEFT) bar = Math.max(0, bar - 1); else if (k == RIGHT) bar = Math.min(2, bar + 1); else if (k == UP || k == BACK) bar = -1;
            else if (k == OK) { if (bar == 0) openScan(); else if (bar == 1) openSearch(); else go(MORE); }
            return;
        }
        if (k == LEFT) { day--; row = Math.min(row, head() - 1); }
        else if (k == RIGHT) { if (day < today()) { day++; row = Math.min(row, head() - 1); } }
        else if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) { if (row < n - 1) row++; else bar = 0; }
        else if (k == BACK) { if (fromDay) { fromDay = false; day = today(); screen = PROGRESS; } else if (day != today()) { day = today(); row = 0; } else host.exit(); }
        else if (k == OK) {
            if (row == 0) { fromDay = false; openProgress(HOME, Progress.OVER); }
            else if (row == 1) openFast(HOME);
            else if (s.keto && row == 2) openKeto(HOME);
            else if (s.water && row == head() - 1) { waterBack = HOME; go(WATER); }
            else openFood(l.get(row - head()).food(), l.get(row - head()));
        }
    }

    // ---------------------------------------------------------------- one food: how much, which meal, when
    Food food; Data.Entry edit; String typed = ""; int unit, meal, at; private List<String> units; private List<Float> unitG; private double kept;
    private boolean loose(Food f) { return f.own && f.portion.size() > 0 && f.portion.get(0).equals("1 serving*"); }
    void openFood(Food f, Data.Entry e) {
        food = f; edit = e; backTo = HOME; int now = host.now();
        units = new ArrayList<String>(); unitG = new ArrayList<Float>();
        for (int i = 0; i < f.portion.size(); i++) { units.add(neat(f.portion.get(i))); unitG.add(f.grams.get(i)); }
        if (!loose(f)) { units.add(f.ml ? "ml" : "g"); unitG.add(1f); }
        unit = 0; kept = units.size() == 1 && !loose(f) ? 100 : 1;
        at = day == today() ? now : day * 1440 + 720;
        meal = mealAt(at);
        go(FOOD);
        if (e != null) {
            at = e.at; meal = e.meal; kept = e.count;
            if (e.unit.equals("g") || e.unit.equals("ml")) unit = units.size() - 1;
        }
    }
    static int mealAt(int at) { int m = Dates.mod(at, 1440); return m >= 240 && m < 660 ? 0 : m >= 660 && m < 900 ? 1 : m >= 1020 && m < 1260 ? 2 : 3; }
    private static final Map<String, String> NEAT = recent(200);
    /** The size on the label in plain words. Kept, because lists ask for the same ones each time they're drawn. */
    static String neat(String p) { String r = NEAT.get(p); if (r == null) NEAT.put(p, r = tidy(p)); return r; }
    /** Remembers this many answers and lets go of the one that's gone unused the longest. */
    private static <T> Map<String, T> recent(final int most) { return new LinkedHashMap<String, T>(32, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, T> e) { return size() > most; } }; }
    private static String tidy(String p) {
        p = p.replace("*", "").replace(" (NFS)", "").replace(", NFS", "").replace(" ONZ", " oz").replace(" OZA", " fl oz").replace(" GRM", " g").replace(" MLT", " ml").replaceAll("^1\\.0+ ", "1 ").replaceAll("\\.0+ ?(g|ml)\\)", " $1)");
        String[][] fr = {{"0\\.66?7?", "2/3"}, {"0\\.33?3?", "1/3"}, {"0\\.750?", "3/4"}, {"0\\.50?0?", "1/2"}, {"0\\.250?", "1/4"}, {"0\\.1250?", "1/8"}};
        for (String[] x : fr) p = p.replaceAll("^" + x[0] + " ", x[1] + " ");
        return p;
    }
    double count() { return typed.isEmpty() ? kept : Double.isNaN(val(typed)) ? 0 : val(typed); }
    private void foodKey(int k) {
        if (k <= 9) { row = 0; typed = type(typed, k, 5000); return; }
        if (k == STAR) { row = 0; if (typed.indexOf('.') < 0) typed = (typed.isEmpty() ? "0" : typed) + "."; return; }
        if (k == BACK) { if (!typed.isEmpty()) typed = back(typed); else { int b = backTo; go(b); if (b != HOME) row = backRow; backTo = HOME; } return; }
        if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) row = Math.min(3, row + 1);
        else if (k == LEFT || k == RIGHT) {
            int d = k == LEFT ? -1 : 1;
            if (row == 0) { double c = count(), st = unitG.get(unit) == 1f ? 10 : 0.5; c = Math.max(st, Math.round((c + d * st) / st) * st); typed = ""; kept = c; }
            else if (row == 1) {
                int u = Dates.mod(unit + d, units.size()); double g = count() * unitG.get(unit);
                unit = u; typed = ""; kept = unitG.get(u) == 1f ? Math.max(1, Math.round(g)) : 1;
            } else if (row == 2) meal = Dates.mod(meal + d, 4);
            else { int t = at + d * 15; if (t <= host.now() && t >= at - 1440 && (t - Dates.mod(t, 1440)) / 1440 == (at - Dates.mod(at, 1440)) / 1440) { at = t; if (edit == null) meal = mealAt(at); } else if (d > 0 && at < host.now() && host.now() - at < 15) at = host.now(); }
        }
        else if (k == POUND && edit != null) box(A_DEL, "Remove this?", food.title(), "Keep", "Remove");
        else if (k == OK) logIt();
    }
    private int backTo = HOME, backRow;      // Back returns to the list the food came from
    private void logIt() {
        double c = count(); if (!(c > 0)) { info("How much?", "Type an amount above zero."); return; }
        if (s.keto) {
            double item = itemNet(), had = netWithout(), all = had + item;
            if (all > s.ketoLimit + .05 && item >= (had > s.ketoLimit ? 5 : 1)) {
                String p = Keto.part(s.ketoLimit - had, item);
                box(A_CARBS, had > s.ketoLimit ? "Already over today" : "This may break ketosis", "This has " + Keto.g(item) + " of net carbs. It would bring " + (atDay() == today() ? "today" : "that day") + " to " + Keto.g(all)
                    + (had > s.ketoLimit ? "." : ", over your " + s.ketoLimit + " g limit, and would likely take you out of ketosis.") + (p == null ? "" : " About " + p + " of it would still fit."), "Go back", "Log anyway").care = true;
                return;
            }
        }
        logNow();
    }
    private int atDay() { return (at - Dates.mod(at, 1440)) / 1440; }
    private double itemNet() { return Keto.net(food.carbs, food.fiber) * count() * unitG.get(unit) / 100; }
    /** That day's net carbs, leaving out the entry being changed. */
    private double netWithout() { double n = s.net(atDay()); if (edit != null && edit.day() == atDay()) n -= edit.net(); return Math.max(0, n); }
    private Data.Entry entry(Food f, double c, String u, double g) {
        Data.Entry e = new Data.Entry(); double m = g / 100;
        e.at = at; e.meal = meal; e.code = f.code; e.name = f.title(); e.unit = u; e.ml = f.ml; e.count = c; e.grams = g;
        e.kcal = f.kcal * m; e.protein = f.protein * m; e.carbs = f.carbs * m; e.fat = f.fat * m; e.fiber = f.fiber * m; e.sugar = f.sugar * m; e.sodium = f.sodium * m; return e;
    }
    private void logNow() {
        double c = count(), was = netWithout();
        Data.Entry e = entry(food, c, units.get(unit), c * unitG.get(unit));
        if (edit != null) s.log.remove(edit);
        String[] w = Window.food(s, at);   // worked out before this food is added, so a fast is only celebrated once
        s.add(e); saved();
        boolean fresh = edit == null; day = e.day(); go(HOME); backTo = HOME; row = head() + s.on(day).indexOf(e);
        if (fresh) cheer(was, e.kcal, w);
    }
    /** A kind word after logging, when there's something to say. */
    private void cheer(double was, double kcal, String[] w) {
        if (s.keto && s.coach && day == today() && was <= s.ketoLimit && s.net(day) > s.ketoLimit + .05) { box(A_NONE, "Logged, and that's okay", "One treat doesn't undo your progress. Enjoy it, and go low-carb at your next meal.", "OK").coach = true; return; }
        if (s.fasting && s.coach && kcal >= 10 && host.now() - at < 180 && w != null) box(A_NONE, w[0], w[1], "OK").coach = true;
    }

    // ---------------------------------------------------------------- scanning
    long scanCode;
    private void openScan() { go(SCAN); host.openCamera(); }
    private void scanKey(int k) {
        if (k <= 9) { if (typed.length() < 14) typed += k; }
        else if (k == BACK) { if (!typed.isEmpty()) typed = back(typed); else { host.closeCamera(); go(HOME); } }
        else if (k == POUND) host.light();
        else if (k == OK && typed.length() >= 6) scanned(Long.parseLong(typed));
        else if (k == OK && typed.isEmpty()) openMeal();
    }
    /** A barcode from the camera or typed in. */
    void scanned(long code) {
        if (screen != SCAN || !scanning() || dlg != null) return;
        host.closeCamera(); scanCode = code;
        Food f = find(code);
        if (f != null) openFood(f, null);
        else if (s.online) { wait("Looking it up online"); waitBack = HOME; host.lookUp(code); }
        else missing("It isn't in the offline list.");
        host.redraw();
    }
    /** The camera can't be used; typing the number still works. */
    void noCamera(String why) { if (scanning()) { info("No camera", why + (screen == MEAL ? " You can still press * to choose a saved photo." : " You can still type the number under the barcode.")); host.redraw(); } }
    Food find(long code) {
        Food f = s.ownByCode(code); if (f != null) return f;
        Pack[] p = host.packs();
        for (int i = 0; i < p.length; i++) if (p[i] != null) { int k = p[i].find(code); if (k >= 0) { f = p[i].get(k); f.american = i > 0; return f; } }
        long a = expand(code); return a != code ? find(a) : null;
    }
    /** Short UPC-E codes (small packages) to the full number the lists use. */
    static long expand(long c) {
        if (c < 1000000 || c > 19999999) return c;
        String t = String.format(Locale.US, "%08d", c); char m = t.charAt(6); String b;
        if (m <= '2') b = t.substring(1, 3) + m + "0000" + t.substring(3, 6);
        else if (m == '3') b = t.substring(1, 4) + "00000" + t.substring(4, 6);
        else if (m == '4') b = t.substring(1, 5) + "00000" + t.substring(5, 6);
        else b = t.substring(1, 6) + "0000" + m;
        return Long.parseLong(t.charAt(0) + b + t.charAt(7));
    }
    private void missing(String why) { go(HOME); box(A_MISSING, "I don't know this one", why + " You can add it from the label in a minute, and it will scan next time.", "Scan again", "Add it"); }
    void lookedUp(long code, Food f, boolean connected) {
        if (screen != WAIT || looksAt != null || code != scanCode) return;
        if (f == null) missing(connected ? "It isn't in the offline list or online." : "It isn't in the offline list, and I couldn't get online.");
        else { f.own = true; f.code = code; s.own.add(f); saved(); go(HOME); openFood(f, null); }
        host.redraw();
    }
    String waiting; private int waitBack = HOME;
    private void wait(String t) { waitBack = screen; go(WAIT); waiting = t; }
    void progress(String t) { if (screen == WAIT && looksAt == null) { waiting = t; host.redraw(); } }
    void refreshed(String title, String body) { if (screen == WAIT && looksAt == null) go(LISTS); if (screen != LISTS && screen != MORE && screen != HOME || dlg != null) return; info(title, body); host.redraw(); }

    // ---------------------------------------------------------------- a photo of a meal
    final List<Meal.Item> plate = new ArrayList<Meal.Item>(); private byte[] photo; private Meal looksAt;      // the photo is only kept while it's being looked at
    private void openMeal() {
        host.closeCamera(); go(HOME);
        if (!s.mealOk) box(A_MEALOK, "Your photo goes to Google", "Google's Gemini looks at it and guesses the foods and amounts. You check them before anything is logged. On its free plan, Google may keep photos to improve its products, and people may see them. Keep faces and papers out.", "Not now", "That's okay");
        else if (host.key().isEmpty()) box(A_KEY, "A free key is needed", "Gemini needs a key from Google. It's free, and if you made one for Sidekick, the same one works. You'll need a tablet or computer for about five minutes.", "Later", "Set it up").sel = 1;
        else { go(MEAL); host.openCamera(); }
    }
    private void mealKey(int k) {
        if (k == BACK) openScan(); else if (k == POUND) host.light(); else if (k == STAR) host.pickPhoto(); else if (k == OK) host.snap();
    }
    /** A photo came in, from the camera or a saved one. Null when it couldn't be read. */
    void photo(byte[] jpeg) {
        if (screen != MEAL || dlg != null) return;
        host.closeCamera(); go(HOME);
        if (jpeg == null) box(A_RETAKE, "I couldn't open that photo", "It may be a kind of picture I don't know. You can take a new one instead.", "Not now", "New photo").sel = 1; else study(jpeg);
        host.redraw();
    }
    private void stopLooking() { if (looksAt != null) looksAt.stop = true; looksAt = null; photo = null; }
    /** Waiting for Gemini, so the screen should stay on: a sleeping phone can cut the connection. */
    boolean looking() { return looksAt != null && screen == WAIT; }
    private void study(final byte[] jpeg) {
        wait("Looking at your meal"); waitBack = HOME; photo = jpeg; final Meal m = looksAt = new Meal(host.net(), host.key()); final Meal.Result[] got = {null};
        host.online(new Runnable() { @Override public void run() { got[0] = m.look(jpeg, host.packs(), new Meal.Say() { @Override public void now(final String w) { host.ui(new Runnable() { @Override public void run() { if (looksAt == m && screen == WAIT) { waiting = w; host.redraw(); } } }); } }); } }, new Runnable() { @Override public void run() { if (looksAt == m && screen == WAIT) { looksAt = null; studied(got[0]); host.redraw(); } } });
    }
    private void studied(Meal.Result r) {
        go(HOME);
        if (r == null || !r.error.isEmpty()) {
            if (r != null && r.badKey) { photo = null; box(A_KEY, "Your key didn't work", r.error, "Not now", "Connect").sel = 1; }
            else box(A_AGAIN, "That didn't work", (r == null ? "Something went wrong while I looked at the photo." : r.error) + " Nothing was logged.", "Not now", "Try again").sel = 1;
            return;
        }
        photo = null;
        if (r.items.isEmpty()) { box(A_RETAKE, "I couldn't see any food", "Try again with the whole plate in view, from a bit above and with some light on it.", "Not now", "New photo").sel = 1; return; }
        serve(r.items);
    }
    private void serve(List<Meal.Item> l) { plate.clear(); plate.addAll(l); edit = null; at = day == today() ? host.now() : day * 1440 + 720; meal = mealAt(at); go(PLATE); }
    private void drop() { plate.clear(); go(HOME); }
    /** What the row being typed on would weigh. */
    private double weight(int i) { double v = i == row && screen == PLATE && !typed.isEmpty() ? val(typed) * (loose(plate.get(i).food) ? 100 : 1) : 0; return v > 0 ? v : plate.get(i).grams; }
    /** calories, protein, carbs, fat and net carbs of the whole plate. */
    double[] plateSum() { double[] t = new double[5]; for (int i = 0; i < plate.size(); i++) { Food f = plate.get(i).food; double m = weight(i) / 100; t[0] += f.kcal * m; t[1] += f.protein * m; t[2] += f.carbs * m; t[3] += f.fat * m; t[4] += Keto.net(f.carbs, f.fiber) * m; } return t; }
    private void typedWeight() { if (!typed.isEmpty() && row < plate.size()) { plate.get(row).grams = weight(row); plate.get(row).unsure = false; } typed = ""; }
    private String weighs(int i) { double g = weight(i); return loose(plate.get(i).food) ? Data.num(g / 100) + (g == 100 ? " serving" : " servings") : Data.num(g) + (plate.get(i).food.ml ? " ml" : " g"); }
    private void plateKey(int k) {
        int n = plate.size(); boolean on = row < n;
        if (k <= 9) { if (on) typed = type(typed, k, 3000); return; }
        if (k == BACK) { if (!typed.isEmpty()) typed = back(typed); else if (n == 0) drop(); else box(A_DROP, "Leave without adding?", "These foods aren't in your log yet.", "Keep looking", "Leave"); return; }
        if (k == OK && !typed.isEmpty()) { typedWeight(); return; }
        typedWeight();
        if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(n + 2, row + 1);
        else if (k == POUND || k == OK && row == n + 2) addPlate();
        else if (k == LEFT || k == RIGHT) {
            int d = k == LEFT ? -1 : 1; if (on) { Meal.Item x = plate.get(row); x.grams = loose(x.food) ? Math.max(50, Math.min(3000, x.grams + d * 50)) : Meal.nudge(x.grams, d); x.unsure = false; } else if (row == n + 1) meal = Dates.mod(meal + d, 4);
        } else if (k == OK) {
            if (on) box(A_ITEM, plate.get(row).food.title(), "Not quite right? You can remove it or swap it for another food. Left, right and the number keys change how much there is.", "Remove", "Swap", "Go back").sel = 1;
            else if (row == n) openSwap(n); else meal = Dates.mod(meal + 1, 4);
        }
    }
    private void swapped(Food f) {
        int i = swap; swap = -1; boolean more = i >= plate.size(); Meal.Item x = more ? new Meal.Item() : plate.get(i); boolean was = !more && loose(x.food);
        x.food = f; x.unsure = false; if (more || was || loose(f)) x.grams = f.grams.isEmpty() ? 100 : f.grams.get(0); if (more) plate.add(x); go(PLATE); row = plate.indexOf(x);
    }
    private void addPlate() {
        if (plate.isEmpty()) { info("Nothing to add yet", "Add a food first, or press Back to leave."); return; }
        if (s.keto) {
            double item = plateSum()[4], had = s.net(atDay()), all = had + item;
            if (all > s.ketoLimit + .05 && item >= (had > s.ketoLimit ? 5 : 1)) {
                box(A_PLATE, had > s.ketoLimit ? "Already over today" : "This may break ketosis", "This meal has about " + Keto.g(item) + " of net carbs. It would bring " + (atDay() == today() ? "today" : "that day") + " to " + Keto.g(all) + (had > s.ketoLimit ? "." : ", over your " + s.ketoLimit + " g limit, and would likely take you out of ketosis."), "Go back", "Log anyway").care = true; return;
            }
        }
        logPlate();
    }
    private void logPlate() {
        double was = s.net(atDay()), kcal = plateSum()[0]; String[] w = Window.food(s, at); Data.Entry first = null;
        for (Meal.Item x : plate) { boolean l = loose(x.food); Data.Entry e = entry(x.food, l ? x.grams / 100 : x.grams, l ? "1 serving" : x.food.ml ? "ml" : "g", x.grams); s.add(e); if (first == null) first = e; }
        saved(); plate.clear(); day = first.day(); go(HOME); row = head() + s.on(day).indexOf(first); cheer(was, kcal, w);
    }
    private void drawMeal() {
        title("Photo of your meal", null); float ch = cameraHeight(g.height()); g.rect(0, 29, W, ch, 0xFF202020); float y = 29 + ch;
        g.text("Fit in the whole plate, a fork beside it", W / 2, y + 18, 13, false, INK, Gfx.CENTER); g.text("* chooses a saved photo", W / 2, y + 35, 12.5f, false, SUB, Gfx.CENTER); footer("OK: take it \u00b7 #: light \u00b7 Back: barcodes");
    }
    private void drawPlate() {
        int n = plate.size(); double[] t = plateSum(); title("Is this right?", n == 0 ? null : n == 1 ? "1 food" : n + " foods"); float y0 = 28.5f, view = H - 20 - y0, eh = 37, rh = 31;
        List<String> tip = wrap(g, "A rough guess from your photo. Amounts can be off by a third or more, so change what looks wrong.", W - 20, 12.5f); float topH = 56 + tip.size() * 16 + 6, total = topH + n * eh + 3 * rh;
        float top = row < n ? topH + row * eh : topH + n * eh + (row - n) * rh; follow(top, row < n ? eh : rh, view, total); if (row == 0 && topH + eh <= view) scroll = 0;
        g.clip(0, y0, W, view); float y = y0 - scroll; String k = Data.big(t[0]); float kw = g.measure(k, 26, true), lw = g.measure("calories", 14, false), x0 = (W - kw - lw - 6) / 2;
        g.text(k, x0, y + 28, 26, true, INK, Gfx.LEFT); g.text("calories", x0 + kw + 6, y + 28, 14, false, INK, Gfx.LEFT); double[] q = {t[1], s.keto ? t[4] : t[2], t[3]}; float cw = W / 3;
        for (int i = 0; i < 3; i++) { String v = (i == 1 && s.keto ? "Net" : MACROS[i]) + " " + Math.round(q[i]) + "g"; float z = 12.5f; while (g.measure(v, z, false) > cw - 13) z -= .25f; float tw = g.measure(v, z, false), x = cw * i + (cw - tw - 9) / 2; g.dot(x + 3, y + 43, 3, MACRO[i]); g.text(v, x + 9, y + 47, z, false, INK, Gfx.LEFT); }
        float ty = y + 52; for (String l : tip) { ty += 16; g.text(l, 10, ty, 12.5f, false, SUB, Gfx.LEFT); } y += topH; g.line(8, y, W - 8, y, .5f, HAIR);
        for (int i = 0; i < n; i++, y += eh) {
            boolean on = i == row; Meal.Item x = plate.get(i); rowBox(y, eh, on, i); g.text(fit(x.food.title(), W - 64, 14, false), 10, y + 16, 14, false, on ? WHITE : INK, Gfx.LEFT); g.text(Data.big(x.food.kcal * weight(i) / 100), W - 10, y + 16, 14, true, on ? WHITE : INK, Gfx.RIGHT);
            String a = on && !typed.isEmpty() ? typed + (loose(x.food) ? " servings" : x.food.ml ? " ml" : " g") : weighs(i); g.text(on ? "\u2039 " + a + " \u203a" : a, 10, y + 31, 12.5f, on, on ? WHITE : SUB, Gfx.LEFT); if (x.unsure) g.text("not sure", W - 10, y + 31, 12, false, on ? WHITE : AMBER, Gfx.RIGHT);
        }
        field("Add a food I missed", "", y, rh, row == n, n, false); y += rh; field("Meal", Data.MEALS[meal], y, rh, row == n + 1, n + 1, true); y += rh; field(n == 1 ? "Add it to my log" : "Add all to my log", "", y, rh, row == n + 2, n + 2, false);
        scrollbar(y0, view, total); g.unclip(); footer(row < n ? "\u2039 \u203a: amount \u00b7 OK: change \u00b7 #: add all" : row == n ? "OK: search for it \u00b7 #: add all" : row == n + 1 ? "\u2039 \u203a: change \u00b7 #: add all" : "OK: add to log \u00b7 Back: leave");
    }

    // ---------------------------------------------------------------- connecting Gemini, the same way as in Sidekick
    String address, code = ""; boolean checking, opened; int step; private int connectFrom = HOME;      // step 0: what it is, 1: open the page, 2: the code
    private void connect(int f) { connectFrom = f; go(CONNECT); step = 0; opened = checking = false; code = "" + (1000 + new Random().nextInt(9000)); door(); }
    private void door() { address = host.openDoor(code); }
    /** The page was opened on the tablet, so the phone moves on by itself. */
    void doorOpened() { if (screen != CONNECT || checking) return; opened = true; if (step < 2 && dlg == null) { step = 2; scroll = 0; } host.redraw(); }
    private void connectKey(int k) {
        if (checking) { if (k == BACK) { checking = false; door(); } return; }
        if (k == BACK || k == LEFT) { scroll = 0; if (step > 0) step--; else if (k == BACK) { host.closeDoor(); int f = connectFrom; go(f); if (f == SETTINGS) row = setAt(S_MEAL); } }
        else if (k == UP) scroll = Math.max(0, scroll - 40); else if (k == DOWN) scroll += 40;
        else if (k == OK || k == RIGHT) {
            if (step == 2) { if (k == OK) box(A_HELP, "Page not opening?", "Check that both are on the same Wi-Fi, and not a guest one. The address starts with http, not https. Or text the key to yourself, copy it from the message on this phone, and choose Paste it.", "Go back", "Paste it"); }
            else if (step == 1 && address == null) { door(); if (address == null) box(A_HELP, "No Wi-Fi yet", "Turn on Wi-Fi in the phone's settings and come back. Or text the key to yourself, copy it from the message on this phone, and choose Paste it.", "Go back", "Paste it"); }
            else { step++; scroll = 0; }
        }
    }
    private void pasteKey() { String t = host.paste(); t = t == null ? "" : t.replaceAll("\\s", ""); if (Door.good(t)) gotKey(t); else info("No key copied yet", "Text the key to yourself from another device. Open the message on this phone, copy the key, then come back and choose this again."); }
    /** A key came in, from the page or the clipboard. It's tried out before it's kept. */
    void gotKey(final String k) {
        if (screen != CONNECT || checking) return; host.closeDoor(); dlg = null; checking = true; final Meal m = new Meal(host.net(), k); final String[] bad = {""};
        host.online(new Runnable() { @Override public void run() { bad[0] = m.test(); } }, new Runnable() { @Override public void run() {
            if (!checking || screen != CONNECT) return; checking = false;
            if (bad[0].isEmpty()) { host.setKey(k); go(HOME); box(A_READY, "Gemini is connected", "Now you can take a photo of a meal. Press Scan, then the middle key.", "Later", "Take a photo").sel = 1; } else { step = 2; info("That didn't work", bad[0]); door(); }
            host.redraw();
        } });
        host.redraw();
    }
    private void drawConnect() {
        title("Set up Gemini", checking ? null : "Step " + (step + 1) + " of 3"); if (checking) { para("Your key arrived!", 56, 18, INK, true); para("Checking that it works...", 86, 15, SUB, true); footer("Back: stop"); return; }
        float y0 = 28.5f, view = H - 20 - y0;
        // lines starting with # are headings, @ is something to type on the tablet
        String[] p = step == 0 ? new String[]{"#You'll need a key", "A key is like a long password from Google. It lets this app use Gemini, and it's free. You don't need a credit card.", "#How it works", "You make the key on a tablet or computer, then send it to this phone. You only do this once. A key you made for Sidekick works too."}
            : step == 1 ? address == null ? new String[]{"#Turn on Wi-Fi", "This phone needs to be on your home Wi-Fi for this part. Turn it on in the phone's settings, then come back and press OK."}
                : new String[]{"#On your tablet or computer", "Use the same Wi-Fi as this phone. Open the web browser, and type this in the bar at the very top:", "@" + address, "Then press Enter or Go. This phone will notice when the page opens."}
            : new String[]{opened ? "#Your page is open" : "#Follow the page", opened ? "Follow the steps on that page. It shows you how to make the key." : "The page on your tablet or computer shows you how to make the key.", "When it asks for a code, type:", "@" + code, "Keep this phone open. It'll tell you when the key arrives."};
        float total = 0; for (int pass = 0; pass < 2; pass++) {
            float y = y0 - scroll + 4; if (pass == 1) g.clip(0, y0, W, view);
            for (String l : p) {
                char c = l.charAt(0); String b = c == '#' || c == '@' ? l.substring(1) : l;
                if (c == '@') { float z = b.length() == 4 ? 30 : 18; while (g.measure(b, z, true) > W - 32) z -= .5f; float h = z + 14; y += 7; if (pass == 1) { g.round(8, y, W - 16, h, 6, WASH); g.outline(8, y, W - 16, h, 6, 1.4f, BLUE); g.text(b, W / 2, y + h / 2 + z * .36f, z, true, INK, Gfx.CENTER); } y += h + 3; continue; }
                boolean big = c == '#'; float z = big ? 16 : 14, lh = big ? 20 : 18; y += big ? 6 : 3; for (String x : wrap(g, b, W - 20, z)) { y += lh; if (pass == 1) g.text(x, 10, y - 1, z, big, INK, Gfx.LEFT); } y += 3;
            }
            if (pass == 0) { total = y + 6 - y0 + scroll; scroll = Math.max(0, Math.min(scroll, Math.max(0, total - view))); }
        }
        scrollbar(y0, view, total); g.unclip(); footer(step == 0 ? "OK: start \u00b7 Back: return" : step == 1 ? address == null ? "OK: try again \u00b7 Back: previous" : "OK: next \u00b7 Back: previous" : "OK: help \u00b7 Back: previous");
    }

    // ---------------------------------------------------------------- search and typing
    final List<Food> found = new ArrayList<Food>(); int pick = -1; private volatile int ask; boolean looking;
    private int swap = -1;       // which food of a photographed meal the search is for: past the last one adds a new one, -1 is an ordinary search
    private void openSwap(int i) { go(SEARCH); swap = i; host.openEditor(""); typed(""); }
    private void leaveSearch() { if (swap < 0) { go(HOME); return; } int i = swap; swap = -1; go(PLATE); row = Math.min(i, plate.size()); }
    private void openSearch() { swap = -1; go(SEARCH); host.openEditor(""); typed(""); }
    void typed(final String t) {
        if (!editing()) return;
        typed = t; pick = -1; final int me = ++ask;
        if (screen == NAME) { host.redraw(); return; }
        if (screen == FIND) { asks = Asks.find(s, t, host.now()); host.redraw(); return; }
        final List<Food> own = new ArrayList<Food>(); final String q = Pack.fold(t); Set<String> have = new HashSet<String>(), looked = new HashSet<String>();
        for (int i = s.log.size() - 1; i >= 0 && own.size() < 25; i--) { Data.Entry e = s.log.get(i); if (looked.add(e.name) && hits(e.name, q)) { have.add(e.name); own.add(e.food()); } }
        for (Food f : s.own) if (hits(f.title(), q) && have.add(f.title())) own.add(f);
        found.clear(); found.addAll(own); looking = false; host.redraw();
        if (q.length() < 2) return;
        looking = true; final List<Food> more = new ArrayList<Food>(); final Set<String> names = have;
        host.background(new Runnable() { @Override public void run() {
            Pack.Cancel c = new Pack.Cancel() { @Override public boolean stop() { return me != ask; } };
            for (int i = 0; i < PAUSE && !c.stop(); i++) try { Thread.sleep(30 * pause); } catch (InterruptedException e) { return; }      // while keys are still coming, going through a million foods for each one is wasted
            List<Pack.Hit> h = new ArrayList<Pack.Hit>(); Pack[] p = host.packs();
            for (int i = 0; i < p.length && !c.stop(); i++) if (p[i] != null) p[i].search(q, 40, i == 0 ? 8 : 0, h, c);
            if (c.stop()) return;
            Collections.sort(h); Set<Long> codes = new HashSet<Long>();
            for (Pack.Hit x : h) { if (more.size() >= 40) break; Food f = x.pack.get(x.i); f.american = x.pack != p[0]; if ((f.code == 0 || codes.add(f.code)) && names.add(f.title() + Math.round(f.kcal / 10))) more.add(f); }
        } }, new Runnable() { @Override public void run() { if (me == ask) { found.addAll(more); looking = false; host.redraw(); } } });
    }
    private static final int PAUSE = 5; static int pause = 1;      // tests don't wait
    private final Map<String, String> folded = new HashMap<String, String>();
    private boolean hits(String name, String q) { if (q.isEmpty()) return true; String n = folded.get(name); if (n == null) { if (folded.size() > 3000) folded.clear(); folded.put(name, n = " " + Pack.fold(name)); } for (String w : q.split(" ")) if (!w.isEmpty() && !n.contains(" " + w)) return false; return true; }
    private List<Asks.Ask> asks = new ArrayList<Asks.Ask>();      // the questions that match what's typed
    private void editKey(int k) {
        if (screen == FIND) {
            if (k == UP) pick = Math.max(-1, pick - 1); else if (k == DOWN) pick = Math.min(asks.size() - 1, pick + 1);
            else if (k == BACK) { host.closeEditor(); typed = ""; screen = CHAT; groups(); s.chat.row = 4; }
            else if (k == OK) { if (pick < 0) { if (!asks.isEmpty()) pick = 0; return; } Asks.Ask a = asks.get(pick); host.closeEditor(); typed = ""; screen = CHAT; if (!a.go) s.chat.tells(a.text, host.now()); replied(); answer(a.act); saved(); }
            return;
        }
        if (screen == NAME) {
            if (k == OK || k == BACK) { if (k == OK) fName = typed.trim(); host.closeEditor(); screen = FORM; typed = ""; row = k == OK && !fName.isEmpty() ? 1 : 0; }
            return;
        }
        if (k == UP) pick = Math.max(-1, pick - 1);
        else if (k == DOWN) pick = Math.min(found.size() - 1, pick + 1);
        else if (k == BACK) { ask++; host.closeEditor(); leaveSearch(); }
        else if (k == OK) {
            if (pick < 0) { if (found.isEmpty()) { if (typed.isEmpty()) { host.closeEditor(); leaveSearch(); } return; } pick = 0; return; }
            Food f = found.get(pick); ask++; host.closeEditor(); if (swap >= 0) swapped(f); else openFood(f, null);
        }
    }

    // ---------------------------------------------------------------- adding a food from its label
    String fName = ""; final String[] f = new String[6]; private long fCode;
    static final String[] FIELDS = {"Serving size", "Calories", "Protein", "Carbs", "Fibre", "Fat"};
    private void openForm(long code) { fCode = code; fName = ""; Arrays.fill(f, ""); go(FORM); }
    private void formKey(int k) {
        boolean num = row >= 1 && row <= 6;
        if (k <= 9 && num) f[row - 1] = type(f[row - 1], k, 3000);
        else if (k == STAR && num) { if (f[row - 1].indexOf('.') < 0) f[row - 1] = (f[row - 1].isEmpty() ? "0" : f[row - 1]) + "."; }
        else if (k == BACK) { if (num && !f[row - 1].isEmpty()) f[row - 1] = back(f[row - 1]); else go(HOME); }
        else if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) row = Math.min(7, row + 1);
        else if (k == OK) {
            if (row == 0) { screen = NAME; host.openEditor(fName); typed(fName); }
            else if (row < 7) row++;
            else {
                double kcal = val(f[1]), g = val(f[0]);
                if (fName.isEmpty()) { row = 0; info("One more thing", "Give it a name so you can find it later."); return; }
                if (Double.isNaN(kcal)) { row = 2; info("One more thing", "It needs the calories in one serving."); return; }
                boolean known = g > 0; double m = known ? 100 / g : 1;
                Food x = new Food(); x.own = true; x.code = fCode; x.name = fName; x.kcal = (float) (kcal * m); x.protein = z(f[2], m); x.carbs = z(f[3], m); x.fat = z(f[5], m); if (!f[4].isEmpty()) x.fiber = z(f[4], m);
                x.portion(known ? "1 serving (" + Data.num(g) + " g)" : "1 serving*", known ? (float) g : 100);
                s.own.add(x); saved(); openFood(x, null);
            }
        }
    }
    private static float z(String t, double m) { double v = val(t); return Double.isNaN(v) ? 0 : (float) (v * m); }

    // ---------------------------------------------------------------- goals
    private void goalKey(int k) {
        if (k <= 9 && row < 4) { typed = type(typed, k, row == 0 ? 9999 : 999); return; }
        if (k == BACK) { if (!typed.isEmpty()) typed = back(typed); else go(MORE); return; }
        if (!typed.isEmpty() && (k == OK || k == UP || k == DOWN)) {
            int v = (int) val(typed); typed = "";
            if (row == 0) {
                if (v < 1200) { box(A_NONE, "That's quite low", "I can't set a goal under 1,200 calories. Most adults need more than that to stay well. If someone has advised you to eat less, please do it with a doctor or dietitian.", "OK").care = true; return; }
                s.kcal = v;
            } else if (row == 1) s.protein = v; else if (row == 2) { if (s.keto) s.ketoLimit = Math.max(Keto.MIN, Math.min(Keto.MAX, v)); else s.carbs = v; } else s.fat = v;
            saved(); if (k == OK) { row = Math.min(5, row + 1); return; }
        }
        if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) row = Math.min(5, row + 1);
        else if ((k == LEFT || k == RIGHT) && row < 4) {
            int d = k == LEFT ? -1 : 1; typed = "";
            if (row == 0) s.kcal = Math.max(1200, Math.min(9950, s.kcal + d * 50)); else if (row == 1) s.protein = Math.max(0, Math.min(995, s.protein + d * 5)); else if (row == 2 && s.keto) s.ketoLimit = Math.max(Keto.MIN, Math.min(Keto.MAX, s.ketoLimit + d * 5)); else if (row == 2) s.carbs = Math.max(0, Math.min(995, s.carbs + d * 5)); else s.fat = Math.max(0, Math.min(995, s.fat + d * 5));
            saved();
        } else if (k == OK && row == 5) { needBack = GOALS; go(NEED); }
        else if (k == OK && row == 4 && s.keto) ketoMacros();
        else if (k == OK && row == 4) balance();
    }
    // ---------------------------------------------------------------- working out a calorie goal
    private int needBack = GOALS;
    private int year() { return Dates.parts(today())[0]; }
    private boolean weighed() { return s.link && !s.kilos.isEmpty(); }
    private void needTyped() {
        if (typed.isEmpty()) return; double v = val(typed); if (row == 0) { double kg = s.metric ? v : v * Need.LB; if (kg >= 25 && kg <= 400) s.kg = kg; else info("Just checking", "That doesn't look like a weight in " + (s.metric ? "kilograms." : "pounds.") + " You can change the units further down."); }
        else if (row == 1) { int h = Need.height(typed, s.metric); if (h > 0) s.height = h; else info("Just checking", s.metric ? "Type your height in centimetres, like 170." : "Type the feet and then the inches, like 57 for 5 ft 7."); } else if (v >= 1 && v <= 110) s.born = year() - (int) v; typed = ""; saved();
    }
    private void needKey(int k) {
        if (k <= 9) { if (row > 2 || row == 0 && weighed()) return; typed = type(typed, k, row == 0 ? 900 : row == 1 ? s.metric ? 250 : 811 : 110); return; }
        if (k == STAR && row == 0 && !weighed()) { if (typed.indexOf('.') < 0 && !typed.isEmpty()) typed += "."; return; }
        if (k == BACK) { if (!typed.isEmpty()) typed = back(typed); else { int b = needBack; go(b); if (b == GOALS) row = 5; } return; }
        if (!typed.isEmpty() && (k == OK || k == UP || k == DOWN)) { needTyped(); if (dlg != null) return; if (k == OK) { row = Math.min(7, row + 1); return; } }
        if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(7, row + 1);
        else if (row == 7) { if (k != OK) return; int g = Need.goal(s, year()); if (g == 0) { String m = Need.missing(s, year()); if (m != null) { row = m.contains("weight") ? 0 : m.contains("height") ? 1 : m.contains("age") ? 2 : 3; } return; } s.kcal = g; saved(); if (s.keto) ketoMacros(); else balance(); int b = needBack; go(b); if (b == GOALS) row = 0; else if (b == HOME) day = today(); info("Your goal is " + Data.big(g), "I set your protein, carbs and fat to go with it. You can change any of them under Goals."); }
        else if (k == LEFT || k == RIGHT || k == OK) {
            int d = k == LEFT ? -1 : 1; typed = ""; if (k == OK && row < 3) { row++; return; }
            if (row == 0) { if (!weighed()) s.kg = Math.max(25, Math.min(400, (s.kg > 0 ? s.kg : 75) + d * (s.metric ? .5 : Need.LB))); } else if (row == 1) { if (s.height == 0) s.height = 168; else if (s.metric) s.height = Math.max(100, Math.min(250, s.height + d)); else s.height = Math.max(100, Math.min(250, (int) Math.round((Math.round(s.height / 2.54) + d) * 2.54))); }
            else if (row == 2) s.born = s.born == 0 ? year() - 40 : Math.max(year() - 110, Math.min(year() - 1, s.born - d)); else if (row == 3) s.sex = s.sex == 0 ? d > 0 ? 1 : 3 : 1 + Dates.mod(s.sex - 1 + d, 3); else if (row == 4) s.active = Dates.mod(s.active + d, 4); else if (row == 5) s.want = Dates.mod(s.want + 1 + d, 3) - 1; else s.metric = !s.metric; saved();
        }
    }
    private void drawNeed() {
        title("Your calorie goal", null); int y1 = year(), g1 = Need.goal(s, y1); String[] n = {"Weight", "Height", "Age", "Sex", "Activity", "I'd like to", "Units", g1 > 0 ? "Use " + Data.big(g1) + " a day" : "Work it out"}; boolean w = weighed(); double kg = Need.kg(s);
        String[] v = {kg <= 0 ? "Type it" : Need.weight(s, kg), s.height == 0 ? "Type it" : Need.height(s), s.born == 0 ? "Type it" : "" + Need.age(s, y1), Need.SEX[s.sex], Need.ACTIVE[s.active], Need.WANT[s.want + 1].toLowerCase(Locale.US), s.metric ? "kg and cm" : "lb and ft", ""}; if (!typed.isEmpty() && row < 3) v[row] = typed;
        String t = row == 0 && w ? "This is your latest from Weigh-In." : row == 1 && !s.metric ? "Type the feet and then the inches, like 57 for 5 ft 7." : row == 3 ? "The formula differs by sex. Without it, I use the middle of the two." : row == 4 ? new String[]{"A desk job or a quiet day, with little exercise.", "On your feet for part of the day, or light exercise a few days a week.", "Moving a lot at work, or real exercise three to five days a week.", "Hard physical work, or hard training on most days."}[s.active] : Need.why(s, y1);
        List<String> tl = wrap(g, t, W - 20, 13); float rh = 29, y0 = 28.5f, view = H - 20 - y0, total = 8 * rh + 10 + tl.size() * 17; follow(row * rh, rh, view, total); if (row == 7) scroll = Math.max(0, total - view); if (row == 0) scroll = 0; g.clip(0, y0, W, view); float y = y0 - scroll;
        for (int i = 0; i < 8; i++) field(n[i], v[i], y + i * rh, rh, row == i, i, i < 7 && typed.isEmpty() && !(i == 0 && w)); y += 8 * rh + 4; for (String l : tl) { y += 17; g.text(l, 10, y, 13, false, SUB, Gfx.LEFT); }
        scrollbar(y0, view, total); g.unclip(); footer(row < 3 && !(row == 0 && w) ? "Type a number, or \u2039 \u203a to nudge it" : row == 7 ? "OK: " + (g1 > 0 ? "set this goal" : "show what's missing") : row == 0 ? "Change it in Weigh-In" : "\u2039 \u203a: change \u00b7 Back: return");
    }
    private void balance() { s.protein = r5(s.kcal * .25 / 4); s.carbs = r5(s.kcal * .45 / 4); s.fat = r5(s.kcal * .30 / 9); saved(); }

    // ---------------------------------------------------------------- water
    private int waterBack = MORE;
    private void waterKey(int k) {
        if (k == BACK) { int b = waterBack; go(b); row = b == MORE ? menuAt(M_WATER) : s.water ? head() - 1 : 0; return; } int d = k == LEFT ? -1 : 1; boolean flip = k == LEFT || k == RIGHT || k == OK;
        if (k == 9 && s.water) drink(); else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(s.water ? 2 : 0, row + 1); else if (!flip) return;
        else if (!s.water) { s.water = true; row = 0; saved(); } else if (row == 0) { s.drink(day, d); saved(); } else if (row == 1) { s.glasses = Math.max(1, Math.min(20, s.glasses + d)); saved(); } else { s.water = false; row = 0; saved(); }
    }
    private void drawWater() {
        title("Water", null); float y = 29, rh = 31; if (!s.water) { y = para("Count the glasses you drink with one key. Your buddy will take it into account, too.", y + 2, 14, INK, false) + 12; field("Count my water", "", y, rh, true, 0, false); footer("OK: turn on"); return; }
        int n = s.water(day); g.text(n + " of " + s.glasses, W / 2, y + 34, 28, true, INK, Gfx.CENTER); meter(12, y + 44, W - 24, 10, n / (double) s.glasses, C_PRO); y += 64; String[] a = {dayName(day), "Goal", "Count my water"}, v = {n + (n == 1 ? " glass" : " glasses"), s.glasses + (s.glasses == 1 ? " glass" : " glasses"), "On"}; for (int i = 0; i < 3; i++, y += rh) field(a[i], v[i], y, rh, row == i, i, true);
        para("A glass is about 250 ml, or 8 oz. It's only a guide: food, tea and coffee count too. If you've been told to limit fluids, follow that.", y + 3, 12.5f, SUB, false); footer(row == 2 ? "\u2039 \u203a: turn off" : "\u2039 \u203a: change \u00b7 9: add a glass");
    }
    private static int r5(double v) { return (int) Math.round(v / 5) * 5; }

    // ---------------------------------------------------------------- fasting
    private void openFast(int f) { fastFrom = f; go(FAST); look(); if (!s.fasting) return; if (s.hoursSet) return;
        s.hoursSet = true; saved(); box(A_HOURS, "Choose your fasting hours", "You can now say when your fast starts and ends. For now it's " + Reminder.clock(s.fastStart) + " to " + Reminder.clock(s.fastEnd) + ". Would you like to change that?", "It's fine", "Change").sel = 1;
    }
    // ---------------------------------------------------------------- the fasting window
    private int longStart, longLen;
    private static final int[] COMMON = {12, 14, 16, 18, 20};
    private void hoursKey(int k) {
        int d = k == LEFT ? -1 : 1, len = s.fastLen();
        if (k == BACK) { go(FAST); row = 2; } else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(2, row + 1);
        else if (k != LEFT && k != RIGHT && k != OK) return;
        else if (row == 0) setHours(s.fastStart + d * 15, len);
        else if (row == 1) setHours(s.fastStart, len + d * 15);
        else { int i = 0; if (d > 0) { while (i < COMMON.length && COMMON[i] * 60 <= len) i++; } else { i = COMMON.length - 1; while (i >= 0 && COMMON[i] * 60 >= len) i--; } setHours(s.fastStart, COMMON[Dates.mod(i, COMMON.length)] * 60); }
    }
    private void setHours(int start, int len) {
        len = Math.max(Window.MIN, Math.min(Window.MAX, len)); int was = s.fastLen();
        if (len > 1080 && was <= 1080) { longStart = start; longLen = len; Dialog d = box(A_LONG, "That's a long one", "Past 18 hours there's little time left to eat enough protein and nutrients. Eat well when you do eat, don't feel you must do it daily, and stop if you feel unwell.", "Keep it shorter", "Choose it"); d.care = true; return; }
        s.hours(start, len); saved(); if (notes()) host.remind(true);
    }
    private static String brief(int m) { return m % 60 == 0 ? Reminder.clock(m).replace(":00", "") : Reminder.clock(m); }
    private void drawHours() {
        title("Fasting hours", null); int len = s.fastLen(), eat = 1440 - len; float rh = 31, y0 = 28.5f, view = H - 20 - y0; String pat = len / 60 + ":" + eat / 60;
        List<String> tl = wrap(g, row == 0 ? "The end moves along with it, so your fast stays the same length." : row == 1 ? "Left and right make your fast longer or shorter, from 8 to 22 hours." : "Common patterns, in hours of fasting and eating. The start stays where it is.", W - 20, 13); float total = 3 * rh + 88 + tl.size() * 17; follow(row * rh, rh, view, total); if (row == 0) scroll = 0; if (row == 2) scroll = Math.max(0, total - view);
        g.clip(0, y0, W, view); float y = y0 - scroll;
        field("Fast starts", Reminder.clock(s.fastStart), y, rh, row == 0, 0, true); field("Fast ends", Reminder.clock(s.fastEnd), y + rh, rh, row == 1, 1, true); field("Pattern", len % 60 == 0 ? pat : Fast.span(len), y + 2 * rh, rh, row == 2, 2, true);
        y += 3 * rh + 14; float bw = W - 24; g.round(12, y, bw, 14, 3, GREEN); int e = s.fastStart + len;
        if (e <= 1440) g.rect(12 + bw * s.fastStart / 1440, y, bw * len / 1440, 14, C_FAT); else { g.rect(12 + bw * s.fastStart / 1440, y, bw * (1440 - s.fastStart) / 1440, 14, C_FAT); g.rect(12, y, bw * (e - 1440) / 1440, 14, C_FAT); }
        String[] h = {"12 am", "6 am", "Noon", "6 pm", "12 am"}; for (int i = 0; i < 5; i++) g.text(h[i], 12 + bw * i / 4, y + 27, 11, false, SUB, i == 0 ? Gfx.LEFT : i == 4 ? Gfx.RIGHT : Gfx.CENTER);
        float x = 12 + bw * Dates.mod(host.now(), 1440) / 1440; g.rect(x - 1, y - 4, 2, 22, INK);
        g.round(12, y + 38, 9, 9, 2, C_FAT); g.text("Fasting " + Fast.span(len), 25, y + 47, 13, true, INK, Gfx.LEFT); g.round(W / 2 + 12, y + 38, 9, 9, 2, GREEN); g.text("Eating " + Fast.span(eat), W / 2 + 25, y + 47, 13, true, INK, Gfx.LEFT);
        y += 56; for (String l : tl) { y += 17; g.text(l, 10, y, 13, false, SUB, Gfx.LEFT); }
        scrollbar(y0, view, total); g.unclip(); footer("\u2039 \u203a: change \u00b7 Back: return");
    }
    /** Every look at the screen moves the coach on to something new. */
    private void look() { if (s.fasting) { s.looks = (s.looks + 1) % 1000000; saved(); } }
    int stage;       // the one being read about
    private void openStages() { int now = host.now(); Window w = Window.at(s, now); go(STAGES); stage = w.fasting ? Fast.stage(now - w.from) : 0; }
    private void stagesKey(int k) {
        if (k == BACK) { go(FAST); row = 1; } else if (k == UP) scroll = Math.max(0, scroll - 40); else if (k == DOWN) scroll += 40;
        else if (k == LEFT || k == RIGHT || k == OK) { stage = Dates.mod(stage + (k == LEFT ? -1 : 1), Fast.N); scroll = 0; }
    }
    private String when(int at) { int d = (at - Dates.mod(at, 1440)) / 1440 - today(); return (d == 0 ? "today" : d == 1 ? "tomorrow" : Dates.md(d + today())) + " at " + Reminder.clock(Dates.mod(at, 1440)); }
    private void fastKey(int k) {
        if (k == BACK) { go(fastFrom); row = 1; return; }
        int n = s.fasting ? 7 : 1; boolean flip = k == OK || k == LEFT || k == RIGHT;
        if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) row = Math.min(n - 1, row + 1);
        else if (!s.fasting) { if (k == OK) box(A_FASTON, "Before you start", "Fasting isn't right for everyone. Please skip it, or ask a doctor first, if you're pregnant or breastfeeding, under 18, have diabetes or take medicine with food, or have ever struggled with eating.", "Not now", "Turn on"); }
        else if (row == 0 && k == OK) { String[] w = Window.food(s, host.now()); s.ate = host.now(); saved(); if (w != null) info(w[0], w[1]); else info("Enjoy your meal", "You can log the details whenever you like."); }
        else if (row == 1 && k == OK) openStages();
        else if (row == 2 && k == OK) go(HOURS);
        else if (row == 3 && k == OK) openProgress(FAST, Progress.FAST);
        else if (row == 4 && k == OK) askCoach();
        else if (row == 5 && k == OK) openNotify(FAST);
        else if (row == 6 && flip) { s.fasting = false; row = 0; saved(); if (notes()) host.remind(true); }
    }

    // ---------------------------------------------------------------- keto
    private void openKeto(int f) {
        ketoFrom = f; go(KETO); if (!s.keto) return; s.looks = (s.looks + 1) % 1000000; saved();
    }
    private void ketoOn() { s.keto = true; s.ketoFrom = today(); s.oldProtein = s.protein; s.oldFat = s.fat; ketoMacros(); }
    private void ketoMacros() { int[] m = Keto.macros(s.kcal, s.ketoLimit); s.protein = m[0]; s.fat = m[1]; saved(); }
    final List<Food> fits = new ArrayList<Food>(); private boolean fitting;
    private void ketoKey(int k) {
        if (k == BACK) { boolean home = ketoFrom == HOME; go(ketoFrom); row = home ? Math.min(2, head() - 1) : 2; return; }
        boolean flip = k == OK || k == LEFT || k == RIGHT;
        if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) row = Math.min(s.keto ? 5 : 0, row + 1);
        else if (!s.keto) { if (k == OK) box(A_KETO, "Before you start", "Keto isn't right for everyone. Please ask a doctor first if you take medicine for diabetes or blood pressure, are pregnant or breastfeeding, are under 18, have kidney, liver, pancreas or gallbladder trouble, or have ever struggled with eating.", "Not now", "Turn on"); }
        else if (row == 0 && k == OK) openFits();
        else if (row == 1 && flip) { s.ketoLimit = k == LEFT ? Math.max(Keto.MIN, s.ketoLimit - 5) : k == RIGHT ? Math.min(Keto.MAX, s.ketoLimit + 5) : s.ketoLimit >= Keto.MAX ? Keto.MIN : s.ketoLimit + 5; saved(); }
        else if (row == 2 && k == OK) openProgress(KETO, Progress.NET);
        else if (row == 3 && k == OK) askCoach();
        else if (row == 4 && k == OK) openNotify(KETO);
        else if (row == 5 && flip) { s.keto = false; if (s.oldProtein + s.oldFat > 0) { s.protein = s.oldProtein; s.fat = s.oldFat; } row = 0; saved(); }
    }
    static double serving(Food f) { return Keto.net(f.carbs, f.fiber) * (f.grams.isEmpty() ? 100 : f.grams.get(0)) / 100; }
    /** Things you eat already, then everyday low-carb foods, that still fit in today's limit. */
    private void openFits() {
        day = today(); go(FITS); fits.clear(); fitting = true; final double left = s.ketoLimit - s.net(day); final List<Food> got = new ArrayList<Food>(); final Set<String> have = new HashSet<String>();
        for (int i = s.log.size() - 1; i >= 0 && got.size() < 8; i--) { Food f = s.log.get(i).food(); if (f.kcal >= 20 && serving(f) <= Math.min(left, 6) && have.add(f.name)) got.add(f); }
        host.background(new Runnable() { @Override public void run() {
            Pack p = host.packs()[0]; if (p == null || left <= 0) return;
            for (String q : Keto.IDEAS) { List<Pack.Hit> h = new ArrayList<Pack.Hit>(); p.searchPlain(q, 6, h); Collections.sort(h); for (Pack.Hit x : h) { Food f = p.get(x.i); if (f.code == 0 && serving(f) <= Math.min(left, 6)) { if (have.add(f.name)) got.add(f); break; } } }
        } }, new Runnable() { @Override public void run() { if (screen == FITS && fitting) { fits.addAll(got); fitting = false; host.redraw(); } } });
    }

    // ---------------------------------------------------------------- the look
    private Material mat; private int accent;
    /** The page behind everything, also for the parts the phone draws. */
    int page() { return s.you ? material().surface : s.dark ? Dark.PAGE : WHITE; }
    int ink() { return s.you ? material().text : s.dark ? Dark.INK : INK; }
    private Material material() { return mat = Material.get(mat, s.hue, accent, s.dark); }
    private void theme(int d) { int t = Dates.mod(Material.theme(s.you, s.dark) + d, 4); s.you = t > 1; s.dark = t % 2 == 1; }

    // ---------------------------------------------------------------- texting with the coach
    private int chatFrom = HOME; private boolean nameOnly;
    /** The coach's notification was opened: the chat, with that message in it. Something half done is never thrown away. */
    void fromCoach(int who, String said, int when) {
        if (dlg != null && (dlg.act == A_NONE || dlg.act == A_BACK)) dlg = null; if (guide.on() || dlg != null) return;
        if (screen == FOOD || screen == NAME || screen == PLATE || screen == CONNECT || screen == FORM || screen == WAIT || !typed.isEmpty() && (screen == SEARCH || screen == SCAN || screen == GOALS) || screen == SEARCH && swap >= 0) return;
        if (screen == SEARCH || screen == FIND) { ask++; host.closeEditor(); } else if (screen == SCAN || screen == MEAL) host.closeCamera();
        day = today(); openChat(who, said, when, HOME); host.redraw();
    }
    private void welcome() { s.chat.says(s.chat.pick("I'm back! And so are you. No catching up needed, let's just carry on from here.", "Oh, I'm glad you're here" + s.chat.dear() + ". We start from today, nothing to make up for.", "Good to be back. How have you been?"), host.now()); if (s.chat.met) usual(); saved(); }
    private void learns(int about) { if (s.coach) s.chat.says(Coach.LEARNS[about], host.now()); }
    private void openChat(int who, String said, int when, int from) {
        Chat c = s.chat; int now = host.now(); chatFrom = from == PROGRESS && weekFrom == CHAT ? HOME : from; nameOnly = false; go(CHAT); c.open(0); skipped = 0; deep = 0;
        if (gone) { if (said != null) c.says(said, when); c.offer(Chat.say("Come back, buddy", Chat.BACK), Chat.go("Not right now", Chat.BYE)); saved(); return; }
        String back = c.recall(today()); s.looks = (s.looks + 1) % 1000000; if (said != null) c.says(said, when); if (said != null && who == Coach.WEEK && c.met) { c.says(Recap.numbers(s, now), now); skipped = Recap.week(when / 1440); offerAim(false); saved(); return; }
        boolean hello = said != null || c.greeted(now); if (back != null && hello) c.says(back, now); boolean first = said == null && hello && back == null, mid = Coach.mid(s, now);
        if (!c.meet(now)) {
            if (first && !mid && c.felt != today()) { c.felt = today(); howAreYou(); saved(); return; }
            if (Coach.far(s, now) || (said != null || first) && back == null && !late()) { Friend f = Friend.unpack(host.friend()); if (said != null) f.heard = said; c.says(Coach.before(s, f, now), now); host.friend(f.pack()); } care(); usual();
        }
        saved();
    }
    /** Twelve hours into a fast, every chat says it: feeling unwell means eating. */
    private void care() { if (late()) s.chat.says(Fast.CARE, host.now()); }
    private boolean late() { int now = host.now(); Window w = Window.at(s, now); return w.fasting && now - w.from >= 720; }
    /** The replies on screen: 0 the ones for right now, 1 the kinds of questions, 2 the questions of one kind. */
    private int deep, kind, skipped; private int from;
    /** What fits this moment best, whether that's about food, a fast, carbs or how someone feels, and a way to everything else. */
    private void usual() { deep = 0; List<Chat.Reply> r = new ArrayList<Chat.Reply>(); for (Asks.Ask a : Asks.top(s, host.now(), 4)) r.add(Asks.reply(a)); r.add(Chat.go("Ask something else", Asks.MORE)); s.chat.offer(r.toArray(new Chat.Reply[0])); }
    /** Once a day, the first thing is how they are. */
    private void howAreYou() { deep = 0; List<Chat.Reply> r = new ArrayList<Chat.Reply>(Arrays.asList(Chat.say("I'm good", Asks.GOOD), Chat.say("So-so", Asks.SOSO), Chat.say("Not great", Asks.LOW))); r.add(Asks.reply(Asks.top(s, host.now(), 1).get(0))); r.add(Chat.go("Ask something else", Asks.MORE)); s.chat.offer(r.toArray(new Chat.Reply[0])); }
    private void groups() { deep = 1; List<Chat.Reply> r = new ArrayList<Chat.Reply>(); for (int i = 0; i < 4; i++) r.add(Chat.go(Asks.GROUPS[i], Asks.GROUP + i)); r.add(Chat.go("Find a question", Asks.FIND)); s.chat.offer(r.toArray(new Chat.Reply[0])); }
    private void group(int g1, int start) {
        deep = 2; kind = g1; List<Asks.Ask> l = Asks.group(s, g1, host.now()); from = start >= l.size() ? 0 : start; int show = l.size() <= 5 ? 5 : 4; List<Chat.Reply> r = new ArrayList<Chat.Reply>(); for (int i = from; i < Math.min(l.size(), from + show); i++) r.add(Asks.reply(l.get(i))); if (l.size() > 5) r.add(Chat.go("More of these", Asks.NEXT)); s.chat.offer(r.toArray(new Chat.Reply[0]));
    }
    /** One small goal for the week: the one that's going, or a suggestion. */
    private void offerAim(boolean another) {
        Chat c = s.chat; int now = host.now(), t = today(); Chat.Reply more = Chat.go("Ask something else", Asks.MORE), show = Chat.go("Show my progress", Asks.SHOW); showing = Progress.OVER;
        if (Aim.on(s) && !Aim.over(s, t) && !another) { int n = Aim.done(s, t); c.says("This week: " + FastNote.low(Aim.title(s)) + ". " + (n >= s.aimNeed ? "And you've already done it" + c.dear() + "!" : n == 0 ? "Any day's a good day to start." : "You're at " + n + " so far, and there's " + (s.aimFrom + 7 - t == 1 ? "one day" : s.aimFrom + 7 - t + " days") + " left.") + " " + Aim.why(s, s.aim), now); c.offer(Chat.say("I'd like a different goal", Asks.AIMNEXT), show, more, Chat.say("Thanks, buddy", Chat.THANKS)); return; }
        Aim a = Aim.suggest(s, now, skipped); c.says((another ? c.pick("How about this one", "Or maybe this", "Another idea") : "One small thing for the next seven days") + ": " + FastNote.low(Aim.title(s, a.kind, a.need)) + ". " + Aim.why(s, a.kind), now); c.offer(Chat.say("I'll try that", Asks.AIMYES), Chat.say("Something else, please", Asks.AIMNEXT), Chat.say("Not this week", Chat.THANKS), show, more);
    }
    private int showing;       // the page of My progress that goes with the last answer
    private static Chat.Reply say(int question) { return Asks.reply(question); }
    private void answer(int act) {
        Chat c = s.chat; int now = host.now(); deep = 0; Chat.Reply thanks = Chat.say("Thanks, buddy", Chat.THANKS), show = Chat.go("Show me", Asks.SHOW), log = Chat.go("Log some food", Asks.SEARCH), more = Chat.go("Ask something else", Asks.MORE), bye = Chat.go("Bye for now", Chat.BYE);
        switch (act) {
            case Chat.BACK: coachOn(); welcome(); c.meet(now); return;
            case Chat.NAME: nameOnly = false; c.ask(Chat.YOU); return;
            case Chat.NO_NAME: c.met = true; c.says("That's fine by me. You can change your mind in Settings.", now); care(); usual(); return;
            case Chat.THANKS: c.says(c.pick("Any time" + c.dear() + ".", "That's what friends are for.", "You're welcome. Look after yourself.", "Glad to help. Talk soon" + c.dear() + ".", "Always. You're doing better than you think.", "Hey, thank you for telling me how it's going."), now); c.offer(log, more, bye); return;
            case Chat.BYE: go(HOME); day = today(); return;
            case Asks.MORE: groups(); return;
            case Asks.GROUP: case Asks.GROUP + 1: case Asks.GROUP + 2: case Asks.GROUP + 3: group(act - Asks.GROUP, 0); return;
            case Asks.NEXT: group(kind, from + 4); return;
            case Asks.FIND: go(FIND); pick = -1; asks = Asks.top(s, now, 8); host.openEditor(""); typed(""); return;
            case Asks.HELP: needBack = CHAT; go(NEED); return;
            case Asks.SHOW: openProgress(CHAT, showing); showing = Progress.OVER; return;
            case Asks.GOOD: case Asks.SOSO: case Asks.LOW: if (act == Asks.LOW) c.remember("you weren't having a great day", today()); c.says(Coach.feel(s, act - Asks.GOOD, now), now); if (act == Asks.LOW) group(2, 0); else usual(); return;
            case Asks.AIM: skipped = 0; offerAim(false); return;
            case Asks.AIMNEXT: skipped++; offerAim(true); return;
            case Asks.AIMYES: Aim.set(s, Aim.suggest(s, now, skipped), today()); c.says(c.pick("Deal", "Love it", "Great choice") + c.dear() + "! It starts today, and I'll check in on it now and then. Miss a day? No harm done, there are others.", now); usual(); return;
            case Asks.SEARCH: day = today(); openSearch(); return;
            case Asks.SCAN: day = today(); openScan(); return;
            case Asks.YDAY: showing = Progress.CAL; c.says(Words.yesterday(s, now), now); c.offer(show, log, Chat.say("Any ideas for a meal?", Asks.IDEA), more, thanks); return;
            case Asks.DAY: c.says(Coach.day(s, now), now); c.offer(log, Chat.say("How was yesterday?", Asks.YDAY), Chat.say("Any ideas for a meal?", Asks.IDEA), more); return;
            case Asks.NOTYET: c.says(Coach.notYet(s, now), now); c.offer(Chat.say("Any ideas for a meal?", Asks.IDEA), more, thanks); return;
            case Asks.STILL: c.says(Coach.still(s, now), now); if (Coach.mid(s, now)) c.offer(Chat.say("I'm going to eat", Asks.EAT), Chat.say("I don't feel well", Asks.ILL), more, thanks); else c.offer(Chat.say("Got another idea?", Asks.IDEA2), log, more, thanks); return;
            case Asks.IDEA: case Asks.IDEA2: c.says(Coach.idea(s, now, act == Asks.IDEA2), now); c.offer(Chat.say("Got another idea?", Asks.IDEA2), log, more, thanks); return;
            case Asks.WELL: c.says(Coach.well(s, now), now); c.offer(Chat.say("Tell me something new", Asks.FACT), Chat.go("Show my fast", Asks.FAST), more, thanks); return;
            case Asks.FACT: c.says(Coach.fact(s, now), now); c.offer(Chat.say("Tell me one more", Asks.FACT), Chat.go("Show my fast", Asks.FAST), more, thanks); return;
            case Asks.HUNGRY: c.says(Coach.hungry(s, now), now); if (Coach.far(s, now)) c.offer(Chat.say("Okay, I'll eat now", Asks.EAT), Chat.say("I'll wait a bit", Asks.WAIT)); else c.offer(Chat.say("I'll wait a bit", Asks.WAIT), Chat.say("I'm going to eat", Asks.EAT), Chat.say("I don't feel well", Asks.ILL)); return;
            case Asks.WAIT: c.says(Coach.far(s, now) ? "All right, but don't wait long. If you feel dizzy, shaky or unwell, please eat straight away." : c.pick("Okay. Put the kettle on, and come back any time. It's fine to change your mind.", "Sounds good. Find something to do for ten minutes and see how you feel then."), now); c.offer(Chat.say("I'm going to eat", Asks.EAT), Chat.say("I don't feel well", Asks.ILL), bye); return;
            case Asks.ILL: c.remember("you weren't feeling well", today()); c.says(Coach.ILL, now); c.offer(Chat.say("I'm eating now", Asks.EAT), Chat.go("Bye for now", Chat.BYE)); return;
            case Asks.EAT: { String[] w = Window.food(s, now); s.ate = now; if (notes()) host.remind(true); c.says((w == null ? "Good. Enjoy your meal" + c.dear() + "." : Chat.join(w)) + " You can tell me what it was later.", now); c.offer(Chat.go("Log it now", Asks.SEARCH), Chat.say("What should I eat?", Asks.IDEA), more, thanks); return; }
            case Asks.DID: c.says(Coach.did(s, now), now); c.offer(log, Chat.say("What should I eat?", Asks.IDEA), more, thanks); return;
            case Asks.FAST: openFast(HOME); return;
            case Asks.CARBS: c.says(Coach.carbs(s, now), now); c.offer(Chat.go("What fits my carbs now", Asks.FITS), log, more, thanks); return;
            case Asks.CRAVE: case Asks.TRICK: c.says(act == Asks.CRAVE ? Coach.crave(s, now) : Coach.trick(s, now), now); c.offer(Chat.say("Got another trick?", Asks.TRICK), s.keto ? Chat.go("What fits my carbs now", Asks.FITS) : log, more, thanks); return;
            case Asks.ROUGH: c.remember("you were feeling rough", today()); c.says(Coach.rough(s, now), now); c.offer(thanks, bye); return;
            case Asks.FITS: openFits(); return;
            default: if (act < Advice.WEEK) return; { c.says(Advice.answer(s, act, now), now); int next = Advice.next(act); boolean chart = Arrays.asList(Advice.WEEK, Advice.PROTEIN, Advice.FIBRE, Advice.SOURCES, Advice.FASTS, Advice.WATER, Advice.WEIGHT, Advice.PATTERN, Advice.KETOSIS).contains(act); showing = Progress.page(act); List<Chat.Reply> l = new ArrayList<Chat.Reply>(); if (chart) l.add(show); if (act == Advice.WEEK) l.add(Asks.reply(Asks.AIM)); if (act == Advice.CALS) l.add(Asks.reply(Asks.HELP)); if (next != 0) l.add(say(next)); l.add(more); l.add(thanks); c.offer(l.toArray(new Chat.Reply[0])); }
        }
    }
    private void askName(int what) { nameOnly = true; go(CHAT); s.chat.ask(what); }
    private void chatKey(int k) {
        Chat c = s.chat;
        if (c.asking > 0) {
            int what = c.asking, r = c.type(k, System.currentTimeMillis()); if (r == 0) return; if (nameOnly) { go(SETTINGS); row = setAt(what == Chat.YOU ? S_YOU : S_NAME); saved(); return; }
            c.met = true; if (!c.you.isEmpty()) c.tells("Call me " + c.you + ".", host.now()); if (!c.you.isEmpty()) c.says("Nice to meet you" + c.dear() + ". Tell me how it's going whenever you like.", host.now()); care(); usual(); saved(); return;
        }
        if (k == BACK && deep == 2) { int was = kind; groups(); c.row = was; return; } if (k == BACK && deep == 1) { usual(); return; }
        if (k == BACK) { int f = chatFrom; go(f); if (f == MORE) row = menuAt(M_CHAT); else if (f == FAST) row = s.fasting ? 4 : 0; else if (f == KETO) row = s.keto ? 3 : 0; else if (f == PROGRESS) progress.back(); }
        else if (k == STAR) answer(Asks.SCAN); else if (k == POUND) answer(Asks.SEARCH); else if (k == 0) { if (c.met && !gone) answer(Asks.FIND); }
        else { Chat.Reply r = c.key(k, host.now()); if (r != null) { if (r.act != Chat.BYE || !gone) replied(); answer(r.act); saved(); } }
    }

    // ---------------------------------------------------------------- more
    static final String[] MENU = {"Goals", "Fasting", "Keto", "My progress", "Add a food from its label", "Foods I added", "Food list and updates", "Export CSV", "Restore from CSV", "Settings", "Text Nutrition Buddy", "Water"}; private static final int M_CHAT = 10, M_WATER = 11; private static final int[] MORDER = {0, 1, 2, M_WATER, 3, M_CHAT, 4, 5, 6, 7, 8, 9};
    private int[] menu() { boolean any = s.coach; int n = 0; int[] r = new int[MORDER.length]; for (int x : MORDER) if (x != M_CHAT || any) r[n++] = x; return Arrays.copyOf(r, n); }
    int menuAt(int id) { int[] m = menu(); for (int i = 0; i < m.length; i++) if (m[i] == id) return i; return 0; }
    private void moreKey(int k) {
        int[] m = menu(); if (k == BACK) go(HOME); else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(m.length - 1, row + 1);
        else if (k == OK) switch (m[Math.min(row, m.length - 1)]) {
            case M_CHAT: openChat(0, null, 0, MORE); break;
            case M_WATER: day = today(); waterBack = MORE; go(WATER); break;
            case 0: go(GOALS); break;
            case 1: openFast(MORE); break;
            case 2: openKeto(MORE); break;
            case 3: openProgress(MORE, Progress.OVER); break;
            case 4: openForm(0); break;
            case 5: go(OWN); break;
            case 6: go(LISTS); break;
            case 7: if (s.log.isEmpty() && s.own.isEmpty()) info("Nothing to export yet", "Log something first."); else host.export("nutrition-buddy-" + Dates.iso(today()) + ".csv", Chat.without(s.toCsv())); break;
            case 8: host.pickCsv(); break;
            default: go(SETTINGS);
        }
    }
    static final String[] SET = {"Theme", "Soft keys", "Soft key labels", "Notification setup", "Meal photos", "Tutorial", "About", "Colour", "Nutrition Buddy", "Your name", "Buddy's name", "Weigh-In"}; private static final int S_MEAL = 4, S_HUE = 7, S_FOOD = 8, S_YOU = 9, S_NAME = 10, S_LINK = 11;
    private static final int[] SORDER = {0, S_HUE, 1, 2, 3, S_FOOD, S_YOU, S_NAME, S_LINK, S_MEAL, 5, 6};
    private int[] sets() { boolean any = s.coach; int n = 0; int[] r = new int[SORDER.length]; for (int x : SORDER) if (x == S_HUE ? s.you : x != S_YOU && x != S_NAME || any) r[n++] = x; return Arrays.copyOf(r, n); }
    int setAt(int id) { int[] m = sets(); for (int i = 0; i < m.length; i++) if (m[i] == id) return i; return 0; }
    private String setting(int id) {
        switch (id) { case 0: return Material.THEMES[Material.theme(s.you, s.dark)]; case S_HUE: return Material.HUES[s.hue]; case 1: return softOn() ? "On" : "Off"; case 2: return s.bar == 1 ? "Phone's" : "App's"; case 3: return gone ? "Paused" : Plan.LEVEL[s.level]; case S_LINK: return !s.link ? "Off" : s.kilos.isEmpty() ? "Not found" : "Linked"; case S_MEAL: return host.key().isEmpty() ? "Set up" : "Connected";
            case S_FOOD: return s.coach ? "On" : "Off"; case S_YOU: return s.chat.you.isEmpty() ? "Not set" : s.chat.you; case S_NAME: return s.chat.name.isEmpty() ? "Not set" : s.chat.name; default: return ""; }
    }
    private void drawSettings() {
        title("Settings", null); int[] all = sets(); row = Math.min(row, all.length - 1); float rh = 31, y0 = 28.5f, view = H - 20 - y0; follow(row * rh, rh, view, all.length * rh); g.clip(0, y0, W, view);
        for (int i = 0; i < all.length; i++) field(SET[all[i]], setting(all[i]), y0 + i * rh - scroll, rh, row == i, i, all[i] == 0 || all[i] == 2 || all[i] == S_HUE || all[i] == S_FOOD || all[i] == S_LINK);
        scrollbar(y0, view, all.length * rh); g.unclip(); int id = all[row]; footer(id == S_HUE ? "From phone follows its wallpaper" : id == S_FOOD ? "Texts you, and is there to chat" : id == S_YOU ? "What your buddy calls you" : id == S_NAME ? "Make it someone you like" : id == S_LINK ? "Shows your weights from that app" : "OK: choose \u00b7 Back: return");
    }
    private void settingsKey(int k) {
        if (k == BACK) { go(MORE); row = menuAt(9); return; } int[] all = sets(); int id = all[Math.min(row, all.length - 1)]; boolean flip = k == OK || k == LEFT || k == RIGHT;
        if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(all.length - 1, row + 1);
        else if (id == 0 && flip) { theme(k == LEFT ? -1 : 1); saved(); }
        else if (id == S_HUE && flip) { s.hue = Dates.mod(s.hue + (k == LEFT ? -1 : 1), Material.HUES.length); saved(); }
        else if (id == S_FOOD && flip) { if (s.coach) { s.coach = false; saved(); } else coachOn(); }
        else if (id == S_LINK && flip) { s.link = !s.link; saved(); weigh(); if (s.link && s.kilos.isEmpty()) info("No weights found", "Weigh-In 2.1 or newer shares them with this app. Once it's on this phone with a weigh-in or two, they show up here by themselves."); }
        else if (id == S_YOU || id == S_NAME) { if (k == OK) askName(id == S_YOU ? Chat.YOU : Chat.COACH); }
        else if (id == 2 && (k == OK || k == LEFT || k == RIGHT)) switchBar();
        else if (k == OK) { if (id == 1) guide.setUp(false); else if (id == 3) openNotify(SETTINGS); else if (id == 5) guide.tour(); else if (id == 6) about(); else if (host.key().isEmpty()) connect(SETTINGS); else box(A_FORGET, "Gemini is connected", "It looks at your meal photos. Your key is kept locked on this phone. You can remove it or use a different one.", "Keep", "Remove", "Change"); }
    }
    // ---------------------------------------------------------------- notifications: one plan for everything
    private int noteBack = SETTINGS;
    private void openNotify(int f) { noteBack = f; go(NOTIFY); }
    private void noted() { if (gone) coachOn(); s.offered = true; saved(); host.remind(notes()); }
    static final int N_LEVEL = 0, N_MEALS = 1, N_TIME = 2, N_WRAP = 5, N_RECAP = 6, N_FROM = 7, N_TO = 8, N_SHOW = 9;
    private int[] noteRows() { if (s.level == Plan.OFF) return new int[]{N_LEVEL}; int n = 0; int[] r = new int[10]; r[n++] = N_LEVEL; r[n++] = N_MEALS; for (int i = 0; i < s.times.length; i++) r[n++] = N_TIME + i; if (s.coach && s.level > Plan.QUIET) r[n++] = N_WRAP; if (s.coach) r[n++] = N_RECAP; r[n++] = N_FROM; r[n++] = N_TO; r[n++] = N_SHOW; return Arrays.copyOf(r, n); }
    int noteAt(int id) { int[] m = noteRows(); for (int i = 0; i < m.length; i++) if (m[i] == id) return i; return 0; }
    private void notifyKey(int k) {
        int[] l = noteRows(); int id = l[Math.min(row, l.length - 1)], d = k == LEFT ? -1 : 1;
        if (k == BACK) { int b = noteBack; go(b); row = b == FAST ? 5 : b == KETO ? 4 : setAt(3); return; } if (k == UP) { row = Math.max(0, row - 1); return; } if (k == DOWN) { row = Math.min(l.length - 1, row + 1); return; } if (k != LEFT && k != RIGHT && k != OK) return;
        if (id == N_SHOW) { if (k == OK) { s.looks = (s.looks + 1) % 1000000; saved(); String[] w = Words.sample(s, host.now()); host.show(w[0], w[1]); } return; }
        if (id == N_LEVEL) { s.level = Dates.mod(s.level + d, 4); if (s.level == Plan.QUIET && s.times.length > 1) s.times = Reminder.resize(s.times, 1); } else if (id == N_MEALS) s.times = Reminder.resize(s.times, Dates.mod(s.times.length + d, s.level == Plan.QUIET ? 2 : 4));
        else if (id < N_WRAP) { int[] t = s.times.clone(); int n = t.length, i = id - N_TIME, v = t[i]; boolean taken; do { v = Dates.mod(v + d * 15, 1440); taken = false; for (int j = 0; j < n; j++) if (j != i && t[j] == v) taken = true; } while (taken); t[i] = v; Arrays.sort(t); s.times = t; row = N_TIME + Arrays.binarySearch(t, v); }
        else if (id == N_WRAP) { int v = Praise.on(s) ? s.wrapAt + (k == LEFT ? -30 : 30) : k == LEFT ? 1410 : 1080; if (v < 1080 || v > 1410) s.wrap = 2; else { s.wrap = 1; s.wrapAt = v; } } else if (id == N_RECAP) s.recap = Dates.mod(s.recap + 1 + d, 8) - 1;
        else if (id == N_FROM) s.noteFrom = Dates.mod(s.noteFrom + d * 30, 1440); else s.noteTo = Dates.mod(s.noteTo + d * 30, 1440); noted();
    }
    /** What's coming up, so nobody has to guess what the setting does. */
    private String coming() { int now = host.now(), n = 0; StringBuilder b = new StringBuilder(); for (Plan.Event e : Plan.all(s, now)) if (e.at > now && e.at < now + 1440 && n < Plan.CAP[s.level]) b.append(n++ == 0 ? "\nNext: " : ", then ").append(e.what()).append(" at ").append(Reminder.clock(Dates.mod(e.at, 1440))); return n == 0 ? "" : b.append(".").toString(); }
    private void drawNotify() {
        title("Notifications", null); int[] l = noteRows(); row = Math.min(row, l.length - 1); int id = l[row];
        String t = id == N_LEVEL ? Plan.about(s) + coming() : id == N_MEALS ? s.times.length == 0 ? "Your buddy picks the times that fit your day" + (s.fasting ? " and your eating window." : ".") + " Left and right choose your own instead." : "You choose the times. If that meal's already in the log, it stays quiet." : id < N_WRAP ? "Left and right change the time." : id == N_WRAP ? "A well done when you met your food goals, or came close. On other days it stays quiet." : id == N_RECAP ? "Once a week: what went well, and one small thing to try." : id < N_SHOW ? s.noteFrom == s.noteTo ? "Same time for both means any time of day." : "Nothing is sent outside these hours, except at times you chose yourself. For night shifts, the end can be earlier than the start." : "Sends one now, so you can see what they look like.";
        List<String> tl = wrap(g, t, W - 20, 13); float rh = 29, y0 = 28.5f, view = H - 20 - y0, total = l.length * rh + 12 + tl.size() * 17; follow(row * rh, rh, view, total); if (row == l.length - 1) scroll = Math.max(0, total - view); if (row == 0) scroll = 0; g.clip(0, y0, W, view); float y = y0 - scroll;
        for (int i = 0; i < l.length; i++, y += rh) { int x = l[i]; String n = x == N_LEVEL ? "How often" : x == N_MEALS ? "Meal check-ins" : x < N_WRAP ? Reminder.PART[Reminder.part(s.times[x - N_TIME])] : new String[]{"End of the day", "Weekly look back", "Not before", "Not after", "Show me one now"}[x - N_WRAP], v = x == N_LEVEL ? Plan.LEVEL[s.level] : x == N_MEALS ? s.times.length == 0 ? "Automatic" : s.times.length + " a day" : x < N_WRAP ? Reminder.clock(s.times[x - N_TIME]) : x == N_WRAP ? Praise.on(s) ? Reminder.clock(s.wrapAt) : "Off" : x == N_RECAP ? s.recap < 0 ? "Off" : Words.DAYS[s.recap] : x == N_FROM ? Reminder.clock(s.noteFrom) : x == N_TO ? Reminder.clock(s.noteTo) : ""; field(n, v, y, rh, row == i, i, x != N_SHOW); }
        y += 6; for (String q : tl) { y += 17; g.text(q, 10, y, 13, false, SUB, Gfx.LEFT); } scrollbar(y0, view, total); g.unclip(); footer(id == N_SHOW ? "OK: see what they look like" : "\u2039 \u203a: change \u00b7 Back: return");
    }

    // ---------------------------------------------------------------- soft keys and the tour
    static final int SOFT = 20;      // SOFT + 0, 1, 2: left, middle, right
    boolean softOn() { return s.soft == 1 || s.soft == 0 && host.softKeys(); }
    /** A soft key was pressed, so there clearly are some. */
    void softSeen() { if (!softOn() && !guide.on()) { s.soft = 1; saved(); } }
    // Whose bar the words go on. The app's own by default, and the phone's empty one is hidden. Or the phone's, if the user likes that better.
    /** The phone's own bar should be on screen. */
    boolean phoneBar() { return s.bar == 1 && softOn() && host.phoneBar(); }
    /** The words are on the phone's bar, so the app doesn't draw them. While typing, that bar belongs to the keyboard. */
    private boolean onPhone() { return phoneBar() && !editing(); }
    private float barHeight() { return softOn() && !onPhone() ? Guide.BAR : 0; }
    private int hot() { return dlg != null ? -1 : screen == HOME ? bar : -1; }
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
    /** Labels while a question is showing. */
    private static String[] choices(String[] b) { return b.length == 1 ? new String[]{"", b[0], ""} : b.length == 2 ? new String[]{b[0], "OK", b[1]} : b; }
    private void afterSetup() { guide.tour(); }
    /** What the soft keys do. None of them ever goes back or cancels: the phone has a Back key for that. */
    String[] labels() {
        if (dlg != null) return choices(dlg.buttons);
        switch (screen) {
            case HOME: return new String[]{"Scan", "Search", "More"};
            case CHAT: return s.chat.asking > 0 ? new String[]{"", "Save", ""} : new String[]{"", s.chat.replies.isEmpty() ? "" : s.chat.replies.get(s.chat.row).go ? "Open" : "Send", s.chat.replies.isEmpty() || gone || !s.chat.met || deep == 1 ? "" : "More"};
            case FOOD: return new String[]{edit != null && typed.isEmpty() ? "Remove" : "Point ( . )", edit == null ? "Add" : "Save", ""};
            case SEARCH: return new String[]{swap < 0 ? "Scan" : "", pick < 0 ? "Next" : "Choose", ""};
            case NAME: return new String[]{"", "Save", ""};
            case FIND: return new String[]{"", pick < 0 ? "Next" : "Ask", ""};
            case WATER: return new String[]{s.water ? "Add one" : "", s.water ? "Change" : "Turn on", ""};
            case NEED: return new String[]{"", !typed.isEmpty() ? "Save" : row == 7 ? "Use it" : row < 3 ? "Next" : "Change", ""};
            case SCAN: return new String[]{"Light", typed.length() >= 6 ? "Look up" : typed.isEmpty() ? "Meal photo" : "", ""};
            case MEAL: return new String[]{"Light", "Take photo", ""};
            case PLATE: return new String[]{"Add all", !typed.isEmpty() ? "Save" : row == plate.size() ? "Search" : row == plate.size() + 2 ? "Add all" : "Change", ""};
            case CONNECT: return new String[]{"", checking ? "" : step == 0 ? "Start" : step == 2 ? "Help" : address == null ? "Try again" : "Next", ""};
            case GOALS: return new String[]{"Work it out", row >= 4 ? "Choose" : "Save", ""};
            case FAST: return new String[]{s.fasting ? "Stages" : "", s.fasting ? "Choose" : "Turn on", ""};
            case KETO: return new String[]{s.keto ? "Progress" : "", s.keto ? "Choose" : "Turn on", ""};
            case PROGRESS: return new String[]{"Period", !progress.chart() ? "" : progress.pick < 0 ? "Look closer" : "Open", s.coach && !gone ? "Ask buddy" : ""};
            case FORM: return new String[]{row >= 1 && row <= 6 ? "Point ( . )" : "", row == 0 ? "Name it" : row == 7 ? "Save" : "Next", ""};
            case FITS: return new String[]{"", fits.isEmpty() ? "" : "Choose", ""};
            case OWN: return new String[]{"Add new", s.own.isEmpty() ? "" : "Choose", ""};
            case WAIT: return new String[]{"", "", ""};
            case HOURS: return new String[]{"", "Change", ""};
            case NOTIFY: return new String[]{"", noteRows()[Math.min(row, noteRows().length - 1)] == N_SHOW ? "Show me" : "Change", ""};
            case STAGES: return new String[]{"Earlier", "Later", ""};
            default: return new String[]{"", "Choose", ""};
        }
    }
    private void softPress(int i) {
        if (i == 2 && labels()[2].isEmpty()) return; int k = OK;
        switch (screen) {
            case CHAT: if (i == 0) return; if (i == 1) chatKey(k); else { groups(); saved(); } return;
            case HOME: if (i == 2) go(MORE); else homeKey(i == 0 ? STAR : POUND); return;
            case FOOD: if (i == 0) foodKey(edit != null && typed.isEmpty() ? POUND : STAR); else foodKey(k); return;
            case SEARCH: if (i == 0 && swap >= 0) return; if (i == 0) { ask++; host.closeEditor(); openScan(); } else editKey(k); return;
            case NAME: case FIND: if (i == 1) editKey(k); return;
            case WATER: if (i == 0) { if (s.water) drink(); } else if (i == 1) waterKey(k); return;
            case SCAN: if (i == 0) host.light(); else scanKey(k); return;
            case MEAL: if (i == 0) host.light(); else mealKey(k); return;
            case PLATE: if (i == 0) plateKey(POUND); else plateKey(k); return;
            case GOALS: if (i == 0) { typed = ""; if (row == 4) goalKey(OK); else row = 4; } else goalKey(k); return;
            case FAST: if (i > 0) fastKey(k); else if (s.fasting) openStages(); return;
            case KETO: if (i > 0) ketoKey(k); else if (s.keto) openProgress(KETO, Progress.NET); return;
            case PROGRESS: if (i == 0) progress.next(); else if (i == 1) progress.key(OK); else { int q = progress.question(); openChat(0, null, 0, PROGRESS); if (s.chat.met && s.chat.asking == 0) { s.chat.tells(Advice.ask(q), host.now()); answer(q); saved(); } } return;
            case FORM: if (i == 0) formKey(STAR); else formKey(OK); return;
            case MORE: if (i > 0) moreKey(k); return;
            case SETTINGS: if (i > 0) settingsKey(k); return;
            case OWN: if (i == 0) openForm(0); else key(k); return;
            case LISTS: if (i > 0) listsKey(k); return;
            case STAGES: stagesKey(i == 0 ? LEFT : RIGHT); return;
            case WAIT: return;
            default: if (i > 0) key(k);
        }
    }
    private Data real; private boolean demoScan;
    private void ate(int d, int hm, String n, String u, double kc, double p, double c, double f, double fib) { Data.Entry e = new Data.Entry(); e.at = d * 1440 + hm; e.meal = mealAt(e.at); e.name = n; e.unit = u; e.kcal = kc; e.protein = p; e.carbs = c; e.fat = f; e.fiber = fib; s.add(e); }
    @Override public void tourBegin() {
        real = s; real.tour = false; host.save(real.toCsv()); s = new Data(); copyLook(real, s); dlg = null; int t = today(); day = t;
        for (int d = t - 6; d < t; d++) { ate(d, 480, "Oatmeal", "1 bowl", 300 + d % 3 * 40, 10, 54, 5, 8); ate(d, 740, "Turkey sandwich", "1 sandwich", 480, 32, 45, 18, 5); ate(d, 1110, "Spaghetti and meatballs", "2 cups", 720 + d % 4 * 60, 38, 80, 26, 7); }
        ate(t, 480, "Oatmeal with berries", "1 bowl", 310, 10, 56, 6, 9); ate(t, 750, "Chicken wrap", "1 wrap", 520, 36, 48, 20, 6);
    }
    @Override public void tourEnd() { s = real; dlg = null; day = today(); found.clear(); plate.clear(); food = null; edit = null; go(HOME); }
    @Override public int tourSteps() { return 20; }
    @Override public Guide.Step tourShow(int i) {
        boolean k = softOn(); go(HOME);
        switch (i) {
            case 0: return new Guide.Step("A quick look around", "This is a made-up day, so nothing here is yours. Your own log is safe.");
            case 1: return new Guide.Step("Your day so far", "What you've eaten and what's left, with protein, carbs and fat. Left and right change the day, and OK shows your progress.").at(0);
            case 2: if (k) return new Guide.Step("Your three keys", "These words match the keys right under the screen, and they change as you go. Here you can scan a barcode, search for a food, or see everything else. The 0 key texts Nutrition Buddy.").keys();
                return new Guide.Step("Your shortcuts", "The * key scans a barcode, # searches for a food and 0 texts Nutrition Buddy. Go all the way down for More, which has everything else.").at(1000, 1001, 1002);
            case 3: go(SCAN); return new Guide.Step("Scan a barcode", "Hold it about a hand away. Hundreds of thousands of foods are kept on your phone, so you don't need a signal. " + (k ? "The left key" : "The # key") + " turns on a light.").area(new float[]{0, 29, 240, 110});
            case 4: serve(Arrays.asList(guess(demo("Chicken breast, grilled", "100 g", 100, 165, 31, 0, 3.6f, 0), 130), guess(demo("Rice, white, cooked", "100 g", 100, 130, 2.7f, 28, .3f, .4f), 160), guess(demo("Broccoli, steamed", "100 g", 100, 35, 2.4f, 7.2f, .4f, 3.3f), 85)));
                return new Guide.Step("Or photograph your meal", "On the scan screen, " + (k ? "the middle key" : "OK") + " takes you there. Google's Gemini guesses the foods, and nothing is logged until you fix them and say yes.").at(1, 2);
            case 5: go(SEARCH); typed = "banana"; pick = -1; looking = false; found.clear(); found.add(demo("Banana, raw", "1 medium (118 g)", 118, 89, 1.1f, 22.8f, .3f, 2.6f)); found.add(demo("Banana bread", "1 slice (60 g)", 60, 326, 4.3f, 54.6f, 10.5f, 1.1f)); return new Guide.Step("Or search for it", "Type a few letters, go down to the right one and press OK.").at(0, 1).area(new float[]{3, 31, 234, 42});
            case 6: openFood(demo("Banana, raw", "1 medium (118 g)", 118, 89, 1.1f, 22.8f, .3f, 2.6f), null); return new Guide.Step("How much did you have?", "Type a number, or use left and right. A good guess is fine. The calories below change as you go.").at(0, 1);
            case 7: row = head(); return new Guide.Step("What you've eaten", "Everything is listed by meal. OK on a food lets you change or remove it.").at(head(), head() + 1);
            case 8: go(MORE); row = 0; return new Guide.Step("Your goals", "Set your calories and let the app work out the rest, or type your own numbers.").at(0);
            case 9: go(MORE); row = 1; return new Guide.Step("Fasting, keto and water", "These are extras, and they start turned off. Turn one on and Nutrition Buddy takes it into account in the same chat, without sending more messages. Water is just a count of your glasses.").at(1, 2, 3);
            case 10: s.fasting = true; s.hours(1200, 900); go(HOURS); return new Guide.Step("Your fasting hours", "Choose when your fast starts and ends. The rest of the day is your eating window.").at(0, 1, 2);
            case 11: s.fasting = true; s.log.clear(); s.hours(host.now() - 700, 900); go(FAST); return new Guide.Step("While you fast", "The bar shows how far you are, from sugar to fat. Nutrition Buddy has something new each time you look. In your eating window, it shows how long is left to eat.").area(new float[]{4, 30, 232, 108});
            case 12: openStages(); return new Guide.Step("Each stage explained", "Left and right go through the stages. The hours are typical, and everyone is a little different.").area(new float[]{4, 30, 232, 71});
            case 13: go(MORE); row = menuAt(4); return new Guide.Step("Can't find a food?", "Copy the numbers from its label once, and it's there for next time.").at(row);
            case 14: go(MORE); row = menuAt(7); return new Guide.Step("Keep a backup", "Export saves your log as a file in Downloads. Restore brings it back.").at(row, row + 1);
            case 15: if (!s.any(today() - 1)) for (int b = 6; b > 0; b--) { Data.Entry e = new Data.Entry(); e.at = (today() - b) * 1440 + 780; e.name = "Chicken wrap"; e.meal = 1; e.kcal = 1500 + b * 37 % 100 * 5; e.protein = 90 + b * 3; e.carbs = 180; e.fat = 60; s.add(e); } changes++; openProgress(HOME, Progress.CAL); return new Guide.Step("My progress", "Left and right go through the pages, and 1 to 5 choose a week, a month or longer. OK steps into the chart, to open any day in it.").area(new float[]{3, 29, 234, 172});
            case 16: go(CHAT); { Chat c = s.chat; c.met = true; c.open(0); if (c.log.isEmpty()) c.says("Hi! How's your day going?", host.now()); usual(); } return new Guide.Step("Text your buddy", "Press 0 on the main screen any time, and choose what to say with OK or its number. It knows what you've logged, and if you're fasting or on keto.").at(0, 1, 2, 3, 4);
            case 17: s.level = Plan.NORMAL; openNotify(SETTINGS); return new Guide.Step("How often I write", "Choose Off, Quiet, Normal or Chatty. Normal is two or three on most days, and it skips what you've already done.").at(0);
            case 18: go(SETTINGS); return new Guide.Step("Settings", "Themes, notifications, meal photos, your soft keys and this tutorial are here. You can also tell Nutrition Buddy your name.").at(0, 1, 2, 3, 4, 5, 6, 7);
            default: return new Guide.Step("That's everything", "Try adding the last thing you ate. A missed meal or a big day is okay, you can always pick it up again.");
        }
    }
    private static Meal.Item guess(Food f, double g) { Meal.Item x = new Meal.Item(); x.food = f; x.grams = g; return x; }
    private static Food demo(String n, String portion, float gr, float kc, float p, float c, float f, float fib) { Food x = new Food(); x.name = n; x.kcal = kc; x.protein = p; x.carbs = c; x.fat = f; x.fiber = fib; x.portion(portion, gr); return x; }
    private void about() {
        box(A_ABOUT, "Nutrition Buddy " + VERSION, "Part of T9Tools by riddlesdumbapps\n\nFood data: Open Food Facts (ODbL) and USDA, packed by CodeJetNet. People enter much of it, so check the label if a number looks off. Meal photos are read by Google's Gemini and are only estimates. Not medical advice.", "OK");
    }
    void exported(String where) { if (where == null) info("Not saved", "The file wasn't saved. Your log in the app is fine."); else info("Backup saved", "Saved to " + where); host.redraw(); }
    void picked(String t) {
        if (t == null) info("Couldn't open it", "No file was read. Your log is fine.");
        else { incoming = Data.fromCsv(t); if (incoming.log.isEmpty() && incoming.own.isEmpty()) info("Nothing found", "That file doesn't look like a Nutrition Buddy backup."); else box(A_RESTORE, "Restore this file?", "It has " + incoming.log.size() + " logged foods. They'll be added to what you have" + (incoming.goals ? ", and your goals will come from the file." : "."), "Cancel", "Restore"); }
        host.redraw();
    }
    private void listsKey(int k) {
        if (k == BACK) go(MORE); else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(2, row + 1);
        else if (row == 2 && (k == OK || k == LEFT || k == RIGHT)) { s.online = !s.online; saved(); }
        else if (k == OK) { which = row; box(A_REFRESH, "Check for updates?", "If there's a newer " + (row == 0 ? "Canadian" : "American") + " list it will download about " + (row == 0 ? "15" : "80") + " MB. Wi-Fi is best. Your log isn't touched.", "Not now", "Check").sel = 1; }
    }

    // ---------------------------------------------------------------- drawing
    private Gfx g; private float W, H;
    void draw(Gfx gg) {
        g = s.you ? material().on(gg) : s.dark ? new Dark(gg) : gg; W = g.width(); H = high(); taps.clear(); g.rect(0, 0, W, H, WHITE);
        if (guide.on() && !guide.touring()) { guide.drawSetup(g); return; }
        switch (screen) {
            case HOME: drawHome(); break; case FOOD: drawFood(); break; case SEARCH: case NAME: case FIND: drawEdit(); break; case SCAN: drawScan(); break;
            case MORE: title("More", null); { int[] m = menu(); String[] n = new String[m.length]; for (int i = 0; i < n.length; i++) n[i] = MENU[m[i]]; row = Math.min(row, n.length - 1); rows(n, null, "OK: open"); } break;
            case GOALS: drawGoals(); break; case FAST: drawFast(); break; case PROGRESS: progress.draw(g, H); break; case WATER: drawWater(); break; case NEED: drawNeed(); break; case FORM: drawForm(); break; case OWN: drawOwn(); break; case LISTS: drawLists(); break;
            case NOTIFY: drawNotify(); break; case STAGES: drawStages(); break; case HOURS: drawHours(); break;
            case SETTINGS: drawSettings(); break;
            case CHAT: if (s.chat.asking > 0) s.chat.drawName(g, Coach.JOB); else s.chat.draw(g, Coach.JOB, chatSub(), softOn() ? H : H - 20, host.now(), taps); if (!softOn()) footer(s.chat.asking > 0 ? "OK: save" : "1 to " + s.chat.replies.size() + ": say it \u00b7 0: find a question"); break;
            case MEAL: drawMeal(); break; case PLATE: drawPlate(); break; case CONNECT: drawConnect(); break; case KETO: drawKeto(); break; case FITS: drawFits(); break;
            default: title("One moment", null); float wy = para(waiting == null ? "" : waiting + "...", H / 2 - 40, 15, INK, true); if (looking()) para("A full plate can take up to a minute. The screen stays on, so just leave the phone open.", wy + 8, 13, SUB, true); footer(looksAt != null ? "Back: stop" : "Back: leave this running");
        }
        if (guide.touring()) { guide.drawTour(g, taps, labels(), softOn(), !onPhone() && softOn()); return; }
        H = g.height() - barHeight();
        if (dlg != null) { taps.clear(); drawDialog(); }
        if (barHeight() > 0) { int n = taps.size(); Guide.bar(g, labels(), hot(), taps); for (int i = n; i < taps.size(); i++) taps.get(i)[4] += 1000; }
    }
    /** How things stand, in one line: the fast or the eating window, what's left of the carbs, and the calories while there's room. */
    private String chatSub() {
        int now = host.now(), t = today(); List<String> l = new ArrayList<String>(); if (s.fasting) { Window w = Window.at(s, now); l.add(w.fasting ? Fast.span(now - w.from) + " into your fast" : "Eating until " + brief(s.fastStart)); }
        if (s.keto) { double left = s.ketoLimit - s.net(t); l.add(left < -.05 ? Keto.g(-left) + " carbs over" : Keto.g(Math.max(0, left)) + " carbs left"); } if (l.size() < 2 && !s.on(t).isEmpty()) l.add(s.fasting || s.keto ? Data.big(s.sum(t)[0]) + " cal" : Data.big(s.sum(t)[0]) + " of " + Data.big(s.kcal) + " calories");
        StringBuilder b = new StringBuilder(); for (String x : l) b.append(b.length() == 0 ? "" : " \u00b7 ").append(x); return b.toString();
    }
    /** The height to draw in. The soft key labels take the place of the hint or buttons at the bottom, unless the hint still helps. */
    private float high() {
        if (!softOn()) return g.height(); float h = g.height() - barHeight();
        switch (screen) { case HOME: return h + 38; case CHAT: case GOALS: case FAST: case KETO: case FORM: case SEARCH: case NAME: case FIND: return h; default: return h + 20; }
    }
    String fit(String t, float w, float z, boolean b) { if (g.measure(t, z, b) <= w) return t; int lo = 1, hi = Math.max(1, t.length()); while (lo < hi) { int m = (lo + hi + 1) >>> 1; if (g.measure(t.substring(0, m) + "...", z, b) <= w) lo = m; else hi = m - 1; } return t.substring(0, Math.min(lo, t.length())).trim() + "..."; }
    void title(String t, String r) {
        float rw = r == null ? 0 : g.measure(r, 13, false) + 10;
        g.text(fit(t, W - 16 - rw, 17, true), 8, 20, 17, true, INK, Gfx.LEFT); if (r != null) g.text(r, W - 8, 20, 13, false, SUB, Gfx.RIGHT); g.line(0, 28, W, 28, 0.8f, LINE);
    }
    void footer(String t) { g.rect(0, H - 20, W, 20, WHITE); g.line(0, H - 20, W, H - 20, 0.8f, LINE); float z = 12; while (g.measure(t, z, false) > W - 8) z -= 0.25f; g.text(t, W / 2, H - 6, z, false, SUB, Gfx.CENTER); }
    private void button(float x, float y, float w, float h, String t, boolean on) {
        Material mt = Material.of(g); if (mt != null) { mt.button(x, y, w, h, t, 13.5f, on); return; }
        g.round(x, y, w, h, 5, on ? BLUE : WHITE); if (!on) g.outline(x, y, w, h, 5, 0.8f, 0xFF8A8A8A);
        float z = 13.5f; while (g.measure(t, z, true) > w - 6) z -= 0.5f; g.text(t, x + w / 2, y + h / 2 + 4.8f, z, true, on ? WHITE : INK, Gfx.CENTER);
    }
    private void card(float x, float y, float w, float h, boolean on) { g.round(x, y, w, h, 5, on ? WASH : WHITE); g.outline(x, y, w, h, 5, on ? 2.2f : 0.8f, on ? BLUE : LINE); }
    void meter(float x, float y, float w, float h, double part, int c) { g.round(x, y, w, h, h / 2, TRACK); if (part > 0) g.round(x, y, Math.max(h, w * (float) Math.min(1, part)), h, h / 2, c); }
    private float para(String t, float y, float z, int c, boolean mid) { for (String l : wrap(g, t, W - 20, z)) { y += z + 4; g.text(l, mid ? W / 2 : 10, y, z, false, c, mid ? Gfx.CENTER : Gfx.LEFT); } return y; }
    private void follow(float top, float h, float view, float total) { if (top - 22 < scroll) scroll = top - 22; if (top + h + 22 > scroll + view) scroll = Math.min(top, top + h + 22 - view); scroll = Math.max(0, Math.min(scroll, Math.max(0, total - view))); }
    private void scrollbar(float y0, float view, float total) { if (total <= view + 1) return; float b = Math.max(14, view * view / total); g.round(W - 3, y0 + (view - b) * scroll / (total - view), 2, b, 1, 0xFF9A9A9A); }
    void tapped(float x, float y, float w, float h, int id) { taps.add(new float[]{x, y, w, h, id}); }
    private void rowBox(float y, float h, boolean on, int id) { Material mt = Material.of(g); if (mt != null) mt.row(y, h, on); else if (on) g.rect(0, y, W, h, BLUE); else g.line(8, y + h, W - 8, y + h, 0.5f, HAIR); taps.add(new float[]{0, y, W, h, id}); }
    /** A setting: name on the left, value on the right, arrows when it can be changed with left and right. */
    private void field(String n, String v, float y, float h, boolean on, int id, boolean arrows) {
        rowBox(y, h, on, id); float by = y + h / 2 + 5; float nw = g.measure(n, 14, false);
        g.text(n, 10, by, 14, false, on ? WHITE : INK, Gfx.LEFT);
        String t = fit(v, W - 30 - nw - (on && arrows ? 22 : 0), 14, true); if (on && arrows) t = "\u2039 " + t + " \u203a";
        g.text(t, W - 10, by, 14, true, on ? WHITE : INK, Gfx.RIGHT);
    }
    private void rows(String[] n, String[] r, String foot) {
        float rh = 31, y0 = 28.5f, view = H - 20 - y0; follow(row * rh, rh, view, n.length * rh); g.clip(0, y0, W, view);
        for (int i = 0; i < n.length; i++) field(n[i], r == null ? "" : r[i], y0 + i * rh - scroll, rh, i == row, i, false);
        scrollbar(y0, view, n.length * rh); g.unclip(); footer(foot);
    }
    private String dayName(int d) { int t = today(); return d == t ? "Today" : d == t - 1 ? "Yesterday" : Dates.DOW[Dates.dow(d)] + ", " + Dates.nice(d, t); }
    private String left(double have, int goal, String u) { long d = Math.round(goal - have); return d >= 0 ? Data.big(d) + u + " left" : Data.big(-d) + u + " over"; }

    private void drawHome() {
        g.text(dayName(day), W / 2, 20, 17, true, INK, Gfx.CENTER); g.text("\u2039", 14, 21, 20, true, BLUE, Gfx.CENTER); if (day < today()) g.text("\u203a", W - 14, 21, 20, true, BLUE, Gfx.CENTER); g.line(0, 28, W, 28, 0.8f, LINE);
        List<Data.Entry> l = s.on(day); double[] t = s.sum(day); int[] goal = {s.protein, s.keto ? s.ketoLimit : s.carbs, s.fat}; if (s.keto) t[2] = s.net(day); int hd = head();
        float y0 = 28.5f, bh = 28, by = H - bh - 5, end = by - 5 - (s.coach ? 19 : 0), view = end - y0, c0 = 104, c1 = 44, eh = 37;
        float[] top = new float[l.size() + hd + 1]; top[0] = 0; top[1] = c0 + 5; for (int i = 2; i <= hd; i++) top[i] = top[i - 1] + (s.water && i == hd ? 33 : c1) + 5; for (int i = 0; i < l.size(); i++) top[i + hd + 1] = top[i + hd] + eh + (i == 0 || l.get(i).meal != l.get(i - 1).meal ? 19 : 0);
        float total = l.isEmpty() ? top[hd] + 44 : top[l.size() + hd]; row = Math.min(row, l.size() + hd - 1);
        follow(top[row], top[row + 1] - top[row], view, total); if (row == 0) scroll = 0;
        g.clip(0, y0, W, view); float o = y0 - scroll, y = o + 4; boolean a = bar < 0;
        card(6, y, W - 12, c0 - 4, a && row == 0); taps.add(new float[]{6, y, W - 12, c0 - 4, 0});
        String k = Data.big(t[0]); g.text(k, 14, y + 31, 30, true, INK, Gfx.LEFT);
        float kw = g.measure(k, 30, true); g.text("calories", 19 + kw, y + 31, 13, false, INK, Gfx.LEFT);
        g.text(left(t[0], s.kcal, ""), W - 14, y + 17, 13, true, INK, Gfx.RIGHT); g.text("of " + Data.big(s.kcal), W - 14, y + 31, 13, false, SUB, Gfx.RIGHT);
        meter(14, y + 39, W - 28, 9, t[0] / s.kcal, GREEN);
        float cw = (W - 28 + 8) / 3;
        for (int i = 0; i < 3; i++) { float x = 14 + i * cw; g.text(i == 1 && s.keto ? "Net carbs" : MACROS[i], x, y + 65, 12.5f, false, INK, Gfx.LEFT); String of = Data.big(t[i + 1]) + "/" + goal[i] + " g"; float z = 12.5f; while (z > 6 && g.measure(of, z, true) > cw - 4) z -= .5f; g.text(of, x, y + 81, z, true, INK, Gfx.LEFT); meter(x, y + 87, cw - 8, 5, goal[i] == 0 ? 0 : t[i + 1] / goal[i], MACRO[i]); }
        y = o + top[1] + 2; card(6, y, W - 12, c1, a && row == 1); taps.add(new float[]{6, y, W - 12, c1, 1});
        if (!s.fasting) { g.text("Fasting timer is off", 14, y + 18, 13.5f, true, INK, Gfx.LEFT); g.text("OK to see how it works", 14, y + 35, 12.5f, false, SUB, Gfx.LEFT); }
        else {
            int now = host.now(); Window w = Window.at(s, now); g.text(w.fasting ? "Fasting " + Fast.hm(now - w.from) : "Eating window", 14, y + 18, 13.5f, true, INK, Gfx.LEFT); g.text("until " + brief(w.fasting ? s.fastEnd : s.fastStart), W - 14, y + 18, 13, false, INK, Gfx.RIGHT);
            if (w.fasting) meter(14, y + 28, W - 28, 7, (now - w.from) / (double) (w.end - w.from), BLUE); else meter(14, y + 28, W - 28, 7, (now - w.end) / (double) (w.next - w.end), GREEN);
        }
        if (s.keto) {
            y = o + top[2] + 2; card(6, y, W - 12, c1, a && row == 2); taps.add(new float[]{6, y, W - 12, c1, 2}); double left = s.ketoLimit - t[2]; int kd = s.ketoDays(today());
            g.text(left >= 0 ? Keto.g(left) + " net carbs left" : Keto.g(-left) + " over your limit", 14, y + 18, 13.5f, true, INK, Gfx.LEFT); g.text("Keto", W - 14, y + 18, 13, false, SUB, Gfx.RIGHT);
            g.text(left < 0 ? day == today() ? "It's okay. OK for some help" : "That day went over" : kd > 1 ? kd + " days in a row under " + s.ketoLimit + " g" : "Aiming for under " + s.ketoLimit + " g a day", 14, y + 35, 12.5f, false, SUB, Gfx.LEFT);
        }
        if (s.water) { int id = hd - 1, n = s.water(day); y = o + top[id] + 2; card(6, y, W - 12, 33, a && row == id); taps.add(new float[]{6, y, W - 12, 33, id}); g.text("Water", 14, y + 15, 13.5f, true, INK, Gfx.LEFT); g.text(n + " of " + s.glasses + (n < s.glasses ? " \u00b7 9 adds one" : " \u00b7 well done"), W - 14, y + 15, 12.5f, false, SUB, Gfx.RIGHT); meter(14, y + 21, W - 28, 6, n / (double) s.glasses, C_PRO); }
        if (l.isEmpty()) { g.text(day == today() ? "Nothing logged yet today" : "Nothing logged", W / 2, o + top[hd] + 20, 14, true, INK, Gfx.CENTER); g.text("Scan a barcode or search to start", W / 2, o + top[hd] + 37, 12.5f, false, SUB, Gfx.CENTER); }
        for (int i = 0; i < l.size(); i++) {
            Data.Entry e = l.get(i); y = o + top[i + hd];
            if (i == 0 || e.meal != l.get(i - 1).meal) { g.text(Data.MEALS[e.meal], 10, y + 14, 13, true, SUB, Gfx.LEFT); y += 19; }
            boolean on = a && row == i + hd; rowBox(y, eh, on, i + hd);
            g.text(fit(e.name, W - 64, 14, false), 10, y + 16, 14, false, on ? WHITE : INK, Gfx.LEFT); g.text(Data.big(e.kcal), W - 10, y + 16, 14, true, on ? WHITE : INK, Gfx.RIGHT);
            g.text(fit(Fast.clock(e.at) + " \u00b7 " + e.amount(), W - 20, 12, false), 10, y + 31, 12, false, on ? WHITE : SUB, Gfx.LEFT);
        }
        scrollbar(y0, view, total); g.unclip();
        g.rect(0, end, W, H - end, WHITE); g.line(0, end, W, end, 0.8f, LINE); if (s.coach) g.text(s.water ? "0: text your buddy \u00b7 9: add water" : "Press 0 to text Nutrition Buddy", W / 2, end + 14, 12.5f, false, SUB, Gfx.CENTER); if (softOn()) return;
        String[] b = {"* Scan", "# Search", "More"}; float bw = (W - 20) / 3; for (int i = 0; i < 3; i++) { float x = 6 + i * (bw + 4); button(x, by, bw, bh, b[i], bar == i); taps.add(new float[]{x, by, bw, bh, 1000 + i}); }
    }

    private void drawFood() {
        title(edit == null ? "Add to log" : "Change this", null); float y = 32;
        List<String> n = wrap(g, food.name, W - 20, 15); if (n.size() > 2) { n = new ArrayList<String>(n.subList(0, 2)); n.set(1, fit(n.get(1) + "....", W - 20, 15, true)); }
        for (String l : n) { y += 16; g.text(fit(l, W - 16, 15, true), 10, y, 15, true, INK, Gfx.LEFT); }
        String sub = food.brand + (food.american ? (food.brand.isEmpty() ? "" : " \u00b7 ") + "American label" : ""); if (!sub.isEmpty()) { y += 15; g.text(fit(sub, W - 20, 12.5f, false), 10, y, 12.5f, false, SUB, Gfx.LEFT); }
        y += 6; g.line(8, y, W - 8, y, 0.5f, HAIR); float rh = 27; double c = count();
        String[] nm = {"How much", "Of", "Meal", "When"}, v = {typed.isEmpty() ? Data.num(kept) : typed, units.get(unit), Data.MEALS[meal], (at / 1440 == host.now() / 1440 ? "" : Dates.md((at - Dates.mod(at, 1440)) / 1440) + ", ") + Fast.clock(at)};
        for (int i = 0; i < 4; i++) { field(nm[i], v[i], y, rh, row == i, i, true); y += rh; }
        double m = c * unitG.get(unit) / 100; float room = H - 20 - y; y += Math.max(26, Math.min(40, room / 2 - (s.keto ? 18 : 8)));
        String k = Data.big(food.kcal * m); float kw = g.measure(k, 26, true), lw = g.measure("calories", 14, false), x0 = (W - kw - lw - 6) / 2;
        g.text(k, x0, y, 26, true, INK, Gfx.LEFT); g.text("calories", x0 + kw + 6, y, 14, false, INK, Gfx.LEFT);
        double net = Keto.net(food.carbs, food.fiber) * m; double[] q = {food.protein * m, s.keto && !Float.isNaN(food.carbs) ? net : food.carbs * m, food.fat * m}; float cw = W / 3;
        y += 19; for (int i = 0; i < 3; i++) { String t = (i == 1 && s.keto ? "Net" : MACROS[i]) + " " + (Double.isNaN(q[i]) ? "?" : one(q[i])) + "g"; float tz = 12.5f; while (g.measure(t, tz, false) > cw - 13) tz -= .25f; float tw = g.measure(t, tz, false), x = cw * i + (cw - tw - 9) / 2; g.dot(x + 3, y - 4, 3, MACRO[i]); g.text(t, x + 9, y, tz, false, INK, Gfx.LEFT); }
        if (s.keto) {
            double all = netWithout() + net; boolean ok = all <= s.ketoLimit + .05; y += 19;
            boolean unknown = Float.isNaN(food.carbs); ok &= !unknown; String v2 = unknown ? "Carbs aren't listed, so check the label" : ok ? "Fits. Leaves " + Keto.g(s.ketoLimit - all) + " net carbs" : "Takes you to " + Keto.g(all) + ", over your " + s.ketoLimit + " g"; float z = 13; while (g.measure(v2, z, true) > W - 12) z -= .25f;
            g.text(v2, W / 2, y, z, true, ok ? GREEN : AMBER, Gfx.CENTER);
            if (Float.isNaN(food.fiber) && food.carbs > 1 && H - 20 - y > 20) { y += 17; g.text("Fibre isn't listed, so all carbs count", W / 2, y, 12, false, SUB, Gfx.CENTER); }
        }
        if (H - 20 - y > 24) { String ex = extra("Fibre", food.fiber * m, "g") + extra("Sugar", food.sugar * m, "g") + extra("Sodium", food.sodium * m, "mg"); if (!ex.isEmpty()) g.text(fit(ex.substring(3), W - 16, 12, false), W / 2, y + 19, 12, false, SUB, Gfx.CENTER); }
        footer(edit == null ? "OK: add to log \u00b7 * for decimal" : "OK: save \u00b7 #: remove");
    }
    private static String one(double v) { return v >= 100 || Math.abs(v - Math.rint(v)) < .05 ? "" + Math.round(v) : String.format(Locale.US, "%.1f", v); }
    private static String extra(String n, double v, String u) { return Double.isNaN(v) ? "" : " \u00b7 " + n + " " + one(v) + u; }

    static final float[] FIELD = {8, 35, 224, 34};
    private void drawEdit() {
        title(screen == FIND ? "Find a question" : screen == SEARCH ? swap < 0 ? "Search foods" : swap < plate.size() ? "Swap for another food" : "Add another food" : "Name this food", null); boolean f = pick < 0;
        g.round(FIELD[0], FIELD[1], FIELD[2], FIELD[3], 5, f ? WASH : WHITE); g.outline(FIELD[0], FIELD[1], FIELD[2], FIELD[3], 5, f ? 2.2f : 0.8f, f ? BLUE : LINE);
        if (guide.touring()) g.text(typed, 16, 58, 17, false, INK, Gfx.LEFT);
        String help = screen == NAME ? "OK: save the name" : typed.trim().length() < 2 ? found.isEmpty() ? "Try banana, or a brand name" : "Recent foods, or start typing" : looking ? "Looking..." : found.isEmpty() ? "No match. Try fewer letters" : s.keto ? "Net carbs shown on the right" : "Down to choose, then OK";
        if (screen == FIND) help = typed.trim().isEmpty() ? "Try salt, tired or restaurant" : asks.isEmpty() ? "No match. Try another word" : "Down to choose, then OK";
        g.text(help, 10, 84, 13, false, SUB, Gfx.LEFT);
        if (screen == FIND) { float y = 91, rh = 30; int fit = Math.max(1, (int) ((H - 20 - y) / rh)), first = Math.max(0, Math.min(pick - fit + 2, asks.size() - fit)); for (int i = first; i < Math.min(asks.size(), first + fit); i++, y += rh) { rowBox(y, rh, i == pick, i); g.text(fit(asks.get(i).text, W - 20, 14, false), 10, y + 20, 14, false, i == pick ? WHITE : INK, Gfx.LEFT); } }
        if (screen == SEARCH) {
            float y = 91, rh = 35; int fit = Math.max(1, (int) ((H - 20 - y) / rh)), first = Math.max(0, Math.min(pick - fit + 2, found.size() - fit));
            for (int i = first; i < Math.min(found.size(), first + fit); i++, y += rh) {
                Food x = found.get(i); boolean on = i == pick; rowBox(y, rh, on, i); float gr = x.grams.isEmpty() ? 100 : x.grams.get(0);
                g.text(fit(x.name, W - 58, 14, false), 10, y + 15, 14, false, on ? WHITE : INK, Gfx.LEFT); g.text(s.keto ? Keto.g(serving(x)) : Data.big(x.kcal * gr / 100), W - 10, y + 15, 14, true, on ? WHITE : s.keto && serving(x) > s.ketoLimit - s.net(day) ? AMBER : INK, Gfx.RIGHT);
                String d = (x.brand.isEmpty() ? "" : x.brand + " \u00b7 ") + (x.portion.isEmpty() ? x.ml ? "100 ml" : "100 g" : neat(x.portion.get(0))) + (x.american ? " \u00b7 US" : ""); g.text(fit(d, W - 20, 12, false), 10, y + 30, 12, false, on ? WHITE : SUB, Gfx.LEFT);
            }
        }
        footer(typed.isEmpty() ? "Back: cancel" : "Back: erase a letter");
    }
    /** Room for the camera picture on a screen this tall. */
    float cameraHeight(float h) { return h - 29 - 62 - (softOn() ? barHeight() - 20 : 0); }
    private void drawScan() {
        title("Scan a barcode", null); float ch = cameraHeight(g.height()); g.rect(0, 29, W, ch, 0xFF202020);
        if (guide.touring()) { g.round(60, 48, 120, 72, 4, 0xFFFFFFFE); int[] w = {2, 1, 3, 1, 1, 2, 4, 1, 2, 3, 1, 1, 2, 1, 3, 2, 1, 4, 1, 2, 2}; float x = 72; for (int i = 0; i < w.length; i++) { if (i % 2 == 0) g.rect(x, 56, w[i] * 2, 50, 0xFF202021); x += w[i] * 2 + 1; } }
        float y = 29 + ch; g.text(typed.isEmpty() ? "Hold the barcode about a hand away" : typed, W / 2, y + 18, typed.isEmpty() ? 13 : 17, !typed.isEmpty(), INK, Gfx.CENTER);
        g.text(typed.isEmpty() ? "or type the number under it" : "OK: look it up", W / 2, y + 35, 12.5f, false, SUB, Gfx.CENTER); footer(typed.isEmpty() ? "OK: meal photo \u00b7 #: light \u00b7 Back: cancel" : "#: light \u00b7 Back: erase");
    }
    private void drawGoals() {
        title("Daily goals", null); int carb = s.keto ? s.ketoLimit : s.carbs; String[] n = {"Calories", "Protein", s.keto ? "Net carbs" : "Carbs", "Fat"}; int[] v = {s.kcal, s.protein, carb, s.fat}; float y = 29, rh = 31;
        for (int i = 0; i < 4; i++) { boolean on = row == i; field(n[i], (on && !typed.isEmpty() ? typed : Data.big(v[i])) + (i == 0 ? "" : " g"), y, rh, on, i, typed.isEmpty()); y += rh; }
        field("Work out my macros for me", "", y, rh, row == 4, 4, false); y += rh; field("Help me pick my calories", "", y, rh, row == 5, 5, false); y += rh + 4;
        int sum = s.protein * 4 + carb * 4 + s.fat * 9, d = sum - s.kcal; String x = "Your macros add up to " + Data.big(sum) + " calories" + (Math.abs(d) <= 60 ? ", a good match for your goal." : ", " + Data.big(Math.abs(d)) + (d > 0 ? " more" : " fewer") + " than your goal.");
        if (row == 4) x = s.keto ? "Sets a keto split: your carb limit, about 22% of calories from protein, and the rest from fat." : "Sets a balanced split: 25% of calories from protein, 45% from carbs and 30% from fat.";
        if (row == 5) x = "A few questions about you, and I'll suggest a calorie goal that fits.";
        para(x, y, 13, SUB, false); footer(row == 5 ? "OK: start" : row == 4 ? "OK: fill them in" : "Type a number, or \u2039 \u203a to nudge it");
    }
    private void drawFast() {
        int now = host.now(); Window w = Window.at(s, now); title("Fasting", !s.fasting ? null : w.fasting ? "Fasting window" : "Eating window"); float y0 = 28.5f, view = H - 20 - y0;
        if (!s.fasting) { float y = para("Choose when your fast starts and ends. You'll see which window you're in, what your body is doing, and get some cheering on.", y0 + 2, 14, INK, false); y += 12; field("Turn on the timer", "", y, 31, true, 0, false); footer("OK: turn on"); return; }
        int m = now - w.from, st = Fast.stage(m), goal = w.end - w.from; List<String> ab = wrap(g, w.fasting ? Fast.ABOUT[st] : (w.early ? "Your fast ended a little early, and that's fine." : "Your fast is done.") + " Your body is taking in energy again.", W - 20, 13),
            co = s.coach ? wrap(g, Fast.coach(s, now), W - 36, 13) : new ArrayList<String>(), ca = w.fasting && m >= 720 ? wrap(g, Fast.CARE, W - 20, 12) : new ArrayList<String>();
        boolean next = w.fasting && st + 1 < Fast.N && Fast.FROM[st + 1] * 60 < goal;
        float topH = 108 + ab.size() * 16 + (next || !w.fasting ? 17 : 0) + (co.isEmpty() ? 4 : co.size() * 16.5f + 26) + ca.size() * 15, rh = 29, total = topH + 7 * rh; follow(topH + row * rh, rh, view, total); if (row == 0 && topH + rh <= view) scroll = 0;
        g.clip(0, y0, W, view); float y = y0 - scroll;
        {
            g.text(Fast.hm(w.fasting ? m : w.next - now), W / 2, y + 32, 30, true, INK, Gfx.CENTER);
            g.text(w.fasting ? Fast.span(w.end - now) + " left, until " + Reminder.clock(s.fastEnd) : "left to eat, until " + Reminder.clock(s.fastStart), W / 2, y + 49, 13, false, SUB, Gfx.CENTER);
            if (w.fasting) stageBar(12, y + 56, W - 24, 11, m / 60f, goal / 60f); else meter(12, y + 56, W - 24, 11, (now - w.end) / (double) (w.next - w.end), GREEN);
            g.text(w.fasting ? "Stage " + (st + 1) + " of " + Fast.N : "Now", 10, y + 84, 12, false, SUB, Gfx.LEFT); g.round(10, y + 92, 9, 9, 2, w.fasting ? Fast.COLOR[st] : GREEN); g.text(w.fasting ? Fast.STAGE[st] : "Time to eat", 24, y + 101, 15, true, INK, Gfx.LEFT); float q = y + 103; for (String l : ab) { q += 16; g.text(l, 10, q, 13, false, INK, Gfx.LEFT); }
            if (next || !w.fasting) { q += 17; g.text(fit(next ? "Next: " + FastNote.low(Fast.STAGE[st + 1]) + ", in " + Fast.span(Fast.FROM[st + 1] * 60 - m) : "Next fast: " + Reminder.clock(s.fastStart) + " to " + Reminder.clock(s.fastEnd), W - 20, 12.5f, false), 10, q, 12.5f, false, SUB, Gfx.LEFT); }
            if (!co.isEmpty()) { q += 8; float h = co.size() * 16.5f + 12; g.round(8, q, W - 16, h, 6, WASH); for (int i = 0; i < co.size(); i++) g.text(co.get(i), 18, q + 17 + i * 16.5f, 13, false, INK, Gfx.LEFT); q += h; }
            q += 1; for (String l : ca) { q += 15; g.text(l, 10, q, 12, false, SUB, Gfx.LEFT); }
        }
        String[] n = {"I just ate", "Stages of a fast", "Hours", "My fasting progress", s.coach ? "Text Nutrition Buddy" : "Turn on your buddy", "Notifications", "Timer"}, v = {"", "", brief(s.fastStart) + " to " + brief(s.fastEnd), "", "", Plan.LEVEL[s.level], "On"}; y += topH;
        for (int i = 0; i < 7; i++) field(n[i], v[i], y + i * rh, rh, row == i, i, i == 6);
        scrollbar(y0, view, total); g.unclip(); String[] ft = {"OK: I ate, without logging what", "OK: what your body is doing", "OK: choose the start and end", "OK: see how it's going", "OK: ask about your fast", "OK: how often and when", "\u2039 \u203a: turn off"}; footer(ft[row]);
    }
    /** The stages from first bite to goal, each in its own colour as it's reached. */
    private void stageBar(float x, float y, float w, float h, float hours, float goal) {
        for (int i = 0; i < Fast.N && Fast.FROM[i] < goal; i++) {
            float a = Fast.FROM[i], b = i + 1 < Fast.N ? Math.min(goal, Fast.FROM[i + 1]) : goal, x0 = x + w * a / goal + (i > 0 ? 1 : 0), x1 = x + w * b / goal - (b < goal ? 1 : 0); g.round(x0, y, x1 - x0, h, 2, TRACK);
            float part = Math.max(0, Math.min(1, (hours - a) / (b - a))); if (part > 0) g.round(x0, y, Math.max(2, (x1 - x0) * part), h, 2, Fast.COLOR[i]);
        }
    }
    /** One stage at a time: when it comes, what happens, how it may feel and what helps. */
    private void drawStages() {
        title("Stages of a fast", stage + 1 + " of " + Fast.N); int now = host.now(), here, m; Window w = Window.at(s, now); m = w.fasting ? now - w.from : -1; here = m < 0 ? -1 : Fast.stage(m); float y0 = 28.5f, view = H - 20 - y0;
        float sw = (W - 20 + 2) / Fast.N; for (int i = 0; i < Fast.N; i++) { float x = 10 + i * sw; g.round(x, y0 + 9, sw - 2, i == stage ? 13 : 7, 2, Fast.COLOR[i]); if (i == here) g.dot(x + sw / 2 - 1, y0 + 28, 2.6f, INK); }
        float top = y0 + 33; String[] head = {"What your body is doing", "How it can feel", "What helps"}, text = {Fast.BODY[stage], Fast.FEEL[stage], Fast.HELP[stage]};
        String hrs = Fast.FROM[stage] == 0 ? "The first 2 hours" : stage + 1 < Fast.N ? "About " + Fast.FROM[stage] + " to " + Fast.FROM[stage + 1] + " hours" : "From about 20 hours";
        int from = w.fasting ? w.from : w.next, stop = w.fasting ? w.end : w.next + s.fastLen(), at = from + Fast.FROM[stage] * 60;
        String you = at >= stop ? "After your fast ends, so there's no need to go this far." : stage == here ? "You're here now." : stage < here ? "You've been through this one." : w.fasting ? "Starts in about " + Fast.span(at - now) + ", at " + Reminder.clock(Dates.mod(at, 1440)) + "." : "In your next fast, around " + Reminder.clock(Dates.mod(at, 1440)) + ".";
        List<List<String>> p = new ArrayList<List<String>>(); List<String> yl = wrap(g, you, W - 20, 13); float total = 44 + yl.size() * 16; for (String x : text) { List<String> l = wrap(g, x, W - 20, 13); p.add(l); total += 25 + l.size() * 16; }
        List<String> note = wrap(g, "Counted from the start of your fast, or from food you log after it. The hours are typical, and every body is different.", W - 20, 12); total += 14 + note.size() * 15; view = H - 20 - top; scroll = Math.max(0, Math.min(scroll, Math.max(0, total - view)));
        g.clip(0, top, W, view); float y = top - scroll; g.text(Fast.STAGE[stage], 10, y + 17, 17, true, INK, Gfx.LEFT); g.text(hrs, 10, y + 34, 13, false, SUB, Gfx.LEFT); y += 36; for (String l : yl) { y += 16; g.text(l, 10, y, 13, false, SUB, Gfx.LEFT); }
        for (int i = 0; i < 3; i++) { y += 23; g.text(head[i], 10, y, 13.5f, true, INK, Gfx.LEFT); y += 2; for (String l : p.get(i)) { y += 16; g.text(l, 10, y, 13, false, INK, Gfx.LEFT); } }
        y += 6; for (String l : note) { y += 15; g.text(l, 10, y, 12, false, SUB, Gfx.LEFT); }
        scrollbar(top, view, total); g.unclip(); footer("\u2039 \u203a: other stages" + (total > view + 1 ? " \u00b7 up and down: read" : " \u00b7 Back: return"));
    }
    private void drawKeto() {
        title("Keto", null); float y0 = 28.5f, view = H - 20 - y0;
        if (!s.keto) { float y = para("Keto mode counts your net carbs, warns you before you log something that would put you over, and helps you through it.", y0 + 2, 14, INK, false); y = para("Net carbs are carbs minus fibre.", y + 6, 14, INK, false); field("Turn on keto mode", "", y + 12, 31, true, 0, false); footer("OK: turn on"); return; }
        int t = today(), kd = s.ketoDays(t), hour = Dates.mod(host.now(), 1440) / 60; double net = s.net(t);
        List<String> ab = wrap(g, Keto.about(net, s.ketoLimit, kd), W - 20, 13), co = s.coach ? wrap(g, Keto.coach(net, s.ketoLimit, kd, s.fiber(t), hour, s.looks), W - 36, 13) : new ArrayList<String>();
        float topH = 92 + ab.size() * 16 + (co.isEmpty() ? 4 : co.size() * 16.5f + 26), rh = 29, total = topH + 6 * rh; follow(topH + row * rh, rh, view, total); if (row == 0 && topH + rh <= view) scroll = 0;
        g.clip(0, y0, W, view); float y = y0 - scroll; boolean over = net > s.ketoLimit + .05;
        g.text(Keto.g(net), W / 2, y + 32, 30, true, INK, Gfx.CENTER); g.text("net carbs today, of " + s.ketoLimit + " g", W / 2, y + 49, 13, false, SUB, Gfx.CENTER); meter(12, y + 56, W - 24, 9, net / s.ketoLimit, over ? C_CARB : GREEN);
        g.text(Keto.stage(net, s.ketoLimit, kd), 10, y + 85, 15, true, INK, Gfx.LEFT); float q = y + 87; for (String l : ab) { q += 16; g.text(l, 10, q, 13, false, INK, Gfx.LEFT); }
        if (!co.isEmpty()) { q += 8; g.round(8, q, W - 16, co.size() * 16.5f + 12, 6, WASH); for (int i = 0; i < co.size(); i++) g.text(co.get(i), 18, q + 17 + i * 16.5f, 13, false, INK, Gfx.LEFT); }
        String[] n = {"What fits me now", "Daily limit", "My carbs so far", s.coach ? "Text Nutrition Buddy" : "Turn on your buddy", "Notifications", "Keto mode"}, v = {"", s.ketoLimit + " g", "", "", Plan.LEVEL[s.level], "On"}; y += topH;
        for (int i = 0; i < 6; i++) field(n[i], v[i], y + i * rh, rh, row == i, i, i == 1 || i == 5);
        scrollbar(y0, view, total); g.unclip(); String[] ft = {"OK: ideas for your next bite", "\u2039 \u203a: 20 to 50 g of net carbs", "OK: see how it's going", "OK: ask about carbs and cravings", "OK: how often and when", "\u2039 \u203a: turn off"}; footer(ft[row]);
    }
    private void drawFits() {
        double left = s.ketoLimit - s.net(today()); title("What fits me now", left > 0 ? Keto.g(left) + " left" : null);
        if (fits.isEmpty()) { para(fitting ? "Looking..." : "You've used today's net carbs. Plain meat, fish and eggs have next to none, if you're still hungry.", H / 2 - 50, 14, SUB, true); footer("Back: return"); return; }
        float rh = 35, y0 = 28.5f, view = H - 20 - y0; follow(row * rh, rh, view, fits.size() * rh); g.clip(0, y0, W, view);
        for (int i = 0; i < fits.size(); i++) { Food x = fits.get(i); float y = y0 + i * rh - scroll; boolean on = i == row; if (y > H || y + rh < 0) continue; rowBox(y, rh, on, i); float gr = x.grams.isEmpty() ? 100 : x.grams.get(0);
            g.text(fit(x.name, W - 66, 14, false), 10, y + 15, 14, false, on ? WHITE : INK, Gfx.LEFT); g.text(Keto.g(serving(x)), W - 10, y + 15, 14, true, on ? WHITE : INK, Gfx.RIGHT);
            g.text(fit(Data.big(x.kcal * gr / 100) + " cal \u00b7 " + (x.portion.isEmpty() ? "100 g" : neat(x.portion.get(0))), W - 20, 12, false), 10, y + 30, 12, false, on ? WHITE : SUB, Gfx.LEFT); }
        scrollbar(y0, view, fits.size() * rh); g.unclip(); footer("Net carbs on the right \u00b7 OK: choose");
    }
    private void drawForm() {
        title("From the label", null); float y = 29, rh = Math.min(31, (H - 29 - 20) / 8f);
        field("Name", fName.isEmpty() ? "OK to type" : fName, y, rh, row == 0, 0, false); y += rh;
        for (int i = 0; i < 6; i++) { String u = i == 1 ? "" : " g"; field(FIELDS[i], (f[i].isEmpty() ? "\u2013" : f[i]) + (f[i].isEmpty() ? "" : u), y, rh, row == i + 1, i + 1, false); y += rh; }
        field("Save and log it", "", y, rh, row == 7, 7, false); y += rh;
        if (H - 20 - y > 40) para("Copy these for one serving, just as the label shows them." + (fCode > 0 ? " Barcode " + fCode + " will be remembered." : ""), y + 4, 13, SUB, false);
        footer(row == 0 ? "OK: type the name" : row == 1 ? "Grams in one serving, if you know it" : row == 7 ? "OK: save" : softOn() ? "Type the number from the label" : "Type the number \u00b7 * for decimal");
    }
    private void drawOwn() {
        title("Foods I added", null); if (s.own.isEmpty()) { para("Foods you add from a label, or that get looked up online, are kept here.", H / 2 - 50, 14, SUB, true); footer("Back: return"); return; }
        String[] n = new String[s.own.size()]; for (int i = 0; i < n.length; i++) n[i] = fit(s.own.get(i).title(), W - 20, 14, false); rows(n, null, "OK: log or delete");
    }
    boolean noRoom;      // the American list couldn't be unpacked
    private void drawLists() {
        title("Food list", null); Pack[] p = host.packs(); String[] n = {"Canadian foods", "American foods", "Look up missing foods"}, v = new String[3]; int c = 0;
        for (int i = 0; i < 2; i++) { v[i] = p[i] == null ? noRoom ? "Needs 80 MB free" : "Setting up" : Dates.nice(p[i].built, today()); if (p[i] != null) c += p[i].count; } v[2] = s.online ? "On" : "Off"; float y = 29;
        for (int i = 0; i < 3; i++) { field(n[i], v[i], y, 31, row == i, i, i == 2); y += 31; }
        para(row == 2 ? "When a barcode isn't on this phone, ask Open Food Facts online. Only the barcode number is sent." : Data.big(c) + " foods are stored on this phone, so scanning and search work with no connection.", y + 4, 13, SUB, false); footer(row == 2 ? "\u2039 \u203a: change" : "OK: check for a newer list");
    }
    private void drawDialog() {
        g.rect(0, 0, W, H, 0x8C000000); Dialog d = dlg; float m = 8, w = W - 16, in = 12, z = 14, lh = 18, bh = 28; List<String> ls = wrap(g, d.body, w - 2 * in, z);
        if (82 + ls.size() * lh > H - 8) { z = 12.5f; lh = 15.5f; ls = wrap(g, d.body, w - 2 * in, z); }
        Material mt = Material.of(g); float more = mt == null ? 0 : 4, h = 40 + more + ls.size() * lh + 42, y = Math.max(2, (H - h) / 2), tx = m + in; int tc = d.care ? AMBER : GREEN; boolean b = mt == null && (d.care || d.coach); if (mt != null) tx = mt.sheet(m, y, w, h, d.coach, d.care); else g.round(m, y, w, h, 7, WHITE);
        if (b) { g.round(m, y, w, 29, 7, tc); g.rect(m, y + 14, w, 15, tc); } float tz = 15.5f; while (tz > 13 && g.measure(d.title, tz, true) > m + w - in - tx) tz -= .25f; g.text(fit(d.title, m + w - in - tx, tz, true), tx, y + (mt == null ? 20 : 23), tz, true, b ? WHITE : INK, Gfx.LEFT);
        for (int i = 0; i < ls.size(); i++) g.text(ls.get(i), m + in, y + 47 + more + i * lh, z, false, INK, Gfx.LEFT);
        int n = d.buttons.length; float bw = (w - 16 - 5 * (n - 1)) / n; for (int i = 0; i < n; i++) { float x = m + 8 + i * (bw + 5); button(x, y + h - bh - 8, bw, bh, d.buttons[i], d.sel == i); taps.add(new float[]{x, y + h - bh - 8, bw, bh, i}); }
    }
    private static final Map<String, List<String>> WRAPPED = recent(160);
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
