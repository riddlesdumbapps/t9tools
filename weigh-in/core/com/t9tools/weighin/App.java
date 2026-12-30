package com.t9tools.weighin;

import java.util.*;

/** Every screen, driven only by D-pad, OK, Back and the number keys. */
final class App implements Guide.Owner {
    static final String VERSION = "2.1";
    static final int UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, OK = 14, BACK = 15, POINT = 16, DEL = 17;
    static final int MAIN = 0, LOG = 1, INSIGHTS = 2, SETTINGS = 3, CHART = 4, SETUP = 5, CHAT = 6;
    static final int INK = 0xFF000000, SUB = 0xFF444444, FAINT = 0xFFA8A8A8, WHITE = 0xFFFFFFFF, LINE = 0xFFC8C8C8,
            BLUE = 0xFF1B64BE, WASH = 0xFFE8F1FD, GREEN = 0xFF006C10, AMBER = 0xFFB34700, RED = 0xFFC22727;

    final Guide guide = new Guide(this, "Weigh-In"); final SoftKeys soft = new SoftKeys();
    final Host host;
    Store s;
    Stats st;
    int today, screen, focus, nav, day, range = 1, cursor, row, page;
    float scroll, maxScroll;
    String typed = "";
    Dialog dlg;
    private Store incoming;
    private final List<float[]> taps = new ArrayList<float[]>();   // x, y, w, h, code

    App(Host h) {
        host = h;
        String raw = h.load();
        s = Store.fromCsv(raw, true);
        today = h.today(); day = today;
        st = new Stats(s, today);
        screen = s.setup ? MAIN : SETUP;
        if (raw == null) s.tour = s.you = true; accent = h.accent(); System.arraycopy(s.keys, 0, soft.learned, 0, 3);
        logged = s.kg.size(); if (s.tour) { if (s.soft == 0) guide.setUp(true); else if (s.setup) guide.tour(); }
    }

    private int logged;      // how many weigh-ins there were at the last save
    private void saved() { if (guide.touring()) return; host.save(s.toCsv(false)); if (s.kg.size() != logged) replied(); logged = s.kg.size(); }
    /** The coach heard from you: a reply, or something in the log. */
    private void replied() { if (guide.touring()) return; Friend f = Friend.unpack(host.friend()); f.answered(host.now()); host.friend(f.pack()); }
    /** Said goodbye after days without an answer. Only turning the coach on again brings it back. */
    boolean gone;
    private void touch() {
        Friend f = Friend.unpack(host.friend()); int now = host.now(); if (!f.box.isEmpty()) { s.chat.deliver(f); saved(); } f.opened(now); gone = f.off; boolean tell = f.off && !f.told;
        if (tell) { f.told = true; f.was = s.remind ? 1 : 0; s.coach = s.remind = false; saved(); host.remind(false); } host.friend(f.pack());
        if (tell && dlg == null && typed.isEmpty() && s.setup) { dlg = box(D_CONFIRM, A_BACK, "Your coach is taking a break", "You were away for a while, so it stopped texting. Would you like it back?", "Not now", "Yes please"); dlg.sel = 1; }
    }
    private void coachOn() { Friend f = Friend.unpack(host.friend()); boolean bell = f.off && f.was == 1; f.back(host.now()); host.friend(f.pack()); gone = false; s.coach = true; if (bell) s.remind = true; saved(); if (bell) host.remind(true); }
    private void changed() { saved(); st = new Stats(s, today); }

    private boolean late;      // midnight passed while a weight was being typed, so it still belongs to the day it was started
    /** Moves to today after midnight. A day that was picked by hand stays. back: the app was just opened again, so half a number from another day goes. */
    private void newDay(boolean back) {
        int t = host.today(); boolean moved = t != today; if (moved) { late |= day == today; today = t; st = new Stats(s, today); }
        if (day > today) { day = today; late = false; }
        if (moved && back && dlg == null) typed = "";
        if (late && dlg == null && typed.isEmpty()) { day = today; late = false; }
    }
    /** The log couldn't be read and its spare copy was used. */
    void recovered() { if (guide.on()) return; saved(); if (dlg == null) info("Your log was repaired", "It couldn't be read, so I went back to the last spare copy. Any weigh-in you added after that copy was made may be missing."); }
    private boolean ringing;      // the reminder time is being changed. It's saved and set once, after the last press
    /** Called when the app is left. True when the reminder has to be set again. */
    boolean pause() { if (!ringing) return false; ringing = false; saved(); return s.remind; }

    /** Called when the app comes back to the front, in case the date has moved on. */
    void resume() {
        accent = host.accent(); newDay(true);
        // offered once, and not to someone whose weight is already on the low side
        if (!guide.touring()) touch();
        if (!guide.on() && s.setup && !s.offered && screen == MAIN && dlg == null && typed.isEmpty() && st.n > 0 && !(s.heightCm > 0 && s.bmi(st.last()) < 18.5)) {
            s.offered = true; saved(); dlg = box(D_CONFIRM, A_REMIND, "A gentle reminder?", "I can send one kind little notification a day when it's time to weigh in. It would come at " + Reminder.clock(s.remindAt) + ". You can change the time or turn it off in Settings.", "No thanks", "Yes please"); dlg.sel = 1;
        }
        host.redraw();
    }
    // ---------------------------------------------------------------- the look
    private Material mat; private int accent;
    /** The page behind everything, also for the parts the phone draws. */
    int page() { return s.you ? material().surface : s.dark ? Dark.PAGE : WHITE; }
    private Material material() { return mat = Material.get(mat, s.hue, accent, s.dark); }
    private void theme(int d) { int t = Dates.mod(Material.theme(s.you, s.dark) + d, 4); s.you = t > 1; s.dark = t % 2 == 1; }

    // ---------------------------------------------------------------- texting with the coach
    static final String JOB = "weigh-in coach";
    private static final int T_WEIGH = 100, T_DOING = 101, T_TIP = 102, T_NOT = 103, T_TIRED = 104, T_STRESS = 105, T_BUSY = 106, T_DOWN = 107, T_PAUSE = 108, T_INSIGHTS = 109, T_WEEK = 110;
    private int chatFrom = MAIN; private boolean nameOnly;
    /** The coach's notification was opened: the chat, with that message in it. */
    void fromCoach(String said, int at) {
        if (dlg != null && (dlg.act == A_BACK || dlg.act == A_NONE && dlg.kind != D_NUMBER)) dlg = null; if (guide.on() || dlg != null || !s.setup) return;
        if (!s.coach && !gone) { weighNow(); return; } day = today = host.today(); st = new Stats(s, today); typed = ""; openChat(said, at, MAIN); host.redraw();
    }
    private void welcome() { s.chat.says(s.chat.pick("I'm back! And so are you. No catching up needed, let's just carry on from here.", "Oh, I'm glad you're here" + s.chat.dear() + ". We start from today, nothing to make up for.", "Good to be back. How have you been?"), host.now()); if (s.chat.met) usual(); saved(); }
    private void openChat(String said, int at, int from) {
        Chat c = s.chat; int now = host.now(); chatFrom = from; nameOnly = false; open(CHAT); c.open(0);
        if (gone) { if (said != null) c.says(said, at); c.offer(Chat.say("Come back, coach", Chat.BACK), Chat.go("Not right now", Chat.BYE)); saved(); return; }
        String back = c.recall(today);
        if (said != null) c.says(said, at); boolean hello = said != null || c.greeted(now); if (back != null && hello) c.says(back, now);
        if (!c.meet(now)) { if (said != null && back == null) { Friend f = Friend.unpack(host.friend()); c.says(Words.next(s, st, f, now), now); host.friend(f.pack()); } usual(); } saved();
    }
    /** What you can say most of the time. */
    private void usual() {
        if (s.kg.containsKey(today)) s.chat.offer(Chat.say("How am I doing?", T_DOING), Chat.say("Got a tip for me?", T_TIP), Chat.go("Show my insights", T_INSIGHTS), Chat.say("The number gets me down", T_DOWN));
        else s.chat.offer(Chat.go("Weigh in now", T_WEIGH), Chat.say("How am I doing?", T_DOING), Chat.say("Got a tip for me?", T_TIP), Chat.say("Not feeling it today", T_NOT));
    }
    private void after() { boolean in = s.kg.containsKey(today); s.chat.offer(in ? Chat.go("Show my insights", T_INSIGHTS) : Chat.go("Weigh in now", T_WEIGH), Chat.say("Got a tip for me?", T_TIP), Chat.say("Thanks, coach", Chat.THANKS)); }
    private void answer(int act) {
        Chat c = s.chat; int now = host.now();
        switch (act) {
            case Chat.BACK: coachOn(); welcome(); c.meet(now); return;
            case Chat.NAME: nameOnly = false; c.ask(Chat.YOU); return;
            case Chat.NO_NAME: c.met = true; c.says("That's fine by me. You can change your mind in Settings.", now); usual(); return;
            case Chat.THANKS: c.says(c.pick("Any time" + c.dear() + ".", "That's what friends are for.", "You're welcome. Go and enjoy your day.", "Glad to help. Talk soon" + c.dear() + ".", "Always. You're doing better than you think.", "Hey, thank you for telling me how it's going."), now); c.offer(Chat.go(s.kg.containsKey(today) ? "Show my insights" : "Weigh in now", s.kg.containsKey(today) ? T_INSIGHTS : T_WEIGH), Chat.go("Bye for now", Chat.BYE)); return;
            case Chat.BYE: chatFrom = MAIN; leaveChat(); return;
            case T_WEIGH: day = today; open(MAIN); focus = 0; typed = ""; return;
            case T_INSIGHTS: open(INSIGHTS); page = 1; return;
            case T_DOING: c.says(Coach.sofar(s, st, c.dear()), now); c.offer(Chat.say("How was my week?", T_WEEK), Chat.say("Got a tip for me?", T_TIP), Chat.say("Thanks, coach", Chat.THANKS)); return;
            case T_WEEK: c.says(Words.week(s, st, c.dear()), now); after(); return;
            case T_TIP: c.says(c.pick(Coach.TIPS), now); after(); return;
            case T_NOT: c.says(c.pick("That's okay. You don't owe the scale anything. What's going on?", "Fair enough, we all have those days. Want to tell me why?", "No problem at all. Is it one of these?"), now); c.offer(Chat.say("I'm worn out", T_TIRED), Chat.say("It's been stressful", T_STRESS), Chat.say("Just too busy", T_BUSY), Chat.say("The number gets me down", T_DOWN)); return;
            case T_TIRED: c.remember("you were worn out", today); c.says(c.pick("Then rest comes first. Sleep does more for you than one dot on a chart.", "Sorry to hear that. Take it slow today, and get to bed early if you can."), now); break;
            case T_STRESS: c.remember("things were stressful", today); c.says(c.pick("That sounds hard. Take a few slow breaths, and be easy on yourself today.", "I'm sorry it's been like that. If it keeps up, talking to someone you trust can help a lot."), now); break;
            case T_BUSY: c.says(c.pick("Go do your thing. I'll be here tomorrow.", "I get it. Your chart won't mind a gap."), now); break;
            case T_DOWN: c.remember("the number was getting you down", today); c.says("That makes sense, and I'm glad you said so. The number can't see your effort, your kindness or how you feel. It's fine to take a break from it. If it's on your mind a lot, please talk to a doctor or someone you trust.", now);
                if (s.remind) { c.offer(Chat.go("Pause my reminders", T_PAUSE), Chat.say("Thanks, coach", Chat.THANKS)); return; } break;
            case T_PAUSE: s.remind = false; host.remind(false); c.says("Done. I won't send any until you turn them back on in Settings. Take care of yourself" + c.dear() + ".", now); break;
            default:
        }
        c.offer(Chat.say("Thanks, coach", Chat.THANKS), Chat.go("Bye for now", Chat.BYE));
    }
    private void askName(int what) { nameOnly = true; open(CHAT); s.chat.ask(what); }
    private void leaveChat() { int f = chatFrom; s.chat.asking = 0; if (nameOnly || f == SETTINGS) open(SETTINGS); else { open(MAIN); focus = 0; day = today; } }
    private void chatKey(int k) {
        Chat c = s.chat;
        if (c.asking > 0) {
            int what = c.asking, r = c.type(k == DEL ? BACK : k, System.currentTimeMillis()); if (r == 0) return; if (nameOnly) { leaveChat(); row = at(what == Chat.YOU ? R_YOU : R_NAME); saved(); return; }
            c.met = true; if (!c.you.isEmpty()) c.tells("Call me " + c.you + ".", host.now()); if (!c.you.isEmpty()) c.says("Nice to meet you" + c.dear() + ". I'll keep an eye on your trend with you, and cheer you on.", host.now()); usual(); saved(); return;
        }
        if (k == BACK) { boolean set = chatFrom == SETTINGS; leaveChat(); if (set) row = at(R_CHAT); }
        else if (k <= 9 || k == POINT) { day = today; open(MAIN); focus = 0; typed = ""; mainKey(k); }      // a weight can be typed right away
        else { Chat.Reply r = c.key(k, host.now()); if (r != null) { if (r.act != Chat.BYE || !gone) replied(); answer(r.act); saved(); } }
    }

