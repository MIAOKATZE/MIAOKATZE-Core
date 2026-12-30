// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.Cutaway;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Focus;
import com.miaokatze.miaokatzecore.api.camera.Cutaway.Window;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;
import com.miaokatze.miaokatzecore.client.camera.slice.CutawayContracts.Grid;

class RoomBoundaryTest {

    private static final OrthographicProjection LENS = new OrthographicProjection(32, 18, 512, .05, 1024);
    private static final int ROOF = 11;

    // A single continuous sheet of the same material spans both rooms, the wall and the lintel.
    // The normal coordinate measures signed distance from the wall, the lane runs along it.
    private static final class Rooms implements Grid {

        final boolean normalX;
        final int first, width;

        Rooms(boolean normalX, int width) {
            this.normalX = normalX;
            this.width = width;
            first = -(width / 2);
        }

        @Override
        public boolean opaque(int x, int y, int z) {
            int normal = normalX ? x : z, lane = normalX ? z : x;
            if (Math.abs(normal) > 5 || Math.abs(lane) > 4) return false;
            return y == ROOF || normal == 0 && y >= 7 && y < ROOF && (lane < first || lane >= first + width);
        }

        Focus point(int normal, int lane) {
            return new Focus(normalX ? normal : lane, 8, normalX ? lane : normal);
        }

        HeightSlice scan(Focus player, Focus work, Cutaway previous, double yaw, double pitch) {
            double x = player.x + .5, z = player.z + .5;
            CameraBasis view = new CameraBasis(new CameraPose(x, 8.6, z, yaw, pitch));
            HeightSlice slice = new CutawaySurvey(this, 256, view, LENS, true)
                .scan(player, work, false, x, 8.55, z, previous);
            assertFalse(slice.hasUpper());
            assertTrue(
                slice.cutaway()
                    .size() <= Cutaway.MAX_WINDOWS);
            assertTrue(slice.containsBlock(player.x, 8, player.z) && slice.containsBlock(player.x, 7, player.z));
            for (int lane = -4; lane <= 4; lane++) {
                Focus wall = point(0, lane);
                for (int y = 7; y < ROOF; y++) assertTrue(slice.containsBlock(wall.x, y, wall.z), "wall below lintel");
            }
            return slice;
        }

        void solidBeyond(HeightSlice slice, int sign, int start, String where) {
            for (int d = start; d <= 5; d++) for (int lane = -4; lane <= 4; lane++) {
                Focus other = point(sign * d, lane);
                assertTrue(
                    slice.containsBlock(other.x, ROOF, other.z),
                    where + " leaked to " + other.x + "/" + other.z);
            }
        }
    }

    private interface Crossing {

        void check(Rooms rooms, int lane, int sign, String where);
    }

    private static void everyCrossing(Crossing test) {
        for (boolean normalX : new boolean[] { false, true }) for (int width = 1; width <= 4; width++) {
            Rooms rooms = new Rooms(normalX, width);
            for (int lane = rooms.first; lane < rooms.first + width; lane++) for (int sign : new int[] { -1, 1 }) {
                String where = (normalX ? "X" : "Z") + " width=" + width + " lane=" + lane + " side=" + sign;
                test.check(rooms, lane, sign, where);
            }
        }
    }

    @Test
    void anOldUnbrokenCanopyIsClippedToTheRoomAndStaysStableDuringAnOrbit() {
        Cutaway stale = new Cutaway(new Window(-4, ROOF, -4, 5, ROOF + 1, 5));
        for (boolean normalX : new boolean[] { false, true }) for (int width = 0; width <= 4; width++) {
            Rooms rooms = new Rooms(normalX, width);
            for (int sign : new int[] { -1, 1 }) {
                Focus player = rooms.point(sign * 2, 0);
                HeightSlice initial = rooms.scan(player, null, stale, 0, 90);
                assertFalse(initial.containsBlock(player.x, ROOF, player.z));
                rooms.solidBeyond(initial, -sign, 1, "stale canopy width=" + width);
                for (int yaw = 0; yaw < 360; yaw += 30) {
                    HeightSlice next = rooms.scan(player, null, initial.cutaway(), yaw, 80);
                    assertEquals(initial.cutaway(), next.cutaway(), "same room at yaw=" + yaw);
                }
            }
        }
    }

