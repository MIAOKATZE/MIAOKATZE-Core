// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.Cutaway;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Focus;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;
import com.miaokatze.miaokatzecore.client.camera.slice.CutawayContracts.Grid;

class ConnectedRoofTest {

    // A vertical view keeps every body ray inside the single centre column at X=Z=0.
    private static Cutaway overhead(Grid grid) {
        CameraBasis axes = new CameraBasis(new CameraPose(.5, 8.6, .5, 26, 90));
        OrthographicProjection lens = new OrthographicProjection(32, 18, 512, .05, 1024);
        HeightSlice slice = new CutawaySurvey(grid, 256, axes, lens, true)
            .scan(new Focus(0, 8, 0), null, false, .5, 8.55, .5);
        assertFalse(slice.hasUpper(), "a small roof cannot lower the world ceiling");
        assertTrue(slice.containsBlock(0, 7, 0) && slice.containsBlock(0, 8, 0));
        return slice.cutaway();
    }

    @Test
    void directHitOnNarrowCourseFadesBothAdjoiningTiers() {
        Cutaway roof = overhead(
            (x, y, z) -> Math.abs(x) <= 3 && Math.abs(z) <= 2 && y == (x < 0 ? 13 : x == 0 ? 15 : 16));
        for (int z = -2; z <= 2; z++) {
            assertTrue(roof.hides(0, 15, z), "centre strip");
            assertTrue(roof.hides(-2, 13, z), "two blocks down");
            assertTrue(roof.hides(2, 16, z), "one block up");
        }
    }

    @Test
    void neitherAnAirGapNorACommonWallConnectsTheNextRoof() {
        Cutaway roof = overhead((x, y, z) -> {
            if (Math.abs(z) > 2) return false;
            if (x == 2) return y >= 7 && y <= 16;
            if (x >= 3 && x <= 5) return y == 16;
            if (x >= -4 && x <= -2) return y == 13;
            return x >= 0 && x <= 1 && y == 15;
        });
        assertTrue(roof.hides(0, 15, 0), "the actual hit must still fade");
        for (int z = -2; z <= 2; z++) {
            assertFalse(roof.hides(-2, 13, z), "open gap at x=-1");
            for (int y = 7; y <= 16; y++) assertFalse(roof.hides(2, y, z), "common wall");
            assertFalse(roof.hides(3, 16, z), "room beyond the wall");
        }
    }

    @Test
    void steppedExpansionStopsAtTheLocalLimitAndDoesNotJumpBetweenMaterials() {
        Grid terraces = (x, y, z) -> Math.abs(z) <= 2 && x >= 0 && x <= 16 && y == (x == 0 ? 12 : 13);
        Cutaway spread = overhead(terraces);
        assertTrue(spread.hides(5, 13, 0));
        assertFalse(spread.hides(6, 13, 0));
        assertFalse(overhead(new Grid() {

            @Override
            public boolean opaque(int x, int y, int z) {
                return terraces.opaque(x, y, z);
            }

            @Override
            public boolean sameRoof(int x, int y, int z, int a, int h, int b) {
                return (x == 0) == (a == 0);
            }
        }).hides(1, 13, 0));
    }

    @Test
    void distantUnconnectedColumnsCannotSustainTheCut() {
        Grid scattered = (x, y, z) -> {
            int a = Math.abs(x), b = Math.abs(z);
            if (y < 14 || y > 18) return false;
            return Math.max(a, b) <= 2 || a == 0 && (b == 4 || b == 9)
                || b == 0 && (a == 4 || a == 9)
                || a == b && (a == 3 || a == 6);
        };
        CameraBasis axes = new CameraBasis(new CameraPose(.5, 8.6, .5, 26, 90));
        OrthographicProjection lens = new OrthographicProjection(32, 18, 512, .05, 1024);
        for (boolean keeping : new boolean[] { false, true }) {
            HeightSlice slice = new CutawaySurvey(scattered, 256, axes, lens, false)
                .scan(new Focus(0, 8, 0), null, keeping);
            assertFalse(slice.hasUpper(), "disconnected outer samples must not count as solid rock");
        }
    }

    @Test
    void nearbyEavesCannotStartExpansionThroughAnOpenSkylight() {
        Cutaway roof = overhead((x, y, z) -> x != 0 && Math.abs(x) <= 3 && Math.abs(z) <= 2 && y == 15);
        assertEquals(0, roof.size(), "clear head and shoulder rays");
    }

    @Test
    void adjoiningOneBlockRisesReachTheThirdCourse() {
        Cutaway roof = overhead((x, y, z) -> x >= 0 && x <= 2 && Math.abs(z) <= 2 && y == 13 + x);
        for (int x = 0; x <= 2; x++) assertTrue(roof.hides(x, 13 + x, 0), "slope at x=" + x);
    }
}
