package com.vkbivp.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.barbatos.ui.yetaiboli.BackdropLiquidRenderer;

/**
 * 液态玻璃圆形按钮：复用开源“窗影归舟”的 BackdropLiquidRenderer.drawOrb。
 */
public class LiquidOrbButton extends View {

    private final BackdropLiquidRenderer renderer = new BackdropLiquidRenderer();
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private String glyph = "▶";
    private int tint = 0x33FFFFFF;
    private boolean big = false;
    private float press = 0f;

    // 内置播放/暂停矢量图标模式：不依赖字体字形，避免缺字导致按钮符号空白
    private boolean playPauseIcon = false;
    private boolean playing = false;

    public LiquidOrbButton(Context context) {
        this(context, null);
    }

    public LiquidOrbButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        setClickable(true);
        setFocusable(true);
    }

    public void setGlyph(String value) {
        glyph = value == null ? "" : value;
        invalidate();
    }

    public String getGlyph() {
        return glyph;
    }

    public void setTint(int color) {
        tint = color;
        invalidate();
    }

    public void setBig(boolean value) {
        big = value;
        requestLayout();
        invalidate();
    }

    /** 切换为内置播放/暂停图标；playing=true 画暂停双竖线，false 画播放三角。 */
    public void setPlayState(boolean isPlaying) {
        this.playPauseIcon = true;
        this.playing = isPlaying;
        invalidate();
    }

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desired = dp(big ? 58 : 44);
        int w = resolveSize(desired + getPaddingLeft() + getPaddingRight(), widthMeasureSpec);
        int h = resolveSize(desired + getPaddingTop() + getPaddingBottom(), heightMeasureSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() * 0.5f;
        float cy = getHeight() * 0.5f;
        float r = Math.min(getWidth(), getHeight()) * 0.5f - dp(1f);
        renderer.drawOrb(canvas, cx, cy, r, tint, press, 0f);

        if (playPauseIcon) {
            drawPlayPause(canvas, cx, cy, r);
        } else if (!glyph.isEmpty()) {
            textPaint.setTextSize(r * (glyph.length() > 1 ? 0.66f : 0.84f));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
            canvas.drawText(glyph, cx, baseline, textPaint);
        }
    }

    // 内置矢量播放三角 / 暂停双竖线，白色填充，居中于 orb
    private void drawPlayPause(Canvas canvas, float cx, float cy, float r) {
        textPaint.setStyle(Paint.Style.FILL);
        textPaint.setColor(0xFFFFFFFF);
        if (playing) {
            float barW = r * 0.18f;
            float barH = r * 0.62f;
            float gap = r * 0.16f;
            float leftX = cx - gap / 2f - barW;
            float rightX = cx + gap / 2f;
            float top = cy - barH / 2f;
            float bottom = cy + barH / 2f;
            canvas.drawRect(leftX, top, leftX + barW, bottom, textPaint);
            canvas.drawRect(rightX, top, rightX + barW, bottom, textPaint);
        } else {
            android.graphics.Path tri = new android.graphics.Path();
            float top = cy - r * 0.42f;
            float bottom = cy + r * 0.42f;
            float left = cx - r * 0.30f;
            float right = cx + r * 0.42f;
            tri.moveTo(left, top);
            tri.lineTo(left, bottom);
            tri.lineTo(right, cy);
            tri.close();
            canvas.drawPath(tri, textPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                press = 1f;
                invalidate();
                return true;
            case MotionEvent.ACTION_CANCEL:
                press = 0f;
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                press = 0f;
                invalidate();
                if (event.getX() >= 0 && event.getX() <= getWidth()
                        && event.getY() >= 0 && event.getY() <= getHeight()) {
                    performClick();
                }
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}