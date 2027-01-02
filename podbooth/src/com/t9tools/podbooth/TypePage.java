package com.t9tools.podbooth;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;

/** Typing what to look for. Everything sits in the top half, clear of keypad keyboards, and every colour is set here (the phone's own boxes are white on the X320). */
final class TypePage extends Page {
    final EditText box; TypePage(MainActivity m) {
        super(m); box = new EditText(m); GradientDrawable b = new GradientDrawable(); b.setColor(0xFF2C160C); b.setCornerRadius(m.px(14)); b.setStroke((int) m.px(3), Look.GLOW); box.setBackground(b); box.setPadding((int) m.px(16), (int) m.px(11), (int) m.px(16), (int) m.px(11)); box.setTextSize(0, m.px(27)); box.setTypeface(q.plain); box.setTextColor(Look.CREAM); box.setHintTextColor(Look.DIM); box.setHint("A show or a person"); box.setHighlightColor(0x60FF7A33); if (android.os.Build.VERSION.SDK_INT >= 29) { box.setForceDarkAllowed(false); GradientDrawable c = new GradientDrawable(); c.setColor(Look.AMBER); c.setSize((int) m.px(3), (int) m.px(34)); box.setTextCursorDrawable(c); }
        box.setSingleLine(true); box.setInputType(InputType.TYPE_CLASS_TEXT); box.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN); box.setOnEditorActionListener((v, a, e) -> { if (e == null || e.getAction() == KeyEvent.ACTION_DOWN) go(); return true; });
    }
    @Override void opened() { m.put(box, 24, 132, 432, 62); box.requestFocus(); m.main.postDelayed(() -> { InputMethodManager i = (InputMethodManager) m.getSystemService(android.content.Context.INPUT_METHOD_SERVICE); if (i != null) i.showSoftInput(box, 0); }, 120); }
    @Override void closed() { InputMethodManager i = (InputMethodManager) m.getSystemService(android.content.Context.INPUT_METHOD_SERVICE); if (i != null) i.hideSoftInputFromWindow(box.getWindowToken(), 0); m.take(box); }
    void go() { box.clearComposingText(); String s = box.getText().toString().trim(); if (s.length() < 2) { m.note("Type at least two letters"); return; } if (s.contains(".") && !s.contains(" ") && s.contains("/")) { Charts.Entry e = new Charts.Entry(); e.feed = s.startsWith("http") ? s : "https://" + s; e.title = s; m.swap(new ShowPage(m, e)); return; } m.go(Lists.results(m, s)); }
    @Override void draw(Canvas k) { q.room(k, "chart", 255); q.shade(k, "Search", 26, 78, 33, true); q.lines(k, "Type with the number keys, then press OK. You can also type the address of a feed.", 28, 212, 424, 21, false, 0xFFE8D3B5, 4, 1.25f); }
    @Override String[] soft() { return new String[]{"", "Search", ""}; } @Override boolean key(int c, boolean again) { if (c == OK) { go(); return true; } return false; }
}
