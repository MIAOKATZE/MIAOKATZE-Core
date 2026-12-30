// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.firearm;

/**
 * A second-order response for aim weights and angular fields of view. One instance per independent
 * channel. Observations are held between samples. The next position is cached so a second pass at the
 * same timestamp can replace the target without moving the camera again.
 */
public final class AimResponse {

    private static final long QUANTUM = 6_000_000L;
    private static final int CATCH_UP = 192;
    private static final float H = .05f;
    private final float inertia, drag, lead;
    private long epoch;
    private float position, prediction, velocity, drive, pending;
    private boolean initialized;

    /** Frequency, damping and anticipation in the fixed simulation timebase (0.05 units per 6 ms). */
    public AimResponse(double frequency, double damping, double anticipation) {
        double omega = frequency * (2 * Math.PI);
        inertia = (float) (1 / (omega * omega));
        drag = (float) (2 * damping / omega);
        lead = (float) (anticipation * damping / omega);
        // Both roots of the discrete homogeneous update must stay inside the unit circle.
        if (!(omega > 0 && inertia > 0
            && Float.isFinite(inertia)
            && Float.isFinite(lead)
            && drag > H
            && 4 * (double) inertia + H * H > 2 * H * drag))
            throw new IllegalArgumentException("Unstable aim response");
    }

    /** Advance with elapsed time, then latch the target for the next interval. Long pauses settle immediately. */
    public float sample(long now, float initial, float target) {
        if (!Float.isFinite(initial) || !Float.isFinite(target)) throw new IllegalArgumentException("Aim input");
        long elapsed = now - epoch;
        if (!initialized || elapsed < 0) {
            settle(now, initial);
        } else if (elapsed >= QUANTUM) {
            long count = elapsed / QUANTUM;
            epoch = now - elapsed % QUANTUM;
            if (count > CATCH_UP) {
                settle(epoch, pending);
            } else if (pending != drive || position != drive || velocity != 0) {
                // A new observation changes the drive only at the first boundary. All other steps are a hold.
                advance(drive + lead * ((pending - drive) / H));
                drive = pending;
                for (int i = 1; i < count; i++) advance(drive);
            }
        }
        pending = target;
        return prediction;
    }

    private void advance(float equilibrium) {
        velocity += H * (equilibrium - position - drag * velocity) / inertia;
        position = prediction;
        prediction += H * velocity;
    }

    private void settle(long origin, float value) {
        initialized = true;
        epoch = origin;
        velocity = 0;
        drive = position = prediction = value;
    }

    public void clear() {
        initialized = false;
    }
}
