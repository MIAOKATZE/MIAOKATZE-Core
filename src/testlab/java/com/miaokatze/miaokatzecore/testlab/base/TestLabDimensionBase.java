// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.base;

import java.util.Objects;

import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

/**
 * Standardized testlab dimension registration, conflict guard, two-phase lifecycle, and exact-world ownership helper.
 * Never remaps an occupied dimension ID or adopts foreign saved data.
 */
public class TestLabDimensionBase {

    private final int dimensionId;
    private final int providerId;
    private final Class<? extends WorldProvider> providerClass;
    private final boolean keepLoaded;
    private final String label;
    private final DimensionBridge bridge;

    private volatile boolean providerRegistered;
    private volatile boolean registered;
    private volatile String problem = "disabled";

    public TestLabDimensionBase(int dimensionId, Class<? extends WorldProvider> providerClass, String label) {
        this(dimensionId, dimensionId, providerClass, false, label, FORGE_BRIDGE);
    }

    public TestLabDimensionBase(int dimensionId, Class<? extends WorldProvider> providerClass, boolean keepLoaded,
        String label) {
        this(dimensionId, dimensionId, providerClass, keepLoaded, label, FORGE_BRIDGE);
    }

    public TestLabDimensionBase(int dimensionId, Class<? extends WorldProvider> providerClass, boolean keepLoaded,
        String label, DimensionBridge bridge) {
        this(dimensionId, dimensionId, providerClass, keepLoaded, label, bridge);
    }

    public TestLabDimensionBase(int dimensionId, int providerId, Class<? extends WorldProvider> providerClass,
        boolean keepLoaded, String label) {
        this(dimensionId, providerId, providerClass, keepLoaded, label, FORGE_BRIDGE);
    }

    public TestLabDimensionBase(int dimensionId, int providerId, Class<? extends WorldProvider> providerClass,
        boolean keepLoaded, String label, DimensionBridge bridge) {
        this.dimensionId = dimensionId;
        this.providerId = providerId;
        this.providerClass = Objects.requireNonNull(providerClass, "providerClass");
        this.keepLoaded = keepLoaded;
        this.label = Objects.requireNonNull(label, "label");
        this.bridge = Objects.requireNonNull(bridge, "bridge");
    }

    /**
     * One-phase convenience registration combining {@link #registerProviderOnly(boolean)} and
     * {@link #registerDimensionOnServerStart()}.
     * Idempotent once registered; refuses to overwrite occupied IDs and rolls back provider registration if
     * dimension registration fails.
     *
     * @return {@code true} when registered and conflict-free, {@code false} when disabled, occupied, or failed.
     */
    public synchronized boolean register(boolean enabled) {
        if (!enabled) {
            if (!registered && !providerRegistered) problem = "disabled";
            return false;
        }
        if (registered && providerRegistered && problem == null) return true;
        boolean newlyRegisteredProvider = !providerRegistered;
        if (!registerProviderOnly(true)) {
            return false;
        }
        if (!registerDimensionOnServerStart()) {
            if (newlyRegisteredProvider && providerRegistered) {
                rollbackProvider(problem);
            }
            return false;
        }
        return true;
    }

    /**
     * Phase 1 (mod init): registers only the {@link WorldProvider} type without registering the dimension ID yet.
     * Idempotent once registered; refuses to claim an occupied provider ID or already-occupied dimension ID.
     */
    public synchronized boolean registerProviderOnly(boolean enabled) {
        if (!enabled) {
            if (!providerRegistered && !registered) problem = "disabled";
            return false;
        }
        if (providerRegistered && problem == null) return true;
        if (bridge.isDimensionRegistered(dimensionId)
            || !bridge.registerProviderType(providerId, providerClass, keepLoaded)) {
            problem = "dimension/provider ID " + dimensionId
                + " (provider "
                + providerId
                + ") is occupied for "
                + label
                + "; change config and restart (no existing world was modified)";
            return false;
        }
        providerRegistered = true;
        problem = null;
        return true;
    }

    /**
     * Rolls back provider (and dimension, if registered by this instance) registration and records a reason.
     */
    public synchronized void rollbackProvider(String reason) {
        if (registered) {
            try {
                if (bridge.isDimensionRegistered(dimensionId)
                    && safeGetProviderType(bridge, dimensionId) == providerId) {
                    bridge.unregisterDimension(dimensionId);
                }
            } catch (RuntimeException ignored) {
                // Best-effort cleanup during rollback
            }
            registered = false;
        }
        if (providerRegistered) {
            try {
                bridge.unregisterProviderType(providerId);
            } catch (RuntimeException ignored) {
                // Best-effort cleanup during rollback
            }
            providerRegistered = false;
        }
        problem = (reason == null || reason.isEmpty()) ? "rolled back" : reason;
    }

