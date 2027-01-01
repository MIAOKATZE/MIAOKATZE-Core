// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.holo;

import static net.minecraft.util.Vec3.createVectorHelper;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import net.minecraft.util.Vec3;

import org.junit.jupiter.api.Test;

class HoloPanelTest {

    private static final int[][] FRONT = { { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } };

    @Property(tries = 160)
    void eachButtonAndGapAgreeWithTheFullRenderedPlane(@ForAll @IntRange(min = 2, max = 5) int face,
        @ForAll @IntRange(min = 1, max = 5) int count, @ForAll @IntRange(min = 1, max = 99) int percent) {
        HoloPanel panel = new HoloPanel(-49.5, 102.45, -60.5, face);
        int nx = FRONT[face - 2][0], nz = FRONT[face - 2][1];
        Vec3 eye = createVectorHelper(panel.x + 3 * nx, panel.y + .17, panel.z + 3 * nz);
        double width = HoloPanel.buttonWidth(count);
        for (int i = 0; i < count; i++) {
            double left = HoloPanel.buttonLeft(i, count);
            double u = (left + width * percent / 100) * HoloPanel.SCALE;
            assertEquals(i, panel.pick(eye, createVectorHelper(nz * u - 3 * nx, -.865, -nx * u - 3 * nz), count));
            double gap = (left + width + 3) * HoloPanel.SCALE;
            assertEquals(-1, panel.pick(eye, createVectorHelper(nz * gap - 3 * nx, -.865, -nx * gap - 3 * nz), count));
        }
    }

    @Test
    void reachIsMeasuredAtTheHitAndCannotBeExtendedByScalingTheRay() {
        HoloPanel panel = new HoloPanel(0, 60, 0, 3);
        Vec3 ray = createVectorHelper(0, 0, -10);
        assertEquals(1, panel.pick(createVectorHelper(0, 59.3, 4.5), ray, 3));
        assertEquals(-1, panel.pick(createVectorHelper(0, 59.3, 4.501), ray, 3));
        assertEquals(-1, panel.pick(createVectorHelper(0, 59.3, -2), createVectorHelper(0, 0, 1), 3));
        assertEquals(-1, panel.pick(createVectorHelper(0, 59.3, 2), createVectorHelper(1, 0, 0), 3));
        assertEquals(-1, panel.pick(createVectorHelper(0, 59.3, 2), createVectorHelper(0, 0, 1), 3));
        assertEquals(-1, panel.pick(createVectorHelper(0, 59.3, 2), createVectorHelper(0, 0, Double.NaN), 3));
        assertEquals(-1, panel.pick(createVectorHelper(0, 59.3, 2), ray, 2));
        assertEquals(-1, panel.pick(createVectorHelper(0, 59.3, 2), ray, 6));
        assertEquals(-1, panel.pick(createVectorHelper(0, 59.3, 2), ray, 0));
        assertEquals(-1, panel.pick(createVectorHelper(0, 60, 2), ray, 3));
        assertEquals(-1, panel.pick(createVectorHelper(0, 59, 2), ray, 3));
        assertTrue(panel.visibleFrom(0, 60, 8));
        assertFalse(panel.visibleFrom(0, 60, 8.01));
        assertFalse(panel.visibleFrom(0, 60, -1));
        assertThrows(IllegalArgumentException.class, () -> new HoloPanel(0, 60, 0, 1));
    }
}
