// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.skin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.cleanroommc.modularui.api.IThemeApi;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.drawable.DrawableSerialization;
import com.cleanroommc.modularui.drawable.DrawableStack;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.theme.SelectableTheme;
import com.cleanroommc.modularui.theme.SlotTheme;
import com.cleanroommc.modularui.theme.TextFieldTheme;
import com.cleanroommc.modularui.theme.ThemeBuilder;
import com.cleanroommc.modularui.theme.WidgetThemeKey;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import codegt.mui2.v7.modules.V8ControlSurfaces;
import codegt.mui2.v7.modules.V8ControlSurfaces.Surface;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Single-track V3 skin contract: all 5 skins share identical layout/behavior and swap
 * dramatically distinct physical Minecraft textures, high-contrast ink palettes, FX colors, and craft.
 */
public final class UiSkin {

    /** Explicit structural craft identity so widgets adapt geometry, progress style, grids and chrome per skin. */
    public enum SkinStyle {
        NEKO,
        INDUSTRIAL,
        KRAFT,
        ENAMEL,
        SCIFI
    }

    public static final class UiPalette {

        private final int textTitle;
        private final int textBody;
        private final int textLabel;
        private final int textMuted;
        private final int textAccent;
        private final int textOnButton;
        private final int textOnPrimary;
        private final int textDisabled;
        private final boolean textShadowOnSurface;
        private final boolean textShadowOnButton;
        private final int divider;
        private final int scrollShade;
        private final int scrollBorder;
        private final int rowNormal;
        private final int rowHover;
        private final int rowSelected;
        private final int rowBorder;
        private final int statusOnline;
        private final int statusWarn;
        private final int statusError;
        private final int statusInfo;
        private final int progressA;
        private final int progressB;
        private final int progressHighlight;
        private final int iconTint;
        private final int iconTintOnButton;
        private final int iconTintAccent;
        private final int scrim;

        public UiPalette(int textTitle, int textBody, int textLabel, int textMuted, int textAccent, int textOnButton,
            int textOnPrimary, int textDisabled, boolean textShadowOnSurface, boolean textShadowOnButton, int divider,
            int scrollShade, int scrollBorder, int rowNormal, int rowHover, int rowSelected, int rowBorder,
            int statusOnline, int statusWarn, int statusError, int statusInfo, int progressA, int progressB,
            int progressHighlight, int iconTint, int iconTintOnButton, int iconTintAccent, int scrim) {
            this.textTitle = textTitle;
            this.textBody = textBody;
            this.textLabel = textLabel;
            this.textMuted = textMuted;
            this.textAccent = textAccent;
            this.textOnButton = textOnButton;
            this.textOnPrimary = textOnPrimary;
            this.textDisabled = textDisabled;
            this.textShadowOnSurface = textShadowOnSurface;
            this.textShadowOnButton = textShadowOnButton;
            this.divider = divider;
            this.scrollShade = scrollShade;
            this.scrollBorder = scrollBorder;
            this.rowNormal = rowNormal;
            this.rowHover = rowHover;
            this.rowSelected = rowSelected;
            this.rowBorder = rowBorder;
            this.statusOnline = statusOnline;
            this.statusWarn = statusWarn;
            this.statusError = statusError;
            this.statusInfo = statusInfo;
            this.progressA = progressA;
            this.progressB = progressB;
            this.progressHighlight = progressHighlight;
            this.iconTint = iconTint;
            this.iconTintOnButton = iconTintOnButton;
            this.iconTintAccent = iconTintAccent;
            this.scrim = scrim;
        }

        public int textTitle() {
            return textTitle;
        }

        public int textBody() {
            return textBody;
        }

        public int textLabel() {
            return textLabel;
        }

        public int textMuted() {
            return textMuted;
        }

        public int textAccent() {
            return textAccent;
        }

        public int textOnButton() {
            return textOnButton;
        }

        public int textOnPrimary() {
            return textOnPrimary;
        }

        public int textDisabled() {
            return textDisabled;
        }

        public boolean textShadowOnSurface() {
            return textShadowOnSurface;
        }

        public boolean textShadowOnButton() {
            return textShadowOnButton;
        }

        public int divider() {
            return divider;
        }

        public int scrollShade() {
            return scrollShade;
        }

        public int scrollBorder() {
            return scrollBorder;
        }

        public int rowNormal() {
            return rowNormal;
        }

        public int rowHover() {
            return rowHover;
        }

