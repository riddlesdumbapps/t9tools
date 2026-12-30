package com.t9tools.launchpad;

import android.content.Intent;
import android.net.Uri;
import android.provider.ContactsContract;
import android.telephony.PhoneNumberUtils;
import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Opens as soon as a number is typed on the home screen. The number is on top and people who match it, by name
 * or by number, are listed below. OK and the Call key call whichever is highlighted, so the softkeys are free
 * for everything else.
 */
final class DialScreen extends Screen {
    private String number;
    private List<Contacts.Person> people = new ArrayList<>();
    /** The contact list; its selection is -1 while the typed number is the one highlighted. */
    private final ListScreen list;

    DialScreen(HomeActivity a, String first) {
        super(a);
        number = first;
        list = new ListScreen(a, "", l -> {
            if (!a.contacts.allowed()) {
                l.add("Show matching contacts", () -> a.askContacts()).icon(R.drawable.ic_person).sub("Finds people as you type");
                return;
            }
            for (Contacts.Person p : people) l.add(p.name, null).icon(p.starred ? R.drawable.ic_star : R.drawable.ic_person).sub(p.kind + "  " + p.number);
        });
        list.sel = -1;
        a.contacts.load();
    }

    @Override void refresh() {
        a.contacts.load();
        people = a.contacts.allowed() ? a.contacts.find(number) : new ArrayList<>();
        int keep = list.sel;
        list.refresh();
        list.sel = Math.min(keep, list.rows.size() - 1);
    }
    private void type(String s) { number = s; list.sel = -1; refresh(); }

    private Contacts.Person person() { return list.sel >= 0 && list.sel < people.size() ? people.get(list.sel) : null; }
    private boolean onNumber() { return list.sel < 0; }
    private String target() { Contacts.Person p = person(); return p == null ? number : p.number; }
    /** Who the softkeys are about: the highlighted person, or the owner of the typed number. */
    private Contacts.Person known() { return onNumber() ? a.contacts.owner(number) : person(); }

    @Override void draw(Ui ui, float top, float bottom) {
        Theme t = ui.t;
        String shown = pretty();
        float size = 34, max = ui.w - ui.px(20), h = ui.px(56), y = (t.pc ? ui.title("Phone", a.time(), top, bottom) : top) + ui.px(3);
        if (t.pc) bottom -= ui.px(2);
        while (size > 20 && ui.width(shown, size, false) > max) size -= 2;
        while (shown.length() > 1 && ui.width(shown, size, false) > max) shown = shown.substring(1);   // keep the end in view
        if (onNumber()) ui.highlight(ui.px(3), y, ui.w - ui.px(6), h);
        ui.middle(shown, ui.w / 2f, y + h / 2, size, onNumber() ? t.on : t.fg, false, Ui.C, 0);
        y += h + ui.px(3);
        if (t.m == null) ui.box(0, y, ui.w, ui.px(1), t.pc ? OldPc.LINK : t.fg);
        y += ui.px(3);
        float hint = ui.lineH(11) + ui.px(4);
        bottom -= hint;
        String s = !onNumber() && person() == null ? "OK to allow" : person() != null ? "OK or Call key: call " + person().name
            : list.rows.isEmpty() ? "OK or Call key to call" : "OK to call.  Down for contacts";
        ui.hint(s, bottom, hint);
        if (list.rows.isEmpty()) ui.text("No matching contacts", ui.w / 2f, y + ui.px(16), 13, t.dim, false, Ui.C, ui.w);
        else list.drawRows(ui, y, bottom);
    }
    /** Grouped the way numbers are written here, once it is long enough to tell. */
    private String pretty() {
        String s = PhoneNumberUtils.formatNumber(number, a.country());
        return s == null || number.indexOf('*') >= 0 || number.indexOf('#') >= 0 ? number : s;
    }

