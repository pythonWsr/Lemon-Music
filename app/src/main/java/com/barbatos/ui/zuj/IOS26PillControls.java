/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.zuj;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import com.barbatos.ui.yetaiboli.BackdropLiquidRenderer;

import java.util.HashMap;
import java.util.Map;

public final class IOS26PillControls {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF rect = new RectF();
    private final BackdropLiquidRenderer liquidRenderer = new BackdropLiquidRenderer();
    private final Map<String, IOSMotion.Spring> toggleSprings =
            new HashMap<String, IOSMotion.Spring>();
    private int accentColor = IOSTheme.COLOR_SYSTEM_BLUE;

    public void setAccentColor(int color) {
        accentColor = color;
    }

    public boolean drawToggle(Canvas canvas, String id, boolean checked, boolean pressed,
                              float x, float y, float width, float height,
                              float deltaSeconds) {
        if (canvas == null || id == null || width <= 0f || height <= 0f) return false;
        IOSMotion.Spring spring = toggleSprings.get(id);
        if (spring == null) {
            spring = new IOSMotion.Spring(checked ? 1f : 0f)
                    .configure(0.30f, 0.76f, true);
            toggleSprings.put(id, spring);
        }
        spring.setTarget(checked ? 1f : 0f);
        float t = clamp01(spring.update(deltaSeconds));
        float speed = clamp(spring.getVelocity() * 0.02f, -1f, 1f);
        float stretch = Math.min(1f, Math.abs(spring.getVelocity()) * 0.012f);
        float radius = height * 0.5f;
        float pressScale = pressed ? 0.97f : 1f;

        int save = canvas.save();
        canvas.scale(pressScale, pressScale, x + width * 0.5f, y + height * 0.5f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(blend(0xFFD1D1D6, accentColor, t));
        rect.set(x, y, x + width, y + height);
        canvas.drawRoundRect(rect, radius, radius, paint);

        paint.setColor(withAlpha(accentColor, Math.round(70f * t * stretch)));
        rect.set(x + radius, y + height * 0.22f,
                x + width - radius, y + height * 0.78f);
        canvas.drawRoundRect(rect, height * 0.28f, height * 0.28f, paint);

        float thumbHeight = height * 0.86f;
        float thumbWidth = width * 0.625f * (1f + 0.20f * stretch);
        float startX = x + height * 0.5f;
        float endX = x + width - height * 0.5f;
        float centerX = startX + (endX - startX) * t;
        float centerY = y + height * 0.5f;
        liquidRenderer.drawCapsule(canvas,
                centerX - thumbWidth * 0.5f, centerY - thumbHeight * 0.5f,
                centerX + thumbWidth * 0.5f, centerY + thumbHeight * 0.5f,
                blend(0x4478A4BF, withAlpha(accentColor, 0xAA), t),
                pressed ? 1f : stretch, speed);
        canvas.restoreToCount(save);
        return !spring.isAtRest();
    }

    public void drawSlider(Canvas canvas, float normalized, boolean dragging,
                           float left, float centerY, float right,
                           float trackHeight, float thumbWidth, float thumbHeight) {
        if (canvas == null || right <= left || trackHeight <= 0f
                || thumbWidth <= 0f || thumbHeight <= 0f) return;
        float t = clamp01(normalized);
        float radius = trackHeight * 0.5f;
        float knobX = left + (right - left) * t;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFD3D3D8);
        rect.set(left, centerY - radius, right, centerY + radius);
        canvas.drawRoundRect(rect, radius, radius, paint);
        if (knobX > left) {
            paint.setColor(accentColor);
            rect.right = knobX;
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
        float animatedWidth = thumbWidth * (dragging ? 1.24f : 1f);
        liquidRenderer.drawCapsule(canvas,
                knobX - animatedWidth * 0.5f, centerY - thumbHeight * 0.5f,
                knobX + animatedWidth * 0.5f, centerY + thumbHeight * 0.5f,
                withAlpha(accentColor, 0xAA), dragging ? 1f : 0f,
                dragging ? 0.72f : 0f);
    }

    public void clearAnimations() {
        toggleSprings.clear();
    }

    private static int withAlpha(int color, int alpha) {
        int safe = alpha < 0 ? 0 : (alpha > 255 ? 255 : alpha);
        return (color & 0x00FFFFFF) | (safe << 24);
    }

    private static int blend(int from, int to, float amount) {
        float t = clamp01(amount);
        int a = Math.round(((from >>> 24) & 255)
                + (((to >>> 24) & 255) - ((from >>> 24) & 255)) * t);
        int r = Math.round(((from >>> 16) & 255)
                + (((to >>> 16) & 255) - ((from >>> 16) & 255)) * t);
        int g = Math.round(((from >>> 8) & 255)
                + (((to >>> 8) & 255) - ((from >>> 8) & 255)) * t);
        int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static float clamp01(float value) {
        return clamp(value, 0f, 1f);
    }

    private static float clamp(float value, float min, float max) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
