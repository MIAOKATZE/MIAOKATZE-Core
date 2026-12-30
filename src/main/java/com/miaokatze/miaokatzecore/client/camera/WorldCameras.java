// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import java.util.Objects;
import java.util.function.Consumer;

import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.Cutaway;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;

/** Client-thread ownership. This contract can load without Minecraft or OpenGL. */
public final class WorldCameras {

    public enum GuiPolicy {
        KEEP,
        SUSPEND,
        RELEASE
    }

    public enum MovementPolicy {
        NONE,
        HORIZONTAL,
        ALL
    }

    public static final class Options {

        public static final Options PASSIVE = new Options(
            false,
            false,
            false,
            false,
            false,
            false,
            MovementPolicy.NONE);
        public final boolean hideHand, disableFog, disableCull, disableVanillaFrustum, consumeHotbarScroll,
            blockDebugReloads;
        public final MovementPolicy movement;
        public final boolean freeCursor;

        public Options(boolean hideHand, boolean disableFog, boolean disableCull, boolean disableVanillaFrustum,
            boolean consumeHotbarScroll, boolean blockDebugReloads, MovementPolicy movement) {
            this(
                hideHand,
                disableFog,
                disableCull,
                disableVanillaFrustum,
                consumeHotbarScroll,
                blockDebugReloads,
                movement,
                false);
        }

        public Options(boolean hideHand, boolean disableFog, boolean disableCull, boolean disableVanillaFrustum,
            boolean consumeHotbarScroll, boolean blockDebugReloads, MovementPolicy movement, boolean freeCursor) {
            this.hideHand = hideHand;
            this.disableFog = disableFog;
            this.disableCull = disableCull;
            this.disableVanillaFrustum = disableVanillaFrustum;
            this.consumeHotbarScroll = consumeHotbarScroll;
            this.blockDebugReloads = blockDebugReloads;
            this.movement = Objects.requireNonNull(movement, "movement");
            this.freeCursor = freeCursor;
        }
    }

    public static final class View {

        public final CameraPose pose;
        public final OrthographicProjection projection;
        public final boolean anchorDriven;

        public View(CameraPose pose, OrthographicProjection projection, boolean anchorDriven) {
            this.pose = Objects.requireNonNull(pose, "pose");
            this.projection = Objects.requireNonNull(projection, "projection");
            this.anchorDriven = anchorDriven;
        }
    }

    public interface Source {

        /** Once per renderWorld invocation. Null reserves ownership without applying orthographic projection. */
        View sample(float partialTicks, int scaledWidth, int scaledHeight);

        default Options options() {
            return Options.PASSIVE;
        }

        default GuiPolicy guiPolicy() {
            return GuiPolicy.SUSPEND;
        }

        /** Immutable policy sampled by Core at tick/render boundaries. Legacy sources remain passive HUD users. */
        default CameraSettings settings() {
            return CameraSettings.legacy(options(), guiPolicy());
        }

        /** Optional confirmed working cell, independent of the player's own window. */
        default Cutaway.Focus cutawayFocus() {
            return null;
        }

        /** Keep the current aperture while a consumer owns an edit or drag gesture. */
        default boolean holdCutaway() {
            return false;
        }

        default CameraControls controls() {
            return CameraControls.NONE;
        }

        /** Optional lease-local input surface, stable for the lifetime of its capture. */
        default CameraOverlay overlay() {
            return null;
        }

        /** Opt-in short rotation-button click, after capture ends; coordinates are bottom-left framebuffer pixels. */
        default void rotationClick(int button, int displayX, int displayY) {}

        default boolean allowKey(int keyCode) {
            return true;
        }

        /** Native/FML event whitelist when exclusiveKeyboard is enabled. Consumer raw polling is independent. */
        default boolean allowRawKey(int keyCode) {
            return allowKey(keyCode);
        }
    }

    public interface Lease extends AutoCloseable {

        boolean active();

        String ownerId();

        @Override
        void close();
    }

    private static volatile Entry current;
    private static boolean revoking;
    private static long epoch;
    private static Consumer<Entry> activation, cleanup;

    private WorldCameras() {}

    /** Equal/lower priority is refused. Tokens use world object identity, never dimension numbers. */
    public static Lease tryAcquire(String ownerId, Object worldToken, int priority, Source source, Runnable onRevoked) {
        return acquire(ownerId, worldToken, priority, source, onRevoked, false);
    }

    /**
     * Explicit user activation may replace an equal-priority camera. Higher-priority cameras remain protected.
     * Call only for a user action; background recovery must use {@link #tryAcquire}.
     */
    public static Lease tryActivate(String ownerId, Object worldToken, int priority, Source source,
        Runnable onRevoked) {
        return acquire(ownerId, worldToken, priority, source, onRevoked, true);
    }

    private static Lease acquire(String ownerId, Object worldToken, int priority, Source source, Runnable onRevoked,
        boolean replaceEqualPriority) {
        Objects.requireNonNull(ownerId, "ownerId");
        if (ownerId.isEmpty()) throw new IllegalArgumentException("ownerId must not be empty");
        Objects.requireNonNull(worldToken, "worldToken");
        Objects.requireNonNull(source, "source");
        if (revoking || current != null
            && (priority < current.priority || priority == current.priority && !replaceEqualPriority)) return null;
        revoke(null);
        Entry entry = new Entry(ownerId, worldToken, priority, source, onRevoked, ++epoch);
        current = entry;
        if (activation != null) activation.accept(replaceEqualPriority ? entry : null);
        return entry;
    }

    public static boolean ownedBy(String ownerId) {
        return current != null && current.owner.equals(ownerId);
    }

    public static String currentOwnerId() {
        return current == null ? null : current.owner;
    }

    public static void worldChanged(Object worldToken) {
        if (current != null && current.world != worldToken) revoke(null);
    }

    static Entry entry() {
        return current;
    }

    // Only tryActivate and explicit close can carry a keyboard gesture. Replacement and world
    // invalidation still notify the client to clear state, but never request an animation.
    static void onChange(Consumer<Entry> activated, Consumer<Entry> revoked) {
        activation = activated;
        cleanup = revoked;
    }

    private static void revoke(Entry explicitClose) {
        Entry old = current;
        if (old == null) return;
        current = null;
        revoking = true;
        try {
            if (cleanup != null) cleanup.accept(explicitClose);
        } finally {
            try {
                if (old.onRevoked != null) old.onRevoked.run();
            } finally {
                revoking = false;
            }
        }
    }

    static final class Entry implements Lease {

        final String owner;
        final Object world;
        final int priority;
        final Source source;
        final Runnable onRevoked;
        final long epoch;

        Entry(String owner, Object world, int priority, Source source, Runnable onRevoked, long epoch) {
            this.owner = owner;
            this.world = world;
            this.priority = priority;
            this.source = source;
            this.onRevoked = onRevoked;
            this.epoch = epoch;
        }

        @Override
        public boolean active() {
            return current == this;
        }

        @Override
        public String ownerId() {
            return owner;
        }

        @Override
        public void close() {
            if (current == this) revoke(this);
        }
    }
}
