// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.texture.TextureMap;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.api.camera.Cutaway;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Window;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.client.camera.CameraBlockMesh;
import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteComposite;
import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteDisplayList;
import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteRenderScope;

/** Preserve the roof's actual texture after the opaque pass, without writing depth over the room or previews. */
final class RoofOverlay {

    private static final float OPACITY = .32f;
    private Cutaway geometry = Cutaway.NONE;
    private boolean unavailable;
    private final MiaoVisonLiteComposite surface = new MiaoVisonLiteComposite();
    private MiaoVisonLiteDisplayList mesh, translucent;
    private boolean dirty, warned;
    private int x, y, z;

    void clear() {
        discardGeometry();
        surface.close();
    }

    private void discardGeometry() {
        if (mesh != null) mesh.close();
        if (translucent != null) translucent.close();
        mesh = translucent = null;
        geometry = Cutaway.NONE;
        unavailable = false;
        dirty = false;
    }

    void changed(int x0, int y0, int z0, int x1, int y1, int z1) {
        if (!dirty) dirty = touches(geometry, x0, y0, z0, x1, y1, z1);
    }

    static boolean touches(Cutaway geometry, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int i = 0; i < geometry.size(); i++) {
            Window w = geometry.window(i);
            // Include one neighbour for face visibility, connected textures and light.
            if (x1 >= w.minX - 1 && x0 <= w.maxX
                && y1 >= w.minY - 1
                && y0 <= w.maxY
                && z1 >= w.minZ - 1
                && z0 <= w.maxZ) return true;
        }
        return false;
    }

    HeightSlice prepare(Minecraft mc, HeightSlice slice) {
        Cutaway next = slice.cutaway();
        if (!dirty && next.equals(geometry)) return unavailable ? slice.withoutRoofs() : slice;
        discardGeometry();
        geometry = next;
        if (next.size() != 0) {
            Window w = next.window(0);
            x = w.minX;
            y = w.minY;
            z = w.minZ;
            try (MiaoVisonLiteRenderScope ignored = MiaoVisonLiteRenderScope.enter()) {
                if (MiaoVisonLiteComposite.supported()) {
                    mesh = CameraBlockMesh.compile(mc, mc.theWorld, 0, x, y, z, batch -> emit(mc.theWorld, batch));
                    translucent = CameraBlockMesh
                        .compile(mc, mc.theWorld, 1, x, y, z, batch -> emit(mc.theWorld, batch));
                }
            } catch (RuntimeException | LinkageError failure) {
                discardGeometry();
                geometry = next;
                if (!warned) org.apache.logging.log4j.LogManager.getLogger("WorldCameras")
                    .warn("Cannot draw the roof reference, keeping the roof solid", failure);
                warned = true;
            }
            // A missing native renderer must leave solid roofing in both the image and the pick mask.
            unavailable = mesh == null && translucent == null;
        }
        if (mesh == null && translucent == null) surface.close();
        return unavailable ? slice.withoutRoofs() : slice;
    }

    private void emit(WorldClient world, CameraBlockMesh batch) {
        for (int i = 0; i < geometry.size(); i++) {
            Window w = geometry.window(i);
            // Surveyed roofs are stationary rectangles of at most 13 x 13 x 4 blocks.
            for (int by = w.minY; by < w.maxY; by++)
                for (int bz = w.minZ; bz < w.maxZ; bz++) for (int bx = w.minX; bx < w.maxX; bx++) {
                    if (!owns(geometry, i, bx, by, bz) || !world.blockExists(bx, by, bz)) continue;
                    Block block = world.getBlock(bx, by, bz);
                    if (block.isOpaqueCube() || RoofShape.glass(block)
                        || RoofShape.partial(block) && !block.hasTileEntity(world.getBlockMetadata(bx, by, bz)))
                        batch.block(block, bx, by, bz);
                }
        }
    }

    /** The player and the work target may share a roof. Blend a face once, with kept cells taking priority. */
    static boolean owns(Cutaway cut, int index, int x, int y, int z) {
        if (!cut.hides(x, y, z)) return false;
        for (int i = 0; i < index; i++) if (cut.window(i)
            .contains(x, y, z)) return false;
        return true;
    }

    void draw(Minecraft mc, float partial, double px, double py, double pz) {
        if (mesh == null && translucent == null || unavailable) return;
        try (MiaoVisonLiteRenderScope scope = MiaoVisonLiteRenderScope.enter()) {
            if (!surface.begin(mc.displayWidth, mc.displayHeight)) {
                unavailable = true;
                if (!warned) org.apache.logging.log4j.LogManager.getLogger("WorldCameras")
                    .warn(surface.failure());
                warned = true;
                return;
            }
            mc.entityRenderer.enableLightmap(partial);
            mc.getTextureManager()
                .bindTexture(TextureMap.locationBlocksTexture);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glTranslated(x - px, y - py, z - pz);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glCullFace(GL11.GL_BACK);
            MiaoVisonLiteComposite.nativePass(0);
            if (mesh != null) mesh.draw();
            if (translucent != null) {
                MiaoVisonLiteComposite.nativePass(1);
                translucent.draw();
            }
            surface.composite(scope, OPACITY);
        }
    }
}
