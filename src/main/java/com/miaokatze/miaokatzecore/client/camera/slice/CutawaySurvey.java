// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.camera.slice;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.Cutaway;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Focus;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Window;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;
import com.miaokatze.miaokatzecore.api.camera.ProjectedPoint;
import com.miaokatze.miaokatzecore.api.camera.VoxelRay;

/** Visibility around the player decides whether to lower the entire world ceiling. Only roofs have local bounds. */
final class CutawaySurvey {

    static final int RANGE = 320;
    private static final int CLEAR = Integer.MAX_VALUE;
    private static final int CENTER = 3, BODY = 63;
    // Head, feet, shoulders, then three rings around the player. Opposite spokes are four bits apart.
    private static final int[] DX = { 0, 0, 1, -1, 0, 0, 4, 3, 0, -3, -4, -3, 0, 3, 9, 6, 0, -6, -9, -6, 0, 6, 16, 12,
        0, -12, -16, -12, 0, 12 };
    private static final int[] DZ = { 0, 0, 0, 0, 1, -1, 0, 3, 4, 3, 0, -3, -4, -3, 0, 6, 9, 6, 0, -6, -9, -6, 0, 12,
        16, 12, 0, -12, -16, -12 };

    interface Grid extends VoxelRay.Loaded {

        default void begin(Focus point, boolean player) {}

        boolean opaque(int x, int y, int z);
    }

    private final Grid grid;
    private final int height;
    private final CameraBasis axes;
    private final OrthographicProjection projection;
    private final boolean roofs;
    private final List<Window> windows = new ArrayList<>();
    private final int[] votes = new int[RANGE + 1], hitX = new int[RANGE + 1], hitZ = new int[RANGE + 1];
    private final int[] rayX = new int[RANGE + 1], rayZ = new int[RANGE + 1];
    private final int[] underside = new int[22];
    private int ceiling = CLEAR;
    private boolean maintaining;

    CutawaySurvey(Grid grid, int height, CameraBasis axes, OrthographicProjection projection, boolean roofs) {
        this.grid = grid;
        this.height = height;
        this.axes = axes;
        this.projection = projection;
        this.roofs = roofs;
    }

    HeightSlice scan(Focus player, Focus work, boolean active) {
        if (axes.forwardY() > -.125) return HeightSlice.disabled();
        maintaining = active;
        if (player != null) sample(player, true);
        // A distant blueprint can fade an obstructing roof, but cannot lower the world's ceiling.
        if (roofs && work != null && !work.equals(player) && work.y < ceiling) sample(work, false);
        Focus high = work == null || player != null && player.y >= work.y ? player : work;
        Cutaway local = windows.isEmpty() ? Cutaway.NONE : new Cutaway(windows.toArray(new Window[0]), high);
        return HeightSlice.automatic(ceiling, local);
    }

    private void sample(Focus point, boolean player) {
        grid.begin(point, player);
        double cx = point.x + .5, cy = point.y + .5, cz = point.z + .5;
        ProjectedPoint p = axes.project(projection, cx, cy, cz);
        if (Math.abs(p.ndcX()) > 1 || Math.abs(p.ndcY()) > 1
            || Math.abs(p.ndcZ()) > 1
            || point.y < 0
            || point.y >= height - 1
            || !grid.test(point.x, point.y, point.z)) return;
        double end = Math.min(RANGE, (p.ndcZ() + 1) * .5 * (projection.far() - projection.near()));
        if (end <= 0) return;
        Arrays.fill(votes, 0);
        final int limit = Math.min(RANGE, Math.min(height, ceiling) - 1 - point.y);
        if (player) Arrays.fill(underside, CLEAR);
        int thick = 0;
        boolean blocked = false;
        for (int i = 0; i < (player ? DX.length : 6); i++) {
            if (!player && i == 1) continue;
            if (i == 6 && !blocked) return;
            if (i == 22 && !possibleSheet(limit)) break;
            final int bit = 1 << i;
            CameraRay ray = new CameraRay(
                cx + DX[i],
                cy - (i == 1 ? 1 : 0),
                cz + DZ[i],
                -axes.forwardX(),
                -axes.forwardY(),
                -axes.forwardZ());
            if (!grid.test(point.x + DX[i], point.y - (i == 1 ? 1 : 0), point.z + DZ[i])) continue;
            VoxelRay.trace(ray, 0, end, grid, (x, y, z, from, to) -> {
                int row = y - point.y;
                if (row > limit) return Boolean.TRUE;
                // One vote per ray per layer. A grazing hit on a thin roof cannot masquerade as thick rock.
                if (row > 0 && to - from > 1e-6 && (votes[row] & bit) == 0 && grid.opaque(x, y, z)) {
                    if ((bit & CENTER) != 0 && (votes[row] & CENTER) == 0) {
                        hitX[row] = x;
                        hitZ[row] = z;
                    }
                    rayX[row] = x;
                    rayZ[row] = z;
                    votes[row] |= bit;
                }
                return null;
            });
            if (i < 2) for (int r = 1; r <= limit; r++) if ((votes[r] & bit) != 0) {
                blocked = true;
                break;
            }
            if (player && i < underside.length) {
                underside[i] = firstMass(point.y, bit, limit);
                if (underside[i] != CLEAR) thick |= bit;
            }
        }
        if (player) ceiling = terrain(thick, point.y, limit);
        if (roofs) findRoofs(point, Math.min(limit, ceiling - point.y - 1));
    }

