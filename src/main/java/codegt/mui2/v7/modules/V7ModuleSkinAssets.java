// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.HashMap;
import java.util.Map;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.viewport.GuiContext;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V8ControlSurfaces.Surface;

/**
 * Editable 5-skin pixel-art asset registry and chunky 2px palette tokens shared by all 15 V7 modules.
 *
 * <p>
 * PNG slices live under {@code assets/miaoui/textures/v7modules/<skin>/} inside this module pack and
 * can be edited directly or regenerated via {@code tools/generate_skin_assets.py}. Every texture maps
 * back to an explicit pixel-art fallback if an external host omits the optional PNG bundle.
 */
public final class V7ModuleSkinAssets {

    public static final class SkinSet {

        public final String skinId;
        public final UITexture canvasFrame;
        public final UITexture slotOpen;
        public final UITexture slotRowLock;
        public final UITexture slotColLock;
        public final UITexture slotDisabled;
        public final UITexture slotAePattern;
        public final UITexture tankFrame;
        public final UITexture btnToolNormal;
        public final UITexture btnToolHover;
        public final UITexture btnToolSelected;
        public final UITexture btnToolSelectedHover;
        public final UITexture btnToolDisabled;
        public final UITexture rowNormal;
        public final UITexture rowHover;
        public final UITexture rowSelected;
        public final UITexture wheelRing;
        public final UITexture wheelCenter;
        public final UITexture badgePill;

        SkinSet(String skinId) {
            this.skinId = skinId;
            this.canvasFrame = nineSlice(skinId, "canvas_frame", 24, 24, 6);
            this.slotOpen = fullSprite(skinId, "slot_open", 18, 18);
            this.slotRowLock = fullSprite(skinId, "slot_row_lock", 18, 18);
            this.slotColLock = fullSprite(skinId, "slot_col_lock", 18, 18);
            this.slotDisabled = fullSprite(skinId, "slot_disabled", 18, 18);
            this.slotAePattern = fullSprite(skinId, "slot_ae_pattern", 18, 18);
            this.tankFrame = nineSlice(skinId, "tank_frame", 18, 36, 4);
            this.btnToolNormal = nineSlice(skinId, "btn_tool_normal", 18, 18, 4);
            this.btnToolHover = nineSlice(skinId, "btn_tool_hover", 18, 18, 4);
            this.btnToolSelected = nineSlice(skinId, "btn_tool_selected", 18, 18, 4);
            this.btnToolSelectedHover = nineSlice(skinId, "btn_tool_selected_hover", 18, 18, 4);
            this.btnToolDisabled = nineSlice(skinId, "btn_tool_disabled", 18, 18, 4);
            this.rowNormal = nineSlice(skinId, "row_normal", 24, 20, 4);
            this.rowHover = nineSlice(skinId, "row_hover", 24, 20, 4);
            this.rowSelected = nineSlice(skinId, "row_selected", 24, 20, 4);
            this.wheelRing = fullSprite(skinId, "wheel_ring", 64, 64);
            this.wheelCenter = fullSprite(skinId, "wheel_center", 24, 24);
            this.badgePill = nineSlice(skinId, "badge_pill", 16, 12, 3);
        }

        SkinSet(String skinId, UiSkin.Context skin) {
            this.skinId = skinId;
            this.canvasFrame = V8ControlSurfaces.texture(skin, Surface.PANEL_FRAME);
            this.slotOpen = V8ControlSurfaces.texture(skin, Surface.SLOT);
            this.slotRowLock = V8ControlSurfaces.texture(skin, Surface.SLOT_ROW_LOCKED);
            this.slotColLock = V8ControlSurfaces.texture(skin, Surface.SLOT_COLUMN_LOCKED);
            this.slotDisabled = V8ControlSurfaces.texture(skin, Surface.SLOT_DISABLED_MARK);
            this.slotAePattern = V8ControlSurfaces.texture(skin, Surface.SLOT_PATTERN);
            this.tankFrame = V8ControlSurfaces.texture(skin, Surface.TANK_FRAME);
            this.btnToolNormal = V8ControlSurfaces.texture(skin, Surface.BUTTON_NORMAL);
            this.btnToolHover = V8ControlSurfaces.texture(skin, Surface.BUTTON_HOVER);
            this.btnToolSelected = V8ControlSurfaces.texture(skin, Surface.BUTTON_SELECTED);
            this.btnToolSelectedHover = V8ControlSurfaces.texture(skin, Surface.BUTTON_SELECTED_HOVER);
            this.btnToolDisabled = V8ControlSurfaces.texture(skin, Surface.BUTTON_DISABLED);
            this.rowNormal = V8ControlSurfaces.texture(skin, Surface.ITEM_CELL);
            this.rowHover = V8ControlSurfaces.texture(skin, Surface.ITEM_CELL_HOVER);
            this.rowSelected = V8ControlSurfaces.texture(skin, Surface.ITEM_CELL_SELECTED);
            this.wheelRing = V8ControlSurfaces.texture(skin, Surface.WHEEL_RING);
            this.wheelCenter = V8ControlSurfaces.texture(skin, Surface.WHEEL_CENTER);
            this.badgePill = V8ControlSurfaces.texture(skin, Surface.READOUT_BADGE);
        }
    }

