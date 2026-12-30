// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.Cutaway;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Focus;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Window;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;
import com.miaokatze.miaokatzecore.client.camera.slice.CutawayContracts.Grid;

class RoofContinuityTest {

    private static final OrthographicProjection LENS = new OrthographicProjection(32, 18, 512, .05, 1024);
    private static final Grid DECK = (x, y, z) -> y == 13 && Math.abs(x) <= 11 && Math.abs(z) <= 3;

    private static Cutaway scan(Grid grid, double x, double yaw, double pitch, Cutaway last) {
        CameraBasis view = new CameraBasis(new CameraPose(x, 8.6, .5, yaw, pitch));
        HeightSlice result = new CutawaySurvey(grid, 256, view, LENS, true)
            .scan(new Focus((int) Math.floor(x), 8, 0), null, false, x, 8.55, .5, last);
        assertFalse(result.hasUpper());
        assertTrue(result.containsBlock((int) Math.floor(x), 8, 0));
        assertTrue(result.containsBlock((int) Math.floor(x), 7, 0));
        assertTrue(
            result.cutaway()
                .size() <= Cutaway.MAX_WINDOWS);
        return result.cutaway();
    }

    @Test
    void walkingAndOrbitingInsideAnExistingOpeningKeepTheSameEdges() {
        Cutaway start = scan(DECK, .5, 0, 90, Cutaway.NONE);
        assertTrue(start.hides(-6, 13, 0) && start.hides(6, 13, 0));
        for (int angle = 0; angle <= 360; angle += 15) {
            assertSame(start, scan(DECK, .5, angle, 80, start));
        }
        assertSame(start, scan(DECK, 1.5, 0, 90, start));
        Cutaway moved = scan(DECK, 7.5, 0, 90, start);
        assertTrue(moved.hides(7, 13, 0));
        assertFalse(moved.hides(-6, 13, 0));
        assertEquals(0, scan(DECK, 14.5, 0, 90, moved).size());
    }

    @Test
    void newObstructionsAndEmptySightlinesCannotBeMaskedByHistory() {
        Cutaway old = new Cutaway(new Window(-2, 13, -2, 3, 14, 3));
        Grid stepped = (x, y, z) -> DECK.opaque(x, y, z) || y == 15 && Math.abs(x) < 3 && Math.abs(z) < 3;
        Cutaway roof = scan(stepped, .5, 0, 90, old);
        assertTrue(roof.hides(0, 13, 0));
        assertTrue(roof.hides(0, 15, 0));
        assertEquals(0, scan((x, y, z) -> false, .5, 0, 90, roof).size());
        Cutaway wrongFloor = new Cutaway(new Window(0, 8, 0, 1, 14, 1));
        assertFalse(scan(DECK, .5, 0, 90, wrongFloor).hides(0, 9, 0));
    }

    @Test
    void aLockedWorkPointNeedsItsOwnClearRayBeforeReusingThePlayersRoof() {
        Focus player = new Focus(1, 8, 0);
        Focus work = new Focus(14, 8, 0);
        CameraBasis view = new CameraBasis(new CameraPose(1.5, 8.6, .5, 0, 90));
        Cutaway previous = scan(DECK, .5, 0, 90, Cutaway.NONE);
        HeightSlice unobstructed = new CutawaySurvey(DECK, 256, view, LENS, true)
            .scan(player, work, false, 1.5, 8.55, .5, previous);
        assertSame(previous, unobstructed.cutaway());
        Grid covered = (x, y, z) -> DECK.opaque(x, y, z) || x >= 13 && x <= 15 && Math.abs(z) <= 2 && y == 14;
        HeightSlice changed = new CutawaySurvey(covered, 256, view, LENS, true)
            .scan(player, work, false, 1.5, 8.55, .5, previous);
        assertFalse(changed.containsBlock(14, 14, 0));
        assertFalse(changed.containsBlock(1, 13, 0));
        assertTrue(changed.containsBlock(14, 8, 0) && changed.containsBlock(14, 7, 0));
        assertTrue(RoofOverlay.touches(changed.cutaway(), 13, 14, -1, 13, 14, -1));
        assertFalse(RoofOverlay.touches(changed.cutaway(), 8, 30, 0, 9, 32, 1));
    }

