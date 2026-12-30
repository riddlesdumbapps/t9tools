package com.t9tools.launchpad;

import android.app.Notification;
import android.app.RemoteInput;
import android.service.notification.StatusBarNotification;
import android.text.format.DateUtils;
import android.view.KeyEvent;

/** The notifications menu. */
final class NotesScreen extends ListScreen {
    NotesScreen(HomeActivity a) { super(a, "Notifications", null); okLabel = "Open"; live = notes = true; }

    /** Lines of a message shown before it has to be expanded. A full-length text message fits. */
    private static final int LINES = 10;
    private java.util.Set<String> expanded;        // made late: the page is first filled before its fields are set
    private java.util.Set<String> expanded() { return expanded == null ? expanded = new java.util.HashSet<>() : expanded; }

    @Override void fill() {
        if (!NoteService.allowed(a)) {
            title = "Notifications"; hint = "";
            empty = "";
            intro = "Launchpad needs notification access to show and manage notifications.";
            add("Turn on access", a::askNotificationAccess).icon(R.drawable.ic_notifications);
            return;
        }
        intro = "";
        empty = NoteService.live == null ? "Connecting to notifications..." : "No notifications";
        int news = a.news().size();
        for (StatusBarNotification n : a.notes()) if (!a.quiet(n)) full(n);
        if (news < a.notes().size()) header("Silent");
        for (StatusBarNotification n : a.notes()) if (a.quiet(n)) {
            if (expanded().contains(n.getKey())) { full(n); continue; }
            String app = NoteService.app(a, n), title = NoteService.title(a, n);       // one line, to leave the room to the others
            add(title.equals(app) ? app : app + ": " + title, () -> open(n)).tag(n.getKey()).icon(NoteService.icon(a, n));
        }
        title = news == 0 ? "Notifications" : "Notifications (" + news + ")";
        hints();
    }
    private void full(StatusBarNotification n) {
        String app = NoteService.app(a, n), title = NoteService.title(a, n);
        long when = n.getNotification().when > 0 ? n.getNotification().when : n.getPostTime();
        Row r = add(title, () -> open(n)).tag(n.getKey()).icon(NoteService.icon(a, n)).value(ago(when))
            .sub(title.equals(app) ? "" : app).body(NoteService.parts(n), expanded().contains(n.getKey()) ? 0 : LINES);
        r.strong = true;
    }
    /** The bottom line says what the arrows do for this message. */
    private void hints() {
        Row r = current();
        hint = rows.isEmpty() || r == null || r.tag == null ? "" : r.body == null || r.cut ? "Right: read all    * Clear    # Clear all" : expanded().contains(r.tag) ? "Left: fold up    * Clear    # Clear all" : "* Clear     # Clear all";
    }
    @Override void draw(Ui ui, float top, float bottom) {
        super.draw(ui, top, bottom);
        String was = hint;
        hints();                                   // whether a message is cut short is only known once it has been laid out
        if (!hint.equals(was)) a.redrawIn(0);
    }
    static String ago(long when) {
        long m = (System.currentTimeMillis() - when) / DateUtils.MINUTE_IN_MILLIS;
        return m < 1 ? "now" : m < 60 ? m + "m" : m < 1440 ? m / 60 + "h" : m / 1440 + "d";
    }
    private StatusBarNotification selected() {
        return current() == null || current().tag == null ? null : a.note((String) current().tag);
    }
    private void open(StatusBarNotification n) {
        if (!NoteService.open(a, n)) a.push(details(n.getKey()));   // nothing to open: show it here
    }

