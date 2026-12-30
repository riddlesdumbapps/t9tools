package com.t9tools.todo;

import java.util.*;

/** All lists, plus how often each thing has been added (for suggestions). */
final class Store {
    static final class Item {
        String text; boolean done;
        long at, id;        // when to remind, as in When, or 0; and a number that is new for every reminder set
        Item(String t) { text = t; }
    }
    static final class TodoList {
        String name; boolean pinned;
        int used;   // goes up each time any list changes, so the highest is the most recent
        final List<Item> items = new ArrayList<Item>();
        TodoList(String n) { name = n; }
        int left() { int c = 0; for (Item i : items) if (!i.done) c++; return c; }
        /** Unfinished first, each group keeping its order. */
        void tidy() {
            List<Item> a = new ArrayList<Item>(), b = new ArrayList<Item>();
            for (Item i : items) (i.done ? b : a).add(i);
            items.clear(); items.addAll(a); items.addAll(b);
        }
        Item find(String t) { for (Item i : items) if (i.text.equalsIgnoreCase(t)) return i; return null; }
    }

    final List<TodoList> lists = new ArrayList<TodoList>();
    final TreeMap<String, Integer> used = new TreeMap<String, Integer>(String.CASE_INSENSITIVE_ORDER);
    int open = 0;
    boolean replyLine = true, showDone = false, tour = false;
    int look = 0, color = 0;        // the theme, as in LOOKS, and the Material You colour, as in You.COLORS
    int bar = 0;        // 0: the app shows the soft key labels, 1: the phone's own bar does
    int soft = 0; final int[] keys = {0, 0, 0};      // soft keys: 0 not asked yet, 1 has them, 2 has none; and the key codes the user taught

    static final String[] LOOKS = {"Minimal Light", "Minimal Dark", "Material You", "Material You Dark"};
    boolean dark() { return look % 2 == 1; }
    boolean you() { return look >= 2; }

    // ---- reminders
    void remind(Item i, long at) {
        lastId = Math.max(lastId, i.id); for (TodoList l : lists) for (Item x : l.items) lastId = Math.max(lastId, x.id);
        i.at = at; i.id = at == 0 ? 0 : ++lastId;
    }
    private long lastId;
    Item byId(long id) { if (id > 0) for (TodoList l : lists) for (Item i : l.items) if (i.id == id) return i; return null; }
    TodoList listOf(Item i) { for (TodoList l : lists) if (l.items.contains(i)) return l; return null; }
    /** Ticks or unticks. Something brought back doesn't bring back a reminder that has already been. */
    void tick(Item i, boolean done, long now) { i.done = done; if (!done && i.at > 0 && When.millis(i.at) <= now) remind(i, 0); }
    static final int LATER = 60;
    void later(Item i, long now) { remind(i, When.of(now + LATER * 60000L)); }

    void touch(TodoList l) { int m = 0; for (TodoList x : lists) m = Math.max(m, x.used); l.used = m + 1; }
    /** Pinned lists first, then the most recently changed. The open list stays open. */
    void sort() {
        if (lists.isEmpty()) return;
        TodoList now = lists.get(open);
        Collections.sort(lists, new Comparator<TodoList>() {
            @Override public int compare(TodoList a, TodoList b) { return a.pinned != b.pinned ? (a.pinned ? -1 : 1) : b.used - a.used; }
        });
        open = lists.indexOf(now);
    }

    static String clean(String t, int max) {
        t = t.replaceAll("[\\s\\u00a0]+", " ").trim();
        return t.length() > max ? t.substring(0, max).trim() : t;
    }
    static String cap(String t) { return t.isEmpty() ? t : Character.toUpperCase(t.charAt(0)) + t.substring(1); }

