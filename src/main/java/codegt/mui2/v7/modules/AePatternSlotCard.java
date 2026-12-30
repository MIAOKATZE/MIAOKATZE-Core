// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.Supplier;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.layout.ILayoutWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V8ControlSurfaces.Surface;

/**
 * Checklist Module 10: {@code AePatternSlotCard}.
 *
 * <p>
 * Combines a skinned native AE2 pattern {@link ItemSlot} (with {@code slot_ae_pattern.png} corner
 * circuit bezel & {@code AE} tag) and an output summary strip showing:
 * 1. Real output {@link ItemStack} or {@link FluidStack} icon + localized name + batch count.
 * 2. Pattern status ({@link PatternState#EMPTY}, {@link PatternState#ENCODED}, {@link PatternState#ACTIVE},
 * {@link PatternState#REJECTED}) including an explicit rejection banner for matrix end-slot / non-pattern
 * rejection verification.
 */
public final class AePatternSlotCard extends ParentWidget<AePatternSlotCard> implements ILayoutWidget {

    public enum PatternState {
        EMPTY,
        ENCODED,
        ACTIVE,
        REJECTED
    }

    private final UiSkin.Context skin;
    private final ItemSlot patternSlot;
    private Supplier<PatternState> stateSupplier = () -> PatternState.EMPTY;
    private Supplier<ItemStack> outputItemSupplier;
    private Supplier<FluidStack> outputFluidSupplier;
    private Supplier<String> outputTitleSupplier = () -> "";
    private Supplier<String> outputSummarySupplier = () -> "";
    private Supplier<String> rejectReasonSupplier = () -> "";
    private String slotIndexLabel = "";
    private boolean compactSlot;

    public AePatternSlotCard(UiSkin.Context skin, String name, ItemSlot patternSlot) {
        this.skin = skin;
        this.patternSlot = patternSlot;
        name(name);
        size(176, 28);
        if (patternSlot != null) {
            SlotState.skin(skin, patternSlot);
            patternSlot.overlay((ctx, x, y, w, h, theme) -> {
                V7ModuleSkinAssets.SkinSet assets = V7ModuleSkinAssets.of(skin);
                V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
                PatternState st = stateSupplier.get();
                assets.slotAePattern.draw(ctx, x, y, w, h, theme);
                if (st == PatternState.REJECTED) {
                    GuiDraw.drawBorderInsideXYWH(x, y, w, h, tk.rowLock);
                } else if (st == PatternState.ACTIVE) {
                    GuiDraw.drawBorderInsideXYWH(x, y, w, h, tk.accentBright);
                }
                // Crisp mini "AE" corner tag at top-left
                GuiDraw.drawRect(x + 1, y + 1, 10, 6, tk.badgeBg);
                UiBehaviors.drawFittedSingleLine("AE", x + 1, y, 10, 7, tk.badgeText, false, Alignment.Center);
            });
            child(patternSlot);
        }
        tooltip(t -> {
            PatternState st = stateSupplier.get();
            t.addLine(
                IKey.str(
                    "AE Pattern" + (slotIndexLabel.isEmpty() ? "" : " #" + slotIndexLabel) + " [" + st.name() + "]"));
            String outTitle = outputTitleSupplier.get();
            if (outTitle != null && !outTitle.isEmpty()) t.addLine(IKey.str(outTitle));
            String rej = rejectReasonSupplier.get();
            if (st == PatternState.REJECTED && rej != null && !rej.isEmpty()) {
                t.addLine(IKey.str("Rejected: " + rej));
            }
        });
    }

    public AePatternSlotCard slotIndexLabel(String label) {
        this.slotIndexLabel = label == null ? "" : label;
        return this;
    }

    /** Fits a skin-dressed pattern slot into one native matrix cell. */
    public AePatternSlotCard compactSlot() {
        compactSlot = true;
        return size(18, 18);
    }

    public AePatternSlotCard state(Supplier<PatternState> stateSupplier) {
        this.stateSupplier = stateSupplier == null ? () -> PatternState.EMPTY : stateSupplier;
        return this;
    }

    public AePatternSlotCard outputItem(Supplier<ItemStack> supplier) {
        this.outputItemSupplier = supplier;
        return this;
    }

    public AePatternSlotCard outputFluid(Supplier<FluidStack> supplier) {
        this.outputFluidSupplier = supplier;
        return this;
    }

