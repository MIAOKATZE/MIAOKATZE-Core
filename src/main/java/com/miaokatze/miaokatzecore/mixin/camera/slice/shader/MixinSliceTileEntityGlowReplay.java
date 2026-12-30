// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.mixin.camera.slice.shader;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.miaokatze.miaokatzecore.client.camera.slice.SliceShaders;

@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.rendering.celeritas.CeleritasWorldRenderer", remap = false)
public abstract class MixinSliceTileEntityGlowReplay {

    // Angelica 2.2.53+ replays glowing translucent TESRs for depth after renderBlockEntities exits.
    @WrapMethod(method = "replayGlowDepth(F)V")
    private void core$sliceTileEntityGlowReplay(float partialTicks, Operation<Void> original) {
        try (SliceShaders.Scope ignored = SliceShaders.domain(SliceShaders.Domain.TILE_ENTITIES)) {
            original.call(partialTicks);
        }
    }
}
