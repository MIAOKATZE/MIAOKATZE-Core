// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Collections;

import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import net.minecraft.util.Vec3;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.RayInterval;

class IsometricPickTest {

    @Test
    void zoomDoesNotMoveTheInteractionOriginOrDiscardTheForeground() {
        for (double depth : new double[] { 20, 80, 512 }) {
            for (double offset : new double[] { -100000, 0, 100000 }) {
                CameraRay ray = new CameraRay(offset, depth, .5, 0, -1, 0);
                RayInterval visible = new RayInterval(ray, 2, depth + 250);
                Vec3 eye = Vec3.createVectorHelper(offset + 4.5, 0, .5);
                RayInterval nearby = IsometricPick.nearby(visible, eye, 4.5);
                assertSame(ray, nearby.ray());
                assertEquals(2, nearby.minDistance());
                assertEquals(depth + 6.5, nearby.maxDistance());
                assertNull(IsometricPick.nearby(visible, eye.addVector(8, 0, 0), 4.5));
                assertNull(IsometricPick.nearby(new RayInterval(ray, 0, depth - 9), eye, 4.5));
            }
        }
    }

    @Test
    void onlyTheEyeVisibleSideAndNativeMultipartInfoAreReturned() {
        Vec3 eye = at(0);
        MovingObjectPosition near = block(3, 3, 4);
        near.subHit = 7;
        near.hitInfo = new Object();
        MovingObjectPosition hit = IsometricPick
            .confirm(block(3, 4, 5), eye, 4.5, 3, Collections.emptyList(), null, (from, to) -> {
                // The native world trace moves the start onto the voxel face before testing the shape.
                from.xCoord = 3;
                return AxisAlignedBB.getBoundingBox(3, 0, 0, 4, 1, 1)
                    .calculateIntercept(from, to) == null ? null : near;
            });
        assertSame(near, hit);
        assertEquals(0, eye.xCoord);
    }

    @Test
    void hiddenWallsAndDistantTargetsCannotBecomeInteractions() {
        MovingObjectPosition cursor = block(4, 4.5, 4);
        assertSame(cursor, confirm(cursor, cursor));
        miss(confirm(cursor, block(2, 2, 4)));
        miss(confirm(cursor, block(4, 4.50001, 4)));
        miss(confirm(cursor, null));
        miss(IsometricPick.pick(null, null, 0, 0));
    }

    @Test
    void entityReachMountExclusionAndOcclusionUseThePlayerRay() {
        EntityItemFrame frame = new EntityItemFrame(null);
        frame.boundingBox.setBounds(3.5, 0, 0, 3.75, 1, 1);
        MovingObjectPosition cursor = new MovingObjectPosition(frame, at(3.75));
        miss(IsometricPick.confirm(cursor, at(0), 4.5, 3, Collections.singletonList(frame), null, (a, b) -> null));
        miss(
            IsometricPick
                .confirm(cursor, at(0), 5, 6, Collections.singletonList(frame), null, (a, b) -> block(2, 2, 4)));
        miss(IsometricPick.confirm(cursor, at(0), 5, 6, Collections.singletonList(frame), frame, (a, b) -> null));
        MovingObjectPosition hit = IsometricPick
            .confirm(cursor, at(0), 5, 6, Collections.singletonList(frame), null, (a, b) -> null);
        assertSame(frame, hit.entityHit);
        assertEquals(3.5 - frame.getCollisionBorderSize(), hit.hitVec.xCoord, 1.0E-8);
    }

    private static MovingObjectPosition confirm(MovingObjectPosition cursor, MovingObjectPosition actual) {
        return IsometricPick.confirm(cursor, at(0), 4.5, 3, Collections.emptyList(), null, (a, b) -> actual);
    }

    private static void miss(MovingObjectPosition result) {
        assertEquals(MovingObjectType.MISS, result.typeOfHit);
        assertNotNull(result.hitVec);
    }

    private static MovingObjectPosition block(int x, double face, int side) {
        return new MovingObjectPosition(x, 0, 0, side, at(face));
    }

    private static Vec3 at(double x) {
        return Vec3.createVectorHelper(x, .5, .5);
    }
}
