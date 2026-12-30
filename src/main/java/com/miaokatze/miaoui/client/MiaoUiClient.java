// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManager;
import net.minecraftforge.common.MinecraftForge;

import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.RichTooltipEvent;
import com.miaokatze.miaoui.core.MiaoI18n;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.BuiltinSkins;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.skin.V8Skins;

import codegt.mui2.v7.modules.V8ControlSurfaces;
import codegt.mui2.v7.modules.V8ControlSurfaces.Surface;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Installs theme definitions and resolves tooltip chrome from the active panel. */
@SideOnly(Side.CLIENT)
public final class MiaoUiClient {

    private static boolean installed;

    private MiaoUiClient() {}

    public static void install() {
        if (installed) return;
        BuiltinSkins.registerAll();
        MinecraftForge.EVENT_BUS.register(new MiaoUiClient());
        IResourceManager resources = Minecraft.getMinecraft()
            .getResourceManager();
        if (resources instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) resources).registerReloadListener(manager -> {
                UiShaders.reload();
                MiaoI18n.clearTranslations();
            });
        }
        installed = true;
    }

    @SubscribeEvent
    public void color(RichTooltipEvent.Color event) {
        if (tooltipSkin() == null) return;
        event.setBackground(0);
        event.setBorderStart(0);
        event.setBorderEnd(0);
    }

    @SubscribeEvent
    public void background(RichTooltipEvent.PostBackground event) {
        UiSkin skin = tooltipSkin();
        if (skin == null) return;
        V8ControlSurfaces.texture(new UiSkin.Context(skin), Surface.READOUT_BADGE)
            .draw(null, event.getX() - 4, event.getY() - 4, event.getWidth() + 8, event.getHeight() + 8, null);
    }

    private static UiSkin tooltipSkin() {
        ModularScreen screen = ModularScreen.getCurrent();
        if (screen == null) return null;
        ModularPanel panel = screen.getPanelManager()
            .getTopHoveredPanel();
        return panel == null ? null
            : V8Skins.fromTheme(
                panel.getTheme()
                    .getId());
    }
}
