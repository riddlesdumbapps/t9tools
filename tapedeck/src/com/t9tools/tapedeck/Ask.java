package com.t9tools.tapedeck;

import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

/**
 * A page to type on. Every colour is set here and nothing is taken from the phone's own pop-ups: the X320 draws those white, under white words.
 * Everything sits in the top half, because keypad keyboards such as TT9 cover the bottom of the screen and the soft keys with it.
 */
final class Ask extends Dialog {
    static final int[] BOX = {0xFF1D1733, 0xFF4A2F1C, 0xFFFFFFFF};
    final EditText[] boxes; private final MainActivity m; private final MainActivity.Words words; private final float k; private final int look, ink; private final Typeface plain, bold; private boolean done;

    /** `names` go above the boxes, `greys` show inside them while they're empty. */
    Ask(MainActivity m, String title, String about, String help, String act, String[] names, String[] now, String[] greys, MainActivity.Words w) {
        super(m, R.style.Type); this.m = m; words = w; look = m.look(); ink = 0xFF000000 | Hud.INK[look]; k = Scene.fit(m.getResources().getDisplayMetrics().widthPixels, m.getResources().getDisplayMetrics().heightPixels)[2];
        plain = Typeface.createFromAsset(m.getAssets(), "fonts/rubik.ttf"); bold = Typeface.createFromAsset(m.getAssets(), "fonts/rubikb.ttf"); boxes = new EditText[now.length];
        LinearLayout v = new LinearLayout(m); v.setOrientation(LinearLayout.VERTICAL); v.setPadding(d(24), d(52), d(24), 0); v.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, Hud.PAGES[look])); if (Build.VERSION.SDK_INT >= 29) v.setForceDarkAllowed(false);
        words(v, title, 32, bold, ink, 0).setMaxLines(2); if (!about.isEmpty()) { TextView t = words(v, about, 21, plain, soft(.8f), 4); t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); }
        for (int i = 0; i < now.length; i++) { if (names != null) words(v, names[i], 20, bold, soft(.8f), 16); box(v, i, now[i], greys[i]); }
        words(v, help, 22, plain, ink, 20).setLineSpacing(d(6), 1);
        LinearLayout keys = new LinearLayout(m); keys.setGravity(Gravity.CENTER_VERTICAL); key(keys, "OK", act, true); key(keys, "Back", "Cancel", false); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = d(24); v.addView(keys, p); setContentView(v, new ViewGroup.LayoutParams(-1, -1));
        Window x = getWindow(); x.setLayout(-1, -1); x.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS); x.setStatusBarColor(0); x.setNavigationBarColor(Hud.PAGES[look][1]); x.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
        x.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | (look == Scene.DAYLIGHT ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0)); boxes[0].requestFocus();
    }
    private int d(float dots) { return Math.round(dots * k); }
    private int soft(float a) { return ink & 0xFFFFFF | Math.round(a * 255) << 24; }
    private TextView words(LinearLayout v, String s, float size, Typeface f, int colour, float above) { TextView t = new TextView(m); t.setText(s); t.setTextSize(0, size * k); t.setTypeface(f); t.setTextColor(colour); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = d(above); v.addView(t, p); return t; }
    private void box(LinearLayout v, int i, String now, String grey) {
        EditText e = boxes[i] = new EditText(m); GradientDrawable b = new GradientDrawable(); b.setColor(BOX[look]); b.setCornerRadius(d(14)); b.setStroke(d(3), Hud.HOTS[look][0]); e.setBackground(b); e.setPadding(d(16), d(12), d(16), d(12)); e.setTextSize(0, 28 * k); e.setTypeface(plain);
        e.setTextColor(ink); e.setHintTextColor(soft(.74f)); e.setHighlightColor(Hud.HOTS[look][0] & 0xFFFFFF | 0x60000000); if (Build.VERSION.SDK_INT >= 29) { GradientDrawable c = new GradientDrawable(); c.setColor(Hud.HOTS[look][0]); c.setSize(d(3), d(34)); e.setTextCursorDrawable(c); }
        e.setSingleLine(true); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS); e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN); e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(boxes.length > 1 ? 120 : 40)}); e.setHint(grey); e.setText(now); e.setSelection(e.length());
        e.setOnEditorActionListener(new TextView.OnEditorActionListener() { @Override public boolean onEditorAction(TextView x, int a, KeyEvent q) { if (q == null || q.getAction() == KeyEvent.ACTION_DOWN) finish(); return true; } });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = d(boxes.length > 1 ? 6 : 22); v.addView(e, p);
    }
    /** A key and what it does, like the round ones elsewhere. */
    private void key(LinearLayout v, String name, String does, boolean first) {
        TextView t = new TextView(m); t.setText(name); t.setTextSize(0, 20 * k); t.setTypeface(bold); t.setTextColor(first ? 0xFFFFFFFF : BOX[look]); t.setPadding(d(14), d(5), d(14), d(5)); GradientDrawable b = new GradientDrawable(); b.setCornerRadius(d(18)); b.setColor(first ? Hud.HOTS[look][1] : ink); t.setBackground(b); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); if (!first) p.leftMargin = d(28); v.addView(t, p);
        TextView u = new TextView(m); u.setText(does); u.setTextSize(0, 22 * k); u.setTypeface(plain); u.setTextColor(ink); p = new LinearLayout.LayoutParams(-2, -2); p.leftMargin = d(10); v.addView(u, p);
    }
    private void finish() {
        if (done) return; done = true; String[] r = {"", ""}; for (int i = 0; i < boxes.length; i++) { settle(boxes[i]); r[i] = boxes[i].getText().toString().trim(); } dismiss(); words.go(r[0], r[1]); m.changed();
    }
    /** A word the keyboard is still working on counts as typed. */
    private static void settle(EditText e) { e.clearComposingText(); }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode(); boolean press = e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0; String n = KeyEvent.keyCodeToString(c);
        if (c == KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_NUMPAD_ENTER) { if (press) finish(); return true; }
        if (m.soft.mine(c, n)) { if (press && m.soft.press(c, n, SystemClock.uptimeMillis()) == 1) finish(); return true; }
        return super.dispatchKeyEvent(e);
    }
}
