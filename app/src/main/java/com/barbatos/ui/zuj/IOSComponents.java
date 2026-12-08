/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.zuj;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.TextPaint;

public final class IOSComponents {
    private final IOSTheme theme;
    private final IOSHitRegistry hits;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final Paint.FontMetrics fontMetrics = new Paint.FontMetrics();
    private final char[] valueChars = new char[24];

    public IOSComponents(IOSTheme theme, IOSHitRegistry hits) {
        if (theme == null) throw new IllegalArgumentException("theme == null");
        this.theme = theme;
        this.hits = hits;
        paint.setStyle(Paint.Style.FILL);
    }

    public IOSTheme getTheme() { return theme; }
    public IOSHitRegistry getHitRegistry() { return hits; }
    public Paint getPaint() { return paint; }
    public TextPaint getTextPaint() { return text; }

    public void card(Canvas canvas, float x, float y, float width, float height) {
        continuousListBackground(canvas, x, y, width, height, theme.radiusCard, true);
    }

    public void card(Canvas canvas, float x, float y, float width, float height,
                     float radius, int color, boolean shadow) {
        drawPanelBase(canvas, x, y, width, height, radius, color, shadow);
        if (theme.hasGlassMaterial()) materialOverlay(canvas, x, y, width, height, radius, 1f);
    }

    public void continuousListBackground(Canvas canvas, float x, float y,
                                         float width, float height) {
        continuousListBackground(canvas, x, y, width, height, theme.radiusCard, true);
    }

    public void continuousListBackground(Canvas canvas, float x, float y,
                                         float width, float height, float radius,
                                         boolean shadow) {
        drawPanelBase(canvas, x, y, width, height, radius,
                theme.getContinuousPanelColor(), shadow);
        materialOverlay(canvas, x, y, width, height, radius, 1f);
    }

