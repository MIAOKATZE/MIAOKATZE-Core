// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.text.TextRenderer;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.widget.MiaoSlots;

/**
 * Checklist Module 2: {@code SlotState} (Revised & Expanded).
 *
 * <p>
 * Skins a native ModularUI2 {@link ItemSlot} and attaches a non-blocking state overlay that
 * cleanly distinguishes:
 * 1. {@link SlotMode#ROW_LOCKED} — horizontal latch bar + padlock glyph (distinct in 96-slot grids).
 * 2. {@link SlotMode#COL_LOCKED} — vertical column rail + top/bottom clamps (never confused with row lock).
 * 3. {@link SlotMode#OPEN_EMPTY} — recessed open slot guide with optional ghost/empty icon.
 * 4. {@link SlotMode#INVESTED} — occupied/invested slot with high-contrast 1–15 corner badge pill.
 * 5. {@link SlotMode#DISABLED} — diagonal hatched muted veil.
 *
 * <p>
 * All click, drag, shift-click, and hover tooltip interactions remain owned by the underlying {@link ItemSlot}.
 */
public final class SlotState extends Widget<SlotState> {

    public enum SlotMode {
        OCCUPIED,
        OPEN_EMPTY,
        ROW_LOCKED,
        COL_LOCKED,
        DISABLED,
        INVESTED
    }

    private final UiSkin.Context skin;
    private final ItemSlot slot;
    private Supplier<SlotMode> modeSupplier;
    private BooleanSupplier rowLocked = () -> false;
    private BooleanSupplier colLocked = () -> false;
    private BooleanSupplier disabled = () -> false;
    private IDrawable customLockOverlay;
    private Supplier<IDrawable> emptyIcon = () -> null;
    private IntSupplier count = () -> -1;
    private Supplier<String> cornerTag = () -> null;

    private SlotState(UiSkin.Context skin, ItemSlot slot) {
        this.skin = skin;
        this.slot = slot;
        name((slot.getName() == null ? "slot" : slot.getName()) + "-state");
    }

    public static ItemSlot skin(UiSkin.Context skin, ItemSlot slot) {
        if (V8ControlSurfaces.isMounted(skin)) {
            slot.background(V8ControlSurfaces.slotFace(skin, slot));
        } else {
            MiaoSlots.skinItemSlot(skin, slot);
        }
        return slot;
    }

    public static SlotState attach(ParentWidget<?> parent, UiSkin.Context skin, ItemSlot slot) {
        SlotState overlay = new SlotState(skin, slot);
        parent.child(overlay);
        return overlay;
    }

    /** Explicit mode supplier takes precedence over individual boolean suppliers. */
    public SlotState mode(Supplier<SlotMode> modeSupplier) {
        this.modeSupplier = modeSupplier;
        return this;
    }

    /** Backward-compatible single lock flag (maps to {@link SlotMode#ROW_LOCKED}). */
    public SlotState locked(BooleanSupplier locked, IDrawable customOverlay) {
        this.rowLocked = locked == null ? () -> false : locked;
        this.customLockOverlay = customOverlay;
        return this;
    }

    public SlotState rowLocked(BooleanSupplier rowLocked) {
        this.rowLocked = rowLocked == null ? () -> false : rowLocked;
        return this;
    }

    public SlotState colLocked(BooleanSupplier colLocked) {
        this.colLocked = colLocked == null ? () -> false : colLocked;
        return this;
    }

    public SlotState disabled(BooleanSupplier disabled) {
        this.disabled = disabled == null ? () -> false : disabled;
        return this;
    }

    public SlotState emptyIcon(Supplier<IDrawable> icon) {
        this.emptyIcon = icon == null ? () -> null : icon;
        return this;
    }

    public SlotState count(IntSupplier count) {
        this.count = count == null ? () -> -1 : count;
        return this;
    }

    public SlotState cornerTag(Supplier<String> cornerTag) {
        this.cornerTag = cornerTag == null ? () -> null : cornerTag;
        return this;
    }

