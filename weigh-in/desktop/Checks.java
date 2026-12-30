package com.t9tools.weighin;
import java.util.*;
public class Checks {
  static int bad = 0; static void ok(boolean b, String m) { if (!b) { bad++; System.out.println("FAIL " + m); } }
  static String t(String k, boolean lb) { String s = ""; for (char c : k.toCharArray()) s = c == '*' ? App.point(s) : App.type(s, c - '0', lb); return s; }
  public static void main(String[] a) {
    for (int d = -200000; d < 200000; d += 7) { int[] p = Dates.parts(d); ok(Dates.of(p[0], p[1], p[2]) == d, "date"); java.time.LocalDate l = java.time.LocalDate.ofEpochDay(d); ok(l.getYear() == p[0] && l.getMonthValue() == p[1] && l.getDayOfMonth() == p[2] && l.getDayOfWeek().getValue() % 7 == Dates.dow(d), "cal " + d); }
    ok(t("1824", true).equals("182.4"), "1824"); ok(t("845", false).equals("84.5"), "845"); ok(t("1005", false).equals("100.5"), "1005"); ok(t("98*7", true).equals("98.7"), "98*7"); ok(t("182", true).equals("182"), "182"); ok(t("18246", true).equals("182.4"), "extra"); ok(App.back("182.4").equals("182"), "back"); ok(t("**", true).equals(""), "pt");
    // every shown lb value survives kg storage and a CSV round trip
    Store s = new Store(); int T = Dates.of(2026, 12, 25);
    for (int i = 0; i < 6000; i++) s.kg.put(T - i, (900 + i) / 10.0 * Store.LB); s.heightCm = 180.34; s.goalKg = 80; s.startKg = 90; s.setup = true; s.coach = false; s.memo.put("eta.at", 5);
    for (boolean ex : new boolean[]{true, false}) { Store q = Store.fromCsv(s.toCsv(ex), true); ok(q.kg.size() == 6000, "size " + q.kg.size()); for (int i = 0; i < 6000; i++) ok(q.fmt(q.kg.get(T - i)).equals(Store.one((900 + i) / 10.0)), "rt"); ok(q.goalKg == 80 && Math.abs(q.heightCm - 180.34) < .01 && !q.coach, "set"); if (!ex) ok(q.setup && q.memo.get("eta.at") == 5, "memo"); }
    ok(s.fmt(s.kg.get(T)).equals("90.0"), "fmt");
    ok(Store.fromCsv("\uFEFF\"Date\",\"Weight (lb)\"\n12/25/2026,\"182.4\"\n1/3/2026,190\n", false).fmt(0) != null, "x");
    Store us = Store.fromCsv("\uFEFF\"Date\",\"Weight (lb)\"\n12/25/2026,\"182.4\"\n1/3/2026,190\n", false); ok(us.kg.size() == 2 && us.kg.containsKey(T) && us.kg.containsKey(Dates.of(2026, 1, 3)), "us csv");
    Store eu = Store.fromCsv("Datum date;Gewicht kg\n25.12.2026;82,5\n", true); ok(eu.kg.size() == 1 && Math.abs(eu.kg.get(T) - 82.5) < 1e-9, "eu csv");
    ok(Store.fromCsv("2026-12-25 07:30,182.4", true).kg.size() == 1, "bare"); ok(Store.fromCsv("junk", true).kg.isEmpty(), "junk"); ok(Store.fromCsv("", true).kg.isEmpty(), "nil");
    ok(Math.abs(s.bmi(80) - 24.598) < .01, "bmi");
    // forecast vs known truth: steady loss + noise. How often does the range hold the true date?
    for (double pw : new double[]{0.5, 1, 1.5}) { int in = 0, n = 0, none = 0; double err = 0; for (int seed = 0; seed < 1500; seed++) { Random r = new Random(seed); Store q = new Store(); q.startKg = 200 * Store.LB; q.goalKg = 180 * Store.LB; for (int i = 60; i >= 0; i--) if (r.nextInt(8) > 0) { int d = T - i, w = Dates.dow(d); q.kg.put(d, (200 - pw / 7 * (60 - i) + (w < 2 ? .6 : -.2) + r.nextGaussian() * 1.1) * Store.LB); }
        Stats x = new Stats(q, T); double truth = (200 - 180) / (pw / 7) - 60; if (x.status != Stats.ON_TRACK) { none++; continue; } n++; err += Math.abs(x.eta - T - truth); if (x.etaLo - T <= truth && (x.etaHi == Stats.NONE || x.etaHi - T >= truth)) in++; }
      System.out.printf("pace %.1f lb/wk: %.0f days left, avg error %.0f days, true date inside range %.0f%%, no forecast %.0f%%%n", pw, 20 / (pw / 7) - 60, err / n, 100.0 * in / n, none / 15.0); }
    int fa = 0; for (int seed = 0; seed < 1500; seed++) { Random r = new Random(seed); Store q = new Store(); q.startKg = 200 * Store.LB; q.goalKg = 180 * Store.LB; for (int i = 60; i >= 0; i--) q.kg.put(T - i, (195 + r.nextGaussian() * 1.1) * Store.LB); if (new Stats(q, T).status == Stats.ON_TRACK) fa++; } System.out.printf("truly flat weight, false forecast %.0f%%%n", fa / 15.0);
    // coach: live through days
    run("loss 1.1/wk", 215, -0.16, 190, 70, 5.92, 150, true); run("crash 4/wk", 215, -0.57, 170, 40, 5.92, 40, true); run("gaining", 190, 0.1, 180, 50, 5.92, 50, true); run("underweight", 118, -0.1, 0, 25, 5.92, 25, true); run("bulk", 140, 0.08, 155, 40, 5.92, 40, true); run("kg flat", 180, 0, 170, 45, 5.92, 45, false);
    Sim dk = new Sim(480, 806); dk.data = Sim.demo(dk.today, 95, 212, -0.16, 7, true); dk.start(); dk.keys("D D D R R OK"); dk.to(dk.app.at(App.R_DARK)); dk.keys("OK"); ok(dk.app.s.dark, "dark on"); dk.start(); ok(dk.app.s.dark && (dk.draw().getRGB(3, 700) & 0xFFFFFF) == 0x121212, "dark kept"); ok(!dk.app.s.toCsv(true).contains("#dark"), "not in exports");
    // hammer every key on every state, both sizes
    for (int q = 0; q < 60; q++) { Random r = new Random(q); Sim m = new Sim(q % 2 == 0 ? 480 : 240, q % 2 == 0 ? 806 : 296); if (q % 3 > 0) m.data = Sim.demo(m.today, q % 3 == 1 ? 6 : 700, 212, -0.02, q, true); m.start();
      for (int i = 0; i < 4000; i++) { int k = r.nextInt(18); m.app.key(k); if (m.picking) { m.picking = false; m.app.picked(r.nextBoolean() ? null : r.nextBoolean() ? "x" : Sim.demo(m.today, 20, 200, .1, i, r.nextBoolean())); } if (i % 5 == 0) m.draw(); if (r.nextInt(400) == 0) { m.today += r.nextInt(9); m.app.resume(); } if (r.nextInt(300) == 0) m.start(); } }
    System.out.println("failures: " + bad);
  }
  static void run(String name, double from, double perDay, double goal, int days, double ft, int show, boolean lb) {
    System.out.println("\n=== " + name); Random r = new Random(3); Store s = new Store(); s.lb = lb; s.heightCm = ft * 30.48; s.goalKg = goal * Store.LB; int T0 = Dates.of(2026, 9, 1);
    for (int i = 0; i < days; i++) { if (r.nextInt(12) == 0) continue; int d = T0 + i; Stats was = new Stats(s, d); s.kg.put(d, Math.round((from + perDay * i + r.nextGaussian() * 0.9) * 10) / 10.0 * Store.LB); if (s.startKg == 0) s.startKg = s.kg.get(d); Coach.Msg m = Coach.respond(s, was, new Stats(s, d), d); System.out.println(i + " " + "+.!".charAt(m.tone) + " " + m.title + " | " + m.body.replace("\n\n", " // ").replace('\u00a0', ' ')); }
  }
}
