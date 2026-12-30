// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.internal;

/** Dispatch a resolved click through Minecraft's native use path without broadcasting to same-key bindings. */
public interface IsometricUse {

    void miaokatze$useTarget();
}
