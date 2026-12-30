// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.util.ForgeDirection;

import com.miaokatze.miaokatzecore.api.camera.HeightSlice;

/** Worker-local render view. Removed layers cannot darken a newly exposed cut face through native AO. */
final class SliceBlockAccess implements IBlockAccess {

    private final IBlockAccess original;
    private final HeightSlice slice;
    private final int renderedY;

    SliceBlockAccess(IBlockAccess original, HeightSlice slice, int renderedY) {
        this.original = original;
        this.slice = slice;
        this.renderedY = renderedY;
    }

    private boolean hidden(int x, int y, int z) {
        return slice.cutaway()
            .hides(x, y, z) || SliceMeshRules.hidesNeighbor(slice, renderedY, y);
    }

    @Override
    public Block getBlock(int x, int y, int z) {
        return hidden(x, y, z) ? Blocks.air : original.getBlock(x, y, z);
    }

    @Override
    public TileEntity getTileEntity(int x, int y, int z) {
        return hidden(x, y, z) ? null : original.getTileEntity(x, y, z);
    }

    @Override
    public int getLightBrightnessForSkyBlocks(int x, int y, int z, int minimum) {
        int light = original.getLightBrightnessForSkyBlocks(x, y, z, minimum);
        return SliceLightingRules.compensates(slice, x, y, z) ? light & ~0xF00000 | 0xF00000 : light;
    }

    @Override
    public int getBlockMetadata(int x, int y, int z) {
        return hidden(x, y, z) ? 0 : original.getBlockMetadata(x, y, z);
    }

    @Override
    public int isBlockProvidingPowerTo(int x, int y, int z, int side) {
        return hidden(x, y, z) ? 0 : original.isBlockProvidingPowerTo(x, y, z, side);
    }

    @Override
    public boolean isAirBlock(int x, int y, int z) {
        return hidden(x, y, z) || original.isAirBlock(x, y, z);
    }

    @Override
    public BiomeGenBase getBiomeGenForCoords(int x, int z) {
        return original.getBiomeGenForCoords(x, z);
    }

    @Override
    public int getHeight() {
        return original.getHeight();
    }

    @Override
    public boolean extendedLevelsInChunkCache() {
        return original.extendedLevelsInChunkCache();
    }

    @Override
    public boolean isSideSolid(int x, int y, int z, ForgeDirection side, boolean defaultValue) {
        return !hidden(x, y, z) && original.isSideSolid(x, y, z, side, defaultValue);
    }
}
