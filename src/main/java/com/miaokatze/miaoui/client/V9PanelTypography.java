// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.client;

import net.minecraft.client.Minecraft;

import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.miaokatze.miaoui.skin.V8Skins;

/** Sets the font weight only while the selected Miao panel paints its own content. */
public final class V9PanelTypography {

    public interface RequestedTheme {

        String v9RequestedTheme();
    }

    private V9PanelTypography() {}

    public static void paint(ModularScreen screen, Runnable draw) {
        if (screen.isOverlay()) {
            V9TextInk.withWeight(false, draw);
            return;
        }
        paint(screen.getMainPanel(), draw);
    }

    public static void paint(ModularPanel panel, Runnable draw) {
        boolean bold = !panel.getScreen()
            .isOverlay() && "zh_CN".equals(Minecraft.getMinecraft().gameSettings.language) && usesMiaoTheme(panel);
        V9TextInk.withWeight(bold, draw);
    }

    private static boolean usesMiaoTheme(ModularPanel panel) {
        if (V8Skins.fromTheme(
            panel.getTheme()
                .getId())
            != null) return true;
        // MUI2 can resolve a mod-wide theme before the panel's explicitly requested theme.
        String requested = ((RequestedTheme) panel).v9RequestedTheme();
        if (requested == null) requested = panel.getScreen()
            .getThemeOverride();
        return requested != null && V8Skins.fromTheme(requested) != null;
    }
}
