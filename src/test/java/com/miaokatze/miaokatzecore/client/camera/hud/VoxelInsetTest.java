// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class VoxelInsetTest {

    // Ground-plane direction towards the eye, in fifths. The oblique pitch has sin=5/13 and cos=12/13.
    private static final int[][] HEADINGS = { { 3, 4 }, { 4, -3 }, { -3, -4 }, { -4, 3 } };
    private static final double OBLIQUE = Math.atan2(5, 12);
    private static final double TOP = Math.PI / 2;

    @Test
    void obliquePixelsMatchIndependentBoxRayOracleInEveryQuadrantAndBothDrawOrders() {
        int width = 33, height = 25;
        double zoom = 7.125;
        // Off-grid focus keeps the sample rays away from ambiguous shared edges.
        double[] focus = { 10.137, 6.217, -8.193 };
        for (int[] heading : HEADINGS) {
            int x = heading[0], z = heading[1];
            int sx = Integer.signum(x), sz = Integer.signum(z);
            int[][] cubes = { { 10, 6, -8 }, { 10 + sx, 7, -8 + sz }, { 10 - sx, 6, -8 + sz } };
            double[] right = { z / 5.0, 0, -x / 5.0 };
            double[] down = { x / 13.0, -12 / 13.0, z / 13.0 };
            double[] ray = { 12 * x / 65.0, 5 / 13.0, 12 * z / 65.0 };
            for (int order = 0; order < 2; order++) {
                VoxelInset inset = new VoxelInset(width, height);
                int[] pixels = new int[width * height];
                inset.begin(pixels, focus[0], focus[1], focus[2], zoom, Math.atan2(x, z), OBLIQUE);
                for (int i = 0; i < cubes.length; i++) {
                    int id = order == 0 ? i : cubes.length - 1 - i;
                    int[] c = cubes[id];
                    inset.cube(id, c[0], c[1], c[2], 0x80 << (16 - 8 * id));
                }
                int overlaps = 0;
                int[] visible = new int[cubes.length], faces = new int[3];
                for (int py = 0; py < height; py++) {
                    for (int px = 0; px < width; px++) {
                        double u = (px + .5 - width * .5) / zoom, v = (py + .5 - height * .5) / zoom;
                        double[] origin = new double[3];
                        for (int axis = 0; axis < 3; axis++) {
                            origin[axis] = focus[axis] + u * right[axis] + v * down[axis];
                        }
                        int winner = -1, color = 0, face = -1, hits = 0;
                        double best = Double.NEGATIVE_INFINITY;
                        for (int id = 0; id < cubes.length; id++) {
                            Hit hit = intersect(origin, ray, cubes[id]);
                            if (hit == null) continue;
                            hits++;
                            if (hit.exit <= best) continue;
                            best = hit.exit;
                            winner = id;
                            face = hit.face;
                            // Primary value 128: exact face intensities for X, Y, Z at an unoutlined scale.
                            int intensity = face == 0 ? 88 : face == 1 ? 128 : 106;
                            color = 0xff000000 | (intensity << (16 - 8 * id));
                        }
                        if (hits > 1) overlaps++;
                        if (winner >= 0) {
                            visible[winner]++;
                            faces[face]++;
                        }
                        assertPixel(inset, pixels, width, px, py, winner, color);
                    }
                }
                assertTrue(overlaps > 0, "scene must exercise depth, not just disjoint silhouettes");
                for (int count : visible) assertTrue(count > 0, "each ID must be visible");
                for (int count : faces) assertTrue(count > 0, "each face shade must be visible");
            }
        }
    }

    // Clip a world-space line against all six planes; the greatest exit parameter is nearest the eye.
    private static Hit intersect(double[] origin, double[] ray, int[] cube) {
        double enter = Double.NEGATIVE_INFINITY, exit = Double.POSITIVE_INFINITY;
        int face = -1;
        for (int axis = 0; axis < 3; axis++) {
            double lo = (cube[axis] - .5 - origin[axis]) / ray[axis];
            double hi = (cube[axis] + .5 - origin[axis]) / ray[axis];
            enter = Math.max(enter, Math.min(lo, hi));
            double end = Math.max(lo, hi);
            if (end < exit) {
                exit = end;
                face = axis;
            }
        }
        return enter <= exit ? new Hit(exit, face) : null;
    }

    private static final class Hit {

        final double exit;
        final int face;

        Hit(double exit, int face) {
            this.exit = exit;
            this.face = face;
        }
    }

    @Test
    void topDownColumnShowsOnlyTheHighestCubeAndKeepsItsNeighbourDistinct() {
        int width = 16, height = 12;
        VoxelInset inset = new VoxelInset(width, height);
        int[] pixels = new int[width * height];
        for (boolean nearFirst : new boolean[] { false, true }) {
            inset.begin(pixels, 0, 0, 0, 4, 0, TOP);
            if (!nearFirst) inset.cube(81, 0, -20, 0, 0xef0000);
            inset.cube(23, 0, 40, 0, 0x00ca78);
            if (nearFirst) inset.cube(81, 0, -20, 0, 0xef0000);
            inset.cube(54, 1, 0, 0, 0x735129);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    boolean band = y >= 4 && y < 8;
                    int id = band && x >= 6 && x < 10 ? 23 : band && x >= 10 && x < 14 ? 54 : -1;
                    int color = id == 23 ? 0xff00ca78 : id == 54 ? 0xff735129 : 0;
                    assertPixel(inset, pixels, width, x, y, id, color);
                }
            }
        }
    }

    @Test
    void outlineDarkensTheBorderWithoutChangingItsPick() {
        VoxelInset inset = new VoxelInset(32, 24);
        int[] pixels = new int[32 * 24];
        inset.begin(pixels, 0, 0, 0, 16, 0, TOP);
        inset.cube(0, 0, 0, 0, 0x808080);
        assertPixel(inset, pixels, 32, 7, 12, -1, 0);
        assertPixel(inset, pixels, 32, 8, 12, 0, 0xff595959);
        assertPixel(inset, pixels, 32, 9, 12, 0, 0xff808080);
        assertPixel(inset, pixels, 32, 23, 12, 0, 0xff595959);
        assertPixel(inset, pixels, 32, 24, 12, -1, 0);
    }

    @Test
    void dragUsesIndependentSignedGroundDisplacementsAndRoundsToTheNearestBlock() {
        double zoom = 3.75;
        VoxelInset inset = new VoxelInset(1, 1);
        for (int[] heading : HEADINGS) {
            int x = heading[0], z = heading[1];
            for (double pitch : new double[] { OBLIQUE, TOP }) {
                inset.begin(new int[1], 0, 0, 0, zoom, Math.atan2(x, z), pitch);
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        double u = zoom * (z * dx - x * dz) / 5.0;
                        double v = zoom * (x * dx + z * dz) / (pitch == TOP ? 5.0 : 13.0);
                        assertEquals(u, inset.horizontal(dx, dz), 1e-9);
                        assertEquals(v, inset.vertical(dx, 0, dz), 1e-9);
                        assertEquals(dx, inset.moveX(u, v));
                        assertEquals(dz, inset.moveZ(u, v));
                    }
                }
            }
        }
        inset.begin(new int[1], 0, 0, 0, zoom, 0, TOP);
        assertEquals(0, inset.moveX(.49 * zoom, 0));
        assertEquals(1, inset.moveX(.51 * zoom, 0));
        assertEquals(0, inset.moveZ(0, -.49 * zoom));
        assertEquals(-1, inset.moveZ(0, -.51 * zoom));
    }

    @Test
    void beginClearsColorPickAndDepthWithoutWritingTheOldBuffer() {
        int width = 8;
        VoxelInset inset = new VoxelInset(width, width);
        int[] old = new int[64], next = new int[64];
        inset.begin(old, 0, 0, 0, 4, 0, TOP);
        inset.cube(4, 0, 80, 0, 0xff0000);
        assertPixel(inset, old, width, 4, 4, 4, 0xffff0000);
        inset.begin(old, 0, 0, 0, 4, 0, TOP);
        for (int i = 0; i < old.length; i++) assertPixel(inset, old, width, i % width, i / width, -1, 0);
        inset.cube(7, 0, -80, 0, 0x00ff00);
        assertPixel(inset, old, width, 4, 4, 7, 0xff00ff00);
        int[] saved = old.clone();
        Arrays.fill(next, 0x12345678);
        inset.begin(next, 0, 0, 0, 4, 0, TOP);
        for (int i = 0; i < next.length; i++) assertPixel(inset, next, width, i % width, i / width, -1, 0);
        inset.cube(9, 0, -100, 0, 0x0000ff);
        assertPixel(inset, next, width, 4, 4, 9, 0xff0000ff);
        assertArrayEquals(saved, old);
    }

    @Test
    void cornerClippingAndHalfOpenPicksDoNotWrapIntoAnotherRow() {
        int width = 12, height = 8;
        VoxelInset inset = new VoxelInset(width, height);
        int[] pixels = new int[width * height];
        inset.begin(pixels, .5, 0, 0, 4, 0, TOP);
        for (int i = 0; i < 4; i++) {
            inset.cube(i, (i & 1) == 0 ? -1 : 2, 0, i < 2 ? -1 : 1, 0x202020 + i);
        }
        for (int sign : new int[] { -1, 1 }) {
            inset.cube(100, sign * 100, 1, 0, 0xff0000);
            inset.cube(100, 0, 1, sign * 100, 0xff0000);
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int id = (x < 2 || x >= 10) && (y < 2 || y >= 6) ? (y >= 6 ? 2 : 0) + (x >= 10 ? 1 : 0) : -1;
                assertPixel(inset, pixels, width, x, y, id, id == -1 ? 0 : 0xff202020 + id);
            }
        }
        assertEquals(-1, inset.pick(-1, 1));
        assertEquals(-1, inset.pick(width, 0));
        assertEquals(-1, inset.pick(0, -1));
        assertEquals(-1, inset.pick(1, height));
        assertEquals(-1, inset.pick(Integer.MIN_VALUE, 0));
        assertEquals(-1, inset.pick(0, Integer.MAX_VALUE));
    }

    @Test
    void rejectsUnsupportedImageSizesBufferLengthsAndZooms() {
        for (int n : new int[] { -1, 0, 1025 }) {
            assertThrows(IllegalArgumentException.class, () -> new VoxelInset(n, 1));
            assertThrows(IllegalArgumentException.class, () -> new VoxelInset(1, n));
        }
        assertEquals(-1, new VoxelInset(1024, 1).pick(1023, 0));
        assertEquals(-1, new VoxelInset(1, 1024).pick(0, 1023));
        VoxelInset inset = new VoxelInset(1, 1);
        for (double zoom : new double[] { -1, 0, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY }) {
            assertThrows(IllegalArgumentException.class, () -> inset.begin(new int[1], 0, 0, 0, zoom, 0, TOP));
        }
        for (double pitch : new double[] { 0, -.1, Math.PI, Double.NaN }) {
            assertThrows(IllegalArgumentException.class, () -> inset.begin(new int[1], 0, 0, 0, 1, 0, pitch));
        }
        assertThrows(IllegalArgumentException.class, () -> inset.begin(new int[0], 0, 0, 0, 1, 0, TOP));
        assertThrows(IllegalArgumentException.class, () -> inset.begin(new int[2], 0, 0, 0, 1, 0, TOP));
    }

    private static void assertPixel(VoxelInset inset, int[] pixels, int width, int x, int y, int id, int argb) {
        String xy = "pixel (" + x + ", " + y + ")";
        assertEquals(id, inset.pick(x, y), xy + " pick");
        assertEquals(argb, pixels[y * width + x], xy + " ARGB");
    }
}
