package com.t9tools.weighin;
import java.util.*;
/** What the 2.0 review found, so that none of it comes back, and a long run of random keys and events on every screen. */
public class Vet { static int bad; static void ok(boolean b, String m) { if (!b) { bad++; System.out.println("FAIL " + m); } }
  static final int T = Dates.of(2026, 12, 25);
  static String demo() { return Sim.demo(T, 40, 200, -.1, 3, true) + "#offered,1\n#coach,off\n"; }
  static Sim make(String d) { Sim s = new Sim(480, 806); s.data = d; s.start(); s.app.s.offered = true; s.app.s.chat.met = true; s.app.resume(); s.app.dlg = null; return s; }
  static String at(Sim s, int d) { Double v = s.app.s.kg.get(d); return v == null ? "none" : s.app.s.fmt(v); }
  public static void main(String[] a) throws Exception { Sim.X320 = true; days(); start(); coach(); files(); same(); hammer(a.length > 1 ? Integer.parseInt(a[1]) : 60); System.out.println("vet failures: " + bad); }
  /** Midnight, and the morning after. */
  static void days() {
    Sim s = make(demo()); s.hour = 1439; s.keys("D U"); s.today++; s.hour = 1; s.keys("1964 OK"); if (s.app.dlg != null) s.keys("R OK"); ok(at(s, T + 1).equals("196.4") && at(s, T).equals("none"), "typed after midnight, saved on the old day: " + at(s, T));
    s = make(demo()); s.keys("19"); s.today++; s.hour = 480; s.app.resume(); s.keys("1964"); ok(s.app.typed.equals("196.4"), "digits left over from last night: " + s.app.typed);
    s = make(demo()); s.keys("250 OK"); ok(s.app.dlg != null && s.app.dlg.act == App.A_ODD, "asks"); s.today++; s.app.resume(); s.keys("R OK"); ok(at(s, T).equals("250.0") && at(s, T + 1).equals("none"), "a question left open overnight saves on the wrong day");
    s = make(demo()); s.keys("19"); s.today++; s.keys("6 4 OK"); ok(at(s, T).equals("196.4"), "typing that began before midnight keeps its day"); s.keys("1 9 5 0 OK"); ok(at(s, T + 1).equals("195.0"), "and the next one is today's");
    s = make(demo()); s.keys("L L"); s.today++; s.keys("D U"); ok(s.app.day == T - 2, "a day picked by hand stays");
    for (int i = 0; i < 3; i++) { s = make(demo()); s.keys("s" + (i + 1)); s.today++; s.app.resume(); s.keys("B"); ok(s.app.day == T + 1, "left on another screen overnight"); }
  }
  /** The start of the progress bar follows a first weigh-in that gets corrected. */
  static void start() {
    for (int how = 0; how < 3; how++) { Sim s = make("date,weight_lb\n#setup,1\n#goal_kg,80\n#offered,1\n#coach,off\n"); s.keys("812 OK"); ok(Math.abs(s.app.s.startKg / Store.LB - 812) < .01, "starts there");
      if (how == 0) s.keys("182 OK"); else if (how == 1) { s.keys("s1 s2 182 s2 B"); } else { s.keys("s1 s1 s3 B 182 OK"); } ok(at(s, T).equals("182.0"), "corrected " + at(s, T)); ok(Math.abs(s.app.s.startKg / Store.LB - 182) < .01, "corrected first weigh-in, but the start stays at " + Math.round(s.app.s.startKg / Store.LB) + ", progress " + Math.round(s.app.st.progress * 100) + "%"); }
    Sim s = make(demo()); double was = s.app.s.startKg; s.keys("1964 OK"); s.keys("1970 OK"); ok(s.app.s.startKg == was, "later ones leave it alone");
  }
  static void coach() {
    Sim s = make(demo().replace("coach,off", "coach,on")); Friend f = new Friend(); f.since = s.now() - 9000; f.sent = s.now() - 20; f.tried = 3; s.notes = f.pack(); s.start(); s.app.resume(); s.app.dlg = null; s.keys("1964 OK"); f = Friend.unpack(s.notes); ok(f.tried == 0 && f.reply == s.now(), "a weigh-in right after opening isn't counted as an answer: " + f.tried);
    s = make(demo().replace("coach,off", "coach,on")); s.app.s.chat.you = "Sam"; f = new Friend(); f.since = s.now() - 900; f.sent(s.now() - 5, 0, "Old message"); s.notes = f.pack(); s.keys("s3"); s.to(s.app.at(App.R_ERASE)); s.keys("OK R OK"); ok(s.app.s.kg.isEmpty() && s.app.screen == App.SETUP, "erased"); s.app.resume(); boolean old = false; for (Chat.Msg m : s.app.s.chat.log) old |= m.text.equals("Old message"); ok(!old && !s.notes.contains("Old message"), "a coach message comes back after erasing everything");
    s = make(demo()); s.app.screen = App.CHAT; s.app.s.chat.open(0); try { s.keys("D OK D"); } catch (RuntimeException e) { ok(false, "crash " + e); } ok(s.app.s.chat.row == 0, "Down with nothing to choose: row " + s.app.s.chat.row);
  }
  static void files() {
    Store q = Store.fromCsv("Time,Date,Weight (kg)\n07:30,2026-12-25,82.5\n07:31,2026-12-24,82.7\n", true); ok(q.kg.size() == 2, "a Time column before Date: " + q.kg.size());
    q = Store.fromCsv("Last updated,Date,Weight\n1,12/25/2026,182\n", true); ok(q.kg.size() == 1, "an Updated column before Date: " + q.kg.size());
    q = Store.fromCsv("Date,Weight,Bone mass (kg),Muscle (kg)\n2026-12-25,182,3.2,60\n", true); ok(q.kg.size() == 1 && Math.abs(q.kg.get(T) / Store.LB - 182) < .01, "muscle or bone read as weight: " + q.kg);
    q = Store.fromCsv("Weight,Updated\n182,12/25/2026\n", true); ok(q.kg.size() == 1, "only an Updated column");
    q = Store.fromCsv("Date Time,Weight\n2026-12-25 07:30:00,182\n2026-12-24T07:30:00,183\n", true); ok(q.kg.size() == 2, "date and time in one");
    q = Store.fromCsv("Timestamp,Weight\n2026-12-25 07:30:00,182\n", true); ok(q.kg.size() == 1, "timestamp");
    // the coach doesn't celebrate the same thing again after restoring the backup that's already here
    Sim s = make(demo()); s.app.s.memo.put("pct25", T); String b = s.app.s.toCsv(true); s.app.picked(b); s.keys("R OK OK"); ok(s.app.s.memo.containsKey("pct25"), "restoring the same goal forgets what was celebrated");
    // damaged files never crash
    Random r = new Random(5); String base = make(demo()).app.s.toCsv(false); try { for (int i = 0; i < 3000; i++) { StringBuilder x = new StringBuilder(base.substring(r.nextInt(base.length() / 2))); for (int j = r.nextInt(12); j >= 0; j--) { int p = r.nextInt(x.length()); if (r.nextBoolean()) x.setCharAt(p, (char) r.nextInt(130)); else x.delete(p, Math.min(x.length() - 1, p + r.nextInt(40))); } Store z = Store.fromCsv(x.toString(), true); if (i % 20 == 0) { String one = z.toCsv(false); ok(Store.fromCsv(one, true).toCsv(false).equals(one), "damaged file, same again"); new Stats(z, T); } } } catch (RuntimeException e) { bad++; System.out.println("FAIL damaged file " + e + " " + e.getStackTrace()[0]); }
  }
  /** The quick ways of writing numbers and reading dates give the same answers as the slow ones, and nothing is saved more often than needed. */
  static void same() {
    Random r = new Random(9); String[] f = {"", "%.1f", "%.2f", "", "%.4f"}; for (int i = 0; i < 400000; i++) { int p = new int[]{1, 2, 4}[i % 3]; double v = i % 5 == 0 ? r.nextInt(99999) / 100.0 : i % 5 == 1 ? (900 + r.nextInt(8000)) / 10.0 * Store.LB / (i % 2 + 1) : r.nextGaussian() * Math.pow(10, r.nextInt(7) - 2); String w = String.format(Locale.US, f[p], v), g = Store.fixed(v, p); if (!w.equals(g)) { ok(false, "number " + v + " " + w + " " + g); return; } }
    ok(Store.fixed(Double.NaN, 1).equals("NaN") && Store.fixed(1e15, 1).equals("1000000000000000.0") && Store.fixed(0, 1).equals("0.0"), "odd numbers");
    for (String d : new String[]{"2026-02-30", "2026-13-01", "2026-1-5", "x026-01-05", "2026-01-05 07:30", "2026-01-05"}) ok(Store.fromCsv("Date,Weight\n" + d + ",182\n", true).kg.size() == (d.startsWith("2026-1-5") || d.startsWith("2026-01-05") ? 1 : 0), "date " + d);
    Sim s = make(demo() + "#remind,1\n"); s.keys("s3"); s.to(s.app.at(App.R_TIME)); int n = s.saves, m = s.sets; for (int i = 0; i < 40; i++) s.keys("R"); ok(s.saves == n && s.sets == m, "holding Right on the time saves each step: " + (s.saves - n)); s.keys("D"); ok(s.saves == n + 1 && s.sets == m + 1 && Store.fromCsv(s.data, true).remindAt == (480 + 600) % 1440, "saved and set once"); s.keys("U R"); ok(s.app.pause() && Store.fromCsv(s.data, true).remindAt == 1095 && !s.app.pause(), "or when the app is left");
  }
  /** Keys, notifications, restores, days going by. Nothing may crash, lose the log or trap anyone. */
  static void hammer(int rounds) {
    String on = "#coach,on\n#remind,1\n#you,1\n"; String[] cfg = {null, demo() + on, demo(), "date,weight_lb\n#setup,1\n#goal_kg,80\n#height_cm,175\n#offered,1\n" + on};
    for (int q = 0; q < rounds; q++) { Random r = new Random(1000 + q); Sim.X320 = r.nextInt(3) > 0; Sim.FRESH = q % 5 == 0; Sim.BAR = r.nextBoolean(); Sim s = new Sim(q % 2 == 0 ? 480 : 240, q % 2 == 0 ? 806 : 296); s.data = cfg[q % 4]; s.start(); s.app.resume(); StringBuilder did = new StringBuilder();
      try { for (int i = 0; i < 2500; i++) { int k = r.nextInt(23); if (k > 17) k = 20 + (k - 18) % 3; if (r.nextInt(4) == 0) k = 14; if (did.length() > 300) did.delete(0, 100); did.append(k).append(' ');
          s.hour += r.nextInt(300) == 0 ? r.nextInt(9 * 1440) : r.nextInt(6); while (s.hour >= 1440) { s.hour -= 1440; s.today++; } boolean tour = s.app.guide.touring(); if (s.app.guide.mode == Guide.PRESS && r.nextInt(3) == 0) s.app.teachKey(230 + r.nextInt(5));
          s.app.key(k); s.exited = false; if (i % 6 == 0) s.draw(); if (s.picking) { s.picking = false; s.app.picked(r.nextBoolean() ? null : r.nextBoolean() ? "junk,\n#goal\n#soft,x" : Sim.demo(s.today, 20, 200, .1, i, r.nextBoolean())); }
          int e = r.nextInt(120); if (e == 0) s.app.resume(); else if (e == 1) s.app.weighNow(); else if (e == 2) s.app.remindBlocked(); else if (e == 3 && !tour) { s.app.resume(); s.app.fromCoach("Hello there " + i, s.now()); } else if (e == 4) s.start(); else if (e == 6) s.app.tap(r.nextInt(240), r.nextInt(400));
          else if (e == 5 && !tour && !s.app.guide.on() && s.data != null) { Store d = Store.fromCsv(s.data, true); Friend f = Friend.unpack(s.notes); Words.daily(d, f, s.now()); Words.followUp(d, f, s.now()); if (r.nextInt(6) == 0) f.leave(); s.notes = f.pack(); }
          if (i % 100 == 99 && s.app.s.setup) { s.exited = false; for (int b = 0; b < 60 && !s.exited; b++) s.app.key(App.BACK); ok(s.exited && !s.app.guide.on(), "stuck on " + s.app.screen); s.exited = false; if (s.data != null) { Store d = Store.fromCsv(s.data, true); ok(d.kg.size() == s.app.s.kg.size(), "saved " + d.kg.size() + " of " + s.app.s.kg.size()); if (s.data.contains("\r\n")) ok(d.toCsv(false).equals(s.data), "round trip in round " + q); } ok(s.app.st.n == s.app.s.kg.size() && s.app.st.today == s.app.today, "numbers up to date"); } }
      } catch (RuntimeException x) { bad++; System.out.println("FAIL crash in round " + q + " on screen " + s.app.screen + " after " + did + x); StackTraceElement[] st = x.getStackTrace(); for (int i = 0; i < Math.min(5, st.length); i++) System.out.println("   Exception at " + st[i]); }
      if (bad > 25) return; }
    Sim.FRESH = false; Sim.X320 = true; Sim.BAR = true;
  }
}
