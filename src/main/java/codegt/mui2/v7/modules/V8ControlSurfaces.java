// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

import net.minecraft.util.ResourceLocation;

import org.lwjgl.input.Mouse;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.viewport.GuiContext;
import com.cleanroommc.modularui.screen.viewport.LocatedWidget;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.screen.viewport.TransformationMatrix;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.widget.scroll.ScrollArea;
import com.cleanroommc.modularui.widget.scroll.ScrollData;
import com.cleanroommc.modularui.widget.sizer.Area;
import com.cleanroommc.modularui.widgets.AbstractCycleButtonWidget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.modularui.widgets.textfield.BaseTextFieldWidget;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 pixel surfaces for existing MUI2 widgets. The widgets still own input, content and layout.
 *
 * <p>
 * Physical silhouette separation across all 5 skins:
 * 1. Buttons: proud 3D raised keycaps with bright 1px top lip, chunky 2px physical bottom skirt,
 * tactile hover highlight, 1px sink on press, and unmistakable glowing latch bar when selected.
 * 2. Text inputs: deep recessed writing wells with 2px top cast shadow, distinctly darker cavity
 * fill, and breathing accent focus ring when active.
 * 3. Slots: crisp square recessed wells with 4 inner corner detents that keep native item/fluid
 * icons unobstructed.
 * 4. Neko ears: authentic 18x10 stepped-slope pixel ears (scaled from the 14x8 template silhouette)
 * with warm peach-pink inner ear, high-contrast outline for light/dark backdrops, and independent
 * left/right breathing + playful twitch animations (Neko skin only).
 */
public final class V8ControlSurfaces {

    public enum Surface {
        PANEL_BODY,
        PANEL_FRAME,
        CARD,
        INSET,
        SLOT,
        SLOT_HOVER,
        SLOT_SELECTED,
        SLOT_READ_ONLY,
        SLOT_DISABLED,
        SLOT_RIM,
        SLOT_RIM_HOVER,
        SLOT_ROW_LOCKED,
        SLOT_COLUMN_LOCKED,
        SLOT_SELECTED_MARK,
        SLOT_DISABLED_MARK,
        SLOT_PATTERN,
        TANK_FRAME,
        ITEM_CELL,
        ITEM_CELL_HOVER,
        ITEM_CELL_SELECTED,
        BUTTON_NORMAL,
        BUTTON_HOVER,
        BUTTON_PRESSED,
        BUTTON_SELECTED,
        BUTTON_SELECTED_HOVER,
        BUTTON_DISABLED,
        BUTTON_PRIMARY,
        BUTTON_PRIMARY_HOVER,
        BUTTON_DANGER,
        BUTTON_DANGER_HOVER,
        BUTTON_SUCCESS,
        BUTTON_SUCCESS_HOVER,
        INPUT,
        INPUT_FOCUS,
        INPUT_READ_ONLY,
        TAB_ACTIVE,
        TAB_INACTIVE,
        SIDE_TAB_ACTIVE,
        SIDE_TAB_INACTIVE,
        SCROLLBAR_TRACK,
        SCROLLBAR_THUMB,
        SWITCH_TRACK_OFF,
        SWITCH_TRACK_ON,
        SWITCH_KNOB,
        PROGRESS_TRACK,
        PROGRESS_FILL,
        BADGE,
        READOUT_BADGE,
        DIVIDER_EMBLEM,
        EAR_CAP,
        WHEEL_RING,
        WHEEL_CENTER
    }

    /** 18x10 sculpted Neko ear frames derived from the 14x8 template ear_cap.png silhouette. */
    private static final String[] NEKO_EAR_IDLE = { ".....###..........", "....#122#.........", "...#12332#........",
        "...#23pp32#.......", "..#23pPPp32#......", "..#23pPPpp32#.....", "..#24pPPPpp32#....", "..#444pPPp442#....",
        "..#44444444442#...", "..5444444444445..." };

    private static final String[] NEKO_EAR_PERK = { ".....##...........", "....#12#..........", "....#232#.........",
        "...#12pp2#........", "...#23pPp32#......", "..#23pPPPp32#.....", "..#23pPPPpp32#....", "..#244pPPp432#....",
        "..#44444444442#...", "..5444444444445..." };

    private static final String[] NEKO_EAR_TWITCH = { "..................", "..................", "..####............",
        ".#1222###.........", ".#233pp32##.......", ".#23pPPpp32#......", "..#24pPPpp32#.....", "..#444pPp4442#....",
        "..#44444444442#...", "..5444444444445..." };

    private static final Map<String, EnumMap<Surface, UITexture>> TEXTURES = new HashMap<>();

    private V8ControlSurfaces() {}

    public static boolean isMounted(UiSkin.Context skin) {
        return skin != null && skin.skin() != null
            && skin.skin()
                .isV8();
    }

    static boolean primaryPressed() {
        return Mouse.isCreated() && Mouse.isButtonDown(0);
    }

    public static synchronized UITexture texture(UiSkin.Context skin, Surface surface) {
        String id = V7ModuleSkinAssets.normalizeSkinId(skin);
        return TEXTURES.computeIfAbsent(id, ignored -> new EnumMap<>(Surface.class))
            .computeIfAbsent(surface, kind -> {
                ResourceLocation key = new ResourceLocation(
                    "miaoui",
                    "v8/" + id
                        + "/"
                        + kind.name()
                            .toLowerCase(Locale.ROOT));
                return new PixelSurface(id, key, kind, V7ModuleSkinAssets.v8Tokens(skin), 0, 0, 1, 1)
                    .register(key.toString());
            });
    }

    /** Tracks a native action's selection and availability without touching its event handlers. */
    public static IDrawable buttonFace(UiSkin.Context skin, ButtonWidget<?> owner, BooleanSupplier available,
        BooleanSupplier selected, DomainIconButton.KeyTone tone) {
        return (context, x, y, w, h, theme) -> drawButton(
            V7ModuleSkinAssets.v8Tokens(skin),
            x,
            y,
            w,
            h,
            available.getAsBoolean(),
            selected != null && selected.getAsBoolean(),
            owner.isHovering(),
            owner.isHovering() && primaryPressed(),
            tone);
    }

