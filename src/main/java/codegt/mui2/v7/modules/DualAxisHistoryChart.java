// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.LongFunction;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.widget.IGuiAction;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.text.TextRenderer;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * Checklist Module 7: {@code DualAxisHistoryChart} (Extending {@code MiaoHistoryChart}).
 *
 * <p>
 * Same-timestamp dual-axis time-series chart built for GTSWN stock + rate monitoring:
 * 1. Left Y-axis: Stock/Inventory ({@code leftValues}, independent scale & unit, chunky 2px primary line).
 * 2. Right Y-axis: Transfer Rate ({@code rightValues}, independent scale & unit, chunky 2px secondary line).
 * 3. Skin-harmonized dark chamber on Sci-Fi/Industrial/Enamel and warm parchment on Neko/Kraft
 * (eliminates the blinding pure-white canvas contrast defect in portable monitor candidates).
 * 4. Full interaction: mouse-wheel zoom ({@code 1.0x–4.0x}), left-drag pan, right-click reset,
 * Escape drag cancel, vertical dual-series hover probe, plus {@code NORMAL}/{@code NO_DATA}/{@code STALE}.
 */
public final class DualAxisHistoryChart extends Widget<DualAxisHistoryChart> implements Interactable {

    public enum DataState {
        NORMAL,
        NO_DATA,
        STALE
    }

    public static final class AxisSpec {

        public final String label;
        public final String unit;
        public final double min;
        public final double max;
        public final double[] values;

        public AxisSpec(String label, String unit, double min, double max, double[] values) {
            this.label = label == null ? "" : label;
            this.unit = unit == null ? "" : unit;
            this.min = min;
            this.max = Math.max(min + 0.0001, max);
            this.values = values == null ? new double[0] : values;
        }
    }

    private static final class AxisTicks {

        private final String[] labels;
        private final int width;
        private final boolean adaptive;

        private AxisTicks(String[] labels, boolean adaptive) {
            this.labels = labels;
            this.width = labelWidth(labels);
            this.adaptive = adaptive;
        }
    }

    private final UiSkin.Context skin;
    private AxisSpec leftAxis;
    private AxisSpec rightAxis;
    private AxisTicks leftTicks;
    private AxisTicks rightTicks;
    private final Consumer<String> onInteract;
    private DataState dataState = DataState.NORMAL;
    private float zoom = 1.0f;
    private float panX = 0.0f;
    private float panAtDragStart = 0.0f;
    private int dragStartX = 0;
    private boolean dragging = false;
    private int hoverIndex = -1;
    private String timeStepUnit = "m";
    private long[] sampleTimes = new long[0];
    private LongFunction<String> formatElapsed;
    private boolean timelineTicks;
    private String emptyText = "NO SAMPLES / 暂无采样数据";
    private String emptyHint = "Right-click resets view / 右键复位视口";
    private String staleText = "STALE RECEIPT / 数据过期";
    private float scrollScale = 1.25f;

    public DualAxisHistoryChart(UiSkin.Context skin, AxisSpec leftAxis, AxisSpec rightAxis,
        Consumer<String> onInteract) {
        this.skin = skin;
        this.leftAxis = leftAxis;
        this.rightAxis = rightAxis;
        this.onInteract = onInteract;
        listenGuiAction((IGuiAction.MouseReleased) button -> dragging && !isHovering() && onMouseRelease(button));
    }

    public DualAxisHistoryChart setAxes(AxisSpec leftAxis, AxisSpec rightAxis) {
        if (this.leftAxis != leftAxis) leftTicks = null;
        if (this.rightAxis != rightAxis) rightTicks = null;
        this.leftAxis = leftAxis;
        this.rightAxis = rightAxis;
        return this;
    }

    public DualAxisHistoryChart setDataState(DataState state) {
        this.dataState = state == null ? DataState.NORMAL : state;
        return this;
    }

    public DualAxisHistoryChart setTimeStepUnit(String unit) {
        this.timeStepUnit = unit == null ? "m" : unit;
        return this;
    }

    /** Positions both series by their shared, ordered time values. The formatter receives elapsed time. */
    public DualAxisHistoryChart setTimeline(long[] times, LongFunction<String> formatElapsed) {
        this.sampleTimes = times == null ? new long[0] : times.clone();
        this.formatElapsed = formatElapsed;
        return this;
    }

    public DualAxisHistoryChart showTimelineTicks() {
        timelineTicks = true;
        return this;
    }

