// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import java.nio.FloatBuffer;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;

/** The same lens path is traversable in either direction without a world or a graphics context. */
final class CameraLensContracts {

    private static final int STEPS = 100;

    private CameraLensContracts() {}

    static void run() {
        OrthographicProjection end = OrthographicProjection.scaled(960, 540, 12, 256);
        CameraPose target = new CameraPose(-22.5, 71, .25, 45, 35.26439);
        for (int yaw = -720; yaw <= 720; yaw += 15) {
            for (int pitch : new int[] { -90, 0, 90 }) {
                CameraPose eye = new CameraPose(target.anchorX(), target.anchorY(), target.anchorZ(), yaw, pitch);
                roundTrip(eye, target, end);
            }
        }
        trackCenteredSubject();
    }

    private static void roundTrip(CameraPose eye, CameraPose target, OrthographicProjection end) {
        CameraLens enter = new CameraLens(eye, 70);
        WorldCameras.View[] path = new WorldCameras.View[STEPS + 1];
        float[][] matrices = new float[STEPS + 1][16];
        double previousSlope = Double.POSITIVE_INFINITY;
        double previousY = eye.anchorY();
        for (int i = 0; i <= STEPS; i++) {
            WorldCameras.View frame = enter.sample(i / (double) STEPS, target, end);
            path[i] = frame;
            enter.lens()
                .get(matrices[i]);
            float[] matrix = matrices[i];
            CameraBasis basis = new CameraBasis(frame.pose);
            OrthographicProjection view = frame.projection;
            double eyeY = frame.pose.anchorY() - view.depthOffset() * basis.forwardY();
            if (eyeY + 1e-9 < previousY) throw new AssertionError("camera dipped at " + i);
            previousY = eyeY;
            double slope = -matrix[11], base = matrix[15];
            if (slope > previousSlope || slope < 0) throw new AssertionError("perspective reversed at " + i);
            previousSlope = slope;
            near(1, base + slope * view.depthOffset());
            near(1, matrix[0] * view.halfWidth());
            near(1, matrix[5] * view.halfHeight());
            for (double depth : new double[] { view.near(), view.far() }) {
                near(depth == view.near() ? -1 : 1, (matrix[14] - depth * matrix[10]) / (base + depth * slope));
            }
            if (i == 0) {
                near(eye.anchorX(), frame.pose.anchorX() - view.depthOffset() * basis.forwardX());
                near(eye.anchorY(), eyeY);
                near(eye.anchorZ(), frame.pose.anchorZ() - view.depthOffset() * basis.forwardZ());
                near(0, turn(eye.yawDegrees(), frame.pose.yawDegrees()));
                near(eye.pitchDegrees(), frame.pose.pitchDegrees());
                near(Math.tan(Math.toRadians(35)), view.halfHeight() / view.depthOffset());
            }
            if (i == STEPS) {
                near(0, slope);
                sameView(new WorldCameras.View(target, end, true), frame);
            }
        }

        // An exit can begin with a fresh lens. Measure actual rotation travelled, including across the yaw seam.
        CameraLens exit = new CameraLens(eye, 70);
        double previousYaw = target.yawDegrees(), distance = 0;
        for (int i = STEPS; i >= 0; i--) {
            WorldCameras.View frame = exit.sample(i / (double) STEPS, target, end);
            sameView(path[i], frame);
            FloatBuffer matrix = exit.lens();
            for (int j = 0; j < 16; j++) near(matrices[i][j], matrix.get(j));
            distance += Math.abs(turn(previousYaw, frame.pose.yawDegrees()));
            previousYaw = frame.pose.yawDegrees();
        }
        near(Math.abs(turn(target.yawDegrees(), eye.yawDegrees())), distance);
    }

    private static void sameView(WorldCameras.View a, WorldCameras.View b) {
        near(a.pose.anchorX(), b.pose.anchorX());
        near(a.pose.anchorY(), b.pose.anchorY());
        near(a.pose.anchorZ(), b.pose.anchorZ());
        near(0, turn(a.pose.yawDegrees(), b.pose.yawDegrees()));
        near(a.pose.pitchDegrees(), b.pose.pitchDegrees());
        near(a.projection.halfWidth(), b.projection.halfWidth());
        near(a.projection.halfHeight(), b.projection.halfHeight());
        near(a.projection.depthOffset(), b.projection.depthOffset());
        near(a.projection.near(), b.projection.near());
        near(a.projection.far(), b.projection.far());
    }

    private static void trackCenteredSubject() {
        double yaw = 360 - Math.toDegrees(Math.atan2(15, 33));
        double pitch = Math.toDegrees(Math.atan2(5.12, Math.hypot(15, 33)));
        CameraPose eye = new CameraPose(15, 6.62, 33, yaw, pitch);
        CameraPose target = new CameraPose(0, 0, 0, 315, 35.26439);
        // A 33 x 24 x 13 subject occupies 60% of the final viewport height.
        OrthographicProjection end = OrthographicProjection.scaled(640, 360, 5.628614717782165, 256);
        CameraLens lens = new CameraLens(eye, 70);
        for (int i = 0; i <= STEPS; i++) {
            WorldCameras.View view = lens.sample(i / (double) STEPS, target, end);
            FloatBuffer matrix = lens.lens();
            CameraBasis basis = new CameraBasis(view.pose);
            for (int corner = 0; corner < 8; corner++) {
                double x = ((corner & 1) == 0 ? -16.5 : 16.5) - view.pose.anchorX();
                double y = ((corner & 2) == 0 ? -12 : 12) - view.pose.anchorY();
                double z = ((corner & 4) == 0 ? -6.5 : 6.5) - view.pose.anchorZ();
                double depth = view.projection.depthOffset() + x * basis.forwardX()
                    + y * basis.forwardY()
                    + z * basis.forwardZ();
                double w = matrix.get(15) - matrix.get(11) * depth;
                double up = x * basis.upX() + y * basis.upY() + z * basis.upZ();
                if (!(Math.abs(up * matrix.get(5)) <= w)) throw new AssertionError("cropped subject at " + i);
            }
        }
    }

    private static double turn(double from, double to) {
        return Math.IEEEremainder(to - from, 360);
    }

    private static void near(double expected, double actual) {
        if (!(Math.abs(expected - actual) < .00001)) throw new AssertionError(expected + " != " + actual);
    }
}
