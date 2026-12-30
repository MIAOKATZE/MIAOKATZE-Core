// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaomodel;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.client.miaomodel.MiaoStructureAnimation.Models;

class MiaoStructureAnimationTest {

    @Test
    void faceColorMatchesTheSixNativeBlockDirections() {
        for (int sign : new int[] { -1, 1 }) {
            assertEquals(.6F, MiaoStructureAnimation.shade(sign, 0, 0), .00001F);
            assertEquals(.8F, MiaoStructureAnimation.shade(0, 0, sign), .00001F);
            assertEquals(sign < 0 ? .5F : 1F, MiaoStructureAnimation.shade(0, sign, 0), .00001F);
        }
    }

    @Test
    void borrowersAndLeasesShareOneGenerationAndRecoverFromColdFailure() {
        List<Object> released = new ArrayList<>();
        Models<String, Object> models = new Models<>(1, released::add);
        long generation = models.generation();
        assertThrows(
            IllegalArgumentException.class,
            () -> models.getOrLoad("first", key -> { throw new IllegalArgumentException(key); }));
        assertFalse(models.contains("first"));
        Object first = models.getOrLoad("first", key -> new Object());
        try (ModelInstance<Object, String> lease = models.acquire("first", () -> fail("rebuilt"))) {
            assertSame(first, lease.resource());
            assertSame(first, models.getOrLoad("first", key -> fail("rebuilt")));
            models.getOrLoad("next", key -> new Object());
            assertEquals(generation, models.generation());
            assertTrue(released.isEmpty());
            assertSame(first, lease.resource());
            models.clear();
            assertFalse(lease.valid());
            assertNotEquals(generation, models.generation());
        }
        assertEquals(2, released.size());
        assertTrue(released.contains(first));
    }
}
