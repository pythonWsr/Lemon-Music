/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.donghua;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

public final class NormalBlurAnimator {

    public interface Listener {
        void onCompleted(boolean success);
    }

    private static final int MAX_BLUR_PIXELS = 180000;
    private static final int BLUR_PASSES = 3;
    private static final long FRAME_NANOS = 16000000L;
    private static final float CLOSED_SCALE = 0.92f;
    private static final float TARGET_TRAVEL_FRACTION = 0.065f;
    private static final float MAX_TRAVEL_DP = 72.0f;

    private final Context context;
    private final WindowManager windowManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final int[] location = new int[2];

    private View sourceView;
    private int sourceInitialVisibility;
    private Bitmap sourceBitmap;
    private Bitmap blurredBitmap;
    private BlurOverlayView overlayView;
    private Listener listener;
    private boolean expanding;
    private volatile boolean running;
    private boolean overlayAdded;
    private boolean finishing;
    private int durationMs;
    private long startNanos;
    private long nextFrameNanos;

    private final Runnable firstFrameRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running || finishing) return;
            View source = sourceView;
            if (source != null) {
                try {
                    source.setVisibility(View.INVISIBLE);
                } catch (Throwable ignored) {
                }
            }
            scheduleNextFrame();
        }
    };

    private final Runnable frameRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running || finishing || overlayView == null) return;

            long now = System.nanoTime();
            float raw = (now - startNanos) / (durationMs * 1000000.0f);
            if (raw < 0.0f) raw = 0.0f;
            if (raw > 1.0f) raw = 1.0f;
            float eased = smootherStep(raw);
            overlayView.setClosingFraction(expanding ? 1.0f - eased : eased);
            overlayView.setSettleScale(expanding ? openingSettleScale(eased) : 0.0f);
            if (raw >= 1.0f) overlayView.markFinalFrameRequested();
            overlayView.invalidate();

            if (raw < 1.0f) {
                do {
                    nextFrameNanos += FRAME_NANOS;
                } while (nextFrameNanos <= now);
                long delayNanos = nextFrameNanos - System.nanoTime();
                long delayMs = delayNanos > 0L ? delayNanos / 1000000L : 0L;
                mainHandler.postDelayed(this, delayMs);
            }
        }
    };

    private final Runnable successfulFinishRunnable = new Runnable() {
        @Override
        public void run() {
            finishOnMain(true, false);
        }
    };

    private final Runnable failedDrawRunnable = new Runnable() {
        @Override
        public void run() {
            finishOnMain(false, true);
        }
    };

    private final Runnable watchdogRunnable = new Runnable() {
        @Override
        public void run() {
            finishOnMain(false, true);
        }
    };

    public NormalBlurAnimator(Context sourceContext) {
        if (sourceContext == null) throw new IllegalArgumentException("sourceContext == null");
        Context applicationContext = sourceContext.getApplicationContext();
        context = applicationContext != null ? applicationContext : sourceContext;
        windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if (windowManager == null) throw new IllegalStateException("WindowManager unavailable");
    }

    public void animate(final View source, final float targetX, final float targetY,
                        final boolean expand, final int duration, final Listener completion) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    animate(source, targetX, targetY, expand, duration, completion);
                }
            });
            return;
        }

        if (running) {
            notifyListener(completion, false);
            return;
        }
        if (!isUsableSource(source)) {
            notifyListener(completion, false);
            return;
        }

        running = true;
        finishing = false;
        expanding = expand;
        durationMs = Math.max(1, duration);
        listener = completion;
        sourceView = source;
        sourceInitialVisibility = source.getVisibility();

        Bitmap captured = capture(source);
        if (captured == null) {
            finishOnMain(false, true);
            return;
        }
        sourceBitmap = captured;
        blurredBitmap = createStrongBlur(captured);
        if (blurredBitmap == null) {
            finishOnMain(false, true);
            return;
        }

        source.getLocationOnScreen(location);
        float safeTargetX = sanitizeCoordinate(targetX,
                location[0] + source.getWidth() * 0.5f);
        float safeTargetY = sanitizeCoordinate(targetY,
                location[1] + source.getHeight() * 0.5f);
        overlayView = new BlurOverlayView(context,
                location[0], location[1], source.getWidth(), source.getHeight(),
                safeTargetX, safeTargetY);
        overlayView.setBitmaps(sourceBitmap, blurredBitmap);
        overlayView.setClosingFraction(expand ? 1.0f : 0.0f);

        try {
            windowManager.addView(overlayView, createLayoutParams());
            overlayAdded = true;
            overlayView.invalidate();
            mainHandler.postDelayed(watchdogRunnable, Math.max(5000L, durationMs + 3000L));
        } catch (Throwable ignored) {
            finishOnMain(false, true);
        }
    }

    public void cancel() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    cancel();
                }
            });
            return;
        }
        if (running) finishOnMain(false, true);
    }

    public void release() {
        cancel();
    }

    public boolean isRunning() {
        return running;
    }

    private void scheduleNextFrame() {
        if (!running || overlayView == null) return;
        startNanos = System.nanoTime();
        nextFrameNanos = startNanos + FRAME_NANOS;
        mainHandler.removeCallbacks(frameRunnable);
        mainHandler.postDelayed(frameRunnable, 16L);
    }

    private void finishOnMain(final boolean success, final boolean restoreInitialVisibility) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    finishOnMain(success, restoreInitialVisibility);
                }
            });
            return;
        }
        if (!running || finishing) return;
        finishing = true;

        mainHandler.removeCallbacks(firstFrameRunnable);
        mainHandler.removeCallbacks(frameRunnable);
        mainHandler.removeCallbacks(successfulFinishRunnable);
        mainHandler.removeCallbacks(failedDrawRunnable);
        mainHandler.removeCallbacks(watchdogRunnable);

        View oldSource = sourceView;
        if (oldSource != null) {
            int finalVisibility = restoreInitialVisibility
                    ? sourceInitialVisibility
                    : (expanding ? View.VISIBLE : View.INVISIBLE);
            try {
                oldSource.setVisibility(finalVisibility);
            } catch (Throwable ignored) {
            }
        }

        BlurOverlayView oldOverlay = overlayView;
        overlayView = null;
        if (oldOverlay != null) oldOverlay.releaseReferences();
        if (overlayAdded && oldOverlay != null) {
            try {
                windowManager.removeViewImmediate(oldOverlay);
            } catch (Throwable ignored) {
            }
        }
        overlayAdded = false;

        Bitmap oldBlur = blurredBitmap;
        Bitmap oldSourceBitmap = sourceBitmap;
        blurredBitmap = null;
        sourceBitmap = null;
        recycle(oldBlur);
        if (oldSourceBitmap != oldBlur) recycle(oldSourceBitmap);

        Listener oldListener = listener;
        listener = null;
        sourceView = null;
        running = false;
        finishing = false;
        notifyListener(oldListener, success);
    }

    private WindowManager.LayoutParams createLayoutParams() {
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED;
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                flags,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.LEFT;
        params.x = 0;
        params.y = 0;
        params.windowAnimations = 0;
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return params;
    }

    private Bitmap capture(View source) {
        Bitmap bitmap = null;
        Canvas canvas = null;
        try {
            bitmap = Bitmap.createBitmap(source.getWidth(), source.getHeight(),
                    Bitmap.Config.ARGB_8888);
            canvas = new Canvas(bitmap);
            source.draw(canvas);
            return bitmap;
        } catch (Throwable ignored) {
            recycle(bitmap);
            return null;
        } finally {
            if (canvas != null) canvas.setBitmap(null);
        }
    }

    private Bitmap createStrongBlur(Bitmap original) {
        Bitmap work = null;
        Canvas canvas = null;
        try {
            int sourceWidth = original.getWidth();
            int sourceHeight = original.getHeight();
            double sourcePixels = (double) sourceWidth * (double) sourceHeight;
            double pixelLimitScale = Math.sqrt(MAX_BLUR_PIXELS / sourcePixels);
            double downScale = Math.min(0.40d, Math.min(1.0d, pixelLimitScale));
            int width = Math.max(1, (int) Math.floor(sourceWidth * downScale));
            int height = Math.max(1, (int) Math.floor(sourceHeight * downScale));
            while ((long) width * (long) height > MAX_BLUR_PIXELS) {
                if (width >= height && width > 1) width--;
                else if (height > 1) height--;
                else break;
            }

            work = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            canvas = new Canvas(work);
            Paint samplingPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
            canvas.drawBitmap(original, null, new RectF(0.0f, 0.0f, width, height), samplingPaint);
            canvas.setBitmap(null);
            canvas = null;

            int[] pixels = new int[width * height];
            int[] scratch = new int[pixels.length];
            work.getPixels(pixels, 0, width, 0, 0, width, height);
            int radius = Math.max(6, Math.min(18, Math.min(width, height) / 18));
            for (int pass = 0; pass < BLUR_PASSES; pass++) {
                boxBlurHorizontal(pixels, scratch, width, height, radius);
                boxBlurVertical(scratch, pixels, width, height, radius);
            }
            work.setPixels(pixels, 0, width, 0, 0, width, height);
            return work;
        } catch (Throwable ignored) {
            recycle(work);
            return null;
        } finally {
            if (canvas != null) canvas.setBitmap(null);
        }
    }

    private static void boxBlurHorizontal(int[] input, int[] output,
                                          int width, int height, int radius) {
        int window = radius * 2 + 1;
        for (int y = 0; y < height; y++) {
            int row = y * width;
            int sumA = 0;
            int sumR = 0;
            int sumG = 0;
            int sumB = 0;
            for (int k = -radius; k <= radius; k++) {
                int color = input[row + clampIndex(k, width)];
                sumA += color >>> 24;
                sumR += (color >> 16) & 255;
                sumG += (color >> 8) & 255;
                sumB += color & 255;
            }
            for (int x = 0; x < width; x++) {
                output[row + x] = ((sumA / window) << 24)
                        | ((sumR / window) << 16)
                        | ((sumG / window) << 8)
                        | (sumB / window);
                int remove = input[row + clampIndex(x - radius, width)];
                int add = input[row + clampIndex(x + radius + 1, width)];
                sumA += (add >>> 24) - (remove >>> 24);
                sumR += ((add >> 16) & 255) - ((remove >> 16) & 255);
                sumG += ((add >> 8) & 255) - ((remove >> 8) & 255);
                sumB += (add & 255) - (remove & 255);
            }
        }
    }

    private static void boxBlurVertical(int[] input, int[] output,
                                        int width, int height, int radius) {
        int window = radius * 2 + 1;
        for (int x = 0; x < width; x++) {
            int sumA = 0;
            int sumR = 0;
            int sumG = 0;
            int sumB = 0;
            for (int k = -radius; k <= radius; k++) {
                int color = input[clampIndex(k, height) * width + x];
                sumA += color >>> 24;
                sumR += (color >> 16) & 255;
                sumG += (color >> 8) & 255;
                sumB += color & 255;
            }
            for (int y = 0; y < height; y++) {
                output[y * width + x] = ((sumA / window) << 24)
                        | ((sumR / window) << 16)
                        | ((sumG / window) << 8)
                        | (sumB / window);
                int remove = input[clampIndex(y - radius, height) * width + x];
                int add = input[clampIndex(y + radius + 1, height) * width + x];
                sumA += (add >>> 24) - (remove >>> 24);
                sumR += ((add >> 16) & 255) - ((remove >> 16) & 255);
                sumG += ((add >> 8) & 255) - ((remove >> 8) & 255);
                sumB += (add & 255) - (remove & 255);
            }
        }
    }

    private static int clampIndex(int value, int size) {
        if (value < 0) return 0;
        if (value >= size) return size - 1;
        return value;
    }

    private static boolean isUsableSource(View source) {
        return source != null
                && source.getWidth() > 0
                && source.getHeight() > 0
                && source.getWindowToken() != null;
    }

    private static float sanitizeCoordinate(float value, float fallback) {
        return Float.isNaN(value) || Float.isInfinite(value) ? fallback : value;
    }

    private static float smootherStep(float value) {
        if (value <= 0.0f) return 0.0f;
        if (value >= 1.0f) return 1.0f;
        return value * value * value * (value * (value * 6.0f - 15.0f) + 10.0f);
    }

    private static float openingSettleScale(float eased) {
        if (eased <= 0.88f || eased >= 1.0f) return 0.0f;
        float settle = (eased - 0.88f) / 0.12f;
        return 0.015f * (float) Math.sin(Math.PI * settle);
    }

    private static int alpha(float value) {
        if (value <= 0.0f) return 0;
        if (value >= 1.0f) return 255;
        return (int) (value * 255.0f + 0.5f);
    }

    private static void recycle(Bitmap bitmap) {
        if (bitmap != null && !bitmap.isRecycled()) {
            try {
                bitmap.recycle();
            } catch (Throwable ignored) {
            }
        }
    }

    private static void notifyListener(Listener completion, boolean success) {
        if (completion != null) {
            try {
                completion.onCompleted(success);
            } catch (Throwable ignored) {
            }
        }
    }

    private final class BlurOverlayView extends View {
        private final Paint sourcePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint blurPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF destination = new RectF();
        private final float left;
        private final float top;
        private final float width;
        private final float height;
        private final float travelX;
        private final float travelY;

        private Bitmap original;
        private Bitmap blurred;
        private float closingFraction;
        private float settleScale;
        private boolean firstFramePosted;
        private boolean finalFrameRequested;
        private boolean finalFramePosted;
        private boolean drawFailurePosted;

        BlurOverlayView(Context viewContext, float sourceLeft, float sourceTop,
                        float sourceWidth, float sourceHeight,
                        float targetX, float targetY) {
            super(viewContext);
            left = sourceLeft;
            top = sourceTop;
            width = sourceWidth;
            height = sourceHeight;
            destination.set(0.0f, 0.0f, width, height);

            float dx = (targetX - (left + width * 0.5f)) * TARGET_TRAVEL_FRACTION;
            float dy = (targetY - (top + height * 0.5f)) * TARGET_TRAVEL_FRACTION;
            float maxTravel = MAX_TRAVEL_DP * getResources().getDisplayMetrics().density;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            if (distance > maxTravel && distance > 0.0f) {
                float factor = maxTravel / distance;
                dx *= factor;
                dy *= factor;
            }
            travelX = dx;
            travelY = dy;
            setWillNotDraw(false);
            setClickable(false);
            setFocusable(false);
            setBackgroundColor(Color.TRANSPARENT);
        }

        void setBitmaps(Bitmap source, Bitmap blur) {
            original = source;
            blurred = blur;
        }

        void setClosingFraction(float fraction) {
            closingFraction = fraction < 0.0f ? 0.0f : (fraction > 1.0f ? 1.0f : fraction);
        }

        void setSettleScale(float extraScale) {
            settleScale = extraScale;
        }

        void markFinalFrameRequested() {
            finalFrameRequested = true;
        }

        void releaseReferences() {
            original = null;
            blurred = null;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (!running || finishing) return;
            Bitmap source = original;
            Bitmap blur = blurred;
            if (source == null || blur == null || source.isRecycled() || blur.isRecycled()) return;

            try {
                canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR);
                float closed = closingFraction;
                float globalAlpha = 1.0f - closed;
                float scale = 1.0f - (1.0f - CLOSED_SCALE) * closed + settleScale;
                float centerX = left + width * 0.5f + travelX * closed;
                float centerY = top + height * 0.5f + travelY * closed;

                int save = canvas.save();
                canvas.translate(centerX, centerY);
                canvas.scale(scale, scale);
                canvas.translate(-width * 0.5f, -height * 0.5f);

                int sourceAlpha = alpha(globalAlpha * (1.0f - closed));
                int blurAlpha = alpha(globalAlpha * closed);
                if (sourceAlpha > 0) {
                    sourcePaint.setAlpha(sourceAlpha);
                    canvas.drawBitmap(source, 0.0f, 0.0f, sourcePaint);
                }
                if (blurAlpha > 0) {
                    blurPaint.setAlpha(blurAlpha);
                    canvas.drawBitmap(blur, null, destination, blurPaint);
                }
                canvas.restoreToCount(save);

                if (!firstFramePosted) {
                    firstFramePosted = true;
                    mainHandler.post(firstFrameRunnable);
                }
                if (finalFrameRequested && !finalFramePosted) {
                    finalFramePosted = true;
                    mainHandler.post(successfulFinishRunnable);
                }
            } catch (Throwable ignored) {
                if (!drawFailurePosted) {
                    drawFailurePosted = true;
                    mainHandler.post(failedDrawRunnable);
                }
            }
        }
    }
}