        public int rowSelected() {
            return rowSelected;
        }

        public int rowBorder() {
            return rowBorder;
        }

        public int statusOnline() {
            return statusOnline;
        }

        public int statusWarn() {
            return statusWarn;
        }

        public int statusError() {
            return statusError;
        }

        public int statusInfo() {
            return statusInfo;
        }

        public int progressA() {
            return progressA;
        }

        public int progressB() {
            return progressB;
        }

        public int progressHighlight() {
            return progressHighlight;
        }

        public int iconTint() {
            return iconTint;
        }

        public int iconTintOnButton() {
            return iconTintOnButton;
        }

        public int iconTintAccent() {
            return iconTintAccent;
        }

        public int scrim() {
            return scrim;
        }
    }

    public static final class UiFxPalette {

        private final int auraPrimary;
        private final int auraSecondary;
        private final int vignette;
        private final int sheenColor;
        private final int glowPrimary;
        private final int glowSecondary;
        private final float particleAmount;
        private final float styleMode;

        public UiFxPalette(int auraPrimary, int auraSecondary, int vignette, int sheenColor, int glowPrimary,
            int glowSecondary, float particleAmount, float styleMode) {
            this.auraPrimary = auraPrimary;
            this.auraSecondary = auraSecondary;
            this.vignette = vignette;
            this.sheenColor = sheenColor;
            this.glowPrimary = glowPrimary;
            this.glowSecondary = glowSecondary;
            this.particleAmount = particleAmount;
            this.styleMode = styleMode;
        }

        public int auraPrimary() {
            return auraPrimary;
        }

        public int auraSecondary() {
            return auraSecondary;
        }

        public int vignette() {
            return vignette;
        }

        public int sheenColor() {
            return sheenColor;
        }

        public int glowPrimary() {
            return glowPrimary;
        }

        public int glowSecondary() {
            return glowSecondary;
        }

        public float particleAmount() {
            return particleAmount;
        }

        public float styleMode() {
            return styleMode;
        }
    }

    public static final class UiSurfaces {

        private final UITexture panelTile;
        private final UITexture panelFrame;
        private final IDrawable panelBackground;
        private final UITexture card;
        private final UITexture inset;
        private final UITexture buttonNormal;
        private final UITexture buttonHover;
        private final UITexture buttonPressed;
        private final UITexture buttonSelected;
        private final UITexture buttonSelectedHover;
        private final UITexture buttonDisabled;
        private final UITexture buttonPrimary;
        private final UITexture buttonPrimaryHover;
        private final UITexture buttonDanger;
        private final UITexture buttonDangerHover;
        private final UITexture buttonSuccess;
        private final UITexture buttonSuccessHover;
        private final UITexture toolNormal;
        private final UITexture toolHover;
        private final UITexture toolActive;
        private final UITexture input;
        private final UITexture inputFocus;
        private final UITexture tabActive;
        private final UITexture tabInactive;
        private final UITexture sideTabActive;
        private final UITexture sideTabInactive;
        private final UITexture scrollbarTrack;
        private final UITexture scrollbarThumb;
        private final UITexture progressTrack;
        private final UITexture progressFill;
        private final UITexture switchTrackOff;
        private final UITexture switchTrackOn;
        private final UITexture switchKnob;
        private final UITexture badge;

