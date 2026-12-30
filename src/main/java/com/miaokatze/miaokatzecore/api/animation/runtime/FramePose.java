// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.animation.runtime;

/**
 * One render-thread slot per animated instance. Share immutable poses only. Include every non-time
 * input change in the revision and clear on rebind. A miss leaves the stored pose intact.
 */
public final class FramePose<T> {

    private long frame;
    private long revision;
    private long timeBits;
    private T pose;

    public T get(long frame, long revision, double time) {
        return this.frame == frame && this.revision == revision && timeBits == Double.doubleToRawLongBits(time) ? pose
            : null;
    }

    public T put(long frame, long revision, double time, T pose) {
        if (pose == null) throw new IllegalArgumentException("pose");
        this.frame = frame;
        this.revision = revision;
        timeBits = Double.doubleToRawLongBits(time);
        this.pose = pose;
        return pose;
    }

    public void clear() {
        pose = null;
    }
}
