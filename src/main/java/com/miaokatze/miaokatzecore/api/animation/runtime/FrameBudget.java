// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.animation.runtime;

/**
 * Render-thread admission for preparation attempts. Rejections include retries. One foreground slot is
 * protected even when background work arrives first. A denied background request earns one protected
 * slot next frame. With a single slot the lanes take turns under contention.
 */
public final class FrameBudget {

    private final int capacity;
    private long frame;
    private int used;
    private int deferred;
    private boolean foregroundUsed;
    private boolean backgroundUsed;
    private boolean backgroundReserved;
    private boolean backgroundWaiting;

    public FrameBudget(int capacity) {
        if (capacity < 0) throw new IllegalArgumentException("capacity");
        this.capacity = capacity;
    }

    /** Accept increasing render IDs starting at zero. Nested passes cannot replenish this budget. */
    public void begin(long frame) {
        if (frame <= this.frame) return;
        backgroundReserved = frame == this.frame + 1 && backgroundWaiting && (capacity > 1 || !backgroundUsed);
        this.frame = frame;
        used = deferred = 0;
        foregroundUsed = backgroundUsed = backgroundWaiting = false;
    }

    public boolean tryAcquire(boolean background) {
        boolean protectLast = background ? !foregroundUsed && (capacity > 1 || !backgroundReserved)
            : backgroundReserved && !backgroundUsed;
        if (used == capacity || (used == capacity - 1 && protectLast)) {
            deferred++;
            if (background) backgroundWaiting = true;
            return false;
        }
        used++;
        if (background) backgroundUsed = true;
        else foregroundUsed = true;
        return true;
    }

    public int used() {
        return used;
    }

    public int deferred() {
        return deferred;
    }
}
