package com.t9tools.pocketbook;

/** The few drawing calls the app needs. Units: the screen is always 240 wide, whatever the phone. */
interface Gfx {
    int LEFT = 0, CENTER = 1, RIGHT = 2;
    float width();
    float height();
    void rect(float x, float y, float w, float h, int color);
    void round(float x, float y, float w, float h, float r, int color);
    void outline(float x, float y, float w, float h, float r, float stroke, int color);
    void line(float x1, float y1, float x2, float y2, float stroke, int color);
    /** Joined line through n points (x0,y0,x1,y1...). */
    void path(float[] p, int n, float stroke, int color);
    void fill(float[] p, int n, int color);
    void dot(float x, float y, float r, int color);
    void text(String s, float x, float baseline, float size, boolean bold, int color, int align);
    float measure(String s, float size, boolean bold);
    void clip(float x, float y, float w, float h);
    void unclip();
}
