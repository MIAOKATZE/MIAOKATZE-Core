// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.bq;

import static com.miaokatze.miaokatzecore.api.bq.QuestDefinitionPreflight.requireLong;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import betterquesting.questing.QuestLineDatabase;

/** Optional BetterQuesting integration. Call from server startup after inserting the pack's chapters. */
public final class QuestChapterOrder {

    // The wireless network's permanent save namespace is GTWN.
    private static final List<Long> PACKS = Arrays.asList(
        0x4754535200000000L, // GTSR
        0x4754574e00000000L, // GTSWN
        0x4754495400000000L, // GTIT
        0x47544d4200000000L); // GTMB

    private QuestChapterOrder() {}

    /**
     * Move installed chapters to the front in pack order. Only the owner sets its internal order,
     * so later injections preserve earlier manifests even when their UUIDs sort differently.
     * Unlisted chapters follow listed siblings. Other namespaces retain their relative order.
     *
     * @param owner high 64 bits of the pack's UUIDs
     * @param lines preflighted questLines from the owner's index
     * @return number of moves, for the caller's normal save/dirty handling
     */
    public static int apply(long owner, JsonArray lines) {
        if (!PACKS.contains(owner)) throw new IllegalArgumentException("Unknown BQ chapter namespace: " + owner);
        Map<UUID, Integer> rank = new HashMap<>();
        for (JsonElement element : lines) {
            JsonObject line = element.getAsJsonObject();
            if (requireLong(line, "idHigh") != owner) continue;
            UUID id = new UUID(owner, requireLong(line, "idLow"));
            rank.put(id, Math.toIntExact(requireLong(line, "orderIndex")));
        }

        QuestLineDatabase database = QuestLineDatabase.INSTANCE;
        List<UUID> front = new ArrayList<>();
        for (UUID id : database.keySet()) {
            if (id != null && PACKS.contains(id.getMostSignificantBits())) front.add(id);
        }
        // Snapshot the native order before any moves. BQ can assign a slot on the first lookup.
        Map<UUID, Integer> previous = new HashMap<>();
        for (UUID id : front) previous.put(id, database.getOrderIndex(id));
        front.sort(
            Comparator.<UUID>comparingInt(id -> PACKS.indexOf(id.getMostSignificantBits()))
                .thenComparing(rank::get, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingInt(previous::get));

        int moved = 0;
        for (int slot = 0; slot < front.size(); slot++) {
            UUID id = front.get(slot);
            if (database.getOrderIndex(id) == slot) continue;
            database.setOrderIndex(id, slot);
            moved++;
        }
        return moved;
    }
}
