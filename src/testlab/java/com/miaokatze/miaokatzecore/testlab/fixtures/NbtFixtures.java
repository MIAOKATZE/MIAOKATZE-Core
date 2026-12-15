// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.fixtures;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.UUID;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;

/**
 * Fluent offline NBT builder and binary round-trip helper for headless unit tests and testlab probes.
 * Requires no Minecraft bootstrap or client classes.
 */
public final class NbtFixtures {

    private NbtFixtures() {}

    /** Starts an empty fluent {@link NBTTagCompound} builder. */
    public static CompoundBuilder compound() {
        return new CompoundBuilder(new NBTTagCompound());
    }

    /** Starts a fluent builder initialized with a defensive copy of {@code source}. */
    public static CompoundBuilder from(NBTTagCompound source) {
        Objects.requireNonNull(source, "source");
        return new CompoundBuilder((NBTTagCompound) source.copy());
    }

    /** Builds an {@link NBTTagList} from the supplied tag elements (defensively copied). */
    public static NBTTagList listOf(NBTBase... items) {
        NBTTagList list = new NBTTagList();
        if (items != null) {
            for (NBTBase item : items) {
                if (item != null) list.appendTag(item.copy());
            }
        }
        return list;
    }

    /** Builds an {@link NBTTagList} of {@link NBTTagString} entries. */
    public static NBTTagList listOfStrings(String... items) {
        NBTTagList list = new NBTTagList();
        if (items != null) {
            for (String item : items) {
                if (item != null) list.appendTag(new NBTTagString(item));
            }
        }
        return list;
    }

    /** Builds an {@link NBTTagList} from fluent compound builders. */
    public static NBTTagList listOfCompounds(CompoundBuilder... builders) {
        NBTTagList list = new NBTTagList();
        if (builders != null) {
            for (CompoundBuilder builder : builders) {
                if (builder != null) list.appendTag(builder.build());
            }
        }
        return list;
    }

    /** Serializes {@code source} to compressed NBT bytes. */
    public static byte[] toBytes(NBTTagCompound source) {
        Objects.requireNonNull(source, "source");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            CompressedStreamTools.writeCompressed(source, out);
        } catch (IOException failure) {
            throw new UncheckedIOException("Failed to serialize NBTTagCompound", failure);
        }
        return out.toByteArray();
    }

    /** Deserializes compressed NBT bytes back into a fresh {@link NBTTagCompound}. */
    public static NBTTagCompound fromBytes(byte[] bytes) {
        Objects.requireNonNull(bytes, "bytes");
        try {
            return CompressedStreamTools.readCompressed(new ByteArrayInputStream(bytes));
        } catch (IOException failure) {
            throw new UncheckedIOException("Failed to deserialize NBTTagCompound", failure);
        }
    }

    /** Performs a full compressed binary serialize/deserialize round-trip on {@code source}. */
    public static NBTTagCompound roundTrip(NBTTagCompound source) {
        return fromBytes(toBytes(source));
    }

    /** Fluent mutable builder that returns defensive copies on {@link #build()}. */
    public static final class CompoundBuilder {

        private final NBTTagCompound tag;

        private CompoundBuilder(NBTTagCompound tag) {
            this.tag = tag;
        }

        public CompoundBuilder putByte(String key, byte value) {
            tag.setByte(Objects.requireNonNull(key, "key"), value);
            return this;
        }

        public CompoundBuilder putShort(String key, short value) {
            tag.setShort(Objects.requireNonNull(key, "key"), value);
            return this;
        }

        public CompoundBuilder putInt(String key, int value) {
            tag.setInteger(Objects.requireNonNull(key, "key"), value);
            return this;
        }

        public CompoundBuilder putLong(String key, long value) {
            tag.setLong(Objects.requireNonNull(key, "key"), value);
            return this;
        }

        public CompoundBuilder putFloat(String key, float value) {
            tag.setFloat(Objects.requireNonNull(key, "key"), value);
            return this;
        }

        public CompoundBuilder putDouble(String key, double value) {
            tag.setDouble(Objects.requireNonNull(key, "key"), value);
            return this;
        }

        public CompoundBuilder putString(String key, String value) {
            tag.setString(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
            return this;
        }

        public CompoundBuilder putBoolean(String key, boolean value) {
            tag.setBoolean(Objects.requireNonNull(key, "key"), value);
            return this;
        }

        public CompoundBuilder putByteArray(String key, byte[] value) {
            tag.setByteArray(
                Objects.requireNonNull(key, "key"),
                Objects.requireNonNull(value, "value")
                    .clone());
            return this;
        }

        public CompoundBuilder putIntArray(String key, int[] value) {
            tag.setIntArray(
                Objects.requireNonNull(key, "key"),
                Objects.requireNonNull(value, "value")
                    .clone());
            return this;
        }

        public CompoundBuilder putUuid(String key, UUID value) {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(value, "value");
            tag.setLong(key + "Most", value.getMostSignificantBits());
            tag.setLong(key + "Least", value.getLeastSignificantBits());
            return this;
        }

        public CompoundBuilder putTag(String key, NBTBase value) {
            tag.setTag(
                Objects.requireNonNull(key, "key"),
                Objects.requireNonNull(value, "value")
                    .copy());
            return this;
        }

        public CompoundBuilder putTag(String key, CompoundBuilder nested) {
            Objects.requireNonNull(nested, "nested");
            return putTag(key, nested.build());
        }

        public CompoundBuilder putList(String key, NBTTagList list) {
            return putTag(key, Objects.requireNonNull(list, "list"));
        }

        public CompoundBuilder putList(String key, NBTBase... items) {
            return putList(key, listOf(items));
        }

        /** Returns a defensive copy of the built {@link NBTTagCompound}. */
        public NBTTagCompound build() {
            return (NBTTagCompound) tag.copy();
        }

        /** Builds and immediately runs a binary round-trip via {@link NbtFixtures#roundTrip(NBTTagCompound)}. */
        public NBTTagCompound buildAndRoundTrip() {
            return roundTrip(build());
        }
    }
}
