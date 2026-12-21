// SPDX-License-Identifier: AGPL-3.0-only
package com.miaokatze.miaokatzecore.client.camera.hud;

import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.IWorldAccess;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.MinecraftForgeClient;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteDisplayList;
import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteRenderScope;

/**
 * A bounded second view of loaded client sections. No second RenderGlobal, camera swap or chunk requests.
 * Section capture follows GTMD's BattlefieldStrikeTerrain, including Angelica's list-local tessellator.
 */
final class InsetTerrain implements AutoCloseable, IWorldAccess {

    private final Map<Long, Section> sections = new HashMap<>();
    private final PriorityQueue<Section> pending = new PriorityQueue<>(Comparator.comparingDouble(s -> s.priority));
    private final Set<Section> drawable = new LinkedHashSet<>();
    private WorldClient world;
    private int cx, cy, cz, range;
    private int failed;
    long newSections, tileChanges, blockChanges, lightingChanges;

    private static long key(int x, int y, int z) {
        return ((long) x << 32) | (((long) z & 0x0fffffffL) << 4) | y;
    }

    boolean focus(WorldClient next, double x, double y, double z, int radius) {
        int a = MathHelper.floor_double(x) >> 4, b = MathHelper.floor_double(y) >> 4,
            c = MathHelper.floor_double(z) >> 4;
        int r = Math.max(1, Math.min(5, (radius + 15) >> 4));
        if (next == world && a == cx && b == cy && c == cz && range == r) return false;
        if (world != next) {
            close();
            world = next;
            world.addWorldAccess(this);
        }
        cx = a;
        cy = b;
        cz = c;
        range = r;
        int vertical = Math.min(4, range + 1);
        pending.clear();
        sections.values()
            .removeIf(s -> {
                if (Math.abs((s.x >> 4) - cx) <= range && Math.abs((s.z >> 4) - cz) <= range
                    && Math.abs((s.y >> 4) - cy) <= vertical) return false;
                drawable.remove(s);
                s.close();
                return true;
            });
        for (int i = cx - r; i <= cx + r; i++) for (int k = cz - r; k <= cz + r; k++)
            for (int j = Math.max(0, cy - vertical); j <= Math.min(15, cy + vertical); j++) {
                long key = key(i, j, k);
                Section s = sections.get(key);
                if (s == null) {
                    s = new Section(i, j, k);
                    sections.put(key, s);
                }
                s.priority = (i - cx) * (i - cx) + (k - cz) * (k - cz) + .35 * (j - cy) * (j - cy) + .75 * (j - cy);
                s.queued = false;
            }
        return true;
    }

    // An orthographic section projects to the centre plus the support of the three half axes.
    // Keep a block of guard space for models that extend beyond the unit cube.
    void viewport(double x, double y, double z, double halfX, double halfY, double yaw, double pitch, double ceiling) {
        double c = Math.cos(yaw), s = Math.sin(yaw), t = Math.sin(pitch), r = Math.cos(pitch);
        double horizontal = halfX + 9 * (Math.abs(c) + Math.abs(s));
        double vertical = halfY + 9 * ((Math.abs(c) + Math.abs(s)) * t + r);
        for (Section section : sections.values()) {
            double dx = section.x + 8 - x, dy = section.y + 8 - y, dz = section.z + 8 - z;
            section.visible = section.y < ceiling && Math.abs(dx * c - dz * s) <= horizontal
                && Math.abs((dx * s + dz * c) * t - dy * r) <= vertical;
            if (section.visible && section.dirty && !section.queued) {
                pending.add(section);
                section.queued = true;
            }
        }
    }

    boolean pending() {
        return !pending.isEmpty();
    }

    int loaded() {
        return drawable.size();
    }

    int failed() {
        return failed;
    }

    boolean advance(Minecraft mc) {
        long start = System.nanoTime();
        int work = 0;
        boolean changed = false;
        while (!pending.isEmpty() && work < 3 && System.nanoTime() - start < 2_000_000L) {
            Section s = pending.remove();
            s.queued = false;
            if (!s.visible) continue;
            s.dirty = false;
            net.minecraft.world.chunk.Chunk chunk = world.getChunkFromChunkCoords(s.x >> 4, s.z >> 4);
            ExtendedBlockStorage layer = chunk.isChunkLoaded && !chunk.isEmpty()
                ? chunk.getBlockStorageArray()[s.y >> 4]
                : null;
            if (layer == null || layer.isEmpty()) {
                changed |= drawable.remove(s);
                s.close();
                continue;
            }
            // Light propagation and client render hints can repeatedly flag identical terrain.
            // Only inspect notified sections; include the one-block halo used by face culling and AO.
            long next = s.revision(world, layer);
            if (!s.recorded) newSections++;
            else if (s.tileUpdate) tileChanges++;
            else if (next != s.stamp) blockChanges++;
            else if (s.nextLight != s.lightStamp) lightingChanges++;
            else continue;
            s.tileUpdate = false;
            changed = true;
            work++;
            try (MiaoVisonLiteRenderScope ignored = MiaoVisonLiteRenderScope.enter()) {
                s.compile(mc, world, layer);
                s.stamp = next;
                s.lightStamp = s.nextLight;
                s.recorded = true;
            } catch (RuntimeException | LinkageError brokenRenderer) {
                s.close();
                if (failed++ == 0) org.apache.logging.log4j.LogManager.getLogger("WorldInset")
                    .warn("Unable to draw client section at {},{},{}", s.x, s.y, s.z, brokenRenderer);
            }
            if (s.solid == null && s.translucent == null) drawable.remove(s);
            else drawable.add(s);
        }
        return changed;
    }

