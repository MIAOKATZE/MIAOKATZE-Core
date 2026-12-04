// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaoui.widget;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import net.minecraft.client.gui.FontRenderer;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.widget.IGuiAction;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.text.TextRenderer;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.MiaoI18n;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V5 Pure Mathematical Charts & Data Widgets inspired directly by MIAOKATZE-Core's NativeChartComponent:
 * 1. MiaoFunctionChart - Pure multi-series mathematical function plotter (y = f(x)) with explicit X/Y ticks,
 * interactive hover/click X-probe vertical dashed cursor, intersection dots & exact readouts.
 * 2. MiaoHeatMatrix - Color-coded 2D heat matrix (inspired by Core TooltipChart.Kind.HEAT) with hover highlight.
 * 3. MiaoMiniSparkline - Compact 12-bar live pixel histogram with peak-hold caps.
 * 4. MiaoDataTable - Multi-column sortable, wheel-scrollable zebra pixel data table with inline LEDs & bars.
 */
public final class MiaoCharts {

    private MiaoCharts() {}

    /**
     * Pure mathematical function plotter (NOT a moving oscilloscope!) modeled directly after
     * MIAOKATZE-Core's TooltipChart.Kind.LINES + NativeChartComponent.drawProbePlot, natively styled in MUI2.
     */
    public static final class MiaoFunctionChart extends Widget<MiaoFunctionChart> implements Interactable {

        public static final class Series {

            private final String label;
            private final String unit;
            private final int lightColor;
            private final int darkColor;
            private final DoubleUnaryOperator fn;

            public Series(String label, String unit, int lightColor, int darkColor, DoubleUnaryOperator fn) {
                this.label = label;
                this.unit = unit;
                this.lightColor = lightColor;
                this.darkColor = darkColor;
                this.fn = fn;
            }

            public String label() {
                return label;
            }

            public String unit() {
                return unit;
            }

            public int lightColor() {
                return lightColor;
            }

            public int darkColor() {
                return darkColor;
            }

            public DoubleUnaryOperator fn() {
                return fn;
            }
        }

        private final UiSkin.Context skinCtx;
        private final String xAxisName;
        private final String yAxisName;
        private final double xMin;
        private final double xMax;
        private final double yMin;
        private final double yMax;
        private final java.util.function.Supplier<List<Series>> seriesSupplier;
        private double probeX;
        private boolean lockedProbe;

        public MiaoFunctionChart(UiSkin.Context skinCtx, String xAxisName, String yAxisName, double xMin, double xMax,
            double yMin, double yMax, double defaultProbeX, java.util.function.Supplier<List<Series>> seriesSupplier) {
            this.skinCtx = skinCtx;
            this.xAxisName = xAxisName;
            this.yAxisName = yAxisName;
            this.xMin = xMin;
            this.xMax = Math.max(xMin + 0.001, xMax);
            this.yMin = yMin;
            this.yMax = Math.max(yMin + 0.001, yMax);
            this.probeX = Math.max(xMin, Math.min(xMax, defaultProbeX));
            this.seriesSupplier = seriesSupplier;
        }

        public double probeX() {
            return probeX;
        }

        public void setProbeX(double x) {
            this.probeX = Math.max(xMin, Math.min(xMax, x));
        }

        private void updateProbeFromMouse(int mouseX) {
            int left = 24;
            int right = Math.max(left + 20, getArea().width - 6);
            double frac = (mouseX - getArea().x - left) / (double) Math.max(1, right - left);
            frac = Math.max(0.0, Math.min(1.0, frac));
            probeX = Math.round((xMin + frac * (xMax - xMin)) * 2.0) / 2.0;
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton == 0) {
                updateProbeFromMouse(getContext().getMouseX());
                lockedProbe = true;
                return Result.SUCCESS;
            }
            if (mouseButton == 1) {
                lockedProbe = false;
                return Result.SUCCESS;
            }
            return Result.IGNORE;
        }

