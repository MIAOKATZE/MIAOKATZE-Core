// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaomodel;

import java.nio.FloatBuffer;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureMap;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import com.gtnewhorizon.gtnhlib.client.model.ModelISBRH;
import com.gtnewhorizon.gtnhlib.client.renderer.cel.api.util.NormI8;
import com.gtnewhorizon.gtnhlib.client.renderer.vertex.DefaultVertexFormat;

import gregtech.common.render.RenderInit;

/** GTNHLib block vertices with baked face colors, drawn in the caller's view matrix. */
public final class MiaoStructureAnimation implements AutoCloseable {

    public enum Layer {
        OPAQUE,
        CUTOUT,
        TRANSLUCENT,
        ADDITIVE
    }

    public static long draws, modelBuilds;

    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private Layer current;

    /** For authored surfaces. RenderBlocks already emits native face colors. */
    public static float shade(float x, float y, float z) {
        return ModelISBRH.diffuseLight(NormI8.pack(x, y, z));
    }

    /** Capture on a model miss, before opening a draw batch. */
    public static StructureMesh capture(Runnable emit) {
        return StructureMesh.capture(DefaultVertexFormat.POSITION_TEXTURE_COLOR, emit);
    }

    public static MiaoStructureAnimation begin() {
        return new MiaoStructureAnimation();
    }

    private MiaoStructureAnimation() {
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_POLYGON_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_TRANSFORM_BIT
                | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(TextureMap.locationBlocksTexture);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    public void render(StructureMesh mesh, Matrix4fc pose, Layer layer) {
        if (mesh.empty()) return;
        if (layer != current) {
            boolean additive = layer == Layer.ADDITIVE;
            boolean blend = additive || layer == Layer.TRANSLUCENT;
            GL11.glDepthMask(!blend);
            GL11.glAlphaFunc(GL11.GL_GREATER, layer == Layer.CUTOUT ? .5F : .01F);
            if (blend) {
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, additive ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA);
            } else GL11.glDisable(GL11.GL_BLEND);
            if (additive) {
                GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
                GL11.glPolygonOffset(-1, -1);
            } else GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
            current = layer;
        }
        GL11.glPushMatrix();
        try {
            GL11.glMultMatrix(pose.get(MATRIX));
            mesh.draw();
            draws++;
        } finally {
            GL11.glPopMatrix();
        }
    }

    @Override
    public void close() {
        GL11.glPopAttrib();
    }

    /** Append a local rotation about a unit axis, in radians. */
    public static Matrix4f rotate(Matrix4f pose, double[] pivot, double[] axis, double radians) {
        float x = (float) pivot[0], y = (float) pivot[1], z = (float) pivot[2];
        return pose.translate(x, y, z)
            .rotate((float) radians, (float) axis[0], (float) axis[1], (float) axis[2])
            .translate(-x, -y, -z);
    }

    public static Matrix4f translate(Matrix4f pose, double[] axis, double distance) {
        return pose.translate((float) (axis[0] * distance), (float) (axis[1] * distance), (float) (axis[2] * distance));
    }

    /** Long-lived client catalogue. Keys must include the material, geometry, layer and layout variant. */
    public static final class Models<K, V> {

        private final ModelCache<K, V> cache;

        /** Register one catalogue per renderer, never per tile. Atlas changes invalidate even leased UVs. */
        public Models(int capacity, Consumer<V> release) {
            cache = new ModelCache<>(capacity, release);
            RenderInit.onAtlasStitched(this::clear);
        }

        public boolean contains(K key) {
            return cache.get(key) != null;
        }

        /** Also invalidates instance-owned native captures which depend on the same atlas. */
        public long generation() {
            return cache.generation();
        }

        /** Borrow through the next draw only. Acquire a lease to retain a model across cache mutations. */
        public <E extends Exception> V getOrLoad(K key, ModelCache.Loader<K, V, E> loader) throws E {
            return cache.getOrLoad(key, k -> {
                V value = loader.load(k);
                modelBuilds++;
                return value;
            });
        }

        /** The caller closes its lease on removal or rebinding. Only a miss consumes a build. */
        public ModelInstance<V, K> acquire(K key, Supplier<V> build) {
            getOrLoad(key, k -> build.get());
            return cache.instance(key, () -> key);
        }

        public void clear() {
            cache.clear();
        }
    }
}
