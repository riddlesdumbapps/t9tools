package com.t9tools.sidekick;

import java.util.*;

/** Every screen, driven by D-pad, OK, Back and the soft keys. Text goes through the phone's own keyboard. */
final class App implements Guide.Owner {
    static final String VERSION = "1.7.1";
    static final int UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, OK = 14, BACK = 15, STAR = 16, POUND = 17, SOFT = 20;
    static final int HOME = 0, CHAT = 1, MORE = 2, SETTINGS = 3, CONNECT = 4, FOLLOW = 5, TOWN = 6, TYPEKEY = 7, ASK = 8, LISTEN = 9, COLORS = 10, CHANGE = 11, HISTORY = 12, VOICES = 13, READERS = 14;
    static final int INK = 0xFF000000, SUB = 0xFF444444, WHITE = 0xFFFFFFFF, LINE = 0xFFC8C8C8, HAIR = 0xFFE7E7E7, BLUE = 0xFF1B64BE, WASH = 0xFFE8F1FD, GREEN = 0xFF0B7A20, AMBER = 0xFFB34700;

    final Guide guide = new Guide(this, "Sidekick"); final SoftKeys soft = new SoftKeys(); final Host host; Data s;
    int screen = HOME, row, pick = -1; float scroll; String typed = ""; Data.Chat chat;
    private final List<float[]> taps = new ArrayList<float[]>();

    App(Host h) {
        host = h; String raw = h.load(); s = Data.load(raw); if (raw == null) s.tour = true; System.arraycopy(s.keys, 0, soft.learned, 0, 3);
        if (s.tour) { if (s.soft == 0) guide.setUp(true); else guide.tour(); }
    }
    private void saved() { if (!guide.touring()) host.save(s.save()); }
    private long left = -1000000;
    /** After a while away it starts fresh, so the first thing asked isn't taken for a follow-up. */
    void resume() {
        away = false;        long gone = host.millis() - left; if (!busy && !guide.on() && dlg == null && gone > 120000 && (screen == CHAT || screen == MORE || screen == LISTEN || screen == HISTORY || screen == ASK && typed.trim().isEmpty())) go(HOME);
        if (screen == CONNECT && !guide.on()) door(); welcome(); if (elsewhere) { elsewhere = false; if (screen == LISTEN) hush(); } sync(); host.redraw();
    }
    // "Listen when opened". Opening it from the phone's menu counts, however short the break. Waking the screen or coming back from the browser doesn't.
    private boolean opening; private long deaf;
    void opened() { opening = true; }
    /** Once the app is really on screen, since Android doesn't hand over the microphone before that. */
    void autoListen() {
        if (!opening) return; opening = false; if (!s.auto || guide.on() || busy || dlg != null || screen == CONNECT || types() && !typed.trim().isEmpty() || screen == LISTEN && (sorting || elsewhere)) return;
        String w = way(); if (w == null || !w.startsWith("a:") && !host.mic()) return; if (screen == LISTEN) { hearing = false; host.stopListening(); } go(HOME); about = null; start(); deaf = host.millis() + 700; sync(); host.redraw();
    }
    private boolean away;
    void pause() { away = true; hearing = false;      // leaving is no time for a bell
        quiet(); left = host.millis(); host.closeDoor(); if (screen == LISTEN && !sorting && !elsewhere) hush(); sync(); }

    // ---------------------------------------------------------------- typing
    private boolean open;
    private boolean types() { return screen == ASK || screen == CHANGE || screen == FOLLOW || screen == TOWN || screen == TYPEKEY; }
    /** The text box is up, so the keys belong to the keyboard first. */
    boolean editing() { return types() && dlg == null && !guide.on(); }
    /** Opens or closes the real text box so it always matches the screen. Called after anything that can change it. */
    private void sync() { boolean w = editing(); if (w == open) return; open = w; if (w) host.openEditor(typed, screen == TYPEKEY); else host.closeEditor(); }
    void typed(String t) { typed = t; pick = -1; scroll = 0; host.redraw(); }
    private void go(int scr) { if (scr != CHAT && scr != MORE) quiet(); if (screen == CONNECT && scr != CONNECT) host.closeDoor(); boolean was = types(); if (scr == HOME || scr == ASK || scr == SETTINGS) back = HOME; screen = scr; heard = -1; row = 0; pick = -1; scroll = 0; typed = ""; if (open && was) { open = false; host.closeEditor(); } }

    // ---------------------------------------------------------------- dialogs
    static final int A_NONE = 0, A_TOWN = 1, A_KEY = 2, A_DEL = 3, A_CLEAR = 4, A_FORGET = 5, A_WEBKEY = 6, A_HELP = 7, A_VOICE = 8, A_MIC = 9, A_EARS = 10, A_TELL = 11;
    static final class Dialog { String title, body; String[] buttons; int sel, act; }
    Dialog dlg;
    private Dialog box(int act, String t, String b, String... btn) { dlg = new Dialog(); dlg.act = act; dlg.title = t; dlg.body = b; dlg.buttons = btn; return dlg; }
    private void info(String t, String b) { box(A_NONE, t, b, "OK"); }
    /** The two things worth setting up, asked once. */
    private void welcome() { if (guide.on() || s.asked || dlg != null || screen != HOME) return; s.asked = true; saved(); box(A_TOWN, "Where do you live?", "If you tell me your town, you can just ask \u201cwhat's open late?\u201d It's only used for your questions.", "Skip", "Add it").sel = 1; }
    private void offerKey() { if (host.key(0).isEmpty()) box(A_KEY, "Let's talk", "Connect Gemini, Google's free helper, and you can ask by voice, get better answers and follow up. You'll need a tablet or computer for about five minutes, and I'll take you through it.", "Later", "Set it up").sel = 1; }
    private void dialogKey(int k) {
        Dialog d = dlg;
        if (k >= SOFT) { int i = k - SOFT, n = d.buttons.length; if (n == 1 && i != 1) return; if (n == 2 && i != 1) d.sel = i / 2; if (n > 2) d.sel = i; k = OK; }
        if (k == LEFT || k == UP) d.sel = Math.max(0, d.sel - 1); else if (k == RIGHT || k == DOWN) d.sel = Math.min(d.buttons.length - 1, d.sel + 1);
        else if (k == BACK) { dlg = null; if (d.act == A_TOWN) offerKey(); }
        else if (k == OK) {
            dlg = null; boolean yes = d.sel == 1;
            if (d.act == A_TOWN) { if (yes) { go(TOWN); first = true; } else offerKey(); }
            else if (d.act == A_KEY && yes) { from = HOME; connect(); }
            else if (d.act == A_DEL && yes) { int at = s.chats.indexOf(chat); boolean b = back == HISTORY || screen == HISTORY; s.chats.remove(chat); chat = null; saved(); go(b ? HISTORY : HOME); if (b) row = Math.max(0, Math.min(at, s.chats.size() - 1)); }
            else if (d.act == A_CLEAR && yes) { s.chats.clear(); chat = null; saved(); info("All cleared", "Your past questions are gone from this phone."); }
            else if (d.act == A_FORGET) { if (yes) { host.setKey(0, ""); s.model = ""; saved(); } else if (d.sel == 2) { from = SETTINGS; connect(); } }
            else if (d.act == A_HELP && yes) { step = 3; row = 0; }
            else if (d.act == A_VOICE) { if (yes) { from = HOME; connect(); } else go(ASK); }
            else if (d.act == A_MIC && yes) host.appSettings("");
            else if (d.act == A_TELL && yes) host.voiceSettings();
            else if (d.act == A_EARS && yes) host.appSettings(pack(way()));
            else if (d.act == A_WEBKEY && yes) { host.setKey(1, ""); }
        }
    }

    // ---------------------------------------------------------------- keys
    void key(int k) {
        if (screen == LISTEN && k != BACK && host.millis() < deaf) return;      // the key press that opened the app can still echo
        if (guide.on()) guide.key(k);
        else if (dlg != null) dialogKey(k);
        else if (k >= SOFT) softPress(k - SOFT);
        else switch (screen) {
            case HOME: homeKey(k); break;
            case ASK: askKey(k); break;
            case HISTORY: historyKey(k); break;
            case VOICES: voicesKey(k); break;
            case READERS: readersKey(k); break;
            case LISTEN: listenKey(k); break;
            case COLORS: colorsKey(k); break;
            case CHANGE: if (k == BACK) { go(CHAT); end(); } else if (k == OK && !typed.trim().isEmpty()) { chat.last().q = typed.trim(); voiced = false; ask(chat); } break;
            case CHAT: chatKey(k); break;
            case MORE: moreKey(k); break;
            case SETTINGS: settingsKey(k); break;
            case CONNECT: connectKey(k); break;
            case FOLLOW: if (k == BACK) { go(CHAT); end(); } else if (k == OK) { String q = typed.trim(); if (!q.isEmpty()) { voiced = false; ask(chat, q); } } break;
            case TOWN: if (k == BACK) townDone(); else if (k == OK) { s.town = typed.trim(); saved(); townDone(); } break;
            default: if (k == BACK) { connect(); step = 3; row = 1; } else if (k == OK) { String t = typed.replaceAll("\\s", ""); if (t.isEmpty()) { connect(); step = 3; row = 1; } else if (!Door.good(t)) info("That's not quite it", "A key is one long word of letters and numbers. Please check that all of it is there."); else gotKeys(t, ""); }
        }
        welcome(); sync(); host.redraw();
    }
    private boolean first;
    private void townDone() { boolean f = first; first = false; go(f ? HOME : SETTINGS); if (f) offerKey(); else row = 2; }
    void tap(float x, float y) {
        if (guide.on()) { guide.tap(x, y); sync(); host.redraw(); return; }
        for (int i = taps.size() - 1; i >= 0; i--) {
            float[] t = taps.get(i); if (x < t[0] || y < t[1] || x > t[0] + t[2] || y > t[1] + t[3]) continue; int c = (int) t[4]; if (c >= 2000) { key(SOFT + c - 2000); return; }
            if (dlg != null) dlg.sel = c; else if (screen == HOME || screen == ASK) pick = c; else if (screen == LISTEN) { key(OK); return; } else row = c; key(OK); return;
        }
    }