        @Override
        public void onMouseDrag(int mouseButton, long timeSinceClick) {
            if (mouseButton == 0) updateProbeFromMouse(getContext().getMouseX());
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            if (w < 60 || h < 42) return;

            if (isHovering() && !lockedProbe) {
                updateProbeFromMouse(context.getMouseX());
            }

            boolean isLight = skin.style() == UiSkin.SkinStyle.NEKO || skin.style() == UiSkin.SkinStyle.KRAFT;
            int bg;
            switch (skin.style()) {
                case NEKO:
                    bg = 0xFFFFF8DC;
                    break;
                case INDUSTRIAL:
                    bg = 0xFF14181F;
                    break;
                case KRAFT:
                    bg = 0xFFECDBB8;
                    break;
                case ENAMEL:
                    bg = 0xFF122018;
                    break;
                case SCIFI:
                    bg = 0xFF15222E;
                    break;
                default:
                    throw new AssertionError();
            }
            int gridCol = isLight ? 0x55986E34 : 0x456B8FA8;
            int axisCol = isLight ? 0xFF5A3412 : 0xFF9CBCD2;

            GuiDraw.drawRect(0, 0, w, h, bg);
            // Chunky 2px pixel outer frame
            GuiDraw.drawBorderInsideXYWH(0, 0, w, h, 0xFF14181E);
            GuiDraw.drawBorderInsideXYWH(1, 1, w - 2, h - 2, pal.scrollBorder());

            int left = 24;
            int right = Math.max(left + 20, w - 6);
            int top = 6;
            int bottom = Math.max(top + 20, h - 23);
            int plotW = right - left;
            int plotH = bottom - top;

            // Y ticks & pixel grid lines
            int ySteps = 2;
            for (int i = 0; i <= ySteps; i++) {
                double val = yMin + (yMax - yMin) * (i / (double) ySteps);
                int yy = bottom - (int) Math.round((i / (double) ySteps) * plotH);
                for (int gx = left; gx < right; gx += 4) {
                    GuiDraw.drawRect(gx, yy, 2, 1, gridCol);
                }
                GuiDraw.drawRect(left - 2, yy, 2, 2, axisCol);
                String tickLbl = formatTick(val);
                UiBehaviors.drawFittedSingleLine(
                    tickLbl,
                    2,
                    yy - 4,
                    left - 5,
                    9,
                    pal.textMuted(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterRight);
            }
            // X ticks (0%, 25%, 50%, 75%, 100%)
            int xSteps = 4;
            for (int i = 0; i <= xSteps; i++) {
                double val = xMin + (xMax - xMin) * (i / (double) xSteps);
                int xx = left + (int) Math.round((i / (double) xSteps) * plotW);
                for (int gy = top; gy < bottom; gy += 4) {
                    GuiDraw.drawRect(xx, gy, 1, 2, Motion.withAlpha(gridCol, 0.70f));
                }
                GuiDraw.drawRect(xx, bottom, 2, 3, axisCol);
                String tickLbl = formatTick(val);
                int lx = Math.max(left - 4, Math.min(w - 18, xx - 8));
                UiBehaviors.drawFittedSingleLine(
                    tickLbl,
                    lx,
                    bottom + 3,
                    18,
                    9,
                    pal.textMuted(),
                    pal.textShadowOnSurface(),
                    Alignment.Center);
            }
            // Chunky 2px principal X & Y axes
            GuiDraw.drawRect(left, top, 2, plotH + 2, axisCol);
            GuiDraw.drawRect(left, bottom, plotW + 2, 2, axisCol);

            // Chunky 2px dashed vertical X-probe line
            double probeFrac = (probeX - xMin) / (xMax - xMin);
            int probePx = left + (int) Math.round(probeFrac * plotW);
            for (int yy = top; yy < bottom; yy += 6) {
                GuiDraw.drawRect(probePx, yy, 2, 3, pal.textAccent());
            }

            // Plot static mathematical function curves on a chunky 2px pixel grid!
            List<Series> seriesList = seriesSupplier.get();
            int samples = Math.max(24, plotW / 3);
            for (Series s : seriesList) {
                int col = isLight ? s.lightColor() : s.darkColor();
                int prevX = -1, prevY = -1;
                for (int i = 0; i <= samples; i++) {
                    double frac = i / (double) samples;
                    double xv = xMin + frac * (xMax - xMin);
                    double yv = s.fn()
                        .applyAsDouble(xv);
                    if (!Double.isFinite(yv)) {
                        prevX = -1;
                        continue;
                    }
                    double yFrac = Math.max(0.0, Math.min(1.0, (yv - yMin) / (yMax - yMin)));
                    int px = left + ((int) Math.round(frac * plotW) & ~1);
                    int py = bottom - 1 - ((int) Math.round(yFrac * (plotH - 2)) & ~1);
                    if (prevX >= 0) {
                        MiaoExotic.drawPixelLine(prevX, prevY, px, py, col, 2);
                    }
                    prevX = px;
                    prevY = py;
                }
                // Chunky 6x6 outlined probe intersection marker on curve
                double pyVal = s.fn()
                    .applyAsDouble(probeX);
                if (Double.isFinite(pyVal)) {
                    double yFrac = Math.max(0.0, Math.min(1.0, (pyVal - yMin) / (yMax - yMin)));
                    int py = bottom - 1 - (int) Math.round(yFrac * (plotH - 2));
                    GuiDraw.drawRect(probePx - 2, py - 2, 6, 6, 0xEE0D1218);
                    GuiDraw.drawRect(probePx - 1, py - 1, 4, 4, col);
                    GuiDraw.drawRect(probePx - 1, py - 1, 2, 2, 0x88FFFFFF);
                }
            }

            // Bottom exact numerical readout bar: X=64 | f1=92.3 | f2=41.0
            int rY = h - 11;
            String xPrefix = xAxisName + "=" + formatTick(probeX);
            int xWidth = Math.min(44, w / 3 - 4);
            UiBehaviors.drawFittedSingleLine(
                xPrefix,
                3,
                rY,
                xWidth,
                10,
                pal.textTitle(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft,
                false);
            int rx = xWidth + 4;
            int remPer = (w - rx - 3) / Math.max(1, seriesList.size());
            for (Series s : seriesList) {
                int col = isLight ? s.lightColor() : s.darkColor();
                double val = s.fn()
                    .applyAsDouble(probeX);
                GuiDraw.drawRect(rx, rY + 3, 4, 3, col);
                String txt = s.label() + " " + String.format("%.1f", val) + s.unit();
                UiBehaviors.drawFittedSingleLine(
                    txt,
                    rx + 6,
                    rY,
                    remPer - 8,
                    10,
                    col,
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft,
                    false);
                rx += remPer;
            }
        }

        private static String formatTick(double v) {
            if (Math.abs(v - Math.round(v)) < 0.05) return String.valueOf(Math.round(v));
            return String.format("%.1f", v);
        }
    }

    /**
     * Color-coded 2D Pixel Heat Matrix (inspired directly by MIAOKATZE-Core's TooltipChart.Kind.HEAT!)
     * with skin-harmonized heat cells & hover highlight.
     */
    public static final class MiaoHeatMatrix extends Widget<MiaoHeatMatrix> {

        private final UiSkin.Context skinCtx;
        private final String[] rowLabels;
        private final String[] colLabels;
        private final double[][] values; // normalized [0..1]
        private final String[][] cellTexts;

        public MiaoHeatMatrix(UiSkin.Context skinCtx, String[] rowLabels, String[] colLabels, double[][] values,
            String[][] cellTexts) {
            this.skinCtx = skinCtx;
            this.rowLabels = rowLabels;
            this.colLabels = colLabels;
            this.values = values;
            this.cellTexts = cellTexts;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            int rows = rowLabels.length;
            int cols = colLabels.length;
            if (rows == 0 || cols == 0 || w < 48 || h < 36) return;

            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetThemeEntry.getTheme());
            int rowLblW = 26;
            int headH = 12;
            int cellW = Math.max(12, (w - rowLblW - 5) / cols);
            int cellH = Math.max(10, (h - headH - 5) / rows);

            for (int c = 0; c < cols; c++) {
                UiBehaviors.drawFittedSingleLine(
                    colLabels[c],
                    rowLblW + 2 + c * cellW,
                    2,
                    cellW,
                    headH - 1,
                    pal.textLabel(),
                    pal.textShadowOnSurface(),
                    Alignment.Center);
            }

            int lowCol = (skin.style() == UiSkin.SkinStyle.NEKO || skin.style() == UiSkin.SkinStyle.KRAFT) ? 0xFFD9BC82
                : 0xFF1A2838;
            int highCol = pal.progressA();
            int mx = context.getMouseX() - getArea().x;
            int my = context.getMouseY() - getArea().y;

            for (int r = 0; r < rows; r++) {
                int ry = headH + 2 + r * cellH;
                UiBehaviors.drawFittedSingleLine(
                    rowLabels[r],
                    3,
                    ry,
                    rowLblW - 3,
                    cellH,
                    pal.textLabel(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);
                for (int c = 0; c < cols; c++) {
                    int cx = rowLblW + 2 + c * cellW;
                    double f = Math.max(0.0, Math.min(1.0, values[r][c]));
                    int bg = Motion.lerpColor(lowCol, highCol, (float) f);
                    int tx = cx + 1;
                    int ty = ry + 1;
                    int tw = Math.max(6, cellW - 2);
                    int th = Math.max(6, cellH - 2);
                    // Chunky beveled Minecraft pixel tile cell!
                    GuiDraw.drawRect(tx, ty, tw, th, 0xBB10141A);
                    GuiDraw.drawRect(tx + 1, ty + 1, tw - 2, th - 2, bg);
                    GuiDraw.drawRect(tx + 1, ty + 1, tw - 2, 2, Motion.withAlpha(0xFFFFFFFF, 0.24f));
                    GuiDraw.drawRect(tx + 1, ty + 1, 2, th - 2, Motion.withAlpha(0xFFFFFFFF, 0.16f));
                    GuiDraw.drawRect(tx + 1, ty + th - 3, tw - 2, 2, Motion.withAlpha(0xFF000000, 0.26f));
                    boolean hov = isHovering() && mx >= cx && mx < cx + cellW && my >= ry && my < ry + cellH;
                    if (hov) {
                        GuiDraw.drawBorderInsideXYWH(tx, ty, tw, th, 0xFFFFFFFF);
                        GuiDraw.drawBorderInsideXYWH(tx + 1, ty + 1, tw - 2, th - 2, 0xCCFFFFFF);
                    }
                    int r8 = (bg >> 16) & 0xFF;
                    int g8 = (bg >> 8) & 0xFF;
                    int b8 = bg & 0xFF;
                    int lum = (r8 * 299 + g8 * 587 + b8 * 114) / 1000;
                    boolean brightCell = lum > 142;
                    int txtCol = brightCell ? 0xFF1A140E : 0xFFF4FAFF;
                    UiBehaviors.drawFittedSingleLine(
                        cellTexts[r][c],
                        tx + 1,
                        ty + 1,
                        tw - 2,
                        th - 2,
                        txtCol,
                        !brightCell,
                        Alignment.Center);
                }
            }
        }
    }

    /** Compact 12-bar live animated pixel histogram / equalizer with peak-hold cap pixels. */
    public static final class MiaoMiniSparkline extends Widget<MiaoMiniSparkline> {

        private final UiSkin.Context skinCtx;
        private final double[] baseBars;

        public MiaoMiniSparkline(UiSkin.Context skinCtx, double[] baseBars) {
            this.skinCtx = skinCtx;
            this.baseBars = baseBars;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetThemeEntry.getTheme());
            int n = baseBars.length;
            if (n == 0 || w < 16 || h < 12) return;
            int innerW = w - 6;
            int innerH = h - 6;
            int gap = 2;
            int barW = Math.max(2, (innerW - gap * (n - 1)) / n);
            float t = UiClock.seconds();
            for (int i = 0; i < n; i++) {
                double v = Math.max(0.12, Math.min(0.98, baseBars[i] + 0.14 * Math.sin(t * 2.6 + i * 0.75)));
                int bh = Math.max(2, (int) Math.round(innerH * v));
                int bx = 3 + i * (barW + gap);
                if (bx + barW > w - 3) break;
                int by = 3 + (innerH - bh);
                int col = Motion.lerpColor(pal.progressB(), pal.progressA(), (float) v);
                GuiDraw.drawRect(bx, by, barW, bh, col);
                int peakY = Math.max(3, by - 2);
                GuiDraw.drawRect(bx, peakY, barW, 1, pal.progressHighlight());
            }
        }
    }

