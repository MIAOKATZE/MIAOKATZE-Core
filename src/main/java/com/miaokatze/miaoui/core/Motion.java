// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.core;

/** Easing functions, color interpolation and smooth animated scalar values. */
public final class Motion {

    private Motion() {}

    public static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static float easeOutCubic(float t) {
        float u = 1f - clamp01(t);
        return 1f - u * u * u;
    }

    public static float easeInOutCubic(float t) {
        float x = clamp01(t);
        return x < 0.5f ? 4f * x * x * x : 1f - (float) Math.pow(-2f * x + 2f, 3) / 2f;
    }

    public static float easeOutBack(float t) {
        float x = clamp01(t) - 1f;
        float c1 = 1.45f;
        float c3 = c1 + 1f;
        return 1f + c3 * x * x * x + c1 * x * x;
    }

    public static int withAlpha(int argb, float alphaFactor) {
        int a = (argb >>> 24) & 0xFF;
        int na = Math.max(0, Math.min(255, Math.round(a * clamp01(alphaFactor))));
        return (na << 24) | (argb & 0x00FFFFFF);
    }

    public static int lerpColor(int c1, int c2, float t) {
        float k = clamp01(t);
        int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >>> 16) & 0xFF, g1 = (c1 >>> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >>> 24) & 0xFF, r2 = (c2 >>> 16) & 0xFF, g2 = (c2 >>> 8) & 0xFF, b2 = c2 & 0xFF;
        int a = Math.round(a1 + (a2 - a1) * k);
        int r = Math.round(r1 + (r2 - r1) * k);
        int g = Math.round(g1 + (g2 - g1) * k);
        int b = Math.round(b1 + (b2 - b1) * k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Time-driven smooth scalar that works in live 30/60 FPS windows and deterministic Agent wait() steps. */
    public static final class AnimatedFloat {

        private float value;
        private float target;
        private long lastMs;
        private final float halfLifeMs;

        public AnimatedFloat(float initial, float halfLifeMs) {
            this.value = initial;
            this.target = initial;
            this.halfLifeMs = Math.max(12f, halfLifeMs);
            this.lastMs = UiClock.nowMs();
        }

        public void setTarget(float nextTarget) {
            this.target = nextTarget;
        }

        public void snap(float v) {
            this.value = v;
            this.target = v;
            this.lastMs = UiClock.nowMs();
        }

        public float target() {
            return target;
        }

        public float sample() {
            long now = UiClock.nowMs();
            long dt = Math.max(0L, Math.min(600L, now - lastMs));
            lastMs = now;
            if (dt > 0L && Math.abs(target - value) > 0.0005f) {
                float effectiveHalf = halfLifeMs / Math.max(0.25f, UiClock.motionSpeed());
                float factor = 1f - (float) Math.pow(0.5, dt / effectiveHalf);
                value += (target - value) * factor;
                if (Math.abs(target - value) < 0.0015f) value = target;
            }
            return value;
        }
    }
}
