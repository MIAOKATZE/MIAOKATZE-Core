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
    void handIsOnlyMaskedInFrontOfAnUnobstructedReachableCabinet() {
        for (int face = 2; face <= 5; ++face) {
            HoloPanel panel = HoloPanel.arcade(0, 100, 0, face);
            int nx = FRONT[face - 2][0], nz = FRONT[face - 2][1];
            Vec3 eye = createVectorHelper(5 * nx, 99, 5 * nz);
            Vec3 center = createVectorHelper(-5 * nx, 1, -5 * nz);
            assertTrue(panel.focusesArcade(eye, center, 27, (a, b) -> true));
            // An obstruction beyond vanilla survival reach must still keep the hand visible.
            assertFalse(panel.focusesArcade(eye, center, Double.POSITIVE_INFINITY, (a, b) -> false));
            assertFalse(panel.focusesArcade(eye, center, 25, (a, b) -> true));
            assertFalse(panel.focusesArcade(eye, createVectorHelper(-5 * nx, 3.5, -5 * nz), 999, (a, b) -> true));
            assertFalse(panel.focusesArcade(eye, createVectorHelper(nx, 0, nz), 999, (a, b) -> true));
            assertFalse(panel.focusesArcade(createVectorHelper(8 * nx, 99, 8 * nz), center, 999, (a, b) -> true));
            assertFalse(
                HoloPanel.actions(0, 100, 0, face)
                    .focusesArcade(eye, center, 999, (a, b) -> true));
            for (int n : new int[] { 4, 5, 7 }) for (int k = 0; k < n; k++) assertTrue(
                panel
                    .focusesArcade(eye, eye.subtract(panel.keyCenter(k, n)), Double.POSITIVE_INFINITY, (a, b) -> true));
        }
    }

    @Test
    void gameHasItsOwnPositionResolutionVisibilityAndReach() {
        HoloPanel station = new HoloPanel(10, 100, 0, 3);
        HoloPanel game = HoloPanel.game(0, 60, 0, 3);
        assertFalse(station.actions);
        assertFalse(game.actions);
        assertFalse(station.arcade);
        assertFalse(game.arcade);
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
    void everyArcadeKeyHasReachableCornersAndDeadSpaceAroundItOnAllFourFaces() {
        for (int face = 2; face <= 5; face++) {
            HoloPanel panel = HoloPanel.arcade(-90.5, 102.48, 28.5, face);
            for (int count : new int[] { 2, 3, 4 }) checkKeys(panel, count, false);
            for (int count : new int[] { 4, 5, 7 }) checkKeys(panel, count, true);
        }
    }

    private static void checkKeys(HoloPanel panel, int count, boolean playing) {
        int nx = FRONT[panel.face - 2][0], nz = FRONT[panel.face - 2][1];
        Vec3 eye = createVectorHelper(panel.x + 5 * nx, panel.y - .86, panel.z + 5 * nz);
        for (int i = 0; i < count; i++) {
            HoloPanel.Key key = HoloPanel.key(i, count, playing);
            Vec3 center = playing ? panel.keyCenter(i, count) : panel.buttonCenter(i, count);
            assertEquals(panel.x + nz * key.x / 37.5, center.xCoord, 1e-9);
            assertEquals(panel.y - key.y / 37.5, center.yCoord, 1e-9);
            assertEquals(panel.z - nx * key.x / 37.5, center.zCoord, 1e-9);
            Vec3 ray = eye.subtract(center);
            assertEquals(i, playing ? panel.pickKey(eye, ray, count) : panel.pick(eye, ray, count));
            for (int sign : new int[] { -1, 1 }) {
                double edge = sign * key.width * .5 / 37.5;
                double rim = sign * key.height * .5 / 37.5;
                for (double factor : new double[] { .99, 1.01 }) {
                    double u = edge * factor, v = rim * factor;
                    int expected = factor < 1 ? i : -1;
                    Vec3 horizontal = ray.addVector(nz * u, 0, -nx * u);
                    Vec3 vertical = ray.addVector(0, v, 0);
                    Vec3[] probes = { horizontal, vertical, horizontal.addVector(0, v, 0),
                        horizontal.addVector(0, -v, 0) };
                    for (Vec3 probe : probes) {
                        assertEquals(
                            expected,
                            playing ? panel.pickKey(eye, probe, count) : panel.pick(eye, probe, count));
                    }
                }
            }
        }
    }

    @Test
    void arcadeUsesServerModeForFourKeysAndKeepsFinishSeparate() {
        HoloPanel panel = HoloPanel.arcade(0, 100, 0, 3);
        assertTrue(panel.arcade);
        assertFalse(panel.actions);
        assertEquals(256, panel.pixelWidth);
        assertEquals(96, panel.pixelHeight);
        assertEquals(7.2, HoloPanel.ARCADE_FRAME_WIDTH * panel.scale, 1e-9);
        assertEquals(4.8, HoloPanel.ARCADE_FRAME_HEIGHT * panel.scale, 1e-9);
        assertTrue(panel.visibleFrom(0, 100, 16));
        assertFalse(panel.visibleFrom(0, 100, 16.001));
        assertFalse(panel.visibleFrom(0, 100, -1));
        Vec3 forward = createVectorHelper(0, 0, -10);
        Vec3 eye = createVectorHelper(0, 100 - 59 / 37.5, 7);
        assertEquals(2, panel.pick(eye, forward, 4));
        assertEquals(1, panel.pickKey(eye, forward, 4));
        assertEquals(-1, panel.pickKey(eye.addVector(0, 0, .001), forward, 4));
        assertEquals(-1, panel.pick(eye, forward, 4, true, 0, 0, (a, b) -> false));
        assertEquals(-1, panel.pick(eye, forward, 5));
        assertEquals(-1, panel.pickKey(eye, forward, 6));
        assertEquals(
            -1,
            HoloPanel.game(0, 100, 0, 3)
                .pickKey(eye, forward, 4));
        assertThrows(IllegalArgumentException.class, () -> HoloPanel.key(0, 6, true));
        assertThrows(IllegalArgumentException.class, () -> HoloPanel.key(4, 4, false));
        Vec3 front = createVectorHelper(0, 99, 5);
        Vec3 back = createVectorHelper(0, 99, -5);
        for (int count : new int[] { 4, 5, 7 }) {
            Vec3 finish = panel.keyCenter(count - 1, count);
            assertEquals(-108 / 37.5, finish.xCoord, 1e-9);
            assertEquals(100 - 58 / 37.5, finish.yCoord, 1e-9);
            assertEquals(count - 1, panel.pickKey(front, front.subtract(finish), count));
            assertEquals(-1, panel.pick(front, front.subtract(finish), 4));
            assertEquals(-1, panel.pickKey(back, back.subtract(finish), count));
        }
    }

    @Test
    void actionsTurnToEveryViewerWhileDefaultButtonCentersFollowTheApproach() {
        for (int face = 2; face <= 5; face++) {
            HoloPanel panel = HoloPanel.actions(10, 100, 20, face);
            assertTrue(panel.actions);
            assertEquals(.025, panel.scale);
            assertTrue(panel.visibleFrom(10, 100, 28));
            assertTrue(panel.visibleFrom(10, 100, 12));
            assertFalse(panel.visibleFrom(10, 100, 28.01));
            for (int i = 0; i < 2; i++) {
                double u = i == 0 ? -.5375 : .5375;
                Vec3 target = panel.buttonCenter(i, 2);
                assertEquals(10 + u * FRONT[face - 2][1], target.xCoord, 1e-9);
                assertEquals(99.4, target.yCoord, 1e-9);
                assertEquals(20 - u * FRONT[face - 2][0], target.zCoord, 1e-9);
                for (int[] side : FRONT) {
                    Vec3 eye = createVectorHelper(10 + 3 * side[0], 100.17, 20 + 3 * side[1]);
                    Vec3 goal = createVectorHelper(10 + u * side[1], 99.4, 20 - u * side[0]);
                    assertEquals(i, panel.pick(eye, eye.subtract(goal), 2));
                }
            }
            assertThrows(IllegalArgumentException.class, () -> panel.buttonCenter(0, 3));
        }
    }

    @Test
    void obliqueViewSeparatesBothButtonsFromTheGapAndTheRowsAboveAndBelow() {
        HoloPanel panel = HoloPanel.actions(0, 60.6, 0, 2);
        // Orthogonal camera axes at yaw atan(4/3) and pitch atan(3/4). The ray need not be normalized.
        Vec3 ray = createVectorHelper(-6.4, -6, 4.8);
        for (double u : new double[] { -1.01, -.99, -.08, -.07, 0, .07, .08, .99, 1.01 }) {
            for (double v : new double[] { -.16, -.14, 0, .14, .16 }) {
                Vec3 eye = createVectorHelper(1.92 - .60 * u - .48 * v, 61.8 + .80 * v, -1.44 - .80 * u + .36 * v);
                boolean inside = Math.abs(u) >= .075 && Math.abs(u) <= 1 && Math.abs(v) <= .15;
                int expected = inside ? (u < 0 ? 0 : 1) : -1;
                assertEquals(expected, panel.pick(eye, ray, 2));
            }
        }
    }

    @Test
    void liveYawStillDeterminesLeftAndRightWhenLookingStraightUpOrDown() {
        HoloPanel panel = HoloPanel.actions(0, 60.6, 0, 2);
        for (int sign : new int[] { -1, 1 }) {
            Vec3 eye = createVectorHelper(0, 60 + 3 * sign, -.5);
            Vec3 ray = createVectorHelper(0, -sign, 0);
            double pitch = sign * Math.PI / 2;
            assertEquals(1, panel.pick(eye, ray, 2, false, Math.PI / 2, pitch, (a, b) -> true));
            assertEquals(0, panel.pick(eye, ray, 2, false, -Math.PI / 2, pitch, (a, b) -> true));
        }
    }

    @Test
    void actionSightEndsAtTheActualButtonAndRejectsObstructionsOrExcessReach() {
        HoloPanel panel = HoloPanel.actions(0, 60.6, 0, 2);
        Vec3 eye = createVectorHelper(-.5, 60, -3);
        Vec3 ray = createVectorHelper(0, 0, 10);
        assertEquals(1, panel.pick(eye, ray, 2, false, 0, 0, (from, to) -> {
            assertEquals(-.5, to.xCoord, 1e-9);
            assertEquals(60, to.yCoord, 1e-9);
            assertEquals(0, to.zCoord, 1e-9);
            return true;
        }));
        assertEquals(-1, panel.pick(eye, ray, 2, false, 0, 0, (from, to) -> to.zCoord < -1));
        assertEquals(1, panel.pick(createVectorHelper(-.5, 60, -4.5), ray, 2));
        assertEquals(-1, panel.pick(createVectorHelper(-.5, 60, -4.501), ray, 2));
        assertEquals(-1, panel.pick(eye, createVectorHelper(0, 0, -1), 2));
        assertEquals(-1, panel.pick(eye, createVectorHelper(0, 0, 0), 2));
        assertEquals(-1, panel.pick(eye, createVectorHelper(0, 0, Double.NaN), 2));
        assertEquals(-1, panel.pick(eye, ray, 1));
        assertEquals(-1, panel.pick(eye, ray, 3));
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
