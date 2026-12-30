package com.t9tools.pocketbook;
import java.awt.image.*; import java.io.*;
public class Icon {
  static java.awt.geom.Area r(double x, double y, double w, double h, double c) { return new java.awt.geom.Area(new java.awt.geom.RoundRectangle2D.Double(x, y, w, h, c, c)); }
  static java.awt.geom.Area note() { java.awt.geom.Area a = r(40, 20, 150, 200, 34); a.subtract(r(66, 20, 12, 200, 0)); a.subtract(r(130, 88, 90, 64, 24)); a.add(r(144, 102, 76, 36, 20)); return a; } public static void main(String[] a) throws Exception { String[] n = {"mdpi", "hdpi", "xhdpi", "xxhdpi"}; int[] s = {48, 72, 96, 144};
  for (int i = 0; i < 4; i++) { BufferedImage im = new BufferedImage(s[i], s[i], 2); Sim.G g = new Sim.G(im); g.round(8, 8, 224, 224, 46, 0xFF1B64BE);
    g.round(58, 46, 124, 148, 14, 0xFFFFFFFF); g.round(58, 46, 30, 148, 14, 0xFF7ED08A); g.rect(76, 46, 12, 148, 0xFF7ED08A); g.round(150, 104, 44, 32, 10, 0xFF0F3F7D); g.dot(166, 120, 7, 0xFFFFFFFF);
    g.text("$", 121, 143, 66, true, 0xFF0B7A20, Gfx.CENTER);
    new File("res/mipmap-" + n[i]).mkdirs(); javax.imageio.ImageIO.write(im, "png", new File("res/mipmap-" + n[i] + "/icon.png"));
    int q = s[i] / 2; im = new BufferedImage(q, q, 2); g = new Sim.G(im); g.g.fill(note()); new File("res/drawable-" + n[i]).mkdirs(); javax.imageio.ImageIO.write(im, "png", new File("res/drawable-" + n[i] + "/note.png")); } } }
