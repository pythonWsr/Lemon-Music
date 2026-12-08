/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;

public final class DockBarView extends View {

    public interface Listener {
        void onDockClicked();
        void onDockMoved(float deltaX, float deltaY);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private final RectF iconRect = new RectF();
    private Listener listener;
    private LinearGradient barGradient;
    private float downRawX;
    private float downRawY;
    private float lastRawX;
    private float lastRawY;
    private boolean dragging;

    public DockBarView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        paint.setStyle(Paint.Style.FILL);
        iconPaint.setStyle(Paint.Style.FILL);
        setFocusable(false);
    }

    public void setListener(Listener value) {
        listener = value;
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        float horizontalPadding = 8.0f;
        float top = 10.0f;
        float bottom = height - 10.0f;
        barRect.set(horizontalPadding, top, width - horizontalPadding, bottom);
        float iconSize = Math.min(62.0f, bottom - top - 12.0f);
        float iconLeft = width * 0.5f - iconSize * 0.5f;
        float iconTop = height * 0.5f - iconSize * 0.5f;
        iconRect.set(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize);
        barGradient = new LinearGradient(0.0f, top, 0.0f, bottom,
                new int[]{0xE8FFFFFF, 0xD8E9EBEF, 0xC8C8CCD3},
                new float[]{0.0f, 0.55f, 1.0f}, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float radius = barRect.height() * 0.30f;

        paint.setShader(null);
        paint.setColor(0x38000000);
        paint.setShadowLayer(14.0f, 0.0f, 5.0f, 0x60000000);
        canvas.drawRoundRect(barRect, radius, radius, paint);
        paint.clearShadowLayer();

        paint.setShader(barGradient);
        canvas.drawRoundRect(barRect, radius, radius, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.0f);
        paint.setColor(0x70FFFFFF);
        canvas.drawRoundRect(barRect.left + 1.0f, barRect.top + 1.0f,
                barRect.right - 1.0f, barRect.bottom - 1.0f, radius, radius, paint);
        paint.setStyle(Paint.Style.FILL);

        iconPaint.setColor(0x30000000);
        canvas.drawRoundRect(iconRect.left + 1.5f, iconRect.top + 3.0f,
                iconRect.right + 1.5f, iconRect.bottom + 3.0f, 15.0f, 15.0f, iconPaint);
        iconPaint.setColor(0xFF0B75F0);
        canvas.drawRoundRect(iconRect, 15.0f, 15.0f, iconPaint);
        iconPaint.setColor(0x40FFFFFF);
        canvas.drawRoundRect(iconRect.left + 5.0f, iconRect.top + 4.0f,
                iconRect.right - 5.0f, iconRect.centerY(), 11.0f, 11.0f, iconPaint);

        iconPaint.setColor(Color.WHITE);
        iconPaint.setTextAlign(Paint.Align.CENTER);
        iconPaint.setFakeBoldText(true);
        iconPaint.setTextSize(28.0f);
        Paint.FontMetrics metrics = iconPaint.getFontMetrics();
        float baseline = iconRect.centerY() - (metrics.ascent + metrics.descent) * 0.5f;
        canvas.drawText(".", iconRect.centerX(), baseline, iconPaint);
        iconPaint.setFakeBoldText(false);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float rawX = event.getRawX();
        float rawY = event.getRawY();
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downRawX = rawX;
                downRawY = rawY;
                lastRawX = rawX;
                lastRawY = rawY;
                dragging = false;
                return true;

            case MotionEvent.ACTION_MOVE:
                float totalDx = rawX - downRawX;
                float totalDy = rawY - downRawY;
                if (!dragging && totalDx * totalDx + totalDy * totalDy > 100.0f) dragging = true;
                lastRawX = rawX;
                lastRawY = rawY;
                return true;

            case MotionEvent.ACTION_UP:
                if (!dragging && listener != null) listener.onDockClicked();
                dragging = false;
                return true;

            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;

            default:
                return super.onTouchEvent(event);
        }
    }
}
