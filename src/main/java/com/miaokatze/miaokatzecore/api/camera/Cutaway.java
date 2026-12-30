// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.camera;

import java.util.Arrays;
import java.util.Objects;

/** Immutable roof regions. A separate height limit removes the entire terrain above a cave. */
public final class Cutaway {

    public static final int MAX_WINDOWS = 6;
    public static final Cutaway NONE = new Cutaway();

    private final Window[] windows;
    private final Focus kept;

    public Cutaway(Window... windows) {
        this(windows, null);
    }

    /** Preserve the higher subject and its supporting block where two sight lines cross. */
    public Cutaway(Window[] windows, Focus focus) {
        if (windows.length > MAX_WINDOWS) throw new IllegalArgumentException("too many windows");
        this.windows = windows.clone();
        for (Window window : this.windows) Objects.requireNonNull(window, "window");
        kept = focus != null && (inside(focus.x, focus.y, focus.z) || inside(focus.x, focus.y - 1, focus.z)) ? focus
            : null;
    }

    public Focus kept() {
        return kept;
    }

    public int size() {
        return windows.length;
    }

    public Window window(int index) {
        return windows[index];
    }

    /** A roof is a visual reference only. Its translucent faces never become click targets. */
    public boolean hides(int x, int y, int z) {
        if (kept != null && kept.x == x && kept.z == z && (kept.y == y || kept.y - 1 == y)) return false;
        return inside(x, y, z);
    }

    private boolean inside(int x, int y, int z) {
        for (Window window : windows) if (window.contains(x, y, z)) return true;
        return false;
    }

    public boolean touches(int x, int y, int z, int size, int padding) {
        for (Window window : windows) if (window.touches(x, y, z, size, padding)) return true;
        return false;
    }

    @Override
    public boolean equals(Object obj) {
        return this == obj || obj instanceof Cutaway && Objects.equals(kept, ((Cutaway) obj).kept)
            && Arrays.equals(windows, ((Cutaway) obj).windows);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(windows) * 31 + Objects.hashCode(kept);
    }

    /** A single selected working cell. The cell and the terrain below it are kept. */
    public static final class Focus {

        public final int x, y, z;

        public Focus(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) return true;
            if (!(object instanceof Focus)) return false;
            Focus other = (Focus) object;
            return x == other.x && y == other.y && z == other.z;
        }

        @Override
        public int hashCode() {
            return (x * 31 + y) * 31 + z;
        }
    }

    public static final class Window {

        public final int minX, minY, minZ, maxX, maxY, maxZ;

        /** Inclusive minimum and exclusive maximum in block coordinates. */
        public Window(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            if (minX >= maxX || minZ >= maxZ || minY >= maxY) throw new IllegalArgumentException("invalid roof bounds");
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
        }

        public boolean contains(int x, int y, int z) {
            return y >= minY && y < maxY && x >= minX && x < maxX && z >= minZ && z < maxZ;
        }

        private boolean touches(int x, int y, int z, int size, int pad) {
            return x - pad < maxX && x + size + pad > minX
                && z - pad < maxZ
                && z + size + pad > minZ
                && y - pad < maxY
                && y + size + pad > minY;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof Window)) return false;
            Window other = (Window) obj;
            return minX == other.minX && minY == other.minY
                && minZ == other.minZ
                && maxX == other.maxX
                && maxY == other.maxY
                && maxZ == other.maxZ;
        }

        @Override
        public int hashCode() {
            return Objects.hash(minX, minY, minZ, maxX, maxY, maxZ);
        }
    }
}
