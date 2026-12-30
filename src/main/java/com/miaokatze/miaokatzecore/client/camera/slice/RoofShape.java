// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import java.util.ArrayList;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import com.miaokatze.miaokatzecore.api.camera.CameraIntersections;
import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteRenderScope;

/** Only the local roof survey and its native overlay admit these partial cells. */
final class RoofShape {

    private RoofShape() {}

    static boolean glass(Block block) {
        return block == Blocks.glass || block == Blocks.stained_glass;
    }

    static boolean partial(Block block) {
        return (block instanceof BlockSlab || block instanceof BlockStairs) && !block.isOpaqueCube()
            && block.getMaterial()
                .isOpaque()
            && block.getRenderBlockPass() == 0
            && block.getRenderType() >= 0
            && !block.canRenderInPass(1);
    }

    /** The caller has already checked the cell and its horizontal neighbours for availability. */
    static boolean hit(World world, int x, int y, int z, CameraRay ray, double from, double to) {
        Block block = world.getBlock(x, y, z);
        if (!partial(block) || block.hasTileEntity(world.getBlockMetadata(x, y, z))) return false;
        ArrayList<AxisAlignedBB> parts = new ArrayList<>(3);
        AxisAlignedBB cell = AxisAlignedBB.getBoundingBox(x, y, z, x + 1, y + 1, z + 1);
        float x0 = (float) block.getBlockBoundsMinX(), y0 = (float) block.getBlockBoundsMinY();
        float z0 = (float) block.getBlockBoundsMinZ(), x1 = (float) block.getBlockBoundsMaxX();
        float y1 = (float) block.getBlockBoundsMaxY(), z1 = (float) block.getBlockBoundsMaxZ();
        try {
            // Unlike the stair selection ray, collision boxes use the renderer's inner/outer corner rules.
            block.addCollisionBoxesToList(world, x, y, z, cell, parts, null);
        } finally {
            block.setBlockBounds(x0, y0, z0, x1, y1, z1);
            MiaoVisonLiteRenderScope.releaseNativeContext(block);
        }
        for (AxisAlignedBB b : parts) {
            double entry = CameraIntersections.aabb(ray, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, from, to);
            // A single point of contact at a corner is not an obstruction.
            if (entry + 1e-7 < to && Double.isFinite(
                CameraIntersections.aabb(ray, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, entry + 1e-7, to)))
                return true;
        }
        return false;
    }
}
