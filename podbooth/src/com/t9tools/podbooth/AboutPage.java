package com.t9tools.podbooth;

import android.graphics.*;
import android.text.*;

/** Words to read: what an episode or a show is about. */
final class AboutPage extends Page {
    private final String title, sub; private final CharSequence words; private StaticLayout l; private float scroll, goal;
    AboutPage(MainActivity m, Ep e) { this(m, e.title, Ep.day(e.date) + (e.secs > 0 ? "  \u2022  " + Ep.minutes(e.secs) : ""), html(m.db.about(e.id))); } AboutPage(MainActivity m, Show s) { this(m, s.title, s.author, html(s.about)); }
    AboutPage(MainActivity m, String t, String s, CharSequence w) { super(m); title = t; sub = s; words = w.length() == 0 ? "The makers didn't write anything about this one." : w; }
    static CharSequence html(String s) { boolean tags = s.contains("<") && s.contains(">"); String x = Html.fromHtml(tags ? s : s.replace("\n", "<br>"), Html.FROM_HTML_MODE_COMPACT).toString().replace("\ufffc", ""); return x.replaceAll("[ \\t\\u00a0]+\\n", "\n").replaceAll("\\n{3,}", "\n\n").trim(); }
    private float most() { return l == null ? 0 : Math.max(0, l.getHeight() - 640); }
    @Override void draw(Canvas k) { q.room(k, "chart", 255); q.shade(k, sub.isEmpty() ? "About" : sub, 26, 76, 22, true); if (l == null) { SpannableStringBuilder b = new SpannableStringBuilder(title + "\n\n" + words); b.setSpan(new android.text.style.RelativeSizeSpan(1.25f), 0, title.length(), 0); b.setSpan(new android.text.style.ForegroundColorSpan(Look.AMBER), 0, title.length(), 0); b.setSpan(new android.text.style.RelativeSizeSpan(.5f), title.length(), title.length() + 2, 0); q.wide("", 21.5f, false); TextPaint t = new TextPaint(q.t); t.setColor(Look.CREAM); l = StaticLayout.Builder.obtain(b, 0, b.length(), t, 408).setLineSpacing(0, 1.18f).build(); } scroll = ease(scroll, goal, m.dt, 14); k.save(); k.clipRect(12, 100, 468, 788); k.translate(36, 116 - scroll); l.draw(k); k.restore(); if (most() > 0) { float h = 670 * 670f / (l.getHeight() + 30); q.box(k, 460, 106 + (676 - h) * scroll / most(), 3, h, 1.5f, 0x80FFC88C); } }
    @Override int moving() { return scroll != goal ? 16 : 0; } @Override String[] soft() { return new String[]{"", "", ""}; }
    @Override boolean key(int c, boolean again) { switch (c) { case UP: goal = Math.max(0, goal - 130); return true; case DOWN: goal = Math.min(most(), goal + 130); return true; case LEFT: goal = Math.max(0, goal - 560); return true; case RIGHT: case OK: goal = Math.min(most(), goal + 560); return true; } return false; }
}