        public UiSurfaces(UITexture panelTile, UITexture panelFrame, IDrawable panelBackground, UITexture card,
            UITexture inset, UITexture buttonNormal, UITexture buttonHover, UITexture buttonPressed,
            UITexture buttonSelected, UITexture buttonSelectedHover, UITexture buttonDisabled, UITexture buttonPrimary,
            UITexture buttonPrimaryHover, UITexture buttonDanger, UITexture buttonDangerHover, UITexture buttonSuccess,
            UITexture buttonSuccessHover, UITexture toolNormal, UITexture toolHover, UITexture toolActive,
            UITexture input, UITexture inputFocus, UITexture tabActive, UITexture tabInactive, UITexture sideTabActive,
            UITexture sideTabInactive, UITexture scrollbarTrack, UITexture scrollbarThumb, UITexture progressTrack,
            UITexture progressFill, UITexture switchTrackOff, UITexture switchTrackOn, UITexture switchKnob,
            UITexture badge) {
            this.panelTile = panelTile;
            this.panelFrame = panelFrame;
            this.panelBackground = panelBackground;
            this.card = card;
            this.inset = inset;
            this.buttonNormal = buttonNormal;
            this.buttonHover = buttonHover;
            this.buttonPressed = buttonPressed;
            this.buttonSelected = buttonSelected;
            this.buttonSelectedHover = buttonSelectedHover;
            this.buttonDisabled = buttonDisabled;
            this.buttonPrimary = buttonPrimary;
            this.buttonPrimaryHover = buttonPrimaryHover;
            this.buttonDanger = buttonDanger;
            this.buttonDangerHover = buttonDangerHover;
            this.buttonSuccess = buttonSuccess;
            this.buttonSuccessHover = buttonSuccessHover;
            this.toolNormal = toolNormal;
            this.toolHover = toolHover;
            this.toolActive = toolActive;
            this.input = input;
            this.inputFocus = inputFocus;
            this.tabActive = tabActive;
            this.tabInactive = tabInactive;
            this.sideTabActive = sideTabActive;
            this.sideTabInactive = sideTabInactive;
            this.scrollbarTrack = scrollbarTrack;
            this.scrollbarThumb = scrollbarThumb;
            this.progressTrack = progressTrack;
            this.progressFill = progressFill;
            this.switchTrackOff = switchTrackOff;
            this.switchTrackOn = switchTrackOn;
            this.switchKnob = switchKnob;
            this.badge = badge;
        }

        public UITexture panelTile() {
            return panelTile;
        }

        public UITexture panelFrame() {
            return panelFrame;
        }

        public IDrawable panelBackground() {
            return panelBackground;
        }

        public UITexture card() {
            return card;
        }

        public UITexture inset() {
            return inset;
        }

        public UITexture buttonNormal() {
            return buttonNormal;
        }

        public UITexture buttonHover() {
            return buttonHover;
        }

        public UITexture buttonPressed() {
            return buttonPressed;
        }

        public UITexture buttonSelected() {
            return buttonSelected;
        }

        public UITexture buttonSelectedHover() {
            return buttonSelectedHover;
        }

        public UITexture buttonDisabled() {
            return buttonDisabled;
        }

        public UITexture buttonPrimary() {
            return buttonPrimary;
        }

        public UITexture buttonPrimaryHover() {
            return buttonPrimaryHover;
        }

        public UITexture buttonDanger() {
            return buttonDanger;
        }

        public UITexture buttonDangerHover() {
            return buttonDangerHover;
        }

        public UITexture buttonSuccess() {
            return buttonSuccess;
        }

        public UITexture buttonSuccessHover() {
            return buttonSuccessHover;
        }

        public UITexture toolNormal() {
            return toolNormal;
        }

        public UITexture toolHover() {
            return toolHover;
        }

        public UITexture toolActive() {
            return toolActive;
        }

        public UITexture input() {
            return input;
        }

        public UITexture inputFocus() {
            return inputFocus;
        }

        public UITexture tabActive() {
            return tabActive;
        }

        public UITexture tabInactive() {
            return tabInactive;
        }

        public UITexture sideTabActive() {
            return sideTabActive;
        }

        public UITexture sideTabInactive() {
            return sideTabInactive;
        }

        public UITexture scrollbarTrack() {
            return scrollbarTrack;
        }

        public UITexture scrollbarThumb() {
            return scrollbarThumb;
        }

        public UITexture progressTrack() {
            return progressTrack;
        }

        public UITexture progressFill() {
            return progressFill;
        }

        public UITexture switchTrackOff() {
            return switchTrackOff;
        }

        public UITexture switchTrackOn() {
            return switchTrackOn;
        }

        public UITexture switchKnob() {
            return switchKnob;
        }

        public UITexture badge() {
            return badge;
        }
    }

    public static final class UiDecor {

        private final UITexture dividerEmblem;
        private final UITexture earCap;
        private final boolean hasEarSilhouette;
        private final boolean cutePawMotif;
        private final String shortBookmarkLabel;
        private final String tagline;

        public UiDecor(UITexture dividerEmblem, UITexture earCap, boolean hasEarSilhouette, boolean cutePawMotif,
            String shortBookmarkLabel, String tagline) {
            this.dividerEmblem = dividerEmblem;
            this.earCap = earCap;
            this.hasEarSilhouette = hasEarSilhouette;
            this.cutePawMotif = cutePawMotif;
            this.shortBookmarkLabel = shortBookmarkLabel;
            this.tagline = tagline;
        }

        public UITexture dividerEmblem() {
            return dividerEmblem;
        }

