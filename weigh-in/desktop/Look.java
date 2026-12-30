package com.t9tools.weighin;
/** Pictures of the coach chat and of Material You. */
public class Look { public static void main(String[] a) throws Exception { Sim.X320 = true;
  for (int[] z : new int[][]{{480, 806, 0}, {480, 806, 1}, {240, 296, 0}}) { String p = a[0] + "/" + (z[0] == 240 ? "small_" : z[2] == 1 ? "dark_" : "you_");
    Sim s = new Sim(z[0], z[1]); s.data = Sim.demo(s.today, 95, 212, -0.16, 7, true); s.start(); s.app.s.you = true; s.app.s.dark = z[2] == 1;
    s.shot(p + "0main.png"); String[] w = Words.daily(s.app.s, new Friend(), s.now()); s.app.fromCoach(w[1], s.now()); s.shot(p + "1chat.png"); s.keys("OK 7777"); s.app.key(App.RIGHT); s.keys("2"); s.app.key(App.RIGHT); s.keys("6"); s.shot(p + "2name.png"); s.keys("OK"); s.shot(p + "2nice.png");
    s.keys("D D D OK"); s.shot(p + "3not.png"); s.keys("OK"); s.shot(p + "4tired.png"); s.keys("B 1964 OK"); s.shot(p + "5after.png"); s.keys("L OK"); s.shot(p + "6reply.png"); s.keys("B D D OK"); s.shot(p + "8log.png"); s.keys("B B R OK"); s.shot(p + "a_set.png"); for (int i = 0; i < 9; i++) s.keys("D"); s.shot(p + "b_set.png"); for (int i = 0; i < 9; i++) s.keys("D"); s.keys("OK"); s.shot(p + "c_set.png"); } } }