    /** Keep the native document, selection and key handlers while drawing the active V8 input face. */
    public static <W extends BaseTextFieldWidget<W>> W skinInput(UiSkin.Context skin, W field) {
        V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.v8Tokens(skin);
        field.disableHoverBackground();
        field.background((context, x, y, w, h, theme) -> {
            field.setTextColor(field.isEnabled() ? colors.textPrimary : colors.textDisabled);
            field.hintColor(colors.textMuted);
            field.setMarkedColor(PixelDigitRenderer.withAlpha(colors.accent, 0x85));
            Surface face = field.isEnabled() ? (field.isFocused() ? Surface.INPUT_FOCUS : Surface.INPUT)
                : Surface.INPUT_READ_ONLY;
            texture(skin, face).draw(context, x, y, w, h, theme);
        });
        return field;
    }

    /** The native slot retains its sync handler, item renderer and hit area. */
    public static IDrawable slotFace(UiSkin.Context skin, ItemSlot owner) {
        return (context, x, y, w, h, theme) -> texture(skin, slotState(owner)).draw(context, x, y, w, h, theme);
    }

    /** Renders a linear meter from the widget's existing animated value and semantic fill colors. */
    public static void progressBar(UiSkin.Context skin, int x, int y, int w, int h, float fraction, int fill,
        int shade) {
        V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.v8Tokens(skin);
        paint(V7ModuleSkinAssets.normalizeSkinId(skin), colors, Surface.PROGRESS_TRACK, x, y, w, h);
        int pad = h >= 7 ? 2 : 1;
        int innerWidth = Math.max(0, w - 2 * pad);
        int fillWidth = Math.round(innerWidth * Math.max(0, Math.min(1, fraction)));
        drawProgress(
            x + pad,
            y + pad,
            fillWidth,
            h - 2 * pad,
            false,
            0,
            fill,
            PixelDigitRenderer.brighten(fill, .34f),
            shade);
    }

    /**
     * Draws both animated 18x10 Neko ears on the panel top edge with independent left/right phases
     * (idle breathing perk + staggered playful ear twitch + optional hover perk near top corners).
     * Strictly no-op on non-Neko skins.
     */
    public static void drawAnimatedEarPair(GuiContext context, UiSkin skin, int leftX, int rightX, int topY) {
        if (skin == null || !"neko".equals(skin.id())) return;

        boolean hoverLeft = false;
        boolean hoverRight = false;
        if (context != null) {
            int mx = context.getMouseX();
            int my = context.getMouseY();
            if (my >= topY - 8 && my <= topY + 26) {
                hoverLeft = mx >= leftX - 10 && mx <= leftX + 42;
                hoverRight = mx >= rightX - 28 && mx <= rightX + 26;
            }
        }

        // Align 18x10 sprites cleanly on the legacy 14x8 anchor (protect top 2px ear tip on tight narrow viewports)
        int drawLeftX = leftX - 1;
        int drawRightX = rightX - 3;
        int drawY = topY - 1;
        if (context != null && context.peek() != null) {
            int screenTopY = context.peek()
                .transformY(0, drawY);
            if (screenTopY < 0) {
                drawY -= screenTopY;
            }
        }

        String[] leftFrame = resolveNekoEarFrame(false, hoverLeft);
        String[] rightFrame = resolveNekoEarFrame(true, hoverRight);
        drawNekoEarSprite(leftFrame, drawLeftX, drawY, false);
        drawNekoEarSprite(rightFrame, drawRightX, drawY, true);
    }

    private static String[] resolveNekoEarFrame(boolean rightEar, boolean mouseNear) {
        long scaled = Math.round(V8MotionClock.nowMs() * (double) UiClock.motionSpeed());
        if (mouseNear) {
            long flick = Math.floorMod(scaled, 1400L);
            return (flick >= 120L && flick < 260L) ? NEKO_EAR_TWITCH : NEKO_EAR_PERK;
        }
        long period = rightEar ? 5100L : 3900L;
        long phase = Math.floorMod(scaled + (rightEar ? 900L : 0L), period);
        if (!rightEar) {
            if (phase >= 1560L && phase < 1630L) return NEKO_EAR_PERK;
            if (phase >= 1630L && phase < 1810L) return NEKO_EAR_TWITCH;
            if (phase >= 1810L && phase < 1890L) return NEKO_EAR_PERK;
            if (phase >= 2850L && phase < 3220L) return NEKO_EAR_PERK;
        } else {
            if (phase >= 2160L && phase < 2230L) return NEKO_EAR_PERK;
            if (phase >= 2230L && phase < 2410L) return NEKO_EAR_TWITCH;
            if (phase >= 2410L && phase < 2490L) return NEKO_EAR_PERK;
            if (phase >= 650L && phase < 1020L) return NEKO_EAR_PERK;
        }
        return NEKO_EAR_IDLE;
    }

    private static void drawNekoEarSprite(String[] sprite, int x, int y, boolean mirrorX) {
        int rows = sprite.length;
        int cols = sprite[0].length();
        for (int r = 0; r < rows; r++) {
            String row = sprite[r];
            for (int c = 0; c < cols; c++) {
                char ch = row.charAt(c);
                int col = nekoEarColor(ch);
                if (col == 0) continue;
                int px = mirrorX ? (x + (cols - 1 - c)) : (x + c);
                GuiDraw.drawRect(px, y + r, 1, 1, col);
            }
        }
    }

    private static int nekoEarColor(char ch) {
        switch (ch) {
            case '#':
                return 0xFF4A2006; // Crisp deep brown outline (legible on both light & dark backdrops)
            case '1':
                return 0xFFFFFBE4; // Cream highlight at ear tip
            case '2':
                return 0xFFFDD842; // Signature Neko warm gold outer ear
            case '3':
                return 0xFFFFF1C4; // Soft cream inner rim
            case 'p':
                return 0xFFFFCFB5; // Warm peach-pink inner ear highlight
            case 'P':
                return 0xFFF2A488; // Warm peach-pink inner ear shade
            case '4':
                return 0xFFE49D22; // Golden amber ear root matching Neko panel border
            case '5':
                return 0xFFC47A14; // Seamless root shadow seam onto frame top
            default:
                return 0;
        }
    }

    private static Surface slotState(ItemSlot owner) {
        if (owner.getSyncHandler() != null) {
            ModularSlot slot = owner.getSlot();
            if (slot != null && !slot.isPhantom() && !slot.isCanPut() && !slot.isCanTake()) {
                return Surface.SLOT_READ_ONLY;
            }
        }
        return owner.isHovering() ? Surface.SLOT_HOVER : Surface.SLOT;
    }