    public static final class Tokens {

        public final boolean light;
        public final int outline;
        public final int bevelLight;
        public final int bevelDark;
        public final int surfaceBg;
        public final int insetBg;
        public final int chartBg;
        public final int gridLine;
        public final int axisLine;
        public final int accent;
        public final int accentBright;
        public final int seriesPrimary;
        public final int seriesSecondary;
        public final int rowLock;
        public final int colLock;
        public final int aeTint;
        public final int textPrimary;
        public final int textMuted;
        public final int textDisabled;
        public final int badgeBg;
        public final int badgeText;
        public final int wheelSectorFill;
        public final int wheelSectorHover;
        public final int wheelSectorActive;
        public final int divider;
        public final int scrim;
        public final int statusOnline;
        public final int statusWarn;
        public final int statusError;
        public final int statusInfo;

        Tokens(boolean light, int outline, int bevelLight, int bevelDark, int surfaceBg, int insetBg, int chartBg,
            int gridLine, int axisLine, int accent, int accentBright, int seriesPrimary, int seriesSecondary,
            int rowLock, int colLock, int aeTint, int textPrimary, int textMuted, int textDisabled, int badgeBg,
            int badgeText, int wheelSectorFill, int wheelSectorHover, int wheelSectorActive) {
            this.light = light;
            this.outline = outline;
            this.bevelLight = bevelLight;
            this.bevelDark = bevelDark;
            this.surfaceBg = surfaceBg;
            this.insetBg = insetBg;
            this.chartBg = chartBg;
            this.gridLine = gridLine;
            this.axisLine = axisLine;
            this.accent = accent;
            this.accentBright = accentBright;
            this.seriesPrimary = seriesPrimary;
            this.seriesSecondary = seriesSecondary;
            this.rowLock = rowLock;
            this.colLock = colLock;
            this.aeTint = aeTint;
            this.textPrimary = textPrimary;
            this.textMuted = textMuted;
            this.textDisabled = textDisabled;
            this.badgeBg = badgeBg;
            this.badgeText = badgeText;
            this.wheelSectorFill = wheelSectorFill;
            this.wheelSectorHover = wheelSectorHover;
            this.wheelSectorActive = wheelSectorActive;
            this.divider = light ? 0x667A5226 : 0x667FA4BE;
            this.scrim = 0xAA0A0E14;
            // Status captions share these inks with the chart legend. Keep the lamp highlights separate.
            this.statusOnline = light ? 0xFF225C3C : 0xFF86E7B5;
            this.statusWarn = light ? 0xFF75410B : 0xFFFFCB75;
            this.statusError = light ? 0xFF8D2925 : 0xFFFF9596;
            this.statusInfo = light ? 0xFF22547A : 0xFF97D5FA;
        }
    }

    private static final Map<String, SkinSet> CACHE = new HashMap<String, SkinSet>();
    private static final Map<String, SkinSet> V8_CACHE = new HashMap<String, SkinSet>();
    private static final Map<String, Tokens> TOKENS = new HashMap<String, Tokens>();
    static final Tokens V9_NEKO = nekoPalette(0xFFFFF6DA, 0xFFF2E5C7, 0xFFDCC59F, 0xFF92541F, 0xFF6B4C32);

