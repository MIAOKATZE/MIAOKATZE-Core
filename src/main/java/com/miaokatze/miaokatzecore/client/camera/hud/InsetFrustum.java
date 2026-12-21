// SPDX-License-Identifier: AGPL-3.0-only
package com.miaokatze.miaokatzecore.client.camera.hud;

// An orthographic section projects to the centre plus the support of the three half axes.
// Keep a block of guard space for models that extend beyond the unit cube.
public final class InsetFrustum {

    private final double x, y, z, c, s, t, r, horizontal, vertical, ceiling;

    public InsetFrustum(double x, double y, double z, double halfX, double halfY, double yaw, double pitch,
        double ceiling) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.ceiling = ceiling;
        c = Math.cos(yaw);
        s = Math.sin(yaw);
        t = Math.sin(pitch);
        r = Math.cos(pitch);
        double axis = Math.abs(c) + Math.abs(s);
        horizontal = halfX + 9 * axis;
        vertical = halfY + 9 * (axis * Math.abs(t) + Math.abs(r));
    }

    /** World-space minimum corner of an axis-aligned 16 x 16 x 16 section. */
    public boolean visible(double minX, double minY, double minZ) {
        double dx = minX + 8 - x, dy = minY + 8 - y, dz = minZ + 8 - z;
        return minY < ceiling && Math.abs(dx * c - dz * s) <= horizontal
            && Math.abs((dx * s + dz * c) * t - dy * r) <= vertical;
    }
}
