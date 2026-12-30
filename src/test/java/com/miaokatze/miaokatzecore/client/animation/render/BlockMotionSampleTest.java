// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.animation.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.multiplayer.ChunkProviderClient;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.util.ForgeDirection;

import org.junit.jupiter.api.Test;

class BlockMotionSampleTest {

    @Test
    void onlyExposedLoadedPavingMaySupplyTextureAndLight() {
        Column c = new Column();
        assertNull(c.capture());
        assertNull(BlockMotionSample.capture(c.chunks, c, 0, 80, -2));
        assertEquals(0, c.reads);
        c.isChunkLoaded = true;
        c.cover = new Block(Material.water) {};
        assertNull(c.capture());
        c.cover = new Block(Material.rock) {

            @Override
            public boolean hasTileEntity(int meta) {
                return meta == 7;
            }
        };
        assertNull(c.capture());
        c.cover = c.air;
        BlockMotionSample sample = c.capture();
        assertNotNull(sample);
        assertEquals(-1, sample.x);
        assertEquals(79, sample.y);
        assertEquals(-2, sample.z);
        assertEquals(80, sample.top);
        assertEquals(0x123456, sample.color);
        assertEquals(0xF000C0, sample.packedLight);
        for (int i = 0; i < 6; i++) assertSame(c.floor.icons[i], sample.icon(i));
    }

    @Test
    void customStairsRetainBothPartsAndOneRestPivot() {
        Column c = new Column();
        c.isChunkLoaded = true;
        AxisAlignedBB slab = AxisAlignedBB.getBoundingBox(-1, 79, -2, 0, 79.5, -1);
        c.floor.parts = new AxisAlignedBB[] { slab, AxisAlignedBB.getBoundingBox(-.5, 79.5, -2, 0, 80, -1) };
        BlockMotionSample sample = c.capture();
        assertNotNull(sample);
        assertEquals(2, sample.boxCount());
        assertEquals(-.5, sample.centerX);
        assertEquals(-1.5, sample.centerZ);
        assertEquals(80, sample.top);
        slab.offset(0, 8, 0);
        assertEquals(79.5, sample.box(0).maxY);
        assertEquals(-.5, sample.box(1).minX);
        int reads = c.reads;
        assertTrue(sample.motion.sample(.6, 17, 0, 1));
        assertEquals(0, sample.distanceSquared(-.75, 79.75, -1.25));
        assertEquals(5, sample.distanceSquared(1, 82, -1.5));
        assertEquals(reads, c.reads);
    }

    @Test
    void slabIsNotInflatedAndUnsupportedShapesAreSkippedWhole() {
        Column c = new Column();
        c.isChunkLoaded = true;
        c.floor.parts = new AxisAlignedBB[] { AxisAlignedBB.getBoundingBox(-1, 79, -2, 0, 79.5, -1) };
        assertEquals(79.5, c.capture().top);
        c.floor.parts[0].minX = -.75;
        assertNull(c.capture());
        c.floor.parts = new AxisAlignedBB[0];
        assertNull(c.capture());
    }

    @Test
    void halfSlabUsesTheGapBelowTheCeilingWithoutLiftingTheRoof() {
        Column c = new Column();
        c.isChunkLoaded = true;
        c.floor.parts = new AxisAlignedBB[] { AxisAlignedBB.getBoundingBox(-1, 79, -2, 0, 79.5, -1) };
        c.cover = new Paving();
        BlockMotionSample sample = BlockMotionSample.capture(c.chunks, c, -1, 79.5, -2);
        assertNotNull(sample);
        assertEquals(79, sample.y);
        assertEquals(79.5, sample.top);
        assertTrue(sample.motion.sample(.95, 15, 0, 1));
        assertEquals(.5, sample.motion.lift());
        assertEquals(80, sample.motion.maxY());
        c.floor.parts = null;
        assertNull(BlockMotionSample.capture(c.chunks, c, -1, 79.5, -2));
    }

