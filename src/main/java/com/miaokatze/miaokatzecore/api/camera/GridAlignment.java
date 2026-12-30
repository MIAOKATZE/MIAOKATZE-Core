// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.camera;

/** Integer-grid geometry on one world axis. Intervals are nonempty and half-open; the grid starts at zero. */
public final class GridAlignment {

    private GridAlignment() {}

    /**
     * Returns the whole-block translation that places the interval's geometric center at the nearest grid
     * intersection, or at the nearest cell center if {@code intersection} is false. Between two targets the lower
     * coordinate wins. If the chosen target lies between attainable centers, use the center half a block below it.
     * A unit grid admits every integer placement, so snapping to it never moves an already aligned interval.
     * The displacement is not clamped to a world border; widen before adding it to an endpoint if needed.
     *
     * @throws IllegalArgumentException if {@code min >= maxExclusive} or {@code grid <= 0}
     */
    public static int centerDelta(int min, int maxExclusive, int grid, boolean intersection) {
        check(min, maxExclusive, grid);
        if (grid == 1) return 0;
        // In doubled coordinates, both the geometric center and a half-cell offset are exact integers.
        long period = 2L * grid;
        long phase = Math.floorMod((long) min + maxExclusive - (intersection ? 0L : grid), period);
        long delta = phase <= grid ? -phase : period - phase;
        return (int) Math.floorDiv(delta, 2L);
    }

    /**
     * Counts cells touched by the interval. A face exactly on the exclusive end does not occupy the next cell.
     *
     * @throws IllegalArgumentException if {@code min >= maxExclusive} or {@code grid <= 0}
     * @throws ArithmeticException      if the exact number of cells cannot be represented by an {@code int}
     */
    public static int span(int min, int maxExclusive, int grid) {
        check(min, maxExclusive, grid);
        long first = Math.floorDiv((long) min, (long) grid);
        long last = Math.floorDiv((long) maxExclusive - 1, (long) grid);
        return Math.toIntExact(last - first + 1);
    }

    private static void check(int min, int maxExclusive, int grid) {
        if (grid <= 0) throw new IllegalArgumentException("grid must be positive");
        if (min >= maxExclusive) throw new IllegalArgumentException("interval must be nonempty");
    }
}
