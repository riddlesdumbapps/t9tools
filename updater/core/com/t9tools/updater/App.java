package com.t9tools.updater;

import java.util.*;

/** Every screen, driven by the D-pad, OK, Back and the soft keys. */
final class App {
    static final String VERSION = "1.1";
    static final int UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, OK = 14, BACK = 15, STAR = 16, POUND = 17, SOFT = 20;      // SOFT + 0, 1, 2: left, middle, right
    static final int HOME = 0, DETAIL = 1, SETTINGS = 2, PICK = 3;
    static final int INK = 0xFF000000, SUB = 0xFF444444, WHITE = 0xFFFFFFFF, LINE = 0xFFC8C8C8, HAIR = 0xFFE7E7E7, BLUE = 0xFF1B64BE, WASH = 0xFFE8F1FD, GREEN = 0xFF0B7A20, RED = 0xFFC22727;
    static final String[] LOOKS = {"Minimal Light", "Minimal Dark", "Material You", "Material You Dark"}, OFTEN = {"Every day", "Every week", "Never"};
    private static final String OTHERS = "Works well with T9Tools";
    static final float BAR = 27;

    final Host host; final SoftKeys soft = new SoftKeys();
    int look = 2, color, often, bar; boolean welcomed;
    /** When "Update" was pressed but Android's switch was still off: what to update once it's on. */
    String[] held = {}; long heldAt;
    /** Apps just installed that have something to set up, shown one after the other. */
    private final List<String> tips = new ArrayList<String>();
    /** What is ticked on the screen for choosing several. */
    final Set<String> ticks = new LinkedHashSet<String>();
    Catalog list; Job job; boolean checking; String trouble = "";
    int screen = HOME, row; float scroll; private int back; private float backScroll; private String shown;
    private final List<float[]> taps = new ArrayList<float[]>();

    App(Host h) { host = h; read(h.load()); refresh(); }

    // ---------------------------------------------------------------- settings
    private void read(String raw) {
        if (raw == null) return;
        for (String l : raw.split("\n")) {
            int q = l.indexOf(' '); if (q < 0) continue; String k = l.substring(0, q), v = l.substring(q + 1);
            try {
                if (k.equals("look")) look = clamp(v, 4); else if (k.equals("color")) color = clamp(v, You.COLORS.length); else if (k.equals("often")) often = clamp(v, 3); else if (k.equals("bar")) bar = clamp(v, 2);
                else if (k.equals("welcomed")) welcomed = true; else if (k.equals("held")) held = v.trim().isEmpty() ? new String[0] : v.trim().split(" "); else if (k.equals("tips")) { for (String p : v.trim().split(" ")) if (!p.isEmpty()) tips.add(p); } else if (k.equals("heldAt")) heldAt = Long.parseLong(v);
            } catch (RuntimeException e) { /* keep the usual */ }
        }
    }
    private static int clamp(String v, int n) { return Math.max(0, Math.min(n - 1, Integer.parseInt(v.trim()))); }
    private void save() {
        StringBuilder b = new StringBuilder("look " + look + "\ncolor " + color + "\noften " + often + "\nbar " + bar + "\n"); if (welcomed) b.append("welcomed 1\n");
        if (held.length > 0) { b.append("held"); for (String p : held) b.append(' ').append(p); b.append("\nheldAt " + heldAt + "\n"); }
        if (!tips.isEmpty()) { b.append("tips"); for (String p : tips) b.append(' ').append(p); b.append('\n'); }
        host.save(b.toString());
    }
    boolean you() { return look >= 2; }
    boolean dark() { return look % 2 == 1; }

    // ---------------------------------------------------------------- what's new and what isn't
    final List<Catalog.Entry> updates = new ArrayList<Catalog.Entry>(), fine = new ArrayList<Catalog.Entry>(), more = new ArrayList<Catalog.Entry>();
    /** Compares the list with what's on the phone. */
    void refresh() {
        Catalog.Entry at = onRow(); list = Catalog.parse(host.list()); sort(list, host, updates, fine, more);
        if (at != null) for (int i = 0; i < count(); i++) if (entry(i) != null && entry(i).pkg.equals(at.pkg)) { row = screen == HOME ? i : row; if (screen != HOME) back = i; }
        for (Iterator<String> i = ticks.iterator(); i.hasNext(); ) { String p = i.next(); boolean in = false; for (Catalog.Entry e : more) in |= e.pkg.equals(p); if (!in) i.remove(); }
        clampRow(); host.redraw();
    }
    static void sort(Catalog list, Host h, List<Catalog.Entry> updates, List<Catalog.Entry> fine, List<Catalog.Entry> more) {
        updates.clear(); fine.clear(); more.clear(); if (list == null) return;
        for (Catalog.Entry e : list.apps) { int c = h.code(e.pkg); if (c == 0) { if (h.fits(e)) more.add(e); } else if (c < e.code && h.fits(e) && h.ours(e.pkg)) updates.add(e); else fine.add(e); }
    }
    boolean working() { return job != null && !job.over(); }

    /** Our own apps that aren't on the phone. The other makers' are only installed when somebody ticks them. */
    private List<String> suite() { List<String> p = new ArrayList<String>(); for (Catalog.Entry e : more) if (e.by.isEmpty()) p.add(e.pkg); return p; }
    /** None of our apps are here yet, so the big button is for choosing them. */
    boolean bare() {
        if (!updates.isEmpty() || suite().isEmpty()) return false; for (Catalog.Entry e : fine) if (e.by.isEmpty() && !e.pkg.equals(host.self())) return false; return true;
    }
    /** The row that opens the screen for choosing several, or -1. */
    int chooser() { return more.size() < 2 || working() || bare() ? -1 : 1 + updates.size() + fine.size(); }

