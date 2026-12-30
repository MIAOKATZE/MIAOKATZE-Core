// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.client.multiplayer.WorldClient;

import org.embeddedt.embeddium.impl.gl.device.RenderDevice;
import org.embeddedt.embeddium.impl.render.chunk.ChunkRenderMatrices;
import org.embeddedt.embeddium.impl.render.chunk.ChunkRenderer;
import org.embeddedt.embeddium.impl.render.chunk.RenderSection;
import org.embeddedt.embeddium.impl.render.chunk.lists.ChunkRenderList;
import org.embeddedt.embeddium.impl.render.chunk.lists.ChunkRenderListIterable;
import org.embeddedt.embeddium.impl.render.chunk.region.RenderRegion;
import org.embeddedt.embeddium.impl.render.viewport.CameraTransform;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.GL43;
import org.lwjgl.opengl.GLContext;

import com.gtnewhorizons.angelica.rendering.celeritas.AngelicaRenderPassConfiguration;
import com.gtnewhorizons.angelica.rendering.celeritas.CeleritasWorldRenderer;
import com.gtnewhorizons.angelica.rendering.celeritas.api.IrisShaderProviderHolder;
import com.miaokatze.miaokatzecore.client.camera.slice.SliceMeshes;
import com.miaokatze.miaokatzecore.client.render.internal.AngelicaFfpBridge;

/** Read-only view of uploaded regions. The renderer still owns all VBOs, programs and batch retirement. */
public final class AngelicaInset extends InsetCamera implements ChunkRenderListIterable {

    public interface Source {

        RenderSection core$section(int x, int y, int z);

        ChunkRenderer core$renderer();
    }

    private final FloatBuffer projection = BufferUtils.createFloatBuffer(16);
    private final FloatBuffer model = BufferUtils.createFloatBuffer(16);
    private final Map<RenderRegion, ChunkRenderList> groups = new IdentityHashMap<>();
    private final List<ChunkRenderList> ordered = new ArrayList<>();
    private final List<ChunkRenderList> reverse = new ArrayList<>();
    private Source source;
    private int count;

    private AngelicaInset() {}

    static InsetCamera createCamera() {
        return AngelicaFfpBridge.isSDLGPU() ? null : new AngelicaInset();
    }

    @Override
    public boolean begin(WorldClient world) {
        close();
        if (!compatible(world)) return false;
        source = (Source) CeleritasWorldRenderer.getInstanceOrNull()
            .getRenderSectionManager();
        return true;
    }

    @Override
    boolean compatible(WorldClient world) {
        CeleritasWorldRenderer host = CeleritasWorldRenderer.getInstanceOrNull();
        if (active || world == null
            || host == null
            || host.getWorld() != world
            || !(host.getRenderSectionManager() instanceof Source)
            || host.getRenderSectionManager()
                .isInShadowPass())
            return false;
        com.gtnewhorizons.angelica.rendering.celeritas.api.IrisShaderProvider shaders = IrisShaderProviderHolder
            .getProvider();
        if (shaders != null && shaders.isShadersEnabled() || !SliceMeshes.fullTerrain()) return false;

        return true;
    }

    private Object geometry(int x, int y, int z) {
        if (source == null) return null;
        RenderSection section = source.core$section(x, y, z);
        return section != null && section.isBuilt()
            && !section.isDisposed()
            && (section.getVisualsServiceFlags() & 1) != 0 ? section : null;
    }

    @Override
    public boolean include(int x, int y, int z) {
        RenderSection section = (RenderSection) geometry(x, y, z);
        if (section == null) return false;
        RenderRegion region = section.getRegion();
        ChunkRenderList list = groups.get(region);
        if (list == null) {
            list = new ChunkRenderList(region);
            groups.put(region, list);
            ordered.add(list);
        }
        list.add(section.getSectionIndex(), section.getVisualsServiceFlags());
        count++;
        return true;
    }

    @Override
    public int sections() {
        return count;
    }

    @Override
    public Iterator<ChunkRenderList> iterator(boolean backwards) {
        if (!backwards) return ordered.iterator();
        if (reverse.size() != ordered.size()) {
            reverse.clear();
            reverse.addAll(ordered);
            Collections.reverse(reverse);
        }
        return reverse.iterator();
    }

    @Override
    public int getNumRegions() {
        return ordered.size();
    }

    @Override
    public ChunkRenderList getRegion(int i) {
        return ordered.get(i);
    }

    @Override
    public void draw(double x, double y, double z, int pass) {
        if (count == 0 || active) return;
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projection);
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, model);
        ChunkRenderMatrices matrices = new ChunkRenderMatrices(projection, model);
        CameraTransform eye = new CameraTransform(x, y, z);
        ChunkRenderer renderer = source.core$renderer();
        try (Bindings bindings = new Bindings()) {
            RenderDevice.enterManagedCode();
            active = true;
            try {
                org.embeddedt.embeddium.impl.gl.device.CommandList commands = RenderDevice.INSTANCE.createCommandList();
                try {
                    if (pass == 0) {
                        renderer.render(matrices, commands, this, AngelicaRenderPassConfiguration.SOLID_PASS, eye, eye);
                        renderer.render(
                            matrices,
                            commands,
                            this,
                            AngelicaRenderPassConfiguration.CUTOUT_MIPPED_PASS,
                            eye,
                            eye);
                    } else renderer
                        .render(matrices, commands, this, AngelicaRenderPassConfiguration.TRANSLUCENT_PASS, eye, eye);
                } finally {
                    commands.flush();
                }
            } finally {
                active = false;
                RenderDevice.exitManagedCode();
            }
        }
    }

    // Angelica's managed device resets indirect draws. Pulled terrain also binds SSBO slot 15.
    private static final class Bindings implements AutoCloseable {

        private final int indirect, generic, storage;
        private final long offset, size;

        Bindings() {
            ContextCapabilities caps = GLContext.getCapabilities();
            indirect = caps.OpenGL40 || caps.GL_ARB_draw_indirect
                ? GL11.glGetInteger(GL40.GL_DRAW_INDIRECT_BUFFER_BINDING)
                : -1;
            boolean ssbo = (caps.OpenGL43 || caps.GL_ARB_shader_storage_buffer_object)
                && GL11.glGetInteger(GL43.GL_MAX_SHADER_STORAGE_BUFFER_BINDINGS) > 15;
            generic = ssbo ? GL11.glGetInteger(GL43.GL_SHADER_STORAGE_BUFFER_BINDING) : -1;
            storage = ssbo ? GL30.glGetInteger(GL43.GL_SHADER_STORAGE_BUFFER_BINDING, 15) : -1;
            offset = storage > 0 ? GL30.glGetInteger(GL43.GL_SHADER_STORAGE_BUFFER_START, 15) : 0;
            size = storage > 0 ? GL30.glGetInteger(GL43.GL_SHADER_STORAGE_BUFFER_SIZE, 15) : 0;
        }

        @Override
        public void close() {
            if (indirect >= 0) GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, indirect);
            if (storage < 0) return;
            if (size > 0) GL30.glBindBufferRange(GL43.GL_SHADER_STORAGE_BUFFER, 15, storage, offset, size);
            else GL30.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, 15, storage);
            GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, generic);
        }
    }

    @Override
    public void close() {
        count = 0;
        groups.clear();
        ordered.clear();
        reverse.clear();
        source = null;
    }
}
