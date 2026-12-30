// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera;

import net.minecraft.util.MathHelper;

/** Stateless camera follow. Elapsed time and half-life use the same units, e.g. seconds. */
public final class CameraSmoothing {

    private CameraSmoothing() {}

    /** Half the error remains after one half-life, irrespective of frame rate. */
    public static double approach(double current, double target, double dt, double halfLife) {
        double a = fraction(dt, halfLife);
        return current == target ? current : current * (1 - a) + target * a;
    }

    public static float approach(float current, float target, double dt, double halfLife) {
        return (float) approach((double) current, target, dt, halfLife);
    }

    /** Follows the shortest arc in degrees. Output stays continuous across +/-180; an exact tie turns positive. */
    public static double approachAngle(double current, double target, double dt, double halfLife) {
        double delta = -MathHelper.wrapAngleTo180_double(current % 360 - target % 360);
        return current + delta * fraction(dt, halfLife);
    }

    public static float approachAngle(float current, float target, double dt, double halfLife) {
        return (float) approachAngle((double) current, target, dt, halfLife);
    }

    private static double fraction(double dt, double halfLife) {
        if (!(dt >= 0 && Double.isFinite(dt) && halfLife > 0 && Double.isFinite(halfLife)))
            throw new IllegalArgumentException("Expected finite dt >= 0 and halfLife > 0");
        return -Math.expm1(-Math.log(2) * (dt / halfLife));
    }
}
