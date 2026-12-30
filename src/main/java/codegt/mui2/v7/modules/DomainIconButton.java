// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.item.ItemStack;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IFocusedWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.PixelFrame;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * Checklist Module 4: {@code DomainIconButton} (Revised & Expanded).
 *
 * <p>
 * Full 6-state domain tool/action button sharing a single hit region:
 * 1. {@code normal}, {@code hover}, {@code selected}, {@code selected+hover}, {@code focused}, and {@code disabled}.
 * 2. High-contrast disabled rendering on ALL 5 skins (fixes unreadable white-on-light-kraft disabled labels).
 * 3. Supports host-supplied {@link IDrawable} icons, real {@link ItemStack} icons, optional text labels,
 * keyboard Enter/Space activation when focused, and narrow toolbar icon-only sizing.
 */
public final class DomainIconButton extends Widget<DomainIconButton> implements Interactable, IFocusedWidget {

    public enum KeyTone {
        STANDARD,
        PRIMARY,
        DESTRUCTIVE
    }

    private final UiSkin.Context skin;
    private final BooleanSupplier available;
    private final BooleanSupplier selected;
    private final Runnable action;
    private IDrawable normalIcon;
    private IDrawable selectedIcon;
    private IDrawable hoverIcon;
    private IDrawable selectedHoverIcon;
    private IDrawable disabledIcon;
    private Supplier<ItemStack> itemIcon;
    private Supplier<String> label;
    private boolean focused;
    private boolean focusPreview;
    private boolean compactToolbarMode;
    private boolean pixelKeycap;
    private KeyTone keyTone = KeyTone.STANDARD;

    private DomainIconButton(UiSkin.Context skin, String name, IDrawable icon, BooleanSupplier available,
        BooleanSupplier selected, IKey tooltipKey, Runnable action) {
        this.skin = skin;
        this.normalIcon = icon;
        this.available = available == null ? () -> true : available;
        this.selected = selected == null ? () -> false : selected;
        this.action = action;
        name(name);
        size(18, 18);
        if (tooltipKey != null) {
            tooltip(t -> t.addLine(tooltipKey));
        }
    }

    public static DomainIconButton create(UiSkin.Context skin, String name, IDrawable icon, BooleanSupplier available,
        BooleanSupplier selected, IKey tooltipKey, Runnable action) {
        return new DomainIconButton(skin, name, icon, available, selected, tooltipKey, action);
    }

    public DomainIconButton stateIcons(IDrawable selectedIcon, IDrawable hoverIcon, IDrawable selectedHoverIcon,
        IDrawable disabledIcon) {
        this.selectedIcon = selectedIcon;
        this.hoverIcon = hoverIcon;
        this.selectedHoverIcon = selectedHoverIcon;
        this.disabledIcon = disabledIcon;
        return this;
    }

    public DomainIconButton itemIcon(Supplier<ItemStack> itemSupplier) {
        this.itemIcon = itemSupplier;
        return this;
    }

    public DomainIconButton label(Supplier<String> label) {
        this.label = label;
        return this;
    }

    /** Use the V8 raised key while retaining the same icon, focus and action bindings. */
    public DomainIconButton pixelKeycap() {
        this.pixelKeycap = true;
        return this;
    }

    public DomainIconButton primaryKeycap() {
        this.keyTone = KeyTone.PRIMARY;
        return pixelKeycap();
    }

    public DomainIconButton destructiveKeycap() {
        this.keyTone = KeyTone.DESTRUCTIVE;
        return pixelKeycap();
    }

    /** Retain a production button's identity, click guards, tooltip and callbacks. */
    public static ButtonWidget<?> skinNative(UiSkin.Context skin, ButtonWidget<?> button, Supplier<String> label,
        BooleanSupplier enabled, BooleanSupplier selected, KeyTone tone) {
        button.disableThemeBackground(true);
        IDrawable normal = nativeSurface(skin, button, enabled, selected, tone, false);
        IDrawable hovered = nativeSurface(skin, button, enabled, selected, tone, true);
        button.background(normal);
        button.hoverBackground(hovered);
        button.overlay((ctx, x, y, w, h, theme) -> {
            V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.tokens(skin);
            boolean active = enabled.getAsBoolean();
            boolean v8 = V8ControlSurfaces.isMounted(skin);
            boolean accentFace = tone != KeyTone.STANDARD && (!v8 || selected == null || !selected.getAsBoolean());
            int ink = !active ? colors.textDisabled : accentFace ? 0xFFFFF4D6 : colors.textPrimary;
            UiBehaviors.drawFittedSingleLine(
                label.get(),
                x + 3,
                y,
                w - 6,
                h,
                ink,
                active && (!colors.light || v8 && accentFace),
                Alignment.Center);
        });
        return button;
    }