    /** The plain reminder was opened: straight to today's weigh-in. */
    void weighNow() { if (guide.on() || dlg != null || !s.setup) return; open(MAIN); focus = 0; typed = ""; day = today = host.today(); st = new Stats(s, today); host.redraw(); }
    void remindBlocked() { if (!s.remind) return; s.remind = false; saved(); info("Notifications are off", "The phone isn't letting Weigh-In send them. You can allow notifications in the phone's Settings, under Apps, and then turn the reminder on again."); host.redraw(); }

    // ------------------------------------------------------------------ dialogs

    static final int D_COACH = 0, D_INFO = 1, D_CONFIRM = 2, D_NUMBER = 3;
    static final int A_NONE = 0, A_GOAL = 1, A_HEIGHT = 2, A_EDIT = 3, A_ERASE = 4, A_IMPORT = 5, A_ODD = 6, A_ENTRY = 7, A_LOWGOAL = 8, A_DELETE = 9, A_REMIND = 10, A_BACK = 11;
    static final class Dialog {
        int kind, act, sel, tone = Coach.INFO, day;
        String title, body = "", input = "";
        String[] buttons = {"OK"};
        double value;
    }
    private void info(String title, String body) { dlg = box(D_INFO, A_NONE, title, body, "OK"); }
    private Dialog box(int kind, int act, String title, String body, String... buttons) {
        Dialog d = new Dialog(); d.kind = kind; d.act = act; d.title = title; d.body = body; d.buttons = buttons;
        return d;
    }
    private void ask(int act, String title) { dlg = box(D_NUMBER, act, title, ""); }

    /** Appends a typed digit. The decimal point drops in by itself when the number would be too big without it (1824 -> 182.4). */
    static String type(String t, int digit, boolean lb) {
        int p = t.indexOf('.');
        if (p >= 0) return t.length() - p > 1 ? t : t + digit;
        if (t.equals("0")) t = "";
        String u = t + digit;
        return Integer.parseInt(u) > (lb ? Store.MAX_LB : Store.MAX_KG) ? t + "." + digit : u;
    }
    static String point(String t) { return t.isEmpty() || t.indexOf('.') >= 0 ? t : t + "."; }
    static String back(String t) {
        if (t.isEmpty()) return t;
        t = t.substring(0, t.length() - 1);
        return t.endsWith(".") ? t.substring(0, t.length() - 1) : t;
    }
    /** kg, or 0 when it isn't a believable weight. */
    private double weight(String t) {
        try {
            double k = s.toKg(Double.parseDouble(t));
            return k < Store.MIN_KG || k > Store.MAX_LB * Store.LB ? 0 : k;
        } catch (NumberFormatException e) { return 0; }
    }
    /** Height digits: cm as typed; imperial is feet then inches, so 510 is 5 ft 10 in. */
    private double height(String t) {
        try {
            if (!s.feet) return Double.parseDouble(t);
            int f = t.charAt(0) - '0', in = t.length() > 1 ? Integer.parseInt(t.substring(1)) : 0;
            return in > 11 ? 0 : (f * 12 + in) * 2.54;
        } catch (RuntimeException e) { return 0; }
    }

    private void dialogKey(int k) {
        Dialog d = dlg;
        if (d.kind == D_NUMBER) {
            boolean h = d.act == A_HEIGHT;
            if (k == SOFT + 2) { dlg = null; return; } if (k >= SOFT) k = k == SOFT ? POINT : OK;
            if (k <= 9) d.input = !h ? type(d.input, k, s.lb) : d.input.length() < 3 && !(d.input.isEmpty() && k == 0) ? d.input + k : d.input;
            else if (k == POINT && !h) d.input = point(d.input);
            else if (k == DEL || k == BACK && !d.input.isEmpty()) d.input = back(d.input);
            else if (k == BACK) dlg = null;
            else if (k == OK) {
                if (d.input.isEmpty()) { dlg = null; return; }
                double v = h ? height(d.input) : weight(d.input);
                if (h ? v < 90 || v > 250 : v == 0) { d.body = h ? s.feet ? "Type feet, then inches: 510 is 5 ft 10 in" : "Height should be 90 to 250 cm" : "That doesn't look like a weight"; return; }
                dlg = null;
                if (h) { s.heightCm = v; changed(); if (st.lowGoal()) lowGoal(s.goalKg, false); }
                else if (d.act == A_EDIT) { fixStart(d.day, v); s.kg.put(d.day, v); changed(); }
                else if (s.heightCm > 0 && s.bmi(v) < 18.45) lowGoal(v, true);
                else goal(v);
            }
            return;
        }
        if (k >= SOFT) { int i = k - SOFT, n = d.buttons.length; if (n == 1 && i != 1) return; if (n == 2 && i != 1) d.sel = i / 2; if (n > 2) d.sel = i; k = OK; }
        if (k == LEFT || k == UP) d.sel = Math.max(0, d.sel - 1);
        else if (k == RIGHT || k == DOWN) d.sel = Math.min(d.buttons.length - 1, d.sel + 1);
        else if (k == BACK || k == OK) {
            dlg = null;
            boolean yes = k == OK && d.sel == 1;
            if (d.kind == D_COACH && k == OK && d.sel == 0) { openChat(null, 0, MAIN); return; }
            if (d.act == A_BACK) { if (yes) { coachOn(); openChat(null, 0, MAIN); welcome(); } return; }
            if (d.act == A_REMIND) { if (yes) { s.remind = true; saved(); host.remind(true); } }
            else if (d.act == A_ODD) { if (yes) commit(d.value, d.day); }
            else if (d.act == A_LOWGOAL && yes) goal(d.value);
            else if (d.act == A_ERASE && yes) {
                Store old = s;
                s = new Store(); s.lb = old.lb; s.feet = old.feet; copyLook(old, s); changed(); host.friend(""); gone = false; host.erased(); host.remind(false);
                screen = SETUP; row = 0; scroll = 0; typed = ""; day = today;
            } else if (d.act == A_IMPORT) { if (yes) merge(); incoming = null; }
            else if (d.act == A_ENTRY && k == OK) {
                if (d.sel == 0) { ask(A_EDIT, Dates.nice(d.day, today)); dlg.day = d.day; }
                else if (d.sel == 1) {
                    dlg = box(D_CONFIRM, A_DELETE, "Delete this one?", Dates.nice(d.day, today) + ": " + s.fmtU(s.kg.get(d.day)), "Keep", "Delete");
                    dlg.day = d.day;
                }
            } else if (d.act == A_DELETE && yes) { fixStart(d.day, 0); s.kg.remove(d.day); changed(); row = Math.max(0, Math.min(row, st.n - 1)); }
        }
    }
    private void lowGoal(double v, boolean askFirst) {
        String b = "A BMI of " + Store.one(s.bmi(v)) + " is under the healthy range for your height, which starts at "
                + s.fmtU(s.kgAtBmi(18.5)) + ". I won't forecast a goal this low. A doctor can help you pick a safe one.";
        if (askFirst) { dlg = box(D_CONFIRM, A_LOWGOAL, "That goal is low", b, "Change", "Keep it"); dlg.value = v; }
        else info("Your goal is low", b);
        dlg.tone = Coach.CARE;
    }
    private void goal(double v) { s.setGoal(v, st.n > 0 ? st.now() : 0); changed(); }

