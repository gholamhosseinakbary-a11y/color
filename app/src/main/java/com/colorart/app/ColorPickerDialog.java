package com.colorart.app;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Full HSV color picker (saturation/value square + hue bar) built with framework classes only. */
public class ColorPickerDialog extends Dialog {

    public interface OnColorPicked {
        void onColorPicked(int color);
    }

    private float hue = 0f, sat = 1f, val = 1f;
    private SvView svView;
    private HueBar hueBar;
    private View preview;
    private final OnColorPicked callback;

    public ColorPickerDialog(Context context, int initial, OnColorPicked cb) {
        super(context);
        this.callback = cb;
        Color.colorToHSV(initial, new float[]{hue, sat, val});
        buildUi(context);
    }

    private int current() {
        return Color.HSVToColor(new float[]{hue, sat, val});
    }

    private void buildUi(Context ctx) {
        int pad = dp(20);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, dp(16), pad, dp(12));
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView title = new TextView(ctx);
        title.setText(R.string.color_picker_title);
        title.setTextSize(18);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(0xFF40342B);
        title.setPadding(0, 0, 0, dp(12));
        root.addView(title, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        svView = new SvView(ctx);
        root.addView(svView, new LinearLayout.LayoutParams(dp(280), dp(220)));

        hueBar = new HueBar(ctx);
        LinearLayout.LayoutParams hb = new LinearLayout.LayoutParams(dp(280), dp(36));
        hb.topMargin = dp(12);
        root.addView(hueBar, hb);

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(280), dp(44));
        rp.topMargin = dp(12);
        row.setLayoutParams(rp);

        preview = new View(ctx);
        LinearLayout.LayoutParams pv = new LinearLayout.LayoutParams(0, dp(36), 1f);
        preview.setLayoutParams(pv);
        preview.setBackgroundColor(current());
        row.addView(preview);

        Button ok = new Button(ctx);
        ok.setText(R.string.ok);
        ok.setTextColor(Color.WHITE);
        ok.setTextSize(14);
        ok.setBackgroundResource(R.drawable.pill_accent);
        LinearLayout.LayoutParams okLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
        okLp.leftMargin = dp(12);
        ok.setLayoutParams(okLp);
        ok.setOnClickListener(v -> {
            if (callback != null) callback.onColorPicked(current());
            dismiss();
        });
        row.addView(ok);

        Button cancel = new Button(ctx);
        cancel.setText(R.string.cancel);
        cancel.setTextColor(0xFF40342B);
        cancel.setTextSize(14);
        cancel.setBackgroundResource(R.drawable.toggle_off);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
        clp.leftMargin = dp(8);
        cancel.setLayoutParams(clp);
        cancel.setOnClickListener(v -> dismiss());
        row.addView(cancel);

        root.addView(row);
        setContentView(root);
    }

    private int dp(int v) {
        return Math.round(v * getContext().getResources().getDisplayMetrics().density);
    }

    // ------------------------------------------------------------------

    private class SvView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        SvView(Context c) { super(c); }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            rect.set(0, 0, w, h);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (getWidth() == 0 || getHeight() == 0) return;
            int baseColor = Color.HSVToColor(new float[]{hue, 1f, 1f});
            paint.setColor(baseColor);
            paint.setShader(null);
            canvas.drawRect(rect, paint);
            paint.setShader(new LinearGradient(0, 0, getWidth(), 0,
                    Color.WHITE, 0x00FFFFFF, Shader.TileMode.CLAMP));
            canvas.drawRect(rect, paint);
            paint.setShader(new LinearGradient(0, 0, 0, getHeight(),
                    0x00000000, Color.BLACK, Shader.TileMode.CLAMP));
            canvas.drawRect(rect, paint);
            paint.setShader(null);
            // marker
            float x = sat * getWidth();
            float y = (1f - val) * getHeight();
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            canvas.drawCircle(x, y, dp(9), paint);
            paint.setColor(Color.BLACK);
            paint.setStrokeWidth(dp(1));
            canvas.drawCircle(x, y, dp(10), paint);
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            float x = e.getX(), y = e.getY();
            sat = Math.max(0f, Math.min(1f, x / Math.max(1, getWidth())));
            val = Math.max(0f, Math.min(1f, 1f - y / Math.max(1, getHeight())));
            preview.setBackgroundColor(current());
            invalidate();
            return true;
        }
    }

    private class HueBar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        HueBar(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas canvas) {
            if (getWidth() == 0) return;
            paint.setShader(new LinearGradient(0, 0, getWidth(), 0,
                    new int[]{0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000},
                    null, Shader.TileMode.CLAMP));
            RectF r = new RectF(0, 0, getWidth(), getHeight());
            canvas.drawRoundRect(r, dp(18), dp(18), paint);
            paint.setShader(null);
            float x = hue / 360f * getWidth();
            paint.setColor(Color.WHITE);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(4));
            canvas.drawCircle(x, getHeight() / 2f, dp(14), paint);
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            hue = (e.getX() / Math.max(1, getWidth())) * 360f;
            hue = Math.max(0f, Math.min(359.9f, hue));
            preview.setBackgroundColor(current());
            svView.invalidate();
            invalidate();
            return true;
        }
    }
}