    // home: the question box, then what was asked before. Typing narrows the list.
    static final String[] IDEAS = {"What's the weather tomorrow?", "How long do I boil an egg?", "What's open late near me?"};
    final List<Data.Chat> list = new ArrayList<Data.Chat>();
    private void find() {
        list.clear(); String[] w = typed.toLowerCase(Locale.US).trim().split("\\s+");
        for (Data.Chat c : s.chats) { StringBuilder b = new StringBuilder(); for (Data.Turn t : c.turns) b.append(t.q).append(' '); String all = b.toString().toLowerCase(Locale.US); boolean in = true; for (String x : w) in &= all.contains(x); if (in) list.add(c); }
    }
    private boolean ideas() { return screen == HOME && s.chats.isEmpty(); }
    /** How many past questions fit on the main screen without scrolling. */
    private int fits = 3;
    /** Rows under the big button or the box. */
    private int count() { find(); return screen == ASK ? list.size() : Math.min(fits, ideas() ? IDEAS.length : list.size()); }
    private void homeKey(int k) {
        int n = count();
        if (k == UP) pick = pick < 0 ? n - 1 : pick - 1; else if (k == DOWN) pick = pick == n - 1 ? -1 : pick + 1;
        else if (k == BACK) { if (pick >= 0) pick = -1; else host.exit(); }
        else if (k == OK) { if (pick < 0) speak(); else if (ideas()) { voiced = false; ask(null, IDEAS[pick]); } else open(list.get(pick)); }
        else if (k <= 9 || k == LEFT) go(ASK); else if (k == RIGHT) go(SETTINGS);
    }
    private void open(Data.Chat c) { chat = c; go(CHAT); end(); }
    /** Where Back goes from an answer: the main screen, or the full list if it was opened from there. */
    private int back = HOME;
    private void leave() { if (back == HISTORY) { go(HISTORY); row = Math.max(0, s.chats.indexOf(chat)); } else go(HOME); }
    private void historyKey(int k) {
        int n = s.chats.size(); if (k == BACK) { go(SETTINGS); return; } if (n == 0) return; row = Math.min(row, n - 1);
        if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(n - 1, row + 1); else if (k == OK) { open(s.chats.get(row)); back = HISTORY; }
        else if (k == RIGHT) { chat = s.chats.get(row); box(A_DEL, "Delete this one?", "\u201c" + (chat.turns.get(0).q.length() > 60 ? chat.turns.get(0).q.substring(0, 60).trim() + "..." : chat.turns.get(0).q) + "\u201d and its answer will be gone.", "Keep it", "Delete"); }
    }
    /** Typing a question. Past ones that match are listed underneath. */
    private void askKey(int k) {
        int n = count();
        if (k == UP) pick = Math.max(-1, pick - 1); else if (k == DOWN) pick = Math.min(n - 1, pick + 1);
        else if (k == BACK) { if (pick >= 0) pick = -1; else go(HOME); }
        else if (k == OK) { if (pick >= 0) open(list.get(pick)); else if (!typed.trim().isEmpty()) { voiced = false; ask(null, typed.trim()); } }
    }

    // ---------------------------------------------------------------- speaking: one press, talk, and it searches by itself
    float level; String said = "", hiccup = ""; boolean sorting; private Data.Chat about; private int ear;
    /** What listens: "" is Gemini, anything else is a voice app on this phone, null is nothing. Many keypad phones only know simple commands, so Gemini comes first unless the user picked something. */
    String way() {
        boolean g = !host.key(0).isEmpty(); List<String[]> v = host.voices(); if (s.voice == 1) { for (String[] x : v) if (x[0].equals(s.ears)) return x[0]; if (s.ears.isEmpty() && !v.isEmpty()) return v.get(0)[0]; }
        return g ? "" : v.isEmpty() ? null : v.get(0)[0];
    }
    private String named(String id) { if (id == null || id.isEmpty()) return "Gemini"; for (String[] x : host.voices()) if (x[0].equals(id)) return x[1]; return "The voice app"; }
    private static String pack(String id) { if (id == null || id.length() < 3) return ""; id = id.substring(2); int i = id.indexOf('/'); return i < 0 ? id : id.substring(0, i); }
    /** The voice app is showing its own window on top of this one. */
    private boolean elsewhere, asking;
    void speak() { if (busy) return; quiet(); if (screen != LISTEN) about = (screen == CHAT || screen == MORE) && chat != null ? chat : null; start(); }
    private void start() {
        String w = way(); if (w == null) { box(A_VOICE, "Voice needs Gemini", "This phone has no voice typing that apps can use. Connect Gemini for free and I can listen to you. It takes about five minutes.", "Type instead", "Set it up").sel = 1; return; }
        if (!w.startsWith("a:") && !host.mic()) { host.askMic(); return; }
        go(LISTEN); level = 0; said = hiccup = ""; sorting = false; ear++; elsewhere = w.startsWith("a:"); hearing = !elsewhere; if (s.aloud > 0) host.warm(voiceOf(s.reader)); host.listen(w, s.bell, s.noise);
    }
    void micAnswer(boolean yes) { boolean set = asking; asking = false; if (yes) { if (!set) start(); } else { if (set) { s.auto = false; saved(); } box(A_MIC, "I can't hear you yet", "To ask by voice, Sidekick needs the microphone. You can allow it in the phone's settings, under Permissions. It only listens after you press Speak.", "Not now", "Open settings"); } sync(); host.redraw(); }
    /** What the voice app's own window heard, or null if it was closed. */
    void outside(String w) { elsewhere = false; if (screen != LISTEN) return; if (w == null) { hush(); sync(); host.redraw(); } else heard(w); }
    /** Stops without asking anything. */
    private boolean hearing;
    /** The microphone just closed. Rings once each time, however it came to an end. */
    void earShut() { if (!hearing) return; hearing = false; if (s.bell) host.bellOff(); }
    private void hush() { ear++; earShut(); sorting = false; host.stopListening(); Data.Chat c = about; if (c != null && s.chats.contains(c)) open(c); else go(HOME); }
    private void listenKey(int k) {
        if (k == BACK) hush(); else if (k <= 9 || k == LEFT) { Data.Chat c = about; hush(); go(c != null ? FOLLOW : ASK); }
        else if (k == OK && !sorting) { if (!hiccup.isEmpty()) start(); else host.finishListening(); }
    }
    void loud(float v) { if (screen == LISTEN) { level = level * .6f + v * .4f; host.redraw(); } }
    void partial(String w) { if (screen == LISTEN) { said = w; host.redraw(); } }
    void heard(String w) {
        if (screen != LISTEN) return; earShut(); w = w.trim(); if (w.isEmpty()) { oops("I didn't catch that."); return; }
        sorting = false; ear++; voiced = true; host.stopListening(); ask(about, w); sync(); host.redraw();
    }
    private void oops(String why) { sorting = false; hiccup = why; level = 0; host.redraw(); }
    /** The recording is ready, or null if nobody spoke. */
    void recorded(byte[] wav) {
        if (screen != LISTEN) return; earShut(); if (wav == null) { oops("I didn't hear anything."); return; }
        sorting = true; host.redraw(); final byte[] w = wav; final int mine = ear; final Engine e = new Engine(host.net(), host.key(0), "", s.model, s.town, "");
        host.background(new Runnable() { @Override public void run() { final Engine.Answer a = e.hear(w); host.ui(new Runnable() { @Override public void run() { if (mine != ear || screen != LISTEN) return; if (!a.error.isEmpty()) oops(a.error); else { s.model = e.model; heard(a.text); } } }); } });
    }
    /** quiet: nothing was understood. Otherwise listening itself failed, and code says how. */
    void earTrouble(boolean quiet, int code) {
        if (screen != LISTEN) return; earShut(); if (quiet) { oops("I didn't catch that."); return; }
        elsewhere = false; String w = way(); if (w == null || w.isEmpty()) { oops("The microphone didn't start (" + code + "). Another app may be using it."); return; }
        String n = named(w); if (w.startsWith("s:")) for (String[] x : host.voices()) if (x[0].startsWith("a:") && pack(x[0]).equals(pack(w)) && host.canHear(w)) { s.voice = 1; s.ears = x[0]; saved(); start(); return; }      // the same app can listen in its own window
        if (code == 9 && !host.canHear(w)) { oops(n + " isn't allowed to use the microphone yet."); needsMic(w); }
        else oops(n + " couldn't listen (" + code + "). You can choose another one in Settings, under Listen with.");
    }
    private void needsMic(String id) { String n = named(id); box(A_EARS, "One more permission", n + " needs to use the microphone too. In its settings, open Permissions, then Microphone, and allow it. Then come back and press Speak.", "Not now", "Open settings").sel = 1; host.redraw(); }
    // choosing what listens
    private void voicesKey(int k) {
        List<String[]> v = host.voices(); int n = 2 + v.size(); if (k == BACK) { go(SETTINGS); row = 6; return; }
        if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(n - 1, row + 1);
        else if (k == OK) {
            int i = Math.min(row, n - 1); s.voice = i == 0 ? 0 : i == 1 ? 2 : 1; if (i > 1) s.ears = v.get(i - 2)[0]; saved(); go(SETTINGS); row = 6;
            if (i == 1 && host.key(0).isEmpty()) info("Gemini first", "Connect Gemini near the top of this list, and then I can listen through it."); else if (i > 1 && !host.canHear(s.ears)) needsMic(s.ears);
        }
    }
    /** Something on screen is moving, so it needs drawing again soon. */
    boolean moving() { return dlg == null && !guide.on() && (busy && screen == CHAT || screen == LISTEN && hiccup.isEmpty()); }

