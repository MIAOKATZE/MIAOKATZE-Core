// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaomodel;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.VertexFormat;

class StructureMeshTest {

    private static IVertexArrayObject vao(List<String> calls, String... failures) {
        return (IVertexArrayObject) Proxy.newProxyInstance(
            IVertexArrayObject.class.getClassLoader(),
            new Class<?>[] { IVertexArrayObject.class },
            (proxy, method, args) -> {
                String name = method.getName();
                calls.add(name);
                if (Arrays.asList(failures)
                    .contains(name)) throw new IllegalArgumentException(name);
                return null;
            });
    }

    @Test
    void unbindAfterFailedVertexSetup() {
        List<String> calls = new ArrayList<>();
        try (StructureMesh mesh = new StructureMesh(vao(calls, "bind"))) {
            assertThrows(IllegalArgumentException.class, mesh::draw);
        }
        assertEquals(Arrays.asList("bind", "unbind", "delete"), calls);
    }

    @Test
    void unbindOnFailedDrawAndRetireEvenWhenDeleteThrows() {
        List<String> calls = new ArrayList<>();
        StructureMesh mesh = new StructureMesh(vao(calls, "draw", "delete"));
        assertThrows(IllegalArgumentException.class, mesh::draw);
        assertThrows(IllegalArgumentException.class, mesh::close);
        mesh.close();
        assertThrows(IllegalStateException.class, mesh::draw);
        assertEquals(Arrays.asList("bind", "draw", "unbind", "delete"), calls);
    }

    @Test
    void equalFinalStreamsShareOneUploadUntilLastLease() {
        VertexFormat format = new VertexFormat();
        List<String> calls = new ArrayList<>();
        ByteBuffer data = ByteBuffer.wrap(new byte[] { 1, 2, 3, 4 });
        data.position(2);
        long uploads = StructureMesh.uploads, bytes = StructureMesh.capturedBytes;
        long live = StructureMesh.liveCaptures, resident = StructureMesh.liveCaptureBytes;
        try (StructureMesh a = StructureMesh.share(format, 4, data, () -> vao(calls));
            StructureMesh b = StructureMesh.share(format, 4, data.asReadOnlyBuffer(), () -> fail())) {
            assertEquals(2, data.position());
            assertEquals(uploads + 1, StructureMesh.uploads);
            assertEquals(bytes + 4, StructureMesh.capturedBytes);
            a.close();
            a.draw();
            assertTrue(a.empty());
            assertFalse(b.empty());
            b.draw();
            assertEquals(live + 1, StructureMesh.liveCaptures);
            assertEquals(resident + 4, StructureMesh.liveCaptureBytes);
            assertEquals(Arrays.asList("bind", "draw", "unbind"), calls);
            data.put(0, (byte) 0);
            try (StructureMesh changed = StructureMesh.share(format, 4, data, () -> vao(calls));
                StructureMesh otherMode = StructureMesh.share(format, 7, data, () -> vao(calls));
                StructureMesh otherFormat = StructureMesh.share(new VertexFormat(), 4, data, () -> vao(calls))) {
                assertEquals(live + 4, StructureMesh.liveCaptures);
            }
        }
        assertEquals(Arrays.asList("bind", "draw", "unbind", "delete", "delete", "delete", "delete"), calls);
        assertEquals(live, StructureMesh.liveCaptures);
        assertEquals(resident, StructureMesh.liveCaptureBytes);
    }

    @Test
    void emptyAndFailedUploadsLeaveNoEntryAndRollbackDrainsAfterFailedDelete() {
        List<String> calls = new ArrayList<>();
        ByteBuffer data = ByteBuffer.wrap(new byte[] { 1 });
        long uploads = StructureMesh.uploads, live = StructureMesh.liveCaptures;
        StructureMesh empty = StructureMesh.share(null, 4, ByteBuffer.allocate(0), () -> fail());
        assertTrue(empty.empty());
        empty.draw();
        IllegalStateException error = assertThrows(
            IllegalStateException.class,
            () -> StructureMesh.share(null, 4, data, () -> { throw new IllegalStateException(); }));
        assertEquals(uploads, StructureMesh.uploads);
        StructureMesh a = StructureMesh.share(null, 4, data, () -> vao(calls, "delete"));
        StructureMesh b = StructureMesh.share(null, 7, data, () -> vao(calls));
        StructureMesh.rollback(Arrays.asList(empty, a, null, b), error);
        assertEquals(1, error.getSuppressed().length);
        assertEquals(live, StructureMesh.liveCaptures);
        try (StructureMesh replacement = StructureMesh.share(null, 4, data, () -> vao(calls))) {
            a.close();
            assertEquals(live + 1, StructureMesh.liveCaptures);
        }
        assertEquals(Arrays.asList("delete", "delete", "delete"), calls);
        assertEquals(live, StructureMesh.liveCaptures);
    }
}
