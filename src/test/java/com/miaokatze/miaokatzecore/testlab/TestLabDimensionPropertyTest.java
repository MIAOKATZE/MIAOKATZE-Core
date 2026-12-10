// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;

import com.miaokatze.miaokatzecore.testlab.base.TestLabDimensionBase;
import com.miaokatze.miaokatzecore.testlab.base.TestLabWorldProviderBase;
import com.miaokatze.miaokatzecore.testlab.fixtures.FakeServerWorld;

/**
 * Pure-JVM jqwik property tests for {@link TestLabDimensionBase} registration idempotency,
 * exception rollback, conflict isolation, two-phase cross-restart cycles, and 4-layer {@code ownsWorld} checks.
 */
public final class TestLabDimensionPropertyTest {

    @Property(tries = 100)
    void registrationIsIdempotentAcrossRepeatedCalls(
        @ForAll @IntRange(min = -5000, max = 5000) int dimId,
        @ForAll @IntRange(min = -5000, max = 5000) int providerId,
        @ForAll @IntRange(min = 2, max = 6) int repeats) {

        FakeDimensionBridge bridge = new FakeDimensionBridge();
        TestLabDimensionBase dim = new TestLabDimensionBase(
            dimId,
            providerId,
            PrimaryProvider.class,
            false,
            "PROP-LAB",
            bridge);

        assertFalse(dim.register(false));
        assertEquals("disabled", dim.problem());
        assertFalse(dim.isRegistered());
        assertTrue(bridge.providers.isEmpty());
        assertTrue(bridge.dimensions.isEmpty());

        for (int i = 0; i < repeats; i++) {
            assertTrue(dim.register(true));
            assertTrue(dim.isRegistered());
            assertTrue(dim.isProviderRegistered());
            assertNull(dim.problem());
        }

        assertEquals(1, bridge.registerProviderCalls);
        assertEquals(1, bridge.registerDimensionCalls);
        assertEquals(PrimaryProvider.class, bridge.providers.get(Integer.valueOf(providerId)));
        assertEquals(Integer.valueOf(providerId), bridge.dimensions.get(Integer.valueOf(dimId)));
    }

    @Property(tries = 100)
    void registerDimensionExceptionRollsBackProviderWithZeroResidue(
        @ForAll @IntRange(min = -5000, max = 5000) int dimId,
        @ForAll @IntRange(min = -5000, max = 5000) int providerId) {

        FakeDimensionBridge bridge = new FakeDimensionBridge();
        bridge.throwOnRegisterDimension = true;
        TestLabDimensionBase dim = new TestLabDimensionBase(
            dimId,
            providerId,
            PrimaryProvider.class,
            false,
            "ROLLBACK-LAB",
            bridge);

        assertFalse(dim.register(true));
        assertFalse(dim.isRegistered());
        assertFalse(dim.isProviderRegistered());
        assertNotNull(dim.problem());
        assertTrue(dim.problem().contains("simulated registerDimension failure"));
        // Zero residue in bridge after rollback
        assertFalse(bridge.providers.containsKey(Integer.valueOf(providerId)));
        assertFalse(bridge.dimensions.containsKey(Integer.valueOf(dimId)));
        assertEquals(1, bridge.unregisterProviderCalls);

        // Once the fault clears, a subsequent registration succeeds cleanly
        bridge.throwOnRegisterDimension = false;
        assertTrue(dim.register(true));
        assertTrue(dim.isRegistered());
        assertNull(dim.problem());
    }

