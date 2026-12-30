package com.t9tools.nutrition;
import java.io.*; import java.nio.*; import java.nio.channels.*; import java.util.*;
public class Try { static Pack open(String f) throws IOException { FileChannel c = new RandomAccessFile(f, "r").getChannel(); return new Pack(c.map(FileChannel.MapMode.READ_ONLY, 0, c.size())); }
  public static void main(String[] a) throws Exception { Pack ca = open("assets/ca.pack"), us = open("assets/us.pack");
    for (String q : a) { List<Pack.Hit> h = new ArrayList<>(); long t = System.nanoTime(); ca.search(q, 30, 10, h, null); long t2 = System.nanoTime(); us.search(q, 30, 0, h, null); Collections.sort(h); System.out.printf("== %s  %d+%d ms%n", q, (t2 - t) / 1000000, (System.nanoTime() - t2) / 1000000); for (int i = 0; i < Math.min(7, h.size()); i++) { Food f = h.get(i).pack.get(h.get(i).i); System.out.println("   " + h.get(i).score + " " + f.title() + " | " + f.kcal + " " + f.portion + f.grams); } } } }