    /**
     * Phase 2 (server start): binds {@code dimensionId} to the previously registered {@code providerId}.
     * If {@code registerDimension} throws an exception, automatically rolls back {@code unregisterProviderType},
     * resets registration state, and records {@link #problem()}.
     */
    public synchronized boolean registerDimensionOnServerStart() {
        if (!providerRegistered) {
            if (problem == null) {
                problem = "provider " + providerId + " is not registered for " + label;
            }
            return false;
        }
        if (registered && problem == null
            && bridge.isDimensionRegistered(dimensionId)
            && safeGetProviderType(bridge, dimensionId) == providerId) {
            return true;
        }
        if (bridge.isDimensionRegistered(dimensionId)) {
            problem = "dimension ID " + dimensionId
                + " is occupied for "
                + label
                + "; change config and restart (no existing world was modified)";
            registered = false;
            return false;
        }
        try {
            bridge.registerDimension(dimensionId, providerId);
            registered = true;
            problem = null;
            return true;
        } catch (RuntimeException failure) {
            String detail = failure.getMessage();
            String reason = "failed to register dimension " + dimensionId
                + " (provider "
                + providerId
                + ") for "
                + label
                + ": "
                + failure.getClass()
                    .getSimpleName()
                + (detail == null || detail.isEmpty() ? "" : ": " + detail);
            rollbackProvider(reason);
            return false;
        }
    }

    /**
     * Phase 2 teardown (server stop): unregisters {@code dimensionId} while retaining {@code providerId}
     * so a subsequent server start can call {@link #registerDimensionOnServerStart()} cleanly.
     */
    public synchronized void unregisterDimensionOnServerStop() {
        if (!registered) return;
        try {
            if (bridge.isDimensionRegistered(dimensionId) && safeGetProviderType(bridge, dimensionId) == providerId) {
                bridge.unregisterDimension(dimensionId);
            }
        } finally {
            registered = false;
        }
    }

    public int dimensionId() {
        return dimensionId;
    }

    public int providerId() {
        return providerId;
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

    public boolean isProviderRegistered() {
        return providerRegistered;
    }

    public boolean isRegistered() {
        return providerRegistered && registered && problem == null;
    }

    /** Returns {@code null} when ready, or a human-readable reason when disabled or conflicted. */
    public String problem() {
        return problem;
    }

    /** Checks provider class and dimension ID match for an active registered laboratory dimension. */
    public boolean isLab(World world) {
        return isRegistered() && matchesProvider(world, dimensionId, providerClass);
    }

    /**
     * 4-layer exact-world ownership check aligned with {@code LabModule.ownsWorld(World)}:
     * verifies {@code isLab(world)}, {@code isDimensionRegistered}, {@code getProviderType == providerId},
     * and exact {@link WorldServer} instance equality.
     */
    public boolean ownsWorld(World world) {
        return isLab(world) && ownsWorld(world, dimensionId, providerId, providerClass, bridge);
    }

    /**
     * Static 4-layer exact-world ownership helper using {@link #FORGE_BRIDGE} for composition reuse (e.g. GTSR).
     */
    public static boolean ownsWorld(World world, int dimensionId, int providerId,
        Class<? extends WorldProvider> providerClass) {
        return ownsWorld(world, dimensionId, providerId, providerClass, FORGE_BRIDGE);
    }

    /**
     * Static 4-layer exact-world ownership helper with injectable {@link DimensionBridge}.
     */
    public static boolean ownsWorld(World world, int dimensionId, int providerId,
        Class<? extends WorldProvider> providerClass, DimensionBridge bridge) {
        if (bridge == null || !matchesProvider(world, dimensionId, providerClass)) return false;
        if (!bridge.isDimensionRegistered(dimensionId)) return false;
        if (safeGetProviderType(bridge, dimensionId) != providerId) return false;
        return bridge.getWorld(dimensionId) == world;
    }

    private static boolean matchesProvider(World world, int dimensionId, Class<? extends WorldProvider> providerClass) {
        return world != null && world.provider != null
            && providerClass != null
            && providerClass.isInstance(world.provider)
            && world.provider.dimensionId == dimensionId;
    }

    private static int safeGetProviderType(DimensionBridge bridge, int dimensionId) {
        try {
            return bridge.getProviderType(dimensionId);
        } catch (RuntimeException ignored) {
            return Integer.MIN_VALUE;
        }
    }

    /** Loads (if needed) and returns the registered {@link WorldServer} for this testlab dimension. */
    public WorldServer world() {
        String currentProblem = problem;
        if (currentProblem != null) throw new IllegalStateException(currentProblem);
        if (!isRegistered()) {
            throw new IllegalStateException(label + " dimension " + dimensionId + " is not registered");
        }
        if (bridge.getWorld(dimensionId) == null) {
            bridge.initDimension(dimensionId);
        }
        WorldServer loaded = bridge.getWorld(dimensionId);
        if (!ownsWorld(loaded)) {
            throw new IllegalStateException(label + " laboratory world is unavailable for dimension " + dimensionId);
        }
        return loaded;
    }

    /** Seam over Forge {@link DimensionManager} to enable deterministic headless unit tests. */
    public interface DimensionBridge {

        boolean isDimensionRegistered(int dimensionId);

        boolean registerProviderType(int providerId, Class<? extends WorldProvider> providerClass, boolean keepLoaded);

        void unregisterProviderType(int providerId);

        void registerDimension(int dimensionId, int providerId);

        void unregisterDimension(int dimensionId);

        int getProviderType(int dimensionId);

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
        public void unregisterProviderType(int providerId) {
            DimensionManager.unregisterProviderType(providerId);
        }

        @Override
        public void registerDimension(int dimensionId, int providerId) {
            DimensionManager.registerDimension(dimensionId, providerId);
        }

        @Override
        public void unregisterDimension(int dimensionId) {
            DimensionManager.unregisterDimension(dimensionId);
        }

        @Override
        public int getProviderType(int dimensionId) {
            return DimensionManager.getProviderType(dimensionId);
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