    static void drawButton(V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h, boolean available,
        boolean selected, boolean hovered, boolean pressed, DomainIconButton.KeyTone tone) {
        Surface surface;
        if (!available) surface = Surface.BUTTON_DISABLED;
        else if (selected && !pressed) surface = hovered ? Surface.BUTTON_SELECTED_HOVER : Surface.BUTTON_SELECTED;
        else if (tone == DomainIconButton.KeyTone.PRIMARY) {
            surface = hovered ? Surface.BUTTON_PRIMARY_HOVER : Surface.BUTTON_PRIMARY;
        } else if (tone == DomainIconButton.KeyTone.DESTRUCTIVE) {
            surface = hovered ? Surface.BUTTON_DANGER_HOVER : Surface.BUTTON_DANGER;
        } else surface = hovered ? Surface.BUTTON_HOVER : Surface.BUTTON_NORMAL;
        drawKeycap(colors, surface, x, y, w, h, available && selected, available && pressed);
    }

    private static void drawKeycap(V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w, int h,
        boolean marked, boolean held) {
        if (w <= 0 || h <= 0) return;
        boolean pressed = held || surface == Surface.BUTTON_PRESSED;
        boolean selected = marked || surface == Surface.BUTTON_SELECTED || surface == Surface.BUTTON_SELECTED_HOVER;
        boolean hover = surface == Surface.BUTTON_HOVER || surface == Surface.BUTTON_SELECTED_HOVER
            || surface == Surface.BUTTON_PRIMARY_HOVER
            || surface == Surface.BUTTON_DANGER_HOVER
            || surface == Surface.BUTTON_SUCCESS_HOVER;

        // Distinct raised keycap face clearly separated from both panel body & recessed input wells!
        float normalLift = colors.light ? 0.34f : 0.14f;
        float hoverLift = colors.light ? 0.38f : 0.17f;
        if (colors == V7ModuleSkinAssets.V9_NEKO) {
            normalLift = 0.20f;
            hoverLift = 0.18f;
        }
        int normalFace = PixelDigitRenderer.brighten(colors.surfaceBg, normalLift);
        int face = hover ? PixelDigitRenderer.brighten(normalFace, hoverLift) : normalFace;
        int rim = hover ? colors.accentBright : colors.bevelLight;
        int skirt = colors.bevelDark;
        int outline = colors.outline;
        int glowCol = 0;

        switch (surface) {
            case BUTTON_DISABLED:
                face = colors.light ? PixelDigitRenderer.darken(colors.surfaceBg, 0.90f)
                    : PixelDigitRenderer.darken(colors.surfaceBg, 0.78f);
                rim = PixelDigitRenderer.darken(colors.bevelLight, 0.70f);
                break;
            case BUTTON_PRIMARY:
            case BUTTON_PRIMARY_HOVER:
                face = PixelDigitRenderer.darken(colors.accent, hover ? 0.80f : 0.66f);
                rim = colors.accentBright;
                skirt = PixelDigitRenderer.darken(colors.accent, 0.38f);
                glowCol = hover ? colors.accentBright : 0;
                break;
            case BUTTON_DANGER:
            case BUTTON_DANGER_HOVER:
                face = PixelDigitRenderer.darken(colors.statusError, hover ? 0.82f : 0.66f);
                rim = PixelDigitRenderer.brighten(colors.statusError, 0.32f);
                skirt = PixelDigitRenderer.darken(colors.statusError, 0.38f);
                glowCol = hover ? colors.statusError : 0;
                break;
            case BUTTON_SUCCESS:
            case BUTTON_SUCCESS_HOVER:
                face = PixelDigitRenderer.darken(colors.statusOnline, hover ? 0.76f : 0.58f);
                rim = PixelDigitRenderer.brighten(colors.statusOnline, 0.36f);
                skirt = PixelDigitRenderer.darken(colors.statusOnline, 0.36f);
                glowCol = hover ? colors.statusOnline : 0;
                break;
            default:
                break;
        }

        if (selected && !pressed) {
            // Unmistakable latched-ON keycap: tinted accent-kissed recess + crisp bright frame + glowing bar!
            face = colors.light ? V8MotionClock.mixArgb(colors.surfaceBg, colors.accentBright, 0.34f)
                : V8MotionClock.mixArgb(colors.insetBg, colors.accent, 0.28f);
            rim = colors.accentBright;
            outline = colors.light ? colors.outline : V8MotionClock.mixArgb(colors.outline, colors.accentBright, 0.45f);
            glowCol = colors.accentBright;
        } else if (pressed) {
            face = colors.light ? PixelDigitRenderer.darken(colors.insetBg, 0.94f)
                : PixelDigitRenderer.darken(colors.insetBg, 0.92f);
            rim = colors.accentBright;
        }

        boolean recessed = selected || pressed;
        keycap(x, y, w, h, face, rim, skirt, outline, recessed);

        // Tactile raised-keycap physical lip & crisp hover sweep (instant "click me!" cue)
        if (!recessed && surface != Surface.BUTTON_DISABLED && w >= 12 && h >= 11) {
            int topSpec = PixelDigitRenderer.brighten(rim, 0.35f);
            GuiDraw.drawRect(x + 3, y + 1, Math.max(2, w - 6), 1, topSpec);
            if (hover) {
                GuiDraw.drawRect(
                    x + 2,
                    y + 2,
                    Math.max(2, w - 4),
                    1,
                    PixelDigitRenderer.withAlpha(colors.accentBright, colors.light ? 0x66 : 0x55));
            }
        }

        if (selected && w >= 10 && h >= 10) {
            // Bright physical latch indicator bar on left + crisp top-right active pip
            GuiDraw.drawRect(x + 2, y + 2, 3, h - 4, colors.accentBright);
            GuiDraw.drawRect(x + 2, y + 2, 1, Math.max(2, h - 5), 0xDDFFFFFF);
            GuiDraw.drawRect(
                x + 2,
                y + h - 3,
                Math.max(2, w - 4),
                1,
                PixelDigitRenderer.withAlpha(colors.accentBright, 0xCC));
            if (glowCol != 0) {
                V8HardwareShaders.drawLampBloom(x - 1, y, 10, h, glowCol, 0.36f, 1.0f);
            }
        } else if (hover && glowCol != 0 && w >= 14 && h >= 12) {
            V8HardwareShaders.drawLampBloom(x, y, w, h, glowCol, 0.22f, 2.0f);
        }
    }

    private static void keycap(int x, int y, int w, int h, int face, int rim, int skirt, int outline,
        boolean recessed) {
        if (w >= 8 && h >= 8) {
            PixelDigitRenderer.drawPixelKeycap(x, y, w, h, face, rim, skirt, outline, recessed, true);
        } else {
            GuiDraw.drawRect(x, y, w, h, face);
            if (w > 2 && h > 2) GuiDraw.drawBorderInsideXYWH(x, y, w, h, rim);
        }
    }

