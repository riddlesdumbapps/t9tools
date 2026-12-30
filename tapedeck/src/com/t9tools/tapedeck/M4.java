package com.t9tools.tapedeck;

/** 4x4 matrices, column by column, without making garbage each frame. */
final class M4 {
    static void identity(float[] m) { for (int i = 0; i < 16; i++) m[i] = i % 5 == 0 ? 1 : 0; }
    static void mul(float[] out, float[] a, float[] b) { for (int c = 0; c < 4; c++) for (int r = 0; r < 4; r++) out[c * 4 + r] = a[r] * b[c * 4] + a[4 + r] * b[c * 4 + 1] + a[8 + r] * b[c * 4 + 2] + a[12 + r] * b[c * 4 + 3]; }
    /** Place, then turn around x, y and z, then size. */
    static void pose(float[] m, float x, float y, float z, float rx, float ry, float rz, float sx, float sy, float sz) {
        float a = (float) Math.cos(rx), b = (float) Math.sin(rx), c = (float) Math.cos(ry), d = (float) Math.sin(ry), e = (float) Math.cos(rz), f = (float) Math.sin(rz);
        m[0] = c * e * sx; m[4] = -c * f * sy; m[8] = d * sz; m[12] = x;
        m[1] = (a * f + b * e * d) * sx; m[5] = (a * e - b * f * d) * sy; m[9] = -b * c * sz; m[13] = y;
        m[2] = (b * f - a * e * d) * sx; m[6] = (b * e + a * f * d) * sy; m[10] = a * c * sz; m[14] = z;
        m[3] = m[7] = m[11] = 0; m[15] = 1;
    }
    static void perspective(float[] m, float fovY, float aspect, float near, float far) {
        float f = (float) (1 / Math.tan(fovY / 2)); for (int i = 0; i < 16; i++) m[i] = 0;
        m[0] = f / aspect; m[5] = f; m[10] = (far + near) / (near - far); m[11] = -1; m[14] = 2 * far * near / (near - far);
    }
}