    // ---------------------------------------------------------------- asking
    int token; boolean busy; String doing = "";
    private String when() { int n = host.now(), day = (n - Dates.mod(n, 1440)) / 1440; int[] p = Dates.parts(day); return new String[]{"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"}[Dates.dow(day)] + ", " + Dates.MON[p[1] - 1] + " " + p[2] + ", " + p[0] + ", " + clock(n); }
    static String clock(int at) { int m = Dates.mod(at, 1440), h = m / 60; return (h + 11) % 12 + 1 + (m % 60 < 10 ? ":0" : ":") + m % 60 + (h < 12 ? " am" : " pm"); }
    private void ask(Data.Chat c, String q) { if (c == null) c = new Data.Chat(); Data.Turn t = new Data.Turn(); t.q = q.length() > 1000 ? q.substring(0, 1000) : q; c.turns.add(t); ask(c); }
    /** Answers the last question of this chat. */
    private void ask(final Data.Chat c) {
        quiet();
        final Data.Turn t = c.last(); t.a = t.note = t.error = ""; t.from.clear(); c.at = host.now(); s.top(c); chat = c; saved(); go(CHAT); end(); busy = true; doing = "Getting started"; final int mine = ++token;
        final Engine e = new Engine(host.net(), host.key(0), host.key(1), s.model, s.town, when()); final List<Data.Turn> past = new ArrayList<Data.Turn>(c.turns.subList(0, c.turns.size() - 1));
        host.background(new Runnable() { @Override public void run() {
            final Engine.Answer a = e.ask(past, t.q, new Engine.Progress() { @Override public void now(final String w) { host.ui(new Runnable() { @Override public void run() { if (mine == token) { doing = w; host.redraw(); } } }); } });
            host.ui(new Runnable() { @Override public void run() {
                if (mine != token) return; busy = false; t.a = a.text; t.note = a.note; t.error = a.error; t.from.clear(); t.from.addAll(a.from); s.model = e.model; saved(); if (screen == CHAT && chat == c) { end(); if (!away && dlg == null && (s.aloud == 2 || s.aloud == 1 && voiced)) tell(t.a.isEmpty() ? t.error : t.a, false); } host.redraw();
            } });
        } });
    }
    private void cancel() { token++; busy = false; Data.Turn t = chat.last(); if (t.a.isEmpty()) { t.error = "You stopped this one."; saved(); } }
    private boolean toEnd;
    /** Scrolls so the newest question is at the top. */
    private void end() { toEnd = true; }
    private void chatKey(int k) {
        if (busy) { if (k == BACK) { cancel(); } return; }
        if (k == UP) scroll = Math.max(0, scroll - 60); else if (k == DOWN) scroll += 60; else if (k == BACK) leave(); else if (k == RIGHT) go(MORE); else if (k == LEFT && talking) quiet(); else if (k == LEFT || k <= 9) go(FOLLOW); else if (k == OK) { if (chat.last().a.isEmpty()) ask(chat); else speak(); }
    }
    // everything else that can be done with an answer: its sources first
    // ---- reading answers out loud
    boolean talking; private boolean voiced, asked, moaned;      // voiced: the last question was spoken. asked: they chose to hear this one
    private String reading = ""; private boolean stand;      // what's being read, and if the phone's voice is standing in for ours
    private void tell(String words, boolean chosen) { read(words, chosen, voiceOf(s.reader), false); }
    private void read(String words, boolean chosen, String with, boolean picked) { String w = Engine.aloud(words); if (w.isEmpty()) return; asked = chosen; talking = true; stand = false; reading = w; host.say(w, with, picked); }
    /** Sidekick's own voices: {id, name}. The first is the usual one. */
    static final String[][] OWN = {{"v:hfc_female", "Woman"}, {"v:joe", "Man"}};
    /** The choice in the settings, as Host.say() wants it. */
    private String voiceOf(String r) { return r.equals(Data.PHONE) ? "" : r.isEmpty() ? host.ownVoices() ? OWN[0][0] : "" : r.startsWith("v:") && !host.ownVoices() ? "" : r; }
    private void quiet() { if (talking) { talking = false; host.stopSaying(); } }
    /** Finished reading. code 0 means all went well; otherwise it says what stopped the voice. */
    void toldYou(int code) {
        if (!talking) return;
        if (code >= 300 && !stand) {      // ours didn't work, so the phone's voice reads it instead
            if (screen == READERS) { talking = false; heard = -1; info("That voice didn't start", "Something went wrong (" + code + "). Until it works, the phone's own voice will read your answers."); sync(); host.redraw(); return; }
            stand = true; host.say(reading, "", false); return;
        }
        talking = false;
        if (code != 0 && dlg == null && (asked || !moaned)) { moaned = true; box(A_TELL, "I couldn't read it out", "The phone's reading voice didn't start (" + code + "). Check Text-to-speech in the phone's settings, and that a voice is chosen there.", "Not now", "Open settings").sel = 1; }
        sync(); host.redraw();
    }
    private int more() { return chat.last().from.size() + 4; }
    private void moreKey(int k) {
        Data.Turn t = chat.last(); int n = t.from.size();
        if (k == BACK || k == LEFT) { go(CHAT); end(); } else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(more() - 1, row + 1);
        else if (k == OK) {
            if (row < n) { if (!host.browse(t.from.get(row)[1])) info("No browser", "This phone couldn't open that page."); }
            else if (row == n) { if (t.a.isEmpty()) info("No answer yet", "There's nothing to read for this question."); else { quiet(); go(CHAT); end(); tell(t.a, true); } }
            else if (row == n + 1) { if (t.a.isEmpty()) info("No answer yet", "There's nothing to send for this question."); else if (!host.text(t.a)) info("No messages app", "This phone couldn't open its messages."); }
            else if (row == n + 2) { String q = t.q; go(CHANGE); typed = q; }
            else box(A_DEL, "Delete this one?", "This question and its answer will be gone from your list.", "Keep it", "Delete");
        }
    }

