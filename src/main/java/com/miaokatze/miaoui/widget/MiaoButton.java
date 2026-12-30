// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.widget;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V8ControlSurfaces;
import codegt.mui2.v7.modules.V8ControlSurfaces.Surface;

/**
 * V3 11-Variant Skin-Crafted Minecraft Button:
 * - Standard semantic actions: DEFAULT, PRIMARY, DANGER, SUCCESS, GHOST, ICON, ROW
 * - GTMB-style compact square icon buttons: TOOL_SQUARE, TOOL_TOGGLE (with corner hotkey badge & active LED strip)
 * - Compact filter tag chip: PILL_TAG
 * - Two-zone split button: SPLIT_ACTION
 */
public class MiaoButton extends ButtonWidget<MiaoButton> {

    public enum Variant {
        DEFAULT,
        PRIMARY,
        DANGER,
        SUCCESS,
        GHOST,
        ICON,
        ROW,
        TOOL_SQUARE,
        TOOL_TOGGLE,
        PILL_TAG,
        SPLIT_ACTION
    }

    private final UiSkin.Context skinCtx;
    private Variant variant = Variant.DEFAULT;
    private Supplier<String> label = () -> "";
    private String icon;
    private String hotkey;
    private Runnable onClick = () -> {};
    private Runnable onSecondaryClick;
    private final UiBehaviors.Availability availability = new UiBehaviors.Availability();
    private BooleanSupplier selected = () -> false;
    private BooleanSupplier compactMode = () -> false;
    private final Motion.AnimatedFloat hoverAnim = new Motion.AnimatedFloat(0f, 70f);
    private final Motion.AnimatedFloat pressAnim = new Motion.AnimatedFloat(0f, 45f);
    private boolean pressedNow;

    public MiaoButton(UiSkin.Context skinCtx) {
        this.skinCtx = skinCtx;
        disableThemeBackground(true);
        disableHoverThemeBackground(true);
        height(18);
        onMousePressed(mouseButton -> {
            if (mouseButton != 0) return false;
            if (!availability.isAvailable()) return true;
            pressedNow = true;
            if (variant == Variant.SPLIT_ACTION && onSecondaryClick != null
                && getContext().getMouseX() >= splitPosition()) {
                onSecondaryClick.run();
            } else {
                onClick.run();
            }
            return true;
        });
    }

    private int splitPosition() {
        return Math.max(18, getArea().width - 15);
    }

    public MiaoButton variant(Variant variant) {
        this.variant = variant == null ? Variant.DEFAULT : variant;
        if (this.variant == Variant.TOOL_SQUARE || this.variant == Variant.TOOL_TOGGLE) {
            size(18, 18);
        }
        return this;
    }

    public MiaoButton label(String text) {
        this.label = () -> text == null ? "" : text;
        return this;
    }

    public MiaoButton label(Supplier<String> supplier) {
        this.label = supplier == null ? () -> "" : supplier;
        return this;
    }

    public MiaoButton icon(String iconName) {
        this.icon = iconName;
        return this;
    }

    /** Optional 1-char corner hotkey badge for GTMB TOOL_SQUARE / TOOL_TOGGLE buttons (e.g. "R", "G", "1"). */
    public MiaoButton hotkey(String key) {
        this.hotkey = key;
        return this;
    }

    public MiaoButton action(Runnable action) {
        this.onClick = action == null ? () -> {} : action;
        return this;
    }

    /** Independent secondary action invoked when clicking the right split-arrow zone of SPLIT_ACTION. */
    public MiaoButton secondaryAction(Runnable action) {
        this.onSecondaryClick = action;
        return this;
    }

    public String hotkeyText() {
        return hotkey;
    }

    /** Programmatically invokes this button's primary action if currently available (used by hotkey router). */
    public boolean triggerIfAvailable() {
        if (!availability.isAvailable() || !isEnabled()) return false;
        onClick.run();
        return true;
    }

    public MiaoButton availableIf(BooleanSupplier predicate) {
        this.availability.set(predicate);
        return this;
    }

