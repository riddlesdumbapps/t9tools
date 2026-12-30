package com.t9tools.weighin;
import java.awt.image.*; import java.io.*;
public class Icon {
  static java.awt.geom.Area r(double x, double y, double w, double h, double c) { return new java.awt.geom.Area(new java.awt.geom.RoundRectangle2D.Double(x, y, w, h, c, c)); } public static void main(String[] a) throws Exception { String[] n = {"mdpi", "hdpi", "xhdpi", "xxhdpi"}; int[] s = {48, 72, 96, 144};
  for (int i = 0; i < 4; i++) { BufferedImage im = new BufferedImage(s[i], s[i], 2); Sim.G g = new Sim.G(im); // 240-unit square
    g.round(8, 8, 224, 224, 46, 0xFF1B64BE); g.round(44, 44, 152, 152, 26, 0xFFFFFFFF);
    g.round(72, 62, 96, 50, 14, 0xFF111111);
    for (int q = 0; q < 5; q++) { double t = Math.PI * (0.18 + 0.16 * q); g.line(120 - (float) Math.cos(t) * 34, 114 - (float) Math.sin(t) * 34, 120 - (float) Math.cos(t) * 43, 114 - (float) Math.sin(t) * 43, 5, 0xFFFFFFFF); }
    g.line(120, 108, 137, 78, 7, 0xFFF47230);
    g.path(new float[]{70, 142, 100, 152, 132, 164, 170, 174}, 4, 10, 0xFF257DE0);
    javax.imageio.ImageIO.write(im, "png", new File("res/mipmap-" + n[i] + "/icon.png"));
    int q = s[i] / 2; im = new BufferedImage(q, q, 2); g = new Sim.G(im); java.awt.geom.Area f = r(26, 26, 188, 188, 60); f.subtract(r(62, 56, 116, 66, 26)); java.awt.geom.Path2D.Double p = new java.awt.geom.Path2D.Double(); p.moveTo(112, 118); p.lineTo(142, 66); p.lineTo(156, 74); p.lineTo(128, 122); p.closePath(); f.add(new java.awt.geom.Area(p)); g.g.setColor(java.awt.Color.WHITE); g.g.fill(f); new File("res/drawable-" + n[i]).mkdirs(); javax.imageio.ImageIO.write(im, "png", new File("res/drawable-" + n[i] + "/note.png")); } } }