    // ---------------------------------------------------------------- settings
    static final String[] SET = {"Past questions", "Gemini", "Your town", "Colours", "Dark mode", "Text size", "Listen with", "Ignore background", "Listen when opened", "Bell sound", "Read aloud", "Reading voice", "Web search", "Soft keys", "Soft key labels", "Clear past questions", "Tutorial", "About"}, SIZE = {"Normal", "Large", "Extra large"}, ALOUD = {"Off", "If I speak", "Always"}, NOISE = {"Normal", "More", "Most"};
    private int from = SETTINGS;
    private void settingsKey(int k) {
        boolean flip = k == OK || k == LEFT || k == RIGHT; int d = k == LEFT ? -1 : 1, r = row - 1;
        if (k == BACK) { go(HOME); } else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(SET.length - 1, row + 1);
        else if (r == 3 && flip) { s.dark = !s.dark; saved(); } else if (r == 4 && flip) { s.size = Dates.mod(s.size + d, 3); saved(); } else if (r == 8 && flip) { s.bell = !s.bell; saved(); } else if (r == 9 && flip) { s.aloud = Dates.mod(s.aloud + d, 3); saved(); } else if (r == 7 && flip) { s.auto = !s.auto; saved(); if (s.auto) { String w = way(); if (w == null) { s.auto = false; saved(); box(A_VOICE, "Voice needs Gemini", "This phone has no voice typing that apps can use. Connect Gemini for free and I can listen to you.", "Type instead", "Set it up").sel = 1; } else if (!w.startsWith("a:") && !host.mic()) { asking = true; host.askMic(); } } } else if (r == 13 && flip) switchBar(); else if (r == 6 && flip) { s.noise = Dates.mod(s.noise + d, 3); saved(); } 
        else if (k == OK) switch (r) {
            case -1: go(HISTORY); break;
            case 0: if (host.key(0).isEmpty()) { from = SETTINGS; connect(); } else box(A_FORGET, "Gemini is connected", "It's kept locked on this phone. You can remove it or connect a different key.", "Keep", "Remove", "Change"); break;
            case 1: go(TOWN); typed = s.town; break;
            case 2: go(COLORS); row = Math.max(0, s.color - firstColor()); break;
            case 5: go(VOICES); if (s.voice == 2) row = 1; else if (s.voice == 1) { List<String[]> v = host.voices(); for (int i = 0; i < v.size(); i++) if (v.get(i)[0].equals(way())) row = i + 2; } break;
            case 10: go(READERS); { List<String[]> v = readers(); for (int i = 0; i < v.size(); i++) if (v.get(i)[0].equals(chosen())) row = i; } break;
            case 11: if (host.key(1).isEmpty()) info("Web search", "This is free and works without an account, but it has a small limit. If you run into it, you can add a free Tavily key on the same page as your Gemini key."); else box(A_WEBKEY, "Your own search key", "Your free Tavily key gives you up to 1,000 searches a month.", "Keep it", "Remove"); break;
            case 12: guide.setUp(false); break;
            case 14: if (s.chats.isEmpty()) info("Nothing to clear", "You don't have any past questions yet."); else box(A_CLEAR, "Clear everything?", "All your past questions and answers will be deleted from this phone.", "Keep them", "Clear"); break;
            case 15: guide.tour(); break;
            case 16: info("Sidekick " + VERSION, "Part of T9Tools by riddlesdumbapps\n\nQuestions go to Tavily for web search, and your voice and questions go to Google if you connect Gemini. On its free plan, people may review them, so leave out private things. Answers can be wrong, so check what matters.\n\nThe built-in voices are made on this phone, and nothing is sent anywhere. They use Piper voices, sherpa-onnx and eSpeak NG, which are free software."); break;
        }
    }
    // choosing what reads answers out: OK plays a voice, and OK again keeps it
    private int heard = -1;
    private String chosen() { return s.reader.isEmpty() || s.reader.startsWith("v:") && !host.ownVoices() ? host.ownVoices() ? OWN[0][0] : Data.PHONE : s.reader; }
    /** {id, name, about}. */
    private List<String[]> readers() {
        List<String[]> l = new ArrayList<String[]>(); if (host.ownVoices()) for (String[] o : OWN) l.add(new String[]{o[0], o[1], "Built in, works offline"});
        l.add(new String[]{Data.PHONE, "Phone's voice", "Set in the phone's settings"}); List<String[]> v = host.readers(); if (v.size() > 1) for (String[] x : v) l.add(new String[]{x[0], x[1], "Voice app on this phone"}); return l;
    }
    private String readerName() { String c = chosen(); for (String[] x : readers()) if (x[0].equals(c)) return x[1]; return "Phone's voice"; }
    private void readersKey(int k) {
        List<String[]> v = readers(); if (k == BACK) { go(SETTINGS); row = 11; return; } row = Math.min(row, v.size() - 1);
        if (k == UP || k == DOWN) { int r = Math.max(0, Math.min(v.size() - 1, row + (k == UP ? -1 : 1))); if (r != row) { quiet(); row = r; heard = -1; } }
        else if (k == LEFT) quiet();
        else if (k == OK) { String id = v.get(row)[0]; if (heard == row) { s.reader = id; saved(); go(SETTINGS); row = 11; } else { quiet(); heard = row; read("Hi, I'm Sidekick. This is how I sound when I read your answers.", true, voiceOf(id), true); } }
    }
    private void drawReaders() {
        title("Reading voice", null); List<String[]> v = readers(); int n = v.size(); row = Math.min(row, n - 1); String c = chosen(); float y0 = 34, view = H - foot() - y0; follow(row * 46, 46, view, n * 46); g.clip(0, y0, W, view); float y = y0 - scroll;
        for (int i = 0; i < n; i++, y += 46) {
            boolean on = i == row; rowBox(y, 46, on, i); g.text(fit(v.get(i)[1], W - 66, 14.5f, true), 20, y + 20, 14.5f, true, ink(on), Gfx.LEFT); g.text(fit(on ? heard == i ? "Press OK again to use it" : "Press OK to hear it" : v.get(i)[2], W - 66, 13, false), 20, y + 36, 13, false, soft(on), Gfx.LEFT);
            if (v.get(i)[0].equals(c)) { g.dot(W - 28, y + 23, 9, Skin.PRIMARY); g.path(new float[]{W - 32, y + 23, W - 29, y + 26.5f, W - 23.5f, y + 19.5f}, 3, 2.2f, Skin.ON_PRIMARY); }
        }
        scrollbar(y0, view, n * 46); g.unclip(); footer(heard == row ? "OK: use this one \u00b7 Back: return" : "OK: hear it \u00b7 Back: return");
    }
    /** "Match phone" is only there when Android has a colour to match. */
    private int firstColor() { return host.phoneColor() == 0 ? 1 : 0; }
    private void colorsKey(int k) {
        int n = Skin.NAMES.length - firstColor(); if (k == BACK || k == OK) { go(SETTINGS); row = 3; return; }
        if (k == LEFT) row = Math.max(0, row - 1); else if (k == RIGHT) row = Math.min(n - 1, row + 1); else if (k == UP && row >= 3) row -= 3; else if (k == DOWN) { if (row + 3 < n) row += 3; else if (row / 3 < (n - 1) / 3) row = n - 1; } else return;
        s.color = row + firstColor(); saved();
    }

    // ---------------------------------------------------------------- connecting Gemini
    String address, code = ""; boolean checking, seen; int step;      // 0: what it is, 1: open the page, 2: the code, 3: other ways
    private void connect() { int f = from; go(CONNECT); from = f; step = 0; seen = false; code = "" + (1000 + new Random().nextInt(9000)); door(); }
    private void door() { address = host.openDoor(code); }
    /** The page was opened on the tablet, so the phone moves on by itself. */
    void doorOpened() { if (screen != CONNECT || checking) return; seen = true; if (step < 2 && dlg == null) { step = 2; scroll = 0; } host.redraw(); }
    private void help() { box(A_HELP, "Page not opening?", "Check that both are on the same Wi-Fi, and not a guest one. Type the address in the bar at the very top of the browser, starting with http and not https. If it still won't open, there are other ways to add a key.", "Go back", "Other ways").sel = 0; }
    private void connectKey(int k) {
        if (checking) { if (k == BACK) { checking = false; door(); } return; }
        if (k == BACK || k == LEFT) { scroll = 0; if (step == 3) step = 2; else if (step > 0) step--; else if (k == BACK) { go(from); if (from == SETTINGS) row = 1; } }
        else if (step == 3) {
            if (k == UP) row = 0; else if (k == DOWN) row = 1;
            else if (k == OK && row == 0) { String t = host.paste(); t = t == null ? "" : t.replaceAll("\\s", ""); if (Door.good(t)) gotKeys(t, ""); else info("No key copied yet", "Text the key to yourself from another device. Open the message on this phone, copy the key, then come back and choose this again."); }
            else if (k == OK) go(TYPEKEY);
        }
        else if (k == UP) scroll = Math.max(0, scroll - 40); else if (k == DOWN) scroll += 40;
        else if (k == OK || k == RIGHT) { if (step == 2) { if (k == OK) help(); } else if (step == 1 && address == null) door(); else { step++; scroll = 0; } }
    }
    /** A key came in, from the page, the clipboard or the keypad. It's tried out before it's kept. */
    void gotKeys(final String g, String t) {
        if (screen != CONNECT && screen != TYPEKEY) return; if (screen == TYPEKEY) { int f = from; go(CONNECT); from = f; address = null; }
        if (!t.isEmpty()) host.setKey(1, t); if (g.isEmpty()) { go(from); info("Web search key added", "You now have up to 1,000 free searches a month."); sync(); host.redraw(); return; }
        checking = true; final Engine e = new Engine(host.net(), g, "", "", "", "");
        host.background(new Runnable() { @Override public void run() { final String bad = e.test(); host.ui(new Runnable() { @Override public void run() {
            if (!checking) return; checking = false;
            if (bad.isEmpty()) { host.setKey(0, g); s.model = ""; saved(); go(HOME); info("Gemini is connected", "Press Speak and ask me anything. On Google's free plan, people may hear or read what you ask, so it's best to leave out private things."); } else { step = 2; info("That didn't work", bad); door(); }
            sync(); host.redraw();
        } }); } });
        sync(); host.redraw();
    }

