package com.vkbivp.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.widget.FrameLayout;

import com.barbatos.ui.yetaiboli.RealtimeBlurEngine;

/**
 * 悬浮窗玻璃底板：把彩色光斑做实时模糊，再盖一层玻璃高光/描边。
 * 背景渲染复用开源项目“窗影归舟”的 RealtimeBlurEngine。
 */
public class LiquidGlassPanelLayout extends FrameLayout {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final RectF rect = new RectF();

    private RealtimeBlurEngine blurEngine;
    private Bitmap backdrop;
    private LinearGradient sheen;

    private float radiusPx;
    private int strokeColor = 0x66FFFFFF;

    public LiquidGlassPanelLayout(Context context) {
        this(context, null);
    }

    public LiquidGlassPanelLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        radiusPx = 26f * getResources().getDisplayMetrics().density;
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1.1f * getResources().getDisplayMetrics().density);
        borderPaint.setColor(strokeColor);
        setWillNotDraw(false);
    }

    /** 设置玻璃描边颜色（如收藏态用主题色描边）。 */
    public void setStrokeColor(int color) {
        this.strokeColor = color;
        borderPaint.setColor(color);
        invalidate();
    }

    /** 设置描边宽度（单位 dp）。 */
    public void setStrokeWidthDp(float dp) {
        borderPaint.setStrokeWidth(dp * getResources().getDisplayMetrics().density);
        invalidate();
    }

    /** 恢复默认的浅白玻璃描边。 */
    public void resetStroke() {
        this.strokeColor = 0x66FFFFFF;
        borderPaint.setColor(strokeColor);
        borderPaint.setStrokeWidth(1.1f * getResources().getDisplayMetrics().density);
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;
        buildBackdrop(w, h);
    }

    private void buildBackdrop(int w, int h) {
        int bw = Math.max(1, w / 3);
        int bh = Math.max(1, h / 3);
        Bitmap src = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(src);
        c.drawColor(0xFF101018);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(bw * 0.18f, bh * 0.20f, bh * 0.85f,
                0xCC8B5CF6, 0x008B5CF6, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, p);
        p.setShader(new RadialGradient(bw * 0.92f, bh * 0.32f, bh * 0.90f,
                0xCC38BDF8, 0x0038BDF8, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, p);
        p.setShader(new RadialGradient(bw * 0.30f, bh * 1.02f, bh * 0.80f,
                0xBB2DD4BF, 0x002DD4BF, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, p);
        p.setShader(new RadialGradient(bw * 0.75f, bh * 0.92f, bh * 0.72f,
                0x99F472B6, 0x00F472B6, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, bw, bh, p);

        if (blurEngine == null) blurEngine = new RealtimeBlurEngine();
        Bitmap out = blurEngine.blur(src, 22f, 3, false);
        if (out != null) {
            Bitmap owned = out.copy(Bitmap.Config.ARGB_8888, false);
            if (owned != null) {
                if (backdrop != null && !backdrop.isRecycled()) backdrop.recycle();
                backdrop = owned;
            }
        }
        if (!src.isRecycled()) src.recycle();

        sheen = new LinearGradient(0, 0, 0, h,
                new int[]{0x38FFFFFF, 0x12FFFFFF, 0x06FFFFFF, 0x22000000},
                new float[]{0f, 0.35f, 0.62f, 1f}, Shader.TileMode.CLAMP);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            super.dispatchDraw(canvas);
            return;
        }
        clip.reset();
        rect.set(0, 0, w, h);
        clip.addRoundRect(rect, radiusPx, radiusPx, Path.Direction.CW);

        int save = canvas.save();
        canvas.clipPath(clip);

        if (backdrop != null && !backdrop.isRecycled()) {
            rect.set(0, 0, w, h);
            canvas.drawBitmap(backdrop, null, rect, paint);
        } else {
            canvas.drawColor(0xFF1B1B22);
        }
        if (sheen != null) {
            paint.setShader(sheen);
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
        }

        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);

        // 玻璃描边 + 顶部高光
        rect.set(borderPaint.getStrokeWidth() * 0.5f, borderPaint.getStrokeWidth() * 0.5f,
                w - borderPaint.getStrokeWidth() * 0.5f, h - borderPaint.getStrokeWidth() * 0.5f);
        canvas.drawRoundRect(rect, radiusPx, radiusPx, borderPaint);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (blurEngine == null) blurEngine = new RealtimeBlurEngine();
        if (getWidth() > 0 && getHeight() > 0 && backdrop == null) {
            buildBackdrop(getWidth(), getHeight());
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (blurEngine != null) blurEngine.release();
        blurEngine = null;
        super.onDetachedFromWindow();
    }
}
