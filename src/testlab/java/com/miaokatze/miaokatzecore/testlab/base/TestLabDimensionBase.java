// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.base;

import java.util.Objects;

import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

/**
 * Standardized testlab dimension registration, conflict guard, and exact-world ownership helper.
 * Never remaps an occupied dimension ID or adopts foreign saved data.
 */
public class TestLabDimensionBase {

    private final int dimensionId;
    private final Class<? extends WorldProvider> providerClass;
    private final boolean keepLoaded;
    private final String label;
    private final DimensionBridge bridge;

    private volatile boolean registered;
    private volatile String problem = "disabled";

    public TestLabDimensionBase(int dimensionId, Class<? extends WorldProvider> providerClass, String label) {
        this(dimensionId, providerClass, false, label, FORGE_BRIDGE);
    }

    public TestLabDimensionBase(int dimensionId, Class<? extends WorldProvider> providerClass, boolean keepLoaded,
        String label) {
        this(dimensionId, providerClass, keepLoaded, label, FORGE_BRIDGE);
    }

    public TestLabDimensionBase(int dimensionId, Class<? extends WorldProvider> providerClass, boolean keepLoaded,
        String label, DimensionBridge bridge) {
        this.dimensionId = dimensionId;
        this.providerClass = Objects.requireNonNull(providerClass, "providerClass");
        this.keepLoaded = keepLoaded;
        this.label = Objects.requireNonNull(label, "label");
        this.bridge = Objects.requireNonNull(bridge, "bridge");
    }

    /**
     * Safely registers the dimension provider type and dimension ID.
     * Idempotent once registered; refuses to overwrite occupied IDs.
     *
     * @return {@code true} when registered and conflict-free, {@code false} when disabled or occupied.
     */
    public synchronized boolean register(boolean enabled) {
        if (!enabled) {
            if (!registered) problem = "disabled";
            return false;
        }
        if (registered && problem == null) return true;
        if (bridge.isDimensionRegistered(dimensionId)
            || !bridge.registerProviderType(dimensionId, providerClass, keepLoaded)) {
            problem = "dimension/provider ID " + dimensionId
                + " is occupied for "
                + label
                + "; change config and restart (no existing world was modified)";
            return false;
        }
        bridge.registerDimension(dimensionId, dimensionId);
        registered = true;
        problem = null;
        return true;
    }

    public int dimensionId() {
        return dimensionId;
    }

    public Class<? extends WorldProvider> providerClass() {
        return providerClass;
    }

    public boolean keepLoaded() {
        return keepLoaded;
    }

    public String label() {
        return label;
    }

    public boolean isRegistered() {
        return registered && problem == null;
    }

    /** Returns {@code null} when ready, or a human-readable reason when disabled or conflicted. */
    public String problem() {
        return problem;
    }

    /** Checks provider class and dimension ID match for an active registered laboratory dimension. */
    public boolean isLab(World world) {
        return isRegistered() && world != null
            && world.provider != null
            && providerClass.isInstance(world.provider)
            && world.provider.dimensionId == dimensionId;
    }

    /**
     * Exact-world ownership check aligned with {@code LabModule.ownsWorld(World)}:
     * verifies both provider identity and exact registered {@link WorldServer} instance equality.
     */
    public boolean ownsWorld(World world) {
        return isLab(world) && bridge.getWorld(dimensionId) == world;
    }

    /** Loads (if needed) and returns the registered {@link WorldServer} for this testlab dimension. */
    public WorldServer world() {
        String currentProblem = problem;
        if (currentProblem != null) throw new IllegalStateException(currentProblem);
        if (bridge.getWorld(dimensionId) == null) {
            bridge.initDimension(dimensionId);
        }
        WorldServer loaded = bridge.getWorld(dimensionId);
        if (!isLab(loaded)) {
            throw new IllegalStateException(label + " laboratory world is unavailable for dimension " + dimensionId);
        }
        return loaded;
    }

    /** Seam over Forge {@link DimensionManager} to enable deterministic headless unit tests. */
    public interface DimensionBridge {

        boolean isDimensionRegistered(int dimensionId);

        boolean registerProviderType(int providerId, Class<? extends WorldProvider> providerClass, boolean keepLoaded);

        void registerDimension(int dimensionId, int providerId);

        WorldServer getWorld(int dimensionId);

        void initDimension(int dimensionId);
    }

    public static final DimensionBridge FORGE_BRIDGE = new DimensionBridge() {

        @Override
        public boolean isDimensionRegistered(int dimensionId) {
            return DimensionManager.isDimensionRegistered(dimensionId);
        }

        @Override
        public boolean registerProviderType(int providerId, Class<? extends WorldProvider> providerClass,
            boolean keepLoaded) {
            return DimensionManager.registerProviderType(providerId, providerClass, keepLoaded);
        }

        @Override
        public void registerDimension(int dimensionId, int providerId) {
            DimensionManager.registerDimension(dimensionId, providerId);
        }

        @Override
        public WorldServer getWorld(int dimensionId) {
            return DimensionManager.getWorld(dimensionId);
        }

        @Override
        public void initDimension(int dimensionId) {
            DimensionManager.initDimension(dimensionId);
        }
    };
}