    // ------------------------------------------------------------------ keys

    void key(int k) {
        if (!guide.on()) newDay(false);
        if (ringing && !(screen == SETTINGS && dlg == null && rows()[row] == R_TIME && (k == LEFT || k == RIGHT || k == OK || k == SOFT + 1)) && pause()) host.remind(true);
        if (guide.on()) guide.key(k);
        else if (dlg != null) dialogKey(k);
        else if (k >= SOFT) softPress(k - SOFT);
        else switch (screen) {
            case MAIN: mainKey(k); break;
            case LOG: logKey(k); break;
            case INSIGHTS: insightKey(k); break;
            case CHART: chartKey(k); break;
            case CHAT: chatKey(k); break;
            default: settingsKey(k);
        }
        host.redraw();
    }
    void tap(float x, float y) {
        if (guide.on()) { guide.tap(x, y); host.redraw(); return; }
        for (int i = taps.size() - 1; i >= 0; i--) {
            float[] t = taps.get(i);
            if (x < t[0] || y < t[1] || x > t[0] + t[2] || y > t[1] + t[3]) continue;
            int c = (int) t[4]; if (c >= 2000) { key(SOFT + c - 2000); return; }
            if (dlg != null) { dlg.sel = c; key(OK); }
            else if (screen == MAIN) { if (c >= 10) { focus = 3; nav = c - 10; } else focus = c; if (c > 0) key(OK); else host.redraw(); }
            else if (screen == INSIGHTS) key(RIGHT);
            else if (screen == CHAT) { s.chat.row = c; key(OK); }
            else { row = Math.max(0, Math.min(c, (screen == LOG ? st.n : rows().length) - 1)); key(OK); }
            return;
        }
    }

    private void mainKey(int k) {
        if (k <= 9) { focus = 0; typed = type(typed, k, s.lb); return; }
        if (k == POINT) { focus = 0; typed = point(typed); return; }
        if (k == DEL) { typed = back(typed); return; }
        if (k == BACK) {
            if (!typed.isEmpty()) typed = back(typed);
            else if (day != today) day = today;
            else if (focus != 0) focus = 0;
            else host.exit();
            return;
        }
        if (k == UP) { focus = Math.max(0, focus - 1); return; }
        if (k == DOWN) { focus = Math.min(softOn() ? 2 : 3, focus + 1); return; }
        int dx = k == LEFT ? -1 : k == RIGHT ? 1 : 0;
        switch (focus) {
            case 0:
                if (dx != 0) { day = Math.min(today, day + dx); typed = ""; late = false; }
                else if (!typed.isEmpty()) submit();
                else if (!s.kg.containsKey(day)) info("Type your weight", "Use the number keys, then press OK.\n\n1824 becomes 182.4 by itself. For a shorter number, " + (softOn() ? "the left key adds" : "* adds") + " the decimal point.\n\nLeft and right change the day.");
                break;
            case 1:
                if (dx != 0) range = Math.max(0, Math.min(Chart.DAYS.length - 1, range + dx));
                else if (st.n > 0) { screen = CHART; cursor = st.n - 1; }
                break;
            case 2:
                if (dx != 0) break;
                if (s.goalKg <= 0) ask(A_GOAL, "Goal weight"); else open(INSIGHTS);
                break;
            default:
                if (dx != 0) nav = Math.max(0, Math.min(2, nav + dx)); else open(LOG + nav);
        }
    }
    private void open(int scr) { screen = scr; row = 0; scroll = 0; page = 0; }

    private void submit() {
        double v = weight(typed);
        if (v == 0) { info("Check the number", typed + " " + s.unit() + " doesn't look like a weight. Try again."); return; }
        // Catch slips of the thumb before they bend the trend.
        double near = Double.NaN; int best = 60;
        for (int i = 0; i < st.n; i++) { int g = Math.abs(st.day[i] - day); if (g > 0 && g < best) { best = g; near = st.trend[i]; } }
        if (!Double.isNaN(near) && Math.abs(v - near) > near * (0.05 + best * 0.002)) {
            dlg = box(D_CONFIRM, A_ODD, "Is " + s.fmtU(v) + " right?", "That's " + s.fmtU(Math.abs(v - near)) + (v > near ? " above" : " below")
                    + " your trend around then.", "Fix it", "It's right");
            dlg.value = v; dlg.day = day; dlg.tone = Coach.CARE;
            return;
        }
        commit(v, day);
    }
    private void commit(double v, int day) {
        Stats was = st; Double old = s.kg.get(day);
        if (old != null) { fixStart(day, v); s.kg.remove(day); was = new Stats(s, today); }      // the coach compares with how things were without this one
        s.kg.put(day, v);
        if (s.goalKg > 0 && s.startKg <= 0) s.startKg = v;
        st = new Stats(s, today);
        typed = "";
        if (s.coach) {
            Coach.Msg m = Coach.respond(s, was, st, day);
            dlg = box(D_COACH, A_NONE, m.title, m.body, "Reply", "OK"); dlg.sel = 1; dlg.tone = m.tone; s.chat.open(0); s.chat.says(Chat.join(new String[]{m.title, m.body.replace("\n\n", " ")}), host.now());
        }
        saved();
    }
    /** When the first weigh-in was the start of the progress bar and gets corrected, the start goes with it. v: the new weight, or 0 when it's deleted. */
    private void fixStart(int day, double v) {
        if (day != s.kg.firstKey() || Math.abs(s.startKg - s.kg.get(day)) > 0.001) return;
        Map.Entry<Integer, Double> next = s.kg.higherEntry(day); s.startKg = v > 0 ? v : next != null ? next.getValue() : 0;
    }

    private void logKey(int k) {
        if (k == BACK) { back(); return; }
        if (k == UP) row = Math.max(0, row - 1);
        else if (k == DOWN) row = Math.min(Math.max(0, st.n - 1), row + 1);
        else if (k == LEFT) row = Math.max(0, row - 7);
        else if (k == RIGHT) row = Math.min(Math.max(0, st.n - 1), row + 7);
        else if (k == OK && st.n > 0) {
            int d = st.day[st.n - 1 - row];
            dlg = box(D_CONFIRM, A_ENTRY, Dates.DOW[Dates.dow(d)] + ", " + Dates.nice(d, today), s.fmtU(s.kg.get(d)), "Change", "Delete");
            dlg.day = d;
        }
    }
    private void back() { screen = MAIN; }

    private void chartKey(int k) {
        if (k == BACK || k == OK) { back(); return; }
        if (k == LEFT) cursor = Math.max(0, cursor - 1);
        else if (k == RIGHT) cursor = Math.min(st.n - 1, cursor + 1);
        else if (k == UP) range = Math.max(0, range - 1);
        else if (k == DOWN) range = Math.min(Chart.DAYS.length - 1, range + 1);
        if (Chart.DAYS[range] > 0) while (st.day[cursor] < Math.max(today, st.lastDay()) - Chart.DAYS[range] && cursor < st.n - 1) cursor++;
    }

    private void insightKey(int k) {
        if (k == BACK) { back(); return; }
        if (k == LEFT || k == RIGHT) { page = Dates.mod(page + (k == LEFT ? -1 : 1), 4); scroll = 0; }
        else if (k == UP) scroll = Math.max(0, scroll - 50);
        else if (k == DOWN) scroll = Math.min(maxScroll, scroll + 50);
        else if (k == OK && page == 0 && s.goalKg <= 0) ask(A_GOAL, "Goal weight");
        else if (k == OK && page == 2 && s.heightCm <= 0) ask(A_HEIGHT, "Your height");
        else if (k >= 1 && k <= 4) { page = k - 1; scroll = 0; }
    }

    static final int R_UNIT = 0, R_GOAL = 1, R_HUNIT = 2, R_HEIGHT = 3, R_COACH = 4, R_EXPORT = 5, R_SHARE = 6, R_IMPORT = 7, R_ERASE = 8, R_ABOUT = 9, R_START = 10, R_DARK = 11, R_SOFT = 12, R_TOUR = 13, R_BAR = 14, R_REMIND = 15, R_TIME = 16, R_HUE = 17, R_CHAT = 18, R_YOU = 19, R_NAME = 20;
    static final int[] ROWS = {R_UNIT, R_GOAL, R_HUNIT, R_HEIGHT, R_COACH, R_CHAT, R_YOU, R_NAME, R_REMIND, R_TIME, R_DARK, R_HUE, R_SOFT, R_BAR, R_TOUR, R_EXPORT, R_SHARE, R_IMPORT, R_ERASE, R_ABOUT};
    static final int[] FIRST = {R_UNIT, R_GOAL, R_HUNIT, R_HEIGHT, R_COACH, R_IMPORT, R_START};
    static final String[] LABEL = {"Weight unit", "Goal weight", "Height unit", "Height", "Coach", "Export CSV", "Share CSV", "Restore from CSV", "Erase everything", "About", "Start", "Theme", "Soft keys", "Tutorial", "Soft key labels", "Daily reminder", "Reminder time", "Colour", "Text your coach", "Your name", "Coach's name"};
    /** The rows on this screen now. Some only make sense with the coach or with Material You. */
    private int[] rows() { if (screen == SETUP) return FIRST; int n = 0; int[] r = new int[ROWS.length]; for (int x : ROWS) if (x == R_HUE ? s.you : x != R_CHAT && x != R_YOU && x != R_NAME || s.coach) r[n++] = x; return Arrays.copyOf(r, n); }
    int at(int id) { int[] r = rows(); for (int i = 0; i < r.length; i++) if (r[i] == id) return i; return 0; }

