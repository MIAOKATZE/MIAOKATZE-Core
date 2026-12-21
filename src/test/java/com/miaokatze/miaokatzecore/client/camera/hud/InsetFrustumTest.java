// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.camera.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Random;

import net.minecraft.client.multiplayer.WorldClient;

import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class InsetFrustumTest {

    @Test
    void aPhysicalWitnessInTheViewportIsNeverCulled() {
        Random samples = new Random(934017L);
        for (int i = 0; i < 4096; i++) {
            double yaw = i % 4 == 0 ? (i / 4 % 4) * Math.PI / 2 : (2 * samples.nextDouble() - 1) * Math.PI;
            double pitch = i % 7 == 0 ? (i / 7 % 3 - 1) * Math.PI / 2 : (samples.nextDouble() - .5) * Math.PI;
            int x = (samples.nextInt(3600001) - 1800000) * 16, z = (samples.nextInt(3600001) - 1800000) * 16;
            int y = 16 * samples.nextInt(16);
            double hx = .125 + 96 * samples.nextDouble(), hy = .125 + 96 * samples.nextDouble();

            // WorldInset draws with Rx(pitch) Ry(-yaw). Unproject a known in-window point, rather than
            // calculating a projected box/centre radius the same way as the culler.
            Matrix4d toWorld = new Matrix4d().rotationY(yaw)
                .rotateX(-pitch);
            Vector3d rayPoint = toWorld.transformDirection(
                new Vector3d(
                    sampleAxis(samples, -hx, hx),
                    sampleAxis(samples, -hy, hy),
                    128 * samples.nextDouble() - 64));
            double wx = x + sampleAxis(samples, 0, 16);
            double wy = y + sampleAxis(samples, 0, 16);
            double wz = z + sampleAxis(samples, 0, 16);
            double ceiling = (i & 1) == 0 ? Math.nextUp(wy) : Double.POSITIVE_INFINITY;
            InsetFrustum view = new InsetFrustum(
                wx - rayPoint.x,
                wy - rayPoint.y,
                wz - rayPoint.z,
                hx,
                hy,
                yaw,
                pitch,
                ceiling);
            assertTrue(view.visible(x, y, z), "visible witness; seed 934017, case " + i);

            // Deliberately separated controls prevent an always-visible culler from satisfying the property.
            for (int axis = 0; axis < 2; axis++) {
                Vector3d away = axis == 0 ? new Vector3d(hx + 64, 0, 0) : new Vector3d(0, hy + 64, 0);
                if ((i & 1) == 0) away.negate();
                toWorld.transformDirection(away);
                InsetFrustum missed = new InsetFrustum(
                    x + 8 - away.x,
                    y + 8 - away.y,
                    z + 8 - away.z,
                    hx,
                    hy,
                    yaw,
                    pitch,
                    Double.POSITIVE_INFINITY);
                assertFalse(missed.visible(x, y, z), "disjoint axis " + axis + "; seed 934017, case " + i);
            }
        }
    }

    private static double sampleAxis(Random samples, double lo, double hi) {
        switch (samples.nextInt(4)) {
            case 0:
                return lo;
            case 1:
                return hi;
            default:
                return lo + (hi - lo) * samples.nextDouble();
        }
    }

    @Test
    void oneBlockOverhangTouchesOnBothSidesOfBothAxes() {
        // Section [-32,-16] x [32,48] in this front view, including a block of model overhang.
        assertTrue(front(-35, 40, Double.POSITIVE_INFINITY));
        assertTrue(front(-13, 40, Double.POSITIVE_INFINITY));
        assertFalse(front(-35.125, 40, Double.POSITIVE_INFINITY));
        assertFalse(front(-12.875, 40, Double.POSITIVE_INFINITY));
        assertTrue(front(-24, 28, Double.POSITIVE_INFINITY));
        assertTrue(front(-24, 52, Double.POSITIVE_INFINITY));
        assertFalse(front(-24, 27.875, Double.POSITIVE_INFINITY));
        assertFalse(front(-24, 52.125, Double.POSITIVE_INFINITY));
    }

    @Test
    void sliceKeepsAThinOccupiedPartButNotASectionBeginningAtTheCut() {
        // Section admission is half-open at its minimum Y, like InsetTerrain.draw.
        assertFalse(front(-24, 40, Math.nextDown(32.0)));
        assertFalse(front(-24, 40, 32));
        assertTrue(front(-24, 40, Math.nextUp(32.0)));
        assertTrue(front(-24, 40, 40));
        assertTrue(front(-24, 40, 48));
    }

    private static boolean front(double x, double y, double cut) {
        return new InsetFrustum(x, y, -8, 2, 3, 0, 0, cut).visible(-32, 32, -16);
    }

    @Nested
    class SharedSectionLeases {

        @Test
        void onlyTheLastLeaseEvictsItsWorldAndAFreshLeaseDoesNotReuseTheRetiredMesh() throws Exception {
            WorldClient world = identityOnlyWorld(), other = identityOnlyWorld();
            try (InsetSection first = new InsetSection(world, -1, 0, -2);
                InsetSection peer = new InsetSection(world, -1, 0, -2);
                InsetSection foreign = new InsetSection(other, -1, 0, -2)) {
                Object original = onlyEntry(world), separate = onlyEntry(other);
                assertNotSame(original, separate);
                try (InsetSection above = new InsetSection(world, -1, 15, -2);
                    InsetSection east = new InsetSection(world, 0, 0, -2);
                    InsetSection north = new InsetSection(world, -1, 0, -3)) {
                    assertEquals(4, entries(world).size());
                }
                first.close();
                first.close();
                first.tileChanged();
                assertFalse(first.hasPass(0));
                assertFalse(first.draw(0, 0, 0, 1));
                assertThrows(IllegalStateException.class, () -> first.refresh(null, null));
                try (InsetSection late = new InsetSection(world, -1, 0, -2)) {
                    peer.close();
                    assertSame(original, onlyEntry(world));
                }
                assertNull(entries(world));
                assertSame(separate, onlyEntry(other));
                try (InsetSection fresh = new InsetSection(world, -1, 0, -2)) {
                    assertNotSame(original, onlyEntry(world));
                }
            }
            assertNull(entries(world));
            assertNull(entries(other));
        }

        @Test
        void invalidVerticalIndicesNeverAcquireAnEntry() throws Exception {
            WorldClient world = identityOnlyWorld();
            assertThrows(IllegalArgumentException.class, () -> new InsetSection(world, 0, -1, 0));
            assertThrows(IllegalArgumentException.class, () -> new InsetSection(world, 0, 16, 0));
            assertThrows(IllegalArgumentException.class, () -> new InsetSection(null, 0, 0, 0));
            assertNull(entries(world));
        }

        // As in TestlabContracts: only object identity is used; no Minecraft constructor, world or GL is started.
        private WorldClient identityOnlyWorld() throws ReflectiveOperationException {
            Field field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (WorldClient) ((sun.misc.Unsafe) field.get(null)).allocateInstance(WorldClient.class);
        }

        // Observe cache membership without mutating production internals, rebuilding a mesh or allocating GL.
        // Global world eviction is otherwise deliberately not exposed through the public lease API.
        private Map<?, ?> entries(WorldClient world) throws ReflectiveOperationException {
            Field pool = InsetSection.class.getDeclaredField("WORLDS");
            pool.setAccessible(true);
            return (Map<?, ?>) ((Map<?, ?>) pool.get(null)).get(world);
        }

        private Object onlyEntry(WorldClient world) throws ReflectiveOperationException {
            Map<?, ?> entries = entries(world);
            assertEquals(1, entries.size());
            return entries.values()
                .iterator()
                .next();
        }
    }
}
