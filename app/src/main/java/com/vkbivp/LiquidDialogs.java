package com.vkbivp;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.liquidglass.java.miba.LayerBackdrop;
import com.liquidglass.java.miba.LiquidDialog;

/**
 * 统一的弹窗入口。
 *
 * <p>纯文字类弹窗（只有标题 / 正文 / 两三个按钮，不含图片和图标）统一走液态玻璃
 * {@link LiquidDialog}；带图片、图标、输入框、列表或自定义布局的弹窗由调用方保留
 * 原来的 Material 实现。液态玻璃被关闭、或低端设备渲染失败时自动回退 Material 弹窗。</p>
 */
public final class LiquidDialogs {

    public interface OnConfirm {
        void onConfirm();
    }

    private LiquidDialogs() {}

    public static boolean isGlassEnabled(Context context) {
        if (context == null) return false;
        SharedPreferences p = context.getSharedPreferences(LiquidUi.PREFS, Context.MODE_PRIVATE);
        return p.getBoolean(LiquidUi.KEY_ENABLED, true);
    }

    /** 只有一个按钮的提示弹窗。 */
    public static Dialog alert(Activity activity, CharSequence title, CharSequence message) {
        return alert(activity, title, message, "知道了");
    }

    public static Dialog alert(Activity activity, CharSequence title, CharSequence message,
                               String buttonText) {
        return show(activity, title, message, null, buttonText, null);
    }

    /** 第二个按钮作为附加操作（如“打开网络设置”）。 */
    public static Dialog alert(Activity activity, CharSequence title, CharSequence message,
                               String buttonText, OnConfirm action) {
        return show(activity, title, message, "关闭", buttonText, action);
    }

    /** 确认弹窗：negative 取消，positive 执行 action。 */
    public static Dialog confirm(Activity activity, CharSequence title, CharSequence message,
                                 String negativeText, String positiveText, OnConfirm action) {
        return show(activity, title, message, negativeText, positiveText, action);
    }

    /**
     * @param negativeText 左侧按钮；null 表示单按钮弹窗
     * @param positiveText 右侧主按钮；null 表示只有左侧按钮
     * @param action       主按钮点击后的动作
     */
    public static Dialog show(Activity activity, CharSequence title, CharSequence message,
                              String negativeText, String positiveText, OnConfirm action) {
        return showFull(activity, title, message, negativeText, positiveText, action, null);
    }

    public static Dialog showFull(Activity activity, CharSequence title, CharSequence message,
                                  String negativeText, String positiveText,
                                  OnConfirm positiveAction, OnConfirm negativeAction) {
        return showFull(activity, title, message, negativeText, positiveText,
                positiveAction, negativeAction, true);
    }

    public static Dialog showFull(Activity activity, CharSequence title, CharSequence message,
                                  String negativeText, String positiveText,
                                  OnConfirm positiveAction, OnConfirm negativeAction,
                                  boolean cancelable) {
        if (activity == null || activity.isFinishing()
                || (android.os.Build.VERSION.SDK_INT >= 17 && activity.isDestroyed())) {
            return null;
        }
        if (isGlassEnabled(activity)) {
            try {
                return showLiquid(activity, title, message, negativeText, positiveText,
                        positiveAction, negativeAction, cancelable);
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
        return showMaterial(activity, title, message, negativeText, positiveText,
                positiveAction, negativeAction);
    }

    private static Dialog showLiquid(Activity activity, CharSequence title, CharSequence message,
                                     String negativeText, String positiveText,
                                     final OnConfirm action, final OnConfirm negativeAction,
                                     boolean cancelable) {
        final Dialog dialog = new Dialog(activity, R.style.LiquidDialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        final LiquidDialog view = new LiquidDialog(activity);
        view.setTitle(title == null ? "" : title);
        view.setMessage(message == null ? "" : message);
        view.setNegativeButton(negativeText);
        view.setPositiveButton(positiveText == null ? "关闭" : positiveText);
        view.setDimClickDismissEnabled(cancelable);
        if (positiveText == null) view.getConfirmButton().setVisibility(android.view.View.GONE);

        // 弹窗是独立窗口，自动背景采样拿不到 Activity 根视图，这里手动绑定做折射
        try {
            view.setBackdrop(new LayerBackdrop(activity.getWindow().getDecorView()));
        } catch (Throwable ignored) {
        }

        view.setOnDialogListener(new LiquidDialog.OnDialogListener() {
            @Override
            public void onCancel(LiquidDialog d) {
                if (negativeAction != null) {
                    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                        public void run() { negativeAction.onConfirm(); }
                    }, 170L);
                }
            }

            @Override
            public void onConfirm(LiquidDialog d) {
                if (action != null) {
                    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                        public void run() { action.onConfirm(); }
                    }, 170L);
                }
            }
        });

        view.setOnDismissListener(new Runnable() {
            public void run() {
                if (dialog.isShowing()) dialog.dismiss();
            }
        });

        FrameLayout container = new FrameLayout(activity);
        container.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        dialog.setContentView(container);

        dialog.setCancelable(cancelable);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface d) {
                view.hideImmediately();
            }
        });

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0f);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
            lp.gravity = Gravity.FILL;
            lp.dimAmount = 0f;
            lp.windowAnimations = 0;
            window.setAttributes(lp);
        }

        dialog.show();
        view.show();
        FontUtils.applyDialog(dialog);
        return dialog;
    }

    private static Dialog showMaterial(Activity activity, CharSequence title, CharSequence message,
                                       String negativeText, String positiveText,
                                       OnConfirm action, final OnConfirm negativeAction) {
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(activity)
                .setTitle(title)
                .setMessage(message);
        builder.setCancelable(true);
        if (positiveText != null || negativeText == null) {
            builder.setPositiveButton(positiveText == null ? "关闭" : positiveText,
                    (d, which) -> {
                        if (action != null) action.onConfirm();
                    });
        }
        if (negativeText != null) {
            builder.setNegativeButton(negativeText, (d, which) -> {
                if (negativeAction != null) negativeAction.onConfirm();
            });
        }
        final AlertDialog dialog = builder.create();
        dialog.show();
        FontUtils.applyDialog(dialog);
        return dialog;
    }

    /** 当前是否深色模式（供调用方按需微调文案颜色时使用）。 */
    public static boolean isDark(Context context) {
        return (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
}
