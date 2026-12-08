/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PointF;

import java.util.Map;

public final class OverlaySettings {

    public enum AnimationMode {
        GENIE,
        BLUR
    }

    public enum LandingPreset {
        TOP_LEFT,
        TOP_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_RIGHT,
        CENTER,
        BOTTOM_CENTER,
        TOP_CENTER,
        CUSTOM
    }

    private static final String PREFERENCES_NAME = "barbatos_overlay_settings";
    private static final String KEY_ANIMATION_MODE = "animation_mode";
    private static final String KEY_LANDING_PRESET = "landing_preset";
    private static final String KEY_CUSTOM_NORMALIZED_X = "custom_normalized_x";
    private static final String KEY_CUSTOM_NORMALIZED_Y = "custom_normalized_y";
    private static final String KEY_MOD_NORMALIZED_X = "mod_normalized_x";
    private static final String KEY_MOD_NORMALIZED_Y = "mod_normalized_y";
    private static final String KEY_WINDOW_CORNER_RADIUS_DP = "window_corner_radius_dp";
    private static final String KEY_MAIN_WIDTH_DP = "main_width_dp";
    private static final String KEY_MAIN_HEIGHT_DP = "main_height_dp";
    private static final String KEY_MAIN_SCALE = "main_scale";
    private static final String KEY_LEGACY_MIGRATED = "overlay_settings_legacy_migrated";

    private static final AnimationMode DEFAULT_ANIMATION_MODE = AnimationMode.GENIE;
    private static final LandingPreset DEFAULT_LANDING_PRESET = LandingPreset.BOTTOM_RIGHT;
    private static final float DEFAULT_CUSTOM_COORDINATE = 0.5f;
    private static final float DEFAULT_MOD_COORDINATE = 0.5f;
    private static final float DEFAULT_WINDOW_CORNER_RADIUS_DP = 24.0f;
    private static final float MIN_WINDOW_CORNER_RADIUS_DP = 8.0f;
    private static final float MAX_WINDOW_CORNER_RADIUS_DP = 40.0f;
    private static final float DEFAULT_MAIN_WIDTH_DP = 533.0f;
    private static final float DEFAULT_MAIN_HEIGHT_DP = 417.0f;
    private static final float MIN_MAIN_WIDTH_DP = 533.0f;
    private static final float MIN_MAIN_HEIGHT_DP = 417.0f;
    private static final float MAX_MAIN_WIDTH_DP = 1066.0f;
    private static final float MAX_MAIN_HEIGHT_DP = 834.0f;
    private static final float DEFAULT_MAIN_SCALE = 1.18f;
    private static final float MIN_MAIN_SCALE = 1.0f;
    private static final float MAX_MAIN_SCALE = 2.0f;

    private final UnifiedConfigStore preferences;

    public OverlaySettings(Context context) {
        if (context == null) {
            throw new IllegalArgumentException("context == null");
        }
        Context applicationContext = context.getApplicationContext();
        Context safeContext = applicationContext != null ? applicationContext : context;
        preferences = UnifiedConfigStore.get(safeContext);
        migrateLegacyPreferences(safeContext);
    }

