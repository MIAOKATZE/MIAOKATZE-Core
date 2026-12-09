// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.fixtures;

import java.util.Objects;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

/**
 * Lightweight offline {@link TileEntity} double with coordinate binding, world attachment,
 * dirty/tick tracking, and safe NBT round-trip serialization (without requiring vanilla TE class mapping).
 */
public class FakeTileEntity extends TileEntity {

    public static final String DEFAULT_MAPPING_ID = "miaokatze:fake_tile";
    private static final String PAYLOAD_KEY = "Payload";

    private String mappingId;
    private NBTTagCompound payload;
    private int dirtyCount;
    private int tickCount;

    public FakeTileEntity() {
        this(DEFAULT_MAPPING_ID);
    }

    public FakeTileEntity(String mappingId) {
        this.mappingId = Objects.requireNonNull(mappingId, "mappingId");
        this.payload = new NBTTagCompound();
    }

    /** Creates a {@link FakeTileEntity} bound to {@code world} at {@code (x, y, z)}. */
    public static FakeTileEntity create(World world, int x, int y, int z) {
        FakeTileEntity te = new FakeTileEntity();
        te.bind(world, x, y, z);
        return te;
    }

    /** Binds world reference and coordinates; if {@code world} is non-null, registers via {@code setTileEntity}. */
    public FakeTileEntity bind(World world, int x, int y, int z) {
        this.xCoord = x;
        this.yCoord = y;
        this.zCoord = z;
        if (world != null) {
            world.setTileEntity(x, y, z, this);
        } else {
            this.setWorldObj(null);
        }
        return this;
    }

    public String getMappingId() {
        return mappingId;
    }

    public FakeTileEntity setMappingId(String mappingId) {
        this.mappingId = Objects.requireNonNull(mappingId, "mappingId");
        return this;
    }

    /** Returns the mutable custom NBT payload persisted alongside standard {@code id/x/y/z} keys. */
    public NBTTagCompound payload() {
        return payload;
    }

    public FakeTileEntity setPayload(NBTTagCompound source) {
        this.payload = source == null ? new NBTTagCompound() : (NBTTagCompound) source.copy();
        return this;
    }

    public int getDirtyCount() {
        return dirtyCount;
    }

    public int getTickCount() {
        return tickCount;
    }

    @Override
    public void updateEntity() {
        tickCount++;
    }

    @Override
    public void markDirty() {
        dirtyCount++;
        if (this.worldObj != null) {
            this.worldObj.markTileEntityChunkModified(this.xCoord, this.yCoord, this.zCoord, this);
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        compound.setString("id", mappingId);
        compound.setInteger("x", this.xCoord);
        compound.setInteger("y", this.yCoord);
        compound.setInteger("z", this.zCoord);
        compound.setTag(PAYLOAD_KEY, this.payload.copy());
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        Objects.requireNonNull(compound, "compound");
        if (compound.hasKey("id")) this.mappingId = compound.getString("id");
        this.xCoord = compound.getInteger("x");
        this.yCoord = compound.getInteger("y");
        this.zCoord = compound.getInteger("z");
        this.payload = compound.hasKey(PAYLOAD_KEY) ? (NBTTagCompound) compound.getCompoundTag(PAYLOAD_KEY)
            .copy() : new NBTTagCompound();
    }

    /** Serializes this tile entity to a fresh {@link NBTTagCompound}. */
    public NBTTagCompound toNbt() {
        NBTTagCompound compound = new NBTTagCompound();
        writeToNBT(compound);
        return compound;
    }

    /**
     * Performs a full compressed binary NBT round-trip via {@link NbtFixtures#roundTrip(NBTTagCompound)}
     * and returns a newly hydrated {@link FakeTileEntity}.
     */
    public FakeTileEntity roundTripNbt() {
        NBTTagCompound decoded = NbtFixtures.roundTrip(toNbt());
        FakeTileEntity restored = new FakeTileEntity();
        restored.readFromNBT(decoded);
        return restored;
    }
}
