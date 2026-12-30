// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CameraSmoothingTest {

    @Test
    void elapsedTimeNotFrameCountControlsMotion() {
        double halfLife = .25;
        for (int fps : new int[] { 15, 30, 60, 144, 240 }) {
            double d = -20, angle = 179;
            float f = -20, fa = -179;
            for (int i = 0; i < fps; i++) {
                double dt = 1.0 / fps;
                d = CameraSmoothing.approach(d, 60.0, dt, halfLife);
                angle = CameraSmoothing.approachAngle(angle, -179.0, dt, halfLife);
                f = CameraSmoothing.approach(f, 60f, dt, halfLife);
                fa = CameraSmoothing.approachAngle(fa, 179f, dt, halfLife);
            }
            assertEquals(55, d, 1e-11);
            assertEquals(180.875, angle, 1e-11);
            assertEquals(55, f, 3e-5);
            assertEquals(-180.875, fa, .00015);
        }
        double value = CameraSmoothing.approach(0.0, 8.0, .013, .25);
        value = CameraSmoothing.approach(value, 8.0, .237, .25);
        assertEquals(4, value, 1e-12);
        assertEquals(4, CameraSmoothing.approach(value, 8.0, 0, .25), 1e-12);
    }

    @Test
    void handlesTheSeamAntipodesAndRepeatedTurns() {
        assertEquals(180, CameraSmoothing.approachAngle(179.0, -179.0, 1, 1));
        assertEquals(-180, CameraSmoothing.approachAngle(-179.0, 179.0, 1, 1));
        assertEquals(90, CameraSmoothing.approachAngle(0.0, -180.0, 1, 1));
        assertEquals(540, CameraSmoothing.approachAngle(539.0, -179.0, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> CameraSmoothing.approach(1.0, 2.0, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> CameraSmoothing.approach(1f, 2f, 1, 0));
    }
}
