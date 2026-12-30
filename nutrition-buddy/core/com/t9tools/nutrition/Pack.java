package com.t9tools.nutrition;

import java.io.*;
import java.nio.*;
import java.util.*;

/**
 * The offline food list: one file, read in place without loading it into memory.
 * Header, then columns sorted by barcode (found by binary search), then the text, one byte per letter.
 * Foods with no barcode (bananas, rice...) sit at the front with negative codes.
 */
final class Pack {
    static final int MAGIC = 0x4e425031, COLS = 9;
    final int count, built, textLen, plain;      // plain: how many foods have no barcode. They come first
    private final ByteBuffer b;
    private final int offAt, colAt, textAt;

    Pack(ByteBuffer raw) throws IOException {
        b = raw.duplicate(); b.order(ByteOrder.BIG_ENDIAN);
        if (b.limit() < 16 || b.getInt(0) != MAGIC) throw new IOException("not a food list");
        count = b.getInt(4); built = b.getInt(8); textLen = b.getInt(12);
        offAt = 16 + count * 8; colAt = offAt + count * 4; textAt = colAt + count * COLS * 2;
        if (count < 1 || (long) textAt + textLen != b.limit()) throw new IOException("food list is incomplete");
        int lo = 0, hi = count; while (lo < hi) { int m = (lo + hi) >>> 1; if (code(m) < 0) lo = m + 1; else hi = m; } plain = lo;
    }
    private long code(int i) { return b.getLong(16 + i * 8); }
    private int off(int i) { return i >= count ? textLen : b.getInt(offAt + i * 4); }
    private int col(int c, int i) { return b.getShort(colAt + (c * count + i) * 2) & 0xffff; }
    private float val(int c, int i, float div) { int v = col(c, i); return v == 0xffff ? Float.NaN : v / div; }

    int find(long code) {
        int lo = 0, hi = count - 1;
        while (lo <= hi) { int m = (lo + hi) >>> 1; long c = code(m); if (c < code) lo = m + 1; else if (c > code) hi = m - 1; else return m; }
        return -1;
    }
    Food get(int i) {
        Food f = new Food();
        long c = code(i); f.code = Math.max(0, c);
        int a = off(i), n = off(i + 1) - a; byte[] t = new byte[n];
        ByteBuffer d = b.duplicate(); d.position(textAt + a); d.get(t);
        String s; try { s = new String(t, "ISO-8859-1"); } catch (UnsupportedEncodingException e) { throw new RuntimeException(e); }
        String[] p = s.split("\t", -1);
        f.name = c < 0 ? p[0].replace(", NFS", "").replace(", NS as to", ", any") : p[0]; if (p.length > 1) f.brand = p[1];
        int fl = col(1, i); f.ml = (fl & 1) != 0;
        f.kcal = val(2, i, 10); f.protein = val(3, i, 100); f.carbs = val(4, i, 100); f.fat = val(5, i, 100);
        f.fiber = val(6, i, 100); f.sugar = val(7, i, 100); f.sodium = val(8, i, 1);
        float g = col(0, i) / 10f;
        if (g > 0) f.portion(p.length > 2 && !p[2].isEmpty() ? p[2] : "1 serving", g);
        if (p.length > 3) for (String x : p[3].split("\\|")) { int k = x.indexOf('='); if (k > 0) try { f.portion(x.substring(k + 1), Float.parseFloat(x.substring(0, k))); } catch (NumberFormatException e) { /* skip */ } }
        if (c < 0) usual(f);
        return f;
    }
    /** Puts the size people most likely mean first: a medium one, a cup, a whole one; fluid ounces and inches last. */
    private static void usual(Food f) {
        int best = 0, top = -99;
        for (int k = 0; k < f.portion.size(); k++) {
            String p = f.portion.get(k).toLowerCase(Locale.US);
            int s = p.startsWith("1 medium") ? 9 : p.startsWith("1 cup (8 fl") ? 8 : p.contains("fl oz") || p.contains("inch") || p.contains("thin") || p.contains("extra") || p.contains("quarter") ? -5 : p.startsWith("1 cup") ? 4 : p.startsWith("1 serving") ? 0 : 5;
            if (f.grams.get(k) > 500) s -= 12;      // a whole pizza is rarely one helping
            if (s > top) { top = s; best = k; }
        }
        if (best > 0) { f.portion.add(0, f.portion.remove(best)); f.grams.add(0, f.grams.remove(best)); }
    }