        public UITexture earCap() {
            return earCap;
        }

        public boolean hasEarSilhouette() {
            return hasEarSilhouette;
        }

        public boolean cutePawMotif() {
            return cutePawMotif;
        }

        public String shortBookmarkLabel() {
            return shortBookmarkLabel;
        }

        public String tagline() {
            return tagline;
        }
    }

    private final String id;
    private final SkinStyle style;
    private final String themeId;
    private final String langKey;
    private final UiPalette palette;
    private final UiFxPalette fx;
    private final UiSurfaces surfaces;
    private final UiDecor decor;
    private final boolean v8;

    public UiSkin(String id, SkinStyle style, String langKey, UiPalette palette, UiFxPalette fx, UiSurfaces surfaces,
        UiDecor decor) {
        this(id, style, langKey, palette, fx, surfaces, decor, false);
    }

    UiSkin(String id, SkinStyle style, String langKey, UiPalette palette, UiFxPalette fx, UiSurfaces surfaces,
        UiDecor decor, boolean v8) {
        this.id = id;
        this.style = style;
        this.themeId = (v8 ? V8Skins.THEME_PREFIX : "miaoui:") + id;
        this.langKey = langKey;
        this.palette = palette;
        this.fx = fx;
        this.surfaces = surfaces;
        this.decor = decor;
        this.v8 = v8;
    }

    public String id() {
        return id;
    }

    public SkinStyle style() {
        return style;
    }

    public String themeId() {
        return themeId;
    }

    public String langKey() {
        return langKey;
    }

    public UiPalette palette() {
        return palette;
    }

    public UiFxPalette fx() {
        return fx;
    }

    public UiSurfaces surfaces() {
        return surfaces;
    }

    public UiDecor decor() {
        return decor;
    }

    public boolean isV8() {
        return v8;
    }

    @SideOnly(Side.CLIENT)
    public void registerMuiTheme() {
        ThemeBuilder<?> theme = new ThemeBuilder<>(themeId).defaultColor(0xFFFFFFFF)
            .defaultHoverColor(0xFFFFFFFF)
            .defaultIconColor(0xFFFFFFFF)
            .defaultIconHoverColor(0xFFFFFFFF)
            .defaultTextColor(palette.textBody())
            .defaultTextHoverColor(palette.textTitle())
            .defaultTextShadow(palette.textShadowOnSurface())
            .defaultTextHoverShadow(palette.textShadowOnSurface())
            .defaultBackground(IDrawable.NONE)
            .background(IThemeApi.BUTTON, surfaces.buttonNormal())
            .hoverBackground(IThemeApi.BUTTON, surfaces.buttonHover())
            .textColor(IThemeApi.BUTTON, palette.textOnButton())
            .textHoverColor(IThemeApi.BUTTON, palette.textOnButton())
            .textShadow(IThemeApi.BUTTON, palette.textShadowOnButton())
            .textHoverShadow(IThemeApi.BUTTON, palette.textShadowOnButton())
            .background(IThemeApi.CLOSE_BUTTON, surfaces.buttonNormal())
            .hoverBackground(IThemeApi.CLOSE_BUTTON, surfaces.buttonDangerHover())
            .textColor(IThemeApi.CLOSE_BUTTON, palette.textOnButton())
            .textHoverColor(IThemeApi.CLOSE_BUTTON, 0xFFFFFFFF)
            .background(IThemeApi.SCROLLBAR, surfaces.scrollbarThumb())
            .widgetTheme(
                IThemeApi.TOGGLE_BUTTON,
                new SelectableTheme.Builder<>().background(surfaces.buttonNormal())
                    .selectedBackground(surfaces.buttonSelected())
                    .color(0xFFFFFFFF)
                    .selectedColor(0xFFFFFFFF)
                    .textColor(palette.textOnButton())
                    .selectedTextColor(palette.textOnButton())
                    .iconColor(0xFFFFFFFF)
                    .selectedIconColor(0xFFFFFFFF))
            .widgetThemeHover(
                IThemeApi.TOGGLE_BUTTON,
                new SelectableTheme.Builder<>().background(surfaces.buttonHover())
                    .selectedBackground(surfaces.buttonSelectedHover())
                    .color(0xFFFFFFFF)
                    .selectedColor(0xFFFFFFFF)
                    .textColor(palette.textOnButton())
                    .selectedTextColor(palette.textOnButton())
                    .iconColor(0xFFFFFFFF)
                    .selectedIconColor(0xFFFFFFFF))
            .widgetTheme(
                IThemeApi.TEXT_FIELD,
                new TextFieldTheme.Builder<>().background(surfaces.input())
                    .color(0xFFFFFFFF)
                    .textColor(palette.textTitle())
                    .hintColor(palette.textMuted())
                    .markedColor(palette.rowSelected()));

        JsonArray panelLayers = new JsonArray();
        panelLayers.add(DrawableSerialization.serialize(surfaces.panelTile()));
        panelLayers.add(DrawableSerialization.serialize(surfaces.panelFrame()));
        JsonObject panelJson = new JsonObject();
        panelJson.add(IThemeApi.BACKGROUND, panelLayers);
        theme.getJson()
            .add(IThemeApi.PANEL.getFullName(), panelJson);
        theme.getJson()
            .getAsJsonObject(IThemeApi.TOGGLE_BUTTON.getFullName())
            .addProperty(IThemeApi.SELECTED_TEXT_SHADOW, palette.textShadowOnButton());
        theme.getJson()
            .getAsJsonObject(IThemeApi.TOGGLE_BUTTON.getFullName() + IThemeApi.HOVER_SUFFIX)
            .addProperty(IThemeApi.SELECTED_TEXT_SHADOW, palette.textShadowOnButton());
        theme.textShadow(IThemeApi.TOGGLE_BUTTON, palette.textShadowOnButton())
            .textHoverShadow(IThemeApi.TOGGLE_BUTTON, palette.textShadowOnButton());
        if (v8) {
            Context context = new Context(this);
            IDrawable normal = V8ControlSurfaces.texture(context, Surface.SLOT);
            IDrawable hovered = V8ControlSurfaces.texture(context, Surface.SLOT_HOVER);
            for (WidgetThemeKey<SlotTheme> slot : Arrays.asList(
                IThemeApi.ITEM_SLOT,
                IThemeApi.ITEM_SLOT_PLAYER,
                IThemeApi.ITEM_SLOT_PLAYER_MAIN_INV,
                IThemeApi.ITEM_SLOT_PLAYER_HOTBAR,
                IThemeApi.ITEM_SLOT_PLAYER_ARMOR,
                IThemeApi.FLUID_SLOT)) {
                theme.widgetTheme(
                    slot,
                    new SlotTheme.Builder<>().background(normal)
                        .hoverColor(0x16FFFFFF))
                    .widgetThemeHover(
                        slot,
                        new SlotTheme.Builder<>().background(hovered)
                            .hoverColor(0x16FFFFFF));
            }
        }
        IThemeApi.get()
            .registerTheme(theme);
    }

