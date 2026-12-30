// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.text.TextRenderer;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.slot.FluidSlot;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;
import com.miaokatze.miaoui.widget.MiaoSlots;

/**
 * Checklist Module 3: {@code LongFluidReadout} (Revised & Expanded).
 *
 * <p>
 * Pairs a native {@link FluidSlot} with a {@code long}-precision readout and sight-glass skin:
 * 1. Displays {@link FlowDirection} pixel arrow ({@code IN}, {@code OUT}, {@code IO}, or {@code NONE}).
 * 2. Displays {@code locked} and {@code disabled} visual states with crisp pixel glyphs.
 * 3. Renders grouped full {@code long} numbers in wide slots and compact SI shorthand ({@code 16.0G / 20.0G})
 * in narrow viewports, while attaching the exact full {@code long} readout to both slot and label tooltips.
 */
public final class LongFluidReadout extends Widget<LongFluidReadout> {

    public enum FlowDirection {
        NONE,
        INPUT,
        OUTPUT,
        BIDIRECTIONAL
    }

    private final UiSkin.Context skin;
    private final FluidSlot slot;
    private final LongSupplier amount;
    private final LongSupplier capacity;
    private final Supplier<String> unit;
    private final Supplier<String> emptyText;
    private FlowDirection direction = FlowDirection.NONE;
    private BooleanSupplier locked = () -> false;
    private BooleanSupplier disabled = () -> false;
    private boolean showDirectionBadge = true;
    private long lastObservedAmount = Long.MIN_VALUE;
    private long amountChangedAtMs;

    private LongFluidReadout(UiSkin.Context skin, FluidSlot slot, LongSupplier amount, LongSupplier capacity,
        Supplier<String> unit, Supplier<String> emptyText) {
        this.skin = skin;
        this.slot = slot;
        this.amount = amount;
        this.capacity = capacity;
        this.unit = unit == null ? () -> "mB" : unit;
        this.emptyText = emptyText == null ? () -> "0" : emptyText;
        tooltip(t -> {
            t.addLine(IKey.dynamic(this::fullText));
            if (locked.getAsBoolean()) {
                t.addLine(IKey.str("LOCKED / 已锁定"));
            }
        });
    }

    public static FluidSlot skin(UiSkin.Context skin, FluidSlot slot) {
        return skin(skin, slot, FlowDirection.NONE, () -> false);
    }

    /** Skins a native FluidSlot with V7 sight-glass flanges, measurement ticks, flow chevron, and lock bar. */
    public static FluidSlot skin(final UiSkin.Context skin, FluidSlot slot, final FlowDirection direction,
        final BooleanSupplier locked) {
        MiaoSlots.skinFluidSlot(skin, slot);
        final BooleanSupplier lockCheck = locked == null ? () -> false : locked;
        slot.overlay((context, x, y, w, h, theme) -> {
            V7ModuleSkinAssets.SkinSet assets = V7ModuleSkinAssets.of(skin);
            V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
            assets.tankFrame.draw(context, x, y, w, h, theme);
            if (direction != null && direction != FlowDirection.NONE) {
                drawDirectionChevron(x + w - 7, y + 2, direction, tk);
            }
            if (lockCheck.getAsBoolean()) {
                GuiDraw.drawRect(x + 2, y + h - 7, Math.max(4, w - 4), 5, tk.badgeBg);
                GuiDraw.drawBorderInsideXYWH(x + 2, y + h - 7, Math.max(4, w - 4), 5, tk.rowLock);
                GuiDraw.drawRect(x + w / 2 - 2, y + h - 6, 4, 3, tk.rowLock);
            }
        });
        return slot;
    }

    public static LongFluidReadout of(UiSkin.Context skin, FluidSlot slot, LongSupplier amount, LongSupplier capacity,
        Supplier<String> unit, Supplier<String> emptyText) {
        return new LongFluidReadout(skin, slot, amount, capacity, unit, emptyText);
    }

    public LongFluidReadout direction(FlowDirection direction) {
        this.direction = direction == null ? FlowDirection.NONE : direction;
        return this;
    }

    public LongFluidReadout locked(BooleanSupplier locked) {
        this.locked = locked == null ? () -> false : locked;
        return this;
    }

    public LongFluidReadout disabled(BooleanSupplier disabled) {
        this.disabled = disabled == null ? () -> false : disabled;
        return this;
    }

    public LongFluidReadout showDirectionBadge(boolean show) {
        this.showDirectionBadge = show;
        return this;
    }

    public LongFluidReadout tooltipOnSlot() {
        if (slot != null) {
            slot.tooltipBuilder(tooltip -> {
                tooltip.addLine(IKey.dynamic(this::fullText));
                if (direction != FlowDirection.NONE) {
                    tooltip.addLine(IKey.str("Flow: " + direction.name()));
                }
                if (locked.getAsBoolean()) {
                    tooltip.addLine(IKey.str("Locked / 已锁定"));
                }
            });
        }
        return this;
    }

    public String fullText() {
        long current = Math.max(0L, amount.getAsLong());
        long max = capacity == null ? 0L : Math.max(0L, capacity.getAsLong());
        if (current == 0L && max <= 0L) return emptyText.get();
        String suffix = normalizeUnit();
        if (max <= 0L) return formatGrouped(current) + suffix;
        return formatGrouped(current) + " / " + formatGrouped(max) + suffix;
    }

    public String compactText() {
        long current = Math.max(0L, amount.getAsLong());
        long max = capacity == null ? 0L : Math.max(0L, capacity.getAsLong());
        if (current == 0L && max <= 0L) return emptyText.get();
        String suffix = normalizeUnit();
        if (max <= 0L) return formatCompact(current) + suffix;
        return formatCompact(current) + "/" + formatCompact(max) + suffix;
    }

