// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.mixin.camera;

import org.embeddedt.embeddium.impl.render.chunk.ChunkRenderer;
import org.embeddedt.embeddium.impl.render.chunk.RenderSection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.miaokatze.miaokatzecore.client.camera.hud.AngelicaInset;

@Pseudo
@Mixin(targets = "org.embeddedt.embeddium.impl.render.chunk.RenderSectionManager", remap = false)
public abstract class MixinInsetSource implements AngelicaInset.Source {

    @Shadow
    @Final
    private ChunkRenderer chunkRenderer;

    @Shadow
    protected abstract RenderSection getRenderSection(int x, int y, int z);

    @Override
    public RenderSection core$section(int x, int y, int z) {
        return getRenderSection(x, y, z);
    }

    @Override
    public ChunkRenderer core$renderer() {
        return chunkRenderer;
    }

    @Inject(method = "onSectionRemoved", at = @At("HEAD"))
    private void core$removed(int x, int y, int z, CallbackInfo ci) {
        com.miaokatze.miaokatzecore.client.camera.hud.InsetTerrain.invalidate(x, y, z);
    }
}
