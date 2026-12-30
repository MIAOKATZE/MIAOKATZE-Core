// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.widget;

import java.util.function.BooleanSupplier;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.SlotGroupWidget;
import com.cleanroommc.modularui.widgets.slot.FluidSlot;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.modularui.widgets.slot.PhantomItemSlot;
import com.miaokatze.miaoui.core.MiaoI18n;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.PixelFrame;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V7ModuleSkinAssets;
import codegt.mui2.v7.modules.V7ModuleSkinAssets.Tokens;
import codegt.mui2.v7.modules.V8ControlSurfaces;
import codegt.mui2.v7.modules.V8ControlSurfaces.Surface;

/** Appearance adapters for native ModularUI2 item and fluid controls. */
public final class MiaoSlots {

    public enum Kind {
        EQUIPMENT,
        INVENTORY,
        HOTBAR
    }

    private MiaoSlots() {}

    /** Applies the active UiSkin's inset & hover styling to a real ModularUI2 ItemSlot. */
    public static ItemSlot skinItemSlot(UiSkin.Context skinCtx, ItemSlot slot) {
        IDrawable face = V8ControlSurfaces.slotFace(skinCtx, slot);
        slot.background((ctx, x, y, w, h, theme) -> {
            if (skinCtx.skin()
                .isV8()) {
                face.draw(ctx, x, y, w, h, theme);
            } else {
                skinCtx.skin()
                    .surfaces()
                    .inset()
                    .draw(ctx, x, y, w, h, theme);
            }
        });
        return slot;
    }

    /**
     * Decorates a native item slot without changing its sync handler, tooltip or input behaviour.
     * The optional read-only flag is visual only. The container still enforces access.
     * An optional empty icon draws inside the one-pixel rim, below the native item and hover layers.
     */
    public static ItemSlot skinItemSlot(UiSkin.Context skin, ItemSlot slot, Kind kind, BooleanSupplier readOnly,
        IDrawable emptyIcon) {
        // Leave the theme underneath so occupied slots retain their well when MUI2 hides slot overlays.
        return slot.backgroundOverlay((ctx, x, y, w, h, theme) -> {
            ModularSlot bound = slot.isSynced() ? slot.getSlot() : null;
            boolean locked = (readOnly != null && readOnly.getAsBoolean())
                || (bound != null && !bound.isPhantom() && !bound.isCanPut() && !bound.isCanTake());
            boolean hovered = slot.isHovering();
            Surface state = locked ? Surface.SLOT_READ_ONLY : hovered ? Surface.SLOT_HOVER : Surface.SLOT;
            UiSkin current = skin.skin();
            IDrawable face = current.isV8() ? V8ControlSurfaces.texture(skin, state)
                : current.surfaces()
                    .inset();
            // A slot can use a different skin from its panel, or change skins while the panel stays open.
            if (slot.isDisableThemeBackground() || theme == null || theme.getBackground() != face) {
                face.draw(ctx, x, y, w, h, theme);
            }
            if (w <= 2 || h <= 2) return;
            int tint = slotTint(V7ModuleSkinAssets.tokens(skin), kind, locked, hovered);
            GuiDraw.drawRect(x + 1, y + 1, w - 2, h - 2, tint);
            if (emptyIcon != null && bound != null && bound.getStack() == null) {
                emptyIcon.draw(ctx, x + 1, y + 1, w - 2, h - 2, theme);
            }
        });
    }

    /** New 18x18 slots have a light-theme contrast patch under the native quantity. */
    public static ItemSlot itemSlot(UiSkin.Context skin, Kind kind, BooleanSupplier readOnly, IDrawable emptyIcon) {
        ItemSlot slot = new ItemSlot() {

            @Override
            protected void drawSlotAmountText(int amount, String format) {
                // MUI2 supplies the actual split/drag amount here. Do not inspect or mutate the stack.
                if ((amount > 1 || format != null) && V7ModuleSkinAssets.tokens(skin).light) {
                    float width = amount < 10 ? 8 : amount < 100 ? 14 : SIZE - 1;
                    PixelFrame.pixels(b -> PixelFrame.cut(b, SIZE - width, SIZE - 9, width, 9, 0x98342332, 2));
                }
                super.drawSlotAmountText(amount, format);
            }
        };
        return skinItemSlot(skin, slot, kind, readOnly, emptyIcon);
    }

