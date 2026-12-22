package com.ddh.jsbHelper;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;

import androidx.appcompat.widget.AppCompatImageView;

/** 原生 ImageView 的缩放扩展：双指 1~4 倍、双击放大/还原。 */
public class ZoomImageView extends AppCompatImageView {
    private final Matrix matrix = new Matrix();
    private float scale = 1f, baseScale = 1f;
    private float lastX, lastY;
    private boolean dragging;
    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;

    public ZoomImageView(Context c, AttributeSet a) {
        super(c, a);
        setScaleType(ScaleType.MATRIX);
        scaleDetector = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                float f = d.getScaleFactor();
                float ns = Math.max(baseScale, Math.min(baseScale * 4f, scale * f));
                f = ns / scale;
                scale = ns;
                matrix.postScale(f, f, d.getFocusX(), d.getFocusY());
                fixBounds();
                setImageMatrix(matrix);
                return true;
            }
        });
        gestureDetector = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) {
                if (scale > baseScale + 0.05f) reset();
                else { scale = baseScale * 2f; matrix.postScale(2f, 2f, e.getX(), e.getY()); fixBounds(); setImageMatrix(matrix); }
                return true;
            }
        });
    }

    @Override public void setImageBitmap(android.graphics.Bitmap bm) {
        super.setImageBitmap(bm);
        post(this::reset);
    }

    private void reset() {
        if (getDrawable() == null || getWidth() == 0 || getHeight() == 0) return;
        float iw = getDrawable().getIntrinsicWidth(), ih = getDrawable().getIntrinsicHeight();
        if (iw <= 0 || ih <= 0) return;
        baseScale = Math.min(getWidth() / iw, getHeight() / ih);
        scale = baseScale;
        matrix.reset();
        matrix.postScale(baseScale, baseScale);
        matrix.postTranslate((getWidth() - iw * baseScale) / 2f, (getHeight() - ih * baseScale) / 2f);
        setImageMatrix(matrix);
    }

    private void fixBounds() {
        if (getDrawable() == null) return;
        RectF r = new RectF(0, 0, getDrawable().getIntrinsicWidth(), getDrawable().getIntrinsicHeight());
        matrix.mapRect(r);
        float dx = 0, dy = 0;
        if (r.width() <= getWidth()) dx = (getWidth() - r.width()) / 2f - r.left;
        else if (r.left > 0) dx = -r.left;
        else if (r.right < getWidth()) dx = getWidth() - r.right;
        if (r.height() <= getHeight()) dy = (getHeight() - r.height()) / 2f - r.top;
        else if (r.top > 0) dy = -r.top;
        else if (r.bottom < getHeight()) dy = getHeight() - r.bottom;
        matrix.postTranslate(dx, dy);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        scaleDetector.onTouchEvent(e);
        gestureDetector.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: lastX = e.getX(); lastY = e.getY(); dragging = true; break;
            case MotionEvent.ACTION_MOVE:
                if (dragging && e.getPointerCount() == 1) {
                    float dx = e.getX() - lastX, dy = e.getY() - lastY;
                    lastX = e.getX(); lastY = e.getY();
                    matrix.postTranslate(dx, dy);
                    fixBounds();
                    setImageMatrix(matrix);
                }
                break;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: dragging = false; break;
        }
        return true;
    }
}
