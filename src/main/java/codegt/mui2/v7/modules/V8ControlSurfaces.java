// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import static com.miaokatze.miaoui.core.PixelFrame.*;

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
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 surfaces for native MUI2 widgets. Layout and item hit areas stay on the vanilla grid.
 * Stepped outlines, the inset light and the pressed edge share one drawing scale in every skin.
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
        field.disableHoverBackground();
        field.background((context, x, y, w, h, theme) -> {
            V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.v8Tokens(skin);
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
        progressBarForSkin(skin == null ? null : skin.skin(), x, y, w, h, fraction, fill, shade);
    }

    /** A snapshot of the active skin is sufficient for stateless meter rendering. */
    public static void progressBarForSkin(UiSkin skin, int x, int y, int w, int h, float fraction, int fill,
        int shade) {
        String id = V7ModuleSkinAssets.knownId(skin);
        paint(id, V7ModuleSkinAssets.v8Palette(id), Surface.PROGRESS_TRACK, x, y, w, h);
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
        if (skin == null || skin.style() != UiSkin.SkinStyle.NEKO) return;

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

    private static boolean neko(String id) {
        return "neko".equals(id) || "nekonight".equals(id);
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

        // Lift toward the theme's own rim. White-on-mist captions must remain legible on hover.
        int normalFace = V8MotionClock.mixArgb(colors.surfaceBg, colors.bevelLight, colors.light ? .49f : .18f);
        int face = hover ? V8MotionClock.mixArgb(normalFace, colors.bevelLight, colors.light ? .68f : .17f)
            : normalFace;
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
                face = PixelDigitRenderer
                    .darken(colors.accent, colors.light ? (hover ? .98f : .86f) : (hover ? .53f : .44f));
                rim = colors.accentBright;
                skirt = PixelDigitRenderer.darken(colors.accent, 0.38f);
                glowCol = hover ? colors.accentBright : 0;
                break;
            case BUTTON_DANGER:
            case BUTTON_DANGER_HOVER:
                face = PixelDigitRenderer
                    .darken(colors.statusError, colors.light ? (hover ? 1f : .88f) : (hover ? .65f : .56f));
                rim = PixelDigitRenderer.brighten(colors.statusError, 0.32f);
                skirt = PixelDigitRenderer.darken(colors.statusError, 0.38f);
                glowCol = hover ? colors.statusError : 0;
                break;
            case BUTTON_SUCCESS:
            case BUTTON_SUCCESS_HOVER:
                face = PixelDigitRenderer
                    .darken(colors.statusOnline, colors.light ? (hover ? 1f : .88f) : (hover ? .5f : .43f));
                rim = PixelDigitRenderer.brighten(colors.statusOnline, 0.36f);
                skirt = PixelDigitRenderer.darken(colors.statusOnline, 0.36f);
                glowCol = hover ? colors.statusOnline : 0;
                break;
            default:
                break;
        }

        if (selected && !pressed) {
            face = colors.light ? V8MotionClock.mixArgb(colors.surfaceBg, colors.accentBright, hover ? .64f : .46f)
                : V8MotionClock.mixArgb(colors.insetBg, colors.accent, hover ? .30f : .21f);
            rim = colors.accentBright;
            outline = colors.light ? colors.outline : V8MotionClock.mixArgb(colors.outline, colors.accentBright, 0.45f);
        } else if (pressed) {
            boolean rich = surface == Surface.BUTTON_PRIMARY || surface == Surface.BUTTON_PRIMARY_HOVER
                || surface == Surface.BUTTON_DANGER
                || surface == Surface.BUTTON_DANGER_HOVER;
            face = rich && !selected ? PixelDigitRenderer.darken(face, .80f)
                : PixelDigitRenderer.darken(colors.insetBg, .94f);
            rim = colors.accentBright;
        }

        boolean recessed = selected || pressed;
        keycap(x, y, w, h, face, rim, skirt, outline, recessed);

        if (selected && w >= 10 && h >= 10) {
            int mark = colors.light ? colors.accent : colors.accentBright;
            GuiDraw.drawRect(x + 1, y + 2, 2 * LINE, h - 4, mark);
            GuiDraw.drawRect(x + 3, y + h - 2 * LINE, w - 5, LINE, PixelDigitRenderer.withAlpha(mark, 0x99));
        } else if (hover && glowCol == 0 && w >= 10 && h >= 8) {
            GuiDraw.drawRect(x + 2, y + LINE, w - 4, LINE, rim);
        } else if (hover && glowCol != 0 && w >= 14 && h >= 12) {
            V8HardwareShaders.drawLampBloom(x, y, w, h, glowCol, 0.22f, 2.0f);
        }
    }

    private static void keycap(int x, int y, int w, int h, int face, int rim, int skirt, int outline,
        boolean recessed) {
        int edge = Motion.lerpColor(outline, face, .18f);
        int light = Motion.lerpColor(face, rim, recessed ? .36f : .75f);
        int dark = Motion.lerpColor(face, skirt, .64f);
        pixels(b -> {
            plate(b, x, y, w, h, edge, face, recessed ? dark : light, recessed ? light : dark);
            if (recessed || w < 14 || h < 11) return;
            box(b, x + 2.5f, y + h - 3 * LINE, w - 5, LINE, Motion.lerpColor(face, dark, .46f));
            box(b, x + 3, y + LINE, Math.min(6, w / 4), LINE, PixelDigitRenderer.brighten(light, .24f));
        });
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
                if (w >= 160 && h >= 88) {
                    V8HardwareShaders.drawSurfaceGrain(x + 3, y + 3, w - 6, h - 6, colors.accent, .075f);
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
        int fill = Motion.lerpColor(colors.surfaceBg, colors.bevelLight, colors.light ? .17f : .075f);
        int edge = Motion.lerpColor(colors.outline, colors.surfaceBg, colors.light ? .43f : .13f);
        int top = Motion.lerpColor(fill, colors.bevelLight, colors.light ? .92f : .56f);
        int base = Motion.lerpColor(fill, colors.bevelDark, .48f);
        pixels(b -> plate(b, x, y, w, h, edge, fill, top, base));
    }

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

        int active = colors.light ? colors.accent : colors.accentBright;
        int edge = focused ? active : Motion.lerpColor(colors.outline, wellBg, .29f);
        int shadow = Motion.lerpColor(wellBg, colors.outline, colors.light ? .23f : .45f);
        int lip = Motion.lerpColor(wellBg, colors.bevelLight, colors.light ? .81f : .39f);
        pixels(b -> {
            plate(b, x, y, w, h, edge, wellBg, shadow, lip);
            if (w < 10 || h < 10) return;
            if (focused) {
                box(b, x + 2, y + h - 2 * LINE, w - 4, LINE, active);
                box(b, x + 2, y + LINE, 4, LINE, colors.accentBright);
            } else if (readOnly) {
                box(b, x + w - 6, y + h - 4, 3, 2, colors.textMuted);
                box(b, x + w - 5, y + h - 5, 1, 1, colors.textMuted);
            }
        });
    }

    private static void drawInsetTray(V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w, int h) {
        boolean progress = surface == Surface.PROGRESS_TRACK;
        int bg = Motion.lerpColor(colors.insetBg, colors.surfaceBg, progress ? .12f : .23f);
        int dark = Motion.lerpColor(colors.outline, bg, colors.light ? .40f : .08f);
        int light = Motion.lerpColor(bg, colors.bevelLight, colors.light ? .86f : .48f);
        pixels(b -> well(b, x, y, w, h, bg, dark, light));
    }

    /** The trough and lip are both inside the one-unit margin of an 18 x 18 native slot. */
    private static void drawSlotWell(V7ModuleSkinAssets.Tokens colors, Surface surface, int x, int y, int w, int h) {
        boolean selected = surface == Surface.SLOT_SELECTED;
        boolean hovered = surface == Surface.SLOT_HOVER;
        boolean locked = surface == Surface.SLOT_READ_ONLY || surface == Surface.SLOT_DISABLED;
        int accent = colors.light ? colors.accent : colors.accentBright;
        int bg = locked ? Motion.lerpColor(colors.insetBg, colors.bevelDark, .26f)
            : Motion.lerpColor(colors.insetBg, colors.surfaceBg, hovered ? .78f : .28f);
        int dark = hovered || selected ? accent : Motion.lerpColor(colors.outline, bg, colors.light ? .39f : .08f);
        int light = hovered || selected ? colors.accentBright
            : Motion.lerpColor(bg, colors.bevelLight, colors.light ? .91f : .52f);
        pixels(b -> {
            well(b, x, y, w, h, bg, dark, light);
            if (w < 8 || h < 8) return;
            if (selected || hovered) {
                box(b, x, y, 4, 1, accent);
                box(b, x, y, 1, 4, accent);
                box(b, x + w - 4, y + h - 1, 4, 1, accent);
                box(b, x + w - 1, y + h - 4, 1, 4, accent);
            } else if (locked) {
                box(b, x + 2, y + h - 1, 4, 1, colors.bevelDark);
            }
        });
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
        int face = active ? Motion.lerpColor(colors.surfaceBg, colors.bevelLight, colors.light ? .58f : .21f)
            : Motion.lerpColor(colors.insetBg, colors.surfaceBg, .38f);
        int line = active ? (colors.light ? colors.accent : colors.accentBright) : colors.divider;
        int edge = Motion.lerpColor(colors.outline, face, active ? .23f : .51f);
        int lip = Motion.lerpColor(face, colors.bevelLight, active ? .65f : .26f);
        pixels(b -> {
            plate(b, x, y, w, h, edge, face, lip, Motion.lerpColor(face, colors.bevelDark, .48f));
            if (w < 10 || h < 8 || !active) return;
            if (side) {
                box(b, x + LINE, y + 2, LINE, h - 4, line);
            } else {
                box(b, x + 2, y, w - 4, 2 * LINE, line);
                box(b, x + 1, y + h - 2 * LINE, w - 2, 2 * LINE, colors.surfaceBg);
            }
        });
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
        int rim = Motion.lerpColor(colors.surfaceBg, colors.bevelLight, .71f);
        int shade = Motion.lerpColor(colors.surfaceBg, colors.bevelDark, .80f);
        int line = Motion.lerpColor(colors.surfaceBg, colors.outline, .64f);
        int trim = "scifi".equals(skin) ? colors.accentBright : colors.accent;
        pixels(b -> {
            box(b, x, y, w, LINE, colors.outline);
            box(b, x, y + h - LINE, w, LINE, colors.outline);
            box(b, x, y + LINE, LINE, h - 2 * LINE, colors.outline);
            box(b, x + w - LINE, y + LINE, LINE, h - 2 * LINE, colors.outline);
            if (w < 8 || h < 8) return;
            box(b, x + LINE, y + LINE, w - 2 * LINE, 1, rim);
            box(b, x + LINE, y + 1 + LINE, 1, h - 2 - 2 * LINE, rim);
            box(b, x + LINE, y + h - 1 - LINE, w - 2 * LINE, 1, shade);
            box(b, x + w - 1 - LINE, y + 1 + LINE, 1, h - 2 - 2 * LINE, shade);
            if (w < 32 || h < 26) return;
            boolean metal = "industrial".equals(skin) || "enamel".equals(skin);
            boolean signal = "scifi".equals(skin);
            int rail = Math.min(26, w / 5);
            for (int i = 0; i < 4; i++) {
                boolean left = (i & 1) == 0;
                boolean top = (i & 2) == 0;
                int px = left ? x : x + w;
                int py = top ? y : y + h;
                float u = left ? px + 3 : px - 3;
                float v = top ? py + 3 : py - 3;
                float band = top ? py + LINE : py - 2 * LINE;
                int length = signal && (left == top) ? rail + rail / 2 : rail;
                box(b, left ? px + 5 : px - length - 5, band, length, LINE, trim);
                box(b, left ? px + length + 6 : px - length - 8, band, 2, LINE, trim);
                if (metal) {
                    cut(b, u - 1.75f, v - 1.75f, 3.5f, 3.5f, line, 2);
                    cut(b, u - 1, v - 1, 2, 2, rim, 1);
                    box(b, u - LINE, v - LINE / 2, 2 * LINE, LINE, line);
                } else {
                    box(b, left ? px + LINE : px - 2 * LINE, top ? py + 4 : py - 10, LINE, 6, trim);
                    for (int n = 1; n <= 4; n++) {
                        float dx = (left ? 5 - n : n - 6) * LINE;
                        float dy = (top ? n : -1 - n) * LINE;
                        box(b, px + dx, py + dy, LINE, LINE, trim);
                    }
                    if (neko(skin)) {
                        box(b, u - 1, v, 2, LINE, trim);
                        box(b, u - LINE / 2, v - LINE, LINE, LINE * 3, trim);
                    } else {
                        box(b, u - LINE, v - LINE, LINE * 2, LINE * 2, trim);
                    }
                }
            }
        });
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
        int edge = hover ? colors.accentBright : Motion.lerpColor(colors.outline, colors.insetBg, .24f);
        int shade = Motion.lerpColor(colors.insetBg, colors.bevelDark, .63f);
        int lip = hover ? colors.accentBright : Motion.lerpColor(colors.insetBg, colors.bevelLight, .70f);
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, LINE, edge);
        if (w < 6 || h < 6) return;
        pixels(b -> {
            box(b, x + LINE, y + LINE, w - 2 * LINE, LINE, shade);
            box(b, x + LINE, y + 2 * LINE, LINE, h - 4 * LINE, shade);
            box(b, x + LINE, y + h - 2 * LINE, w - 2 * LINE, LINE, lip);
            box(b, x + w - 2 * LINE, y + 2 * LINE, LINE, h - 4 * LINE, lip);
        });
    }

    private static void drawTankFrame(V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        drawSlotRim(colors, x, y, w, h, false);
        if (w < 8 || h < 8) return;
        pixels(b -> {
            for (int pos = 5; pos < h - 4; pos += 5) {
                box(b, x + 2, y + pos, pos % 10 == 0 ? 3 : 1.5f, LINE, colors.accentBright);
            }
        });
    }

    private static void drawScrollTrack(V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        drawInsetTray(colors, Surface.INSET, x, y, w, h);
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
        pixels(b -> {
            int idx = 0;
            for (int cell = -Math.floorMod(offset, 6); cell < length; cell += 6, idx++) {
                int start = Math.max(0, cell);
                float end = Math.min(length, cell + 6 - LINE);
                if (end <= start) continue;
                int cellFill = idx == glintCell ? PixelDigitRenderer.brighten(fill, .14f) : fill;
                if (vertical) {
                    box(b, x, y + start, w, end - start, cellFill);
                    box(b, x, y + start, LINE, end - start, highlight);
                    if (w >= 4) box(b, x + w - LINE, y + start, LINE, end - start, shade);
                } else {
                    box(b, x + start, y, end - start, h, cellFill);
                    box(b, x + start, y, end - start, LINE, highlight);
                    if (h >= 4) box(b, x + start, y + h - LINE, end - start, LINE, shade);
                }
            }
        });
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
        if (neko(skin)) {
            GuiDraw.drawRect(cx - 4, cy - 3, 2, 2, colors.accentBright);
            GuiDraw.drawRect(cx + 2, cy - 3, 2, 2, colors.accentBright);
        }
        GuiDraw.drawRect(cx - 2, cy - 1, 4, 1, colors.accentBright);
    }

    /** Fallback single-ear surface draw (uses the true stepped Neko ear sprite, never an L-bracket). */
    private static void drawEar(String skin, V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h) {
        if (!neko(skin) || w < 8 || h < 6) return;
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
