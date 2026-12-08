/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.yetaiboli;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;

public final class BackdropLiquidRenderer {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final RectF rect = new RectF();
    private final Matrix matrix = new Matrix();

    private final LinearGradient capsuleGradient = new LinearGradient(
            0f, 0f, 1f, 1f,
            new int[]{0xC8FFFFFF, 0x78DDF4FF, 0x427FA9C5, 0x84FFFFFF},
            new float[]{0f, 0.28f, 0.72f, 1f}, Shader.TileMode.CLAMP);
    private final RadialGradient orbGradient = new RadialGradient(
            0f, 0f, 1f,
            new int[]{0xD8FFFFFF, 0x7ADCF7FF, 0x3C5D91B7, 0x186184A0},
            new float[]{0f, 0.30f, 0.72f, 1f}, Shader.TileMode.CLAMP);
    private final SweepGradient rimGradient = new SweepGradient(
            0f, 0f,
            new int[]{0xDFFFFFFF, 0x807DE3FF, 0x4DFF8EDB, 0x3A294A62,
                    0x70A2E9FF, 0xDFFFFFFF}, null);

    public void drawCapsule(Canvas canvas, float left, float top, float right, float bottom,
                            int tint, float pressProgress, float velocity) {
        if (canvas == null || right <= left || bottom <= top) return;
        float width = right - left;
        float height = bottom - top;
        float cx = (left + right) * 0.5f;
        float cy = (top + bottom) * 0.5f;
        float radius = height * 0.5f;
        float press = clamp01(pressProgress);
        float speed = clamp(velocity, -1f, 1f);
        float scaleX = 1f + press * 0.10f + Math.abs(speed) * 0.08f;
        float scaleY = 1f + press * 0.04f - Math.abs(speed) * 0.04f;

        int save = canvas.save();
        canvas.scale(scaleX, scaleY, cx, cy);

        matrix.reset();
        matrix.setScale(width, height);
        matrix.postTranslate(left, top);
        capsuleGradient.setLocalMatrix(matrix);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(capsuleGradient);
        paint.setAlpha(178);
        rect.set(left, top, right, bottom);
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setShader(null);
        paint.setAlpha(255);

        if (Color.alpha(tint) > 0) {
            paint.setColor(withAlpha(tint, 0.38f + press * 0.25f));
            canvas.drawRoundRect(rect, radius, radius, paint);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, height * 0.045f));
        paint.setColor(0xB8FFFFFF);
        rect.inset(height * 0.035f, height * 0.035f);
        canvas.drawRoundRect(rect, Math.max(0f, radius - height * 0.035f),
                Math.max(0f, radius - height * 0.035f), paint);

        paint.setStrokeWidth(Math.max(0.8f, height * 0.027f));
        paint.setColor(0x665CD9FF);
        canvas.drawArc(rect, 202f, 114f, false, paint);
        paint.setColor(0x50FF78C9);
        canvas.drawArc(rect, 20f, 92f, false, paint);

        rect.inset(height * 0.055f, height * 0.055f);
        paint.setColor(0x45243D50);
        canvas.drawRoundRect(rect, Math.max(0f, radius - height * 0.09f),
                Math.max(0f, radius - height * 0.09f), paint);
        paint.setStyle(Paint.Style.FILL);

        if (Math.abs(speed) > 0.03f) {
            float bridge = width * Math.min(0.22f, Math.abs(speed) * 0.18f);
            paint.setColor(withAlpha(tint == 0 ? 0xFF5DDCFF : tint,
                    0.16f + Math.abs(speed) * 0.16f));
            rect.set(cx - bridge, cy - height * 0.20f,
                    cx + bridge, cy + height * 0.20f);
            canvas.drawRoundRect(rect, height * 0.20f, height * 0.20f, paint);
        }
        canvas.restoreToCount(save);
    }

    public void drawOrb(Canvas canvas, float cx, float cy, float radius,
                        int tint, float pressProgress, float velocity) {
        if (canvas == null || radius <= 0f) return;
        float press = clamp01(pressProgress);
        float speed = clamp(velocity, -1f, 1f);
        float scaleX = 1f + press * 0.08f + Math.abs(speed) * 0.06f;
        float scaleY = 1f - press * 0.06f - Math.abs(speed) * 0.03f;
        int save = canvas.save();
        canvas.scale(scaleX, scaleY, cx, cy);

        paint.setStyle(Paint.Style.FILL);
        paint.setShader(null);
        paint.setColor(0x1C102333);
        canvas.drawCircle(cx + radius * 0.05f, cy + radius * 0.10f, radius * 0.98f, paint);

        matrix.reset();
        matrix.setScale(radius, radius);
        matrix.postTranslate(cx - radius * 0.33f, cy - radius * 0.40f);
        orbGradient.setLocalMatrix(matrix);
        paint.setShader(orbGradient);
        paint.setAlpha(205);
        canvas.drawCircle(cx, cy, radius, paint);
        paint.setShader(null);
        paint.setAlpha(255);

        paint.setColor(withAlpha(tint, 0.24f + press * 0.25f));
        canvas.drawCircle(cx, cy, radius * 0.97f, paint);

        matrix.reset();
        matrix.setScale(radius, radius);
        matrix.postTranslate(cx, cy);
        rimGradient.setLocalMatrix(matrix);
        paint.setShader(rimGradient);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, radius * 0.055f));
        canvas.drawCircle(cx, cy, radius * 0.95f, paint);
        paint.setShader(null);

        paint.setStrokeWidth(Math.max(0.8f, radius * 0.028f));
        paint.setColor(0xBFFFFFFF);
        rect.set(cx - radius * 0.84f, cy - radius * 0.84f,
                cx + radius * 0.84f, cy + radius * 0.84f);
        canvas.drawArc(rect, 198f, 118f, false, paint);
        paint.setColor(0x4A19374E);
        canvas.drawArc(rect, 18f, 100f, false, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.restoreToCount(save);
    }

    private static int withAlpha(int color, float opacity) {
        int alpha = Math.round(Color.alpha(color) * clamp01(opacity));
        return (color & 0x00FFFFFF) | (alpha << 24);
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