    /** Multi-column sortable, wheel-scrollable zebra pixel data table with inline status LEDs & mini bars. */
    public static final class MiaoDataTable extends Widget<MiaoDataTable> implements Interactable {

        public static final class Row {

            private final String id;
            private final String name;
            private final String tier;
            private final String status;
            private final MiaoDisplay.StatusTone tone;
            private final double load;
            private final int throughput;

            public Row(String id, String name, String tier, String status, MiaoDisplay.StatusTone tone, double load,
                int throughput) {
                this.id = id;
                this.name = name;
                this.tier = tier;
                this.status = status;
                this.tone = tone;
                this.load = load;
                this.throughput = throughput;
            }

            public String id() {
                return id;
            }

            public String name() {
                return name;
            }

            public String tier() {
                return tier;
            }

            public String status() {
                return status;
            }

            public MiaoDisplay.StatusTone tone() {
                return tone;
            }

            public double load() {
                return load;
            }

            public int throughput() {
                return throughput;
            }
        }

        private final UiSkin.Context skinCtx;
        private final List<Row> rows;
        private final IntSupplier selectedGetter;
        private final IntConsumer selectedSetter;
        private final java.util.function.Consumer<Row> onSelect;
        private int sortCol = 3;
        private boolean sortAsc = false;
        private int scrollOffset = 0;