    // ---------------------------------------------------------------- soft keys, the same as in the other T9Tools apps
    boolean softOn() { return s.soft == 1 || s.soft == 0 && host.softKeys(); }
    void softSeen() { if (!softOn() && !guide.on()) { s.soft = 1; saved(); } }
    boolean phoneBar() { return s.bar == 1 && softOn() && host.phoneBar(); }
    private boolean onPhone() { return phoneBar() && !editing(); }
    private float barHeight() { return softOn() && !onPhone() ? Guide.BAR : 0; }
    String[] phoneWords() { if (!onPhone()) return new String[]{"", "", ""}; String[] l = labels(); return guide.on() ? guide.words(l) : l; }
    private void switchBar() { s.bar = 1 - s.bar; saved(); if (s.bar == 1 && !phoneBar()) info("They'll stay in the app", softOn() ? "This phone doesn't seem to have a label bar of its own, so there's nowhere else to put them." : "Turn on Soft keys first, and then the words can go on the phone's own bar."); }
    void teachKey(int c) { guide.teachKey(c); welcome(); sync(); host.redraw(); }
    @Override public boolean phoneHasSoft() { return host.softKeys(); }
    @Override public void softDone(int state, int[] codes, boolean first) {
        s.soft = state; System.arraycopy(codes, 0, s.keys, 0, 3); System.arraycopy(codes, 0, soft.learned, 0, 3); saved();
        if (first) guide.tour(); else info(state == 1 ? "All set" : "Soft keys are off", state == 1 ? "The words at the bottom of the screen show what each key does. You can set them up again here any time." : "Everything still works with the arrows, OK and the number keys. You can turn them on again here.");
    }
    String[] labels() {
        if (dlg != null) { String[] b = dlg.buttons; return b.length == 1 ? new String[]{"", b[0], ""} : b.length == 2 ? new String[]{b[0], "OK", b[1]} : b; }
        switch (screen) {
            case HOME: return new String[]{"Type", "Speak", "Settings"};
            case ASK: count(); return new String[]{"Speak", pick < 0 ? "Ask" : "Open", pick < 0 ? "Cancel" : "Back"};
            case HISTORY: return s.chats.isEmpty() ? new String[]{"", "", "Back"} : new String[]{"Delete", "Open", "Back"};
            case LISTEN: return new String[]{"Type", sorting ? "" : hiccup.isEmpty() ? "Done" : "Speak", "Cancel"};
            case CHAT: return busy ? new String[]{"", "", "Stop"} : new String[]{chat.last().a.isEmpty() ? "Try again" : talking ? "Quiet" : "Type", "Speak", "More"};
            case CHANGE: return new String[]{"", "Ask", "Cancel"};
            case MORE: return new String[]{"", "Choose", "Back"};
            case READERS: return new String[]{talking ? "Quiet" : "", heard == row ? "Use" : "Hear", "Back"};
            case CONNECT: return checking ? new String[]{"", "", "Stop"} : step == 0 ? new String[]{"", "Start", "Cancel"} : step == 1 ? new String[]{"Previous", address == null ? "Try again" : "Next", "Help"} : step == 2 ? new String[]{"Previous", "", "Help"} : new String[]{"", "Choose", "Back"};
            case FOLLOW: return new String[]{"", "Ask", "Cancel"};
            case TOWN: case TYPEKEY: return new String[]{"", "Save", "Cancel"};
            default: return new String[]{"", "Choose", "Back"};
        }
    }
    private void softPress(int i) {
        if (screen == HOME) { if (i == 0) go(ASK); else if (i == 1) speak(); else go(SETTINGS); }
        else if (screen == ASK && i == 0) speak();
        else if (screen == READERS) { if (i == 0) quiet(); else readersKey(i == 1 ? OK : BACK); }
        else if (screen == HISTORY) historyKey(i == 0 ? RIGHT : i == 1 ? OK : BACK);
        else if (screen == LISTEN) listenKey(i == 0 ? LEFT : i == 1 ? OK : BACK);
        else if (screen == CHAT) { if (busy) { if (i == 2) cancel(); } else if (i == 0) chatKey(chat.last().a.isEmpty() ? OK : LEFT); else if (i == 1) speak(); else chatKey(RIGHT); }
        else if (screen == CONNECT && !checking && step > 0 && step < 3) { if (i == 0) connectKey(LEFT); else if (i == 2) help(); else if (step == 1) connectKey(OK); }
        else if (i > 0) key(i == 1 ? OK : BACK);
    }

    // ---------------------------------------------------------------- the tour
    private Data real; private String was;
    private Data.Chat demo(int ago, String q, String a, String... from) { Data.Chat c = new Data.Chat(); c.at = host.now() - ago; Data.Turn t = new Data.Turn(); t.q = q; t.a = a; for (int i = 0; i < from.length; i += 2) t.from.add(new String[]{from[i], from[i + 1]}); c.turns.add(t); return c; }
    @Override public void tourBegin() {
        real = s; real.tour = false; host.save(real.save()); s = new Data(); s.soft = real.soft; System.arraycopy(real.keys, 0, s.keys, 0, 3); s.dark = real.dark; s.bar = real.bar; s.size = real.size; s.color = real.color; s.asked = true; dlg = null;
        s.chats.add(demo(30, "What time does the library close?", "The library closes at 8:00 pm today.\n- It opens again at 10:00 am tomorrow.\n- Holiday hours can be different.", "Library hours and locations", "https://library.example", "City guide", "https://city.example"));
        s.chats.add(demo(1500, "How long do I boil an egg?", "About 7 minutes for a jammy yolk, or 10 to 12 for a hard one.")); s.chats.add(demo(3000, "Who invented the zipper?", "Whitcomb Judson patented an early one in 1893."));
    }
    @Override public int tourSteps() { return 8; }
    @Override public Guide.Step tourShow(int i) {
        boolean k = softOn(); go(HOME); chat = s.chats.get(0); busy = false;
        switch (i) {
            case 0: return new Guide.Step("Meet Sidekick", "Ask a question out loud and get a short answer. These are made-up examples, so nothing here is yours.");
            case 1: return k ? new Guide.Step("Press once and talk", "The middle key starts listening, and so does OK. Talk after the bell. When you stop, I look it up right away.").keys() : new Guide.Step("Press once and talk", "Press OK, and talk after the bell. When you stop, I look it up right away.").area(new float[]{60, 40, 120, 120});
            case 2: go(LISTEN); sorting = false; hiccup = ""; said = "what time does the library"; level = .5f; return new Guide.Step("I'm listening", "Just talk normally. I stop by myself when you pause, and a second bell tells you so.").area(new float[]{4, 4, 232, 130});
            case 3: go(CHAT); end(); return new Guide.Step("The answer comes first", "I read it out loud too. Press Speak again to follow up. Right shows the sources, and lets you fix the question if I misheard.").area(new float[]{0, 32, 240, 122});
            case 4: go(ASK); typed = "what time does the libr"; return new Guide.Step("Rather type?", k ? "Choose Type, or press any number key, and the box opens." : "Press any number key and the box opens.").area(new float[]{2, 33, 236, 48});
            case 5: pick = 0; return new Guide.Step("What you asked before", "Your latest questions are here, and you can read them without a signal. The rest are in Settings, under Past questions.").at(0, 1, 2);
            case 6: go(SETTINGS); return new Guide.Step("Make it yours", "Connect Google's free Gemini for voice, add your town, and pick the colours you like.").at(1, 2, 3);
            default: return new Guide.Step("One thing to know", "What you ask goes over the internet, so leave out private things. Answers can be wrong now and then, so check anything important.");
        }
    }
    @Override public void tourEnd() { s = real; dlg = null; chat = null; go(HOME); }

