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
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

public final class ModToggleView extends View {

    public interface Listener {
        void onModToggleRequested();

        void onModMoved(float deltaX, float deltaY, boolean finished);
    }

    private static final String LABEL_MOD = "♪";
    private static final String DESCRIPTION_ON = "音乐悬浮窗, 已展开";
    private static final String DESCRIPTION_OFF = "音乐悬浮窗, 已收起";
    private static final int INVALID_POINTER_ID = -1;
    private static final long PRESS_DURATION_MS = 90L;
    private static final long RELEASE_DURATION_MS = 150L;

    private final Paint surfacePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint detailPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF shadowRect = new RectF();
    private final RectF bgRect = new RectF();
    private final float density;
    private final float touchSlopSquared;

    private Listener listener;
    private boolean modOpen;
    private boolean trackingTouch;
    private boolean dragging;
    private int activePointerId = INVALID_POINTER_ID;
    private float downRawX;
    private float downRawY;
    private float lastRawX;
    private float lastRawY;

    private float centerX;
    private float centerY;
    private float visualRadius;
    private float touchRadius;
    private float borderWidth;
    private float cornerRadius;

    private float visualPress;
    private float animationFrom;
    private float animationTarget;
    private long animationStartTime;
    private long animationDuration;
    private boolean visualAnimating;

    public ModToggleView(Context context) {
        this(context, null);
    }

    public ModToggleView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ModToggleView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = getResources().getDisplayMetrics().density;
        float touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        touchSlopSquared = touchSlop * touchSlop;

        surfacePaint.setStyle(Paint.Style.FILL);
        detailPaint.setStyle(Paint.Style.FILL);
        detailPaint.setStrokeCap(Paint.Cap.ROUND);
        detailPaint.setStrokeJoin(Paint.Join.ROUND);

