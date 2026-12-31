// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.api.bq;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import betterquesting.api.questing.IQuestLine;
import betterquesting.questing.QuestLineDatabase;

/** Exercise each permutation and subset in a fresh, isolated BQ database and a shuffled existing book. */
final class QuestChapterOrderContracts {

    private static final long[] PACKS = { 0x4754535200000000L, 0x4754574e00000000L, 0x4754495400000000L,
        0x47544d4200000000L };
    private static final int[][] CHAPTERS = { { 1, 4, 3, 2 }, { 1 }, { 1, 2 }, { 1 } };
    private static final QuestLineDatabase BOOK = QuestLineDatabase.INSTANCE;

    private QuestChapterOrderContracts() {}

    static void verify() {
        if (!BOOK.isEmpty()) throw new AssertionError("Expected a disposable BQ database");
        try {
            permutations(new ArrayList<>());
        } finally {
            BOOK.clear();
        }
    }

    private static void permutations(List<Integer> order) {
        if (!order.isEmpty()) {
            exercise(order, false);
            exercise(order, true);
        }
        for (int i = 0; i < PACKS.length; i++) {
            if (order.contains(i)) continue;
            order.add(i);
            permutations(order);
            order.remove(order.size() - 1);
        }
    }

    private static JsonArray manifest(int pack) {
        JsonArray lines = new JsonArray();
        // Deliberately reverse traversal, including the old overlapping order numbers.
        for (int n = CHAPTERS[pack].length - 1; n >= 0; n--) {
            JsonObject spec = new JsonObject();
            spec.addProperty("idHigh", PACKS[pack]);
            spec.addProperty("idLow", CHAPTERS[pack][n]);
            spec.addProperty("orderIndex", 900 + pack + n);
            lines.add(spec);
        }
        return lines;
    }

    private static void exercise(List<Integer> order, boolean upgrade) {
        BOOK.clear();
        List<UUID> expected = new ArrayList<>();
        for (int i = 0; i < PACKS.length; i++) {
            if (order.contains(i)) for (int low : CHAPTERS[i]) expected.add(new UUID(PACKS[i], low));
        }
        // Foreign lines include a similar UUID prefix and a non-lexicographic display order.
        expected.add(new UUID(PACKS[1] + 1, 1));
        expected.add(new UUID(0, 5));
        expected.add(new UUID(0, 2));
        List<UUID> seed = new ArrayList<>(expected);
        if (!upgrade) seed.subList(0, seed.size() - 3)
            .clear();
        Collections.shuffle(seed, new java.util.Random(order.hashCode()));
        expected.subList(expected.size() - 3, expected.size())
            .clear();
        Map<UUID, IQuestLine> originals = new HashMap<>();
        for (UUID id : seed) {
            originals.put(id, BOOK.createNew(id));
            BOOK.setOrderIndex(id, Integer.MAX_VALUE);
            if (!expected.contains(id)) expected.add(id);
        }
        for (int i : order) {
            if (!upgrade) for (int low : CHAPTERS[i]) {
                UUID id = new UUID(PACKS[i], low);
                originals.put(id, BOOK.createNew(id));
            }
            QuestChapterOrder.apply(PACKS[i], manifest(i));
        }
        for (int i : order) {
            if (QuestChapterOrder.apply(PACKS[i], manifest(i)) != 0)
                throw new AssertionError("Second pass moved lines");
        }
        if (BOOK.size() != expected.size()) throw new AssertionError("Lost or added chapters");
        for (UUID id : expected) {
            if (BOOK.get(id) != originals.get(id) || BOOK.getOrderIndex(id) != expected.indexOf(id)) {
                throw new AssertionError("Changed chapter or position: " + id + ", injection order " + order);
            }
        }
    }
}
