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
import com.miaokatze.miaoui.skin.UiSkin;

/** V8 pixel surfaces for existing MUI2 widgets. The widgets still own input, content and layout. */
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
                return new PixelSurface(id, key, kind, V7ModuleSkinAssets.tokens(skin), 0, 0, 1, 1)
                    .register(key.toString());
            });
    }

    /** Tracks a native action's selection and availability without touching its event handlers. */
    public static IDrawable buttonFace(UiSkin.Context skin, ButtonWidget<?> owner, BooleanSupplier available,
        BooleanSupplier selected, DomainIconButton.KeyTone tone) {
        return (context, x, y, w, h, theme) -> drawButton(
            V7ModuleSkinAssets.tokens(skin),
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

    /** Adds the active skin and focus face to a native text field without replacing its document. */
    public static <W extends BaseTextFieldWidget<W>> W skinInput(UiSkin.Context skin, W field) {
        field.disableHoverBackground();
        field.background((context, x, y, w, h, theme) -> {
            UiSkin.UiPalette palette = skin.skin()
                .palette();
            field.setTextColor(field.isEnabled() ? palette.textTitle() : palette.textDisabled());
            field.hintColor(palette.textMuted());
            field.setMarkedColor(palette.rowSelected());
            Surface surface = !field.isEnabled() ? Surface.INPUT_READ_ONLY
                : field.isFocused() ? Surface.INPUT_FOCUS : Surface.INPUT;
            texture(skin, surface).draw(context, x, y, w, h, theme);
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
        V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.tokens(skin);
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
        int face = hover ? PixelDigitRenderer.brighten(colors.surfaceBg, .12f) : colors.surfaceBg;
        int rim = selected || hover ? colors.accentBright : colors.bevelLight;
        switch (surface) {
            case BUTTON_DISABLED:
                face = PixelDigitRenderer.darken(colors.surfaceBg, colors.light ? .91f : .83f);
                rim = PixelDigitRenderer.darken(colors.bevelLight, .74f);
                break;
            case BUTTON_PRIMARY:
            case BUTTON_PRIMARY_HOVER:
                face = PixelDigitRenderer.darken(colors.accent, hover ? .62f : .50f);
                rim = colors.accentBright;
                break;
            case BUTTON_DANGER:
            case BUTTON_DANGER_HOVER:
                face = PixelDigitRenderer.darken(colors.statusError, hover ? .70f : .58f);
                rim = colors.statusError;
                break;
            case BUTTON_SUCCESS:
            case BUTTON_SUCCESS_HOVER:
                face = PixelDigitRenderer.darken(colors.statusOnline, hover ? .62f : .50f);
                rim = colors.statusOnline;
                break;
            default:
                break;
        }
        if (surface == Surface.BUTTON_PRESSED || selected
            || (pressed && surface == Surface.BUTTON_HOVER)
            || (pressed && surface == Surface.BUTTON_NORMAL)) face = colors.insetBg;
        keycap(x, y, w, h, face, rim, colors.bevelDark, colors.outline, selected || pressed);
        if (selected && w >= 8 && h >= 8) {
            GuiDraw.drawRect(x + 3, y + 3, 2, h - 6, colors.accentBright);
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
                    PixelDigitRenderer.drawDitherStrip(x + 4, y + 3, w - 8, 3, 0x0EFFFFFF, 0, 2);
                    PixelDigitRenderer.drawDitherStrip(x + 4, y + h - 6, w - 8, 3, 0x16000000, 0, 2);
                }
                if (w >= 160 && h >= 88) {
                    V8HardwareShaders.drawSurfaceGrain(x + 3, y + 3, w - 6, h - 6, colors.accent, .14f);
                }
                break;
            case PANEL_FRAME:
                drawPanelFrame(skin, colors, x, y, w, h);
                break;
            case CARD:
            case BADGE:
            case READOUT_BADGE:
                int face = surface == Surface.READOUT_BADGE ? colors.badgeBg
                    : surface == Surface.BADGE ? colors.insetBg : colors.surfaceBg;
                keycap(x, y, w, h, face, colors.bevelLight, colors.bevelDark, colors.outline, false);
                break;
            case INSET:
            case SLOT:
            case SLOT_HOVER:
            case SLOT_SELECTED:
            case SLOT_READ_ONLY:
            case SLOT_DISABLED:
            case INPUT:
            case INPUT_FOCUS:
            case INPUT_READ_ONLY:
            case PROGRESS_TRACK:
                drawRecess(colors, surface, x, y, w, h);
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
                boolean active = surface == Surface.ITEM_CELL_SELECTED;
                int cellFace = surface == Surface.ITEM_CELL_HOVER ? PixelDigitRenderer.brighten(colors.surfaceBg, .12f)
                    : colors.surfaceBg;
                keycap(
                    x,
                    y,
                    w,
                    h,
                    cellFace,
                    active ? colors.accentBright : colors.bevelLight,
                    colors.bevelDark,
                    colors.outline,
                    active);
                if (active && w >= 8 && h >= 8) GuiDraw.drawRect(x + 2, y + 2, 2, h - 4, colors.accentBright);
                break;
            case TAB_ACTIVE:
            case TAB_INACTIVE:
            case SIDE_TAB_ACTIVE:
            case SIDE_TAB_INACTIVE:
                boolean current = surface == Surface.TAB_ACTIVE || surface == Surface.SIDE_TAB_ACTIVE;
                keycap(
                    x,
                    y,
                    w,
                    h,
                    current ? colors.surfaceBg : colors.insetBg,
                    current ? colors.accentBright : colors.bevelLight,
                    colors.bevelDark,
                    colors.outline,
                    !current);
                if (current && w >= 8 && h >= 8) {
                    if (surface == Surface.SIDE_TAB_ACTIVE)
                        GuiDraw.drawRect(x + 2, y + 3, 2, h - 6, colors.accentBright);
                    else GuiDraw.drawRect(x + 3, y + h - 4, w - 6, 2, colors.accentBright);
                }
                break;
            case SCROLLBAR_TRACK:
                drawScrollTrack(colors, x, y, w, h);
                break;
            case SCROLLBAR_THUMB:
                drawScrollThumb(colors, x, y, w, h);
                break;
            case SWITCH_TRACK_OFF:
            case SWITCH_TRACK_ON:
                boolean on = surface == Surface.SWITCH_TRACK_ON;
                int switchFill = on ? PixelDigitRenderer.darken(colors.accent, .76f) : colors.insetBg;
                keycap(
                    x,
                    y,
                    w,
                    h,
                    switchFill,
                    on ? colors.accentBright : colors.bevelLight,
                    colors.bevelDark,
                    colors.outline,
                    true);
                if (w >= 16 && h >= 8) {
                    GuiDraw.drawRect(
                        on ? x + 4 : x + w - 6,
                        y + (h - 2) / 2,
                        2,
                        2,
                        on ? colors.accentBright : colors.bevelDark);
                }
                break;
            case SWITCH_KNOB:
                keycap(x, y, w, h, colors.bevelLight, colors.accentBright, colors.bevelDark, colors.outline, false);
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

    private static void drawRecess(V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w, int h) {
        boolean focused = surface == Surface.INPUT_FOCUS || surface == Surface.SLOT_SELECTED;
        boolean hovered = surface == Surface.SLOT_HOVER;
        boolean locked = surface == Surface.INPUT_READ_ONLY || surface == Surface.SLOT_READ_ONLY
            || surface == Surface.SLOT_DISABLED;
        int face = locked ? PixelDigitRenderer.darken(colors.insetBg, .91f) : colors.insetBg;
        int rim = focused || hovered ? colors.accentBright : colors.bevelLight;
        keycap(x, y, w, h, face, rim, colors.bevelDark, focused ? rim : colors.outline, true);
        if (w < 8 || h < 8) return;
        if (locked) {
            GuiDraw.drawRect(x + 2, y + h - 4, 4, 2, colors.bevelDark);
            GuiDraw.drawRect(x + 6, y + h - 4, 2, 2, colors.bevelLight);
        } else if (hovered) {
            GuiDraw.drawRect(x + 2, y + 2, 4, 2, rim);
            GuiDraw.drawRect(x + w - 6, y + h - 4, 4, 2, rim);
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
        GuiDraw.drawRect(x, y, w, h, colors.insetBg);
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
        for (int cell = -Math.floorMod(offset, 6); cell < length; cell += 6) {
            int start = Math.max(0, cell);
            int end = Math.min(length, cell + 4);
            if (end <= start) continue;
            if (vertical) {
                GuiDraw.drawRect(x, y + start, w, end - start, fill);
                GuiDraw.drawRect(x, y + start, 1, end - start, highlight);
                if (w >= 4) GuiDraw.drawRect(x + w - 1, y + start, 1, end - start, shade);
            } else {
                GuiDraw.drawRect(x + start, y, end - start, h, fill);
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

    private static void drawEar(String skin, V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        if (!"neko".equals(skin) || w < 8 || h < 6) return;
        GuiDraw.drawRect(x + 1, y + h - 2, w - 2, 2, colors.outline);
        GuiDraw.drawRect(x + 2, y + 2, w - 5, h - 3, colors.outline);
        GuiDraw.drawRect(x + 2, y, 4, 2, colors.outline);
        GuiDraw.drawRect(x + 3, y + 1, 2, h - 2, colors.bevelLight);
        GuiDraw.drawRect(x + 5, y + 3, w - 9, h - 4, colors.accent);
        GuiDraw.drawRect(x + 3, y + h - 2, w - 5, 1, colors.accentBright);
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
