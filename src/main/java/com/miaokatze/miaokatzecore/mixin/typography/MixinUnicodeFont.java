// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.mixin.typography;

import net.minecraft.client.gui.FontRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.miaokatze.miaoui.client.V9TextInk;

@Mixin(FontRenderer.class)
public abstract class MixinUnicodeFont implements V9TextInk.Pen {

    @Shadow
    protected float posX;

    @Shadow
    protected abstract float renderUnicodeChar(char letter, boolean italic);

    public float v9PenX() {
        return posX;
    }

    public void v9PenX(float x) {
        posX = x;
    }

    public float v9UnicodeGlyph(char letter, boolean italic) {
        return renderUnicodeChar(letter, italic);
    }

    @ModifyExpressionValue(
        method = "renderCharAtPos",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/FontRenderer;renderUnicodeChar(CZ)F"))
    private float miaoui$overprint(float advance, int index, char letter, boolean italic) {
        return V9TextInk.overprint(advance, this, letter, italic);
    }
}
