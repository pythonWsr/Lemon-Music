/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.donghua;

public final class GenieTransform {

    public static final class StripData {
        public float leftTopX;
        public float rightTopX;
        public float leftTopY;
        public float rightTopY;
        public float leftBottomX;
        public float rightBottomX;
        public float leftBottomY;
        public float rightBottomY;
        public float sourceTop;
        public float sourceBottom;
        public float light;
        public float alpha;
        public float rowWidth;
        public float depth;
        public float perspectiveScale;
        public float verticalBlur;
        public float horizontalBlur;

        private StripData() {
        }
    }

    private static final float PI = (float) Math.PI;

    private final AnimationConfig config;
    private StripData[] strips;
    private float[] rowF;
    private float[] sinPiF;
    private float[] sinTwoPiF;
    private float[] powShrinkF;
    private float[] powSkewF;

    private int stripCount;
    private float rawT;
    private float pY;
    private float pW;
    private float expansionProgress;
    private float openingPositionOffset;
    private float openingWidthScale = 1.0f;
    private float convergenceProgress;
    private boolean opening;
    private boolean performanceDegraded;

    private float frameLeft;
    private float frameTop;
    private float frameWidth;
    private float frameHeight;
    private float frameTargetX;
    private float frameTargetY;
    private float deformedHeight;
    private float shadowOffsetX;
    private float shadowOffsetY;
    private float shadowRadius;
    private float shadowAlpha;
    private float glowAlpha;
    private float glowRadius;
    private float maxVerticalBlur;
    private float maxHorizontalBlur;

    public GenieTransform(AnimationConfig config) {
        if (config == null) throw new IllegalArgumentException("config == null");
        this.config = config;
        ensureCapacity(config.getStripCount());
        computeCloseProgress(0.0f);
    }

    public AnimationConfig getConfig() {
        return config;
    }

    public void setStripCount(int count) {
        if (count < AnimationConfig.MIN_STRIP_COUNT) count = AnimationConfig.MIN_STRIP_COUNT;
        if (count > AnimationConfig.MAX_STRIP_COUNT) count = AnimationConfig.MAX_STRIP_COUNT;
        ensureCapacity(count);
    }

    private void ensureCapacity(int count) {
        if (strips != null && stripCount == count) return;
        stripCount = count;
        strips = new StripData[count];
        rowF = new float[count + 1];
        sinPiF = new float[count + 1];
        sinTwoPiF = new float[count + 1];
        powShrinkF = new float[count + 1];
        powSkewF = new float[count + 1];

        float shrinkExponent = config.getShrinkExponent();
        float skewExponent = config.getSkewExponent();
        int i;
        for (i = 0; i < count; i++) strips[i] = new StripData();
        for (i = 0; i <= count; i++) {
            float f = (float) i / (float) count;
            rowF[i] = f;
            sinPiF[i] = (float) Math.sin(PI * f);
            sinTwoPiF[i] = (float) Math.sin(2.0f * PI * f);
            powShrinkF[i] = pow(f, shrinkExponent);
            powSkewF[i] = pow(f, skewExponent);
        }
    }

    public void computeCloseProgress(float time) {
        opening = false;
        rawT = clamp01(time);
        computeTimeline(rawT);
    }

    public void computeOpenProgress(float time, float originalHeight) {
        opening = true;
        rawT = clamp01(time);
        computeTimeline(1.0f - rawT);
    }

    private void computeTimeline(float closeTime) {
        float smoothTime = smootherstep01(closeTime);
        float remain = 1.0f - smoothTime;

        pW = 1.0f - remain * remain * remain;
        pY = pW;
        expansionProgress = 1.0f - pW;

        float cubicTime = closeTime * closeTime * closeTime;
        convergenceProgress = smootherstep01(cubicTime);
        openingPositionOffset = 0.0f;
        openingWidthScale = 1.0f;
    }

    private float bounce(float value) {
        float x = clamp01(value);
        float remain = 1.0f - x;
        float r = config.getBounceCoefficient();
        return 1.0f - remain * remain * remain * (((1.0f + r) * x) + r);
    }

