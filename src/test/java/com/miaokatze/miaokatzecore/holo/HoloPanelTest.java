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
        checkButtons(new HoloPanel(-49.5, 102.45, -60.5, face), count, percent, 3);
        checkButtons(HoloPanel.game(-90.5, 101.7, 28.5, face), count, percent, 4);
    }

    private static void checkButtons(HoloPanel panel, int count, int percent, int distance) {
        int nx = FRONT[panel.face - 2][0], nz = FRONT[panel.face - 2][1];
        Vec3 eye = createVectorHelper(panel.x + distance * nx, panel.y + .17, panel.z + distance * nz);
        double width = HoloPanel.buttonWidth(count);
        double dy = -.17 - 69.5 * panel.scale;
        for (int i = 0; i < count; i++) {
            double left = HoloPanel.buttonLeft(i, count);
            double u = (left + width * percent / 100) * panel.scale;
            Vec3 center = panel.buttonCenter(i, count);
            assertEquals(i, panel.pick(eye, eye.subtract(center), count));
            assertEquals(
                i,
                panel.pick(eye, createVectorHelper(nz * u - distance * nx, dy, -nx * u - distance * nz), count));
            double gap = (left + width + 3) * panel.scale;
            assertEquals(
                -1,
                panel.pick(eye, createVectorHelper(nz * gap - distance * nx, dy, -nx * gap - distance * nz), count));
        }
    }

    @Test
    void gameHasItsOwnPositionResolutionVisibilityAndReach() {
        HoloPanel station = new HoloPanel(10, 100, 0, 3);
        HoloPanel game = HoloPanel.game(0, 60, 0, 3);
        assertEquals(128, station.pixelWidth);
        assertEquals(48, station.pixelHeight);
        assertEquals(2.7, HoloPanel.FRAME_WIDTH * station.scale, 1e-9);
        assertEquals(1.84, HoloPanel.FRAME_HEIGHT * station.scale, 1e-9);
        assertEquals(256, game.pixelWidth);
        assertEquals(96, game.pixelHeight);
        assertEquals(4.5, HoloPanel.FRAME_WIDTH * game.scale, 1e-9);
        assertEquals(184.0 / 60, HoloPanel.FRAME_HEIGHT * game.scale, 1e-9);
        assertEquals(60 - 69.5 / 60, game.buttonCenter(1, 3).yCoord, 1e-9);
        assertTrue(game.visibleFrom(0, 60, 12));
        assertFalse(game.visibleFrom(0, 60, 12.001));
        assertFalse(game.visibleFrom(0, 60, -1));
        Vec3 ray = createVectorHelper(0, 0, -10);
        assertEquals(1, game.pick(createVectorHelper(0, 58.85, 5.5), ray, 3));
        assertEquals(-1, game.pick(createVectorHelper(0, 58.85, 5.501), ray, 3));
        assertEquals(-1, game.pick(createVectorHelper(0, 58.85, -1), createVectorHelper(0, 0, 1), 3));
        assertEquals(-1, game.pick(createVectorHelper(0, 59.3, 3), ray, 3));
        assertEquals(-1, station.pick(createVectorHelper(10, 98.85, 3), ray, 3));
        assertThrows(IllegalArgumentException.class, () -> game.buttonCenter(3, 3));
        assertThrows(IllegalArgumentException.class, () -> HoloPanel.game(0, 60, 0, 1));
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
