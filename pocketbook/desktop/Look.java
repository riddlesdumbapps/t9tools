package com.t9tools.pocketbook;
/** Pictures of the coach chat and of Material You. */
public class Look { public static void main(String[] a) throws Exception { Sim.X320 = true;
  for (int[] z : new int[][]{{480, 806, 0}, {480, 806, 1}, {240, 296, 0}}) { String p = a[0] + "/" + (z[0] == 240 ? "small_" : z[2] == 1 ? "dark_" : "you_");
    Sim s = new Sim(z[0], z[1], Shots.sample()); s.app.s.you = s.app.s.coach = true; s.app.s.dark = z[2] == 1; s.app.s.chat.you = "Sam"; s.hour = 1200;
    s.shot(p + "00home.png"); String[] w = Words.daily(s.app.s, new Friend(), s.now()); System.out.println(w[0] + " | " + w[1]); s.app.fromCoach(w[1], s.now()); s.shot(p + "01chat.png"); s.keys("D D OK"); s.shot(p + "02month.png"); s.keys("D OK"); s.shot(p + "03show.png"); s.keys("s3"); s.shot(p + "04back.png");
    s.keys("B 1250"); s.shot(p + "05add.png"); s.keys("OK"); s.shot(p + "06pick.png"); s.keys("2"); s.shot(p + "07saved.png"); s.keys("OK D OK"); s.shot(p + "08tips.png"); s.keys("s1 D D D OK"); s.shot(p + "09stress.png"); s.keys("B B s3"); for (int i = 0; i < 9; i++) s.keys("D"); s.shot(p + "10more.png"); s.keys("B U U U U OK"); s.shot(p + "11report.png"); s.keys("s3"); s.shot(p + "12months.png"); s.keys("B s3 D OK"); s.shot(p + "13cats.png"); s.app.s.log.clear(); s.keys("s3 s3 s2 5 OK 1"); s.shot(p + "14first.png"); } } }
