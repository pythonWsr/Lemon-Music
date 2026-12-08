/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.zuj;

import android.graphics.RectF;

import java.util.ArrayList;

public final class IOSHitRegistry {
    public static final int TYPE_TOGGLE = 1;
    public static final int TYPE_SLIDER = 2;
    public static final int TYPE_RADIO = 3;
    public static final int TYPE_NAVIGATION = 4;
    public static final int TYPE_ACTION = 5;
    public static final int TYPE_ANY = 0;

    public static final class Hit {
        private final RectF bounds = new RectF();
        public String id;
        public int type;
        public int value;
        public int priority;
        private int drawOrder;

        public RectF getBounds(RectF out) {
            if (out != null) out.set(bounds);
            return out;
        }

        public float getLeft() { return bounds.left; }
        public float getTop() { return bounds.top; }
        public float getRight() { return bounds.right; }
        public float getBottom() { return bounds.bottom; }
        public float width() { return bounds.width(); }
        public float height() { return bounds.height(); }
        public boolean containsContent(float x, float y) { return bounds.contains(x, y); }
    }

    private final ArrayList<Hit> entries = new ArrayList<Hit>();
    private int size;
    private float screenOriginX;
    private float screenOriginY;
    private float contentScrollX;
    private float contentScrollY;

    public void beginFrame(float screenOriginX, float screenOriginY,
                           float contentScrollX, float contentScrollY) {
        size = 0;
        setTransform(screenOriginX, screenOriginY, contentScrollX, contentScrollY);
    }

    public void beginFrame(float screenOriginX, float screenOriginY, float contentScrollY) {
        beginFrame(screenOriginX, screenOriginY, 0f, contentScrollY);
    }

    public void setTransform(float screenOriginX, float screenOriginY,
                             float contentScrollX, float contentScrollY) {
        this.screenOriginX = screenOriginX;
        this.screenOriginY = screenOriginY;
        this.contentScrollX = contentScrollX;
        this.contentScrollY = contentScrollY;
    }

    public Hit register(String id, int type, float left, float top,
                        float right, float bottom) {
        return register(id, type, left, top, right, bottom, 0, 0);
    }

    public Hit register(String id, int type, float left, float top,
                        float right, float bottom, int value, int priority) {
        if (id == null) throw new IllegalArgumentException("id == null");
        if (type < TYPE_TOGGLE || type > TYPE_ACTION) {
            throw new IllegalArgumentException("Unknown hit type: " + type);
        }
        Hit hit;
        if (size < entries.size()) {
            hit = entries.get(size);
        } else {
            hit = new Hit();
            entries.add(hit);
        }
        hit.id = id;
        hit.type = type;
        hit.value = value;
        hit.priority = priority;
        hit.drawOrder = size++;
        hit.bounds.set(Math.min(left, right), Math.min(top, bottom),
                Math.max(left, right), Math.max(top, bottom));
        return hit;
    }

    public Hit registerToggle(String id, float l, float t, float r, float b) {
        return register(id, TYPE_TOGGLE, l, t, r, b);
    }

    public Hit registerSlider(String id, float l, float t, float r, float b) {
        return register(id, TYPE_SLIDER, l, t, r, b, 0, 10);
    }

    public Hit registerRadio(String id, int value, float l, float t, float r, float b) {
        return register(id, TYPE_RADIO, l, t, r, b, value, 0);
    }

    public Hit registerNavigation(String id, int value, float l, float t, float r, float b) {
        return register(id, TYPE_NAVIGATION, l, t, r, b, value, 0);
    }

    public Hit registerAction(String id, float l, float t, float r, float b) {
        return register(id, TYPE_ACTION, l, t, r, b);
    }

    public Hit hitScreen(float screenX, float screenY) {
        return hitContent(screenToContentX(screenX), screenToContentY(screenY), TYPE_ANY);
    }

    public Hit hitScreen(float screenX, float screenY, int requiredType) {
        return hitContent(screenToContentX(screenX), screenToContentY(screenY), requiredType);
    }

    public Hit hitContent(float contentX, float contentY) {
        return hitContent(contentX, contentY, TYPE_ANY);
    }

    public Hit hitContent(float contentX, float contentY, int requiredType) {
        Hit best = null;
        for (int i = 0; i < size; i++) {
            Hit candidate = entries.get(i);
            if ((requiredType == TYPE_ANY || candidate.type == requiredType)
                    && candidate.bounds.contains(contentX, contentY)
                    && (best == null || candidate.priority > best.priority
                    || (candidate.priority == best.priority
                    && candidate.drawOrder > best.drawOrder))) {
                best = candidate;
            }
        }
        return best;
    }

    public Hit find(String id, int type) {
        if (id == null) return null;
        for (int i = size - 1; i >= 0; i--) {
            Hit hit = entries.get(i);
            if (hit.type == type && id.equals(hit.id)) return hit;
        }
        return null;
    }

    public int size() { return size; }
    public Hit get(int index) {
        return index >= 0 && index < size ? entries.get(index) : null;
    }

    public float screenToContentX(float screenX) {
        return screenX - screenOriginX + contentScrollX;
    }

    public float screenToContentY(float screenY) {
        return screenY - screenOriginY + contentScrollY;
    }

    public float contentToScreenX(float contentX) {
        return contentX - contentScrollX + screenOriginX;
    }

    public float contentToScreenY(float contentY) {
        return contentY - contentScrollY + screenOriginY;
    }

    public void contentRectToScreen(RectF content, RectF out) {
        out.set(contentToScreenX(content.left), contentToScreenY(content.top),
                contentToScreenX(content.right), contentToScreenY(content.bottom));
    }

}