    @Property(tries = 100)
    void conflictNeverPollutesOriginalOwner(
        @ForAll @IntRange(min = -5000, max = 5000) int dimId,
        @ForAll @IntRange(min = -5000, max = 5000) int providerId,
        @ForAll boolean conflictOnProviderId) {

        FakeDimensionBridge bridge = new FakeDimensionBridge();
        TestLabDimensionBase owner = new TestLabDimensionBase(
            dimId,
            providerId,
            PrimaryProvider.class,
            false,
            "OWNER-LAB",
            bridge);
        assertTrue(owner.register(true));

        WorldServer ownerWorld = allocateWorldWithProvider(dimId, new PrimaryProvider());
        bridge.worlds.put(Integer.valueOf(dimId), ownerWorld);

        int challengerDimId = conflictOnProviderId ? dimId + 10000 : dimId;
        int challengerProviderId = conflictOnProviderId ? providerId : providerId + 10000;
        TestLabDimensionBase challenger = new TestLabDimensionBase(
            challengerDimId,
            challengerProviderId,
            ForeignProvider.class,
            false,
            "CHALLENGER-LAB",
            bridge);

        assertFalse(challenger.register(true));
        assertFalse(challenger.isRegistered());
        assertFalse(challenger.isProviderRegistered());
        assertNotNull(challenger.problem());

        // Original owner remains completely unpolluted
        assertTrue(owner.isRegistered());
        assertNull(owner.problem());
        assertEquals(PrimaryProvider.class, bridge.providers.get(Integer.valueOf(providerId)));
        assertEquals(Integer.valueOf(providerId), bridge.dimensions.get(Integer.valueOf(dimId)));
        assertSame(ownerWorld, bridge.getWorld(dimId));
        assertTrue(owner.ownsWorld(ownerWorld));
        assertFalse(challenger.ownsWorld(ownerWorld));
        // Challenger must not leave behind a dangling provider registration
        assertEquals(1, bridge.providers.size());
        assertEquals(1, bridge.dimensions.size());
    }

    @Property(tries = 80)
    void twoPhaseCrossRestartCyclePreservesProviderAndTogglesDimension(
        @ForAll @IntRange(min = -5000, max = 5000) int dimId,
        @ForAll @IntRange(min = -5000, max = 5000) int providerId,
        @ForAll @IntRange(min = 1, max = 6) int restartCycles) {

        FakeDimensionBridge bridge = new FakeDimensionBridge();
        TestLabDimensionBase dim = new TestLabDimensionBase(
            dimId,
            providerId,
            PrimaryProvider.class,
            false,
            "TWO-PHASE-LAB",
            bridge);

        assertTrue(dim.registerProviderOnly(true));
        assertTrue(dim.isProviderRegistered());
        assertFalse(dim.isRegistered());
        assertFalse(bridge.isDimensionRegistered(dimId));
        assertEquals(PrimaryProvider.class, bridge.providers.get(Integer.valueOf(providerId)));

        for (int cycle = 0; cycle < restartCycles; cycle++) {
            assertTrue(dim.registerDimensionOnServerStart());
            assertTrue(dim.isRegistered());
            assertTrue(bridge.isDimensionRegistered(dimId));
            assertEquals(providerId, bridge.getProviderType(dimId));

            // Idempotent start within same cycle
            assertTrue(dim.registerDimensionOnServerStart());

            WorldServer ws = allocateWorldWithProvider(dimId, new PrimaryProvider());
            bridge.worlds.put(Integer.valueOf(dimId), ws);
            assertTrue(dim.ownsWorld(ws));

            // Server stop unregisters dimension but preserves provider for next start
            dim.unregisterDimensionOnServerStop();
            bridge.worlds.remove(Integer.valueOf(dimId));
            assertFalse(dim.isRegistered());
            assertTrue(dim.isProviderRegistered());
            assertFalse(bridge.isDimensionRegistered(dimId));
            assertTrue(bridge.providers.containsKey(Integer.valueOf(providerId)));
            assertFalse(dim.ownsWorld(ws));
        }

        dim.rollbackProvider("shutdown-test");
        assertFalse(dim.isProviderRegistered());
        assertFalse(dim.isRegistered());
        assertEquals("shutdown-test", dim.problem());
        assertTrue(bridge.providers.isEmpty());
        assertTrue(bridge.dimensions.isEmpty());
    }

