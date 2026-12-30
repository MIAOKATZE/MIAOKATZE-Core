// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.camera;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BoxFaceSnapTest {

    @Test
    void eachAxisSnapsOnlyWhileTransverseIntervalsOverlap() {
        for (int axis = 0; axis < 3; axis++) {
            for (int side : new int[] { -1, 1 }) {
                BoxFaceSnap snap = new BoxFaceSnap(axis);
                double[][] moving = { { -1, -1, -1, 1, 1, 1 } }, fixed = { { -1, -1, -1, 1, 1, 1 } };
                fixed[0][axis] += side * 6;
                fixed[0][axis + 3] += side * 6;
                double[] delta = new double[3];
                delta[axis] = side * 3.4;
                assertEquals(side * 4, snap.resolve(delta, true, moving, fixed, 9, 0));
                assertEquals(side * 5, snap.coordinate());
                delta[axis] = side * 3;
                assertEquals(side * 4, snap.resolve(delta, true, moving, fixed, 9, 0));
                delta[(axis + 1) % 3] = 2;
                assertEquals(side * 3, snap.resolve(delta, true, moving, fixed, 9, 0));
                assertFalse(snap.active());
                assertThrows(IllegalStateException.class, snap::coordinate);
            }
        }
    }

    @Test
    void facesWinGridTiesAndDisablingReleasesTheLock() {
        BoxFaceSnap snap = new BoxFaceSnap(0);
        double[][] moving = { { -9, 0, 0, -5, 1, 1 } }, fixed = { { -11, 0, 0, -7, 1, 1 } };
        double[] delta = { -6.5, 0, 0 };
        assertEquals(-6, snap.resolve(delta, true, moving, fixed, 5, 16));
        assertEquals(-11, snap.coordinate());
        assertEquals(-6, snap.resolve(delta, false, moving, fixed, 5, 16));
        assertFalse(snap.active());
        double[][] none = {};
        assertEquals(-7, snap.resolve(delta, true, moving, none, 5, 16));
        assertEquals(-16, snap.coordinate());
        assertEquals(-6, snap.resolve(delta, true, moving, none, 5, 0));
        assertFalse(snap.active());
    }
}