    public static UiSurfaces loadSurfaces(String skinId) {
        UITexture tile = UITexture.builder()
            .location("miaoui", "textures/skins/" + skinId + "/panel_tile.png")
            .tiled(32, 32)
            .nonOpaque()
            .build()
            .withColorOverride(0xFFFFFFFF)
            .register("miaoui:skins/" + skinId + "/panel_tile");
        UITexture frame = nineSlice(skinId, "panel_frame", 24, 24, 6);
        IDrawable panelBg = new DrawableStack(tile, frame);
        return new UiSurfaces(
            tile,
            frame,
            panelBg,
            nineSlice(skinId, "card", 20, 20, 5),
            nineSlice(skinId, "inset", 18, 18, 3),
            nineSlice(skinId, "button_normal", 18, 18, 4),
            nineSlice(skinId, "button_hover", 18, 18, 4),
            nineSlice(skinId, "button_pressed", 18, 18, 4),
            nineSlice(skinId, "button_selected", 18, 18, 4),
            nineSlice(skinId, "button_selected_hover", 18, 18, 4),
            nineSlice(skinId, "button_disabled", 18, 18, 4),
            nineSlice(skinId, "button_primary", 18, 18, 4),
            nineSlice(skinId, "button_primary_hover", 18, 18, 4),
            nineSlice(skinId, "button_danger", 18, 18, 4),
            nineSlice(skinId, "button_danger_hover", 18, 18, 4),
            nineSlice(skinId, "button_success", 18, 18, 4),
            nineSlice(skinId, "button_success_hover", 18, 18, 4),
            nineSlice(skinId, "tool_normal", 18, 18, 4),
            nineSlice(skinId, "tool_hover", 18, 18, 4),
            nineSlice(skinId, "tool_active", 18, 18, 4),
            nineSlice(skinId, "input", 18, 18, 3),
            nineSlice(skinId, "input_focus", 18, 18, 3),
            nineSlice(skinId, "tab_active", 20, 18, 5),
            nineSlice(skinId, "tab_inactive", 20, 18, 5),
            nineSlice(skinId, "side_tab_active", 18, 20, 5),
            nineSlice(skinId, "side_tab_inactive", 18, 20, 5),
            nineSlice(skinId, "scrollbar_track", 8, 16, 2),
            nineSlice(skinId, "scrollbar_thumb", 8, 16, 2),
            nineSlice(skinId, "progress_track", 18, 12, 3),
            full(skinId, "progress_fill", 32, 12),
            full(skinId, "switch_track_off", 26, 14),
            full(skinId, "switch_track_on", 26, 14),
            full(skinId, "switch_knob", 12, 12),
            nineSlice(skinId, "badge", 14, 14, 3));
    }

