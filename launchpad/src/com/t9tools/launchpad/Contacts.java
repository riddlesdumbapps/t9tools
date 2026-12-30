package com.t9tools.launchpad;

import android.Manifest;
import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The phone's contacts, kept in memory so that they can be filtered on every key press. Nothing leaves the phone. */
final class Contacts {
    static final class Person {
        final String name, number, kind, plain, digits;
        final boolean starred;
        final Uri uri;
        private int rank;
        Person(String name, String number, String kind, boolean starred, Uri uri) {
            this.name = name; this.number = number; this.kind = kind; this.starred = starred; this.uri = uri;
            plain = T9.plain(name);
            digits = digits(number);
        }
    }

    private final Context c;
    private final Runnable changed;
    private final Handler main = new Handler(Looper.getMainLooper());
    private List<Person> all = Collections.emptyList();
    private boolean loaded, watching;
    private final ContentObserver observer = new ContentObserver(main) {
        @Override public void onChange(boolean self) { loaded = false; }
    };

    /** @param changed called when a load has finished */
    Contacts(Context c, Runnable changed) { this.c = c; this.changed = changed; }

    boolean allowed() { return Actions.granted(c, Manifest.permission.READ_CONTACTS); }

    /** Reads contacts in the background if that is allowed and they are new or have changed. */
    void load() {
        if (loaded || !allowed()) return;
        loaded = true;
        if (!watching) { c.getContentResolver().registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, observer); watching = true; }
        new Thread(() -> {
            List<Person> l = read();
            main.post(() -> {
                if (l == null) { loaded = false; return; }     // tried again when a number is next typed, not over and over
                all = l;
                changed.run();
            });
        }, "contacts").start();
    }
    void release() { if (watching) c.getContentResolver().unregisterContentObserver(observer); watching = false; }

    /** Null if the phone would not say. */
    private List<Person> read() {
        List<Person> out = new ArrayList<>();
        String[] cols = { Phone.DISPLAY_NAME, Phone.NUMBER, Phone.TYPE, Phone.LABEL, Phone.STARRED, Phone.CONTACT_ID, Phone.LOOKUP_KEY };
        Set<String> seen = new HashSet<>();        // the same number often comes from several accounts
        try (Cursor q = c.getContentResolver().query(Phone.CONTENT_URI, cols, null, null, Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC")) {
            while (q != null && q.moveToNext()) {
                String name = q.getString(0), number = q.getString(1);
                if (number == null || number.trim().isEmpty()) continue;
                if (name == null) name = number;
                if (!seen.add(name + "/" + national(digits(number)))) continue;
                String kind = Phone.getTypeLabel(c.getResources(), q.getInt(2), q.getString(3)).toString();
                out.add(new Person(name, number.trim(), kind, q.getInt(4) != 0, ContactsContract.Contacts.getLookupUri(q.getLong(5), q.getString(6))));
            }
        } catch (RuntimeException e) { return null; }
        return out;
    }

    List<Person> find(String typed) { return find(all, typed); }
    /** People whose name matches the keys as letters, then people whose number contains them as digits. */
    static List<Person> find(List<Person> all, String typed) {
        String d = digits(typed), n = national(d);
        boolean letters = d.length() == typed.length();     // + * # can only be part of a number
        List<Person> out = new ArrayList<>();
        if (d.isEmpty()) return out;
        for (Person p : all) {
            int name = letters ? T9.scorePlain(p.plain, d) : 0;
            String num = national(p.digits);
            int number = p.digits.startsWith(d) || !n.isEmpty() && num.startsWith(n) ? 2 : d.length() >= 3 && p.digits.contains(d) ? 1 : 0;
            p.rank = name > 0 ? name * 4 + (p.starred ? 1 : 0) : number * 2 + (number > 0 && p.starred ? 1 : 0);
            if (p.rank > 0) out.add(p);
        }
        out.sort((x, y) -> y.rank - x.rank);       // stable, so equal ones stay A to Z
        return out.size() > 40 ? new ArrayList<>(out.subList(0, 40)) : out;
    }
    /** The person this whole number belongs to, or null. */
    Person owner(String typed) {
        String n = national(digits(typed));
        if (n.length() < 3) return null;
        for (Person p : all) if (national(p.digits).equals(n)) return p;
        return null;
    }

    static String digits(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) { int v = Character.digit(s.charAt(i), 10); if (v >= 0) b.append(v); }
        return b.toString();
    }
    /** Without the North American 1 in front, so 1 604... and 604... are the same number. */
    private static String national(String d) { return d.length() > 1 && d.charAt(0) == '1' ? d.substring(1) : d; }
}
