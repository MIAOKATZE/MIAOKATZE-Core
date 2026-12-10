// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.base;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.util.ChunkCoordinates;

/**
 * Immutable dimension metadata snapshot for {@link com.miaokatze.miaokatzecore.api.testlab.LabModule#dimensionInfo()}
 * handshake, {@code /miaotest} receipts, and OPIS dimension bucketing.
 */
public final class DimensionSnapshot {

    private final int dimensionId;
    private final int providerId;
    private final String saveFolder;
    private final boolean registered;
    private final boolean loaded;
    private final String accessPolicy;
    private final boolean allowsRealPlayer;
    private final Map<String, Integer> spawnPos;
    private final int activeTickets;
    private final boolean cleanupPending;
    private final String enterCommand;

    private DimensionSnapshot(Builder builder) {
        this.dimensionId = builder.dimensionId;
        this.providerId = builder.providerIdSet ? builder.providerId : builder.dimensionId;
        this.saveFolder = builder.saveFolder;
        this.registered = builder.registered;
        this.loaded = builder.loaded;
        this.accessPolicy = builder.accessPolicy == null ? PlayerAccessPolicy.DENY_ALL_REAL.name()
            : builder.accessPolicy;
        this.allowsRealPlayer = builder.allowsRealPlayer;
        if (builder.spawnPos != null) {
            Map<String, Integer> copy = new LinkedHashMap<String, Integer>();
            copy.put("x", builder.spawnPos.get("x"));
            copy.put("y", builder.spawnPos.get("y"));
            copy.put("z", builder.spawnPos.get("z"));
            this.spawnPos = Collections.unmodifiableMap(copy);
        } else {
            this.spawnPos = null;
        }
        this.activeTickets = Math.max(0, builder.activeTickets);
        this.cleanupPending = builder.cleanupPending;
        this.enterCommand = builder.enterCommand;
    }

    public static Builder builder() {
        return new Builder();
    }

    public int dimensionId() {
        return dimensionId;
    }

    public int providerId() {
        return providerId;
    }

    public String saveFolder() {
        return saveFolder;
    }

    public boolean registered() {
        return registered;
    }

    public boolean loaded() {
        return loaded;
    }

    public String accessPolicy() {
        return accessPolicy;
    }

    public boolean allowsRealPlayer() {
        return allowsRealPlayer;
    }

    public Map<String, Integer> spawnPos() {
        return spawnPos;
    }

    public int activeTickets() {
        return activeTickets;
    }

    public boolean cleanupPending() {
        return cleanupPending;
    }

    public String enterCommand() {
        return enterCommand;
    }

    /** Returns an immutable machine-readable map suitable for {@code LabModule.dimensionInfo()}. */
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("dimensionId", Integer.valueOf(dimensionId));
        map.put("providerId", Integer.valueOf(providerId));
        map.put("saveFolder", saveFolder);
        map.put("registered", Boolean.valueOf(registered));
        map.put("loaded", Boolean.valueOf(loaded));
        map.put("accessPolicy", accessPolicy);
        map.put("allowsRealPlayer", Boolean.valueOf(allowsRealPlayer));
        map.put("spawnPos", spawnPos);
        map.put("activeTickets", Integer.valueOf(activeTickets));
        map.put("cleanupPending", Boolean.valueOf(cleanupPending));
        map.put("enterCommand", enterCommand);
        return Collections.unmodifiableMap(map);
    }

    public static final class Builder {

        private int dimensionId;
        private int providerId;
        private boolean providerIdSet;
        private String saveFolder;
        private boolean registered;
        private boolean loaded;
        private String accessPolicy = PlayerAccessPolicy.DENY_ALL_REAL.name();
        private boolean allowsRealPlayer;
        private Map<String, Integer> spawnPos;
        private int activeTickets;
        private boolean cleanupPending;
        private String enterCommand;

        private Builder() {}

        public Builder dimensionId(int dimensionId) {
            this.dimensionId = dimensionId;
            return this;
        }

        public Builder providerId(int providerId) {
            this.providerId = providerId;
            this.providerIdSet = true;
            return this;
        }

        public Builder saveFolder(String saveFolder) {
            this.saveFolder = saveFolder;
            return this;
        }

        public Builder registered(boolean registered) {
            this.registered = registered;
            return this;
        }

        public Builder loaded(boolean loaded) {
            this.loaded = loaded;
            return this;
        }

        public Builder accessPolicy(PlayerAccessPolicy policy) {
            PlayerAccessPolicy resolved = policy == null ? PlayerAccessPolicy.DENY_ALL_REAL : policy;
            this.accessPolicy = resolved.name();
            this.allowsRealPlayer = resolved.allowsRealPlayer();
            return this;
        }

        public Builder accessPolicy(String accessPolicy) {
            this.accessPolicy = accessPolicy;
            return this;
        }

        public Builder allowsRealPlayer(boolean allowsRealPlayer) {
            this.allowsRealPlayer = allowsRealPlayer;
            return this;
        }

        public Builder spawnPos(int x, int y, int z) {
            Map<String, Integer> pos = new LinkedHashMap<String, Integer>();
            pos.put("x", Integer.valueOf(x));
            pos.put("y", Integer.valueOf(y));
            pos.put("z", Integer.valueOf(z));
            this.spawnPos = pos;
            return this;
        }

        public Builder spawnPos(ChunkCoordinates coords) {
            if (coords == null) {
                this.spawnPos = null;
                return this;
            }
            return spawnPos(coords.posX, coords.posY, coords.posZ);
        }

        public Builder activeTickets(int activeTickets) {
            this.activeTickets = activeTickets;
            return this;
        }

        public Builder cleanupPending(boolean cleanupPending) {
            this.cleanupPending = cleanupPending;
            return this;
        }

        public Builder enterCommand(String enterCommand) {
            this.enterCommand = enterCommand;
            return this;
        }

        public DimensionSnapshot build() {
            return new DimensionSnapshot(this);
        }
    }
}