    // Home: row 0 is the big button at the top, then every app
    int count() { return 1 + updates.size() + fine.size() + (chooser() > 0 ? 1 : 0) + more.size(); }
    Catalog.Entry entry(int i) {
        int c = chooser(); if (c > 0 && i == c) return null; if (c > 0 && i > c) i--;
        i--; if (i < 0) return null; if (i < updates.size()) return updates.get(i); i -= updates.size();
        if (i < fine.size()) return fine.get(i); i -= fine.size(); return i < more.size() ? more.get(i) : null;
    }
    private Catalog.Entry onRow() { return screen == DETAIL ? list == null ? null : list.find(shown) : screen == HOME ? entry(row) : null; }
    private void clampRow() { if (screen == HOME) row = Math.max(0, Math.min(row, count() - 1)); if (screen == PICK) { if (more.isEmpty()) go(HOME); else row = Math.min(row, more.size()); } if (screen == DETAIL && (list == null || list.find(shown) == null)) go(HOME); }

    /** The app has come to the front. */
    void resume() {
        refresh();
        if (held.length > 0) {
            String[] h = held; boolean fresh = host.now() - heldAt < 10 * 60000L && host.now() >= heldAt; held = new String[0]; save();
            if (fresh && host.mayInstall() && !working()) { dlg = null; begin(h); return; }
            if (fresh && !host.mayInstall() && !working()) { stillOff(); return; }
        }
        if (dlg == null && !working()) nextTip();
        if (!working() && (host.checked() == 0 || host.now() - host.checked() > 3600000L || host.now() < host.checked())) check();
    }
    void check() { if (checking || working()) return; checking = true; trouble = ""; host.check(); host.redraw(); }
    /** The list is in, or it couldn't be fetched and why says so. */
    void checkedNow(String why) {
        checking = false; trouble = why == null ? "" : why; refresh();
        if (why == null && !welcomed && often < 2) { welcomed = true; save(); host.askNotices(); }
    }

    // ---------------------------------------------------------------- updating
    private String[] wanted = {};
    void updateAll() { List<String> p = new ArrayList<String>(); for (Catalog.Entry e : updates) p.add(e.pkg); want(p.toArray(new String[0])); }
    private void want(String... pkgs) {
        if (pkgs.length == 0 || working()) return; wanted = pkgs; long big = bytes(pkgs); int fresh = 0; for (String p : pkgs) if (host.code(p) == 0) fresh++;
        boolean data = host.metered() && big > 5 << 20; String d = "You're not on Wi-Fi, and this downloads " + Catalog.size(big) + "."; if (data && fresh < 2) { ask(A_DATA, "Use mobile data?", d, "Not now", "Go ahead"); return; }
        if (fresh > 1) { ask(A_DATA, "Install " + fresh + " apps?", (data ? d + "\n\n" : "") + "Android asks you about each one. When it does, go to Install and press OK. T9Tools does the rest.", "Not now", "Go ahead"); return; }
        allowed();
    }
    private void allowed() {
        if (host.mayInstall()) { begin(wanted); return; }
        ask(A_ALLOW, "One switch first", "Android asks before one app may install another. On the next screen, go down to the switch, turn it on with OK and press Back. It then starts by itself.", "Not now", "Open it");
    }
    /** Some phones hide the switch. A computer can turn it on, and it only has to be done once. */
    private void stillOff() { ask(A_NONE, "The switch is still off", "Nothing was installed. If you missed the switch, press OK on the app and try again.\n\nIf your phone has no such switch, a computer can turn it on, just once. Connect the phone with USB debugging on and run:\n\nadb shell appops set " + host.self() + " REQUEST_INSTALL_PACKAGES allow", "OK"); }
    private void begin(String[] p) {
        // this app goes last: replacing it ends it
        List<String> o = new ArrayList<String>(); for (String x : p) if (!x.equals(host.self()) && list != null && list.find(x) != null) o.add(x); for (String x : p) if (x.equals(host.self())) o.add(x);
        if (o.isEmpty()) return; if (screen == PICK) go(HOME); if (screen == HOME) { row = 0; scroll = 0; } ticks.clear(); host.start(o.toArray(new String[0])); host.redraw();
    }
    private long bytes(String[] p) { long n = 0; for (String x : p) { Catalog.Entry e = list == null ? null : list.find(x); if (e != null) n += e.size; } return n; }
    private Job ended;     // the last one whose end was dealt with
    /** The work has moved along. */
    void progress(Job j) {
        job = j;
        if (j != null && j.over() && ended != j) { ended = j; refresh(); finished(j); } else host.redraw();
    }
    private void finished(Job j) {
        int bad = j.count(Job.FAILED);
        // Launchpad comes last: once it's the home screen, people end up there and not here
        for (int last = 0; last < 2; last++) for (Job.Item i : j.items) if (i.fresh && i.state == Job.DONE && i.pkg.equals(LAUNCHPAD) == (last == 1) && !tips.contains(i.pkg)) { Catalog.Entry e = list == null ? null : list.find(i.pkg); if (e != null && !e.tip.isEmpty()) tips.add(i.pkg); }
        save(); if (bad == 0) { nextTip(); return; } StringBuilder b = new StringBuilder();
        for (Job.Item i : j.items) if (i.state == Job.FAILED) { if (b.length() > 0) b.append("\n\n"); b.append(j.items.size() > 1 ? i.name + ": " + i.why : i.why); }
        ask(A_NONE, bad == 1 && j.items.size() == 1 ? j.items.get(0).name + (j.items.get(0).fresh ? " wasn't installed" : " wasn't updated") : bad == 1 ? "One didn't work" : bad + " didn't work", b.toString(), "OK");
    }