    private void settingsKey(int k) {
        int[] rows = rows();
        if (k == BACK) { if (screen == SETUP) host.exit(); else back(); return; }
        if (k == UP) { row = Math.max(0, row - 1); return; }
        if (k == DOWN) { row = Math.min(rows.length - 1, row + 1); return; }
        boolean flip = k == OK || k == LEFT || k == RIGHT;
        switch (rows[row]) {
            case R_UNIT: if (flip) { s.lb = !s.lb; typed = ""; saved(); } break;
            case R_HUNIT: if (flip) { s.feet = !s.feet; saved(); } break;
            case R_DARK: if (flip) { theme(k == LEFT ? -1 : 1); saved(); } break;
            case R_HUE: if (flip) { s.hue = Dates.mod(s.hue + (k == LEFT ? -1 : 1), Material.HUES.length); saved(); } break;
            case R_CHAT: if (k == OK) openChat(null, 0, SETTINGS); break;
            case R_YOU: if (k == OK) askName(Chat.YOU); break;
            case R_NAME: if (k == OK) askName(Chat.COACH); break;
            case R_COACH: if (flip) { if (s.coach) { s.coach = false; saved(); } else coachOn(); } break;
            case R_GOAL: if (k == OK || k <= 9) { ask(A_GOAL, "Goal weight"); if (k <= 9) dialogKey(k); } break;
            case R_HEIGHT: if (k == OK || k <= 9) { ask(A_HEIGHT, "Your height"); if (k <= 9) dialogKey(k); } break;
            case R_EXPORT: case R_SHARE:
                if (k != OK) break;
                if (st.n == 0) info("Nothing to export", "Log a weigh-in first.");
                else host.export("weigh-in-" + Dates.iso(today) + ".csv", s.toCsv(true), rows[row] == R_SHARE);
                break;
            case R_IMPORT: if (k == OK) host.pickCsv(); break;
            case R_ERASE:
                if (k == OK) { dlg = box(D_CONFIRM, A_ERASE, "Erase everything?", "This deletes all " + st.n + " weigh-ins, your goal and your height from this phone. It can't be undone. Export a CSV first if you might want them.", "Cancel", "Erase"); dlg.tone = Coach.CARE; }
                break;
            case R_ABOUT:
                if (k == OK) info("Weigh-In " + VERSION, "Part of T9Tools by riddlesdumbapps\n\nNo ads, no account, no internet. Your data stays on this phone.\n\n"
                        + "Forecasts are estimates and real loss often slows with time. BMI is for adults 20 and up and can't see muscle. This is not medical advice.");
                break;
            case R_SOFT: if (k == OK) guide.setUp(false); break;
            case R_REMIND: if (flip) { if (gone) { coachOn(); break; } s.remind = !s.remind; s.offered = true; saved(); host.remind(s.remind); } break;
            case R_TIME: if (flip) { s.remindAt = Dates.mod(s.remindAt + (k == LEFT ? -15 : 15), 1440); ringing = true; } break;
            case R_BAR: if (flip) switchBar(); break;
            case R_TOUR: if (k == OK) guide.tour(); break;
            default: if (k == OK) start();
        }
    }

    private void start() { s.setup = true; changed(); screen = MAIN; focus = 0; row = 0; if (s.tour) guide.tour(); }

    // ---------------------------------------------------------------- soft keys and the tour
    static final int SOFT = 20;      // SOFT + 0, 1, 2: left, middle, right
    boolean softOn() { return s.soft == 1 || s.soft == 0 && host.softKeys(); }
    /** A soft key was pressed, so there clearly are some. */
    void softSeen() { if (!softOn() && !guide.on()) { s.soft = 1; saved(); } }
    // Whose bar the words go on. The app's own by default, and the phone's empty one is hidden. Or the phone's, if the user likes that better.
    /** The phone's own bar should be on screen. */
    boolean phoneBar() { return s.bar == 1 && softOn() && host.phoneBar(); }
    /** The words are on the phone's bar, so the app doesn't draw them. While typing, that bar belongs to the keyboard. */
    private boolean onPhone() { return phoneBar(); }
    private float barHeight() { return softOn() && !onPhone() ? Guide.BAR : 0; }
    private int hot() { return -1; }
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
    private void copyLook(Store from, Store to) { to.soft = from.soft; System.arraycopy(from.keys, 0, to.keys, 0, 3); to.dark = from.dark; to.you = from.you; to.hue = from.hue; to.bar = from.bar; }
    /** Labels while a question is showing. */
    private static String[] choices(String[] b) { return b.length == 1 ? new String[]{"", b[0], ""} : b.length == 2 ? new String[]{b[0], "OK", b[1]} : b; }
    /** The questions about units and goal come first, and the tour follows. */
    private void afterSetup() { if (s.setup) guide.tour(); }
    String[] labels() {
        if (dlg != null) return dlg.kind == D_NUMBER ? new String[]{dlg.act == A_HEIGHT ? "" : "Point ( . )", "Save", "Cancel"} : dlg.kind == D_COACH ? new String[]{dlg.buttons[0], "OK", ""} : choices(dlg.buttons);
        switch (screen) {
            case MAIN: return typed.isEmpty() ? new String[]{"Log", "Insights", "Settings"} : new String[]{"Point ( . )", "Save", "Erase"};
            case LOG: return st.n == 0 ? new String[]{"", "", "Back"} : new String[]{"Delete", "Change", "Back"};
            case CHART: return new String[]{"Range", "", "Back"};
            case INSIGHTS: return new String[]{"Previous", "Next", "Back"};
            case SETUP: return new String[]{"", "Change", "Start"};
            case CHAT: if (s.chat.asking > 0) return new String[]{"", "Save", "Cancel"}; return new String[]{"", s.chat.replies.isEmpty() ? "" : s.chat.replies.get(s.chat.row).go ? "Open" : "Send", "Back"};
            default: return new String[]{"", "Choose", "Back"};
        }
    }
    private void softPress(int i) {
        if (screen == MAIN) { if (typed.isEmpty()) open(i == 0 ? LOG : i == 1 ? INSIGHTS : SETTINGS); else mainKey(i == 0 ? POINT : i == 1 ? OK : DEL); if (i == 1 && screen == MAIN && focus != 0 && !typed.isEmpty()) { focus = 0; submit(); } }
        else if (screen == SETUP && i == 2) start();
        else if (screen == CHAT) { if (i == 2 && s.chat.asking > 0) s.chat.typed = ""; if (i > 0) chatKey(i == 1 ? OK : BACK); }
        else if (i == 2) back();
        else if (screen == LOG && st.n > 0) { int d = st.day[st.n - 1 - row]; if (i == 1) { ask(A_EDIT, Dates.nice(d, today)); dlg.day = d; } else { logKey(OK); dlg.sel = 1; dialogKey(OK); } }
        else if (screen == CHART && i == 0) { range = (range + 1) % Chart.DAYS.length; chartKey(-1); }
        else if (screen == INSIGHTS) insightKey(i == 0 ? LEFT : RIGHT);
        else if ((screen == SETTINGS || screen == SETUP) && i == 1) settingsKey(OK);
    }
    private Store real;
    @Override public void tourBegin() {
        real = s; real.tour = false; host.save(real.toCsv(false)); s = new Store(); copyLook(real, s); s.lb = real.lb; s.feet = real.feet; s.setup = true; dlg = null; typed = ""; day = today;
        s.heightCm = 175; Random r = new Random(12); for (int i = 80; i >= 1; i--) if (r.nextInt(9) > 0) s.kg.put(today - i, (184 - (80 - i) * .11 + r.nextGaussian() * .8) * Store.LB); s.startKg = 184 * Store.LB; s.goalKg = 168 * Store.LB; st = new Stats(s, today);
    }
    @Override public void tourEnd() { s = real; st = new Stats(s, today); dlg = null; typed = ""; range = 1; day = today; open(s.setup ? MAIN : SETUP); focus = 0; }
    @Override public int tourSteps() { return 14; }
    @Override public Guide.Step tourShow(int i) {
        boolean k = softOn(); open(MAIN); typed = ""; focus = 0; range = 1;
        switch (i) {
            case 0: return new Guide.Step("A quick look around", "These numbers are made up, so none of this is yours. Your own weigh-ins are safe.");
            case 1: return new Guide.Step("Weigh in", "Type your weight with the number keys, then press OK. Left and right pick another day.").at(0);
            case 2: typed = s.lb ? "173" : "78"; if (k) return new Guide.Step("Your three keys", "These words match the keys right under the screen, and they change as you go. While you type, they add a decimal point, save, or erase.").keys();
                return new Guide.Step("While you type", "The * key adds a decimal point, OK saves, and Back erases a number.").at(0);
            case 3: return new Guide.Step("The trend is what counts", "Weight goes up and down from day to day, and that's normal. The trend smooths it out so you can see where things are really heading.").area(numbers);
            case 4: focus = 1; return new Guide.Step("Your chart", "Dots are weigh-ins and the line is your trend. Left and right change how far back it goes. OK opens it bigger.").at(1);
            case 5: screen = CHART; cursor = st.n - 5; return new Guide.Step("A closer look", "Left and right move from one weigh-in to the next.").area(new float[]{0, 0, 240, 50});
            case 6: focus = 2; return new Guide.Step("Your goal", "If you set one, this shows about when you might reach it. It's an estimate, not a deadline.").at(2);
            case 7: if (k) return new Guide.Step("Getting around", "When you're not typing, the keys open your log, your insights and the settings.").keys(); focus = 3; return new Guide.Step("Getting around", "Go down to these for your log, your insights and the settings.").at(10, 11, 12);
            case 8: open(LOG); row = 1; return new Guide.Step("Fix a mistake", "Every weigh-in is in the log. " + (k ? "The keys change or delete the one you're on." : "OK on one lets you change or delete it.")).at(1);
            case 9: open(INSIGHTS); return new Guide.Step("Insights", "Four pages: your forecast, your progress, your BMI and your patterns. " + (k ? "The left and middle keys turn the page." : "Left and right turn the page.")).area(new float[]{0, 0, 240, 27});
            case 10: open(SETTINGS); row = at(R_CHAT); return new Guide.Step("Your coach", "Says a few kind words after each weigh-in, and you can text back. Tell it your name, or give it one. If you'd like it quiet, turn it off here.").at(at(R_COACH), at(R_CHAT), at(R_YOU), at(R_NAME));
            case 11: open(SETTINGS); row = at(R_REMIND); return new Guide.Step("A gentle reminder", "If you like, your coach can text you once a day at a time you pick. It stays quiet if you've already weighed in.").at(at(R_REMIND), at(R_TIME));
            case 12: open(SETTINGS); row = at(R_BAR); return new Guide.Step("Settings", "The theme, your soft keys and this tutorial are here whenever you want them. Export CSV further down makes a backup.").at(at(R_DARK), at(R_HUE), at(R_SOFT), at(R_BAR), at(R_TOUR));
            default: return new Guide.Step("That's everything", "Weigh in when it suits you. A missed day is fine, the trend carries on without it.");
        }
    }
    private float[] numbers = {6, 82, 228, 40};