    public MiaoButton selectedIf(BooleanSupplier predicate) {
        this.selected = predicate == null ? () -> false : predicate;
        return this;
    }

    public MiaoButton compactIf(BooleanSupplier predicate) {
        this.compactMode = predicate == null ? () -> false : predicate;
        return this;
    }

    @Override
    public boolean onMouseRelease(int mouseButton) {
        pressedNow = false;
        return super.onMouseRelease(mouseButton);
    }

    @Override
    public void onMouseEndHover() {
        pressedNow = false;
        super.onMouseEndHover();
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
        WidgetTheme widgetTheme = widgetThemeEntry.getTheme();
        UiSkin skin = skinCtx.skin();
        UiSkin.UiPalette pal = skin.palette();
        int w = getArea().width;
        int h = getArea().height;
        boolean avail = availability.isAvailable() && isEnabled();
        boolean sel = selected.getAsBoolean();
        boolean hov = avail && isHovering();
        boolean isTool = variant == Variant.TOOL_SQUARE || variant == Variant.TOOL_TOGGLE;
        boolean isRichFill = variant == Variant.PRIMARY || variant == Variant.DANGER || variant == Variant.SUCCESS;
        int pressOffset;
        if (skin.isV8()) {
            V8ControlSurfaces.texture(skinCtx, v8Face(avail, sel, hov))
                .draw(context, 0, 0, w, h, widgetTheme);
            pressOffset = avail && pressedNow ? 1 : sel ? 0 : -1;
        } else {
            pressOffset = drawLegacyFace(context, widgetTheme, skin, w, h, avail, sel, hov, isTool);
        }
        String text = label.get();
        boolean hasIcon = icon != null && !icon.isEmpty();

        int textColor;
        boolean shadow;
        int iconColor;
        if (!avail) {
            textColor = pal.textDisabled();
            iconColor = pal.textDisabled();
            shadow = false;
        } else if (isRichFill && (!skin.isV8() || (!pressedNow && !sel))) {
            textColor = pal.textOnPrimary();
            iconColor = pal.textOnPrimary();
            shadow = true;
        } else if (variant == Variant.GHOST || variant == Variant.ROW) {
            textColor = sel ? pal.textTitle() : pal.textBody();
            iconColor = sel ? pal.iconTintAccent() : pal.iconTint();
            shadow = pal.textShadowOnSurface();
        } else if (variant == Variant.PILL_TAG) {
            textColor = sel ? pal.textOnButton() : pal.textBody();
            iconColor = sel ? pal.iconTintOnButton() : pal.iconTintAccent();
            shadow = sel ? pal.textShadowOnButton() : pal.textShadowOnSurface();
        } else {
            textColor = pal.textOnButton();
            iconColor = pal.iconTintOnButton();
            shadow = pal.textShadowOnButton();
        }

        if (isTool) {
            int iconSize = (Math.min(w, h) >= 20) ? 12 : 10;
            int ix = (w - iconSize) / 2;
            int iy = (h - iconSize) / 2 + pressOffset - (variant == Variant.TOOL_TOGGLE && sel ? 1 : 0);
            if (hasIcon) {
                MiaoDraw.drawTintedIcon(skin, context, icon, ix, iy, iconSize, iconColor, widgetTheme);
            } else if (text != null && !text.isEmpty()) {
                UiBehaviors.drawFittedSingleLine(text, 2, pressOffset, w - 4, h, textColor, shadow, Alignment.Center);
            }
            if (hotkey != null && !hotkey.isEmpty() && w >= 16) {
                UiBehaviors
                    .drawOutlinedSingleLine(hotkey, w - 9, h - 9, 8, 8, 0xFFFFF4C8, 0xD0140E0A, Alignment.CenterRight);
            }
            return;
        }

        if (variant == Variant.PILL_TAG) {
            int dotCol = sel ? pal.statusOnline() : pal.textMuted();
            int dy = (h - 4) / 2 + pressOffset;
            GuiDraw.drawRect(5, dy, 4, 4, dotCol);
            UiBehaviors.drawFittedSingleLine(
                text,
                12,
                pressOffset,
                Math.max(6, w - 15),
                h,
                textColor,
                shadow,
                Alignment.CenterLeft);
            return;
        }

        if (variant == Variant.SPLIT_ACTION) {
            int splitX = splitPosition();
            if (hov && context.getMouseX() >= splitX) {
                GuiDraw.drawRect(
                    splitX + 1,
                    2,
                    Math.max(2, w - splitX - 3),
                    Math.max(2, h - 4),
                    Motion.withAlpha(pal.textAccent(), 0.28f));
            }
            GuiDraw.drawRect(splitX, 3, 1, Math.max(2, h - 6), Motion.withAlpha(pal.divider(), 0.85f));
            MiaoDraw.drawTintedIcon(
                skin,
                context,
                "chevron_down",
                splitX + 3,
                (h - 8) / 2 + pressOffset,
                8,
                iconColor,
                widgetTheme);
            int tx = 5;
            if (hasIcon) {
                MiaoDraw
                    .drawTintedIcon(skin, context, icon, tx, (h - 10) / 2 + pressOffset, 10, iconColor, widgetTheme);
                tx += 13;
            }
            UiBehaviors.drawFittedSingleLine(
                text,
                tx,
                pressOffset,
                Math.max(6, splitX - tx - 2),
                h,
                textColor,
                shadow,
                Alignment.CenterLeft);
            return;
        }

        boolean compact = variant == Variant.ICON || compactMode.getAsBoolean() || text == null || text.isEmpty();
        int iconSize = 10;
        if (hasIcon && compact) {
            int ix = (w - iconSize) / 2;
            int iy = (h - iconSize) / 2 + pressOffset;
            MiaoDraw.drawTintedIcon(skin, context, icon, ix, iy, iconSize, iconColor, widgetTheme);
        } else if (hasIcon) {
            int padLeft = variant == Variant.ROW ? 6 : 5;
            int iy = (h - iconSize) / 2 + pressOffset;
            MiaoDraw.drawTintedIcon(skin, context, icon, padLeft, iy, iconSize, iconColor, widgetTheme);
            int tx = padLeft + iconSize + 3;
            int tw = Math.max(4, w - tx - 4);
            UiBehaviors.drawFittedSingleLine(text, tx, pressOffset, tw, h, textColor, shadow, Alignment.CenterLeft);
        } else {
            int inset = variant == Variant.ROW ? 6 : 4;
            Alignment align = variant == Variant.ROW ? Alignment.CenterLeft : Alignment.Center;
            UiBehaviors.drawFittedSingleLine(
                text,
                inset,
                pressOffset,
                Math.max(4, w - inset * 2),
                h,
                textColor,
                shadow,
                align);
        }
    }

