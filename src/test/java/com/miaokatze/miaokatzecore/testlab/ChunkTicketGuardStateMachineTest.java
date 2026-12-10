// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.state.Action;
import net.jqwik.api.state.ActionChain;
import net.jqwik.api.state.Transformer;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.EmptyChunk;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.testlab.fixtures.FakeServerWorld;
import com.miaokatze.miaokatzecore.testlab.runtime.ChunkTicketGuard;

/**
 * Pure-JVM jqwik {@link ActionChain} state-machine & invariant tests for {@link ChunkTicketGuard}.
 */
public final class ChunkTicketGuardStateMachineTest {

    @Property(tries = 120)
    void stateMachineConservesTicketsHoldsAndShutdownSafety(
        @ForAll("guardActions") ActionChain<GuardModel> chain) {
        GuardModel end = chain.withInvariant("ticket-conservation", model -> {
            if (!model.shutdownTriggered) {
                assertEquals(model.bridge.liveTickets.size(), model.guard.activeTicketCount());
                assertEquals(model.bridge.totalForcedChunks(), model.guard.forcedChunkCount());
            } else {
                assertEquals(0, model.guard.activeTicketCount());
                assertEquals(0, model.guard.forcedChunkCount());
            }
            assertEquals(model.expectedTotalHolds(), model.guard.holdCount());
            assertEquals(model.expectedTotalHolds() > 0, model.guard.hasActiveHolds());
            assertTrue(model.guard.activeTicketCount() <= model.guard.maxTickets());
            assertEquals(0, model.bridge.releaseTicketCallsAfterShutdown);
            assertEquals(0, model.bridge.unforceCallsAfterShutdown);
        })
            .run();

        // Final idempotent releaseAll must leave zero live tickets and zero post-shutdown bridge calls
        end.guard.releaseAll();
        end.guard.releaseAll();
        assertEquals(0, end.guard.activeTicketCount());
        assertEquals(0, end.guard.forcedChunkCount());
        assertEquals(0, end.guard.holdCount());
        assertFalse(end.guard.hasAnchor());
        assertEquals(0, end.bridge.releaseTicketCallsAfterShutdown);
        assertEquals(0, end.bridge.unforceCallsAfterShutdown);
    }

    @Provide
    Arbitrary<ActionChain<GuardModel>> guardActions() {
        return ActionChain.startWith(() -> new GuardModel(3, 2))
            .withAction(new ForceChunkAction())
            .withAction(new EnsureAnchorAction())
            .withAction(new ReleaseAnchorAction())
            .withAction(new AcquireHoldAction())
            .withAction(new ReleaseHoldAction())
            .withAction(new SuspendChunkAction())
            .withAction(new StagedReleaseAction())
            .withAction(new ReleaseAllAction())
            .withAction(new RemoteUnloadAction())
            .withAction(new ShutdownUnloadAction())
            .withMaxTransformations(35);
    }

    @Property(tries = 60)
    void batchForceFailureRollsBackAtomically(
        @ForAll @IntRange(min = 1, max = 3) int maxTickets,
        @ForAll @IntRange(min = 1, max = 3) int depthPerTicket) {

        int totalCapacity = maxTickets * depthPerTicket;
        FakeChunkBridge bridge = new FakeChunkBridge(depthPerTicket);
        ChunkTicketGuard<String, FakeTicket> guard = new ChunkTicketGuard<String, FakeTicket>(
            bridge,
            maxTickets,
            "atomic-test");

        // Pre-force 1 chunk that must survive the subsequent failing batch
        guard.forceChunk("world", 100, 100);
        int ticketsBefore = guard.activeTicketCount();
        int chunksBefore = guard.forcedChunkCount();

        // Request more chunks than remaining capacity
        List<ChunkCoordIntPair> oversized = new ArrayList<ChunkCoordIntPair>();
        for (int i = 0; i < totalCapacity + 2; i++) {
            oversized.add(new ChunkCoordIntPair(i, 0));
        }

        assertThrows(IllegalStateException.class, () -> guard.forceChunks("world", oversized));
        assertEquals(ticketsBefore, guard.activeTicketCount());
        assertEquals(chunksBefore, guard.forcedChunkCount());
        assertEquals(bridge.liveTickets.size(), guard.activeTicketCount());
        assertTrue(guard.isChunkForced(100, 100));
        assertFalse(guard.isChunkForced(0, 0));
    }