    /** Result of an export; `where` is null when it failed or was cancelled. */
    void exported(String where) {
        if (where != null) info("Backup saved", st.n + " weigh-ins saved to " + where);
        else info("Not saved", "The file wasn't saved. Your data in the app is untouched.");
        host.redraw();
    }
    void picked(String text) {
        if (text == null) { info("Couldn't open it", "No file was read. Your data is untouched."); host.redraw(); return; }
        incoming = Store.fromCsv(text, s.lb);
        int fresh = 0, diff = 0;
        for (Map.Entry<Integer, Double> e : incoming.kg.entrySet()) {
            Double v = s.kg.get(e.getKey());
            if (e.getKey() > today) continue;
            if (v == null) fresh++; else if (Math.abs(v - e.getValue()) > 0.03) diff++;
        }
        if (incoming.kg.isEmpty()) info("No weigh-ins found", "The file needs a date column and a weight column.");
        else dlg = box(D_CONFIRM, A_IMPORT, "Restore this file?", fresh + " new weigh-in" + (fresh == 1 ? "" : "s") + "."
                + (diff > 0 ? " " + diff + " will replace what you have for the same day." : " Nothing you have will be replaced.")
                + (incoming.heightCm > 0 || incoming.goalKg > 0 ? " Your goal and height come back too." : ""), "Cancel", "Restore");
        host.redraw();
    }
    private void merge() {
        for (Map.Entry<Integer, Double> e : incoming.kg.entrySet()) {
            Double v = s.kg.get(e.getKey());
            if (e.getKey() <= today && (v == null || Math.abs(v - e.getValue()) > 0.03)) s.kg.put(e.getKey(), e.getValue());
        }
        if (incoming.heightCm > 0) { s.heightCm = incoming.heightCm; s.feet = incoming.feet; s.lb = incoming.lb; }
        if (incoming.goalKg > 0) { if (Math.abs(s.goalKg - incoming.goalKg) > 0.001 || Math.abs(s.startKg - incoming.startKg) > 0.001) s.setGoal(incoming.goalKg, incoming.startKg); s.lb = incoming.lb; }
        changed();
        info("Restored", "You now have " + st.n + " weigh-ins.");
    }

    // ------------------------------------------------------------------ drawing

    void draw(Gfx g) {
        if (s.you) g = material().on(g); else if (s.dark) g = new Dark(g);
        taps.clear();
        boolean soft = softOn(); float W = g.width(), full = g.height(), H = full;
        // the soft key labels take the place of the hint or buttons at the bottom, unless the hint still helps
        if (soft) H = full - barHeight() + (screen == MAIN ? full < 350 ? 27 : 35 : screen == INSIGHTS ? 19 : 0);
        g.rect(0, 0, W, full, WHITE);
        if (guide.on() && !guide.touring()) { guide.drawSetup(g); return; }
        switch (screen) {
            case MAIN: drawMain(g, W, H); break;
            case LOG: drawLog(g, W, H); break;
            case INSIGHTS: drawInsights(g, W, H); break;
            case CHART: drawChart(g, W, H); break;
            case CHAT: if (s.chat.asking > 0) s.chat.drawName(g, JOB); else s.chat.draw(g, JOB, st.n == 0 ? "" : "Trend " + s.fmtU(st.now()), full - barHeight(), host.now(), taps); break;
            default: drawSettings(g, W, H);
        }
        if (guide.touring()) { guide.drawTour(g, taps, labels(), soft, barHeight() > 0); return; }
        if (dlg != null) { taps.clear(); drawDialog(g, W, full - barHeight()); }
        if (barHeight() > 0) { int n = taps.size(); Guide.bar(g, labels(), hot(), taps); for (int i = n; i < taps.size(); i++) taps.get(i)[4] += 1000; }
    }

    private void card(Gfx g, float x, float y, float w, float h, boolean on) {
        g.round(x, y, w, h, 5, on ? WASH : WHITE);
        g.outline(x, y, w, h, 5, on ? 2.2f : 0.8f, on ? BLUE : LINE);
    }
    private String dayName(int d) {
        return (d == today ? "Today, " : d == today - 1 ? "Yesterday, " : Dates.DOW[Dates.dow(d)] + ", ") + Dates.nice(d, today);
    }

    private void drawMain(Gfx g, float W, float H) {
        boolean tight = g.height() < 350;
        float m = 6, w = W - 2 * m, y = tight ? 4 : 7;
        // entry
        float eh = tight ? 62 : 74;
        card(g, m, y, w, eh, focus == 0);
        taps.add(new float[]{m, y, w, eh, 0});
        g.text(dayName(day), W / 2, y + 16, 13.5f, true, INK, Gfx.CENTER);
        g.text("\u2039", m + 12, y + 17, 18, true, BLUE, Gfx.CENTER);
        if (day < today) g.text("\u203a", W - m - 12, y + 17, 18, true, BLUE, Gfx.CENTER);
        Double saved = s.kg.get(day);
        boolean typing = !typed.isEmpty();
        String big = typing ? typed : saved != null ? s.fmt(saved) : st.n > 0 ? s.fmt(st.last()) : "0.0";
        float fs = tight ? 28 : 36, by = y + (tight ? 42 : 52), bw = g.measure(big, fs, true), uw = g.measure(s.unit(), 15, false);
        float bx = (W - bw - uw - 5) / 2;
        int col = typing || saved != null ? INK : 0xFFBDBDBD;
        g.text(big, bx, by, fs, true, col, Gfx.LEFT);
        if (typing || saved == null && focus == 0) g.rect(typing ? bx + bw + 1.5f : bx - 4, by - fs * 0.76f, 1.8f, fs * 0.82f, BLUE);
        g.text(s.unit(), bx + bw + 6, by, 15, false, col == INK ? INK : SUB, Gfx.LEFT);
        String hint = typing ? softOn() ? "OK to save" : "OK to save  \u00b7  * for decimal" : saved != null ? "Saved. Type to change it" : "Type your weight";
        g.text(hint, W / 2, y + eh - 6, 12, false, saved != null && !typing ? GREEN : SUB, Gfx.CENTER);
        y += eh + (tight ? 3 : 5);

        // three numbers
        float th = tight ? 30 : 38, tw = w / 3;
        double wk = st.change(7); numbers = new float[]{m, y, w, th};
        String[] a = {st.n == 0 ? "\u2013" : s.fmt(st.now()), Double.isNaN(wk) ? "\u2013" : s.signed(wk), s.heightCm > 0 && st.n > 0 ? Store.one(s.bmi(st.last())) : "\u2013"};
        String[] b = {"Trend", "7 days", "BMI"};
        for (int i = 0; i < 3; i++) {
            float cx = m + tw * i + tw / 2; if (s.you) g.round(m + i * (tw + 1), y + 1, tw - 2, th - 1, tight ? 9 : 12, WHITE);
            g.text(a[i], cx, y + (tight ? 15 : 19), 17, true, INK, Gfx.CENTER);
            g.text(b[i], cx, y + (tight ? 27 : 33), 12, false, SUB, Gfx.CENTER);
            if (i > 0 && !s.you) g.line(m + tw * i, y + 4, m + tw * i, y + th - 3, 0.8f, LINE);
        }
        y += th + (tight ? 2 : 4);

        float nh = tight ? 24 : 30, gh = tight ? 36 : 44, ch = H - y - nh - gh - (tight ? 10 : 16);
        // chart
        card(g, m, y, w, ch, focus == 1);
        taps.add(new float[]{m, y, w, ch, 1});
        if (st.n == 0) {
            g.text("Your chart starts with", W / 2, y + ch / 2 - 3, 13.5f, false, SUB, Gfx.CENTER);
            g.text("your first weigh-in", W / 2, y + ch / 2 + 13, 13.5f, false, SUB, Gfx.CENTER);
        } else {
            boolean head = !tight || focus == 1;
            float top = 0;
            if (!tight) {
                g.text(Chart.NAMES[range], W / 2, y + 14, 12.5f, true, INK, Gfx.CENTER);
                if (focus == 1) {
                    if (range > 0) g.text("\u2039", m + 12, y + 15, 17, true, BLUE, Gfx.CENTER);
                    if (range < 4) g.text("\u203a", W - m - 12, y + 15, 17, true, BLUE, Gfx.CENTER);
                }
                top = 14;
            }
            float leg = ch > 150 ? 15 : 0;
            Chart.draw(g, m + 5, y + top + 8, w - 10, ch - top - 11 - leg, st, range, -1);
            if (leg > 0) Chart.legend(g, m + 8, y + ch - 6, st.status == Stats.ON_TRACK, false);
            if (tight && focus == 1) { g.round(W / 2 - 36, y + 3, 72, 15, 3, s.you ? WASH : BLUE); g.text("\u2039 " + Chart.NAMES[range] + " \u203a", W / 2, y + 14.5f, 12, true, WHITE, Gfx.CENTER); }
        }
        y += ch + (tight ? 3 : 5);

        // goal
        card(g, m, y, w, gh, focus == 2);
        taps.add(new float[]{m, y, w, gh, 2});
        String[] f = headline();
        float ty = y + (tight ? 14 : 17);
        if (s.goalKg > 0) {
            String gl = "Goal " + s.fmtU(s.goalKg);
            g.text(gl, m + 8, ty, 13.5f, true, INK, Gfx.LEFT);
            g.text(f[0], W - m - 8, ty, 13.5f, true, INK, Gfx.RIGHT);
            g.text(f[1], m + 8, ty + 14, 12, false, SUB, Gfx.LEFT);
            float pb = y + gh - (tight ? 5 : 8);
            g.round(m + 8, pb, w - 16, 3.5f, 1.7f, 0xFFE3DEFA);
            if (st.progress > 0) g.round(m + 8, pb, Math.max(3.5f, (w - 16) * (float) st.progress), 3.5f, 1.7f, Chart.VIOLET);
        } else {
            g.text("No goal yet", W / 2, ty, 13.5f, true, INK, Gfx.CENTER);
            g.text("Set one to see when you'll reach it", W / 2, ty + 15, 12, false, SUB, Gfx.CENTER);
        }
        y += gh + (tight ? 3 : 5);

        if (softOn()) return;
        String[] nv = {"Log", "Insights", "Settings"};
        float gap = 4, bwid = (w - 2 * gap) / 3;
        for (int i = 0; i < 3; i++) {
            float x = m + i * (bwid + gap);
            button(g, x, y, bwid, nh, nv[i], focus == 3 && nav == i);
            taps.add(new float[]{x, y, bwid, nh, 10 + i});
        }
    }
    private void button(Gfx g, float x, float y, float w, float h, String t, boolean on) {
        Material m = Material.of(g); if (m != null) { m.button(x, y, w, h, t, 13.5f, on); return; }
        g.round(x, y, w, h, 5, on ? BLUE : WHITE);
        if (!on) g.outline(x, y, w, h, 5, 0.8f, 0xFF8A8A8A);
        g.text(t, x + w / 2, y + h / 2 + 4.8f, 13.5f, true, on ? WHITE : INK, Gfx.CENTER);
    }

