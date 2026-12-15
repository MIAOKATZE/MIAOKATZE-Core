// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.testlab.base;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Player access policy for testlab dimensions.
 * <p>
 * Supports strict denial ({@link #DENY_ALL_REAL}), explicit allowlisting ({@link #ALLOWLIST_ONLY}), and
 * probe-actor admission ({@link #ALLOW_PROBES}) which recognizes {@code -Dmiaotest.host.actorUuid} only inside
 * managed test saves and strictly falls back to allowlist/deny on non-managed saves.
 */
public enum PlayerAccessPolicy {

    /** No real player is allowed to enter or stay in the testlab dimension. */
    DENY_ALL_REAL,

    /** Only players explicitly present in the allowlist are permitted. */
    ALLOWLIST_ONLY,

    /**
     * Permits the configured host probe actor ({@code -Dmiaotest.host.actorUuid}) inside managed saves;
     * falls back strictly to allowlist/deny on non-managed saves.
     */
    ALLOW_PROBES;

    public static final String HOST_ACTOR_UUID_PROPERTY = "miaotest.host.actorUuid";
    public static final String HOST_MANAGED_SAVE_PROPERTY = "miaotest.host.managedSave";

    /** Evaluates whether {@code playerUuid} is allowed under this policy using the configured host probe UUID. */
    public boolean allows(UUID playerUuid, boolean managedSave, Set<UUID> allowlist) {
        return allows(playerUuid, managedSave, allowlist, configuredProbeActorUuid());
    }

    /** Evaluates whether {@code playerUuid} is allowed under this policy with an explicit probe actor UUID. */
    public boolean allows(UUID playerUuid, boolean managedSave, Set<UUID> allowlist, UUID probeActorUuid) {
        if (playerUuid == null) return false;
        switch (this) {
            case DENY_ALL_REAL:
                return false;
            case ALLOWLIST_ONLY:
                return allowlist != null && allowlist.contains(playerUuid);
            case ALLOW_PROBES:
                if (managedSave && probeActorUuid != null && probeActorUuid.equals(playerUuid)) {
                    return true;
                }
                return allowlist != null && allowlist.contains(playerUuid);
            default:
                return false;
        }
    }

    /** Whether this policy can ever permit a real player (used for dimension metadata handshake). */
    public boolean allowsRealPlayer() {
        return this != DENY_ALL_REAL;
    }

    /** Parses {@code -Dmiaotest.host.actorUuid} safely, returning {@code null} when absent or invalid. */
    public static UUID configuredProbeActorUuid() {
        return parseUuid(System.getProperty(HOST_ACTOR_UUID_PROPERTY));
    }

    /** Checks whether {@code -Dmiaotest.host.managedSave=true} is set. */
    public static boolean isManagedSavePropertySet() {
        return "true".equalsIgnoreCase(
            System.getProperty(HOST_MANAGED_SAVE_PROPERTY, "false")
                .trim());
    }

    /** Parses a policy name case-insensitively, defaulting to {@link #DENY_ALL_REAL} on null/unknown values. */
    public static PlayerAccessPolicy parseOrDefault(String raw, PlayerAccessPolicy fallback) {
        PlayerAccessPolicy safeFallback = fallback == null ? DENY_ALL_REAL : fallback;
        if (raw == null || raw.trim()
            .isEmpty()) {
            return safeFallback;
        }
        try {
            return PlayerAccessPolicy.valueOf(
                raw.trim()
                    .toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return safeFallback;
        }
    }

    private static UUID parseUuid(String raw) {
        if (raw == null || raw.trim()
            .isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
