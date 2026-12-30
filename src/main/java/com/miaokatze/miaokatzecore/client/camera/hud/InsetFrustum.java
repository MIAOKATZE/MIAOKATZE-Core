// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
package com.miaokatze.miaokatzecore.client.camera.hud;

import net.minecraft.util.Vec3;

import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.RayInterval;

// An orthographic section projects to the centre plus the support of the three half axes.
// Keep a block of guard space for models that extend beyond the unit cube.
public final class InsetFrustum {

    private final double x, y, z, halfX, halfY, c, s, t, r, horizontal, vertical, ceiling;

    public InsetFrustum(double x, double y, double z, double halfX, double halfY, double yaw, double pitch,
        double ceiling) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.halfX = halfX;
        this.halfY = halfY;
        this.ceiling = ceiling;
        c = Math.cos(yaw);
        s = Math.sin(yaw);
        t = Math.sin(pitch);
        r = Math.cos(pitch);
        double axis = Math.abs(c) + Math.abs(s);
        horizontal = halfX + 9 * axis;
        vertical = halfY + 9 * (axis * Math.abs(t) + Math.abs(r));
    }

    // SceneInset.orthographic uses glOrtho(..., -depth, depth), not the main camera's depth offset.
    static double viewDepth(double halfX) {
        return Math.max(256, halfX * 4);
    }

    /**
     * World-space displacement from one image point to another (right/down positive). Width and height
     * are the dimensions in which the delta was measured, including a stretched presentation rectangle.
     * To drag the image with a pointer, subtract this vector from the camera centre.
     */
    public Vec3 pixelDelta(double dx, double dy, int width, int height) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Empty inset");
        double right = dx / width * (2 * halfX), up = -dy / height * (2 * halfY);
        // Inverse of Rx(pitch) Ry(-yaw); WorldInset's yaw is the negative of CameraBasis's yaw.
        return Vec3.createVectorHelper(c * right - s * t * up, r * up, -s * right - c * t * up);
    }

    /**
     * Visible part of the orthographic ray from a position relative to the image's top-left edge.
     * Texel (i,j) is sampled at (i+.5,j+.5). Outside the image or wholly clipped returns null.
     * Distances are measured from the original near plane, including after an X-ray cut. The cut
     * exposes the cap at ceiling; the renderer's tiny coplanar bias does not add a pickable layer.
     */
    public RayInterval textureRay(double px, double py, int width, int height) {
        if (!(px >= 0 && py >= 0 && px < width && py < height)) return null;
        Vec3 delta = pixelDelta(px - width * .5, py - height * .5, width, height);
        double depth = viewDepth(halfX);
        double fx = -s * r, fy = -t, fz = -c * r;
        CameraRay ray = new CameraRay(
            x + delta.xCoord - fx * depth,
            y + delta.yCoord - fy * depth,
            z + delta.zCoord - fz * depth,
            fx,
            fy,
            fz);
        double near = 0, far = 2 * depth;
        if (ceiling != Double.POSITIVE_INFINITY) {
            double start = ray.originY(), dy = ray.directionY(), end = start + dy * far;
            if (!(Math.min(start, end) <= ceiling) || dy == 0 && start == ceiling) return null;
            // Compare endpoints before division: a rounded crossing must not lose a cap on the far plane.
            if (start > ceiling) near = Math.min(far, (ceiling - start) / dy);
            else if (end > ceiling) far = Math.max(0, (ceiling - start) / dy);
        }
        return new RayInterval(ray, near, far);
    }

    /** World-space minimum corner of an axis-aligned 16 x 16 x 16 section. */
    public boolean visible(double minX, double minY, double minZ) {
        double dx = minX + 8 - x, dy = minY + 8 - y, dz = minZ + 8 - z;
        return minY < ceiling && Math.abs(dx * c - dz * s) <= horizontal
            && Math.abs((dx * s + dz * c) * t - dy * r) <= vertical;
    }
}