    /** Short forecast (fits beside the goal) and one supporting line. */
    private String[] headline() {
        String go = s.fmtU(st.toGo()) + " to go";
        switch (st.status) {
            case Stats.ON_TRACK: return new String[]{(st.eta - today >= 300 ? "" : "~ ") + Dates.nice(st.eta, today),
                    go + " \u00b7 " + s.signed(st.weekly()) + " a week"};
            case Stats.REACHED: return new String[]{"Reached!", "Trend is " + s.fmtU(st.now())};
            case Stats.LEARNING: return new String[]{"", st.needEntries > 0 ? "Forecast after " + st.needEntries + " more weigh-in" + (st.needEntries == 1 ? "" : "s") : "Forecast in about " + st.needDays + " day" + (st.needDays == 1 ? "" : "s")};
            case Stats.STEADY: return new String[]{"", go + " \u00b7 holding steady"};
            case Stats.AWAY: return new String[]{"", st.maintaining() ? "Off by " + s.fmtU(Math.abs(st.now() - s.goalKg)) : go + " \u00b7 trending away"};
            case Stats.FAR: return new String[]{"3+ years", go + " \u00b7 very slow pace"};
            case Stats.STALE: return new String[]{"", go + " \u00b7 weigh in to update"};
            case Stats.LOW_GOAL: return new String[]{"", "Under the healthy BMI range"};
            default: return new String[]{"", "Waiting for your first weigh-in"};
        }
    }

    private float title(Gfx g, float W, String t, String right) {
        g.text(t, 8, 19, 16, true, INK, Gfx.LEFT);
        if (right != null) g.text(right, W - 8, 19, 12.5f, false, SUB, Gfx.RIGHT);
        g.line(0, 27, W, 27, 0.8f, LINE);
        return 27;
    }
    private void highlight(Gfx g, float y, float W, float rh, boolean on) { Material m = Material.of(g); if (m != null) m.row(y, rh, on); else if (on) g.rect(0, y, W, rh, BLUE); }
    private void footer(Gfx g, float W, float H, String t) {
        g.rect(0, H - 19, W, 19, WHITE);
        g.line(0, H - 19, W, H - 19, 0.8f, LINE);
        g.text(t, W / 2, H - 5.5f, 11.5f, false, SUB, Gfx.CENTER);
    }

    private void drawLog(Gfx g, float W, float H) {
        float y0 = title(g, W, "Log", st.n + " weigh-in" + (st.n == 1 ? "" : "s"));
        if (st.n == 0) { g.text("Nothing logged yet", W / 2, H / 2, 14, false, SUB, Gfx.CENTER); return; }
        float rh = 27, view = H - y0 - 19;
        int fit = (int) (view / rh), top = Math.max(0, Math.min(st.n - fit, row - fit / 2));
        for (int r = top; r < Math.min(st.n, top + fit + 1); r++) {
            int i = st.n - 1 - r; float y = y0 + (r - top) * rh;
            boolean on = r == row;
            highlight(g, y, W, rh, on);
            int c = on ? WHITE : INK;
            g.text(Dates.DOW[Dates.dow(st.day[i])], 8, y + 18, 13, false, on ? WHITE : SUB, Gfx.LEFT);
            g.text(Dates.nice(st.day[i], today), 38, y + 18, 13.5f, false, c, Gfx.LEFT);
            g.text(s.fmt(st.kg[i]), 184, y + 18, 15, true, c, Gfx.RIGHT);
            if (i > 0) g.text(s.signed(st.kg[i] - st.kg[i - 1]), W - 8, y + 18, 13, false, on ? WHITE : SUB, Gfx.RIGHT);
            if (!on && !s.you) g.line(8, y + rh, W - 8, y + rh, 0.5f, 0xFFE7E7E7);
            taps.add(new float[]{0, y, W, rh, r});
        }
        footer(g, W, H, softOn() ? "\u2039 \u203a: jump a week" : "OK: change or delete \u00b7 \u2039 \u203a: jump a week");
    }

    private void drawChart(Gfx g, float W, float H) {
        int c = Math.min(cursor, st.n - 1);
        g.text(Dates.DOW[Dates.dow(st.day[c])] + ", " + Dates.nice(st.day[c], today), 8, 18, 14, true, INK, Gfx.LEFT);
        g.text(Chart.NAMES[range], W - 8, 18, 13, false, SUB, Gfx.RIGHT);
        g.text(s.fmtU(st.kg[c]), 8, 39, 18, true, INK, Gfx.LEFT);
        g.text("Trend " + s.fmtU(st.trend[c]), W - 8, 38, 13.5f, false, INK, Gfx.RIGHT);
        boolean fc = Chart.draw(g, 6, 54, W - 12, H - 54 - 42, st, range, c);
        Chart.legend(g, 8, H - 26, fc, true);
        footer(g, W, H, "\u2039 \u203a: move \u00b7 up/down: time range");
    }

    private void drawSettings(Gfx g, float W, float H) {
        boolean first = screen == SETUP;
        int[] rows = rows();
        float y0 = title(g, W, first ? "Welcome" : "Settings", first ? "Weigh-In" : null);
        float rh = Math.max(27, Math.min(34, (H - y0 - 19) / rows.length));
        int fit = (int) ((H - y0 - 19) / rh), top = Math.max(0, Math.min(rows.length - fit, row - fit / 2));
        for (int r = top; r < Math.min(rows.length, top + fit); r++) {
            float y = y0 + (r - top) * rh, by = y + rh / 2 + 5;
            boolean on = r == row; int id = rows[r];
            highlight(g, y, W, rh, on);
            int c = on ? WHITE : id == R_ERASE ? RED : INK;
            String v = id == R_UNIT ? s.lb ? "Pounds" : "Kilograms" : id == R_HUNIT ? s.feet ? "Feet & inches" : "Centimetres"
                    : id == R_GOAL ? s.goalKg > 0 ? s.fmtU(s.goalKg) : "Not set" : id == R_HEIGHT ? s.height() : id == R_COACH ? s.coach ? "On" : "Off" : id == R_DARK ? Material.THEMES[Material.theme(s.you, s.dark)] : id == R_HUE ? Material.HUES[s.hue] : id == R_YOU ? s.chat.you.isEmpty() ? "Not set" : s.chat.you : id == R_NAME ? s.chat.name.isEmpty() ? "Not set" : s.chat.name : id == R_SOFT ? softOn() ? "On" : "Off" : id == R_BAR ? s.bar == 1 ? "Phone's" : "App's" : id == R_REMIND ? s.remind ? "On" : "Off" : id == R_TIME ? Reminder.clock(s.remindAt) : "";
            if (on && (id == R_UNIT || id == R_HUNIT || id == R_COACH || id == R_DARK || id == R_HUE || id == R_BAR || id == R_REMIND || id == R_TIME)) v = "\u2039 " + v + " \u203a";
            g.text(LABEL[id], 10, by, 14.5f, id == R_START, c, Gfx.LEFT);
            g.text(v, W - 10, by, 14, true, on ? WHITE : INK, Gfx.RIGHT);
            if (!on && !s.you) g.line(8, y + rh, W - 8, y + rh, 0.5f, 0xFFE7E7E7);
            taps.add(new float[]{0, y, W, rh, r});
        }
        footer(g, W, H, TIPS[rows[row]]);
    }
    private static final String[] TIPS = {"The unit your scale shows", "Used for your forecast", "How you know your height", "Used for BMI", "Feedback after each weigh-in",
                "Backup to the Downloads folder", "Send your data to another app", "Load a backup, nothing is lost", "Deletes all data on this phone", "Version and fine print", "You can change these later", "Left and right try each one", "The three keys under the screen", "Another look around the app", "Whose bar shows the words", "A kind text from your coach", "Left and right change the time", "From phone follows its wallpaper", "Say hi, ask how you're doing", "What your coach calls you", "Make them someone you like"};

