// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.animation;

/**
 * One rigid block in world space. Collect nearby collision boxes once, then sample absolute poses in any order.
 * All parts of a multipart model share the same pivot and transform. The caller owns the geometry and the clock.
 */
public final class MiaoBlockMotion {

    private final double x0, y0, z0, x1, y1, z1;
    private final double hx, hy, hz, radius;
    private double roomX = Double.POSITIVE_INFINITY;
    private double roomY = Double.POSITIVE_INFINITY;
    private double roomZ = Double.POSITIVE_INFINITY;
    private double lift, nx, nz, sin, cosDelta;
    private double growX, growY, growZ;

    public MiaoBlockMotion(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (!valid(minX, maxX) || !valid(minY, maxY) || !valid(minZ, maxZ)) {
            throw new IllegalArgumentException("Expected a finite, positive block volume");
        }
        x0 = minX;
        y0 = minY;
        z0 = minZ;
        x1 = maxX;
        y1 = maxY;
        z1 = maxZ;
        hx = (x1 - x0) * .5;
        hy = (y1 - y0) * .5;
        hz = (z1 - z0) * .5;
        radius = Math.sqrt(hx * hx + hy * hy + hz * hz);
    }

    private static boolean valid(double min, double max) {
        return min < max && Double.isFinite(max - min);
    }

    /** Ignore the source itself and flush paving. Keep one separating plane per raised obstruction. */
    public void constrain(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (maxY <= y1 || !valid(minX, maxX) || !valid(minY, maxY) || !valid(minZ, maxZ)) return;
        double gapX = Math.max(minX - x1, x0 - maxX);
        double gapZ = Math.max(minZ - z1, z0 - maxZ);
        if (gapX < 0 && gapZ < 0) roomY = Math.min(roomY, Math.max(0, minY - y1));
        else if (gapX >= gapZ) roomX = Math.min(roomX, gapX);
        else roomZ = Math.min(roomZ, gapZ);
    }

    /**
     * Lift the centre and rotate about the normalized axis (dz, 0, -dx). Translation takes priority over tilt.
     * A zero direction selects upright motion. Returns false and restores the original pose if no lift is possible.
     */
    public boolean sample(double lift, double tiltDegrees, double dx, double dz) {
        this.lift = lift > 0 && Double.isFinite(lift) ? Math.min(lift, roomY) : 0;
        nx = nz = sin = cosDelta = growX = growY = growZ = 0;
        if (this.lift == 0) return false;
        if (tiltDegrees == 0 || !Double.isFinite(tiltDegrees)) return true;
        double length = Math.hypot(dx, dz);
        if (length == 0 || !Double.isFinite(length)) return true;
        nx = dx / length;
        nz = dz / length;

        // A corner moves at most radius * |angle| along its arc. Its horizontal travel is parallel to (nx, nz).
        double travel = roomY - this.lift;
        if (nx != 0) travel = Math.min(travel, roomX / Math.abs(nx));
        if (nz != 0) travel = Math.min(travel, roomZ / Math.abs(nz));
        if (travel == 0) return true;
        double angle = Math.copySign(Math.min(Math.abs(Math.toRadians(tiltDegrees)), travel / radius), tiltDegrees);
        sin = Math.sin(angle);
        double cos = Math.cos(angle);
        cosDelta = cos - 1;

        // Exact projected half-extents from the absolute rotation matrix, expressed as changes from rest.
        double cross = Math.abs(cosDelta * nx * nz);
        growX = (Math.abs(1 + cosDelta * nx * nx) - 1) * hx + Math.abs(sin * nx) * hy + cross * hz;
        growY = Math.abs(sin * nx) * hx + (Math.abs(cos) - 1) * hy + Math.abs(sin * nz) * hz;
        growZ = cross * hx + Math.abs(sin * nz) * hy + (Math.abs(1 + cosDelta * nz * nz) - 1) * hz;
        return true;
    }

    /** Write a transformed world-space vertex to three consecutive elements of the caller's buffer. */
    public void transform(double worldX, double worldY, double worldZ, double[] out, int offset) {
        double along = nx * (worldX - x0 - hx) + nz * (worldZ - z0 - hz);
        double vertical = worldY - y0 - hy;
        double shift = cosDelta * along + sin * vertical;
        out[offset] = worldX + nx * shift;
        out[offset + 1] = worldY + lift + cosDelta * vertical - sin * along;
        out[offset + 2] = worldZ + nz * shift;
    }

    public double lift() {
        return lift;
    }

    public double minX() {
        return x0 - growX;
    }

    public double minY() {
        return y0 + lift - growY;
    }

    public double minZ() {
        return z0 - growZ;
    }

    public double maxX() {
        return x1 + growX;
    }

    public double maxY() {
        return y1 + lift + growY;
    }

    public double maxZ() {
        return z1 + growZ;
    }

    /** Unit-height impulse followed by one short rebound. */
    public static double pulse(double normalizedTime) {
        if (!(normalizedTime > 0 && normalizedTime < 1)) return 0;
        double time = normalizedTime * 6.35;
        double u = Math.min(1, time / 4.7);
        double b = Math.max(0, (time - 4.7) / 1.65);
        return 6.75 * u * (1 - u) * (1 - u) + .28 * b * (1 - b);
    }
}
