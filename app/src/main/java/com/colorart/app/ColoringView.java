package com.colorart.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;

import java.util.LinkedList;

/**
 * Coloring surface: pinch zoom + pan, double-tap zoom, flood-fill bucket,
 * free brush (multiply blend keeps the black lines visible), undo & clear.
 */
public class ColoringView extends View {

    public static final int MODE_FILL = 0;
    public static final int MODE_BRUSH = 1;

    public interface Listener {
        void onUndoChanged(boolean canUndo);
    }

    private static final int TOUCH_NONE = 0, TOUCH_DRAG = 1, TOUCH_ZOOM = 2, TOUCH_DRAW = 3;
    private static final float TOUCH_SLOP = 30f;
    private static final long MAX_TAP_MS = 350;
    private static final int MAX_UNDO = 6;
    private static final int FILL_TOLERANCE = 48;

    private Bitmap base, work;
    private Canvas workCanvas;
    private final Matrix matrix = new Matrix();
    private final Matrix inverse = new Matrix();
    private boolean pendingFit = true;
    private float minScale = 1f;
    private static final float MAX_ZOOM = 8f;

    private int mode = MODE_FILL;
    private int color = Color.BLACK;
    private float brushWidth = 16f;

    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Paint brushPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int touchMode = TOUCH_NONE;
    private final android.graphics.PointF start = new android.graphics.PointF();
    private final android.graphics.PointF last = new android.graphics.PointF();
    private final android.graphics.PointF mid = new android.graphics.PointF();
    private float lastDist = 0f;
    private long downTime = 0;
    private float lastBx = 0f, lastBy = 0f;

    private final GestureDetector gesture;
    private final LinkedList<Bitmap> undoStack = new LinkedList<>();
    private Listener listener;

    public ColoringView(Context context) {
        this(context, null);
    }