    public void listRow(Canvas canvas, float x, float y, float width, float height,
                        boolean first, boolean last, boolean pressed) {
        float radius = theme.radiusCard;
        int save = beginPressed(canvas, x, y, width, height, pressed);
        if (theme.hasGlassMaterial()) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(theme.getControlMaterialColor());
            rect.set(x, y, x + width, y + height);
            canvas.drawRoundRect(rect, first || last ? radius : 0f,
                    first || last ? radius : 0f, paint);
            materialOverlay(canvas, x, y, width, height,
                    first || last ? radius : theme.radiusButton, 0.52f);
        }
        if (!last) rowSeparator(canvas, x, y + height, width);
        if (pressed) drawPressedGlow(canvas, x, y, width, height, theme.radiusButton);
        endPressed(canvas, save);
    }

    public void listRow(Canvas canvas, float x, float y, float width, float height,
                        boolean last, boolean pressed) {
        listRow(canvas, x, y, width, height, false, last, pressed);
    }

    public void modalPanel(Canvas canvas, float x, float y, float width, float height) {
        modalPanel(canvas, x, y, width, height, 1f);
    }

    public void modalPanel(Canvas canvas, float x, float y, float width, float height,
                           float visibility) {
        float t = IOSMotion.clamp01(visibility);
        if (t <= 0f) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(withAlpha(theme.modalScrimColor,
                Math.round(((theme.modalScrimColor >>> 24) & 255) * t)));
        canvas.drawRect(0f, 0f, canvas.getWidth(), canvas.getHeight(), paint);
        int save = canvas.save();
        float scale = 0.94f + 0.06f * t;
        canvas.scale(scale, scale, x + width * 0.5f, y + height * 0.5f);
        drawPanelBase(canvas, x, y, width, height, theme.radiusModal,
                withAlpha(theme.getModalPanelColor(),
                        Math.round(((theme.getModalPanelColor() >>> 24) & 255) * t)), true);
        materialOverlay(canvas, x, y, width, height, theme.radiusModal, t);
        canvas.restoreToCount(save);
    }

    public void materialOverlay(Canvas canvas, float x, float y, float width,
                                float height, float radius) {
        materialOverlay(canvas, x, y, width, height, radius, 1f);
    }

    public void materialOverlay(Canvas canvas, float x, float y, float width,
                                float height, float radius, float intensity) {
        float amount = IOSMotion.clamp01(intensity);
        if (amount <= 0f) return;
        if (theme.hasGlassMaterial()) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(withAlpha(theme.getControlMaterialColor(),
                    Math.round(((theme.getControlMaterialColor() >>> 24) & 255) * amount * 0.34f)));
            rect.set(x, y, x + width, y + height);
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(theme.materialEdgeWidth);
        paint.setColor(withAlpha(theme.materialEdgeColor,
                Math.round(((theme.materialEdgeColor >>> 24) & 255) * amount)));
        float half = theme.materialEdgeWidth * 0.5f;
        rect.set(x + half, y + half, x + width - half, y + height - half);
        canvas.drawRoundRect(rect, Math.max(0f, radius - half),
                Math.max(0f, radius - half), paint);
        paint.setColor(withAlpha(theme.materialHighlightColor, Math.round(112f * amount)));
        canvas.drawLine(x + radius, y + half, x + width - radius, y + half, paint);
        paint.setColor(withAlpha(IOSTheme.COLOR_MATERIAL_SHADE, Math.round(18f * amount)));
        canvas.drawLine(x + radius, y + height - half,
                x + width - radius, y + height - half, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    public void section(Canvas canvas, String title, float x, float y,
                        float width, int iconColor) {
        float icon = theme.dp(28f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(iconColor);
        rect.set(x, y, x + icon, y + icon);
        canvas.drawRoundRect(rect, theme.radiusSectionIcon, theme.radiusSectionIcon, paint);
        materialOverlay(canvas, x, y, icon, icon, theme.radiusSectionIcon, 0.55f);
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(x + icon * 0.5f, y + icon * 0.5f, theme.dp(3.5f), paint);
        setText(IOSTheme.COLOR_LABEL, theme.textTitle, true, Paint.Align.LEFT);
        drawVerticallyCentered(canvas, title, x + icon + theme.dp(11f), y, y + icon);
    }

    public void separator(Canvas canvas, float x, float y, float width) {
        rowSeparator(canvas, x, y, width);
    }

    public void toggle(Canvas canvas, String id, String label, boolean checked,
                       float x, float y, float width, float height,
                       float animation, boolean pressed) {
        int save = beginPressed(canvas, x, y, width, height, pressed);
        drawRowMaterial(canvas, x, y, width, height, theme.radiusButton);
        float trackW = theme.dp(38f);
        float trackH = theme.dp(18f);
        float trackX = x + width - trackW - theme.dp(2f);
        float trackY = y + (height - trackH) * 0.5f;
        float t = IOSMotion.smootherstep(animation);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(blend(IOSTheme.COLOR_CONTROL_OFF, theme.getAccentColor(), t));
        rect.set(trackX, trackY, trackX + trackW, trackY + trackH);
        canvas.drawRoundRect(rect, trackH * 0.5f, trackH * 0.5f, paint);
        float knobR = trackH * 0.5f - theme.dp(2f);
        float knobX = trackX + trackH * 0.5f + (trackW - trackH) * t;
        float knobY = trackY + trackH * 0.5f;
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(knobX, knobY, knobR, paint);
        setText(IOSTheme.COLOR_LABEL, theme.textBody, false, Paint.Align.LEFT);
        drawVerticallyCentered(canvas, label, x, y, y + height);
        rowSeparator(canvas, x, y + height, width);
        if (pressed) drawPressedGlow(canvas, x, y, width, height, theme.radiusButton);
        endPressed(canvas, save);
        if (hits != null && id != null) hits.registerToggle(id, x, y, x + width, y + height);
    }

    public void toggle(Canvas canvas, String id, String label, boolean checked,
                       float x, float y, float width, float height, boolean pressed) {
        toggle(canvas, id, label, checked, x, y, width, height,
                checked ? 1f : 0f, pressed);
    }

    public void slider(Canvas canvas, String id, String label, float value,
                       float min, float max, float x, float y, float width,
                       float height, boolean pressed) {
        int save = beginPressed(canvas, x, y, width, height, pressed);
        drawRowMaterial(canvas, x, y, width, height, theme.radiusButton);
        float normalized = max > min ? (value - min) / (max - min) : 0f;
        normalized = IOSMotion.clamp01(normalized);
        float labelH = theme.dp(22f);
        float trackH = theme.dp(6f);
        float horizontalInset = theme.dp(2f);
        float trackLeft = x + horizontalInset;
        float trackRight = x + width - horizontalInset;
        float trackY = y + labelH + (height - labelH) * 0.5f;
        setText(IOSTheme.COLOR_LABEL, theme.textBody, false, Paint.Align.LEFT);
        canvas.drawText(label, x, y - text.ascent(), text);
        setText(IOSTheme.COLOR_SECONDARY_LABEL, theme.textFootnote, false, Paint.Align.RIGHT);
        int valueLength = formatValue(valueChars, value);
        canvas.drawText(valueChars, 0, valueLength, x + width, y - text.ascent(), text);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(IOSTheme.COLOR_CONTROL_OFF);
        rect.set(trackLeft, trackY - trackH * 0.5f, trackRight, trackY + trackH * 0.5f);
        canvas.drawRoundRect(rect, trackH * 0.5f, trackH * 0.5f, paint);
        float knobX = trackLeft + (trackRight - trackLeft) * normalized;
        paint.setColor(theme.getAccentColor());
        rect.right = knobX;
        if (rect.right > rect.left) canvas.drawRoundRect(rect, trackH * 0.5f,
                trackH * 0.5f, paint);
        float thumbHalfW = theme.dp(5f);
        float thumbHalfH = theme.dp(9f);
        paint.setColor(0xFFFFFFFF);
        rect.set(knobX - thumbHalfW, trackY - thumbHalfH,
                knobX + thumbHalfW, trackY + thumbHalfH);
        canvas.drawRoundRect(rect, thumbHalfW, thumbHalfW, paint);
        rowSeparator(canvas, x, y + height, width);
        if (pressed) drawPressedGlow(canvas, x, y, width, height, theme.radiusButton);
        endPressed(canvas, save);
        if (hits != null && id != null) hits.registerSlider(id, x, y, x + width, y + height);
    }

    public void radio(Canvas canvas, String id, int value, String label,
                      boolean selected, float x, float y, float width,
                      float height, boolean pressed) {
        int save = beginPressed(canvas, x, y, width, height, pressed);
        drawRowMaterial(canvas, x, y, width, height, theme.radiusButton);
        float radius = theme.dp(10f);
        float cx = x + radius + theme.dp(2f);
        float cy = y + height * 0.5f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(selected ? theme.getAccentColor() : theme.getControlMaterialColor());
        canvas.drawCircle(cx, cy, radius, paint);
        drawCircleEdge(canvas, cx, cy, radius);
        if (selected) {
            paint.setColor(0xFFFFFFFF);
            canvas.drawCircle(cx, cy, theme.dp(4f), paint);
        }
        setText(IOSTheme.COLOR_LABEL, theme.textBody, false, Paint.Align.LEFT);
        drawVerticallyCentered(canvas, label, x + radius * 2f + theme.dp(11f), y, y + height);
        rowSeparator(canvas, x, y + height, width);
        if (pressed) drawPressedGlow(canvas, x, y, width, height, theme.radiusButton);
        endPressed(canvas, save);
        if (hits != null && id != null) hits.registerRadio(id, value, x, y, x + width, y + height);
    }

    public void chevron(Canvas canvas, float centerX, float centerY, float size, int color) {
        float halfW = size * 0.28f;
        float halfH = size * 0.5f;
        path.rewind();
        path.moveTo(centerX - halfW, centerY - halfH);
        path.lineTo(centerX + halfW, centerY);
        path.lineTo(centerX - halfW, centerY + halfH);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(Math.max(theme.dp(1.8f), 1f));
        paint.setColor(color);
        canvas.drawPath(path, paint);
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStrokeJoin(Paint.Join.MITER);
        paint.setStyle(Paint.Style.FILL);
    }

    public void navigationRow(Canvas canvas, String id, int destination,
                              String label, float x, float y, float width,
                              float height, boolean pressed) {
        int save = beginPressed(canvas, x, y, width, height, pressed);
        drawRowMaterial(canvas, x, y, width, height, theme.radiusButton);
        setText(IOSTheme.COLOR_LABEL, theme.textBody, false, Paint.Align.LEFT);
        drawVerticallyCentered(canvas, label, x + theme.dp(16f), y, y + height);
        chevron(canvas, x + width - theme.dp(16f), y + height * 0.5f,
                theme.dp(11f), IOSTheme.COLOR_TERTIARY_LABEL);
        rowSeparator(canvas, x + theme.continuousRowInset, y + height,
                width - theme.continuousRowInset);
        if (pressed) drawPressedGlow(canvas, x, y, width, height, theme.radiusButton);
        endPressed(canvas, save);
        if (hits != null && id != null) {
            hits.registerNavigation(id, destination, x, y, x + width, y + height);
        }
    }

    public void button(Canvas canvas, String id, String label, float x, float y,
                       float width, float height, boolean filled, boolean pressed) {
        int save = beginPressed(canvas, x, y, width, height, pressed);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(filled ? theme.getAccentColor() : theme.getControlMaterialColor());
        rect.set(x, y, x + width, y + height);
        canvas.drawRoundRect(rect, theme.radiusButton, theme.radiusButton, paint);
        materialOverlay(canvas, x, y, width, height, theme.radiusButton, 0.9f);
        setText(filled ? 0xFFFFFFFF : theme.getAccentColor(), theme.textHeadline,
                true, Paint.Align.CENTER);
        drawVerticallyCentered(canvas, label, x + width * 0.5f, y, y + height);
        if (pressed) drawPressedGlow(canvas, x, y, width, height, theme.radiusButton);
        endPressed(canvas, save);
        if (hits != null && id != null) hits.registerAction(id, x, y, x + width, y + height);
    }

    private void drawPanelBase(Canvas canvas, float x, float y, float width,
                               float height, float radius, int color, boolean shadow) {
        paint.setStyle(Paint.Style.FILL);
        if (shadow) {
            paint.setColor(theme.getShadowColor());
            rect.set(x, y + theme.dp(2f), x + width, y + height + theme.dp(2f));
            canvas.drawRoundRect(rect, radius, radius, paint);
        }
        paint.setColor(color);
        rect.set(x, y, x + width, y + height);
        canvas.drawRoundRect(rect, radius, radius, paint);
    }

    private void drawRowMaterial(Canvas canvas, float x, float y, float width,
                                 float height, float radius) {
        if (!theme.hasGlassMaterial()) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.getControlMaterialColor());
        float top = y + theme.dp(2f);
        float bottom = y + height - theme.dp(2f);
        rect.set(x, top, x + width, bottom);
        canvas.drawRoundRect(rect, radius, radius, paint);
        materialOverlay(canvas, x, top, width, bottom - top, radius, 0.62f);
    }

    private void rowSeparator(Canvas canvas, float x, float y, float width) {
        if (width <= 0f) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, theme.density));
        paint.setColor(IOSTheme.COLOR_SEPARATOR);
        canvas.drawLine(x, y, x + width, y, paint);
        if (theme.hasGlassMaterial()) {
            paint.setColor(0x42FFFFFF);
            canvas.drawLine(x, y + Math.max(1f, theme.density), x + width,
                    y + Math.max(1f, theme.density), paint);
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private int beginPressed(Canvas canvas, float x, float y, float width,
                             float height, boolean pressed) {
        if (!pressed) return -1;
        int save = canvas.save();
        canvas.scale(IOSTheme.PRESSED_SCALE, IOSTheme.PRESSED_SCALE,
                x + width * 0.5f, y + height * 0.5f);
        return save;
    }

    private void endPressed(Canvas canvas, int save) {
        if (save >= 0) canvas.restoreToCount(save);
    }

    private void drawPressedGlow(Canvas canvas, float x, float y, float width,
                                 float height, float radius) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.hasGlassMaterial() ? 0x24FFFFFF : IOSTheme.COLOR_PRESSED_OVERLAY);
        rect.set(x, y, x + width, y + height);
        canvas.drawRoundRect(rect, radius, radius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(theme.materialEdgeWidth * 1.5f);
        paint.setColor(withAlpha(theme.getAccentColor(), 74));
        float half = theme.materialEdgeWidth;
        rect.inset(half, half);
        canvas.drawRoundRect(rect, Math.max(0f, radius - half),
                Math.max(0f, radius - half), paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawCircleEdge(Canvas canvas, float cx, float cy, float radius) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(theme.materialEdgeWidth);
        paint.setColor(theme.materialEdgeColor);
        canvas.drawCircle(cx, cy, Math.max(0f, radius - theme.materialEdgeWidth * 0.5f), paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void setText(int color, float size, boolean bold, Paint.Align align) {
        text.setColor(color);
        text.setTextSize(size);
        text.setFakeBoldText(bold);
        text.setTextAlign(align);
    }

    private void drawVerticallyCentered(Canvas canvas, String value, float x,
                                        float top, float bottom) {
        text.getFontMetrics(fontMetrics);
        float baseline = (top + bottom - fontMetrics.ascent - fontMetrics.descent) * 0.5f;
        canvas.drawText(value, x, baseline, text);
    }

    private static int withAlpha(int color, int alpha) {
        int a = alpha < 0 ? 0 : (alpha > 255 ? 255 : alpha);
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private static int blend(int from, int to, float t) {
        float f = IOSMotion.clamp01(t);
        int fromA = (from >>> 24) & 255;
        int fromR = (from >>> 16) & 255;
        int fromG = (from >>> 8) & 255;
        int fromB = from & 255;
        int a = (int) (fromA + (((to >>> 24) & 255) - fromA) * f);
        int r = (int) (fromR + (((to >>> 16) & 255) - fromR) * f);
        int g = (int) (fromG + (((to >>> 8) & 255) - fromG) * f);
        int b = (int) (fromB + ((to & 255) - fromB) * f);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int formatValue(char[] out, float value) {
        int scaled = Math.round(value * 10f);
        int whole = scaled / 10;
        int decimal = Math.abs(scaled % 10);
        int position = 0;
        int absoluteWhole = Math.abs(whole);
        int digits = absoluteWhole == 0 ? 1 : 0;
        for (int number = absoluteWhole; number > 0; number /= 10) digits++;
        if (scaled < 0) out[position++] = '-';
        int end = position + digits;
        int index = end - 1;
        if (absoluteWhole == 0) {
            out[index] = '0';
        } else {
            while (absoluteWhole > 0) {
                out[index--] = (char) ('0' + absoluteWhole % 10);
                absoluteWhole /= 10;
            }
        }
        position = end;
        if (decimal != 0) {
            out[position++] = '.';
            out[position++] = (char) ('0' + decimal);
        }
        return position;
    }
}