    private static void paint(String skin, V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w,
        int h) {
        if (w <= 0 || h <= 0) return;
        switch (surface) {
            case BUTTON_NORMAL:
            case BUTTON_HOVER:
            case BUTTON_PRESSED:
            case BUTTON_SELECTED:
            case BUTTON_SELECTED_HOVER:
            case BUTTON_DISABLED:
            case BUTTON_PRIMARY:
            case BUTTON_PRIMARY_HOVER:
            case BUTTON_DANGER:
            case BUTTON_DANGER_HOVER:
            case BUTTON_SUCCESS:
            case BUTTON_SUCCESS_HOVER:
                drawKeycap(colors, surface, x, y, w, h, false, false);
                break;
            case PANEL_BODY:
                GuiDraw.drawRect(x, y, w, h, colors.surfaceBg);
                if (w >= 18 && h >= 12) {
                    PixelDigitRenderer
                        .drawDitherStrip(x + 4, y + 3, w - 8, 3, colors.light ? 0x18FFFFFF : 0x0EFFFFFF, 0, 2);
                    PixelDigitRenderer
                        .drawDitherStrip(x + 4, y + h - 6, w - 8, 3, colors.light ? 0x12000000 : 0x1A000000, 0, 2);
                }
                if (w >= 160 && h >= 88) {
                    V8HardwareShaders.drawSurfaceGrain(x + 3, y + 3, w - 6, h - 6, colors.accent, .14f);
                }
                break;
            case PANEL_FRAME:
                drawPanelFrame(skin, colors, x, y, w, h);
                break;
            case CARD:
                drawCardFrame(colors, x, y, w, h);
                break;
            case BADGE:
            case READOUT_BADGE:
                int face = surface == Surface.READOUT_BADGE ? colors.badgeBg : colors.insetBg;
                keycap(x, y, w, h, face, colors.bevelLight, colors.bevelDark, colors.outline, false);
                break;
            case INPUT:
            case INPUT_FOCUS:
            case INPUT_READ_ONLY:
                drawInputWell(colors, surface, x, y, w, h);
                break;
            case INSET:
            case PROGRESS_TRACK:
                drawInsetTray(colors, surface, x, y, w, h);
                break;
            case SLOT:
            case SLOT_HOVER:
            case SLOT_SELECTED:
            case SLOT_READ_ONLY:
            case SLOT_DISABLED:
                drawSlotWell(colors, surface, x, y, w, h);
                break;
            case SLOT_ROW_LOCKED:
            case SLOT_COLUMN_LOCKED:
            case SLOT_SELECTED_MARK:
            case SLOT_DISABLED_MARK:
            case SLOT_PATTERN:
                drawSlotMarker(colors, surface, x, y, w, h);
                break;
            case SLOT_RIM:
            case SLOT_RIM_HOVER:
                drawSlotRim(colors, x, y, w, h, surface == Surface.SLOT_RIM_HOVER);
                break;
            case TANK_FRAME:
                drawTankFrame(colors, x, y, w, h);
                break;
            case ITEM_CELL:
            case ITEM_CELL_HOVER:
            case ITEM_CELL_SELECTED:
                drawItemCell(colors, surface, x, y, w, h);
                break;
            case TAB_ACTIVE:
            case TAB_INACTIVE:
            case SIDE_TAB_ACTIVE:
            case SIDE_TAB_INACTIVE:
                drawTabSurface(colors, surface, x, y, w, h);
                break;
            case SCROLLBAR_TRACK:
                drawScrollTrack(colors, x, y, w, h);
                break;
            case SCROLLBAR_THUMB:
                drawScrollThumb(colors, x, y, w, h);
                break;
            case SWITCH_TRACK_OFF:
            case SWITCH_TRACK_ON:
                drawSwitchTrack(colors, surface == Surface.SWITCH_TRACK_ON, x, y, w, h);
                break;
            case SWITCH_KNOB:
                keycap(
                    x,
                    y,
                    w,
                    h,
                    colors.bevelLight,
                    PixelDigitRenderer.brighten(colors.accentBright, 0.25f),
                    colors.bevelDark,
                    colors.outline,
                    false);
                if (w >= 8 && h >= 8) GuiDraw.drawRect(x + (w - 2) / 2, y + 3, 2, h - 6, colors.bevelDark);
                break;
            case PROGRESS_FILL:
                drawProgress(x, y, w, h, h > w, 0, colors.accent, colors.accentBright, colors.bevelDark);
                break;
            case DIVIDER_EMBLEM:
                drawDivider(skin, colors, x, y, w, h);
                break;
            case EAR_CAP:
                drawEar(skin, colors, x, y, w, h);
                break;
            case WHEEL_RING:
                RadialWheelAppearance.drawBezelRing(x, y, w, h, colors);
                break;
            case WHEEL_CENTER:
                RadialWheelAppearance.drawBezelCenter(x, y, w, h, colors);
                break;
        }
    }

    private static void drawCardFrame(V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        int cardFill = colors.light ? PixelDigitRenderer.darken(colors.surfaceBg, 0.97f)
            : PixelDigitRenderer.darken(colors.surfaceBg, 0.88f);
        PixelDigitRenderer
            .drawPixelBevelBox(x, y, w, h, colors.outline, colors.bevelLight, colors.bevelDark, cardFill, true);
    }

