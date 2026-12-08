package com.vkbivp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class LyricHighlightView extends View {

    private TextPaint highlightPaint;
    private TextPaint normalPaint;
    
    private String text = "";
    private float progress = 0f;
    private float currentTextSize = 18f;
    private int padding = 16;
    
    // 手工断行后的数据
    private List<String> lines = new ArrayList<>();
    private float lineHeight;

    public LyricHighlightView(Context context) {
        super(context);
        init();
    }

    public LyricHighlightView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        padding = (int) sp(16);

        // 未读：半透明白
        normalPaint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
        normalPaint.setColor(0x80FFFFFF);
        normalPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        normalPaint.setTextAlign(Paint.Align.LEFT);

        // 已读：白色加粗 + 柔和白光
        highlightPaint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
        highlightPaint.setColor(0xFFFFFFFF);
        highlightPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        highlightPaint.setTextAlign(Paint.Align.LEFT);
        highlightPaint.setShadowLayer(sp(8), 0, 0, Color.rgb(0xFF, 0xF3, 0xDD));
    }

    public void setText(String text) {
        this.text = text == null ? "" : text;
        requestLayout();
        invalidate();
    }

    public String getText() {
        return text;
    }

    public void setProgress(float progress) {
        this.progress = Math.max(0f, Math.min(1f, progress));
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
        if (text.isEmpty()) {
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (int) sp(36));
            return;
        }

        int width = MeasureSpec.getSize(widthMeasureSpec);
        int availableWidth = width - padding * 2;
        if (availableWidth <= 0) availableWidth = width;

        // 1. 动态缩放字号
        currentTextSize = sp(18);
        normalPaint.setTextSize(currentTextSize);
        while (currentTextSize > sp(12) && normalPaint.measureText(text) > availableWidth) {
            currentTextSize -= sp(1);
            normalPaint.setTextSize(currentTextSize);
        }
        highlightPaint.setTextSize(currentTextSize);

        // 2. 手工按字符断行
        buildLines(availableWidth);

        // 3. 计算高度
        Paint.FontMetrics fm = normalPaint.getFontMetrics();
        lineHeight = fm.descent - fm.ascent;
        int height = (int) (lines.size() * lineHeight) + (int) sp(10);
        
        setMeasuredDimension(width, height);
    }

    private void buildLines(int availableWidth) {
        lines.clear();
        if (text.isEmpty()) return;

        int start = 0;
        while (start < text.length()) {
            int count = normalPaint.breakText(text, start, text.length(), true, availableWidth, null);
            if (count <= 0) count = 1; // 防止死循环
            lines.add(text.substring(start, start + count));
            start += count;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (text.isEmpty() || lines.isEmpty()) return;

        Paint.FontMetrics fm = normalPaint.getFontMetrics();
        // 垂直居中偏移
        float yOffset = (getHeight() - lines.size() * lineHeight) / 2f;
        float baselineOffset = -fm.ascent; // 基线距离顶部

        // 计算全局高亮到第几个字符
        int totalLength = text.length();
        int highlightLength = (int) Math.ceil(progress * totalLength);
        if (highlightLength > totalLength) highlightLength = totalLength;

        int globalCharIndex = 0;

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            float lineWidth = normalPaint.measureText(line);
            
            // ★ 核心修复：精准居中计算。
            // 屏幕宽度减去这一行的宽度，除以 2，就是精确的起始 X 坐标。
            float startX = (getWidth() - lineWidth) / 2f;
            float startY = yOffset + baselineOffset + i * lineHeight;

            // 1. 画底色灰字
            canvas.drawText(line, startX, startY, normalPaint);

            // 2. 画高亮紫字
            if (globalCharIndex < highlightLength) {
                // 这一行需要高亮多少个字符
                int drawCount = Math.min(line.length(), highlightLength - globalCharIndex);
                if (drawCount > 0) {
                    String highlightPart = line.substring(0, drawCount);
                    // 从这一行的起始 X 坐标开始画紫字
                    canvas.drawText(highlightPart, startX, startY, highlightPaint);
                }
            }
            globalCharIndex += line.length();
        }
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}