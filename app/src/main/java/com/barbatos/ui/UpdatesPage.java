/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import java.util.ArrayList;
import java.util.List;

public final class UpdatesPage {

    public interface Host {
        void onBackRequested();
    }

    private static final float DESIGN_WIDTH = 533.0f;
    private static final float DESIGN_HEIGHT = 417.0f;
    private static final String PAGE_TITLE = "更新公告";
    private static final String CONTENT_TITLE = "公告内容";
    private static final String DEFAULT_ANNOUNCEMENT = "";
    private static final int INVALID_POINTER_ID = -1;

    private final Paint backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint backPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint headingPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint scrollbarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path backPath = new Path();
    private final RectF pageBounds = new RectF();
    private final RectF backHitBounds = new RectF();
    private final RectF contentClip = new RectF();
    private final RectF cardRect = new RectF();
    private final List<String> bodyLines = new ArrayList<String>();

    private Host host;
    private String announcement = DEFAULT_ANNOUNCEMENT;
    private float density = 1.0f;
    private float uiScale = 1.0f;
    private float touchSlop = 8.0f;
    private float laidOutTextWidth = -1.0f;
    private float laidOutTextSize = -1.0f;
    private float scrollOffset;
    private float contentHeight;
    private float maxScroll;
    private float lineHeight;
    private float cardTop;
    private float cardHeight;

    private int activePointerId = INVALID_POINTER_ID;
    private float downX;
    private float downY;
    private float lastY;
    private boolean tracking;
    private boolean dragging;
    private boolean backPressed;

    public UpdatesPage(Host host) {
        this(null, host);
    }

    public UpdatesPage(Context context, Host host) {
        this.host = host;
        if (context != null) {
            float contextDensity = context.getResources().getDisplayMetrics().density;
            if (contextDensity > 0.0f && !Float.isNaN(contextDensity)
                    && !Float.isInfinite(contextDensity)) {
                density = contextDensity;
            }
            touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        }
        configurePaints();
    }

    public void setHost(Host value) {
        host = value;
    }

    public void setAnnouncement(CharSequence value) {
        String next = value == null ? DEFAULT_ANNOUNCEMENT : value.toString().trim();
        if (next.equals(announcement)) return;
        announcement = next;
        laidOutTextWidth = -1.0f;
        laidOutTextSize = -1.0f;
        resetScroll();
    }

    public String getAnnouncement() {
        return announcement;
    }

    public void reset() {
        cancelTouch();
        resetScroll();
    }

    public void resetScroll() {
        scrollOffset = 0.0f;
    }

    public float scrollBy(float distance) {
        if (Float.isNaN(distance) || Float.isInfinite(distance)) return 0.0f;
        float old = scrollOffset;
        scrollOffset = clamp(scrollOffset + distance, 0.0f, maxScroll);
        return scrollOffset - old;
    }

    public void scrollTo(float offset) {
        if (Float.isNaN(offset) || Float.isInfinite(offset)) offset = 0.0f;
        scrollOffset = clamp(offset, 0.0f, maxScroll);
    }

    public void clampScroll() {
        scrollOffset = clamp(scrollOffset, 0.0f, maxScroll);
    }

    public float getScrollOffset() {
        return scrollOffset;
    }

    public float getMaxScroll() {
        return maxScroll;
    }

    public float getContentHeight() {
        return contentHeight;
    }

    public boolean canScroll() {
        return maxScroll > 0.0f;
    }

    public void draw(Canvas canvas, RectF bounds) {
        if (canvas == null || bounds == null || bounds.width() <= 0.0f
                || bounds.height() <= 0.0f) return;

        pageBounds.set(bounds);
        uiScale = Math.max(0.25f, Math.min(bounds.width() / DESIGN_WIDTH,
                bounds.height() / DESIGN_HEIGHT));
        configurePaints();
        layoutPage();

        canvas.drawRect(pageBounds, backgroundPaint);
        drawHeader(canvas);

        int save = canvas.save();
        canvas.clipRect(contentClip);
        canvas.translate(0.0f, -scrollOffset);
        drawContent(canvas);
        canvas.restoreToCount(save);

        drawScrollbar(canvas);
    }

