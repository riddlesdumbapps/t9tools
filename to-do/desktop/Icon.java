package com.t9tools.todo;
import java.awt.image.*; import java.io.*;
public class Icon { public static void main(String[] a) throws Exception { String[] n = {"mdpi", "hdpi", "xhdpi", "xxhdpi"}; int[] s = {48, 72, 96, 144};
  for (int i = 0; i < 4; i++) { BufferedImage im = new BufferedImage(s[i], s[i], 2); Sim.G g = new Sim.G(im);
    g.round(8, 8, 224, 224, 46, 0xFF1B64BE); g.round(48, 36, 144, 168, 22, 0xFFFFFFFF);
    for (int q = 0; q < 3; q++) { float y = 60 + q * 46; if (q < 2) { g.round(64, y, 32, 32, 8, 0xFF0B7A20); g.path(new float[]{71, y + 16, 78, y + 23, 89, y + 10}, 3, 6, 0xFFFFFFFF); } else g.outline(66, y + 2, 28, 28, 7, 5, 0xFF111111); g.round(110, y + 11, 64, 10, 5, q < 2 ? 0xFFB0B0B0 : 0xFF111111); }
    javax.imageio.ImageIO.write(im, "png", new File("res/mipmap-" + n[i] + "/icon.png")); } } }
