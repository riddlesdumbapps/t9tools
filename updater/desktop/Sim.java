package com.t9tools.updater;
import java.awt.*; import java.awt.geom.*; import java.awt.image.*; import java.io.*; import java.util.*;
/** Desktop stand-in for the phone: the same app code, drawn with Java2D and Roboto. */
final class Sim implements Host {
    static Font R, B; static final Map<String, BufferedImage> ICONS = new HashMap<>();
    static { try { String d = "/usr/share/fonts/truetype/roboto/unhinted/RobotoTTF/"; R = Font.createFont(0, new File(d + "Roboto-Regular.ttf")); B = Font.createFont(0, new File(d + "Roboto-Bold.ttf")); } catch (Exception e) { throw new RuntimeException(e); } }
    final int W, H; String data, list; long clock = 1798740000000L, checked; final Map<String, Integer> has = new HashMap<>(); final Map<String, String> ver = new HashMap<>(); final Set<String> foreign = new HashSet<>(), unfit = new HashSet<>();
    boolean metered, may = true, exited, bar, asked, settings, answered, stopped, noticesAsked; int checks; String[] started; String opened; App app;
    Sim(int w, int h) { W = w; H = h; }
    Sim go() { app = new App(this); app.resume(); return this; }
    public String load() { return data; } public void save(String d) { data = d; } public String list() { return list; } public long checked() { return checked; } public long now() { return clock; } public boolean h24() { return false; } public int accent() { return 0; }
    public int code(String p) { Integer c = has.get(p); return c == null ? 0 : c; } public String version(String p) { return ver.getOrDefault(p, "?"); } public boolean ours(String p) { return !foreign.contains(p); } public boolean fits(Catalog.Entry e) { return !unfit.contains(e.pkg); } public String self() { return "com.t9tools.updater"; }
    public void check() { checks++; } public boolean metered() { return metered; } public boolean mayInstall() { return may; } public void openMayInstall() { settings = true; } public void start(String[] p) { started = p; } public void stop() { stopped = true; } public void answer() { answered = true; } public void open(String p) { opened = p; }
    public void schedule() { } public void askNotices() { noticesAsked = true; } public void openNotices() { } public boolean softKeys() { return true; } public boolean phoneBar() { return bar; } public void exit() { exited = true; } public void redraw() { }
    void keys(String k) { for (String q : k.split(" ")) { int c; switch (q) { case "U": c = 10; break; case "D": c = 11; break; case "L": c = 12; break; case "R": c = 13; break; case "OK": c = 14; break; case "B": c = 15; break; case "*": c = 16; break; case "#": c = 17; break; case "s1": c = 20; break; case "s2": c = 21; break; case "s3": c = 22; break; default: c = Integer.parseInt(q); } app.key(c); draw(); } }
    BufferedImage draw() { BufferedImage im = new BufferedImage(W, H, 1); app.draw(new G(im)); return im; }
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
        public boolean icon(String p, float x, float y, float z, boolean grey) { BufferedImage i = ICONS.get(p); if (i == null) return false; if (grey) { BufferedImage q = new BufferedImage(i.getWidth(), i.getHeight(), 2); for (int b = 0; b < q.getHeight(); b++) for (int a = 0; a < q.getWidth(); a++) { int v = i.getRGB(a, b), l = (int) (.213 * (v >> 16 & 255) + .715 * (v >> 8 & 255) + .072 * (v & 255)); q.setRGB(a, b, v & 0xFF000000 | l * 0x10101); } i = q; } g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC); g.drawImage(i, new AffineTransform(z / i.getWidth(), 0, 0, z / i.getHeight(), x, y), null); return true; }
        public void clip(float x, float y, float w, float h) { g.setClip(new Rectangle2D.Float(x, y, w, h)); } public void unclip() { g.setClip(null); }
    }
}