    private Surface v8Face(boolean available, boolean selected, boolean hover) {
        if (!available) return Surface.BUTTON_DISABLED;
        if (pressedNow) return Surface.BUTTON_PRESSED;
        if (selected) return hover ? Surface.BUTTON_SELECTED_HOVER : Surface.BUTTON_SELECTED;
        switch (variant) {
            case PRIMARY:
                return hover ? Surface.BUTTON_PRIMARY_HOVER : Surface.BUTTON_PRIMARY;
            case DANGER:
                return hover ? Surface.BUTTON_DANGER_HOVER : Surface.BUTTON_DANGER;
            case SUCCESS:
                return hover ? Surface.BUTTON_SUCCESS_HOVER : Surface.BUTTON_SUCCESS;
            case ROW:
            case GHOST:
                return hover ? Surface.ITEM_CELL_HOVER : Surface.ITEM_CELL;
            default:
                return hover ? Surface.BUTTON_HOVER : Surface.BUTTON_NORMAL;
        }
    }

    private int drawLegacyFace(ModularGuiContext context, WidgetTheme widgetTheme, UiSkin skin, int w, int h,
        boolean avail, boolean sel, boolean hov, boolean isTool) {
        UiSkin.UiPalette pal = skin.palette();
        UiSkin.UiSurfaces surf = skin.surfaces();
        hoverAnim.setTarget(hov ? 1f : 0f);
        pressAnim.setTarget(avail && pressedNow ? 1f : 0f);
        float hv = hoverAnim.sample();
        float pv = pressAnim.sample();

        // 1. Skin-crafted background surface by variant
        if (variant == Variant.GHOST) {
            if (sel) {
                GuiDraw.drawRect(0, 0, w, h, pal.rowSelected());
                GuiDraw.drawBorderInsideXYWH(0, 0, w, h, pal.textAccent());
            } else if (hv > 0.02f) {
                GuiDraw.drawRect(0, 0, w, h, Motion.withAlpha(pal.rowHover(), hv));
            }
        } else if (variant == Variant.ROW) {
            int bg = sel ? pal.rowSelected() : Motion.lerpColor(pal.rowNormal(), pal.rowHover(), hv);
            GuiDraw.drawRect(0, 0, w, h, bg);
            GuiDraw.drawRect(0, h - 1, w, 1, pal.rowBorder());
            if (sel) {
                GuiDraw.drawRect(0, 1, 2, Math.max(1, h - 2), pal.textAccent());
            }
        } else if (variant == Variant.PILL_TAG) {
            UITexture tex = !avail ? surf.buttonDisabled()
                : (sel ? surf.buttonSelected() : (hov ? surf.buttonHover() : surf.badge()));
            tex.draw(context, 0, 0, w, h, widgetTheme);
        } else if (isTool) {
            UITexture tex;
            if (!avail) tex = surf.buttonDisabled();
            else if (pressedNow) tex = surf.buttonPressed();
            else if (sel) tex = surf.toolActive();
            else tex = hov ? surf.toolHover() : surf.toolNormal();
            tex.draw(context, 0, 0, w, h, widgetTheme);
            if (variant == Variant.TOOL_TOGGLE && sel && avail) {
                // Crisp latching bottom accent LED strip on active GTMB toggle button!
                GuiDraw.drawRect(
                    3,
                    h - 3,
                    Math.max(4, w - 6),
                    2,
                    skin.fx()
                        .glowPrimary());
            }
        } else {
            UITexture tex;
            if (!avail) {
                tex = surf.buttonDisabled();
            } else if (pressedNow) {
                tex = surf.buttonPressed();
            } else if (variant == Variant.PRIMARY) {
                tex = hov ? surf.buttonPrimaryHover() : surf.buttonPrimary();
            } else if (variant == Variant.DANGER) {
                tex = hov ? surf.buttonDangerHover() : surf.buttonDanger();
            } else if (variant == Variant.SUCCESS) {
                tex = hov ? surf.buttonSuccessHover() : surf.buttonSuccess();
            } else if (sel) {
                tex = hov ? surf.buttonSelectedHover() : surf.buttonSelected();
            } else {
                tex = hov ? surf.buttonHover() : surf.buttonNormal();
            }
            tex.draw(context, 0, 0, w, h, widgetTheme);
        }

        // 2. Pixel sheen + selected pixel-pulse border + skin-specific animated decor FX!
        if (avail && variant != Variant.ROW) {
            boolean isPrimary = variant == Variant.PRIMARY;
            UiShaders.drawButtonSheen(0, 0, w, h, hv, pv, isPrimary, skin);
            if (sel && variant != Variant.GHOST) {
                UiShaders.drawGlowBorder(0, 0, w, h, 1.0f, isTool ? 0.85f : 0.72f, skin);
            }
            if (variant != Variant.GHOST) {
                MiaoDecorFx.drawButtonSkinFx(skin, w, h, hv, sel, isPrimary);
            }
        } else if (avail && sel) {
            UiShaders.drawGlowBorder(0, 0, w, h, 1.0f, 0.55f, skin);
        }

        return avail && pv > 0.45f ? 1 : 0;
    }
}
