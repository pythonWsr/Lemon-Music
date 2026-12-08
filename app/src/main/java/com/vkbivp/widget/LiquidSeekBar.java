package com.vkbivp.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.barbatos.ui.yetaiboli.BackdropLiquidRenderer;

/**
 * 液态玻璃进度条：轨道/进度胶囊与滑块圆球都来自 BackdropLiquidRenderer。
 */
public class LiquidSeekBar extends View {

    public interface OnSeekListener {
        void onSeeking(float progress);
        void onSeekCommitted(float progress);
    }

    private final BackdropLiquidRenderer renderer = new BackdropLiquidRenderer();
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private float progress = 0f;
    private float shown = 0f;
    private boolean dragging = false;
    private float press = 0f;
    private float velocity = 0f;
    private OnSeekListener listener;

    public LiquidSeekBar(Context context) {
        this(context, null);
    }

    public LiquidSeekBar(Context context, AttributeSet attrs) {
        super(context, attrs);
        fillPaint.setColor(0xFF8B5CF6);
        setClickable(true);
    }

    public void setOnSeekListener(OnSeekListener value) {
        listener = value;
    }

    public void setProgress(float value) {
        progress = clamp(value);
        if (!dragging) {
            shown = progress;
            invalidate();
        }
    }

    public float getProgress() {
        return shown;
    }

    private float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int h = resolveSize(dp(30), heightMeasureSpec);
        setMeasuredDimension(resolveSize(getSuggestedMinimumWidth(), widthMeasureSpec), h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float barH = dp(10);
        float top = (h - barH) * 0.5f;
        float bottom = top + barH;
        float save = velocity;

        renderer.drawCapsule(canvas, dp(2), top, w - dp(2), bottom,
                0x22FFFFFF, press, save * 0.4f);

        float px = dp(2) + (w - dp(4)) * shown;
        if (px > dp(4)) {
            rect.set(dp(2), top, px, bottom);
            fillPaint.setAlpha(230);
            canvas.drawRoundRect(rect, barH * 0.5f, barH * 0.5f, fillPaint);
        }

        renderer.drawOrb(canvas, px, h * 0.5f, barH * 0.82f,
                0xFFFFFFFF, press, save);
    }

    private void updateFromTouch(float x) {
        float w = getWidth() - dp(4);
        if (w <= 0) return;
        float next = clamp((x - dp(2)) / w);
        velocity = (next - shown) * 8f;
        shown = next;
        if (listener != null) listener.onSeeking(shown);
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                press = 1f;
                updateFromTouch(event.getX());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) updateFromTouch(event.getX());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                press = 0f;
                velocity = 0f;
                if (event.getActionMasked() == MotionEvent.ACTION_UP && listener != null) {
                    listener.onSeekCommitted(shown);
                }
                invalidate();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }
}