        public MiaoDataTable(UiSkin.Context skinCtx, List<Row> initialRows, IntSupplier selectedGetter,
            IntConsumer selectedSetter, java.util.function.Consumer<Row> onSelect) {
            this.skinCtx = skinCtx;
            this.rows = new ArrayList<>(initialRows);
            this.selectedGetter = selectedGetter;
            this.selectedSetter = selectedSetter;
            this.onSelect = onSelect;
            applySort();
        }

        private void applySort() {
            Comparator<Row> cmp;
            switch (sortCol) {
                case 0:
                    cmp = Comparator.comparing(Row::name);
                    break;
                case 1:
                    cmp = Comparator.comparing(Row::status);
                    break;
                case 2:
                    cmp = Comparator.comparingDouble(Row::load);
                    break;
                default:
                    cmp = Comparator.comparingInt(Row::throughput);
                    break;
            }
            if (!sortAsc) cmp = cmp.reversed();
            rows.sort(cmp);
        }

        private int[] colWidths(int totalW) {
            int c0 = Math.max(70, totalW * 40 / 100);
            int c1 = Math.max(44, totalW * 18 / 100);
            int c2 = Math.max(54, totalW * 22 / 100);
            int c3 = Math.max(44, totalW - c0 - c1 - c2);
            return new int[] { c0, c1, c2, c3 };
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0) return Result.IGNORE;
            int rx = getContext().getMouseX() - getArea().x;
            int ry = getContext().getMouseY() - getArea().y;
            int headerH = 16;
            int[] cw = colWidths(getArea().width - 6);
            if (ry >= 1 && ry <= headerH) {
                int acc = 3;
                for (int c = 0; c < 4; c++) {
                    if (rx >= acc && rx < acc + cw[c]) {
                        if (sortCol == c) sortAsc = !sortAsc;
                        else {
                            sortCol = c;
                            sortAsc = (c == 0);
                        }
                        applySort();
                        return Result.SUCCESS;
                    }
                    acc += cw[c];
                }
            } else if (ry > headerH) {
                int rowH = 14;
                int idx = scrollOffset + (ry - headerH - 2) / rowH;
                if (idx >= 0 && idx < rows.size()) {
                    selectedSetter.accept(idx);
                    if (onSelect != null) onSelect.accept(rows.get(idx));
                    return Result.SUCCESS;
                }
            }
            return Result.IGNORE;
        }