    @Test
    void twoHighWallDoesNotContributeItsCap() {
        Column c = new Column();
        c.isChunkLoaded = true;
        c.cover = c.ceiling = c.floor;
        assertNull(c.capture());
    }

    @Test
    void flushNeighbourAllowsTiltWhileWallUnknownChunkAndCeilingLimitIt() {
        Column c = new Column();
        c.isChunkLoaded = true;
        BlockMotionSample open = c.capture();
        assertTrue(open.motion.sample(.6, 20, 0, 1));
        assertTrue(open.motion.maxZ() > -1);
        assertTrue(open.motion.sample(.6, 20, 1, 0));
        assertEquals(0, open.motion.maxX());
        c.wall = c.ceiling = c.floor;
        BlockMotionSample limited = c.capture();
        assertTrue(limited.motion.sample(.6, 20, 0, 1));
        assertEquals(-1, limited.motion.maxZ());
        assertTrue(limited.motion.sample(1.5, 0, 0, 0));
        assertEquals(81, limited.motion.maxY());
    }

    private static final class Paving extends Block {

        final IIcon[] icons = new IIcon[6];
        AxisAlignedBB[] parts;

        Paving() {
            super(Material.rock);
            for (int i = 0; i < icons.length; i++) icons[i] = new TextureAtlasSprite("face" + i) {};
        }

        @Override
        public int getRenderType() {
            return parts == null ? 0 : 127;
        }

        @Override
        public void addCollisionBoxesToList(World world, int x, int y, int z, AxisAlignedBB mask,
            List<AxisAlignedBB> out, Entity entity) {
            if (parts == null) super.addCollisionBoxesToList(world, x, y, z, mask, out, entity);
            else for (AxisAlignedBB part : parts) if (part.intersectsWith(mask)) out.add(part);
        }

        @Override
        public IIcon getIcon(IBlockAccess world, int x, int y, int z, int side) {
            assertEquals(7, world.getBlockMetadata(x, y, z));
            return icons[side];
        }

        @Override
        public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
            return 0x123456;
        }
    }

    private static final class Column extends Chunk implements IBlockAccess {

        final ChunkProviderClient chunks = new ChunkProviderClient(null) {

            @Override
            public Chunk provideChunk(int x, int z) {
                return x == -1 && z == -1 ? Column.this : super.provideChunk(x, z);
            }
        };
        final Block air = new Block(Material.air) {};
        final Paving floor = new Paving();
        Block cover = air, wall = air, ceiling = air;
        int reads;

        Column() {
            super(null, -1, -1);
        }

        BlockMotionSample capture() {
            return BlockMotionSample.capture(chunks, this, -1, 80, -2);
        }

        @Override
        public Block getBlock(int x, int y, int z) {
            reads++;
            if (x != 15) return air;
            if (y == 79) return floor;
            if (z == 13 && y == 80) return wall;
            if (z == 14 && y == 80) return cover;
            return z == 14 && y == 81 ? ceiling : air;
        }

        @Override
        public int getBlockMetadata(int x, int y, int z) {
            return 7;
        }

        @Override
        public int getLightBrightnessForSkyBlocks(int x, int y, int z, int emission) {
            assertEquals(-1, x);
            assertEquals(cover == floor ? 81 : 80, y);
            assertEquals(-2, z);
            return 0xF000C0;
        }

        @Override
        public TileEntity getTileEntity(int x, int y, int z) {
            throw new AssertionError();
        }

        @Override
        public int isBlockProvidingPowerTo(int x, int y, int z, int direction) {
            throw new AssertionError();
        }

        @Override
        public boolean isAirBlock(int x, int y, int z) {
            throw new AssertionError();
        }

        @Override
        public BiomeGenBase getBiomeGenForCoords(int x, int z) {
            throw new AssertionError();
        }

        @Override
        public int getHeight() {
            return 256;
        }

        @Override
        public boolean extendedLevelsInChunkCache() {
            return false;
        }

        @Override
        public boolean isSideSolid(int x, int y, int z, ForgeDirection side, boolean fallback) {
            throw new AssertionError();
        }
    }
}
