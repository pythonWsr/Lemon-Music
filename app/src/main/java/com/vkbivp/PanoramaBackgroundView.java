package com.vkbivp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class PanoramaBackgroundView extends View {

    private List<Bitmap> bitmaps = new ArrayList<>();
    private Paint paint;
    private float offsetX = 0;
    private float speed = 1.0f; // 滚动速度，可调
    private float totalWidth = 0;
    private Handler handler = new Handler(Looper.getMainLooper());
    
    private Runnable scrollRunnable = new Runnable() {
        @Override
        public void run() {
            if (bitmaps.isEmpty()) return;
            offsetX += speed;
            if (offsetX >= totalWidth) {
                offsetX = 0;
            }
            invalidate();
            handler.postDelayed(this, 16); // 60fps
        }
    };

    public PanoramaBackgroundView(Context context) {
        super(context);
        init();
    }

    public PanoramaBackgroundView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        paint = new Paint();
        paint.setAntiAlias(true);
        paint.setFilterBitmap(true);
    }

    public void setBitmaps(List<Bitmap> bitmaps) {
        this.bitmaps.clear();
        this.bitmaps.addAll(bitmaps);
        this.totalWidth = 0;
        for (Bitmap bmp : bitmaps) {
            this.totalWidth += bmp.getWidth();
        }
        invalidate();
        startScroll();
    }

    public void setBitmap(Bitmap bitmap) {
        List<Bitmap> list = new ArrayList<>();
        list.add(bitmap);
        setBitmaps(list);
    }

    private void startScroll() {
        handler.removeCallbacks(scrollRunnable);
        if (!bitmaps.isEmpty()) {
            handler.post(scrollRunnable);
        }
    }

    public void stopScroll() {
        handler.removeCallbacks(scrollRunnable);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmaps.isEmpty() || bitmaps.get(0).getHeight() == 0) return;

        int viewWidth = getWidth();
        int viewHeight = getHeight();
        
        // 按高度等比缩放，适配屏幕高度
        float scale = viewHeight / (float) bitmaps.get(0).getHeight();
        
        float currentX = -offsetX;
        
        // 绘制拼接
        while (currentX < viewWidth) {
            for (Bitmap bmp : bitmaps) {
                float bmpW = bmp.getWidth() * scale;
                canvas.drawBitmap(bmp, null, new RectF(currentX, 0, currentX + bmpW, viewHeight), paint);
                currentX += bmpW;
                if (currentX >= viewWidth) break;
            }
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopScroll();
    }
}