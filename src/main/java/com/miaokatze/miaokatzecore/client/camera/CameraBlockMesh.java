// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Consumer;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.MinecraftForgeClient;

import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteDisplayList;
import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteRenderScope;

/** Native block submissions shared by inset sections and the camera's translucent roof. Render thread only. */
public final class CameraBlockMesh {

    private final WorldClient world;
    private final RenderBlocks renderer;
    private final int pass, x, y, z;
    private final Map<Block, double[]> original = new IdentityHashMap<>();
    private MiaoVisonLiteDisplayList mesh;
    private Tessellator tess;
    private boolean rendered;

    private CameraBlockMesh(WorldClient world, int pass, int x, int y, int z) {
        this.world = world;
        renderer = new RenderBlocks(world);
        this.pass = pass;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static MiaoVisonLiteDisplayList compile(Minecraft mc, WorldClient world, int pass, int x, int y, int z,
        Consumer<CameraBlockMesh> emit) {
        CameraBlockMesh batch = new CameraBlockMesh(world, pass, x, y, z);
        MiaoVisonLiteRenderScope.ClientTessState caller;
        try {
            caller = new MiaoVisonLiteRenderScope.ClientTessState(Tessellator.instance);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot isolate camera tessellation", failure);
        }
        int oldPass = MinecraftForgeClient.getRenderPass();
        boolean retained = false;
        try {
            try {
                mc.getTextureManager()
                    .bindTexture(TextureMap.locationBlocksTexture);
                ForgeHooksClient.setRenderPass(pass);
                emit.accept(batch);
                if (batch.tess != null) batch.tess.draw();
            } finally {
                try {
                    if (batch.mesh != null) batch.mesh.finish();
                } finally {
                    batch.restore(oldPass, caller);
                }
            }
            retained = batch.rendered;
            return retained ? batch.mesh : null;
        } finally {
            if (!retained && batch.mesh != null) batch.mesh.close();
        }
    }

    public void block(Block block, int bx, int by, int bz) {
        if (block.isAir(world, bx, by, bz) || block.getRenderType() < 0 || !block.canRenderInPass(pass)) return;
        if (tess == null) {
            mesh = MiaoVisonLiteDisplayList.allocate();
            if (mesh == null) throw new IllegalStateException("Camera terrain display list unavailable");
            mesh.begin();
            // Angelica selects the capture tessellator when it opens this list.
            tess = Tessellator.instance;
            tess.startDrawingQuads();
            tess.setTranslation(-x, -y, -z);
        }
        original.computeIfAbsent(
            block,
            value -> new double[] { value.getBlockBoundsMinX(), value.getBlockBoundsMinY(), value.getBlockBoundsMinZ(),
                value.getBlockBoundsMaxX(), value.getBlockBoundsMaxY(), value.getBlockBoundsMaxZ() });
        rendered |= renderer.renderBlockByRenderType(block, bx, by, bz);
    }

    private void restore(int oldPass, MiaoVisonLiteRenderScope.ClientTessState caller) {
        ForgeHooksClient.setRenderPass(oldPass);
        original.forEach((block, b) -> {
            block.setBlockBounds((float) b[0], (float) b[1], (float) b[2], (float) b[3], (float) b[4], (float) b[5]);
            MiaoVisonLiteRenderScope.releaseNativeContext(block);
        });
        try {
            caller.restore();
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException("Cannot restore camera tessellation", failure);
        }
    }
}
