// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Shared Module: {@code PixelMetricGaugeCard} ("四联像素微仪表卡片").
 *
 * <p>
 * Framed 5-skin industrial/pixel telemetry micro-instrument that cleanly separates:
 * 1. Metric title (color-coded) + crisp current reading on the top row.
 * 2. Chunky 10-segment pixel LED bar in the middle (ZERO text ever collides on top of bar segments).
 * 3. Next-second prediction + per-second delta ({@code +0.156%/s}, {@code -0.286%/s}) on the bottom row.
 */
public final class PixelMetricGaugeCard extends Widget<PixelMetricGaugeCard> {

    private final UiSkin.Context skin;
    private Supplier<String> titleSupplier = () -> "";
    private Supplier<String> currentTextSupplier = () -> "0%";
    private Supplier<String> nextTextSupplier = () -> "";
    private Supplier<String> deltaTextSupplier = () -> "";
    private DoubleSupplier ratioSupplier = () -> 0.0;
    private DoubleSupplier nextRatioSupplier = () -> -1.0;
    private IntSupplier barColorSupplier;
    private IntSupplier deltaColorSupplier;
    private Supplier<String> tooltipSupplier = () -> "";

    public PixelMetricGaugeCard(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(140, 44);
        tooltipBuilder(t -> {
            String tip = tooltipSupplier.get();
            if (tip != null && !tip.isEmpty()) t.addLine(IKey.str(tip));
        }).tooltipAutoUpdate(true);
    }