    public AePatternSlotCard outputTitle(Supplier<String> supplier) {
        this.outputTitleSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public AePatternSlotCard outputSummary(Supplier<String> supplier) {
        this.outputSummarySupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public AePatternSlotCard rejectReason(Supplier<String> supplier) {
        this.rejectReasonSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    @Override
    public boolean layoutWidgets() {
        if (!UiBehaviors.isSized(this)) return false;
        placeSlot();
        return true;
    }

    @Override
    public boolean postLayoutWidgets() {
        if (UiBehaviors.isSized(this)) placeSlot();
        return true;
    }

    private void placeSlot() {
        if (patternSlot != null) {
            if (compactSlot) UiBehaviors.place(patternSlot, 0, 0, 18, 18);
            else UiBehaviors.place(patternSlot, 4, Math.max(2, (getArea().height - 18) / 2), 18, 18);
        }
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 60 || h < 22) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        PatternState st = stateSupplier.get();
        int border = st == PatternState.REJECTED ? tk.rowLock
            : st == PatternState.ACTIVE ? tk.accentBright : st == PatternState.ENCODED ? tk.aeTint : tk.bevelDark;

        boolean v8 = V8ControlSurfaces.isMounted(skin);
        if (v8) {
            V8ControlSurfaces.texture(skin, Surface.CARD)
                .draw(context, 0, 0, w, h, widgetTheme.getTheme());
            if (st != PatternState.EMPTY) GuiDraw.drawRect(2, 4, 2, h - 8, border);
        } else {
            V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, border, tk.surfaceBg);
        }

        // Arrow glyph between pattern slot and output summary
        if (patternSlot != null) {
            int arrowX = 25;
            int midY = h / 2;
            int arrowColor = st == PatternState.REJECTED ? tk.rowLock : tk.aeTint;
            GuiDraw.drawRect(arrowX, midY - 1, 5, 2, arrowColor);
            GuiDraw.drawRect(arrowX + 4, midY - 2, 2, 4, arrowColor);
        }

        // Output real ItemStack / FluidStack preview box (16x16)
        ItemStack outItem = outputItemSupplier == null ? null : outputItemSupplier.get();
        FluidStack outFluid = outputFluidSupplier == null ? null : outputFluidSupplier.get();
        boolean hasWell = patternSlot != null || outItem != null || outFluid != null;
        int outX = patternSlot == null ? 6 : 34;
        int outY = Math.max(2, (h - 16) / 2);
        if (hasWell) {
            if (v8) {
                V8ControlSurfaces.texture(skin, Surface.SLOT_READ_ONLY)
                    .draw(context, outX - 1, outY - 1, 18, 18, widgetTheme.getTheme());
            } else {
                GuiDraw.drawRect(outX - 1, outY - 1, 18, 18, tk.insetBg);
                GuiDraw.drawBorderInsideXYWH(outX - 1, outY - 1, 18, 18, border);
            }
        }

        if (outItem != null) {
            new ItemDrawable(outItem).draw(context, outX, outY, 16, 16, widgetTheme.getTheme());
        } else if (outFluid != null && outFluid.getFluid() != null) {
            EquipmentMaterialRow.drawNativeFluidIcon(outFluid, outX, outY, 16);
        }

        // Output summary & rejection banner text
        int tx = hasWell ? outX + 20 : 6;
        int tw = Math.max(16, w - tx - 4);
        String topLine = (slotIndexLabel.isEmpty() ? "" : "#" + slotIndexLabel + " ") + outputTitleSupplier.get();
        String bottomLine = st == PatternState.REJECTED ? rejectReasonSupplier.get() : outputSummarySupplier.get();

        UiBehaviors.drawFittedSingleLine(
            topLine,
            tx,
            3,
            tw,
            10,
            st == PatternState.EMPTY ? tk.textMuted : tk.textPrimary,
            !tk.light,
            Alignment.CenterLeft);
        int subCol = st == PatternState.REJECTED ? tk.statusError
            : (st == PatternState.ACTIVE ? tk.statusOnline : tk.textMuted);
        UiBehaviors.drawFittedSingleLine(
            bottomLine,
            tx,
            Math.max(13, h - 12),
            tw,
            10,
            subCol,
            !tk.light,
            Alignment.CenterLeft);
    }
}
