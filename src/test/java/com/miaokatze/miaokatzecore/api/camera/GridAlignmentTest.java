// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class GridAlignmentTest {

    @Test
    void midpointTiesChooseTheLowerTargetAndUnreachableCentersRoundDown() {
        assertEquals(-8, GridAlignment.centerDelta(7, 9, 16, true)); // 8 -> 0, not 16
        assertEquals(-8, GridAlignment.centerDelta(-9, -7, 16, true)); // -8 -> -16, not 0
        assertEquals(-8, GridAlignment.centerDelta(-1, 1, 16, false)); // 0 -> -8, not +8
        assertEquals(-1, GridAlignment.centerDelta(0, 1, 16, true)); // 0.5 -> -0.5
        assertEquals(0, GridAlignment.centerDelta(-1, 0, 16, true)); // -0.5 stays
        assertEquals(-2, GridAlignment.centerDelta(1, 2, 3, true)); // geometric midpoint 1.5 -> -0.5
        assertEquals(1, GridAlignment.centerDelta(0, 1, 3, false)); // odd-grid cell center 1.5 is attainable
        assertEquals(0, GridAlignment.centerDelta(0, 2, 3, false)); // 1.5 unattainable: stay at 1
    }

    @Test
    void snapMatchesTargetEnumerationAndIsIdempotentAndPeriodic() {
        for (int grid = 2; grid <= 17; grid++) {
            for (int min = -32; min <= 32; min++) {
                for (int width = 1; width <= 18; width++) {
                    int end = min + width;
                    for (boolean intersection : new boolean[] { false, true }) {
                        int delta = GridAlignment.centerDelta(min, end, grid, intersection);
                        assertEquals(nearestByInspection(min, end, grid, intersection), delta);
                        assertEquals(0, GridAlignment.centerDelta(min + delta, end + delta, grid, intersection));
                        int shift = -3 * grid;
                        assertEquals(delta, GridAlignment.centerDelta(min + shift, end + shift, grid, intersection));
                    }
                }
            }
        }
    }

    // Independent oracle: visit neighbouring targets in coordinate order; all half units here are exact in double.
    private static int nearestByInspection(int min, int end, int grid, boolean intersection) {
        double middle = ((double) min + end) / 2;
        long cell = (long) Math.floor(middle / grid);
        double distance = Double.POSITIVE_INFINITY;
        double best = 0;
        for (long i = cell - 1; i <= cell + 1; i++) {
            double target = i * (double) grid + (intersection ? 0 : grid / 2.0);
            if (Math.abs(target - middle) < distance) {
                best = target;
                distance = Math.abs(target - middle);
            }
        }
        return (int) Math.floor(best - middle);
    }

    @Test
    void everyUnitGridPlacementIsAlreadyAligned() {
        for (int min = -3; min <= 3; min++) {
            for (int width = 1; width <= 4; width++) {
                assertEquals(0, GridAlignment.centerDelta(min, min + width, 1, true));
                assertEquals(0, GridAlignment.centerDelta(min, min + width, 1, false));
            }
        }
    }

    @Test
    void spanCountsOnlyGridBoundariesStrictlyInsideTheInterval() {
        for (int grid = 1; grid <= 17; grid++) {
            for (int min = -32; min <= 32; min++) {
                int cells = 1;
                for (int end = min + 1; end <= min + 34; end++) {
                    if (end - 1 != min && (end - 1) % grid == 0) cells++;
                    assertEquals(cells, GridAlignment.span(min, end, grid));
                    assertEquals(cells, GridAlignment.span(min + grid, end + grid, grid));
                }
            }
        }
    }

    @Test
    void integerLimitsDoNotWrapEitherCentersOrCounts() {
        int lo = Integer.MIN_VALUE, hi = Integer.MAX_VALUE;
        for (int[] bounds : new int[][] { { lo, lo + 1 }, { hi - 1, hi }, { lo, hi }, { -1, hi }, { lo, 17 } }) {
            for (int grid : new int[] { 2, 3, 16, hi - 1, hi }) {
                for (boolean intersection : new boolean[] { false, true }) {
                    assertEquals(
                        nearestByInspection(bounds[0], bounds[1], grid, intersection),
                        GridAlignment.centerDelta(bounds[0], bounds[1], grid, intersection));
                }
            }
        }
        assertEquals(hi, GridAlignment.span(lo, -1, 1));
        assertEquals(hi, GridAlignment.span(lo, hi - 1, 2));
        assertThrows(ArithmeticException.class, () -> GridAlignment.span(lo, hi, 1));
        assertThrows(ArithmeticException.class, () -> GridAlignment.span(lo, hi, 2));
        assertEquals(3, GridAlignment.span(lo, hi, hi));
    }

    @Test
    void rejectsEmptyReversedAndNonpositiveInputs() {
        for (int[] input : new int[][] { { 0, 0, 16 }, { 7, -2, 16 }, { 0, 1, 0 }, { 0, 1, -1 } }) {
            assertThrows(IllegalArgumentException.class, () -> GridAlignment.span(input[0], input[1], input[2]));
            assertThrows(
                IllegalArgumentException.class,
                () -> GridAlignment.centerDelta(input[0], input[1], input[2], false));
        }
    }
}