    // ---- search
    static final class Hit implements Comparable<Hit> {
        final Pack pack; final int i, score;
        Hit(Pack p, int i, int s) { pack = p; this.i = i; score = s; }
        @Override public int compareTo(Hit o) { return score != o.score ? o.score - score : i - o.i; }
    }
    interface Cancel { boolean stop(); }
    private static final byte[] FOLD = new byte[256];
    static {
        String from = "\u00e0\u00e1\u00e2\u00e3\u00e4\u00e5\u00e7\u00e8\u00e9\u00ea\u00eb\u00ec\u00ed\u00ee\u00ef\u00f1\u00f2\u00f3\u00f4\u00f5\u00f6\u00f9\u00fa\u00fb\u00fc\u00fd\u00ff", to = "aaaaaaceeeeiiiinooooouuuuyy";
        for (int i = 0; i < 256; i++) {
            char c = Character.toLowerCase((char) i); int k = from.indexOf(c); if (k >= 0) c = to.charAt(k);
            FOLD[i] = (byte) (c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '%' || c == '\t' ? c : c == '\'' ? '\'' : ' ');
        }
    }
    static String fold(String s) {
        StringBuilder r = new StringBuilder();
        for (char c : latin(s).toCharArray()) { char f = (char) (FOLD[c & 255] & 255); r.append(f == '\t' ? ' ' : f); }
        return r.toString().replaceAll(" +", " ").trim();
    }
    /** Every word typed must start a word in the name or brand. */
    void search(String query, int max, int bonus, List<Hit> out, Cancel cancel) { search(query, max, bonus, out, cancel, textLen); }
    /** Only the everyday foods without a barcode, which is a small part of the list. */
    void searchPlain(String query, int max, List<Hit> out) { if (plain > 0) search(query, max, 0, out, null, off(plain)); }
    private void search(String query, int max, int bonus, List<Hit> out, Cancel cancel, int len) {
        String q = fold(query); if (q.length() < 2) return;
        String[] words = q.split(" "); int longest = 0;
        for (int i = 1; i < words.length; i++) if (words[i].length() > words[longest].length()) longest = i;
        byte[] w = bytes(words[longest]); byte[] buf = new byte[1 << 16];
        PriorityQueue<Hit> best = new PriorityQueue<Hit>(max + 1, Collections.reverseOrder());
        ByteBuffer d = b.duplicate(); int lastRec = -1;
        for (int at = 0; at < len; at += buf.length - 256) {
            if (cancel != null && cancel.stop()) return;
            int n = Math.min(buf.length, len - at); d.position(textAt + at); d.get(buf, 0, n);
            int stop = Math.min(n - w.length, buf.length - 257);
            byte first = w[0]; boolean start = at == 0;
            for (int i = 0; i <= stop; i++) {
                byte c = FOLD[buf[i] & 255];
                if (c == first && start || c == first && i == 0) {
                    int k = 1; while (k < w.length && FOLD[buf[i + k] & 255] == w[k]) k++;
                    if (k == w.length) {
                        int rec = record(at + i);
                        if (rec != lastRec) { lastRec = rec; int sc = score(rec, words, q); if (sc > -1000) { best.add(new Hit(this, rec, sc + bonus)); if (best.size() > max) best.poll(); } }
                    }
                }
                start = c == ' ' || c == '\t' || c == '\n';
            }
        }
        out.addAll(best);
    }
    private int record(int off) {
        int lo = 0, hi = count - 1;
        while (lo < hi) { int m = (lo + hi + 1) >>> 1; if (off(m) <= off) lo = m; else hi = m - 1; }
        return lo;
    }
    private int score(int i, String[] words, String q) {
        int a = off(i), n = Math.min(off(i + 1) - a, 200); byte[] t = new byte[n];
        ByteBuffer d = b.duplicate(); d.position(textAt + a); d.get(t);
        StringBuilder nm = new StringBuilder(" "), br = new StringBuilder(" "); int tab = 0;
        for (byte x : t) { char c = (char) FOLD[x & 255]; if (c == '\t') { if (++tab == 2) break; } else (tab == 0 ? nm : br).append(c); }
        String name = nm.toString(), brand = br.toString(); int sc = 0;
        for (int k = 0; k < words.length; k++) {
            int p = name.indexOf(" " + words[k]);
            if (p >= 0) { int e = p + 1 + words[k].length(); String rest = name.substring(e); sc += p == 0 ? 30 : 12; if (rest.isEmpty() || rest.startsWith(" ") || rest.startsWith("s ") || rest.equals("s")) sc += 14; }
            else if (brand.contains(" " + words[k])) sc += 8;
            else return -1000;
        }
        if (name.startsWith(" " + q)) sc += 15;
        if (col(6, i) == 0xffff && col(4, i) > 100) sc -= 32;      // no fibre on record: net carbs would look too high
        if (code(i) < 0) { sc += 22; if (name.contains(" raw")) sc += 8; }
        return sc - Math.min(60, name.length()) / 2;
    }

