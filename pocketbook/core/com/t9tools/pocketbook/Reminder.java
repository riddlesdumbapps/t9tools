package com.t9tools.pocketbook;

/** The words of the daily notification. No amounts, because it can show on the lock screen. */
final class Reminder {
    static final String[][] QUIET = {
        {"How did today go?", "If any money came or went, it only takes a moment to add it."},
        {"A minute for your Pocketbook?", "Nothing is down for today yet. A day without spending is good news too!"},
        {"Quick check-in", "Any receipts in your pocket? Now's a nice time to add them."},
        {"Got a minute?", "Tell me about today while it's still fresh. Rough numbers are fine."},
        {"How was your day?", "If you bought anything, add it and it's off your mind."},
        {"Nothing's too small", "Coffee, parking, a snack. Those are the ones people forget."},
        {"Before the day gets away", "Anything to write down? It's fine if there isn't."},
        {"You don't need to be perfect", "A rough guess beats a blank page. What did today look like?"},
        {"Just looking in", "Did anything come in or go out today?"},
        {"A small habit", "One minute now saves a lot of wondering later. Anything to add?"}};
    /** {title, text} */
    static String[] text(Data d, int today) {
        int n = d.on(today).size();
        return n == 0 ? QUIET[Dates.mod(today, QUIET.length)] : new String[]{"You've added " + (n == 1 ? "1 thing" : n + " things") + " today", "Nice work keeping track. Anything else to add?"};
    }
    static String clock(int m) { int h = m / 60; return (h + 11) % 12 + 1 + (m % 60 < 10 ? ":0" : ":") + m % 60 + (h < 12 ? " am" : " pm"); }
}
