// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import com.miaokatze.miaokatzecore.api.camera.HeightSlice;

/** Narrow requests to the consumer's existing camera state. Core retains no second navigation state. */
public interface CameraControls {

    CameraControls NONE = new CameraControls() {};

    default boolean supports(CameraControl control) {
        return false;
    }

    default void panWorld(double dx, double dy, double dz) {}

    default void rotate(double yawDeltaDegrees, double pitchDeltaDegrees) {}

    default void zoom(double factor) {}

    /** Wheel gesture at a bottom-left framebuffer pixel. Older consumers still zoom about the center. */
    default void zoomAt(double factor, CameraFrame frame, int pixelX, int pixelY) {
        zoom(factor);
    }

    default void resetView() {}

    default void requestSlice(HeightSlice slice) {}

    /** Explicit opt-in keeps the existing toolbar unchanged for legacy sources. */
    default boolean supportsAutomatic() {
        return false;
    }

    default void toggleAutomatic() {}

    /** The shared gear is independent of both the camera panel and the manual X-ray strip. */
    default boolean supportsSettings() {
        return false;
    }

    default void openSettings() {}
}