    private void migrateLegacyPreferences(Context context) {
        if (preferences.contains(KEY_LEGACY_MIGRATED)) return;

        SharedPreferences legacy = context.getSharedPreferences(PREFERENCES_NAME,
                Context.MODE_PRIVATE);
        Map<String, ?> values = legacy.getAll();
        UnifiedConfigStore.Editor editor = preferences.edit();
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            String key = entry.getKey();
            if (key == null || preferences.contains(key)) continue;
            Object value = entry.getValue();
            if (value instanceof Boolean) {
                editor.putBoolean(key, ((Boolean) value).booleanValue());
            } else if (value instanceof Float) {
                editor.putFloat(key, ((Float) value).floatValue());
            } else if (value instanceof Integer) {
                editor.putInt(key, ((Integer) value).intValue());
            } else if (value instanceof Long) {
                editor.putString(key, String.valueOf(value));
            } else if (value instanceof String) {
                editor.putString(key, (String) value);
            }
        }
        editor.putBoolean(KEY_LEGACY_MIGRATED, true).apply();
    }

    public AnimationMode getAnimationMode() {
        return readEnum(KEY_ANIMATION_MODE, DEFAULT_ANIMATION_MODE, AnimationMode.class);
    }

    public OverlaySettings setAnimationMode(AnimationMode mode) {
        AnimationMode safeMode = mode == null ? DEFAULT_ANIMATION_MODE : mode;
        preferences.edit().putString(KEY_ANIMATION_MODE, safeMode.name()).apply();
        return this;
    }

    public LandingPreset getLandingPreset() {
        return readEnum(KEY_LANDING_PRESET, DEFAULT_LANDING_PRESET, LandingPreset.class);
    }

    public OverlaySettings setLandingPreset(LandingPreset preset) {
        LandingPreset safePreset = preset == null ? DEFAULT_LANDING_PRESET : preset;
        preferences.edit().putString(KEY_LANDING_PRESET, safePreset.name()).apply();
        return this;
    }

    public float getCustomNormalizedX() {
        return clampNormalized(preferences.getFloat(
                KEY_CUSTOM_NORMALIZED_X, DEFAULT_CUSTOM_COORDINATE));
    }

    public float getCustomNormalizedY() {
        return clampNormalized(preferences.getFloat(
                KEY_CUSTOM_NORMALIZED_Y, DEFAULT_CUSTOM_COORDINATE));
    }

    public OverlaySettings setCustomNormalizedX(float normalizedX) {
        preferences.edit()
                .putFloat(KEY_CUSTOM_NORMALIZED_X, clampNormalized(normalizedX))
                .apply();
        return this;
    }

    public OverlaySettings setCustomNormalizedY(float normalizedY) {
        preferences.edit()
                .putFloat(KEY_CUSTOM_NORMALIZED_Y, clampNormalized(normalizedY))
                .apply();
        return this;
    }

    public OverlaySettings setCustomNormalizedPosition(float normalizedX, float normalizedY) {
        preferences.edit()
                .putFloat(KEY_CUSTOM_NORMALIZED_X, clampNormalized(normalizedX))
                .putFloat(KEY_CUSTOM_NORMALIZED_Y, clampNormalized(normalizedY))
                .apply();
        return this;
    }

    public float getModNormalizedX() {
        return clampNormalized(preferences.getFloat(KEY_MOD_NORMALIZED_X, DEFAULT_MOD_COORDINATE));
    }

    public float getModNormalizedY() {
        return clampNormalized(preferences.getFloat(KEY_MOD_NORMALIZED_Y, DEFAULT_MOD_COORDINATE));
    }

    public OverlaySettings setModNormalizedPosition(float normalizedX, float normalizedY) {
        preferences.edit()
                .putFloat(KEY_MOD_NORMALIZED_X, clampNormalized(normalizedX))
                .putFloat(KEY_MOD_NORMALIZED_Y, clampNormalized(normalizedY))
                .apply();
        return this;
    }

    public OverlaySettings setModNormalizedX(float normalizedX) {
        preferences.edit().putFloat(KEY_MOD_NORMALIZED_X, clampNormalized(normalizedX)).apply();
        return this;
    }

    public OverlaySettings setModNormalizedY(float normalizedY) {
        preferences.edit().putFloat(KEY_MOD_NORMALIZED_Y, clampNormalized(normalizedY)).apply();
        return this;
    }

    public float getWindowCornerRadiusDp() {
        return clamp(preferences.getFloat(KEY_WINDOW_CORNER_RADIUS_DP,
                DEFAULT_WINDOW_CORNER_RADIUS_DP), MIN_WINDOW_CORNER_RADIUS_DP,
                MAX_WINDOW_CORNER_RADIUS_DP);
    }

    public OverlaySettings setWindowCornerRadiusDp(float radiusDp) {
        preferences.edit().putFloat(KEY_WINDOW_CORNER_RADIUS_DP,
                clamp(radiusDp, MIN_WINDOW_CORNER_RADIUS_DP,
                        MAX_WINDOW_CORNER_RADIUS_DP)).apply();
        return this;
    }

    public float getMainWidthDp() {
        return clamp(preferences.getFloat(KEY_MAIN_WIDTH_DP, DEFAULT_MAIN_WIDTH_DP),
                MIN_MAIN_WIDTH_DP, MAX_MAIN_WIDTH_DP);
    }

    public float getMainHeightDp() {
        return clamp(preferences.getFloat(KEY_MAIN_HEIGHT_DP, DEFAULT_MAIN_HEIGHT_DP),
                MIN_MAIN_HEIGHT_DP, MAX_MAIN_HEIGHT_DP);
    }

    public OverlaySettings setMainSizeDp(float widthDp, float heightDp) {
        float widthScale = widthDp / DEFAULT_MAIN_WIDTH_DP;
        float heightScale = heightDp / DEFAULT_MAIN_HEIGHT_DP;
        return setMainScale(Math.max(widthScale, heightScale));
    }

    public float getMainScale() {
        return clamp(preferences.getFloat(KEY_MAIN_SCALE, DEFAULT_MAIN_SCALE),
                MIN_MAIN_SCALE, MAX_MAIN_SCALE);
    }

    public OverlaySettings setMainScale(float scale) {
        float safe = clamp(scale, MIN_MAIN_SCALE, MAX_MAIN_SCALE);
        preferences.edit()
                .putFloat(KEY_MAIN_SCALE, safe)
                .putFloat(KEY_MAIN_WIDTH_DP, DEFAULT_MAIN_WIDTH_DP * safe)
                .putFloat(KEY_MAIN_HEIGHT_DP, DEFAULT_MAIN_HEIGHT_DP * safe)
                .apply();
        return this;
    }

    public PointF resolveTargetPoint(int screenWidth, int screenHeight, float safeMargin) {
        float width = Math.max(0, screenWidth);
        float height = Math.max(0, screenHeight);
        float margin = sanitizeNonNegative(safeMargin);
        float horizontalMargin = Math.min(margin, width * 0.5f);
        float verticalMargin = Math.min(margin, height * 0.5f);

        float left = horizontalMargin;
        float right = width - horizontalMargin;
        float top = verticalMargin;
        float bottom = height - verticalMargin;
        float centerX = width * 0.5f;
        float centerY = height * 0.5f;
        float x;
        float y;

        switch (getLandingPreset()) {
            case TOP_LEFT:
                x = left;
                y = top;
                break;
            case TOP_RIGHT:
                x = right;
                y = top;
                break;
            case BOTTOM_LEFT:
                x = left;
                y = bottom;
                break;
            case CENTER:
                x = centerX;
                y = centerY;
                break;
            case BOTTOM_CENTER:
                x = centerX;
                y = bottom;
                break;
            case TOP_CENTER:
                x = centerX;
                y = top;
                break;
            case CUSTOM:
                x = left + (right - left) * getCustomNormalizedX();
                y = top + (bottom - top) * getCustomNormalizedY();
                break;
            case BOTTOM_RIGHT:
            default:
                x = right;
                y = bottom;
                break;
        }

        return new PointF(clamp(x, 0.0f, width), clamp(y, 0.0f, height));
    }

    private <E extends Enum<E>> E readEnum(String key, E fallback, Class<E> enumClass) {
        String stored = preferences.getString(key, fallback.name());
        if (stored == null) return fallback;
        try {
            return Enum.valueOf(enumClass, stored);
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private static float clampNormalized(float value) {
        return clamp(value, 0.0f, 1.0f);
    }

    private static float sanitizeNonNegative(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value) || value < 0.0f) return 0.0f;
        return value;
    }

    private static float clamp(float value, float min, float max) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
