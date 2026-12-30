package com.t9tools.tapedeck;

import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import java.nio.Buffer;

final class PhoneGl implements Gl {
    private static int shader(int type, String s) {
        int id = GLES20.glCreateShader(type); GLES20.glShaderSource(id, s); GLES20.glCompileShader(id);
        int[] ok = new int[1]; GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("Shader: " + GLES20.glGetShaderInfoLog(id));
        return id;
    }
    @Override public int program(String v, String f) {
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, v)); GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, f));
        for (int i = 0; i < 4; i++) GLES20.glBindAttribLocation(p, i, Scene.ATTRS[i]);
        GLES20.glLinkProgram(p);
        int[] ok = new int[1]; GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new RuntimeException("Program: " + GLES20.glGetProgramInfoLog(p));
        return p;
    }
    @Override public int uniform(int p, String n) { return GLES20.glGetUniformLocation(p, n); }
    @Override public void use(int p) { GLES20.glUseProgram(p); }
    @Override public int buffer(boolean index, Buffer d, int bytes) {
        int[] id = new int[1]; int t = index ? GLES20.GL_ELEMENT_ARRAY_BUFFER : GLES20.GL_ARRAY_BUFFER;
        GLES20.glGenBuffers(1, id, 0); GLES20.glBindBuffer(t, id[0]); GLES20.glBufferData(t, bytes, d, GLES20.GL_STATIC_DRAW); return id[0];
    }
    @Override public void bind(int v, int i) { GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, v); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, i); }
    @Override public void layout() {
        for (int i = 0; i < 4; i++) GLES20.glEnableVertexAttribArray(i);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_SHORT, false, 20, 0);
        GLES20.glVertexAttribPointer(1, 3, GLES20.GL_BYTE, true, 20, 8);
        GLES20.glVertexAttribPointer(2, 2, GLES20.GL_SHORT, false, 20, 12);
        GLES20.glVertexAttribPointer(3, 4, GLES20.GL_UNSIGNED_BYTE, true, 20, 16);
    }
    @Override public void triangles(int n) { GLES20.glDrawElements(GLES20.GL_TRIANGLES, n, GLES20.GL_UNSIGNED_SHORT, 0); }
    @Override public int texture(Bitmap b) {
        int[] id = new int[1]; GLES20.glGenTextures(1, id, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0]);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0); GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D); return id[0];
    }
    @Override public void bindTexture(int id) { GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id); }
    @Override public void deleteTexture(int id) { GLES20.glDeleteTextures(1, new int[]{id}, 0); }
    @Override public void set(int u, float a) { GLES20.glUniform1f(u, a); }
    @Override public void set(int u, float a, float b, float c, float d) { GLES20.glUniform4f(u, a, b, c, d); }
    @Override public void matrix(int u, float[] m) { GLES20.glUniformMatrix4fv(u, 1, false, m, 0); }
    @Override public void floats(int u, float[] v) { GLES20.glUniform1fv(u, v.length, v, 0); }
    @Override public void viewport(int x, int y, int w, int h) { GLES20.glViewport(x, y, w, h); }
    @Override public void clear() { GLES20.glClearColor(8 / 255f, 4 / 255f, 20 / 255f, 1); GLES20.glDepthMask(true); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT); }
    @Override public void depth(boolean test, boolean write) { if (test) GLES20.glEnable(GLES20.GL_DEPTH_TEST); else GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDepthMask(write); }
    @Override public void through(boolean on) { if (on) { GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA); } else GLES20.glDisable(GLES20.GL_BLEND); }
    @Override public void glow(boolean on) { if (on) { GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE); } else GLES20.glDisable(GLES20.GL_BLEND); }
    @Override public void frontIsClockwise(boolean on) { GLES20.glFrontFace(on ? GLES20.GL_CW : GLES20.GL_CCW); }
    @Override public void cull(boolean on) { if (on) GLES20.glEnable(GLES20.GL_CULL_FACE); else GLES20.glDisable(GLES20.GL_CULL_FACE); }
}
