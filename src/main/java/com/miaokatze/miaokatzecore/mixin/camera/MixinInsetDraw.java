// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.mixin.camera;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.gtnewhorizons.angelica.rendering.culling.GpuTerrainCuller;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.miaokatze.miaokatzecore.client.camera.hud.AngelicaInset;

/** The HUD has its own visibility and batch key. Never reuse or advance the main camera's compute commands. */
@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.rendering.celeritas.AngelicaChunkRenderer", remap = false)
public abstract class MixinInsetDraw {

    @ModifyExpressionValue(
        method = { "render", "getRegionBatch" },
        at = @At(
            value = "FIELD",
            target = "Lcom/gtnewhorizons/angelica/rendering/celeritas/AngelicaChunkRenderer;culler:Lcom/gtnewhorizons/angelica/rendering/culling/GpuTerrainCuller;"))
    private GpuTerrainCuller core$cameraCulling(GpuTerrainCuller culler) {
        return AngelicaInset.drawing() ? null : culler;
    }

    @Inject(method = "getRenderView", at = @At("HEAD"), cancellable = true)
    private void core$batchKey(CallbackInfoReturnable<Object> cir) {
        if (AngelicaInset.drawing()) cir.setReturnValue(AngelicaInset.class);
    }
}