    @Test
    void aCornerCannotPullTheNextUnloadedCellIntoTheSurvey() {
        Grid border = new Grid() {

            @Override
            public boolean test(int x, int y, int z) {
                return y >= 0 && y < 256 && !(x >= 0 && z < 0);
            }

            @Override
            public boolean opaque(int x, int y, int z) {
                assertTrue(test(x, y, z));
                return Math.abs(x) <= 1 && Math.abs(z) <= 1 && y == 13 || x == -1 && z == -1 && y == 12;
            }

            @Override
            public boolean sameRoof(int x, int y, int z, int a, int h, int b) {
                assertTrue(test(x, y, z) && test(a, h, b));
                return true;
            }
        };
        Cutaway cut = scan(border, .5, 0, 90, Cutaway.NONE);
        assertTrue(cut.hides(0, 13, 0));
        assertFalse(cut.hides(0, 13, -1));
    }

    // The common wall is perpendicular to X. The three-wide passage is four blocks high,
    // the side columns step down from its header and each room has its own roof.
    private static boolean wall(int x, int y, int z) {
        int side = Math.abs(z);
        return x == 0 && side <= 4 && y >= (side < 2 ? 11 : 7) && y <= 14 - Math.max(0, side - 1);
    }

    @Test
    void crossingEitherWayOnlyFadesTheUpperNearJambAndLeavesThePost() {
        for (int sign : new int[] { -1, 1 }) {
            Cutaway cut = scan(RoofContinuityTest::wall, 1.45, sign == 1 ? 26 : 154, 59, Cutaway.NONE);
            assertTrue(cut.hides(0, 12, sign * 2));
            assertTrue(cut.hides(0, 10, sign * 2), "torso at a tall opening");
            for (int y = 7; y <= 9; y++) assertFalse(cut.hides(0, y, sign * 2));
            assertFalse(cut.hides(0, 12, -sign * 2));
            assertTrue(cut.hides(0, 12, sign * 3), "near sloping cap on the torso ray");
            assertFalse(cut.hides(0, 11, sign * 3));
            assertFalse(cut.hides(0, 12, -sign * 3));
        }
    }

    @Test
    void turningPastTheJambAndWoodenEaveChangesTheContourOnlyOnce() {
        Grid room = new Grid() {

            @Override
            public boolean opaque(int x, int y, int z) {
                if (x >= 0) return wall(x, y, z);
                int side = Math.abs(z);
                if (x < -7 || side > 4) return false;
                return y == 11 && !(x >= -5 && x <= -3 && side <= 1) || y == 12 && x >= -2 && side <= 2
                    || (x == -7 || x == -2) && side == 3 && y >= 7 && y < 11;
            }

            @Override
            public boolean sameRoof(int x, int y, int z, int a, int h, int b) {
                return (x < 0) == (a < 0);
            }
        };
        // Enter the threshold near its edge, then reach its centre. A two-step
        // gate used to shrink the wooden lip to single cells for one survey.
        Cutaway crossed = scan(room, -.15, 26, 59, Cutaway.NONE);
        for (double x : new double[] { .19, .53, .70 }) {
            crossed = scan(room, x, 26, 59, crossed);
            assertTrue(crossed.hides(-1, 11, 0));
            assertTrue(crossed.hides(-2, 12, -1));
            assertFalse(crossed.hides(-3, 11, 3));
        }
        Cutaway cut = scan(room, 1.39, 27, 59, Cutaway.NONE);
        cut = scan(room, .5, 28, 59, cut);
        assertTrue(cut.hides(0, 11, 2));
        int changes = 0;
        for (int i = 1; i <= 100; i++) {
            double u = i / 1190.0;
            Cutaway next = scan(room, .5, 28 + 119 * u, 59 + 26 * Math.sin(Math.PI * u), cut);
            if (!cut.equals(next)) changes++;
            assertTrue(next.hides(-1, 11, 1));
            assertFalse(next.hides(0, 9, 2));
            cut = next;
        }
        assertEquals(1, changes);
        assertTrue(cut.hides(-1, 12, 1));
        assertFalse(cut.hides(0, 11, 2));
    }

