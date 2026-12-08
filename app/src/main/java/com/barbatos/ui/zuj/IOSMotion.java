/**
 * 窗影归舟来自·默檐 -  2026 默檐 版权所有
 * 2026/8/2 10:48
 *
 * 免责声明:本项目仅供学习、交流与合法用途,开发者本意不在于造成任何不良影响。
 * 使用者应遵守适用法律法规,并自行承担因不当使用所产生的责任。
 */
package com.barbatos.ui.zuj;

public final class IOSMotion {
    private IOSMotion() {}

    public static float clamp01(float value) {
        return value <= 0f ? 0f : (value >= 1f ? 1f : value);
    }

    public static float smootherstep(float progress) {
        float t = clamp01(progress);
        return t * t * t * (t * (t * 6f - 15f) + 10f);
    }

    public static float lerpSmoother(float from, float to, float progress) {
        return from + (to - from) * smootherstep(progress);
    }

    public static float modalOpen(float progress) {
        float t = smootherstep(progress);
        float settle = 1f - t;
        return clamp01(t + settle * t * 0.035f);
    }

    public static float modalOpenProgress(float progress) {
        return modalOpen(progress);
    }

    public static float modalOpenSmootherstep(float progress) {
        return modalOpen(progress);
    }

    public static float modalClose(float progress) {
        return 1f - smootherstep(progress);
    }

    public static float modalCloseProgress(float progress) {
        return modalClose(progress);
    }

    public static float modalCloseSmootherstep(float progress) {
        return modalClose(progress);
    }

    public static float modalScaleOpen(float progress) {
        return 0.94f + 0.06f * modalOpen(progress);
    }

    public static float modalScaleClose(float progress) {
        return 0.94f + 0.06f * modalClose(progress);
    }

    public static float modalScrimOpen(float progress) {
        return smootherstep(progress);
    }

    public static float modalScrimClose(float progress) {
        return 1f - smootherstep(progress);
    }

    public static final class Spring {
        private float value;
        private float velocity;
        private float target;
        private float response = 0.28f;
        private float dampingRatio = 1f;
        private boolean allowBounce;

        public Spring() {}

        public Spring(float initialValue) {
            value = initialValue;
            target = initialValue;
        }

        public Spring configure(float responseSeconds, float dampingRatio,
                                boolean allowBounce) {
            response = Math.max(0.04f, responseSeconds);
            this.dampingRatio = Math.max(0.05f, dampingRatio);
            this.allowBounce = allowBounce;
            return this;
        }

        public void snapTo(float newValue) {
            value = newValue;
            target = newValue;
            velocity = 0f;
        }

        public void setTarget(float newTarget) {
            target = newTarget;
        }

        public void setTarget(float newTarget, float initialVelocity) {
            target = newTarget;
            velocity = initialVelocity;
        }

        public float update(float deltaSeconds) {
            float dt = Math.max(0f, Math.min(deltaSeconds, 0.05f));
            if (dt == 0f) return value;
            float before = value - target;
            float omega = (float) (2.0 * Math.PI / response);
            float acceleration = -omega * omega * before
                    - 2f * dampingRatio * omega * velocity;
            velocity += acceleration * dt;
            value += velocity * dt;
            float after = value - target;
            if (!allowBounce && before != 0f && before * after <= 0f) {
                value = target;
                velocity = 0f;
            }
            if (Math.abs(after) < 0.0005f && Math.abs(velocity) < 0.0005f) {
                value = target;
                velocity = 0f;
            }
            return value;
        }

        public float getValue() { return value; }
        public float getVelocity() { return velocity; }
        public float getTarget() { return target; }
        public boolean isAtRest() { return value == target && velocity == 0f; }
    }

    public static float dampScroll(float proposed, float min, float max,
                                   float viewportSize) {
        if (max < min) max = min;
        float dimension = Math.max(1f, viewportSize);
        if (proposed < min) {
            return min - rubberDistance(min - proposed, dimension);
        }
        if (proposed > max) {
            return max + rubberDistance(proposed - max, dimension);
        }
        return proposed;
    }

    public static float rubberDistance(float distance, float dimension) {
        float d = Math.max(0f, distance);
        return (d * 0.55f * dimension) / (dimension + 0.55f * d);
    }

    public static float decayVelocity(float velocity, float deltaSeconds) {
        return decayVelocity(velocity, deltaSeconds, 0.002f);
    }

    public static float decayVelocity(float velocity, float deltaSeconds,
                                      float retentionPerSecond) {
        float retention = Math.max(0.000001f, Math.min(1f, retentionPerSecond));
        return velocity * (float) Math.pow(retention, Math.max(0f, deltaSeconds));
    }

    public static float settleScroll(float value, float min, float max,
                                     float strength) {
        float target = value < min ? min : (value > max ? max : value);
        float t = clamp01(strength);
        return value + (target - value) * smootherstep(t);
    }
}