    @Property(tries = 40)
    void nonPositiveDepthTicketIsRejectedAndReleasedImmediately(
        @ForAll @IntRange(min = -10, max = 0) int nonPositiveDepth) {

        FakeChunkBridge bridge = new FakeChunkBridge(nonPositiveDepth);
        ChunkTicketGuard<String, FakeTicket> guard = new ChunkTicketGuard<String, FakeTicket>(bridge, 4, "depth-test");

        assertThrows(IllegalStateException.class, () -> guard.forceChunk("world", 0, 0));
        assertEquals(0, guard.activeTicketCount());
        assertEquals(0, guard.forcedChunkCount());
        assertTrue(bridge.liveTickets.isEmpty());
        assertEquals(1, bridge.releaseTicketCalls);
    }

    @Property(tries = 50)
    void stagedReleaseTerminatesInBoundedTicks(
        @ForAll @IntRange(min = 1, max = 12) int chunkCount,
        @ForAll @IntRange(min = 1, max = 5) int chunksPerTick) {

        FakeChunkBridge bridge = new FakeChunkBridge(3);
        ChunkTicketGuard<String, FakeTicket> guard = new ChunkTicketGuard<String, FakeTicket>(bridge, 10, "staged");

        guard.ensureAnchor("world", -99, -99);
        for (int i = 0; i < chunkCount; i++) {
            guard.forceChunk("world", i, 0);
        }

        int queued = guard.beginStagedRelease(chunksPerTick);
        assertEquals(chunkCount, queued);

        int expectedTicks = (chunkCount + chunksPerTick - 1) / chunksPerTick;
        int ticks = 0;
        while (guard.tickStagedRelease()) {
            ticks++;
            assertTrue(ticks <= expectedTicks, "staged release exceeded bound");
        }
        ticks++; // Final tick that returned false
        assertEquals(expectedTicks, ticks);
        assertFalse(guard.isStagedReleaseActive());
        // Anchor remains intact, all normal chunks released
        assertEquals(1, guard.forcedChunkCount());
        assertTrue(guard.isChunkForced(-99, -99));
        assertEquals(1, guard.activeTicketCount());
    }

    @Property(tries = 60)
    void opisHoldDoesNotBlockBusinessCleanupPendingAfterBusinessRelease(
        @ForAll @IntRange(min = 1, max = 8) int businessChunks,
        @ForAll @IntRange(min = 1, max = 4) int depthPerTicket,
        @ForAll @IntRange(min = 1, max = 3) int opisHoldRefs) {

        FakeChunkBridge bridge = new FakeChunkBridge(depthPerTicket);
        ChunkTicketGuard<String, FakeTicket> guard = new ChunkTicketGuard<String, FakeTicket>(
            bridge,
            16,
            "opis-deadlock-regression");

        for (int i = 0; i < opisHoldRefs; i++) {
            guard.acquireHold("world", 0, 0, "opis");
        }
        assertTrue(guard.hasHold("opis"));
        assertFalse(guard.hasBusinessCleanupPending());

        guard.ensureAnchor("world", 0, 0);
        for (int i = 1; i <= businessChunks; i++) {
            guard.forceChunk("world", i, 0);
        }
        assertTrue(guard.hasBusinessCleanupPending());
        assertTrue(guard.activeBusinessTicketCount() > 0);

        for (int i = 1; i <= businessChunks; i++) {
            assertTrue(guard.suspendChunk(i, 0));
        }
        guard.releaseAnchor();

        // Key invariant: once business anchor and business chunks are released, cleanupPending must be false
        // even while "opis" hold keeps physical tickets alive for host sampling.
        assertFalse(guard.hasAnchor());
        assertEquals(0, guard.activeBusinessTicketCount());
        assertFalse(guard.hasBusinessCleanupPending());
        assertTrue(guard.hasHold("opis"));
        assertTrue(guard.activeTicketCount() > 0);
        assertFalse(bridge.liveTickets.isEmpty());

        for (int i = 0; i < opisHoldRefs - 1; i++) {
            assertTrue(guard.releaseHold("opis"));
            assertTrue(guard.hasHold("opis"));
            assertTrue(guard.activeTicketCount() > 0);
        }
        assertTrue(guard.releaseHold("opis"));
        assertFalse(guard.hasHold("opis"));
        assertEquals(0, guard.activeTicketCount());
        assertEquals(0, guard.forcedChunkCount());
        assertTrue(bridge.liveTickets.isEmpty());
    }

