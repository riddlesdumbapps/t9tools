package com.t9tools.tapedeck;

import java.io.IOException;
import java.util.*;

/** Going through tapes without a cover, one at a time, and showing what was found. */
final class Hunt {
    static final int LOOKING = 0, CHOOSE = 1, NOTHING = 2, TROUBLE = 3, DONE = 4;
    private final MainActivity m; private final Covers covers; final List<Album> tapes; private final List<Album> later = new ArrayList<Album>(); int at, state = LOOKING, saved, pick; final List<Covers.Found> found = new ArrayList<Covers.Found>(); boolean more; private int job; private boolean auto; String title, artist;
    Hunt(MainActivity m, List<Album> l) { this.m = m; tapes = l; covers = new Covers(m, m.art); auto = l.size() > 1 && !m.prefs.is("ask", true); begin(); }
    Album tape() { Album a = tapes.get(Math.min(at, tapes.size() - 1)); for (Album x : m.albums) if (x.folder.equals(a.folder)) return x; return a; }     // the shelf may have been read again since
    String why() { return covers.why; }
    private void begin() { Album a = tape(); title = a.title; artist = a.artist; look(); }
    private void look() {
        final int me = ++job; state = LOOKING; found.clear(); pick = 0; more = true; final String t = title, w = artist; m.changed();
        new Thread("cover hunt") { @Override public void run() {
            int n = 0; boolean trouble = false;
            try { for (final Covers.Found f : covers.albums(t, w)) { if (me != job) return; if (auto && !Covers.sure(f, t, w)) continue; try { if (!covers.fetch(f)) continue; } catch (IOException e) { if (me != job || covers.stop) return; trouble = true; continue; } n++;    // one picture that won't come doesn't spoil the rest
                m.h.post(new Runnable() { @Override public void run() { arrived(me, f); } }); if (auto) break; } } catch (IOException e) { trouble = true; }
            final int c = n; final boolean bad = trouble; m.h.post(new Runnable() { @Override public void run() { ended(me, c, bad); } });
        } }.start();
    }
    private void arrived(int me, Covers.Found f) { if (me != job || m.hunt != this) return; found.add(f); if (auto) { use(f); return; } state = CHOOSE; m.changed(); }
    private void ended(int me, int n, boolean bad) { if (me != job || m.hunt != this) return; more = false; if (n == 0) { if (bad) { state = TROUBLE; auto = false; } else if (auto) { later.add(tape()); next(); return; } else state = NOTHING; } m.changed(); }
    private void use(final Covers.Found f) {
        final Album a = tape(); try { covers.keep(a, f.jpg, android.os.Build.VERSION.SDK_INT < 30 ? m.prefs.text("tree") : null, m.beside()); saved++; m.scene.albums(m.albums); } catch (IOException e) { m.note("Couldn't save it. Is the phone's storage full?"); } next();
    }
    private void next() {
        job++; if (++at < tapes.size()) { begin(); return; }
        if (auto && !later.isEmpty()) { auto = false; tapes.clear(); tapes.addAll(later); later.clear(); at = 0; begin(); return; }     // the ones it wasn't sure about
        if (tapes.size() == 1 && saved > 0) { end(); m.note("Cover saved"); } else if (tapes.size() == 1 && saved == 0) end(); else { state = DONE; m.changed(); }
    }
    void end() { job++; covers.stop = true; m.hunt = null; if (m.page() != null) m.page().refill(); m.changed(); }
    String[] words() { boolean one = tapes.size() == 1; switch (state) { case LOOKING: return new String[]{one ? "" : "Skip", "", ""}; case CHOOSE: return new String[]{one ? "" : "Skip", "Use this", "Search"}; case NOTHING: return new String[]{one ? "" : "Skip", "Search", ""}; case TROUBLE: return new String[]{"", "Try again", ""}; default: return new String[]{"", "Done", ""}; } }
    void key(int k) {
        if (k == MainActivity.BACK) { end(); return; } if (state == DONE) { if (k == MainActivity.OK) end(); return; }
        if (k == MainActivity.SOFT && tapes.size() > 1 && state != TROUBLE) { next(); return; }
        if (state == TROUBLE && k == MainActivity.OK) look(); else if (state == NOTHING && k == MainActivity.OK || state == CHOOSE && k == MainActivity.SOFT + 2) m.askWords(title, artist, new MainActivity.Words() { @Override public void go(String t, String w) { if (t.isEmpty() && w.isEmpty()) return; title = t.isEmpty() ? w : t; artist = t.isEmpty() ? "" : w; look(); } });
        else if (state == CHOOSE) { if (k == MainActivity.LEFT) pick = Math.max(0, pick - 1); else if (k == MainActivity.RIGHT) pick = Math.min(found.size() - 1, pick + 1); else if (k == MainActivity.OK) use(found.get(pick)); }
    }
}
