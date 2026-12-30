// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.tooltip;

/** Monotonic presentation time in the local process; never use it as a machine tick or network timestamp. */
public final class TooltipAnimationClock {

    private TooltipAnimationClock() {}

    public static long nowNanos() {
        return System.nanoTime();
    }

    public static float phase(long nowNanos, int periodMillis) {
        if (periodMillis <= 0) throw new IllegalArgumentException("periodMillis");
        long period = periodMillis * 1_000_000L;
        return (float) (Math.floorMod(nowNanos, period) / (double) period);
    }
}
