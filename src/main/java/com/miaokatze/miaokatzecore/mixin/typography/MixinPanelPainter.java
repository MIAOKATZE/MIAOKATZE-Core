// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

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
