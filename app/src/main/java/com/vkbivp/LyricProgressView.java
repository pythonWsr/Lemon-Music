package com.vkbivp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * 逐字歌词视图：按 TTML / YRC 的词时间轴，把当前行从灰色逐字扫成白色。
 *
 * <p>没有逐字时间轴时退回“整行均速扫过”，保证普通 LRC 也能有进度感。
 * 用在播放器歌词列表的“当前句”行，非当前句仍用普通 TextView。</p>
 */
public class LyricProgressView extends View {

    private final TextPaint normalPaint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);
    private final TextPaint highlightPaint = new TextPaint(TextPaint.ANTI_ALIAS_FLAG);

    private LyricLoader.LyricLine line;
    private long positionMs;
    private float textSizeSp = 18f;
    private float lineSpacing = 1.15f;
    private Typeface typeface;
    private final List<String> rows = new ArrayList<>();
    private float rowHeight;
    private int lastHighlight = -1;
    /** 最近一次收到播放位置的系统时间，用于两次进度回调之间做平滑外推。 */
    private long positionSetRealtime = 0L;
    /** 最多外推 260ms；暂停后即使没有新回调，也只会多走这么一点就停住。 */
    private static final long MAX_EXTRAPOLATE_MS = 160L;
    /** 当前播放倍速：帧间外推必须按媒体时间推进，否则 1.5x/2x 时会越扫越慢。 */
    private float playbackSpeed = 1f;

    public LyricProgressView(Context context) {
        super(context);
        init();
    }

    public LyricProgressView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        normalPaint.setColor(0x66FFFFFF);
        normalPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        normalPaint.setTextAlign(Paint.Align.LEFT);

        highlightPaint.setColor(0xFFFFFFFF);
        highlightPaint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        highlightPaint.setTextAlign(Paint.Align.LEFT);
    }

    public void setTypeface(Typeface tf) {
        this.typeface = tf;
        Typeface bold = tf == null ? Typeface.DEFAULT_BOLD : Typeface.create(tf, Typeface.BOLD);
        normalPaint.setTypeface(bold);
        highlightPaint.setTypeface(bold);
        requestLayout();
        invalidate();
    }

    public void setLineSpacingMultiplier(float multiplier) {
        if (this.lineSpacing == multiplier) return;
        this.lineSpacing = multiplier;
        requestLayout();
        invalidate();
    }

    public void setTextSizeSp(float sizeSp) {
        if (this.textSizeSp == sizeSp) return;
        this.textSizeSp = sizeSp;
        requestLayout();
        invalidate();
    }

    public void setLine(LyricLoader.LyricLine line) {
        this.line = line;
        this.lastHighlight = -1;
        this.positionSetRealtime = SystemClock.uptimeMillis();
        requestLayout();
        invalidate();
    }

    public void setPlaybackSpeed(float speed) {
        if (speed <= 0f) speed = 1f;
        this.playbackSpeed = Math.max(0.25f, Math.min(4f, speed));
    }

    public void setPosition(long positionMs) {
        // 即使位置值相同也要刷新基准时间：短句里两次回调可能读到同一个毫秒值，
        // 不刷新会让外推从旧基准继续算，造成越走越偏。
        this.positionMs = positionMs;
        this.positionSetRealtime = SystemClock.uptimeMillis();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int available = Math.max(1, width - getPaddingLeft() - getPaddingRight());
        float textSize = sp(textSizeSp);
        normalPaint.setTextSize(textSize);
        highlightPaint.setTextSize(textSize);

        buildRows(available);
        Paint.FontMetrics fm = normalPaint.getFontMetrics();
        rowHeight = (fm.descent - fm.ascent) * lineSpacing;
        int height = (int) Math.max(rowHeight, rows.size() * rowHeight);
        setMeasuredDimension(width, height);
    }

    private void buildRows(int availableWidth) {
        rows.clear();
        if (line == null || line.text == null || line.text.isEmpty()) return;
        String text = line.text;
        int start = 0;
        while (start < text.length()) {
            int count = normalPaint.breakText(text, start, text.length(), true,
                    availableWidth, null);
            if (count <= 0) count = 1;
            rows.add(text.substring(start, start + count));
            start += count;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (line == null || line.text == null || line.text.isEmpty() || rows.isEmpty()) return;

        long now = SystemClock.uptimeMillis();
        long elapsed = Math.max(0L, now - positionSetRealtime);
        long effectivePosition = positionMs;
        if (elapsed <= MAX_EXTRAPOLATE_MS) {
            // 播放器位置回调 80ms 一次，这里用系统时间补足两次回调之间的空白，
            // 让逐字扫白保持连续，不会出现“唱完了还没扫到最后一个字”。
            effectivePosition += (long) (elapsed * playbackSpeed);
        }
        long lineEnd = getLineDisplayEnd();
        if (lineEnd > line.time) effectivePosition = Math.min(effectivePosition, lineEnd);

        int highlightCount = calculateHighlightCount(effectivePosition);
        lastHighlight = highlightCount;

        Paint.FontMetrics fm = normalPaint.getFontMetrics();
        float baselineOffset = -fm.ascent;
        float totalHeight = rows.size() * rowHeight;
        float yOffset = (getHeight() - totalHeight) / 2f;

        int global = 0;
        for (int i = 0; i < rows.size(); i++) {
            String row = rows.get(i);
            float width = normalPaint.measureText(row);
            float x = (getWidth() - width) / 2f;
            float y = yOffset + baselineOffset + i * rowHeight;

            canvas.drawText(row, x, y, normalPaint);
            int canHighlight = Math.max(0, Math.min(row.length(), highlightCount - global));
            if (canHighlight > 0) {
                canvas.drawText(row.substring(0, canHighlight), x, y, highlightPaint);
            }
            global += row.length();
        }

        if (isAttachedToWindow() && elapsed <= MAX_EXTRAPOLATE_MS && lastHighlight < line.text.length()) {
            postInvalidateOnAnimation();
        }
    }

    /** 整行真正结束的时间：取行结束时间与最后一个词结束时间的较大值。 */
    private long getLineDisplayEnd() {
        long end = line.endTime > line.time ? line.endTime : 0L;
        if (line.words != null) {
            for (LyricLoader.LyricWord word : line.words) {
                if (word != null && word.end > end) end = word.end;
            }
        }
        return end > line.time ? end : line.time + 4000L;
    }

    /** 根据词时间轴计算当前应高亮的字符数；无词时间轴时按整行时长均速计算。 */
    private int calculateHighlightCount(long positionMs) {
        String text = line.text;
        int total = text.length();
        if (positionMs <= line.time) return 0;

        if (line.words != null && !line.words.isEmpty()) {
            int count = 0;
            for (LyricLoader.LyricWord word : line.words) {
                if (word == null || word.text == null) continue;
                int len = word.text.length();
                if (positionMs >= word.end) {
                    count += len;
                    continue;
                }
                if (positionMs > word.start) {
                    long dur = Math.max(1L, word.end - word.start);
                    float frac = (positionMs - word.start) / (float) dur;
                    // 用向下取整而不是四舍五入，避免短词在结束前提前整词变白
                    count += (int) (len * frac);
                }
                break;
            }
            return Math.max(0, Math.min(total, count));
        }

        long end = line.endTime > line.time ? line.endTime : line.time + 4000L;
        float frac = (positionMs - line.time) / (float) Math.max(1L, end - line.time);
        return Math.max(0, Math.min(total, Math.round(frac * total)));
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}