    public void transform(float originalLeft, float originalTop, float width, float height,
                          float targetX, float targetY) {
        if (width <= 0.0f || height <= 0.0f) {
            clearFrame();
            return;
        }
        if (stripCount != config.getStripCount() && stripCount != config.getDegradedStripCount()) {
            ensureCapacity(config.getStripCount());
        }

        frameLeft = originalLeft;
        frameTop = originalTop;
        frameWidth = width;
        frameHeight = height;
        frameTargetX = targetX;
        frameTargetY = targetY;

        float pW2 = pW * pW;
        float pW3 = pW2 * pW;
        float twistEnvelope = 4.0f * pW * (1.0f - pW);
        float originalRight = originalLeft + width;
        float originalCenterX = originalLeft + width * 0.5f;

        float windowTopY = originalTop;
        if (opening && config.isBounceEnabled()) windowTopY += openingPositionOffset;

        float compress = config.isSquashEnabled() ? config.getCompressRatio() * pW2 : 0.0f;
        deformedHeight = height * (1.0f - compress);

        float fadeAlpha = 1.0f;
        if (config.isFadeEnabled()) {
            fadeAlpha = 1.0f - smoothstep(0.65f, 1.0f, convergenceProgress);
        }

        float targetDeltaY = abs(targetY - originalTop);
        float verticalBlur = 0.0f;
        if (config.isMotionBlurEnabled()) {
            verticalBlur = 1.2f * pow(Math.max(rawT, 0.0001f), 0.2f)
                    * targetDeltaY * config.getMotionBlurVerticalRatio();
        }
        maxVerticalBlur = verticalBlur;
        maxHorizontalBlur = 0.0f;

        int row;
        for (row = 0; row < stripCount; row++) {
            StripData out = strips[row];
            float fTop = rowF[row];
            float fBottom = rowF[row + 1];

            computeEdge(out, true, fTop, row, originalLeft, originalRight, originalCenterX,
                    width, height, targetX, windowTopY, pW2, twistEnvelope);
            computeEdge(out, false, fBottom, row + 1, originalLeft, originalRight, originalCenterX,
                    width, height, targetX, windowTopY, pW2, twistEnvelope);

            float fMid = (fTop + fBottom) * 0.5f;
            float shrinkAtMid = genieShrinkCurve(fMid);
            float rowMorph = clamp01(pW * (1.0f + 0.22f * fMid));
            float funnelWidth = width * (1.0f - config.getMaxShrink() * shrinkAtMid * rowMorph);
            float rowWidth = funnelWidth * (1.0f - convergenceProgress);
            if (opening && config.isBounceEnabled()) rowWidth *= openingWidthScale;
            out.rowWidth = Math.max(0.0f, rowWidth);

            float baseLight = 1.0f - 0.25f * fMid * pW;
            float creaseLight = 1.0f;
            if (config.isCreaseEnabled() && !performanceDegraded) {
                float cp = config.getCreasePosition();
                float highlightBand = smoothstep(cp - 0.03f, cp, fMid)
                        * inverseSmoothstep(cp, cp + 0.03f, fMid);
                float shadowBand = smoothstep(cp, cp + 0.03f, fMid)
                        * inverseSmoothstep(cp + 0.03f, cp + 0.06f, fMid);
                creaseLight += config.getCreaseHighlight() * highlightBand;
                creaseLight -= config.getCreaseShadow() * shadowBand;
            }

            float glowLight = 1.0f;
            if (config.isGlowEnabled()) {
                glowLight += config.getGlowIntensity() * (1.0f - fMid) * pW3;
            }
            out.light = Math.max(0.0f, baseLight * creaseLight * glowLight);

            float edgeAlpha = clamp01(out.rowWidth / 4.0f);
            out.alpha = clamp01(fadeAlpha * edgeAlpha);
            out.sourceTop = height * fTop;
            out.sourceBottom = height * fBottom;

            out.verticalBlur = verticalBlur;
            if (config.isMotionBlurEnabled()) {
                float deltaWidth = abs(width - out.rowWidth);
                out.horizontalBlur = shrinkAtMid * deltaWidth
                        * config.getMotionBlurHorizontalRatio();
                if (out.horizontalBlur > maxHorizontalBlur) maxHorizontalBlur = out.horizontalBlur;
            } else {
                out.horizontalBlur = 0.0f;
            }
        }

        if (config.isShadowEnabled()) {
            shadowOffsetX = 4.0f * (1.0f - pW);
            shadowOffsetY = 8.0f + 6.0f * (1.0f - pW);
            shadowRadius = 12.0f * (1.0f - 0.7f * pW);
            shadowAlpha = config.getShadowMaxAlpha()
                    * (1.0f - 0.35f * pW)
                    * (1.0f - convergenceProgress);
        } else {
            shadowOffsetX = 0.0f;
            shadowOffsetY = 0.0f;
            shadowRadius = 0.0f;
            shadowAlpha = 0.0f;
        }

        if (config.isGlowEnabled()) {
            glowAlpha = clamp01(config.getGlowIntensity() * pW3);
            glowRadius = Math.max(4.0f, width * (1.0f - config.getMaxShrink() * pW) * 0.5f);
        } else {
            glowAlpha = 0.0f;
            glowRadius = 0.0f;
        }
    }

