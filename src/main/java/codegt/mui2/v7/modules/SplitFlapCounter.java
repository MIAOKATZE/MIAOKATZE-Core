// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code SplitFlapCounter} ("机械翻牌大数字／工业里程计数牌").
 *
 * <p>
 * Airport / power-plant mechanical split-flap numeral counter: individual charcoal hinged cards
 * with upper specular highlight, lower subtle shade, crisp 1px horizontal mechanical hinge seam,
 * ivory pixel digits, and optional amber/red highlighted rightmost decimal/unit flap.
 */
public final class SplitFlapCounter extends Widget<SplitFlapCounter> {

    private final UiSkin.Context skin;
    private Supplier<String> titleSupplier = () -> "";
    private Supplier<String> valueSupplier = () -> "00428";
    private Supplier<String> unitSupplier = () -> "";
    private boolean highlightLastFlap = true;

    public SplitFlapCounter(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(144, 46);
    }

    public SplitFlapCounter title(Supplier<String> supplier) {
        this.titleSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public SplitFlapCounter value(Supplier<String> supplier) {
        this.valueSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public SplitFlapCounter unit(Supplier<String> supplier) {
        this.unitSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public SplitFlapCounter highlightLastFlap(boolean enable) {
        this.highlightLastFlap = enable;
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 54 || h < 28) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        PixelDigitRenderer.drawHardwareBezel(0, 0, w, h, skin, 0xFF0C0F14, tk.accentBright, false);

        String title = titleSupplier.get();
        String unit = unitSupplier.get();
        boolean hasHeader = (title != null && !title.isEmpty()) || (unit != null && !unit.isEmpty());
        int headerH = (hasHeader && h >= 38) ? 10 : 0;

        if (headerH > 0) {
            if (title != null && !title.isEmpty()) {
                UiBehaviors.drawFittedSingleLine(
                    title,
                    6,
                    4,
                    Math.max(24, w - 42),
                    9,
                    0xFFD8DEE8,
                    false,
                    Alignment.CenterLeft);
            }
            if (unit != null && !unit.isEmpty()) {
                UiBehaviors.drawFittedSingleLine(unit, w - 38, 4, 32, 9, tk.accentBright, false, Alignment.CenterRight);
            }
        }

        String text = valueSupplier.get();
        if (text == null || text.isEmpty()) text = "0";
        int n = text.length();
        int padX = 6;
        int availY = 5 + headerH;
        int availH = Math.max(18, h - availY - 5);
        int availW = w - padX * 2;
        int gap = availW >= n * 16 ? 3 : 2;
        int flapW = Math.max(10, Math.min(26, (availW - gap * (n - 1)) / n));
        // Enforce authentic airport/odometer split-flap aspect ratio (never stretch into tall thin slats!)
        int flapH = Math.min(availH, Math.max(22, Math.round(flapW * 1.48f)));
        int flapY = availY + Math.max(0, (availH - flapH) / 2);
        int totalW = n * flapW + gap * (n - 1);
        int startX = padX + Math.max(0, (availW - totalW) / 2);

        for (int i = 0; i < n; i++) {
            char ch = text.charAt(i);
            int fx = startX + i * (flapW + gap);
            boolean accentFlap = highlightLastFlap && i == n - 1 && n >= 2 && ch != '%';
            int topBg = accentFlap ? 0xFF5A2518 : 0xFF232830;
            int botBg = accentFlap ? 0xFF471C12 : 0xFF1A1E25;
            int topFg = accentFlap ? 0xFFFFE5B8 : 0xFFF5F1E6;
            int botFg = accentFlap ? 0xFFE6C28A : 0xFFD9D2C4;

            int halfH = flapH / 2;
            GuiDraw.drawRect(fx, flapY, flapW, halfH, topBg);
            GuiDraw.drawRect(fx, flapY + halfH, flapW, flapH - halfH, botBg);
            GuiDraw.drawBorderInsideXYWH(fx, flapY, flapW, flapH, 0xFF05070A);
            GuiDraw.drawRect(fx + 1, flapY + 1, Math.max(1, flapW - 2), 1, 0x22FFFFFF);

            PixelDigitRenderer.drawSplitFlapGlyph(ch, fx + 1, flapY + 1, flapW - 2, flapH - 2, topFg, botFg);

            // Iconic 1px horizontal mechanical hinge crease + left/right axle pins
            int seamY = flapY + halfH;
            GuiDraw.drawRect(fx, seamY, flapW, 1, 0xEE040507);
            GuiDraw.drawRect(fx + 1, seamY - 1, 1, 3, 0xFF5C6675);
            GuiDraw.drawRect(fx + flapW - 2, seamY - 1, 1, 3, 0xFF5C6675);
        }
    }
}
