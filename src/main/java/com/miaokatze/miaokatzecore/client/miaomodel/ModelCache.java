// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.miaomodel;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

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
    private final int capacity;
    private final Consumer<V> release;
    private long generation;

    public ModelCache(int capacity, Consumer<V> release) {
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

    public void put(K key, V value) {
        Objects.requireNonNull(value);
        Entry<V> previous = entries.get(Objects.requireNonNull(key));
        if (previous != null && previous.value == value) {
            previous.attempt = generation;
            return;
        }
        entries.put(key, new Entry<>(value, generation));
        if (previous != null) release.accept(previous.value);
        if (entries.size() > capacity) invalidate(entries.keySet().iterator().next());
    }

    public boolean invalidate(K key) {
        Entry<V> entry = entries.remove(Objects.requireNonNull(key));
        if (entry == null) return false;
        release.accept(entry.value);
        return true;
    }

    /** Soft reload only while the old context and all dependencies remain valid. */
    public void invalidateAll() {
        generation++;
    }

    /** Drop context-specific members while retaining CPU fallback data. Retire must be idempotent. */
    public void invalidateAll(Consumer<V> retire) {
        generation++;
        visit(Objects.requireNonNull(retire));
    }

    /** Hard reload before disposing the context. Drain every entry even when a release fails. */
    public void clear() {
        generation++;
        try {
            visit(release);
        } finally {
            entries.clear();
        }
    }

    private void visit(Consumer<V> action) {
        RuntimeException failure = null;
        for (Entry<V> entry : entries.values()) {
            try {
                action.accept(entry.value);
            } catch (RuntimeException e) {
                if (failure == null) failure = e;
                else if (failure != e) failure.addSuppressed(e);
            }
        }
        if (failure != null) throw failure;
    }

    private static final class Entry<V> {

        final V value;
        long attempt;

        Entry(V value, long attempt) {
            this.value = value;
            this.attempt = attempt;
        }
    }
}
