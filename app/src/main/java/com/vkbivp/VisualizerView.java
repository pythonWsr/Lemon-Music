package com.vkbivp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

public class VisualizerView extends View {

    // 图表类型常量
    public static final int TYPE_WAVEFORM = 0;
    public static final int TYPE_BAR = 1;
    public static final int TYPE_PIE = 2;

    private int chartType = TYPE_WAVEFORM;

    // 数据缓存
    private byte[] waveformData; // 波形数据（时域）
    private byte[] fftData;      // 频率数据（频域）

    private Paint paint;
    private RectF rectF;

    public VisualizerView(Context context) {
        super(context);
        init();
    }

    public VisualizerView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        paint = new Paint();
        paint.setColor(Color.CYAN);
        paint.setStrokeWidth(2f);
        paint.setStyle(Paint.Style.STROKE);
        rectF = new RectF();
    }

    // 设置图表类型
    public void setChartType(int type) {
        this.chartType = type;
        invalidate();
    }

    // 更新波形数据
    public void updateWaveform(byte[] data) {
        this.waveformData = data;
        invalidate();
    }

    // 更新频率数据
    public void updateFft(byte[] data) {
        this.fftData = data;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (chartType == TYPE_WAVEFORM) {
            drawWaveform(canvas);
        } else if (chartType == TYPE_BAR) {
            drawBars(canvas);
        } else if (chartType == TYPE_PIE) {
            drawPie(canvas);
        }
    }

    private void drawWaveform(Canvas canvas) {
        if (waveformData == null) return;
        int width = getWidth();
        int height = getHeight();
        int centerY = height / 2;

        canvas.drawColor(Color.TRANSPARENT);
        paint.setColor(Color.CYAN);
        paint.setStyle(Paint.Style.STROKE);

        float xStep = width / (float) waveformData.length;
        float prevX = 0;
        float prevY = centerY;

        for (int i = 0; i < waveformData.length; i++) {
            float y = centerY + ((waveformData[i] & 0xFF) - 128) * (height / 2f) / 128f;
            float x = i * xStep;
            canvas.drawLine(prevX, prevY, x, y, paint);
            prevX = x;
            prevY = y;
        }
    }

    private void drawBars(Canvas canvas) {
        if (fftData == null) return;
        int width = getWidth();
        int height = getHeight();
        int numBars = 32; // 显示32个柱子

        paint.setColor(Color.CYAN);
        paint.setStyle(Paint.Style.FILL);

        float barWidth = width / (float) numBars;
        for (int i = 0; i < numBars; i++) {
            int index = (int) (i * (fftData.length / (float) numBars));
            int magnitude = fftData[index] & 0xFF;
            float barHeight = (magnitude / 255f) * height * 0.8f;
            float left = i * barWidth + 2;
            float top = height - barHeight;
            float right = left + barWidth - 4;
            float bottom = height;
            canvas.drawRect(left, top, right, bottom, paint);
        }
    }

    private void drawPie(Canvas canvas) {
        if (fftData == null) return;
        int width = getWidth();
        int height = getHeight();
        float diameter = Math.min(width, height) * 0.7f;
        float left = (width - diameter) / 2;
        float top = (height - diameter) / 2;
        float right = left + diameter;
        float bottom = top + diameter;
        rectF.set(left, top, right, bottom);

        // 将频谱分成4个频段，计算各段能量
        int bands = 4;
        float[] energies = new float[bands];
        int bandSize = fftData.length / bands;
        for (int i = 0; i < fftData.length; i++) {
            int band = Math.min(i / bandSize, bands - 1);
            energies[band] += (fftData[i] & 0xFF);
        }

        // 计算总和
        float total = 0;
        for (float e : energies) total += e;
        if (total == 0) return;

        // 颜色
        int[] colors = {Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW};

        float startAngle = 0;
        for (int i = 0; i < bands; i++) {
            float sweepAngle = 360f * (energies[i] / total);
            paint.setColor(colors[i]);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawArc(rectF, startAngle, sweepAngle, true, paint);
            startAngle += sweepAngle;
        }
    }
}