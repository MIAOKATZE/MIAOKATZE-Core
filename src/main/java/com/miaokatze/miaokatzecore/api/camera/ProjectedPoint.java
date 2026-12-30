// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.camera;

/** Normalized device coordinates. Visible points are in [-1, 1] on all three axes; Y points upward. */
public final class ProjectedPoint {

    private final double ndcX, ndcY, ndcZ;

    public ProjectedPoint(double ndcX, double ndcY, double ndcZ) {
        this.ndcX = CameraNumbers.finite(ndcX, "ndcX");
        this.ndcY = CameraNumbers.finite(ndcY, "ndcY");
        this.ndcZ = CameraNumbers.finite(ndcZ, "ndcZ");
    }

    public double ndcX() {
        return ndcX;
    }

    public double ndcY() {
        return ndcY;
    }

    public double ndcZ() {
        return ndcZ;
    }
}
