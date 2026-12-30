// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaomodel;

import java.util.Objects;

/** One render-thread lease with a private pose. Close on scene exit or when rebinding after a reload. */
public final class ModelInstance<V, P> implements AutoCloseable {

    private ModelCache.Entry<V> entry;
    private P pose;
    private Runnable release;

    ModelInstance(ModelCache.Entry<V> entry, P pose, Runnable release) {
        this.entry = entry;
        this.pose = Objects.requireNonNull(pose);
        this.release = release;
        entry.references++;
    }

    public boolean valid() {
        return entry != null && entry.value != null;
    }

    public V resource() {
        if (!valid()) throw new IllegalStateException("Model instance closed or context invalidated");
        return entry.value;
    }

    public P pose() {
        resource();
        return pose;
    }

    @Override
    public void close() {
        if (entry == null) return;
        entry.references--;
        entry = null;
        pose = null;
        Runnable action = release;
        release = null;
        action.run();
    }
}
