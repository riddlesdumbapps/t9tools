package com.t9tools.pocketbook;
import java.util.*;
/** What the 2.0 review found, so that none of it comes back, and a long run of random keys and events on every screen. "time" as the second word measures speed instead. */
public class Vet { static int bad; static void ok(boolean b, String m) { if (!b) { bad++; System.out.println("FAIL " + m); } }
  static final String HEAD = "Date,Type,Category,Amount,Note\r\n", SET = "#daily,on,1200,asked\r\n#look,minimal,0\r\n#soft,1,\r\n";
  static final int D = Dates.of(2026, 12, 26);
  static String row(int day, String type, String cat, String amount, String note) { return Dates.iso(day) + "," + type + "," + cat + "," + amount + "," + note + "\r\n"; }
  static Sim make(String d, int day) { Sim s = new Sim(480, 806, d); s.t = day; s.app = Sim.calm(new App(s)); s.app.s.offered = true; s.app.s.chat.met = true; s.app.resume(); s.app.dlg = null; return s; }
  static void restore(Sim s, String f) { if (s.app.dlg != null) s.keys("OK"); while (s.app.screen != App.MORE) s.keys(s.app.screen == App.HOME ? "s3" : "B"); s.app.picked(f); s.keys("R OK"); }
  static String words(Sim s) { final StringBuilder b = new StringBuilder(); s.app.draw((Gfx) java.lang.reflect.Proxy.newProxyInstance(Vet.class.getClassLoader(), new Class[]{Gfx.class}, (p, m, a) -> { String n = m.getName(); if (n.equals("text")) b.append(a[0]).append('|'); if (n.equals("width")) return 240f; if (n.equals("height")) return 403f; if (n.equals("measure")) return ((String) a[0]).length() * (Float) a[1] * .5f; return null; })); return b.toString(); }
  interface Test { void run() throws Exception; }
  static void run(final String what, final Test t) throws Exception { final Throwable[] x = {null}; Thread h = new Thread() { @Override public void run() { try { t.run(); } catch (Throwable e) { x[0] = e; } } }; h.setDaemon(true); h.start(); h.join(20000); if (h.isAlive()) ok(false, what + ": never finishes"); else if (x[0] != null) ok(false, what + ": " + x[0]); }
  public static void main(String[] a) throws Exception { Sim.X320 = true; if (a.length > 1 && a[1].equals("time")) { time(); return; }
    run("months", Vet::months); run("back", Vet::back); run("restore again", Vet::again); run("restore on a new phone", Vet::fresh); run("tables", Vet::tables); run("categories", Vet::cats); run("coach", Vet::coach); run("braces", () -> braces("Car {x")); run("braces 2", () -> braces("{coming}")); run("numbers", () -> { ok(Data.cents("1e9") == -1 && Data.cents("5.") == 500 && Data.cents(".5") == 50 && Data.cents("-3.005") == -301 && Data.cents("") == 0 && Data.cents("2.994") == 299 && Data.cents("-") == -1, "amounts"); ok(Data.cents("1e999999999") == -1, "a huge one"); });
    run("same", Vet::same); hammer(a.length > 1 ? Integer.parseInt(a[1]) : 60); System.out.println("vet failures: " + bad); System.exit(0); }

