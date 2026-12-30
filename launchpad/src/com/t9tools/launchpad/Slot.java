package com.t9tools.launchpad;

import java.util.Objects;

/** Something a tile, a number key or a softkey can hold. Stored as "type|arg|label". */
final class Slot {
    static final String APP = "app", ACTION = "act", CALL = "call", SMS = "sms", FOLDER = "folder";
    final String type, arg, label;

    Slot(String type, String arg, String label) {
        this.type = type; this.arg = arg; this.label = label == null ? "" : label.replace('|', ' ');
    }
    static Slot app(String component) { return new Slot(APP, component, ""); }
    static Slot action(String id) { return new Slot(ACTION, id, ""); }
    static Slot folder(String id) { return new Slot(FOLDER, id, ""); }

    static Slot parse(String s) {
        if (s == null || s.isEmpty()) return null;
        String[] p = s.split("\\|", 3);
        return p.length < 2 ? null : new Slot(p[0], p[1], p.length > 2 ? p[2] : "");
    }
    boolean is(String t) { return type.equals(t); }
    @Override public String toString() { return type + "|" + arg + "|" + label; }
    @Override public boolean equals(Object o) {
        return o instanceof Slot && ((Slot) o).type.equals(type) && ((Slot) o).arg.equals(arg);
    }
    @Override public int hashCode() { return Objects.hash(type, arg); }
}
