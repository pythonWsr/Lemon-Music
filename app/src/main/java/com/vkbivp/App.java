package com.vkbivp;

import android.app.Activity;
import android.app.Application;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;

/**
 * 应用入口：启动时预加载全局字体，并在每个页面恢复时把字体应用到整棵视图树。
 */
public class App extends Application {

    private static final String TAG = "App";
    private static volatile boolean smoothInstalled = false;

    @Override
    public void onCreate() {
        super.onCreate();
        FontManager.preload(this);
        installSmoothYourself(this);

        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                // 首个窗口可能早于 native hook 就绪：每个 Activity 创建时幂等再触发一次，
                // 库内部会检查既有 hook，重复调用不会重复安装。
                installSmoothYourself(activity);
            }

            @Override
            public void onActivityResumed(Activity activity) {
                if (activity != null && activity.getWindow() != null) {
                    FontUtils.applyToViewTree(activity.getWindow().getDecorView());
                }
            }

            @Override public void onActivityStarted(Activity activity) {}
            @Override public void onActivityPaused(Activity activity) {}
            @Override public void onActivityStopped(Activity activity) {}
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}
            @Override public void onActivityDestroyed(Activity activity) {}
        });
    }

    /**
     * 接入 SmoothYourself：由其 native 层在后台优化 HWUI 圆角绘制，降低圆角带来的性能压力。
     * 库为进程级 inline hook，安装一次即对本进程所有 Activity / 窗口 / 弹窗生效；
     * 此处做幂等触发。要求 Android 10（API 29）及以上、arm64；低版本或加载失败时静默回退，不影响主流程。
     */
    private void installSmoothYourself(android.content.Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        if (ctx == null) return;
        if (smoothInstalled) return;
        try {
            dev.smoothyourself.SmoothYourself.installAutomatically(ctx,
                    result -> {
                        smoothInstalled = true;
                        Log.d(TAG, "SmoothYourself: " + result);
                    });
        } catch (Throwable t) {
            Log.w(TAG, "SmoothYourself skipped: " + t.getMessage());
        }
    }
}