    // ---------------------------------------------------------------- drawing
    private Gfx g; private float W, H; private Skin skin; private int skinFor = -1;
    static final float[] FIELD = {8, 37, 224, 38};
    /** The colours in use right now. */
    Skin skin() { int own = s.color == 0 ? host.phoneColor() : 0, k = s.color * 2 + (s.dark ? 1 : 0) + own * 31; if (skin == null || skinFor != k) { skin = new Skin(s.color, own, s.dark); skinFor = k; } return skin; }
    void draw(Gfx gg) {
        g = skin().on(gg); W = g.width(); H = g.height() - barHeight(); taps.clear();
        if (guide.on() && !guide.touring()) { H = g.height(); guide.drawSetup(g); return; }
        g.rect(0, 0, W, g.height(), Skin.SURFACE);
        switch (screen) {
            case HOME: drawHome(); break; case ASK: drawAsk(); break; case HISTORY: drawHistory(); break; case VOICES: drawVoices(); break; case READERS: drawReaders(); break; case LISTEN: drawListen(); break; case COLORS: drawColors(); break; case CHAT: drawChat(); break; case MORE: drawMore(); break; case SETTINGS: drawSettings(); break; case CONNECT: drawConnect(); break;
            case FOLLOW: title("Ask a follow-up", null); field("What else?"); { float y = para("You asked: " + fit(chat.last().q, 2 * W - 90, 13, false), 82, 13, Skin.ON_V, false); para(chat.last().a, y + 5, 14, Skin.ON, false); if (foot() > 0) g.rect(0, H - foot(), W, foot(), Skin.SURFACE); } footer("OK: ask \u00b7 Back: return"); break;
            case CHANGE: title("Fix the question", null); field(""); para("Change what I misheard, and I'll look it up again.", 84, 14, Skin.ON_V, false); footer("OK: ask \u00b7 Back: return"); break;
            case TOWN: title("Your town", null); field(""); para("Add your province or state too, like \u201cPrince Albert, SK\u201d. It helps with hours, weather and places near you.", 84, 14, Skin.ON_V, false); footer("OK: save \u00b7 Back: leave as is"); break;
            default: title("Type your key", null); field(""); para("Capital letters matter. This is the slow way, so if you can, go back and use the page on your Wi-Fi.", 84, 14, Skin.ON_V, false); footer("OK: save \u00b7 Back: return");
        }
        if (guide.touring()) { guide.drawTour(g, taps, labels(), softOn(), !onPhone() && softOn()); return; }
        if (dlg != null) { taps.clear(); drawDialog(); }
        if (barHeight() > 0) { int n = taps.size(); Guide.bar(g, labels(), -1, taps); for (int i = n; i < taps.size(); i++) taps.get(i)[4] += 1000; }
    }
    /** The hint line at the bottom, which the soft key labels replace. */
    private float foot() { return softOn() ? 0 : 20; }
    private void footer(String t) { if (softOn()) return; g.rect(0, H - 20, W, 20, Skin.BOX); float z = 12; while (g.measure(t, z, false) > W - 8) z -= .25f; g.text(t, W / 2, H - 6, z, false, Skin.ON_V, Gfx.CENTER); }
    private void title(String t, String r) { float rw = r == null ? 0 : g.measure(r, 13, false) + 10; g.text(fit(t, W - 24 - rw, 18, true), 12, 24, 18, true, Skin.ON, Gfx.LEFT); if (r != null) g.text(r, W - 12, 24, 13, false, Skin.ON_V, Gfx.RIGHT); }
    private void field(String hint) {
        boolean on = pick < 0; g.round(FIELD[0], FIELD[1], FIELD[2], FIELD[3], 19, on ? Skin.PC : Skin.BOX); if (on) g.outline(FIELD[0], FIELD[1], FIELD[2], FIELD[3], 19, 2, Skin.PRIMARY);
        if (guide.touring()) g.text(typed, 24, 62, 17, false, Skin.ON, Gfx.LEFT); else if (typed.isEmpty() && !hint.isEmpty()) g.text(hint, 28, 61.5f, 15, false, Skin.ON_V, Gfx.LEFT);
    }
    private String fit(String t, float w, float z, boolean b) { if (g.measure(t, z, b) <= w) return t; int n = t.length(); while (n > 1 && g.measure(t.substring(0, n).trim() + "...", z, b) > w) n--; return t.substring(0, n).trim() + "..."; }
    private float para(String t, float y, float z, int c, boolean mid) { for (String l : wrap(g, t, W - 24, z)) { y += z + 4; g.text(l, mid ? W / 2 : 12, y, z, false, c, mid ? Gfx.CENTER : Gfx.LEFT); } return y; }
    private void follow(float top, float h, float view, float total) { if (top - 14 < scroll) scroll = top - 14; if (top + h + 14 > scroll + view) scroll = top + h + 14 - view; scroll = Math.max(0, Math.min(scroll, Math.max(0, total - view))); }
    private void scrollbar(float y0, float view, float total) { if (total <= view + 1) return; float b = Math.max(14, view * view / total); g.round(W - 4, y0 + (view - b) * scroll / (total - view), 2.5f, b, 1.25f, Skin.LINE); }
    /** One card in a list. */
    private void rowBox(float y, float h, boolean on, int id) { g.round(8, y + 2, W - 16, h - 4, 14, on ? Skin.PC : Skin.BOX); if (on) g.outline(9, y + 3, W - 18, h - 6, 13, 2, Skin.PRIMARY); taps.add(new float[]{8, y, W - 16, h, id}); }
    private int ink(boolean on) { return on ? Skin.ON_PC : Skin.ON; }
    private int soft(boolean on) { return on ? Skin.ON_PC : Skin.ON_V; }
    private String ago(int at) { int t = (host.now() - Dates.mod(host.now(), 1440)) / 1440, d = (at - Dates.mod(at, 1440)) / 1440; return d == t ? clock(at) : d == t - 1 ? "Yesterday" : Dates.md(d); }
    private void past(Data.Chat c, float y, boolean on, int id) {
        rowBox(y, 46, on, id); Data.Turn t = c.last(); String w = ago(c.at); float ww = g.measure(w, 12, false) + 8; g.text(fit(c.turns.get(0).q, W - 40 - ww, 14, true), 20, y + 20, 14, true, ink(on), Gfx.LEFT); g.text(w, W - 20, y + 20, 12, false, soft(on), Gfx.RIGHT);
        g.text(fit((t.a.isEmpty() ? "No answer yet" : t.a).replace('\n', ' '), W - 40, 13, false), 20, y + 36, 13, false, soft(on), Gfx.LEFT);
    }