    private void computeEdge(StripData out, boolean topEdge, float f, int cacheIndex,
                             float originalLeft, float originalRight, float originalCenterX,
                             float width, float height, float targetX, float windowTopY,
                             float pW2, float twistEnvelope) {
        float shrinkCurve = genieShrinkCurve(f);
        float rowMorph = clamp01(pW * (1.0f + 0.22f * f));
        float funnelWidth = width * (1.0f - config.getMaxShrink() * shrinkCurve * rowMorph);
        float rowWidth = funnelWidth * (1.0f - convergenceProgress);
        if (opening && config.isBounceEnabled()) rowWidth *= openingWidthScale;

        float targetInfluence = smoothstep(0.04f, 0.96f, f) * rowMorph;
        float centerX = originalCenterX + (targetX - originalCenterX) * targetInfluence;
        centerX += (targetX - centerX) * convergenceProgress;

        if (config.isBendEnabled()) {
            float centerWave = config.getTwistAmplitude() * width
                    * (0.62f * sinPiF[cacheIndex] + 0.92f * sinTwoPiF[cacheIndex])
                    * twistEnvelope;
            float direction = targetX < originalCenterX ? -1.0f : 1.0f;
            centerX += centerWave * direction;
        }

        float preLeft = centerX - rowWidth * 0.5f;
        float preRight = centerX + rowWidth * 0.5f;

        float depth = 1.0f;
        float scale = 1.0f;
        if (config.isPerspectiveEnabled()) {
            depth = 1.0f + config.getMaxDepth() * f * pW;
            scale = config.getFocalLength() / depth;
            if (pW < 0.0001f) scale = 1.0f;
        }
        float finalLeft = targetX + (preLeft - targetX) * scale;
        float finalRight = targetX + (preRight - targetX) * scale;

        float bottomArcOffset = config.getBottomArcRatio() * height * sinPiF[cacheIndex] * pW;

        float funnelY = windowTopY + f * deformedHeight
                - config.getPerspectiveTilt() * height * f * f * pW
                + bottomArcOffset;
        float rowVerticalPull = smootherstep01(f) * rowMorph;
        float totalVerticalPull = rowVerticalPull
                + (1.0f - rowVerticalPull) * convergenceProgress;
        float finalY = funnelY + (frameTargetY - funnelY) * totalVerticalPull;

        if (topEdge) {
            out.leftTopX = finalLeft;
            out.rightTopX = finalRight;
            out.leftTopY = finalY;
            out.rightTopY = finalY;
            out.depth = depth;
            out.perspectiveScale = scale;
        } else {
            out.leftBottomX = finalLeft;
            out.rightBottomX = finalRight;
            out.leftBottomY = finalY;
            out.rightBottomY = finalY;
        }
    }

    private void clearFrame() {
        frameWidth = 0.0f;
        frameHeight = 0.0f;
        deformedHeight = 0.0f;
        shadowAlpha = 0.0f;
        glowAlpha = 0.0f;
        maxVerticalBlur = 0.0f;
        maxHorizontalBlur = 0.0f;
    }

    public static float smoothstep(float edge0, float edge1, float value) {
        if (edge0 == edge1) return value < edge0 ? 0.0f : 1.0f;
        if (value <= edge0) return 0.0f;
        if (value >= edge1) return 1.0f;
        float t = (value - edge0) / (edge1 - edge0);
        return t * t * (3.0f - 2.0f * t);
    }

    private static float inverseSmoothstep(float edge0, float edge1, float value) {
        return 1.0f - smoothstep(edge0, edge1, value);
    }

    private static float smootherstep01(float value) {
        float t = clamp01(value);
        float t2 = t * t;
        float t3 = t2 * t;
        return t3 * (t * (t * 6.0f - 15.0f) + 10.0f);
    }

    private static float genieShrinkCurve(float f) {
        float x = clamp01(f);
        return x * (0.95f + 0.05f * x);
    }

    private static float pow(float value, float exponent) {
        return (float) Math.pow(value, exponent);
    }

    private static float abs(float value) {
        return value < 0.0f ? -value : value;
    }

    private static float clamp01(float value) {
        if (Float.isNaN(value) || value <= 0.0f) return 0.0f;
        if (value >= 1.0f) return 1.0f;
        return value;
    }

    public void setPerformanceDegraded(boolean value) { performanceDegraded = value; }
    public boolean isPerformanceDegraded() { return performanceDegraded; }
    public StripData[] getStrips() { return strips; }
    public int getStripCount() { return stripCount; }
    public float getRawT() { return rawT; }
    public float getPY() { return pY; }
    public float getPW() { return pW; }
    public float getExpansionProgress() { return expansionProgress; }
    public float getConvergenceProgress() { return convergenceProgress; }
    public boolean isOpening() { return opening; }
    public float getFrameLeft() { return frameLeft; }
    public float getFrameTop() { return frameTop; }
    public float getFrameWidth() { return frameWidth; }
    public float getFrameHeight() { return frameHeight; }
    public float getFrameTargetX() { return frameTargetX; }
    public float getFrameTargetY() { return frameTargetY; }
    public float getDeformedHeight() { return deformedHeight; }
    public float getShadowOffsetX() { return shadowOffsetX; }
    public float getShadowOffsetY() { return shadowOffsetY; }
    public float getShadowRadius() { return shadowRadius; }
    public float getShadowAlpha() { return shadowAlpha; }
    public float getGlowAlpha() { return glowAlpha; }
    public float getGlowRadius() { return glowRadius; }
    public float getMaxVerticalBlur() { return maxVerticalBlur; }
    public float getMaxHorizontalBlur() { return maxHorizontalBlur; }
}