    private static final String LAUNCHPAD = "com.t9tools.launchpad";
    private void nextTip() {
        while (!tips.isEmpty()) { String p = tips.remove(0); save(); Catalog.Entry e = list == null ? null : list.find(p); if (e == null || e.tip.isEmpty() || host.code(p) == 0) continue; opens = p; ask(A_OPEN, e.name + " is installed", e.tip, "Later", "Open"); return; }
    }

    // ---------------------------------------------------------------- questions
    static final int A_NONE = 0, A_DATA = 1, A_ALLOW = 2, A_NOTICES = 3, A_STOP = 4, A_OPEN = 5;
    private String opens = "";
    static final class Dialog { String title, body; String[] buttons; int sel, act; float scroll, most; }
    Dialog dlg;
    private void ask(int act, String t, String b, String... btn) { dlg = new Dialog(); dlg.act = act; dlg.title = t; dlg.body = b; dlg.buttons = btn; dlg.sel = act == A_STOP ? 0 : btn.length - 1; host.redraw(); }
    void noticesOff() { ask(A_NOTICES, "Notifications are off", "T9Tools can only tell you about new versions when Android lets it. You can still open it and look any time.", "That's fine", "Turn on"); }
    private void dialogKey(int k) {
        Dialog d = dlg; int n = d.buttons.length;
        if (k >= SOFT) { int i = k - SOFT; if (n == 1 && i != 1) return; if (n == 2 && i != 1) d.sel = i / 2; k = OK; }
        if (k == LEFT) d.sel = 0; else if (k == RIGHT) d.sel = n - 1;
        else if (k == UP) { if (d.most > 0) d.scroll = Math.max(0, d.scroll - 36); else d.sel = 0; } else if (k == DOWN) { if (d.most > 0) d.scroll = Math.min(d.most, d.scroll + 36); else d.sel = n - 1; }
        else if (k == BACK) { dlg = null; if (!working()) nextTip(); }
        else if (k == OK) {
            dlg = null; if (n == 1 || d.sel == 0) { if (!working()) nextTip(); return; }
            if (d.act == A_DATA) allowed();
            else if (d.act == A_ALLOW) { held = wanted; heldAt = host.now(); save(); host.openMayInstall(); }
            else if (d.act == A_NOTICES) host.openNotices();
            else if (d.act == A_STOP) host.stop();
            else if (d.act == A_OPEN) host.open(opens);
        }
    }

    // ---------------------------------------------------------------- keys
    private void go(int s) { if (screen == HOME) { back = row; backScroll = scroll; } screen = s; row = s == HOME ? back : 0; scroll = s == HOME ? backScroll : 0; clampRow(); }
    void key(int k) {
        if (dlg != null) dialogKey(k);
        else if (screen == PICK && (k == SOFT + 2 || k == POUND)) { if (!ticks.isEmpty()) want(ticks.toArray(new String[0])); }
        else if (k == SOFT + 1) press(OK);
        else if (k == SOFT || k == STAR) left();
        else if (k == SOFT + 2 || k == POUND) { if (screen != SETTINGS) go(SETTINGS); }
        else press(k);
        host.redraw();
    }
    private void left() {
        if (working()) stop(); else if (screen == PICK) { if (ticks.size() == more.size()) ticks.clear(); else for (Catalog.Entry e : more) ticks.add(e.pkg); } else if (screen == HOME) check(); else if (screen == DETAIL && canOpen()) host.open(shown);
    }
    private void stop() { ask(A_STOP, "Stop updating?", "Anything already updated stays that way, and you can do the rest another time.", "Keep going", "Stop"); }
    private boolean canOpen() { return host.code(shown) > 0 && !shown.equals(host.self()); }
    private void press(int k) { if (screen == HOME) homeKey(k); else if (screen == PICK) pickKey(k); else if (screen == DETAIL) detailKey(k); else settingsKey(k); }
    private void homeKey(int k) {
        if (k == BACK) host.exit(); else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(count() - 1, row + 1);
        else if (k == OK) { if (row == 0) hero(); else if (row == chooser()) choose(); else { shown = entry(row).pkg; go(DETAIL); } }
    }
    private void hero() { if (working()) { if (asking()) host.answer(); } else if (!updates.isEmpty()) updateAll(); else if (bare()) choose(); else check(); }
    private void choose() { if (working()) return; ticks.clear(); go(PICK); }
    private void pickKey(int k) {
        if (k == BACK) go(HOME); else if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(more.size(), row + 1);
        else if (k == OK) { if (row == 0) { List<String> p = ticks.isEmpty() ? suite() : new ArrayList<String>(ticks); if (!p.isEmpty()) want(p.toArray(new String[0])); } else { String p = more.get(row - 1).pkg; if (!ticks.remove(p)) ticks.add(p); } }
    }
    private boolean asking() { Job.Item i = job == null ? null : job.now(); return i != null && i.state == Job.ASKING; }
    private float detailMost;
    private void detailKey(int k) {
        if (k == BACK) go(HOME); else if (k == UP) scroll = Math.max(0, scroll - 36); else if (k == DOWN) scroll = Math.min(detailMost, scroll + 36);
        else if (k == OK) { if (asking()) host.answer(); else { Catalog.Entry e = onRow(); if (e != null && (updates.contains(e) || more.contains(e))) want(e.pkg); else if (canOpen()) host.open(shown); } }
    }
    static final int S_OFTEN = 0, S_THEME = 1, S_COLOR = 2, S_BAR = 3, S_ALLOW = 4, S_ABOUT = 5;
    private int[] settings() { boolean b = host.phoneBar(); return you() ? b ? new int[]{0, 1, 2, 3, 4, 5} : new int[]{0, 1, 2, 4, 5} : b ? new int[]{0, 1, 3, 4, 5} : new int[]{0, 1, 4, 5}; }
    private static int step(int v, int k, int n) { return (v + (k == LEFT ? n - 1 : 1)) % n; }
    private void settingsKey(int k) {
        int[] w = settings(); if (k == BACK) { go(HOME); return; } if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(w.length - 1, row + 1);
        if (k != OK && k != LEFT && k != RIGHT) return; int i = w[row];
        if (i == S_OFTEN) { often = step(often, k, 3); save(); host.schedule(); if (often < 2) host.askNotices(); } else if (i == S_THEME) { look = step(look, k, 4); save(); } else if (i == S_COLOR) { color = step(color, k, You.COLORS.length); save(); }
        else if (i == S_BAR) { bar = 1 - bar; save(); } else if (k == OK && i == S_ALLOW) host.openMayInstall();
        else if (k == OK) ask(A_NONE, "T9Tools " + VERSION, "Made for the Sonim XP3+ 5G. Keeps the T9Tools apps up to date, straight from github.com/riddlesdumbapps.\n\nEvery download is checked before it's installed. Nothing about you or your phone is collected.\n\nPart of T9Tools by riddlesdumbapps.", "OK");
    }
    void tap(float x, float y) {
        for (int i = taps.size() - 1; i >= 0; i--) {
            float[] t = taps.get(i); if (x < t[0] || y < t[1] || x > t[0] + t[2] || y > t[1] + t[3]) continue; int c = (int) t[4];
            if (c >= 1000) key(SOFT + c - 1000); else if (dlg != null) { dlg.sel = c; key(OK); } else if (screen == DETAIL) key(OK); else { row = c; key(OK); } return;
        }
    }