    @Test
    void aTwoHighRoomAlsoStopsAtThePostBesideTheDoor() {
        for (boolean normalX : new boolean[] { false, true }) for (int sign : new int[] { -1, 1 }) {
            Rooms layout = new Rooms(normalX, 3);
            Grid low = (x, y, z) -> layout.opaque(x, y + 2, z);
            Focus player = layout.point(2 * sign, 2);
            double x = player.x + .5, z = player.z + .5;
            CameraBasis view = new CameraBasis(new CameraPose(x, 8.6, z, 0, 90));
            HeightSlice slice = new CutawaySurvey(low, 256, view, LENS, true).scan(player, null, false, x, 8.55, z);
            assertFalse(slice.containsBlock(player.x, 9, player.z));
            for (int lane = -4; lane <= 4; lane++) {
                Focus far = layout.point(-sign, lane);
                assertTrue(slice.containsBlock(far.x, 9, far.z), "low wall beside passage");
            }
        }
    }

    @Test
    void crossingAndReturningCannotCarryTheOldRoomAcrossTheDoor() {
        everyCrossing((rooms, lane, sign, where) -> {
            Cutaway previous = Cutaway.NONE;
            for (int step : new int[] { 2, 1, 0, -1, -2, -1, 0, 1, 2 }) {
                int normal = sign * step;
                Focus player = rooms.point(normal, lane);
                HeightSlice slice = rooms.scan(player, null, previous, 0, 90);
                String at = where + " normal=" + normal;
                assertFalse(slice.containsBlock(player.x, ROOF, player.z), at + " overhead obstruction");
                if (normal == 0) {
                    rooms.solidBeyond(slice, -1, 3, at);
                    rooms.solidBeyond(slice, 1, 3, at);
                } else rooms.solidBeyond(slice, -Integer.signum(normal), 1, at);
                previous = slice.cutaway();
            }
        });
    }

    @Test
    void anObliqueRayCanClearTheNextEaveWithoutOpeningTheRoomBehindIt() {
        everyCrossing((rooms, lane, sign, where) -> {
            Focus player = rooms.point(2 * sign, lane);
            double yaw = rooms.normalX ? sign * 90 : sign > 0 ? 180 : 0;
            // At 45 degrees the head crosses the lintel and the first far cell, the torso reaches the second.
            HeightSlice slice = rooms.scan(player, null, Cutaway.NONE, yaw, 45);
            for (int d = 0; d <= 2; d++) {
                Focus hit = rooms.point(-sign * d, lane);
                assertFalse(slice.containsBlock(hit.x, ROOF, hit.z), where + " blocked ray at " + d);
            }
            rooms.solidBeyond(slice, -sign, 3, where);
        });
    }

    @Test
    void anIndependentWorkRayCanOpenTheOtherRoomOnlyWhileNeeded() {
        everyCrossing((rooms, lane, sign, where) -> {
            Focus player = rooms.point(2 * sign, lane);
            Focus work = rooms.point(-2 * sign, lane);
            HeightSlice local = rooms.scan(player, null, Cutaway.NONE, 0, 90);
            rooms.solidBeyond(local, -sign, 1, where);
            HeightSlice both = rooms.scan(player, work, local.cutaway(), 0, 90);
            assertFalse(both.containsBlock(player.x, ROOF, player.z), where);
            assertFalse(both.containsBlock(work.x, ROOF, work.z), where);
            assertTrue(both.containsBlock(work.x, work.y, work.z), where);
            // Deliberately pass both old windows even when the caller has already dropped its work point.
            HeightSlice released = rooms.scan(player, null, both.cutaway(), 0, 90);
            assertFalse(released.containsBlock(player.x, ROOF, player.z), where);
            rooms.solidBeyond(released, -sign, 1, where);
        });
    }
}