    /** Everything has its place and nothing scrolls. The newest questions sit at the bottom, as many as fit. */
    private void drawHome() {
        boolean id = ideas(), tall = H > 330; float view = H - foot(), rad = tall ? 50 : 34; fits = tall ? 3 : 2; int n = count(); pick = Math.min(pick, n - 1); float list0 = view - fits * 46 - 6, hz = tall ? 19 : 16, y;
        List<String> hi = tall ? wrap(g, "What would you like to know?", W - 70, hz) : Arrays.asList("What would you like to know?"); y = tall ? 30 : 24; for (String l : hi) { g.text(l, W / 2, y, hz, true, Skin.ON, Gfx.CENTER); y += 24; }
        float top = y - 16, end = list0 - 22, cy = top + (end - top - 20) / 2; Skin.wavy(g, W / 2, cy, rad, 0, pick < 0 ? Skin.PRIMARY : Skin.SC); Skin.mic(g, W / 2, cy, rad * .8f, pick < 0 ? Skin.ON_PRIMARY : Skin.ON_SC); taps.add(new float[]{W / 2 - rad, cy - rad, 2 * rad, 2 * rad, -1});
        g.text("Press once and ask", W / 2, cy + rad + (tall ? 21 : 17), 13.5f, false, Skin.ON_V, Gfx.CENTER);
        g.text(id ? "You could ask" : "Recent", 14, list0 - 6, 12.5f, true, Skin.PRIMARY, Gfx.LEFT); if (!id && list.size() > n) g.text("More in Settings", W - 14, list0 - 6, 12, false, Skin.ON_V, Gfx.RIGHT);
        y = list0; for (int i = 0; i < n; i++, y += 46) { boolean on = i == pick; if (!id) { past(list.get(i), y, on, i); continue; } rowBox(y, 46, on, i); g.text(fit(IDEAS[i], W - 40, 14.5f, false), 20, y + 28, 14.5f, false, ink(on), Gfx.LEFT); }
        footer(pick < 0 ? "OK: speak \u00b7 Numbers: type \u00b7 Right: settings" : "OK: open \u00b7 Back: to the top");
    }
    private void drawHistory() {
        int n = s.chats.size(); title("Past questions", n == 0 ? null : "" + n); if (n == 0) { para("Nothing here yet. Your questions and answers will be kept on this phone.", 44, 15, Skin.ON_V, false); footer("Back: return"); return; }
        row = Math.min(row, n - 1); float y0 = 34, view = H - foot() - y0, total = n * 46 + 4; follow(row * 46, 46, view, total); g.clip(0, y0, W, view); float y = y0 - scroll; for (int i = 0; i < n; i++, y += 46) if (y < y0 + view && y + 46 > y0) past(s.chats.get(i), y, i == row, i);
        scrollbar(y0, view, total); g.unclip(); footer("OK: open \u00b7 Right: delete \u00b7 Back");
    }
    private void drawAsk() {
        title("Type your question", null); field("Ask me anything"); int n = count(); pick = Math.min(pick, n - 1); float y0 = 100, view = H - foot() - y0, total = n * 46; if (pick < 0) scroll = 0; else follow(pick * 46, 46, view, total);
        g.text(n > 0 ? typed.trim().isEmpty() ? "Asked before" : "Asked before, like this" : typed.trim().isEmpty() ? "" : "OK asks this", 14, 93, 12.5f, true, Skin.PRIMARY, Gfx.LEFT); g.clip(0, y0, W, view); float y = y0 - scroll; for (int i = 0; i < n; i++, y += 46) if (y < y0 + view && y + 46 > y0) past(list.get(i), y, i == pick, i);
        scrollbar(y0, view, total); g.unclip(); footer(pick < 0 ? "OK: ask \u00b7 Back: return" : "OK: open \u00b7 Back: to the box");
    }
    private void drawListen() {
        boolean tall = H > 330, bad = !hiccup.isEmpty(); float view = H - foot(), cy = view * (tall ? .4f : .43f), rad = tall ? 46 : 34, turn = bad ? 0 : (host.millis() % 24000) / 24000f * 6.2832f, wave = bad ? 0 : sorting ? 4 + 3 * (float) Math.sin(host.millis() / 160.) : level * (tall ? 34 : 24);
        g.text(bad ? "Let's try that again" : sorting ? "Got it" : "I'm listening", W / 2, tall ? 44 : 28, tall ? 22 : 19, true, Skin.ON, Gfx.CENTER);
        if (!bad) { Skin.wavy(g, W / 2, cy, rad + 9 + wave, turn, Skin.TC); Skin.wavy(g, W / 2, cy, rad + 4 + wave * .45f, -turn, Skin.PC); } Skin.wavy(g, W / 2, cy, rad, turn, bad ? Skin.SC : Skin.PRIMARY); Skin.mic(g, W / 2, cy, rad * .8f, bad ? Skin.ON_SC : Skin.ON_PRIMARY); taps.add(new float[]{0, 0, W, view, 0});
        String t = bad ? hiccup : !said.isEmpty() ? said : sorting ? "Working out what you said..." : elsewhere ? "Opening " + named(way()) + "..." : "Ask your question. I'll stop when you do."; float z = !said.isEmpty() && !bad ? 17 : 15; List<String> l = wrap(g, t, W - 32, z); int most = tall ? 5 : 3; if (l.size() > most) l = l.subList(l.size() - most, l.size()); float y = cy + rad + (tall ? 58 : 36); for (String x : l) { g.text(x, W / 2, y, z, !said.isEmpty() && !bad, bad ? Skin.ON : Skin.ON_V, Gfx.CENTER); y += z + 5; }
        if (bad && softOn()) g.text("Press Speak, or type it instead.", W / 2, y + 6, 13.5f, false, Skin.ON_V, Gfx.CENTER); footer(bad ? "OK: speak \u00b7 Any number: type \u00b7 Back" : sorting ? "Back: stop" : "OK: I'm done \u00b7 Back: stop");
    }
    private static final float[] SIZES = {15, 18, 22};
    private static final class Line { String t; float in, z, h; int c; boolean dot; Line(String t, float in, float z, float h, int c, boolean d) { this.t = t; this.in = in; this.z = z; this.h = h; this.c = c; dot = d; } }
    /** Everything in the answer's card, line by line. */
    private List<Line> card(Data.Turn t) {
        List<Line> o = new ArrayList<Line>(); float z = SIZES[s.size], lh = z * 1.32f, w = W - 40;
        if (!t.error.isEmpty()) { for (String l : wrap(g, t.error, w, 15)) o.add(new Line(l, 0, 15, 20, Skin.ERROR, false)); o.add(new Line("Press OK to try again.", 0, 14, 24, Skin.ON_V, false)); return o; }
        for (String p : t.a.split("\n")) { if (p.trim().isEmpty()) { o.add(new Line("", 0, z, lh * .4f, 0, false)); continue; } boolean b = p.startsWith("- "); List<String> ls = wrap(g, b ? p.substring(2) : p, w - (b ? 14 : 0), z); for (int j = 0; j < ls.size(); j++) o.add(new Line(ls.get(j), b ? 14 : 0, z, lh + (j == 0 && !o.isEmpty() ? 3 : 0), Skin.ON, b && j == 0)); }
        if (!t.note.isEmpty()) { boolean one = true; for (String l : wrap(g, t.note, w, 12.5f)) { o.add(new Line(l, 0, 12.5f, one ? 21 : 16, Skin.ERROR, false)); one = false; } }
        if (!t.from.isEmpty()) { StringBuilder b = new StringBuilder("From "); for (int j = 0; j < Math.min(3, t.from.size()); j++) b.append(j > 0 ? ", " : "").append(Engine.site(t.from.get(j)[1])); boolean one = true; for (String l : wrap(g, b.toString(), w, 12.5f)) { o.add(new Line(l, 0, 12.5f, one ? 23 : 16, Skin.PRIMARY, false)); one = false; } }
        return o;
    }
    private void drawChat() {
        Data.Chat c = chat; float y0 = 32, view = H - foot() - y0, last = 0, h = 4; title("Sidekick", ago(c.at)); int n = c.turns.size(); List<List<String>> qs = new ArrayList<List<String>>(); List<List<Line>> as = new ArrayList<List<Line>>(); float[] top = new float[n], tall = new float[n];
        for (int i = 0; i < n; i++) { Data.Turn t = c.turns.get(i); boolean wait = busy && i == n - 1; List<String> q = wrap(g, t.q, W - 64, 14.5f); qs.add(q); as.add(wait ? new ArrayList<Line>() : card(t)); top[i] = h; if (i == n - 1) last = h - 2; h += q.size() * 19 + 16 + 6; float a = 18; for (Line l : as.get(i)) a += l.h; tall[i] = wait ? 62 : a; h += tall[i] + 12; }
        float max = Math.max(0, h - view); if (toEnd) { scroll = Math.min(last, max); toEnd = false; } scroll = Math.max(0, Math.min(scroll, max)); g.clip(0, y0, W, view);
        for (int i = 0; i < n; i++) {
            float y = y0 - scroll + top[i], qw = 0; if (y > y0 + view) break; List<String> q = qs.get(i); for (String l : q) qw = Math.max(qw, g.measure(l, 14.5f, true)); float qh = q.size() * 19 + 12, qx = W - 8 - qw - 26; g.round(qx, y, qw + 26, qh, 17, Skin.PC); g.round(W - 24, y + qh - 16, 16, 16, 4, Skin.PC); for (int j = 0; j < q.size(); j++) g.text(q.get(j), qx + 13, y + 20 + j * 19, 14.5f, true, Skin.ON_PC, Gfx.LEFT);
            y += qh + 8; g.round(8, y, W - 16, tall[i], 18, Skin.BOX); g.round(8, y, 16, 16, 4, Skin.BOX);
            if (busy && i == n - 1) { for (int j = 0; j < 3; j++) g.dot(26 + j * 15, y + 19 - 4 * (float) Math.max(0, Math.sin(host.millis() / 170. - j * .9)), 4.5f, Skin.PRIMARY); g.text(doing + "...", 20, y + 47, 15, true, Skin.ON, Gfx.LEFT); continue; }
            float ty = y + 8; for (Line l : as.get(i)) { ty += l.h; if (ty < y0 - 5 || ty > y0 + view + l.h) continue; if (l.dot) g.dot(24, ty - l.z * .33f, 2.6f, Skin.PRIMARY); g.text(l.t, 20 + l.in, ty, l.z, false, l.c, Gfx.LEFT); }
        }
        scrollbar(y0, view, h); g.unclip(); footer(busy ? "Back: stop" : talking ? "OK: speak \u00b7 Left: quiet \u00b7 Back" : chat.last().a.isEmpty() ? "OK: try again \u00b7 Back: return" : "OK: speak \u00b7 Right: more \u00b7 Back");
    }
    private void drawMore() {
        title("This answer", null); Data.Turn t = chat.last(); int n = t.from.size(); float y0 = 34, view = H - foot() - y0, total = n * 46 + 4 * 36; follow(row < n ? row * 46 : n * 46 + (row - n) * 36, 46, view, total); g.clip(0, y0, W, view); float y = y0 - scroll;
        for (int i = 0; i < n; i++, y += 46) { boolean on = row == i; rowBox(y, 46, on, i); g.text(fit(t.from.get(i)[0], W - 40, 14, true), 20, y + 20, 14, true, ink(on), Gfx.LEFT); g.text(fit(Engine.site(t.from.get(i)[1]), W - 40, 12.5f, false), 20, y + 36, 12.5f, false, soft(on), Gfx.LEFT); }
        String[] o = {"Read it out loud", "Send it as a text", "Fix the question", "Delete"}; for (int i = 0; i < 4; i++, y += 36) { boolean on = row == n + i; rowBox(y, 36, on, n + i); g.text(o[i], 20, y + 23, 14.5f, false, ink(on), Gfx.LEFT); }
        scrollbar(y0, view, total); g.unclip(); footer(row < n ? "OK: open in the browser" : "OK: choose \u00b7 Back: return");
    }
    private void drawVoices() {
        title("Listen with", null); List<String[]> v = host.voices(); int n = 2 + v.size(); row = Math.min(row, n - 1); List<String> tip = wrap(g, v.isEmpty() ? "No voice apps for Sidekick to use were found. Some only work as part of a keyboard, and those can't be used here." : "Not here? Some voice apps only work as part of a keyboard.", W - 28, 13);
        float y0 = 34, view = H - foot() - y0, total = n * 46 + 8 + tip.size() * 17; follow(row * 46, 46, view, total); if (row == n - 1) scroll = Math.max(0, total - view); g.clip(0, y0, W, view); float y = y0 - scroll;
        for (int i = 0; i < n; i++, y += 46) {
            boolean on = i == row, use = i == 0 ? s.voice == 0 : i == 1 ? s.voice == 2 : s.voice == 1 && v.get(i - 2)[0].equals(way()); rowBox(y, 46, on, i); String a = i == 0 ? "Automatic" : i == 1 ? "Gemini" : v.get(i - 2)[1], b = i == 0 ? s.voice == 0 && way() != null ? "Now using " + named(way()) : "Gemini, or a voice app without it" : i == 1 ? host.key(0).isEmpty() ? "Not connected yet" : "Understands most questions" : v.get(i - 2)[0].startsWith("a:") ? "Opens its own window" : host.canHear(v.get(i - 2)[0]) ? "On this phone" : "Needs microphone permission";
            g.text(fit(a, W - 66, 14.5f, true), 20, y + 20, 14.5f, true, ink(on), Gfx.LEFT); g.text(fit(b, W - 66, 13, false), 20, y + 36, 13, false, soft(on), Gfx.LEFT); if (use) { g.dot(W - 28, y + 23, 9, Skin.PRIMARY); g.path(new float[]{W - 32, y + 23, W - 29, y + 26.5f, W - 23.5f, y + 19.5f}, 3, 2.2f, Skin.ON_PRIMARY); }
        }
        y += 4; for (String l : tip) { y += 17; g.text(l, 14, y, 13, false, Skin.ON_V, Gfx.LEFT); } scrollbar(y0, view, total); g.unclip(); footer("OK: use this one \u00b7 Back: return");
    }
    private void drawSettings() {
        title("Settings", null); String[] v = {s.chats.isEmpty() || guide.touring() ? "None yet" : "" + s.chats.size(), host.key(0).isEmpty() || guide.touring() ? "Not set up" : "Connected", s.town.isEmpty() ? "Not set" : s.town, Skin.NAMES[s.color], s.dark ? "On" : "Off", SIZE[s.size], s.voice == 0 || way() == null ? "Automatic" : named(way()), NOISE[s.noise], s.auto ? "On" : "Off", s.bell ? "On" : "Off", ALOUD[s.aloud], readerName(), host.key(1).isEmpty() ? "Free" : "Your key", softOn() ? "On" : "Off", s.bar == 1 ? "Phone's" : "App's", "", "", ""};
        float rh = 37, y0 = 34, view = H - foot() - y0; follow(row * rh, rh, view, SET.length * rh); g.clip(0, y0, W, view);
        for (int i = 0; i < SET.length; i++) {
            float y = y0 + i * rh - scroll; boolean on = i == row; rowBox(y, rh, on, i); g.text(SET[i], 20, y + 23.5f, 14.5f, false, ink(on), Gfx.LEFT);
            if (i == 4 || i == 8 || i == 9) { boolean yes = i == 4 ? s.dark : i == 8 ? s.auto : s.bell; float x = W - 56; g.round(x, y + 9.5f, 34, 18, 9, yes ? Skin.PRIMARY : Skin.LINE); g.dot(yes ? x + 25 : x + 9, y + 18.5f, yes ? 6.5f : 5, yes ? Skin.ON_PRIMARY : Skin.ON_V); continue; }
            String w = on && (i == 5 || i == 7 || i == 10 || i == 14) ? "\u2039 " + v[i] + " \u203a" : v[i]; if (i == 3) g.dot(W - 27, y + 18.5f, 7, Skin.PRIMARY); g.text(fit(w, W - 52 - g.measure(SET[i], 14.5f, false), 13.5f, true), W - (i == 3 ? 40 : 20), y + 23, 13.5f, true, on ? Skin.ON_PC : Skin.PRIMARY, Gfx.RIGHT);
        }
        scrollbar(y0, view, SET.length * rh); g.unclip(); footer(row == 7 ? "More stops sooner in a car or crowd" : "OK: choose \u00b7 Back: return");
    }
    private void drawColors() {
        title("Colours", null); int f = firstColor(), n = Skin.NAMES.length - f; row = Math.min(row, n - 1); float y0 = 34, cw = (W - 16) / 3, ch = 74, view = H - foot() - y0, total = (n + 2) / 3 * ch + 4; follow(row / 3 * ch, ch, view, total); g.clip(0, y0, W, view);
        for (int i = 0; i < n; i++) {
            float x = 8 + i % 3 * cw, y = y0 + i / 3 * ch - scroll, cx = x + cw / 2, cy = y + 29; boolean on = i == row; int color = i + f; Skin k = new Skin(color, color == 0 ? host.phoneColor() : 0, s.dark);
            if (on) { g.round(x + 2, y + 1, cw - 4, ch - 3, 16, Skin.PC); g.outline(x + 3, y + 2, cw - 6, ch - 5, 15, 2, Skin.PRIMARY); } g.dot(cx, cy, 21, k.get(Skin.TC)); g.dot(cx, cy, 16, k.get(Skin.PRIMARY)); if (on) g.path(new float[]{cx - 6, cy, cx - 1.5f, cy + 5, cx + 7, cy - 5}, 3, 2.8f, Skin.ON_PRIMARY);
            float z = 12.5f; while (g.measure(Skin.NAMES[color], z, on) > cw - 16) z -= .25f; g.text(Skin.NAMES[color], cx, y + 65, z, on, on ? Skin.ON_PC : Skin.ON, Gfx.CENTER); taps.add(new float[]{x, y, cw, ch, i});
        }
        scrollbar(y0, view, total); g.unclip(); footer("Arrows: try a colour \u00b7 OK: keep it");
    }
    private void drawConnect() {
        title(step == 3 && !checking ? "Other ways" : "Set up Gemini", checking || step == 3 ? null : "Step " + (step + 1) + " of 3"); if (checking) { para("Your key arrived!", 56, 18, INK, true); para("Checking that it works...", 86, 15, SUB, true); footer("Back: stop"); return; }
        float y0 = 34, view = H - foot() - y0;
        if (step == 3) {
            String[] o = {"Paste it", "Type it"}, x = {"Text the key to yourself, copy it from the message on this phone, then choose this.", "Slow, but it works anywhere. You still make the key at aistudio.google.com/apikey on another device."}; float y = y0; g.clip(0, y0, W, view);
            for (int i = 0; i < 2; i++) { List<String> l = wrap(g, x[i], W - 36, 13); float h = 34 + l.size() * 16.5f; boolean on = row == i; rowBox(y, h, on, i); g.text(o[i], 18, y + 20, 15, true, on ? Skin.ON_PC : INK, Gfx.LEFT); for (int q = 0; q < l.size(); q++) g.text(l.get(q), 18, y + 37 + q * 16.5f, 13, false, on ? Skin.ON_PC : SUB, Gfx.LEFT); y += h; }
            g.unclip(); footer("OK: choose \u00b7 Back: return"); return;
        }
        // lines starting with # are headings, @ is something to type on the tablet, * is a tick
        String[] p = step == 0 ? new String[]{"#You'll need a key", "A key is like a long password from Google. It lets Sidekick use Gemini, and it's free. You don't need a credit card.", "#How it works", "You make the key on a tablet or computer, then send it to this phone. You only do this once."}
            : step == 1 ? address == null ? new String[]{"#Turn on Wi-Fi", "This phone needs to be on your home Wi-Fi for this part. Turn it on in the phone's settings, then come back and press OK."}
                : new String[]{"#On your tablet or computer", "Use the same Wi-Fi as this phone. Open the web browser, and type this in the bar at the very top:", "@" + address, "Then press Enter or Go. This phone will notice when the page opens."}
            : seen ? new String[]{"*Your page is open", "Follow the steps on that page. It shows you how to make the key.", "When it asks for a code, type:", "@" + code, "Keep this phone open. It'll tell you when the key arrives."}
                : new String[]{"#Follow the page", "The page on your tablet or computer shows you how to make the key.", "When it asks for a code, type:", "@" + code, "Keep this phone open. It'll tell you when the key arrives."};
        float total = 0; for (int pass = 0; pass < 2; pass++) {
            float y = y0 - scroll + 4; if (pass == 1) g.clip(0, y0, W, view);
            for (String s : p) {
                char c = s.charAt(0); String b = c == '#' || c == '@' || c == '*' ? s.substring(1) : s;
                if (c == '@') { float z = b.length() == 4 ? 30 : 18; while (g.measure(b, z, true) > W - 32) z -= .5f; float h = z + 14; y += 7; if (pass == 1) { g.round(8, y, W - 16, h, 16, WASH); g.outline(8, y, W - 16, h, 16, 1.4f, BLUE); g.text(b, W / 2, y + h / 2 + z * .36f, z, true, Skin.ON_PC, Gfx.CENTER); } y += h + 3; continue; }
                boolean big = c != 0 && b != s; float z = big ? 16 : 14.5f, lh = big ? 20 : 19, in = c == '*' ? 22 : 0; y += big ? 6 : 3; if (pass == 1 && c == '*') { g.dot(18, y + 13, 8.5f, GREEN); g.path(new float[]{14, y + 13, 17, y + 16.5f, 22.5f, y + 9.5f}, 3, 2.2f, WHITE); }
                for (String l : wrap(g, b, W - 20 - in, z)) { y += lh; if (pass == 1) g.text(l, 10 + in, y - 1, z, big, c == '*' ? Skin.PRIMARY : INK, Gfx.LEFT); } y += 3;
            }
            if (pass == 0) { total = y + 6 - y0 + scroll; scroll = Math.max(0, Math.min(scroll, Math.max(0, total - view))); }
        }
        scrollbar(y0, view, total); g.unclip(); footer(step == 0 ? "OK: start \u00b7 Back: return" : step == 1 ? address == null ? "OK: try again \u00b7 Back: previous" : "OK: next \u00b7 Back: previous" : "OK: help \u00b7 Back: previous");
    }
    private void drawDialog() {
        g.rect(0, 0, W, H, 0x8C000000); Dialog d = dlg; float m = 10, w = W - 20, in = 16, lh = 18, bh = 32, z = 14; List<String> ls = wrap(g, d.body, w - 2 * in, z); while (ls.size() * lh > H - 100 && z > 11) { z -= .5f; lh = z + 3.5f; ls = wrap(g, d.body, w - 2 * in, z); }
        float h = 42 + ls.size() * lh + 54, y = (H - h) / 2; g.round(m, y, w, h, 24, Skin.BOX2); g.text(fit(d.title, w - 2 * in, 17, true), m + in, y + 28, 17, true, Skin.ON, Gfx.LEFT); for (int i = 0; i < ls.size(); i++) g.text(ls.get(i), m + in, y + 51 + i * lh, z, false, Skin.ON_V, Gfx.LEFT);
        int n = d.buttons.length; float bw = (w - 20 - 5 * (n - 1)) / n; for (int i = 0; i < n; i++) { float x = m + 10 + i * (bw + 5), by = y + h - bh - 11; boolean on = d.sel == i; g.round(x, by, bw, bh, 16, on ? Skin.PRIMARY : Skin.SC); float bz = 13.5f; while (g.measure(d.buttons[i], bz, true) > bw - 12) bz -= .5f; g.text(d.buttons[i], x + bw / 2, by + bh / 2 + 4.8f, bz, true, on ? Skin.ON_PRIMARY : Skin.ON_SC, Gfx.CENTER); taps.add(new float[]{x, by, bw, bh, i}); }
    }
    static List<String> wrap(Gfx g, String t, float w, float size) {
        List<String> out = new ArrayList<String>();
        for (String para : t.split("\n", -1)) {
            String line = "";
            for (String word : para.split(" ")) {
                while (g.measure(word, size, false) > w && word.length() > 2) { if (!line.isEmpty()) { out.add(line); line = ""; } int c = word.length(); while (c > 1 && g.measure(word.substring(0, c), size, false) > w) c--; out.add(word.substring(0, c)); word = word.substring(c); }
                String next = line.isEmpty() ? word : line + " " + word; if (g.measure(next, size, false) > w && !line.isEmpty()) { out.add(line); line = word; } else line = next;
            }
            out.add(line);
        }
        return out;
    }
}