    static {
        TOKENS.put("neko", nekoPalette(0xFFFFEBAA, 0xFFFFF5D4, 0xFFEBD29A, 0xFFD47A10, 0xFF6B461E));
        TOKENS.put(
            "nekonight",
            new Tokens(
                false,
                0xFF0D1530,
                0xFF788CAF,
                0xFF273653,
                0xFF1C2946,
                0xFF111B33,
                0xFF19243F,
                0x59637E9D,
                0xFFB2C8E2,
                0xFFFFCF77,
                0xFFFFE5A5,
                0xFFFFD385,
                0xFF86F3D4,
                0xFFE36D7D,
                0xFF7FADE5,
                0xFF79CFC8,
                0xFFFFF3DA,
                0xFFBED3E4,
                0xFF95ABC4,
                0xED13203A,
                0xFFFFDF9E,
                0xDE1F2F4E,
                0xEE425F83,
                0xFF775436));
        TOKENS.put(
            "scifi",
            new Tokens(
                false,
                0xFF09131E,
                0xFF80B6CD,
                0xFF1E3F58,
                0xFF17293A,
                0xFF0A141E,
                0xFF101F2E,
                0x4A6B9EC0,
                0xFF9ACCE8,
                0xFF8ECDDF,
                0xFFB3E4F4,
                0xFF7AD9FF,
                0xFFFFC86B,
                0xFFE0635A,
                0xFF79A8F0,
                0xFF64E0FF,
                0xFFEAF6FF,
                0xFF9EC4DE,
                0xFF7D9DB5,
                0xEE0C1A26,
                0xFFEAF7FF,
                0xDD132638,
                0xEE2B6A94,
                0xFF4698CC));
        TOKENS.put(
            "industrial",
            new Tokens(
                false,
                0xFF0D1116,
                0xFF7B8B9C,
                0xFF2B333E,
                0xFF29323D,
                0xFF12171D,
                0xFF141920,
                0x4A6C7A8C,
                0xFFA6B4C6,
                0xFFF0B25D,
                0xFFFFCA64,
                0xFFF2A93B,
                0xFF63C5DA,
                0xFFD94A38,
                0xFF4E83B8,
                0xFF58B8D0,
                0xFFEDF2F8,
                0xFFAAB8CA,
                0xFF8391A2,
                0xEE11151B,
                0xFFFFE5B4,
                0xDD1F252D,
                0xEE7D541B,
                0xFFC28226));
        TOKENS.put(
            "kraft",
            new Tokens(
                true,
                0xFF392310,
                0xFFF3E5C6,
                0xFF896842,
                0xFFE8D6B1,
                0xFFD1B98D,
                0xFFECDBB8,
                0x557C5A32,
                0xFF4A2E14,
                0xFF823A1A,
                0xFFC96A2E,
                0xFF9E3B16,
                0xFF2A627D,
                0xFFB83528,
                0xFF395D8C,
                0xFF2E7B8C,
                0xFF2B180B,
                0xFF563A1F,
                0xFF5A422B,
                0xE6332010,
                0xFFF7E8CC,
                0xDD3B291B,
                0xEE965C2B,
                0xFFC27B38));
        TOKENS.put(
            "enamel",
            new Tokens(
                false,
                0xFF09140F,
                0xFF76B498,
                0xFF204837,
                0xFF1D352C,
                0xFF0B1711,
                0xFF112019,
                0x4A689C82,
                0xFF9FD0B8,
                0xFFE1C076,
                0xFFF6DC94,
                0xFF7EE0B2,
                0xFFF0C66A,
                0xFFD9574B,
                0xFF5E9AD4,
                0xFF70D4C0,
                0xFFECFAF2,
                0xFFA2CCB8,
                0xFF7FA090,
                0xEE0C1A14,
                0xFFF2F9F4,
                0xDD13271E,
                0xEE2D684E,
                0xFF44916E));
    }

    private V7ModuleSkinAssets() {}

    private static Tokens nekoPalette(int bevelLight, int surfaceBg, int insetBg, int accent, int textMuted) {
        return new Tokens(
            true,
            0xFF55331D,
            bevelLight,
            0xFFAB8056,
            surfaceBg,
            insetBg,
            0xFFFFF8DC,
            0x55986E34,
            0xFF5A3412,
            accent,
            0xFFF8BC53,
            0xFFC85408,
            0xFF2878A8,
            0xFFC93B2B,
            0xFF3E6FB0,
            0xFF2E8FAE,
            0xFF341A06,
            textMuted,
            0xFF735538,
            0xE6341C08,
            0xFFFFF0C2,
            0xDD382412,
            0xEEB8781C,
            0xFFE8A428);
    }

    public static String normalizeSkinId(UiSkin.Context skin) {
        return knownId(skin == null ? null : skin.skin());
    }

    static String knownId(UiSkin skin) {
        return skin != null && TOKENS.containsKey(skin.id()) ? skin.id() : "neko";
    }

    public static SkinSet of(UiSkin.Context skin) {
        String id = normalizeSkinId(skin);
        if (V8ControlSurfaces.isMounted(skin)) {
            return V8_CACHE.computeIfAbsent(id, key -> new SkinSet(key, skin));
        }
        return CACHE.computeIfAbsent(id, SkinSet::new);
    }

    public static Tokens tokens(UiSkin.Context skin) {
        return forSkin(skin == null ? null : skin.skin());
    }

