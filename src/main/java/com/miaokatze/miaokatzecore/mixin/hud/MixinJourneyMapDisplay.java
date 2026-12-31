// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.mixin.hud;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.miaokatze.miaokatzecore.client.render.FramebufferRead;

/** MiniMap restores the projection with depth writes masked, then clears depth itself in cleanup. */
@Pseudo
@Mixin(targets = "journeymap.client.forge.helper.impl.RenderHelper_1_7_10", remap = false)
public abstract class MixinJourneyMapDisplay {

    @WrapWithCondition(
        method = "sizeDisplay(DD)V",
        at = { @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glClear(I)V"),
            @At(value = "INVOKE", target = "Lcom/gtnewhorizons/angelica/glsm/GLSMFramebuffer;glClear(I)V") },
        require = 0)
    private boolean core$clearDisplayDepth(int mask) {
        return mask != GL11.GL_DEPTH_BUFFER_BIT || FramebufferRead.depthWritable();
    }
}
