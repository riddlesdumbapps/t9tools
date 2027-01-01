package com.t9tools.updater;
import java.awt.*; import java.awt.geom.*; import java.awt.image.*; import java.io.*; import java.util.*;
/** Desktop stand-in for the phone: the same app code, drawn with Java2D and Roboto. */
final class Sim implements Host {
    static final Font[] F = new Font[4]; static String PICS; static final Map<String, BufferedImage> KEPT = new HashMap<>(); static boolean offline;
    static { try { String[] n = {"text", "bold", "wide", "game"}; for (int i = 0; i < 4; i++) F[i] = Font.createFont(0, new File("assets/" + n[i] + ".ttf")); } catch (Exception e) { throw new RuntimeException(e); } }
    final int W, H; String data, list, betas; long clock = 1798740000000L, checked; final Map<String, Integer> has = new HashMap<>(); final Map<String, String> ver = new HashMap<>(); final Set<String> foreign = new HashSet<>(), unfit = new HashSet<>();
    boolean metered, may = true, exited, bar, asked, settings, answered, stopped, noticesAsked; int checks; String[] started; String opened; App app;
    Sim(int w, int h) { W = w; H = h; }
    Sim go() { app = new App(this); app.resume(); return this; }
    public String load() { return data; } public void save(String d) { data = d; } public String list() { return list; } public String betas() { return betas; } public long checked() { return checked; } public long now() { return clock; } public boolean h24() { return false; } long ticks; public long tick() { return ticks += 40; }
    public int code(String p) { Integer c = has.get(p); return c == null ? 0 : c; } public String version(String p) { return ver.getOrDefault(p, "?"); } public boolean ours(String p) { return !foreign.contains(p); } public boolean fits(Catalog.Entry e) { return !unfit.contains(e.pkg); } public String self() { return "com.t9tools.updater"; }
    public void check() { checks++; } public boolean metered() { return metered; } public boolean mayInstall() { return may; } public void openMayInstall() { settings = true; } public void start(String[] p) { started = p; } public void stop() { stopped = true; } public void answer() { answered = true; } public void open(String p) { opened = p; }
    public void schedule() { } public void askNotices() { noticesAsked = true; } public void openNotices() { } public boolean softKeys() { return true; } public boolean phoneBar() { return bar; } public void exit() { exited = true; } public void redraw() { }
    void keys(String k) { for (String q : k.split(" ")) { int c; switch (q) { case "U": c = 10; break; case "D": c = 11; break; case "L": c = 12; break; case "R": c = 13; break; case "OK": c = 14; break; case "B": c = 15; break; case "*": c = 16; break; case "#": c = 17; break; case "s1": c = 20; break; case "s2": c = 21; break; case "s3": c = 22; break; default: c = Integer.parseInt(q); } app.key(c); still(); } }
    /** Lets everything glide to where it belongs without really drawing, then draws that, or doesn't. */
    void still() { G g = new G(SMALL); g.H = H; g.k = W / 240f; g.quiet = true; int n = 0; do app.draw(g); while (app.moving && n++ < 200); if (n > 190) throw new RuntimeException("never stands still"); } private static final BufferedImage SMALL = new BufferedImage(240, 8, 1);
    BufferedImage draw() { still(); BufferedImage im = new BufferedImage(W, H, 1); app.draw(new G(im)); return im; }
    void shot(String f) throws IOException { javax.imageio.ImageIO.write(draw(), "png", new File(f)); }
    static final class G implements Gfx {
        final Graphics2D g; float k; int W, H; boolean quiet;
        G(BufferedImage im) { W = im.getWidth(); H = im.getHeight(); k = W / 240f; g = im.createGraphics(); g.scale(k, k);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON); g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); }
        private static final Map<Integer, Font> FONTS = new HashMap<>(); static Font font(int b, float z) { return FONTS.computeIfAbsent(b * 100000 + Math.round(z * 100), q -> F[b].deriveFont(z)); }
        void c(int c) { g.setColor(new Color(c, true)); }
        public float width() { return 240; } public float height() { return H / k; }
        public void rect(float x, float y, float w, float h, int c) { if (quiet) return; c(c); g.fill(new Rectangle2D.Float(x, y, w, h)); }
        public void fade(float x, float y, float w, float h, int a, int b) { if (quiet) return; g.setPaint(new GradientPaint(0, y, new Color(a, true), 0, y + h, new Color(b, true))); g.fill(new Rectangle2D.Float(x, y, w, h)); }
        public void round(float x, float y, float w, float h, float r, int c) { if (quiet) return; c(c); g.fill(new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2)); }
        public void outline(float x, float y, float w, float h, float r, float s, int c) { if (quiet) return; c(c); g.setStroke(new BasicStroke(s)); g.draw(new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2)); }
        public void line(float a, float b, float x, float y, float s, int c) { if (quiet) return; c(c); g.setStroke(new BasicStroke(s)); g.draw(new Line2D.Float(a, b, x, y)); }
        Path2D p(float[] p, int n) { Path2D q = new Path2D.Float(); q.moveTo(p[0], p[1]); for (int i = 1; i < n; i++) q.lineTo(p[2 * i], p[2 * i + 1]); return q; }
        public void path(float[] p, int n, float s, int c) { if (quiet) return; c(c); g.setStroke(new BasicStroke(s, 1, 1)); g.draw(p(p, n)); }
        public void dot(float x, float y, float r, int c) { if (quiet) return; c(c); g.fill(new Ellipse2D.Float(x - r, y - r, 2 * r, 2 * r)); }
        public float measure(String s, float z, int b) { return (float) font(b, z).getStringBounds(s, g.getFontRenderContext()).getWidth(); }
        public void text(String s, float x, float y, float z, int b, int c, int al) { if (s.isEmpty()) return; float w = measure(s, z, b); x -= al == 1 ? w / 2 : al == 2 ? w : 0;
            if (x < -0.5 || x + w > 240.5) System.out.println("OVERFLOW: " + s); if (quiet) return; c(c); g.setFont(font(b, z)); g.drawString(s, x, y); }
        public boolean photo(String n, float x, float y, float w, float h, float r) {
            if (offline && !n.equals("lid")) return false; if (quiet) return true; BufferedImage i = KEPT.get(n); if (i == null) try { KEPT.put(n, i = javax.imageio.ImageIO.read(new File(PICS, n.replace(".webp", "") + ".png"))); } catch (IOException e) { throw new RuntimeException(n); }
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); Shape old = g.getClip(); if (r > 0) g.clip(new RoundRectangle2D.Float(x, y, w, h, 2 * r, 2 * r)); BufferedImage q = i; while (q.getWidth() >= w * k * 2) { BufferedImage z = new BufferedImage(q.getWidth() / 2, q.getHeight() / 2, 2); Graphics2D t = z.createGraphics(); t.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR); t.drawImage(q, 0, 0, z.getWidth(), z.getHeight(), null); q = z; }
            g.drawImage(q, new AffineTransform(w / q.getWidth(), 0, 0, h / q.getHeight(), x, y), null); g.setClip(old); return true; }
        public void clip(float x, float y, float w, float h) { g.setClip(new Rectangle2D.Float(x, y, w, h)); } public void unclip() { g.setClip(null); }
    }
}
