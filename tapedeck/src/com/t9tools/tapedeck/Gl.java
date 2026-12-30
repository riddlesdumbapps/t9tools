package com.t9tools.tapedeck;

import java.nio.Buffer;

/** The few OpenGL ES 2 calls the 3D scene uses. The phone answers them in PhoneGl; the tests draw with a real OpenGL on a computer. */
interface Gl {
    int program(String vertex, String fragment);
    int uniform(int program, String name);
    void use(int program);
    int buffer(boolean index, Buffer data, int bytes);
    void bind(int vertices, int indices);
    /** The one vertex layout every shape has: position, normal, texture place, colour. */
    void layout();
    void triangles(int count);
    int texture(android.graphics.Bitmap b);
    void bindTexture(int id);
    void deleteTexture(int id);
    void set(int u, float a);
    void set(int u, float a, float b, float c, float d);
    void matrix(int u, float[] m);
    void floats(int u, float[] v);
    void viewport(int x, int y, int w, int h);
    void clear();
    void depth(boolean test, boolean write);
    /** Adds light on top of what is there, for clear plastic. */
    void glow(boolean on);
    /** Lets what is behind show through, by the alpha of what is drawn. */
    void through(boolean on);
    void frontIsClockwise(boolean on);
    void cull(boolean on);
}
