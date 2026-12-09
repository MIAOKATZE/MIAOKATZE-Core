// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.fixtures;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.chunk.IChunkProvider;

/**
 * Lightweight offline {@link World} double backed by in-memory coordinate maps.
 * Instantiated safely without running {@link World}'s constructor or Minecraft static bootstrap.
 */
public class FakeServerWorld extends World {

    private Map<BlockPosKey, Block> blocks;
    private Map<BlockPosKey, Integer> metadata;
    private Map<BlockPosKey, TileEntity> tileEntities;
    private Block defaultAirBlock;
    private long fakeWorldTime;
    private long fakeTotalWorldTime;
    private int dirtyCount;
    private int blockUpdateCount;

    /** Do not invoke directly; use {@link #create()} or {@link #create(int)} for offline instantiation. */
    protected FakeServerWorld() {
        super(null, "fake-server-world", (WorldProvider) null, (WorldSettings) null, null);
    }

    /** Creates an offline server world double with default dimension ID {@code 0}. */
    public static FakeServerWorld create() {
        return create(0);
    }

    /** Creates an offline server world double with the given {@code dimensionId}. */
    public static FakeServerWorld create(int dimensionId) {
        FakeWorldProvider provider = allocateOffline(FakeWorldProvider.class);
        provider.dimensionId = dimensionId;
        return create(provider);
    }

    /** Creates an offline server world double bound to a caller-supplied {@link WorldProvider}. */
    public static FakeServerWorld create(WorldProvider worldProvider) {
        Objects.requireNonNull(worldProvider, "worldProvider");
        FakeServerWorld world = allocateOffline(FakeServerWorld.class);
        world.initialize(worldProvider);
        return world;
    }

    /** Allocates a class instance without invoking constructors (avoids Minecraft static bootstrap). */
    @SuppressWarnings("unchecked")
    public static <T> T allocateOffline(Class<T> type) {
        Objects.requireNonNull(type, "type");
        try {
            Field unsafeField = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            unsafeField.setAccessible(true);
            sun.misc.Unsafe unsafe = (sun.misc.Unsafe) unsafeField.get(null);
            return (T) unsafe.allocateInstance(type);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot allocate offline instance of " + type.getName(), failure);
        }
    }

    private void initialize(WorldProvider worldProvider) {
        this.blocks = new HashMap<BlockPosKey, Block>();
        this.metadata = new HashMap<BlockPosKey, Integer>();
        this.tileEntities = new HashMap<BlockPosKey, TileEntity>();
        this.loadedEntityList = new ArrayList<Entity>();
        this.loadedTileEntityList = new ArrayList<TileEntity>();
        this.playerEntities = new ArrayList<EntityPlayer>();
        this.isRemote = false;
        this.rand = new Random(0L);
        this.difficultySetting = EnumDifficulty.NORMAL;
        this.fakeWorldTime = 0L;
        this.fakeTotalWorldTime = 0L;
        this.dirtyCount = 0;
        this.blockUpdateCount = 0;
        setProvider(worldProvider);
    }

    /** Replaces the attached {@link WorldProvider} and links {@code worldProvider.worldObj = this}. */
    public void setProvider(WorldProvider worldProvider) {
        Objects.requireNonNull(worldProvider, "worldProvider");
        Field providerField = findField(World.class, "provider", "field_73011_w");
        try {
            providerField.set(this, worldProvider);
        } catch (IllegalAccessException failure) {
            throw new IllegalStateException("Cannot bind WorldProvider to FakeServerWorld", failure);
        }
        worldProvider.worldObj = this;
    }

    /** Optional fallback block returned by {@link #getBlock(int, int, int)} for unset coordinates. */
    public FakeServerWorld setDefaultAirBlock(Block airBlock) {
        this.defaultAirBlock = airBlock;
        return this;
    }

    public int dimensionId() {
        return this.provider == null ? 0 : this.provider.dimensionId;
    }

    @Override
    protected IChunkProvider createChunkProvider() {
        return null;
    }

    @Override
    protected int func_152379_p() {
        return 0;
    }

    @Override
    public Entity getEntityByID(int id) {
        if (loadedEntityList == null) return null;
        for (Object value : loadedEntityList) {
            if (value instanceof Entity) {
                Entity entity = (Entity) value;
                if (entity.getEntityId() == id) return entity;
            }
        }
        return null;
    }

    @Override
    public boolean blockExists(int x, int y, int z) {
        return y >= 0 && y < 256;
    }

    @Override
    public Block getBlock(int x, int y, int z) {
        Block block = blocks.get(new BlockPosKey(x, y, z));
        return block != null ? block : defaultAirBlock;
    }

    @Override
    public int getBlockMetadata(int x, int y, int z) {
        Integer meta = metadata.get(new BlockPosKey(x, y, z));
        return meta == null ? 0 : meta.intValue();
    }

    @Override
    public boolean isAirBlock(int x, int y, int z) {
        Block block = blocks.get(new BlockPosKey(x, y, z));
        return block == null || block == defaultAirBlock;
    }

    @Override
    public boolean setBlock(int x, int y, int z, Block block) {
        return setBlock(x, y, z, block, 0, 3);
    }

