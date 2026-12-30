// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.camera;

/** Time-based interpolation between orthographic views. Sample from the last presented pose on interruption. */
public final class OrthographicMove {

    private final CameraPose from, to;
    private final double initialScale, finalScale;
    private final long start, duration;
    private final AngleTransition yaw;
    private final boolean anchored;

    private OrthographicMove(CameraPose from, double initialScale, CameraPose to, double finalScale, long start,
        long duration, boolean anchored) {
        if (duration <= 0) throw new IllegalArgumentException("duration");
        this.from = from;
        this.to = to;
        this.initialScale = CameraNumbers.positive(initialScale, "initialScale");
        this.finalScale = CameraNumbers.positive(finalScale, "finalScale");
        this.start = start;
        this.duration = duration;
        this.anchored = anchored;
        yaw = new AngleTransition(from.yawDegrees());
        yaw.transitionTo(to.yawDegrees(), start, duration);
    }

    public static OrthographicMove frame(CameraPose from, double initialScale, CameraPose to, double finalScale,
        long startNanos, long durationNanos) {
        return new OrthographicMove(from, initialScale, to, finalScale, startNanos, durationNanos, false);
    }

    /** NDC origin at center, positive Y upward. Every world point on the original ray stays under the cursor. */
    public static OrthographicMove zoom(CameraBasis basis, OrthographicProjection projection, double ndcX, double ndcY,
        double initialScale, double finalScale, long startNanos, long durationNanos) {
        CameraPose pose = basis.pose();
        double change = 1 - initialScale / CameraNumbers.positive(finalScale, "finalScale");
        double dx = ndcX * projection.halfWidth() * change;
        double dy = ndcY * projection.halfHeight() * change;
        CameraPose end = new CameraPose(
            pose.anchorX() + basis.screenDeltaX(dx, dy),
            pose.anchorY() + basis.screenDeltaY(dx, dy),
            pose.anchorZ() + basis.screenDeltaZ(dx, dy),
            pose.yawDegrees(),
            pose.pitchDegrees());
        return new OrthographicMove(pose, initialScale, end, finalScale, startNanos, durationNanos, true);
    }

    public boolean complete(long nowNanos) {
        return nowNanos - start >= duration;
    }

    public double targetScale() {
        return finalScale;
    }

    private double fraction(long now) {
        double t = Math.max(0, Math.min(1, (double) (now - start) / duration));
        // Wheel input should respond immediately, even when several notches interrupt one another.
        return anchored ? 1 - (1 - t) * (1 - t) * (1 - t) : t * t * (3 - 2 * t);
    }

    public double scale(long nowNanos) {
        if (complete(nowNanos)) return finalScale;
        double t = fraction(nowNanos);
        // Interpolate visible extents, not magnification, so the translation tracks the same point at every frame.
        return anchored ? 1 / ((1 - t) / initialScale + t / finalScale)
            : initialScale * Math.pow(finalScale / initialScale, t);
    }

    public CameraPose pose(long nowNanos) {
        if (complete(nowNanos)) return to;
        double t = fraction(nowNanos);
        return new CameraPose(
            from.anchorX() + t * (to.anchorX() - from.anchorX()),
            from.anchorY() + t * (to.anchorY() - from.anchorY()),
            from.anchorZ() + t * (to.anchorZ() - from.anchorZ()),
            yaw.sample(nowNanos),
            from.pitchDegrees() + t * (to.pitchDegrees() - from.pitchDegrees()));
    }
}