    private static final int[] HEADC = {GREEN, BLUE, AMBER};
    private void drawDialog(Gfx g, float W, float H) {
        g.rect(0, 0, W, H, 0x8C000000);
        Dialog d = dlg;
        float m = 8, w = W - 2 * m, in = 12;
        if (d.kind == D_NUMBER) {
            boolean ht = d.act == A_HEIGHT;
            float h = 128, y = (H - h) / 2;
            g.round(m, y, w, h, 7, WHITE);
            g.text(d.title, W / 2, y + 21, 15, true, INK, Gfx.CENTER);
            String cur = ht ? s.height() : d.act == A_EDIT ? s.fmtU(s.kg.get(d.day)) : s.goalKg > 0 ? s.fmtU(s.goalKg) : "Not set";
            String t = d.input;
            if (ht && s.feet && !t.isEmpty()) t = t.charAt(0) + " ft " + (t.length() > 1 ? t.substring(1) + " in" : "");
            else if (!t.isEmpty()) t += ht ? " cm" : " " + s.unit();
            g.text(t.isEmpty() ? cur : t, W / 2, y + 62, 28, true, t.isEmpty() ? 0xFFBDBDBD : INK, Gfx.CENTER);
            g.line(m + 30, y + 71, W - m - 30, y + 71, 1.6f, BLUE);
            String help = !d.body.isEmpty() ? d.body : ht ? s.feet ? "Feet, then inches: 510 is 5 ft 10" : "Type it in cm" : softOn() ? "Type it, then OK" : "Type it, * for decimal";
            float hs = 12; while (g.measure(help, hs, false) > w - 10) hs -= 0.5f;
            g.text(help, W / 2, y + 90, hs, false, d.body.isEmpty() ? SUB : RED, Gfx.CENTER);
            g.text("OK: save  \u00b7  Back: " + (d.input.isEmpty() ? "cancel" : "delete"), W / 2, y + 114, 12.5f, true, INK, Gfx.CENTER);
            return;
        }
        List<String> lines = wrap(g, d.body, w - 2 * in, 14);
        float lh = 18, h = 38 + lines.size() * lh + 42, bh = 28;
        if (h > H - 8) { lines = wrap(g, d.body, w - 2 * in, 12.5f); lh = 15.5f; h = 38 + lines.size() * lh + 40; }
        float fs = lh == 18 ? 14 : 12.5f, y = d.kind == D_COACH ? Math.max(4, H - h - 8) : Math.max(4, (H - h) / 2);
        int tc = HEADC[d.tone]; Material mt = Material.of(g); float tx = m + in; if (mt != null) tx = mt.sheet(m, y, w, h, d.kind == D_COACH, d.tone == Coach.CARE); else g.round(m, y, w, h, 7, WHITE);
        if (mt == null) if (d.kind == D_COACH || d.tone == Coach.CARE) { g.round(m, y, w, 29, 7, tc); g.rect(m, y + 14, w, 15, tc); }
        boolean bar = mt == null && (d.kind == D_COACH || d.tone == Coach.CARE);
        float tz = 15.5f; while (g.measure(d.title, tz, true) > m + w - in - tx) tz -= .25f; g.text(d.title, tx, y + (mt == null ? 20 : 23), tz, true, bar ? WHITE : INK, Gfx.LEFT);
        if (d.kind == D_COACH && bar) g.text("Coach", W - m - in, y + 20, 12, false, WHITE, Gfx.RIGHT);
        float ty = y + 29 + lh + (mt == null ? 0 : 4);
        for (String l : lines) { g.text(l, m + in, ty, fs, false, INK, Gfx.LEFT); ty += lh; }
        int n = d.buttons.length; float bw = (w - 2 * in - 6 * (n - 1)) / n, byy = y + h - bh - 8;
        for (int i = 0; i < n; i++) {
            button(g, m + in + i * (bw + 6), byy, bw, bh, d.buttons[i], d.sel == i);
            taps.add(new float[]{m + in + i * (bw + 6), byy, bw, bh, i});
        }
    }
    private static final Map<String, List<String>> WRAPPED = new LinkedHashMap<String, List<String>>(64, .75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, List<String>> e) { return size() > 120; } };
    /** Breaks a text into lines. The answer is kept, since the same texts are drawn again and again. Callers don't change it. */
    static List<String> wrap(Gfx g, String t, float w, float size) { String k = w + " " + size + " " + t; List<String> r = WRAPPED.get(k); if (r == null) WRAPPED.put(k, r = broken(g, t, w, size)); return r; }
    private static List<String> broken(Gfx g, String t, float w, float size) {
        List<String> out = new ArrayList<String>();
        for (String para : t.split("\n", -1)) {
            String line = "";
            for (String word : para.split(" ")) {
                while (g.measure(word, size, false) > w && word.length() > 4) {   // e.g. a file name
                    if (!line.isEmpty()) { out.add(line); line = ""; }
                    int c = word.length(); while (g.measure(word.substring(0, c), size, false) > w) c--;
                    out.add(word.substring(0, c)); word = word.substring(c);
                }
                String next = line.isEmpty() ? word : line + " " + word;
                if (g.measure(next, size, false) > w && !line.isEmpty()) { out.add(line); line = word; } else line = next;
            }
            out.add(line);
        }
        return out;
    }

    // ------------------------------------------------------------------ insights

    private Gfx g; private float y, W;
    private void head(String t) { y += 25; g.text(t, 8, y, 14.5f, true, INK, Gfx.LEFT); y += 1; }
    private void para(String t) { for (String l : wrap(g, t, W - 16, 13)) { y += 16; g.text(l, 8, y, 13, false, INK, Gfx.LEFT); } y += 3; }
    private void kv(String k, String v) {
        y += 20; g.text(k, 8, y, 13.5f, false, INK, Gfx.LEFT); g.text(v, W - 8, y, 13.5f, true, INK, Gfx.RIGHT);
        g.line(8, y + 5.5f, W - 8, y + 5.5f, 0.5f, 0xFFE7E7E7);
    }
    private void drawInsights(Gfx gg, float W, float H) {
        g = gg; this.W = W;
        String[] names = {"Forecast", "Progress", "BMI", "Patterns"};
        g.clip(0, 28, W, H - 47);
        y = 28 - scroll;
        switch (page) { case 0: pForecast(); break; case 1: pProgress(); break; case 2: pBmi(); break; default: pPatterns(); }
        float bottom = y + scroll + 10;
        g.unclip();
        maxScroll = Math.max(0, bottom - (H - 19));
        if (scroll > maxScroll) { scroll = maxScroll; }
        title(g, W, names[page], null);
        for (int i = 0; i < 4; i++) g.dot(W - 44 + i * 11, 14, i == page ? 3.6f : 2.4f, i == page ? BLUE : 0xFFB0B0B0);
        taps.add(new float[]{0, 0, W, H, 0});
        footer(g, W, H, "\u2039 \u203a: next page" + (maxScroll > 0 ? " \u00b7 up/down: scroll" : ""));
        if (maxScroll > 0) {
            float vh = H - 48, bh = vh * vh / (vh + maxScroll);
            g.round(W - 3, 29 + (vh - bh) * scroll / maxScroll, 2, bh, 1, 0xFF9A9A9A);
        }
    }
    private boolean empty() {
        if (st.n > 0) return false;
        y += 10; para("Log your first weigh-in and this page will fill in."); return true;
    }
    private void pForecast() {
        if (s.goalKg <= 0) { y += 10; para("Set a goal weight and this page will show when you're likely to reach it."); para("Press OK to set one."); return; }
        if (empty()) return;
        switch (st.status) {
            case Stats.ON_TRACK:
                y += 20; g.text("You'd reach " + s.fmtU(s.goalKg) + " around", W / 2, y, 13.5f, false, INK, Gfx.CENTER);
                y += 28; g.text(Dates.nice(st.eta, today), W / 2, y, 26, true, INK, Gfx.CENTER);
                y += 18; g.text(st.etaHi == Stats.NONE ? "Likely " + Dates.nice(st.etaLo, today) + " or later"
                        : "Likely " + Dates.nice(st.etaLo, today) + " to " + Dates.nice(st.etaHi, today), W / 2, y, 12.5f, false, SUB, Gfx.CENTER);
                y += 4; break;
            case Stats.REACHED: y += 6; para(st.maintaining() ? "You're holding within reach of " + s.fmtU(s.goalKg) + "." : "Your trend has reached your goal of " + s.fmtU(s.goalKg) + ". Congratulations!"); break;
            case Stats.LEARNING: y += 6; para("A forecast needs 5 weigh-ins spread over at least 10 days. " + (st.needEntries > 0 ? st.needEntries + " more to go." : "About " + st.needDays + " more day" + (st.needDays == 1 ? "" : "s") + ".")); break;
            case Stats.STEADY: y += 6; para("Your weight isn't clearly moving up or down right now, so there's no honest date to give."); break;
            case Stats.AWAY: y += 6; para(st.maintaining() ? "Your trend has moved " + s.fmtU(Math.abs(st.now() - s.goalKg)) + " from the weight you want to hold." : "Your trend is moving away from your goal, so there's no date to give right now."); break;
            case Stats.FAR: y += 6; para("At the current pace it's more than 3 years away. A small change in pace makes a big difference."); break;
            case Stats.STALE: y += 6; para("It's been " + (today - st.lastDay()) + " days since your last weigh-in. Weigh in for a few days to get a fresh forecast."); break;
            default: y += 6; para("Your goal of " + s.fmtU(s.goalKg) + " is a BMI of " + Store.one(s.bmi(s.goalKg)) + ", under the healthy range for your height (from " + s.fmtU(s.kgAtBmi(18.5)) + "). There's no forecast for a goal this low. A doctor can help you choose a safe one."); return;
        }
        if (!st.maintaining()) kv("Still to go", s.fmtU(st.toGo()));
        kv("Trend now", s.fmtU(st.now()));
        if (st.pace.ok) kv("Pace", s.signed(st.weekly()) + " " + s.unit() + " a week");
        if (st.status == Stats.ON_TRACK) {
            head("On the way");
            double unit = s.lb ? 5 : 2, left = s.show(st.toGo());
            if (left / unit > 5) unit = s.lb ? 10 : 5;
            if (left / unit > 5) unit *= 2;
            int dir = st.dir(), n = 0;
            double v = dir < 0 ? Math.ceil(s.show(st.now()) / unit - 1) * unit : Math.floor(s.show(st.now()) / unit + 1) * unit;
            for (; n < 5 && (s.show(s.goalKg) - v) * dir > 0.05; v += unit * dir, n++) {
                double k = s.toKg(v);
                kv(Math.round(v) + " " + s.unit(), Dates.nice(st.lastDay() + (int) Math.ceil((k - st.now()) / st.pace.perDay), today));
            }
            kv("Goal: " + s.fmtU(s.goalKg), Dates.nice(st.eta, today));
        }
        if (st.pace.ok && st.status != Stats.REACHED && !st.maintaining()) {
            head("If you keep the pace of your");
            int[] win = {14, 42, 90, 365};
            String[] nm = {"last 2 weeks", "last 6 weeks", "last 3 months", "last year"};
            int prev = 0;
            for (int i = 0; i < 4; i++) {
                Stats.Pace p = i == 1 ? st.pace : st.pace(win[i], 0);
                if (!p.ok || p.span < win[i] * 0.7 || p.span == prev) continue;
                prev = p.span;
                double q = p.perDay * st.dir();
                double days = st.toGo() / q;
                kv(nm[i], !p.clear ? "steady" : q <= 0 ? "moving away" : days > 1095 ? "3+ years" : Dates.nice(Math.max(today + 1, st.lastDay() + (int) Math.ceil(days)), today));
            }
        }
        if (st.status == Stats.ON_TRACK) { y += 4; para("The main date uses the last 6 weeks, with recent days counting most. Weight change often slows as you go."); }
    }
    private void pProgress() {
        if (empty()) return;
        double start = s.startKg > 0 && s.goalKg > 0 ? s.startKg : st.trend[0];
        if (s.goalKg > 0 && !st.maintaining()) {
            y += 27; g.text(Math.round(st.progress * 100) + "%", 8, y, 25, true, INK, Gfx.LEFT);
            g.text("of the way", 8 + g.measure(Math.round(st.progress * 100) + "%", 25, true) + 6, y, 13.5f, false, INK, Gfx.LEFT);
            y += 9; g.round(8, y, W - 16, 7, 3.5f, 0xFFE3DEFA);
            if (st.progress > 0) g.round(8, y, Math.max(7, (W - 16) * (float) st.progress), 7, 3.5f, Chart.VIOLET);
            y += 20; g.text(s.fmt(start), 8, y, 12, false, SUB, Gfx.LEFT); g.text(s.fmtU(s.goalKg), W - 8, y, 12, false, SUB, Gfx.RIGHT);
        }
        // weekly change of the trend
        int have = Math.min(8, (st.lastDay() - st.day[0]) / 7);
        if (have >= 2) {
            head("Change each week (" + s.unit() + ")");
            double[] v = new double[have]; double mx = 0.2, mn = 0;
            for (int i = 0; i < have; i++) {
                int e = st.lastDay() - 7 * (have - 1 - i);
                v[i] = s.show(st.trendAt(e) - st.trendAt(e - 7));
                mx = Math.max(mx, v[i]); mn = Math.min(mn, v[i]);
            }
            if (mx <= 0.2) { mx = 0; for (double q : v) mx = Math.max(mx, q); }
            float bh = 74, top = y + 16, scale = bh / (float) Math.max(0.3, mx - mn), zero = top + (float) mx * scale, cw = (W - 16) / have;
            int gd = s.goalKg > 0 && !st.maintaining() ? st.dir() : 0;
            for (int i = 0; i < have; i++) {
                float cx = 8 + cw * (i + 0.5f), bw = Math.min(18, cw - 5), hh = (float) Math.abs(v[i]) * scale;
                int c = gd != 0 && v[i] * gd < 0 ? Chart.ORANGE : Chart.BLUE;
                if (hh > 0.5f) g.round(cx - bw / 2, v[i] > 0 ? zero - hh : zero, bw, hh, Math.min(2, hh / 2), c);
                String t = Store.one(Math.abs(v[i])); t = t.equals("0.0") ? "0" : (v[i] < 0 ? "\u2212" : "+") + t;
                g.text(t, cx, v[i] > 0 ? zero - hh - 3 : zero + hh + 11, 11, false, INK, Gfx.CENTER);
            }
            g.line(8, zero, W - 8, zero, 0.8f, 0xFF9A9A9A);
            y = top + bh + 27;
            g.text(have + " weeks ago", 8, y, 11.5f, false, SUB, Gfx.LEFT); g.text("Latest", W - 8, y, 11.5f, false, SUB, Gfx.RIGHT);
            y += 4;
            if (gd != 0) { y += 14; g.round(8, y - 8, 9, 9, 2, Chart.BLUE); g.text("Toward goal", 21, y, 11.5f, false, INK, Gfx.LEFT);
                g.round(104, y - 8, 9, 9, 2, Chart.ORANGE); g.text("Away", 117, y, 11.5f, false, INK, Gfx.LEFT); y += 3; }
        }
        head("Trend change over");
        int[] win = {7, 30, 90, 180, 365}; String[] nm = {"7 days", "30 days", "90 days", "6 months", "1 year"};
        for (int i = 0; i < 5; i++) { double c = st.change(win[i]); if (!Double.isNaN(c)) kv(nm[i], s.signed(c) + " " + s.unit()); }
        kv("Since " + Dates.nice(st.day[0], today), s.signed(st.now() - st.trend[0]) + " " + s.unit());
    }
    private void pBmi() {
        if (s.heightCm <= 0) { y += 10; para("Add your height and this page will show your BMI and healthy weight range."); para("Press OK to add it."); return; }
        if (empty()) return;
        double b = s.bmi(st.last()); int c = Stats.cat(b);
        y += 33; g.text(Store.one(b), 8, y, 30, true, INK, Gfx.LEFT);
        g.text(Stats.CAT[c], 16 + g.measure(Store.one(b), 30, true), y, 16, true, INK, Gfx.LEFT);
        // gauge from 15 to 40
        y += 22;
        double[] cut = {15, 18.5, 25, 30, 40}; int[] col = {Chart.SKY, 0xFF0AAC23, 0xFFFBB315, Chart.ORANGE};
        float gx = 8, gw = W - 16;
        for (int i = 0; i < 4; i++) {
            float a = gx + (float) ((cut[i] - 15) / 25) * gw, e = gx + (float) ((cut[i + 1] - 15) / 25) * gw;
            g.rect(a, y, e - a - (i < 3 ? 1.2f : 0), 12, col[i]);
            if (i > 0) g.text(cut[i] == 18.5 ? "18.5" : "" + (int) cut[i], a, y + 25, 12, false, SUB, Gfx.CENTER);
        }
        float mx = gx + (float) ((Math.max(15.3, Math.min(39.7, b)) - 15) / 25) * gw;
        g.fill(new float[]{mx - 6, y - 10, mx + 6, y - 10, mx, y - 1}, 3, INK);
        g.rect(mx - 1, y - 2, 2, 14, INK);
        y += 32;
        kv("Latest weigh-in", s.fmtU(st.last()));
        kv("Healthy range", s.fmt(s.kgAtBmi(18.5)) + "\u2013" + s.fmtU(s.kgAtBmi(24.9)));
        if (c == 2 || c == 3) kv("To reach " + Stats.CAT[c - 1].toLowerCase(Locale.US), s.fmtU(st.last() - s.kgAtBmi(c == 2 ? 24.9 : 29.9)) + " to lose");
        else if (c == 0) kv("To reach healthy", s.fmtU(s.kgAtBmi(18.5) - st.last()) + " to gain");
        if (s.goalKg > 0) kv("BMI at your goal", Store.one(s.bmi(s.goalKg)) + ", " + Stats.CAT[Stats.cat(s.bmi(s.goalKg))].toLowerCase(Locale.US));
        if (st.n > 1) kv("BMI when you began", Store.one(s.bmi(st.kg[0])));
        kv("Height", s.height());
        y += 4; para("BMI is a rough guide for adults 20 and up. It can't tell muscle from fat.");
    }
    private void pPatterns() {
        if (empty()) return;
        double[] d = st.weekdays(); double mx = 0; int ok = 0;
        for (double v : d) if (!Double.isNaN(v)) { ok++; mx = Math.max(mx, Math.abs(v)); }
        if (ok == 7 && mx > 0) {
            head("Usual swing by weekday (" + s.unit() + ")");
            float h = 34, zero = y + 14 + h, cw = (W - 16) / 7; int hiD = 0, loD = 0;
            for (int i = 0; i < 7; i++) {
                float cx = 8 + cw * (i + 0.5f), hh = (float) (Math.abs(d[i]) / mx) * h;
                if (d[i] > d[hiD]) hiD = i; if (d[i] < d[loD]) loD = i;
                if (hh > 0.5f) g.round(cx - 9, d[i] > 0 ? zero - hh : zero, 18, hh, Math.min(2, hh / 2), d[i] > 0 ? Chart.ORANGE : Chart.BLUE);
                String t = Store.one(Math.abs(s.show(d[i]))); t = t.equals("0.0") ? "0" : (d[i] < 0 ? "\u2212" : "+") + t;
                g.text(t, cx, d[i] > 0 ? zero - hh - 3 : zero + hh + 11, 11, false, INK, Gfx.CENTER);
                g.text(Dates.DOW[i], cx, zero + h + 27, 12, false, SUB, Gfx.CENTER);
            }
            g.line(8, zero, W - 8, zero, 0.8f, 0xFF9A9A9A);
            y = zero + h + 31;
            if (mx * 2 > st.noise * 0.6) para("You tend to weigh most on " + full(hiD) + " and least on " + full(loD) + ".");
            else para("No strong weekday pattern. Your days look much alike.");
        } else { y += 6; para("Weekday patterns appear after about 3 weeks of daily weigh-ins."); }
        head("Your numbers");
        int hi = 0, lo = 0; double sum = 0;
        for (int i = 0; i < st.n; i++) { if (st.kg[i] > st.kg[hi]) hi = i; if (st.kg[i] < st.kg[lo]) lo = i; sum += st.kg[i]; }
        if (st.n >= 5) kv("Typical daily swing", "\u00b1" + s.fmtU(st.noise));
        kv("Lowest", s.fmtU(st.kg[lo])); kv("   on", Dates.nice(st.day[lo], today));
        kv("Highest", s.fmtU(st.kg[hi])); kv("   on", Dates.nice(st.day[hi], today));
        kv("Average", s.fmtU(sum / st.n));
        head("Your habit");
        int str = st.streak(), best = st.bestStreak();
        kv("Current streak", str + " day" + (str == 1 ? "" : "s"));
        kv("Best streak", best + " day" + (best == 1 ? "" : "s"));
        int since = Math.min(30, today - st.day[0] + 1);
        kv("Logged, last " + since + " day" + (since == 1 ? "" : "s"), st.loggedInLast(since) + " of " + since);
    }
    private static String full(int d) { return new String[]{"Sundays", "Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays"}[d]; }
}
