// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Ordered, instance-local snapshot. Keys and descriptors belong to the provider and must remain stable.
 * Direct fitting, fitting on a specific rail, and searching across all rails are distinct operations.
 */
public final class FirearmCatalog<K, G, A, P> {

    private final Map<K, G> guns;
    private final Map<K, A> ammo;
    private final Map<K, P> parts;
    private final Map<K, Map<String, Set<K>>> mounts = new LinkedHashMap<>();
    private final Map<K, Set<K>> reachable = new LinkedHashMap<>();
    private final Map<K, List<K>> choices = new LinkedHashMap<>();

    private FirearmCatalog(Builder<K, G, A, P> builder) {
        guns = builder.guns;
        ammo = builder.ammo;
        parts = builder.parts;
        builder.mounts.forEach((gun, routes) -> {
            Map<String, Set<K>> copy = new LinkedHashMap<>();
            Set<K> all = new LinkedHashSet<>();
            routes.forEach((rail, allowed) -> {
                copy.put(rail, new LinkedHashSet<>(allowed));
                all.addAll(allowed);
            });
            mounts.put(gun, copy);
            reachable.put(gun, all);
        });
        builder.choices
            .forEach((base, values) -> choices.put(base, Collections.unmodifiableList(new ArrayList<>(values))));
    }

    public static <K, G, A, P> Builder<K, G, A, P> builder(Map<K, G> guns, Map<K, A> ammo, Map<K, P> parts) {
        return new Builder<>(guns, ammo, parts);
    }

    public Map<K, G> guns() {
        return guns;
    }

    public Map<K, A> ammo() {
        return ammo;
    }

    public Map<K, P> parts() {
        return parts;
    }

    public boolean direct(K gun, K part) {
        return allows(gun, part, "");
    }

    /** Null and empty rail IDs select a direct fitting. Unknown named rails fail closed. */
    public boolean allows(K gun, K part, String rail) {
        Map<String, Set<K>> routes = mounts.get(gun);
        return routes != null && routes.getOrDefault(rail == null ? "" : rail, Collections.emptySet())
            .contains(part);
    }

    /** Search only. An installation must check allows against the actually fitted rail. */
    public boolean canMount(K gun, K part) {
        return reachable.getOrDefault(gun, Collections.emptySet())
            .contains(part);
    }

    /** The base round precedes registered variants. Empty means the gun has no alternative ammunition. */
    public List<K> rounds(K base) {
        return choices.getOrDefault(base, Collections.emptyList());
    }

    public static final class Builder<K, G, A, P> {

        private final Map<K, G> guns;
        private final Map<K, A> ammo;
        private final Map<K, P> parts;
        private final Map<K, Map<String, Set<K>>> mounts = new LinkedHashMap<>();
        private final Map<K, Set<K>> choices = new LinkedHashMap<>();

        private Builder(Map<K, G> guns, Map<K, A> ammo, Map<K, P> parts) {
            this.guns = snapshot(guns);
            this.ammo = snapshot(ammo);
            this.parts = snapshot(parts);
        }

        public Builder<K, G, A, P> direct(K gun, K part) {
            return route(gun, "", part);
        }

        public Builder<K, G, A, P> rail(K gun, String rail, K part) {
            if (rail == null || rail.isEmpty()) throw new IllegalArgumentException("Missing rail");
            return route(gun, rail, part);
        }

        private Builder<K, G, A, P> route(K gun, String rail, K part) {
            require(guns, gun);
            require(parts, part);
            mounts.computeIfAbsent(gun, k -> new LinkedHashMap<>())
                .computeIfAbsent(rail, k -> new LinkedHashSet<>())
                .add(part);
            return this;
        }

        public Builder<K, G, A, P> variant(K base, K variant) {
            require(ammo, base);
            require(ammo, variant);
            if (base.equals(variant)) throw new IllegalArgumentException("Self variant: " + base);
            Set<K> rounds = choices.computeIfAbsent(base, k -> new LinkedHashSet<>());
            rounds.add(base);
            rounds.add(variant);
            return this;
        }

        public FirearmCatalog<K, G, A, P> build() {
            return new FirearmCatalog<>(this);
        }

        private static <K, V> Map<K, V> snapshot(Map<K, V> source) {
            Map<K, V> copy = new LinkedHashMap<>();
            source.forEach((key, value) -> copy.put(Objects.requireNonNull(key), Objects.requireNonNull(value)));
            return Collections.unmodifiableMap(copy);
        }

        private static <K> void require(Map<K, ?> index, K key) {
            if (!index.containsKey(key)) throw new IllegalArgumentException("Unknown catalog entry: " + key);
        }
    }
}
