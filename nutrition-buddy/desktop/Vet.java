package com.t9tools.nutrition;
import java.util.*;
/** What the 3.0 review found, so that none of it comes back, and a long run of random keys and events on every screen. */
public class Vet { static int bad; static void ok(boolean b, String m) { if (!b) { bad++; System.out.println("FAIL " + m); } }
  static final int D = Dates.of(2026, 12, 25), DAY = 1440; static final String HEAD = "date,time,meal,food,count,unit,grams,calories,protein_g,carbs_g,fat_g,fiber_g,sugar_g,sodium_mg,barcode,liquid\n";
  static final String SET = "#goal,1800,100,200,60\n#soft,1,0,0,0,\n#remind,asked\n#fastnote,off,on,3,on,360,1230,asked,0\n#ketonote,off,630,asked\n";
  static String row(int day, String t, String n, int kcal) { return Dates.iso(day) + "," + t + ",Lunch," + n + ",1,1 slice,30," + kcal + ",3,14,1,1,1,100,,\n"; }
  static Sim make(String d) { Sim s = new Sim(480, 806, d); s.app.s.chat.met = true; s.app.resume(); s.app.dlg = null; return s; }
  /** Writes down the words on screen. */
  static String words(Sim s) { final StringBuilder b = new StringBuilder(); s.app.draw((Gfx) java.lang.reflect.Proxy.newProxyInstance(Vet.class.getClassLoader(), new Class[]{Gfx.class}, (p, m, a) -> { if (m.getName().equals("text")) b.append(a[0]).append('|'); String n = m.getName(); if (n.equals("width")) return 240f; if (n.equals("height")) return 403f; if (n.equals("measure")) return ((String) a[0]).length() * (Float) a[1] * .5f; return null; })); return b.toString(); }
  public static void main(String[] a) throws Exception { Sim.X320 = true; days(); restore(); places(); same(); Pack[] real = Sim.P; Sim.P = new Pack[]{null, null}; hammer(a.length > 1 ? Integer.parseInt(a[1]) : 60); Sim.P = real; System.out.println("vet failures: " + bad); }
  /** The day on the main screen, when midnight passes. */
  static void days() {
    for (int back = 0; back < 3; back++) { Sim s = make(HEAD + row(D, "12:00", "Toast", 80) + SET); s.t = D * DAY + 1410; s.app.resume(); s.keys(back == 0 ? "s3" : back == 1 ? "OK" : "s1"); s.t = (D + 1) * DAY + 480; s.app.resume(); s.keys("B"); ok(s.app.screen == App.HOME && s.app.day == D + 1, "left on another screen overnight " + back + ": day " + (s.app.day - D)); }
    Sim s = make(HEAD + row(D, "12:00", "Toast", 80) + SET); s.t = D * DAY + 1438; s.app.resume(); s.t += 5; s.keys("s1"); if (s.app.screen == App.HOME) s.keys("s1"); s.app.scanned(68100902426L); s.keys("OK"); if (s.app.dlg != null) s.keys("OK"); ok(s.app.s.log.size() == 2 && s.app.s.log.get(1).at == s.t, "logged just after midnight, on " + Dates.iso(s.app.s.log.get(s.app.s.log.size() - 1).day()));
    s = make(HEAD + row(D, "12:00", "Toast", 80) + SET); s.keys("L L"); s.t += DAY; s.keys("D"); ok(s.app.day == D - 2, "a day picked by hand stays while it's open");
  }
  static void restore() {
    String own = "#food,0,Mom's soup,,g,1 serving (200 g),200,50,3,5,2,1,,\n#food,123456789,Bar,Brand,g,1 bar,40,400,5,60,15,3,,\n", two = HEAD + row(D - 1, "12:00", "Egg", 70) + row(D - 1, "12:00", "Egg", 70) + row(D - 1, "12:01", "Tea", 2);
    Sim s = make(two + SET + own); for (int i = 0; i < 2; i++) { s.app.picked(two + SET + own); s.keys("R OK OK"); } ok(s.app.s.own.size() == 2, "restoring twice doubles no foods: " + s.app.s.own.size()); ok(s.app.s.log.size() == 3, "or meals: " + s.app.s.log.size());
    s = make(null); s.app.guide.quit(); s.app.s.offered = true; s.app.picked(two + SET + own); s.keys("R OK OK"); ok(s.app.s.log.size() == 3 && s.app.s.kcal == 1800 && s.app.s.own.size() == 2, "all of it on a new phone, twins too: " + s.app.s.log.size());
    s = make(two + SET.replace("1800", "2300")); s.app.picked(HEAD + row(D - 3, "9:30", "Bagel", 250)); s.keys("R OK OK"); ok(s.app.s.log.size() == 4 && s.app.s.kcal == 2300, "a table without goals leaves mine alone: " + s.app.s.kcal);
    Data d = new Data(); Food f = new Food(); f.name = "Soup\nwith, \"things\""; f.kcal = 50; d.own.add(f); Data.Entry e = new Data.Entry(); e.at = D * DAY; e.name = "Two\r\nlines"; e.kcal = 10; d.add(e); Data r = Data.fromCsv(d.toCsv()); ok(r.own.size() == 1 && r.log.size() == 1 && r.log.get(0).name.equals("Two lines"), "a line break in a name");
    s = make(HEAD + SET + own); s.keys("s3"); s.to(s.app.menuAt(7)); s.keys("OK"); ok(s.file != null && s.file.contains("Mom's soup"), "a backup of only added foods");
  }
  static void places() {
    Sim s = make(HEAD + SET + "#food,0,A,,g,1 serving (200 g),200,50,3,5,2,1,,\n#food,0,B,,g,1 serving (200 g),200,50,3,5,2,1,,\n"); s.keys("s3"); s.to(s.app.menuAt(5)); s.keys("OK D OK OK"); ok(s.app.screen == App.FOOD, "a food I added"); s.keys("B"); ok(s.app.screen == App.OWN && s.app.row == 1, "Back to the foods I added, " + s.app.screen); s.keys("OK OK OK"); ok(s.app.screen == App.HOME, "logged"); s.keys("B"); if (s.app.screen != App.HOME) ok(false, "home");
    s = make(HEAD + "#keto,on,20,on,0,0,0\n" + SET); s.keys("D D OK OK D D OK"); int r = s.app.row; ok(s.app.screen == App.FOOD, "one that fits"); s.keys("B"); ok(s.app.screen == App.FITS && s.app.row == 2, "Back to what fits, " + s.app.screen); s.keys("B B B"); ok(s.app.screen == App.HOME, "and out");
    Food f = new Food(); f.name = "No carbs on the label"; f.kcal = 200; f.protein = 5; f.fat = 5; f.carbs = Float.NaN; s.app.openFood(f, null); String w = words(s); ok(w.contains("Carbs aren't listed") && !w.contains("Fits.") && w.contains("Net ?g"), "carbs that aren't known: " + w);
  }
  /** Finding a day by halves gives the same answers as going through the whole log. */
  static void same() {
    for (int q = 0; q < 60; q++) { Random r = new Random(q); Data d = new Data(); d.keto = true; d.ketoFrom = D - 9; int n = r.nextInt(60); for (int i = 0; i < n; i++) { Data.Entry e = new Data.Entry(); e.name = "x" + i; e.at = (D - r.nextInt(9)) * DAY + (r.nextInt(4) == 0 ? 0 : r.nextInt(5) == 0 ? 1439 : r.nextInt(DAY)); e.kcal = r.nextInt(3) == 0 ? 2 : 100; e.carbs = r.nextInt(9); d.add(e); } if (r.nextBoolean()) d.ate = (D - r.nextInt(9)) * DAY + r.nextInt(DAY);
      for (int day = D - 10; day <= D + 1; day++) { double k = 0, net = 0; int c = 0, best = 0, prev = Integer.MIN_VALUE; for (Data.Entry e : d.log) { if (e.day() == day) { k += e.kcal; net += e.net(); c++; } if (e.kcal >= 10) { if (prev != Integer.MIN_VALUE && e.day() == day && e.at - prev <= 2160) best = Math.max(best, e.at - prev); prev = e.at; } }
        ok(d.sum(day)[0] == k && Math.abs(d.net(day) - net) < 1e-9 && d.on(day).size() == c && d.any(day) == c > 0 && d.fastOn(day) == best, "day " + day + " of " + q);
        int now = day * DAY + r.nextInt(DAY), last = d.ate <= now ? d.ate : Integer.MIN_VALUE; boolean in = d.ate >= now - 500 && d.ate <= now; for (Data.Entry e : d.log) if (e.kcal >= 10 && e.at <= now) { last = Math.max(last, e.at); in |= e.at >= now - 500; } ok(d.lastMeal(now) == last && d.ateBetween(now - 500, now) == in, "last meal " + q); }
      String one = d.toCsv(); ok(one.equals(d.toCsv()) && Data.fromCsv(one).toCsv().equals(one), "same file " + q); }
  }
  /** Keys, notifications, photos, barcodes, restores, days going by. Nothing may crash, lose the log or trap anyone. */
  static void hammer(int rounds) {
    Meal.pause = 0; String[] cfg = {null, HEAD + SET, HEAD + row(D, "08:00", "Toast", 80) + SET + "#fasting,on,16,on,1200,720,set\n#keto,on,20,on,0,0,0\n#look,you,0\n#meal,ok\n#food,0,Mom's soup,,g,1 serving*,100,50,3,5,2,1,,\n"};
    for (int q = 0; q < rounds; q++) { Random r = new Random(1000 + q); Sim.X320 = r.nextInt(3) > 0; Sim.FRESH = q % 5 == 0; Sim.BAR = r.nextBoolean(); Photo.Fake net = new Photo.Fake(); Sim s = new Sim(q % 2 == 0 ? 480 : 240, q % 2 == 0 ? 806 : 296, cfg[q % 3]); s.net = net; if (r.nextBoolean()) s.key = "KEY"; s.app.resume(); StringBuilder did = new StringBuilder();
      try { for (int i = 0; i < 2500; i++) { int k = r.nextInt(24); if (k > 17) k = 20 + (k - 18) % 3; if (r.nextInt(4) == 0) k = 14; if (did.length() > 300) did.delete(0, 100); did.append(k).append(' ');
          s.t += r.nextInt(300) == 0 ? r.nextInt(9 * DAY) : r.nextInt(6); boolean tour = s.app.guide.touring(); if (s.app.guide.mode == Guide.PRESS && r.nextInt(3) == 0) s.app.teachKey(230 + r.nextInt(5));
          if (s.field != null && r.nextInt(3) == 0) { s.field = new String[]{"to", "zzzz", "", "mom", "a"}[r.nextInt(5)]; s.app.typed(s.field); } s.one(k);
          if (s.app.screen == App.WAIT && s.app.waiting != null && r.nextInt(3) == 0) { if (s.refresh >= 0) { s.app.refreshed("Done", "x"); s.refresh = -1; } Food f = new Food(); f.name = "Found"; f.kcal = 100; f.carbs = r.nextBoolean() ? Float.NaN : 10; s.app.lookedUp(s.asked, r.nextBoolean() ? null : f, r.nextBoolean()); }
          if (s.app.screen == App.SCAN && r.nextInt(8) == 0) s.app.scanned(r.nextInt(99999999)); if (s.app.screen == App.MEAL && r.nextInt(3) == 0) { net.code.clear(); if (r.nextInt(4) == 0) net.code.put("*", r.nextBoolean() ? 400 : 503); s.app.photo(r.nextInt(5) == 0 ? null : Photo.JPEG); }
          if (s.picking) { s.picking = false; s.app.picked(r.nextBoolean() ? cfg[2] : r.nextBoolean() ? null : "junk,\n#goal\n#fasting,on"); } if (s.app.screen == App.CONNECT && r.nextInt(6) == 0) { net.test = r.nextBoolean() ? 200 : 400; if (r.nextBoolean()) s.app.doorOpened(); else s.app.gotKey("AIzaSyNotARealKey0000000000"); }
          int e = r.nextInt(120); if (e == 0) { s.kilos = r.nextBoolean() ? null : Try4.w(); s.app.resume(); } else if (e == 1) s.app.fromReminder(); else if (e == 2) s.app.fromNote(r.nextBoolean()); else if (e == 3) s.app.remindBlocked(); else if (e == 4 && !tour) { s.app.resume(); s.app.fromCoach(r.nextInt(3), "Hello there", s.t); }
          else if (e == 5 && !tour && !s.app.guide.on() && s.data != null) { Data d = Data.fromCsv(s.data); d.level = r.nextInt(4); Friend f = Friend.unpack(s.notes); for (Plan.Event x : Plan.all(d, s.t)) if (r.nextInt(4) == 0) Words.send(d, f, x, s.t); Words.followUp(d, f, s.t); if (r.nextInt(6) == 0) { f.leave(); } s.notes = f.pack(); } else if (e == 6) s.app.clock(); else if (e == 7) s.draw();
          if (i % 100 == 99) { for (int b = 0; b < 60 && !(s.app.screen == App.HOME && s.app.dlg == null && !s.app.guide.on()); b++) s.one(App.BACK); ok(s.app.screen == App.HOME && !s.app.guide.on(), "stuck on " + s.app.screen); int n = s.app.s.log.size(); if (s.data != null) { ok(Data.fromCsv(s.data).log.size() == n, "saved " + n); if (s.data.contains("\r\n")) ok(Data.fromCsv(s.data).toCsv().equals(s.data), "round trip " + Checks.diff(s.data).replace('\r', '~') + " in round " + q); } } }
      } catch (RuntimeException x) { bad++; System.out.println("FAIL crash in round " + q + " on screen " + s.app.screen + " after " + did + x); StackTraceElement[] st = x.getStackTrace(); for (int i = 0; i < Math.min(5, st.length); i++) System.out.println("   Exception at " + st[i]); }
      if (bad > 8) return; }
    Sim.FRESH = false; Sim.X320 = true; Sim.BAR = true;
  }
}