  /** The first day of a month, when the app was left open. */
  static void months() throws Exception {
    int jan = Dates.of(2027, 1, 1); String log = HEAD + row(jan - 2, "Spending", "Groceries", "50.00", "") + SET;
    for (String k : new String[]{"s3", "s1", "D OK", "OK", "OK OK", "OK OK OK"}) { Sim s = make(log, jan - 1); s.app.s.coach = false; s.keys(k); s.t = jan; s.app.resume(); for (int i = 0; i < 9 && s.app.screen != App.HOME; i++) s.keys("B"); ok(s.app.screen == App.HOME && s.app.month == s.app.s.month(jan), "left overnight after " + k + ", shows month " + (s.app.month % 12 + 1)); ok(s.app.row == 0, "row " + s.app.row); s.app.key(App.OK); ok(s.app.screen == App.REPORT, "OK on the month"); }
    Sim s = make(log, jan - 1); s.t = jan; try { App.class.getDeclaredMethod("clock").invoke(s.app); } catch (NoSuchMethodException e) { /* 1.5 had none */ } ok(s.app.month == s.app.s.month(jan), "open at midnight");
    s = make(log, jan - 1); s.t = jan; s.keys("5"); ok(s.app.screen == App.ADD && s.app.typed.equals("5"), "typing right after midnight"); s.keys("OK 1"); ok(s.app.s.log.get(1).day == jan, "goes to the new day");
    s = make(log, jan - 1); s.keys("L L"); int m = s.app.month; s.t = jan; s.keys("D"); ok(s.app.month == m, "a month picked by hand stays while it's open");
    s = make(log, jan - 1); s.keys("L L"); ok(!words(s).contains("Nice work"), "praise for a month with nothing in it"); s = make(log + "#category,Spending,Groceries,400\r\n", jan - 1); s.keys("L L"); ok(!words(s).contains("Nice work"), "praise for a month with nothing in it");
  }
  static void back() {
    Sim s = make(Shots.sample(), D); s.app.s.coach = false; s.keys("U U U U OK"); while (!s.app.s.cat("Groceries").equals(cat(s))) s.keys("D"); s.keys("OK D D OK"); ok(s.app.screen == App.EDIT, "entry in a list"); s.keys("B"); ok(s.app.screen == App.LIST && s.app.row == 2, "Back returns to the list, not " + s.app.screen);
    s.keys("OK 71.25 s2"); if (s.app.dlg != null) s.keys("OK"); ok(s.app.screen == App.LIST && s.app.s.log.size() == Data.fromCsv(Shots.sample()).log.size(), "and so does saving, not " + s.app.screen); s.keys("B B"); ok(s.app.screen == App.HOME, "and out");
  }
  static Data.Cat cat(Sim s) { try { java.lang.reflect.Method m = App.class.getDeclaredMethod("shown"); m.setAccessible(true); return (Data.Cat) ((List<?>) m.invoke(s.app)).get(s.app.row); } catch (Exception e) { throw new RuntimeException(e); } }

