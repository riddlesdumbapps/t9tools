package com.t9tools.updater;

import java.util.*;

/** Every screen, driven by the D-pad, OK, Back and the soft keys. The look is the T9Tools website's: its yellow, its lettering, its drawn phone. */
final class App {
    static final String VERSION = "2.1";
    static final int UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, OK = 14, BACK = 15, STAR = 16, POUND = 17, SOFT = 20;      // SOFT + 0, 1, 2: left, middle, right
    static final int SHOP = 0, DETAIL = 1, SETTINGS = 2, PICK = 3, LIST = 4, PHOTO = 5;
    static final int SUN = 0xFFFFC91F, BLACK = 0xFF16140F, WHITE = 0xFFFFFFFF, BLUE = 0xFF1B62BE;
    private static final int T = Gfx.TEXT, B = Gfx.BOLD, WIDE = Gfx.WIDE;
    static final String[] LOOKS = {"Light", "Dark"}, OFTEN = {"Every day", "Every week", "Never"};
    private static final String OTHERS = "Works well with T9Tools";
    static final float BAR = 27, TOP = 32;

    final Host host; final SoftKeys soft = new SoftKeys();
    int look, often, bar; boolean welcomed, betas;
    /** When "Update" was pressed but Android's switch was still off: what to update once it's on. */
    String[] held = {}; long heldAt;
    /** Apps just installed that have something to set up, shown one after the other. */
    private final List<String> tips = new ArrayList<String>();
    /** What is ticked on the screen for choosing several. */
    final Set<String> ticks = new LinkedHashSet<String>();
    Catalog list; Job job; boolean checking; String trouble = "";
    int screen = SHOP, row = 1, pic; float scroll; private String shown;
    private final List<float[]> taps = new ArrayList<float[]>();

    App(Host h) { host = h; read(h.load()); refresh(); row = head() ? 0 : 1; }

    // ---------------------------------------------------------------- settings
    private void read(String raw) {
        if (raw == null) return;
        for (String l : raw.split("\n")) {
            int q = l.indexOf(' '); if (q < 0) continue; String k = l.substring(0, q), v = l.substring(q + 1);
            try {
                if (k.equals("theme")) look = clamp(v, 2); else if (k.equals("often")) often = clamp(v, 3); else if (k.equals("bar")) bar = clamp(v, 2);
                else if (k.equals("welcomed")) welcomed = true; else if (k.equals("betas")) betas = true; else if (k.equals("held")) held = v.trim().isEmpty() ? new String[0] : v.trim().split(" "); else if (k.equals("tips")) { for (String p : v.trim().split(" ")) if (!p.isEmpty()) tips.add(p); } else if (k.equals("heldAt")) heldAt = Long.parseLong(v);
            } catch (RuntimeException e) { /* keep the usual */ }
        }
    }
    private static int clamp(String v, int n) { return Math.max(0, Math.min(n - 1, Integer.parseInt(v.trim()))); }
    private void save() {
        StringBuilder b = new StringBuilder("theme " + look + "\noften " + often + "\nbar " + bar + "\n"); if (welcomed) b.append("welcomed 1\n"); if (betas) b.append("betas 1\n");
        if (held.length > 0) { b.append("held"); for (String p : held) b.append(' ').append(p); b.append("\nheldAt " + heldAt + "\n"); }
        if (!tips.isEmpty()) { b.append("tips"); for (String p : tips) b.append(' ').append(p); b.append('\n'); }
        host.save(b.toString());
    }
    boolean dark() { return look == 1; }

    // ---------------------------------------------------------------- what's new and what isn't
    final List<Catalog.Entry> updates = new ArrayList<Catalog.Entry>(), fine = new ArrayList<Catalog.Entry>(), more = new ArrayList<Catalog.Entry>(), shop = new ArrayList<Catalog.Entry>();
    /** Compares the list with what's on the phone. */
    void refresh() {
        Catalog.Entry at = onRow(); list = Catalog.join(host.list(), betas ? host.betas() : null); sort(list, host, updates, fine, more); made = "";
        shop.clear(); if (list != null) for (Catalog.Entry e : list.apps) if (!e.pkg.equals(host.self()) && (host.code(e.pkg) > 0 || host.fits(e))) shop.add(e);
        if (at != null && screen == LIST) { for (int i = 0; i < count(); i++) if (entry(i) != null && entry(i).pkg.equals(at.pkg)) row = i; }
        else if (at != null && screen == SHOP) for (int i = 0; i < shop.size(); i++) if (shop.get(i).pkg.equals(at.pkg)) row = i + 1;
        for (Iterator<String> i = ticks.iterator(); i.hasNext(); ) { String p = i.next(); boolean in = false; for (Catalog.Entry e : more) in |= e.pkg.equals(p); if (!in) i.remove(); }
        clampRow(); host.redraw();
    }
    static void sort(Catalog list, Host h, List<Catalog.Entry> updates, List<Catalog.Entry> fine, List<Catalog.Entry> more) {
        updates.clear(); fine.clear(); more.clear(); if (list == null) return;
        for (Catalog.Entry e : list.apps) { int c = h.code(e.pkg); if (c == 0) { if (h.fits(e)) more.add(e); } else if (c < e.code && h.fits(e) && h.ours(e.pkg)) updates.add(e); else fine.add(e); }
    }
    boolean working() { return job != null && !job.over(); }

    /** Our own finished apps that aren't on the phone. Betas and the other makers' are only installed when somebody ticks them. */
    private List<String> suite() { List<String> p = new ArrayList<String>(); for (Catalog.Entry e : more) if (e.by.isEmpty() && !e.beta) p.add(e.pkg); return p; }
    /** None of our apps are here yet, so the big button is for choosing them. */
    boolean bare() {
        if (!updates.isEmpty() || suite().isEmpty()) return false; for (Catalog.Entry e : fine) if (e.by.isEmpty() && !e.pkg.equals(host.self())) return false; return true;
    }
    /** The store's front page: row 0 is the yellow part with something to do, when there is something, then one app after the other. */
    boolean head() { return working() || !updates.isEmpty() || bare() || shop.isEmpty(); }

    /** In the list, the row that opens the screen for choosing several, or -1. */
    int chooser() { return more.size() < 2 || working() || bare() ? -1 : 1 + updates.size() + fine.size(); }
    // The list: row 0 is the big button at the top, then every app
    int count() { return 1 + updates.size() + fine.size() + (chooser() > 0 ? 1 : 0) + more.size(); }
    Catalog.Entry entry(int i) {
        int c = chooser(); if (c > 0 && i == c) return null; if (c > 0 && i > c) i--;
        i--; if (i < 0) return null; if (i < updates.size()) return updates.get(i); i -= updates.size();
        if (i < fine.size()) return fine.get(i); i -= fine.size(); return i < more.size() ? more.get(i) : null;
    }
    private Catalog.Entry onRow() { return screen == DETAIL || screen == PHOTO ? list == null ? null : list.find(shown) : screen == LIST ? entry(row) : screen == SHOP && row > 0 && row <= shop.size() ? shop.get(row - 1) : null; }
    private void clampRow() {
        if (screen == SHOP) row = Math.max(head() ? 0 : 1, Math.min(row, shop.size())); if (screen == LIST) row = Math.max(0, Math.min(row, count() - 1));
        if (screen == PICK) { if (more.isEmpty()) back(); else row = Math.min(row, more.size()); }
        if (screen == DETAIL || screen == PHOTO) { Catalog.Entry e = onRow(); if (e == null || screen == PHOTO && e.pics.isEmpty()) back(); else pic = Math.max(0, Math.min(pic, e.pics.size() - 1)); }
    }

