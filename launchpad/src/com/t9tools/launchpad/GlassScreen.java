package com.t9tools.launchpad;

import android.view.KeyEvent;

/** Sets the glass in front of the wallpaper with the real home screen in view behind the controls. */
final class GlassScreen extends Screen {
    final ListScreen list;

    GlassScreen(HomeActivity a) {
        super(a);
        list = new ListScreen(a, "", l -> {
            int g = Paper.glass(a.store), b = Paper.blur(a.store);
            l.add("Opacity", null).value("\u2039 " + g + "% \u203A").adjust = d -> { a.store.put("modglass", String.valueOf(Math.max(0, Math.min(100, g + 10 * d)))); a.refreshAll(); };
            if (canBlur())
                l.add("Blur", null).value("\u2039 " + b + "% \u203A").adjust = d -> { a.store.put("modblurring", String.valueOf(Math.max(0, Math.min(100, b + 10 * d)))); a.reload(); };
        });
    }
    /** Our copy of a picture always; the phone's own wallpaper only where Android can blur what is behind a window. */
    private boolean canBlur() { return Paper.mode(a, a.store).equals(Paper.OWN) || Paper.phoneBlurs(a); }
    @Override boolean overPaper() { return true; }
    @Override void refresh() { list.refresh(); }
    @Override void draw(Ui ui, float top, float bottom) {
        a.stack.get(0).draw(ui, top, bottom);
        Modern t = ui.t.m;
        if (t == null) return;
        String[] hint = canBlur() ? new String[] { "Left and right to change" } : new String[] { "To blur, use Choose a picture instead.", "This phone can't blur its own wallpaper." };
        float hints = hint.length * ui.lineH(11), h = list.rows.size() * (Math.max(ui.lineH(15) + ui.px(10), ui.px(30))) + hints + ui.px(12), y = bottom - h - ui.px(2);
        Modern.round(ui, ui.px(2), y, ui.w - ui.px(4), h, ui.px(16), t.surface);
        for (int i = 0; i < hint.length; i++) ui.text(hint[i], ui.w / 2f, y + ui.px(4) + i * ui.lineH(11), 11, t.soft, false, Ui.C, 0);
        list.drawRows(ui, y + hints + ui.px(7), bottom - ui.px(4));
    }
    @Override boolean key(int code) {
        if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_DPAD_CENTER) { a.pop(); return true; }
        return list.key(code);
    }
    @Override String softLabel(int slot) { return slot == SoftKeys.CENTER ? "Done" : ""; }
    @Override String spoken() { return list.spoken(); }
}