    void draw(double x, double y, double z, int pass, double ceiling) {
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(TextureMap.locationBlocksTexture);
        for (Section s : drawable) {
            MiaoVisonLiteDisplayList list = pass == 0 ? s.solid : s.translucent;
            if (list == null || !s.visible || s.y >= ceiling) continue;
            GL11.glPushMatrix();
            try {
                GL11.glTranslated(s.x - x, s.y - y, s.z - z);
                list.draw();
            } finally {
                GL11.glPopMatrix();
            }
        }
    }

    @Override
    public void close() {
        if (world != null) world.removeWorldAccess(this);
        world = null;
        for (Section s : drawable) s.close();
        drawable.clear();
        sections.clear();
        pending.clear();
        failed = 0;
    }

    @Override
    public void markBlockForUpdate(int x, int y, int z) {
        markBlockRangeForRenderUpdate(x, y, z, x, y, z);
        if (y >= 0 && y < 256) {
            Section s = sections.get(key(x >> 4, y >> 4, z >> 4));
            if (s != null && world.getBlock(x, y, z)
                .hasTileEntity(world.getBlockMetadata(x, y, z))) s.tileUpdate = true;
        }
    }

    @Override
    public void markBlockForRenderUpdate(int x, int y, int z) {
        markBlockRangeForRenderUpdate(x, y, z, x, y, z);
    }

    @Override
    public void markBlockRangeForRenderUpdate(int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int i = Math.max(cx - range, (x0 - 1) >> 4); i <= Math.min(cx + range, (x1 + 1) >> 4); i++)
            for (int k = Math.max(cz - range, (z0 - 1) >> 4); k <= Math.min(cz + range, (z1 + 1) >> 4); k++)
                for (int j = Math.max(0, (y0 - 1) >> 4); j <= Math.min(15, (y1 + 1) >> 4); j++) {
                    Section s = sections.get(key(i, j, k));
                    if (s == null) continue;
                    s.dirty = true;
                    if (s.visible && !s.queued) {
                        s.queued = true;
                        pending.add(s);
                    }
                }
    }

    @Override
    public void playSound(String name, double x, double y, double z, float gain, float pitch) {}

    @Override
    public void playSoundToNearExcept(EntityPlayer player, String name, double x, double y, double z, float gain,
        float pitch) {}

    @Override
    public void spawnParticle(String name, double x, double y, double z, double vx, double vy, double vz) {}

    @Override
    public void onEntityCreate(Entity entity) {}

    @Override
    public void onEntityDestroy(Entity entity) {}

    @Override
    public void playRecord(String name, int x, int y, int z) {}

    @Override
    public void broadcastSound(int kind, int x, int y, int z, int data) {}

    @Override
    public void playAuxSFX(EntityPlayer player, int kind, int x, int y, int z, int data) {}

    @Override
    public void destroyBlockPartially(int id, int x, int y, int z, int stage) {}

    @Override
    public void onStaticEntitiesChanged() {}

    private static final class Section implements AutoCloseable {

        final int x, y, z;
        double priority;
        boolean dirty = true, visible, queued, recorded, tileUpdate;
        long stamp, lightStamp, nextLight;

        long revision(WorldClient world, ExtendedBlockStorage own) {
            long value = 1;
            nextLight = 1;
            for (int dy = -1; dy <= 1; dy++) {
                int row = (y >> 4) + dy;
                if (row < 0 || row > 15) continue;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    ExtendedBlockStorage blocks = dx == 0 && dy == 0 && dz == 0 ? own
                        : world.getChunkFromChunkCoords((x >> 4) + dx, (z >> 4) + dz)
                            .getBlockStorageArray()[row];
                    if (blocks == null) {
                        value = 31 * value;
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
                                value = 1000003L * value + (id * 65536L + meta);
                                nextLight = 1000003L * nextLight + light;
                            }
                }
            }
            return value;
        }

        MiaoVisonLiteDisplayList solid, translucent;

        Section(int i, int j, int k) {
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
            recorded = false;
        }
    }
}
