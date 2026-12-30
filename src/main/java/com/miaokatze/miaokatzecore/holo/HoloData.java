// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.holo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldSavedData;

/** A save-wide definition registry. Only the server thread touches this object. */
public final class HoloData extends WorldSavedData {

    static final String KEY = "miaokatzecore_holograms";
    static final String CONFLICT = "miaokatzecore.holo.conflict";
    private static final int MAX_ENTRIES = 1024;
    private final Map<String, HoloView> entries = new LinkedHashMap<>();
    private final Map<String, Set<UUID>> voters = new HashMap<>();
    private final Map<Integer, Map<Long, Set<String>>> chunks = new HashMap<>();
    private long sequence;
    // MapStorage constructs the instance before decompressing the file.
    private boolean damaged = true;

    static HoloData create() {
        HoloData data = new HoloData(KEY);
        data.damaged = false;
        return data;
    }

    boolean ready() {
        return !damaged;
    }

    public HoloData(String name) {
        super(name);
    }

    HoloView get(String id) {
        return entries.get(id);
    }

    List<String> ids() {
        return new ArrayList<>(entries.keySet());
    }

    Set<String> at(int dimension, int x, int z) {
        Map<Long, Set<String>> index = chunks.get(dimension);
        if (index == null) return Collections.emptySet();
        return index.getOrDefault(ChunkCoordIntPair.chunkXZ2Int(x, z), Collections.emptySet());
    }

    private void index(HoloView view) {
        entries.put(view.id, view);
        chunks.computeIfAbsent(view.dimension, d -> new HashMap<>())
            .computeIfAbsent(ChunkCoordIntPair.chunkXZ2Int(view.chunkX(), view.chunkZ()), k -> new HashSet<>())
            .add(view.id);
    }

    private void unindex(HoloView view) {
        entries.remove(view.id);
        Map<Long, Set<String>> index = chunks.get(view.dimension);
        long key = ChunkCoordIntPair.chunkXZ2Int(view.chunkX(), view.chunkZ());
        Set<String> ids = index.get(key);
        ids.remove(view.id);
        if (ids.isEmpty()) index.remove(key);
        if (index.isEmpty()) chunks.remove(view.dimension);
    }

    private HoloView expect(String id, long revision) {
        HoloView old = entries.get(id);
        if (damaged || (old == null ? revision != 0 : old.revision != revision))
            throw new IllegalArgumentException(CONFLICT);
        return old;
    }

    HoloView save(String id, long revision, int dim, double x, double y, double z, String kind, List<String> lines,
        int range, long value, long max, String yes, String no, long now) {
        HoloView old = expect(id, revision);
        if (old == null && entries.size() >= MAX_ENTRIES)
            throw new IllegalArgumentException("miaokatzecore.holo.limit");
        boolean sameType = old != null && old.kind.equals(kind);
        boolean samePoll = old != null && old.samePoll(kind, lines, yes, no);
        if ("vote".equals(kind)) {
            value = samePoll ? old.value : 0;
            max = samePoll ? old.max : 0;
        } else if ("countdown".equals(kind)) {
            HoloView.check((sameType && value == 0) || (value > 0 && value <= 31536000));
            value = value == 0 ? old.value : now + value * 1000;
            max = 0;
        } else if ("timer".equals(kind)) {
            value = sameType && value == 0 ? old.value : now;
            max = 0;
        } else if (!"progress".equals(kind)) {
            value = 0;
            max = 0;
        }
        HoloView view = new HoloView(id, dim, x, y, z, sequence + 1, kind, lines, range, value, max, yes, no);
        if (!samePoll) voters.remove(id);
        if (old != null) unindex(old);
        index(view);
        sequence = view.revision;
        markDirty();
        return view;
    }

    HoloView remove(String id, long revision) {
        HoloView old = expect(id, revision);
        if (old == null) throw new IllegalArgumentException(CONFLICT);
        unindex(old);
        voters.remove(id);
        markDirty();
        return old;
    }

    // Counts change without changing the ballot's revision, so two concurrent voters can both be counted.
    HoloView cast(String id, long revision, UUID player, boolean support) {
        HoloView old = expect(id, revision);
        HoloView.check(old != null && "vote".equals(old.kind) && player != null);
        Set<UUID> voted = voters.computeIfAbsent(id, k -> new HashSet<>());
        if (!voted.add(player)) return null;
        HoloView counted = old.counted(support);
        entries.put(id, counted);
        markDirty();
        return counted;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        // MapStorage may retain the instance even when loading fails. Do not overwrite an unreadable registry.
        damaged = true;
        entries.clear();
        chunks.clear();
        voters.clear();
        sequence = tag.getLong("sequence");
        HoloView.check(tag.getInteger("schema") == 1 && tag.hasKey("entries", 9));
        NBTTagList list = tag.getTagList("entries", 10);
        HoloView.check(list.tagCount() <= MAX_ENTRIES);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound row = list.getCompoundTagAt(i);
            HoloView entry = HoloView.decode(row);
            HoloView.check(!entries.containsKey(entry.id));
            if ("vote".equals(entry.kind)) {
                Set<UUID> voted = new HashSet<>();
                NBTTagList saved = row.getTagList("voters", 8);
                for (int j = 0; j < saved.tagCount(); j++) voted.add(UUID.fromString(saved.getStringTagAt(j)));
                HoloView.check(voted.size() == entry.value + entry.max);
                voters.put(entry.id, voted);
            }
            sequence = Math.max(sequence, entry.revision);
            index(entry);
        }
        damaged = false;
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        tag.setInteger("schema", 1);
        tag.setLong("sequence", sequence);
        NBTTagList list = new NBTTagList();
        for (HoloView entry : entries.values()) {
            NBTTagCompound row = entry.encode();
            if (voters.containsKey(entry.id)) {
                NBTTagList saved = new NBTTagList();
                for (UUID player : voters.get(entry.id)) saved.appendTag(new NBTTagString(player.toString()));
                row.setTag("voters", saved);
            }
            list.appendTag(row);
        }
        tag.setTag("entries", list);
    }
}
