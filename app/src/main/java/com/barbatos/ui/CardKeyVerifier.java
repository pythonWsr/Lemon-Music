/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui;

import android.os.Handler;
import android.os.Looper;

public final class CardKeyVerifier {
    public interface Callback {
        void onResult(boolean accepted, String message);
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public void verify(final String cardKey, final Callback callback) {
        mainHandler.postDelayed(new Runnable() {
            @Override public void run() {
                boolean accepted = "123".equals(cardKey);
                if (callback != null) {
                    callback.onResult(accepted,
                            accepted ? "验证成功" : "卡密错误,请重新输入");
                }
            }
        }, 320L);
    }

    public void cancel() {
        mainHandler.removeCallbacksAndMessages(null);
    }
}
