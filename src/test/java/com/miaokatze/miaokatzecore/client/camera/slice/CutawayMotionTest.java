// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Focus;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;
import com.miaokatze.miaokatzecore.api.camera.VoxelRay;
import com.miaokatze.miaokatzecore.client.camera.slice.CutawayContracts.Grid;

/** Opaque geometry from the walking clips. The road is Y=6 and the centre of the route is X=Z=0.5. */
class CutawayMotionTest {

    private static final OrthographicProjection LENS = new OrthographicProjection(32, 18, 512, .05, 1024);
    private static final Grid MOUTH = (x, y,
        z) -> x >= -3 && x <= 17 && y >= 7 && y <= 20 && (Math.abs(z) == 6 || y >= 14 && Math.abs(z) <= 14);

    private static CameraBasis view(Focus head, double yaw, double pitch) {
        return new CameraBasis(new CameraPose(head.x + .5, head.y + .6, head.z + .5, yaw, pitch));
    }

    @Test
    void walkingUnderRockAndTurningInPlaceKeepsTheCeilingUntilTheExit() {
        for (boolean roofs : new boolean[] { false, true }) {
            Walk walk = new Walk(roofs);
            assertFalse(
                walk.step(-10, 26, 59)
                    .enabled());
            for (int x = -9; x <= 10; x++) {
                for (int i = 0; i < 3; i++) walk.step(x, 26, 59);
            }
            // At the far end the outer rays leave the rock while the player stays completely underneath.
            for (int i = 0; i <= 18; i++) walk.underRock(10, 26 - 63 * i / 18.0, 59);
            for (int i = 0; i < 6; i++) walk.underRock(10, -37, 59);
            for (int x = 9; x >= 0; x--) {
                double u = (10 - x) / 10.0;
                for (int i = 0; i < 3; i++) walk.underRock(x, -37 + 65 * u * u * (3 - 2 * u), 59);
            }
            for (int i = 0; i <= 30; i++) {
                double u = i / 30.0;
                walk.underRock(0, 28 + 119 * u, 59 + 26 * Math.sin(Math.PI * u));
            }
            for (int x = -1; x >= -10; x--) {
                for (int i = 0; i < 3; i++) walk.step(x, 147 + 121 * x / 10.0, 59);
            }
            for (int i = 0; i < 6; i++) walk.step(-10, 26, 59);
            assertFalse(
                walk.step(-10, 26, 59)
                    .enabled(),
                "the open road must regain the full skyline");
        }
    }

    private static final class Walk {

        private final AutomaticCutaway.Stability state = new AutomaticCutaway.Stability();
        private final boolean roofs;
        private long now;

        Walk(boolean roofs) {
            this.roofs = roofs;
        }

        HeightSlice step(int x, double yaw, double pitch) {
            Focus head = new Focus(x, 8, 0);
            CutawaySurvey survey = new CutawaySurvey(MOUTH, 256, view(head, yaw, pitch), LENS, roofs);
            boolean active = state.poll(now)
                .hasUpper();
            state.observe(survey.scan(head, null, active), now, head, null);
            HeightSlice shown = state.poll(now);
            now += 100_000_000L;
            return shown;
        }

        void underRock(int x, double yaw, double pitch) {
            HeightSlice shown = step(x, yaw, pitch);
            String at = "x=" + x + " yaw=" + yaw + " pitch=" + pitch + " roofs=" + roofs;
            assertTrue(shown.hasUpper(), at);
            assertEquals(14, shown.maximumY(), at);
            assertTrue(shown.containsBlock(x, 8, 0) && shown.containsBlock(x, 7, 0), at);
            assertFalse(shown.containsBlock(100, 14, 100), at);
        }
    }

    @Test
    void staggeredCanopiesClearTheActualRaysOnBothFlights() {
        // Only full blocks enter this grid. Non-cube stair treads and slab rails have their own collision tests.
        Grid bridge = (x, y, z) -> {
            int end = Math.abs(x);
            if (end > 7 || Math.abs(z) > 2) return false;
            int roof = end >= 5 ? 13 : end >= 3 ? 15 : 16;
            int deck = 7 + Math.min(4, 7 - end);
            return y == roof || y >= 7 && y < deck - (end <= 2 ? 0 : 1)
                || Math.abs(z) == 2 && (end == 7 || end == 4 || end == 2) && y >= deck && y < roof;
        };
        clearSightlines(bridge, -2, 11, 26);
        clearSightlines(bridge, 0, 11, 26);
        clearSightlines(bridge, 4, 10, 26);
        clearSightlines(bridge, 6, 8, 26);
        // The two rays land on different tiers, so a single successful window is insufficient.
        clearSightlines(bridge, -1, 11, 45);
    }

