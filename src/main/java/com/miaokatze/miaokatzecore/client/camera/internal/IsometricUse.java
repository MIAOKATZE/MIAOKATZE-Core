// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.camera.internal;

/** Dispatch a resolved click through Minecraft's native use path without broadcasting to same-key bindings. */
public interface IsometricUse {

    void miaokatze$useTarget();
}