    private static IDrawable nativeSurface(UiSkin.Context skin, ButtonWidget<?> owner, BooleanSupplier enabled,
        BooleanSupplier selected, KeyTone tone, boolean hover) {
        IDrawable candidate = V8ControlSurfaces.buttonFace(skin, owner, enabled, selected, tone);
        return (ctx, x, y, w, h, theme) -> {
            if (V8ControlSurfaces.isMounted(skin)) {
                candidate.draw(ctx, x, y, w, h, theme);
            } else {
                drawKeycap(
                    V7ModuleSkinAssets.tokens(skin),
                    x,
                    y,
                    w,
                    h,
                    enabled.getAsBoolean(),
                    selected != null && selected.getAsBoolean(),
                    hover,
                    tone);
            }
        };
    }

    /** A bound command row keeps the host's input and glyph, with an optional live key binding on its right. */
    public static ButtonWidget<?> skinCommand(UiSkin.Context skin, PixelActionMark mark, ButtonWidget<?> nativeButton,
        IDrawable glyph, Supplier<String> caption, Supplier<String> binding, BooleanSupplier enabled,
        BooleanSupplier selected) {
        skinNative(skin, nativeButton, caption, enabled, selected, KeyTone.STANDARD);
        IDrawable label = (ctx, x, y, w, h, theme) -> {
            V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.tokens(skin);
            String key = binding == null ? "" : binding.get();
            int keyWidth = 0;
            if (key != null && !key.isEmpty() && w >= 80) {
                int textWidth = com.cleanroommc.modularui.drawable.text.TextRenderer.getFontRenderer()
                    .getStringWidth(key);
                keyWidth = Math.min(w / 2, Math.max(25, textWidth + 11));
                int left = x + w - keyWidth - 3;
                if (V8ControlSurfaces.isMounted(skin)) {
                    drawV8Plate(
                        left,
                        y + 3,
                        keyWidth,
                        h - 6,
                        colors.outline,
                        colors.insetBg,
                        colors.bevelLight,
                        colors.bevelDark);
                } else {
                    V7ModuleSkinAssets.drawChunkyFrame(
                        left,
                        y + 3,
                        keyWidth,
                        h - 6,
                        colors.outline,
                        colors.bevelDark,
                        colors.insetBg);
                }
                UiBehaviors.drawFittedSingleLine(
                    key,
                    left + 2,
                    y + 2,
                    keyWidth - 4,
                    h - 4,
                    enabled.getAsBoolean() ? colors.textPrimary : colors.textDisabled,
                    !colors.light,
                    Alignment.Center);
            }
            UiBehaviors.drawFittedSingleLine(
                caption.get(),
                x + 4,
                y,
                Math.max(1, w - keyWidth - 9),
                h,
                enabled.getAsBoolean() ? colors.textPrimary : colors.textDisabled,
                !colors.light,
                Alignment.CenterLeft);
        };
        nativeButton.overlay(glyph == null ? label : mark.overlay(glyph, label, () -> true));
        return nativeButton;
    }

    /** A dark face for a host-owned light caption or icon which cannot be reconstructed from its tooltip. */
    public static void frameNativeDisplay(UiSkin.Context skin, ButtonWidget<?> button, BooleanSupplier enabled) {
        button.disableThemeBackground(true);
        button.background(readoutFace(skin, enabled, false));
        button.hoverBackground(readoutFace(skin, enabled, true));
    }

    private static IDrawable readoutFace(UiSkin.Context skin, BooleanSupplier enabled, boolean hover) {
        return (ctx, x, y, width, height, theme) -> {
            V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.tokens(skin);
            int face = PixelDigitRenderer.darken(colors.bevelDark, colors.light ? .42f : .84f);
            int edge = hover && enabled.getAsBoolean() ? colors.accentBright : colors.bevelLight;
            if (V8ControlSurfaces.isMounted(skin)) {
                drawV8Plate(x, y, width, height, colors.outline, face, edge, colors.bevelDark);
            } else {
                PixelDigitRenderer
                    .drawPixelKeycap(x, y, width, height, face, edge, colors.bevelDark, colors.outline, false, true);
            }
        };
    }