        setFocusable(true);
        setClickable(true);
        setSelected(false);
        updateContentDescription();
    }

    public void setListener(Listener value) {
        listener = value;
    }

    public void setModOpen(boolean open) {
        if (modOpen == open) return;
        modOpen = open;
        setSelected(open);
        updateContentDescription();
        invalidate();
        if (getWindowToken() != null) {
            sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        }
    }

    public boolean isModOpen() {
        return modOpen;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desired = Math.round(56.0f * density);
        int desiredWidth = desired + getPaddingLeft() + getPaddingRight();
        int desiredHeight = desired + getPaddingTop() + getPaddingBottom();
        desiredWidth = Math.max(desiredWidth, getSuggestedMinimumWidth());
        desiredHeight = Math.max(desiredHeight, getSuggestedMinimumHeight());
        setMeasuredDimension(resolveSize(desiredWidth, widthMeasureSpec),
                resolveSize(desiredHeight, heightMeasureSpec));
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);

        float left = getPaddingLeft();
        float top = getPaddingTop();
        float right = width - getPaddingRight();
        float bottom = height - getPaddingBottom();
        float contentWidth = Math.max(0.0f, right - left);
        float contentHeight = Math.max(0.0f, bottom - top);
        float shortSide = Math.min(contentWidth, contentHeight);

        centerX = left + contentWidth * 0.5f;
        centerY = top + contentHeight * 0.5f;
        visualRadius = Math.max(0.0f, Math.min(18.0f * density, shortSide * 0.34f));
        touchRadius = Math.min(shortSide * 0.5f,
                Math.max(visualRadius + 6.0f * density, 24.0f * density));
        borderWidth = Math.max(1.0f, Math.min(1.25f * density, visualRadius * 0.075f));

        cornerRadius = Math.max(0.0f, visualRadius * 2.0f * 0.22f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (visualRadius <= 0.0f) return;

        updateVisualAnimation(SystemClock.uptimeMillis());

        float boxSize = visualRadius * 2.0f;
        float halfBox = boxSize * 0.5f;
        float shadowOffset = (1.8f - visualPress * 0.8f) * density;
        float scale = 1.0f - visualPress * 0.075f;

        int save = canvas.save();
        canvas.scale(scale, scale, centerX, centerY);

        shadowRect.set(centerX - halfBox, centerY - halfBox + shadowOffset,
                centerX + halfBox, centerY + halfBox + shadowOffset);
        surfacePaint.setStyle(Paint.Style.FILL);
        surfacePaint.setColor(0x1A000000);
        canvas.drawRoundRect(shadowRect, cornerRadius, cornerRadius, surfacePaint);

        bgRect.set(centerX - halfBox, centerY - halfBox,
                centerX + halfBox, centerY + halfBox);
        surfacePaint.setColor(0xFFF2F2F7);
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, surfacePaint);

        surfacePaint.setStyle(Paint.Style.STROKE);
        surfacePaint.setStrokeWidth(0.5f * density);
        surfacePaint.setColor(0x33FFFFFF);
        canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, surfacePaint);

        float ringRadius = visualRadius * 0.42f;
        float dotRadius = Math.max(1.8f * density, visualRadius * 0.12f);
        int iconColor = modOpen ? 0xFF34C759 : 0xFF8E8E93;

        detailPaint.setStyle(Paint.Style.STROKE);
        detailPaint.setStrokeWidth(Math.max(1.5f * density, visualRadius * 0.08f));
        detailPaint.setColor(iconColor);
        canvas.drawCircle(centerX, centerY, ringRadius, detailPaint);

        detailPaint.setStyle(Paint.Style.FILL);
        detailPaint.setColor(iconColor);
        canvas.drawCircle(centerX, centerY, dotRadius, detailPaint);

        if (visualPress > 0.001f) {
            int alpha = Math.min(42, Math.round(visualPress * 42.0f));
            surfacePaint.setStyle(Paint.Style.FILL);
            surfacePaint.setColor((alpha << 24) | 0x000000);
            canvas.drawRoundRect(bgRect, cornerRadius, cornerRadius, surfacePaint);
        }

        canvas.restoreToCount(save);
        if (visualAnimating) postInvalidateOnAnimation();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!hitTouchTarget(event.getX(), event.getY())) return false;
                activePointerId = event.getPointerId(0);
                downRawX = event.getRawX();
                downRawY = event.getRawY();
                lastRawX = downRawX;
                lastRawY = downRawY;
                trackingTouch = true;
                dragging = false;
                setPressed(true);
                animatePressed(true);
                return true;

            case MotionEvent.ACTION_POINTER_DOWN:
                return trackingTouch;

            case MotionEvent.ACTION_MOVE:
                if (!trackingTouch) return false;
                int pointerIndex = event.findPointerIndex(activePointerId);
                if (pointerIndex < 0) {
                    finishTouch(true, false);
                    return true;
                }
                float rawX = getRawX(event, pointerIndex);
                float rawY = getRawY(event, pointerIndex);
                float totalX = rawX - downRawX;
                float totalY = rawY - downRawY;
                if (!dragging && totalX * totalX + totalY * totalY > touchSlopSquared) {
                    dragging = true;
                    setPressed(false);
                    animatePressed(false);
                    lastRawX = rawX;
                    lastRawY = rawY;
                    dispatchMove(totalX, totalY, false);
                } else if (dragging) {
                    float deltaX = rawX - lastRawX;
                    float deltaY = rawY - lastRawY;
                    lastRawX = rawX;
                    lastRawY = rawY;
                    if (deltaX != 0.0f || deltaY != 0.0f) {
                        dispatchMove(deltaX, deltaY, false);
                    }
                }
                return true;

            case MotionEvent.ACTION_POINTER_UP:
                if (trackingTouch
                        && event.getPointerId(event.getActionIndex()) == activePointerId) {
                    finishTouch(false, false);
                }
                return true;

            case MotionEvent.ACTION_UP:
                if (!trackingTouch) return false;
                boolean validUp = event.findPointerIndex(activePointerId) >= 0;
                boolean wasDragging = dragging;
                finishTouch(false, !wasDragging && validUp);
                return true;

            case MotionEvent.ACTION_CANCEL:
                if (trackingTouch) finishTouch(true, false);
                return true;

            default:
                return trackingTouch;
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        if (!isEnabled()) return false;
        Listener current = listener;
        if (current != null) current.onModToggleRequested();
        return true;
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.ToggleButton");
        info.setCheckable(true);
        info.setChecked(modOpen);
        info.setClickable(isEnabled());
        info.setText(LABEL_MOD);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (trackingTouch) finishTouch(true, false);
        visualAnimating = false;
        super.onDetachedFromWindow();
    }

    private void finishTouch(boolean canceled, boolean click) {
        boolean wasDragging = dragging;
        trackingTouch = false;
        dragging = false;
        activePointerId = INVALID_POINTER_ID;
        setPressed(false);
        animatePressed(false);
        if (wasDragging) dispatchMove(0.0f, 0.0f, true);
        if (!canceled && click) performClick();
    }

    private void dispatchMove(float deltaX, float deltaY, boolean finished) {
        Listener current = listener;
        if (current != null) current.onModMoved(deltaX, deltaY, finished);
    }

    private boolean hitTouchTarget(float x, float y) {
        float halfSize = touchRadius;
        return Math.abs(x - centerX) <= halfSize && Math.abs(y - centerY) <= halfSize;
    }

    private static float getRawX(MotionEvent event, int pointerIndex) {
        return event.getRawX() + event.getX(pointerIndex) - event.getX(0);
    }

    private static float getRawY(MotionEvent event, int pointerIndex) {
        return event.getRawY() + event.getY(pointerIndex) - event.getY(0);
    }

    private void animatePressed(boolean pressed) {
        long now = SystemClock.uptimeMillis();
        updateVisualAnimation(now);
        float target = pressed ? 1.0f : 0.0f;
        if (!visualAnimating && Math.abs(visualPress - target) < 0.001f) return;
        animationFrom = visualPress;
        animationTarget = target;
        animationStartTime = now;
        animationDuration = pressed ? PRESS_DURATION_MS : RELEASE_DURATION_MS;
        visualAnimating = true;
        invalidate();
    }

    private void updateVisualAnimation(long now) {
        if (!visualAnimating) return;
        float elapsed = (float) (now - animationStartTime);
        float t = animationDuration <= 0L ? 1.0f : elapsed / animationDuration;
        if (t >= 1.0f) {
            visualPress = animationTarget;
            visualAnimating = false;
            return;
        }
        t = clamp(t, 0.0f, 1.0f);
        float eased = 1.0f - (1.0f - t) * (1.0f - t) * (1.0f - t);
        visualPress = animationFrom + (animationTarget - animationFrom) * eased;
    }

    private void updateContentDescription() {
        setContentDescription(modOpen ? DESCRIPTION_ON : DESCRIPTION_OFF);
    }

    private static float clamp(float value, float min, float max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