    @Test
    void preShutdownReleaseExceptionIsNotSwallowedAndStillCleansUp() {
        FakeChunkBridge bridge = new FakeChunkBridge(1);
        ChunkTicketGuard<String, FakeTicket> guard = new ChunkTicketGuard<String, FakeTicket>(bridge, 5, "err-test");

        guard.forceChunk("world", 0, 0);
        guard.forceChunk("world", 1, 0);
        assertEquals(2, guard.activeTicketCount());

        bridge.throwOnReleaseTicket = true;
        IllegalStateException ex = assertThrows(
            IllegalStateException.class,
            () -> guard.onWorldUnload(false, true));
        assertTrue(ex.getMessage().contains("simulated releaseTicket failure"));
        // Still attempted to release every ticket and cleared local state
        assertEquals(2, bridge.releaseTicketCalls);
        assertEquals(0, guard.activeTicketCount());
        assertEquals(0, guard.forcedChunkCount());
    }

    @Test
    void loadAndVerifyChunkEnforcesAllSixEmptyChunkChecks() {
        FakeServerWorld world = FakeServerWorld.create(-50);

        // 1. null chunk
        assertThrows(IllegalStateException.class, () -> ChunkTicketGuard.verifyLoadedChunk(null, 2, 3));

        // 2. EmptyChunk instance
        EmptyChunk emptyChunk = FakeServerWorld.allocateOffline(EmptyChunk.class);
        assertThrows(IllegalStateException.class, () -> ChunkTicketGuard.verifyLoadedChunk(emptyChunk, 2, 3));

        // 3. chunk.isEmpty() == true
        Chunk isEmptyStub = new StubChunk(world, 2, 3, true, true);
        assertThrows(IllegalStateException.class, () -> ChunkTicketGuard.verifyLoadedChunk(isEmptyStub, 2, 3));

        // 4. !chunk.isChunkLoaded
        Chunk unloadedStub = new StubChunk(world, 2, 3, false, false);
        assertThrows(IllegalStateException.class, () -> ChunkTicketGuard.verifyLoadedChunk(unloadedStub, 2, 3));

        // 5. coordinate mismatch
        Chunk wrongCoords = new StubChunk(world, 9, 9, false, true);
        assertThrows(IllegalStateException.class, () -> ChunkTicketGuard.verifyLoadedChunk(wrongCoords, 2, 3));

        // 6. null worldObj
        Chunk nullWorld = new StubChunk(null, 2, 3, false, true);
        assertThrows(IllegalStateException.class, () -> ChunkTicketGuard.verifyLoadedChunk(nullWorld, 2, 3));

        // Valid loaded chunk passes all 6 checks
        Chunk valid = new StubChunk(world, 2, 3, false, true);
        assertEquals(valid, ChunkTicketGuard.verifyLoadedChunk(valid, 2, 3));
    }

    // --- State machine model & actions ---

    static final class GuardModel {

