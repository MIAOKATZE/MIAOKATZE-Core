// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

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

/** Opt-in V8 appearances and the matching Neko daylight pair. */
public final class V8Skins {

    static final String THEME_PREFIX = "miaoui:v8_";

    // Building a native V8 skin does not require the rest of the built-in registry to be ready.
    private static final class Registered {

        static final Map<String, UiSkin> SKINS = createSkins();
    }

    private V8Skins() {}

    /** Returns the V8 appearance for a built-in skin, preserving its asset ID. */
    public static UiSkin of(UiSkin base) {
        Objects.requireNonNull(base, "base");
        UiSkin skin = Registered.SKINS.get(base.id());
        if (skin == null) throw new IllegalArgumentException("Unknown built-in MiaoUI skin " + base.id());
        return skin;
    }

    /** Uses the world's day clock, including sleep, frozen time, and command-driven time changes. */
    public static UiSkin nekoAt(long worldTime) {
        return Math.floorMod(worldTime, 24000L) < 12000L ? of(BuiltinSkins.NEKO) : BuiltinSkins.NEKO_NIGHT;
    }

    /** Resolves a window's active native MUI2 theme to its V8 appearance. */
    public static UiSkin fromTheme(String themeId) {
        return themeId.startsWith(THEME_PREFIX) ? Registered.SKINS.get(themeId.substring(THEME_PREFIX.length())) : null;
    }

    @SideOnly(Side.CLIENT)
    static void registerAll() {
        for (UiSkin skin : Registered.SKINS.values()) skin.registerMuiTheme();
    }

    private static Map<String, UiSkin> createSkins() {
        Map<String, UiSkin> skins = new LinkedHashMap<>();
        for (UiSkin base : new UiSkin[] { BuiltinSkins.NEKO, BuiltinSkins.SCIFI, BuiltinSkins.INDUSTRIAL,
            BuiltinSkins.ENAMEL, BuiltinSkins.KRAFT }) {
            skins.put(base.id(), create(base));
        }
        skins.put(BuiltinSkins.NEKO_NIGHT.id(), BuiltinSkins.NEKO_NIGHT);
        return Collections.unmodifiableMap(skins);
    }

    static UiSkin create(UiSkin base) {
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
        V7ModuleSkinAssets.Tokens tokens = V7ModuleSkinAssets.v8Tokens(context);
        return new UiSkin.UiPalette(
            base.textTitle(),
            base.textBody(),
            base.textLabel(),
            tokens.textMuted,
            tokens.accent,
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
            tokens.statusOnline,
            tokens.statusWarn,
            tokens.statusError,
            tokens.statusInfo,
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