    private int firstMass(int y, int bit, int limit) {
        for (int r = 2; r < limit; r++) {
            if ((votes[r - 1] & votes[r] & votes[r + 1] & bit) == 0) continue;
            int x = rayX[r], z = rayZ[r];
            if (solid(x, y + r - 1, z) && solid(x, y + r + 1, z) && substantial(x, y + r, z)) return y + r - 1;
        }
        return CLEAR;
    }

    private static boolean spans(int mask, int first, int count) {
        int ring = mask >>> first & 255;
        return Integer.bitCount(ring) >= count && Integer.bitCount(ring & ring >>> 4) >= 2;
    }

    private static boolean broadSheet(int mask) {
        return (mask & CENTER) == CENTER && Integer.bitCount(mask & BODY) >= 5
            && spans(mask, 6, 7)
            && spans(mask, 14, 7);
    }

    private boolean possibleSheet(int limit) {
        for (int r = 1; r <= limit; r++) if (broadSheet(votes[r])) return true;
        return false;
    }

    private int terrain(int mask, int y, int limit) {
        int top = CLEAR;
        if ((mask & CENTER) != 0 && Integer.bitCount(mask & BODY) >= (maintaining ? 3 : 4)
            && spans(mask, 6, maintaining ? 4 : 6)
            && spans(mask, 14, maintaining ? 4 : 5)) {
            // Retain as much headroom as possible while clearing both body rays and at least 80% of nearby
            // obstructed sightlines. An isolated low outlier at the edge must not flatten the entire scene.
            int body = Math.min(underside[0], underside[1]);
            int count = Integer.bitCount(mask & 0x3fff);
            Arrays.sort(underside, 0, 14);
            top = Math.min(body, underside[count / 5]);
        }
        // A very broad deck can also fill the view, even without rock thickness. Require coverage at
        // the same height out to the third ring; several small roofs at different heights never add up.
        for (int row = 1; row <= limit && y + row < top; row++) {
            if (broadSheet(votes[row]) && spans(votes[row], 22, maintaining ? 6 : 7)
                && ceiling(hitX[row], y + row, hitZ[row])) return y + row;
        }
        return top;
    }

    private void findRoofs(Focus point, int limit) {
        int initial = windows.size();
        for (int row = 1; row <= limit && windows.size() - initial < Cutaway.MAX_WINDOWS / 2;) {
            if ((votes[row] & CENTER) == 0) {
                row++;
                continue;
            }
            int start = row, near = 0;
            do {
                near = Math.max(near, Integer.bitCount(votes[row++] & BODY));
            } while (row <= limit && (votes[row] & CENTER) != 0);
            if (near >= 2 && row - start <= 2) roof(
                point,
                hitX[start],
                point.y + start,
                hitZ[start],
                point.y + row,
                initial + Cutaway.MAX_WINDOWS / 2);
        }
    }

    private void roof(Focus point, int x, int y, int z, int high, int budget) {
        // A wall in front of the player is not a ceiling. Prefer the point over their head on shared slabs.
        if (ceiling(point.x, y, point.z) && Math.abs(point.x - x) <= 4 && Math.abs(point.z - z) <= 4) {
            x = point.x;
            z = point.z;
        }
        if (!ceiling(x, y, z)) return;
        int left = x, right = x, back = z, front = z;
        while (left > x - 6 && ceiling(left - 1, y, z)) left--;
        while (right < x + 6 && ceiling(right + 1, y, z)) right++;
        while (back > z - 6 && connectedRow(left, right, y, back - 1)) back--;
        while (front < z + 6 && connectedRow(left, right, y, front + 1)) front++;
        if (left == right && back == front) return;
        // The second course may be narrower, or just a decoration beside a skylight. Do not
        // suppress glass, torches or uninspected cells by projecting the lower footprint upwards.
        int upper = y + 1;
        if (high > upper && solid(x, upper, z)) {
            int l = x, r = x, b = z, f = z;
            while (l > left && solid(l - 1, upper, z)) l--;
            while (r < right && solid(r + 1, upper, z)) r++;
            while (b > back && solidRow(l, r, upper, b - 1)) b--;
            while (f < front && solidRow(l, r, upper, f + 1)) f++;
            if (l == left && r == right && b == back && f == front) {
                add(new Window(left, y, back, right + 1, high, front + 1));
                return;
            }
            add(new Window(left, y, back, right + 1, upper, front + 1));
            if (windows.size() < budget && (l != r || b != f)) add(new Window(l, upper, b, r + 1, high, f + 1));
            return;
        }
        add(new Window(left, y, back, right + 1, upper, front + 1));
    }

    private boolean solidRow(int left, int right, int y, int z) {
        for (int x = left; x <= right; x++) if (!solid(x, y, z)) return false;
        return true;
    }

    private boolean substantial(int x, int y, int z) {
        // A steep camera can hit the same thin vertical wall on many successive rows.
        return (solid(x - 1, y, z) || solid(x + 1, y, z)) && (solid(x, y, z - 1) || solid(x, y, z + 1));
    }

    private boolean connectedRow(int left, int right, int y, int z) {
        for (int x = left; x <= right; x++) {
            if (ceiling(x, y, z)) continue;
            // A support under a corner must not leave an entire opaque eave across the foreground.
            if (right - left >= 3 && (x == left || x == right) && solid(x, y, z) && solid(x, y - 1, z)) continue;
            return false;
        }
        return true;
    }

    private boolean ceiling(int x, int y, int z) {
        return solid(x, y, z) && grid.test(x, y - 1, z) && !grid.opaque(x, y - 1, z);
    }

    private boolean solid(int x, int y, int z) {
        return y >= 0 && y < height && grid.test(x, y, z) && grid.opaque(x, y, z);
    }

    private void add(Window window) {
        if (!windows.contains(window)) windows.add(window);
    }
}