    private String normalizeUnit() {
        String u = unit.get();
        return (u == null || u.isEmpty()) ? "" : " " + u;
    }

    public static String formatGrouped(long value) {
        return NumberFormat.getIntegerInstance(Locale.ROOT)
            .format(value);
    }

    public static String formatCompact(long value) {
        if (value >= 1_000_000_000_000L) return String.format(Locale.ROOT, "%.1fT", value / 1_000_000_000_000.0);
        if (value >= 1_000_000_000L) return String.format(Locale.ROOT, "%.1fG", value / 1_000_000_000.0);
        if (value >= 1_000_000L) return String.format(Locale.ROOT, "%.1fM", value / 1_000_000.0);
        if (value >= 10_000L) return String.format(Locale.ROOT, "%.1fk", value / 1_000.0);
        return Long.toString(value);
    }

    private static void drawDirectionChevron(int x, int y, FlowDirection dir, V7ModuleSkinAssets.Tokens tk) {
        int col = dir == FlowDirection.INPUT ? tk.seriesSecondary
            : dir == FlowDirection.OUTPUT ? tk.accentBright : tk.seriesPrimary;
        GuiDraw.drawRect(x, y, 6, 6, tk.badgeBg);
        GuiDraw.drawBorderInsideXYWH(x, y, 6, 6, tk.outline);
        if (dir == FlowDirection.INPUT) {
            // Down-in arrow
            GuiDraw.drawRect(x + 2, y + 1, 2, 2, col);
            GuiDraw.drawRect(x + 1, y + 3, 4, 1, col);
            GuiDraw.drawRect(x + 2, y + 4, 2, 1, col);
        } else if (dir == FlowDirection.OUTPUT) {
            // Up-out arrow
            GuiDraw.drawRect(x + 2, y + 1, 2, 1, col);
            GuiDraw.drawRect(x + 1, y + 2, 4, 1, col);
            GuiDraw.drawRect(x + 2, y + 3, 2, 2, col);
        } else {
            // Bidirectional double dot/bar
            GuiDraw.drawRect(x + 1, y + 2, 4, 1, tk.seriesSecondary);
            GuiDraw.drawRect(x + 1, y + 4, 4, 1, tk.accentBright);
        }
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 12 || h < 8) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        boolean isLocked = locked.getAsBoolean();
        boolean isDisabled = disabled.getAsBoolean();
        long cur = Math.max(0L, amount.getAsLong());
        long max = capacity == null ? 0L : Math.max(0L, capacity.getAsLong());
        boolean isFull = max > 0L && cur >= max;

        long now = V8MotionClock.nowMs();
        if (lastObservedAmount == Long.MIN_VALUE) {
            lastObservedAmount = cur;
        } else if (cur != lastObservedAmount) {
            lastObservedAmount = cur;
            amountChangedAtMs = now;
        }
        float changeFlash = 0f;
        if (amountChangedAtMs > 0L) {
            float age = V8MotionClock.elapsedScaledMs(amountChangedAtMs);
            if (age >= 0f && age < 220f) changeFlash = 1f - V8MotionClock.easeOutCubic(age / 220f);
        }

        int borderCol = isLocked ? tk.rowLock : (isFull ? tk.accentBright : tk.bevelDark);
        if (changeFlash > 0.02f) {
            borderCol = PixelDigitRenderer.brighten(tk.seriesSecondary, changeFlash * 0.45f);
        }
        V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, borderCol, tk.insetBg);

        // Micro fill bar along bottom 2px inside readout with subtle flow shimmer when active
        if (max > 0L && w > 8) {
            double ratio = Math.max(0.0, Math.min(1.0, cur / (double) max));
            int fillW = (int) Math.round((w - 4) * ratio);
            int barCol = isDisabled ? tk.textDisabled : (isLocked ? tk.rowLock : tk.seriesSecondary);
            if (fillW > 0) {
                GuiDraw.drawRect(2, h - 4, fillW, 2, barCol);
                if (!isDisabled && !isLocked && direction != FlowDirection.NONE && fillW >= 8) {
                    int glintPos = (int) ((V8MotionClock.seconds() * 18f) % fillW);
                    if (direction == FlowDirection.INPUT) glintPos = (fillW - 1) - glintPos;
                    GuiDraw.drawRect(2 + glintPos, h - 4, Math.min(3, fillW - glintPos), 1, 0xCCFFFFFF);
                }
            }
        }

        int cursorX = 3;
        if (showDirectionBadge && direction != FlowDirection.NONE && w >= 48) {
            drawDirectionChevron(cursorX, Math.max(2, (h - 6) / 2), direction, tk);
            cursorX += 8;
        }
        int rightReserve = 3;
        if (isLocked && w >= 40) {
            int lx = w - 10;
            int ly = Math.max(2, (h - 7) / 2);
            GuiDraw.drawRect(lx, ly + 2, 7, 5, tk.rowLock);
            GuiDraw.drawBorderInsideXYWH(lx, ly + 2, 7, 5, tk.outline);
            GuiDraw.drawRect(lx + 1, ly, 5, 2, tk.accentBright);
            rightReserve += 9;
        }

        int availW = Math.max(8, w - cursorX - rightReserve);
        String full = fullText();
        String chosen = TextRenderer.getFontRenderer()
            .getStringWidth(full) <= availW ? full : compactText();
        int textColor = isDisabled ? tk.textDisabled : (cur == 0L ? tk.textMuted : tk.textPrimary);
        UiBehaviors.drawFittedSingleLine(
            chosen,
            cursorX,
            1,
            availW,
            Math.max(8, h - 4),
            textColor,
            !tk.light,
            Alignment.CenterLeft);
    }
}
