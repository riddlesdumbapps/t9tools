package com.t9tools.launchpad;

import java.text.Normalizer;

/** Keypad matching: "Messages" is found by 6, 63, 637... */
final class T9 {
    private static final String KEYS = "22233344455566677778889999";

    static char digit(char c) {
        c = Character.toLowerCase(c);
        if (c >= 'a' && c <= 'z') return KEYS.charAt(c - 'a');
        return c >= '0' && c <= '9' ? c : 0;
    }

    /** 0 = no match, higher is better: start of the name, then start of a later word. */
    static int score(String label, String digits) {
        return scorePlain(plain(label), digits);
    }
    /** Without accents. Worth keeping when the same label is matched again and again. */
    static String plain(String label) { return MARKS.matcher(Normalizer.normalize(label, Normalizer.Form.NFD)).replaceAll(""); }
    private static final java.util.regex.Pattern MARKS = java.util.regex.Pattern.compile("\\p{M}+");

    static int scorePlain(String s, String digits) {
        if (digits.isEmpty()) return 1;
        boolean wordStart = true;
        int word = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean letter = Character.isLetterOrDigit(c);
            boolean camel = i > 0 && Character.isUpperCase(c) && Character.isLowerCase(s.charAt(i - 1));
            if (letter && (wordStart || camel) && startsAt(s, i, digits)) return word == 0 ? 3 : 2;
            if (letter && (wordStart || camel)) word++;
            wordStart = !letter;
        }
        return 0;
    }

    private static boolean startsAt(String s, int i, String digits) {
        int d = 0;
        for (; i < s.length() && d < digits.length(); i++) {
            char c = digit(s.charAt(i));
            if (c == 0) continue;                  // skip spaces and punctuation
            if (c != digits.charAt(d++)) return false;
        }
        return d == digits.length();
    }
}
