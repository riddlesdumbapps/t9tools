package com.t9tools.sidekick;
import java.awt.image.*; import java.io.*;
public class Icon { public static void main(String[] a) throws Exception { String[] n = {"mdpi", "hdpi", "xhdpi", "xxhdpi"}; int[] s = {48, 72, 96, 144};
  for (int i = 0; i < 4; i++) { BufferedImage im = new BufferedImage(s[i], s[i], 2); Sim.G g = new Sim.G(im);
    g.round(8, 8, 224, 224, 46, 0xFF1B64BE); g.round(44, 52, 152, 112, 30, 0xFFFFFFFF); g.fill(new float[]{70, 150, 70, 200, 118, 158}, 3, 0xFFFFFFFF);
    for (int q = 0; q < 3; q++) g.dot(84 + q * 36, 108, 11, q == 0 ? 0xFF257DE0 : q == 1 ? 0xFFF47230 : 0xFF6A4CE2);
    javax.imageio.ImageIO.write(im, "png", new File("res/mipmap-" + n[i] + "/icon.png")); } } }