        final FakeChunkBridge bridge;
        final ChunkTicketGuard<String, FakeTicket> guard;
        final Map<String, Integer> expectedHolds = new LinkedHashMap<String, Integer>();
        boolean shutdownTriggered;

        GuardModel(int maxTickets, int depthPerTicket) {
            this.bridge = new FakeChunkBridge(depthPerTicket);
            this.guard = new ChunkTicketGuard<String, FakeTicket>(bridge, maxTickets, "sm-guard");
        }

        int expectedTotalHolds() {
            int sum = 0;
            for (Integer v : expectedHolds.values()) sum += v.intValue();
            return sum;
        }
    }

    private static final class ForceChunkAction implements Action.Independent<GuardModel> {

        @Override
        public Arbitrary<Transformer<GuardModel>> transformer() {
            return Arbitraries.integers()
                .between(0, 7)
                .map(x -> Transformer.mutate("force(" + x + ",0)", m -> {
                    int beforeTickets = m.guard.activeTicketCount();
                    int beforeChunks = m.guard.forcedChunkCount();
                    try {
                        m.guard.forceChunk("w", x.intValue(), 0);
                    } catch (IllegalStateException expectedWhenFullOrShutdown) {
                        assertEquals(beforeTickets, m.guard.activeTicketCount());
                        assertEquals(beforeChunks, m.guard.forcedChunkCount());
                    }
                }));
        }
    }

    private static final class EnsureAnchorAction implements Action.Independent<GuardModel> {

        @Override
        public Arbitrary<Transformer<GuardModel>> transformer() {
            return Arbitraries.integers()
                .between(-1, 1)
                .map(x -> Transformer.mutate("anchor(" + x + ",0)", m -> {
                    try {
                        m.guard.ensureAnchor("w", x.intValue(), 0);
                    } catch (IllegalStateException ignoredWhenFullOrShutdown) {
                        // Invariants verified by ActionChain
                    }
                }));
        }
    }

    private static final class ReleaseAnchorAction implements Action.Independent<GuardModel> {

        @Override
        public Arbitrary<Transformer<GuardModel>> transformer() {
            return Arbitraries.just(Transformer.mutate("releaseAnchor", m -> m.guard.releaseAnchor()));
        }
    }

    private static final class AcquireHoldAction implements Action.Independent<GuardModel> {

        @Override
        public Arbitrary<Transformer<GuardModel>> transformer() {
            return Arbitraries.of("opis", "run", "audit")
                .map(reason -> Transformer.mutate("acquireHold(" + reason + ")", m -> {
                    try {
                        m.guard.acquireHold("w", reason);
                        Integer prev = m.expectedHolds.get(reason);
                        m.expectedHolds.put(reason, Integer.valueOf(prev == null ? 1 : prev.intValue() + 1));
                    } catch (IllegalStateException ignoredWhenFullOrShutdown) {
                        // Capacity or shutdown rejected hold cleanly
                    }
                }));
        }
    }

    private static final class ReleaseHoldAction implements Action.Independent<GuardModel> {

        @Override
        public Arbitrary<Transformer<GuardModel>> transformer() {
            return Arbitraries.of("opis", "run", "audit", "unknown")
                .map(reason -> Transformer.mutate("releaseHold(" + reason + ")", m -> {
                    boolean released = m.guard.releaseHold(reason);
                    Integer prev = m.expectedHolds.get(reason);
                    if (prev != null && prev.intValue() > 0) {
                        assertTrue(released);
                        int next = prev.intValue() - 1;
                        if (next == 0) m.expectedHolds.remove(reason);
                        else m.expectedHolds.put(reason, Integer.valueOf(next));
                    } else {
                        assertFalse(released);
                    }
                }));
        }
    }

    private static final class SuspendChunkAction implements Action.Independent<GuardModel> {

        @Override
        public Arbitrary<Transformer<GuardModel>> transformer() {
            return Arbitraries.integers()
                .between(0, 7)
                .map(x -> Transformer.mutate("suspend(" + x + ",0)", m -> m.guard.suspendChunk(x.intValue(), 0)));
        }
    }

