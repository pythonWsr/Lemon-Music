package com.vkbivp;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.widget.ImageView;

/**
 * 主题工具：统一判断当前是否处于系统夜间模式，并按资源取色。
 * 深色模式跟随系统 DayNight，颜色资源在 values / values-night 两套中维护。
 */
public final class ThemeUtils {

    private ThemeUtils() {}

    /** 当前是否为系统夜间（深色）模式。 */
    public static boolean isNight(Context context) {
        if (context == null) return false;
        Configuration cfg = context.getResources().getConfiguration();
        return (cfg.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /** 取颜色资源（自动随浅色 / 夜间变体切换）。 */
    public static int color(Context context, int resId) {
        if (context == null) return 0;
        return context.getColor(resId);
    }

    /** 取颜色资源，兼容 Resources 直接调用场景。 */
    public static int color(Resources res, int resId) {
        if (res == null) return 0;
        return res.getColor(resId);
    }

    /** 是否平板/大屏：最小宽度 ≥ 600dp 或属于 XLARGE 尺寸；普通手机返回 false，保持原有布局。 */
    public static boolean isTablet(Context context) {
        if (context == null) return false;
        Configuration cfg = context.getResources().getConfiguration();
        int size = cfg.screenLayout & Configuration.SCREENLAYOUT_SIZE_MASK;
        if (size == Configuration.SCREENLAYOUT_SIZE_XLARGE) return true;
        return cfg.smallestScreenWidthDp >= 600;
    }

    /**
     * 夜间模式下对图片做轻微压暗（亮度矩阵，只降亮度不染色），
     * 避免白底图 / 浅色封面在深色页面里发白发光；浅色模式清除滤镜。
     */
    public static void applyImageNightOverlay(ImageView imageView) {
        if (imageView == null) return;
        if (isNight(imageView.getContext())) {
            ColorMatrix cm = new ColorMatrix();
            cm.setScale(0.82f, 0.82f, 0.82f, 1f);
            imageView.setColorFilter(new ColorMatrixColorFilter(cm));
        } else {
            imageView.clearColorFilter();
        }
    }
}
