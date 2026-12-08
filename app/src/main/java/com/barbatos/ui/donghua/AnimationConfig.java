/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.donghua;

import android.graphics.Color;

public final class AnimationConfig {

    public static final int MIN_STRIP_COUNT = 8;
    public static final int MAX_STRIP_COUNT = 160;

    private int durationCloseMs = 420;
    private int durationOpenMs = 620;

    private float focalLength = 1.2f;
    private float maxDepth = 0.10f;
    private float maxShrink = 0.79f;
    private float shrinkExponent = 1.15f;
    private float twistAmplitude = 0.008f;
    private float creasePosition = 0.30f;
    private float creaseHighlight = 0.12f;
    private float creaseShadow = 0.18f;
    private float compressRatio = 0.04f;
    private float glowIntensity = 0.08f;
    private float fadeStart = 0.995f;
    private float bounceCoefficient = 1.70158f;
    private float dropExponent = 1.2f;
    private float skewExponent = 1.8f;
    private float perspectiveTilt = 0.015f;
    private float bottomArcRatio = 0.0f;
    private float shadowMaxAlpha = 0.35f;
    private float motionBlurVerticalRatio = 0.30f;
    private float motionBlurHorizontalRatio = 0.15f;

    private int stripCount = 50;
    private int degradedStripCount = 30;
    private int slowFrameThresholdMs = 33;
    private int slowFrameLimit = 3;
    private int frameIntervalMs = 16;
    private int shadowColor = Color.BLACK;

    private float targetX = Float.NaN;
    private float targetY = Float.NaN;

    private boolean bendEnabled = true;
    private boolean perspectiveEnabled = false;
    private boolean fadeEnabled = true;
    private boolean shadowEnabled = true;
    private boolean squashEnabled = true;
    private boolean bounceEnabled = false;
    private boolean antialiasEnabled = true;
    private boolean motionBlurEnabled = false;
    private boolean creaseEnabled = false;
    private boolean glowEnabled = false;
    private boolean autoDegradeEnabled = true;
    private boolean gcBeforeAnimationEnabled = false;

    public AnimationConfig() {
    }

    public static AnimationConfig createDefault() {
        return new AnimationConfig();
    }

    public AnimationConfig copy() {
        AnimationConfig copy = new AnimationConfig();
        copy.durationCloseMs = durationCloseMs;
        copy.durationOpenMs = durationOpenMs;
        copy.focalLength = focalLength;
        copy.maxDepth = maxDepth;
        copy.maxShrink = maxShrink;
        copy.shrinkExponent = shrinkExponent;
        copy.twistAmplitude = twistAmplitude;
        copy.creasePosition = creasePosition;
        copy.creaseHighlight = creaseHighlight;
        copy.creaseShadow = creaseShadow;
        copy.compressRatio = compressRatio;
        copy.glowIntensity = glowIntensity;
        copy.fadeStart = fadeStart;
        copy.bounceCoefficient = bounceCoefficient;
        copy.dropExponent = dropExponent;
        copy.skewExponent = skewExponent;
        copy.perspectiveTilt = perspectiveTilt;
        copy.bottomArcRatio = bottomArcRatio;
        copy.shadowMaxAlpha = shadowMaxAlpha;
        copy.motionBlurVerticalRatio = motionBlurVerticalRatio;
        copy.motionBlurHorizontalRatio = motionBlurHorizontalRatio;
        copy.stripCount = stripCount;
        copy.degradedStripCount = degradedStripCount;
        copy.slowFrameThresholdMs = slowFrameThresholdMs;
        copy.slowFrameLimit = slowFrameLimit;
        copy.frameIntervalMs = frameIntervalMs;
        copy.shadowColor = shadowColor;
        copy.targetX = targetX;
        copy.targetY = targetY;
        copy.bendEnabled = bendEnabled;
        copy.perspectiveEnabled = perspectiveEnabled;
        copy.fadeEnabled = fadeEnabled;
        copy.shadowEnabled = shadowEnabled;
        copy.squashEnabled = squashEnabled;
        copy.bounceEnabled = bounceEnabled;
        copy.antialiasEnabled = antialiasEnabled;
        copy.motionBlurEnabled = motionBlurEnabled;
        copy.creaseEnabled = creaseEnabled;
        copy.glowEnabled = glowEnabled;
        copy.autoDegradeEnabled = autoDegradeEnabled;
        copy.gcBeforeAnimationEnabled = gcBeforeAnimationEnabled;
        return copy;
    }