  /** Restoring onto a log that has moved on since. */
  static void again() {
    String b = HEAD + row(D - 5, "Spending", "Eating out", "12.00", "") + row(D - 5, "Spending", "Eating out", "12.00", "") + row(D - 4, "Spending", "Groceries", "50.00", "Superstore") + SET + "#category,Spending,Eating out,60.00\r\n#category,Spending,Groceries,400.00\r\n#category,Spending,Other,0.00\r\n#category,Income,Other income,0.00\r\n#budget,0.00\r\n";
    Sim s = make(b, D); Data d = s.app.s; d.rename(d.cat("Eating out"), "Restaurants"); long plan = d.planned(false); restore(s, b); ok(s.app.s.log.size() == 3, "renamed since: " + s.app.s.log.size()); ok(s.app.s.planned(false) == plan && s.app.s.cat("Eating out") == null, "the old name and its budget come back: " + s.app.s.planned(false));
    s = make(b, D); s.app.s.remove(s.app.s.cat("Eating out")); restore(s, b); ok(s.app.s.log.size() == 3, "deleted since: " + s.app.s.log.size());
    s = make(b, D); s.app.s.log.get(2).cat = "Other"; restore(s, b); ok(s.app.s.log.size() == 3, "filed elsewhere since: " + s.app.s.log.size());
    s = make(b, D); s.app.s.log.remove(1); restore(s, b); ok(s.app.s.log.size() == 3, "one of two equal ones was gone: " + s.app.s.log.size()); restore(s, b); ok(s.app.s.log.size() == 3, "twice");
    s = make(b, D); restore(s, HEAD + row(D - 5, "Spending", "Fun", "12.00", "") + SET); ok(s.app.s.log.size() == 4, "same amount, something else: " + s.app.s.log.size());
  }
  static void fresh() {
    String b = HEAD + row(D - 5, "Transfer", "Household", "80.00", "") + row(D - 3, "Spending", "Pets", "30.00", "") + SET + "#category,Spending,Pets,40.00\r\n#category,Transfer,Household,0.00\r\n#category,Spending,Other,0.00\r\n#category,Income,Paycheque,3000.00\r\n#category,Income,Other income,0.00\r\n#budget,0.00\r\n#month,15\r\n";
    Sim s = make(null, D); restore(s, b); Data d = s.app.s; ok(d.log.size() == 2 && d.monthStart == 15, "month start: " + d.monthStart); ok(!d.cat("Household").counts && d.spent(d.month(D)) == 3000, "what counts as spending: " + d.spent(d.month(D))); ok(d.side(false).get(0).name.equals("Pets") && d.cat("Clothing") == null, "number keys and deleted categories: " + d.side(false).get(0).name); ok(d.cat("Paycheque").budget == 300000, "budgets");
    s = make(null, D); s.app.s.cat("Groceries").budget = 45000; s.app.s.cat("Paycheque").budget = 300000; s.file = null; s.keys("s3"); s.to(s.app.place(App.M_SAVE)); s.keys("OK"); ok(s.file != null, "backup of budgets alone"); String f = s.file != null ? s.file : Chat.without(s.app.s.toCsv()); s = make(null, D); restore(s, f); ok(s.app.s.cat("Groceries").budget == 45000, "restoring budgets alone"); ok(s.app.dlg == null || s.app.dlg.body.startsWith("Your categories"), "says so: " + (s.app.dlg == null ? "" : s.app.dlg.body)); s = make(HEAD + row(D - 3, "Spending", "Pets", "30.00", "") + SET, D); restore(s, f); ok(s.app.s.cat("Paycheque").budget == 300000 && !s.app.dlg.body.startsWith("Everything"), "budgets onto a log that's in use"); restore(s, f); ok(s.app.dlg.body.startsWith("Everything"), "nothing new the second time: " + s.app.dlg.body);
  }
  static void tables() {
    Data d = Data.fromCsv(HEAD + "26/12/2026,Spending,Groceries,50,\n03/12/2026,Spending,Groceries,20,\n"); ok(d.log.size() == 2 && d.log.get(0).day == Dates.of(2026, 12, 3) && d.log.get(1).day == D, "day before month: " + d.log.size()); d = Data.fromCsv(HEAD + "12/26/2026,Spending,Groceries,50,\n12/03/2026,Spending,Groceries,20,\n"); ok(d.log.size() == 2 && d.log.get(0).day == Dates.of(2026, 12, 3), "month before day");
    d = Data.fromCsv("#dark,on\n"); ok(d.side(false).size() == 14 && d.side(true).size() == 3, "a file without categories gives " + d.side(false).size());
    Sim s = make(HEAD + row(D - 5, "Spending", "Pets", "12.00", "") + "#category,Spending,Pets,0\r\n#category,Income,Job,0\r\n" + SET, D); restore(s, HEAD + row(D - 9, "Spending", "Pets", "5.00", "")); ok(s.app.s.log.size() == 2 && s.app.s.cats.size() == 2, "a table made elsewhere adds only what's in it: " + s.app.s.cats.size());
  }
  static void cats() {
    Data d = Data.fresh(); d.rename(d.cat("Other"), "Misc"); d.addCat("Other", true); Data.Entry e = New.add(d, D, 1000, "Fun"); d.remove(d.cat("Fun")); ok(d.spent(d.month(D)) == 1000 && d.income(d.month(D)) == 0, "deleting turned spending into income: " + d.income(d.month(D)));
    Sim s = make(null, D); s.app.s.rename(s.app.s.cat("Other"), "Misc"); for (int i = 0; i < 30; i++) { List<Data.Cat> l = s.app.s.side(false); if (l.isEmpty()) break; while (s.app.screen != App.MORE) s.keys(s.app.screen == App.HOME ? "s3" : "B"); s.to(1); s.keys("OK"); s.to(1 + s.app.s.side(true).size()); s.keys("OK s1 R OK"); } while (s.app.screen != App.HOME) s.keys("B"); s.scan("SHOP\nTOTAL 5.00\n"); ok(s.app.screen == App.EDIT, "a scan after deleting every category");
    d = Data.fresh(); New.add(d, D - 9, 5000, "Groceries").note = "Walmart"; New.add(d, D - 2, 2000, "Refund").note = "Walmart"; ok(d.lastFor("Walmart") == d.cat("Groceries"), "a refund makes the next receipt money in: " + d.lastFor("Walmart").name);
  }
  static void coach() throws Exception {
    Sim s = make(HEAD + row(D - 5, "Spending", "Groceries", "50.00", "") + SET, D); s.hour = 700; s.keys("5 OK 1"); ok(Friend.unpack(s.notes).reply == s.now(), "the first thing added counts as an answer");
    s = make(HEAD + row(D - 9, "Spending", "Groceries", "50.00", "") + SET, D); s.app.s.coach = true; s.keys("s3"); Friend f = Friend.unpack(s.notes); f.leave(); s.notes = f.pack(); s.app.resume(); ok(!s.app.s.coach && !s.app.s.remind, "off"); s.keys("B"); s.app.resume(); ok(s.app.dlg != null && s.app.dlg.title.contains("break"), "says that the coach stopped, on the first chance"); if (s.app.dlg != null) { s.keys("OK"); ok(s.app.s.coach && s.app.s.remind, "and brings back the reminder"); }
    Chat c = new Chat(); c.key(App.DOWN, 0); ok(c.row == 0, "no reply to choose: " + c.row);
  }
  /** A category with a { in its name, as a bill the coach mentions. */
  static void braces(String name) { Data d = Data.fresh(); d.addCat(name, false); New.add(d, Dates.of(2026, 10, 28), 115000, name); New.add(d, Dates.of(2026, 11, 28), 115000, name); New.add(d, D - 1, 500, "Fun"); d.remind = true; int said = 0; Friend f = new Friend(); for (int i = 0; i < 300; i++) { f.answered(D * 1440 + 1190); String t = Words.daily(d, f, D * 1440 + 1200)[1]; if (t.contains(name.toLowerCase())) said++; } ok(said > 0, "mentions " + name); }

