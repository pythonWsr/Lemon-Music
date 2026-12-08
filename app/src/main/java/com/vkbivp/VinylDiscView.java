package com.vkbivp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.animation.ValueAnimator;

/**
 * 黑胶唱片视图：纹理与中心封面 label 绑定在一起，绕圆心同步匀速旋转；
 * 整体裁剪为圆盘，未设置纹理时回退纯色圆盘。
 */
public class VinylDiscView extends View {

    private Bitmap texture;
    private Bitmap label;
    private float angle = 0f;
    private ValueAnimator spinner;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path discPath = new Path();

    public VinylDiscView(Context context) { super(context); init(); }
    public VinylDiscView(Context context, AttributeSet attrs) { super(context, attrs); init(); }

    private void init() {
        paint.setFilterBitmap(true);
    }

    public void setTexture(Bitmap bitmap) {
        this.texture = bitmap;
        invalidate();
    }

    public void setLabel(Bitmap bitmap) {
        this.label = bitmap;
        invalidate();
    }

    /** 播放中旋转，暂停时停止在当前角度。 */
    public void setSpinning(boolean spinning) {
        if (spinning) {
            startSpin();
        } else {
            stopSpin();
        }
    }

    private void startSpin() {
        if (spinner != null && spinner.isRunning()) return;
        spinner = ValueAnimator.ofFloat(0f, 360f);
        spinner.setDuration(14000L);
        spinner.setRepeatCount(ValueAnimator.INFINITE);
        spinner.setInterpolator(new LinearInterpolator());
        spinner.addUpdateListener(a -> {
            angle = (float) a.getAnimatedValue();
            invalidate();
        });
        spinner.start();
    }

    private void stopSpin() {
        if (spinner != null) {
            spinner.cancel();
            spinner = null;
        }
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopSpin();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        float cx = w / 2f;
        float cy = h / 2f;
        // 圆盘撑满视图，消除与卡片之间的空隙
        float radius = Math.min(w, h) / 2f;

        discPath.reset();
        discPath.addCircle(cx, cy, radius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(discPath);

        // 整体绑定旋转：纹理与中心封面在同一旋转坐标系内，同一角度同步转动
        canvas.rotate(angle, cx, cy);

        // 底层纹理铺满圆盘
        if (texture != null && !texture.isRecycled()) {
            Matrix m = new Matrix();
            float scale = Math.max(w / (float) texture.getWidth(), h / (float) texture.getHeight());
            m.setScale(scale, scale);
            m.postTranslate(cx - texture.getWidth() * scale / 2f, cy - texture.getHeight() * scale / 2f);
            canvas.drawBitmap(texture, m, paint);
        } else {
            paint.setColor(0xFF222222);
            canvas.drawCircle(cx, cy, radius, paint);
        }

        // 中心封面 label（随盘同转，圆形裁剪，不画中心孔）
        if (label != null && !label.isRecycled()) {
            float labelR = radius * 0.55f;
            Path labelPath = new Path();
            labelPath.addCircle(cx, cy, labelR, Path.Direction.CW);

            canvas.save();
            canvas.clipPath(labelPath);
            Matrix lm = new Matrix();
            float ls = Math.max(labelR * 2f / label.getWidth(), labelR * 2f / label.getHeight());
            lm.setScale(ls, ls);
            lm.postTranslate(cx - label.getWidth() * ls / 2f, cy - label.getHeight() * ls / 2f);
            canvas.drawBitmap(label, lm, paint);
            canvas.restore();
        } else {
            // 封面尚未贴入时：先画一个唱片标签占位圆，避免中心空洞
            float labelR = radius * 0.55f;
            paint.setColor(0xFF3A3A42);
            canvas.drawCircle(cx, cy, labelR, paint);
            paint.setColor(0xFF1A1A1E);
            canvas.drawCircle(cx, cy, labelR * 0.18f, paint);
        }

        canvas.restore();
    }
}
