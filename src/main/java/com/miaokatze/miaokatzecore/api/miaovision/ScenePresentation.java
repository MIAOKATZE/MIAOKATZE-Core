// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.api.miaovision;

/** Read-only presentation channels, independent of physics activation and all inventory decisions. */
public interface ScenePresentation {

    ScenePresentation VISIBLE = new ScenePresentation() {};

    default boolean visible(String id) {
        return true;
    }

    /** Opacity never means successful transfer/removal. Renderer clamps finite values to [0,1]. */
    default float opacity(String id) {
        return 1;
    }
}
