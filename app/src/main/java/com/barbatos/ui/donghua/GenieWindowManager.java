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
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

public final class GenieWindowManager {

    public interface CompletionListener {
        void onCompleted(boolean success);
    }

    private final Context context;
    private final WindowManager windowManager;
    private final AnimationConfig config;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Object lifecycleLock = new Object();
    private final int[] locationBuffer = new int[2];

    private GenieRenderer renderer;
    private Bitmap ownedBitmap;
    private View sourceView;
    private CompletionListener completionListener;
    private boolean overlayAdded;
    private boolean running;
    private boolean expanding;
    private boolean finishing;
    private int sourceVisibility = View.VISIBLE;

    public GenieWindowManager(Context sourceContext, AnimationConfig animationConfig) {
        if (sourceContext == null) throw new IllegalArgumentException("sourceContext == null");
        if (animationConfig == null) throw new IllegalArgumentException("animationConfig == null");
        context = sourceContext.getApplicationContext() != null
                ? sourceContext.getApplicationContext() : sourceContext;
        config = animationConfig;
        windowManager = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
        if (windowManager == null) throw new IllegalStateException("WindowManager unavailable");
    }

    public void animateView(final View view, final float targetScreenX, final float targetScreenY,
                            final boolean expand, final CompletionListener listener) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    animateView(view, targetScreenX, targetScreenY, expand, listener);
                }
            });
            return;
        }
        if (view == null || view.getWidth() <= 0 || view.getHeight() <= 0 || !view.isAttachedToWindow()) {
            applyFallbackVisibility(view, expand);
            notifyDirect(listener, false);
            return;
        }
        synchronized (lifecycleLock) {
            if (running) {
                notifyDirect(listener, false);
                return;
            }
            running = true;
            finishing = false;
        }

        Bitmap snapshot = captureView(view);
        if (snapshot == null) {
            synchronized (lifecycleLock) { running = false; }
            applyFallbackVisibility(view, expand);
            notifyDirect(listener, false);
            return;
        }

        view.getLocationOnScreen(locationBuffer);
        RectF bounds = new RectF(locationBuffer[0], locationBuffer[1],
                locationBuffer[0] + view.getWidth(), locationBuffer[1] + view.getHeight());
        sourceView = view;
        sourceVisibility = View.VISIBLE;
        expanding = expand;
        if (expand) {
            try { view.setVisibility(View.INVISIBLE); } catch (Throwable ignored) {}
        }

        startOwnedBitmap(snapshot, bounds, targetScreenX, targetScreenY, expand, listener);
    }

    public void animateBitmap(final Bitmap bitmap, final RectF sourceBounds,
                              final float targetScreenX, final float targetScreenY,
                              final boolean expand, final CompletionListener listener) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    animateBitmap(bitmap, sourceBounds, targetScreenX, targetScreenY, expand, listener);
                }
            });
            return;
        }
        if (bitmap == null || bitmap.isRecycled() || sourceBounds == null
                || sourceBounds.width() <= 0.0f || sourceBounds.height() <= 0.0f) {
            notifyDirect(listener, false);
            return;
        }
        synchronized (lifecycleLock) {
            if (running) {
                notifyDirect(listener, false);
                return;
            }
            running = true;
            finishing = false;
        }

        Bitmap copy = null;
        try {
            Bitmap.Config bitmapConfig = bitmap.getConfig();
            if (bitmapConfig == null) bitmapConfig = Bitmap.Config.ARGB_8888;
            copy = bitmap.copy(bitmapConfig, false);
        } catch (Throwable ignored) {
        }
        if (copy == null) {
            synchronized (lifecycleLock) { running = false; }
            notifyDirect(listener, false);
            return;
        }
        sourceView = null;
        expanding = expand;
        startOwnedBitmap(copy, sourceBounds, targetScreenX, targetScreenY, expand, listener);
    }

    private Bitmap captureView(View view) {
        Bitmap bitmap = null;
        Canvas canvas = null;
        try {
            bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
            canvas = new Canvas(bitmap);
            view.draw(canvas);
            return bitmap;
        } catch (Throwable ignored) {
            if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
            return null;
        } finally {
            if (canvas != null) canvas.setBitmap(null);
        }
    }

    private void startOwnedBitmap(Bitmap bitmap, RectF bounds, float targetScreenX,
                                  float targetScreenY, boolean expand,
                                  CompletionListener listener) {
        ownedBitmap = bitmap;
        completionListener = listener;
        expanding = expand;
        renderer = new GenieRenderer(context, config);

        WindowManager.LayoutParams params = createOverlayParams();
        try {
            windowManager.addView(renderer, params);
            overlayAdded = true;
        } catch (Throwable ignored) {
            finishOnMain(false);
            return;
        }

        boolean started = renderer.startAnimation(bitmap,
                bounds.left, bounds.top, bounds.width(), bounds.height(),
                targetScreenX, targetScreenY, expand,
                new GenieRenderer.RenderListener() {
                    @Override
                    public void onFirstFramePresented() {
                        View currentSource = sourceView;
                        if (currentSource != null && !expanding) {
                            try { currentSource.setVisibility(View.INVISIBLE); } catch (Throwable ignored) {}
                        }
                    }

                    @Override
                    public void onRenderCompleted(boolean cancelled) {
                        finishOnMain(!cancelled);
                    }
                });
        if (!started) finishOnMain(false);
    }

    private WindowManager.LayoutParams createOverlayParams() {
        int type;
        if (Build.VERSION.SDK_INT >= 26) {
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;
        } else {
            type = WindowManager.LayoutParams.TYPE_PHONE;
        }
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
        if (Build.VERSION.SDK_INT >= 28) {
            params.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        return params;
    }

    private void finishOnMain(final boolean success) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    finishOnMain(success);
                }
            });
            return;
        }

        synchronized (lifecycleLock) {
            if (finishing) return;
            finishing = true;
        }

        GenieRenderer oldRenderer = renderer;
        renderer = null;
        boolean rendererStopped = oldRenderer == null || oldRenderer.stopAndWait(250L);
        if (oldRenderer != null) oldRenderer.release();
        if (overlayAdded && oldRenderer != null) {
            try {
                windowManager.removeViewImmediate(oldRenderer);
            } catch (Throwable ignored) {
            }
        }
        overlayAdded = false;

        View oldSource = sourceView;
        sourceView = null;
        if (oldSource != null) {
            try {
                if (expanding) oldSource.setVisibility(sourceVisibility);
                else oldSource.setVisibility(View.INVISIBLE);
            } catch (Throwable ignored) {
            }
        }

        final Bitmap oldBitmap = ownedBitmap;
        ownedBitmap = null;
        if (oldBitmap != null && !oldBitmap.isRecycled()) {
            if (rendererStopped) {
                oldBitmap.recycle();
            } else {
                mainHandler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        if (!oldBitmap.isRecycled()) oldBitmap.recycle();
                    }
                }, 500L);
            }
        }

        CompletionListener listener = completionListener;
        completionListener = null;
        synchronized (lifecycleLock) {
            running = false;
            finishing = false;
        }
        if (listener != null) listener.onCompleted(success);
    }

    public void cancel() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() { cancel(); }
            });
            return;
        }
        if (!running) return;
        if (renderer != null) renderer.requestStop();
        finishOnMain(false);
    }

    public void release() {
        cancel();
    }

    private static void applyFallbackVisibility(View view, boolean expand) {
        if (view == null) return;
        try {
            view.setVisibility(expand ? View.VISIBLE : View.INVISIBLE);
        } catch (Throwable ignored) {
        }
    }

    private static void notifyDirect(CompletionListener listener, boolean success) {
        if (listener != null) listener.onCompleted(success);
    }

    public boolean isRunning() {
        synchronized (lifecycleLock) { return running; }
    }

    public GenieRenderer getRenderer() {
        return renderer;
    }
}
