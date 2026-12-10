// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.runtime;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.EmptyChunk;
import net.minecraftforge.common.ForgeChunkManager;

/**
 * Composable server-safe chunk ticket lifecycle guard for testlab dimensions.
 * <p>
 * Supports permanent anchors, reference-counted holds (e.g. during OPIS profiling), automatic multi-ticket expansion
 * with unified {@code depth <= 0} rejection, atomic rollback on failure, 6-point {@link EmptyChunk} verification,
 * shutdown-safe unload handling (preventing double-release crashes), optional staged release, and idempotent
 * {@link #releaseAll()}.
 */
public final class ChunkTicketGuard<W, T> {

    private final ChunkBridge<W, T> bridge;
    private final int maxTickets;
    private final String ownerTag;

    private final List<TicketSlot<T>> slots = new ArrayList<TicketSlot<T>>();
    private final Map<ChunkCoordIntPair, TicketSlot<T>> chunkOwners = new LinkedHashMap<ChunkCoordIntPair, TicketSlot<T>>();
    private final Set<ChunkCoordIntPair> normalForced = new LinkedHashSet<ChunkCoordIntPair>();
    private final Map<String, Integer> holds = new LinkedHashMap<String, Integer>();
    private final Deque<ChunkCoordIntPair> stagedQueue = new ArrayDeque<ChunkCoordIntPair>();

    private ChunkCoordIntPair anchorChunk;
    private ChunkCoordIntPair holdChunk;
    private int totalHoldCount;
    private int stagedChunksPerTick;
    private boolean serverShuttingDown;

    public ChunkTicketGuard(ChunkBridge<W, T> bridge) {
        this(bridge, Integer.MAX_VALUE, "miaotest");
    }

    public ChunkTicketGuard(ChunkBridge<W, T> bridge, int maxTickets) {
        this(bridge, maxTickets, "miaotest");
    }

    public ChunkTicketGuard(ChunkBridge<W, T> bridge, int maxTickets, String ownerTag) {
        this.bridge = Objects.requireNonNull(bridge, "bridge");
        if (maxTickets < 1) {
            throw new IllegalArgumentException("maxTickets must be >= 1: " + maxTickets);
        }
        this.maxTickets = maxTickets;
        this.ownerTag = ownerTag == null ? "miaotest" : ownerTag;
    }

    /** Creates a production Forge-backed {@link ChunkTicketGuard} for the given mod instance and owner tag. */
    public static ChunkTicketGuard<WorldServer, ForgeChunkManager.Ticket> forForge(final Object mod,
        final String ownerTag) {
        Objects.requireNonNull(mod, "mod");
        final String safeTag = ownerTag == null ? "miaotest" : ownerTag;
        return new ChunkTicketGuard<WorldServer, ForgeChunkManager.Ticket>(
            new ChunkBridge<WorldServer, ForgeChunkManager.Ticket>() {

                @Override
                public ForgeChunkManager.Ticket requestTicket(WorldServer world) {
                    if (world == null) return null;
                    ForgeChunkManager.Ticket ticket = ForgeChunkManager
                        .requestTicket(mod, world, ForgeChunkManager.Type.NORMAL);
                    if (ticket != null && ticket.getModData() != null) {
                        ticket.getModData()
                            .setString("miaoOwner", safeTag);
                    }
                    return ticket;
                }

                @Override
                public void releaseTicket(ForgeChunkManager.Ticket ticket) {
                    if (ticket != null) {
                        ForgeChunkManager.releaseTicket(ticket);
                    }
                }

                @Override
                public int maxChunkDepth(ForgeChunkManager.Ticket ticket) {
                    return ticket == null ? 0 : ticket.getMaxChunkListDepth();
                }

                @Override
                public void forceChunk(ForgeChunkManager.Ticket ticket, ChunkCoordIntPair chunk) {
                    ForgeChunkManager.forceChunk(ticket, chunk);
                }

                @Override
                public void unforceChunk(ForgeChunkManager.Ticket ticket, ChunkCoordIntPair chunk) {
                    ForgeChunkManager.unforceChunk(ticket, chunk);
                }

                @Override
                public Chunk loadChunk(WorldServer world, int chunkX, int chunkZ) {
                    if (world == null || world.getChunkProvider() == null) return null;
                    return world.getChunkProvider()
                        .loadChunk(chunkX, chunkZ);
                }
            },
            Integer.MAX_VALUE,
            safeTag);
    }

