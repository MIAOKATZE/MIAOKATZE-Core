// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

public interface SliceMeshOutput {

    SliceMeshes.Snapshot core$getSliceSnapshot();

    void core$setSliceSnapshot(SliceMeshes.Snapshot snapshot);
}