    public DualAxisHistoryChart setStateText(String emptyText, String emptyHint, String staleText) {
        this.emptyText = emptyText;
        this.emptyHint = emptyHint;
        this.staleText = staleText;
        return this;
    }

    public DualAxisHistoryChart setScrollScale(float scale) {
        scrollScale = scale > 1f && Float.isFinite(scale) ? scale : 1.25f;
        return this;
    }

    public void setZoom(float zoom) {
        this.zoom = Math.max(1.0f, Math.min(4.0f, zoom));
        panX = clampPan(panX, Math.max(40, getArea().width - 60));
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

    public int hoverIndex() {
        return hoverIndex;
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
            if (onInteract != null) onInteract.accept("reset");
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
        int plotW = Math.max(40, getArea().width - 60);
        panX = clampPan(panAtDragStart + dx, plotW);
        if (onInteract != null) {
            onInteract.accept(String.format(Locale.ROOT, "pan:%d@%.1fx", Math.round(panX), zoom));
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
        float factor = scrollDirection == UpOrDown.UP ? scrollScale : 1f / scrollScale;
        setZoom(zoom * factor);
        if (onInteract != null) {
            onInteract.accept(String.format(Locale.ROOT, "zoom:%.1fx", zoom));
        }
        return true;
    }

    @Override
    public Result onKeyPressed(char typedChar, int keyCode) {
        if (keyCode == 1 && dragging) {
            panX = panAtDragStart;
            dragging = false;
            if (onInteract != null) onInteract.accept("cancel");
            return Result.SUCCESS;
        }
        return Result.IGNORE;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 84 || h < 52) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        V7ModuleSkinAssets
            .drawChunkyFrame(0, 0, w, h, tk.outline, dragging ? tk.accentBright : tk.bevelLight, tk.chartBg);

        int n = leftAxis == null ? 0 : leftAxis.values.length;
        int rn = rightAxis == null ? 0 : rightAxis.values.length;
        int count = Math.max(n, rn);
        if (dataState == DataState.NO_DATA || count < 2) {
            hoverIndex = -1;
            String message = dataState == DataState.STALE ? staleText : emptyText;
            int offset = emptyHint.isEmpty() ? 5 : 8;
            UiBehaviors.drawFittedSingleLine(
                message,
                6,
                h / 2 - offset,
                w - 12,
                10,
                tk.textPrimary,
                !tk.light,
                Alignment.Center);
            if (!emptyHint.isEmpty()) {
                UiBehaviors.drawFittedSingleLine(
                    emptyHint,
                    6,
                    h / 2 + 3,
                    w - 12,
                    10,
                    tk.textMuted,
                    !tk.light,
                    Alignment.Center);
            }
            return;
        }

        boolean narrow = w < 250;
        boolean timed = timelineTicks && formatElapsed != null
            && sampleTimes.length == count
            && sampleTimes[count - 1] > sampleTimes[0];
        if (timed && leftAxis != null && leftTicks == null) leftTicks = scaleLabels(leftAxis);
        if (timed && rn >= 2 && rightTicks == null) rightTicks = scaleLabels(rightAxis);
        int standardMargin = narrow ? 28 : 34;
        int marginLimit = Math.max(standardMargin, (w - 40) / 2);
        int leftMargin = axisMargin(timed ? leftTicks : null, standardMargin, marginLimit);
        int rightMargin = rn >= 2 ? axisMargin(timed ? rightTicks : null, standardMargin, marginLimit) : 8;
        int topMargin = 14;
        int footerH = (narrow ? 22 : 13) + (timed ? 11 : 0);
        int bottomMargin = h - footerH - 3;

        int left = leftMargin;
        int right = Math.max(left + 24, w - rightMargin);
        int top = topMargin;
        int bottom = Math.max(top + 20, bottomMargin);
        int plotW = right - left;
        int plotH = bottom - top;

        // Top dual-axis legend strip
        int legX = 4;
        if (leftAxis != null) {
            GuiDraw.drawRect(legX, 4, 6, 5, tk.seriesPrimary);
            GuiDraw.drawBorderInsideXYWH(legX, 4, 6, 5, tk.outline);
            String lTag = leftAxis.label + (leftAxis.unit.isEmpty() ? "" : " (" + leftAxis.unit + ")");
            int lw = Math.min(
                w / 2 - 12,
                TextRenderer.getFontRenderer()
                    .getStringWidth(lTag) + 4);
            UiBehaviors.drawFittedSingleLine(
                lTag,
                legX + 8,
                2,
                Math.max(24, lw),
                9,
                tk.seriesPrimary,
                !tk.light,
                Alignment.CenterLeft);
        }
        if (rightAxis != null && rn >= 2) {
            String rTag = rightAxis.label + (rightAxis.unit.isEmpty() ? "" : " (" + rightAxis.unit + ")");
            int rw = Math.min(w / 2 - 16, Math.max(32, w / 2 - 18));
            int rx = w - rw - 12;
            GuiDraw.drawRect(w - 10, 4, 6, 5, tk.seriesSecondary);
            GuiDraw.drawBorderInsideXYWH(w - 10, 4, 6, 5, tk.outline);
            UiBehaviors.drawFittedSingleLine(rTag, rx, 2, rw, 9, tk.seriesSecondary, !tk.light, Alignment.CenterRight);
        }

        // Horizontal grid & left/right Y ticks
        for (int i = 0; i <= 2; i++) {
            double frac = i / 2.0;
            int yy = bottom - (int) Math.round(frac * plotH);
            for (int gx = left; gx < right; gx += 4) {
                GuiDraw.drawRect(gx, yy, 2, 1, tk.gridLine);
            }
            if (leftAxis != null) {
                String label = tickValue(leftAxis, timed ? leftTicks : null, i, left - 5);
                UiBehaviors.drawFittedSingleLine(
                    label,
                    2,
                    yy - 4,
                    left - 5,
                    9,
                    tk.seriesPrimary,
                    !tk.light,
                    Alignment.CenterRight,
                    false);
            }
            if (rightAxis != null && rn >= 2) {
                int width = w - right - 5;
                String label = tickValue(rightAxis, timed ? rightTicks : null, i, width);
                UiBehaviors.drawFittedSingleLine(
                    label,
                    right + 3,
                    yy - 4,
                    width,
                    9,
                    tk.seriesSecondary,
                    !tk.light,
                    Alignment.CenterLeft,
                    false);
            }
        }

        // Chunky 2px Left Y, Right Y, and Bottom X axes
        GuiDraw.drawRect(left, top, 2, plotH + 2, tk.axisLine);
        if (rightAxis != null && rn >= 2) {
            GuiDraw.drawRect(right, top, 2, plotH + 2, tk.axisLine);
        }
        GuiDraw.drawRect(left, bottom, plotW + 2, 2, tk.axisLine);
        if (timed) drawTimelineTicks(count, left, right, bottom, plotW, tk);

        int mx = context.getMouseX();
        int preferred = timed ? count - 1 : count * 2 / 3;
        int bestIdx = timed ? -1 : preferred;
        int bestDist = Integer.MAX_VALUE;
        int bestPx = left + plotW / 2;

        // Determine hover sample index on shared timestamp axis
        for (int i = 0; i < count; i++) {
            int px = sampleX(i, count, left, plotW);
            if (px >= left && px <= right) {
                int dist = isHovering() ? Math.abs(px - mx) : Math.abs(i - preferred);
                if (dist < bestDist) {
                    bestDist = dist;
                    bestIdx = i;
                    bestPx = px;
                }
            }
        }
        hoverIndex = bestIdx;

        // Draw Left Series (Stock) — chunky 2px pixel line
        int leftColor = dataState == DataState.STALE ? tk.textMuted : tk.seriesPrimary;
        if (leftAxis != null && n >= 2) {
            drawSeries(
                leftAxis,
                count,
                left,
                right,
                bottom,
                plotW,
                plotH,
                leftColor,
                bestIdx,
                bestPx,
                tk.outline,
                timed);
        }
        // Draw Right Series (Rate) — chunky 2px pixel line
        int rightColor = dataState == DataState.STALE ? tk.textDisabled : tk.seriesSecondary;
        if (rightAxis != null && rn >= 2) {
            drawSeries(
                rightAxis,
                count,
                left,
                right,
                bottom,
                plotW,
                plotH,
                rightColor,
                bestIdx,
                bestPx,
                tk.outline,
                timed);
        }

        // Vertical dashed shared-time probe cursor
        if (bestIdx >= 0) {
            for (int yy = top; yy < bottom; yy += 5) {
                GuiDraw.drawRect(bestPx, yy, 2, 3, Motion.withAlpha(tk.accentBright, 0.80f));
            }
        }

        // Stale warning banner
        if (dataState == DataState.STALE) {
            GuiDraw.drawRect(left + 3, top + 1, Math.max(8, plotW - 6), 10, 0xCC663E0A);
            UiBehaviors.drawFittedSingleLine(
                staleText,
                left + 5,
                top + 1,
                Math.max(8, plotW - 10),
                10,
                0xFFFFE082,
                true,
                Alignment.Center);
        }

        // Bottom dual readout bar
        String timeStr = timeLabel(count);
        String leftRead = axisReadout(leftAxis, timed ? leftTicks : null);
        String rightRead = axisReadout(rightAxis, timed ? rightTicks : null);
        String zoomTag = String.format(Locale.ROOT, timed ? "%.2fx" : "%.1fx", zoom);

        if (narrow) {
            String readings = (n >= 2 ? " | " + leftRead : "") + (rn >= 2 ? " | " + rightRead : "");
            UiBehaviors.drawFittedSingleLine(
                timeStr + readings,
                4,
                h - 22,
                w - 8,
                10,
                tk.textPrimary,
                !tk.light,
                Alignment.CenterLeft);
            UiBehaviors
                .drawFittedSingleLine(zoomTag, 4, h - 11, w - 8, 10, tk.textMuted, !tk.light, Alignment.CenterLeft);
        } else {
            String fullLine = timeStr + (n >= 2 ? "  " + leftAxis.label + ": " + leftRead : "")
                + (rn >= 2 ? "  |  " + rightAxis.label + ": " + rightRead : "")
                + "  ("
                + zoomTag
                + ")";
            UiBehaviors
                .drawFittedSingleLine(fullLine, 4, h - 12, w - 8, 10, tk.textPrimary, !tk.light, Alignment.CenterLeft);
        }
    }

    private void drawTimelineTicks(int count, int left, int right, int bottom, int plotW,
        V7ModuleSkinAssets.Tokens tk) {
        int originX = sampleX(0, count, left, plotW);
        int latestX = sampleX(count - 1, count, left, plotW);
        int visibleStart = Math.max(left, originX);
        int visibleEnd = Math.min(right, latestX);
        int visibleWidth = visibleEnd - visibleStart;
        if (visibleWidth < 24) return;

        int tickCount = visibleWidth >= 144 ? 3 : 2;
        for (int i = 0; i < tickCount; i++) {
            int x = visibleStart + visibleWidth * i / (tickCount - 1);
            GuiDraw.drawRect(x, bottom + 1, 1, 4, tk.axisLine);
            long elapsed = Math
                .round((sampleTimes[count - 1] - sampleTimes[0]) * ((latestX - x) / (double) (latestX - originX)));
            int labelWidth = Math.min(68, visibleWidth / tickCount);
            int start = i == 0 ? x : i == tickCount - 1 ? x - labelWidth : x - labelWidth / 2;
            Alignment alignment = i == 0 ? Alignment.CenterLeft
                : i == tickCount - 1 ? Alignment.CenterRight : Alignment.Center;
            UiBehaviors.drawFittedSingleLine(
                formatElapsed.apply(elapsed),
                start,
                bottom + 5,
                labelWidth,
                9,
                tk.textMuted,
                !tk.light,
                alignment);
        }
    }

    private int sampleX(int index, int count, int left, int plotW) {
        double frac = count <= 1 ? 0.0 : index / (double) (count - 1);
        if (sampleTimes.length == count && count > 1 && sampleTimes[count - 1] > sampleTimes[0]) {
            frac = (sampleTimes[index] - sampleTimes[0]) / (double) (sampleTimes[count - 1] - sampleTimes[0]);
        }
        float worldX = (float) (frac * plotW * zoom) - (plotW * (zoom - 1f)) * 0.5f + panX;
        return left + Math.round(worldX);
    }

    private String timeLabel(int count) {
        if (hoverIndex < 0) return "";
        if (sampleTimes.length == count && formatElapsed != null) {
            return formatElapsed.apply(Math.max(0L, sampleTimes[count - 1] - sampleTimes[hoverIndex]));
        }
        return "-" + (count - 1 - hoverIndex) + timeStepUnit;
    }

    private String axisReadout(AxisSpec axis, AxisTicks ticks) {
        if (axis == null || hoverIndex < 0
            || hoverIndex >= axis.values.length
            || !Double.isFinite(axis.values[hoverIndex])) return "--";
        double value = axis.values[hoverIndex];
        String number = ticks != null && ticks.adaptive && value == Math.rint(value)
            ? String.format(Locale.ROOT, "%,.0f", value)
            : compactNum(value);
        return number + (axis.unit.isEmpty() ? "" : " " + axis.unit);
    }

    private void drawSeries(AxisSpec axis, int count, int left, int right, int bottom, int plotW, int plotH, int color,
        int bestIdx, int bestPx, int outline, boolean clipAtEdges) {
        int prevX = Integer.MIN_VALUE;
        int prevY = -1;
        int bestPy = -1;
        int len = axis.values.length;
        for (int i = 0; i < len; i++) {
            if (!Double.isFinite(axis.values[i])) {
                prevX = Integer.MIN_VALUE;
                continue;
            }
            int px = sampleX(i, count, left, plotW);
            double norm = (axis.values[i] - axis.min) / (axis.max - axis.min);
            norm = Math.max(0.0, Math.min(1.0, norm));
            int py = bottom - 2 - (int) Math.round(norm * (plotH - 3));
            boolean visible = px >= left && px <= right;
            boolean previousVisible = prevX >= left && prevX <= right;
            if (previousVisible && visible) {
                V7ModuleSkinAssets.drawPixelLine(prevX, prevY, px, py, color, 2);
            } else if (clipAtEdges && prevX != Integer.MIN_VALUE && px > prevX && px >= left && prevX <= right) {
                int x0 = Math.max(prevX, left);
                int x1 = Math.min(px, right);
                float rise = (float) (py - prevY) / (px - prevX);
                V7ModuleSkinAssets.drawPixelLine(
                    x0,
                    prevY + Math.round((x0 - prevX) * rise),
                    x1,
                    prevY + Math.round((x1 - prevX) * rise),
                    color,
                    2);
            }
            if (visible && i == bestIdx) bestPy = py;
            prevX = px;
            prevY = py;
        }
        if (bestPy >= 0) {
            GuiDraw.drawRect(bestPx - 2, bestPy - 2, 6, 6, outline);
            GuiDraw.drawRect(bestPx - 1, bestPy - 1, 4, 4, color);
        }
    }

    private static int axisMargin(AxisTicks ticks, int minimum, int limit) {
        return ticks == null ? minimum : Math.max(minimum, Math.min(limit, ticks.width + 8));
    }

    private static String tickValue(AxisSpec axis, AxisTicks ticks, int index, int available) {
        if (ticks == null) return compactNum(axis.min + (axis.max - axis.min) * (index / 2.0));
        return index == 1 && ticks.adaptive && ticks.width + 2 > available ? "" : ticks.labels[index];
    }

    private static AxisTicks scaleLabels(AxisSpec axis) {
        double step = (axis.max - axis.min) / 2.0;
        double[] values = { axis.min, axis.min + step, axis.max };
        String[] shortLabels = { compactNum(values[0]), compactNum(values[1]), compactNum(values[2]) };
        if (!Double.isFinite(step) || step <= 0 || distinct(shortLabels)) return new AxisTicks(shortLabels, false);

        double largest = Math.max(Math.abs(axis.min), Math.abs(axis.max));
        double divisor = largest >= 1e9 ? 1e9 : largest >= 1e6 ? 1e6 : largest >= 1e4 ? 1e3 : 1.0;
        String suffix = divisor == 1e9 ? "G" : divisor == 1e6 ? "M" : divisor == 1e3 ? "k" : "";
        AxisTicks whole = new AxisTicks(labels(values, step, 1.0, ""), true);
        if (divisor == 1.0) return whole;
        AxisTicks scaled = new AxisTicks(labels(values, step, divisor, suffix), true);
        return distinct(scaled.labels) && scaled.width < whole.width ? scaled : whole;
    }

    private static String[] labels(double[] values, double step, double divisor, String suffix) {
        int places = Math.max(0, (int) Math.ceil(-Math.log10(step / divisor)));
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            labels[i] = BigDecimal.valueOf(values[i] / divisor)
                .setScale(places, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString() + suffix;
        }
        return labels;
    }

    private static int labelWidth(String[] labels) {
        int width = 0;
        for (String label : labels) width = Math.max(
            width,
            TextRenderer.getFontRenderer()
                .getStringWidth(label));
        return width;
    }

    private static boolean distinct(String[] labels) {
        return !labels[0].equals(labels[1]) && !labels[1].equals(labels[2]);
    }

    public static String compactNum(double v) {
        double abs = Math.abs(v);
        if (abs >= 1_000_000_000.0) return String.format(Locale.ROOT, "%.1fG", v / 1_000_000_000.0);
        if (abs >= 1_000_000.0) return String.format(Locale.ROOT, "%.1fM", v / 1_000_000.0);
        if (abs >= 10_000.0) return String.format(Locale.ROOT, "%.1fk", v / 1_000.0);
        if (Math.abs(v - Math.round(v)) < 0.05) return Long.toString(Math.round(v));
        return String.format(Locale.ROOT, "%.1f", v);
    }
}