  /** Finding days by halves gives the same answers as going through the whole log. */
  static void same() {
    for (int q = 0; q < 80; q++) { Random r = new Random(q); Data d = Data.fresh(); d.monthStart = 1 + r.nextInt(28); int n = r.nextInt(90); for (int i = 0; i < n; i++) New.add(d, D - r.nextInt(100), 1 + r.nextInt(9999), d.cats.get(r.nextInt(d.cats.size())).name).note = r.nextBoolean() ? "" : "Shop " + r.nextInt(5);
      for (int m = d.month(D) - 4; m <= d.month(D) + 1; m++) { int a = d.first(m), b = d.first(m + 1); long out = 0, in = 0; List<Data.Entry> l = new ArrayList<Data.Entry>(); for (Data.Entry e : d.log) if (e.day >= a && e.day < b) { l.add(0, e); Data.Cat c = d.cat(e); if (c.income) in += e.cents; else if (c.counts) out += e.cents; } ok(d.spent(m) == out && d.income(m) == in && d.in(m, null).equals(l), "month " + m + " of " + q); Data.Cat c = d.cats.get(r.nextInt(d.cats.size())); long t = 0; for (Data.Entry e : l) if (e.cat.equals(c.name)) t += e.cents; ok(d.sum(m, c) == t, "sum"); }
      Set<Integer> days = new HashSet<Integer>(); for (Data.Entry e : d.log) days.add(e.day); int run = 0; while (days.contains(D - run)) run++; ok(Coach.streak(d, D) == run, "streak");
      String one = d.toCsv(); ok(one.equals(d.toCsv()) && Data.fromCsv(one).toCsv().equals(one), "same file"); d.rename(d.cat("Fun"), "Play, \"time\""); Data.Cat h = d.cat("Household"); h.counts = !h.counts; d.remove(d.cat("Gifts")); one = d.toCsv(); Data z = Data.fromCsv(one); ok(z.toCsv().equals(one) && !one.contains(",Fun,") && !one.contains(",Gifts,") && z.spent(z.month(D)) == d.spent(d.month(D)), "after changing categories"); }
  }
  /** Keys, notifications, receipts, restores, days going by. Nothing may crash, lose the log or trap anyone. */
  static void hammer(int rounds) {
    String foreign = "Date,Type,Category,Amount,Note\n26/12/2026,Spending,Vet {bill,1e5,\n13/12/2026,Income,Groceries,12,\n1,2\n#category\n#keys,1\n";
    for (int q = 0; q < rounds; q++) { Random r = new Random(1000 + q); Sim.X320 = r.nextInt(3) > 0; Sim.FRESH = q % 5 == 0; Sim.BAR = r.nextBoolean(); Sim s = new Sim(q % 2 == 0 ? 480 : 240, q % 2 == 0 ? 806 : 296, q % 3 == 0 ? null : q % 3 == 1 ? HEAD + SET : Shots.sample()); s.app.s.coach = q % 4 > 0; s.app.s.you = r.nextBoolean(); s.app.resume(); StringBuilder did = new StringBuilder();
      try { for (int i = 0; i < 2500; i++) { int k = r.nextInt(24); if (k > 17) k = 20 + (k - 18) % 3; if (r.nextInt(4) == 0) k = 14; if (did.length() > 300) did.delete(0, 100); did.append(k).append(' ');
          if (r.nextInt(120) == 0) s.t += r.nextInt(30) == 0 ? -r.nextInt(3) : r.nextInt(12); s.hour = Math.min(1439, r.nextInt(300) == 0 ? 0 : s.hour + r.nextInt(4)); if (s.app.guide.mode == Guide.PRESS && r.nextInt(3) == 0) s.app.teachKey(230 + r.nextInt(5));
          if (s.field != null && r.nextInt(3) == 0) s.type(new String[]{"Pets", "", "a, \"b\" {x", "##x", "groceries", "Other", "{coming}"}[r.nextInt(7)]); s.one(k); s.exited = false;
          if (s.reading && r.nextInt(3) == 0) { s.reading = false; s.app.read(new String[]{Shots.REC, Shots.BAD, "", null, "TOTAL 5.00\n@@\nTOTAL"}[r.nextInt(5)]); } if (s.picking) { s.picking = false; s.app.picked(r.nextInt(3) == 0 ? foreign : r.nextBoolean() ? Shots.sample() : s.file); }
          int e = r.nextInt(150); boolean tour = s.app.guide.on(); if (e == 0) s.app.resume(); else if (e == 1) s.app.remindBlocked(); else if (e == 2 && !tour) { s.app.resume(); s.app.fromCoach("Hello there", s.now()); if (!s.app.scanning()) s.cam = false; } else if (e == 3) try { App.class.getDeclaredMethod("clock").invoke(s.app); } catch (NoSuchMethodException x) { } catch (Exception x) { throw new RuntimeException(x.getCause()); }
          else if (e == 4 && !tour && s.data != null) { Data d = Data.fromCsv(s.data); Friend f = Friend.unpack(s.notes); if (!f.off) { Words.daily(d, f, s.now()); Words.followUp(d, f, s.now()); if (r.nextInt(8) == 0) f.leave(); s.notes = f.pack(); } }
          if (i % 100 == 99) { for (int b = 0; b < 60 && !(s.app.screen == App.HOME && s.app.dlg == null && !s.app.guide.on()); b++) s.one(App.BACK); ok(s.app.screen == App.HOME && !s.app.guide.on(), "stuck on " + s.app.screen); s.exited = false; int prev = Integer.MIN_VALUE; for (Data.Entry x : s.app.s.log) { ok(x.day >= prev && x.cents > 0 && s.app.s.cat(x) != null, "log in order"); prev = x.day; } if (s.data != null) { Data z = Data.fromCsv(s.data); ok(z.log.size() == s.app.s.log.size(), "saved " + z.log.size() + " of " + s.app.s.log.size()); if (s.data.contains("\r\n#month")) ok(z.toCsv().equals(s.data), "round trip in round " + q); } } }
      } catch (RuntimeException x) { bad++; System.out.println("FAIL crash in round " + q + " on screen " + s.app.screen + " after " + did + x); StackTraceElement[] st = x.getStackTrace(); for (int i = 0; i < Math.min(5, st.length); i++) System.out.println("   Exception at " + st[i]); }
      if (bad > 25) return; }
    Sim.FRESH = false; Sim.X320 = true; Sim.BAR = true;
  }

