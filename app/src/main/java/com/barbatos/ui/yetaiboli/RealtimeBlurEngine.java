/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.yetaiboli;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;

public final class RealtimeBlurEngine {

    private static final int MAX_WORK_PIXELS = 1024 * 1024;
    private static final int MAX_WORK_SIDE = 1536;

    private final Paint samplingPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final Canvas workCanvas = new Canvas();
    private final Rect sampleDestination = new Rect();

    private Bitmap workBitmap;
    private int[] pixels;
    private int[] scratch;
    private boolean released;

    public RealtimeBlurEngine() {
        samplingPaint.setAlpha(255);
    }

    public synchronized Bitmap blur(Bitmap source, float radius,
                                    int downsampleFactor, boolean ignoredLegacyFlag) {
        if (!isUsable(source)) return null;
        released = false;

        int factor = clamp(downsampleFactor, 1, 8);
        int targetWidth = Math.max(1, source.getWidth() / factor);
        int targetHeight = Math.max(1, source.getHeight() / factor);
        while (targetWidth > MAX_WORK_SIDE || targetHeight > MAX_WORK_SIDE
                || (long) targetWidth * targetHeight > MAX_WORK_PIXELS) {
            targetWidth = Math.max(1, targetWidth / 2);
            targetHeight = Math.max(1, targetHeight / 2);
            factor = Math.min(64, factor * 2);
        }

        if (!ensureWorkBitmap(targetWidth, targetHeight)) return null;
        workBitmap.eraseColor(Color.TRANSPARENT);
        sampleDestination.set(0, 0, targetWidth, targetHeight);
        workCanvas.drawBitmap(source, null, sampleDestination, samplingPaint);

        int count = targetWidth * targetHeight;
        if (!ensureArrays(count)) return workBitmap;
        workBitmap.getPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight);

        float sourceRadius = Float.isNaN(radius) ? 0.0f : Math.max(0.0f, radius);
        int scaledRadius = sourceRadius <= 0.0f ? 0
                : clamp(Math.max(2, Math.round(sourceRadius / Math.max(1, factor))), 0, 40);
        if (scaledRadius > 0) {
            blurPass(targetWidth, targetHeight, scaledRadius);
            blurPass(targetWidth, targetHeight, Math.max(1, scaledRadius * 2 / 3));
            blurPass(targetWidth, targetHeight, Math.max(1, scaledRadius / 3));
        }
        workBitmap.setPixels(pixels, 0, targetWidth, 0, 0, targetWidth, targetHeight);
        return workBitmap;
    }

    public synchronized Bitmap getBorrowedResult() {
        return isUsable(workBitmap) ? workBitmap : null;
    }

    public synchronized void release() {
        workCanvas.setBitmap(null);
        if (workBitmap != null && !workBitmap.isRecycled()) workBitmap.recycle();
        workBitmap = null;
        pixels = null;
        scratch = null;
        released = true;
    }

    public synchronized boolean isReleased() {
        return released;
    }

    private void blurPass(int width, int height, int radius) {
        boxBlurHorizontal(pixels, scratch, width, height, radius);
        boxBlurVertical(scratch, pixels, width, height, radius);
    }

    private boolean ensureWorkBitmap(int width, int height) {
        if (isUsable(workBitmap)
                && workBitmap.getWidth() == width && workBitmap.getHeight() == height) {
            return true;
        }
        workCanvas.setBitmap(null);
        if (workBitmap != null && !workBitmap.isRecycled()) workBitmap.recycle();
        workBitmap = null;
        try {
            workBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            workCanvas.setBitmap(workBitmap);
            return true;
        } catch (OutOfMemoryError ignored) {
            workCanvas.setBitmap(null);
            workBitmap = null;
            pixels = null;
            scratch = null;
            return false;
        } catch (IllegalArgumentException ignored) {
            workCanvas.setBitmap(null);
            workBitmap = null;
            return false;
        }
    }

    private boolean ensureArrays(int count) {
        try {
            if (pixels == null || pixels.length < count) pixels = new int[count];
            if (scratch == null || scratch.length < count) scratch = new int[count];
            return true;
        } catch (OutOfMemoryError ignored) {
            pixels = null;
            scratch = null;
            return false;
        }
    }

    private static void boxBlurHorizontal(int[] source, int[] destination,
                                          int width, int height, int radius) {
        int diameter = radius * 2 + 1;
        for (int y = 0; y < height; y++) {
            int row = y * width;
            long sumA = 0L, sumR = 0L, sumG = 0L, sumB = 0L;
            for (int k = -radius; k <= radius; k++) {
                int color = source[row + clamp(k, 0, width - 1)];
                sumA += color >>> 24;
                sumR += (color >> 16) & 0xFF;
                sumG += (color >> 8) & 0xFF;
                sumB += color & 0xFF;
            }
            for (int x = 0; x < width; x++) {
                destination[row + x] = pack(sumA / diameter, sumR / diameter,
                        sumG / diameter, sumB / diameter);
                int remove = source[row + clamp(x - radius, 0, width - 1)];
                int add = source[row + clamp(x + radius + 1, 0, width - 1)];
                sumA += (add >>> 24) - (remove >>> 24);
                sumR += ((add >> 16) & 0xFF) - ((remove >> 16) & 0xFF);
                sumG += ((add >> 8) & 0xFF) - ((remove >> 8) & 0xFF);
                sumB += (add & 0xFF) - (remove & 0xFF);
            }
        }
    }

    private static void boxBlurVertical(int[] source, int[] destination,
                                        int width, int height, int radius) {
        int diameter = radius * 2 + 1;
        for (int x = 0; x < width; x++) {
            long sumA = 0L, sumR = 0L, sumG = 0L, sumB = 0L;
            for (int k = -radius; k <= radius; k++) {
                int color = source[clamp(k, 0, height - 1) * width + x];
                sumA += color >>> 24;
                sumR += (color >> 16) & 0xFF;
                sumG += (color >> 8) & 0xFF;
                sumB += color & 0xFF;
            }
            for (int y = 0; y < height; y++) {
                destination[y * width + x] = pack(sumA / diameter, sumR / diameter,
                        sumG / diameter, sumB / diameter);
                int remove = source[clamp(y - radius, 0, height - 1) * width + x];
                int add = source[clamp(y + radius + 1, 0, height - 1) * width + x];
                sumA += (add >>> 24) - (remove >>> 24);
                sumR += ((add >> 16) & 0xFF) - ((remove >> 16) & 0xFF);
                sumG += ((add >> 8) & 0xFF) - ((remove >> 8) & 0xFF);
                sumB += (add & 0xFF) - (remove & 0xFF);
            }
        }
    }

    private static int pack(long a, long r, long g, long b) {
        return ((int) a << 24) | ((int) r << 16) | ((int) g << 8) | (int) b;
    }

    private static boolean isUsable(Bitmap bitmap) {
        return bitmap != null && !bitmap.isRecycled()
                && bitmap.getWidth() > 0 && bitmap.getHeight() > 0;
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