    @Test
    void pitchedViewAcrossTheSkylightClearsTheFarEdgeButLeavesGlassAlone() {
        Grid room = (x, y, z) -> {
            int side = Math.abs(z);
            if (side > 4 || Math.abs(x) > 7) return false;
            if (x == 0) return y >= (side < 2 ? 11 : 7) && y <= 14 - Math.max(0, side - 1);
            if (x > 0) return y == 14 && side <= 1 || (x == 2 || x == 7) && side == 3 && y >= 7 && y < 12;
            return y == 11 && !(x >= -5 && x <= -3 && side <= 1) || y == 12 && x >= -2 && side <= 2
                || (x == -7 || x == -2) && side == 3 && y >= 7 && y < 11;
        };
        Focus head = new Focus(-4, 8, 0);
        assertFalse(
            new CutawaySurvey(room, 256, view(head, 26, 90), LENS, true).scan(head, null, false)
                .enabled());
        HeightSlice oblique = clearSightlines(room, -4, 7, 26);
        assertTrue(oblique.containsBlock(-4, 11, 0), "skylight");
        assertTrue(oblique.containsBlock(0, 9, 2), "adjoining wall");
        assertTrue(oblique.containsBlock(4, 14, 0), "adjacent ridge");
    }

    @Test
    void onlyTheCrownOfAnIsolatedRoofSupportCanFade() {
        Focus head = new Focus(0, 8, 0);
        Grid support = (x, y, z) -> z == 2 && x == 0 && y >= 7 && y <= 13;
        Grid canopy = (x, y, z) -> support.opaque(x, y, z) || y == 13 && Math.abs(x) <= 3 && Math.abs(z) <= 2;
        for (Grid world : new Grid[] { support, canopy }) {
            HeightSlice shown = new CutawaySurvey(world, 256, view(head, 0, 59), LENS, true).scan(head, null, false);
            assertEquals(
                world == canopy,
                shown.cutaway()
                    .hides(0, 12, 2));
            assertTrue(shown.containsBlock(0, 8, 2));
            assertTrue(shown.containsBlock(0, 7, 2));
            assertFalse(shown.hasUpper());
        }
    }

    @Test
    void partialCoursesRequireRealFaceHitsAndNeverVoteForTerrain() {
        Focus head = new Focus(0, 8, 0);
        for (boolean intersects : new boolean[] { false, true }) {
            Grid grid = new Grid() {

                @Override
                public boolean opaque(int x, int y, int z) {
                    return false;
                }

                @Override
                public boolean partial(int x, int y, int z) {
                    return y == 12 || y == 7;
                }

                @Override
                public boolean partialHit(int x, int y, int z, CameraRay ray, double from, double to) {
                    return intersects && partial(x, y, z);
                }
            };
            for (boolean roofs : new boolean[] { false, true }) {
                HeightSlice shown = new CutawaySurvey(grid, 256, view(head, 35, 60), LENS, roofs)
                    .scan(head, null, false, .5, 8.55, .5);
                assertFalse(shown.hasUpper());
                assertEquals(
                    intersects && roofs,
                    shown.cutaway()
                        .hides(-1, 12, 2));
                assertTrue(shown.containsBlock(0, 7, 0));
            }
        }
    }

    @Test
    void aSolidWallStopsTheLocalSurveyBeforeTheRoofBehindIt() {
        Focus head = new Focus(0, 8, 0);
        Grid wall = (x, y, z) -> z == 2 && y >= 7 && y <= 13 || z > 2 && y == 14;
        HeightSlice shown = new CutawaySurvey(wall, 256, view(head, 0, 45), LENS, true).scan(head, null, false);
        assertFalse(shown.enabled());
    }

    private static HeightSlice clearSightlines(Grid grid, int x, int feet, double yaw) {
        Focus head = new Focus(x, feet + 1, 0);
        CameraBasis axes = view(head, yaw, 59);
        HeightSlice shown = new CutawaySurvey(grid, 256, axes, LENS, true).scan(head, null, false);
        assertFalse(shown.hasUpper(), "a small canopy cannot lower the world ceiling");
        assertTrue(shown.containsBlock(x, feet, 0) && shown.containsBlock(x, feet + 1, 0));
        for (double offset : new double[] { 1.55, .85 }) {
            CameraRay ray = new CameraRay(
                x + .5,
                feet + offset,
                .5,
                -axes.forwardX(),
                -axes.forwardY(),
                -axes.forwardZ());
            String at = "x=" + x + " yaw=" + yaw + " eye=" + offset;
            int[] hits = { 0 };
            VoxelRay.trace(ray, 0, 20, grid, (a, b, c, from, to) -> {
                // An exact 45 degree corner can leave a sub-ulp interval in the adjacent support.
                if (to - from > 1e-8 && grid.opaque(a, b, c)) {
                    hits[0]++;
                    assertFalse(shown.containsBlock(a, b, c), at + " blocked by " + a + "/" + b + "/" + c);
                }
                return null;
            });
            assertTrue(hits[0] > 0, "unobstructed fixture ray " + at);
        }
        return shown;
    }
}
