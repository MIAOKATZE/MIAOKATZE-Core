// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.mixin.camera;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.miaokatze.miaokatzecore.client.camera.WorldCameraHooks;

@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.rendering.celeritas.AngelicaChunkRenderer", remap = false)
public abstract class MixinAngelicaChunkRenderer {

    @Inject(method = "useBlockFaceCulling", at = @At("HEAD"), cancellable = true, remap = false)
    private void core$orthographicFaceCulling(CallbackInfoReturnable<Boolean> cir) {
        if (WorldCameraHooks.skipCullFaceEnable()
            || com.miaokatze.miaokatzecore.client.camera.hud.InsetCamera.drawing()) cir.setReturnValue(false);
    }
}
