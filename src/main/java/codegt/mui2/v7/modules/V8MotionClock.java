// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import com.miaokatze.miaoui.core.UiClock;

/**
 * Shared deterministic animation clock and easing utilities for all V8 five-skin UI components.
 *
 * <p>
 * All V8 animations route through {@link UiClock#nowMs()} and {@link UiClock#motionSpeed()} so
 * players can tune motion speed globally and workbench replays can optionally pin exact timestamps
 * to capture deterministic transition frames (e.g. mid-flip split-flap, Nixie cross-fade, ear twitch).
 */
public final class V8MotionClock {

    private static final long ORIGIN_MS = UiClock.nowMs();
    private static volatile Long pinnedNowMs;

    private V8MotionClock() {}

    /** Returns monotonic milliseconds respecting optional deterministic replay pinning. */
    public static long nowMs() {
        Long pinned = pinnedNowMs;
        if (pinned != null) {
            return pinned.longValue();
        }
        return UiClock.nowMs();
    }

    /** Returns scaled elapsed seconds for shader uniforms and smooth periodic oscillations. */
    public static float seconds() {
        Long pinned = pinnedNowMs;
        if (pinned != null) {
            return Math.max(0f, pinned.longValue() * 0.001f * UiClock.motionSpeed());
        }
        return Math.max(0f, (UiClock.nowMs() - ORIGIN_MS) * 0.001f * UiClock.motionSpeed());
    }

    /** Returns scaled elapsed milliseconds since {@code startMs}, respecting {@link UiClock#motionSpeed()}. */
    public static float elapsedScaledMs(long startMs) {
        long delta = nowMs() - startMs;
        if (delta <= 0L) return 0f;
        return delta * UiClock.motionSpeed();
    }

    /** Pins wall time for deterministic workbench frame captures. Pass {@code null} to resume live clock. */
    public static void setPinnedTimeMs(Long timeMs) {
        pinnedNowMs = timeMs;
    }

    /** Clears any pinned timestamp so live {@link UiClock} drives all animations. */
    public static void clearPinnedTime() {
        pinnedNowMs = null;
    }

    public static boolean isPinned() {
        return pinnedNowMs != null;
    }

    /** Smooth sinusoidal breathing value in {@code [minVal, maxVal]}. */
    public static float breath(long periodMs, float minVal, float maxVal, long phaseOffsetMs) {
        if (periodMs <= 0L) return maxVal;
        double phase = ((nowMs() * (double) UiClock.motionSpeed() + phaseOffsetMs) % periodMs) / (double) periodMs;
        if (phase < 0.0) phase += 1.0;
        float wave = 0.5f + 0.5f * (float) Math.sin(phase * Math.PI * 2.0);
        return minVal + (maxVal - minVal) * wave;
    }

    public static float clamp01(float t) {
        return t <= 0f ? 0f : (t >= 1f ? 1f : t);
    }

    public static float easeOutCubic(float t) {
        float c = 1f - clamp01(t);
        return 1f - c * c * c;
    }

    public static float easeInCubic(float t) {
        float c = clamp01(t);
        return c * c * c;
    }

    public static float easeInOutSine(float t) {
        float c = clamp01(t);
        return 0.5f * (1f - (float) Math.cos(Math.PI * c));
    }

    /** Linearly interpolates two ARGB colors channel-by-channel (including alpha). */
    public static int mixArgb(int a, int b, float amount) {
        float t = clamp01(amount);
        int aa = (a >>> 24) & 0xFF, ba = (b >>> 24) & 0xFF;
        int ar = (a >>> 16) & 0xFF, br = (b >>> 16) & 0xFF;
        int ag = (a >>> 8) & 0xFF, bg = (b >>> 8) & 0xFF;
        int ab = a & 0xFF, bb = b & 0xFF;
        int ra = Math.round(aa + (ba - aa) * t);
        int rr = Math.round(ar + (br - ar) * t);
        int rg = Math.round(ag + (bg - ag) * t);
        int rb = Math.round(ab + (bb - ab) * t);
        return (ra << 24) | (rr << 16) | (rg << 8) | rb;
    }
}
