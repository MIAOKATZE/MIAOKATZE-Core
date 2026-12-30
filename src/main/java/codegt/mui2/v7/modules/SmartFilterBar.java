// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code SmartFilterBar} ("紧凑像素筛选芯片带").
 *
 * <p>
 * Direct cure for "dropdown soup" screens (e.g. GTSWN Device Terminal stacking 9 identical gray
 * dropdowns in 2 rows). Consolidates quick status/category filters into one crisp, clickable,
 * color-dotted pixel chip strip with a right-aligned live match counter badge.
 */
public final class SmartFilterBar extends Widget<SmartFilterBar> implements Interactable {

    public static final class Chip {

        public final String id;
        public final Supplier<String> label;
        public final BooleanSupplier active;
        public final int dotColor;
        public final Runnable onToggle;

        public Chip(String id, Supplier<String> label, BooleanSupplier active, int dotColor, Runnable onToggle) {
            this.id = id;
            this.label = label == null ? () -> "" : label;
            this.active = active == null ? () -> false : active;
            this.dotColor = dotColor;
            this.onToggle = onToggle;
        }
    }

    private final UiSkin.Context skin;
    private final List<Chip> chips = new ArrayList<Chip>();
    private Supplier<String> counterBadgeSupplier = () -> "";
    private int[] chipX = new int[0];
    private int[] chipW = new int[0];

    public SmartFilterBar(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(260, 22);
    }

    public SmartFilterBar addChip(String id, Supplier<String> label, BooleanSupplier active, int dotColor,
        Runnable onToggle) {
        chips.add(new Chip(id, label, active, dotColor, onToggle));
        return this;
    }

    public SmartFilterBar counterBadge(Supplier<String> supplier) {
        this.counterBadgeSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    @Override
    public Result onMousePressed(int mouseButton) {
        if (mouseButton != 0 || chipX.length != chips.size()) return Result.IGNORE;
        int mx = getContext().getMouseX();
        int my = getContext().getMouseY();
        if (my < 2 || my > getArea().height - 2) return Result.IGNORE;
        for (int i = 0; i < chips.size(); i++) {
            if (mx >= chipX[i] && mx <= chipX[i] + chipW[i]) {
                Chip c = chips.get(i);
                if (c.onToggle != null) c.onToggle.run();
                return Result.SUCCESS;
            }
        }
        return Result.IGNORE;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 60 || h < 18) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        boolean v8 = V8ControlSurfaces.isMounted(skin);
        if (v8) {
            DomainIconButton.drawV8Plate(0, 0, w, h, tk.outline, tk.insetBg, tk.bevelLight, tk.bevelDark);
        } else {
            V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, tk.bevelDark, tk.insetBg);
        }

        String counter = counterBadgeSupplier.get();
        boolean hasCounter = counter != null && !counter.isEmpty();
        int badgeW = hasCounter ? Math.min(64, Math.max(38, counter.length() * 6 + 10)) : 0;
        int availW = w - 8 - (hasCounter ? badgeW + 6 : 0);

        int n = chips.size();
        if (chipX.length != n) {
            chipX = new int[n];
            chipW = new int[n];
        }
        int gap = 3;
        int cw = n == 0 ? 0 : Math.max(28, (availW - gap * (n - 1)) / n);
        int ch = Math.max(12, h - 6);
        int cy = (h - ch) / 2;

        for (int i = 0; i < n; i++) {
            Chip chip = chips.get(i);
            int x = 4 + i * (cw + gap);
            int curW = Math.min(cw, Math.max(16, 4 + availW - x));
            chipX[i] = x;
            chipW[i] = curW;

            boolean on = chip.active.getAsBoolean();
            boolean hov = isHovering() && context.getMouseX() >= x
                && context.getMouseX() <= x + curW
                && context.getMouseY() >= cy
                && context.getMouseY() <= cy + ch;
            int fill = on ? (tk.light ? tk.accent : PixelDigitRenderer.darken(tk.accent, 0.45f))
                : (hov ? PixelDigitRenderer.brighten(tk.surfaceBg, tk.light ? 0.25f : 0.14f) : tk.surfaceBg);
            int hiRim = (on || hov) ? tk.accentBright : PixelDigitRenderer.brighten(tk.bevelDark, 0.35f);
            int loSkirt = on ? PixelDigitRenderer.darken(tk.accent, 0.30f)
                : PixelDigitRenderer.darken(tk.surfaceBg, 0.60f);
            int fg = on ? (tk.light ? 0xFFFFF8E8 : 0xFFFFFFFF) : tk.textMuted;

            if (v8) {
                DomainIconButton
                    .drawV8Plate(x, cy, curW, ch, tk.outline, fill, on ? loSkirt : hiRim, on ? hiRim : loSkirt);
            } else {
                PixelDigitRenderer.drawPixelKeycap(x, cy, curW, ch, fill, hiRim, loSkirt, tk.outline, on, true);
            }
            int textX = x + 4;
            int textW = Math.max(10, curW - 8);
            if (chip.dotColor != 0 && curW >= 34) {
                int dx = x + 5;
                int dy = cy + (ch - 4) / 2;
                GuiDraw.drawRect(dx - 1, dy - 1, 6, 6, 0xAA06080C);
                GuiDraw.drawRect(dx, dy, 4, 4, on ? chip.dotColor : PixelDigitRenderer.withAlpha(chip.dotColor, 0x66));
                if (on) {
                    GuiDraw.drawRect(dx, dy, 1, 1, 0xFFFFFFFF);
                    V8HardwareShaders.drawLampBloom(dx - 3, dy - 3, 10, 10, chip.dotColor, 0.68f, 1.0f);
                }
                textX = x + 12;
                textW = Math.max(8, curW - 15);
            }
            UiBehaviors.drawFittedSingleLine(
                chip.label.get(),
                textX,
                cy + Math.max(0, (ch - (on ? 9 : 11)) / 2),
                textW,
                9,
                fg,
                !tk.light || on,
                Alignment.Center);
        }

        if (hasCounter) {
            int bx = w - badgeW - 4;
            if (v8) {
                DomainIconButton.drawV8Plate(bx, cy, badgeW, ch, tk.outline, tk.badgeBg, tk.accentBright, tk.outline);
            } else {
                GuiDraw.drawRect(bx, cy, badgeW, ch, tk.badgeBg);
                GuiDraw.drawBorderInsideXYWH(bx, cy, badgeW, ch, tk.outline);
                GuiDraw.drawRect(bx + 1, cy + 1, Math.max(1, badgeW - 2), 1, tk.accentBright);
            }
            UiBehaviors.drawFittedSingleLine(
                counter,
                bx + 2,
                cy + Math.max(1, (ch - 9) / 2),
                badgeW - 4,
                9,
                tk.badgeText,
                false,
                Alignment.Center);
        }
    }
}
