// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import net.minecraft.client.multiplayer.WorldClient;

/**
 * Optional, render-thread-only access to already uploaded client terrain. A caller (including a
 * perspective SceneInset) supplies its own visible sections, nearest first, in section coordinates.
 * Begin and finish both passes in the same HUD frame, with the desired projection/modelview applied,
 * block atlas and lightmap bound. No main-view visibility, camera entity or scheduling changes.
 * Fall back to InsetSection for unavailable geometry. Close on resource reload or world exit.
 */
public abstract class InsetCamera implements AutoCloseable {

    static boolean active;
    private static boolean incompatible;

    public static boolean drawing() {
        return active;
    }

    public static InsetCamera create() {
        if (!incompatible) {
            try {
                return AngelicaInset.createCamera();
            } catch (LinkageError unsupported) {
                incompatible = true;
            }
        }
        return null;
    }

    public abstract boolean begin(WorldClient world);

    public abstract boolean include(int sectionX, int sectionY, int sectionZ);

    public abstract void draw(double eyeX, double eyeY, double eyeZ, int pass);

    public abstract int sections();

    abstract boolean compatible(WorldClient world);

    @Override
    public abstract void close();
}
