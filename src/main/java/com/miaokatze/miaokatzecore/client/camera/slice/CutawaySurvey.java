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
    private static final int REACH = 5;
    private static final int[] STEPS = { 0, -1, 1, -2, 2 };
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

        default boolean air(int x, int y, int z) {
            return !opaque(x, y, z) && !partial(x, y, z) && !glass(x, y, z);
        }

        default boolean sameRoof(int x, int y, int z, int a, int h, int b) {
            return true;
        }

        default boolean glass(int x, int y, int z) {
            return false;
        }

        default boolean partial(int x, int y, int z) {
            return false;
        }

        default boolean partialHit(int x, int y, int z, CameraRay ray, double from, double to) {
            return false;
        }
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
    private boolean maintaining, precise, spreading;
    private int seedX, seedZ;
    private Cutaway previous = Cutaway.NONE;
    private int playerBudget;
    private Window jambStep;
    private double px, py, pz;

    CutawaySurvey(Grid grid, int height, CameraBasis axes, OrthographicProjection projection, boolean roofs) {
        this.grid = grid;
        this.height = height;
        this.axes = axes;
        this.projection = projection;
        this.roofs = roofs;
    }

    HeightSlice scan(Focus player, Focus work, boolean active, double x, double eye, double z) {
        return scan(player, work, active, x, eye, z, Cutaway.NONE);
    }

    HeightSlice scan(Focus player, Focus work, boolean active, double x, double eye, double z, Cutaway previous) {
        this.previous = previous;
        precise = true;
        px = x;
        py = eye;
        pz = z;
        return scan(player, work, active);
    }

    HeightSlice scan(Focus player, Focus work, boolean active) {
        if (axes.forwardY() > -.125) return HeightSlice.disabled();
        maintaining = active;
        playerBudget = work == null || work.equals(player) ? Cutaway.MAX_WINDOWS : Cutaway.MAX_WINDOWS / 2;
        if (player != null) sample(player, true);
        int direct = windows.size();
        // A distant blueprint can fade an obstructing roof, but cannot lower the world's ceiling.
        if (roofs && work != null && !work.equals(player) && work.y < ceiling) sample(work, false);
        if (direct > 0 && direct < playerBudget && canKeep(player, work, direct))
            return HeightSlice.automatic(ceiling, previous);
        spread(player, direct);
        Focus high = work == null || player != null && player.y >= work.y ? player : work;
        Cutaway local = windows.isEmpty() ? Cutaway.NONE : new Cutaway(windows.toArray(new Window[0]), high);
        return HeightSlice.automatic(ceiling, local);
    }

    // A different seed or rectangle decomposition need not move the visible contour. Reuse only
    // while every current hit fits, the old roof is still local and nothing crosses the player.
    private boolean canKeep(Focus player, Focus work, int direct) {
        if (previous.size() == 0 || windows.size() == Cutaway.MAX_WINDOWS || previous.kept() != null) return false;
        if (work != null && (previous.hides(work.x, work.y, work.z) || previous.hides(work.x, work.y - 1, work.z)))
            return false;
        int limit = REACH + 2;
        for (int i = 0; i < previous.size(); i++) {
            Window w = previous.window(i);
            // Permit up to two columns of movement at a clipped edge, but do not carry a
            // detached support or jamb into the next room.
            if (windows.indexOf(w) >= direct) continue;
            if (w.minY <= player.y || w.maxY > ceiling
                || w.minX < seedX - limit
                || w.maxX - 1 > seedX + limit
                || w.minZ < seedZ - limit
                || w.maxZ - 1 > seedZ + limit) return false;
            if (w.maxX == w.minX + 1 && w.maxZ == w.minZ + 1
                && w.maxY > w.minY + 1
                && !covered(w.minX, w.maxY - 1, w.minZ)) return false;
        }
        return true;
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
        if (!player) {
            findRoofs(point, end, false);
            return;
        }
        Arrays.fill(underside, CLEAR);
        int thick = 0;
        boolean blocked = false;
        for (int i = 0; i < DX.length; i++) {
            if (i == 6 && !blocked) break;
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
            if (i < underside.length) {
                underside[i] = firstMass(point.y, bit, limit);
                if (underside[i] != CLEAR) thick |= bit;
            }
        }
        if (blocked) ceiling = terrain(thick, point, limit);
        if (roofs) findRoofs(point, end, true);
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

    private int terrain(int mask, Focus point, int limit) {
        int y = point.y;
        int top = CLEAR;
        if ((mask & CENTER) != 0 && Integer.bitCount(mask & BODY) >= (maintaining ? 3 : 4)
            && spans(mask, 6, maintaining ? 4 : 6)
            && spans(mask, 14, maintaining ? 4 : 5) || underMass(point, Math.min(underside[0], underside[1]), mask)) {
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

    // The screen-space rings can slide off opposite ends of the same tunnel when the camera turns.
    // Check the actual three-layer footprint around the player before relinquishing a broad ceiling.
    private boolean underMass(Focus point, int bottom, int mask) {
        if (bottom == CLEAR || !thickAt(point.x, bottom, point.z)) return false;
        // Acquisition needs an interior position; a lone cliff on the open side is not a tunnel.
        if (!maintaining) {
            if (Integer.bitCount(mask & BODY) < 4) return false;
            for (int i = 2; i < 6; i++) if (!thickAt(point.x + 2 * DX[i], bottom, point.z + 2 * DZ[i])) return false;
        }
        for (int first = 6; first <= 14; first += 8) {
            int ring = 0;
            for (int i = 0; i < 8; i++) if (connectedRock(point, bottom, first + i)) ring |= 1 << i;
            if (Integer.bitCount(ring) < 5 || (ring & ring >>> 4) == 0) return false;
        }
        return true;
    }

    // A vote at the far edge must connect to the mass above the player. Require a continuous
    // three-block section and allow one step per column so a sloping cavern still counts.
    private boolean connectedRock(Focus point, int bottom, int spoke) {
        int dx = DX[spoke], dz = DZ[spoke], length = Math.max(Math.abs(dx), Math.abs(dz));
        int y = bottom;
        for (int i = 1; i <= length; i++) {
            int x = point.x + dx * i / length, z = point.z + dz * i / length;
            if (thickAt(x, y, z)) continue;
            if (y < bottom + 2 && thickAt(x, y + 1, z)) y++;
            else if (y > Math.max(point.y + 1, bottom - 2) && thickAt(x, y - 1, z)) y--;
            else return false;
        }
        return true;
    }

    // Breadth first over touching roof sections. Direct player and work rays own their windows
    // first. A neighbouring course must share a seam, not just a corner or a similar height.
    private void spread(Focus player, int direct) {
        if (direct == 0 || windows.size() >= Cutaway.MAX_WINDOWS) return;
        grid.begin(player, true);
        int reserved = windows.size();
        spreading = true;
        for (int i = 0; i < windows.size() && windows.size() < Cutaway.MAX_WINDOWS; i++) {
            if (i >= direct && i < reserved) continue;
            Window w = windows.get(i);
            if (w == jambStep) continue;
            boolean crown = w.maxX - w.minX == 1 && w.maxZ - w.minZ == 1;
            if (!crown && w.maxY - w.minY > 2) continue;
            int y = crown ? w.maxY - 1 : w.minY;
            for (int side = 2; side < 6 && windows.size() < Cutaway.MAX_WINDOWS; side++) {
                int x = DX[side] > 0 ? w.maxX - 1 : w.minX;
                int z = DZ[side] > 0 ? w.maxZ - 1 : w.minZ;
                int length = DX[side] == 0 ? w.maxX - w.minX : w.maxZ - w.minZ;
                for (int j = 0; j < length; j++) {
                    int a = x + j * Math.abs(DZ[side]), b = z + j * Math.abs(DX[side]);
                    if (extend(player, a, y, b, DX[side], DZ[side], crown)) break;
                }
            }
        }
    }

    private boolean extend(Focus player, int x, int y, int z, int dx, int dz, boolean crown) {
        int a = x + dx, b = z + dz;
        if (Math.abs(a - seedX) > REACH || Math.abs(b - seedZ) > REACH || !roofBlock(x, y, z)) return false;
        for (int dy : STEPS) {
            int h = y + dy;
            if (h <= player.y || h >= ceiling
                || !underside(a, h, b)
                || covered(a, h, b)
                || dy < 0 && roofBlock(a, y, b)
                || !grid.sameRoof(x, y, z, a, h, b)
                || roofBlock(a, h + 2, b) && roofBlock(a, h + 1, b)) continue;
            // Crossing a step requires a second contact along the same edge. This also blocks
            // expansion from a narrow beam to unrelated decorations beside a skylight.
            if (dy != 0 && (crown || !(seam(x, y, z, a, h, b, dz, dx) || seam(x, y, z, a, h, b, -dz, -dx)))) continue;
            int count = windows.size();
            roof(player, a, h, b, Cutaway.MAX_WINDOWS);
            if (windows.size() != count) return true;
        }
        return false;
    }

    private boolean seam(int x, int y, int z, int a, int h, int b, int dx, int dz) {
        return roofBlock(x + dx, y, z + dz) && covered(x + dx, y, z + dz)
            && underside(a + dx, h, b + dz)
            && grid.sameRoof(x + dx, y, z + dz, a + dx, h, b + dz);
    }

    private boolean thickAt(int x, int y, int z) {
        return solid(x, y, z) && solid(x, y + 1, z) && solid(x, y + 2, z);
    }

    // Revisit the real sight lines after each window. Two hits at adjacent heights need not be
    // vertically aligned (stepped ceilings), and a stair face has no vote in terrain coverage.
    private void findRoofs(Focus point, double end, boolean player) {
        double x = point.x + .5, y = point.y + .5, z = point.z + .5;
        if (player && precise) {
            x = px;
            y = py;
            z = pz;
        }
        clearRay(point, x, y, z, end, player ? 0 : -1);
        if (!player) return;
        clearRay(point, x, y - .7, z, end, 1);
        for (int i = 2; i < 6 && windows.size() < playerBudget; i++)
            clearRay(point, x + DX[i] * .4, y - .3, z + DZ[i] * .4, end, i);
    }

    // Same indices as the terrain samples. A separate work point gets the remaining windows.
    private void clearRay(Focus point, double x, double y, double z, double end, int sample) {
        int budget = sample < 0 ? Cutaway.MAX_WINDOWS : playerBudget;
        if (windows.size() >= budget) return;
        CameraRay ray = new CameraRay(x, y, z, -axes.forwardX(), -axes.forwardY(), -axes.forwardZ());
        VoxelRay.trace(ray, 0, end, grid, (bx, by, bz, from, to) -> {
            if (by >= ceiling || windows.size() >= budget) return Boolean.TRUE;
            if (by <= point.y || to - from < 1e-6) return null;
            if (!grid.opaque(bx, by, bz) && !grid.partialHit(bx, by, bz, ray, from, to)) {
                // Glass writes depth before the player is drawn. Fade a directly crossed skylight
                // through the native roof pass, never through the terrain vote or a work-point ray.
                if (sample >= 0 && sample < 2 && by - point.y <= 16 && grid.glass(bx, by, bz) && !covered(bx, by, bz))
                    skylight(bx, by, bz);
                return null;
            }
            // At a seam one shoulder can just clip the next eave as the opposite shoulder
            // leaves the old jamb. Keep the contour on a graze, never on a head or torso hit.
            if ((sample < 2 || to - from >= .375) && !previous.hides(bx, by, bz)) previous = Cutaway.NONE;
            if (covered(bx, by, bz)) return null;
            if (windows.isEmpty()) {
                seedX = bx;
                seedZ = bz;
            }
            roof(point, bx, by, bz, budget);
            // Never reach through a solid wall to erase the next room.
            return covered(bx, by, bz) ? null : Boolean.TRUE;
        });
    }

    // A horizontal sheet has clear faces above and below and spans both axes. Stay within
    // three cells of the hit and never spread into a wall, a pane or the surrounding roof.
    private void skylight(int x, int y, int z) {
        if (!flatGlass(x, y, z)) return;
        int left = x, right = x, back = z, front = z;
        while (left > x - 3 && flatGlass(left - 1, y, z)) left--;
        while (right < x + 3 && flatGlass(right + 1, y, z)) right++;
        if (left == right) return;
        while (back > z - 3 && glassRow(left, right, y, back - 1)) back--;
        while (front < z + 3 && glassRow(left, right, y, front + 1)) front++;
        if (back == front) return;
        if (!previous.hides(x, y, z)) previous = Cutaway.NONE;
        if (windows.isEmpty()) {
            seedX = x;
            seedZ = z;
        }
        add(new Window(left, y, back, right + 1, y + 1, front + 1));
    }

    private boolean glassRow(int left, int right, int y, int z) {
        for (int x = left; x <= right; x++) if (!flatGlass(x, y, z)) return false;
        return true;
    }

    private boolean flatGlass(int x, int y, int z) {
        return y < height - 1 && grid.test(x, y, z) && grid.glass(x, y, z) && open(x, y - 1, z) && open(x, y + 1, z);
    }

    private boolean covered(int x, int y, int z) {
        for (Window w : windows) if (w.contains(x, y, z)) return true;
        return false;
    }

    // The top of a single roof support can hide the player even after the adjoining eave fades.
    // Require an isolated shaft and two neighbours at the crown. Never touch the shaft at player
    // height, the foot of a support, a freestanding post, or a continuous wall.
    private void eave(Focus point, int x, int hit, int z) {
        int top = hit;
        while (top < hit + 3 && top + 1 < ceiling && roofBlock(x, top + 1, z)) top++;
        if (top + 1 < height && (!grid.test(x, top + 1, z) || roofBlock(x, top + 1, z))) return;
        int arms = 0;
        for (int i = 2; i < 6; i++) if (underside(x + DX[i], top, z + DZ[i])) arms++;
        if (arms < 2) return;
        int low = top;
        for (int y = top - 1; y > point.y && y >= top - 3; y--) {
            if (!solid(x, y, z) || !solid(x, y - 1, z)) break;
            for (int i = 2; i < 6; i++) {
                int a = x + DX[i], b = z + DZ[i];
                if (!grid.test(a, y, b) || solid(a, y, b) && !underside(a, y, b)) return;
            }
            low = y;
        }
        if (low < top && low <= hit && windows.size() < Cutaway.MAX_WINDOWS)
            add(new Window(x, low, z, x + 1, top + 1, z + 1));
    }

    // Only the top of the near jamb, and only when the player is aligned with an actual
    // passage. A closed wall, a window above a sill or a missing far jamb is not a doorway.
    private boolean doorway(Focus point, int x, int hit, int z) {
        int y = point.y;
        if (spreading || Math.abs(point.x - x) > 4
            || Math.abs(point.z - z) > 4
            || !solid(x, y, z)
            || !solid(x, y - 1, z)) return false;
        for (int i = 2; i < 6; i++) {
            int dx = DX[i], dz = DZ[i];
            int along = (point.x - x) * dx + (point.z - z) * dz;
            if (along < 1 || along > 4) continue;
            int a = x + dx, b = z + dz, lintel = y + 1;
            while (lintel <= y + 4 && open(a, lintel, b)) lintel++;
            if (lintel > y + 4 || !course(x, y + 1, lintel + 1, z)) continue;
            for (int width = 1; width <= 4; width++, a += dx, b += dz) {
                if (!passage(a, y, b, lintel) || !open(a - dz, y, b - dx) || !open(a + dz, y, b + dx)) break;
                if (!solid(a + dx, y, b + dz)) continue;
                if (width < along || !course(a + dx, y - 1, lintel + 1, b + dz)) break;
                int high = lintel + 1;
                while (high < ceiling && high < lintel + 4 && solid(x, high, z)) high++;
                // At a tall opening the oblique torso ray passes one cell below the header.
                // Keep the lower three courses and never take more than four cells off a jamb.
                int low = lintel >= y + 3 && high - lintel < 4 ? lintel - 1 : lintel;
                if (hit < low || hit >= high || !open(x, high, z)) break;
                add(new Window(x, low, z, x + 1, high, z + 1));
                // A pitched doorway may have a second, lower cap just in front of the jamb.
                // Remember only that one step. It must take a direct hit before it can fade.
                int nearX = x - dx, nearZ = z - dz, cap = high - 2;
                if (cap >= lintel && solid(nearX, cap, nearZ)
                    && open(nearX, cap + 1, nearZ)
                    && grid.sameRoof(x, cap, z, nearX, cap, nearZ))
                    jambStep = new Window(nearX, cap, nearZ, nearX + 1, cap + 1, nearZ + 1);
                return true;
            }
        }
        return false;
    }

    private boolean passage(int x, int y, int z, int lintel) {
        for (int row = y - 1; row < lintel; row++) if (!open(x, row, z)) return false;
        return solid(x, lintel, z);
    }

    private boolean open(int x, int y, int z) {
        return grid.test(x, y, z) && grid.air(x, y, z);
    }

    // The last stair on a sloped course can sit directly on a post. Keep the post itself solid.
    private void stairEnd(int x, int y, int z) {
        if (spreading || !grid.partial(x, y, z) || !open(x, y + 1, z)) return;
        for (int i = 2; i < 6; i++) {
            int a = x + DX[i], b = z + DZ[i];
            if (roofBlock(a, y, b) && grid.sameRoof(x, y, z, a, y, b)) {
                add(new Window(x, y, z, x + 1, y + 1, z + 1));
                return;
            }
        }
    }

    private void roof(Focus point, int x, int hitY, int z, int budget) {
        if (!spreading && jambStep != null && jambStep.contains(x, hitY, z)) {
            add(jambStep);
            return;
        }
        int y = hitY;
        while (y > point.y && hitY - y < 4 && roofBlock(x, y - 1, z)) y--;
        if (y <= point.y || !underside(x, y, z)) {
            if (!doorway(point, x, hitY, z)) {
                eave(point, x, hitY, z);
                if (!covered(x, hitY, z)) stairEnd(x, hitY, z);
            }
            return;
        }
        int high = hitY + 1;
        while (high < ceiling && high - y <= 4 && roofBlock(x, high, z)) high++;
        // A short lintel may span a door. Thick horizontal rock and vertical walls stay solid.
        if (high - y > 2 && (high - y > 4 || substantial(x, y + 1, z) && substantial(x, high - 2, z))) return;
        int left = x, right = x, back = z, front = z;
        int minX = spreading ? seedX - REACH : x - 6, maxX = spreading ? seedX + REACH : x + 6;
        int minZ = spreading ? seedZ - REACH : z - 6, maxZ = spreading ? seedZ + REACH : z + 6;
        while (left > minX && underside(left - 1, y, z)) left--;
        while (right < maxX && underside(right + 1, y, z)) right++;
        // The first row can itself run between corner supports.
        if (left > minX && corner(left - 1, y, z, left)) left--;
        if (right < maxX && corner(right + 1, y, z, right)) right++;
        while (back > minZ && connectedRow(left, right, y, back - 1)) back--;
        while (front < maxZ && connectedRow(left, right, y, front + 1)) front++;
        if (left == right && back == front) {
            stairEnd(x, y, z);
            return;
        }
        if (high > y + 1) {
            int l = x, r = x, b = z, f = z;
            while (l > left && course(l - 1, y + 1, high, z)) l--;
            while (r < right && course(r + 1, y + 1, high, z)) r++;
            while (b > back && courseRow(l, r, y + 1, high, b - 1)) b--;
            while (f < front && courseRow(l, r, y + 1, high, f + 1)) f++;
            if (l == left && r == right && b == back && f == front) {
                add(new Window(left, y, back, right + 1, high, front + 1));
                return;
            }
            add(new Window(left, y, back, right + 1, y + 1, front + 1));
            if (windows.size() < budget && (l != r || b != f)) add(new Window(l, y + 1, b, r + 1, high, f + 1));
            return;
        }
        add(new Window(left, y, back, right + 1, high, front + 1));
    }

    private boolean course(int x, int low, int high, int z) {
        for (int y = low; y < high; y++) if (!roofBlock(x, y, z)) return false;
        return true;
    }

    private boolean courseRow(int left, int right, int low, int high, int z) {
        for (int x = left; x <= right; x++) if (!course(x, low, high, z)) return false;
        return true;
    }

    private boolean roofBlock(int x, int y, int z) {
        return y >= 0 && y < height && grid.test(x, y, z) && (grid.opaque(x, y, z) || grid.partial(x, y, z));
    }

    private boolean underside(int x, int y, int z) {
        return roofBlock(x, y, z) && grid.test(x, y - 1, z) && !grid.opaque(x, y - 1, z) && !grid.partial(x, y - 1, z);
    }

    private boolean substantial(int x, int y, int z) {
        // A steep camera can hit the same thin vertical wall on many successive rows.
        return (solid(x - 1, y, z) || solid(x + 1, y, z)) && (solid(x, y, z - 1) || solid(x, y, z + 1));
    }

    private boolean corner(int x, int y, int z, int adjacent) {
        return solid(x, y, z) && solid(x, y - 1, z)
            && grid.sameRoof(x, y, z, adjacent, y, z)
            && (underside(x, y, z - 1) || underside(x, y, z + 1));
    }

    private boolean connectedRow(int left, int right, int y, int z) {
        for (int x = left; x <= right; x++) {
            if (underside(x, y, z)) continue;
            // A support under a corner must not leave an entire opaque eave across the foreground.
            if (right > left && (x == left || x == right)
                && underside(x == left ? left + 1 : right - 1, y, z)
                && corner(x, y, z, x == left ? left + 1 : right - 1)) continue;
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
