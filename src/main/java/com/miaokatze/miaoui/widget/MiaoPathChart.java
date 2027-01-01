// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaoui.widget;

import java.util.Objects;
import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipChart;
import com.miaokatze.miaokatzecore.client.render.ChartLineRenderer;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V7ModuleSkinAssets;

/**
 * Ordered XY paths using the same immutable data and renderer as native tooltips.
 * Prepare a new {@link TooltipChart#paths} snapshot only when the inputs change. Return null while no data is
 * available.
 */
public final class MiaoPathChart extends Widget<MiaoPathChart> {

    private final UiSkin.Context skin;
    private final Supplier<TooltipChart> source;
    private TooltipChart displayed;
    private String maxX, maxY;

    public MiaoPathChart(UiSkin.Context skin, Supplier<TooltipChart> source) {
        this.skin = Objects.requireNonNull(skin);
        this.source = Objects.requireNonNull(source);
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> theme) {
        int w = getArea().width, h = getArea().height;
        if (w < 52 || h < 34) return;
        V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.forSkin(skin.skin());
        GuiDraw.drawRect(0, 0, w, h, colors.chartBg);
        GuiDraw.drawBorderInsideXYWH(0, 0, w, h, colors.outline);
        TooltipChart chart = source.get();
        if (chart == null || chart.kind != TooltipChart.Kind.LINES) return;
        if (displayed != chart) {
            displayed = chart;
            maxX = TooltipChart.number(chart.xMax);
            maxY = TooltipChart.number(chart.yMax);
        }

        int count = chart.legends.size();
        boolean side = count * 12 + 4 <= h && w >= 108 && w > h * 2;
        boolean below = !side && h >= 55 && w >= count * 42;
        int left = 20, top = 6, bottom = h - (below ? 23 : 12);
        int right = w - (side ? Math.min(65, Math.max(51, w / 3)) : 8);
        if (chart.hasIndependentAxes()) {
            int inset = Math.max(0, (right - left - (bottom - top) * 9 / 5) / 2);
            left += inset;
            right -= inset;
        }
        for (int i = 1; i <= 4; i++) {
            int x = left + (right - left) * i / 4;
            int y = bottom - (bottom - top) * i / 4;
            GuiDraw.drawRect(x, top, 1, bottom - top, colors.gridLine);
            GuiDraw.drawRect(left, y, right - left, 1, colors.gridLine);
        }
        GuiDraw.drawRect(left, top, 1, bottom - top + 1, colors.axisLine);
        GuiDraw.drawRect(left, bottom, right - left + 1, 1, colors.axisLine);
        caption(maxY, left - 19, top - 4, 17, colors.textMuted, Alignment.CenterRight);
        caption("0", left - 12, bottom, 10, colors.textMuted, Alignment.CenterRight);
        caption(maxX, right - 19, bottom + 1, 24, colors.textMuted, Alignment.CenterRight);
        if (right - left >= 72)
            caption(chart.xAxis, left, bottom + 1, right - left - 23, colors.textMuted, Alignment.Center);
        ChartLineRenderer.draw(chart, left, right, top, bottom);

        if (side || below) for (int row = 0; row < count; row++) {
            int x = side ? right + 5 : 3 + row * w / count;
            int y = side ? (h - count * 12) / 2 + row * 12 : h - 11;
            int width = side ? w - x - 2 : w / count - 4;
            int rgb = ChartLineRenderer.color(chart, row);
            GuiDraw.drawRect(x, y + 4, 5, 2, rgb);
            caption(chart.legends.get(row), x + 7, y, width - 7, colors.textPrimary, Alignment.CenterLeft);
        }
    }

    private static void caption(String text, int x, int y, int w, int rgb, Alignment alignment) {
        UiBehaviors.drawFittedSingleLine(text, x, y, w, 9, rgb, false, alignment);
    }
}
