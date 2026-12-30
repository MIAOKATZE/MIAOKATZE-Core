// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.mixin.typography;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.cleanroommc.modularui.screen.ClientScreenHandler;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.miaokatze.miaoui.client.V9PanelTypography;

@Mixin(value = ClientScreenHandler.class, remap = false)
public abstract class MixinPanelPainter {

    @WrapOperation(
        method = { "drawScreenInternal", "drawContainer" },
        at = { @At(value = "INVOKE", target = "Lcom/cleanroommc/modularui/screen/ModularScreen;drawScreen()V"),
            @At(value = "INVOKE", target = "Lcom/cleanroommc/modularui/screen/ModularScreen;drawForeground()V") })
    private static void miaoui$drawPanel(ModularScreen screen, Operation<Void> original) {
        V9PanelTypography.paint(screen, () -> original.call(screen));
    }
}
