// SPDX-License-Identifier: AGPL-3.0-only
package com.miaokatze.miaokatzecore.api.tooltip;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipChart;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipTable;
import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipTableLayout;

/** Geometry/semantic contracts exercise variable-width fonts and immutable snapshots without a client. */
public final class NativeTooltipContracts {

    public static void run() {
        paths();
        List<List<String>> source = new ArrayList<>();
        source.add(new ArrayList<>(Arrays.asList("液氮", "120 L/s", "2×")));
        source.add(new ArrayList<>(Arrays.asList("冷却水", "6 L/s", "1.25×")));
        TooltipTable table = TooltipTable.of("冷却剂", Arrays.asList("材料", "流量", "倍率"), source);
        source.get(0)
            .set(0, "changed");
        require(
            table.rows()
                .get(0)
                .get(0)
                .equals("液氮"));
        for (int font = 1; font <= 3; font++) {
            final int glyph = font;
            java.util.function.ToIntFunction<String> measure = text -> text.chars()
                .map(c -> c > 255 ? glyph * 7 : c == '1' ? glyph * 2 : glyph * 5)
                .sum();
            TooltipTableLayout layout = new TooltipTableLayout(table, measure);
            for (int column = 1; column < 3; column++) {
                String a = table.rows()
                    .get(0)
                    .get(column),
                    b = table.rows()
                        .get(1)
                        .get(column);
                require(
                    layout.cellX(a, column) + measure.applyAsInt(a) == layout.cellX(b, column) + measure.applyAsInt(b));
            }
            require(layout.cellX("液氮", 0) == 0);
            require(layout.cellX("120 L/s", 1) >= layout.columnWidth(0) + TooltipTableLayout.GAP);
        }
        require(
            table.fallbackLines()
                .get(1)
                .contains("流量: 120 L/s"));
        require(
            table.fallbackLines()
                .get(1)
                .contains("倍率: 2×"));
        require(
            table.slice(1, 2)
                .rows()
                .size() == 1
                && table.rows()
                    .size() == 2);
        require(table.equals(TooltipTable.of(table.title(), table.headers(), table.rows())));
        TooltipTable full = TooltipTable.of(
            "激活剂",
            Arrays.asList("材料", "流量", "倍率"),
            Arrays.asList(
                Arrays.asList("氢", "12,000 L/s", "1.25×"),
                Arrays.asList("扩大化空间流体", "50 L/s", "64×"),
                Arrays.asList("氦", "100 L/s", "2×")));
        for (int font = 1; font <= 3; font++) {
            final int factor = font;
            java.util.function.ToIntFunction<String> measure = text -> text.length() * factor * 5;
            TooltipTableLayout whole = new TooltipTableLayout(full, measure);
            for (TooltipTable page : Arrays.asList(
                full.slice(0, 1),
                full.slice(1, 3),
                full.slice(1, 3)
                    .slice(1, 2))) {
                TooltipTableLayout part = new TooltipTableLayout(page, measure);
                require(part.width() == whole.width());
                require(
                    page.measurementRows()
                        .equals(full.rows()));
                for (int column = 0; column < full.headers()
                    .size(); column++) {
                    require(part.columnWidth(column) == whole.columnWidth(column));
                    require(
                        part.cellX(
                            page.headers()
                                .get(column),
                            column)
                            == whole.cellX(
                                page.headers()
                                    .get(column),
                                column));
                    String visible = page.rows()
                        .get(0)
                        .get(column);
                    require(part.cellX(visible, column) == whole.cellX(visible, column));
                }
            }
        }
        try {
            table.rows()
                .get(0)
                .add("bad");
            throw new AssertionError();
        } catch (UnsupportedOperationException expected) {}
        try {
            TooltipTable.of("bad", Arrays.asList("one"), source);
            throw new AssertionError();
        } catch (IllegalArgumentException expected) {}
        try {
            TooltipTable.of("bad\nnew", table.headers(), table.rows());
            throw new AssertionError();
        } catch (IllegalArgumentException expected) {}
    }

    private static void require(boolean value) {
        if (!value) throw new AssertionError("Native tooltip table contract");
    }

    private static void paths() {
        List<String> labels = Arrays.asList("loop", "vertical");
        double[][] xs = { { 4, 7, 4, 1, 4 }, { 1, 1, 3 } };
        double[][] ys = { { 1, 5, 9, 5, 1 }, { 2, 6, 7 } };
        int[] palette = { 0xffcc11, 0x11ccff };
        TooltipChart original = TooltipChart.paths("XY", "X", "Y", xs, labels, ys);
        TooltipChart plot = original.range(10, 10)
            .colors(palette);
        require(plot.hasIndependentAxes() && plot.points(0) == 5 && plot.points(1) == 3);
        require(original.xMax == 7 && original.yMax == 9 && original.colors.isEmpty());
        require(plot.x(0, 0) == plot.x(0, 4) && plot.value(0, 0) == plot.value(0, 4));
        require(plot.x(1, 0) == plot.x(1, 1) && plot.value(1, 0) != plot.value(1, 1));
        require(
            !plot.fallbackLines()
                .isEmpty() && plot.probeIndex == -1);
        TooltipChart copy = TooltipChart.paths("XY", "X", "Y", xs, labels, ys)
            .range(10, 10)
            .colors(palette);
        require(copy.equals(plot) && plot.hashCode() == copy.hashCode());
        xs[1][1] = 8;
        require(
            !TooltipChart.paths("XY", "X", "Y", xs, labels, ys)
                .range(10, 10)
                .colors(palette)
                .equals(plot));
        ys[1][1] = 0;
        palette[0] = 0;
        require(plot.x(1, 1) == 1 && plot.value(1, 1) == 6 && plot.colors.get(0) == 0xffffcc11);
        rejected(() -> TooltipChart.lines("XY", "X", "Y", xs[0], Arrays.asList("one"), new double[][] { ys[0] }));
        rejected(() -> TooltipChart.paths("XY", "X", "Y", xs, labels, new double[][] { ys[0], { 2, 3 } }));
        rejected(() -> TooltipChart.paths("XY", "X", "Y", new double[][] { xs[0], { 1, Double.NaN, 3 } }, labels, ys));
        rejected(() -> plot.colors(1));
        rejected(() -> plot.plot(new double[] { 0, 10 }, new double[] { 0, 10 }, 4, labels, palette));
        TooltipChart shared = TooltipChart
            .lines("curves", "X", "Y", new double[] { 0, 1 }, labels, new double[][] { { 1, 2 }, { 3, 4 } });
        require(!shared.hasIndependentAxes() && shared.x(1, 1) == shared.x(1) && shared.points(1) == shared.points());
        require(shared.plot(new double[] { 0, 1 }, new double[] { 0, 4 }, 1, labels, palette).probeIndex == 1);
    }

    private static void rejected(Runnable command) {
        try {
            command.run();
            throw new AssertionError("Malformed chart accepted");
        } catch (IllegalArgumentException expected) {
            // Chart dimensions and sample domains are checked before any renderer sees the data.
        }
    }
}
