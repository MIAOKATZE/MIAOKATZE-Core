// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.Random;

import net.minecraft.util.Vec3;

/** Project a spread half-angle onto the same viewport as the world camera. */
public final class ShotSpread {

    private ShotSpread() {}

    /** Sample an isotropic disk in the plane perpendicular to the look vector, including at either pole. */
    public static Vec3 direction(Vec3 look, Random random, double degrees) {
        double theta = random.nextDouble() * 2 * Math.PI;
        double radius = Math.tan(Math.toRadians(Math.min(89, degrees)))
            * Math.sqrt(random.nextDouble() * random.nextDouble());
        double a = radius * Math.cos(theta), b = radius * Math.sin(theta);
        double x = look.xCoord, y = look.yCoord, z = look.zCoord;
        double horizontal = Math.sqrt(x * x + z * z);
        double u = horizontal > 0 ? z / horizontal : 1, w = horizontal > 0 ? -x / horizontal : 0;
        return Vec3.createVectorHelper(x + a * u + b * y * w, y + b * horizontal, z + a * w - b * y * u)
            .normalize();
    }

    /** The same cone for a server shot and its projected HUD. Extra dispersion settles over three ticks. */
    public static double angle(float hip, float aim, float focus, float shotAge) {
        double weight = Math.max(0, Math.min(1, focus));
        return Math.min(89, (hip * (1 - weight) + aim * weight) * (1 + Math.max(0, 3 - shotAge) * .2));
    }

    public static double radius(double degrees, int height, float verticalFov) {
        return height * .5 * Math.tan(Math.toRadians(degrees)) / Math.tan(Math.toRadians(verticalFov * .5));
    }
}
