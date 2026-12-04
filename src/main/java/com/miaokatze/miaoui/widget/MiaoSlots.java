// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaoui.widget;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.SlotGroupWidget;
import com.cleanroommc.modularui.widgets.slot.FluidSlot;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.PhantomItemSlot;
import com.miaokatze.miaoui.core.MiaoI18n;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V8ControlSurfaces;
import codegt.mui2.v7.modules.V8ControlSurfaces.Surface;

/** Appearance adapters for native ModularUI2 item and fluid controls. */
public final class MiaoSlots {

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

    /**
     * Builds a skinned 9x4 player inventory container wrapping native SlotGroupWidget.playerInventory(false),
     * aligned with GTIT NekoVMGuiV2#L515-L524 dual-side registration pattern.
     */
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
