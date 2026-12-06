package com.colorart.app;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

/** The coloring screen with palette, tools, zoom controls and saving. */
public class ColoringActivity extends Activity {

    private static final int[] PALETTE = {
            0xFF000000, 0xFF404040, 0xFF808080, 0xFFBFBFBF, 0xFFF5F0E8,
            0xFF7F1D1D, 0xFFDC2626, 0xFFF87171, 0xFFFCA5A5,
            0xFF7C2D12, 0xFFB45309, 0xFFD97706, 0xFFF59E0B, 0xFFFDE047, 0xFFFCD34D, 0xFFFEF3C7,
            0xFF166534, 0xFF16A34A, 0xFF4ADE80, 0xFFBBF7D0,
            0xFF065F46, 0xFF0D9488, 0xFF2DD4BF, 0xFF99F6E4,
            0xFF1E3A8A, 0xFF2563EB, 0xFF60A5FA, 0xFFBFDBFE,
            0xFF312E81, 0xFF4F46E5, 0xFF818CF8,
            0xFF581C87, 0xFF9333EA, 0xFFC084FC, 0xFFE9D5FF,
            0xFF831843, 0xFFDB2777, 0xFFF472B6, 0xFFFBCFE8,
            0xFFFECDD3, 0xFFFF8A3D
    };

    private ColoringView coloringView;
    private TextView btnFill, btnBrush;
    private ImageView selectedSwatch;
    private SeekBar brushSize;
    private LinearLayout paletteRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LocaleHelper.apply(this);
        setContentView(R.layout.activity_coloring);

        coloringView = findViewById(R.id.coloringView);
        btnFill = findViewById(R.id.btnFill);
        btnBrush = findViewById(R.id.btnBrush);
        brushSize = findViewById(R.id.brushSize);
        paletteRow = findViewById(R.id.paletteRow);

        String asset = getIntent().getStringExtra("asset");
        String title = getIntent().getStringExtra("name");
        Bitmap src = loadSource(asset);
        if (src == null) {
            Toast.makeText(this, R.string.photo_failed, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (title != null && !title.isEmpty()) {
            TextView t = findViewById(R.id.txtTitle);
            t.setText(title);
        }

        coloringView.setBaseBitmap(src);
        src.recycle();

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnUndo).setOnClickListener(v -> coloringView.undo());
        findViewById(R.id.btnClear).setOnClickListener(v -> {
            new android.app.AlertDialog.Builder(this)
                    .setMessage(R.string.clear_desc)
                    .setPositiveButton(R.string.ok, (d, w) -> coloringView.clearAll())
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        });
        findViewById(R.id.btnZoomReset).setOnClickListener(v -> coloringView.resetZoom());
        findViewById(R.id.btnSave).setOnClickListener(v -> saveImage());

        btnFill.setOnClickListener(v -> setTool(ColoringView.MODE_FILL));
        btnBrush.setOnClickListener(v -> setTool(ColoringView.MODE_BRUSH));
        setTool(ColoringView.MODE_FILL);

        brushSize.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                coloringView.setBrushWidth(4f + p);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        brushSize.setProgress(12); // 16 px

        buildPalette();
    }

    private Bitmap loadSource(String asset) {
        Bitmap b;
        if (asset != null) {
            b = ImageUtils.decodeAssetSampled(this, "coloring/" + asset, 1024);
        } else {
            b = BitmapStore.take();
            if (b != null && Math.max(b.getWidth(), b.getHeight()) > 1400) {
                Bitmap s = ImageUtils.toLineArt(b); // keep lines at reasonable size
                b.recycle();
                b = s;
            }
        }
        return b == null ? null : b;
    }

    private void setTool(int mode) {
        coloringView.setMode(mode);
        boolean fill = mode == ColoringView.MODE_FILL;
        btnFill.setBackgroundResource(fill ? R.drawable.toggle_on : R.drawable.toggle_off);
        btnFill.setTextColor(fill ? Color.WHITE : getResources().getColor(R.color.text));
        btnBrush.setBackgroundResource(!fill ? R.drawable.toggle_on : R.drawable.toggle_off);
        btnBrush.setTextColor(!fill ? Color.WHITE : getResources().getColor(R.color.text));
        brushSize.setVisibility(fill ? View.GONE : View.VISIBLE);
    }

