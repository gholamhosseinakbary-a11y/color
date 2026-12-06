package com.colorart.app;

import android.graphics.Bitmap;

/** Thin Bitmap wrappers around the pure-Java ImageMath routines. */
public final class FloodFiller {
    private FloodFiller() {}

    public static boolean floodFill(Bitmap bmp, int x, int y, int newColor, int tolerance) {
        if (bmp == null) return false;
        int w = bmp.getWidth(), h = bmp.getHeight();
        if (x < 0 || y < 0 || x >= w || y >= h) return false;
        int[] px = new int[w * h];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        boolean ok = ImageMath.floodFillArray(px, w, h, x, y, newColor, tolerance);
        if (ok) bmp.setPixels(px, 0, w, 0, 0, w, h);
        return ok;
    }
}
