package com.vkbivp;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.liquidglass.java.miba.LiquidButton;
import com.liquidglass.java.miba.LiquidSlider;
import com.liquidglass.java.miba.LiquidToggle;

import java.util.ArrayList;
import java.util.List;

/**
 * 把普通 Button / MaterialButton 就地升级为新版液态玻璃按钮，
 * 并让页面里所有玻璃组件统一跟随“液态玻璃管理”里的配置。
 *
 * <p>所有样式（是否开启、明暗主题、强调色、按压高光、外发光）都从
 * {@code liquid_glass_prefs} 读取，设置页保存后发 ACTION_UPDATE_LIQUID_GLASS，
 * HomeActivity 收到广播再调用 {@link #applyAll(View)} 刷新即可。</p>
 */
public final class LiquidUi {

    public static final String PREFS = "liquid_glass_prefs";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_THEME = "theme";
    public static final String KEY_ACCENT = "accent_color";
    public static final String KEY_HIGHLIGHT = "highlight_strength";
    public static final String KEY_GLOW = "glow_strength";

    /** 打上这个 tag 的按钮不会被玻璃化（用于必须保证清晰可见的功能按钮）。 */
    public static final String TAG_SKIP_UPGRADE = "no_liquid";

    /** 设置页用：把每个按钮包进一张半透明彩色卡片，玻璃质感才看得出来。 */
    private static boolean wrapInCard = false;

    public static void setWrapInCard(boolean enabled) {
        wrapInCard = enabled;
    }

    private LiquidUi() {}

    /** 递归把 root 下的普通按钮替换为液态玻璃按钮，并刷新已有玻璃组件。 */
    public static void upgradeButtons(View root) {
        if (root == null) return;
        List<View> targets = new ArrayList<>();
        collect(root, targets);
        for (View v : targets) replace(v);
        applyAll(root);
    }

    /** 只刷新已有玻璃组件的样式，不做替换。 */
    public static void applyAll(View root) {
        applyRecursive(root, 0);
    }

