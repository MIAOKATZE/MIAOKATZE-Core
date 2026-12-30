// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import java.util.Arrays;

/** Orthographic thumbnail in screen coordinates. Colour and pick ID are resolved in one depth pass. */
public final class VoxelInset {

    private final int width, height;
    private final int[] ids;
    private final double[] depth;
    private int[] pixels;
    private double cx, cy, cz, scale, cos, sin, tilt, rise;
    private double hx, hy, nx, ny, nz;

    public VoxelInset(int width, int height) {
        if (width < 1 || height < 1 || width > 1024 || height > 1024) throw new IllegalArgumentException();
        this.width = width;
        this.height = height;
        ids = new int[width * height];
        depth = new double[ids.length];
        Arrays.fill(ids, -1);
    }

    /**
     * Centre in block centres, scale in pixels per block, azimuth and elevation in radians (above horizon through
     * overhead).
     */
    public void begin(int[] buffer, double x, double y, double z, double zoom, double yaw, double pitch) {
        if (buffer.length != ids.length || !(zoom > 0)
            || !Double.isFinite(zoom)
            || !Double.isFinite(yaw)
            || !(pitch > 0 && pitch <= Math.PI / 2)
            || !Double.isFinite(x)
            || !Double.isFinite(y)
            || !Double.isFinite(z)) throw new IllegalArgumentException();
        pixels = buffer;
        cx = x;
        cy = y;
        cz = z;
        scale = zoom;
        cos = Math.cos(yaw);
        sin = Math.sin(yaw);
        tilt = Math.sin(pitch);
        rise = Math.cos(pitch);
        nx = sin * rise;
        ny = tilt;
        nz = cos * rise;
        hx = (Math.abs(cos) + Math.abs(sin)) * scale * .5;
        hy = hx * tilt + scale * rise * .5;
        Arrays.fill(ids, -1);
        Arrays.fill(depth, Double.NEGATIVE_INFINITY);
        Arrays.fill(pixels, 0);
    }

    public double horizontal(double dx, double dz) {
        return (dx * cos - dz * sin) * scale;
    }

    public double vertical(double dx, double dy, double dz) {
        return ((dx * sin + dz * cos) * tilt - dy * rise) * scale;
    }

    public int moveX(double u, double v) {
        return (int) Math.round((u * cos + v * sin / tilt) / scale);
    }

    public int moveZ(double u, double v) {
        return (int) Math.round((-u * sin + v * cos / tilt) / scale);
    }

    public int pick(int x, int y) {
        return x < 0 || y < 0 || x >= width || y >= height ? -1 : ids[x + width * y];
    }

    public void cube(int id, int x, int y, int z, int rgb) {
        double dx = x - cx, dy = y - cy, dz = z - cz;
        double u = width * .5 + horizontal(dx, dz);
        double v = height * .5 + vertical(dx, dy, dz);
        int x0 = Math.max(0, (int) Math.floor(u - hx)), x1 = Math.min(width, (int) Math.ceil(u + hx));
        int y0 = Math.max(0, (int) Math.floor(v - hy)), y1 = Math.min(height, (int) Math.ceil(v + hy));
        if (x0 >= x1 || y0 >= y1) return;
        double d = dx * nx + dy * ny + dz * nz;
        int east = shade(rgb, 176), south = shade(rgb, 212);
        for (int j = y0; j < y1; j++) {
            double b = (j + .5 - v) / scale;
            double py = -b * rise;
            double ty = (.5 - py) / ny;
            for (int i = x0; i < x1; i++) {
                int index = j * width + i;
                if (depth[index] > d + .87) continue;
                double a = (i + .5 - u) / scale;
                double px = a * cos + b * sin * tilt;
                double pz = -a * sin + b * cos * tilt;
                // Intersect the three front planes, then reject points outside the opposite planes.
                double tx = front(px, nx), tz = front(pz, nz);
                double t = Math.min(ty, Math.min(tx, tz));
                if (d + t <= depth[index]) continue;
                double ax = Math.abs(px + t * nx), ay = Math.abs(py + t * ny), az = Math.abs(pz + t * nz);
                if (Math.max(ax, Math.max(ay, az)) > .50000001) continue;
                double edge = t == ty ? Math.max(ax, az) : t == tx ? Math.max(ay, az) : Math.max(ax, ay);
                int color = t == ty ? rgb : t == tx ? east : south;
                pixels[index] = 0xff000000 | (scale >= 9 && edge > .5 - .58 / scale ? shade(color, 178) : color);
                depth[index] = d + t;
                ids[index] = id;
            }
        }
    }

    private static double front(double p, double n) {
        return Math.abs(n) < 1e-9 ? Double.POSITIVE_INFINITY : (Math.copySign(.5, n) - p) / n;
    }

    private static int shade(int rgb, int factor) {
        return ((rgb & 0xff00ff) * factor >>> 8 & 0xff00ff) | ((rgb & 0xff00) * factor >>> 8 & 0xff00);
    }
}
