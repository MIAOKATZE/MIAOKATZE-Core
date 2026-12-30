// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.IntRange;

/**
 * Property-based tests for Invariant D8: cross-source and deferred recipe derivation
 * order independence (commutativity), lossless deduplication, and idempotency.
 */
public class RecipeDerivationPropertyTest {

    enum SourceMap {

        CENTRIFUGE(TargetMap.CENTRIFUGE_NON_CELL),
        ELECTROLYZER(TargetMap.ELECTROLYZER_NON_CELL),
        MIXER(TargetMap.MIXER_NON_CELL),
        CHEMICAL_DEHYDRATOR(TargetMap.CHEMICAL_DEHYDRATOR_NON_CELL),
        COLD_TRAP(TargetMap.NUCLEAR_SALT_PROCESSING_PLANT),
        REACTOR_PROCESSING_UNIT(TargetMap.NUCLEAR_SALT_PROCESSING_PLANT);

        final TargetMap target;

        SourceMap(TargetMap target) {
            this.target = target;
        }
    }

    enum TargetMap {
        CENTRIFUGE_NON_CELL,
        ELECTROLYZER_NON_CELL,
        MIXER_NON_CELL,
        CHEMICAL_DEHYDRATOR_NON_CELL,
        NUCLEAR_SALT_PROCESSING_PLANT
    }

    static final class SyntheticRecipe {

        final SourceMap source;
        final String materialKey;
        final int euPerTick;
        final int duration;
        final int outputChance;
        final String metadataTag;
        final boolean customCategory;

        SyntheticRecipe(SourceMap source, String materialKey, int euPerTick, int duration, int outputChance,
            String metadataTag, boolean customCategory) {
            this.source = source;
            this.materialKey = materialKey;
            this.euPerTick = euPerTick;
            this.duration = duration;
            this.outputChance = outputChance;
            this.metadataTag = metadataTag;
            this.customCategory = customCategory;
        }

        /** Normalized equivalence key matching GTNonCellRecipes.EQUIVALENCE semantics per target map. */
        DerivedKey normalizedKey() {
            return new DerivedKey(
                source.target,
                materialKey,
                euPerTick,
                duration,
                outputChance,
                metadataTag,
                customCategory);
        }

        SyntheticRecipe copyInstance() {
            return new SyntheticRecipe(
                source,
                materialKey,
                euPerTick,
                duration,
                outputChance,
                metadataTag,
                customCategory);
        }
    }

    static final class DerivedKey {

        final TargetMap target;
        final String materialKey;
        final int euPerTick;
        final int duration;
        final int outputChance;
        final String metadataTag;
        final boolean customCategory;

