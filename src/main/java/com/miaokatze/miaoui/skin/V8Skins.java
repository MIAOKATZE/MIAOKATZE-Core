// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaoui.skin;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import com.cleanroommc.modularui.drawable.DrawableStack;
import com.cleanroommc.modularui.drawable.UITexture;

import codegt.mui2.v7.modules.V7ModuleSkinAssets;
import codegt.mui2.v7.modules.V8ControlSurfaces;
import codegt.mui2.v7.modules.V8ControlSurfaces.Surface;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Opt-in variants of the five built-in MiaoUI skins. */
public final class V8Skins {

    static final String THEME_PREFIX = "miaoui:v8_";

    private static final Map<String, UiSkin> SKINS = createSkins();

    private V8Skins() {}

    /** Returns the V8 appearance for a built-in skin, preserving its asset ID. */
    public static UiSkin of(UiSkin base) {
        Objects.requireNonNull(base, "base");
        UiSkin skin = SKINS.get(base.id());
        if (skin == null) throw new IllegalArgumentException("Unknown built-in MiaoUI skin " + base.id());
        return skin;
    }

    /** Resolves a window's active native MUI2 theme to its V8 appearance. */
    public static UiSkin fromTheme(String themeId) {
        return themeId.startsWith(THEME_PREFIX) ? SKINS.get(themeId.substring(THEME_PREFIX.length())) : null;
    }

    @SideOnly(Side.CLIENT)
    static void registerAll() {
        for (UiSkin skin : SKINS.values()) skin.registerMuiTheme();
    }

    private static Map<String, UiSkin> createSkins() {
        Map<String, UiSkin> skins = new LinkedHashMap<>();
        for (UiSkin base : new UiSkin[] { BuiltinSkins.NEKO, BuiltinSkins.SCIFI, BuiltinSkins.INDUSTRIAL,
            BuiltinSkins.ENAMEL, BuiltinSkins.KRAFT }) {
            skins.put(base.id(), create(base));
        }
        return Collections.unmodifiableMap(skins);
    }

    private static UiSkin create(UiSkin base) {
        UiSkin.Context context = new UiSkin.Context(base);
        UITexture panel = texture(context, Surface.PANEL_BODY);
        UITexture frame = texture(context, Surface.PANEL_FRAME);
        UiSkin.UiSurfaces surfaces = new UiSkin.UiSurfaces(
            panel,
            frame,
            new DrawableStack(panel, frame),
            texture(context, Surface.CARD),
            texture(context, Surface.INSET),
            texture(context, Surface.BUTTON_NORMAL),
            texture(context, Surface.BUTTON_HOVER),
            texture(context, Surface.BUTTON_PRESSED),
            texture(context, Surface.BUTTON_SELECTED),
            texture(context, Surface.BUTTON_SELECTED_HOVER),
            texture(context, Surface.BUTTON_DISABLED),
            texture(context, Surface.BUTTON_PRIMARY),
            texture(context, Surface.BUTTON_PRIMARY_HOVER),
            texture(context, Surface.BUTTON_DANGER),
            texture(context, Surface.BUTTON_DANGER_HOVER),
            texture(context, Surface.BUTTON_SUCCESS),
            texture(context, Surface.BUTTON_SUCCESS_HOVER),
            texture(context, Surface.BUTTON_NORMAL),
            texture(context, Surface.BUTTON_HOVER),
            texture(context, Surface.BUTTON_SELECTED),
            texture(context, Surface.INPUT),
            texture(context, Surface.INPUT_FOCUS),
            texture(context, Surface.TAB_ACTIVE),
            texture(context, Surface.TAB_INACTIVE),
            texture(context, Surface.SIDE_TAB_ACTIVE),
            texture(context, Surface.SIDE_TAB_INACTIVE),
            texture(context, Surface.SCROLLBAR_TRACK),
            texture(context, Surface.SCROLLBAR_THUMB),
            texture(context, Surface.PROGRESS_TRACK),
            texture(context, Surface.PROGRESS_FILL),
            texture(context, Surface.SWITCH_TRACK_OFF),
            texture(context, Surface.SWITCH_TRACK_ON),
            texture(context, Surface.SWITCH_KNOB),
            texture(context, Surface.BADGE));
        UiSkin.UiDecor oldDecor = base.decor();
        UiSkin.UiDecor decor = new UiSkin.UiDecor(
            texture(context, Surface.DIVIDER_EMBLEM),
            texture(context, Surface.EAR_CAP),
            oldDecor.hasEarSilhouette(),
            oldDecor.cutePawMotif(),
            oldDecor.shortBookmarkLabel(),
            oldDecor.tagline());
        return new UiSkin(
            base.id(),
            base.style(),
            base.langKey(),
            colors(base.palette(), context),
            base.fx(),
            surfaces,
            decor,
            true);
    }

    private static UiSkin.UiPalette colors(UiSkin.UiPalette base, UiSkin.Context context) {
        V7ModuleSkinAssets.Tokens tokens = V7ModuleSkinAssets.tokens(context);
        return new UiSkin.UiPalette(
            base.textTitle(),
            base.textBody(),
            base.textLabel(),
            base.textMuted(),
            base.textAccent(),
            tokens.textPrimary,
            base.textOnPrimary(),
            tokens.textDisabled,
            base.textShadowOnSurface(),
            !tokens.light,
            base.divider(),
            base.scrollShade(),
            base.scrollBorder(),
            base.rowNormal(),
            base.rowHover(),
            base.rowSelected(),
            base.rowBorder(),
            base.statusOnline(),
            base.statusWarn(),
            base.statusError(),
            base.statusInfo(),
            base.progressA(),
            base.progressB(),
            base.progressHighlight(),
            base.iconTint(),
            tokens.textPrimary,
            base.iconTintAccent(),
            base.scrim());
    }

    private static UITexture texture(UiSkin.Context skin, Surface surface) {
        return V8ControlSurfaces.texture(skin, surface);
    }
}