    public ColoringView(Context context, AttributeSet attrs) {
        super(context, attrs);
        brushPaint.setStyle(Paint.Style.STROKE);
        brushPaint.setStrokeCap(Paint.Cap.ROUND);
        brushPaint.setStrokeJoin(Paint.Join.ROUND);
        brushPaint.setStrokeWidth(brushWidth);
        brushPaint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY));

        gesture = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (work == null) return true;
                float cur = currentScale();
                if (cur > minScale * 1.8f) resetZoom();
                else zoomAt(e.getX(), e.getY(), minScale * 3f);
                return true;
            }
        });
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public int getMode() { return mode; }

    public void setMode(int m) {
        mode = m;
        endStroke();
    }

    public void setColor(int c) { color = c; }

    public int getColor() { return color; }

    public void setBrushWidth(float w) {
        brushWidth = w;
        brushPaint.setStrokeWidth(w);
    }

    public void setBaseBitmap(Bitmap source) {
        for (Bitmap b : undoStack) b.recycle();
        undoStack.clear();
        if (work != null) work.recycle();
        if (base != null && base != work) base.recycle();

        base = source.copy(Bitmap.Config.ARGB_8888, false);
        work = source.copy(Bitmap.Config.ARGB_8888, true);
        workCanvas = new Canvas(work);
        pendingFit = true;
        notifyUndo();
        requestLayout();
        invalidate();
    }

    public Bitmap getWorkBitmap() { return work; }

    // ------------------------------------------------------------------
    // Zoom helpers
    // ------------------------------------------------------------------

    public void resetZoom() {
        if (work == null || getWidth() == 0 || getHeight() == 0) return;
        applyFit();
        invalidate();
    }

    private void applyFit() {
        float bw = work.getWidth(), bh = work.getHeight();
        float vw = getWidth(), vh = getHeight();
        float s = Math.min(vw / bw, vh / bh) * 0.95f;
        minScale = s;
        matrix.reset();
        matrix.postScale(s, s);
        matrix.postTranslate((vw - bw * s) / 2f, (vh - bh * s) / 2f);
        matrix.invert(inverse);
        pendingFit = false;
    }

    private void zoomAt(float x, float y, float targetScale) {
        float cur = currentScale();
        float f = targetScale / cur;
        if (f <= 0) return;
        matrix.postScale(f, f, x, y);
        clampMatrix();
        invalidate();
    }

    private float currentScale() {
        float[] v = new float[9];
        matrix.getValues(v);
        return v[Matrix.MSCALE_X];
    }

    private void clampMatrix() {
        if (work == null || getWidth() == 0 || getHeight() == 0) return;
        RectF r = new RectF(0, 0, work.getWidth(), work.getHeight());
        matrix.mapRect(r);
        float vw = getWidth(), vh = getHeight();
        float dx, dy;
        if (r.width() <= vw) dx = (vw - r.width()) / 2f - r.left;
        else if (r.left > 0) dx = -r.left;
        else if (r.right < vw) dx = vw - r.right;
        else dx = 0;
        if (r.height() <= vh) dy = (vh - r.height()) / 2f - r.top;
        else if (r.top > 0) dy = -r.top;
        else if (r.bottom < vh) dy = vh - r.bottom;
        else dy = 0;
        matrix.postTranslate(dx, dy);
        matrix.invert(inverse);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (work != null && pendingFit && w > 0 && h > 0) applyFit();
    }

    // ------------------------------------------------------------------
    // Drawing / filling
    // ------------------------------------------------------------------

    private void toBitmap(float sx, float sy, android.graphics.PointF out) {
        float[] pts = {sx, sy};
        inverse.mapPoints(pts);
        out.set(pts[0], pts[1]);
    }

    private void pushUndo() {
        if (work == null) return;
        Bitmap snap = work.copy(Bitmap.Config.ARGB_8888, false);
        undoStack.addLast(snap);
        while (undoStack.size() > MAX_UNDO) {
            Bitmap old = undoStack.removeFirst();
            if (old != null) old.recycle();
        }
        notifyUndo();
    }

    public void undo() {
        if (undoStack.isEmpty()) return;
        Bitmap prev = undoStack.removeLast();
        Bitmap old = work;
        work = prev;
        workCanvas = new Canvas(work);
        if (old != null && old != base && !undoStack.contains(old)) old.recycle();
        notifyUndo();
        invalidate();
    }

    public void clearAll() {
        if (work == null || base == null) return;
        pushUndo();
        Bitmap fresh = base.copy(Bitmap.Config.ARGB_8888, true);
        Bitmap old = work;
        work = fresh;
        workCanvas = new Canvas(work);
        if (old != null) old.recycle();
        invalidate();
    }

    public boolean canUndo() { return !undoStack.isEmpty(); }

    private void notifyUndo() {
        if (listener != null) listener.onUndoChanged(canUndo());
    }

    private void doFill(float sx, float sy) {
        if (work == null) return;
        android.graphics.PointF p = new android.graphics.PointF();
        toBitmap(sx, sy, p);
        int bx = Math.round(p.x), by = Math.round(p.y);
        if (bx < 0 || by < 0 || bx >= work.getWidth() || by >= work.getHeight()) return;
        int c = work.getPixel(bx, by);
        int cr = (c >> 16) & 0xFF, cg = (c >> 8) & 0xFF, cb = c & 0xFF;
        int nr = (color >> 16) & 0xFF, ng = (color >> 8) & 0xFF, nb = color & 0xFF;
        if (Math.abs(cr - nr) + Math.abs(cg - ng) + Math.abs(cb - nb) <= 24) return; // already this color
        pushUndo();
        FloodFiller.floodFill(work, bx, by, color, FILL_TOLERANCE);
        invalidate();
    }

    private void beginStroke(float sx, float sy) {
        pushUndo();
        android.graphics.PointF p = new android.graphics.PointF();
        toBitmap(sx, sy, p);
        lastBx = p.x;
        lastBy = p.y;
        brushPaint.setColor(color);
        workCanvas.drawCircle(p.x, p.y, brushWidth / 2f, brushPaint);
        invalidate();
    }

    private void strokeTo(float sx, float sy) {
        if (workCanvas == null) return;
        android.graphics.PointF p = new android.graphics.PointF();
        toBitmap(sx, sy, p);
        workCanvas.drawLine(lastBx, lastBy, p.x, p.y, brushPaint);
        lastBx = p.x;
        lastBy = p.y;
        invalidate();
    }

    private void endStroke() {
        touchMode = TOUCH_NONE;
    }

    // ------------------------------------------------------------------
    // Touch handling
    // ------------------------------------------------------------------

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (work == null) return true;
        gesture.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchMode = TOUCH_NONE;
                start.set(e.getX(), e.getY());
                last.set(e.getX(), e.getY());
                downTime = System.currentTimeMillis();
                break;

            case MotionEvent.ACTION_POINTER_DOWN:
                if (e.getPointerCount() >= 2) {
                    lastDist = spacing(e);
                    midPoint(e, mid);
                    last.set(mid.x, mid.y);
                    touchMode = TOUCH_ZOOM;
                }
                break;

            case MotionEvent.ACTION_MOVE: {
                if (touchMode == TOUCH_ZOOM && e.getPointerCount() >= 2) {
                    float d = spacing(e);
                    midPoint(e, mid);
                    if (lastDist > 0 && d > 0) {
                        float s = d / lastDist;
                        float cur = currentScale();
                        float next = cur * s;
                        if (next < minScale) s = minScale / cur;
                        if (next > minScale * MAX_ZOOM) s = minScale * MAX_ZOOM / cur;
                        matrix.postScale(s, s, mid.x, mid.y);
                        matrix.postTranslate(mid.x - last.x, mid.y - last.y);
                        clampMatrix();
                        invalidate();
                    }
                    lastDist = d;
                    last.set(mid.x, mid.y);
                } else if (touchMode == TOUCH_DRAG) {
                    matrix.postTranslate(e.getX() - last.x, e.getY() - last.y);
                    last.set(e.getX(), e.getY());
                    clampMatrix();
                    invalidate();
                } else if (touchMode == TOUCH_NONE) {
                    float dist = Math.abs(e.getX() - start.x) + Math.abs(e.getY() - start.y);
                    if (dist > TOUCH_SLOP) {
                        if (mode == MODE_BRUSH) {
                            touchMode = TOUCH_DRAW;
                            beginStroke(e.getX(), e.getY());
                        } else {
                            touchMode = TOUCH_DRAG;
                        }
                    }
                } else if (touchMode == TOUCH_DRAW) {
                    strokeTo(e.getX(), e.getY());
                }
                break;
            }

            case MotionEvent.ACTION_UP: {
                if (touchMode == TOUCH_NONE && mode == MODE_FILL
                        && System.currentTimeMillis() - downTime < MAX_TAP_MS) {
                    doFill(e.getX(), e.getY());
                } else if (touchMode == TOUCH_NONE && mode == MODE_BRUSH
                        && System.currentTimeMillis() - downTime < MAX_TAP_MS) {
                    beginStroke(e.getX(), e.getY()); // dot
                }
                touchMode = TOUCH_NONE;
                break;
            }

            case MotionEvent.ACTION_POINTER_UP:
                if (touchMode == TOUCH_ZOOM && e.getPointerCount() <= 2) {
                    touchMode = TOUCH_NONE;
                    int idx = e.getActionIndex() == 0 ? 1 : 0;
                    if (idx < e.getPointerCount()) last.set(e.getX(idx), e.getY(idx));
                }
                break;

            case MotionEvent.ACTION_CANCEL:
                touchMode = TOUCH_NONE;
                break;
        }
        return true;
    }

    private float spacing(MotionEvent e) {
        float dx = e.getX(0) - e.getX(1);
        float dy = e.getY(0) - e.getY(1);
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private void midPoint(MotionEvent e, android.graphics.PointF out) {
        out.set((e.getX(0) + e.getX(1)) / 2f, (e.getY(0) + e.getY(1)) / 2f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (work != null) {
            canvas.drawColor(Color.WHITE);
            canvas.drawBitmap(work, matrix, bmpPaint);
        }
    }
}