    @Override boolean holds(int code) { return code == KeyEvent.KEYCODE_0 || code == KeyEvent.KEYCODE_BACK; }
    @Override void held(int code) { if (code == KeyEvent.KEYCODE_0) type(number + "+"); else a.pop(); }
    @Override boolean key(int code) {
        int k = pad(code);
        if (k >= 0) { type(number + padName(k)); return true; }
        switch (code) {
            case KeyEvent.KEYCODE_BACK:
                if (number.length() <= 1) a.pop(); else type(number.substring(0, number.length() - 1));
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (list.sel < list.rows.size() - 1) list.sel++; return true;
            case KeyEvent.KEYCODE_DPAD_UP: if (list.sel >= 0) list.sel--; return true;
            case KeyEvent.KEYCODE_CALL: case KeyEvent.KEYCODE_DPAD_CENTER:
                if (!onNumber() && person() == null) {
                    if (code == KeyEvent.KEYCODE_DPAD_CENTER) { list.current().ok.run(); return true; }
                    list.sel = -1;                 // the Call key always calls
                }
                String to = target();
                a.pop();
                a.actions.call(to);
                return true;
        }
        return Grid.isArrow(code);
    }

    @Override String softLabel(int slot) {
        if (slot == SoftKeys.LEFT) return "Text";
        return slot == SoftKeys.RIGHT ? "More" : known() == null ? "Save" : "View";
    }
    @Override void soft(int slot) {
        if (slot == SoftKeys.RIGHT) { a.push(more()); return; }
        Contacts.Person p = known();
        String to = target();
        if (slot == SoftKeys.LEFT) { a.pop(); a.actions.run(new Slot(Slot.SMS, to, "")); }
        else if (p != null) view(p);
        else save(Intent.ACTION_INSERT);
    }
    private void view(Contacts.Person p) { a.actions.start(new Intent(Intent.ACTION_VIEW).setDataAndType(p.uri, ContactsContract.Contacts.CONTENT_ITEM_TYPE)); }
    /** Opens the phone's own contact editor with the number filled in. The number stays here until that is done. */
    private void save(String action) {
        Intent i = new Intent(action).putExtra(ContactsContract.Intents.Insert.PHONE, number);
        if (action.equals(Intent.ACTION_INSERT)) i.setType(ContactsContract.RawContacts.CONTENT_TYPE);
        else i.setType(ContactsContract.Contacts.CONTENT_ITEM_TYPE);
        a.actions.start(i);
    }

    private Screen more() {
        Contacts.Person p = known();
        String to = target(), who = p == null ? to : p.name;
        boolean typed = onNumber();
        Slot call = new Slot(Slot.CALL, to, p == null ? "" : p.name);
        return new ListScreen(a, who, l -> {
            if (p == null) {
                l.add("New contact", () -> { a.pop(); save(Intent.ACTION_INSERT); }).icon(R.drawable.ic_add);
                l.add("Add to a contact", () -> { a.pop(); save(Intent.ACTION_INSERT_OR_EDIT); }).icon(R.drawable.ic_person).sub("Someone you already have");
            } else l.add("View contact", () -> { a.pop(); view(p); }).icon(R.drawable.ic_person);
            if (!typed) l.add("Edit number before calling", () -> { a.pop(); type(to.replaceAll("[^0-9+*#]", "")); }).icon(R.drawable.ic_edit);
            l.add("Call by holding a key", () -> a.push(SettingsScreens.keyPicker(a, k -> {
                a.store.key(k, call); a.toast("Hold " + padName(k) + " to call " + who); a.popTo(this); }))).icon(R.drawable.ic_dialpad);
            l.add("Put on home screen", () -> a.push(SettingsScreens.tilePicker(a, call, () -> a.popTo(this)))).icon(R.drawable.ic_home);
            l.add("Call history", () -> { a.home(); a.actions.run(Slot.action("calllog")); }).icon(R.drawable.ic_history);
            l.add("Open phone app", () -> { a.pop(); a.actions.start(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", to, null))); }).icon(R.drawable.ic_phone);
        });
    }
    @Override String spoken() { Contacts.Person p = person(); return p != null ? p.name + ". " + p.kind : onNumber() ? number : list.spoken(); }
}
