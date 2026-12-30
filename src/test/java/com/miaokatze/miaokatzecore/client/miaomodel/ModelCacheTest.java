// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaomodel;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

class ModelCacheTest {

    @Test
    void boundedAccessOrderAndUniqueOwnership() {
        Random random = new Random(5823);
        for (int limit = 1; limit <= 16; limit++) {
            Set<Object> live = new HashSet<>();
            ModelCache<Integer, Object> cache = new ModelCache<>(limit, item -> assertTrue(live.remove(item)));
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < 1024; i++) {
                Integer key = random.nextInt(32);
                assertEquals(order.remove(key), cache.get(key) != null);
                Object item = cache.getOrLoad(key, k -> {
                    Object created = new Object();
                    live.add(created);
                    return created;
                });
                assertTrue(live.contains(item));
                cache.put(key, item);
                order.add(key);
                if (order.size() > limit) assertNull(cache.get(order.remove(0)));
                assertEquals(order.size(), cache.size());
                assertEquals(order.size(), live.size());
            }
            cache.clear();
            cache.clear();
            assertTrue(live.isEmpty());
        }
    }

    @Test
    void failedRefreshPreservesLastGoodUntilRetry() {
        List<String> released = new ArrayList<>();
        ModelCache<Integer, String> cache = new ModelCache<>(1, released::add);
        cache.put(1, "old");
        cache.invalidateAll();
        assertThrows(IOException.class, () -> cache.getOrLoad(1, key -> { throw new IOException(); }));
        assertEquals("old", cache.getOrLoad(1, key -> fail()));
        assertTrue(released.isEmpty());
        cache.invalidateAll();
        assertEquals("new", cache.getOrLoad(1, key -> "new"));
        assertEquals("old", released.get(0));
        assertTrue(cache.invalidate(1));
        assertFalse(cache.invalidate(1));
        assertEquals(2, released.size());
    }

    @Test
    void oneFaultyReleaseDoesNotLeakRemainingResources() {
        ModelCache<Integer, Integer> cache = new ModelCache<>(2, value -> { throw new IllegalStateException(); });
        cache.put(1, 1);
        cache.put(2, 2);
        assertEquals(1, assertThrows(IllegalStateException.class, cache::clear).getSuppressed().length);
        assertEquals(0, cache.size());
    }

    @Test
    void pinsOccupyOnlyLoadedSlotsAndNeverEvictTheNewBorrow() {
        for (int pins : new int[] { 0, 1, 2, 16 }) {
            List<Integer> released = new ArrayList<>();
            ModelCache<Integer, Integer> cache = new ModelCache<>(16, released::add, value -> value < pins);
            for (int i = 0; i < 16; i++) cache.put(i, i);
            assertTrue(released.isEmpty());
            assertEquals(
                16,
                cache.getOrLoad(16, key -> key)
                    .intValue());
            assertEquals(16, cache.size());
            assertEquals(
                16,
                cache.get(16)
                    .intValue());
            assertEquals(
                pins % 16,
                released.get(0)
                    .intValue());
            cache.clear();
            assertEquals(17, new HashSet<>(released).size());
        }
    }
}
