package com.t9tools.updater;

/** The few drawing calls the app needs. Units: the screen is always 240 wide, whatever the phone. */
interface Gfx {
    int LEFT = 0, CENTER = 1, RIGHT = 2;
    /** The website's lettering: Archivo, its bold, its wide and heavy cut for headings, and Jersey 10 for the games. */
    int TEXT = 0, BOLD = 1, WIDE = 2, GAME = 3;
    float width();
    float height();
    void rect(float x, float y, float w, float h, int color);
    /** From one colour at the top to another at the bottom. */
    void fade(float x, float y, float w, float h, int top, int bottom);
    void round(float x, float y, float w, float h, float r, int color);
    void outline(float x, float y, float w, float h, float r, float stroke, int color);
    void line(float x1, float y1, float x2, float y2, float stroke, int color);
    /** Joined line through n points (x0,y0,x1,y1...). */
    void path(float[] p, int n, float stroke, int color);
    void dot(float x, float y, float r, int color);
    void text(String s, float x, float baseline, float size, int font, int color, int align);
    float measure(String s, float size, int font);
    /** A picture from the store, or "lid" for the drawn phone. False while it isn't here yet; it's being fetched then, and the screen is drawn again once it is. */
    boolean photo(String name, float x, float y, float w, float h, float r);
    void clip(float x, float y, float w, float h);
    void unclip();
}