    // ---------------------------------------------------------------- soft key labels
    /** The labels go on the phone's own bar when the user likes that better. */
    boolean onPhone() { return bar == 1 && host.phoneBar(); }
    String[] phoneWords() { return onPhone() ? labels() : new String[]{"", "", ""}; }
    String[] labels() {
        if (dlg != null) return dlg.buttons.length == 1 ? new String[]{"", dlg.buttons[0], ""} : new String[]{dlg.buttons[0], "OK", dlg.buttons[1]};
        if (screen == SETTINGS) return new String[]{working() ? "Stop" : "", settings()[Math.min(row, settings().length - 1)] >= S_ALLOW ? "Open" : "Change", ""};
        if (screen == PICK) return new String[]{working() ? "Stop" : ticks.size() == more.size() ? "Untick all" : "Tick all", row == 0 ? ticks.isEmpty() && suite().isEmpty() ? "" : "Install" : ticks.contains(more.get(row - 1).pkg) ? "Untick" : "Tick", ticks.isEmpty() || row == 0 ? "" : "Install"};
        String m, l = working() ? "Stop" : "Check";
        if (screen == HOME) m = row > 0 && row == chooser() ? working() ? "" : "Choose" : row > 0 ? "Details" : asking() ? "Continue" : working() ? "" : !updates.isEmpty() ? updates.size() > 1 ? "Update all" : "Update" : bare() ? "Choose" : "Check";
        else {
            Catalog.Entry e = onRow(); boolean open = canOpen(); m = asking() ? "Continue" : working() ? "" : updates.contains(e) ? "Update" : more.contains(e) ? "Install" : open ? "Open" : "";
            if (!working()) l = open && !m.equals("Open") ? "Open" : "";
        }
        if (l.equals("Check") && m.equals("Check")) l = ""; return new String[]{checking && l.equals("Check") ? "" : l, checking && m.equals("Check") ? "" : m, "Settings"};
    }

    // ---------------------------------------------------------------- drawing
    private Gfx g; private float W, H; private You you, colours;
    private You material() { int a = host.accent(); if (colours == null || !colours.same(color, a, dark())) colours = new You(color, a, dark()); return colours; }
    int page() { return you() ? material().surface : dark() ? Dark.PAGE : WHITE; }
    private int onHi() { return you != null ? you.onPick : WHITE; }
    void draw(Gfx gg) {
        you = you() ? material().on(gg) : null; g = you != null ? you : dark() ? new Dark(gg) : gg; W = g.width(); H = g.height() - (onPhone() ? 0 : BAR); taps.clear(); g.rect(0, 0, W, g.height(), WHITE);
        if (screen == HOME) drawHome(); else if (screen == PICK) drawPick(); else if (screen == DETAIL) drawDetail(); else drawSettings();
        if (dlg != null) { taps.clear(); drawDialog(); }
        if (!onPhone()) drawBar(labels());
    }
    private void drawBar(String[] l) {
        float cw = W / 3, y = H; g.rect(0, y, W, BAR, you != null ? WHITE : 0xFFF0F0F0); if (you == null) g.line(0, y, W, y, .8f, LINE);
        for (int i = 0; i < 3; i++) {
            float x = i * cw; if (l[i].isEmpty()) continue;
            if (you != null) { float w = (W - 12) / 3; you.button(3 + i * (w + 3), y + 2, w, BAR - 5, l[i], i == 1); }
            else { float z = 14; while (g.measure(l[i], z, true) > cw - 8) z -= .25f; g.text(l[i], x + cw / 2, y + 18.5f, z, true, INK, Gfx.CENTER); }
            taps.add(new float[]{x, y, cw, BAR, 1000 + i});
        }
    }
    private float top() { return you != null ? 32 : 28.5f; }
    private void title(String t, String right) {
        float side = you != null ? 12 : 8, rw = right == null ? 0 : g.measure(right, 12, false) + 8; g.text(fit(t, W - 2 * side - rw, 17, true), side, 20.5f, 17, true, INK, Gfx.LEFT);
        if (right != null) g.text(right, W - side, 20, 12, false, SUB, Gfx.RIGHT); if (you == null) g.line(0, 28, W, 28, .8f, LINE);
    }
    private String fit(String t, float w, float z, boolean b) { if (g.measure(t, z, b) <= w) return t; while (t.length() > 1 && g.measure(t + "...", z, b) > w) t = t.substring(0, t.length() - 1); return t.trim() + "..."; }
    private void card(float y, float h, boolean on) { if (you != null) you.row(y, h, on); else if (on) g.rect(0, y, W, h, BLUE); else g.line(8, y + h, W - 8, y + h, .5f, HAIR); }

