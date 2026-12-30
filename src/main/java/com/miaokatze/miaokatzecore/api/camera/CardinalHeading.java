// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.camera;

/** Four-way heading with a symmetric margin around the diagonals. Positive ties turn clockwise. */
public final class CardinalHeading {

    private final double margin;
    private double heading = Double.NaN;

    public CardinalHeading(double marginDegrees) {
        margin = CameraNumbers.finite(marginDegrees, "marginDegrees");
        if (margin < 0 || margin >= 45) throw new IllegalArgumentException("marginDegrees");
    }

    public void reset() {
        heading = Double.NaN;
    }

    public double update(double degrees) {
        double angle = CameraNumbers.finite(degrees, "degrees") % 360;
        if (Double.isNaN(heading) || Math.abs(Math.IEEEremainder(angle - heading, 360)) > 45 + margin) {
            heading = Math.floorMod((int) Math.floor((angle + 45) / 90), 4) * 90;
        }
        return heading;
    }
}
