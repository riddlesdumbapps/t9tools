package com.t9tools.weighin;
public class Shots { public static void main(String[] a) throws Exception {
  for (int[] sz : new int[][]{{480, 806}, {240, 296}}) { String p = a[0] + "/" + sz[0] + "_"; int i = 0;
    Sim s = new Sim(sz[0], sz[1]); s.start(); s.shot(p + "00setup.png");
    s.keys("D OK 185"); s.shot(p + "01goal.png"); s.keys("OK D D 511"); s.shot(p + "02height.png"); s.keys("OK D D D OK"); s.shot(p + "03empty.png");
    s.keys("2124"); s.shot(p + "04type.png"); s.keys("OK"); s.shot(p + "05first.png"); s.keys("OK"); s.shot(p + "06one.png");
    s = new Sim(sz[0], sz[1]); s.data = Sim.demo(s.today, 95, 212, -0.16, 7, true); s.start(); s.shot(p + "10main.png");
    s.keys("1964 OK"); s.shot(p + "11coach.png"); s.keys("OK D"); s.shot(p + "12chartfocus.png"); s.keys("OK L L L L"); s.shot(p + "13chart.png"); s.keys("D D D"); s.shot(p + "14all.png"); s.keys("B D D OK"); s.shot(p + "15log.png");
    s.keys("D OK"); s.shot(p + "16entry.png"); s.keys("B B R OK"); 
    for (int q = 0; q < 4; q++) { s.shot(p + "2" + q + "ins.png"); if (s.app.maxScroll > 0) { s.keys("D D D D D D D D D"); s.shot(p + "2" + q + "insB.png"); } s.keys("R"); }
    s.keys("B R OK"); s.shot(p + "30set.png"); s.keys("D D D D D OK"); s.shot(p + "31export.png"); s.keys("OK D D D OK"); s.shot(p + "32erase.png"); s.keys("B D OK"); s.shot(p + "33about.png");
    s.keys("OK B 1200"); s.keys("OK"); s.shot(p + "34odd.png");
  } } }