    /** "Checked today, 3:05 PM". */
    private String when() {
        long t = host.checked(), n = host.now(); if (t == 0) return null; Calendar a = Calendar.getInstance(), b = Calendar.getInstance(); a.setTimeInMillis(t); b.setTimeInMillis(n); b.set(Calendar.HOUR_OF_DAY, 0); b.set(Calendar.MINUTE, 0); b.set(Calendar.SECOND, 0); b.set(Calendar.MILLISECOND, 0);
        long start = b.getTimeInMillis(); int h = a.get(Calendar.HOUR_OF_DAY), m = a.get(Calendar.MINUTE); String time = host.h24() ? String.format(Locale.US, "%02d:%02d", h, m) : String.format(Locale.US, "%d:%02d %s", (h + 11) % 12 + 1, m, h < 12 ? "AM" : "PM");
        if (t >= start) return "Checked " + time; if (t >= start - 86400000L) return "Checked yesterday"; long d = (start - t) / 86400000L + 1; return "Checked " + d + " days ago";
    }
    private static final float HERO = 84, RH = 42, HEAD = 24;
    private void drawHome() {
        title("T9Tools", checking ? "Checking..." : when()); float y0 = top(), view = H - y0; int n = count(); float[] t = new float[n + 1]; String[] head = new String[n]; t[1] = HERO;
        for (int i = 1; i < n; i++) {
            int a = i - 1, first = updates.size() + fine.size(); Catalog.Entry e = entry(i);
            if (a == 0 && !updates.isEmpty()) head[i] = "New versions"; else if (a == updates.size() && !fine.isEmpty()) head[i] = updates.isEmpty() ? "On this phone" : "Up to date";
            else if (a == first) head[i] = more.get(0).by.isEmpty() ? "More from T9Tools" : OTHERS; else if (a > first && e.by.length() > 0 && entry(i - 1) != null && entry(i - 1).by.isEmpty()) head[i] = OTHERS;
            t[i + 1] = t[i] + RH + (head[i] != null ? HEAD : 0);
        }
        follow(t[row], t[row + 1] - t[row], view, t[n]); g.clip(0, y0, W, view); float y = y0 - scroll; if (y + HERO > y0) drawHero(y, row == 0); taps.add(new float[]{0, y, W, HERO, 0});
        for (int i = 1; i < n; i++) {
            y = y0 - scroll + t[i]; if (y > y0 + view || y + t[i + 1] - t[i] < y0) continue;
            if (head[i] != null) { g.text(head[i], you != null ? 12 : 8, y + 17, 12.5f, true, BLUE, Gfx.LEFT); y += HEAD; }
            if (i == chooser()) drawChooser(y, i == row); else drawApp(entry(i), y, i == row); taps.add(new float[]{0, y, W, RH, i});
        }
        if (n == 1 && !checking && list == null) for (String l : wrap(g, trouble.isEmpty() ? "" : "The list of apps will show up here.", W - 40, 13)) g.text(l, W / 2, y0 + HERO + 30, 13, false, SUB, Gfx.CENTER);
        scrollbar(y0, view, t[n]); g.unclip();
    }
    private void drawHero(float y, boolean on) {
        float x = you != null ? 4 : 6, w = W - 2 * x, h = HERO - 6; y += 2; int bg = you != null ? on ? you.pick : you.card : on ? BLUE : WASH, ink = on ? onHi() : INK, sub = on ? onHi() : SUB;
        g.round(x, y, w, h, you != null ? 20 : 7, bg); String a, b; int mark = 0; float part = -1;
        if (working()) {
            Job.Item i = job.now(); int n = job.items.size(); a = (host.code(i.pkg) > 0 ? "Updating " : "Installing ") + i.name; part = job.part();
            b = i.state == Job.ASKING ? "Android has a question. Press OK" : i.state == Job.INSTALLING ? i.pkg.equals(host.self()) ? "It closes now. Open it again in a moment" : "Installing..." : Catalog.size(i.got).replace("under 0.1 MB", "0 MB") + " of " + Catalog.size(i.size); if (n > 1) b = job.place() + " of " + n + " \u00b7 " + b;
        } else if (checking && list == null) { a = "Looking for new versions"; b = "One moment..."; }
        else if (!trouble.isEmpty()) { a = "Couldn't check"; b = trouble; mark = 2; if (!updates.isEmpty()) { a = ready(); b = "Found earlier. " + trouble; } }
        else if (list == null) { a = "Look for new versions"; b = "Press OK to check"; }
        else if (!updates.isEmpty()) { String[] p = new String[updates.size()]; for (int i = 0; i < p.length; i++) p[i] = updates.get(i).pkg; a = ready(); b = Catalog.size(bytes(p)) + ". Press OK to update"; }
        else if (bare()) { a = "Get the T9Tools apps"; b = "Press OK to choose which, or to install them all"; }
        else if (fine.isEmpty()) { a = "No T9Tools apps yet"; b = "Pick one below to install it"; }
        else { a = "Everything is up to date"; b = often == 2 ? "Press OK to check again" : "T9Tools will tell you when there's more"; mark = 1; }
        float tx = x + 14, tw = w - 28; if (mark == 1) { float cx = x + 27, cy = y + h / 2; g.dot(cx, cy, 14, on ? onHi() : GREEN); g.path(new float[]{cx - 6, cy + .5f, cx - 1.8f, cy + 4.8f, cx + 6.5f, cy - 4.5f}, 3, 2.8f, on ? you != null ? you.pick : BLUE : WHITE); tx += 38; tw -= 38; }
        List<String> ls = wrap(g, b, tw, 13); int n = Math.min(3, ls.size()); float all = 19 + n * 16 + (part >= 0 ? 12 : 0), ty = y + (h - all) / 2 + 14, z = 17; while (g.measure(a, z, true) > tw && z > 13) z -= .5f; g.text(fit(a, tw, z, true), tx, ty, z, true, ink, Gfx.LEFT);
        for (int i = 0; i < n; i++) g.text(ls.get(i), tx, ty + 18 + i * 16, 13, false, sub, Gfx.LEFT);
        if (part >= 0) { float py = ty + 18 + n * 16 - 6; track(tx, py, tw, part, on); }
    }
    private void drawChooser(float y, boolean on) {
        card(y, RH, on); float side = you != null ? 14 : 9, x = side + 39, w = W - x - side; for (int i = 0; i < 3; i++) { float ty = y + 9 + i * 9; box(side + 3, ty, 7, i < 2, on); g.line(side + 14, ty + 3.5f, side + 27, ty + 3.5f, 1.6f, on ? onHi() : SUB); }
        g.text(fit("Install several at once", w, 15.5f, true), x, y + 18.5f, 15.5f, true, on ? onHi() : INK, Gfx.LEFT); g.text(fit("Tick the ones you want", w, 12.5f, false), x, y + 34, 12.5f, false, on ? onHi() : SUB, Gfx.LEFT);
    }
    /** A tick box. */
    private void box(float x, float y, float z, boolean tick, boolean on) {
        int c = on ? onHi() : BLUE, in = on ? you != null ? you.pick : BLUE : WHITE; float s = z / 18;
        if (!tick) { g.outline(x + s, y + s, z - 2 * s, z - 2 * s, 4 * s, Math.max(1, 1.8f * s), on ? onHi() : SUB); return; }
        g.round(x, y, z, z, 4 * s, c); g.path(new float[]{x + 4.3f * s, y + 9.3f * s, x + 7.7f * s, y + 12.8f * s, x + 13.8f * s, y + 5.8f * s}, 3, Math.max(1, 2.2f * s), in);
    }
    private void drawPick() {
        title("Choose your apps", ticks.isEmpty() ? null : ticks.size() + " ticked"); float top = 62, y0 = top(), view = H - y0; int n = more.size() + 1; float[] t = new float[n + 1]; String[] head = new String[n]; t[1] = top;
        for (int i = 1; i < n; i++) { boolean by = !more.get(i - 1).by.isEmpty(); if (i == 1 ? by : by && more.get(i - 2).by.isEmpty()) head[i] = OTHERS; t[i + 1] = t[i] + RH + (head[i] != null ? HEAD : 0); }
        follow(t[row], t[row + 1] - t[row], view, t[n]); g.clip(0, y0, W, view); float y = y0 - scroll, x = you != null ? 4 : 6, w = W - 2 * x; boolean on = row == 0;
        List<String> p = ticks.isEmpty() ? suite() : new ArrayList<String>(ticks); int c = p.size(); String size = Catalog.size(bytes(p.toArray(new String[0])));
        g.round(x, y + 2, w, top - 8, you != null ? 18 : 7, you != null ? on ? you.pick : you.card : on ? BLUE : WASH); int ink = on ? onHi() : INK, sub = on ? onHi() : SUB;
        String a = c == 0 ? "Tick what you'd like" : ticks.isEmpty() ? c == 1 ? "Install " + list.find(p.get(0)).name : "Install all T9Tools apps" : c == 1 ? "Install " + list.find(p.get(0)).name : "Install these " + c + " apps";
        float z = 17; while (g.measure(a, z, true) > w - 28 && z > 13) z -= .5f; g.text(fit(a, w - 28, z, true), x + 14, y + 25, z, true, ink, Gfx.LEFT); g.text(fit(c == 0 ? "Then press Install" : (c == 1 ? "" : ticks.isEmpty() ? c + " apps, " : "") + size + (ticks.isEmpty() ? c > 1 ? ". Or tick below" : "" : " to download"), w - 28, 13, false), x + 14, y + 43, 13, false, sub, Gfx.LEFT); taps.add(new float[]{0, y, W, top, 0});
        for (int i = 1; i < n; i++) {
            y = y0 - scroll + t[i]; if (y > y0 + view || y + t[i + 1] - t[i] < y0) continue; if (head[i] != null) { g.text(head[i], you != null ? 12 : 8, y + 17, 12.5f, true, BLUE, Gfx.LEFT); y += HEAD; }
            Catalog.Entry e = more.get(i - 1); on = i == row; card(y, RH, on); float side = you != null ? 14 : 9, tx = side + 30, tw = W - tx - side; box(side, y + 12, 18, ticks.contains(e.pkg), on); String mb = Catalog.size(e.size); float mw = g.measure(mb, 12, false);
            g.text(fit(e.name, tw - mw - 6, 15.5f, true), tx, y + 18.5f, 15.5f, true, on ? onHi() : INK, Gfx.LEFT); g.text(mb, W - side, y + 18, 12, false, on ? onHi() : SUB, Gfx.RIGHT); g.text(fit(e.about, tw, 12.5f, false), tx, y + 34, 12.5f, false, on ? onHi() : SUB, Gfx.LEFT); taps.add(new float[]{0, y, W, RH, i});
        }
        scrollbar(y0, view, t[n]); g.unclip();
    }
    private void track(float x, float y, float w, float part, boolean on) { g.round(x, y, w, 6, 3, you != null ? on ? you.card : you.tonal : on ? 0xFF5C93D6 : 0xFFE9E9E9); g.round(x, y, Math.max(6, w * part), 6, 3, on ? onHi() : BLUE); }
    private String ready() { int n = updates.size(); return n == 1 ? updates.get(0).name + " has an update" : n + " updates are ready"; }
    private void drawApp(Catalog.Entry e, float y, boolean on) {
        card(y, RH, on); float side = you != null ? 14 : 9; icon(e, side, y + 6, 30, on); float x = side + 39, w = W - x - side; int c = host.code(e.pkg); Job.Item j = job == null ? null : job.find(e.pkg);
        String s; int sc = on ? onHi() : SUB;
        if (j != null && !(j.state == Job.STOPPED)) {
            switch (j.state) { case Job.WAITING: s = "Waiting its turn"; break; case Job.LOADING: s = "Downloading " + (j.size == 0 ? 0 : Math.min(100, j.got * 100 / j.size)) + "%"; break; case Job.INSTALLING: s = "Installing..."; break; case Job.ASKING: s = "Waiting for your OK"; break; case Job.DONE: s = e.label(c, host.version(e.pkg)) + " \u00b7 just now"; break; default: s = "Didn't work. OK for details"; if (!on) sc = RED; }
        } else if (c == 0) s = e.about.isEmpty() ? Catalog.size(e.size) : e.about;
        else if (updates.contains(e)) { s = e.label(c, host.version(e.pkg)) + " to " + e.version; if (!on) sc = BLUE; }
        else s = e.label(c, host.version(e.pkg)) + (host.ours(e.pkg) ? "" : " \u00b7 not our copy");
        g.text(fit(e.name, w, 15.5f, true), x, y + 18.5f, 15.5f, true, on ? onHi() : INK, Gfx.LEFT); g.text(fit(s, w, 12.5f, false), x, y + 34, 12.5f, false, sc, Gfx.LEFT);
    }
    /** The app's own picture, or an arrow into a tray for one that isn't here yet. */
    private void icon(Catalog.Entry e, float x, float y, float z, boolean on) {
        if (g.icon(e.pkg, x, y, z, you == null)) return; int c = on ? onHi() : BLUE; g.round(x, y, z, z, z * .28f, you != null ? on ? you.card : you.tonal : on ? 0xFF2F77D0 : WASH); if (you != null && on) c = you.primary;
        float m = x + z / 2, k = z / 30, s = 2.2f * k; g.line(m, y + 7.5f * k, m, y + 17.5f * k, s, c); g.path(new float[]{m - 4.6f * k, y + 13.4f * k, m, y + 18 * k, m + 4.6f * k, y + 13.4f * k}, 3, s, c); g.path(new float[]{x + 8 * k, y + 19 * k, x + 8 * k, y + 22.5f * k, x + 22 * k, y + 22.5f * k, x + 22 * k, y + 19 * k}, 4, s, c);
    }
    private void follow(float t, float h, float view, float total) { if (t - 24 < scroll) scroll = t - 24; if (t + h + 24 > scroll + view) scroll = Math.min(t, t + h + 24 - view); scroll = Math.max(0, Math.min(scroll, Math.max(0, total - view))); }
    private void scrollbar(float y0, float view, float total) { if (total <= view + 1) return; float h = Math.max(14, view * view / total); g.round(W - 3, y0 + (view - h) * scroll / (total - view), 2, h, 1, 0xFF9A9A9A); }