    public PixelMetricGaugeCard title(Supplier<String> supplier) {
        this.titleSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public PixelMetricGaugeCard currentText(Supplier<String> supplier) {
        this.currentTextSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public PixelMetricGaugeCard nextText(Supplier<String> supplier) {
        this.nextTextSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public PixelMetricGaugeCard deltaText(Supplier<String> supplier) {
        this.deltaTextSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public PixelMetricGaugeCard ratio(DoubleSupplier supplier) {
        this.ratioSupplier = supplier == null ? () -> 0.0 : supplier;
        return this;
    }

    public PixelMetricGaugeCard nextRatio(DoubleSupplier supplier) {
        this.nextRatioSupplier = supplier == null ? () -> -1.0 : supplier;
        return this;
    }

    public PixelMetricGaugeCard barColor(IntSupplier supplier) {
        this.barColorSupplier = supplier;
        return this;
    }

    public PixelMetricGaugeCard deltaColor(IntSupplier supplier) {
        this.deltaColorSupplier = supplier;
        return this;
    }

    public PixelMetricGaugeCard hoverSummary(Supplier<String> supplier) {
        this.tooltipSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 50 || h < 24) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        int accent = barColorSupplier != null ? barColorSupplier.getAsInt() : tk.accentBright;
        int titleCol = barColorSupplier == null ? tk.accent : HeroReadoutCard.captionInk(tk, accent);
        int deltaCol = deltaColorSupplier == null ? tk.textMuted
            : HeroReadoutCard.captionInk(tk, deltaColorSupplier.getAsInt());

        V7ModuleSkinAssets.drawChunkyFrame(0, 0, w, h, tk.outline, tk.bevelDark, tk.surfaceBg);
        // Subtle 2px top accent indicator line
        GuiDraw.drawRect(2, 2, Math.max(4, w - 4), 2, accent);

        String title = safe(titleSupplier.get());
        String cur = safe(currentTextSupplier.get());
        String next = safe(nextTextSupplier.get());
        String delta = safe(deltaTextSupplier.get());

        boolean threeRows = h >= 36;
        int pad = 4;
        int innerW = Math.max(16, w - pad * 2);

        if (threeRows) {
            // Row 1: Title (left) + Current Value (right)
            int titleW = Math.max(24, innerW * 55 / 100);
            UiBehaviors.drawFittedSingleLine(title, pad, 5, titleW, 10, titleCol, !tk.light, Alignment.CenterLeft);
            UiBehaviors.drawFittedSingleLine(
                cur,
                pad + titleW,
                5,
                Math.max(20, innerW - titleW),
                10,
                tk.textPrimary,
                !tk.light,
                Alignment.CenterRight);

            // Row 2: Chunky 10-segment pixel LED bar (ZERO text collision!)
            int barY = 17;
            int barH = Math.max(6, Math.min(8, h - 30));
            drawSegmentedBar(
                pad,
                barY,
                innerW,
                barH,
                ratioSupplier.getAsDouble(),
                nextRatioSupplier.getAsDouble(),
                accent,
                tk);

            // Row 3: Next-second (left) + per-second delta (right)
            int footY = h - 12;
            int leftW = delta.isEmpty() ? innerW : Math.max(30, innerW * 54 / 100);
            UiBehaviors
                .drawFittedSingleLine(next, pad, footY, leftW, 10, tk.textMuted, !tk.light, Alignment.CenterLeft);
            if (!delta.isEmpty()) {
                UiBehaviors.drawFittedSingleLine(
                    delta,
                    pad + leftW,
                    footY,
                    Math.max(16, innerW - leftW),
                    10,
                    deltaCol,
                    !tk.light,
                    Alignment.CenterRight);
            }
        } else {
            // Compact narrow card (height 26..35): Row 1 = Title + Current, Row 2 = Bar, Row 3 merged or compact next
            int titleW = Math.max(20, innerW / 2);
            UiBehaviors.drawFittedSingleLine(title, pad, 4, titleW, 9, titleCol, !tk.light, Alignment.CenterLeft);
            UiBehaviors.drawFittedSingleLine(
                cur,
                pad + titleW,
                4,
                Math.max(18, innerW - titleW),
                9,
                tk.textPrimary,
                !tk.light,
                Alignment.CenterRight);
            drawSegmentedBar(
                pad,
                14,
                innerW,
                5,
                ratioSupplier.getAsDouble(),
                nextRatioSupplier.getAsDouble(),
                accent,
                tk);
            String compactFoot = delta.isEmpty() ? next : (next.isEmpty() ? delta : next + " " + delta);
            UiBehaviors
                .drawFittedSingleLine(compactFoot, pad, h - 10, innerW, 9, deltaCol, !tk.light, Alignment.CenterLeft);
        }
    }

    private static void drawSegmentedBar(int x, int y, int w, int h, double ratio, double nextRatio, int fillCol,
        V7ModuleSkinAssets.Tokens tk) {
        double clamped = Math.max(0.0, Math.min(1.0, ratio));
        GuiDraw.drawRect(x, y, w, h, tk.chartBg);
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, tk.outline);
        int innerW = Math.max(4, w - 4);
        int innerH = Math.max(2, h - 2);
        int segs = innerW >= 60 ? 10 : 8;
        int gap = 1;
        int segW = Math.max(2, (innerW - gap * (segs - 1)) / segs);
        int lit = (int) Math.floor(clamped * segs + 0.0001);
        double partial = clamped * segs - lit;

        for (int i = 0; i < segs; i++) {
            int sx = x + 2 + i * (segW + gap);
            if (sx + segW > x + w - 2) break;
            if (i < lit) {
                GuiDraw.drawRect(sx, y + 1, segW, innerH, fillCol);
                GuiDraw.drawRect(sx, y + 1, segW, 1, 0x55FFFFFF);
            } else if (i == lit && partial > 0.12) {
                int pw = Math.max(1, (int) Math.round(segW * partial));
                GuiDraw.drawRect(sx, y + 1, segW, innerH, tk.insetBg);
                GuiDraw.drawRect(sx, y + 1, pw, innerH, fillCol);
            } else {
                GuiDraw.drawRect(sx, y + 1, segW, innerH, tk.insetBg);
            }
        }

        // Next-second prediction marker tick
        if (nextRatio >= 0.0) {
            double nextClamped = Math.max(0.0, Math.min(1.0, nextRatio));
            int tx = x + 2 + (int) Math.round(nextClamped * (innerW - 2));
            GuiDraw.drawRect(tx, y, 2, h, 0xEEFFFFFF);
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
