// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms

package com.miaokatze.miaokatzecore.client.preview;

/** Shared by the Mixin plugin and the transformed renderer. */
public final class PreviewCacheHooks {

    private static volatile boolean worldReady;
    private static volatile boolean sceneReady;

    private PreviewCacheHooks() {}

    public static boolean isReady() {
        return worldReady && sceneReady;
    }

    public static void setWorldReady(boolean ready) {
        worldReady = ready;
    }

    public static void setSceneReady(boolean ready) {
        sceneReady = ready;
    }
}
