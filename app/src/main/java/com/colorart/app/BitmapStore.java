package com.colorart.app;

import android.graphics.Bitmap;

/** Simple in-process handoff of a bitmap between CameraActivity and ColoringActivity. */
public final class BitmapStore {
    private BitmapStore() {}
    private static Bitmap sBitmap;

    public static void set(Bitmap b) {
        if (sBitmap != null && sBitmap != b) sBitmap.recycle();
        sBitmap = b;
    }

    public static Bitmap take() {
        Bitmap b = sBitmap;
        sBitmap = null;
        return b;
    }
}