    public static UiDecor loadDecor(String skinId, boolean hasEarSilhouette, boolean cutePawMotif,
        String shortBookmarkLabel, String tagline) {
        UITexture divider = full(skinId, "decor_divider", 24, 10);
        UITexture earCap = full(skinId, "ear_cap", 14, 8);
        return new UiDecor(divider, earCap, hasEarSilhouette, cutePawMotif, shortBookmarkLabel, tagline);
    }

    private static UITexture nineSlice(String skinId, String name, int w, int h, int border) {
        return UITexture.builder()
            .location("miaoui", "textures/skins/" + skinId + "/" + name + ".png")
            .imageSize(w, h)
            .adaptable(border)
            .nonOpaque()
            .build()
            .withColorOverride(0xFFFFFFFF)
            .register("miaoui:skins/" + skinId + "/" + name);
    }

    private static UITexture full(String skinId, String name, int w, int h) {
        return UITexture.builder()
            .location("miaoui", "textures/skins/" + skinId + "/" + name + ".png")
            .imageSize(w, h)
            .nonOpaque()
            .build()
            .withColorOverride(0xFFFFFFFF)
            .register("miaoui:skins/" + skinId + "/" + name);
    }

    /** Cached 12x12 clean pixel icon textures (60+ icons). */
    public static final class Icons {

        private static final Map<String, UITexture> CACHE = new LinkedHashMap<>();

        private Icons() {}

        public static UITexture get(String name) {
            if (name == null || name.isEmpty()) return null;
            return CACHE.computeIfAbsent(
                name,
                key -> UITexture.builder()
                    .location("miaoui", "textures/icons/" + key + ".png")
                    .imageSize(12, 12)
                    .nonOpaque()
                    .build()
                    .register("miaoui:icons/" + key));
        }
    }

    public static final class Context {

        private UiSkin current;
        private Consumer<String> applyTheme;
        private final List<Consumer<UiSkin>> listeners = new ArrayList<>();

        public Context(UiSkin initial) {
            this.current = initial;
        }

        public UiSkin skin() {
            return current;
        }

        /** Connects a client screen to this context's current selection. */
        @SideOnly(Side.CLIENT)
        public void attachScreen(ModularScreen screen) {
            if (screen == null) {
                applyTheme = null;
                return;
            }
            Consumer<String> screenTheme = screen::useTheme;
            applyTheme = screenTheme.andThen(screen.getMainPanel()::themeOverride);
            updateTheme();
        }

        /** Connects one panel, including a child panel whose parent uses a different theme. */
        public void attachPanel(ModularPanel panel) {
            applyTheme = panel == null ? null : panel::themeOverride;
            updateTheme();
        }

        private void updateTheme() {
            if (applyTheme != null && current != null) applyTheme.accept(current.themeId());
        }

        public void setSkin(UiSkin next) {
            if (next == null || next == current) return;
            current = next;
            updateTheme();
            for (Consumer<UiSkin> listener : listeners) {
                listener.accept(next);
            }
        }

        public void onChange(Consumer<UiSkin> listener) {
            listeners.add(listener);
        }
    }

    public static final class Registry {

        private static final Map<String, UiSkin> SKINS = new LinkedHashMap<>();

        private Registry() {}

        public static void register(UiSkin skin) {
            SKINS.put(skin.id(), skin);
        }

        public static UiSkin get(String id) {
            return SKINS.get(id);
        }

        public static List<UiSkin> all() {
            return Collections.unmodifiableList(new ArrayList<>(SKINS.values()));
        }
    }
}
