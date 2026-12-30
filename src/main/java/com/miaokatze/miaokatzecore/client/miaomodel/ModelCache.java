// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaomodel;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Render-thread LRU of shared resources. Register immutable keys including material/layout variants.
 * Each successful loader or put transfers one uniquely owned resource. Borrowed IDs need a no-op
 * release. Loaders clean up partial allocations on failure. Callbacks must not mutate this cache.
 * A raw borrow lasts only until the next mutation. Never store player, world or pose state here.
 */
public final class ModelCache<K, V> {

    @FunctionalInterface
    public interface Loader<K, V, E extends Exception> {

        V load(K key) throws E;
    }

    private final Map<K, Entry<V>> entries = new LinkedHashMap<>(16, 0.75f, true);
    private final Map<K, Ticket<K>> pending = new HashMap<>();
    private final Set<Entry<V>> retired = new HashSet<>();
    private final int capacity;
    private final Consumer<V> release;
    private final Predicate<V> pinned;
    private long generation;

    public ModelCache(int capacity, Consumer<V> release) {
        this(capacity, release, value -> false);
    }

    /**
     * Prefer keeping pinned values, without reserving unused slots. If all existing values are
     * pinned, evict the oldest one. The new borrow always survives the insertion. The predicate
     * runs only on overflow and must be side-effect free.
     */
    public ModelCache(int capacity, Consumer<V> release, Predicate<V> pinned) {
        this.pinned = Objects.requireNonNull(pinned);
        if (capacity < 1) throw new IllegalArgumentException("capacity");
        this.capacity = capacity;
        this.release = Objects.requireNonNull(release);
    }

    public int size() {
        return entries.size();
    }

    public long generation() {
        return generation;
    }

    /** Returns the last good resource, even after soft invalidation. */
    public V get(K key) {
        Entry<V> entry = entries.get(Objects.requireNonNull(key));
        return entry == null ? null : entry.value;
    }

    /**
     * Prepare on demand. A failed refresh reports its error once and keeps the old resource
     * until the next generation. A failed cold load leaves no entry.
     */
    public <E extends Exception> V getOrLoad(K key, Loader<K, V, E> loader) throws E {
        Entry<V> entry = entries.get(Objects.requireNonNull(key));
        if (entry != null) {
            if (entry.attempt == generation) return entry.value;
            entry.attempt = generation;
        }
        V value = loader.load(key);
        put(key, value);
        return value;
    }

    /** Pin a resident resource through eviction or replacement. Supply a fresh pose for each caller. */
    public <P> ModelInstance<V, P> instance(K key, Supplier<P> pose) {
        Entry<V> entry = entries.get(Objects.requireNonNull(key));
        if (entry == null) throw new IllegalStateException("Load before creating an instance");
        return new ModelInstance<>(
            entry,
            pose.get(),
            () -> { if (entry.references == 0 && retired.remove(entry)) dispose(entry); });
    }

    private void retire(Entry<V> entry) {
        if (entry.references == 0) dispose(entry);
        else retired.add(entry);
    }

    private void dispose(Entry<V> entry) {
        V value = entry.value;
        entry.value = null;
        release.accept(value);
    }

    /**
     * Reserve a single in-flight preparation per key. Null signals a duplicate or full queue.
     * Send only immutable input to a worker. Use the host executor to return to the issuing thread.
     * Cancel on failure. A replacement, invalidation or reload supersedes the reservation.
     */
    public Ticket<K> ticket(K key) {
        Objects.requireNonNull(key);
        if (pending.size() >= capacity || pending.containsKey(key)) return null;
        Ticket<K> ticket = new Ticket<>(key, generation);
        pending.put(key, ticket);
        return ticket;
    }

    /** Check before uploading. Stale CPU snapshots must still be closed by the caller. */
    public boolean current(Ticket<K> ticket) {
        if (ticket.owner != Thread.currentThread()) throw new IllegalStateException("Wrong model submission thread");
        return pending.get(ticket.key) == ticket;
    }

    public void cancel(Ticket<K> ticket) {
        if (current(ticket)) pending.remove(ticket.key);
    }

    /** Transfer a fresh, uniquely owned upload. Late completion immediately releases its own allocation. */
    public boolean publish(Ticket<K> ticket, V value) {
        Objects.requireNonNull(value);
        if (!current(ticket)) {
            release.accept(value);
            return false;
        }
        put(ticket.key, value);
        return true;
    }

    public static final class Ticket<K> {

        public final K key;
        public final long generation;
        private final Thread owner = Thread.currentThread();

        private Ticket(K key, long generation) {
            this.key = key;
            this.generation = generation;
        }
    }

    public void put(K key, V value) {
        pending.remove(key);
        Objects.requireNonNull(value);
        Entry<V> previous = entries.get(Objects.requireNonNull(key));
        if (previous != null && previous.value == value) {
            previous.attempt = generation;
            return;
        }
        K victim = previous == null && entries.size() == capacity ? victim() : null;
        entries.put(key, new Entry<>(value, generation));
        if (previous != null) retire(previous);
        if (victim != null) invalidate(victim);
    }

    private K victim() {
        K oldest = null;
        for (Map.Entry<K, Entry<V>> entry : entries.entrySet()) {
            if (oldest == null) oldest = entry.getKey();
            if (!pinned.test(entry.getValue().value)) return entry.getKey();
        }
        return oldest;
    }

    public boolean invalidate(K key) {
        pending.remove(key);
        Entry<V> entry = entries.remove(Objects.requireNonNull(key));
        if (entry == null) return false;
        retire(entry);
        return true;
    }

    /** Soft reload only while the old context and all dependencies remain valid. */
    public void invalidateAll() {
        generation++;
        pending.clear();
    }

    /** Drop context-specific members while retaining CPU fallback data. Retire must be idempotent. */
    public void invalidateAll(Consumer<V> retire) {
        generation++;
        pending.clear();
        Objects.requireNonNull(retire);
        visit(entry -> retire.accept(entry.value));
    }

    /** Hard reload before disposing the context. Drain every entry even when a release fails. */
    public void clear() {
        generation++;
        pending.clear();
        try {
            visit(this::dispose);
        } finally {
            entries.clear();
            retired.clear();
        }
    }

    private void visit(Consumer<Entry<V>> action) {
        RuntimeException failure = null;
        Set<Entry<V>> all = new HashSet<>(retired);
        all.addAll(entries.values());
        for (Entry<V> entry : all) {
            try {
                action.accept(entry);
            } catch (RuntimeException e) {
                if (failure == null) failure = e;
                else if (failure != e) failure.addSuppressed(e);
            }
        }
        if (failure != null) throw failure;
    }

    static final class Entry<V> {

        V value;
        int references;
        long attempt;

        Entry(V value, long attempt) {
            this.value = value;
            this.attempt = attempt;
        }
    }
}