    private void buildPalette() {
        paletteRow.removeAllViews();
        selectedSwatch = null;
        int size = Math.round(40 * getResources().getDisplayMetrics().density);
        int margin = Math.round(4 * getResources().getDisplayMetrics().density);

        for (final int c : PALETTE) {
            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            wp.setMargins(margin, 0, margin, 0);
            wrap.setLayoutParams(wp);

            ImageView sw = new ImageView(this);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(size, size);
            sw.setLayoutParams(sp);
            sw.setImageBitmap(makeSwatch(c, false, size));
            sw.setOnClickListener(v -> {
                coloringView.setColor(c);
                markSelected(sw, c);
            });
            wrap.addView(sw);
            paletteRow.addView(wrap);
        }

        // custom color button
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wp.setMargins(margin, 0, margin, 0);
        wrap.setLayoutParams(wp);

        ImageView custom = new ImageView(this);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(size, size);
        custom.setLayoutParams(cp);
        custom.setBackgroundResource(R.drawable.thumb_bg);
        custom.setImageResource(R.drawable.ic_palette);
        custom.setPadding(size / 4, size / 4, size / 4, size / 4);
        custom.getDrawable().setTint(getResources().getColor(R.color.accentDark));
        custom.setOnClickListener(v -> new ColorPickerDialog(this, coloringView.getColor(), c -> {
            coloringView.setColor(c);
            markSelected(custom, c);
        }));
        wrap.addView(custom);

        TextView lbl = new TextView(this);
        lbl.setText(R.string.custom_color);
        lbl.setTextSize(10);
        lbl.setTextColor(getResources().getColor(R.color.textSecondary));
        wrap.addView(lbl);

        paletteRow.addView(wrap);
    }

    private void markSelected(ImageView sw, int color) {
        if (selectedSwatch != null && selectedSwatch != sw) {
            Object tag = selectedSwatch.getTag(R.id.tagColor);
            int prev = tag instanceof Integer ? (Integer) tag : Color.BLACK;
            int sz = Math.round(40 * getResources().getDisplayMetrics().density);
            selectedSwatch.setImageBitmap(makeSwatch(prev, false, sz));
        }
        int sz = Math.round(40 * getResources().getDisplayMetrics().density);
        sw.setImageBitmap(makeSwatch(color, true, sz));
        sw.setTag(R.id.tagColor, color);
        selectedSwatch = sw;
    }

    private android.graphics.Bitmap makeSwatch(int color, boolean selected, int size) {
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 3f, p);
        if (selected) {
            p.setStyle(android.graphics.Paint.Style.STROKE);
            p.setStrokeWidth(4f);
            p.setColor(0xFF40342B);
            canvas.drawCircle(size / 2f, size / 2f, size / 2f - 3f, p);
        }
        return bmp;
    }

    // ------------------------------------------------------------------
    // Save
    // ------------------------------------------------------------------

    private void saveImage() {
        final android.graphics.Bitmap bmp = coloringView.getWorkBitmap();
        if (bmp == null) return;
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            doSave(bmp);
        } else {
            if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                doSave(bmp);
            } else {
                requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 101);
            }
        }
    }

    private void doSave(final android.graphics.Bitmap bmp) {
        findViewById(R.id.btnSave).setEnabled(false);
        new Thread(() -> {
            final boolean ok = ImageUtils.saveToGallery(this, bmp);
            runOnUiThread(() -> {
                findViewById(R.id.btnSave).setEnabled(true);
                Toast.makeText(this, ok ? R.string.save_done : R.string.save_failed,
                        Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101 && grantResults.length > 0
                && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            doSave(coloringView.getWorkBitmap());
        } else {
            Toast.makeText(this, R.string.need_storage_permission, Toast.LENGTH_SHORT).show();
        }
    }
}
