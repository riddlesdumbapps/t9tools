package com.t9tools.nutrition;
import java.awt.image.*; import java.io.*;
public class Icon { public static void main(String[] a) throws Exception { String[] n = {"mdpi", "hdpi", "xhdpi", "xxhdpi"}; int[] s = {48, 72, 96, 144};
  for (int i = 0; i < 4; i++) { BufferedImage im = new BufferedImage(s[i], s[i], 2); Sim.G g = new Sim.G(im); g.round(8, 8, 224, 224, 46, 0xFF1B64BE);
    g.dot(120, 138, 62, 0xFFFFFFFF); g.dot(92, 128, 46, 0xFFFFFFFF); g.dot(148, 128, 46, 0xFFFFFFFF); g.path(new float[]{120, 96, 122, 74, 130, 58}, 3, 9, 0xFFFFFFFF); g.fill(new float[]{130, 74, 142, 54, 168, 48, 160, 70, 142, 78}, 5, 0xFF7ED08A);
    float[] w = {6, 3, 9, 3, 5, 10, 4, 6}; float x = 80; for (float q : w) { g.rect(x, 112, q, 50, 0xFF0B7A20); x += q + 5; }
    javax.imageio.ImageIO.write(im, "png", new File("res/mipmap-" + n[i] + "/icon.png"));
    int q = s[i] / 2; im = new BufferedImage(q, q, 2); g = new Sim.G(im); g.dot(120, 146, 74, 0xFFFFFFFF); g.dot(84, 134, 56, 0xFFFFFFFF); g.dot(156, 134, 56, 0xFFFFFFFF); g.path(new float[]{120, 92, 122, 62, 132, 40}, 3, 14, 0xFFFFFFFF); g.fill(new float[]{136, 66, 150, 38, 188, 28, 176, 60, 152, 72}, 5, 0xFFFFFFFF); new File("res/drawable-" + n[i]).mkdirs(); javax.imageio.ImageIO.write(im, "png", new File("res/drawable-" + n[i] + "/note.png")); } } }
