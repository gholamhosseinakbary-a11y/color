package com.colorart.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/**
 * Take a photo (or pick one), convert it to a black-outline page and
 * hand it over to the coloring screen.
 */
public class CameraActivity extends Activity {

    private static final int RC_CAMERA = 10;
    private static final int RC_PICK = 11;

    private ImageView preview;
    private TextView hint;
    private ProgressBar progress;
    private LinearLayout rowCapture, rowResult;
    private Bitmap result;
    private File tempShot;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LocaleHelper.apply(this);
        setContentView(R.layout.activity_camera);

        preview = findViewById(R.id.imgPreview);
        hint = findViewById(R.id.txtHint);
        progress = findViewById(R.id.progress);
        rowCapture = findViewById(R.id.rowCapture);
        rowResult = findViewById(R.id.rowResult);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnTake).setOnClickListener(v -> openCamera());
        findViewById(R.id.btnPick).setOnClickListener(v -> pickFromGallery());
        findViewById(R.id.btnRetake).setOnClickListener(v -> resetUi());
        findViewById(R.id.btnStart).setOnClickListener(v -> startColoring());
    }

    private void openCamera() {
        Intent it = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
        if (it.resolveActivity(getPackageManager()) == null) {
            Toast.makeText(this, R.string.camera_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        File dir = new File(getCacheDir(), "camera");
        dir.mkdirs();
        tempShot = new File(dir, "shot_" + System.currentTimeMillis() + ".jpg");
        Uri uri = TinyFileProvider.uriFor("camera", tempShot.getName());
        it.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, uri);
        it.setClipData(android.content.ClipData.newRawUri("photo", uri));
        it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        startActivityForResult(it, RC_CAMERA);
    }

    private void pickFromGallery() {
        Intent it = new Intent(Intent.ACTION_GET_CONTENT);
        it.setType("image/*");
        it.addCategory(Intent.CATEGORY_OPENABLE);
        if (it.resolveActivity(getPackageManager()) == null) {
            Toast.makeText(this, R.string.photo_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        startActivityForResult(Intent.createChooser(it, getString(R.string.pick_gallery)), RC_PICK);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) return;
        Bitmap b = null;
        if (requestCode == RC_CAMERA) {
            if (tempShot != null && tempShot.exists()) {
                b = ImageUtils.decodeFileSampled(tempShot.getAbsolutePath(), 2048);
            }
        } else if (requestCode == RC_PICK && data != null && data.getData() != null) {
            b = ImageUtils.decodeUriSampled(this, data.getData(), 2048);
        }
        if (b == null) {
            Toast.makeText(this, R.string.photo_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        processPhoto(b);
    }

    private void processPhoto(final Bitmap photo) {
        hint.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        rowCapture.setVisibility(View.GONE);
        rowResult.setVisibility(View.GONE);

        new Thread(() -> {
            try {
                final Bitmap lineArt = ImageUtils.toLineArt(photo);
                photo.recycle();
                runOnUiThread(() -> {
                    if (result != null && result != lineArt) result.recycle();
                    result = lineArt;
                    preview.setImageBitmap(result);
                    progress.setVisibility(View.GONE);
                    rowResult.setVisibility(View.VISIBLE);
                });
            } catch (Throwable t) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    rowCapture.setVisibility(View.VISIBLE);
                    hint.setVisibility(View.VISIBLE);
                    Toast.makeText(this, R.string.photo_failed, Toast.LENGTH_SHORT).show();
                });
            }
        }, "lineart").start();
    }

    private void startColoring() {
        if (result == null) return;
        BitmapStore.set(result);
        result = null;
        startActivity(new Intent(this, ColoringActivity.class));
        resetUi();
    }

    private void resetUi() {
        if (result != null) {
            result.recycle();
            result = null;
        }
        preview.setImageBitmap(null);
        rowCapture.setVisibility(View.VISIBLE);
        rowResult.setVisibility(View.GONE);
        hint.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (result != null) result.recycle();
        if (tempShot != null && tempShot.exists()) tempShot.delete();
    }
}
