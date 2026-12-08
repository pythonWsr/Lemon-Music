package com.vkbivp;

import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/**
 * 把全局字体应用到整棵视图树。
 * 仅引用 FontManager 中的单例 Typeface，不复制字体数据；遍历结束即释放引用，避免额外占用。
 */
public final class FontUtils {

    private FontUtils() {}

    public static void applyToViewTree(View root) {
        if (root == null) return;
        Typeface tf = FontManager.get(root.getContext());
        applyRecursive(root, tf);
    }

    /** 应用到对话框（含 AlertDialog / MaterialAlertDialog）的整棵视图树。 */
    public static void applyDialog(android.app.Dialog dialog) {
        if (dialog == null || dialog.getWindow() == null) return;
        applyToViewTree(dialog.getWindow().getDecorView());
    }

    private static void applyRecursive(View view, Typeface tf) {
        if (view == null || tf == null) return;
        if (view instanceof TextView) {
            TextView tv = (TextView) view;
            int style = (tv.getTypeface() != null && tv.getTypeface().isBold())
                    ? Typeface.BOLD : Typeface.NORMAL;
            tv.setTypeface(tf, style);
        } else if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyRecursive(group.getChildAt(i), tf);
            }
        }
    }
}
