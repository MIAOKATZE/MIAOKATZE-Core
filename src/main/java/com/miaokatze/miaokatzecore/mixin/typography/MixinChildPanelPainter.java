// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.mixin.typography;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.miaokatze.miaoui.client.V9PanelTypography;

/** An editor or dialog can opt in independently of the screen underneath. */
@Mixin(value = ModularScreen.class, remap = false)
public abstract class MixinChildPanelPainter {

    @WrapOperation(
        method = { "drawScreen", "drawForeground" },
        at = { @At(
            value = "INVOKE",
            target = "Lcom/cleanroommc/modularui/widget/WidgetTree;drawTree(Lcom/cleanroommc/modularui/api/widget/IWidget;Lcom/cleanroommc/modularui/screen/viewport/ModularGuiContext;)V"),
            @At(
                value = "INVOKE",
                target = "Lcom/cleanroommc/modularui/widget/WidgetTree;drawTreeForeground(Lcom/cleanroommc/modularui/api/widget/IWidget;Lcom/cleanroommc/modularui/screen/viewport/ModularGuiContext;)V") })
    private void miaoui$drawChild(IWidget root, ModularGuiContext context, Operation<Void> original) {
        V9PanelTypography.paint(root.getPanel(), () -> original.call(root, context));
    }
}
