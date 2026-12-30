package com.t9tools.weighin;
import java.util.*;
/** The coach's notification, the chat it opens, and the four themes. */
public class Talk { static int bad; static void ok(boolean b, String m) { if (!b) { bad++; System.out.println("FAIL " + m); } }
  static Sim make(String d) { Sim s = new Sim(480, 806); s.data = d; s.start(); return s; }
  static String all(Sim s) { StringBuilder b = new StringBuilder(); for (Chat.Msg m : s.app.s.chat.log) b.append(m.text).append('\n'); return b.toString(); }
  public static void main(String[] a) throws Exception { Sim.X320 = true; int T = Dates.of(2026, 12, 25); String demo = Sim.demo(T, 95, 212, -.16, 7, true);
    Sim s = make(demo); ok(!s.app.s.you, "updating keeps the look"); String[] w = Words.daily(s.app.s, new Friend(), s.now()); s.app.fromCoach(w[1], s.now()); ok(s.app.screen == App.CHAT && all(s).contains(w[1]), "opens the chat with it"); ok(all(s).contains("call you"), "asks for a name");
    s.keys("OK 7777"); s.app.key(App.RIGHT); s.keys("2"); s.app.key(App.RIGHT); s.keys("6 OK"); ok(s.app.s.chat.you.equals("Sam"), "name " + s.app.s.chat.you);
    ok(Store.fromCsv(s.data, true).chat.pack().equals(s.app.s.chat.pack()) && Store.fromCsv(s.data, true).chat.log.size() == s.app.s.chat.log.size(), "chat is kept"); ok(!s.app.s.toCsv(true).contains("Sam") && !s.app.s.toCsv(true).contains("#chat"), "not in exports");
    s.keys("D D D OK OK"); ok(all(s).contains("I'm worn out"), "not today"); s.today++; s.app.resume(); s.app.fromCoach("Hello again", s.now()); ok(all(s).contains("you were worn out"), "remembers it"); s.keys("1 9"); ok(s.app.screen == App.MAIN && s.app.typed.equals("19"), "a weight can be typed"); 
    s.keys("6 4 OK"); ok(s.app.dlg != null && s.app.dlg.sel == 1, "comment"); s.keys("s1"); ok(s.app.screen == App.CHAT, "reply to it"); s.keys("B"); ok(s.app.screen == App.MAIN, "back is home"); s.keys("B"); ok(s.exited, "and out");
    s = make(demo); s.app.s.coach = false; s.keys("s3"); s.app.fromCoach("x", s.now()); ok(s.app.screen == App.MAIN, "coach off opens the weigh-in"); s = make(demo); s.app.s.goalKg = 60; s.keys("s3 D OK"); s.app.fromCoach("x", s.now()); ok(s.app.dlg != null && s.app.screen != App.CHAT, "never interrupts typing");
    // the coach never cheers on a weight, a goal or a pace that isn't healthy
    for (int kind = 0; kind < 3; kind++) { Sim q = make(kind == 0 ? Sim.demo(T, 60, 118, -.1, 3, true) : kind == 1 ? Sim.demo(T, 60, 230, -.7, 3, true) : demo); Store d = q.app.s; d.heightCm = 178; d.goalKg = kind == 0 ? 48 : kind == 1 ? 80 : 50; q.app.resume(); String t = Coach.sofar(d, new Stats(d, T), ""); ok(t.contains("doctor") && !t.contains("Good steady") && !t.contains("proud"), "safe " + kind + ": " + t); }
    // every theme, any keys: nothing sticks, nothing is cut off
    for (int q = 0; q < 24; q++) { Random n = new Random(q); Sim.X320 = q % 3 > 0; s = new Sim(q % 2 == 0 ? 480 : 240, q % 2 == 0 ? 806 : 296); s.data = q % 5 == 0 ? null : demo; s.start(); s.app.s.you = q % 4 > 1; s.app.s.dark = q % 2 == 1; s.app.s.hue = q % 9; if (q % 5 == 0) s.keys("B");
      for (int i = 0; i < 900; i++) { int k = n.nextInt(23); s.app.key(k); if (i % 3 == 0) s.draw(); if (i % 50 == 10) s.app.fromCoach("Hello there, number " + i, s.now()); if (n.nextInt(90) == 0) { s.today++; s.app.resume(); } if (s.app.guide.on()) s.app.guide.quit(); if (i % 60 == 59 && s.app.s.setup) { s.exited = false; for (int c = 0; c < 40 && !s.exited; c++) s.app.key(App.BACK); ok(s.exited, "stuck on " + s.app.screen); } } ok(Store.fromCsv(s.app.s.toCsv(false), true).toCsv(false).equals(s.app.s.toCsv(false)), "fuzz csv"); }
    System.out.println("talk failures: " + bad); } }
