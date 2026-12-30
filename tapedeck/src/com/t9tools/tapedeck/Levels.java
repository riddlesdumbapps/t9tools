package com.t9tools.tapedeck;

import android.media.*;
import java.nio.*;

/** Works out the light bars from the song itself, by listening through the file once ahead of time. Needs no microphone permission. Stops when nobody is looking. */
final class Levels {
    static final int BANDS = 22, RATE = 20; private static final int N = 1024;
    private volatile String path; private volatile byte[][] got = new byte[0][]; private volatile int count; private volatile int job;
    void listen(final String p) {
        if (p == null || p.equals(path)) return; path = p; got = new byte[256][]; count = 0; final int me = ++job;
        Thread t = new Thread("levels") { @Override public void run() { try { read(p, me); } catch (Throwable e) { /* no bars for this song */ } } }; t.setPriority(2); t.start();
    }
    void stop() { job++; path = null; }
    /** The bars at this moment, or null when that part hasn't been heard yet. */
    float[] at(long ms, float[] out) { int i = (int) (ms * RATE / 1000); if (i < 0 || i >= count) return null; byte[] b = got[i]; if (b == null) return null; for (int k = 0; k < BANDS; k++) out[k] = (b[k] & 255) / 255f; return out; }

    private void read(String p, int me) throws Exception {
        MediaExtractor x = new MediaExtractor(); MediaCodec d = null;
        try {
            x.setDataSource(p); MediaFormat f = null; for (int i = 0; i < x.getTrackCount(); i++) { MediaFormat g = x.getTrackFormat(i); if (g.getString(MediaFormat.KEY_MIME).startsWith("audio/")) { x.selectTrack(i); f = g; break; } } if (f == null) return;
            d = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)); d.configure(f, null, null, 0); d.start();
            MediaCodec.BufferInfo b = new MediaCodec.BufferInfo(); boolean fed = false; Bars bars = null; int ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT), hz = f.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            while (me == job) {
                if (!fed) { int i = d.dequeueInputBuffer(10000); if (i >= 0) { int n = x.readSampleData(d.getInputBuffer(i), 0); if (n < 0) { d.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true; } else { d.queueInputBuffer(i, 0, n, x.getSampleTime(), 0); x.advance(); } } }
                int o = d.dequeueOutputBuffer(b, 10000);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { MediaFormat g = d.getOutputFormat(); ch = g.getInteger(MediaFormat.KEY_CHANNEL_COUNT); hz = g.getInteger(MediaFormat.KEY_SAMPLE_RATE); }
                else if (o >= 0) {
                    if (bars == null) bars = new Bars(hz); ShortBuffer s = d.getOutputBuffer(o).order(ByteOrder.nativeOrder()).asShortBuffer(); int n = b.size / 2;
                    for (int i = 0; i + ch <= n; i += ch) { int v = 0; for (int k = 0; k < ch; k++) v += s.get(i + k); byte[] r = bars.add(v / (32768f * ch)); if (r != null) keep(r, me); }
                    d.releaseOutputBuffer(o, false); if ((b.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return;
                }
            }
        } finally { if (d != null) d.release(); x.release(); }
    }
    private void keep(byte[] r, int me) { if (me != job) return; if (count == got.length) got = java.util.Arrays.copyOf(got, count * 2); got[count] = r; count++; }

    /** Splits sound into 22 bands from low to high, 20 times a second. */
    static final class Bars {
        private final float[] ring = new float[N], re = new float[N], im = new float[N], win = new float[N]; private final int[] edge = new int[BANDS + 1]; private int w; private double due; private final double every;
        Bars(int hz) { every = hz / (double) RATE; due = every; for (int i = 0; i < N; i++) win[i] = (float) (.5 - .5 * Math.cos(2 * Math.PI * i / N)); double top = Math.min(15000, hz * .46); for (int i = 0; i <= BANDS; i++) { edge[i] = (int) Math.round(45 * Math.pow(top / 45, i / (double) BANDS) * N / hz); if (i > 0 && edge[i] <= edge[i - 1]) edge[i] = edge[i - 1] + 1; } }
        byte[] add(float v) {
            ring[w] = v; w = (w + 1) % N; if (--due > 0) return null; due += every;
            for (int i = 0; i < N; i++) { re[i] = ring[(w + i) % N] * win[i]; im[i] = 0; } fft(re, im); byte[] out = new byte[BANDS];
            for (int k = 0; k < BANDS; k++) { float top = 0; for (int i = Math.max(1, edge[k]); i < Math.min(N / 2, Math.max(edge[k] + 1, edge[k + 1])); i++) top = Math.max(top, re[i] * re[i] + im[i] * im[i]);
                double db = 10 * Math.log10(top / (N * N / 16.0) + 1e-9) + k * .9; out[k] = (byte) (int) (255 * Math.max(0, Math.min(1, (db + 52) / 50))); }
            return out;
        }
        private static void fft(float[] re, float[] im) {
            for (int i = 1, j = 0; i < N; i++) { int b = N >> 1; for (; (j & b) != 0; b >>= 1) j ^= b; j ^= b; if (i < j) { float t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t; } }
            for (int l = 2; l <= N; l <<= 1) { double a = -2 * Math.PI / l; float wr = (float) Math.cos(a), wi = (float) Math.sin(a); for (int i = 0; i < N; i += l) { float cr = 1, ci = 0; for (int k = 0; k < l / 2; k++) { int p = i + k, q = p + l / 2; float xr = re[q] * cr - im[q] * ci, xi = re[q] * ci + im[q] * cr; re[q] = re[p] - xr; im[q] = im[p] - xi; re[p] += xr; im[p] += xi; float t = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = t; } } }
        }
    }
}
