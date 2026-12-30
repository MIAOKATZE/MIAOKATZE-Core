// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.animation.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;

import org.junit.jupiter.api.Test;

/** Exercise the real vertex stream without starting Minecraft or creating a GL context. */
class BlockMotionRendererTest {

    @Test
    void movementFadesAtBothEndsOfTheView() {
        double[][] distances = { { 0, 0 }, { 1.45, 0 }, { 2.175, .5 }, { 2.9, 1 }, { 40, 1 }, { 44, .5 }, { 48, 0 },
            { 64, 0 } };
        for (double[] pair : distances) {
            assertEquals(pair[1], BlockMotionRenderer.distanceScale(pair[0] * pair[0]), 1E-9);
        }
    }

    @Test
    void sixFacesRemainOutwardWithTheOriginalIconsAndClippedUVs() {
        IIcon[] icons = new IIcon[6];
        for (int i = 0; i < icons.length; i++) icons[i] = new Face(i);
        AxisAlignedBB bottom = AxisAlignedBB.getBoundingBox(-17, 60, 21, -16, 60.5, 22);
        AxisAlignedBB step = AxisAlignedBB.getBoundingBox(-17, 60.5, 21, -16.5, 61, 22);
        BlockMotionSample sample = new BlockMotionSample(
            -17,
            60,
            21,
            0x8ABBCD,
            0xB000F0,
            icons,
            new AxisAlignedBB[] { bottom, step });
        BlockMotionRenderer renderer = new BlockMotionRenderer();
        double[][] rest = capture(renderer, sample);
        assertEquals(16, rest[8][4], 0);
        assertEquals(8, rest[9][4], 0);
        assertEquals(16, rest[9][3], 0);
        assertEquals(0, rest[10][3], 0);
        assertEquals(8, rest[24 + 6][3], 0);
        for (int angle = -30; angle <= 30; angle += 5) {
            assertTrue(sample.motion.sample(.75, angle, 5, -3));
            double[][] moved = capture(renderer, sample);
            for (int i = 0; i < moved.length; i++) {
                assertEquals(rest[i][3], moved[i][3]);
                assertEquals(rest[i][4], moved[i][4]);
                if (i % 4 == 0) outward(moved, i);
            }
            // The upper edge of the base and the lower edge of the step stay welded.
            for (int k = 0; k < 3; k++) assertEquals(moved[4][k], moved[24][k], 1E-9);
        }
    }

    private static double[][] capture(BlockMotionRenderer renderer, BlockMotionSample sample) {
        double[][] points = new double[48][];
        int[] count = { 0 };
        for (int i = 0; i < sample.boxCount(); i++) {
            renderer.emitBox(sample, sample.box(i), (x, y, z, u, v, color, shade) -> {
                int index = count[0]++;
                assertEquals(sample.color, color);
                assertTrue(shade > 0 && shade <= 1);
                double local = u - index / 4 % 6 * 32;
                assertTrue(local >= 0 && local <= 16 && v >= 0 && v <= 16);
                points[index] = new double[] { x, y, z, local, v };
            });
        }
        assertEquals(points.length, count[0]);
        return points;
    }

    // The normal of each quad must point away from the centre of its own child box.
    private static void outward(double[][] points, int i) {
        double[] a = points[i], b = points[i + 1], c = points[i + 2];
        double det = 0;
        int start = i / 24 * 24;
        for (int j = 0; j < 3; j++) {
            int k = (j + 1) % 3, l = (j + 2) % 3;
            double center = (points[start][j] + points[start + 6][j]) * .5;
            double normal = (b[k] - a[k]) * (c[l] - a[l]) - (c[k] - a[k]) * (b[l] - a[l]);
            det += (a[j] - center) * normal;
        }
        assertTrue(det > 0);
    }

    private static final class Face extends TextureAtlasSprite {

        private final int id;

        Face(int id) {
            super("face" + id);
            this.id = id;
        }

        @Override
        public float getInterpolatedU(double u) {
            return (float) (id * 32 + u);
        }

        @Override
        public float getInterpolatedV(double v) {
            return (float) v;
        }
    }
}
