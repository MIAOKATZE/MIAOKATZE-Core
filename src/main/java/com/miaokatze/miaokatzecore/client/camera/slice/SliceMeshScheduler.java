// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import org.embeddedt.embeddium.impl.render.chunk.RenderSection;

/** Forces an already-pending native rebuild back into Angelica's interim submission list when a task was lost. */
public interface SliceMeshScheduler {

    void core$scheduleSliceRebuild(RenderSection section);
}