    @Override
    public boolean setBlock(int x, int y, int z, Block block, int meta, int flags) {
        BlockPosKey key = new BlockPosKey(x, y, z);
        if (block == null || block == defaultAirBlock) {
            blocks.remove(key);
            metadata.remove(key);
            removeTileEntity(x, y, z);
            return true;
        }
        blocks.put(key, block);
        metadata.put(key, Integer.valueOf(meta));
        return true;
    }

    @Override
    public boolean setBlockMetadataWithNotify(int x, int y, int z, int meta, int flags) {
        BlockPosKey key = new BlockPosKey(x, y, z);
        metadata.put(key, Integer.valueOf(meta));
        blockUpdateCount++;
        return true;
    }

    @Override
    public boolean setBlockToAir(int x, int y, int z) {
        return setBlock(x, y, z, null, 0, 3);
    }

    @Override
    public TileEntity getTileEntity(int x, int y, int z) {
        return tileEntities.get(new BlockPosKey(x, y, z));
    }

    @Override
    @SuppressWarnings("unchecked")
    public void setTileEntity(int x, int y, int z, TileEntity tileEntity) {
        BlockPosKey key = new BlockPosKey(x, y, z);
        TileEntity previous = tileEntities.remove(key);
        if (previous != null) {
            previous.invalidate();
            if (loadedTileEntityList != null) loadedTileEntityList.remove(previous);
        }
        if (tileEntity == null) return;
        tileEntity.setWorldObj(this);
        tileEntity.xCoord = x;
        tileEntity.yCoord = y;
        tileEntity.zCoord = z;
        tileEntity.validate();
        tileEntities.put(key, tileEntity);
        if (loadedTileEntityList != null && !loadedTileEntityList.contains(tileEntity)) {
            loadedTileEntityList.add(tileEntity);
        }
    }

    @Override
    public void removeTileEntity(int x, int y, int z) {
        TileEntity removed = tileEntities.remove(new BlockPosKey(x, y, z));
        if (removed != null) {
            removed.invalidate();
            if (loadedTileEntityList != null) loadedTileEntityList.remove(removed);
        }
    }

    @Override
    public void markTileEntityChunkModified(int x, int y, int z, TileEntity tileEntity) {
        dirtyCount++;
    }

    @Override
    public void markBlockForUpdate(int x, int y, int z) {
        blockUpdateCount++;
    }

    @Override
    public long getWorldTime() {
        return fakeWorldTime;
    }

    @Override
    public void setWorldTime(long time) {
        this.fakeWorldTime = time;
    }

    @Override
    public long getTotalWorldTime() {
        return fakeTotalWorldTime;
    }

    /** Advances both total and day world time by {@code ticks}. */
    public void advanceTicks(long ticks) {
        if (ticks < 0L) throw new IllegalArgumentException("ticks must be >= 0");
        this.fakeTotalWorldTime += ticks;
        this.fakeWorldTime += ticks;
    }

    @Override
    public String getProviderName() {
        return "FakeServerWorld(dim=" + dimensionId() + ")";
    }

    public int blockCount() {
        return blocks.size();
    }

    public int tileEntityCount() {
        return tileEntities.size();
    }

    public int dirtyCount() {
        return dirtyCount;
    }

    public int blockUpdateCount() {
        return blockUpdateCount;
    }

    public Map<BlockPosKey, TileEntity> tileEntitySnapshot() {
        return Collections.unmodifiableMap(new HashMap<BlockPosKey, TileEntity>(tileEntities));
    }

    /** Clears all stored blocks, metadata, tile entities, entities, and counters. */
    public void clearAll() {
        for (TileEntity te : tileEntities.values()) te.invalidate();
        blocks.clear();
        metadata.clear();
        tileEntities.clear();
        if (loadedTileEntityList != null) loadedTileEntityList.clear();
        if (loadedEntityList != null) loadedEntityList.clear();
        dirtyCount = 0;
        blockUpdateCount = 0;
    }

    private static Field findField(Class<?> owner, String mcpName, String srgName) {
        try {
            Field field = owner.getDeclaredField(mcpName);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException ignored) {
            try {
                Field field = owner.getDeclaredField(srgName);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException failure) {
                throw new IllegalStateException("Field not found: " + mcpName + " / " + srgName, failure);
            }
        }
    }

    /** Immutable integer block coordinate key supporting arbitrary positive/negative coordinates. */
    public static final class BlockPosKey {

        public final int x;
        public final int y;
        public final int z;

        public BlockPosKey(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof BlockPosKey)) return false;
            BlockPosKey that = (BlockPosKey) other;
            return x == that.x && y == that.y && z == that.z;
        }

        @Override
        public int hashCode() {
            int result = x;
            result = 31 * result + y;
            result = 31 * result + z;
            return result;
        }

        @Override
        public String toString() {
            return "(" + x + "," + y + "," + z + ")";
        }
    }

    private static final class FakeWorldProvider extends WorldProvider {

        @Override
        public String getDimensionName() {
            return "FakeServerWorld";
        }
    }
}
