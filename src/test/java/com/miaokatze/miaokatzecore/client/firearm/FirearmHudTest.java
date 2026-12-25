// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.firearm;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.firearm.ShotSpread;

class FirearmHudTest {

    @Property
    void filledSegmentsMatchUncompressedAmmunition(@ForAll @IntRange(min = 1) int capacity,
        @ForAll @IntRange(min = 0) int rounds) {
        int cells = Math.min(28, capacity);
        int expected = 0;
        for (int i = 0; i < cells; i++) if ((long) i * capacity < (long) rounds * cells) expected++;
        assertEquals(expected, FirearmHud.segments(capacity, rounds));
    }

    @Property
    void aWarningLivesForOneBand(@ForAll @IntRange(min = 1, max = 10000) int threshold) {
        FirearmHud.Warning timer = new FirearmHud.Warning();
        timer.update(1, threshold + 1, threshold);
        assertTrue(Float.isInfinite(timer.age(1, 0)));
        timer.update(2, threshold, threshold);
        timer.update(5, 1, threshold);
        assertEquals(3.5f, timer.age(5, .5f));
        timer.update(32, 1, threshold);
        assertEquals(FirearmHud.Warning.DURATION, timer.age(32, 0));
        timer.update(33, 0, threshold);
        assertEquals(0, timer.age(33, 0));
        timer.update(34, 1, threshold);
        assertEquals(0, timer.age(34, 0));
        timer.clear();
        assertTrue(Float.isInfinite(timer.age(34, 0)));
    }

    @Property
    void projectionMapsHalfFovToViewportEdge(@ForAll @IntRange(min = 1, max = 179) int fov,
        @ForAll @IntRange(min = 1, max = 8192) int height) {
        assertEquals(height * .5, ShotSpread.radius(fov * .5, height, fov), 1e-8);
    }

    @Property
    void paidShotFitsProjectedCone(@ForAll long seed, @ForAll @IntRange(min = 0, max = 89) int angle) {
        java.util.Random random = new java.util.Random(seed);
        net.minecraft.util.Vec3 look = net.minecraft.util.Vec3.createVectorHelper(0, 1, 0);
        net.minecraft.util.Vec3 ray = ShotSpread.direction(look, random, angle);
        assertTrue(ray.yCoord >= Math.cos(Math.toRadians(angle)) - 1e-6);
        assertEquals(1, ray.lengthVector(), 1e-6);
        assertEquals(2, ShotSpread.angle(2, .25f, 0, 3));
        assertEquals(.25, ShotSpread.angle(2, .25f, 1, 3));
        assertTrue(ShotSpread.angle(2, .25f, .5f, 0) >= ShotSpread.angle(2, .25f, .5f, 2));
    }

    @Test
    void focusNarrowsAndRecoilSettles() {
        assertEquals(8, FirearmHud.gap(0, 0));
        assertEquals(5, FirearmHud.gap(0, Float.POSITIVE_INFINITY));
        for (int t = 0; t < 20; t++) {
            assertEquals(2, FirearmHud.gap(1, t));
            assertTrue(FirearmHud.gap(.35f, t) >= FirearmHud.gap(.35f, t + 1));
        }
    }
}
