package com.t9tools.podbooth;

import androidx.media3.common.C;
import androidx.media3.common.audio.*;
import java.nio.*;

/** Makes voices louder without hurting: quiet talking is lifted, loud talking is held back. Also measures the sound for the needles. */
final class Voice extends BaseAudioProcessor {
    private volatile int boost; private float env, gain = 1; private int ch = 1, rate = 44100;
    // The needles: what the sound was at each moment, kept for a little while because the sound is worked out before it is heard.
    private static final int N = 256; private final long[] when = new long[N]; private final float[] l = new float[N], r = new float[N]; private volatile int at; private double sumL, sumR; private int count; private long clock;
    /** 0 to 8. */ void boost(int b) { boost = b; }
    @Override protected AudioProcessor.AudioFormat onConfigure(AudioProcessor.AudioFormat f) throws AudioProcessor.UnhandledAudioFormatException { if (f.encoding != C.ENCODING_PCM_16BIT) throw new AudioProcessor.UnhandledAudioFormatException(f); ch = f.channelCount; rate = f.sampleRate; return f; }
    @Override public void queueInput(ByteBuffer in) {
        int n = in.remaining() / 2 / ch * ch; ByteBuffer out = replaceOutputBuffer(n * 2); ShortBuffer a = in.slice().order(ByteOrder.nativeOrder()).asShortBuffer(); work(a, out, n); in.position(in.limit()); out.flip();
    }
    void work(ShortBuffer a, ByteBuffer out, int n) {
        int b = boost; float lift = (float) Math.pow(10, b * 1.9 / 20), up = (float) Math.exp(-1 / (.004 * rate)), down = (float) Math.exp(-1 / (.16 * rate)), quick = (float) Math.exp(-1 / (.002 * rate)), slow = (float) Math.exp(-1 / (.06 * rate)); int step = Math.max(1, rate / 50);
        for (int i = 0; i < n; i += ch) {
            float x = a.get(i) / 32768f, y = ch > 1 ? a.get(i + 1) / 32768f : x, p = Math.max(Math.abs(x), Math.abs(y)); env = p > env ? p + (env - p) * up : p + (env - p) * down;
            float want = 1; if (b > 0) { float level = Math.max(env, 1e-5f); want = level < .012f ? 1 + (lift - 1) * level / .012f : lift; if (level * want > .5f) { float over = level * want / .5f; want = (float) (.5f * Math.pow(over, .22)) / level; } } gain = want < gain ? want + (gain - want) * quick : want + (gain - want) * slow;
            for (int k = 0; k < ch; k++) { float v = a.get(i + k) / 32768f * gain; if (v > .92f) v = .92f + .08f * (float) Math.tanh((v - .92f) / .08f); else if (v < -.92f) v = -.92f + .08f * (float) Math.tanh((v + .92f) / .08f); out.putShort((short) Math.round(v * 32767)); if (k == 0) x = v; else if (k == 1) y = v; } if (ch == 1) y = x;
            sumL += x * x; sumR += y * y; if (++count >= step) note();
        }
    }
    private void note() {
        long now = System.nanoTime() / 1000000, len = 1000L * count / rate; clock = clock < now - 1500 || clock > now + 4000 ? now : clock + len; int i = (at + 1) % N; when[i] = clock; l[i] = (float) Math.sqrt(sumL / count); r[i] = (float) Math.sqrt(sumR / count); at = i; sumL = sumR = 0; count = 0;
    }
    /** How loud it is right now, 0 to 1 on the needles' scale. */
    void levels(float[] to) { long now = System.nanoTime() / 1000000 - 120, best = Long.MAX_VALUE; int k = -1; for (int i = 0; i < N; i++) { long d = Math.abs(when[i] - now); if (d < best) { best = d; k = i; } } if (k < 0 || best > 250) { to[0] = to[1] = 0; return; } to[0] = needle(l[k]); to[1] = needle(r[k]); }
    /** Talking sits around -20 dB; that should be near the top of the black part. */
    static float needle(float rms) { double db = 20 * Math.log10(Math.max(rms, 1e-5)) + 17; double v = Math.pow(10, db / 20); return (float) Math.max(0, Math.min(1.04, .74 * Math.pow(v, .8))); }
    @Override protected void onFlush() { env = 0; gain = 1; clock = 0; sumL = sumR = 0; count = 0; }
}
