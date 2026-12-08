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
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class GenieController {

    public enum State {
        IDLE,
        COLLAPSING,
        EXPANDING,
        HIDDEN
    }

    public interface StateListener {
        void onStateChanged(State oldState, State newState);
        void onAnimationFinished(State finalState, boolean rendered);
    }

    private final AnimationConfig config;
    private final GenieWindowManager genieWindowManager;
    private final AtomicBoolean animating = new AtomicBoolean(false);
    private final AtomicReference<State> state = new AtomicReference<State>(State.IDLE);
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private volatile StateListener stateListener;
    private volatile boolean released;

    public GenieController(Context context) {
        this(context, AnimationConfig.createDefault());
    }

    public GenieController(Context context, AnimationConfig animationConfig) {
        if (context == null) throw new IllegalArgumentException("context == null");
        if (animationConfig == null) throw new IllegalArgumentException("animationConfig == null");
        config = animationConfig;
        genieWindowManager = new GenieWindowManager(context, config);
    }

    public boolean collapse(final View sourceView, final float targetScreenX,
                            final float targetScreenY) {
        if (!begin(State.IDLE, State.COLLAPSING)) return false;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (released) {
                    complete(State.HIDDEN, false);
                    return;
                }
                genieWindowManager.animateView(sourceView, targetScreenX, targetScreenY, false,
                        new GenieWindowManager.CompletionListener() {
                            @Override
                            public void onCompleted(boolean success) {
                                complete(State.HIDDEN, success);
                            }
                        });
            }
        });
        return true;
    }

    public boolean expand(final View sourceView, final float targetScreenX,
                          final float targetScreenY) {
        if (!begin(State.HIDDEN, State.EXPANDING)) return false;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (released) {
                    complete(State.IDLE, false);
                    return;
                }
                genieWindowManager.animateView(sourceView, targetScreenX, targetScreenY, true,
                        new GenieWindowManager.CompletionListener() {
                            @Override
                            public void onCompleted(boolean success) {
                                complete(State.IDLE, success);
                            }
                        });
            }
        });
        return true;
    }

    public boolean collapse(final Bitmap bitmap, final RectF sourceScreenBounds,
                            final float targetScreenX, final float targetScreenY) {
        if (!begin(State.IDLE, State.COLLAPSING)) return false;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                genieWindowManager.animateBitmap(bitmap, sourceScreenBounds,
                        targetScreenX, targetScreenY, false,
                        new GenieWindowManager.CompletionListener() {
                            @Override
                            public void onCompleted(boolean success) {
                                complete(State.HIDDEN, success);
                            }
                        });
            }
        });
        return true;
    }

    public boolean expand(final Bitmap bitmap, final RectF sourceScreenBounds,
                          final float targetScreenX, final float targetScreenY) {
        if (!begin(State.HIDDEN, State.EXPANDING)) return false;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                genieWindowManager.animateBitmap(bitmap, sourceScreenBounds,
                        targetScreenX, targetScreenY, true,
                        new GenieWindowManager.CompletionListener() {
                            @Override
                            public void onCompleted(boolean success) {
                                complete(State.IDLE, success);
                            }
                        });
            }
        });
        return true;
    }

    private boolean begin(State required, State active) {
        if (released) return false;
        if (!animating.compareAndSet(false, true)) return false;
        if (!state.compareAndSet(required, active)) {
            animating.set(false);
            return false;
        }
        notifyState(required, active);
        if (config.isGcBeforeAnimationEnabled()) {
            System.gc();
        }
        return true;
    }

    private void complete(final State finalState, final boolean rendered) {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                State oldState = state.getAndSet(finalState);
                animating.set(false);
                notifyState(oldState, finalState);
                StateListener listener = stateListener;
                if (listener != null) listener.onAnimationFinished(finalState, rendered);
            }
        });
    }

    public void cancel() {
        if (!animating.get()) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                State current = state.get();
                genieWindowManager.cancel();
                if (animating.get()) {
                    complete(current == State.COLLAPSING ? State.HIDDEN : State.IDLE, false);
                }
            }
        });
    }

    public boolean setInitiallyHidden(boolean hidden) {
        if (released || animating.get()) return false;
        State target = hidden ? State.HIDDEN : State.IDLE;
        State old = state.getAndSet(target);
        if (old != target) notifyState(old, target);
        return true;
    }

    public void release() {
        if (released) return;
        released = true;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                genieWindowManager.release();
                State old = state.getAndSet(State.IDLE);
                animating.set(false);
                if (old != State.IDLE) notifyState(old, State.IDLE);
                stateListener = null;
            }
        });
    }

    private void notifyState(final State oldState, final State newState) {
        if (oldState == newState) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                StateListener listener = stateListener;
                if (listener != null) listener.onStateChanged(oldState, newState);
            }
        });
    }

    private void runOnMain(Runnable runnable) {
        if (Looper.myLooper() == Looper.getMainLooper()) runnable.run();
        else mainHandler.post(runnable);
    }

    public AnimationConfig getConfig() { return config; }
    public State getState() { return state.get(); }
    public boolean isAnimating() { return animating.get(); }
    public boolean isReleased() { return released; }
    public void setStateListener(StateListener listener) { stateListener = listener; }
    public StateListener getStateListener() { return stateListener; }
}
