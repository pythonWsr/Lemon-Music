package com.vkbivp;

import android.content.Context;
import android.graphics.Typeface;

/**
 * 应用字体：加载 assets/bn.ttf。
 * 全局只持有一个 Typeface 单例，避免重复加载占用内存；
 * 字体文件缺失或加载失败时自动回退系统默认字体，不会崩溃。
 */
public final class FontManager {

    private static final String FONT_ASSET = "bn.ttf";
    private static volatile Typeface appTypeface;

    private FontManager() {}

    /** 在 Application 启动时预加载，避免首次进入页面时才解码字体。 */
    public static void preload(Context context) {
        if (appTypeface == null && context != null) {
            synchronized (FontManager.class) {
                if (appTypeface == null) {
                    appTypeface = load(context);
                }
            }
        }
    }

    public static Typeface get(Context context) {
        if (appTypeface != null) return appTypeface;
        synchronized (FontManager.class) {
            if (appTypeface == null) {
                appTypeface = load(context);
            }
            return appTypeface;
        }
    }

    private static Typeface load(Context context) {
        if (context == null) return Typeface.DEFAULT;
        try {
            return Typeface.createFromAsset(context.getAssets(), FONT_ASSET);
        } catch (Exception e) {
            return Typeface.DEFAULT;
        }
    }
}
