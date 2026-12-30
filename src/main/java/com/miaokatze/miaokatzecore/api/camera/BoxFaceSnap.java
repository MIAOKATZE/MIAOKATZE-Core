// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.camera;

/**
 * Axis lock for rigid drags of voxel-aligned boxes. One instance per axis per gesture.
 * Supply stable arrays of half-open bounds (min XYZ then max XYZ) in world blocks.
 * Targets are opposite faces with positive transverse overlap or an optional grid.
 */
public final class BoxFaceSnap {

    private final int axis;
    private boolean active;
    private int target, edge, previousGrid;

    public BoxFaceSnap(int axis) {
        if (axis < 0 || axis > 2) throw new IllegalArgumentException("axis");
        this.axis = axis;
    }

    private double[] heldMoving, heldFixed;

    public boolean active() {
        return active;
    }

    public int axis() {
        return axis;
    }

    public int edge() {
        return edge;
    }

    /** Coordinate on the moving face after snapping, for the guide drawn by the caller. */
    public double coordinate() {
        if (!active) throw new IllegalStateException("no active snap");
        return heldMoving[edge] + target;
    }

    private boolean facesOverlap(double[] m, double[] f, double[] delta) {
        for (int k = 0; k < 3; k++) if (k != axis) {
            long shift = Math.round(delta[k]);
            if (m[k] + shift >= f[k + 3] || f[k] >= m[k + 3] + shift) return false;
        }
        return true;
    }

    /** Pixel scale controls acquisition and release. A grid spacing of zero disables grid snapping. */
    public int resolve(double[] delta, boolean enabled, double[][] moving, double[][] fixed, double pixels, int grid) {
        if (grid < 0 || pixels < 0 || !Double.isFinite(pixels)) throw new IllegalArgumentException("snap scale");
        if (active && heldFixed == null && previousGrid != grid) active = false;
        previousGrid = grid;
        double raw = CameraNumbers.finite(delta[axis], "delta");
        if (enabled && active
            && Math.abs(raw - target) <= Math.min(2, 10 / pixels)
            && (heldFixed == null || facesOverlap(heldMoving, heldFixed, delta))) return target;
        active = false;
        heldMoving = heldFixed = null;
        if (enabled) {
            double best = Math.min(1, 6 / pixels);
            // Only opposite surfaces attract. Both transverse intervals must overlap.
            for (double[] m : moving) for (double[] f : fixed) {
                if (!facesOverlap(m, f, delta)) continue;
                for (int i = axis; i <= axis + 3; i += 3) {
                    int candidate = (int) Math.round(f[i < 3 ? i + 3 : i - 3] - m[i]);
                    double distance = Math.abs(candidate - raw);
                    if (distance <= best && (!active || distance < best)) {
                        best = distance;
                        active = true;
                        target = candidate;
                        edge = i;
                        heldMoving = m;
                        heldFixed = f;
                    }
                }
            }
            // On equal distance prefer the actual opposing face over the grid.
            if (grid != 0) for (double[] m : moving) for (int i = axis; i <= axis + 3; i += 3) {
                int candidate = (int) (grid * Math.round((m[i] + raw) / grid) - m[i]);
                double distance = Math.abs(candidate - raw);
                if (distance <= best && (!active || distance < best)) {
                    best = distance;
                    active = true;
                    target = candidate;
                    edge = i;
                    heldMoving = m;
                    heldFixed = null;
                }
            }
        }
        return active ? target : (int) Math.round(raw);
    }
}
