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
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

public final class GenieRenderer extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    public interface RenderListener {
        void onFirstFramePresented();
        void onRenderCompleted(boolean cancelled);
    }

    private final Object stateLock = new Object();
    private final AnimationConfig config;
    private final GenieTransform transform;
    private final SurfaceHolder surfaceHolder;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint shadePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint motionPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Matrix stripMatrix = new Matrix();
    private final Path quadPath = new Path();
    private final Path shadowPath = new Path();
    private final float[] sourcePoints = new float[8];
    private final float[] destinationPoints = new float[8];
    private final BlurMaskFilter[] blurFilters = new BlurMaskFilter[8];

    private volatile boolean surfaceReady;
    private volatile boolean stopRequested;
    private volatile boolean running;
    private Thread renderThread;

    private Bitmap sourceBitmap;
    private RenderListener renderListener;
    private float originalLeft;
    private float originalTop;
    private float originalWidth;
    private float originalHeight;
    private float targetX;
    private float targetY;
    private boolean opening;
    private long startTimeNanos;
    private int activeStripCount;
    private int consecutiveSlowFrames;
    private boolean degraded;
    private boolean completionDispatched;
    private boolean firstFrameDispatched;

    public GenieRenderer(Context context, AnimationConfig animationConfig) {
        super(context);
        if (animationConfig == null) throw new IllegalArgumentException("animationConfig == null");
        config = animationConfig;
        transform = new GenieTransform(config);
        activeStripCount = config.getStripCount();

        setZOrderOnTop(true);
        surfaceHolder = getHolder();
        surfaceHolder.setFormat(PixelFormat.TRANSLUCENT);
        surfaceHolder.addCallback(this);
        setFocusable(false);
        setClickable(false);
        initialisePaints();
    }

    private void initialisePaints() {
        int commonFlags = Paint.FILTER_BITMAP_FLAG;
        if (config.isAntialiasEnabled()) commonFlags |= Paint.ANTI_ALIAS_FLAG;
        bitmapPaint.setFlags(commonFlags);
        motionPaint.setFlags(commonFlags);
        shadePaint.setStyle(Paint.Style.FILL);
        shadowPaint.setStyle(Paint.Style.FILL);
        glowPaint.setStyle(Paint.Style.FILL);

        int i;
        for (i = 0; i < blurFilters.length; i++) {
            float radius = 2.0f + i * 2.0f;
            blurFilters[i] = new BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL);
        }
    }

    public boolean startAnimation(Bitmap bitmap, float left, float top, float width, float height,
                                  float destinationX, float destinationY, boolean expand,
                                  RenderListener listener) {
        if (bitmap == null || bitmap.isRecycled() || width <= 0.0f || height <= 0.0f) return false;
        synchronized (stateLock) {
            if (running || renderThread != null) return false;
            sourceBitmap = bitmap;
            originalLeft = left;
            originalTop = top;
            originalWidth = width;
            originalHeight = height;
            targetX = destinationX;
            targetY = destinationY;
            opening = expand;
            renderListener = listener;
            stopRequested = false;
            completionDispatched = false;
            firstFrameDispatched = false;
            consecutiveSlowFrames = 0;
            degraded = false;
            activeStripCount = config.getStripCount();
            transform.setStripCount(activeStripCount);
            transform.setPerformanceDegraded(false);
            startTimeNanos = 0L;
            running = true;
            if (surfaceReady) startThreadLocked();
            return true;
        }
    }

    private void startThreadLocked() {
        if (!running || stopRequested || renderThread != null) return;
        renderThread = new Thread(this, "GenieRenderer");
        renderThread.start();
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surfaceReady = true;
        synchronized (stateLock) {
            startThreadLocked();
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surfaceReady = false;
        requestStop();
    }

    @Override
    public void run() {
        boolean cancelled = false;
        startTimeNanos = System.nanoTime();
        long frameIntervalNanos = config.getFrameIntervalMs() * 1000000L;
        long nextFrameDeadline = startTimeNanos;
        try {
            while (!stopRequested && surfaceReady) {
                long frameStart = System.nanoTime();
                float elapsedMs = (frameStart - startTimeNanos) / 1000000.0f;
                int duration = opening ? config.getDurationOpenMs() : config.getDurationCloseMs();
                float rawT = elapsedMs / (float) duration;
                if (rawT < 0.0f) rawT = 0.0f;
                if (rawT > 1.0f) rawT = 1.0f;

                if (opening) transform.computeOpenProgress(rawT, originalHeight);
                else transform.computeCloseProgress(rawT);

                transform.transform(originalLeft, originalTop, originalWidth, originalHeight,
                        targetX, targetY);
                boolean presented = drawFrame();
                if (presented) dispatchFirstFrame();

                long frameCostMs = (System.nanoTime() - frameStart) / 1000000L;
                updatePerformanceMode(frameCostMs);
                if (rawT >= 1.0f) break;

                nextFrameDeadline += frameIntervalNanos;
                long remainingNanos = nextFrameDeadline - System.nanoTime();
                if (remainingNanos > 0L) {
                    try {
                        long sleepMs = remainingNanos / 1000000L;
                        int sleepNs = (int) (remainingNanos % 1000000L);
                        Thread.sleep(sleepMs, sleepNs);
                    } catch (InterruptedException interrupted) {
                        cancelled = stopRequested;
                        Thread.currentThread().interrupt();
                        break;
                    }
                } else if (remainingNanos < -frameIntervalNanos * 2L) {
                    nextFrameDeadline = System.nanoTime();
                }
            }
            if (stopRequested) cancelled = true;
        } catch (Throwable ignored) {
            cancelled = true;
        } finally {
            synchronized (stateLock) {
                running = false;
                renderThread = null;
            }
            dispatchCompletion(cancelled);
        }
    }

    private boolean drawFrame() {
        Canvas canvas = null;
        boolean presented = false;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                try {
                    canvas = surfaceHolder.lockHardwareCanvas();
                } catch (Throwable ignored) {
                    canvas = surfaceHolder.lockCanvas();
                }
            } else {
                canvas = surfaceHolder.lockCanvas();
            }
            if (canvas == null) return false;
            canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR);

            if (config.isShadowEnabled() && transform.getShadowAlpha() > 0.0f) {
                drawShadow(canvas);
            }
            drawStrips(canvas);
            if (config.isGlowEnabled() && transform.getGlowAlpha() > 0.0f) {
                drawGlow(canvas);
            }
        } finally {
            if (canvas != null) {
                try {
                    surfaceHolder.unlockCanvasAndPost(canvas);
                    presented = true;
                } catch (Throwable ignored) {
                }
            }
        }
        return presented;
    }

    private void dispatchFirstFrame() {
        synchronized (stateLock) {
            if (firstFrameDispatched) return;
            firstFrameDispatched = true;
        }
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                RenderListener listener;
                synchronized (stateLock) { listener = renderListener; }
                if (listener != null) listener.onFirstFramePresented();
            }
        });
    }

    private void drawShadow(Canvas canvas) {
        GenieTransform.StripData[] strips = transform.getStrips();
        int count = transform.getStripCount();
        if (count <= 0) return;
        float offsetX = transform.getShadowOffsetX();
        float offsetY = transform.getShadowOffsetY();

        shadowPath.reset();
        shadowPath.moveTo(strips[0].leftTopX + offsetX, strips[0].leftTopY + offsetY);
        int i;
        for (i = 0; i < count; i++) {
            shadowPath.lineTo(strips[i].leftBottomX + offsetX, strips[i].leftBottomY + offsetY);
        }
        for (i = count - 1; i >= 0; i--) {
            shadowPath.lineTo(strips[i].rightBottomX + offsetX, strips[i].rightBottomY + offsetY);
        }
        shadowPath.close();

        shadowPaint.setColor(config.getShadowColor());
        shadowPaint.setAlpha(toAlpha(transform.getShadowAlpha()));
        shadowPaint.setMaskFilter(selectBlur(transform.getShadowRadius()));
        canvas.drawPath(shadowPath, shadowPaint);
        shadowPaint.setMaskFilter(null);
    }

    private void drawStrips(Canvas canvas) {
        Bitmap bitmap = sourceBitmap;
        if (bitmap == null || bitmap.isRecycled()) return;
        GenieTransform.StripData[] strips = transform.getStrips();
        int count = transform.getStripCount();
        int bitmapWidth = bitmap.getWidth();
        float sourceScaleY = bitmap.getHeight() / originalHeight;
        float sourceScaleX = bitmapWidth / originalWidth;

        int i;
        for (i = 0; i < count; i++) {
            GenieTransform.StripData strip = strips[i];
            if (strip.alpha <= 0.0f) continue;

            float sourceTop = strip.sourceTop * sourceScaleY;
            float sourceBottom = strip.sourceBottom * sourceScaleY;
            sourcePoints[0] = 0.0f;
            sourcePoints[1] = sourceTop;
            sourcePoints[2] = bitmapWidth;
            sourcePoints[3] = sourceTop;
            sourcePoints[4] = bitmapWidth;
            sourcePoints[5] = sourceBottom;
            sourcePoints[6] = 0.0f;
            sourcePoints[7] = sourceBottom;

            destinationPoints[0] = strip.leftTopX;
            destinationPoints[1] = strip.leftTopY;
            destinationPoints[2] = strip.rightTopX;
            destinationPoints[3] = strip.rightTopY;
            destinationPoints[4] = strip.rightBottomX;
            destinationPoints[5] = strip.rightBottomY;
            destinationPoints[6] = strip.leftBottomX;
            destinationPoints[7] = strip.leftBottomY;

            stripMatrix.reset();
            boolean mapped = stripMatrix.setPolyToPoly(sourcePoints, 0, destinationPoints, 0, 4);
            if (!mapped) continue;

            buildQuadPath(strip);
            int save = canvas.save();
            canvas.clipPath(quadPath);
            bitmapPaint.setAlpha(toAlpha(strip.alpha));
            bitmapPaint.setMaskFilter(null);
            canvas.drawBitmap(bitmap, stripMatrix, bitmapPaint);

            if (config.isMotionBlurEnabled() && !degraded) {
                float blur = strip.verticalBlur + strip.horizontalBlur;
                if (blur > 0.5f) {
                    motionPaint.setAlpha(toAlpha(strip.alpha * 0.10f));
                    motionPaint.setMaskFilter(selectBlur(blur));
                    canvas.drawBitmap(bitmap, stripMatrix, motionPaint);
                    motionPaint.setMaskFilter(null);
                }
            }
            canvas.restoreToCount(save);

            if (strip.light < 0.999f) {
                shadePaint.setColor(Color.BLACK);
                shadePaint.setAlpha(toAlpha((1.0f - strip.light) * strip.alpha));
                canvas.drawPath(quadPath, shadePaint);
            } else if (strip.light > 1.001f) {
                shadePaint.setColor(Color.WHITE);
                shadePaint.setAlpha(toAlpha(Math.min(0.35f, strip.light - 1.0f) * strip.alpha));
                canvas.drawPath(quadPath, shadePaint);
            }
        }
    }

    private void buildQuadPath(GenieTransform.StripData strip) {
        quadPath.reset();
        quadPath.moveTo(strip.leftTopX, strip.leftTopY);
        quadPath.lineTo(strip.rightTopX, strip.rightTopY);
        quadPath.lineTo(strip.rightBottomX, strip.rightBottomY);
        quadPath.lineTo(strip.leftBottomX, strip.leftBottomY);
        quadPath.close();
    }

    private void drawGlow(Canvas canvas) {
        float radius = transform.getGlowRadius();
        if (radius <= 0.0f) return;
        glowPaint.setColor(Color.WHITE);
        glowPaint.setAlpha(toAlpha(transform.getGlowAlpha() * 0.35f));
        glowPaint.setMaskFilter(selectBlur(radius * 0.25f));
        canvas.drawCircle(targetX, targetY, radius, glowPaint);
        glowPaint.setMaskFilter(null);
    }

    private BlurMaskFilter selectBlur(float radius) {
        int index = (int) ((radius - 2.0f) / 2.0f);
        if (index < 0) index = 0;
        if (index >= blurFilters.length) index = blurFilters.length - 1;
        return blurFilters[index];
    }

    private void updatePerformanceMode(long frameCostMs) {
        if (!config.isAutoDegradeEnabled() || degraded) return;
        if (frameCostMs > config.getSlowFrameThresholdMs()) consecutiveSlowFrames++;
        else consecutiveSlowFrames = 0;

        if (consecutiveSlowFrames >= config.getSlowFrameLimit()) {
            degraded = true;
            activeStripCount = config.getDegradedStripCount();
            transform.setStripCount(activeStripCount);
            transform.setPerformanceDegraded(true);
        }
    }

    public void requestStop() {
        Thread thread;
        synchronized (stateLock) {
            stopRequested = true;
            thread = renderThread;
        }
        if (thread != null) thread.interrupt();
    }

    public boolean stopAndWait(long timeoutMs) {
        requestStop();
        Thread thread;
        synchronized (stateLock) { thread = renderThread; }
        if (thread != null && thread != Thread.currentThread()) {
            try {
                thread.join(Math.max(1L, timeoutMs));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        synchronized (stateLock) {
            return renderThread == null && !running;
        }
    }

    public void release() {
        requestStop();
        surfaceHolder.removeCallback(this);
        synchronized (stateLock) {
            if (renderThread == null && !running) sourceBitmap = null;
            renderListener = null;
        }
    }

    private void dispatchCompletion(final boolean cancelled) {
        synchronized (stateLock) {
            if (completionDispatched) return;
            completionDispatched = true;
        }
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                RenderListener listener;
                synchronized (stateLock) {
                    listener = renderListener;
                    renderListener = null;
                }
                if (listener != null) listener.onRenderCompleted(cancelled);
            }
        });
    }

    private static int toAlpha(float value) {
        if (value <= 0.0f) return 0;
        if (value >= 1.0f) return 255;
        return (int) (value * 255.0f + 0.5f);
    }

    public boolean isRunning() { return running; }
    public boolean isDegraded() { return degraded; }
    public int getActiveStripCount() { return activeStripCount; }
    public GenieTransform getTransform() { return transform; }
}
