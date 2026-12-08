/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.zuj;

import android.graphics.RectF;
import android.view.MotionEvent;

public final class IOSComponentController {
    public interface Listener {
        void onPressedChanged(String id, int type, boolean pressed);
        void onSliderChanged(String id, float normalizedValue, boolean committed);
        void onClick(String id, int type, int value);
        void onCancelled(String id, int type);
    }

    public static class ListenerAdapter implements Listener {
        public void onPressedChanged(String id, int type, boolean pressed) {}
        public void onSliderChanged(String id, float normalizedValue, boolean committed) {}
        public void onClick(String id, int type, int value) {}
        public void onCancelled(String id, int type) {}
    }

    private final IOSHitRegistry registry;
    private final RectF capturedBounds = new RectF();
    private Listener listener;
    private String capturedId;
    private int capturedType;
    private int capturedValue;
    private int activePointerId = -1;
    private boolean pressed;
    private boolean sliderCaptured;
    private float sliderValue;

    public IOSComponentController(IOSHitRegistry registry) {
        if (registry == null) throw new IllegalArgumentException("registry == null");
        this.registry = registry;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public Listener getListener() { return listener; }

    public boolean onTouchEvent(MotionEvent event) {
        if (event == null) return false;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            cancelInternal(false);
            IOSHitRegistry.Hit hit = registry.hitScreen(event.getRawX(), event.getRawY());
            if (hit == null) return false;
            capturedId = hit.id;
            capturedType = hit.type;
            capturedValue = hit.value;
            hit.getBounds(capturedBounds);
            activePointerId = event.getPointerId(0);
            sliderCaptured = capturedType == IOSHitRegistry.TYPE_SLIDER;
            setPressed(true);
            if (sliderCaptured) dispatchSlider(event.getRawX(), false);
            return true;
        }

        if (capturedId == null) return false;

        if (action == MotionEvent.ACTION_MOVE) {
            int index = event.findPointerIndex(activePointerId);
            if (index < 0) {
                cancel();
                return true;
            }
            float rawX = event.getRawX();
            float rawY = event.getRawY();
            if (sliderCaptured) {
                dispatchSlider(rawX, false);
            } else {
                setPressed(containsScreen(rawX, rawY));
            }
            return true;
        }

        if (action == MotionEvent.ACTION_UP) {
            float rawX = event.getRawX();
            float rawY = event.getRawY();
            if (sliderCaptured) {
                dispatchSlider(rawX, true);
                setPressed(false);
                clearCapture();
            } else {
                boolean commit = containsScreen(rawX, rawY);
                String id = capturedId;
                int type = capturedType;
                int value = capturedValue;
                setPressed(false);
                clearCapture();
                if (commit && listener != null) listener.onClick(id, type, value);
            }
            return true;
        }

        if (action == MotionEvent.ACTION_CANCEL) {
            cancel();
            return true;
        }

        if (action == MotionEvent.ACTION_POINTER_UP) {
            int index = event.getActionIndex();
            if (index >= 0 && event.getPointerId(index) == activePointerId) {
                cancel();
            }
            return true;
        }
        return true;
    }

    public void cancel() {
        cancelInternal(true);
    }

    public boolean isCaptured() { return capturedId != null; }
    public boolean isSliderCaptured() { return sliderCaptured; }
    public boolean isPressed() { return pressed; }
    public boolean isPressed(String id, int type) {
        return pressed && capturedType == type && capturedId != null && capturedId.equals(id);
    }
    public String getCapturedId() { return capturedId; }
    public int getCapturedType() { return capturedType; }
    public int getCapturedValue() { return capturedValue; }
    public float getSliderNormalizedValue() { return sliderValue; }

    private boolean containsScreen(float screenX, float screenY) {
        return capturedBounds.contains(registry.screenToContentX(screenX),
                registry.screenToContentY(screenY));
    }

    private void dispatchSlider(float screenX, boolean committed) {
        float width = capturedBounds.width();
        sliderValue = width > 0f
                ? IOSMotion.clamp01((registry.screenToContentX(screenX) - capturedBounds.left) / width)
                : 0f;
        if (listener != null) listener.onSliderChanged(capturedId, sliderValue, committed);
    }

    private void setPressed(boolean newPressed) {
        if (pressed == newPressed) return;
        pressed = newPressed;
        if (listener != null && capturedId != null) {
            listener.onPressedChanged(capturedId, capturedType, newPressed);
        }
    }

    private void cancelInternal(boolean notifyCancel) {
        if (capturedId == null) return;
        String id = capturedId;
        int type = capturedType;
        setPressed(false);
        clearCapture();
        if (notifyCancel && listener != null) listener.onCancelled(id, type);
    }

    private void clearCapture() {
        capturedId = null;
        capturedType = IOSHitRegistry.TYPE_ANY;
        capturedValue = 0;
        activePointerId = -1;
        sliderCaptured = false;
        pressed = false;
        capturedBounds.setEmpty();
    }
}