    /** Deep recessed text input well — unmistakable at a glance vs raised keycap buttons! */
    private static void drawInputWell(V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w, int h) {
        boolean focused = surface == Surface.INPUT_FOCUS;
        boolean readOnly = surface == Surface.INPUT_READ_ONLY;

        int wellBg;
        if (focused && colors == V7ModuleSkinAssets.V9_NEKO) {
            wellBg = PixelDigitRenderer.brighten(colors.surfaceBg, 0.16f);
        } else if (colors.light) {
            wellBg = readOnly ? PixelDigitRenderer.darken(colors.insetBg, 0.92f)
                : (focused ? 0xFFFFFCF0 : PixelDigitRenderer.darken(colors.insetBg, 0.98f));
        } else {
            wellBg = readOnly ? PixelDigitRenderer.darken(colors.insetBg, 0.85f)
                : (focused ? PixelDigitRenderer.brighten(colors.insetBg, 0.06f)
                    : PixelDigitRenderer.darken(colors.insetBg, 0.80f));
        }

        int topShadow = colors.light ? PixelDigitRenderer.darken(colors.bevelDark, 0.72f) : 0xFF06090D;
        int botLip = focused ? colors.accentBright
            : PixelDigitRenderer.withAlpha(colors.bevelLight, colors.light ? 0xCC : 0x55);

        GuiDraw.drawRect(x, y, w, h, wellBg);
        // Deep 2px top + 1px left cast shadow makes the input physically sink into the panel
        if (w >= 6 && h >= 6) {
            GuiDraw.drawRect(x + 1, y + 1, w - 2, 2, topShadow);
            GuiDraw.drawRect(x + 1, y + 1, 1, h - 2, topShadow);
            GuiDraw.drawRect(x + 2, y + 3, Math.max(1, w - 4), 1, colors.light ? 0x1A4A280A : 0x3A000000);
            GuiDraw.drawRect(x + 1, y + h - 2, w - 2, 1, botLip);
            GuiDraw.drawRect(x + w - 2, y + 2, 1, Math.max(1, h - 4), botLip);
        }

        int borderCol = focused ? colors.accentBright : colors.outline;
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, borderCol);

