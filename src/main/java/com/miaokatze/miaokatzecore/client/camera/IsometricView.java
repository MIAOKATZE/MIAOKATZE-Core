// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.OrthographicMove;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;

/** Per-session composition. The camera never substitutes its anchor for the player's position. */
final class IsometricView {

    static final double MIN_PITCH = 15, MAX_PITCH = 90;
    static final double MIN_SCALE = 4, DEFAULT_SCALE = 16, MAX_SCALE = 128;
    private static final double ISO_PITCH = Math.toDegrees(Math.atan(1 / Math.sqrt(2)));
    private static final long PRESET_TIME = 220_000_000L, ZOOM_TIME = 140_000_000L;

    private final double entryYaw;
    private boolean following;
    private CameraPose pose;
    private double scale = DEFAULT_SCALE;
    private OrthographicMove move;
    private long sampledAt;
    private WorldCameras.View displayed;
    private int width, height;
    private double displayedScale;

    IsometricView(double playerYaw, boolean follow) {
        entryYaw = diagonal(playerYaw + 180);
        following = follow;
        pose = new CameraPose(0, 0, 0, entryYaw, ISO_PITCH);
    }

    double yaw() {
        return pose.yawDegrees();
    }

    boolean moving() {
        return move != null;
    }

    boolean following() {
        return following;
    }

    void follow(boolean enabled) {
        if (following == enabled) return;
        move = null;
        following = enabled;
    }

    void focus() {
        follow(true);
    }

    void reset() {
        focus();
        preset(entryYaw, ISO_PITCH, DEFAULT_SCALE);
    }

    private static double diagonal(double yaw) {
        return 90 * Math.floor(yaw / 90) + 45;
    }

    void home() {
        preset(diagonal(yaw()), ISO_PITCH, scale);
    }

    void top() {
        // Break diagonal ties towards the lower cardinal so Home/End cannot walk around the compass.
        preset(90 * Math.ceil((yaw() - 45) / 90), MAX_PITCH, scale);
    }

    private void preset(double yaw, double pitch, double targetScale) {
        CameraPose target = new CameraPose(pose.anchorX(), pose.anchorY(), pose.anchorZ(), yaw, pitch);
        move = OrthographicMove.frame(pose, scale, target, targetScale, sampledAt, PRESET_TIME);
    }

    void panWorld(double dx, double dy, double dz) {
        if (dx == 0 && dy == 0 && dz == 0) return;
        move = null;
        following = false;
        pose = new CameraPose(
            pose.anchorX() + dx,
            pose.anchorY() + dy,
            pose.anchorZ() + dz,
            yaw(),
            pose.pitchDegrees());
    }

    void rotate(double yawDelta, double pitchDelta) {
        move = null;
        double pitch = Math.max(MIN_PITCH, Math.min(MAX_PITCH, pose.pitchDegrees() + pitchDelta));
        pose = new CameraPose(pose.anchorX(), pose.anchorY(), pose.anchorZ(), yaw() + yawDelta, pitch);
    }

    void zoom(double factor) {
        zoomAt(factor, null, 0, 0);
    }

    void zoomAt(double factor, CameraFrame frame, int pixelX, int pixelY) {
        if (!(factor > 0) || !Double.isFinite(factor) || factor == 1) return;
        double base = move == null ? scale : move.targetScale();
        double target = Math.max(MIN_SCALE, Math.min(MAX_SCALE, base * factor));
        if (target == base) return;
        // Detached views zoom about the cursor. Follow mode always keeps the player centered.
        move = following || frame == null ? OrthographicMove.frame(pose, scale, pose, target, sampledAt, ZOOM_TIME)
            : OrthographicMove.zoom(
                frame.basis(),
                frame.projection(),
                2 * (pixelX + .5) / frame.displayWidth() - 1,
                2 * (pixelY + .5) / frame.displayHeight() - 1,
                scale,
                target,
                sampledAt,
                ZOOM_TIME);
    }

    WorldCameras.View sample(double x, double y, double z, int width, int height, long now, boolean smooth) {
        CameraPose previous = pose;
        if (move != null) {
            long time = smooth ? now : sampledAt + PRESET_TIME;
            pose = move.pose(time);
            scale = move.scale(time);
            if (move.complete(time)) move = null;
        }
        if (displayed == null || following) {
            if (smooth && displayed != null) {
                double dx = x - previous.anchorX(), dy = y - previous.anchorY(), dz = z - previous.anchorZ();
                double distanceSquared = dx * dx + dy * dy + dz * dz;
                // Settle exactly at rest, and snap all axes together on teleport.
                if (distanceSquared >= 1e-6 && distanceSquared <= 16 * 16) {
                    double remaining = CameraSmoothing.approach(1.0, 0.0, Math.max(0, now - sampledAt), 45_000_000);
                    x -= dx * remaining;
                    y -= dy * remaining;
                    z -= dz * remaining;
                }
            }
            if (x != pose.anchorX() || y != pose.anchorY() || z != pose.anchorZ())
                pose = new CameraPose(x, y, z, yaw(), pose.pitchDegrees());
        }
        sampledAt = now;
        if (displayed == null || width != this.width || height != this.height || scale != displayedScale) {
            this.width = width;
            this.height = height;
            displayedScale = scale;
            displayed = new WorldCameras.View(pose, OrthographicProjection.scaled(width, height, scale, 256), false);
        } else if (pose != displayed.pose) displayed = new WorldCameras.View(pose, displayed.projection, false);
        return displayed;
    }
}
