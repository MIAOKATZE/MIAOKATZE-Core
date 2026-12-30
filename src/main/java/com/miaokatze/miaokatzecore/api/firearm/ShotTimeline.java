// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

import java.util.ArrayList;
import java.util.List;

/**
 * Overlapping, one-shot envelopes for one weapon. Each accepted trigger starts a new envelope.
 * Use one monotonic nanosecond clock for all calls. The owning thread can sample a frame repeatedly.
 * Clear on world, owner or weapon changes. Contains no game objects or rendering dependencies.
 */
public final class ShotTimeline {

    @FunctionalInterface
    public interface Visitor {

        void accept(float seconds, boolean lastRound);
    }

    private static final class Pulse {

        long origin, duration;
        boolean last;

        boolean finished(long now) {
            return duration == 0 || now - origin > duration;
        }
    }

    // Stable slots keep the order of floating point accumulation independent of the number of render passes.
    private final List<Pulse> slots = new ArrayList<>();
    private Pulse newest;
    private long trigger;
    private boolean started;
    private int extent;

    /** Missing animation still starts the procedural response. Finite positive clips include their last key. */
    public void add(long now, float seconds, boolean last) {
        trigger = now;
        started = true;
        newest = null;
        long length = duration(seconds);
        if (length == 0) return;
        int slot = 0;
        while (slot < extent && !slots.get(slot)
            .finished(now)) slot++;
        if (slot == slots.size()) slots.add(new Pulse());
        extent = Math.max(extent, slot + 1);
        newest = slots.get(slot);
        newest.origin = now;
        newest.duration = length;
        newest.last = last;
    }

    /** The ammunition receipt can follow the trigger. Only the newest active clip may be retimed. */
    public void markLatestLast(float seconds) {
        long length = duration(seconds);
        if (newest != null && length != 0) {
            newest.last = true;
            newest.duration = length;
        }
    }

    public void markLatestLast() {
        if (newest != null) newest.last = true;
    }

    private static long duration(float seconds) {
        return seconds > 0 && Float.isFinite(seconds) ? Math.max(1, Math.round(seconds * 1e9)) : 0;
    }

    public float latestAge(long now) {
        long delta = now - trigger;
        return started && delta >= 0 ? (float) (delta * 1e-9) : Float.POSITIVE_INFINITY;
    }

    /** A visitor consumes each active clip once per call. It must not edit this timeline. */
    public void sample(long now, Visitor visitor) {
        int end = 0;
        for (int i = 0; i < extent; i++) {
            Pulse pulse = slots.get(i);
            if (pulse.finished(now)) {
                if (newest == pulse) newest = null;
                pulse.duration = 0;
                continue;
            }
            end = i + 1;
            long age = now - pulse.origin;
            if (age >= 0) visitor.accept((float) (age * 1e-9), pulse.last);
        }
        extent = end;
    }

    public void clear() {
        newest = null;
        started = false;
        extent = 0;
    }
}
