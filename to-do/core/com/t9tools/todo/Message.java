package com.t9tools.todo;

import java.util.*;

/**
 * Lists as text messages, both ways. A text can't hold a tick box, so each thing gets a number. Only plain characters are used: symbols such as an empty box look wrong on some
 * phones and cut a text from 160 characters to 70. It is "8." and not "8)" because phones turn "8)" into a smiley.
 */
final class Message {
    /** Written the way a person would say it. */
    static final String HELLO = "Here is my list titled ";
    static final String ASK_ONE = "Let me know when this gets taken care of", ASK_MANY = "Let me know when any of these items are completed";

    static String build(Store.TodoList l, boolean replyLine, boolean showDone) {
        StringBuilder b = new StringBuilder(HELLO).append(l.name).append("\n\n"), d = new StringBuilder();
        int n = 0;
        for (Store.Item i : l.items) {
            if (!i.done) b.append(++n).append(". ").append(i.text).append('\n');
            else d.append(d.length() == 0 ? "" : ", ").append(i.text);
        }
        if (showDone && d.length() > 0) b.append(n > 0 ? "\n" : "").append("Already done: ").append(d).append('\n');
        if (replyLine && n > 0) b.append('\n').append(n == 1 ? ASK_ONE : ASK_MANY);
        return plain(b.toString().trim());
    }
    static String plain(String s) {
        return s.replace('\u2018', '\'').replace('\u2019', '\'').replace('\u201c', '"').replace('\u201d', '"')
                .replace('\u2013', '-').replace('\u2014', '-').replace("\u2026", "...").replace('\u00a0', ' ');
    }
    private static final String GSM = "@\u00a3$\u00a5\u00e8\u00e9\u00f9\u00ec\u00f2\u00c7\n\u00d8\u00f8\r\u00c5\u00e5\u0394_\u03a6\u0393\u039b\u03a9\u03a0\u03a8\u03a3\u0398\u039e\u00c6\u00e6\u00df\u00c9 !\"#\u00a4%&'()*+,-./0123456789:;<=>?\u00a1ABCDEFGHIJKLMNOPQRSTUVWXYZ\u00c4\u00d6\u00d1\u00dc\u00a7\u00bfabcdefghijklmnopqrstuvwxyz\u00e4\u00f6\u00f1\u00fc\u00e0";
    /** How many texts the phone company will count. */
    static int parts(String s) {
        int n = 0;
        for (char c : s.toCharArray()) {
            if (GSM.indexOf(c) >= 0) n++;
            else if ("^{}\\[~]|\u20ac".indexOf(c) >= 0) n += 2;
            else return s.length() <= 70 ? 1 : (s.length() + 66) / 67;
        }
        return n <= 160 ? 1 : (n + 152) / 153;
    }

    /** A list someone else wrote: one of ours, bullets, one per line, or "milk, eggs, bread". */
    static Store.TodoList parse(String s) {
        Store.TodoList l = new Store.TodoList("");
        List<String> lines = new ArrayList<String>();
        for (String x : s.split("\r\n|\n|\r")) if (!x.trim().isEmpty()) lines.add(x.trim());
        String mark = "^\\s*(\\d{1,3}[.)]\\s+|[-*\\u2022\\u25aa\\u25cf]\\s+|\\[[ xX]?\\]\\s*|[\\u2610\\u2611\\u2705\\u25a1]\\ufe0f?\\s*)";
        int marked = 0; for (String x : lines) if (!x.replaceFirst(mark, "").equals(x)) marked++;
        if (lines.size() == 1 && marked == 0) { lines = new ArrayList<String>(Arrays.asList(lines.get(0).split("\\s*[,;]\\s*"))); }
        for (int i = 0; i < lines.size(); i++) {
            String x = lines.get(i), y = x.replaceFirst(mark, "");
            boolean m = !y.equals(x);
            if (!m && (x.equalsIgnoreCase(ASK_ONE) || x.equalsIgnoreCase(ASK_MANY) || x.matches("(?i)^reply (with a number|1) when it's done\\.?$") || x.toLowerCase(Locale.US).startsWith("already done:"))) continue;
            if (i == 0 && !m && lines.size() > 1 && (marked > 0 || x.endsWith(":"))) { if (x.toLowerCase(Locale.US).startsWith(HELLO.toLowerCase(Locale.US))) x = x.substring(HELLO.length()); l.name = Store.clean(x.replaceAll(":$", ""), 24); continue; }
            y = Store.cap(Store.clean(y, 120));
            if (!y.isEmpty() && l.find(y) == null) l.items.add(new Store.Item(y));
        }
        return l;
    }
}
