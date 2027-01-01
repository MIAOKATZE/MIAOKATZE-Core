// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.holo;

import java.nio.FloatBuffer;

import com.miaokatze.miaokatzecore.holo.HoloPanel;

/** A 12 pixel baseline spacing corresponds to 0.3 blocks. The bottom row is centered on the anchor. */
final class HoloLayout {

    static final double SCALE = HoloPanel.ACTION_SCALE;
    static final int STEP = 12;
    static final int EDGE = 95;
    static final int GAP = HoloPanel.ACTION_GAP;

    private HoloLayout() {}

    static int progress(long value, long max, int width) {
        if (max <= 0 || value <= 0) return 0;
        if (value >= max) return width;
        return Math.min(width - 1, (int) (width * (double) value / max));
    }

    static long minuteOfDay(long ticks) {
        return (Math.floorMod(ticks, 24000L) + 6000L) % 24000L * 1440L / 24000L;
    }

    static long secondsLeft(long endMillis, long nowMillis) {
        return endMillis <= nowMillis ? 0 : 1 + (endMillis - nowMillis - 1) / 1000;
    }

    static String time(long seconds, boolean showSeconds) {
        String hm = digits(seconds / 3600) + ":" + digits(seconds / 60 % 60);
        return showSeconds ? hm + ":" + digits(seconds % 60) : hm;
    }

    private static String digits(long n) {
        return n < 10 ? "0" + n : Long.toString(n);
    }

    /**
     * Intersect the center of the rendered view with the ballot plane. Solving in eye space also accounts for
     * sneaking and view bobbing. The sign is the visual side (negative left), magnitude is depth, zero misses.
     */
    static double pick(FloatBuffer matrix, int edge) {
        double a = matrix.get(0), b = matrix.get(4), c = matrix.get(1), d = matrix.get(5);
        double det = a * d - b * c;
        if (Math.abs(det) < 1e-9) return 0;
        double tx = matrix.get(12), ty = matrix.get(13);
        double x = (b * ty - d * tx) / det;
        double y = (c * tx - a * ty) / det;
        if (Math.abs(x) < GAP || Math.abs(x) > edge || Math.abs(y) > STEP / 2) return 0;
        double depth = -(matrix.get(2) * x + matrix.get(6) * y + matrix.get(14));
        return depth > .05 && depth <= 6 ? Math.copySign(depth, x) : 0;
    }
}