    /** Insets and filter chips with their own face colors, outside the standard button states. */
    static void drawV8Plate(int x, int y, int w, int h, int edge, int face, int hi, int lo) {
        int top = Motion.lerpColor(face, hi, .60f);
        int bottom = Motion.lerpColor(face, lo, .60f);
        PixelFrame.pixels(b -> PixelFrame.plate(b, x, y, w, h, edge, face, top, bottom));
    }

    private static void drawKeycap(V7ModuleSkinAssets.Tokens colors, int x, int y, int w, int h, boolean enabled,
        boolean selected, boolean hover, KeyTone tone) {
        int rim = enabled && (selected || hover) ? colors.accentBright : colors.bevelLight;
        int base = enabled && hover ? PixelDigitRenderer.brighten(colors.surfaceBg, .12f) : colors.surfaceBg;
        if (enabled && tone != KeyTone.STANDARD) {
            int accent = tone == KeyTone.DESTRUCTIVE ? colors.statusError : colors.accent;
            base = PixelDigitRenderer.darken(accent, hover ? .70f : .58f);
            rim = tone == KeyTone.DESTRUCTIVE ? accent : colors.accentBright;
        }
        PixelDigitRenderer.drawPixelKeycap(
            x,
            y,
            w,
            h,
            selected ? colors.insetBg : base,
            rim,
            colors.bevelDark,
            colors.outline,
            selected,
            true);
        if (selected) GuiDraw.drawRect(x + 3, y + 3, 2, Math.max(1, h - 6), colors.accentBright);
    }

    public DomainIconButton compactToolbar(boolean compact) {
        this.compactToolbarMode = compact;
        if (compact) size(16, 16);
        return this;
    }

    public void setKeyboardFocused(boolean focused) {
        if (!isValid()) {
            focusPreview = focused;
            return;
        }
        focusPreview = false;
        if (focused && isAvailable()) {
            getContext().focus(this);
        } else if (!focused && isFocused()) {
            getContext().removeFocus();
        }
    }

    public boolean isKeyboardFocused() {
        return isFocused() || focusPreview;
    }

    @Override
    public boolean isFocused() {
        return focused;
    }

    @Override
    public void onFocus(ModularGuiContext context) {
        focused = true;
        focusPreview = false;
    }

    @Override
    public void onRemoveFocus(ModularGuiContext context) {
        focused = false;
        focusPreview = false;
    }

    public boolean isAvailable() {
        return available.getAsBoolean();
    }

    public boolean isSelectedState() {
        return selected.getAsBoolean();
    }

    public String visualStateTag() {
        if (!isAvailable()) return "disabled";
        boolean sel = isSelectedState();
        boolean hov = isHovering();
        if (sel && hov) return "selected_hover";
        if (sel) return "selected";
        if (hov) return "hover";
        if (isKeyboardFocused()) return "focused";
        return "normal";
    }

    @Override
    public Result onMousePressed(int mouseButton) {
        if (mouseButton != 0) return Result.IGNORE;
        if (!isAvailable()) return Result.SUCCESS;
        getContext().focus(this);
        Interactable.playButtonClickSound();
        if (action != null) action.run();
        return Result.SUCCESS;
    }

    @Override
    public Result onKeyPressed(char typedChar, int keyCode) {
        if (!isFocused()) return Result.IGNORE;
        // Enter (28) or Space (57)
        if ((keyCode == 28 || keyCode == 57) && isAvailable()) {
            Interactable.playButtonClickSound();
            if (action != null) action.run();
            return Result.SUCCESS;
        }
        return Result.IGNORE;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 8 || h < 8) return;

        V7ModuleSkinAssets.SkinSet assets = V7ModuleSkinAssets.of(skin);
        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        WidgetTheme theme = widgetTheme.getTheme();

        boolean enabled = isAvailable();
        boolean sel = isSelectedState();
        boolean hov = isHovering();
        boolean v8 = V8ControlSurfaces.isMounted(skin);