        DerivedKey(TargetMap target, String materialKey, int euPerTick, int duration, int outputChance,
            String metadataTag, boolean customCategory) {
            this.target = target;
            this.materialKey = materialKey;
            this.euPerTick = euPerTick;
            this.duration = duration;
            this.outputChance = outputChance;
            this.metadataTag = metadataTag;
            this.customCategory = customCategory;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof DerivedKey)) return false;
            DerivedKey that = (DerivedKey) o;
            return euPerTick == that.euPerTick && duration == that.duration
                && outputChance == that.outputChance
                && customCategory == that.customCategory
                && target == that.target
                && Objects.equals(materialKey, that.materialKey)
                && Objects.equals(metadataTag, that.metadataTag);
        }

        @Override
        public int hashCode() {
            return Objects.hash(target, materialKey, euPerTick, duration, outputChance, metadataTag, customCategory);
        }

        @Override
        public String toString() {
            return target + ":"
                + materialKey
                + "@"
                + euPerTick
                + "eu/"
                + duration
                + "t/"
                + outputChance
                + "/"
                + metadataTag
                + (customCategory ? "/custom" : "");
        }
    }

    static final class ConsumerBatch {

        final String id;
        final List<SyntheticRecipe> recipes;
        final boolean hasDerivedCallback;

        ConsumerBatch(String id, List<SyntheticRecipe> recipes, boolean hasDerivedCallback) {
            this.id = id;
            this.recipes = recipes;
            this.hasDerivedCallback = hasDerivedCallback;
        }
    }

    /**
     * Pure-JVM harness faithfully mirroring GTNonCellRecipes' beforeMain snapshot,
     * delta extraction, cross-source target deduplication, and custom-category retention,
     * driven by the real production RecipeRegistrationEngine.
     */
    static final class DerivationWorld {

        final Map<SourceMap, List<SyntheticRecipe>> sourceMaps = new EnumMap<>(SourceMap.class);
        final Map<TargetMap, List<DerivedKey>> targetMaps = new EnumMap<>(TargetMap.class);
        private final Map<SourceMap, Set<SyntheticRecipe>> beforeSnapshot = new EnumMap<>(SourceMap.class);
        final List<String> phaseTrace = new ArrayList<>();
        final AtomicInteger deriveRuns = new AtomicInteger();
        final AtomicInteger finalizeRuns = new AtomicInteger();

        DerivationWorld(List<SyntheticRecipe> baselineSource, List<SyntheticRecipe> baselineTarget) {
            for (SourceMap sm : SourceMap.values()) {
                sourceMaps.put(sm, new ArrayList<SyntheticRecipe>());
            }
            for (TargetMap tm : TargetMap.values()) {
                targetMaps.put(tm, new ArrayList<DerivedKey>());
            }
            for (SyntheticRecipe r : baselineSource) {
                sourceMaps.get(r.source)
                    .add(r.copyInstance());
            }
            for (SyntheticRecipe r : baselineTarget) {
                DerivedKey key = r.normalizedKey();
                List<DerivedKey> list = targetMaps.get(key.target);
                if (r.customCategory || !list.contains(key)) {
                    list.add(key);
                }
            }
        }

        void beforeMain() {
            phaseTrace.add("gt-before-main");
            for (SourceMap sm : SourceMap.values()) {
                Set<SyntheticRecipe> snap = Collections.newSetFromMap(new IdentityHashMap<SyntheticRecipe, Boolean>());
                snap.addAll(sourceMaps.get(sm));
                beforeSnapshot.put(sm, snap);
            }
        }

        void derive() {
            phaseTrace.add("gt-derived");
            deriveRuns.incrementAndGet();
            Map<SourceMap, List<SyntheticRecipe>> addedBySource = new EnumMap<>(SourceMap.class);
            boolean empty = true;
            for (SourceMap sm : SourceMap.values()) {
                Set<SyntheticRecipe> before = beforeSnapshot.get(sm);
                List<SyntheticRecipe> added = new ArrayList<>();
                for (SyntheticRecipe recipe : sourceMaps.get(sm)) {
                    if (before == null || !before.contains(recipe)) {
                        added.add(recipe);
                    }
                }
                addedBySource.put(sm, added);
                empty &= added.isEmpty();
            }
            beforeSnapshot.clear();
            if (empty) return;

            Map<TargetMap, Set<DerivedKey>> seenByTarget = new EnumMap<>(TargetMap.class);
            for (SourceMap sm : SourceMap.values()) {
                List<SyntheticRecipe> added = addedBySource.get(sm);
                if (added.isEmpty()) continue;
                TargetMap target = sm.target;
                Set<DerivedKey> seen = seenByTarget.get(target);
                if (seen == null) {
                    seen = new HashSet<>();
                    for (DerivedKey existing : targetMaps.get(target)) {
                        if (!existing.customCategory) {
                            seen.add(existing);
                        }
                    }
                    seenByTarget.put(target, seen);
                }
                for (SyntheticRecipe recipe : added) {
                    DerivedKey converted = recipe.normalizedKey();
                    if (recipe.customCategory || seen.add(converted)) {
                        targetMaps.get(target)
                            .add(converted);
                    }
                }
            }
        }

        void finalizeRecipes() {
            phaseTrace.add("finalize");
            finalizeRuns.incrementAndGet();
        }

        Map<TargetMap, Set<DerivedKey>> defaultCategoryKeySets() {
            Map<TargetMap, Set<DerivedKey>> result = new EnumMap<>(TargetMap.class);
            for (TargetMap tm : TargetMap.values()) {
                Set<DerivedKey> set = new LinkedHashSet<>();
                for (DerivedKey k : targetMaps.get(tm)) {
                    if (!k.customCategory) {
                        set.add(k);
                    }
                }
                result.put(tm, set);
            }
            return result;
        }

        Map<TargetMap, Map<DerivedKey, Integer>> customCategoryMultisets() {
            Map<TargetMap, Map<DerivedKey, Integer>> result = new EnumMap<>(TargetMap.class);
            for (TargetMap tm : TargetMap.values()) {
                Map<DerivedKey, Integer> counts = new HashMap<>();
                for (DerivedKey k : targetMaps.get(tm)) {
                    if (k.customCategory) {
                        Integer prev = counts.get(k);
                        counts.put(k, prev == null ? 1 : prev + 1);
                    }
                }
                result.put(tm, counts);
            }
            return result;
        }

        void assertNoDefaultCategoryDuplicates() {
            for (TargetMap tm : TargetMap.values()) {
                Set<DerivedKey> seen = new HashSet<>();
                for (DerivedKey k : targetMaps.get(tm)) {
                    if (!k.customCategory) {
                        assertTrue(seen.add(k), "Duplicate default-category key in " + tm + ": " + k);
                    }
                }
            }
        }
    }

    private static DerivationWorld executePipeline(List<SyntheticRecipe> baselineSource,
        List<SyntheticRecipe> baselineTarget, List<ConsumerBatch> batches, int deferredSplitIndex,
        boolean shuffleRecipesPerBatch, long seed) {
        DerivationWorld world = new DerivationWorld(baselineSource, baselineTarget);
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        Random rng = new Random(seed);
        int clampedSplit = Math.max(0, Math.min(deferredSplitIndex, batches.size()));

        for (int i = 0; i < batches.size(); i++) {
            if (i == clampedSplit) {
                assertTrue(engine.schedule(), "schedule() should succeed once while OPEN");
                assertFalse(engine.schedule(), "second schedule() must be a no-op");
            }
            final ConsumerBatch batch = batches.get(i);
            final List<SyntheticRecipe> orderedRecipes = new ArrayList<>();
            for (SyntheticRecipe r : batch.recipes) {
                orderedRecipes.add(r.copyInstance());
            }
            if (shuffleRecipesPerBatch) {
                Collections.shuffle(orderedRecipes, rng);
            }
            Runnable mainCallback = new Runnable() {

                @Override
                public void run() {
                    world.phaseTrace.add("main:" + batch.id);
                    for (SyntheticRecipe r : orderedRecipes) {
                        world.sourceMaps.get(r.source)
                            .add(r);
                    }
                }
            };
            Runnable derivedCallback = batch.hasDerivedCallback ? new Runnable() {

                @Override
                public void run() {
                    world.phaseTrace.add("derived:" + batch.id);
                }
            } : null;
            engine.register(batch.id, mainCallback, derivedCallback);
        }

        engine.run(new Runnable() {

            @Override
            public void run() {
                world.beforeMain();
            }
        }, new Runnable() {

            @Override
            public void run() {
                world.derive();
            }
        }, new Runnable() {

            @Override
            public void run() {
                world.finalizeRecipes();
            }
        });
        assertTrue(engine.isComplete(), "engine must reach COMPLETE after run()");
        return world;
    }

    @Provide
    Arbitrary<SyntheticRecipe> syntheticRecipes() {
        Arbitrary<SourceMap> sources = Arbitraries.of(SourceMap.class);
        // Compact material pool intentionally induces cross-source and intra-batch collisions.
        Arbitrary<String> materials = Arbitraries.of("naquadah", "trinium", "plutonium", "uranium", "thorium", "salt");
        Arbitrary<Integer> eu = Arbitraries.of(30, 120, 480, 1920);
        Arbitrary<Integer> duration = Arbitraries.of(20, 100, 200);
        Arbitrary<Integer> chance = Arbitraries.of(10000, 7500, 5000);
        Arbitrary<String> meta = Arbitraries.of("default", "skip=false", "tier=2");
        Arbitrary<Boolean> customCat = Arbitraries
            .frequency(net.jqwik.api.Tuple.of(4, false), net.jqwik.api.Tuple.of(1, true));

        return Combinators.combine(sources, materials, eu, duration, chance, meta, customCat)
            .as(new Combinators.F7<SourceMap, String, Integer, Integer, Integer, String, Boolean, SyntheticRecipe>() {

                @Override
                public SyntheticRecipe apply(SourceMap s, String m, Integer e, Integer d, Integer c, String mt,
                    Boolean cc) {
                    return new SyntheticRecipe(s, m, e, d, c, mt, cc);
                }
            });
    }

    @Provide
    Arbitrary<List<SyntheticRecipe>> baselineRecipes() {
        return syntheticRecipes().list()
            .ofMinSize(0)
            .ofMaxSize(8);
    }

    @Provide
    Arbitrary<List<SyntheticRecipe>> nonEmptyRecipes() {
        return syntheticRecipes().list()
            .ofMinSize(1)
            .ofMaxSize(12);
    }

    @Provide
    Arbitrary<List<ConsumerBatch>> consumerBatches() {
        Arbitrary<List<SyntheticRecipe>> recipeLists = syntheticRecipes().list()
            .ofMinSize(0)
            .ofMaxSize(8);
        return recipeLists.list()
            .ofMinSize(1)
            .ofMaxSize(8)
            .flatMap(lists -> {
                List<Arbitrary<Boolean>> flags = new ArrayList<>();
                for (int i = 0; i < lists.size(); i++) {
                    flags.add(Arbitraries.of(true, false));
                }
                return Combinators.combine(flags)
                    .as(derivedFlags -> {
                        List<ConsumerBatch> batches = new ArrayList<>();
                        for (int i = 0; i < lists.size(); i++) {
                            batches.add(new ConsumerBatch("mod_" + i, lists.get(i), derivedFlags.get(i)));
                        }
                        return batches;
                    });
            });
    }

    @Property(tries = 200)
    void d8_crossSourceAndDeferredOrderIndependence(@ForAll("baselineRecipes") List<SyntheticRecipe> baselineSource,
        @ForAll("baselineRecipes") List<SyntheticRecipe> baselineTarget,
        @ForAll("consumerBatches") List<ConsumerBatch> batches, @ForAll @IntRange(min = 0, max = 8) int splitA,
        @ForAll @IntRange(min = 0, max = 8) int splitB, @ForAll long permSeed) {

        List<ConsumerBatch> permuted = new ArrayList<>(batches);
        Collections.shuffle(permuted, new Random(permSeed));

        DerivationWorld worldA = executePipeline(baselineSource, baselineTarget, batches, splitA, false, permSeed);
        DerivationWorld worldB = executePipeline(
            baselineSource,
            baselineTarget,
            permuted,
            splitB,
            true,
            permSeed ^ 0x9E3779B97F4A7C15L);

        // 1. Order independence (commutativity): identical derived sets regardless of registration/deferred order.
        assertEquals(worldA.defaultCategoryKeySets(), worldB.defaultCategoryKeySets());
        assertEquals(worldA.customCategoryMultisets(), worldB.customCategoryMultisets());

        // 2. Zero duplicate keys in default-category target maps.
        worldA.assertNoDefaultCategoryDuplicates();
        worldB.assertNoDefaultCategoryDuplicates();

        // 3. Lossless deduplication: target default keys == baselineTarget default keys U added default keys.
        Map<TargetMap, Set<DerivedKey>> expectedDefault = new EnumMap<>(TargetMap.class);
        for (TargetMap tm : TargetMap.values()) {
            expectedDefault.put(tm, new LinkedHashSet<DerivedKey>());
        }
        for (SyntheticRecipe r : baselineTarget) {
            if (!r.customCategory) {
                expectedDefault.get(r.source.target)
                    .add(r.normalizedKey());
            }
        }
        for (ConsumerBatch batch : batches) {
            for (SyntheticRecipe r : batch.recipes) {
                if (!r.customCategory) {
                    expectedDefault.get(r.source.target)
                        .add(r.normalizedKey());
                }
            }
        }
        assertEquals(expectedDefault, worldA.defaultCategoryKeySets());

        // 4. Phase ordering: gt-before-main < all main < gt-derived < all derived < finalize.
        assertPhaseOrdering(worldA.phaseTrace, batches.size());
        assertPhaseOrdering(worldB.phaseTrace, permuted.size());
    }

    @Property(tries = 200)
    void d8_crossSourceDuplicateInjectionIsLosslessAndUnique(
        @ForAll("nonEmptyRecipes") List<SyntheticRecipe> rawRecipes,
        @ForAll @IntRange(min = 1, max = 4) int duplicationFactor, @ForAll long seed) {

        Random rng = new Random(seed);
        List<SyntheticRecipe> withCrossSourceDuplicates = new ArrayList<>();
        for (SyntheticRecipe r : rawRecipes) {
            for (int copy = 0; copy < duplicationFactor; copy++) {
                // Mirror coldTrap <-> reactorProcessingUnit cross-source collision into nuclearSaltProcessingPlant.
                SourceMap targetSource = r.source;
                if (copy % 2 == 1 && r.source == SourceMap.COLD_TRAP) {
                    targetSource = SourceMap.REACTOR_PROCESSING_UNIT;
                } else if (copy % 2 == 1 && r.source == SourceMap.REACTOR_PROCESSING_UNIT) {
                    targetSource = SourceMap.COLD_TRAP;
                }
                withCrossSourceDuplicates.add(
                    new SyntheticRecipe(
                        targetSource,
                        r.materialKey,
                        r.euPerTick,
                        r.duration,
                        r.outputChance,
                        r.metadataTag,
                        r.customCategory));
            }
        }
        Collections.shuffle(withCrossSourceDuplicates, rng);

        // Split into two deferred consumer batches.
        int mid = withCrossSourceDuplicates.size() / 2;
        List<ConsumerBatch> batches = Arrays.asList(
            new ConsumerBatch("source_a", withCrossSourceDuplicates.subList(0, mid), true),
            new ConsumerBatch(
                "source_b",
                withCrossSourceDuplicates.subList(mid, withCrossSourceDuplicates.size()),
                false));

        DerivationWorld world = executePipeline(
            Collections.<SyntheticRecipe>emptyList(),
            Collections.<SyntheticRecipe>emptyList(),
            batches,
            1,
            false,
            seed);

        world.assertNoDefaultCategoryDuplicates();

        // Exact cardinality for default-category keys must equal distinct normalized keys.
        Map<TargetMap, Set<DerivedKey>> expectedDefault = new EnumMap<>(TargetMap.class);
        int expectedCustomTotal = 0;
        for (TargetMap tm : TargetMap.values()) {
            expectedDefault.put(tm, new LinkedHashSet<DerivedKey>());
        }
        for (SyntheticRecipe r : withCrossSourceDuplicates) {
            if (r.customCategory) {
                expectedCustomTotal++;
            } else {
                expectedDefault.get(r.source.target)
                    .add(r.normalizedKey());
            }
        }
        assertEquals(expectedDefault, world.defaultCategoryKeySets());

        int actualCustomTotal = 0;
        for (Map<DerivedKey, Integer> counts : world.customCategoryMultisets()
            .values()) {
            for (int c : counts.values()) {
                actualCustomTotal += c;
            }
        }
        assertEquals(expectedCustomTotal, actualCustomTotal);
    }

    @Property(tries = 200)
    void d8_executionAndRederivationIdempotency(@ForAll("baselineRecipes") List<SyntheticRecipe> baselineSource,
        @ForAll("consumerBatches") List<ConsumerBatch> batches, @ForAll @IntRange(min = 1, max = 5) int extraRuns) {

        final DerivationWorld world = new DerivationWorld(baselineSource, Collections.<SyntheticRecipe>emptyList());
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        final Map<String, AtomicInteger> mainCounts = new LinkedHashMap<>();
        final Map<String, AtomicInteger> derivedCounts = new LinkedHashMap<>();

        for (final ConsumerBatch batch : batches) {
            final AtomicInteger mainCount = new AtomicInteger();
            final AtomicInteger derivedCount = new AtomicInteger();
            mainCounts.put(batch.id, mainCount);
            if (batch.hasDerivedCallback) {
                derivedCounts.put(batch.id, derivedCount);
            }
            engine.register(batch.id, new Runnable() {

                @Override
                public void run() {
                    mainCount.incrementAndGet();
                    for (SyntheticRecipe r : batch.recipes) {
                        world.sourceMaps.get(r.source)
                            .add(r.copyInstance());
                    }
                }
            }, batch.hasDerivedCallback ? new Runnable() {

                @Override
                public void run() {
                    derivedCount.incrementAndGet();
                }
            } : null);
        }

        Runnable before = new Runnable() {

            @Override
            public void run() {
                world.beforeMain();
            }
        };
        Runnable derive = new Runnable() {

            @Override
            public void run() {
                world.derive();
            }
        };
        Runnable finish = new Runnable() {

            @Override
            public void run() {
                world.finalizeRecipes();
            }
        };

        engine.run(before, derive, finish);
        Map<TargetMap, List<DerivedKey>> snapshotAfterFirstRun = snapshotTargets(world.targetMaps);
        List<String> idsAfterFirstRun = engine.registeredIds();

        // Repeated engine.run(...) calls must be strict no-ops.
        for (int i = 0; i < extraRuns; i++) {
            engine.run(before, derive, finish);
        }

        assertTrue(engine.isComplete());
        assertEquals(1, world.deriveRuns.get());
        assertEquals(1, world.finalizeRuns.get());
        for (AtomicInteger count : mainCounts.values()) {
            assertEquals(1, count.get());
        }
        for (AtomicInteger count : derivedCounts.values()) {
            assertEquals(1, count.get());
        }
        assertEquals(snapshotAfterFirstRun, world.targetMaps);
        assertEquals(idsAfterFirstRun, engine.registeredIds());

        // Late submission after completion is rejected without mutating state.
        assertThrows(IllegalStateException.class, () -> engine.register("late_after_complete", () -> {}, null));
        assertEquals(idsAfterFirstRun, engine.registeredIds());

        // Re-deriving default-category recipes into the already-populated target maps adds zero new entries.
        Map<TargetMap, Set<DerivedKey>> beforeRederive = world.defaultCategoryKeySets();
        List<SyntheticRecipe> defaultOnly = new ArrayList<>();
        for (ConsumerBatch batch : batches) {
            for (SyntheticRecipe r : batch.recipes) {
                if (!r.customCategory) {
                    defaultOnly.add(r.copyInstance());
                }
            }
        }
        if (!defaultOnly.isEmpty()) {
            DerivationWorld secondPass = new DerivationWorld(Collections.<SyntheticRecipe>emptyList(), defaultOnly);
            RecipeRegistrationEngine secondEngine = new RecipeRegistrationEngine();
            secondEngine.register("rederive", () -> {
                for (SyntheticRecipe r : defaultOnly) {
                    secondPass.sourceMaps.get(r.source)
                        .add(r.copyInstance());
                }
            }, null);
            secondEngine.run(secondPass::beforeMain, secondPass::derive, secondPass::finalizeRecipes);
            secondPass.assertNoDefaultCategoryDuplicates();
            assertEquals(beforeRederive, secondPass.defaultCategoryKeySets());
        }
    }

    @Property(tries = 200)
    void d8_duplicateConsumerIdRejectedWithoutStateCorruption(@ForAll("consumerBatches") List<ConsumerBatch> batches,
        @ForAll @IntRange(min = 0, max = 7) int duplicateIndexRaw, @ForAll boolean scheduleBeforeDuplicate) {

        int duplicateIndex = duplicateIndexRaw % batches.size();
        RecipeRegistrationEngine engine = new RecipeRegistrationEngine();
        final List<String> executed = new ArrayList<>();

        for (int i = 0; i < batches.size(); i++) {
            final ConsumerBatch batch = batches.get(i);
            engine.register(batch.id, () -> executed.add(batch.id), null);
            if (i == duplicateIndex) {
                if (scheduleBeforeDuplicate) {
                    engine.schedule();
                }
                IllegalArgumentException err = assertThrows(
                    IllegalArgumentException.class,
                    () -> engine.register(batch.id, () -> executed.add("CORRUPTED:" + batch.id), null));
                assertTrue(
                    err.getMessage()
                        .contains("id=" + batch.id));
            }
        }

        engine.run(() -> {});
        assertTrue(engine.isComplete());
        assertEquals(batches.size(), executed.size());
        assertEquals(new HashSet<>(executed).size(), executed.size());
        assertEquals(engine.registeredIds(), executed);
    }

    private static Map<TargetMap, List<DerivedKey>> snapshotTargets(Map<TargetMap, List<DerivedKey>> targetMaps) {
        Map<TargetMap, List<DerivedKey>> copy = new EnumMap<>(TargetMap.class);
        for (TargetMap tm : TargetMap.values()) {
            copy.put(tm, new ArrayList<>(targetMaps.get(tm)));
        }
        return copy;
    }

    private static void assertPhaseOrdering(List<String> trace, int batchCount) {
        if (batchCount == 0) {
            assertTrue(trace.isEmpty());
            return;
        }
        int beforeIdx = trace.indexOf("gt-before-main");
        int gtDerivedIdx = trace.indexOf("gt-derived");
        int finalizeIdx = trace.indexOf("finalize");
        assertEquals(0, beforeIdx, "gt-before-main must run first");
        assertTrue(gtDerivedIdx > beforeIdx, "gt-derived must follow gt-before-main");
        assertEquals(trace.size() - 1, finalizeIdx, "finalize must run last");
        for (int i = 0; i < trace.size(); i++) {
            String event = trace.get(i);
            if (event.startsWith("main:")) {
                assertTrue(
                    i > beforeIdx && i < gtDerivedIdx,
                    "main callback must run between beforeMain and gtDerived");
            } else if (event.startsWith("derived:")) {
                assertTrue(
                    i > gtDerivedIdx && i < finalizeIdx,
                    "consumer derived callback must run between gtDerived and finalize");
            }
        }
    }
}