        if (focused && w >= 10 && h >= 10) {
            float pulse = V8MotionClock.breath(1600L, 0.55f, 1.0f, 0L);
            int focusEdge = PixelDigitRenderer.withAlpha(colors.accentBright, Math.round(pulse * 215f));
            GuiDraw.drawBorderInsideXYWH(x + 1, y + 1, w - 2, h - 2, focusEdge);
            // Subtle breathing corner highlights
            GuiDraw.drawRect(x + 1, y + 1, 3, 1, 0xEEFFFFFF);
            GuiDraw.drawRect(x + w - 4, y + h - 2, 3, 1, colors.accentBright);
            V8HardwareShaders.drawLampBloom(x - 1, y - 1, w + 2, h + 2, colors.accentBright, 0.16f * pulse, 2.0f);
        } else if (readOnly && w >= 10 && h >= 10) {
            PixelDigitRenderer
                .drawDitherStrip(x + 3, y + 3, w - 6, h - 6, colors.light ? 0x143B2613 : 0x1E000000, 0x00000000, 2);
            GuiDraw.drawRect(x + w - 7, y + h - 5, 4, 3, colors.bevelDark);
            GuiDraw.drawRect(x + w - 6, y + h - 6, 2, 1, colors.bevelLight);
        }
    }

    private static void drawInsetTray(V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w, int h) {
        int bg = colors.light ? colors.insetBg : PixelDigitRenderer.darken(colors.insetBg, 0.88f);
        GuiDraw.drawRect(x, y, w, h, bg);
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, colors.outline);
        if (w >= 8 && h >= 8) {
            int topShade = colors.light ? PixelDigitRenderer.darken(colors.bevelDark, 0.80f) : 0xFF070A0E;
            GuiDraw.drawRect(x + 1, y + 1, w - 2, 1, topShade);
            GuiDraw.drawRect(x + 1, y + 1, 1, h - 2, topShade);
            GuiDraw.drawRect(
                x + 1,
                y + h - 2,
                w - 2,
                1,
                PixelDigitRenderer.withAlpha(colors.bevelLight, colors.light ? 0xAA : 0x4A));
            GuiDraw.drawRect(
                x + w - 2,
                y + 2,
                1,
                h - 4,
                PixelDigitRenderer.withAlpha(colors.bevelLight, colors.light ? 0x88 : 0x3A));
        }
    }

    /** Crisp recessed item/material slot with 4 subtle inner corner detents. */
    private static void drawSlotWell(V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w, int h) {
        boolean selected = surface == Surface.SLOT_SELECTED;
        boolean hovered = surface == Surface.SLOT_HOVER;
        boolean locked = surface == Surface.SLOT_READ_ONLY || surface == Surface.SLOT_DISABLED;

        int bg = locked ? PixelDigitRenderer.darken(colors.insetBg, 0.84f)
            : (hovered ? PixelDigitRenderer.brighten(colors.insetBg, colors.light ? 0.25f : 0.14f)
                : (colors.light ? PixelDigitRenderer.darken(colors.insetBg, 0.96f)
                    : PixelDigitRenderer.darken(colors.insetBg, 0.82f)));
        GuiDraw.drawRect(x, y, w, h, bg);

        int outer = selected ? colors.accentBright : (hovered ? colors.accentBright : colors.outline);
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, outer);
        if (w < 8 || h < 8) return;

        int topDark = colors.light ? colors.bevelDark : 0xFF06090D;
        int botLight = (selected || hovered) ? colors.accentBright
            : PixelDigitRenderer.withAlpha(colors.bevelLight, colors.light ? 0xBB : 0x55);
        GuiDraw.drawRect(x + 1, y + 1, w - 2, 1, topDark);
        GuiDraw.drawRect(x + 1, y + 1, 1, h - 2, topDark);
        GuiDraw.drawRect(x + 1, y + h - 2, w - 2, 1, botLight);
        GuiDraw.drawRect(x + w - 2, y + 2, 1, h - 4, botLight);

        // Signature 1px inner corner detents distinguish item slots from text inputs
        int detent = PixelDigitRenderer.withAlpha(colors.outline, 0x77);
        GuiDraw.drawRect(x + 2, y + 2, 1, 1, detent);
        GuiDraw.drawRect(x + w - 3, y + 2, 1, 1, detent);
        GuiDraw.drawRect(x + 2, y + h - 3, 1, 1, detent);
        GuiDraw.drawRect(x + w - 3, y + h - 3, 1, 1, detent);

        if (selected) {
            float breath = V8MotionClock.breath(1800L, 0.72f, 1.0f, 0L);
            int selCol = PixelDigitRenderer.withAlpha(colors.accentBright, Math.round(breath * 255f));
            GuiDraw.drawBorderInsideXYWH(x + 1, y + 1, w - 2, h - 2, selCol);
            GuiDraw.drawRect(x + 2, y + 2, 3, 1, 0xEEFFFFFF);
            GuiDraw.drawRect(x + w - 5, y + h - 3, 3, 1, selCol);
        } else if (hovered) {
            GuiDraw.drawRect(x + 2, y + 2, 4, 1, colors.accentBright);
            GuiDraw.drawRect(x + 2, y + 2, 1, 4, colors.accentBright);
            GuiDraw.drawRect(x + w - 6, y + h - 3, 4, 1, colors.accentBright);
            GuiDraw.drawRect(x + w - 3, y + h - 6, 1, 4, colors.accentBright);
        } else if (locked) {
            GuiDraw.drawRect(x + 2, y + h - 4, 4, 2, colors.bevelDark);
            GuiDraw.drawRect(x + 6, y + h - 4, 2, 2, colors.bevelLight);
        }
    }

    private static void drawItemCell(V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w, int h) {
        boolean active = surface == Surface.ITEM_CELL_SELECTED;
        boolean hover = surface == Surface.ITEM_CELL_HOVER;
        int cellFace = active
            ? (colors.light ? V8MotionClock.mixArgb(colors.surfaceBg, colors.accentBright, 0.30f)
                : V8MotionClock.mixArgb(colors.insetBg, colors.accent, 0.24f))
            : (hover ? PixelDigitRenderer.brighten(colors.surfaceBg, colors.light ? 0.28f : 0.14f)
                : (colors.light ? PixelDigitRenderer.brighten(colors.surfaceBg, 0.12f)
                    : PixelDigitRenderer.darken(colors.surfaceBg, 0.94f)));
        keycap(
            x,
            y,
            w,
            h,
            cellFace,
            (active || hover) ? colors.accentBright : colors.bevelLight,
            colors.bevelDark,
            active ? colors.accentBright : colors.outline,
            active);
        if (active && w >= 8 && h >= 8) {
            GuiDraw.drawRect(x + 2, y + 2, 3, h - 4, colors.accentBright);
            GuiDraw.drawRect(x + 2, y + 2, 1, Math.max(2, h - 5), 0xDDFFFFFF);
        }
    }

    private static void drawTabSurface(V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w, int h) {
        boolean active = surface == Surface.TAB_ACTIVE || surface == Surface.SIDE_TAB_ACTIVE;
        boolean side = surface == Surface.SIDE_TAB_ACTIVE || surface == Surface.SIDE_TAB_INACTIVE;
        int face = active
            ? (colors.light ? PixelDigitRenderer.brighten(colors.surfaceBg, 0.32f)
                : PixelDigitRenderer.brighten(colors.surfaceBg, 0.12f))
            : (colors.light ? PixelDigitRenderer.darken(colors.insetBg, 0.95f)
                : PixelDigitRenderer.darken(colors.insetBg, 0.86f));
        keycap(
            x,
            y,
            w,
            h,
            face,
            active ? colors.accentBright : colors.bevelDark,
            colors.bevelDark,
            colors.outline,
            !active);
        if (active && w >= 10 && h >= 8) {
            if (side) {
                GuiDraw.drawRect(x + 2, y + 2, 2, h - 4, colors.accentBright);
            } else {
                // Crown strip along top + seamless bridge color along bottom edge
                GuiDraw.drawRect(x + 2, y + 1, w - 4, 2, colors.accentBright);
                GuiDraw.drawRect(x + 2, y + h - 2, w - 4, 2, colors.surfaceBg);
            }
        }
    }

    private static void drawSwitchTrack(V7ModuleSkinAssets.Tokens colors, boolean on, int x, int y, int w, int h) {
        int switchFill = on ? PixelDigitRenderer.darken(colors.statusOnline, colors.light ? 0.82f : 0.56f)
            : PixelDigitRenderer.darken(colors.insetBg, 0.86f);
        keycap(
            x,
            y,
            w,
            h,
            switchFill,
            on ? colors.statusOnline : colors.bevelLight,
            colors.bevelDark,
            colors.outline,
            true);
        if (w >= 16 && h >= 8) {
            int pipX = on ? x + 4 : x + w - 7;
            int pipY = y + (h - 3) / 2;
            GuiDraw.drawRect(pipX, pipY, 3, 3, on ? 0xFFFFFFFF : colors.bevelDark);
            if (on) {
                V8HardwareShaders.drawLampBloom(pipX - 3, pipY - 3, 9, 9, colors.statusOnline, 0.65f, 1.0f);
            }
        }
    }

    private static void drawPanelFrame(String skin, V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, colors.outline);
        if (w < 10 || h < 10) return;
        GuiDraw.drawRect(x + 1, y + 1, w - 2, 2, colors.bevelLight);
        GuiDraw.drawRect(x + 1, y + 3, 2, h - 5, colors.bevelLight);
        GuiDraw.drawRect(x + 1, y + h - 3, w - 2, 2, colors.bevelDark);
        GuiDraw.drawRect(x + w - 3, y + 3, 2, h - 6, colors.bevelDark);
        if (w < 18 || h < 18) return;
        if ("scifi".equals(skin)) {
            GuiDraw.drawRect(x + 3, y + 2, 8, 2, colors.accentBright);
            GuiDraw.drawRect(x + w - 11, y + h - 4, 8, 2, colors.accentBright);
        } else if ("kraft".equals(skin) || "neko".equals(skin)) {
            GuiDraw.drawRect(x + 2, y + 2, 4, 2, colors.accent);
            GuiDraw.drawRect(x + 2, y + 4, 2, 3, colors.accent);
            GuiDraw.drawRect(x + w - 6, y + h - 4, 4, 2, colors.accent);
        } else {
            PixelDigitRenderer.drawPixelScrew(x + 2, y + 2, colors.bevelLight, colors.surfaceBg, colors.outline);
            PixelDigitRenderer
                .drawPixelScrew(x + w - 5, y + h - 5, colors.bevelLight, colors.surfaceBg, colors.outline);
        }
        if (w >= 160 && h >= 88) {
            drawPanelTrim(skin, colors, x, y, w, h);
        }
    }

    private static void drawPanelTrim(String skin, V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        int rail = Math.min(44, w / 8);
        int trim = "scifi".equals(skin) ? colors.accentBright : colors.accent;
        GuiDraw.drawRect(x + 8, y + 1, rail, 2, trim);
        GuiDraw.drawRect(x + w - rail - 8, y + 1, rail, 2, trim);
        GuiDraw.drawRect(x + 8, y + h - 3, rail, 2, trim);
        GuiDraw.drawRect(x + w - rail - 8, y + h - 3, rail, 2, trim);
        if ("industrial".equals(skin) || "enamel".equals(skin)) {
            PixelDigitRenderer.drawPixelScrew(x + 2, y + 2, colors.accentBright, colors.bevelDark, colors.outline);
            PixelDigitRenderer.drawPixelScrew(x + w - 5, y + 2, colors.accentBright, colors.bevelDark, colors.outline);
            PixelDigitRenderer.drawPixelScrew(x + 2, y + h - 5, colors.accentBright, colors.bevelDark, colors.outline);
            PixelDigitRenderer
                .drawPixelScrew(x + w - 5, y + h - 5, colors.accentBright, colors.bevelDark, colors.outline);
        } else {
            GuiDraw.drawRect(x + 1, y + 3, 2, 8, trim);
            GuiDraw.drawRect(x + w - 3, y + 3, 2, 8, trim);
            GuiDraw.drawRect(x + 1, y + h - 11, 2, 8, trim);
            GuiDraw.drawRect(x + w - 3, y + h - 11, 2, 8, trim);
        }
    }

    private static void drawSlotMarker(V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w, int h) {
        if (w < 8 || h < 8) return;
        if (surface == Surface.SLOT_ROW_LOCKED) {
            GuiDraw.drawRect(x + 2, y + 3, w - 4, 2, colors.rowLock);
        } else if (surface == Surface.SLOT_COLUMN_LOCKED) {
            GuiDraw.drawRect(x + w - 5, y + 2, 2, h - 4, colors.colLock);
        } else if (surface == Surface.SLOT_DISABLED_MARK) {
            GuiDraw.drawRect(x + 1, y + 1, w - 2, h - 2, 0x223B2613);
            GuiDraw.drawRect(x + 2, y + h - 4, 4, 2, colors.bevelDark);
            GuiDraw.drawRect(x + 6, y + h - 4, 2, 2, colors.bevelLight);
        } else if (surface == Surface.SLOT_SELECTED_MARK) {
            GuiDraw.drawBorderInsideXYWH(x, y, w, h, colors.accentBright);
            GuiDraw.drawRect(x + 1, y + 1, 4, 2, colors.accentBright);
            GuiDraw.drawRect(x + w - 5, y + h - 3, 4, 2, colors.accentBright);
        } else {
            GuiDraw.drawBorderInsideXYWH(x + 1, y + 1, w - 2, h - 2, colors.aeTint);
        }
    }

    private static void drawSlotRim(V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h, boolean hover) {
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, hover ? colors.accentBright : colors.outline);
        if (w < 6 || h < 6) return;
        GuiDraw.drawRect(x + 1, y + 1, w - 2, 1, colors.bevelDark);
        GuiDraw.drawRect(x + 1, y + 2, 1, h - 3, colors.bevelDark);
        GuiDraw.drawRect(x + 1, y + h - 2, w - 2, 1, hover ? colors.accentBright : colors.bevelLight);
        GuiDraw.drawRect(x + w - 2, y + 2, 1, h - 4, hover ? colors.accentBright : colors.bevelLight);
    }

    private static void drawTankFrame(V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, colors.outline);
        if (w < 8 || h < 8) return;
        GuiDraw.drawRect(x + 1, y + 1, w - 2, 2, colors.bevelLight);
        GuiDraw.drawRect(x + 1, y + h - 3, w - 2, 2, colors.bevelDark);
        for (int scaleY = y + 5; scaleY < y + h - 4; scaleY += 5) {
            GuiDraw.drawRect(x + 2, scaleY, 2, 1, colors.accentBright);
        }
    }

    private static void drawScrollTrack(V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        int trackBg = colors.light ? PixelDigitRenderer.darken(colors.insetBg, 0.94f)
            : PixelDigitRenderer.darken(colors.insetBg, 0.80f);
        GuiDraw.drawRect(x, y, w, h, trackBg);
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, colors.outline);
        if (h >= 4 && w >= 9 && w > h) {
            GuiDraw.drawRect(x + 1, y + 1, 2, h - 2, colors.bevelDark);
            GuiDraw.drawRect(x + w - 3, y + 1, 2, h - 2, colors.bevelLight);
        } else if (w >= 4 && h >= 9) {
            GuiDraw.drawRect(x + 1, y + 1, w - 2, 2, colors.bevelDark);
            GuiDraw.drawRect(x + 1, y + h - 3, w - 2, 2, colors.bevelLight);
        }
    }

    private static void drawScrollThumb(V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        keycap(x, y, w, h, colors.accent, colors.accentBright, colors.bevelDark, colors.outline, false);
        if (h >= 3 && w >= 9 && w > h) {
            int grip = Math.max(1, h - 2);
            GuiDraw.drawRect(x + w / 2 - 2, y + 1, 1, grip, colors.outline);
            GuiDraw.drawRect(x + w / 2 + 1, y + 1, 1, grip, colors.outline);
        } else if (w >= 3 && h >= 9) {
            int grip = Math.max(1, w - 2);
            GuiDraw.drawRect(x + 1, y + h / 2 - 2, grip, 1, colors.outline);
            GuiDraw.drawRect(x + 1, y + h / 2 + 1, grip, 1, colors.outline);
        }
    }

    private static void paintNativeScrollTrack(GuiContext context, String skin, V7ModuleSkinAssets.Tokens colors, int x,
        int y, int w, int h) {
        if (context == null || context.peek() == null) return;
        Area viewport = context.peek()
            .getArea();
        if (!(viewport instanceof ScrollArea)) return;
        ScrollArea scroll = (ScrollArea) viewport;
        ScrollData vertical = scroll.getScrollY();
        if (vertical != null && w == vertical.getThickness()
            && h == vertical.getScrollBarLength(scroll)
            && x == (vertical.isOnAxisStart() ? 0 : scroll.w() - w)) {
            paint(skin, colors, Surface.SCROLLBAR_TRACK, x, 0, w, scroll.height);
            return;
        }
        ScrollData horizontal = scroll.getScrollX();
        if (horizontal != null && h == horizontal.getThickness()
            && w == horizontal.getScrollBarLength(scroll)
            && y == (horizontal.isOnAxisStart() ? 0 : scroll.height - h)) {
            paint(skin, colors, Surface.SCROLLBAR_TRACK, 0, y, scroll.width, h);
        }
    }

    private static void drawProgress(int x, int y, int w, int h, boolean vertical, int offset, int fill, int highlight,
        int shade) {
        if (w <= 0 || h <= 0) return;
        int length = vertical ? h : w;
        int glintCell = (int) ((V8MotionClock.seconds() * 14f) % Math.max(6, (length / 6) + 6));
        int idx = 0;
        for (int cell = -Math.floorMod(offset, 6); cell < length; cell += 6, idx++) {
            int start = Math.max(0, cell);
            int end = Math.min(length, cell + 4);
            if (end <= start) continue;
            int cellFill = (idx == glintCell) ? PixelDigitRenderer.brighten(fill, 0.22f) : fill;
            if (vertical) {
                GuiDraw.drawRect(x, y + start, w, end - start, cellFill);
                GuiDraw.drawRect(x, y + start, 1, end - start, highlight);
                if (w >= 4) GuiDraw.drawRect(x + w - 1, y + start, 1, end - start, shade);
            } else {
                GuiDraw.drawRect(x + start, y, end - start, h, cellFill);
                GuiDraw.drawRect(x + start, y, end - start, 1, highlight);
                if (h >= 4) GuiDraw.drawRect(x + start, y + h - 1, end - start, 1, shade);
            }
        }
    }

    private static void drawDivider(String skin, V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        int cx = x + w / 2;
        int cy = y + h / 2;
        if (w < 10 || h < 6) {
            GuiDraw.drawRect(x, cy, w, 1, colors.accent);
            return;
        }
        GuiDraw.drawRect(cx - 5, cy - 1, 10, 2, colors.outline);
        GuiDraw.drawRect(cx - 3, cy - 2, 6, 4, colors.accent);
        if ("neko".equals(skin)) {
            GuiDraw.drawRect(cx - 4, cy - 3, 2, 2, colors.accentBright);
            GuiDraw.drawRect(cx + 2, cy - 3, 2, 2, colors.accentBright);
        }
        GuiDraw.drawRect(cx - 2, cy - 1, 4, 1, colors.accentBright);
    }

    /** Fallback single-ear surface draw (uses the true stepped Neko ear sprite, never an L-bracket). */
    private static void drawEar(String skin, V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        if (!"neko".equals(skin) || w < 8 || h < 6) return;
        String[] frame = resolveNekoEarFrame(false, false);
        int ox = x + (w - 18) / 2;
        int oy = y + (h - 10);
        drawNekoEarSprite(frame, ox, oy, false);
    }

    private static boolean insideCurrentFace(GuiContext context, IWidget owner, int x, int y, int w, int h) {
        return owner != null && x == 0
            && y == 0
            && owner.getArea().width == w
            && owner.getArea().height == h
            && context.getMouseX() >= 0
            && context.getMouseX() < w
            && context.getMouseY() >= 0
            && context.getMouseY() < h;
    }

    private static Surface resolveState(GuiContext context, Surface surface, int x, int y, int w, int h) {
        if (context == null || !context.isMuiContext()) return surface;
        ModularGuiContext mui = context.getMuiContext();
        if (surface == Surface.INPUT) {
            LocatedWidget focused = mui.getFocusedWidget();
            if (focused != null && focused.getElement() instanceof BaseTextFieldWidget<?>) {
                IWidget field = focused.getElement();
                TransformationMatrix actual = focused.getTransformationMatrix();
                TransformationMatrix drawing = context.peek();
                if (actual != null && drawing != null
                    && x == 0
                    && y == 0
                    && field.getArea().width == w
                    && field.getArea().height == h
                    && actual.transformX(0, 0) == drawing.transformX(0, 0)
                    && actual.transformY(0, 0) == drawing.transformY(0, 0)) return Surface.INPUT_FOCUS;
            }
        } else if (surface == Surface.BUTTON_HOVER || surface == Surface.BUTTON_SELECTED_HOVER
            || surface == Surface.BUTTON_PRIMARY_HOVER
            || surface == Surface.BUTTON_DANGER_HOVER
            || surface == Surface.BUTTON_SUCCESS_HOVER) {
                IWidget hovered = mui.getTopHovered();
                if ((hovered instanceof ButtonWidget<?> || hovered instanceof AbstractCycleButtonWidget<?>)
                    && insideCurrentFace(context, hovered, x, y, w, h)
                    && primaryPressed()) return Surface.BUTTON_PRESSED;
            } else if (surface == Surface.INSET || surface == Surface.SLOT || surface == Surface.SLOT_HOVER) {
                IWidget hovered = mui.getTopHovered();
                if (hovered instanceof ItemSlot && insideCurrentFace(context, hovered, x, y, w, h)) {
                    return slotState((ItemSlot) hovered);
                }
            }
        return surface;
    }

    /** Keeps an address in MUI2's DrawableSerialization registry for its JSON-backed themes. */
    private static final class PixelSurface extends UITexture {

        private final String skin;
        private final Surface surface;
        private final V7ModuleSkinAssets.Tokens colors;

        private PixelSurface(String skin, ResourceLocation key, Surface surface, V7ModuleSkinAssets.Tokens colors,
            float u0, float v0, float u1, float v1) {
            super(key, u0, v0, u1, v1, null, true, 0xFFFFFFFF);
            this.skin = skin;
            this.surface = surface;
            this.colors = colors;
        }

        @Override
        public void draw(GuiContext context, int x, int y, int w, int h, WidgetTheme theme) {
            if (surface == Surface.SCROLLBAR_THUMB) paintNativeScrollTrack(context, skin, colors, x, y, w, h);
            paint(skin, colors, resolveState(context, surface, x, y, w, h), x, y, w, h);
        }

        @Override
        public void draw(float x, float y, float w, float h) {
            drawSubArea(x, y, w, h, 0, 0, 1, 1, null);
        }

        @Override
        public void drawSubArea(float x, float y, float w, float h, float fromU, float fromV, float toU, float toV,
            WidgetTheme theme) {
            int width = Math.round(w);
            int height = Math.round(h);
            if (surface == Surface.PROGRESS_FILL) {
                float u = lerpU(fromU);
                float v = lerpV(fromV);
                float spanU = lerpU(toU) - u;
                float spanV = lerpV(toV) - v;
                float fullWidth = spanU > 0 ? w / spanU : w;
                float fullHeight = spanV > 0 ? h / spanV : h;
                boolean vertical = fullHeight > fullWidth;
                int offset = vertical ? Math.round(v * fullHeight) : Math.round(u * fullWidth);
                drawProgress(
                    Math.round(x),
                    Math.round(y),
                    width,
                    height,
                    vertical,
                    offset,
                    colors.accent,
                    colors.accentBright,
                    colors.bevelDark);
            } else {
                paint(skin, colors, surface, Math.round(x), Math.round(y), width, height);
            }
        }

        @Override
        public UITexture getSubArea(float fromU, float fromV, float toU, float toV) {
            return new PixelSurface(
                skin,
                location,
                surface,
                colors,
                lerpU(fromU),
                lerpV(fromV),
                lerpU(toU),
                lerpV(toV));
        }

        @Override
        protected UITexture copy() {
            return new PixelSurface(skin, location, surface, colors, u0, v0, u1, v1);
        }
    }
}