    private static int slotTint(Tokens colors, Kind kind, boolean locked, boolean hovered) {
        if (locked) return Motion.withAlpha(Motion.lerpColor(colors.insetBg, colors.bevelDark, 0.30f), 0.64f);
        if (hovered) {
            int sheen = Motion.lerpColor(colors.bevelLight, colors.accentBright, colors.light ? 0.25f : 0.10f);
            return Motion.withAlpha(sheen, colors.light ? 0.65f : 0.51f);
        }
        float lift = kind == Kind.EQUIPMENT ? 0.58f : kind == Kind.HOTBAR ? 0.51f : 0.42f;
        int base = colors.light ? colors.insetBg : colors.surfaceBg;
        return Motion.withAlpha(Motion.lerpColor(base, colors.bevelLight, lift), 0.74f);
    }

    /** Native 9 x 4 player group with the usual hotbar indices, spacing and sync keys. */
    public static SlotGroupWidget playerInventory(UiSkin.Context skin) {
        return SlotGroupWidget
            .playerInventory((index, ignored) -> itemSlot(skin, index < 9 ? Kind.HOTBAR : Kind.INVENTORY, null, null));
    }

    /** Applies phantom cyan/amber configuration overlay styling to a real ModularUI2 PhantomItemSlot. */
    public static PhantomItemSlot skinPhantomSlot(UiSkin.Context skinCtx, PhantomItemSlot slot) {
        IDrawable face = V8ControlSurfaces.slotFace(skinCtx, slot);
        slot.background((ctx, x, y, w, h, theme) -> {
            UiSkin skin = skinCtx.skin();
            if (skin.isV8()) {
                face.draw(ctx, x, y, w, h, theme);
                V8ControlSurfaces.texture(skinCtx, Surface.SLOT_PATTERN)
                    .draw(ctx, x, y, w, h, theme);
                return;
            }
            skin.surfaces()
                .inset()
                .draw(ctx, x, y, w, h, theme);
            GuiDraw.drawBorderInsideXYWH(
                x + 1,
                y + 1,
                Math.max(2, w - 2),
                Math.max(2, h - 2),
                Motion.withAlpha(
                    skin.palette()
                        .statusInfo(),
                    0.72f));
        });
        return slot;
    }

    /** Applies fluid chamber styling to a real ModularUI2 FluidSlot. */
    public static FluidSlot skinFluidSlot(UiSkin.Context skinCtx, FluidSlot slot) {
        slot.background((ctx, x, y, w, h, theme) -> {
            UiSkin skin = skinCtx.skin();
            if (skin.isV8()) {
                Surface face = slot.isHovering() ? Surface.SLOT_HOVER : Surface.SLOT;
                V8ControlSurfaces.texture(skinCtx, face)
                    .draw(ctx, x, y, w, h, theme);
                V8ControlSurfaces.texture(skinCtx, Surface.TANK_FRAME)
                    .draw(ctx, x, y, w, h, theme);
                return;
            }
            skin.surfaces()
                .inset()
                .draw(ctx, x, y, w, h, theme);
            GuiDraw.drawRect(
                x + 2,
                y + h - 3,
                Math.max(2, w - 4),
                1,
                Motion.withAlpha(
                    skin.palette()
                        .statusInfo(),
                    0.55f));
        });
        return slot;
    }

    /** Builds a framed player inventory with an optional native, unmodified slot group. */
    public static ParentWidget<?> skinPlayerInventoryFrame(UiSkin.Context skinCtx, boolean useNativeGroup) {
        ParentWidget<?> frame = new ParentWidget<>();
        frame.size(174, 92);
        frame.background((ctx, x, y, w, h, theme) -> {
            UiSkin skin = skinCtx.skin();
            skin.surfaces()
                .card()
                .draw(ctx, x, y, w, h, theme);
            UiBehaviors.drawFittedSingleLine(
                MiaoI18n.tr("miaoui.gtnh.player_inv"),
                x + 6,
                y + 3,
                w - 12,
                10,
                skin.palette()
                    .textTitle(),
                skin.palette()
                    .textShadowOnSurface(),
                Alignment.CenterLeft);
        });
        if (useNativeGroup) {
            frame.child(
                SlotGroupWidget.playerInventory(false)
                    .pos(6, 15));
        }
        return frame;
    }
}