    // ---- text clean-up
    static byte[] bytes(String s) { try { return s.getBytes("ISO-8859-1"); } catch (UnsupportedEncodingException e) { throw new RuntimeException(e); } }
    static String latin(String s) {
        if (s == null) return "";
        s = s.replace('\u2019', '\'').replace('\u2018', '\'').replace('\u201c', '"').replace('\u201d', '"').replace("\u0153", "oe").replace("\u0152", "Oe").replace('\u2013', '-').replace('\u2014', '-').replace("&quot;", "\"").replace("&amp;", "&").replace("&#39;", "'").replace("\u2122", "").replace("\u00ae", "");
        StringBuilder r = new StringBuilder(s.length());
        for (char c : s.toCharArray()) r.append(c < 32 || c == 0xa0 ? ' ' : c < 256 ? c : ' ');
        return r.toString().replaceAll(" +", " ").trim();
    }
    /** "GREEK YOGURT" becomes "Greek Yogurt"; mixed case is left alone. */
    static String calm(String s) {
        if (s.length() < 4 || !s.equals(s.toUpperCase(Locale.US)) || s.equals(s.toLowerCase(Locale.US))) return s;
        StringBuilder r = new StringBuilder(); boolean up = true;
        for (char c : s.toCharArray()) { r.append(up ? c : Character.toLowerCase(c)); up = !(Character.isLetterOrDigit(c) || c == '\''); }
        return r.toString();
    }

    /** Builds a pack. Rows must arrive sorted: foods with no barcode first, then by barcode. */
    static final class Writer implements Closeable {
        private long[] code; private int[] off; private short[][] col = new short[COLS][];
        private int n, len; private final OutputStream text; private final File tmp;
        Writer(File tmp, int guess) throws IOException {
            this.tmp = tmp; text = new BufferedOutputStream(new FileOutputStream(tmp), 1 << 16);
            code = new long[guess]; off = new int[guess]; for (int i = 0; i < COLS; i++) col[i] = new short[guess];
        }
        private static short u(double v, double mul) { return Double.isNaN(v) || v < 0 ? (short) 0xffff : (short) Math.min(65000, Math.round(v * mul)); }
        /** False when the row is left out because its numbers can't be right. */
        boolean add(long barcode, String name, String brand, String serving, double servingSize, boolean ml, double kcal, double p, double c, double f, double fiber, double sugar, double sodium, String portions) throws IOException {
            name = calm(latin(name)).replace('\t', ' '); brand = calm((latin(brand) + " ,").split(",")[0].trim());
            if (name.length() < 2 || Double.isNaN(kcal + p + c + f) || kcal < 0 || kcal > 905 || p + c + f > 106) return false;
            double sum = 4 * p + 4 * c + 9 * f;
            if (kcal > 30 && sum < kcal * 0.15 && sum < 5 && barcode >= 0 && !name.toLowerCase(Locale.US).matches(".*(wine|vodka|rum|gin|whisk|liqueur|beer|spirit).*")) return false;
            if (kcal < 1 && sum > 40) return false;
            long k = barcode > 0 ? barcode : -1000000 + n;
            if (n > 0 && k <= code[n - 1]) return false;
            if (n == code.length) { int m = n * 3 / 2 + 16; code = Arrays.copyOf(code, m); off = Arrays.copyOf(off, m); for (int i = 0; i < COLS; i++) col[i] = Arrays.copyOf(col[i], m); }
            if (name.length() > 90) name = name.substring(0, 90).trim();
            if (brand.length() > 30) brand = brand.substring(0, 30).trim();
            serving = latin(serving); if (serving.length() > 40 || serving.matches("[0-9. ]*(g|ml|G|ML)")) serving = "";
            if (Double.isNaN(servingSize) || servingSize <= 0 || servingSize > 1500) { servingSize = 0; serving = ""; }
            code[n] = k; off[n] = len;
            col[0][n] = (short) Math.round(servingSize * 10); col[1][n] = (short) (ml ? 1 : 0);
            col[2][n] = u(kcal, 10); col[3][n] = u(p, 100); col[4][n] = u(c, 100); col[5][n] = u(f, 100); col[6][n] = u(fiber, 100); col[7][n] = u(sugar, 100); col[8][n] = u(sodium, 1);
            String t = name + "\t" + brand + "\t" + serving + (portions == null || portions.isEmpty() ? "" : "\t" + latin(portions));
            byte[] x = bytes(t); text.write(x); len += x.length; n++;
            return true;
        }
        /** For when it's given up halfway. */
        @Override public void close() throws IOException { text.close(); }
        int finish(File out, int builtDay) throws IOException {
            text.close();
            DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(out), 1 << 16));
            try {
                o.writeInt(MAGIC); o.writeInt(n); o.writeInt(builtDay); o.writeInt(len);
                for (int i = 0; i < n; i++) o.writeLong(code[i]);
                for (int i = 0; i < n; i++) o.writeInt(off[i]);
                for (int c = 0; c < COLS; c++) for (int i = 0; i < n; i++) o.writeShort(col[c][i]);
                InputStream in = new FileInputStream(tmp); byte[] b = new byte[1 << 16]; int r;
                try { while ((r = in.read(b)) > 0) o.write(b, 0, r); } finally { in.close(); }
            } finally { o.close(); }
            tmp.delete();
            return n;
        }
    }
}