    public boolean onTouchEvent(MotionEvent event) {
        if (event == null || pageBounds.isEmpty()) return false;
        int action = event.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                if (!pageBounds.contains(event.getX(), event.getY())) return false;
                activePointerId = event.getPointerId(0);
                downX = event.getX();
                downY = event.getY();
                lastY = downY;
                tracking = true;
                dragging = false;
                backPressed = backHitBounds.contains(downX, downY);
                return true;

            case MotionEvent.ACTION_POINTER_DOWN:
                return tracking;

            case MotionEvent.ACTION_MOVE:
                if (!tracking) return false;
                int index = event.findPointerIndex(activePointerId);
                if (index < 0) {
                    cancelTouch();
                    return true;
                }
                float x = event.getX(index);
                float y = event.getY(index);
                float dx = x - downX;
                float dy = y - downY;
                if (!dragging && dx * dx + dy * dy > touchSlop * touchSlop) {
                    dragging = true;
                    backPressed = false;
                }
                if (dragging && contentClip.contains(downX, downY)) {
                    scrollBy(lastY - y);
                }
                lastY = y;
                return true;

            case MotionEvent.ACTION_POINTER_UP:
                if (tracking && event.getPointerId(event.getActionIndex()) == activePointerId) {
                    cancelTouch();
                }
                return true;

            case MotionEvent.ACTION_UP:
                if (!tracking) return false;
                boolean requestBack = backPressed && !dragging
                        && backHitBounds.contains(event.getX(), event.getY());
                cancelTouch();
                if (requestBack) {
                    Host current = host;
                    if (current != null) current.onBackRequested();
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                if (!tracking) return false;
                cancelTouch();
                return true;

            default:
                return tracking;
        }
    }

    public boolean isBackHit(float x, float y) {
        return backHitBounds.contains(x, y);
    }

    private void configurePaints() {
        backgroundPaint.setStyle(Paint.Style.FILL);
        backgroundPaint.setColor(Color.WHITE);

        dividerPaint.setStyle(Paint.Style.FILL);
        dividerPaint.setColor(0xFFE9EAED);

        titlePaint.setStyle(Paint.Style.FILL);
        titlePaint.setColor(0xFF17181A);
        titlePaint.setTextAlign(Paint.Align.CENTER);
        titlePaint.setFakeBoldText(true);
        titlePaint.setTextSize(18.0f * uiScale);

        backPaint.setStyle(Paint.Style.STROKE);
        backPaint.setStrokeCap(Paint.Cap.ROUND);
        backPaint.setStrokeJoin(Paint.Join.ROUND);
        backPaint.setStrokeWidth(Math.max(1.5f, 2.0f * uiScale));
        backPaint.setColor(0xFF3278F6);
        backPaint.setTextAlign(Paint.Align.LEFT);
        backPaint.setFakeBoldText(false);
        backPaint.setTextSize(15.0f * uiScale);

        headingPaint.setStyle(Paint.Style.FILL);
        headingPaint.setColor(0xFF1B1C1E);
        headingPaint.setTextAlign(Paint.Align.LEFT);
        headingPaint.setFakeBoldText(true);
        headingPaint.setTextSize(17.0f * uiScale);

        bodyPaint.setStyle(Paint.Style.FILL);
        bodyPaint.setColor(0xFF55585E);
        bodyPaint.setTextAlign(Paint.Align.LEFT);
        bodyPaint.setFakeBoldText(false);
        bodyPaint.setTextSize(14.5f * uiScale);

        cardPaint.setStyle(Paint.Style.FILL);
        cardPaint.setColor(0xFFF6F7F9);

        scrollbarPaint.setStyle(Paint.Style.FILL);
        scrollbarPaint.setColor(0x553F4248);
    }

    private void layoutPage() {
        float headerHeight = 54.0f * uiScale;
        contentClip.set(pageBounds.left, pageBounds.top + headerHeight,
                pageBounds.right, pageBounds.bottom);
        backHitBounds.set(pageBounds.left + 4.0f * uiScale, pageBounds.top,
                pageBounds.left + 102.0f * uiScale, pageBounds.top + headerHeight);
        touchSlop = Math.max(touchSlop, 6.0f * uiScale);

        float outerPadding = 20.0f * uiScale;
        float cardPadding = 18.0f * uiScale;
        float textWidth = Math.max(1.0f,
                pageBounds.width() - 2.0f * (outerPadding + cardPadding));
        float textSize = bodyPaint.getTextSize();
        if (Math.abs(laidOutTextWidth - textWidth) > 0.5f
                || Math.abs(laidOutTextSize - textSize) > 0.1f) {
            wrapBody(textWidth);
            laidOutTextWidth = textWidth;
            laidOutTextSize = textSize;
        }

        Paint.FontMetrics bodyMetrics = bodyPaint.getFontMetrics();
        lineHeight = Math.max(19.0f * uiScale,
                bodyMetrics.descent - bodyMetrics.ascent + 5.0f * uiScale);
        cardTop = 20.0f * uiScale;
        float headingBlock = 25.0f * uiScale;
        float bodyBlock = Math.max(lineHeight, bodyLines.size() * lineHeight);
        cardHeight = cardPadding + headingBlock + bodyBlock + cardPadding;
        contentHeight = cardTop + cardHeight + 22.0f * uiScale;
        maxScroll = Math.max(0.0f, contentHeight - contentClip.height());
        clampScroll();
    }

