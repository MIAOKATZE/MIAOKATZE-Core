// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import static org.junit.jupiter.api.Assertions.*;

import net.minecraft.util.MovementInput;

import org.junit.jupiter.api.Test;

class IsometricInputTest {

    @Test
    void movementIsScreenRelativeEvenAfterInteractingBehindThePlayer() {
        MovementInput input = new MovementInput();
        input.jump = input.sneak = true;
        for (int camera = -360; camera <= 360; camera += 15) {
            double a = Math.toRadians(camera);
            for (int facing = -540; facing <= 540; facing += 27) {
                double p = Math.toRadians(facing);
                for (float forward : new float[] { -1, 0, .3f, 1 }) for (float left : new float[] { -1, 0, .3f, 1 }) {
                    input.moveForward = forward;
                    input.moveStrafe = left;
                    IsometricCamera.movement(input, camera, facing);
                    assertTrue(input.jump && input.sneak);
                    double x = input.moveStrafe * Math.cos(p) - input.moveForward * Math.sin(p);
                    double z = input.moveForward * Math.cos(p) + input.moveStrafe * Math.sin(p);
                    assertEquals(forward, x * Math.sin(a) - z * Math.cos(a), 1e-6);
                    assertEquals(-left, x * Math.cos(a) + z * Math.sin(a), 1e-6);
                }
            }
        }
    }

    @Test
    void rotationCannotBecomeAClickEvenOnReleaseOrAfterReturningToOrigin() {
        CameraDragGesture gesture = new CameraDragGesture();
        for (int scale = 1; scale <= 4; scale++) {
            for (int x = -9; x <= 9; x++) for (int y = -9; y <= 9; y++) {
                gesture.begin(100, 200, 3 * scale);
                boolean drag = x * x + y * y > 9;
                assertEquals(drag, gesture.move(100 + x * scale, 200 + y * scale));
                assertEquals(!drag, gesture.click());
                gesture.move(100, 200);
                assertEquals(!drag, gesture.click());
            }
        }
    }
}
