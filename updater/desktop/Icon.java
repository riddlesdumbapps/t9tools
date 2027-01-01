package com.t9tools.updater;
import java.awt.image.*; import java.io.*;
/** Draws the app's icon: a keypad key with an arrow coming down into it. */
public class Icon { public static void main(String[] a) throws Exception { String[] n = {"mdpi", "hdpi", "xhdpi", "xxhdpi"}; int[] s = {48, 72, 96, 144};
  for (int i = 0; i < 4; i++) { BufferedImage im = new BufferedImage(s[i], s[i], 2); Sim.G g = new Sim.G(im); g.round(8, 8, 224, 224, 46, 0xFF14181F); g.round(44, 44, 152, 152, 34, 0xFFF7C325);
    int k = 0xFF14181F; g.line(120, 66, 120, 132, 17, k); g.path(new float[]{90, 106, 120, 136, 150, 106}, 3, 17, k); g.line(84, 168, 156, 168, 17, k); new File("res/mipmap-" + n[i]).mkdirs(); javax.imageio.ImageIO.write(im, "png", new File("res/mipmap-" + n[i] + "/icon.png"));
    im = new BufferedImage(s[i] / 2, s[i] / 2, 2); g = new Sim.G(im); g.line(120, 30, 120, 150, 26, -1); g.path(new float[]{66, 100, 120, 154, 174, 100}, 3, 26, -1); g.line(50, 206, 190, 206, 26, -1); new File("res/drawable-" + n[i]).mkdirs(); javax.imageio.ImageIO.write(im, "png", new File("res/drawable-" + n[i] + "/note.png")); } } }
