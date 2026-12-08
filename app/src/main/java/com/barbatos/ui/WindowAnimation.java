/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.barbatos.ui.donghua.AnimationConfig;
import com.barbatos.ui.donghua.GenieTransform;

public class WindowAnimation {

    private final AnimationConfig config;
    private final GenieTransform transform;

    private boolean isOpen = false;
    private boolean isAnimating = false;
    private float progress = 0.0f;
    private long startTime = 0;
    private boolean shouldConsumeClose = false;

    private float dockX = 0f, dockY = 0f;
    private float winX = 0f, winY = 0f;

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lightPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final ColorMatrix colorMatrix = new ColorMatrix();
    private final float[] colorMatrixArray = new float[20];
    private final Path shadowPath = new Path();
    private float[] meshVertices;
    private int meshVertexStripCount = -1;

    public WindowAnimation() {
        this.config = AnimationConfig.createDefault();
        this.transform = new GenieTransform(config);
    }

    public AnimationConfig getConfig() {
        return config;
    }

    public GenieTransform getTransform() {
        return transform;
    }

    public void setDock(float x, float y) {
        this.dockX = x;
        this.dockY = y;
        this.config.setTargetX(x);
        this.config.setTargetY(y);
    }

    public void setWindowPos(float x, float y) {
        this.winX = x;
        this.winY = y;
    }

    public void open() {
        isOpen = true;
        isAnimating = true;
        shouldConsumeClose = false;
        startTime = System.currentTimeMillis();
        progress = 0.0f;
        transform.computeOpenProgress(0.0f, 800f);
    }

    public void close() {
        isOpen = false;
        isAnimating = true;
        shouldConsumeClose = false;
        startTime = System.currentTimeMillis();
        progress = 0.0f;
        transform.computeCloseProgress(0.0f);
    }

    public boolean isAnimating() {
        return isAnimating;
    }

    public boolean isOpen() {
        return isOpen;
    }

    public float getProgress() {
        return progress;
    }

    public float getSqueeze() {
        return transform.getPW();
    }

    public float getInhale() {
        return transform.getPY();
    }

    public boolean consumeClose() {
        if (shouldConsumeClose) {
            shouldConsumeClose = false;
            return true;
        }
        return false;
    }

    public float getWinTop(float originalWy, float screenH, float winH) {
        if (!isAnimating) return originalWy;
        float converge = transform.getConvergenceProgress();
        return originalWy + (dockY - originalWy) * converge;
    }

    public void update() {
        if (!isAnimating) return;

        long elapsed = System.currentTimeMillis() - startTime;
        int duration = isOpen ? config.getDurationOpenMs() : config.getDurationCloseMs();
        float rawT = (float) elapsed / (float) duration;

        if (rawT >= 1.0f) {
            rawT = 1.0f;
            isAnimating = false;
            if (!isOpen) {
                shouldConsumeClose = true;
            }
        }

        progress = rawT;
        if (!isOpen) {
            transform.computeCloseProgress(rawT);
        } else {
            transform.computeOpenProgress(rawT, 800f);
        }
    }

    public void prepareWarp(float winW, float winH) {
        transform.transform(0, 0, winW, winH, dockX - winX, 0.0f);
    }

    public void applyWarp(Canvas canvas, Bitmap bitmap, float winW, float winH) {
        if (bitmap == null || bitmap.isRecycled()) return;

        prepareWarp(winW, winH);
        GenieTransform.StripData[] strips = transform.getStrips();
        int count = transform.getStripCount();

        int meshW = 1;
        int meshH = count;
        int vertCount = (meshW + 1) * (meshH + 1);
        if (meshVertices == null || meshVertexStripCount != count) {
            meshVertices = new float[vertCount * 2];
            meshVertexStripCount = count;
        }
        float[] verts = meshVertices;

        int index = 0;
        for (int i = 0; i <= count; i++) {
            GenieTransform.StripData s = (i < count) ? strips[i] : strips[count - 1];
            float lx = (i < count) ? s.leftTopX : s.leftBottomX;
            float rx = (i < count) ? s.rightTopX : s.rightBottomX;
            float y = (i < count) ? s.leftTopY : s.leftBottomY;

            verts[index++] = lx;
            verts[index++] = y;
            verts[index++] = rx;
            verts[index++] = y;
        }

        float avgLight = 1.0f;
        float avgAlpha = strips[count / 2].alpha;

        for (int i = 0; i < colorMatrixArray.length; i++) colorMatrixArray[i] = 0.0f;
        colorMatrixArray[0] = avgLight;
        colorMatrixArray[6] = avgLight;
        colorMatrixArray[12] = avgLight;
        colorMatrixArray[18] = avgAlpha;

        colorMatrix.set(colorMatrixArray);
        lightPaint.setColorFilter(new ColorMatrixColorFilter(colorMatrix));

        canvas.drawBitmapMesh(bitmap, meshW, meshH, verts, 0, null, 0, lightPaint);
    }

    public void applyFold(Canvas canvas, float winW, float winH, Path clipPath) {
        float pW = transform.getPW();
        float scale = 1.0f - pW * 0.5f;
        canvas.scale(scale, scale, winW * 0.5f, winH * 0.5f);
    }

    public void drawShadow(Canvas canvas, Paint paint, float winW, float winH) {
        if (!config.isShadowEnabled()) return;
        float pW = transform.getPW();
        GenieTransform.StripData[] strips = transform.getStrips();
        int count = transform.getStripCount();
        if (count <= 0 || strips == null) return;

        shadowPath.reset();
        shadowPath.moveTo(strips[0].leftTopX, strips[0].leftTopY);
        for (int i = 0; i < count; i++) {
            shadowPath.lineTo(strips[i].leftBottomX, strips[i].leftBottomY);
        }
        for (int i = count - 1; i >= 0; i--) {
            shadowPath.lineTo(strips[i].rightBottomX, strips[i].rightBottomY);
        }
        shadowPath.close();

        shadowPaint.setColor(config.getShadowColor());
        shadowPaint.setStyle(Paint.Style.FILL);
        for (int layer = 5; layer >= 1; layer--) {
            float offsetX = layer * 1.2f;
            float offsetY = layer * 1.8f;
            int alpha = (int) (config.getShadowMaxAlpha() * (1.0f - pW * 0.35f)
                    * (7 - layer) * 4.0f);
            if (alpha > 40) alpha = 40;
            shadowPaint.setAlpha(alpha);
            canvas.save();
            canvas.translate(offsetX, offsetY);
            canvas.drawPath(shadowPath, shadowPaint);
            canvas.restore();
        }
    }
}