    @Test
    void aStairEaveDoesNotReopenBehindThePlayerOnTheWayToTheJamb() {
        Grid slope = new Grid() {

            @Override
            public boolean opaque(int x, int y, int z) {
                if (x <= 0) return wall(x, y, z);
                if (x > 7) return false;
                return y == 14 && Math.abs(z) <= 1 || (x == 2 || x == 7) && Math.abs(z) == 3 && y >= 7 && y < 12;
            }

            @Override
            public boolean partial(int x, int y, int z) {
                return x >= 1 && x <= 7 && Math.abs(z) >= 2 && Math.abs(z) <= 4 && y == 15 - Math.abs(z);
            }

            @Override
            public boolean partialHit(int x, int y, int z, CameraRay ray, double from, double to) {
                if (!partial(x, y, z)) return false;
                if (ray.originY() + ray.directionY() * from < y + .5) return true;
                double a = ray.originZ() + ray.directionZ() * from - z;
                double b = ray.originZ() + ray.directionZ() * to - z;
                return z < 0 ? Math.max(a, b) > .5 : Math.min(a, b) < .5;
            }
        };
        // The rear course once became solid, faded, and became solid again
        // in two consecutive surveys as the near stair hit moved past a post.
        double[] positions = { 6.25, 3.53, 2.85, 2.51, 2, 1.66 };
        double[] angles = { -13, 13.1, 18.8, 21.1, 23.4, 25.3 };
        for (int sign : new int[] { -1, 1 }) {
            Cutaway last = Cutaway.NONE;
            for (int i = 0; i < positions.length; i++) {
                double yaw = sign > 0 ? angles[i] : 180 - angles[i];
                Cutaway next = scan(slope, positions[i], yaw, 59, last);
                if (i == 0) assertTrue(next.hides(5, 13, -2 * sign));
                if (i > 0) for (int x = 1; x <= 7; x++) {
                    if (!last.hides(x, 13, -2 * sign)) assertFalse(next.hides(x, 13, -2 * sign));
                }
                assertFalse(next.hides(2, 8, 3 * sign));
                assertFalse(next.hides(0, 9, 2 * sign));
                last = next;
            }
            assertFalse(last.hides(5, 13, -2 * sign));
        }
    }

    @Test
    void skylightsNeedADirectPlayerRayAndAHorizontalSheet() {
        Grid pane = glass((x, y, z) -> y == 11 && Math.abs(x) <= 1 && Math.abs(z) <= 1);
        Cutaway cut = scan(pane, .5, 0, 90, Cutaway.NONE);
        assertEquals(1, cut.size());
        assertTrue(cut.hides(0, 11, 0));
        assertTrue(cut.hides(1, 11, -1));
        assertFalse(cut.hides(0, 10, 0));
        assertFalse(cut.hides(2, 11, 0));
        assertEquals(0, scan(pane, 4.5, 0, 90, cut).size());
        for (Grid other : new Grid[] { glass((x, y, z) -> y == 11 && x == 0),
            glass((x, y, z) -> x == 0 && y >= 10 && y <= 14), glass((x, y, z) -> y == 11 || y == 12),
            glass((x, y, z) -> y == 30) }) {
            assertEquals(0, scan(other, .5, 0, 90, Cutaway.NONE).size());
        }
        CameraBasis view = new CameraBasis(new CameraPose(.5, 8.6, .5, 0, 90));
        Focus player = new Focus(0, 8, 0);
        assertFalse(
            new CutawaySurvey(pane, 256, view, LENS, false).scan(player, null, false)
                .enabled());
        assertFalse(
            new CutawaySurvey(pane, 256, view, LENS, true).scan(new Focus(5, 8, 0), player, false)
                .enabled());
    }

    private static Grid glass(Grid blocks) {
        return new Grid() {

            @Override
            public boolean opaque(int x, int y, int z) {
                return false;
            }

            @Override
            public boolean glass(int x, int y, int z) {
                return blocks.opaque(x, y, z);
            }
        };
    }

    @Test
    void noOpeningThroughAWindowMissingJambOrBlockedPassage() {
        for (Grid closed : new Grid[] { (x, y, z) -> wall(x, y, z) || x == 0 && y == 7 && Math.abs(z) < 2,
            (x, y, z) -> wall(x, y, z) && z >= -1, (x, y, z) -> wall(x, y, z) || x == -1 && y == 8 && z == 1 }) {
            assertFalse(scan(closed, 1.45, 26, 59, Cutaway.NONE).hides(0, 12, 2));
        }
    }
}
