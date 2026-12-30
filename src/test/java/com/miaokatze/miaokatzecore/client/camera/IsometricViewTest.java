// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.CameraRay;
import com.miaokatze.miaokatzecore.api.camera.HeightSlice;
import com.miaokatze.miaokatzecore.api.camera.ProjectedPoint;

class IsometricViewTest {

    @Test
    void presetsDoNotWalkAroundTheCompassOrChangeMagnification() {
        for (int yaw = -720; yaw <= 720; yaw += 15) {
            IsometricView camera = new IsometricView(yaw, true);
            WorldCameras.View start = sample(camera, 0, false);
            CameraBasis basis = new CameraBasis(start.pose);
            assertEquals(Math.abs(basis.forwardX()), Math.abs(basis.forwardY()), 1e-12);
            assertEquals(Math.abs(basis.forwardZ()), Math.abs(basis.forwardY()), 1e-12);
            assertTrue(Math.abs(start.pose.yawDegrees() - (yaw + 180)) <= 45);
            assertFalse(start.anchorDriven);
            camera.top();
            assertEquals(90, sample(camera, 1, false).pose.pitchDegrees());
            camera.home();
            WorldCameras.View home = sample(camera, 2, false);
            assertEquals(start.pose.yawDegrees(), home.pose.yawDegrees());
            assertEquals(start.pose.pitchDegrees(), home.pose.pitchDegrees());
            assertSame(start.projection, home.projection);
            assertSame(home, sample(camera, 3, true));
        }
    }

    @Test
    void panDetachesAndFocusFollowsWithoutUndoingRotation() {
        IsometricView camera = new IsometricView(0, true);
        sample(camera, 0, false);
        camera.panWorld(0, 0, 0);
        assertTrue(camera.following());
        camera.panWorld(5, 2, -6);
        camera.rotate(27, -500);
        assertFalse(camera.following());
        CameraPose detached = camera.sample(50, 60, 70, 640, 360, 1, false).pose;
        assertEquals(6, detached.anchorX());
        assertEquals(4, detached.anchorY());
        assertEquals(-3, detached.anchorZ());
        assertEquals(IsometricView.MIN_PITCH, detached.pitchDegrees());
        camera.focus();
        assertTrue(camera.following());
        CameraPose focused = sample(camera, 2, false).pose;
        assertEquals(1, focused.anchorX());
        assertEquals(2, focused.anchorY());
        assertEquals(3, focused.anchorZ());
        assertEquals(detached.yawDegrees(), camera.yaw());
    }

    @Test
    void activeFollowContinuesThroughPresetsAtAnyFrameRate() {
        for (int frames : new int[] { 1, 2, 4, 8 }) {
            IsometricView camera = new IsometricView(90, true);
            sample(camera, 0, true);
            camera.top();
            for (int i = 1; i <= frames; i++) camera.sample(5, 2, 3, 640, 360, i * 90_000_000L / frames, true);
            assertTrue(camera.moving());
            assertEquals(4, camera.sample(5, 2, 3, 640, 360, 90_000_000L, true).pose.anchorX(), 1e-12);
            assertEquals(90, sample(camera, 250_000_000L, true).pose.pitchDegrees());
            assertFalse(camera.moving());
        }
    }

    @Test
    void teleportsRecenterAllAxesTogetherAndStopUpdatingAtRest() {
        IsometricView camera = new IsometricView(30, true);
        sample(camera, 0, true);
        WorldCameras.View teleported = camera.sample(18, 3, 4, 640, 360, 1, true);
        assertEquals(18, teleported.pose.anchorX());
        assertEquals(3, teleported.pose.anchorY());
        assertEquals(4, teleported.pose.anchorZ());
        assertSame(teleported, camera.sample(18, 3, 4, 640, 360, 2, true));
    }

    @Test
    void detachedZoomKeepsTheWorldPointUnderTheCursorAcrossWheelBursts() {
        IsometricView camera = new IsometricView(25, false);
        WorldCameras.View start = sample(camera, 0, true);
        HeightSlice none = HeightSlice.disabled();
        CameraFrame frame = new CameraFrame(
            "test:iso",
            1,
            start.pose,
            start.projection,
            1280,
            720,
            640,
            360,
            1,
            0,
            none,
            none,
            none,
            SliceState.DISABLED,
            true);
        CameraRay ray = frame.ray(150.5, 250.5);
        camera.zoomAt(1.5, frame, 150, 250);
        camera.zoomAt(2, frame, 150, 250);
        for (long time = 0; time <= 160_000_000L; time += 20_000_000L) {
            WorldCameras.View view = sample(camera, time, true);
            ProjectedPoint point = new CameraBasis(view.pose)
                .project(view.projection, ray.originX(), ray.originY(), ray.originZ());
            assertEquals(2 * 150.5 / 1280 - 1, point.ndcX(), 1e-12);
            assertEquals(2 * 250.5 / 720 - 1, point.ndcY(), 1e-12);
        }
        assertEquals(start.projection.halfWidth() / 3, sample(camera, 200_000_000L, true).projection.halfWidth());
        camera.reset();
        assertTrue(camera.following());
        assertEquals(start.projection.halfWidth(), sample(camera, 210_000_000L, false).projection.halfWidth());
    }

    private static WorldCameras.View sample(IsometricView camera, long now, boolean smooth) {
        return camera.sample(1, 2, 3, 640, 360, now, smooth);
    }
}
