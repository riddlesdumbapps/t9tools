package com.t9tools.todo;
import java.awt.*; import java.awt.geom.*; import java.awt.image.*; import java.io.*; import java.util.*;
/** Desktop stand-in for the phone: same app code, drawn with Java2D + Roboto. */
final class Sim implements Host {
    static final boolean NIGHT = Boolean.getBoolean("night");
    static Font R, B;
    static { try { String d = "/usr/share/fonts/truetype/roboto/unhinted/RobotoTTF/"; R = Font.createFont(0, new File(d + "Roboto-Regular.ttf")); B = Font.createFont(0, new File(d + "Roboto-Bold.ttf")); } catch (Exception e) { throw new RuntimeException(e); } }
    int W, H; String data, sent, clip, field; long t = 1000; boolean exited, fail; App app;
    Sim(int w, int h) { W = w; H = h; app = calm(new App(this)); } static boolean X320, FRESH; public boolean softKeys() { return X320; } static boolean BAR = true; public boolean phoneBar() { return BAR && X320; } static App calm(App a) { if (!FRESH && a.guide.on()) { a.guide.quit(); a.s.tour = false; } return a; }
    public String load() { return data; } public void save(String d) { data = d; } public long millis() { return t; } long clock = java.util.Date.UTC(126, 11, 30, 18, 20, 0); static boolean H24; boolean asked, opened; public long now() { return clock; } public boolean h24() { return H24; } public int accent() { return 0; } public void askNotices() { asked = true; } public void openNotices() { opened = true; }
    public boolean text(String m) { sent = m; return !fail; } public boolean shareElsewhere(String m) { sent = m; return !fail; }
    public void copy(String m) { clip = m; } public String paste() { return clip; }
    public void openEditor(String i) { field = i; } public void closeEditor() { field = null; } public void exit() { exited = true; } public void redraw() {}
    void type(String s) { if (field == null) throw new IllegalStateException("no editor"); field += s; app.typed(field); draw(); }
    void add(String... v) { for (String x : v) { keys("*"); type(x); keys("OK"); if (field != null || app.screen != App.LIST) throw new IllegalStateException("still typing"); } }
    void keys(String k) { for (String q : k.split(" ")) { int c; switch (q) { case "U": c = 10; break; case "D": c = 11; break; case "L": c = 12; break; case "R": c = 13; break; case "OK": c = 14; break; case "B": c = 15; break; case "*": c = 16; break; case "#": c = 17; break; case "s1": c = 20; break; case "s2": c = 21; break; case "s3": c = 22; break; default: c = Integer.parseInt(q); } t += 400; app.key(c); draw(); } }
    BufferedImage draw() { BufferedImage im = new BufferedImage(W, H, 1); G g = new G(im); if (NIGHT) app.s.look = 1; app.draw(g); if (field != null && g.measure(field, 17, false) < 205) { g.text(field, 16, 58, 17, false, app.ink(), 0); g.rect(17 + g.measure(field, 17, false), 43, 1.5f, 19, 0xFF1B64BE); } return im; }
    void shot(String f) throws IOException { javax.imageio.ImageIO.write(draw(), "png", new File(f)); }
    static final class G implements Gfx {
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
