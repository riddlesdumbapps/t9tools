package com.t9tools.nutrition;

import java.util.*;

/** Just enough JSON: objects are Maps, lists are Lists, numbers are Doubles. */
final class Json {
    private final String s; private int i;
    private Json(String t) { s = t; }
    /** Null when it isn't valid. */
    static Object parse(String t) { if (t == null) return null; try { Json j = new Json(t); Object o = j.value(0); j.space(); return j.i == t.length() ? o : null; } catch (RuntimeException e) { return null; } }
    private void space() { while (i < s.length() && s.charAt(i) <= ' ') i++; }
    private Object value(int deep) {
        if (deep > 60) throw new IllegalStateException(); space(); char c = s.charAt(i);
        if (c == '{') {
            Map<String, Object> m = new LinkedHashMap<String, Object>(); i++; space(); if (s.charAt(i) == '}') { i++; return m; }
            while (true) { space(); String k = string(); space(); need(':'); m.put(k, value(deep + 1)); space(); if (s.charAt(i) == ',') { i++; continue; } need('}'); return m; }
        }
        if (c == '[') {
            List<Object> l = new ArrayList<Object>(); i++; space(); if (s.charAt(i) == ']') { i++; return l; }
            while (true) { l.add(value(deep + 1)); space(); if (s.charAt(i) == ',') { i++; continue; } need(']'); return l; }
        }
        if (c == '"') return string();
        if (s.startsWith("true", i)) { i += 4; return true; } if (s.startsWith("false", i)) { i += 5; return false; } if (s.startsWith("null", i)) { i += 4; return null; }
        int a = i; while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++; return Double.valueOf(s.substring(a, i));
    }
    private void need(char c) { if (s.charAt(i++) != c) throw new IllegalStateException(); }
    private String string() {
        need('"'); StringBuilder b = new StringBuilder();
        while (true) {
            char c = s.charAt(i++); if (c == '"') return b.toString(); if (c != '\\') { b.append(c); continue; }
            c = s.charAt(i++); switch (c) { case 'n': b.append('\n'); break; case 't': b.append('\t'); break; case 'r': b.append('\r'); break; case 'b': case 'f': b.append(' '); break; case 'u': b.append((char) Integer.parseInt(s.substring(i, i + 4), 16)); i += 4; break; default: b.append(c); }
        }
    }
    static String q(String t) {
        StringBuilder b = new StringBuilder("\""); for (char c : (t == null ? "" : t).toCharArray()) switch (c) { case '"': b.append("\\\""); break; case '\\': b.append("\\\\"); break; case '\n': b.append("\\n"); break; default: if (c < 32 || c == 0x2028 || c == 0x2029) b.append(String.format("\\u%04x", (int) c)); else b.append(c); }
        return b.append('"').toString();
    }
    /** Walks down: names for objects, numbers for lists. Null if any part is missing. */
    static Object at(Object o, Object... path) {
        for (Object p : path) { if (p instanceof String && o instanceof Map) o = ((Map<?, ?>) o).get(p); else if (p instanceof Integer && o instanceof List && ((List<?>) o).size() > (Integer) p) o = ((List<?>) o).get((Integer) p); else return null; } return o;
    }
    static String str(Object o, Object... path) { o = at(o, path); return o instanceof String ? (String) o : ""; }
    static int num(Object o, int def, Object... path) { o = at(o, path); return o instanceof Double ? (int) (double) (Double) o : def; }
    static List<?> list(Object o, Object... path) { o = at(o, path); return o instanceof List ? (List<?>) o : new ArrayList<Object>(); }
}