    private void drawDetail() {
        Catalog.Entry e = list.find(shown); title(e.name, null); int c = host.code(e.pkg); boolean up = updates.contains(e); float side = you != null ? 14 : 10, y0 = top(); Job.Item j = job == null ? null : job.find(e.pkg);
        icon(e, side, y0 + 6, 52, false); float x = side + 64, w = W - x - side, y = y0 + 20; String a = c == 0 ? "Version " + e.version : up ? e.label(c, host.version(e.pkg)) + " to " + e.version : "Version " + e.label(c, host.version(e.pkg));
        g.text(fit(a, w, 15, true), x, y, 15, true, INK, Gfx.LEFT);
        String b = j != null && !j.over() ? j.state == Job.LOADING ? "Downloading " + (j.size == 0 ? 0 : Math.min(100, j.got * 100 / j.size)) + "%" : j.state == Job.ASKING ? "Android has a question. Press OK" : j.state == Job.WAITING ? "Waiting its turn" : "Installing..." : c > 0 && !host.ours(e.pkg) ? "Not our copy, so it can't be updated here" : up || c == 0 ? Catalog.size(e.size) + " to download" : c > e.code ? "Newer than the one on GitHub" : "Up to date";
        for (String l : wrap(g, b, w, 13)) { y += 17; g.text(l, x, y, 13, false, SUB, Gfx.LEFT); } y0 += 68;
        if (j != null && !j.over()) { track(side, y0, W - 2 * side, j.state >= Job.INSTALLING ? 1 : j.size == 0 ? 0 : Math.min(1, (float) j.got / j.size), false); y0 += 14; }
        float view = H - y0; List<String> ls = new ArrayList<String>(); List<Boolean> bold = new ArrayList<Boolean>();
        if (!e.about.isEmpty()) { add(ls, bold, e.about, false); add(ls, bold, "", false); }
        if (j != null && j.state == Job.FAILED) { add(ls, bold, "Last try", true); add(ls, bold, j.why, false); add(ls, bold, "", false); }
        if (!e.news.isEmpty()) { add(ls, bold, "New in " + e.version, true); for (String q : e.news) add(ls, bold, "\u2022 " + q, false); add(ls, bold, "", false); }
        if (!e.tip.isEmpty()) { add(ls, bold, "Setting it up", true); add(ls, bold, e.tip, false); add(ls, bold, "", false); }
        if (!e.by.isEmpty()) add(ls, bold, "Made by " + e.by + ", not by T9Tools. It comes straight from their own page on GitHub.", false);
        if (!e.date.isEmpty()) add(ls, bold, "Released " + date(e.date), false);
        float lh = 18, total = ls.size() * lh + 12; detailMost = Math.max(0, total - view); scroll = Math.min(scroll, detailMost); g.clip(0, y0, W, view); for (int i = 0; i < ls.size(); i++) g.text(ls.get(i), side, y0 + 17 + i * lh - scroll, 14, bold.get(i), bold.get(i) ? BLUE : INK, Gfx.LEFT); scrollbar(y0, view, total); g.unclip();
    }
    private void add(List<String> ls, List<Boolean> b, String t, boolean bold) { for (String l : wrap(g, t, W - 32, 14)) { ls.add(l); b.add(bold); } }
    private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
    private static String date(String d) { try { String[] p = d.split("-"); return MONTHS[Integer.parseInt(p[1]) - 1] + " " + Integer.parseInt(p[2]) + ", " + p[0]; } catch (RuntimeException e) { return d; } }

