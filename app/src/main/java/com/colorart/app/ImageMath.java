package com.colorart.app;

import java.util.Arrays;

/**
 * Pure-Java image math: photo -> line-art conversion and flood fill.
 * No Android dependencies, so it can be unit-tested on the JVM.
 */
public final class ImageMath {
    private ImageMath() {}

    /** Sobel edge threshold on normalized magnitude (0..255). */
    static final float LINE_THRESHOLD = 60f;
    /** Gaussian sigma used before edge detection. */
    static final float BLUR_SIGMA = 4f;

    // ------------------------------------------------------------------
    // Photo -> line art
    // ------------------------------------------------------------------

    public static int[] toLineArtArray(int[] argb, int w, int h) {
        float[] gray = toGrayAutocontrast(argb, w, h);
        float[] blurred = gaussianBlur(gray, w, h, BLUR_SIGMA);
        float[] mag = sobel(blurred, w, h);
        int n = w * h;
        boolean[] edge = new boolean[n];
        for (int i = 0; i < n; i++) edge[i] = mag[i] > LINE_THRESHOLD;
        dilateEdge(edge, w, h);
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = edge[i] ? 0xFF000000 : 0xFFFFFFFF;
        return out;
    }

    /** Grayscale + 1% autocontrast stretch. */
    static float[] toGrayAutocontrast(int[] argb, int w, int h) {
        int n = w * h;
        float[] gray = new float[n];
        int[] hist = new int[256];
        for (int i = 0; i < n; i++) {
            int c = argb[i];
            int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
            int lum = (int) (0.299f * r + 0.587f * g + 0.114f * b);
            gray[i] = lum;
            hist[lum]++;
        }
        long total = n;
        long acc = 0;
        int lo = 0;
        for (int v = 0; v < 256; v++) { acc += hist[v]; if (acc >= total * 0.01) { lo = v; break; } }
        acc = 0;
        int hi = 255;
        for (int v = 255; v >= 0; v--) { acc += hist[v]; if (acc >= total * 0.01) { hi = v; break; } }
        if (hi - lo < 8) { lo = 0; hi = 255; }
        float range = hi - lo;
        for (int i = 0; i < n; i++) {
            float v = (gray[i] - lo) * 255f / range;
            gray[i] = v < 0 ? 0 : (v > 255 ? 255 : v);
        }
        return gray;
    }

