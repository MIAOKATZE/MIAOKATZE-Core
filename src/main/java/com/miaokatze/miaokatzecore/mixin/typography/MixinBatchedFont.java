// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.mixin.typography;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.miaokatze.miaoui.client.V9TextInk;

/** Angelica batches glyphs without calling the vanilla Unicode glyph renderer. */
@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.client.font.BatchingFontRenderer", remap = false)
public abstract class MixinBatchedFont {

    @WrapMethod(method = "drawString(FFIZZLjava/lang/CharSequence;II)F", remap = false)
    private float miaoui$drawText(float x, float y, int color, boolean shadow, boolean unicode, CharSequence text,
        int start, int length, Operation<Float> original) {
        float end = original.call(x, y, color, shadow, unicode, text, start, length);
        if (V9TextInk.active() && text != null && length > 0) {
            original.call(V9TextInk.secondX(x), y, color, shadow, unicode, text, start, length);
        }
        return end;
    }
}
