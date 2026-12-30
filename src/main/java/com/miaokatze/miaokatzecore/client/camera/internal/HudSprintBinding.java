// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.internal;

/** Internal client bridge supplied by the existing KeyBinding mixin; not a consumer API. */
public interface HudSprintBinding {

    boolean miaokatze$isMappedSprint(int code);

    /** True only when this call changed this binding from released to held. */
    boolean miaokatze$pressSprint(int code);

    /** Called only for a successful press owned by this HUD. Never releases a key code or consumes clicks. */
    void miaokatze$releaseSprint();
}
