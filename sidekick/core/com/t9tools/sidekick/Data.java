package com.t9tools.sidekick;

import java.util.*;

/** Settings and past questions. The keys are not in here; the phone keeps those locked away separately. */
final class Data {
    static final int MOST = 200;
    /** One question and its answer. a is empty while it has none; error says why. */
    static final class Turn { String q = "", a = "", note = "", error = ""; final List<String[]> from = new ArrayList<String[]>(); }      // from: {title, address}
    static final class Chat { int at; final List<Turn> turns = new ArrayList<Turn>(); Turn last() { return turns.get(turns.size() - 1); } }
    final List<Chat> chats = new ArrayList<Chat>();      // newest first
    String town = "", model = "";
    int size = 1, soft = 0, bar = 0, color = 1, voice = 0;      // voice: 0 whichever suits, 1 the phone's own, 2 Gemini
    int noise = 0;      // how much background sound to ignore when listening, 0 to 2
    String reader = "";      // what reads answers out: empty for Sidekick's usual voice, one of App.OWN, PHONE, or an app's package
    static final String PHONE = "phone";
    String ears = "";      // which voice app, when voice is 1
    int aloud = 1;      // reads answers out: 0 never, 1 when asked by voice, 2 always
    boolean auto = false, bell = true;      // starts listening when the app is opened
    final int[] keys = {0, 0, 0}; boolean dark = false, tour = false, asked = false;

    private static String b(boolean v) { return v ? "true" : "false"; }
    String save() {
        StringBuilder o = new StringBuilder("{\"town\":").append(Json.q(town)).append(",\"model\":").append(Json.q(model)).append(",\"size\":").append(size).append(",\"color\":").append(color).append(",\"voice\":").append(voice).append(",\"bell\":").append(b(bell)).append(",\"aloud\":").append(aloud).append(",\"noise\":").append(noise).append(",\"reader\":").append(Json.q(reader)).append(",\"ears\":").append(Json.q(ears)).append(",\"auto\":").append(b(auto)).append(",\"soft\":").append(soft).append(",\"bar\":").append(bar)
            .append(",\"keys\":[").append(keys[0]).append(',').append(keys[1]).append(',').append(keys[2]).append("],\"dark\":").append(b(dark)).append(",\"tour\":").append(b(tour)).append(",\"asked\":").append(b(asked)).append(",\"chats\":[");
        for (int i = 0; i < chats.size(); i++) {
            Chat c = chats.get(i); o.append(i > 0 ? "," : "").append("\n{\"at\":").append(c.at).append(",\"turns\":[");
            for (int j = 0; j < c.turns.size(); j++) {
                Turn t = c.turns.get(j); o.append(j > 0 ? "," : "").append("{\"q\":").append(Json.q(t.q)).append(",\"a\":").append(Json.q(t.a)).append(",\"note\":").append(Json.q(t.note)).append(",\"error\":").append(Json.q(t.error)).append(",\"from\":[");
                for (int k = 0; k < t.from.size(); k++) o.append(k > 0 ? "," : "").append('[').append(Json.q(t.from.get(k)[0])).append(',').append(Json.q(t.from.get(k)[1])).append(']'); o.append("]}");
            }
            o.append("]}");
        }
        return o.append("]}").toString();
    }
    static Data load(String raw) {
        Data d = new Data(); Object o = Json.parse(raw); if (o == null) return d;
        d.town = Json.str(o, "town"); d.model = Json.str(o, "model"); d.size = Math.max(0, Math.min(2, Json.num(o, 1, "size"))); d.soft = Json.num(o, 0, "soft"); d.color = Math.max(0, Math.min(Skin.NAMES.length - 1, Json.num(o, 1, "color"))); d.voice = Math.max(0, Math.min(2, Json.num(o, 0, "voice"))); d.bell = !Boolean.FALSE.equals(Json.at(o, "bell")); d.aloud = Math.max(0, Math.min(2, Json.num(o, 1, "aloud"))); d.ears = Json.str(o, "ears"); d.reader = Json.str(o, "reader"); d.noise = Math.max(0, Math.min(2, Json.num(o, 0, "noise"))); d.auto = Boolean.TRUE.equals(Json.at(o, "auto")); d.bar = Json.num(o, 0, "bar"); for (int i = 0; i < 3; i++) d.keys[i] = Json.num(o, 0, "keys", i);
        d.dark = Boolean.TRUE.equals(Json.at(o, "dark")); d.tour = Boolean.TRUE.equals(Json.at(o, "tour")); d.asked = Boolean.TRUE.equals(Json.at(o, "asked"));
        for (Object c : Json.list(o, "chats")) {
            Chat x = new Chat(); x.at = Json.num(c, 0, "at");
            for (Object t : Json.list(c, "turns")) { Turn y = new Turn(); y.q = Json.str(t, "q"); y.a = Json.str(t, "a"); y.note = Json.str(t, "note"); y.error = Json.str(t, "error"); for (Object f : Json.list(t, "from")) y.from.add(new String[]{Json.str(f, 0), Json.str(f, 1)});
                if (y.a.isEmpty() && y.error.isEmpty()) y.error = "This one was interrupted."; if (!y.q.isEmpty()) x.turns.add(y); }
            if (!x.turns.isEmpty()) d.chats.add(x);
        }
        return d;
    }
    void top(Chat c) { chats.remove(c); chats.add(0, c); while (chats.size() > MOST) chats.remove(chats.size() - 1); }
}
