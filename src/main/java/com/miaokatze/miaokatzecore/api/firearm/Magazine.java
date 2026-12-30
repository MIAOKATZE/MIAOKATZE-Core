// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.Objects;

/**
 * Counts paid ammunition only. The chamber occupies its own space, so a topped-up magazine can carry one extra round.
 * The caller owns reserve inventory, reload timing and persistence.
 */
public final class Magazine {

    public enum Bolt {
        OPEN,
        CLOSED,
        MANUAL
    }

    private final int capacity;
    private int rounds;
    private boolean ready;

    public Magazine(int capacity, int rounds, boolean chambered) {
        if (capacity < 1 || capacity == Integer.MAX_VALUE) throw new IllegalArgumentException("capacity");
        this.capacity = capacity;
        this.rounds = Math.min(capacity, Math.max(0, rounds));
        ready = chambered;
    }

    public int magazine() {
        return rounds;
    }

    public boolean chamber() {
        return ready;
    }

    public int total() {
        return ready ? rounds + 1 : rounds;
    }

    public int missing() {
        return capacity - rounds;
    }

    /** Returns the number actually accepted. */
    public int load(int supplied) {
        if (supplied < 0) throw new IllegalArgumentException("negative supply");
        int count = Math.min(missing(), supplied);
        rounds += count;
        return count;
    }

    public boolean chamberRound() {
        if (ready || rounds == 0) return false;
        rounds--;
        ready = true;
        return true;
    }

    /** Return a live round to the magazine, failing atomically if it is already full. */
    public void openChamber() {
        if (!ready) return;
        if (missing() == 0) throw new IllegalStateException("Magazine full");
        rounds++;
        ready = false;
    }

    public boolean fire(Bolt bolt) {
        switch (Objects.requireNonNull(bolt, "bolt")) {
            case OPEN:
                if (rounds == 0) return false;
                rounds--;
                return true;
            case MANUAL:
                boolean fired = ready;
                ready = false;
                return fired;
            case CLOSED:
                if (total() == 0) return false;
                int remaining = total() - 1;
                ready = remaining > 0;
                rounds = ready ? remaining - 1 : 0;
                return true;
            default:
                throw new AssertionError(bolt);
        }
    }
}
