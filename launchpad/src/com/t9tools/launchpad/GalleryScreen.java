package com.t9tools.launchpad;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.KeyEvent;
import java.util.Arrays;

/** The wallpapers that come with the Modern theme, as a page of small pictures. */
final class GalleryScreen extends Screen {
    private static final int COLS = 3;
    private final Bitmap[] small = new Bitmap[Paper.PICS.length];
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    int sel;
    private int firstRow;

    GalleryScreen(HomeActivity a) { super(a); sel = Math.max(0, now()); }
    private int now() { return Paper.mode(a, a.store).equals(Paper.OWN) ? Arrays.asList(Paper.PICS).indexOf(Paper.pic(a.store)) : -1; }

    @Override void draw(Ui ui, float top, float bottom) {
        float name = ui.lineH(14) + ui.px(6), y = ui.title("Wallpapers", (sel + 1) + " of " + small.length, top, bottom) + ui.px(4), end = bottom - name;
        float gap = ui.px(8), edge = ui.px(10), w = (ui.w - 2 * edge - (COLS - 1) * gap) / COLS;
        int fit = Math.max(1, Math.min(3, Math.round((end - y) / (w * 1.5f + gap))));
        float h = (end - y) / fit - gap;
        firstRow = Math.max(sel / COLS - fit + 1, Math.min(firstRow, sel / COLS));
        Modern t = ui.t.m;
        int accent = t == null ? ui.t.fg : t.primary, on = t == null ? ui.t.bg : t.onPrimary, now = now();
        for (int i = firstRow * COLS; i < Math.min(small.length, (firstRow + fit) * COLS); i++) {
            float x = edge + i % COLS * (w + gap), at = y + (i / COLS - firstRow) * (h + gap), in = i == sel ? ui.px(4) : 0, r = ui.px(12);
            if (i == sel) Modern.ring(ui, x - ui.px(1), at - ui.px(1), w + ui.px(2), h + ui.px(2), r + ui.px(1), ui.px(3), accent);
            picture(ui, i, new RectF(x + in, at + in, x + w - in, at + h - in), r - in * .8f);
            if (i == now) {
                float d = ui.px(20), cx = x + w - in - d - ui.px(4), cy = at + in + ui.px(4);
                Modern.round(ui, cx, cy, d, d, d / 2, accent);
                ui.middle("\u2713", cx + d / 2, cy + d / 2, 13, on, true, Ui.C, 0);
            }
        }
        ui.middle(Paper.PIC_NAMES[sel], ui.w / 2f, bottom - name / 2 - ui.px(1), 14, ui.t.fg, true, Ui.C, ui.w - ui.px(16));
    }
    private void picture(Ui ui, int i, RectF to, float round) {
        if (small[i] == null) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false; o.inSampleSize = 4;
            small[i] = BitmapFactory.decodeResource(a.getResources(), Paper.res(i), o);
            if (small[i] == null) return;
        }
        Bitmap b = small[i];
        float k = Math.min(b.getWidth() / to.width(), b.getHeight() / to.height()), w = to.width() * k, h = to.height() * k, x = (b.getWidth() - w) / 2, y = (b.getHeight() - h) / 2;
        Path s = new Path();
        s.addRoundRect(to, round, round, Path.Direction.CW);
        ui.c.save();
        ui.c.clipPath(s);
        ui.c.drawBitmap(b, new Rect(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h)), to, p);
        ui.c.restore();
    }
    @Override boolean key(int code) {
        int n = small.length;
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT: sel = (sel + n - 1) % n; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: sel = (sel + 1) % n; break;
            case KeyEvent.KEYCODE_DPAD_UP: if (sel >= COLS) sel -= COLS; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: if (sel / COLS < (n - 1) / COLS) sel = Math.min(n - 1, sel + COLS); break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
                a.store.put("modpic", Paper.PICS[sel]);
                SettingsScreens.setPaper(a, Paper.OWN);
                return true;
            case KeyEvent.KEYCODE_BACK: a.pop(); return true;
            default: return false;
        }
        a.changed();
        return true;
    }
    @Override String softLabel(int slot) { return slot == SoftKeys.CENTER ? "Select" : super.softLabel(slot); }
    @Override String spoken() { return Paper.PIC_NAMES[sel] + (sel == now() ? ", in use" : ""); }
}
