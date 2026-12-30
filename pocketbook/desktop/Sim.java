package com.t9tools.pocketbook;
import java.awt.*; import java.awt.geom.*; import java.awt.image.*; import java.io.*; import java.util.*;
/** Desktop stand-in for the phone: same app code, drawn with Java2D + Roboto. */
final class Sim implements Host {
    static final boolean NIGHT = Boolean.getBoolean("night"); static Font R, B, M;
    static { try { String d = "/usr/share/fonts/truetype/roboto/unhinted/RobotoTTF/"; R = Font.createFont(0, new File(d + "Roboto-Regular.ttf")); B = Font.createFont(0, new File(d + "Roboto-Bold.ttf")); M = Font.createFont(0, new File(d + "Roboto-Medium.ttf")); } catch (Exception e) { throw new RuntimeException(e); } }
    int W, H, t = Dates.of(2026, 12, 26); String data, field, file; boolean cam, exited, picking, reading; App app;
    Sim(int w, int h, String d) { W = w; H = h; data = d; app = calm(new App(this)); } static boolean X320 = true, FRESH; public boolean softKeys() { return X320; } static boolean BAR = true; public boolean phoneBar() { return BAR && X320; } static App calm(App a) { if (!FRESH) { if (a.guide.on()) a.guide.quit(); a.s.tour = false; a.s.coach = false; } return a; }
    public int today() { return t; } public String load() { return data; } public void save(String d) { data = d; }
    public void openEditor(String i) { field = i; } public void closeEditor() { field = null; } public void openCamera() { cam = true; reading = false; } public void closeCamera() { cam = false; } public void light() {} public void photo() { cam = false; reading = true; } public void stopReading() { reading = false; }
    public void export(String n, String c) { file = c; app.exported("Downloads as " + n); } boolean bell; public void remind(boolean on) { bell = on; } public void pickCsv() { picking = true; } int hour = 480; public int now() { return today() * 1440 + hour; } String notes = ""; public String friend() { return notes; } public void friend(String t) { notes = t; } int accent; public int accent() { return accent; } public void exit() { exited = true; } public void redraw() {}
    void type(String t) { field = t; app.typed(t); }
    /** Goes to a row of the menu on screen, wherever it is now. */
    void to(int row) { while (app.row > row) keys("U"); while (app.row < row) keys("D"); }
    void keys(String k) { for (String q : k.split(" ")) { switch (q) { case "U": one(10); break; case "D": one(11); break; case "L": one(12); break; case "R": one(13); break; case "OK": one(14); break; case "B": one(15); break; case "*": one(16); break; case "#": one(17); break; case "s1": one(20); break; case "s2": one(21); break; case "s3": one(22); break; default: for (char c : q.toCharArray()) one(c == '.' ? 16 : c - '0'); } } }
    int turn; void one(int k) { app.key(k); if (turn++ % 4 == 0) draw(); if (cam != app.scanning()) throw new IllegalStateException("camera"); if ((field != null) != app.editing()) throw new IllegalStateException("editor"); if (app.dlg == null && reading != (app.screen == App.READ)) throw new IllegalStateException("reading"); }
    void scan(String text) { keys("s1 s2"); reading = false; app.read(text); }
    BufferedImage draw() { BufferedImage im = new BufferedImage(W, H, 1); G g = new G(im); if (NIGHT) app.s.dark = true; g.B = app.s.you ? M : B; app.draw(g); if (field != null && app.dlg == null && g.measure(field, 17, false) < 205) { g.text(field, 16, 58, 17, false, app.s.dark ? Dark.INK : 0xFF000000, 0); g.rect(17 + g.measure(field, 17, false), 43, 1.5f, 19, 0xFF1B64BE); } return im; }
    void shot(String f) throws IOException { javax.imageio.ImageIO.write(draw(), "png", new File(f)); }
    static final class G implements Gfx { Font B = Sim.B;
        final Graphics2D g; final float k; final int W, H;
        G(BufferedImage im) { W = im.getWidth(); H = im.getHeight(); k = W / 240f; g = im.createGraphics(); g.scale(k, k);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON); g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); }
        void c(int c) { g.setColor(new Color(c, true)); }
        public float width() { return 240; } public float height() { return H / k; }
        public void rect(float x, float y, float w, float h, int c) { c(c); g.fill(new Rectangle2D.Float(x, y, w, h)); }
        public void round(float x, float y, float w, float h, float r, int c) { c(c); g.fill(new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2)); }
        public void outline(float x, float y, float w, float h, float r, float s, int c) { c(c); g.setStroke(new BasicStroke(s)); g.draw(new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2)); }
        public void line(float a, float b, float x, float y, float s, int c) { c(c); g.setStroke(new BasicStroke(s)); g.draw(new Line2D.Float(a, b, x, y)); }
        Path2D p(float[] p, int n) { Path2D q = new Path2D.Float(); q.moveTo(p[0], p[1]); for (int i = 1; i < n; i++) q.lineTo(p[2 * i], p[2 * i + 1]); return q; }
        public void path(float[] p, int n, float s, int c) { c(c); g.setStroke(new BasicStroke(s, 1, 1)); g.draw(p(p, n)); }
        public void fill(float[] p, int n, int c) { c(c); Path2D q = p(p, n); q.closePath(); g.fill(q); }
        public void dot(float x, float y, float r, int c) { c(c); g.fill(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r)); }
        public float measure(String s, float z, boolean b) { return (float) (b ? B : R).deriveFont(z).getStringBounds(s, g.getFontRenderContext()).getWidth(); }
        public void text(String s, float x, float y, float z, boolean b, int c, int al) { if (s.isEmpty()) return; float w = measure(s, z, b); x -= al == 1 ? w / 2 : al == 2 ? w : 0;
            if (x < -0.5 || x + w > 240.5) System.out.println("OVERFLOW: " + s); c(c); g.setFont((b ? B : R).deriveFont(z)); g.drawString(s, x, y); }
        public void clip(float x, float y, float w, float h) { g.setClip(new Rectangle2D.Float(x, y, w, h)); } public void unclip() { g.setClip(null); }
    }
}
