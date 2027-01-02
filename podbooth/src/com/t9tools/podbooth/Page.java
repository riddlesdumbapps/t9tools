package com.t9tools.podbooth;

import android.graphics.Canvas;

/** One screen of the app. */
abstract class Page {
    static final int UP = 10, DOWN = 11, LEFT = 12, RIGHT = 13, OK = 14, BACK = 15, STAR = 16, POUND = 17, SOFTL = 18, SOFTR = 19;
    final MainActivity m; final Look q; Page(MainActivity m) { this.m = m; q = m.look; }
    abstract void draw(Canvas k); /** A key was pressed. False when it means nothing here. */ abstract boolean key(int k, boolean again);
    abstract String[] soft(); void refresh() { } /** Something is moving, so keep drawing. Milliseconds to the next picture, or 0. */ int moving() { return 0; } void opened() { } void closed() { } boolean over() { return false; }
    /** Moves towards a goal smoothly. */ static float ease(float now, float goal, float dt, float speed) { float n = now + (goal - now) * (1 - (float) Math.exp(-dt * speed)); return Math.abs(n - goal) < .002f ? goal : n; }
    boolean mini(Canvas k, float x, float y, float w) { Player p = m.player; if (!p.has()) return false; q.box(k, x, y, w, 38, 19, 0x73000000); q.p.setColor(0xFFFF8A3C); float[] v = m.levels; for (int i = 0; i < 3; i++) { float h = p.playing() ? 5 + 12 * Math.min(1, v[i % 2] * (i == 1 ? 1.15f : .8f)) : 5; k.drawRect(x + 15 + i * 6, y + 28 - h, x + 18.5f + i * 6, y + 28, q.p); } String a = p.playing() ? "Pause" : "Play"; float cw = q.wide(a, 18, false) + 50; q.say(k, p.ep.title, x + 42, y + 25.5f, 18, false, Look.CREAM, w - cw - 54); q.chip(k, "0", a, x + w - cw - 2, y + 2); return true; }
}
