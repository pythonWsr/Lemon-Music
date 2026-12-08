package com.liquidglass.java.miba;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class LiquidDialog extends FrameLayout implements LiquidGlassOverlay {

    public interface OnDialogListener {
        void onCancel(LiquidDialog dialog);
        void onConfirm(LiquidDialog dialog);
    }

    private final boolean lightTheme;
    private final int contentColor;
    private final int accentColor;
    private final int containerColor;
    private final int dimColor;

    private final View dimView;
    private final LiquidGlassView card;
    private final TextView titleView;
    private final TextView messageView;
    private final LinearLayout buttonRow;
    private final TextView cancelBtn;
    private final TextView confirmBtn;

    private Backdrop backdrop = EmptyBackdrop.INSTANCE;
    private OnDialogListener listener;
    private Runnable dismissListener;
    private boolean dismissed;
    private boolean dimClickDismiss = true;

    public LiquidDialog(Context context) { this(context, null); }

    public LiquidDialog(Context context, AttributeSet attrs) {
        super(context, attrs);
        setClipChildren(false);
        setClipToPadding(false);
        setWillNotDraw(false);

        lightTheme = !isDarkTheme(context);
        contentColor = lightTheme ? Color.BLACK : Color.WHITE;
        accentColor = lightTheme ? Color.rgb(0x00, 0x88, 0xFF) : Color.rgb(0x00, 0x91, 0xFF);
        
        // 【完美效果】把透明度降到 0.35f，透出蓝绿渐变
        containerColor = ColorUtils.withAlpha(
                lightTheme ? Color.rgb(0xFA, 0xFA, 0xFA) : Color.rgb(0x12, 0x12, 0x12),
                lightTheme ? 0.35f : 0.45f);
                
        dimColor = ColorUtils.withAlpha(
                lightTheme ? Color.rgb(0x29, 0x29, 0x3A) : Color.rgb(0x12, 0x12, 0x12),
                lightTheme ? 0.23f : 0.56f);

        dimView = new View(context);
        dimView.setBackgroundColor(dimColor);
        dimView.setClickable(true);
        dimView.setOnClickListener(new OnClickListener() {
            public void onClick(View v) { if (dimClickDismiss) dismiss(); }
        });
        addView(dimView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        card = new LiquidGlassView(context);
        card.setShape(new GlassShape(dp(48f)));
        
        card.setEffects(new LiquidGlassView.Effects() {
            public void apply(BackdropEffectScope scope) {
                // 略加亮度，保持饱和度
                scope.colorControls(lightTheme ? 0.1f : 0.0f, 1f, 1.5f);
                // 【完美效果】原版只有 8dp 模糊！之前 16dp 把背景糊成了死白
                scope.blur(dp(lightTheme ? 8f : 4f));
                // 【完美效果】开启透镜折射，边缘有扭曲感
                scope.lens(dp(24f), dp(48f), true, false);
            }
        });
        
        card.setHighlight(Highlight.PLAIN);
        card.clearShadow();
        
        card.setOnDrawSurface(new LiquidGlassView.DrawCallback() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            public void draw(Canvas canvas, LiquidGlassView view, Path path) {
                paint.setColor(containerColor);
                canvas.drawRect(0f, 0f, view.getWidth(), view.getHeight(), paint);
            }
        });

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cardLp.gravity = Gravity.CENTER;
        cardLp.leftMargin = dp(40f);
        cardLp.rightMargin = dp(40f);
        addView(card, cardLp);

        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        card.addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        titleView = new TextView(context);
        titleView.setTextSize(22f);
        titleView.setTextColor(contentColor);
        titleView.setPadding(dp(28f), dp(24f), dp(28f), dp(12f));
        column.addView(titleView);

        messageView = new TextView(context);
        messageView.setTextSize(15f);
        messageView.setTextColor(ColorUtils.withAlpha(contentColor, 0.68f));
        messageView.setPadding(dp(24f), dp(12f), dp(24f), dp(12f));
        messageView.setLineSpacing(dp(2f), 1f);
        messageView.setTextIsSelectable(true);

        // 长文本（更新日志 / 捐赠名单等）放进限高滚动容器，避免卡片超出屏幕
        MaxHeightScrollView messageScroll = new MaxHeightScrollView(context);
        messageScroll.setFillViewport(false);
        messageScroll.setVerticalScrollBarEnabled(false);
        messageScroll.setMaxHeightPx(Math.round(
                context.getResources().getDisplayMetrics().heightPixels * 0.45f));
        messageScroll.addView(messageView, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        column.addView(messageScroll, new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        buttonRow = new LinearLayout(context);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.CENTER_VERTICAL);
        buttonRow.setPadding(dp(24f), dp(12f), dp(24f), dp(24f));
        column.addView(buttonRow);

        int cancelBg = ColorUtils.withAlpha(containerColor, 0.2f);
        cancelBtn = addCapsuleButton("取消", cancelBg, contentColor, false);
        confirmBtn = addCapsuleButton("确定", accentColor, Color.WHITE, true);

        setVisibility(GONE);
    }

    private TextView addCapsuleButton(String text, int bg, int fg, final boolean confirm) {
        TextView btn = new TextView(getContext());
        btn.setText(text);
        btn.setTextSize(16f);
        btn.setTextColor(fg);
        btn.setGravity(Gravity.CENTER);
        
        GradientDrawable bgDrawable = new GradientDrawable();
        bgDrawable.setColor(bg);
        bgDrawable.setCornerRadius(dp(24f));
        btn.setBackground(bgDrawable);
        btn.setClickable(true);
        
        btn.setOnClickListener(new OnClickListener() {
            public void onClick(View v) {
                if (confirm) {
                    if (listener != null) listener.onConfirm(LiquidDialog.this);
                } else {
                    if (listener != null) listener.onCancel(LiquidDialog.this);
                }
                dismiss();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48f), 1f);
        lp.leftMargin = dp(8f);
        lp.rightMargin = dp(8f);
        buttonRow.addView(btn, lp);
        return btn;
    }

    public void setTitle(CharSequence text) { titleView.setText(text); }
    public void setMessage(CharSequence text) { messageView.setText(text); }
    public void setOnDialogListener(OnDialogListener l) { listener = l; }

    /** 设置左侧按钮文案；传 null 可隐藏该按钮（单按钮弹窗）。 */
    public void setNegativeButton(CharSequence text) {
        if (text == null) {
            cancelBtn.setVisibility(GONE);
        } else {
            cancelBtn.setVisibility(VISIBLE);
            cancelBtn.setText(text);
        }
    }

    /** 设置右侧主按钮文案。 */
    public void setPositiveButton(CharSequence text) {
        confirmBtn.setText(text == null ? "确定" : text);
    }

    /** 弹窗完全关闭（按钮/遮罩点击或外部关闭）时回调，只会触发一次。 */
    public void setOnDismissListener(Runnable action) { dismissListener = action; }

    public TextView getConfirmButton() { return confirmBtn; }
    public TextView getCancelButton() { return cancelBtn; }

    /** 点击弹窗外遮罩是否关闭弹窗（强提示弹窗可设为 false）。 */
    public void setDimClickDismissEnabled(boolean enabled) { dimClickDismiss = enabled; }

    public void setBackdrop(Backdrop b) {
        backdrop = b == null ? EmptyBackdrop.INSTANCE : b;
        card.setBackdrop(backdrop);
    }

    public void show() {
        dismissed = false;
        setVisibility(VISIBLE);
        setAlpha(0f);
        animate().alpha(1f).setDuration(200L).start();
    }

    public void dismiss() {
        if (dismissed) return;
        dismissed = true;
        animate().alpha(0f).setDuration(150L)
                .withEndAction(new Runnable() {
                    public void run() {
                        setVisibility(GONE);
                        if (dismissListener != null) dismissListener.run();
                    }
                }).start();
    }

    /** 宿主 Dialog 自行关闭时调用：立刻隐藏，不再回调 dismissListener。 */
    public void hideImmediately() {
        dismissed = true;
        animate().cancel();
        setVisibility(GONE);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (backdrop == EmptyBackdrop.INSTANCE) {
            Backdrop resolved = ActivityBackdropManager.getBackdrop(this);
            if (resolved != null) setBackdrop(resolved);
        }
    }

    /** 限高滚动容器：内容少时自适应，超出 maxHeight 时内部滚动。 */
    private static final class MaxHeightScrollView extends ScrollView {
        private int maxHeightPx = Integer.MAX_VALUE;

        MaxHeightScrollView(Context context) { super(context); }

        void setMaxHeightPx(int maxHeightPx) {
            this.maxHeightPx = maxHeightPx > 0 ? maxHeightPx : Integer.MAX_VALUE;
            requestLayout();
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec);
            int measured = getMeasuredHeight();
            if (measured > maxHeightPx) {
                super.onMeasure(widthMeasureSpec,
                        MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.EXACTLY));
            }
        }
    }

    private float density() { return getResources().getDisplayMetrics().density; }
    private int dp(float v) { return Math.round(v * density()); }

    private static boolean isDarkTheme(Context c) {
        return (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }
}