// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

/** Server tick clock with fractional cadence. An idle gun cannot bank missed shots. */
public final class ShotClock {

    private double due;
    private double residual;

    public ShotClock(double earliest) {
        due = finite(earliest);
    }

    public static double interval(double rpm) {
        if (finite(rpm) <= 0) throw new IllegalArgumentException("rpm");
        return Math.max(1, finite(1200 / rpm));
    }

    public boolean ready(long tick) {
        return tick + 1e-9 >= due;
    }

    public double nextShot() {
        return due;
    }

    public void delayUntil(double earliest) {
        if (finite(earliest) > due) {
            due = earliest;
            residual = 0;
        }
    }

    /** Commit a paid shot. Preserve sub-tick phase while the trigger is serviced on the first eligible tick. */
    public void advance(long tick, double interval) {
        if (finite(interval) < 1) throw new IllegalArgumentException("interval");
        if (!ready(tick)) throw new IllegalStateException("Shot on cooldown");
        if (tick - due >= 1) delayUntil(tick);
        double increment = interval + residual;
        double updated = finite(due + increment);
        residual = increment - (updated - due);
        due = updated;
    }

    private static double finite(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite shot time");
        return value;
    }
}
