// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaomodel;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import com.gtnewhorizon.gtnhlib.client.renderer.DirectTessellator;
import com.gtnewhorizon.gtnhlib.client.renderer.TessellatorManager;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.VertexBufferType;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.VertexFormat;

/** Render-thread lease on an immutable GTNHLib vertex array. */
public final class StructureMesh implements AutoCloseable {

    /** Count each physical upload once regardless of how many machines share it. */
    public static long uploads, capturedBytes;
    static long liveCaptures, liveCaptureBytes;

    private static final Map<Content, ModelCache.Entry<IVertexArrayObject>> CAPTURES = new HashMap<>();
    private static final StructureMesh EMPTY = new StructureMesh(null, null);
    private final ModelInstance<IVertexArrayObject, Content> lease;
    private IVertexArrayObject array;

    StructureMesh(IVertexArrayObject array) {
        this(Objects.requireNonNull(array), null);
    }

    private StructureMesh(IVertexArrayObject array, ModelInstance<IVertexArrayObject, Content> lease) {
        this.array = array;
        this.lease = lease;
    }

    static StructureMesh capture(VertexFormat format, Runnable emit) {
        int depth = TessellatorManager.getDirectCaptureDepth();
        DirectTessellator tess = DirectTessellator.startCapturing(format);
        try {
            tess.setColorOpaque_F(1, 1, 1);
            emit.run();
            if (TessellatorManager.getDirectCaptureDepth() != depth + 1)
                throw new IllegalStateException("Unbalanced structure capture");
            return share(
                format,
                tess.getDrawMode(),
                tess.getWriteBuffer(),
                () -> tess.uploadToVBO(VertexBufferType.IMMUTABLE));
        } finally {
            while (TessellatorManager.getDirectCaptureDepth() > depth) DirectTessellator.stopCapturing();
        }
    }

    // A second index of live allocations only. The owning model catalogues control eviction and atlas reload.
    static StructureMesh share(VertexFormat format, int mode, ByteBuffer vertices,
        Supplier<IVertexArrayObject> upload) {
        int bytes = vertices.limit();
        if (bytes == 0) return EMPTY;
        Content key = new Content(format, mode, vertices);
        ModelCache.Entry<IVertexArrayObject> entry = CAPTURES.computeIfAbsent(key, ignored -> {
            IVertexArrayObject array = Objects.requireNonNull(upload.get());
            uploads++;
            capturedBytes += bytes;
            liveCaptures++;
            liveCaptureBytes += bytes;
            return new ModelCache.Entry<>(array, 0);
        });
        return new StructureMesh(entry.value, new ModelInstance<>(entry, key, () -> {
            if (entry.references != 0) return;
            CAPTURES.remove(key, entry);
            liveCaptures--;
            liveCaptureBytes -= bytes;
            entry.value.delete();
        }));
    }

    private static final class Content {

        private final VertexFormat format;
        private final int mode;
        private final byte[] digest;

        Content(VertexFormat format, int mode, ByteBuffer vertices) {
            this.format = format;
            this.mode = mode;
            try {
                MessageDigest hash = MessageDigest.getInstance("SHA-256");
                ByteBuffer copy = vertices.duplicate();
                copy.position(0);
                hash.update(copy);
                digest = hash.digest();
            } catch (NoSuchAlgorithmException impossible) {
                throw new IllegalStateException(impossible);
            }
        }

        @Override
        public int hashCode() {
            return 31 * (31 * System.identityHashCode(format) + mode) + Arrays.hashCode(digest);
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Content)) return false;
            Content key = (Content) other;
            return format == key.format && mode == key.mode && Arrays.equals(digest, key.digest);
        }
    }

    public boolean empty() {
        return array == null;
    }

    public void draw() {
        IVertexArrayObject owned = array;
        if (owned == null && (this == EMPTY || lease != null)) return;
        if (owned == null) throw new IllegalStateException("Structure mesh closed");
        try {
            owned.bind();
            owned.draw();
        } finally {
            owned.unbind();
        }
    }

    @Override
    public void close() {
        IVertexArrayObject owned = array;
        array = null;
        if (lease != null) lease.close();
        else if (owned != null) owned.delete();
    }

    public static void rollback(Iterable<StructureMesh> meshes, Throwable primary) {
        for (StructureMesh mesh : meshes) if (mesh != null) try {
            mesh.close();
        } catch (RuntimeException | Error failure) {
            if (failure != primary) primary.addSuppressed(failure);
        }
    }
}
