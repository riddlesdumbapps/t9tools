package com.t9tools.todo;
public class Shots { public static void main(String[] a) throws Exception {
  for (int[] z : new int[][]{{480, 806}, {240, 296}}) { String p = a[0] + "/" + z[0] + "_"; Sim s = new Sim(z[0], z[1]);
    s.shot(p + "00empty.png"); s.keys("*"); s.type("Mi"); s.shot(p + "01type.png"); s.keys("D OK"); s.shot(p + "02added.png");
    for (String x : new String[]{"eggs", "bread", "2 lb ground beef", "bananas", "coffee filters", "toilet paper", "birthday card for Mom (the funny kind)"}) { s.keys("*"); s.type(x); s.keys("OK"); }
    s.keys("U U U U U U U OK D OK D D"); s.shot(p + "03list.png"); s.app.resume(); s.shot(p + "04tidy.png"); s.keys("#"); s.shot(p + "05share.png"); s.keys("U OK"); s.shot(p + "06done.png"); s.keys("OK D OK"); System.out.println("-----\n" + s.sent + "\n----- parts " + Message.parts(s.sent));
    s.keys("0"); s.shot(p + "07menu.png"); s.keys("B");
    Sim o = new Sim(z[0], z[1]); o.add("call the plumber"); o.keys("#"); o.shot(p + "08one.png");
    s.app.received("Here is my list titled Hardware store\n\n1. Screws\n2. Wood glue\n\nLet me know when any of these items are completed"); s.shot(p + "11add.png"); s.keys("R OK B D D #"); s.shot(p + "12lists.png"); s.keys("D D D D D D OK"); s.shot(p + "13about.png"); } } }
