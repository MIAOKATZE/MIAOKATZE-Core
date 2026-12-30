// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaomodel;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.FloatBuffer;
import java.nio.ReadOnlyBufferException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.work.WorkGovernor;

class ModelInstanceTest {

    /** Triangular base and two sliding arms, with a tool socket offset from the second arm. */
    private static final class Rig {

        final FloatBuffer base = FloatBuffer.wrap(new float[] { -1, 0, 0, 2, 0, 0, 0, 1, 0 })
            .asReadOnlyBuffer();

        float socket(Pose pose) {
            return pose.slide + pose.extension + 0.25f;
        }

        void draw(Pose pose, List<String> output, boolean packedTriangles) {
            FloatBuffer vertices = base.asReadOnlyBuffer();
            if (packedTriangles) output.add("steel triangle " + vertices.remaining() / 3);
            else while (vertices.hasRemaining())
                output.add("steel vertex " + vertices.get() + vertices.get() + vertices.get());
            output.add("brass arm " + pose.slide);
            output.add("brass tip " + socket(pose));
        }
    }

    private static final class Pose {

        float slide, extension;
    }

    @Test
    void sharedGeometryPrivatePoseAndLastRelease() {
        List<Rig> released = new ArrayList<>();
        ModelCache<String, Rig> cache = new ModelCache<>(1, released::add);
        Rig rig = cache.getOrLoad("press", k -> new Rig());
        assertSame(rig, cache.getOrLoad("press", k -> fail()));
        assertThrows(ReadOnlyBufferException.class, () -> rig.base.put(0, 8));
        try (ModelInstance<Rig, Pose> a = cache.instance("press", Pose::new);
            ModelInstance<Rig, Pose> b = cache.instance("press", Pose::new)) {
            assertSame(a.resource(), b.resource());
            a.pose().slide = 2;
            a.pose().extension = 3;
            List<String> output = new ArrayList<>();
            a.resource()
                .draw(a.pose(), output, true);
            assertEquals("brass tip 5.25", output.get(2));
            output.clear();
            b.resource()
                .draw(b.pose(), output, false);
            assertEquals("brass tip 0.25", output.get(4));
            cache.put("other", new Rig());
            assertNull(cache.get("press"));
            a.close();
            assertTrue(b.valid());
            assertTrue(released.isEmpty());
        }
        assertEquals(1, released.size());
        assertSame(rig, released.get(0));
        ModelInstance<Rig, Pose> current = cache.instance("other", Pose::new);
        cache.invalidate("other");
        cache.clear();
        assertFalse(current.valid());
        assertThrows(IllegalStateException.class, current::resource);
        current.close();
        assertEquals(2, released.size());
    }

    @Test
    void workerSnapshotCannotOverwriteReplacementOrReload() {
        WorkGovernor governor = new WorkGovernor(1, 64, null, null);
        List<Rig> released = new ArrayList<>();
        ModelCache<String, Rig> cache = new ModelCache<>(2, released::add);
        ModelCache.Ticket<String> old = cache.ticket("press");
        assertNull(cache.ticket("press"));
        try (WorkGovernor.Lease bytes = governor.retain("snapshot", 36)) {
            CompletableFuture<Rig> ready = CompletableFuture.supplyAsync(() -> {
                assertThrows(IllegalStateException.class, () -> cache.current(old));
                return new Rig();
            });
            cache.invalidateAll();
            ModelCache.Ticket<String> fresh = cache.ticket("press");
            Rig current = new Rig();
            assertTrue(cache.publish(fresh, current));
            assertFalse(cache.publish(old, ready.join()));
            assertSame(current, cache.get("press"));
            assertSame(ready.join(), released.get(0));
        }
        assertEquals(0, governor.retainedBytes());
        ModelCache.Ticket<String> cancelled = cache.ticket("press");
        cache.cancel(cancelled);
        assertFalse(cache.current(cancelled));
        List<Rig> retired = new ArrayList<>();
        cache.invalidateAll(retired::add);
        assertSame(cache.get("press"), retired.get(0));
        cache.clear();
        assertEquals(2, released.size());
    }
}