    private static void applyRecursive(View v, int depth) {
        if (v == null || depth > 40) return;
        if (TAG_SKIP_UPGRADE.equals(v.getTag())) return; // 手工定制的玻璃按钮，不参与统一样式
        if (v instanceof LiquidButton || v instanceof LiquidToggle || v instanceof LiquidSlider) {
            applyGlobalStyle(v);
        }
        // 列表项由 Adapter 反复复用，不在这里递归处理。
        if (v instanceof RecyclerView) return;
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) {
                applyRecursive(group.getChildAt(i), depth + 1);
            }
        }
    }

    private static void collect(View v, List<View> out) {
        if (v == null || v instanceof LiquidButton) return;
        if (TAG_SKIP_UPGRADE.equals(v.getTag())) return;
        if (isCandidate(v)) {
            out.add(v);
            return;
        }
        if (v instanceof RecyclerView) return;
        if (v instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) v;
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i), out);
            }
        }
    }

    private static boolean isCandidate(View v) {
        if (v instanceof CompoundButton) return false; // Switch / CheckBox / RadioButton
        // inflate 出来的 <Button> 常常是 AppCompatButton / MaterialButton，
        // 所以这里用 Button 基类判断，避免“排行榜那个按钮根本没被换掉”。
        return v instanceof Button;
    }

    private static void replace(View src) {
        if (!(src.getParent() instanceof ViewGroup)) return;
        final View old = src;
        ViewGroup parent = (ViewGroup) old.getParent();
        int index = parent.indexOfChild(old);
        ViewGroup.LayoutParams lp = old.getLayoutParams();

        LiquidButton btn = new LiquidButton(old.getContext());
        CharSequence text = "";
        float textPx = 14f;
        if (old instanceof TextView) {
            TextView tv = (TextView) old;
            text = tv.getText() == null ? "" : tv.getText();
            textPx = tv.getTextSize();
        }

        btn.setText(text);
        btn.setTextSizeSp(textPx / btn.getResources().getDisplayMetrics().scaledDensity);
        btn.setContentDescription(old.getContentDescription());
        btn.setEnabled(old.isEnabled());
        btn.setAlpha(old.getAlpha());
        btn.setTag(old.getTag());

        // 原生按钮：除了必须关闭背景采样（否则会被 Portal 到窗口层、切页残留/滚动错位），
// 不改任何外观参数，直接用 LiquidButton 自己的默认玻璃效果。
        btn.setAutoBackdropEnabled(false);

        if (lp != null) {
            if (lp.height == ViewGroup.LayoutParams.WRAP_CONTENT) {
                lp.height = dp(btn.getContext(), 48);
            }
            btn.setLayoutParams(lp);
        }

        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (old.isEnabled()) old.performClick();
            }
        });

        if (wrapInCard && parent instanceof LinearLayout) {
            MaterialCardView card = new MaterialCardView(old.getContext());
            card.setRadius(dp(btn.getContext(), 20));
            card.setCardElevation(0f);
            card.setCardBackgroundColor(0x266750A4);
            card.setContentPadding(dp(btn.getContext(), 6), dp(btn.getContext(), 6),
                    dp(btn.getContext(), 6), dp(btn.getContext(), 6));

            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cardLp.bottomMargin = dp(btn.getContext(), 10);
            card.setLayoutParams(cardLp);

            btn.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(btn.getContext(), 48)));
            card.addView(btn);

            parent.removeViewAt(index);
            parent.addView(card, Math.min(index, parent.getChildCount()), cardLp);
            return;
        }

        parent.removeViewAt(index);
        parent.addView(btn, Math.min(index, parent.getChildCount()), lp);
    }

    /* --------------------------- 统一皮肤 --------------------------- */

    public static void applyGlobalStyle(View v) {
        applyGlobalStyle(v, hasScrollingAncestor(v));
    }

    /**
     * 按“液态玻璃管理”里的配置刷新单个玻璃组件。
     *
     * @param inScroll 祖先里有 ScrollView/RecyclerView 时为 true：此时不参与
     *                 Activity 级背景采样的 Portal，否则滚动时会跟手错位，
     *                 这种情况下用一层很淡的玻璃底色保证仍然看得见。
     */
    static void applyGlobalStyle(View v, boolean inScroll) {
        if (v == null) return;
        Context ctx = v.getContext();
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        boolean enabled = p.getBoolean(KEY_ENABLED, false);
        int theme = p.getInt(KEY_THEME, 0);
        boolean night = (ctx.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean dark = theme == 2 || (theme == 0 && night);

        int accent = p.getInt(KEY_ACCENT, 0);
        if (accent == 0) {
            accent = dark ? Color.rgb(0x00, 0x91, 0xFF) : Color.rgb(0x00, 0x88, 0xFF);
        }
        float highlight = p.getFloat(KEY_HIGHLIGHT, 0f);
        if (highlight <= 0f) highlight = 1f;
        float glow = p.getFloat(KEY_GLOW, 1f);
        float shadowAlpha = Math.max(0f, Math.min(1f, glow * 0.5f));

        int content = dark ? 0xFFFFFFFF : 0xFF1B1B1B;
        // 不能采样背景时用的玻璃底色：浅色用白玻璃（不是灰块），深色用淡黑。
        int glassSurface = dark ? 0x2E000000 : 0x4DFFFFFF;

        boolean backdrop = enabled && !inScroll;

        if (v instanceof LiquidButton) {
            // 原生：外观交给 LiquidButton 默认值，只关闭背景采样避免 Portal 残留
            ((LiquidButton) v).setAutoBackdropEnabled(false);
        } else if (v instanceof LiquidToggle) {
            LiquidToggle t = (LiquidToggle) v;
            t.setAutoBackdropEnabled(backdrop);
            t.setAccentColor(accent);
        } else if (v instanceof LiquidSlider) {
            LiquidSlider s = (LiquidSlider) v;
            s.setAutoBackdropEnabled(backdrop);
            s.setAccentColor(accent);
        }
    }

    /** 祖先里是否有滚动容器（这类位置不能开 Activity 背景采样）。 */
    public static boolean hasScrollingAncestor(View v) {
        // 祖先里如果已经有 LiquidGlassBackdropLayout，玻璃采样来自本地的 RenderNode，
        // 不走 Activity 的 Portal，自然不会滚动错位 —— 这种情况要允许开折射。
        ViewParent p = v.getParent();
        boolean localBackdrop = false;
        while (p instanceof View) {
            if (p instanceof com.liquidglass.java.miba.LiquidGlassBackdropLayout) {
                localBackdrop = true;
                break;
            }
            p = p.getParent();
        }
        if (localBackdrop) return false;

        p = v.getParent();
        while (p instanceof View) {
            if (p instanceof ScrollView
                    || p instanceof HorizontalScrollView
                    || p instanceof RecyclerView
                    || p instanceof ListView) {
                return true;
            }
            p = p.getParent();
        }
        return false;
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }
}