    public SlotMode resolveMode() {
        if (modeSupplier != null) {
            SlotMode m = modeSupplier.get();
            if (m != null) return m;
        }
        if (disabled.getAsBoolean()) return SlotMode.DISABLED;
        if (colLocked.getAsBoolean()) return SlotMode.COL_LOCKED;
        if (rowLocked.getAsBoolean()) return SlotMode.ROW_LOCKED;
        boolean empty = slot.getSlot() == null || slot.getSlot()
            .getStack() == null;
        if (empty) return SlotMode.OPEN_EMPTY;
        if (count.getAsInt() > 0) return SlotMode.INVESTED;
        return SlotMode.OCCUPIED;
    }

    @Override
    public boolean canClickThrough() {
        return true;
    }

    @Override
    public boolean canHoverThrough() {
        return true;
    }

    @Override
    public void drawOverlay(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int x = slot.getArea().rx - getArea().rx;
        int y = slot.getArea().ry - getArea().ry;
        int w = slot.getArea().width;
        int h = slot.getArea().height;
        if (w <= 0 || h <= 0) return;

        V7ModuleSkinAssets.SkinSet assets = V7ModuleSkinAssets.of(skin);
        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        SlotMode mode = resolveMode();

        if (mode == SlotMode.OPEN_EMPTY) {
            (V8ControlSurfaces.isMounted(skin) && slot.isHovering()
                ? V8ControlSurfaces.texture(skin, V8ControlSurfaces.Surface.SLOT_HOVER)
                : assets.slotOpen).draw(context, x, y, w, h, widgetTheme.getTheme());
            IDrawable ghost = emptyIcon.get();
            if (ghost != null) {
                ghost.draw(context, x + 1, y + 1, Math.max(1, w - 2), Math.max(1, h - 2), widgetTheme.getTheme());
            }
        } else if (mode == SlotMode.ROW_LOCKED) {
            assets.slotRowLock.draw(context, x, y, w, h, widgetTheme.getTheme());
            if (customLockOverlay != null) {
                customLockOverlay
                    .draw(context, x + 3, y + 3, Math.max(8, w - 6), Math.max(8, h - 6), widgetTheme.getTheme());
            }
        } else if (mode == SlotMode.COL_LOCKED) {
            assets.slotColLock.draw(context, x, y, w, h, widgetTheme.getTheme());
        } else if (mode == SlotMode.DISABLED) {
            assets.slotDisabled.draw(context, x, y, w, h, widgetTheme.getTheme());
        } else if (mode == SlotMode.INVESTED) {
            if (V8ControlSurfaces.isMounted(skin)) {
                V8ControlSurfaces.texture(skin, V8ControlSurfaces.Surface.SLOT_SELECTED_MARK)
                    .draw(context, x, y, w, h, widgetTheme.getTheme());
            } else {
                GuiDraw.drawBorderInsideXYWH(x, y, w, h, tk.accentBright);
            }
        }

        // High-contrast corner count badge (e.g. 1–15 invested slots in GTIT Reincarnation)
        int badgeValue = count.getAsInt();
        String badgeText = cornerTag.get();
        if (badgeText == null && badgeValue >= 0) {
            badgeText = Integer.toString(badgeValue);
        }
        if (badgeText != null && !badgeText.isEmpty()) {
            int tw = TextRenderer.getFontRenderer()
                .getStringWidth(badgeText);
            int bw = Math.min(w - 1, Math.max(9, tw + 4));
            int bh = 9;
            int bx = x + w - bw;
            int by = y + h - bh;
            if (V8ControlSurfaces.isMounted(skin)) {
                V7ModuleSkinAssets.drawBadgePill(
                    context,
                    skin,
                    bx,
                    by,
                    bw,
                    bh,
                    mode == SlotMode.INVESTED ? tk.accentBright : tk.bevelLight,
                    widgetTheme.getTheme());
            } else {
                GuiDraw.drawRect(bx, by, bw, bh, tk.badgeBg);
                GuiDraw.drawBorderInsideXYWH(bx, by, bw, bh, mode == SlotMode.INVESTED ? tk.accentBright : tk.outline);
            }
            UiBehaviors.drawFittedSingleLine(badgeText, bx + 1, by, bw - 2, bh, tk.badgeText, false, Alignment.Center);
        }
    }
}