        UITexture bg;
        if (!enabled) {
            bg = assets.btnToolDisabled;
        } else if (sel && hov) {
            bg = assets.btnToolSelectedHover;
        } else if (sel) {
            bg = assets.btnToolSelected;
        } else if (hov) {
            bg = assets.btnToolHover;
        } else {
            bg = assets.btnToolNormal;
        }
        if (v8) {
            V8ControlSurfaces
                .drawButton(tk, 0, 0, w, h, enabled, sel, hov, hov && V8ControlSurfaces.primaryPressed(), keyTone);
        } else if (pixelKeycap) {
            drawKeycap(tk, 0, 0, w, h, enabled, sel, hov, keyTone);
        } else {
            bg.draw(context, 0, 0, w, h, theme);
        }

        // Keyboard focus ring (chunky breathing corner brackets + clean inner frame, distinct from hover & backlight)
        if (isKeyboardFocused() && enabled) {
            float fp = V8MotionClock.breath(1600L, 0.65f, 1.0f, 0L);
            int fc = PixelDigitRenderer.withAlpha(tk.accentBright, Math.round(fp * 255f));
            GuiDraw.drawBorderInsideXYWH(1, 1, w - 2, h - 2, fc);
            GuiDraw.drawRect(1, 1, 4, 1, 0xEEFFFFFF);
            GuiDraw.drawRect(1, 1, 1, 4, 0xEEFFFFFF);
            GuiDraw.drawRect(w - 5, h - 2, 4, 1, fc);
            GuiDraw.drawRect(w - 2, h - 5, 1, 4, fc);
        }

        boolean pressedNow = enabled && hov && V8ControlSurfaces.primaryPressed();
        int textShift = pressedNow ? 1 : (sel ? 0 : -1);

        String text = compactToolbarMode || label == null ? null : label.get();
        ItemStack stack = itemIcon == null ? null : itemIcon.get();
        IDrawable icon = resolveIcon(enabled, sel, hov);
        boolean hasIcon = stack != null || icon != null;
        boolean hasText = text != null && !text.isEmpty() && (w >= 30 || (pixelKeycap && !hasIcon));
        boolean accentFace = keyTone != KeyTone.STANDARD && (!v8 || !sel);
        int ink = !enabled ? tk.textDisabled : accentFace ? 0xFFFFF4D6 : tk.textPrimary;
        boolean shadow = enabled && (!tk.light || v8 && accentFace);

        int iconSize = Math.min(16, Math.min(w - 4, h - 4));
        if (hasIcon && hasText) {
            int ix = sel ? 6 : 3;
            int iy = (h - iconSize) / 2 + (pressedNow ? 1 : 0);
            drawIconGraphic(context, stack, icon, ix, iy, iconSize, theme);
            int tx = ix + iconSize + 3;
            int tw = Math.max(8, w - tx - 3);
            int color = v8 ? ink : enabled ? tk.textPrimary : tk.textDisabled;
            UiBehaviors.drawFittedSingleLine(text, tx, textShift, tw, h, color, shadow, Alignment.CenterLeft);
        } else if (hasIcon) {
            int ix = (w - iconSize) / 2;
            int iy = (h - iconSize) / 2 + (pressedNow ? 1 : 0);
            drawIconGraphic(context, stack, icon, ix, iy, iconSize, theme);
        } else if (hasText) {
            int lx = sel ? 6 : 3;
            UiBehaviors
                .drawFittedSingleLine(text, lx, textShift, Math.max(8, w - lx - 3), h, ink, shadow, Alignment.Center);
        }

        if (!enabled && !v8) {
            // Subtle muted veil over icon only when disabled; keeps text legible on kraft & neko!
            GuiDraw.drawRect(2, 2, w - 4, h - 4, tk.light ? 0x223B2613 : 0x330B1622);
        }
    }

    private IDrawable resolveIcon(boolean enabled, boolean sel, boolean hov) {
        if (!enabled && disabledIcon != null) return disabledIcon;
        if (sel && hov && selectedHoverIcon != null) return selectedHoverIcon;
        if (sel && selectedIcon != null) return selectedIcon;
        if (hov && hoverIcon != null) return hoverIcon;
        return normalIcon;
    }

    private void drawIconGraphic(ModularGuiContext context, ItemStack stack, IDrawable icon, int x, int y, int size,
        WidgetTheme theme) {
        if (stack != null) {
            new ItemDrawable(stack).draw(context, x, y, size, size, theme);
        } else if (icon != null) {
            icon.draw(context, x, y, size, size, theme);
        }
    }
}