    @Override boolean key(int code) {
        StatusBarNotification n = selected();
        if (n != null) switch (code) {
            case KeyEvent.KEYCODE_STAR: clear(n); return true;
            case KeyEvent.KEYCODE_POUND: NoteService.dismissAll(); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: if (expanded().remove(n.getKey())) { rewind(); a.refreshAll(); } return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (current().cut || current().body == null) { expanded().add(n.getKey()); a.refreshAll(); return true; }
                a.push(details(n.getKey())); return true;
        }
        return super.key(code);
    }
    private boolean clear(StatusBarNotification n) {
        if (!n.isClearable()) { a.toast(NoteService.app(a, n) + " is still using this one"); return false; }
        NoteService.dismiss(n);
        return true;
    }
    @Override boolean holds(int code) { return code == KeyEvent.KEYCODE_DPAD_CENTER; }
    @Override void held(int code) { soft(SoftKeys.LEFT); }
    @Override String softLabel(int slot) { return slot == SoftKeys.LEFT ? (selected() == null ? "" : "Options") : slot == SoftKeys.RIGHT ? (clearable() ? "Clear all" : "") : super.softLabel(slot); }
    private boolean clearable() { for (StatusBarNotification n : a.notes()) if (n.isClearable()) return true; return false; }
    @Override void soft(int slot) {
        StatusBarNotification n = selected();
        if (slot == SoftKeys.RIGHT) {              // asks first, unlike #: it is easily pressed by habit
            if (clearable()) a.confirm("Clear all?", "Every notification that can be cleared goes away.", "Clear all", () -> { NoteService.dismissAll(); a.popTo(this); });
        } else if (slot != SoftKeys.LEFT) super.soft(slot); else if (n != null) a.push(details(n.getKey()));
    }

    /** The whole text, the app's own buttons, and everything Android lets us do with it. */
    private Screen details(String key) {
        ListScreen s = new ListScreen(a, "", l -> {
            StatusBarNotification n = a.note(key);
            if (n == null) { l.title = "Notification"; l.intro = ""; l.empty = "This notification is gone."; return; }
            String app = NoteService.app(a, n), title = NoteService.title(a, n), text = NoteService.fullText(n);
            l.title = app;
            boolean tall = text.length() > 200 || text.split("\n").length > 6;      // then it is a row of its own, to scroll through
            l.intro = tall ? "" : title.equals(app) ? text : text.isEmpty() ? title : title + "\n" + text;
            if (tall) l.add(title, () -> { a.popTo(this); open(n); }).tag("message").body(NoteService.parts(n), 0);
            if (n.getNotification().contentIntent != null) l.add("Open", () -> { a.popTo(this); open(n); }).icon(R.drawable.ic_open_in_new);
            for (Notification.Action x : NoteService.actions(n)) {
                RemoteInput in = NoteService.input(x);
                String name = x.title.toString();
                if (in == null) l.add(name, () -> { if (!NoteService.send(a, x.actionIntent, null)) a.toast("That didn't work"); a.popTo(this); }).icon(R.drawable.ic_chevron_right);
                else l.add(name, () -> a.ask(in.getLabel() == null ? name : in.getLabel().toString(), "", false, msg -> {
                    a.toast(NoteService.reply(a, x, msg) ? "Sent" : "Couldn't send that");
                    a.popTo(this);
                })).icon(R.drawable.ic_reply);
            }
            if (n.isClearable()) l.add("Clear", () -> { NoteService.dismiss(n); a.popTo(this); }).icon(R.drawable.ic_clear);
            l.add("Snooze", () -> a.push(snooze(n))).icon(R.drawable.ic_snooze);
            l.add("Clear all", () -> { NoteService.dismissAll(); a.popTo(this); }).icon(R.drawable.ic_clear_all);
            l.add("Notification settings", () -> a.notificationSettings(n)).icon(R.drawable.ic_settings).sub("Mute or change " + app);
        });
        s.empty = "This notification is gone.";
        s.notes = true;
        return s;
    }
    private Screen snooze(StatusBarNotification n) {
        return new ListScreen(a, "Snooze for", l -> {
            int[] min = { 15, 60, 180, 480, 1440 };
            String[] name = { "15 minutes", "1 hour", "3 hours", "8 hours", "1 day" };
            for (int i = 0; i < min.length; i++) {
                long ms = min[i] * DateUtils.MINUTE_IN_MILLIS;
                String label = name[i];
                l.add(label, () -> { NoteService.snooze(n, ms); a.toast("Back in " + label); a.popTo(this); }).icon(R.drawable.ic_snooze);
            }
        });
    }
}
