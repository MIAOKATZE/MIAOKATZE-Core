// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.animation.render;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.multiplayer.ChunkProviderClient;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.chunk.Chunk;

import com.miaokatze.miaokatzecore.api.animation.MiaoBlockMotion;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** One contact-time snapshot. No world, chunk or entity is retained while the rigid block moves. */
@SideOnly(Side.CLIENT)
public final class BlockMotionSample {

    private static final int MAX_PARTS = 8;

    public final MiaoBlockMotion motion;
    public final int x, y, z, color, packedLight;
    public final double centerX, top, centerZ;
    private final IIcon[] icons;
    private final AxisAlignedBB[] boxes;
    private final AxisAlignedBB rest;

    BlockMotionSample(int x, int y, int z, int color, int packedLight, IIcon[] icons, AxisAlignedBB[] boxes) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.color = color;
        this.packedLight = packedLight;
        this.icons = icons;
        this.boxes = boxes;
        AxisAlignedBB bounds = boxes[0];
        for (int i = 1; i < boxes.length; i++) bounds = bounds.func_111270_a(boxes[i]);
        rest = bounds;
        centerX = (bounds.minX + bounds.maxX) * .5;
        centerZ = (bounds.minZ + bounds.maxZ) * .5;
        top = bounds.maxY;
        motion = new MiaoBlockMotion(bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, top, bounds.maxZ);
    }

    public int boxCount() {
        return boxes.length;
    }

    /** Borrowed world-space rest geometry. Never offset it in place. */
    public AxisAlignedBB box(int index) {
        return boxes[index];
    }

    public IIcon icon(int face) {
        return icons[face];
    }

    public double distanceSquared(double x, double y, double z) {
        double dx = Math.max(0, Math.max(rest.minX - x, x - rest.maxX));
        double dy = Math.max(0, Math.max(rest.minY - y, y - rest.maxY));
        double dz = Math.max(0, Math.max(rest.minZ - z, z - rest.maxZ));
        return dx * dx + dy * dy + dz * dz;
    }

    /** Client-thread cache lookup only. The vanilla client provider returns EmptyChunk on a miss. */
    public static BlockMotionSample capture(WorldClient world, int x, double y, int z) {
        if (world == null || !(world.getChunkProvider() instanceof ChunkProviderClient)) return null;
        return capture((ChunkProviderClient) world.getChunkProvider(), world, x, y, z);
    }

    static BlockMotionSample capture(ChunkProviderClient chunks, IBlockAccess view, int x, double y, int z) {
        if (!(y >= 0 && y < 256) || x < -30000000 || x >= 30000000 || z < -30000000 || z >= 30000000) return null;
        Chunk chunk = chunks.provideChunk(x >> 4, z >> 4);
        if (!loaded(chunk)) return null;
        int bx = x & 15, bz = z & 15;
        // The contact cell can contain a lower slab. Anything above it belongs to the clearance scan.
        for (int by = (int) Math.floor(y); by >= Math.max(0, y - 6); by--) {
            Block block = chunk.getBlock(bx, by, bz);
            Material material = block.getMaterial();
            if (material == Material.air) continue;
            // Stop at the first obstruction. Looking through a machine or liquid exposes a false floor.
            if (by == 255 || !material.isSolid()
                || material.isLiquid()
                || block.hasTileEntity(chunk.getBlockMetadata(bx, by, bz))
                || block.getRenderBlockPass() != 0
                || block.getRenderType() < 0) return null;
            List<AxisAlignedBB> parts = new ArrayList<>(3);
            collect(chunk, block, x, by, z, parts);
            if (!paving(parts, x, by, z)) return null;
            AxisAlignedBB[] boxes = new AxisAlignedBB[parts.size()];
            for (int i = 0; i < boxes.length; i++) boxes[i] = parts.get(i)
                .copy();
            IIcon[] icons = new IIcon[6];
            for (int face = 0; face < icons.length; face++) {
                icons[face] = block.getIcon(view, x, by, z, face);
                if (icons[face] == null) return null;
            }
            BlockMotionSample sample = new BlockMotionSample(
                x,
                by,
                z,
                block.colorMultiplier(view, x, by, z),
                view.getLightBrightnessForSkyBlocks(x, by + 1, z, 0),
                icons,
                boxes);
            return sample.clearance(chunks, chunk, parts) ? sample : null;
        }
        return null;
    }

    private static boolean loaded(Chunk chunk) {
        return chunk != null && chunk.isChunkLoaded && !chunk.isEmpty();
    }

    // Accept a full supporting layer and disjoint half-grid steps, even for custom stair renderers.
    private static boolean paving(List<AxisAlignedBB> parts, int x, int y, int z) {
        if (parts.size() > MAX_PARTS) return false;
        boolean layer = false;
        for (int i = 0; i < parts.size(); i++) {
            AxisAlignedBB b = parts.get(i);
            if (!aligned(b.minX, b.maxX, x) || !aligned(b.minY, b.maxY, y) || !aligned(b.minZ, b.maxZ, z)) return false;
            for (int j = 0; j < i; j++) if (b.intersectsWith(parts.get(j))) return false;
            if (b.maxX - b.minX == 1 && b.maxZ - b.minZ == 1) layer = true;
        }
        return layer;
    }

    private static boolean aligned(double min, double max, int cell) {
        return min < max && (min == cell || min == cell + .5) && (max == cell + .5 || max == cell + 1);
    }

    private static void collect(Chunk chunk, Block block, int x, int y, int z, List<AxisAlignedBB> parts) {
        parts.clear();
        AxisAlignedBB cell = AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1);
        // Slabs and stairs change the shared Block bounds while enumerating their component boxes.
        float x0 = (float) block.getBlockBoundsMinX(), y0 = (float) block.getBlockBoundsMinY();
        float z0 = (float) block.getBlockBoundsMinZ(), x1 = (float) block.getBlockBoundsMaxX();
        float y1 = (float) block.getBlockBoundsMaxY(), z1 = (float) block.getBlockBoundsMaxZ();
        try {
            block.addCollisionBoxesToList(chunk.worldObj, x, y, z, cell, parts, null);
        } finally {
            block.setBlockBounds(x0, y0, z0, x1, y1, z1);
        }
    }

    private boolean clearance(ChunkProviderClient chunks, Chunk source, List<AxisAlignedBB> parts) {
        // Stay inside the two surveyed cells even if the caller requests an arbitrarily high lift.
        int limit = Math.min(256, y + 3);
        motion.constrain(x, limit, z, x + 1, limit + 1, z + 1);
        for (int px = x - 1; px <= x + 1; px++) for (int pz = z - 1; pz <= z + 1; pz++) {
            boolean local = (px >> 4) == (x >> 4) && (pz >> 4) == (z >> 4);
            Chunk chunk = local ? source : chunks.provideChunk(px >> 4, pz >> 4);
            if (!loaded(chunk)) {
                motion.constrain(px, y, pz, px + 1, limit, pz + 1);
                continue;
            }
            boolean overhead = px == x && pz == z;
            for (int py = overhead ? y + 1 : y; py < limit; py++) {
                Block block = chunk.getBlock(px & 15, py, pz & 15);
                Material material = block.getMaterial();
                if (material == Material.air) continue;
                if (material.isLiquid() || block.hasTileEntity(chunk.getBlockMetadata(px & 15, py, pz & 15))
                    || block.isOpaqueCube() && block.renderAsNormalBlock()) {
                    if (overhead && py <= top) return false;
                    motion.constrain(px, py, pz, px + 1, py + 1, pz + 1);
                    continue;
                }
                collect(chunk, block, px, py, pz, parts);
                if (parts.size() > MAX_PARTS) {
                    if (overhead && py <= top) return false;
                    motion.constrain(px, py, pz, px + 1, py + 1, pz + 1);
                    continue;
                }
                for (AxisAlignedBB b : parts) {
                    if (overhead && b.minY <= top && b.maxY > top) return false;
                    motion.constrain(b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
                }
            }
        }
        return true;
    }
}