    /** The app has come to the front. */
    void resume() {
        refresh();
        if (held.length > 0) {
            String[] h = held; boolean fresh = host.now() - heldAt < 10 * 60000L && host.now() >= heldAt; held = new String[0]; save();
            if (fresh && host.mayInstall() && !working()) { dlg = null; begin(h); return; }
            if (fresh && !host.mayInstall() && !working()) { stillOff(); return; }
        }
        if (dlg == null && !working()) nextTip();
        if (!working() && (host.checked() == 0 || host.now() - host.checked() > 3600000L || host.now() < host.checked() || plain())) check();
    }
    /** The list is still one from before there was a store, without pictures. */
    private boolean plain() { for (Catalog.Entry e : shop) if (!e.icon.isEmpty()) return false; return list != null; }
    private boolean again;     // the betas were turned on while it was looking
    void check() { if (checking || working()) return; checking = true; again = false; trouble = ""; host.check(); host.redraw(); }
    /** The list is in, or it couldn't be fetched and why says so. */
    void checkedNow(String why) {
        boolean top = screen == SHOP && row <= 1; checking = false; trouble = why == null ? "" : why; refresh(); if (top) { row = head() ? 0 : 1; scroll = 0; }
        if (again) { check(); return; }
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
        if (o.isEmpty()) return; if (screen == PICK) back(); if (screen == SHOP || screen == LIST) { row = 0; scroll = 0; } ticks.clear(); host.start(o.toArray(new String[0])); host.redraw();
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
    static final int A_NONE = 0, A_DATA = 1, A_ALLOW = 2, A_NOTICES = 3, A_STOP = 4, A_OPEN = 5, A_BETA = 6;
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
            else if (d.act == A_BETA) { betas = true; save(); refresh(); if (checking) again = true; else check(); }
        }
    }

    // ---------------------------------------------------------------- keys
    /** Where Back goes: {screen, row, scroll, pic}, and the app that was open. */
    private final ArrayDeque<Object[]> trail = new ArrayDeque<Object[]>();
    private void go(int s) { trail.push(new Object[]{screen, row, scroll, pic, shown}); screen = s; row = 0; scroll = 0; if (s != PHOTO) pic = 0; arrive(); }
    private void back() { if (trail.isEmpty()) { host.exit(); return; } Object[] t = trail.pop(); int was = pic; boolean photo = screen == PHOTO; screen = (Integer) t[0]; row = (Integer) t[1]; scroll = (Float) t[2]; pic = photo ? was : (Integer) t[3]; shown = (String) t[4]; clampRow(); arrive(); }
    private void arrive() { at = scroll; sideAt = Float.NaN; made = ""; }
    private void open(String pkg) { shown = pkg; go(DETAIL); }
    void key(int k) {
        if (dlg != null) dialogKey(k);
        else if (screen == PHOTO) { int n = onRow().pics.size(); if (k == LEFT || k == UP) pic = Math.max(0, pic - 1); else if (k == RIGHT || k == DOWN) pic = Math.min(n - 1, pic + 1); else if (k == BACK || k == OK || k == SOFT + 1) back(); }
        else if (screen == SHOP && (k < 10 || k == STAR || k == POUND) && jump(k == STAR ? "*" : k == POUND ? "#" : "" + k)) { /* there */ }
        else if (screen == PICK && (k == SOFT + 2 || k == POUND)) { if (!ticks.isEmpty()) want(ticks.toArray(new String[0])); }
        else if (k == SOFT + 1) press(OK);
        else if (k == SOFT || k == STAR) left();
        else if (k == SOFT + 2 || k == POUND) { if (screen == DETAIL) { if (!onRow().pics.isEmpty()) go(PHOTO); } else if (screen != SETTINGS) go(SETTINGS); }
        else if (k == BACK) back();
        else press(k);
        host.redraw();
    }
    /** Every app of ours has its own key, the same one as on the website. */
    private boolean jump(String key) { for (int i = 0; i < shop.size(); i++) if (shop.get(i).key.equals(key)) { row = i + 1; return true; } return false; }
    private void left() {
        if (screen == SHOP) { go(LIST); return; } if (working()) { stop(); return; }
        if (screen == PICK) { if (ticks.size() == more.size()) ticks.clear(); else for (Catalog.Entry e : more) ticks.add(e.pkg); } else if (screen == LIST) check(); else if (screen == DETAIL && canOpen()) host.open(shown);
    }
    private void stop() { ask(A_STOP, "Stop updating?", "Anything already updated stays that way, and you can do the rest another time.", "Keep going", "Stop"); }
    private boolean canOpen() { return host.code(shown) > 0 && !shown.equals(host.self()); }
    private void press(int k) { if (screen == SHOP) shopKey(k); else if (screen == LIST) listKey(k); else if (screen == PICK) pickKey(k); else if (screen == DETAIL) detailKey(k); else settingsKey(k); }
    private void shopKey(int k) {
        if (k == UP || k == LEFT) row = Math.max(head() ? 0 : 1, row - 1); else if (k == DOWN || k == RIGHT) row = Math.max(head() ? 0 : 1, Math.min(shop.size(), row + 1));
        else if (k == OK) { if (row == 0) hero(); else if (onRow() != null) open(onRow().pkg); }
    }
    private void listKey(int k) {
        if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(count() - 1, row + 1);
        else if (k == OK) { if (row == 0) hero(); else if (row == chooser()) choose(); else open(entry(row).pkg); }
    }
    private void hero() { if (working()) { if (asking()) host.answer(); } else if (!updates.isEmpty()) updateAll(); else if (bare()) choose(); else check(); }
    private void choose() { if (working()) return; ticks.clear(); go(PICK); }
    private void pickKey(int k) {
        if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(more.size(), row + 1);
        else if (k == OK) { if (row == 0) { List<String> p = ticks.isEmpty() ? suite() : new ArrayList<String>(ticks); if (!p.isEmpty()) want(p.toArray(new String[0])); } else { String p = more.get(row - 1).pkg; if (!ticks.remove(p)) ticks.add(p); } }
    }
    private boolean asking() { Job.Item i = job == null ? null : job.now(); return i != null && i.state == Job.ASKING; }
    /** An app's page: row 0 is its button, 1 the pictures, 2 the words below. */
    private float detailMost, heroEnd, strip;
    private void detailKey(int k) {
        Catalog.Entry e = onRow(); boolean pics = !e.pics.isEmpty(); if (k == OK && row == 1) { go(PHOTO); return; }
        if (k == OK) { if (asking()) host.answer(); else if (updates.contains(e) || more.contains(e)) want(e.pkg); else if (canOpen()) host.open(shown); return; }
        if (k == LEFT && row == 1) pic = Math.max(0, pic - 1); if (k == RIGHT) { if (row == 1) pic = Math.min(e.pics.size() - 1, pic + 1); else if (row == 0 && pics) row = 1; } float first = Math.min(detailMost, strip);
        if (k == DOWN) { if (row == 0 && pics) { row = 1; scroll = first; } else if (row < 2) { row = 2; scroll = Math.min(detailMost, Math.max(scroll + 60, heroEnd - 34)); } else scroll = Math.min(detailMost, scroll + 110); }
        if (k == UP) { if (row == 2) { if (scroll <= heroEnd - 34) { row = pics ? 1 : 0; scroll = pics ? first : 0; } else scroll = Math.max(heroEnd - 34, scroll - 110); } else { row = 0; scroll = 0; } }
    }
    static final int S_OFTEN = 0, S_THEME = 1, S_BAR = 2, S_BETA = 3, S_ALLOW = 4, S_ABOUT = 5;
    private int[] settings() { return host.phoneBar() ? new int[]{0, 1, 2, 3, 4, 5} : new int[]{0, 1, 3, 4, 5}; }
    private static int step(int v, int k, int n) { return (v + (k == LEFT ? n - 1 : 1)) % n; }
    private void settingsKey(int k) {
        int[] w = settings(); if (k == UP) row = Math.max(0, row - 1); else if (k == DOWN) row = Math.min(w.length - 1, row + 1);
        if (k != OK && k != LEFT && k != RIGHT) return; int i = w[Math.min(row, w.length - 1)];
        if (i == S_OFTEN) { often = step(often, k, 3); save(); host.schedule(); if (often < 2) host.askNotices(); } else if (i == S_THEME) { look = 1 - look; save(); }
        else if (i == S_BAR) { bar = 1 - bar; save(); }
        else if (i == S_BETA) { if (betas) { betas = false; save(); refresh(); } else ask(A_BETA, "Try unfinished apps?", "Betas come out early, so you can help find what's wrong. They may stop working, or lose what you saved in them. T9Tools marks every one.", "Not now", "Turn on"); }
        else if (k == OK && i == S_ALLOW) host.openMayInstall();
        else if (k == OK) ask(A_NONE, "T9Tools " + VERSION, "The app store for the T9Tools apps, made for the Sonim XP3+ 5G. It keeps them up to date too, straight from github.com/riddlesdumbapps.\n\nEvery app is checked before it's installed. Nothing about you or your phone is collected.\n\nPart of T9Tools by riddlesdumbapps.", "OK");
    }
    void tap(float x, float y) {
        for (int i = taps.size() - 1; i >= 0; i--) {
            float[] t = taps.get(i); if (x < t[0] || y < t[1] || x > t[0] + t[2] || y > t[1] + t[3]) continue; int c = (int) t[4];
            if (c >= 1000) key(SOFT + c - 1000); else if (dlg != null) { dlg.sel = c; key(OK); } else if (screen == PHOTO) key(c); else if (screen == DETAIL && c >= 100) { row = 1; pic = c - 100; key(OK); } else { row = c; key(OK); } return;
        }
    }

    // ---------------------------------------------------------------- soft key labels
    /** The labels go on the phone's own bar when the user likes that better. */
    boolean onPhone() { return bar == 1 && host.phoneBar(); }
    String[] phoneWords() { return onPhone() ? labels() : new String[]{"", "", ""}; }
    String[] labels() {
        if (dlg != null) return dlg.buttons.length == 1 ? new String[]{"", dlg.buttons[0], ""} : new String[]{dlg.buttons[0], "OK", dlg.buttons[1]};
        if (screen == PHOTO) return new String[]{"", "Close", ""};
        if (screen == SETTINGS) return new String[]{working() ? "Stop" : "", settings()[Math.min(row, settings().length - 1)] >= S_ALLOW ? "Open" : "Change", ""};
        if (screen == PICK) return new String[]{working() ? "Stop" : ticks.size() == more.size() ? "Untick all" : "Tick all", row == 0 ? ticks.isEmpty() && suite().isEmpty() ? "" : "Install" : ticks.contains(more.get(row - 1).pkg) ? "Untick" : "Tick", ticks.isEmpty() || row == 0 ? "" : "Install"};
        String top = asking() ? "Continue" : working() ? "" : !updates.isEmpty() ? updates.size() > 1 ? "Update all" : "Update" : bare() ? "Choose" : checking ? "" : "Check";
        if (screen == SHOP) return new String[]{"My apps", row == 0 ? top : "View", "Settings"};
        if (screen == LIST) { String m = row == 0 ? top : row == chooser() ? "Choose" : "Details"; return new String[]{working() ? "Stop" : checking || m.equals("Check") ? "" : "Check", m, "Settings"}; }
        Catalog.Entry e = onRow(); boolean open = canOpen(); String m = row == 1 ? "Look" : asking() ? "Continue" : working() ? "" : updates.contains(e) ? "Update" : more.contains(e) ? "Install" : open ? "Open" : "";
        return new String[]{working() ? "Stop" : open && !m.equals("Open") ? "Open" : "", m, e.pics.isEmpty() || row == 1 ? "" : "Pictures"};
    }

    // ---------------------------------------------------------------- drawing
    private Gfx g; private float W, H; private int PAGE, INK, SOFTER, RULE, BAND, SEL, GREEN, RED;
    /** What is on the screen glides after what the keys have asked for. */
    private float at, sideAt = Float.NaN; private long then; boolean moving;
    private float glide(float now, float to) { if (Float.isNaN(now) || Math.abs(to - now) < .5f) return to; moving = true; return now + (to - now) * (float) (1 - Math.exp(-step / 65.0)); } private long step;
    int page() { return screen == PHOTO ? 0xFF000000 : SUN; }
    /** The phone's own bars: the yellow at the top, the soft keys at the bottom. */
    int under() { return BLACK; }
    void draw(Gfx gg) {
        boolean d = dark(); PAGE = d ? 0xFF171511 : WHITE; INK = d ? 0xFFF6F3EA : BLACK; SOFTER = d ? 0xFFBDB7A8 : 0xFF57534A; RULE = d ? 0xFF38352D : 0xFFDCD9D0; BAND = d ? 0xFF24211A : 0xFFF3F1EA; SEL = d ? 0xFF2F78D8 : BLUE; GREEN = d ? 0xFF7BD88A : 0xFF0B7A2A; RED = d ? 0xFFFF9A8C : 0xFFB3261E;
        g = gg; W = g.width(); H = g.height() - (onPhone() || screen == PHOTO && dlg == null ? 0 : BAR); taps.clear(); long n = host.tick(); step = moving ? Math.max(1, Math.min(40, n - then)) : 16; then = n; moving = false;
        g.rect(0, 0, W, g.height(), PAGE);
        if (screen == SHOP) drawShop(); else if (screen == LIST) drawList(); else if (screen == PICK) drawPick(); else if (screen == DETAIL) drawDetail(); else if (screen == PHOTO) drawPhoto(); else drawSettings();
        if (dlg != null) { taps.clear(); drawDialog(); }
        if (!onPhone() && (screen != PHOTO || dlg != null)) drawBar(labels());
        if (moving) host.redraw();
    }
    private void drawBar(String[] l) {
        float cw = W / 3, y = H; g.rect(0, y, W, BAR, BLACK);
        for (int i = 0; i < 3; i++) {
            float x = i * cw; if (l[i].isEmpty()) continue; float z = 13.5f; while (g.measure(l[i], z, B) > cw - (i == 1 ? 12 : 8)) z -= .25f;
            if (i == 1) g.round(x + 1, y + 3, cw - 2, BAR - 6, (BAR - 6) / 2, SUN); g.text(l[i], x + cw / 2, y + BAR / 2 + z * .35f, z, B, i == 1 ? BLACK : WHITE, Gfx.CENTER); taps.add(new float[]{x, y, cw, BAR, 1000 + i});
        }
    }
    /** The yellow bar. The front page has the website's sign in it. */
    private void title(String t, String right) {
        g.rect(0, 0, W, TOP, SUN); float x = 10; if (screen == SHOP || t.equals("T9Tools")) { g.round(x, 6, 20, 20, 4.5f, BLACK); for (int i = 0; i < 9; i++) g.round(x + 4 + i % 3 * 4.5f, 10 + i / 3 * 4.5f, 3, 3, .8f, i == 4 ? SUN : WHITE); x += 26; }
        float rw = right == null ? 0 : g.measure(right, 12, T) + 8; g.text(fit(t, W - x - 10 - rw, 17, WIDE), x, 22, 17, WIDE, BLACK, Gfx.LEFT); if (right != null) g.text(right, W - 10, 21, 12, T, BLACK, Gfx.RIGHT);
    }
    private String fit(String t, float w, float z, int f) { if (g.measure(t, z, f) <= w) return t; while (t.length() > 1 && g.measure(t + "...", z, f) > w) t = t.substring(0, t.length() - 1); return t.trim() + "..."; }
    private void line(float y, float h, boolean on) { if (on) g.rect(0, y, W, h, SEL); else g.line(10, y + h, W - 10, y + h, .6f, RULE); }
    private void follow(float t, float h, float view, float total) { if (t - 26 < scroll) scroll = t - 26; if (t + h + 20 > scroll + view) scroll = Math.min(t, t + h + 20 - view); limit(view, total); }
    private void limit(float view, float total) { scroll = Math.max(0, Math.min(scroll, Math.max(0, total - view))); at = glide(at, scroll); }
    private void scrollbar(float y0, float view, float total) { if (total <= view + 1) return; float h = Math.max(14, view * view / total); g.round(W - 3, y0 + (view - h) * Math.min(1, at / (total - view)), 2, h, 1, 0xFF9A958A); }

    /** "Checked today, 3:05 PM". */
    private String when() {
        long t = host.checked(), n = host.now(); if (t == 0) return null; Calendar a = Calendar.getInstance(), b = Calendar.getInstance(); a.setTimeInMillis(t); b.setTimeInMillis(n); b.set(Calendar.HOUR_OF_DAY, 0); b.set(Calendar.MINUTE, 0); b.set(Calendar.SECOND, 0); b.set(Calendar.MILLISECOND, 0);
        long start = b.getTimeInMillis(); int h = a.get(Calendar.HOUR_OF_DAY), m = a.get(Calendar.MINUTE); String time = host.h24() ? String.format(Locale.US, "%02d:%02d", h, m) : String.format(Locale.US, "%d:%02d %s", (h + 11) % 12 + 1, m, h < 12 ? "AM" : "PM");
        if (t >= start) return "Checked " + time; if (t >= start - 86400000L) return "Checked yesterday"; long d = (start - t) / 86400000L + 1; return "Checked " + d + " days ago";
    }
    // ---- the drawn phone: the picture of it is 388 by 623 with a shadow around it, and the phone in it 340 wide
    private static final float LID = 562.1f / 340;
    private void phone(Catalog.Entry e, String file, float x, float y, float w) {
        float k = w / 340; g.photo("lid", x - 24 * k, y - 24 * k, 388 * k, 623 * k, 0); float sx = x + 55.5f * k, sy = y + 66.9f * k, sw = 229 * k, sh = 407.3f * k;
        if (file != null && g.photo(file, sx, sy, sw, sh, 1)) return; g.fade(sx, sy, sw, sh, e.colors[0], e.colors[1]); float z = sw * .42f; icon(e, sx + (sw - z) / 2, sy + (sh - z) / 2, z);
    }
    private void icon(Catalog.Entry e, float x, float y, float z) {
        if (!e.icon.isEmpty() && g.photo(e.icon, x, y, z, z, z * .22f)) return; g.round(x, y, z, z, z * .22f, e.colors[0]); g.text(e.name.substring(0, 1), x + z / 2, y + z * .69f, z * .55f, WIDE, e.colors[2], Gfx.CENTER);
    }

    // ---- the front page, like the website's page with all the apps
    private static final float LW = 130;
    private float cell(Catalog.Entry e) { return 10 + LW * LID + 8 + 50 + Math.min(3, wrap(g, line(e), W - 36, 13.5f, T).size()) * 17 + 9; }
    private static String line(Catalog.Entry e) { return e.line.isEmpty() ? e.about : e.line; }
    private void drawShop() {
        float view = H - TOP, hh = head() ? headHeight() : 0; int n = shop.size(); float[] t = new float[n + 2]; t[1] = hh; for (int i = 1; i <= n; i++) t[i + 1] = t[i] + cell(shop.get(i - 1));
        scroll = row == 0 ? 0 : t[row] + Math.max(0, Math.min(t[row + 1] - t[row] - view, 20)); limit(view, t[n + 1]); g.clip(0, TOP, W, view); if (hh > 0 && at < hh) { drawHead(TOP - at, hh); taps.add(new float[]{0, TOP - at, W, hh, 0}); }
        for (int i = 1; i <= n; i++) {
            float y = TOP + t[i] - at, h = t[i + 1] - t[i]; if (y > H + h || y + h < TOP - h) continue; Catalog.Entry e = shop.get(i - 1); boolean on = i == row;
            phone(e, e.pics.isEmpty() ? null : e.pics.get(0)[0], (W - LW) / 2, y + 10, LW); float py = y + 10 + LW * LID + 8, ph = h - 10 - LW * LID - 8 - 6; if (on) g.round(8, py, W - 16, ph, 10, SEL);
            int ink = on ? WHITE : INK, sub = on ? WHITE : SOFTER; icon(e, 17, py + 8, 32); float x = 58, w = W - x - 17; if (!e.key.isEmpty()) { float kx = W - 17 - 19; g.round(kx, py + 6, 19, 19, 5, on ? WHITE : INK); g.text(e.key, kx + 9.5f, py + (e.key.equals("*") ? 24 : 20.5f), e.key.equals("*") ? 20 : 14, B, on ? SEL : PAGE, Gfx.CENTER); w -= 25; }
            float z = 17; while (g.measure(e.name, z, WIDE) > w && z > 12) z -= .5f; g.text(fit(e.name, w, z, WIDE), x, py + 21.5f, z, WIDE, ink, Gfx.LEFT);
            String s = state(e); boolean up = s.equals("Update"); if (e.beta) s = s.isEmpty() ? "Beta" : "Beta \u00b7 " + s; float tw = W - x - 17; if (s.isEmpty()) g.text(fit(e.by.isEmpty() ? e.tag : e.tag + " by " + e.by, tw, 12.5f, T), x, py + 37.5f, 12.5f, T, sub, Gfx.LEFT);
            else { float sw = g.measure(s, 11.5f, B) + 12; String tag = fit(e.tag, tw - sw - 6, 12.5f, T); g.text(tag, x, py + 37.5f, 12.5f, T, sub, Gfx.LEFT); float cx = x + (tag.isEmpty() ? 0 : g.measure(tag, 12.5f, T) + 7); g.round(cx, py + 27, sw, 14, 7, up ? SUN : on ? WHITE : BAND); g.text(s, cx + sw / 2, py + 38, 11.5f, B, up ? BLACK : on ? SEL : SOFTER, Gfx.CENTER); }
            List<String> ls = wrap(g, line(e), W - 36, 13.5f, T); for (int j = 0; j < Math.min(3, ls.size()); j++) g.text(j == 2 && ls.size() > 3 ? fit(ls.get(2) + " " + ls.get(3), W - 36, 13.5f, T) : ls.get(j), 18, py + 56 + j * 17, 13.5f, T, ink, Gfx.LEFT); taps.add(new float[]{0, y, W, h, i});
        }
        scrollbar(TOP, view, t[n + 1]); g.unclip(); title("T9Tools", checking ? "Checking..." : n == 0 ? null : n + " apps");
    }
    /** How it is with this app, in a word or two. */
    private String state(Catalog.Entry e) {
        Job.Item j = job == null ? null : job.find(e.pkg); if (j != null && !j.over()) return j.state == Job.LOADING ? percent(j) + "%" : j.state == Job.ASKING ? "Needs your OK" : j.state == Job.WAITING ? "Waiting" : "Installing";
        return updates.contains(e) ? "Update" : host.code(e.pkg) > 0 ? "Installed" : "";
    }
    private static long percent(Job.Item j) { return j.size == 0 ? 0 : Math.min(100, j.got * 100 / j.size); }

    /** What the big button is about: {heading, words, button}; on a job the button is empty and the bar shows how far it is. */
    private String[] news() {
        if (working()) {
            Job.Item i = job.now(); int n = job.items.size(); String b = i.state == Job.ASKING ? "Android has a question. Press OK" : i.state == Job.INSTALLING ? i.pkg.equals(host.self()) ? "It closes now. Open it again in a moment" : "Installing..." : Catalog.size(i.got).replace("under 0.1 MB", "0 MB") + " of " + Catalog.size(i.size);
            return new String[]{(host.code(i.pkg) > 0 ? "Updating " : "Installing ") + i.name, n > 1 ? job.place() + " of " + n + " \u00b7 " + b : b, ""};
        }
        if (checking && list == null) return new String[]{"Getting the apps", "One moment...", ""};
        if (!updates.isEmpty()) {
            StringBuilder b = new StringBuilder(); String[] p = new String[updates.size()]; for (int i = 0; i < p.length; i++) { p[i] = updates.get(i).pkg; b.append(i == 0 ? "" : i == p.length - 1 ? " and " : ", ").append(updates.get(i).name); }
            return new String[]{p.length == 1 ? updates.get(0).name + " has an update" : p.length + " updates are ready", p.length == 1 ? "Version " + updates.get(0).called() + (updates.get(0).news.isEmpty() ? "" : ": " + updates.get(0).news.get(0)) : b.toString(), (p.length == 1 ? "Update" : "Update all") + " \u00b7 " + Catalog.size(bytes(p))};
        }
        if (!trouble.isEmpty()) return new String[]{"Couldn't check", trouble, "Try again"};
        if (list == null) return new String[]{"Find your apps", "Press OK to get the list", "Get the list"};
        if (bare()) return new String[]{"Apps made for your keys", "Every one works without touch. Install them all, or have a look below.", "Install all, or choose"};
        return new String[]{"Everything is up to date", often == 2 ? "Press OK to check again" : "T9Tools will tell you when there's more", "Check now"};
    }
    private float headHeight() { String[] s = news(); return 14 + 22 + Math.min(3, wrap(g, s[1], W - 24, 13.5f, T).size()) * 17 + (s[2].isEmpty() ? working() ? 18 : 0 : 42) + 10; }
    private void drawHead(float y, float h) {
        g.rect(0, y, W, h, SUN); String[] s = news(); boolean on = row == 0; float z = 20; while (g.measure(s[0], z, WIDE) > W - 24 && z > 13) z -= .5f; y += 14; g.text(fit(s[0], W - 24, z, WIDE), 12, y + 14, z, WIDE, BLACK, Gfx.LEFT); y += 22;
        List<String> ls = wrap(g, s[1], W - 24, 13.5f, T); int n = Math.min(3, ls.size()); for (int i = 0; i < n; i++) g.text(i == 2 && ls.size() > 3 ? fit(ls.get(2) + " " + ls.get(3), W - 24, 13.5f, T) : ls.get(i), 12, y + 12 + i * 17, 13.5f, T, BLACK, Gfx.LEFT); y += n * 17;
        if (!s[2].isEmpty()) button(12, y + 9, W - 24, 32, s[2], on, on ? SEL : BLACK, WHITE); else if (working()) { g.round(12, y + 9, W - 24, 8, 4, 0xFFD9A800); g.round(12, y + 9, Math.max(8, (W - 24) * job.part()), 8, 4, BLACK); }
    }
    private void button(float x, float y, float w, float h, String t, boolean on, int bg, int ink) { g.round(x, y, w, h, 9, bg); float z = 15; while (g.measure(t, z, B) > w - 12) z -= .5f; g.text(t, x + w / 2, y + h / 2 + z * .35f, z, B, ink, Gfx.CENTER); }

    // ---- what's on the phone, as a short list
    private static final float RH = 42, HEAD = 24;
    private void drawList() {
        float view = H - TOP, hh = headHeight(); int n = count(); float[] t = new float[n + 1]; String[] head = new String[n]; t[1] = hh;
        for (int i = 1; i < n; i++) {
            int a = i - 1, first = updates.size() + fine.size(); Catalog.Entry e = entry(i);
            if (a == 0 && !updates.isEmpty()) head[i] = "New versions"; else if (a == updates.size() && !fine.isEmpty()) head[i] = updates.isEmpty() ? "On this phone" : "Up to date";
            else if (a == first) head[i] = more.get(0).by.isEmpty() ? "More from T9Tools" : OTHERS; else if (a > first && e.by.length() > 0 && entry(i - 1) != null && entry(i - 1).by.isEmpty()) head[i] = OTHERS;
            t[i + 1] = t[i] + RH + (head[i] != null ? HEAD : 0);
        }
        follow(t[row], t[row + 1] - t[row], view, t[n]); if (row == 0) { scroll = 0; } g.clip(0, TOP, W, view); float y = TOP - at; if (at < hh) drawHead(y, hh); taps.add(new float[]{0, y, W, hh, 0});
        for (int i = 1; i < n; i++) {
            y = TOP - at + t[i]; if (y > H || y + t[i + 1] - t[i] < TOP) continue;
            if (head[i] != null) { g.text(head[i], 10, y + 17, 13, WIDE, INK, Gfx.LEFT); y += HEAD; }
            if (i == chooser()) drawChooser(y, i == row); else drawApp(entry(i), y, i == row); taps.add(new float[]{0, y, W, RH, i});
        }
        scrollbar(TOP, view, t[n]); g.unclip(); title("My apps", checking ? "Checking..." : when());
    }
    private void drawApp(Catalog.Entry e, float y, boolean on) {
        line(y, RH, on); icon(e, 10, y + 6, 30); float x = 49, w = W - x - 10; int c = host.code(e.pkg); Job.Item j = job == null ? null : job.find(e.pkg); String s; int sc = on ? WHITE : SOFTER;
        if (j != null && j.state != Job.STOPPED) {
            switch (j.state) { case Job.WAITING: s = "Waiting its turn"; break; case Job.LOADING: s = "Downloading " + percent(j) + "%"; break; case Job.INSTALLING: s = "Installing..."; break; case Job.ASKING: s = "Waiting for your OK"; break; case Job.DONE: s = e.label(c, host.version(e.pkg)) + " \u00b7 just now"; if (!on) sc = GREEN; break; default: s = "Didn't work. OK for details"; if (!on) sc = RED; }
        } else if (c == 0) s = (e.beta ? "Beta \u00b7 " : "") + (e.about.isEmpty() ? Catalog.size(e.size) : e.about);
        else if (updates.contains(e)) { s = e.label(c, host.version(e.pkg)) + " to " + e.called(); if (!on) sc = SEL; }
        else s = e.label(c, host.version(e.pkg)) + (host.ours(e.pkg) ? "" : " \u00b7 not our copy");
        g.text(fit(e.name, w, 15.5f, B), x, y + 18.5f, 15.5f, B, on ? WHITE : INK, Gfx.LEFT); g.text(fit(s, w, 12.5f, T), x, y + 34, 12.5f, T, sc, Gfx.LEFT);
    }
    private void drawChooser(float y, boolean on) {
        line(y, RH, on); float x = 49, w = W - x - 10; for (int i = 0; i < 3; i++) { float ty = y + 9 + i * 9; box(13, ty, 7, i < 2, on); g.line(24, ty + 3.5f, 37, ty + 3.5f, 1.6f, on ? WHITE : SOFTER); }
        g.text(fit("Install several at once", w, 15.5f, B), x, y + 18.5f, 15.5f, B, on ? WHITE : INK, Gfx.LEFT); g.text(fit("Tick the ones you want", w, 12.5f, T), x, y + 34, 12.5f, T, on ? WHITE : SOFTER, Gfx.LEFT);
    }
    /** A tick box. */
    private void box(float x, float y, float z, boolean tick, boolean on) {
        float s = z / 18; if (!tick) { g.outline(x + s, y + s, z - 2 * s, z - 2 * s, 4 * s, Math.max(1, 1.8f * s), on ? WHITE : SOFTER); return; }
        g.round(x, y, z, z, 4 * s, on ? WHITE : SEL); g.path(new float[]{x + 4.3f * s, y + 9.3f * s, x + 7.7f * s, y + 12.8f * s, x + 13.8f * s, y + 5.8f * s}, 3, Math.max(1, 2.2f * s), on ? SEL : WHITE);
    }
    private void drawPick() {
        float top = 88, view = H - TOP; int n = more.size() + 1; float[] t = new float[n + 1]; String[] head = new String[n]; t[1] = top;
        for (int i = 1; i < n; i++) { boolean by = !more.get(i - 1).by.isEmpty(); if (i == 1 ? by : by && more.get(i - 2).by.isEmpty()) head[i] = OTHERS; t[i + 1] = t[i] + RH + (head[i] != null ? HEAD : 0); }
        follow(t[row], t[row + 1] - t[row], view, t[n]); if (row == 0) scroll = 0; g.clip(0, TOP, W, view); float y = TOP - at; boolean on = row == 0;
        List<String> p = ticks.isEmpty() ? suite() : new ArrayList<String>(ticks); int c = p.size(); String size = Catalog.size(bytes(p.toArray(new String[0])));
        g.rect(0, y, W, top, SUN); String a = c == 0 ? "Tick what you'd like" : c == 1 ? "Install " + list.find(p.get(0)).name : ticks.isEmpty() ? "Install all T9Tools apps" : "Install these " + c + " apps";
        g.text(fit(c == 0 ? "Then press Install." : (c == 1 ? "" : c + " apps, ") + size + (ticks.isEmpty() ? ". Or tick some:" : " to download."), W - 24, 13.5f, T), 12, y + 76, 13.5f, T, BLACK, Gfx.LEFT); button(12, y + 16, W - 24, 40, a, on, on ? SEL : BLACK, WHITE); taps.add(new float[]{0, y, W, top, 0});
        for (int i = 1; i < n; i++) {
            y = TOP - at + t[i]; if (y > H || y + t[i + 1] - t[i] < TOP) continue; if (head[i] != null) { g.text(head[i], 10, y + 17, 13, WIDE, INK, Gfx.LEFT); y += HEAD; }
            Catalog.Entry e = more.get(i - 1); on = i == row; line(y, RH, on); box(10, y + 12, 18, ticks.contains(e.pkg), on); icon(e, 36, y + 8, 26); float x = 70, w = W - x - 10; String mb = Catalog.size(e.size); float mw = g.measure(mb, 12, T);
            g.text(fit(e.name, w - mw - 6, 15.5f, B), x, y + 18.5f, 15.5f, B, on ? WHITE : INK, Gfx.LEFT); g.text(mb, W - 10, y + 18, 12, T, on ? WHITE : SOFTER, Gfx.RIGHT); g.text(fit((e.beta ? "Beta \u00b7 " : "") + (e.tag.isEmpty() ? e.about : e.tag), w, 12.5f, T), x, y + 34, 12.5f, T, on ? WHITE : SOFTER, Gfx.LEFT); taps.add(new float[]{0, y, W, RH, i});
        }
        scrollbar(TOP, view, t[n]); g.unclip(); title("Choose your apps", ticks.isEmpty() ? null : ticks.size() + " ticked");
    }

    // ---- an app's page, in its own colours
    private static final class Line { String s; float z, lh; int font; boolean soft, band, dot; }
    private final List<Line> words = new ArrayList<Line>(); private String made = "";
    private void say(String s, float z, int font, boolean band, boolean soft) { boolean dot = s.startsWith("\u2022 "); if (dot) s = s.substring(2); boolean first = true; for (String l : wrap(g, s, W - (dot ? 36 : 24), z, font)) { Line q = new Line(); q.s = l; q.z = z; q.lh = Math.round(z * 1.34f); q.font = font; q.band = band; q.soft = soft; q.dot = dot; if (dot && !first) q.s = "\t" + l; first = false; words.add(q); } }
    private void gap(float h, boolean band) { Line q = new Line(); q.lh = h; q.band = band; words.add(q); }
    private void part(String t, boolean band) { say(t, 15.5f, WIDE, band, false); gap(3, band); }
    private void write(Catalog.Entry e, Job.Item j) {
        String id = e.pkg + e.code + (j == null ? "" : j.state + j.why) + host.code(e.pkg); if (id.equals(made)) return; made = id; words.clear(); int c = host.code(e.pkg); gap(14, false);
        if (j != null && j.state == Job.FAILED) { part("Last try", false); say(j.why, 14, T, false, false); gap(14, false); }
        if (e.beta) { part("This is a beta", false); say("It isn't finished. It may stop working, or lose what you saved in it.", 14, T, false, false); gap(14, false); }
        if (!e.news.isEmpty() && c > 0) { part("New in " + e.called(), false); for (String q : e.news) say("\u2022 " + q, 14, T, false, false); gap(14, false); }
        say(e.intro.isEmpty() ? e.about : e.intro, 14.5f, T, false, false); gap(14, false);
        for (String[] f : e.feats) { part(f[0], false); say(f[1], 14, T, false, false); gap(13, false); }
        gap(4, false); gap(14, true); say("Good to know", 19, WIDE, true, false); gap(6, true);
        if (!e.tip.isEmpty()) { say("\u2022 " + e.tip, 14, T, true, false); gap(5, true); } for (String q : e.notes) { say("\u2022 " + q, 14, T, true, false); gap(5, true); }
        if (!e.by.isEmpty()) { say("\u2022 Made by " + e.by + ", not by T9Tools. It comes straight from their own page on GitHub.", 14, T, true, false); gap(5, true); }
        gap(5, true); say("Version " + e.called() + " \u00b7 " + Catalog.size(e.size), 12.5f, T, true, true); if (!e.date.isEmpty()) say("Released " + date(e.date), 12.5f, T, true, true); gap(14, true);
    }
    private float SW = 92;
    private void drawDetail() {
        Catalog.Entry e = onRow(); int c = host.code(e.pkg), fg = e.colors[2]; boolean up = updates.contains(e); Job.Item j = job == null ? null : job.find(e.pkg); boolean busy = j != null && !j.over(), pics = !e.pics.isEmpty(); write(e, j);
        int nf = e.game ? Gfx.GAME : WIDE; float view = H - TOP, nz = e.game ? 32 : 23; while (g.measure(e.name, nz, nf) > W - 80 && nz > 13) nz -= .5f; List<String> ls = wrap(g, line(e), W - 24, 14.5f, T);
        float by = 64 + ls.size() * 18 + 8, sy = by + 34 + 22; heroEnd = sy + (pics ? 6 + SW * LID + 24 : 4); if (pics) { SW = Math.max(76, Math.min(104, (view - sy - 6 - 24) / LID)); heroEnd = sy + 6 + SW * LID + 24; } strip = Math.max(0, heroEnd - view); float total = heroEnd; for (Line q : words) total += q.lh; detailMost = Math.max(0, total - view);
        if (row == 1) scroll = Math.min(strip, detailMost); limit(view, total); float y = TOP - at; g.clip(0, TOP, W, view); g.fade(0, y, W, heroEnd, e.colors[0], e.colors[1]);
        icon(e, 12, y + 10, 46); g.text(e.name, 67, y + (e.game ? 33 : 31), nz, nf, fg, Gfx.LEFT); g.text(fit(e.by.isEmpty() ? e.tag : e.tag + " by " + e.by, W - 79, 13, T), 67, y + 50, 13, T, e.game ? WHITE == fg ? fg : e.colors[0] == 0xFF0A0C1C ? WHITE : fg : fg, Gfx.LEFT); int body = e.colors[0] == 0xFF0A0C1C ? WHITE : fg;
        for (int i = 0; i < ls.size(); i++) g.text(ls.get(i), 12, y + 76 + i * 18, 14.5f, T, body, Gfx.LEFT);
        String b = busy ? j.state == Job.LOADING ? "Downloading " + percent(j) + "%" : j.state == Job.ASKING ? "Android has a question" : j.state == Job.WAITING ? "Waiting its turn" : "Installing..." : up ? "Update to " + e.called() : c == 0 ? e.beta ? "Install the beta" : "Install" : canOpen() ? "Open" : "Up to date"; boolean on = row != 1; by += y;
        if (busy) { float p = j.state >= Job.INSTALLING ? 1 : percent(j) / 100f; g.outline(12, by, W - 24, 34, 10, 2, fg); g.unclip(); g.clip(12, Math.max(by, TOP), (W - 24) * p, Math.max(0, Math.min(34, H - by))); g.round(12, by, W - 24, 34, 10, fg); g.text(b, W / 2, by + 22.5f, 15, B, e.colors[3], Gfx.CENTER); g.unclip(); if (p < 1) { float cut = 12 + (W - 24) * p; g.clip(cut, TOP, W - cut, view); g.text(b, W / 2, by + 22.5f, 15, B, fg, Gfx.CENTER); g.unclip(); } g.clip(0, TOP, W, view); }
        else if (on) { g.round(12, by, W - 24, 34, 10, fg); g.text(b, W / 2, by + 22.5f, 15, B, e.colors[3], Gfx.CENTER); } else { g.outline(13, by + 1, W - 26, 32, 9, 2, fg); g.text(b, W / 2, by + 22.5f, 15, B, fg, Gfx.CENTER); } taps.add(new float[]{12, by, W - 24, 34, 0});
        String m = c > 0 && !host.ours(e.pkg) ? "Not our copy, so it can't be updated here" : up ? "You have " + e.label(c, host.version(e.pkg)) + " \u00b7 " + Catalog.size(e.size) : c == 0 ? "Version " + e.called() + " \u00b7 " + Catalog.size(e.size) + " \u00b7 free" : c > e.code ? "Newer than the one on GitHub" : "Version " + e.label(c, host.version(e.pkg)) + " \u00b7 up to date"; g.text(fit(m, W - 24, 12.5f, T), W / 2, by + 49, 12.5f, T, body, Gfx.CENTER);
        if (pics) {
            float step = SW + 14, n = e.pics.size(), all = n * step - 14 + 24, side = Math.max(0, Math.min(all - W, pic * step + 12 + SW / 2 - W / 2)); sideAt = glide(sideAt, side); sy += y + 6;
            for (int i = 0; i < n; i++) { float x = 12 + i * step - sideAt; if (x > W + step || x < -2 * step) continue; phone(e, e.pics.get(i)[0], x, sy, SW); if (row == 1 && i == pic) g.outline(x - 4, sy - 4, SW + 8, SW * LID + 8, 16, 2.5f, e.colors[0] == 0xFF0A0C1C ? SUN : fg); taps.add(new float[]{x, sy, SW, SW * LID, 100 + i}); }
            g.text(fit(e.pics.get(pic)[1], W - 24, 13, B), W / 2, sy + SW * LID + 17, 13, B, body, Gfx.CENTER);
        }
        y += heroEnd; for (Line q : words) {
            if (y + q.lh >= TOP && y <= H) { if (q.band) g.rect(0, y, W, q.lh + .6f, BAND); if (q.s != null) { boolean t = q.s.startsWith("\t"); if (q.dot && !t) g.dot(16, y + q.lh - q.z * .68f, 2, INK); g.text(t ? q.s.substring(1) : q.s, q.dot ? 24 : 12, y + q.lh - q.z * .32f, q.z, q.font, q.soft ? SOFTER : INK, Gfx.LEFT); } } y += q.lh;
        }
        scrollbar(TOP, view, total); g.unclip(); title(at > 40 ? e.name : "T9Tools", null);
    }
    private static final String[] MONTHS = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
    private static String date(String d) { try { String[] p = d.split("-"); return MONTHS[Integer.parseInt(p[1]) - 1] + " " + Integer.parseInt(p[2]) + ", " + p[0]; } catch (RuntimeException e) { return d; } }

    /** One picture over the whole screen, as it looks on the phone itself. */
    private void drawPhoto() {
        Catalog.Entry e = onRow(); int n = e.pics.size(); float full = g.height(), foot = 34, h = full - foot, w = Math.min(W, h * 480 / 854); h = Math.min(h, w * 854 / 480); g.rect(0, 0, W, full, 0xFF000000); sideAt = glide(sideAt, pic * (W + 12));
        for (int i = 0; i < n; i++) { float x = i * (W + 12) - sideAt; if (Math.abs(x) > 1.5f * W) continue; String f = e.pics.get(i)[0]; if (!g.photo(f, x + (W - w) / 2, (full - foot - h) / 2, w, h, 0) && Math.abs(x) < W) { icon(e, x + W / 2 - 24, h / 2 - 40, 48); g.text("Getting the picture...", x + W / 2, h / 2 + 30, 13, T, WHITE, Gfx.CENTER); } }
        g.rect(0, full - foot, W, foot, BLACK); g.text(fit(e.pics.get(pic)[1], W - 50, 13.5f, B), W / 2, full - foot + 15.5f, 13.5f, B, WHITE, Gfx.CENTER); for (int i = 0; i < n; i++) g.dot(W / 2 + (i - (n - 1) / 2f) * 9, full - 9, i == pic ? 3 : 2, i == pic ? SUN : 0xFF8A857A);
        float ay = full - foot / 2; if (pic > 0) g.path(new float[]{15, ay - 6, 9, ay, 15, ay + 6}, 3, 2.2f, WHITE); if (pic < n - 1) g.path(new float[]{W - 15, ay - 6, W - 9, ay, W - 15, ay + 6}, 3, 2.2f, WHITE);
        taps.add(new float[]{0, 0, W, full, BACK}); taps.add(new float[]{0, 0, W / 3, full, LEFT}); taps.add(new float[]{W * 2 / 3, 0, W / 3, full, RIGHT});
    }

    private static final String[] SET = {"Look for updates", "Theme", "Soft key labels", "Beta apps", "Allow installing", "About"};
    private void drawSettings() {
        int[] w = settings(); row = Math.min(row, w.length - 1); float rh = 38, view = H - TOP; follow(row * rh, rh, view, w.length * rh); g.clip(0, TOP, W, view);
        for (int i = 0; i < w.length; i++) {
            boolean on = i == row; float y = TOP + i * rh - at, b = y + 24; line(y, rh, on); int k = w[i]; String v = k == S_OFTEN ? OFTEN[often] : k == S_THEME ? LOOKS[look] : k == S_BAR ? bar == 1 ? "Phone's" : "App's" : k == S_BETA ? betas ? "On" : "Off" : k == S_ALLOW ? host.mayInstall() ? "On" : "Off" : VERSION;
            if (on && k < S_ALLOW) v = "\u2039 " + v + " \u203a"; float z = 15; while (g.measure(SET[k], z, B) + g.measure(v, 13, T) + 8 > W - 20) z -= .5f; g.text(SET[k], 10, b, z, B, on ? WHITE : INK, Gfx.LEFT); g.text(v, W - 10, b, 13, T, on ? WHITE : SOFTER, Gfx.RIGHT); taps.add(new float[]{0, y, W, rh, i});
        }
        scrollbar(TOP, view, w.length * rh); g.unclip(); title("Settings", null);
    }
    private void drawDialog() {
        g.rect(0, 0, W, H, 0x99000000); Dialog d = dlg; float m = 8, w = W - 16, in = 12, lh = 18, bh = 32; List<String> ls = wrap(g, d.body, w - 2 * in, 14, T); int most = Math.max(2, (int) ((H - 104) / lh)), n = Math.min(most, ls.size());
        d.most = Math.max(0, (ls.size() - n) * lh); d.scroll = Math.min(d.scroll, d.most); float h = 42 + n * lh + 50, y = (H - h) / 2, z = 17; while (g.measure(d.title, z, WIDE) > w - 2 * in && z > 12) z -= .5f;
        g.round(m, y, w, h, 14, PAGE); g.text(fit(d.title, w - 2 * in, z, WIDE), m + in, y + 24, z, WIDE, INK, Gfx.LEFT); g.clip(m, y + 33, w, n * lh + 4); for (int i = 0; i < ls.size(); i++) g.text(ls.get(i), m + in, y + 49 + i * lh - d.scroll, 14, T, INK, Gfx.LEFT); g.unclip();
        int q = d.buttons.length; float bw = (w - 2 * in - 6 * (q - 1)) / q;
        for (int i = 0; i < q; i++) { float x = m + in + i * (bw + 6), by = y + h - bh - 10; boolean on = d.sel == i; if (on) button(x, by, bw, bh, d.buttons[i], true, SEL, WHITE); else { g.outline(x + 1, by + 1, bw - 2, bh - 2, 8, 1.6f, INK); g.text(d.buttons[i], x + bw / 2, by + bh / 2 + 5, 14, B, INK, Gfx.CENTER); } taps.add(new float[]{x, by, bw, bh, i}); }
    }
    static List<String> wrap(Gfx g, String t, float w, float size, int f) {
        List<String> out = new ArrayList<String>();
        for (String para : t.split("\n", -1)) {
            String line = "";
            for (String word : para.split(" ")) {
                while (g.measure(word, size, f) > w && word.length() > 2) { if (!line.isEmpty()) { out.add(line); line = ""; } int c = word.length(); while (c > 1 && g.measure(word.substring(0, c), size, f) > w) c--; out.add(word.substring(0, c)); word = word.substring(c); }
                String next = line.isEmpty() ? word : line + " " + word; if (g.measure(next, size, f) > w && !line.isEmpty()) { out.add(line); line = word; } else line = next;
            }
            out.add(line);
        }
        return out;
    }
}
