// SPDX-License-Identifier: AGPL-3.0-only
package com.miaokatze.miaokatzecore.client.camera.hud;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.MinecraftForgeClient;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteDisplayList;
import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteRenderScope;

/**
 * Render-thread lease on a loaded 16-cube's local geometry. Each viewport owns its visibility, order and
 * render target. No main-camera draw commands or pass state survive a draw. Release on eviction or atlas reload.
 */
public final class InsetSection implements AutoCloseable {

    public enum Update {
        INITIAL,
        TILE,
        BLOCKS,
        LIGHT,
        UNCHANGED
    }

    private static final Map<WorldClient, Map<Long, Mesh>> WORLDS = new IdentityHashMap<>();
    private WorldClient world;
    private final long key;
    private final Mesh mesh;
    private long observed;

    /** Read an existing section in the client column. Never request missing cubes. */
    public static ExtendedBlockStorage loadedStorage(Chunk chunk, int sectionY) {
        return InsetStorage.read(chunk, sectionY);
    }

    // The world border fits in 22 signed bits per horizontal section index.
    static long key(int x, int y, int z) {
        return ((long) x << 42) | (((long) z & 0x3FFFFFL) << 20) | (y & 0xFFFFFL);
    }

    /** Coordinates are section indices. Vertical indices follow the client world's build height. */
    public InsetSection(WorldClient world, int i, int j, int k) {
        if (world == null || j < 0 || j > (world.getHeight() - 1) >> 4)
            throw new IllegalArgumentException("Invalid inset section");
        this.world = world;
        key = key(i, j, k);
        mesh = WORLDS.computeIfAbsent(world, ignored -> new HashMap<>())
            .computeIfAbsent(key, ignored -> new Mesh(i, j, k));
        mesh.references++;
    }

    /** Tile model changes need not alter the block ID or metadata. Coalesce hints across views. */
    public void tileChanged() {
        if (world != null) mesh.tileUpdate = true;
    }

    /** Only call for a newly visible or notified section. A peer may already have refreshed this mesh. */
    public Update refresh(Minecraft mc, ExtendedBlockStorage layer) {
        if (world == null || world != mc.theWorld) throw new IllegalStateException("Stale inset section");
        // An interrupted scan or capture must never make the old lists look current.
        boolean forced = mesh.tileUpdate;
        mesh.tileUpdate = true;
        Update difference = mesh.compareAndRecord(world, layer);
        Update update = mesh.generation == 0 ? Update.INITIAL : forced ? Update.TILE : difference;
        if (update != Update.UNCHANGED) {
            try (MiaoVisonLiteRenderScope ignored = MiaoVisonLiteRenderScope.enter()) {
                mesh.compile(mc, world, layer);
            }
            mesh.lastUpdate = update;
            mesh.generation++;
        }
        mesh.tileUpdate = false;
        return update;
    }

    Update lastUpdate() {
        return mesh.lastUpdate;
    }

    /** Per-lease change detection also covers a rebuild performed by another viewport. */
    public boolean changed() {
        if (observed == mesh.generation) return false;
        observed = mesh.generation;
        return true;
    }

    public boolean hasPass(int pass) {
        return world != null && (pass == 0 ? mesh.solid : mesh.translucent) != null;
    }

