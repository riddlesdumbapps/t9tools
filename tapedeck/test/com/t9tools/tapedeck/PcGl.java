package com.t9tools.tapedeck;

import android.graphics.Bitmap;
import java.nio.*;
import org.lwjgl.egl.*;
import org.lwjgl.opengles.*;
import org.lwjgl.system.*;
import static org.lwjgl.opengles.GLES20.*;

/** The same drawing calls on a computer's OpenGL ES, so tests can look at the real 3D picture. */
final class PcGl implements Gl {
    static final int W = 480, H = 854; private int fbo, flat;
    PcGl() {
        long d = EGL10.eglGetDisplay(0); int[] x = new int[1], y = new int[1]; if (!EGL10.eglInitialize(d, x, y)) throw new RuntimeException("no EGL"); EGL.createDisplayCapabilities(d, x[0], y[0]); EGL12.eglBindAPI(EGL12.EGL_OPENGL_ES_API);
        try (MemoryStack s = MemoryStack.stackPush()) {
            org.lwjgl.PointerBuffer c = s.mallocPointer(1); IntBuffer n = s.mallocInt(1); EGL10.eglChooseConfig(d, s.ints(0x3033, 1, 0x3040, 4, 0x3024, 8, 0x3023, 8, 0x3022, 8, 0x3025, 24, 0x3038), c, n);
            long ctx = EGL10.eglCreateContext(d, c.get(0), 0, s.ints(0x3098, 3, 0x3038)), sf = EGL10.eglCreatePbufferSurface(d, c.get(0), s.ints(0x3057, W, 0x3056, H, 0x3038)); if (!EGL10.eglMakeCurrent(d, sf, sf, ctx)) throw new RuntimeException("no context"); GLES.createCapabilities();
        }
        fbo = glGenFramebuffers(); glBindFramebuffer(GL_FRAMEBUFFER, fbo); int[] r = {glGenRenderbuffers(), glGenRenderbuffers()};
        glBindRenderbuffer(GL_RENDERBUFFER, r[0]); GLES30.glRenderbufferStorageMultisample(GL_RENDERBUFFER, 4, GLES30.GL_RGBA8, W, H); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, r[0]);
        glBindRenderbuffer(GL_RENDERBUFFER, r[1]); GLES30.glRenderbufferStorageMultisample(GL_RENDERBUFFER, 4, GLES30.GL_DEPTH_COMPONENT24, W, H); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, r[1]);
        flat = glGenFramebuffers(); glBindFramebuffer(GL_FRAMEBUFFER, flat); int q = glGenRenderbuffers(); glBindRenderbuffer(GL_RENDERBUFFER, q); glRenderbufferStorage(GL_RENDERBUFFER, GLES30.GL_RGBA8, W, H); glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, q); glBindFramebuffer(GL_FRAMEBUFFER, fbo); check("frame");
    }
    int[] pixels() { ByteBuffer b = ByteBuffer.allocateDirect(W * H * 4).order(ByteOrder.nativeOrder()); glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, fbo); glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, flat); GLES30.glBlitFramebuffer(0, 0, W, H, 0, 0, W, H, GL_COLOR_BUFFER_BIT, GL_NEAREST); glBindFramebuffer(GL_FRAMEBUFFER, flat); glReadPixels(0, 0, W, H, GL_RGBA, GL_UNSIGNED_BYTE, b); int[] p = new int[W * H]; for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) { int i = ((H - 1 - y) * W + x) * 4; p[y * W + x] = 0xFF000000 | (b.get(i) & 255) << 16 | (b.get(i + 1) & 255) << 8 | b.get(i + 2) & 255; } glBindFramebuffer(GL_FRAMEBUFFER, fbo); check("read"); return p; }
    private static int shader(int t, String s) { int id = glCreateShader(t); glShaderSource(id, s); glCompileShader(id); if (glGetShaderi(id, GL_COMPILE_STATUS) == 0) throw new RuntimeException(glGetShaderInfoLog(id)); return id; }
    public int program(String v, String f) { int p = glCreateProgram(); glAttachShader(p, shader(GL_VERTEX_SHADER, v)); glAttachShader(p, shader(GL_FRAGMENT_SHADER, f)); for (int i = 0; i < 4; i++) glBindAttribLocation(p, i, Scene.ATTRS[i]); glLinkProgram(p); if (glGetProgrami(p, GL_LINK_STATUS) == 0) throw new RuntimeException(glGetProgramInfoLog(p)); return p; }
    public int uniform(int p, String n) { return glGetUniformLocation(p, n); }
    public void use(int p) { check("before use"); glUseProgram(p); check("use"); }
    public int buffer(boolean index, Buffer d, int n) { int id = glGenBuffers(), t = index ? GL_ELEMENT_ARRAY_BUFFER : GL_ARRAY_BUFFER; glBindBuffer(t, id); glBufferData(t, (ByteBuffer) d, GL_STATIC_DRAW); return id; }
    public void bind(int v, int i) { glBindBuffer(GL_ARRAY_BUFFER, v); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, i); }
    public void layout() { for (int i = 0; i < 4; i++) glEnableVertexAttribArray(i); glVertexAttribPointer(0, 3, GL_SHORT, false, 20, 0L); glVertexAttribPointer(1, 3, GL_BYTE, true, 20, 8L); glVertexAttribPointer(2, 2, GL_SHORT, false, 20, 12L); glVertexAttribPointer(3, 4, GL_UNSIGNED_BYTE, true, 20, 16L); }
    static void check(String w) { int e = glGetError(); if (e != 0) throw new RuntimeException(w + " GL error " + e); }
    public void triangles(int n) { check("before draw"); glDrawElements(GL_TRIANGLES, n, GL_UNSIGNED_SHORT, 0L); check("draw"); }
    static int live;
    public int texture(Bitmap b) {
        live++; int id = glGenTextures(); glBindTexture(GL_TEXTURE_2D, id); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        int w = b.getWidth(), h = b.getHeight(); int[] p = new int[w * h]; b.getPixels(p, 0, w, 0, 0, w, h); ByteBuffer d = ByteBuffer.allocateDirect(w * h * 4); for (int q : p) { int al = q >>> 24; d.put((byte) ((q >> 16 & 255) * al / 255)).put((byte) ((q >> 8 & 255) * al / 255)).put((byte) ((q & 255) * al / 255)).put((byte) al); }    // like the phone, colours are multiplied by their alpha
        d.flip(); glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, d); glGenerateMipmap(GL_TEXTURE_2D); return id;
    }
    public void bindTexture(int id) { glBindTexture(GL_TEXTURE_2D, id); }
    public void deleteTexture(int id) { live--; glDeleteTextures(id); }
    public void set(int u, float a) { glUniform1f(u, a); check("uniform " + u); }
    public void set(int u, float a, float b, float c, float d) { glUniform4f(u, a, b, c, d); check("uniform " + u); }
    public void matrix(int u, float[] m) { glUniformMatrix4fv(u, false, m); check("uniform " + u); }
    public void floats(int u, float[] v) { glUniform1fv(u, v); check("uniform " + u); }
    public void viewport(int x, int y, int w, int h) { glViewport(x, y, w, h); }
    public void clear() { glClearColor(8 / 255f, 4 / 255f, 20 / 255f, 1); glDepthMask(true); glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT); }
    public void depth(boolean t, boolean w) { if (t) glEnable(GL_DEPTH_TEST); else glDisable(GL_DEPTH_TEST); glDepthMask(w); }
    public void through(boolean on) { if (on) { glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA); } else glDisable(GL_BLEND); }
    public void glow(boolean on) { if (on) { glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); } else glDisable(GL_BLEND); }
    public void frontIsClockwise(boolean on) { glFrontFace(on ? GL_CW : GL_CCW); }
    public void cull(boolean on) { if (on) glEnable(GL_CULL_FACE); else glDisable(GL_CULL_FACE); }
}