    private static float clamp(float value, float min, float max) {
        if (Float.isNaN(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    public int getDurationCloseMs() { return durationCloseMs; }
    public AnimationConfig setDurationCloseMs(int value) {
        durationCloseMs = clamp(value, 1, 60000);
        return this;
    }

    public int getDurationOpenMs() { return durationOpenMs; }
    public AnimationConfig setDurationOpenMs(int value) {
        durationOpenMs = clamp(value, 1, 60000);
        return this;
    }

    public float getFocalLength() { return focalLength; }
    public AnimationConfig setFocalLength(float value) {
        focalLength = clamp(value, 0.05f, 8.0f);
        return this;
    }

    public float getMaxDepth() { return maxDepth; }
    public AnimationConfig setMaxDepth(float value) {
        maxDepth = clamp(value, 0.0f, 5.0f);
        return this;
    }

    public float getMaxShrink() { return maxShrink; }
    public AnimationConfig setMaxShrink(float value) {
        maxShrink = clamp(value, 0.0f, 0.999f);
        return this;
    }

    public float getShrinkExponent() { return shrinkExponent; }
    public AnimationConfig setShrinkExponent(float value) {
        shrinkExponent = clamp(value, 0.1f, 12.0f);
        return this;
    }

    public float getTwistAmplitude() { return twistAmplitude; }
    public AnimationConfig setTwistAmplitude(float value) {
        twistAmplitude = clamp(value, 0.0f, 0.5f);
        return this;
    }

    public float getCreasePosition() { return creasePosition; }
    public AnimationConfig setCreasePosition(float value) {
        creasePosition = clamp(value, 0.06f, 0.94f);
        return this;
    }

    public float getCreaseHighlight() { return creaseHighlight; }
    public AnimationConfig setCreaseHighlight(float value) {
        creaseHighlight = clamp(value, 0.0f, 1.0f);
        return this;
    }

    public float getCreaseShadow() { return creaseShadow; }
    public AnimationConfig setCreaseShadow(float value) {
        creaseShadow = clamp(value, 0.0f, 1.0f);
        return this;
    }

    public float getCompressRatio() { return compressRatio; }
    public AnimationConfig setCompressRatio(float value) {
        compressRatio = clamp(value, 0.0f, 0.95f);
        return this;
    }

    public float getGlowIntensity() { return glowIntensity; }
    public AnimationConfig setGlowIntensity(float value) {
        glowIntensity = clamp(value, 0.0f, 2.0f);
        return this;
    }

    public float getFadeStart() { return fadeStart; }
    public AnimationConfig setFadeStart(float value) {
        fadeStart = clamp(value, 0.0f, 0.999f);
        return this;
    }

    public float getBounceCoefficient() { return bounceCoefficient; }
    public AnimationConfig setBounceCoefficient(float value) {
        bounceCoefficient = clamp(value, 0.0f, 8.0f);
        return this;
    }

    public float getDropExponent() { return dropExponent; }
    public AnimationConfig setDropExponent(float value) {
        dropExponent = clamp(value, 0.1f, 8.0f);
        return this;
    }

    public float getSkewExponent() { return skewExponent; }
    public AnimationConfig setSkewExponent(float value) {
        skewExponent = clamp(value, 0.1f, 8.0f);
        return this;
    }

    public float getPerspectiveTilt() { return perspectiveTilt; }
    public AnimationConfig setPerspectiveTilt(float value) {
        perspectiveTilt = clamp(value, 0.0f, 1.0f);
        return this;
    }

    public float getBottomArcRatio() { return bottomArcRatio; }
    public AnimationConfig setBottomArcRatio(float value) {
        bottomArcRatio = clamp(value, 0.0f, 0.5f);
        return this;
    }

    public float getShadowMaxAlpha() { return shadowMaxAlpha; }
    public AnimationConfig setShadowMaxAlpha(float value) {
        shadowMaxAlpha = clamp(value, 0.0f, 1.0f);
        return this;
    }

    public float getMotionBlurVerticalRatio() { return motionBlurVerticalRatio; }
    public AnimationConfig setMotionBlurVerticalRatio(float value) {
        motionBlurVerticalRatio = clamp(value, 0.0f, 2.0f);
        return this;
    }

    public float getMotionBlurHorizontalRatio() { return motionBlurHorizontalRatio; }
    public AnimationConfig setMotionBlurHorizontalRatio(float value) {
        motionBlurHorizontalRatio = clamp(value, 0.0f, 2.0f);
        return this;
    }

    public int getStripCount() { return stripCount; }
    public AnimationConfig setStripCount(int value) {
        stripCount = clamp(value, MIN_STRIP_COUNT, MAX_STRIP_COUNT);
        if (degradedStripCount > stripCount) degradedStripCount = stripCount;
        return this;
    }

    public int getDegradedStripCount() { return degradedStripCount; }
    public AnimationConfig setDegradedStripCount(int value) {
        degradedStripCount = clamp(value, MIN_STRIP_COUNT, stripCount);
        return this;
    }

    public int getSlowFrameThresholdMs() { return slowFrameThresholdMs; }
    public AnimationConfig setSlowFrameThresholdMs(int value) {
        slowFrameThresholdMs = clamp(value, 17, 250);
        return this;
    }

    public int getSlowFrameLimit() { return slowFrameLimit; }
    public AnimationConfig setSlowFrameLimit(int value) {
        slowFrameLimit = clamp(value, 1, 30);
        return this;
    }

    public int getFrameIntervalMs() { return frameIntervalMs; }
    public AnimationConfig setFrameIntervalMs(int value) {
        frameIntervalMs = clamp(value, 8, 100);
        return this;
    }

    public int getShadowColor() { return shadowColor; }
    public AnimationConfig setShadowColor(int value) {
        shadowColor = value;
        return this;
    }

    public float getTargetX() { return targetX; }
    public AnimationConfig setTargetX(float value) {
        targetX = value;
        return this;
    }

    public float getTargetY() { return targetY; }
    public AnimationConfig setTargetY(float value) {
        targetY = value;
        return this;
    }

    public boolean hasExplicitTarget() {
        return !Float.isNaN(targetX) && !Float.isNaN(targetY);
    }

    public boolean isBendEnabled() { return bendEnabled; }
    public AnimationConfig setBendEnabled(boolean value) { bendEnabled = value; return this; }

    public boolean isPerspectiveEnabled() { return perspectiveEnabled; }
    public AnimationConfig setPerspectiveEnabled(boolean value) { perspectiveEnabled = value; return this; }

    public boolean isFadeEnabled() { return fadeEnabled; }
    public AnimationConfig setFadeEnabled(boolean value) { fadeEnabled = value; return this; }

    public boolean isShadowEnabled() { return shadowEnabled; }
    public AnimationConfig setShadowEnabled(boolean value) { shadowEnabled = value; return this; }

    public boolean isSquashEnabled() { return squashEnabled; }
    public AnimationConfig setSquashEnabled(boolean value) { squashEnabled = value; return this; }

    public boolean isBounceEnabled() { return bounceEnabled; }
    public AnimationConfig setBounceEnabled(boolean value) { bounceEnabled = value; return this; }

    public boolean isAntialiasEnabled() { return antialiasEnabled; }
    public AnimationConfig setAntialiasEnabled(boolean value) { antialiasEnabled = value; return this; }

    public boolean isMotionBlurEnabled() { return motionBlurEnabled; }
    public AnimationConfig setMotionBlurEnabled(boolean value) { motionBlurEnabled = value; return this; }

    public boolean isCreaseEnabled() { return creaseEnabled; }
    public AnimationConfig setCreaseEnabled(boolean value) { creaseEnabled = value; return this; }

    public boolean isGlowEnabled() { return glowEnabled; }
    public AnimationConfig setGlowEnabled(boolean value) { glowEnabled = value; return this; }

    public boolean isAutoDegradeEnabled() { return autoDegradeEnabled; }
    public AnimationConfig setAutoDegradeEnabled(boolean value) { autoDegradeEnabled = value; return this; }

    public boolean isGcBeforeAnimationEnabled() { return gcBeforeAnimationEnabled; }
    public AnimationConfig setGcBeforeAnimationEnabled(boolean value) { gcBeforeAnimationEnabled = value; return this; }
}