    private static final class StagedReleaseAction implements Action.Independent<GuardModel> {

        @Override
        public Arbitrary<Transformer<GuardModel>> transformer() {
            return Arbitraries.just(Transformer.mutate("stagedRelease", m -> {
                m.guard.beginStagedRelease(2);
                m.guard.tickStagedRelease();
            }));
        }
    }

    private static final class ReleaseAllAction implements Action.Independent<GuardModel> {

        @Override
        public Arbitrary<Transformer<GuardModel>> transformer() {
            return Arbitraries.just(Transformer.mutate("releaseAll", m -> {
                m.guard.releaseAll();
                m.expectedHolds.clear();
            }));
        }
    }

    private static final class RemoteUnloadAction implements Action.Independent<GuardModel> {

        @Override
        public Arbitrary<Transformer<GuardModel>> transformer() {
            return Arbitraries.just(Transformer.mutate("remoteUnload", m -> m.guard.onWorldUnload(true, true)));
        }
    }

    private static final class ShutdownUnloadAction implements Action.Independent<GuardModel> {

        @Override
        public Arbitrary<Transformer<GuardModel>> transformer() {
            return Arbitraries.just(Transformer.mutate("shutdownUnload", m -> {
                m.bridge.serverShuttingDown = true;
                m.shutdownTriggered = true;
                m.guard.onWorldUnload(false, false);
                m.expectedHolds.clear();
            }));
        }
    }

    static final class FakeTicket {

        final int id;
        final Set<ChunkCoordIntPair> chunks = new LinkedHashSet<ChunkCoordIntPair>();

        FakeTicket(int id) {
            this.id = id;
        }
    }

    static final class FakeChunkBridge implements ChunkTicketGuard.ChunkBridge<String, FakeTicket> {

        private final AtomicInteger seq = new AtomicInteger(0);
        final int depthPerTicket;
        final Set<FakeTicket> liveTickets = new LinkedHashSet<FakeTicket>();
        boolean serverShuttingDown;
        boolean throwOnReleaseTicket;
        int releaseTicketCalls;
        int releaseTicketCallsAfterShutdown;
        int unforceCallsAfterShutdown;

        FakeChunkBridge(int depthPerTicket) {
            this.depthPerTicket = depthPerTicket;
        }

        int totalForcedChunks() {
            int sum = 0;
            for (FakeTicket t : liveTickets) {
                sum += t.chunks.size();
            }
            return sum;
        }

        @Override
        public FakeTicket requestTicket(String world) {
            FakeTicket t = new FakeTicket(seq.incrementAndGet());
            liveTickets.add(t);
            return t;
        }

        @Override
        public void releaseTicket(FakeTicket ticket) {
            releaseTicketCalls++;
            if (serverShuttingDown) {
                releaseTicketCallsAfterShutdown++;
            }
            liveTickets.remove(ticket);
            ticket.chunks.clear();
            if (throwOnReleaseTicket) {
                throw new IllegalStateException("simulated releaseTicket failure");
            }
        }

        @Override
        public int maxChunkDepth(FakeTicket ticket) {
            return depthPerTicket;
        }

        @Override
        public void forceChunk(FakeTicket ticket, ChunkCoordIntPair chunk) {
            ticket.chunks.add(chunk);
        }

        @Override
        public void unforceChunk(FakeTicket ticket, ChunkCoordIntPair chunk) {
            if (serverShuttingDown) {
                unforceCallsAfterShutdown++;
            }
            ticket.chunks.remove(chunk);
        }
    }

    private static final class StubChunk extends Chunk {

        private final boolean emptyFlag;

        StubChunk(World world, int x, int z, boolean emptyFlag, boolean loadedFlag) {
            super(world, x, z);
            this.emptyFlag = emptyFlag;
            this.isChunkLoaded = loadedFlag;
        }

        @Override
        public boolean isEmpty() {
            return emptyFlag;
        }
    }
}