    public String ownerTag() {
        return ownerTag;
    }

    public int maxTickets() {
        return maxTickets;
    }

    public synchronized int activeTicketCount() {
        return slots.size();
    }

    /** Returns the number of ticket slots currently backing at least one business chunk (anchor or normal forced). */
    public synchronized int activeBusinessTicketCount() {
        if (anchorChunk == null && normalForced.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (TicketSlot<T> slot : slots) {
            boolean hasBusiness = false;
            for (ChunkCoordIntPair pair : slot.chunks) {
                if (pair.equals(anchorChunk) || normalForced.contains(pair)) {
                    hasBusiness = true;
                    break;
                }
            }
            if (hasBusiness) {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns {@code true} if business chunk leases (anchor or normal forced chunks) are still pending cleanup.
     * External keep-alive holds (such as {@code "opis"}) are excluded so host runners can observe terminal
     * {@code PASS/FAIL} states and release holds cleanly without circular deadlock.
     */
    public synchronized boolean hasBusinessCleanupPending() {
        return hasAnchor() || activeBusinessTicketCount() > 0;
    }

    public synchronized int forcedChunkCount() {
        return chunkOwners.size();
    }

    public synchronized boolean hasAnchor() {
        return anchorChunk != null;
    }

    public synchronized ChunkCoordIntPair anchorChunk() {
        return anchorChunk;
    }

    public synchronized boolean hasActiveHolds() {
        return totalHoldCount > 0;
    }

    public synchronized boolean hasHold(String reason) {
        return holdCount(reason) > 0;
    }

    public synchronized int holdCount() {
        return totalHoldCount;
    }

    public synchronized int holdCount(String reason) {
        if (reason == null) return 0;
        Integer count = holds.get(reason);
        return count == null ? 0 : count.intValue();
    }

    public synchronized boolean isServerShuttingDown() {
        return serverShuttingDown;
    }

    public synchronized boolean isStagedReleaseActive() {
        return !stagedQueue.isEmpty();
    }

    public synchronized int stagedReleaseRemaining() {
        return stagedQueue.size();
    }

    public synchronized boolean isChunkForced(int chunkX, int chunkZ) {
        return chunkOwners.containsKey(new ChunkCoordIntPair(chunkX, chunkZ));
    }

    /** Forces a single chunk, expanding tickets automatically and rolling back atomically on failure. */
    public synchronized void forceChunk(W world, int chunkX, int chunkZ) {
        forceChunks(world, Collections.singletonList(new ChunkCoordIntPair(chunkX, chunkZ)));
    }

    /**
     * Forces a batch of chunks with automatic multi-ticket expansion.
     * If any ticket allocation, {@code depth <= 0} check, capacity ceiling, or {@code bridge.forceChunk} fails,
     * all newly forced chunks and newly allocated tickets from this call are rolled back atomically.
     */
    public synchronized void forceChunks(W world, Collection<ChunkCoordIntPair> chunks) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(chunks, "chunks");
        if (serverShuttingDown) {
            throw new IllegalStateException("Cannot force chunks while server is shutting down (" + ownerTag + ")");
        }
        List<ChunkCoordIntPair> addedNormals = new ArrayList<ChunkCoordIntPair>();
        List<ChunkCoordIntPair> newlyForced = new ArrayList<ChunkCoordIntPair>();
        List<TicketSlot<T>> newlyAllocatedSlots = new ArrayList<TicketSlot<T>>();
        try {
            for (ChunkCoordIntPair pair : chunks) {
                if (pair == null) continue;
                stagedQueue.remove(pair);
                if (!chunkOwners.containsKey(pair)) {
                    ensureForcedInternal(world, pair, newlyForced, newlyAllocatedSlots);
                }
                if (normalForced.add(pair)) {
                    addedNormals.add(pair);
                }
            }
        } catch (RuntimeException failure) {
            normalForced.removeAll(addedNormals);
            rollbackForcedInternal(newlyForced, newlyAllocatedSlots);
            throw failure;
        }
    }

    /**
     * Ensures a permanent anchor chunk is forced for the dimension.
     * Idempotent when called repeatedly for the same coordinates.
     */
    public synchronized void ensureAnchor(W world, int chunkX, int chunkZ) {
        Objects.requireNonNull(world, "world");
        if (serverShuttingDown) {
            throw new IllegalStateException("Cannot anchor chunk while server is shutting down (" + ownerTag + ")");
        }
        ChunkCoordIntPair target = new ChunkCoordIntPair(chunkX, chunkZ);
        if (target.equals(anchorChunk) && chunkOwners.containsKey(target)) {
            return;
        }
        ChunkCoordIntPair previousAnchor = anchorChunk;
        List<ChunkCoordIntPair> newlyForced = new ArrayList<ChunkCoordIntPair>();
        List<TicketSlot<T>> newlyAllocatedSlots = new ArrayList<TicketSlot<T>>();
        try {
            if (!chunkOwners.containsKey(target)) {
                ensureForcedInternal(world, target, newlyForced, newlyAllocatedSlots);
            }
            anchorChunk = target;
            stagedQueue.remove(target);
        } catch (RuntimeException failure) {
            rollbackForcedInternal(newlyForced, newlyAllocatedSlots);
            throw failure;
        }
        if (previousAnchor != null && !previousAnchor.equals(target)) {
            unforceIfUnpinned(previousAnchor);
        }
    }

    /** Releases the permanent anchor chunk if no other role still pins it. Idempotent. */
    public synchronized void releaseAnchor() {
        if (anchorChunk == null) return;
        ChunkCoordIntPair prev = anchorChunk;
        anchorChunk = null;
        if (serverShuttingDown) return;
        unforceIfUnpinned(prev);
    }

    /** Acquires a reference-counted anti-unload hold pinned at chunk {@code (0, 0)} (or the current anchor). */
    public synchronized int acquireHold(W world, String reason) {
        int cx = anchorChunk != null ? anchorChunk.chunkXPos : 0;
        int cz = anchorChunk != null ? anchorChunk.chunkZPos : 0;
        return acquireHold(world, cx, cz, reason);
    }

    /**
     * Acquires a reference-counted anti-unload hold for {@code reason}.
     * Forces the hold chunk on {@code 0 -> 1} transition with atomic rollback on failure.
     *
     * @return updated total active hold count
     */
    public synchronized int acquireHold(W world, int chunkX, int chunkZ, String reason) {
        Objects.requireNonNull(world, "world");
        String safeReason = normalizeReason(reason);
        if (serverShuttingDown) {
            throw new IllegalStateException("Cannot acquire hold while server is shutting down (" + ownerTag + ")");
        }
        if (totalHoldCount == 0) {
            ChunkCoordIntPair target = new ChunkCoordIntPair(chunkX, chunkZ);
            List<ChunkCoordIntPair> newlyForced = new ArrayList<ChunkCoordIntPair>();
            List<TicketSlot<T>> newlyAllocatedSlots = new ArrayList<TicketSlot<T>>();
            try {
                if (!chunkOwners.containsKey(target)) {
                    ensureForcedInternal(world, target, newlyForced, newlyAllocatedSlots);
                }
                holdChunk = target;
                stagedQueue.remove(target);
            } catch (RuntimeException failure) {
                rollbackForcedInternal(newlyForced, newlyAllocatedSlots);
                throw failure;
            }
        }
        Integer prev = holds.get(safeReason);
        holds.put(safeReason, Integer.valueOf(prev == null ? 1 : prev.intValue() + 1));
        totalHoldCount++;
        return totalHoldCount;
    }

    /**
     * Releases one reference for {@code reason}. When total holds reach {@code 0}, releases the hold chunk
     * (unless still pinned by an explicit anchor or normal forced chunk).
     *
     * @return {@code true} if a matching hold existed and was decremented, {@code false} otherwise.
     */
    public synchronized boolean releaseHold(String reason) {
        String safeReason = normalizeReason(reason);
        Integer prev = holds.get(safeReason);
        if (prev == null || prev.intValue() <= 0) {
            return false;
        }
        int next = prev.intValue() - 1;
        if (next == 0) {
            holds.remove(safeReason);
        } else {
            holds.put(safeReason, Integer.valueOf(next));
        }
        totalHoldCount--;
        if (totalHoldCount == 0) {
            ChunkCoordIntPair prevHold = holdChunk;
            holdChunk = null;
            if (!serverShuttingDown && prevHold != null) {
                unforceIfUnpinned(prevHold);
            }
        }
        return true;
    }

    /**
     * Loads a chunk through {@link ChunkBridge#loadChunk(Object, int, int)} and runs the 6-point
     * {@link EmptyChunk} / loaded-chunk verification.
     */
    public Chunk loadAndVerifyChunk(W world, int chunkX, int chunkZ) {
        Objects.requireNonNull(world, "world");
        Chunk chunk = bridge.loadChunk(world, chunkX, chunkZ);
        return verifyLoadedChunk(chunk, chunkX, chunkZ);
    }

    /**
     * 6-point {@link EmptyChunk} and loaded-chunk verification:
     * <ol>
     * <li>non-null chunk</li>
     * <li>not an instance of {@link EmptyChunk}</li>
     * <li>{@code !chunk.isEmpty()}</li>
     * <li>{@code chunk.isChunkLoaded}</li>
     * <li>chunk coordinates match {@code (chunkX, chunkZ)}</li>
     * <li>{@code chunk.worldObj != null}</li>
     * </ol>
     */
    public static Chunk verifyLoadedChunk(Chunk chunk, int chunkX, int chunkZ) {
        if (chunk == null) {
            throw new IllegalStateException("Loaded chunk is null at (" + chunkX + "," + chunkZ + ")");
        }
        if (chunk instanceof EmptyChunk) {
            throw new IllegalStateException("Loaded chunk is EmptyChunk at (" + chunkX + "," + chunkZ + ")");
        }
        if (chunk.isEmpty()) {
            throw new IllegalStateException("Loaded chunk reports isEmpty() at (" + chunkX + "," + chunkZ + ")");
        }
        if (!chunk.isChunkLoaded) {
            throw new IllegalStateException("Loaded chunk is not marked loaded at (" + chunkX + "," + chunkZ + ")");
        }
        if (chunk.xPosition != chunkX || chunk.zPosition != chunkZ) {
            throw new IllegalStateException(
                "Loaded chunk coordinate mismatch: expected (" + chunkX
                    + ","
                    + chunkZ
                    + ") got ("
                    + chunk.xPosition
                    + ","
                    + chunk.zPosition
                    + ")");
        }
        if (chunk.worldObj == null) {
            throw new IllegalStateException("Loaded chunk has null worldObj at (" + chunkX + "," + chunkZ + ")");
        }
        return chunk;
    }

    /**
     * Unforces a single normal chunk (releasing its ticket if empty).
     * Does not unforce an active anchor or hold pin.
     */
    public synchronized boolean suspendChunk(int chunkX, int chunkZ) {
        ChunkCoordIntPair pair = new ChunkCoordIntPair(chunkX, chunkZ);
        boolean removed = normalForced.remove(pair);
        stagedQueue.remove(pair);
        if (!removed) return false;
        if (serverShuttingDown) return true;
        unforceIfUnpinned(pair);
        return true;
    }

    /**
     * Begins staged release of currently forced non-anchor, non-hold chunks at {@code chunksPerTick} per tick.
     *
     * @return number of chunks queued for staged release
     */
    public synchronized int beginStagedRelease(int chunksPerTick) {
        if (chunksPerTick < 1) {
            throw new IllegalArgumentException("chunksPerTick must be >= 1: " + chunksPerTick);
        }
        if (serverShuttingDown) {
            clearLocalState();
            return 0;
        }
        stagedChunksPerTick = chunksPerTick;
        stagedQueue.clear();
        for (ChunkCoordIntPair pair : normalForced) {
            if (!isPinnedByAnchorOrHold(pair)) {
                stagedQueue.addLast(pair);
            }
        }
        return stagedQueue.size();
    }

    /**
     * Advances staged release by one tick.
     *
     * @return {@code true} while more staged chunks remain, {@code false} once staged release completes.
     */
    public synchronized boolean tickStagedRelease() {
        if (stagedQueue.isEmpty()) return false;
        if (serverShuttingDown) {
            stagedQueue.clear();
            return false;
        }
        int budget = Math.max(1, stagedChunksPerTick);
        for (int i = 0; i < budget && !stagedQueue.isEmpty(); i++) {
            ChunkCoordIntPair pair = stagedQueue.pollFirst();
            normalForced.remove(pair);
            unforceIfUnpinned(pair);
        }
        return !stagedQueue.isEmpty();
    }

    /**
     * Handles {@code WorldEvent.Unload}:
     * <ul>
     * <li>Remote (client) unloads are ignored.</li>
     * <li>Server shutdown ({@code !serverRunning}) marks shutdown and clears local state WITHOUT calling
     * {@link ChunkBridge#releaseTicket(Object)} or {@link ChunkBridge#unforceChunk(Object, ChunkCoordIntPair)}
     * to prevent Forge double-release crashes.</li>
     * <li>Normal runtime unload ({@code serverRunning}) performs {@link #releaseAll()} and propagates any
     * bridge release exception without swallowing it.</li>
     * </ul>
     */
    public synchronized void onWorldUnload(boolean isRemote, boolean serverRunning) {
        if (isRemote) return;
        if (!serverRunning) {
            serverShuttingDown = true;
            clearLocalState();
            return;
        }
        releaseAll();
    }

    /**
     * Releases all active tickets and clears anchors, holds, and staged queues. Idempotent.
     * During server shutdown, clears local state without invoking bridge release calls.
     * Before shutdown, if any {@link ChunkBridge#releaseTicket(Object)} throws, still releases remaining tickets,
     * clears local state, and rethrows the first exception.
     */
    public synchronized void releaseAll() {
        if (serverShuttingDown) {
            clearLocalState();
            return;
        }
        if (slots.isEmpty() && chunkOwners.isEmpty()
            && normalForced.isEmpty()
            && anchorChunk == null
            && holdChunk == null
            && totalHoldCount == 0
            && stagedQueue.isEmpty()) {
            return;
        }
        List<TicketSlot<T>> snapshot = new ArrayList<TicketSlot<T>>(slots);
        RuntimeException firstFailure = null;
        try {
            for (TicketSlot<T> slot : snapshot) {
                try {
                    bridge.releaseTicket(slot.ticket);
                } catch (RuntimeException failure) {
                    if (firstFailure == null) {
                        firstFailure = failure;
                    } else {
                        firstFailure.addSuppressed(failure);
                    }
                }
            }
        } finally {
            clearLocalState();
        }
        if (firstFailure != null) {
            throw firstFailure;
        }
    }

    private void ensureForcedInternal(W world, ChunkCoordIntPair pair, List<ChunkCoordIntPair> newlyForced,
        List<TicketSlot<T>> newlyAllocatedSlots) {
        TicketSlot<T> slot = findAvailableSlot();
        if (slot == null) {
            if (slots.size() >= maxTickets) {
                throw new IllegalStateException(
                    "Chunk ticket ceiling reached (" + maxTickets + ") for " + ownerTag);
            }
            T ticket = bridge.requestTicket(world);
            if (ticket == null) {
                throw new IllegalStateException("Forge denied chunk ticket request for " + ownerTag);
            }
            int depth = bridge.maxChunkDepth(ticket);
            if (depth <= 0) {
                try {
                    bridge.releaseTicket(ticket);
                } catch (RuntimeException ignored) {
                    // Best-effort cleanup of unusable ticket
                }
                throw new IllegalStateException(
                    "Chunk ticket maxChunkDepth must be > 0 (got " + depth + ") for " + ownerTag);
            }
            slot = new TicketSlot<T>(ticket, depth);
            slots.add(slot);
            newlyAllocatedSlots.add(slot);
        }
        bridge.forceChunk(slot.ticket, pair);
        slot.chunks.add(pair);
        chunkOwners.put(pair, slot);
        newlyForced.add(pair);
    }

    private void rollbackForcedInternal(List<ChunkCoordIntPair> newlyForced,
        List<TicketSlot<T>> newlyAllocatedSlots) {
        for (int i = newlyForced.size() - 1; i >= 0; i--) {
            ChunkCoordIntPair pair = newlyForced.get(i);
            TicketSlot<T> slot = chunkOwners.remove(pair);
            if (slot != null) {
                slot.chunks.remove(pair);
                if (!serverShuttingDown) {
                    try {
                        bridge.unforceChunk(slot.ticket, pair);
                    } catch (RuntimeException ignored) {
                        // Best-effort rollback
                    }
                }
            }
        }
        for (int i = newlyAllocatedSlots.size() - 1; i >= 0; i--) {
            TicketSlot<T> slot = newlyAllocatedSlots.get(i);
            if (slot.chunks.isEmpty()) {
                slots.remove(slot);
                if (!serverShuttingDown) {
                    try {
                        bridge.releaseTicket(slot.ticket);
                    } catch (RuntimeException ignored) {
                        // Best-effort rollback
                    }
                }
            }
        }
    }

    private TicketSlot<T> findAvailableSlot() {
        for (TicketSlot<T> slot : slots) {
            if (slot.capacity > 0 && slot.chunks.size() < slot.capacity) {
                return slot;
            }
        }
        return null;
    }

    private boolean isPinnedByAnchorOrHold(ChunkCoordIntPair pair) {
        return pair.equals(anchorChunk) || (totalHoldCount > 0 && pair.equals(holdChunk));
    }

    private boolean isPinned(ChunkCoordIntPair pair) {
        return normalForced.contains(pair) || isPinnedByAnchorOrHold(pair);
    }

    private void unforceIfUnpinned(ChunkCoordIntPair pair) {
        if (isPinned(pair)) return;
        TicketSlot<T> slot = chunkOwners.remove(pair);
        if (slot == null) return;
        slot.chunks.remove(pair);
        RuntimeException failure = null;
        try {
            bridge.unforceChunk(slot.ticket, pair);
        } catch (RuntimeException ex) {
            failure = ex;
        }
        if (slot.chunks.isEmpty()) {
            slots.remove(slot);
            try {
                bridge.releaseTicket(slot.ticket);
            } catch (RuntimeException ex) {
                if (failure == null) failure = ex;
                else failure.addSuppressed(ex);
            }
        }
        if (failure != null) {
            throw failure;
        }
    }

    private void clearLocalState() {
        slots.clear();
        chunkOwners.clear();
        normalForced.clear();
        holds.clear();
        stagedQueue.clear();
        anchorChunk = null;
        holdChunk = null;
        totalHoldCount = 0;
        stagedChunksPerTick = 0;
    }

    private static String normalizeReason(String reason) {
        if (reason == null || reason.trim()
            .isEmpty()) {
            return "default";
        }
        return reason.trim();
    }

    private static final class TicketSlot<T> {

        final T ticket;
        final int capacity;
        final Set<ChunkCoordIntPair> chunks = new LinkedHashSet<ChunkCoordIntPair>();

        TicketSlot(T ticket, int capacity) {
            this.ticket = ticket;
            this.capacity = capacity;
        }
    }

    /** Injectable seam over Forge {@link ForgeChunkManager} for deterministic pure-JVM testing. */
    public interface ChunkBridge<W, T> {

        T requestTicket(W world);

        void releaseTicket(T ticket);

        int maxChunkDepth(T ticket);

        void forceChunk(T ticket, ChunkCoordIntPair chunk);

        void unforceChunk(T ticket, ChunkCoordIntPair chunk);

        default Chunk loadChunk(W world, int chunkX, int chunkZ) {
            return null;
        }
    }
}