    /** Adds to a list. Something already ticked off comes back instead of being doubled. False if it was already waiting. */
    boolean add(TodoList l, String text) {
        text = cap(clean(text, 120));
        if (text.isEmpty()) return false;
        Integer u = used.get(text);
        Item old = l.find(text);
        if (old != null && !old.done) return false;
        used.put(text, u == null ? 1 : u + 1);
        if (old != null) l.items.remove(old);
        int at = 0; while (at < l.items.size() && !(l.items.get(at).done && l.items.subList(at, l.items.size()).size() == doneTail(l))) at++;
        l.items.add(at, new Item(text));
        return true;
    }
    /** How many ticked items sit at the very end; new things go just above them. */
    private static int doneTail(TodoList l) { int c = 0; for (int i = l.items.size() - 1; i >= 0 && l.items.get(i).done; i--) c++; return c; }

    String save() {
        StringBuilder b = new StringBuilder("todo\t1\n");
        b.append("S\topen\t").append(open).append("\nS\treply\t").append(replyLine ? 1 : 0).append("\nS\tdone\t").append(showDone ? 1 : 0).append("\nS\tdark\t").append(dark() ? 1 : 0).append("\nS\tlook\t").append(look).append("\nS\tcolor\t").append(color).append("\nS\tlastid\t").append(lastId).append("\nS\ttour\t").append(tour ? 1 : 0).append("\nS\tbar\t").append(bar).append("\nS\tsoft\t").append(soft).append("\nS\tkey0\t").append(keys[0]).append("\nS\tkey1\t").append(keys[1]).append("\nS\tkey2\t").append(keys[2]).append('\n');
        for (TodoList l : lists) {
            b.append("L\t").append(l.name).append('\t').append(l.pinned ? 1 : 0).append('\t').append(l.used).append('\n');
            for (Item i : l.items) {
                b.append("I\t").append(i.done ? 1 : 0).append("\t0\t").append(i.text).append('\n');
                if (i.at > 0) b.append("R\t").append(i.at).append('\t').append(i.id).append('\n');      // on a line of its own, which older versions skip
            }
        }
        for (Map.Entry<String, Integer> e : used.entrySet()) b.append("U\t").append(e.getValue()).append('\t').append(e.getKey()).append('\n');
        return b.toString();
    }
    static Store load(String s) {
        Store r = new Store();
        if (s == null) { r.lists.add(new TodoList("Groceries")); r.lists.add(new TodoList("Today")); r.look = 2; return r; }
        TodoList l = null; Item last = null; boolean look = false;
        for (String line : s.split("\n")) {
            String[] p = line.split("\t", 4);
            try {
                if (!p[0].equals("I") && !p[0].equals("R")) last = null;
                if (p[0].equals("L")) { r.lists.add(l = new TodoList(p[1])); if (p.length > 3) { l.pinned = p[2].equals("1"); l.used = Integer.parseInt(p[3]); } }
                else if (p[0].equals("I") && l != null) { last = null; Item i = new Item(p[3]); i.done = p[1].equals("1"); l.items.add(i); last = i; }
                else if (p[0].equals("R") && last != null) { long at = Long.parseLong(p[1]), id = Long.parseLong(p[2]); if (When.real(at) && id > 0) { last.at = at; last.id = id; } }
                else if (p[0].equals("S") && p[1].equals("lastid")) r.lastId = Long.parseLong(p[2]);
                else if (p[0].equals("U")) r.used.put(p[2], Integer.parseInt(p[1]));
                else if (p[0].equals("S")) { int v = Integer.parseInt(p[2]); if (p[1].equals("open")) r.open = v; else if (p[1].equals("reply")) r.replyLine = v == 1; else if (p[1].equals("done")) r.showDone = v == 1; else if (p[1].equals("dark")) { if (!look) r.look = v == 1 ? 1 : 0; } else if (p[1].equals("look")) { look = true; r.look = v >= 0 && v < LOOKS.length ? v : 0; } else if (p[1].equals("color")) r.color = v >= 0 && v < You.COLORS.length ? v : 0; else if (p[1].equals("tour")) r.tour = v == 1; else if (p[1].equals("soft")) r.soft = v; else if (p[1].equals("bar")) r.bar = v == 1 ? 1 : 0; else if (p[1].startsWith("key")) r.keys[p[1].charAt(3) - '0'] = v; }
            } catch (RuntimeException e) { /* skip a damaged line, keep the rest */ }
        }
        if (r.open < 0 || r.open >= r.lists.size()) r.open = 0;
        return r;
    }
}
