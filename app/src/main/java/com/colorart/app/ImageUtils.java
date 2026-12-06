package com.colorart.app;

import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Bitmap loading (with EXIF rotation), line-art conversion and gallery saving. */
public final class ImageUtils {
    private ImageUtils() {}

    public static final String WORKS_DIR = "works";
    public static final String ALBUM = "ColorArt";

    // ------------------------------------------------------------------
    // Decoding
    // ------------------------------------------------------------------

    public static Bitmap decodeAssetSampled(Context ctx, String assetPath, int maxDim) {
        try {
            InputStream is = ctx.getAssets().open(assetPath);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(is, null, o);
            closeQuietly(is);

            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = calcSample(o.outWidth, o.outHeight, maxDim);
            o2.inPreferredConfig = Bitmap.Config.ARGB_8888;
            InputStream is2 = ctx.getAssets().open(assetPath);
            Bitmap b = BitmapFactory.decodeStream(is2, null, o2);
            closeQuietly(is2);
            return capSize(b, maxDim);
        } catch (IOException e) {
            return null;
        }
    }

    public static Bitmap decodeUriSampled(Context ctx, Uri uri, int maxDim) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            InputStream is = ctx.getContentResolver().openInputStream(uri);
            if (is == null) return null;
            BitmapFactory.decodeStream(is, null, o);
            closeQuietly(is);

            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = calcSample(o.outWidth, o.outHeight, maxDim);
            InputStream is2 = ctx.getContentResolver().openInputStream(uri);
            if (is2 == null) return null;
            Bitmap b = BitmapFactory.decodeStream(is2, null, o2);
            closeQuietly(is2);
            if (b == null) return null;

            int rot = exifRotation(ctx.getContentResolver().openInputStream(uri));
            if (rot != 0) b = rotate(b, rot);
            return capSize(b, maxDim);
        } catch (Exception e) {
            return null;
        }
    }

    public static Bitmap decodeFileSampled(String path, int maxDim) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = calcSample(o.outWidth, o.outHeight, maxDim);
        Bitmap b = BitmapFactory.decodeFile(path, o2);
        if (b == null) return null;
        int rot = 0;
        try {
            ExifInterface ex = new ExifInterface(path);
            rot = orientationToDegrees(ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, 1));
        } catch (Exception ignored) {}
        if (rot != 0) b = rotate(b, rot);
        return capSize(b, maxDim);
    }

    private static int calcSample(int w, int h, int maxDim) {
        int s = 1;
        while (w / (s * 2) >= maxDim && h / (s * 2) >= maxDim) s *= 2;
        return s;
    }

    private static Bitmap capSize(Bitmap b, int maxDim) {
        if (b == null) return null;
        int mw = Math.max(b.getWidth(), b.getHeight());
        if (mw <= maxDim) return b;
        float sc = (float) maxDim / mw;
        Bitmap r = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * sc), Math.round(b.getHeight() * sc), true);
        b.recycle();
        return r;
    }

    private static int exifRotation(InputStream is) {
        if (is == null) return 0;
        try {
            ExifInterface ex = new ExifInterface(is);
            return orientationToDegrees(ex.getAttributeInt(ExifInterface.TAG_ORIENTATION, 1));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int orientationToDegrees(int o) {
        switch (o) {
            case ExifInterface.ORIENTATION_ROTATE_90: return 90;
            case ExifInterface.ORIENTATION_ROTATE_180: return 180;
            case ExifInterface.ORIENTATION_ROTATE_270: return 270;
            default: return 0;
        }
    }

    public static Bitmap rotate(Bitmap b, int degrees) {
        Matrix m = new Matrix();
        m.postRotate(degrees);
        Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        if (r != b) b.recycle();
        return r;
    }

    private static void closeQuietly(InputStream is) {
        try { if (is != null) is.close(); } catch (IOException ignored) {}
    }

    // ------------------------------------------------------------------
    // Photo -> line art (wraps the pure-Java ImageMath pipeline)
    // ------------------------------------------------------------------

    public static Bitmap toLineArt(Bitmap src) {
        int maxSide = 1024;
        int w = src.getWidth(), h = src.getHeight();
        int mw = Math.max(w, h);
        Bitmap scaled = src;
        if (mw > maxSide) {
            float sc = (float) maxSide / mw;
            scaled = Bitmap.createScaledBitmap(src, Math.round(w * sc), Math.round(h * sc), true);
        }
        int sw = scaled.getWidth(), sh = scaled.getHeight();
        int[] px = new int[sw * sh];
        scaled.getPixels(px, 0, sw, 0, 0, sw, sh);
        if (scaled != src) scaled.recycle();
        int[] out = ImageMath.toLineArtArray(px, sw, sh);
        return Bitmap.createBitmap(out, sw, sh, Bitmap.Config.ARGB_8888);
    }

    // ------------------------------------------------------------------
    // Saving to the device gallery + app works dir
    // ------------------------------------------------------------------

    public static boolean saveToGallery(Context ctx, Bitmap bmp) {
        String name = "ColorArt_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".png";
        saveToWorksDir(ctx, bmp, name);
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + ALBUM);
                cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri uri = ctx.getContentResolver().insert(
                        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), cv);
                if (uri == null) return false;
                OutputStream os = ctx.getContentResolver().openOutputStream(uri);
                if (os == null) return false;
                bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                os.close();
                cv.clear();
                cv.put(MediaStore.MediaColumns.IS_PENDING, 0);
                ctx.getContentResolver().update(uri, cv, null, null);
                return true;
            } catch (Exception e) {
                return false;
            }
        } else {
            try {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), ALBUM);
                dir.mkdirs();
                File f = new File(dir, name);
                FileOutputStream fo = new FileOutputStream(f);
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
                fo.close();
                MediaScannerConnection.scanFile(ctx, new String[]{f.getAbsolutePath()},
                        new String[]{"image/png"}, null);
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }

    /** App-private copy shown in the "My Works" screen (no permission needed). */
    private static void saveToWorksDir(Context ctx, Bitmap bmp, String name) {
        try {
            File works = new File(ctx.getExternalFilesDir(null), WORKS_DIR);
            works.mkdirs();
            File f = new File(works, name);
            FileOutputStream fo = new FileOutputStream(f);
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
            fo.close();
        } catch (Exception ignored) {}
    }

    public static File[] listWorks(Context ctx) {
        File works = new File(ctx.getExternalFilesDir(null), WORKS_DIR);
        File[] files = works.listFiles();
        if (files == null) return new File[0];
        java.util.Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return files;
    }
}
