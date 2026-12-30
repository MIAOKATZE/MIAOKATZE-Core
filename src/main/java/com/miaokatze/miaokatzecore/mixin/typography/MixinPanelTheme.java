// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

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
