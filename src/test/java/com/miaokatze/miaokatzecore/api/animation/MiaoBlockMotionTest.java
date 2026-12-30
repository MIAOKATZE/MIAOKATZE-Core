// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.animation;

/** Standalone geometry contracts, including offset half-blocks and non-monotone playback. */
public final class MiaoBlockMotionTest {

    private static final double EPS = 1e-10;

    private MiaoBlockMotionTest() {}

    public static void main(String[] args) {
        pulse();
        absolutePose();
        bounds();
        obstructions();
        System.out.println("MiaoBlockMotionTest: PASS");
    }

    private static void pulse() {
        for (double time : new double[] { -1, 0, 4.7 / 6.35, 1, 2, Double.NaN }) {
            near(0, MiaoBlockMotion.pulse(time));
        }
        near(1, MiaoBlockMotion.pulse(4.7 / 3 / 6.35));
        near(.07, MiaoBlockMotion.pulse((4.7 + 1.65 / 2) / 6.35));
    }

    private static void absolutePose() {
        MiaoBlockMotion m = new MiaoBlockMotion(-1, 4, 6, 1, 5, 7);
        double[] vertex = { 12, 0, 0, 0, 34 };
        for (int i = 0; i < 20; i++) {
            check(m.sample(.75, 90, 5, 0));
            m.transform(1, 4.5, 6.5, vertex, 1);
            near(0, vertex[1]);
            near(4.25, vertex[2]);
            near(6.5, vertex[3]);
            check(m.sample(.25, -90, 0, 2));
            m.transform(0, 4.5, 7, vertex, 1);
            near(5.25, vertex[2]);
            near(6.5, vertex[3]);
            check(m.sample(.5, 60, 0, 0));
            near(5.5, m.maxY());
        }
        check(!m.sample(0, 45, 1, 1));
        m.transform(1, 5, 7, vertex, 1);
        near(12, vertex[0]);
        near(1, vertex[1]);
        near(5, vertex[2]);
        near(7, vertex[3]);
        near(34, vertex[4]);
        near(-1, m.minX());
        near(4, m.minY());
        near(6, m.minZ());
        check(!m.sample(-1, 45, 1, 1));
        near(0, m.lift());
    }

    private static void bounds() {
        MiaoBlockMotion m = new MiaoBlockMotion(11, -7, 27, 12, -6.5, 27.75);
        double[] p = new double[3];
        for (int angle = -180; angle <= 180; angle += 5) {
            check(m.sample(.375, angle, -3, 4));
            double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
            double[] min = { low, low, low }, max = { high, high, high };
            for (int i = 0; i < 8; i++) {
                m.transform(11 + (i & 1), -7 + (i & 2) * .25, 27 + (i & 4) * .1875, p, 0);
                double x = p[0] - 11.5, y = p[1] + 6.75 - .375, z = p[2] - 27.375;
                near(.5 * .5 + .25 * .25 + .375 * .375, x * x + y * y + z * z);
                for (int axis = 0; axis < 3; axis++) {
                    min[axis] = Math.min(min[axis], p[axis]);
                    max[axis] = Math.max(max[axis], p[axis]);
                }
            }
            near(min[0], m.minX());
            near(min[1], m.minY());
            near(min[2], m.minZ());
            near(max[0], m.maxX());
            near(max[1], m.maxY());
            near(max[2], m.maxZ());
        }
    }

    private static void obstructions() {
        MiaoBlockMotion m = new MiaoBlockMotion(0, 0, 0, 1, 1, 1);
        m.constrain(0, 0, 0, 1, 1, 1);
        m.constrain(1, 0, 0, 2, 1, 1);
        check(m.sample(.5, 30, 1, 0) && m.maxX() > 1);
        m.constrain(1, 0, 0, 2, 2, 1);
        check(m.sample(.5, 30, 1, 0));
        near(1, m.maxX());
        check(m.sample(.5, 30, 0, 1) && m.maxZ() > 1);
        m.constrain(0, 1, -1, 1, 2, -.05);
        m.constrain(.75, 1.625, .75, 1.25, 2, 1.25);
        m.constrain(0, 2, 0, 1, 3, 1);
        for (int i = 1; i <= 100; i++) {
            check(m.sample(i / 100D, i % 2 == 0 ? 60 : -60, 0, 1));
            check(m.minZ() >= -.05 - EPS && m.maxY() <= 1.625 + EPS);
            near(Math.min(.625, i / 100D), m.lift());
        }
        m.constrain(0, 1, 0, 1, 2, 1);
        check(!m.sample(.5, 20, -1, 1));
        near(1, m.maxY());
        near(0, m.minZ());
    }

    private static void near(double expected, double actual) {
        if (!(Math.abs(expected - actual) <= EPS)) throw new AssertionError(expected + " != " + actual);
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }
}
