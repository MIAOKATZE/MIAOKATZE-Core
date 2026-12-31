// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.mixin.hud;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.miaokatze.miaokatzecore.api.ui.component.UiRect;
import com.miaokatze.miaokatzecore.api.ui.hud.MiaoTopHUD;

import mcp.mobius.waila.overlay.OverlayConfig;
import mcp.mobius.waila.overlay.OverlayRenderer;

/** Waila has no public tooltip bounds event. Observe the box after its visibility and target checks. */
@Mixin(value = OverlayRenderer.class, remap = false)
public abstract class MixinWailaBounds {

    @Unique
    private static UiRect miaokatze$lastBox;

    @Inject(method = "drawTooltipBox(IIIIIII)V", at = @At("HEAD"), require = 0)
    private static void miaokatze$reserveBox(int x, int y, int w, int h, int bg, int top, int bottom, CallbackInfo ci) {
        double scale = OverlayConfig.scale;
        if (!Double.isFinite(scale) || scale <= 0 || w <= 0 || h <= 0) return;
        // Waila paints the last one-pixel border at x+w and y+h, then restores its own GL scale.
        double left = x * scale, upper = y * scale, width = (w + 1d) * scale, height = (h + 1d) * scale;
        UiRect box = miaokatze$lastBox;
        if (box == null || box.x != left || box.y != upper || box.width != width || box.height != height)
            miaokatze$lastBox = new UiRect(left, upper, width, height);
        MiaoTopHUD.reserve(miaokatze$lastBox);
    }
}
