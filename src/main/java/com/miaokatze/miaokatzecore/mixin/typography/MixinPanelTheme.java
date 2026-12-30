// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.mixin.typography;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import com.cleanroommc.modularui.screen.ModularPanel;
import com.miaokatze.miaoui.client.V9PanelTypography;

@Mixin(value = ModularPanel.class, remap = false)
public interface MixinPanelTheme extends V9PanelTypography.RequestedTheme {

    @Override
    @Accessor("themeOverride")
    String v9RequestedTheme();
}
