package com.t9tools.sidekick;

/**
 * Listens to 16,000 samples a second, works out when someone has started and finished talking, and packs it up as a sound file.
 *
 * Loudness alone can't tell a voice from a moving car, so a moment only counts as talking when all of this is true:
 * it stands out from the background of the last second and a half, which is measured all the time, also while someone talks;
 * it is about as loud as this person has been so far, so a radio or people further away don't count;
 * and it has the pitch of a voice, which wind, tires and bumps don't.
 */
final class Ear {
    static final int RATE = 16000, FRAME = 480;      // 30 thousandths of a second
    private static final int QUIET = 1300 / 30, UNSURE = 1650 / 30, NOTHING = 7000 / 30, MOST = 25000 / 30, BACK = 1500 / 30, LOW = RATE / 350, HIGH = RATE / 80;
    /** By how noisy it is around them, 0 to 2, how many dB below their own voice still counts as them. UP is how far up from the background to their voice a sound has to be. */
    private static final double[] BELOW = {18, 14, 11}; private static final double UP = .35;
    private final double below; private short[] all = new short[RATE * 4]; private int size, frames, loud, still, run, pitched = 99; boolean spoke; float level;
    private final double[] past = new double[BACK], near = new double[3], z = new double[8]; private final float[] band = new float[HIGH + FRAME]; private double voice = -1;
    Ear() { this(0); }
    Ear(int noisy) { below = BELOW[noisy]; }
    /** One frame. True when it's time to stop. */
    boolean feed(short[] b, int n) {
        if (size + n > all.length) all = java.util.Arrays.copyOf(all, all.length * 2); System.arraycopy(b, 0, all, size, n); size += n; frames++;
        double sum = 0, mean = 0; for (int i = 0; i < n; i++) mean += b[i]; mean /= Math.max(1, n); for (int i = 0; i < n; i++) sum += (b[i] - mean) * (b[i] - mean); double r = Math.sqrt(sum / Math.max(1, n));
        level = (float) Math.max(0, Math.min(1, (Math.log10(r + 1) - 2) / 2)); double db = band(b, n); if (frames <= 3) return false;      // skips the click of the key
        int f = frames - 4; near[f % 3] = db; double now = 0; int k = Math.min(3, f + 1); for (int i = 0; i < k; i++) now += near[i] / k; past[f % BACK] = now;
        double floor = 999; for (int i = 0; i < Math.min(BACK, f + 1); i++) floor = Math.min(floor, past[i]);
        pitched = pitch() > .5 ? 0 : pitched + 1; boolean sung = pitched <= 5;      // an s or a t has no pitch, but there's always a vowel close by
        double line = Math.max(floor + 6, QUIETEST); if (voice >= 0) { voice -= DECAY; line = Math.max(Math.max(floor + Math.max(4, UP * (voice - floor)), voice - Math.max(Math.min(CLOSE, below), below - Math.max(0, frames - LONG) * .06)), QUIETEST); }
        if (now > line && sung) { run++; loud++; if (run >= 2) { still = 0; voice = Math.max(voice, now); } else still++; if (loud >= 5) spoke = true; } else { run = 0; still++; if (!spoke) { loud = Math.max(0, loud - 1); if (loud == 0) voice = -1; } }
        return spoke && still >= (voice - floor < 18 ? UNSURE : QUIET) || !spoke && frames >= NOTHING || frames >= MOST;
    }
    /** After 7 seconds, a sound has to be closer and closer to their own voice, so a radio can't hold the microphone open for long. */
    private static final int LONG = 7000 / 30; private static final double CLOSE = 8, DECAY = .005;
    private static final double QUIETEST = 43;      // dB; below this it's a silent room
    /** Keeps only the part of the sound where speech is, without the rumble of a road, and says how loud that is in dB. */
    private double band(short[] b, int n) {
        System.arraycopy(band, FRAME, band, 0, HIGH); double sum = 0;
        for (int i = 0; i < FRAME; i++) { double v = i < n ? b[i] : 0; for (int k = 0; k < 8; k += 4) { double o = HP[0] * v + HP[1] * z[k] + HP[2] * z[k + 1] - HP[3] * z[k + 2] - HP[4] * z[k + 3]; z[k + 1] = z[k]; z[k] = v; z[k + 3] = z[k + 2]; z[k + 2] = o; v = o; } band[HIGH + i] = (float) v; sum += v * v; }
        return 10 * Math.log10(sum / FRAME + 1);
    }
    private static final double[] HP = highPass(250);
    private static double[] highPass(double f) { double w = 2 * Math.PI * f / RATE, c = Math.cos(w), a = Math.sin(w) / Math.sqrt(2), d = 1 + a; return new double[]{(1 + c) / 2 / d, -(1 + c) / d, (1 + c) / 2 / d, -2 * c / d, (1 - a) / d}; }
    /** How much the sound repeats itself at the speed vocal cords do: near 0 for wind and tires, near 1 for a vowel. */
    private double pitch() {
        double best = 0, own = 1; for (int i = 0; i < FRAME; i++) own += band[HIGH + i] * band[HIGH + i];
        for (int lag = LOW; lag <= HIGH; lag++) { double c = 0, e = 1; for (int i = HIGH; i < HIGH + FRAME; i++) { c += band[i] * band[i - lag]; e += band[i - lag] * band[i - lag]; } if (c > 0) best = Math.max(best, c / Math.sqrt(own * e)); }
        return best;
    }
    boolean enough() { return size > RATE * 4 / 10; }
    byte[] wav() {
        int d = size * 2; byte[] o = new byte[44 + d]; ascii(o, 0, "RIFF"); le(o, 4, 36 + d, 4); ascii(o, 8, "WAVEfmt "); le(o, 16, 16, 4); le(o, 20, 1, 2); le(o, 22, 1, 2); le(o, 24, RATE, 4); le(o, 28, RATE * 2, 4); le(o, 32, 2, 2); le(o, 34, 16, 2); ascii(o, 36, "data"); le(o, 40, d, 4);
        for (int i = 0; i < size; i++) { o[44 + 2 * i] = (byte) all[i]; o[45 + 2 * i] = (byte) (all[i] >> 8); } return o;
    }
    private static void ascii(byte[] o, int at, String s) { for (int i = 0; i < s.length(); i++) o[at + i] = (byte) s.charAt(i); }
    private static void le(byte[] o, int at, int v, int n) { for (int i = 0; i < n; i++) o[at + i] = (byte) (v >> 8 * i); }
    static final int BELL_RATE = 22050, BELL_MS = 380;
    /** A small, soft bell: two notes, each fading the way struck metal does. Low then high when listening starts, high then low when it stops. Made here, so there's no sound file. */
    static short[] bell(boolean start) {
        int n = BELL_RATE * BELL_MS / 1000; short[] o = new short[n]; double[] part = {1, 2, 2.76, 5.4}, loud = {1, .45, .22, .08}, fade = {9, 13, 18, 30};
        for (int i = 0; i < n; i++) { double t = i / (double) BELL_RATE, v = 0; for (int k = 0; k < 2; k++) { double s = t - k * .09, f = k == 0 == start ? 880 : 1318.5; if (s < 0) continue; for (int p = 0; p < 4; p++) v += loud[p] * Math.exp(-fade[p] * s) * Math.sin(2 * Math.PI * f * part[p] * s) * Math.min(1, s / .003); } double end = Math.min(1, (n - i) / (BELL_RATE * .06)); o[i] = (short) (v * end * 7500); }
        return o;
    }
    private static final char[] B = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();
    static String base64(byte[] d) { StringBuilder s = new StringBuilder(d.length * 4 / 3 + 4); for (int i = 0; i < d.length; i += 3) { int v = (d[i] & 255) << 16 | (i + 1 < d.length ? (d[i + 1] & 255) << 8 : 0) | (i + 2 < d.length ? d[i + 2] & 255 : 0); s.append(B[v >> 18]).append(B[v >> 12 & 63]).append(i + 1 < d.length ? B[v >> 6 & 63] : '=').append(i + 2 < d.length ? B[v & 63] : '='); } return s.toString(); }
}
