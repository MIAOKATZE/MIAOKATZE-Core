// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.camera;

/**
 * Input for a non-modal overlay belonging to a camera lease. Coordinates are top-left logical GUI pixels.
 * A press consumes the entire gesture, including release outside. The release callback runs after capture ends.
 * Draw through the owner's own HUD pass. Never open a GuiScreen to receive overlay input.
 */
public interface CameraOverlay {

    /** Include inactive controls and panel padding in the hit area. */
    boolean contains(int x, int y);

    /** Optional world handle below both HUDs and above navigation. Only queried for new presses. */
    default CameraOverlay worldGesture(int button) {
        return null;
    }

    default void press(int x, int y, int button) {}

    default void drag(int x, int y) {}

    default void release(int x, int y, int button) {}

    default void scroll(int x, int y, int delta) {}

    /** Focus, HUD visibility, world change, external release or lease revocation. */
    default void cancel() {}
}
