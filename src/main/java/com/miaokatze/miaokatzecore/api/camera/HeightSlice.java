// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.camera;

/** A height band may also contain independently faded roofs below the cut. */
public final class HeightSlice {

    private static final HeightSlice DISABLED = new HeightSlice(false, false, false, 0, 0, 0);
    private final boolean enabled, hasLower, hasUpper, automatic;
    private final int minimumY, maximumY;
    private final double featherWidth;
    private final boolean featheredCaps;
    private final boolean lightCompensation;
    private final Cutaway cutaway;

    private HeightSlice(boolean enabled, boolean hasLower, boolean hasUpper, int minimumY, int maximumY,
        double featherWidth) {
        this(enabled, hasLower, hasUpper, minimumY, maximumY, featherWidth, false, false);
    }

    private HeightSlice(boolean enabled, boolean hasLower, boolean hasUpper, int minimumY, int maximumY,
        double featherWidth, boolean featheredCaps, boolean lightCompensation) {
        this(
            enabled,
            hasLower,
            hasUpper,
            minimumY,
            maximumY,
            featherWidth,
            featheredCaps,
            lightCompensation,
            Cutaway.NONE,
            false);
    }

    private HeightSlice(boolean enabled, boolean hasLower, boolean hasUpper, int minimumY, int maximumY,
        double featherWidth, boolean featheredCaps, boolean lightCompensation, Cutaway cutaway, boolean automatic) {
        this.automatic = automatic;
        this.cutaway = cutaway;
        CameraNumbers.finite(featherWidth, "featherWidth");
        if (featherWidth < 0) throw new IllegalArgumentException("featherWidth must not be negative");
        if (hasLower && hasUpper && minimumY >= maximumY) {
            throw new IllegalArgumentException("minimumY must be below maximumY");
        }
        this.enabled = enabled;
        this.hasLower = hasLower;
        this.hasUpper = hasUpper;
        this.minimumY = minimumY;
        this.maximumY = maximumY;
        this.featherWidth = featherWidth == 0 ? 0 : featherWidth;
        this.featheredCaps = featheredCaps;
        this.lightCompensation = lightCompensation;
    }

    public static HeightSlice disabled() {
        return DISABLED;
    }

    /** Automatic terrain and local roof references share a frame but may be enabled independently. */
    public static HeightSlice automatic(int maximumExclusive, Cutaway roofs) {
        boolean terrain = maximumExclusive != Integer.MAX_VALUE;
        return !terrain && roofs.size() == 0 ? DISABLED
            : new HeightSlice(
                true,
                false,
                terrain,
                0,
                terrain ? maximumExclusive : 0,
                0,
                false,
                true,
                java.util.Objects.requireNonNull(roofs, "roofs"),
                true);
    }

    /** Even a full-screen automatic ceiling must never be stored as the manual setting. */
    public boolean automatic() {
        return automatic;
    }

    public HeightSlice withoutRoofs() {
        return cutaway.size() == 0 ? this : hasUpper ? automatic(maximumY, Cutaway.NONE) : DISABLED;
    }

    public Cutaway cutaway() {
        return cutaway;
    }

    /** The vertical interval alone cannot represent several disjoint holes on the same ray. */
    public boolean containsBlock(int x, int y, int z) {
        return containsBlockY(y) && !cutaway.hides(x, y, z);
    }

    public static HeightSlice above(int minInclusive, double featherWidth) {
        return new HeightSlice(true, true, false, minInclusive, 0, featherWidth);
    }

    public static HeightSlice below(int maxExclusive, double featherWidth) {
        return new HeightSlice(true, false, true, 0, maxExclusive, featherWidth);
    }

    public static HeightSlice between(int minInclusive, int maxExclusive, double featherWidth) {
        return new HeightSlice(true, true, true, minInclusive, maxExclusive, featherWidth);
    }

    public boolean enabled() {
        return enabled;
    }

    public boolean hasLower() {
        return hasLower;
    }

    public boolean hasUpper() {
        return hasUpper;
    }

    /** Only meaningful when hasLower() is true. */
    public int minimumY() {
        return minimumY;
    }

    /** Only meaningful when hasUpper() is true. */
    public int maximumY() {
        return maximumY;
    }

    public double featherWidth() {
        return featherWidth;
    }

    /** Opt in to fading native cut faces too, with native faces exposed behind the feather band. */
    public HeightSlice withFeatheredCaps(boolean value) {
        return featheredCaps == value ? this
            : new HeightSlice(
                enabled,
                hasLower,
                hasUpper,
                minimumY,
                maximumY,
                featherWidth,
                value,
                lightCompensation,
                cutaway,
                automatic);
    }

    public boolean featheredCaps() {
        return featheredCaps;
    }

    /** Render-only light compensation near native cut faces; never changes the world's stored light. */
    public HeightSlice withLightCompensation(boolean value) {
        return lightCompensation == value ? this
            : new HeightSlice(
                enabled,
                hasLower,
                hasUpper,
                minimumY,
                maximumY,
                featherWidth,
                featheredCaps,
                value,
                cutaway,
                automatic);
    }

    public boolean lightCompensation() {
        return lightCompensation;
    }

    public boolean containsBlockY(int blockY) {
        return !enabled || (!hasLower || blockY >= minimumY) && (!hasUpper || blockY < maximumY);
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) return true;
        if (!(object instanceof HeightSlice)) return false;
        HeightSlice other = (HeightSlice) object;
        return automatic == other.automatic && cutaway.equals(other.cutaway)
            && enabled == other.enabled
            && hasLower == other.hasLower
            && hasUpper == other.hasUpper
            && minimumY == other.minimumY
            && maximumY == other.maximumY
            && featheredCaps == other.featheredCaps
            && lightCompensation == other.lightCompensation
            && Double.doubleToLongBits(featherWidth) == Double.doubleToLongBits(other.featherWidth);
    }

    @Override
    public int hashCode() {
        int result = enabled ? 1 : 0;
        result = 31 * result + (automatic ? 1 : 0);
        result = 31 * result + (hasLower ? 1 : 0);
        result = 31 * result + (hasUpper ? 1 : 0);
        result = 31 * result + minimumY;
        result = 31 * result + maximumY;
        result = 31 * result + (featheredCaps ? 1 : 0);
        result = 31 * result + (lightCompensation ? 1 : 0);
        long bits = Double.doubleToLongBits(featherWidth);
        return 31 * (31 * result + (int) (bits ^ bits >>> 32)) + cutaway.hashCode();
    }
}