    private void drawHeader(Canvas canvas) {
        float headerBottom = contentClip.top;
        float titleBaseline = centeredBaseline(titlePaint, pageBounds.top, headerBottom);
        canvas.drawText(PAGE_TITLE, pageBounds.centerX(), titleBaseline, titlePaint);

        float chevronX = pageBounds.left + 19.0f * uiScale;
        float chevronY = pageBounds.top + (headerBottom - pageBounds.top) * 0.5f;
        float chevronHalfHeight = 6.0f * uiScale;
        float chevronWidth = 4.5f * uiScale;
        backPath.reset();
        backPath.moveTo(chevronX + chevronWidth, chevronY - chevronHalfHeight);
        backPath.lineTo(chevronX, chevronY);
        backPath.lineTo(chevronX + chevronWidth, chevronY + chevronHalfHeight);
        canvas.drawPath(backPath, backPaint);

        Paint.FontMetrics metrics = backPaint.getFontMetrics();
        float backBaseline = chevronY - (metrics.ascent + metrics.descent) * 0.5f;
        Paint.Style oldStyle = backPaint.getStyle();
        backPaint.setStyle(Paint.Style.FILL);
        canvas.drawText("返回", chevronX + 11.0f * uiScale, backBaseline, backPaint);
        backPaint.setStyle(oldStyle);

        canvas.drawRect(pageBounds.left, headerBottom - Math.max(1.0f, uiScale),
                pageBounds.right, headerBottom, dividerPaint);
    }

    private void drawContent(Canvas canvas) {
        float outerPadding = 20.0f * uiScale;
        float cardPadding = 18.0f * uiScale;
        float left = pageBounds.left + outerPadding;
        float top = contentClip.top + cardTop;
        float right = pageBounds.right - outerPadding;
        cardRect.set(left, top, right, top + cardHeight);
        float radius = 12.0f * uiScale;
        canvas.drawRoundRect(cardRect, radius, radius, cardPaint);

        float textX = left + cardPadding;
        Paint.FontMetrics headingMetrics = headingPaint.getFontMetrics();
        float headingBaseline = top + cardPadding - headingMetrics.ascent;
        canvas.drawText(CONTENT_TITLE, textX, headingBaseline, headingPaint);

        Paint.FontMetrics bodyMetrics = bodyPaint.getFontMetrics();
        float baseline = top + cardPadding + 25.0f * uiScale - bodyMetrics.ascent;
        int i;
        for (i = 0; i < bodyLines.size(); i++) {
            canvas.drawText(bodyLines.get(i), textX, baseline + i * lineHeight, bodyPaint);
        }
    }

    private void drawScrollbar(Canvas canvas) {
        if (maxScroll <= 0.0f || contentHeight <= 0.0f) return;
        float trackHeight = contentClip.height() - 12.0f * uiScale;
        if (trackHeight <= 0.0f) return;
        float thumbHeight = Math.max(22.0f * uiScale,
                trackHeight * contentClip.height() / contentHeight);
        thumbHeight = Math.min(trackHeight, thumbHeight);
        float travel = trackHeight - thumbHeight;
        float top = contentClip.top + 6.0f * uiScale
                + (maxScroll == 0.0f ? 0.0f : travel * scrollOffset / maxScroll);
        float right = pageBounds.right - 4.0f * uiScale;
        float width = Math.max(2.0f, 2.5f * uiScale);
        RectF thumb = new RectF(right - width, top, right, top + thumbHeight);
        canvas.drawRoundRect(thumb, width, width, scrollbarPaint);
    }

    private void wrapBody(float width) {
        bodyLines.clear();
        int length = announcement.length();
        if (length == 0) {
            bodyLines.add("");
            return;
        }

        int paragraphStart = 0;
        while (paragraphStart <= length) {
            int newline = announcement.indexOf('\n', paragraphStart);
            int paragraphEnd = newline >= 0 ? newline : length;
            if (paragraphStart == paragraphEnd) {
                bodyLines.add("");
            } else {
                int start = paragraphStart;
                while (start < paragraphEnd) {
                    String remaining = announcement.substring(start, paragraphEnd);
                    int count = bodyPaint.breakText(remaining, true, width, null);
                    if (count <= 0) count = 1;
                    int end = Math.min(paragraphEnd, start + count);
                    if (end < paragraphEnd && end > start
                            && Character.isHighSurrogate(announcement.charAt(end - 1))) {
                        end--;
                    }
                    if (end <= start) end = Math.min(paragraphEnd, start + count);
                    bodyLines.add(announcement.substring(start, end));
                    start = end;
                }
            }
            if (newline < 0) break;
            paragraphStart = newline + 1;
        }
    }

    private void cancelTouch() {
        activePointerId = INVALID_POINTER_ID;
        tracking = false;
        dragging = false;
        backPressed = false;
    }

    private static float centeredBaseline(Paint paint, float top, float bottom) {
        Paint.FontMetrics metrics = paint.getFontMetrics();
        return (top + bottom) * 0.5f - (metrics.ascent + metrics.descent) * 0.5f;
    }

    private static float clamp(float value, float min, float max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
