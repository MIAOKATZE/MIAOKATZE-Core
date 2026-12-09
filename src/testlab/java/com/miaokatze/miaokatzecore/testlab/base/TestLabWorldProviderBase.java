// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.base;

import java.util.Collections;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManagerHell;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;

/**
 * Inheritable void/test dimension {@link WorldProvider} base class.
 * Enforces fixed clear weather, controllable day/night celestial angle, and zero natural mob spawning
 * to cooperate with {@link com.miaokatze.miaokatzecore.testlab.LabWorldPolicy} without touching shared worlds.
 */
public abstract class TestLabWorldProviderBase extends WorldProvider {

    public static final float DEFAULT_FIXED_CELESTIAL_ANGLE = 0.0F;

    private Float fixedCelestialAngle = Float.valueOf(DEFAULT_FIXED_CELESTIAL_ANGLE);
    private int spawnX = 0;
    private int spawnY = 64;
    private int spawnZ = 0;

    protected TestLabWorldProviderBase() {}

    /**
     * Controls the celestial angle. Pass a value in {@code [0.0F, 1.0F)} (e.g. {@code 0.0F} for noon)
     * to lock daylight, or {@code null} to restore normal day/night progression.
     */
    public void setFixedCelestialAngle(Float angle) {
        this.fixedCelestialAngle = angle;
    }

    public Float getFixedCelestialAngle() {
        return fixedCelestialAngle;
    }

    public void setSpawnCoordinates(int x, int y, int z) {
        this.spawnX = x;
        this.spawnY = y;
        this.spawnZ = z;
    }

    /** Override to customize the single biome used across the test dimension. */
    protected BiomeGenBase defaultBiome() {
        return BiomeGenBase.plains;
    }

    /** Override to return {@code true} for skylight-free/subterranean test dimensions. */
    protected boolean hasNoSkyDefault() {
        return false;
    }

    /** Identifier reported by the built-in void chunk provider. */
    protected String chunkProviderLabel() {
        return getDimensionName() + " void";
    }

    @Override
    protected void registerWorldChunkManager() {
        this.worldChunkMgr = new WorldChunkManagerHell(defaultBiome(), 0.0F);
        this.hasNoSky = hasNoSkyDefault();
    }

    @Override
    public IChunkProvider createChunkGenerator() {
        return new VoidChunkProvider(this.worldObj, chunkProviderLabel());
    }

    @Override
    public abstract String getDimensionName();

    @Override
    public abstract String getSaveFolder();

    @Override
    public boolean isSurfaceWorld() {
        return !hasNoSkyDefault();
    }

    @Override
    public boolean canRespawnHere() {
        return false;
    }

    @Override
    public boolean canDoLightning(Chunk chunk) {
        return false;
    }

    @Override
    public boolean canDoRainSnowIce(Chunk chunk) {
        return false;
    }

    @Override
    public int getAverageGroundLevel() {
        return spawnY;
    }

    @Override
    public ChunkCoordinates getSpawnPoint() {
        return new ChunkCoordinates(spawnX, spawnY, spawnZ);
    }

    @Override
    public float calculateCelestialAngle(long worldTime, float partialTicks) {
        if (fixedCelestialAngle != null) return fixedCelestialAngle.floatValue();
        return super.calculateCelestialAngle(worldTime, partialTicks);
    }

    @Override
    public void updateWeather() {}

    @Override
    public void resetRainAndThunder() {}

    /**
     * Empty void {@link IChunkProvider} with {@code isTerrainPopulated = true} and zero possible creature spawns,
     * preventing Forge terrain decorators and natural mob spawning on the test canvas.
     */
    public static final class VoidChunkProvider implements IChunkProvider {

        private final World world;
        private final String label;

        public VoidChunkProvider(World world, String label) {
            this.world = world;
            this.label = label == null ? "MIAOKATZE testlab void" : label;
        }

        @Override
        public Chunk provideChunk(int chunkX, int chunkZ) {
            Chunk chunk = new Chunk(world, new Block[65536], new byte[65536], chunkX, chunkZ);
            chunk.isTerrainPopulated = true;
            chunk.generateSkylightMap();
            return chunk;
        }

        @Override
        public Chunk loadChunk(int chunkX, int chunkZ) {
            return provideChunk(chunkX, chunkZ);
        }

        @Override
        public boolean chunkExists(int chunkX, int chunkZ) {
            return true;
        }

        @Override
        public void populate(IChunkProvider provider, int chunkX, int chunkZ) {}

        @Override
        public boolean saveChunks(boolean saveAll, IProgressUpdate progress) {
            return true;
        }

        @Override
        public boolean unloadQueuedChunks() {
            return false;
        }

        @Override
        public boolean canSave() {
            return true;
        }

        @Override
        public String makeString() {
            return label;
        }

        @Override
        @SuppressWarnings("rawtypes")
        public List getPossibleCreatures(EnumCreatureType creatureType, int x, int y, int z) {
            return Collections.emptyList();
        }

        @Override
        public ChunkPosition func_147416_a(World world, String structureName, int x, int y, int z) {
            return null;
        }

        @Override
        public int getLoadedChunkCount() {
            return 0;
        }

        @Override
        public void recreateStructures(int chunkX, int chunkZ) {}

        @Override
        public void saveExtraData() {}
    }
}
