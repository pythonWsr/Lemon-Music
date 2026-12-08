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
import android.view.View;

public final class GlobalCall {

    private static final Object LOCK = new Object();
    private static GenieController controller;

    private GlobalCall() {
    }

    public static GenieController init(Context context) {
        return init(context, null);
    }

    public static GenieController init(Context context, AnimationConfig config) {
        if (context == null) throw new IllegalArgumentException("context == null");
        synchronized (LOCK) {
            if (controller == null || controller.isReleased()) {
                AnimationConfig actual = config == null ? AnimationConfig.createDefault() : config;
                controller = new GenieController(context, actual);
            }
            return controller;
        }
    }

    public static GenieController getController() {
        synchronized (LOCK) {
            return controller;
        }
    }

    public static AnimationConfig getConfig() {
        synchronized (LOCK) {
            return controller == null ? null : controller.getConfig();
        }
    }

    public static boolean collapse(View view, float targetScreenX, float targetScreenY) {
        GenieController instance = requireController(view == null ? null : view.getContext());
        return instance != null && instance.collapse(view, targetScreenX, targetScreenY);
    }

    public static boolean expand(View view, float targetScreenX, float targetScreenY) {
        GenieController instance = requireController(view == null ? null : view.getContext());
        return instance != null && instance.expand(view, targetScreenX, targetScreenY);
    }

    public static boolean collapse(Context context, Bitmap bitmap, RectF sourceScreenBounds,
                                   float targetScreenX, float targetScreenY) {
        GenieController instance = requireController(context);
        return instance != null && instance.collapse(bitmap, sourceScreenBounds,
                targetScreenX, targetScreenY);
    }

    public static boolean expand(Context context, Bitmap bitmap, RectF sourceScreenBounds,
                                 float targetScreenX, float targetScreenY) {
        GenieController instance = requireController(context);
        return instance != null && instance.expand(bitmap, sourceScreenBounds,
                targetScreenX, targetScreenY);
    }

    public static boolean setInitiallyHidden(boolean hidden) {
        synchronized (LOCK) {
            return controller != null && controller.setInitiallyHidden(hidden);
        }
    }

    public static GenieController.State getState() {
        synchronized (LOCK) {
            return controller == null ? GenieController.State.IDLE : controller.getState();
        }
    }

    public static boolean isAnimating() {
        synchronized (LOCK) {
            return controller != null && controller.isAnimating();
        }
    }

    public static void cancel() {
        GenieController instance;
        synchronized (LOCK) { instance = controller; }
        if (instance != null) instance.cancel();
    }

    public static void release() {
        GenieController old;
        synchronized (LOCK) {
            old = controller;
            controller = null;
        }
        if (old != null) old.release();
    }

    private static GenieController requireController(Context context) {
        synchronized (LOCK) {
            if (controller != null && !controller.isReleased()) return controller;
            if (context == null) return null;
            controller = new GenieController(context, AnimationConfig.createDefault());
            return controller;
        }
    }
}
