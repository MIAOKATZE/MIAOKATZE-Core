// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.Objects;

/**
 * Input latch for a single held weapon. Duplicate press packets renew the hold but never grant shots.
 * Check wantsShot(), timing and ammunition before calling paid(). No tick loop or network dependency.
 */
public final class Trigger {

    private final FireMode mode;
    private final int series;
    private final boolean interruptible;
    private long observed;
    private boolean down;
    private int budget;

    public Trigger(FireMode mode, int burstCount, boolean requireHold) {
        this.mode = Objects.requireNonNull(mode);
        if (burstCount < 1) throw new IllegalArgumentException("burstCount");
        series = mode == FireMode.BURST ? burstCount : 1;
        interruptible = mode == FireMode.BURST && requireHold;
    }

    public FireMode mode() {
        return mode;
    }

    /** A press during a mechanical action can hold the button without queuing a semi or burst tap. */
    public void press(long tick, boolean armed) {
        observed = tick;
        if (down) return;
        down = true;
        if (armed && mode != FireMode.AUTO && (interruptible || budget == 0)) budget = series;
    }

    public void heartbeat(long tick) {
        if (down) observed = tick;
    }

    public boolean stale(long tick, int graceTicks) {
        if (graceTicks < 0) throw new IllegalArgumentException("graceTicks");
        return down && tick - observed > graceTicks;
    }

    /** A ready press and release between ticks still qualify as a single tap on a held burst. */
    public void release(double nextEligibleTick) {
        if (down && interruptible) budget = budget == series && observed + 1.0 >= nextEligibleTick ? 1 : 0;
        down = false;
    }

    public boolean held() {
        return down;
    }

    public boolean wantsShot() {
        return mode == FireMode.AUTO ? down : budget > 0;
    }

    /** Consume one authorized shot. Returns true if more rounds remain in this burst. */
    public boolean paid() {
        if (!wantsShot()) throw new IllegalStateException("No pending shot");
        if (budget > 0) budget--;
        return budget > 0;
    }

    /** Dry fire discards queued rounds but keeps the physical button state. */
    public void discard() {
        budget = 0;
    }

    public void cancel() {
        down = false;
        budget = 0;
    }
}