    private static final String[] SET = {"Look for updates", "Theme", "Colour", "Soft key labels", "Allow installing", "About"};
    private void drawSettings() {
        title("Settings", null); int[] w = settings(); row = Math.min(row, w.length - 1); float rh = you != null ? 35 : 31, y0 = top(), side = you != null ? 18 : 10, view = H - y0; follow(row * rh, rh, view, w.length * rh); g.clip(0, y0, W, view);
        for (int i = 0; i < w.length; i++) {
            boolean on = i == row; float y = y0 + i * rh - scroll, b = y + (you != null ? 22 : 20.5f); card(y, rh, on); int k = w[i]; String v = k == S_OFTEN ? OFTEN[often] : k == S_THEME ? LOOKS[look] : k == S_COLOR ? You.COLORS[color] : k == S_BAR ? bar == 1 ? "Phone's" : "App's" : k == S_ALLOW ? host.mayInstall() ? "On" : "Off" : VERSION;
            if (on && k < S_ALLOW) v = "\u2039 " + v + " \u203a"; float z = 15; while (g.measure(SET[k], z, false) + g.measure(v, 13, false) + 8 > W - 2 * side) z -= .5f; g.text(SET[k], side, b, z, false, on ? onHi() : INK, Gfx.LEFT); g.text(v, W - side, b, 13, false, on ? onHi() : SUB, Gfx.RIGHT); taps.add(new float[]{0, y, W, rh, i});
        }
        scrollbar(y0, view, w.length * rh); g.unclip();
    }
    private void drawDialog() {
        float full = g.height(); g.rect(0, 0, W, H, 0x8C000000); Dialog d = dlg; float m = 8, w = W - 16, in = 12, lh = 18, bh = 28; List<String> ls = wrap(g, d.body, w - 2 * in, 14); int most = Math.max(2, (int) ((H - 96) / lh)), n = Math.min(most, ls.size());
        d.most = Math.max(0, (ls.size() - n) * lh); d.scroll = Math.min(d.scroll, d.most); float h = 40 + n * lh + 42, y = (H - h) / 2, z = 15.5f; while (g.measure(d.title, z, true) > w - 2 * in && z > 12) z -= .5f;
        g.round(m, y, w, h, you != null ? 18 : 7, WHITE); g.text(fit(d.title, w - 2 * in, z, true), m + in, y + 21, z, true, INK, Gfx.LEFT); g.clip(m, y + 31, w, n * lh + 4); for (int i = 0; i < ls.size(); i++) g.text(ls.get(i), m + in, y + 47 + i * lh - d.scroll, 14, false, INK, Gfx.LEFT); g.unclip();
        int q = d.buttons.length; float bw = (w - 16 - 5 * (q - 1)) / q;
        for (int i = 0; i < q; i++) { float x = m + 8 + i * (bw + 5), by = y + h - bh - 8; boolean on = d.sel == i; if (you != null) you.button(x, by, bw, bh, d.buttons[i], on); else { g.round(x, by, bw, bh, 5, on ? BLUE : WHITE); if (!on) g.outline(x, by, bw, bh, 5, .8f, 0xFF8A8A8A); g.text(d.buttons[i], x + bw / 2, by + bh / 2 + 4.8f, 13.5f, true, on ? WHITE : INK, Gfx.CENTER); } taps.add(new float[]{x, by, bw, bh, i}); }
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