    public boolean draw(double x, double y, double z, int pass) {
        if (!hasPass(pass)) return false;
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(mesh.x - x, mesh.y - y, mesh.z - z);
            (pass == 0 ? mesh.solid : mesh.translucent).draw();
            return true;
        } finally {
            GL11.glPopMatrix();
        }
    }

    @Override
    public void close() {
        if (world == null) return;
        WorldClient owner = world;
        world = null;
        if (--mesh.references != 0) return;
        Map<Long, Mesh> entries = WORLDS.get(owner);
        entries.remove(key);
        if (entries.isEmpty()) WORLDS.remove(owner);
        mesh.close();
    }

    private static final class Mesh implements AutoCloseable {

        final int x, y, z;
        int references;
        boolean tileUpdate;
        long generation;
        Update lastUpdate = Update.INITIAL;

        // One exact snapshot per resident mesh, shared by all views. Include the neighbour halo for
        // ambient occlusion, face selection and grass tint. Never rescan on an unnotified frame.
        final int[] samples = new int[18 * 18 * 18];
        final int[] biomes = new int[18 * 18];

        Update compareAndRecord(WorldClient world, ExtendedBlockStorage own) {
            int difference = 0, cursor = 0;
            for (int dz = -1; dz <= 16; dz++) for (int dx = -1; dx <= 16; dx++) {
                int biome = world.getBiomeGenForCoords(x + dx, z + dz).biomeID;
                if (biomes[cursor] != biome) difference |= 1;
                biomes[cursor++] = biome;
            }
            cursor = 0;
            for (int dy = -1; dy <= 1; dy++) {
                int row = (y >> 4) + dy;
                if (row < 0 || row > (world.getHeight() - 1) >> 4) continue;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    ExtendedBlockStorage blocks = dx == 0 && dy == 0 && dz == 0 ? own
                        : loadedStorage(world.getChunkFromChunkCoords((x >> 4) + dx, (z >> 4) + dz), row);
                    if (blocks == null) {
                        int end = cursor + (dy == 0 ? 16 : 1) * (dx == 0 ? 16 : 1) * (dz == 0 ? 16 : 1);
                        while (cursor < end) {
                            difference |= samples[cursor];
                            samples[cursor++] = 0;
                        }
                        continue;
                    }
                    for (int j = dy < 0 ? 15 : 0; j < (dy > 0 ? 1 : 16); j++)
                        for (int k = dz < 0 ? 15 : 0; k < (dz > 0 ? 1 : 16); k++)
                            for (int i = dx < 0 ? 15 : 0; i < (dx > 0 ? 1 : 16); i++) {
                                int id = Block.getIdFromBlock(blocks.getBlockByExtId(i, j, k));
                                int meta = blocks.getExtBlockMetadata(i, j, k);
                                int light = blocks.getBlocklightArray()
                                    .get(i, j, k);
                                if (blocks.getSkylightArray() != null) light |= blocks.getSkylightArray()
                                    .get(i, j, k) << 4;
                                int sample = id << 4 | meta | light << 24;
                                difference |= samples[cursor] ^ sample;
                                samples[cursor++] = sample;
                            }
                }
            }
            if ((difference & 0xffffff) != 0) return Update.BLOCKS;
            return difference == 0 ? Update.UNCHANGED : Update.LIGHT;
        }

        MiaoVisonLiteDisplayList solid, translucent;

        Mesh(int i, int j, int k) {
            x = i << 4;
            y = j << 4;
            z = k << 4;
        }

        void compile(Minecraft mc, WorldClient world, ExtendedBlockStorage layer) {
            MiaoVisonLiteDisplayList first = compilePass(mc, world, layer, 0);
            try {
                MiaoVisonLiteDisplayList second = compilePass(mc, world, layer, 1);
                close();
                solid = first;
                translucent = second;
            } catch (RuntimeException | Error failure) {
                if (first != null) first.close();
                throw failure;
            }
        }

        private MiaoVisonLiteDisplayList compilePass(Minecraft mc, WorldClient world, ExtendedBlockStorage layer,
            int pass) {
            MiaoVisonLiteDisplayList mesh = null;
            Tessellator tess = null;
            MiaoVisonLiteRenderScope.ClientTessState caller;
            try {
                caller = new MiaoVisonLiteRenderScope.ClientTessState(Tessellator.instance);
            } catch (ReflectiveOperationException failure) {
                throw new IllegalStateException("Cannot isolate inset terrain tessellation", failure);
            }
            Map<Block, double[]> original = new IdentityHashMap<>();
            RenderBlocks renderer = new RenderBlocks(world);
            int oldPass = MinecraftForgeClient.getRenderPass();
            boolean rendered = false, retained = false;
            try {
                mc.getTextureManager()
                    .bindTexture(TextureMap.locationBlocksTexture);
                ForgeHooksClient.setRenderPass(pass);
                for (int ly = 0; ly < 16; ly++) {
                    for (int lz = 0; lz < 16; lz++) {
                        for (int lx = 0; lx < 16; lx++) {
                            Block block = layer.getBlockByExtId(lx, ly, lz);
                            int bx = x + lx, by = y + ly, bz = z + lz;
                            if (block.isAir(world, bx, by, bz) || block.getRenderType() < 0
                                || !block.canRenderInPass(pass)) continue;
                            if (tess == null) {
                                mesh = MiaoVisonLiteDisplayList.allocate();
                                if (mesh == null)
                                    throw new IllegalStateException("Inset terrain display list unavailable");
                                mesh.begin();
                                // Angelica selects the capture tessellator when it opens this list.
                                tess = Tessellator.instance;
                                tess.startDrawingQuads();
                                tess.setTranslation(-x, -y, -z);
                            }
                            original.computeIfAbsent(
                                block,
                                value -> new double[] { value.getBlockBoundsMinX(), value.getBlockBoundsMinY(),
                                    value.getBlockBoundsMinZ(), value.getBlockBoundsMaxX(), value.getBlockBoundsMaxY(),
                                    value.getBlockBoundsMaxZ() });
                            rendered |= renderer.renderBlockByRenderType(block, bx, by, bz);
                        }
                    }
                }
                if (tess != null) {
                    tess.draw();
                    mesh.finish();
                }
                retained = rendered;
                return retained ? mesh : null;
            } finally {
                try {
                    if (mesh != null && !retained) mesh.close();
                } finally {
                    ForgeHooksClient.setRenderPass(oldPass);
                    original.forEach((block, b) -> {
                        block.setBlockBounds(
                            (float) b[0],
                            (float) b[1],
                            (float) b[2],
                            (float) b[3],
                            (float) b[4],
                            (float) b[5]);
                        MiaoVisonLiteRenderScope.releaseNativeContext(block);
                    });
                    try {
                        caller.restore();
                    } catch (IllegalAccessException failure) {
                        throw new IllegalStateException("Cannot restore inset terrain tessellation", failure);
                    }
                }
            }
        }

        @Override
        public void close() {
            if (solid != null) solid.close();
            if (translucent != null) translucent.close();
            solid = translucent = null;
        }
    }
}
