package com.t9tools.weighin;
import java.awt.*; import java.awt.geom.*; import java.awt.image.*; import java.io.*; import java.util.*;
/** Desktop stand-in for the phone: same app code, drawn with Java2D + Roboto. */
final class Sim implements Host {
    static final boolean NIGHT = Boolean.getBoolean("night");
    static Font R, B, M;
    static { try { String d = "/usr/share/fonts/truetype/roboto/unhinted/RobotoTTF/"; R = Font.createFont(0, new File(d + "Roboto-Regular.ttf")); B = Font.createFont(0, new File(d + "Roboto-Bold.ttf")); M = Font.createFont(0, new File(d + "Roboto-Medium.ttf")); } catch (Exception e) { throw new RuntimeException(e); } }
    int today = Dates.of(2026, 12, 25), W, H; String data = null, file, name; boolean exited, picking; App app;
    Sim(int w, int h) { W = w; H = h; }
    public int today() { return today; } public String load() { return data; } public void save(String d) { data = d; saves++; }
    public void export(String f, String csv, boolean share) { file = csv; name = f; app.exported("Downloads/" + f); }
    public void pickCsv() { picking = true; } boolean bell; public void remind(boolean on) { bell = on; sets++; } int hour = 480; public int now() { return today() * 1440 + hour; } String notes = ""; public String friend() { return notes; } public void friend(String t) { notes = t; } int accent; public int accent() { return accent; } int wiped, saves, sets; public void erased() { wiped++; } public void exit() { exited = true; } public void redraw() {}
    void start() { app = calm(new App(this)); } static boolean X320, FRESH; public boolean softKeys() { return X320; } static boolean BAR = true; public boolean phoneBar() { return BAR && X320; } static App calm(App a) { if (!FRESH && a.guide.on()) { a.guide.quit(); a.s.tour = false; } if (!FRESH) a.s.offered = true; return a; }
    /** Goes to a row of the menu on screen, wherever it is now. */
    void to(int row) { while (app.row > row) keys("U"); while (app.row < row) keys("D"); }
    void keys(String k) { for (String t : k.split(" ")) { int c;
        switch (t) { case "U": c = App.UP; break; case "D": c = App.DOWN; break; case "L": c = App.LEFT; break; case "R": c = App.RIGHT; break; case "OK": c = App.OK; break; case "B": c = App.BACK; break; case "*": c = App.POINT; break; case "s1": c = 20; break; case "s2": c = 21; break; case "s3": c = 22; break;
            default: for (char q : t.toCharArray()) { app.key(q - '0'); shotSafe(); } continue; } app.key(c); shotSafe(); } }
    void shotSafe() { draw(); }
    BufferedImage draw() { BufferedImage im = new BufferedImage(W, H, 1); G g = new G(im); if (NIGHT) app.s.dark = true; g.B = app.s.you ? M : B; app.draw(g); return im; }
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
    /** 95 days: true loss of .16 lb/day from 212 lb, weekend bump, daily noise, a few missed days. */
    static String demo(int today, int days, double from, double perDay, long seed, boolean settings) {
        Random r = new Random(seed); StringBuilder b = new StringBuilder("date,weight_lb\n");
        for (int i = days; i >= 1; i--) { if (r.nextInt(12) == 0) continue; int d = today - i, w = Dates.dow(d); b.append(Dates.iso(d)).append(String.format(",%.1f\n", from + perDay * (days - i) + (w == 0 || w == 1 ? 0.8 : w > 3 && w < 6 ? -0.4 : 0) + r.nextGaussian() * 0.9)); }
        if (settings) b.append("#setup,1\n#height_cm,180.34\n#goal_kg,83.9146\n#start_kg,96.1616\n"); return b.toString();
    }
}
