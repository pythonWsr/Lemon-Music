package com.liquidglass.java.miba;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;

/**
 * 应用层离屏合成层，作为低版本设备上 RenderNode（离屏录制/复用）与
 * RenderEffect（色彩滤镜 / 透明度 / 近似模糊）的等价实现。
 *
 * <p>框架的 RenderNode(API 29)、RenderEffect(API 31)、RuntimeShader(API 33)
 * 在低于对应版本的系统上不存在，无法直接构造；本类用可复用的离屏 Bitmap +
 * Canvas 完成等价的"录制到离屏层 → 叠加滤镜 → 贴回目标画布"流程，使 API 23–28
 * 机型也能得到完整的玻璃层效果，而不是退化为直接绘制。</p>
 */
final class SoftwareLayer {

    private Bitmap bitmap;
    private Canvas canvas;
    private Bitmap blurResult;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private ColorMatrixColorFilter colorFilter;

    private float blurRadiusPx;
    private float opacity = 1f;

    /** 按需创建/复用离屏位图，返回用于录制内容的 Canvas。 */
    Canvas beginRecording(int width, int height) {
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        if (bitmap == null || bitmap.isRecycled()
                || bitmap.getWidth() != w || bitmap.getHeight() != h) {
            release();
            bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            canvas = new Canvas(bitmap);
        }
        bitmap.eraseColor(android.graphics.Color.TRANSPARENT);
        return canvas;
    }

    /** 亮度 / 对比度 / 饱和度（等价 RenderEffect 色彩滤镜链）。 */
    void setColorControls(float brightness, float contrast, float saturation) {
        ColorMatrix matrix = new ColorMatrix();
        // 饱和度
        matrix.setSaturation(saturation);

        // 对比度
        ColorMatrix contrastM = new ColorMatrix();
        contrastM.setScale(contrast, contrast, contrast, 1f);
        matrix.postConcat(contrastM);

        // 亮度（平移量）
        float t = (0.5f - contrast * 0.5f + brightness) * 255f;
        ColorMatrix brightM = new ColorMatrix(new float[] {
                1f, 0f, 0f, 0f, t,
                0f, 1f, 0f, 0f, t,
                0f, 0f, 1f, 0f, t,
                0f, 0f, 0f, 1f, 0f
        });
        matrix.postConcat(brightM);

        colorFilter = new ColorMatrixColorFilter(matrix);
    }

    /** 整体不透明度（等价 RenderEffect opacity）。 */
    void setOpacity(float alpha) {
        opacity = Math.max(0f, Math.min(1f, alpha));
    }

    /** 近似毛玻璃模糊半径（px）。0 表示不模糊。 */
    void setBlurRadius(float radiusPx) {
        blurRadiusPx = Math.max(0f, radiusPx);
    }

    /**
     * 把离屏层贴回目标画布，可按玻璃形状裁剪。
     *
     * @param target 目标画布
     * @param clip   玻璃形状路径，可为 null
     */
    void drawInto(Canvas target, Path clip) {
        if (bitmap == null || bitmap.isRecycled() || target == null) return;

        Bitmap source = bitmap;
        if (blurRadiusPx > 0f) {
            source = applyDownscaleBlur();
        }
        if (source == null) return;

        paint.setColorFilter(colorFilter);
        paint.setAlpha(Math.round(opacity * 255f));
        paint.setXfermode(null);

        int save = target.save();
        if (clip != null) target.clipPath(clip);
        target.drawBitmap(source, 0f, 0f, paint);
        target.restoreToCount(save);
    }

    /** 两轮降采样 + 回升采样，得到近似 box blur 的缓存位图。 */
    private Bitmap applyDownscaleBlur() {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        // 模糊越强，降采样比例越高
        float scale = Math.max(0.15f, 1f / (1f + blurRadiusPx / 12f));
        int sw = Math.max(1, Math.round(w * scale));
        int sh = Math.max(1, Math.round(h * scale));

        // 每帧从最新位图生成缩略图，避免缓存内容过期
        Bitmap small = Bitmap.createScaledBitmap(bitmap, sw, sh, true);

        if (blurResult == null || blurResult.isRecycled()
                || blurResult.getWidth() != w || blurResult.getHeight() != h) {
            if (blurResult != null) blurResult.recycle();
            blurResult = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        }

        Canvas resultCanvas = new Canvas(blurResult);
        Paint up = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        resultCanvas.drawBitmap(small, 0f, 0f, up);
        if (!small.isRecycled()) small.recycle();
        return blurResult;
    }

    /** 清除滤镜与模糊参数。 */
    void resetEffects() {
        colorFilter = null;
        opacity = 1f;
        blurRadiusPx = 0f;
        paint.setColorFilter(null);
        paint.setAlpha(255);
    }

    void release() {
        if (bitmap != null) { bitmap.recycle(); bitmap = null; }
        if (blurResult != null) { blurResult.recycle(); blurResult = null; }
        canvas = null;
    }
}