    /** Geometry and luminance are independent. Both Neko modes share the same craft and geometry. */
    public static Tokens forSkin(UiSkin skin) {
        String id = knownId(skin);
        return skin != null && skin.isV8() ? v8Palette(id) : TOKENS.get(id);
    }

    /** Resolves an opt-in palette even while V8Skins is assembling its surfaces from a classic skin. */
    public static Tokens v8Tokens(UiSkin.Context skin) {
        return v8Palette(normalizeSkinId(skin));
    }

    static Tokens v8Palette(String id) {
        return "neko".equals(id) ? V9_NEKO : TOKENS.get(id);
    }

    /** Chunky 2px Bresenham pixel line used by charts, node edges, and wheel spokes. */
    public static void drawPixelLine(int x0, int y0, int x1, int y1, int color, int thickness) {
        int t = Math.max(1, thickness);
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        int x = x0;
        int y = y0;
        int half = t / 2;
        int guard = dx + dy + 4;
        while (guard-- > 0) {
            GuiDraw.drawRect(x - half, y - half, t, t, color);
            if (x == x1 && y == y1) break;
            int e2 = err * 2;
            if (e2 > -dy) {
                err -= dy;
                x += sx;
            }
            if (e2 < dx) {
                err += dx;
                y += sy;
            }
        }
    }

    /** Draws a chunky directional-bevel pixel frame with subtle corner rivets (anti-flat aesthetic). */
    public static void drawChunkyFrame(int x, int y, int w, int h, int outline, int inner, int fill) {
        if (w < 6 || h < 6) return;
        if ((fill >>> 24) != 0) {
            GuiDraw.drawRect(x + 1, y + 1, w - 2, h - 2, fill);
        }
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, outline);
        // Directional 3D pixel bevel: bright top/left lip, deep bottom/right edge
        int topHi = PixelDigitRenderer.brighten(inner, 0.28f);
        int botLo = PixelDigitRenderer.darken(inner, 0.68f);
        GuiDraw.drawRect(x + 1, y + 1, Math.max(1, w - 2), 1, topHi);
        GuiDraw.drawRect(x + 1, y + 1, 1, Math.max(1, h - 2), topHi);
        GuiDraw.drawRect(x + 1, y + h - 2, Math.max(1, w - 2), 1, botLo);
        GuiDraw.drawRect(x + w - 2, y + 1, 1, Math.max(1, h - 2), botLo);
        // Subtle 1px pixel corner rivets inside large panels
        if (w >= 32 && h >= 20) {
            GuiDraw.drawRect(x + 2, y + 2, 1, 1, PixelDigitRenderer.withAlpha(topHi, 0xAA));
            GuiDraw.drawRect(x + w - 3, y + 2, 1, 1, PixelDigitRenderer.withAlpha(topHi, 0x88));
            GuiDraw.drawRect(x + 2, y + h - 3, 1, 1, PixelDigitRenderer.withAlpha(botLo, 0xBB));
            GuiDraw.drawRect(x + w - 3, y + h - 3, 1, 1, PixelDigitRenderer.withAlpha(botLo, 0xBB));
        }
    }

    /** Draws a high-contrast pixel pill badge with dark outline. */
    public static void drawBadgePill(ModularGuiContext context, UiSkin.Context skin, int x, int y, int w, int h,
        int accentColor, WidgetTheme theme) {
        Tokens tk = tokens(skin);
        if (V8ControlSurfaces.isMounted(skin)) {
            of(skin).badgePill.draw(context, x, y, w, h, theme);
        } else {
            GuiDraw.drawRect(x, y, w, h, tk.badgeBg);
            GuiDraw.drawBorderInsideXYWH(x, y, w, h, tk.outline);
        }
        GuiDraw.drawRect(x + 1, y + 1, Math.max(1, w - 2), 1, accentColor);
    }

    public static IDrawable safeTexture(UITexture texture) {
        return new IDrawable() {

            @Override
            public void draw(GuiContext context, int x, int y, int width, int height, WidgetTheme widgetTheme) {
                texture.draw(context, x, y, width, height, widgetTheme);
            }
        };
    }

    private static UITexture nineSlice(String skinId, String name, int w, int h, int border) {
        return UITexture.builder()
            .location("miaoui", "textures/v7modules/" + skinId + "/" + name + ".png")
            .imageSize(w, h)
            .adaptable(border)
            .nonOpaque()
            .build()
            .withColorOverride(0xFFFFFFFF);
    }

    private static UITexture fullSprite(String skinId, String name, int w, int h) {
        return UITexture.builder()
            .location("miaoui", "textures/v7modules/" + skinId + "/" + name + ".png")
            .imageSize(w, h)
            .fullImage()
            .nonOpaque()
            .build()
            .withColorOverride(0xFFFFFFFF);
    }
}