  // ---------------------------------------------------------------- speed
  static volatile Object sink; static void clock(String what, int n, Runnable r) { for (int i = 0; i < n; i++) r.run(); double best = 1e9; for (int j = 0; j < 5; j++) { long t = System.nanoTime(); for (int i = 0; i < n; i++) r.run(); best = Math.min(best, (System.nanoTime() - t) / 1e6 / n); } System.out.printf("%-28s %.3f ms%n", what, best); }
  /** Three years, four entries a day. Drawing goes to a screen that only counts letters, so this is the app's own work. */
  static void time() {
    Random r = new Random(1); Data d = Data.fresh(); for (int i = 1095; i >= 0; i--) for (int j = 0; j < 4; j++) New.add(d, D - i, 100 + r.nextInt(9000), j == 0 && i % 14 == 0 ? "Paycheque" : d.cats.get(r.nextInt(14)).name).note = r.nextBoolean() ? "Tim Hortons" : "Superstore, downtown"; for (Data.Cat c : d.cats) if (!c.income) c.budget = 40000; d.remind = d.offered = true; d.soft = 1; final String csv = d.toCsv(); System.out.println(d.log.size() + " entries, " + csv.length() / 1024 + " KB");
    final Sim s = make(csv, D); s.app.s.coach = true; s.keys("OK B"); clock("Draw Home", 60, () -> words(s)); s.keys("OK"); clock("Draw a report", 60, () -> words(s)); s.keys("s3"); clock("Draw Months", 60, () -> words(s)); s.keys("B D OK"); clock("Draw the coach's tips", 60, () -> words(s)); s.keys("s1"); clock("Draw the chat", 60, () -> words(s)); final Data x = s.app.s; clock("Work out the tips", 20, () -> sink = Coach.tips(x, D)); clock("Write the save file", 20, () -> sink = x.toCsv()); clock("Read the save file", 10, () -> sink = Data.fromCsv(csv)); final Friend f = new Friend(); clock("Word a reminder", 20, () -> sink = Words.daily(x, f, D * 1440 + 1200));
  }
}