    /** Separable gaussian blur. */
    static float[] gaussianBlur(float[] in, int w, int h, float sigma) {
        int r = (int) Math.ceil(sigma * 3);
        if (r > 15) r = 15;
        int kLen = 2 * r + 1;
        float[] k = new float[kLen];
        double sum = 0;
        for (int i = -r; i <= r; i++) {
            double v = Math.exp(-(i * i) / (2.0 * sigma * sigma));
            k[i + r] = (float) v;
            sum += v;
        }
        for (int i = 0; i < kLen; i++) k[i] /= sum;

        float[] tmp = new float[w * h];
        float[] out = new float[w * h];
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                float s = 0;
                for (int i = -r; i <= r; i++) {
                    int xx = x + i;
                    if (xx < 0) xx = 0; else if (xx >= w) xx = w - 1;
                    s += in[row + xx] * k[i + r];
                }
                tmp[row + x] = s;
            }
        }
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                float s = 0;
                for (int i = -r; i <= r; i++) {
                    int yy = y + i;
                    if (yy < 0) yy = 0; else if (yy >= h) yy = h - 1;
                    s += tmp[yy * w + x] * k[i + r];
                }
                out[y * w + x] = s;
            }
        }
        return out;
    }

    /** Sobel gradient magnitude, normalized to 0..255 by its maximum. */
    static float[] sobel(float[] in, int w, int h) {
        int n = w * h;
        float[] gx = new float[n];
        float[] gy = new float[n];
        // separable: gx = [-1,0,1] on x then [1,2,1] on y
        float[] dx = new float[n];
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int xm = x > 0 ? x - 1 : 0;
                int xp = x < w - 1 ? x + 1 : w - 1;
                dx[row + x] = in[row + xp] - in[row + xm];
            }
        }
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                int ym = y > 0 ? y - 1 : 0;
                int yp = y < h - 1 ? y + 1 : h - 1;
                gx[y * w + x] = dx[ym * w + x] + 2f * dx[y * w + x] + dx[yp * w + x];
            }
        }
        // gy = [1,2,1] on x then [-1,0,1] on y
        float[] dy = new float[n];
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                int ym = y > 0 ? y - 1 : 0;
                int yp = y < h - 1 ? y + 1 : h - 1;
                dy[y * w + x] = in[yp * w + x] - in[ym * w + x];
            }
        }
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int xm = x > 0 ? x - 1 : 0;
                int xp = x < w - 1 ? x + 1 : w - 1;
                gy[row + x] = dy[row + xm] + 2f * dy[row + x] + dy[row + xp];
            }
        }
        float[] mag = new float[n];
        float max = 0;
        for (int i = 0; i < n; i++) {
            float m = (float) Math.sqrt(gx[i] * gx[i] + gy[i] * gy[i]);
            mag[i] = m;
            if (m > max) max = m;
        }
        if (max <= 0) max = 1;
        float scale = 255f / max;
        for (int i = 0; i < n; i++) mag[i] *= scale;
        return mag;
    }

    /** One 3x3 dilation of the edge mask (separable). */
    static void dilateEdge(boolean[] e, int w, int h) {
        int n = w * h;
        boolean[] tmp = new boolean[n];
        for (int y = 0; y < h; y++) {
            int row = y * w;
            for (int x = 0; x < w; x++) {
                int xm = x > 0 ? x - 1 : 0;
                int xp = x < w - 1 ? x + 1 : w - 1;
                tmp[row + x] = e[row + xm] || e[row + x] || e[row + xp];
            }
        }
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < h; y++) {
                int ym = y > 0 ? y - 1 : 0;
                int yp = y < h - 1 ? y + 1 : h - 1;
                e[y * w + x] = tmp[ym * w + x] || tmp[y * w + x] || tmp[yp * w + x];
            }
        }
    }

    // ------------------------------------------------------------------
    // Flood fill (scanline, tolerance-based)
    // ------------------------------------------------------------------

    public static boolean floodFillArray(int[] px, int w, int h, int x, int y, int newColor, int tolerance) {
        if (x < 0 || y < 0 || x >= w || y >= h) return false;
        int idx = y * w + x;
        int target = px[idx];
        int tr = (target >> 16) & 0xFF, tg = (target >> 8) & 0xFF, tb = target & 0xFF;
        int nr = (newColor >> 16) & 0xFF, ng = (newColor >> 8) & 0xFF, nb = newColor & 0xFF;
        if (Math.abs(tr - nr) + Math.abs(tg - ng) + Math.abs(tb - nb) <= tolerance) return false;

        int n = w * h;
        boolean[] mask = new boolean[n];
        IntStack stack = new IntStack();
        stack.push(idx);
        mask[idx] = true;
        while (!stack.isEmpty()) {
            int p = stack.pop();
            int cx = p % w;
            int ry = p / w;
            int row = ry * w;
            int left = cx, right = cx;
            while (left > 0 && !mask[row + left - 1] && match(px[row + left - 1], tr, tg, tb, tolerance)) {
                left--; mask[row + left] = true;
            }
            while (right < w - 1 && !mask[row + right + 1] && match(px[row + right + 1], tr, tg, tb, tolerance)) {
                right++; mask[row + right] = true;
            }
            for (int xx = left; xx <= right; xx++) px[row + xx] = newColor;
            if (ry > 0) {
                int q = (ry - 1) * w;
                for (int xx = left; xx <= right; xx++) {
                    int qi = q + xx;
                    if (!mask[qi] && match(px[qi], tr, tg, tb, tolerance)) { mask[qi] = true; stack.push(qi); }
                }
            }
            if (ry < h - 1) {
                int q = (ry + 1) * w;
                for (int xx = left; xx <= right; xx++) {
                    int qi = q + xx;
                    if (!mask[qi] && match(px[qi], tr, tg, tb, tolerance)) { mask[qi] = true; stack.push(qi); }
                }
            }
        }
        return true;
    }

    private static boolean match(int c, int tr, int tg, int tb, int tol) {
        int r = (c >> 16) & 0xFF, g = (c >> 8) & 0xFF, b = c & 0xFF;
        return Math.abs(r - tr) + Math.abs(g - tg) + Math.abs(b - tb) <= tol;
    }

    /** Simple growable int stack to avoid boxing. */
    static final class IntStack {
        private int[] a = new int[4096];
        private int sp = 0;
        boolean isEmpty() { return sp == 0; }
        void push(int v) {
            if (sp == a.length) a = Arrays.copyOf(a, sp * 2);
            a[sp++] = v;
        }
        int pop() { return a[--sp]; }
    }
}