        @Override
        public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
            if (!isHovering()) return false;
            int visible = Math.max(1, (getArea().height - 19) / 14);
            int maxScroll = Math.max(0, rows.size() - visible);
            scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset + (scrollDirection == UpOrDown.UP ? -1 : 1)));
            return true;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetThemeEntry.getTheme());

            int headerH = 16;
            int tableW = Math.max(100, w - 6);
            int[] cw = colWidths(tableW);

            int headBg;
            switch (skin.style()) {
                case NEKO:
                    headBg = 0xCCE8B944;
                    break;
                case INDUSTRIAL:
                    headBg = 0xFF282E37;
                    break;
                case KRAFT:
                    headBg = 0xFFB8925C;
                    break;
                case ENAMEL:
                    headBg = 0xFF28382F;
                    break;
                case SCIFI:
                    headBg = 0xFF1A344E;
                    break;
                default:
                    throw new AssertionError();
            }
            GuiDraw.drawRect(2, 2, w - 4, headerH - 1, headBg);
            GuiDraw.drawRect(2, headerH + 1, w - 4, 1, pal.divider());

            String[] titles = { MiaoI18n.tr("miaoui.showcase.chart.col_device"),
                MiaoI18n.tr("miaoui.showcase.chart.col_status"), MiaoI18n.tr("miaoui.showcase.chart.col_load"),
                MiaoI18n.tr("miaoui.showcase.chart.col_throughput") };
            int hx = 3;
            for (int c = 0; c < 4; c++) {
                String t = titles[c] + (sortCol == c ? (sortAsc ? " ^" : " v") : "");
                Alignment al = (c == 3) ? Alignment.CenterRight : Alignment.CenterLeft;
                UiBehaviors.drawFittedSingleLine(
                    t,
                    hx + 3,
                    2,
                    Math.max(12, cw[c] - 6),
                    headerH - 1,
                    pal.textTitle(),
                    pal.textShadowOnSurface(),
                    al);
                if (c > 0) GuiDraw.drawRect(hx, 3, 1, headerH - 3, Motion.withAlpha(pal.divider(), 0.7f));
                hx += cw[c];
            }

            int rowH = 14;
            int visible = Math.max(1, (h - headerH - 4) / rowH);
            int sel = selectedGetter.getAsInt();
            for (int i = 0; i < visible; i++) {
                int idx = scrollOffset + i;
                if (idx >= rows.size()) break;
                Row r = rows.get(idx);
                int ry = headerH + 2 + i * rowH;
                boolean isSel = idx == sel;
                int rowBg = isSel ? pal.rowSelected()
                    : ((i % 2 == 0) ? pal.rowNormal() : Motion.withAlpha(pal.rowBorder(), 0.25f));
                GuiDraw.drawRect(2, ry, w - 8, rowH, rowBg);
                GuiDraw.drawRect(2, ry + rowH - 1, w - 8, 1, Motion.withAlpha(pal.rowBorder(), 0.55f));
                if (isSel) {
                    UiShaders.drawGlowBorder(2, ry, w - 8, rowH, 1.0f, 0.78f, skin);
                }

                int x0 = 3;
                UiBehaviors.drawFittedSingleLine(
                    r.name(),
                    x0 + 3,
                    ry,
                    Math.max(12, cw[0] - 6),
                    rowH,
                    isSel ? pal.textTitle() : pal.textBody(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);

                int x1 = x0 + cw[0];
                int led;
                switch (r.tone()) {
                    case ONLINE:
                        led = pal.statusOnline();
                        break;
                    case WARN:
                        led = pal.statusWarn();
                        break;
                    case ERROR:
                        led = pal.statusError();
                        break;
                    case INFO:
                        led = pal.statusInfo();
                        break;
                    case ACCENT:
                        led = pal.textAccent();
                        break;
                    default:
                        throw new AssertionError();
                }
                GuiDraw.drawRect(x1 + 3, ry + (rowH - 4) / 2, 4, 4, led);
                UiBehaviors.drawFittedSingleLine(
                    r.status(),
                    x1 + 9,
                    ry,
                    Math.max(10, cw[1] - 11),
                    rowH,
                    led,
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);

                int x2 = x1 + cw[1];
                int barW = Math.max(18, cw[2] - 28);
                int barY = ry + (rowH - 6) / 2;
                GuiDraw.drawRect(x2 + 2, barY, barW, 6, 0x660E1218);
                int fillW = Math.max(1, (int) Math.round((barW - 2) * r.load()));
                GuiDraw.drawRect(x2 + 3, barY + 1, fillW, 4, r.load() > 0.85 ? pal.statusWarn() : pal.progressA());
                UiBehaviors.drawFittedSingleLine(
                    Math.round(r.load() * 100) + "%",
                    x2 + barW + 4,
                    ry,
                    22,
                    rowH,
                    pal.textLabel(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterLeft);

                int x3 = x2 + cw[2];
                UiBehaviors.drawFittedSingleLine(
                    String.format("%,d", r.throughput()),
                    x3 + 2,
                    ry,
                    Math.max(10, cw[3] - 10),
                    rowH,
                    pal.textAccent(),
                    pal.textShadowOnSurface(),
                    Alignment.CenterRight);
            }
            if (rows.size() > visible) {
                int trackY = headerH + 2;
                int trackH = Math.max(12, h - trackY - 3);
                GuiDraw.drawRect(w - 5, trackY, 3, trackH, 0x44000000);
                int thumbH = Math.max(10, (trackH * visible) / rows.size());
                int maxScroll = Math.max(1, rows.size() - visible);
                int thumbY = trackY + ((trackH - thumbH) * scrollOffset) / maxScroll;
                GuiDraw.drawRect(w - 5, thumbY, 3, thumbH, pal.textAccent());
            }
        }
    }

    /** Multi-axis Hexagonal Radar / Spider Chart (多维能力雷达图) with concentric pixel webs & glowing vertices. */
    public static final class MiaoRadarChart extends Widget<MiaoRadarChart> {

        private final UiSkin.Context skinCtx;
        private final String[] labels;
        private final java.util.function.Supplier<double[]> valuesSupplier;

        public MiaoRadarChart(UiSkin.Context skinCtx, String[] labels,
            java.util.function.Supplier<double[]> valuesSupplier) {
            this.skinCtx = skinCtx;
            this.labels = labels;
            this.valuesSupplier = valuesSupplier;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            int n = labels.length;
            if (n < 3 || w < 52 || h < 52) return;

            skin.surfaces()
                .inset()
                .draw(context, 0, 0, w, h, widgetThemeEntry.getTheme());
            int cx = w / 2;
            int cy = h / 2;
            int maxR = Math.max(12, Math.min(w / 2 - 20, h / 2 - 13));

            boolean lightBg = skin.style() == UiSkin.SkinStyle.NEKO || skin.style() == UiSkin.SkinStyle.KRAFT;
            int webOuter = lightBg ? 0x996B461C : 0x779EC0D8;
            int webInner = lightBg ? 0x557C5626 : 0x4580A4BE;
            int fillCol = Motion.withAlpha(pal.progressA(), lightBg ? 0.44f : 0.36f);
            int strokeCol = lightBg ? 0xFFC25808 : pal.progressA();
            int dotCol = lightBg ? 0xFFFFDF70 : pal.progressHighlight();

            // 3 concentric hexagonal web rings (chunky 2px outer ring!) + radial spokes
            for (int ring = 1; ring <= 3; ring++) {
                double rr = maxR * (ring / 3.0);
                int rThick = (ring == 3) ? 2 : 1;
                int rCol = (ring == 3) ? webOuter : webInner;
                for (int i = 0; i < n; i++) {
                    double a0 = -Math.PI / 2.0 + (Math.PI * 2.0 * i) / n;
                    double a1 = -Math.PI / 2.0 + (Math.PI * 2.0 * ((i + 1) % n)) / n;
                    int x0 = cx + (int) Math.round(Math.cos(a0) * rr);
                    int y0 = cy + (int) Math.round(Math.sin(a0) * rr);
                    int x1 = cx + (int) Math.round(Math.cos(a1) * rr);
                    int y1 = cy + (int) Math.round(Math.sin(a1) * rr);
                    MiaoExotic.drawPixelLine(x0, y0, x1, y1, rCol, rThick);
                }
            }
            for (int i = 0; i < n; i++) {
                double a = -Math.PI / 2.0 + (Math.PI * 2.0 * i) / n;
                int ex = cx + (int) Math.round(Math.cos(a) * maxR);
                int ey = cy + (int) Math.round(Math.sin(a) * maxR);
                MiaoExotic.drawPixelLine(cx, cy, ex, ey, webInner, 1);
            }

            // Compute data polygon vertices
            double[] vals = valuesSupplier.get();
            int[] vx = new int[n];
            int[] vy = new int[n];
            for (int i = 0; i < n; i++) {
                double v = (vals != null && i < vals.length) ? Math.max(0.08, Math.min(1.0, vals[i])) : 0.5;
                double a = -Math.PI / 2.0 + (Math.PI * 2.0 * i) / n;
                vx[i] = cx + (int) Math.round(Math.cos(a) * maxR * v);
                vy[i] = cy + (int) Math.round(Math.sin(a) * maxR * v);
            }

            // Scanline-fill data polygon cleanly in pixel space
            int minY = h, maxY = 0;
            for (int y : vy) {
                if (y < minY) minY = y;
                if (y > maxY) maxY = y;
            }
            for (int py = Math.max(2, minY); py <= Math.min(h - 3, maxY); py++) {
                int left = w, right = -1;
                for (int i = 0; i < n; i++) {
                    int j = (i + 1) % n;
                    int y0 = vy[i], y1 = vy[j];
                    if ((y0 <= py && y1 > py) || (y1 <= py && y0 > py)) {
                        int ix = vx[i] + (int) Math.round((py - y0) * (double) (vx[j] - vx[i]) / (y1 - y0));
                        if (ix < left) left = ix;
                        if (ix > right) right = ix;
                    }
                }
                if (right >= left) {
                    GuiDraw.drawRect(left, py, right - left + 1, 1, fillCol);
                }
            }

            // Bold chunky 2px polygon outline + chunky 5x5 outlined pixel vertices + crisp axis labels
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                MiaoExotic.drawPixelLine(vx[i], vy[i], vx[j], vy[j], strokeCol, 2);
            }
            for (int i = 0; i < n; i++) {
                GuiDraw.drawRect(vx[i] - 2, vy[i] - 2, 5, 5, 0xEE14181E);
                GuiDraw.drawRect(vx[i] - 1, vy[i] - 1, 3, 3, dotCol);
                GuiDraw.drawRect(vx[i] - 1, vy[i] - 1, 1, 1, 0xFFFFFFFF);
                double a = -Math.PI / 2.0 + (Math.PI * 2.0 * i) / n;
                int lx = cx + (int) Math.round(Math.cos(a) * (maxR + 12));
                int ly = cy + (int) Math.round(Math.sin(a) * (maxR + 9));
                int boxW = 24;
                int drawX = Math.max(2, Math.min(w - boxW - 2, lx - boxW / 2));
                int drawY = Math.max(1, Math.min(h - 10, ly - 5));
                UiBehaviors.drawFittedSingleLine(
                    labels[i],
                    drawX,
                    drawY,
                    boxW,
                    9,
                    pal.textLabel(),
                    pal.textShadowOnSurface(),
                    Alignment.Center);
            }
        }
    }

    /**
     * GTSWN-Aligned Interactive Time-Series History Chart (pan via mouse drag, zoom 1x-4x via wheel,
     * hover cursor readout, Esc drag cancel, right-click reset and NORMAL / NO_DATA / STALE states).
     */
    public static final class MiaoHistoryChart extends Widget<MiaoHistoryChart> implements Interactable {

        private static final int FULL_SCALE_EU = 524_288;

        public enum DataState {
            NORMAL,
            NO_DATA,
            STALE
        }

        private final UiSkin.Context skinCtx;
        private final double[] samples;
        private final java.util.function.Consumer<String> onInteract;
        private DataState dataState = DataState.NORMAL;
        private float zoom = 1.0f;
        private float panX = 0.0f;
        private float panAtDragStart = 0.0f;
        private int dragStartX = 0;
        private boolean dragging = false;
        private int hoverIndex = -1;

        public MiaoHistoryChart(UiSkin.Context skinCtx, double[] samples,
            java.util.function.Consumer<String> onInteract) {
            this.skinCtx = skinCtx;
            this.samples = samples;
            this.onInteract = onInteract;
            listenGuiAction((IGuiAction.MouseReleased) button -> dragging && !isHovering() && onMouseRelease(button));
        }

        public void setDataState(DataState state) {
            this.dataState = state == null ? DataState.NORMAL : state;
        }

        public DataState dataState() {
            return dataState;
        }

        public float zoom() {
            return zoom;
        }

        public float panX() {
            return panX;
        }

        public void resetView() {
            zoom = 1.0f;
            panX = 0.0f;
            dragging = false;
        }

        private float clampPan(float candidate, int plotW) {
            float maxPan = Math.max(0f, (plotW * zoom - plotW) * 0.5f + 24f);
            return Math.max(-maxPan, Math.min(maxPan, candidate));
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton == 1) {
                resetView();
                if (onInteract != null)
                    onInteract.accept(com.miaokatze.miaoui.core.MiaoI18n.tr("miaoui.history.reset"));
                return Result.SUCCESS;
            }
            if (mouseButton != 0) return Result.IGNORE;
            dragging = true;
            dragStartX = getContext().getMouseX();
            panAtDragStart = panX;
            return Result.SUCCESS;
        }

        @Override
        public void onMouseDrag(int mouseButton, long timeSinceClick) {
            if (!dragging || mouseButton != 0) return;
            int dx = getContext().getMouseX() - dragStartX;
            int plotW = Math.max(40, getArea().width - 30);
            panX = clampPan(panAtDragStart + dx, plotW);
            if (onInteract != null) {
                onInteract.accept(
                    com.miaokatze.miaoui.core.MiaoI18n
                        .tr("miaoui.history.panned", Math.round(panX), String.format("%.1f", zoom)));
            }
        }

        @Override
        public boolean onMouseRelease(int mouseButton) {
            if (mouseButton == 0 && dragging) {
                dragging = false;
                return true;
            }
            return false;
        }

        @Override
        public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
            if (!isHovering()) return false;
            float factor = scrollDirection == UpOrDown.UP ? 1.25f : 0.8f;
            zoom = Math.max(1.0f, Math.min(4.0f, zoom * factor));
            panX = clampPan(panX, Math.max(40, getArea().width - 30));
            if (onInteract != null) {
                onInteract.accept(
                    com.miaokatze.miaoui.core.MiaoI18n.tr("miaoui.history.zoomed", String.format("%.1f", zoom)));
            }
            return true;
        }

        @Override
        public Result onKeyPressed(char typedChar, int keyCode) {
            if (keyCode == 1 && dragging) {
                panX = panAtDragStart;
                dragging = false;
                if (onInteract != null)
                    onInteract.accept(com.miaokatze.miaoui.core.MiaoI18n.tr("miaoui.history.cancelled"));
                return Result.SUCCESS;
            }
            return Result.IGNORE;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            if (w < 60 || h < 42) return;

            boolean isLight = skin.style() == UiSkin.SkinStyle.NEKO || skin.style() == UiSkin.SkinStyle.KRAFT;
            int bg;
            switch (skin.style()) {
                case NEKO:
                    bg = 0xFFFFF8DC;
                    break;
                case INDUSTRIAL:
                    bg = 0xFF14181F;
                    break;
                case KRAFT:
                    bg = 0xFFECDBB8;
                    break;
                case ENAMEL:
                    bg = 0xFF122018;
                    break;
                case SCIFI:
                    bg = 0xFF15222E;
                    break;
                default:
                    throw new AssertionError();
            }
            GuiDraw.drawRect(0, 0, w, h, bg);
            GuiDraw.drawBorderInsideXYWH(0, 0, w, h, 0xFF14181E);
            GuiDraw.drawBorderInsideXYWH(1, 1, w - 2, h - 2, dragging ? pal.textAccent() : pal.scrollBorder());

            // Empty / No-Data state overlay
            if (dataState == DataState.NO_DATA || samples == null || samples.length < 2) {
                UiBehaviors.drawFittedSingleLine(
                    com.miaokatze.miaoui.core.MiaoI18n.tr("miaoui.history.nodata_title"),
                    6,
                    h / 2 - 9,
                    w - 12,
                    10,
                    pal.textTitle(),
                    pal.textShadowOnSurface(),
                    Alignment.Center);
                UiBehaviors.drawFittedSingleLine(
                    com.miaokatze.miaoui.core.MiaoI18n.tr("miaoui.history.nodata_hint"),
                    6,
                    h / 2 + 2,
                    w - 12,
                    10,
                    pal.textMuted(),
                    pal.textShadowOnSurface(),
                    Alignment.Center);
                return;
            }

            int n = samples.length;
            int readoutWidth = w - 6;
            boolean shadow = pal.textShadowOnSurface();
            int textWidth = readoutWidth - (shadow ? 2 : 1);
            FontRenderer font = TextRenderer.getFontRenderer();
            String readoutExample = String.format("-%dm · %,d EU/t · 4.0x (dx:0)", n - 1, FULL_SCALE_EU);
            boolean stackedReadout = font.getStringWidth(readoutExample) > textWidth;

            int left = 22;
            int right = Math.max(left + 20, w - 5);
            int top = 5;
            int bottom = stackedReadout ? h - 24 : Math.max(top + 16, h - 14);
            int plotW = right - left;
            int plotH = bottom - top;

            // Grid & 2px principal axes
            int gridCol = isLight ? 0x55986E34 : 0x456B8FA8;
            int axisCol = isLight ? 0xFF5A3412 : 0xFF9CBCD2;
            for (int i = 0; i <= 2; i++) {
                int yy = bottom - (plotH * i) / 2;
                for (int gx = left; gx < right; gx += 4) GuiDraw.drawRect(gx, yy, 2, 1, gridCol);
            }
            GuiDraw.drawRect(left, top, 2, plotH + 2, axisCol);
            GuiDraw.drawRect(left, bottom, plotW + 2, 2, axisCol);

            // Chunky 2px time-series line transformed by zoom & panX!
            int lineCol = dataState == DataState.STALE ? (isLight ? 0xFF987A50 : 0xFF7A8C9C)
                : (isLight ? 0xFFB84E06 : pal.progressA());
            int prevX = -1, prevY = -1;
            int mx = context.getMouseX();
            int bestIdx = Math.min(n - 1, Math.max(0, n * 2 / 3));
            int bestDist = Integer.MAX_VALUE;
            int bestPx = left + plotW / 2;
            int bestPy = bottom - plotH / 2;

            for (int i = 0; i < n; i++) {
                double frac = i / (double) (n - 1);
                float worldX = (float) (frac * plotW * zoom) - (plotW * (zoom - 1f)) * 0.5f + panX;
                int px = left + Math.round(worldX);
                int py = bottom - 1 - (int) Math.round(Math.max(0.0, Math.min(1.0, samples[i])) * (plotH - 2));
                if (px >= left && px <= right) {
                    if (prevX >= left && prevX <= right) {
                        MiaoExotic.drawChunkyPixelLine(prevX, prevY, px, py, lineCol, 2);
                    }
                    int dist = isHovering() ? Math.abs(px - mx) : Math.abs(i - (n * 2 / 3));
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestIdx = i;
                        bestPx = px;
                        bestPy = py;
                    }
                }
                prevX = px;
                prevY = py;
            }
            hoverIndex = bestIdx;

            // Vertical cursor + 5x5 point marker
            for (int yy = top; yy < bottom; yy += 5) {
                GuiDraw.drawRect(bestPx, yy, 2, 3, Motion.withAlpha(pal.textAccent(), 0.78f));
            }
            GuiDraw.drawRect(bestPx - 2, bestPy - 2, 5, 5, 0xEE0D1218);
            GuiDraw.drawRect(bestPx - 1, bestPy - 1, 3, 3, lineCol);

            // Stale warning banner across top of plot
            if (dataState == DataState.STALE) {
                GuiDraw.drawRect(left + 3, top + 1, plotW - 6, 10, 0xCC5A380C);
                UiBehaviors.drawFittedSingleLine(
                    com.miaokatze.miaoui.core.MiaoI18n.tr("miaoui.history.stale_banner"),
                    left + 5,
                    top + 1,
                    plotW - 10,
                    10,
                    0xFFFFDC78,
                    true,
                    Alignment.Center);
            }

            int valEu = (int) Math.round(samples[hoverIndex] * FULL_SCALE_EU);
            String sample = String.format("-%dm · %,d EU/t", n - 1 - hoverIndex, valEu);
            String magnification = String.format("%.1fx", zoom);
            if (stackedReadout) {
                UiBehaviors.drawFittedSingleLine(
                    sample,
                    3,
                    h - 21,
                    readoutWidth,
                    10,
                    pal.textLabel(),
                    shadow,
                    Alignment.CenterLeft);
            }
            String readout = stackedReadout ? magnification : sample + " · " + magnification;
            String readoutWithPan = readout + " (dx:" + Math.round(panX) + ")";
            String fittedView = font.getStringWidth(readoutWithPan) <= textWidth ? readoutWithPan : readout;
            UiBehaviors.drawFittedSingleLine(
                fittedView,
                3,
                h - 11,
                readoutWidth,
                10,
                pal.textLabel(),
                shadow,
                Alignment.CenterLeft);
        }
    }
}
