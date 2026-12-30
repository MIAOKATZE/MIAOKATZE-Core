// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.core;

/** Monotonic animation clock and live FX controls. */
public final class UiClock {

    private static final long ORIGIN_MS = nowMs();
    private static boolean shadersEnabled = true;
    private static boolean particlesEnabled = true;
    private static float motionSpeed = 1.0f;
    private static float glowIntensity = 1.0f;

    private UiClock() {}

    public static long nowMs() {
        return System.nanoTime() / 1_000_000L;
    }

    public static float seconds() {
        return Math.max(0f, (nowMs() - ORIGIN_MS) * 0.001f * motionSpeed);
    }

    public static boolean shadersEnabled() {
        return shadersEnabled;
    }

    public static void setShadersEnabled(boolean enabled) {
        shadersEnabled = enabled;
    }

    public static boolean particlesEnabled() {
        return particlesEnabled;
    }

    public static void setParticlesEnabled(boolean enabled) {
        particlesEnabled = enabled;
    }

    public static float motionSpeed() {
        return motionSpeed;
    }

    public static void setMotionSpeed(float speed) {
        motionSpeed = Math.max(0.25f, Math.min(2.5f, speed));
    }

    public static float glowIntensity() {
        return glowIntensity;
    }

    public static void setGlowIntensity(float intensity) {
        glowIntensity = Math.max(0.0f, Math.min(1.8f, intensity));
    }
}