    @Property(tries = 80)
    void ownsWorldRejectsFakeWorldUnloadedAndTamperedProviderType(
        @ForAll @IntRange(min = -5000, max = 5000) int dimId,
        @ForAll @IntRange(min = -5000, max = 5000) int providerId) {

        FakeDimensionBridge bridge = new FakeDimensionBridge();
        TestLabDimensionBase dim = new TestLabDimensionBase(
            dimId,
            providerId,
            PrimaryProvider.class,
            false,
            "OWNERSHIP-LAB",
            bridge);
        assertTrue(dim.register(true));

        WorldServer realWorld = allocateWorldWithProvider(dimId, new PrimaryProvider());
        WorldServer twinFakeWorld = allocateWorldWithProvider(dimId, new PrimaryProvider());
        WorldServer wrongProviderClassWorld = allocateWorldWithProvider(dimId, new ForeignProvider());
        WorldServer wrongDimIdWorld = allocateWorldWithProvider(dimId + 1, new PrimaryProvider());

        // 1. Unloaded world (getWorld == null) -> false
        assertFalse(dim.ownsWorld(realWorld));
        assertFalse(TestLabDimensionBase.ownsWorld(realWorld, dimId, providerId, PrimaryProvider.class, bridge));

        // 2. Loaded real world -> true; fake worlds -> false
        bridge.worlds.put(Integer.valueOf(dimId), realWorld);
        assertTrue(dim.ownsWorld(realWorld));
        assertTrue(TestLabDimensionBase.ownsWorld(realWorld, dimId, providerId, PrimaryProvider.class, bridge));
        assertFalse(dim.ownsWorld(twinFakeWorld));
        assertFalse(dim.ownsWorld(wrongProviderClassWorld));
        assertFalse(dim.ownsWorld(wrongDimIdWorld));
        assertFalse(dim.ownsWorld(null));

        // 3. Tampered providerType in DimensionManager -> false
        bridge.dimensions.put(Integer.valueOf(dimId), Integer.valueOf(providerId + 1));
        assertFalse(dim.ownsWorld(realWorld));
        assertFalse(TestLabDimensionBase.ownsWorld(realWorld, dimId, providerId, PrimaryProvider.class, bridge));

        // 4. Unregistered dimension -> false
        bridge.dimensions.remove(Integer.valueOf(dimId));
        assertFalse(dim.ownsWorld(realWorld));
        assertFalse(TestLabDimensionBase.ownsWorld(realWorld, dimId, providerId, PrimaryProvider.class, bridge));
    }

    private static WorldServer allocateWorldWithProvider(int dimId, WorldProvider provider) {
        provider.dimensionId = dimId;
        WorldServer ws = FakeServerWorld.allocateOffline(WorldServer.class);
        try {
            java.lang.reflect.Field field = World.class.getDeclaredField("provider");
            field.setAccessible(true);
            field.set(ws, provider);
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException(failure);
        }
        return ws;
    }

    private static final class PrimaryProvider extends TestLabWorldProviderBase {

        @Override
        public String getDimensionName() {
            return "PrimaryLab";
        }
    }

    private static final class ForeignProvider extends TestLabWorldProviderBase {

        @Override
        public String getDimensionName() {
            return "ForeignLab";
        }
    }

    private static final class FakeDimensionBridge implements TestLabDimensionBase.DimensionBridge {

        final Map<Integer, Class<? extends WorldProvider>> providers = new HashMap<Integer, Class<? extends WorldProvider>>();
        final Map<Integer, Integer> dimensions = new HashMap<Integer, Integer>();
        final Map<Integer, WorldServer> worlds = new HashMap<Integer, WorldServer>();
        boolean throwOnRegisterDimension;
        int registerProviderCalls;
        int unregisterProviderCalls;
        int registerDimensionCalls;

        @Override
        public boolean isDimensionRegistered(int dimensionId) {
            return dimensions.containsKey(Integer.valueOf(dimensionId));
        }

        @Override
        public boolean registerProviderType(int providerId, Class<? extends WorldProvider> providerClass,
            boolean keepLoaded) {
            registerProviderCalls++;
            Integer key = Integer.valueOf(providerId);
            if (providers.containsKey(key)) return false;
            providers.put(key, providerClass);
            return true;
        }

        @Override
        public void unregisterProviderType(int providerId) {
            unregisterProviderCalls++;
            providers.remove(Integer.valueOf(providerId));
        }

        @Override
        public void registerDimension(int dimensionId, int providerId) {
            registerDimensionCalls++;
            if (throwOnRegisterDimension) {
                throw new IllegalStateException("simulated registerDimension failure");
            }
            dimensions.put(Integer.valueOf(dimensionId), Integer.valueOf(providerId));
        }

        @Override
        public void unregisterDimension(int dimensionId) {
            dimensions.remove(Integer.valueOf(dimensionId));
        }

        @Override
        public int getProviderType(int dimensionId) {
            Integer type = dimensions.get(Integer.valueOf(dimensionId));
            if (type == null) {
                throw new IllegalArgumentException("Unregistered dimension: " + dimensionId);
            }
            return type.intValue();
        }

        @Override
        public WorldServer getWorld(int dimensionId) {
            return worlds.get(Integer.valueOf(dimensionId));
        }

        @Override
        public void initDimension(int dimensionId) {}
    }
}
