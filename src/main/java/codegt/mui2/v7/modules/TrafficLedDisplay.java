// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widget.sizer.Area;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/** Hooded traffic countdown with continuous light-guide segments and a threshold signal. */
public final class TrafficLedDisplay extends Widget<TrafficLedDisplay> {

    private static final float SWEEP_MS = 170f;

    private final UiSkin.Context skin;
    private Supplier<String> valueSupplier = () -> "02:48";
    private Supplier<String> labelSupplier = () -> "";
    private DoubleSupplier severitySupplier = () -> 0.25;
    private IntSupplier customColorSupplier;
    private boolean reverseSeverity;

    private String lastText;
    private long changedAtMs = Long.MIN_VALUE;

    public TrafficLedDisplay(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(126, 48);
    }

    public TrafficLedDisplay value(Supplier<String> supplier) {
        this.valueSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public TrafficLedDisplay label(Supplier<String> supplier) {
        this.labelSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    /** Severity in [0, 1]. Default: <0.55 green, 0.55..0.80 amber, >=0.80 crimson. */
    public TrafficLedDisplay severity(DoubleSupplier supplier) {
        this.severitySupplier = supplier == null ? () -> 0.0 : supplier;
        return this;
    }

    /** Countdown mode turns red at 0.20 or less and amber up to 0.45. */
    public TrafficLedDisplay countdownThresholds(boolean enable) {
        this.reverseSeverity = enable;
        return this;
    }

    public TrafficLedDisplay color(IntSupplier supplier) {
        this.customColorSupplier = supplier;
        return this;
    }

    /** Optional helper for workbench replays to preview a deterministic mid-sweep frame. */
    public TrafficLedDisplay previewSweep(long elapsedMs) {
        String cur = valueSupplier.get();
        lastText = cur == null ? "" : cur;
        changedAtMs = V8MotionClock.nowMs() - Math.max(0L, elapsedMs);
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 20 || h < 12) return;
        boolean mini = h < 30 || w < 50;

        double sev = Math.max(0.0, Math.min(1.0, severitySupplier.getAsDouble()));
        boolean critical;
        boolean amber;
        int ledColor;
        if (customColorSupplier != null) {
            ledColor = customColorSupplier.getAsInt();
            critical = false;
            amber = false;
        } else if (reverseSeverity) {
            critical = sev <= 0.20;
            amber = !critical && sev <= 0.45;
            ledColor = critical ? 0xFFFF3E3E : (amber ? 0xFFFFB829 : 0xFF3BF078);
        } else {
            critical = sev >= 0.80;
            amber = !critical && sev >= 0.55;
            ledColor = critical ? 0xFFFF3E3E : (amber ? 0xFFFFB829 : 0xFF3BF078);
        }

        // Keep the critical value visible throughout its pulse.
        float critPulse = critical ? V8MotionClock.breath(1050L, 0.70f, 1.0f, 0L) : 1.0f;
        int activeLed = critical ? PixelDigitRenderer.darken(ledColor, critPulse) : ledColor;
        PixelDigitRenderer.drawHardwareBezel(0, 0, w, h, skin, 0xFF080D12, activeLed, true);

        int sx = mini ? 2 : 5;
        int sy = sx;
        int sw = w - 2 * sx;
        String label = labelSupplier.get();
        boolean hasLabel = label != null && !label.isEmpty() && h >= 40;
        int sh = h - 2 * sy - (hasLabel ? 10 : 0);

        String text = valueSupplier.get();
        if (text == null) text = "";
        if (lastText != null && !text.equals(lastText)) {
            changedAtMs = V8MotionClock.nowMs();
        }
        lastText = text;
        float sweep = changedAtMs == Long.MIN_VALUE ? 1f
            : V8MotionClock.clamp01(V8MotionClock.elapsedScaledMs(changedAtMs) / SWEEP_MS);

        boolean hasSignal = sw >= 96 && sh >= 24;
        int signalWidth = hasSignal ? 13 : 0;
        int pitch = DisplayPixelSurface.pitch(w, h);
        ReadoutText reading = ReadoutText.of(text, "");
        int gx = mini ? 2 : 4;
        int gy = mini ? 2 : 3;
        SegmentReadout.draw(
            SegmentReadout.Face.LED,
            mini ? reading.miniField() : reading,
            sx + gx,
            sy + gy,
            sw - signalWidth - 2 * gx,
            sh - 2 * gy,
            activeLed,
            sweep,
            pitch,
            new Area(sx + 2, sy + 2, sw - signalWidth - 4, sh - 3),
            paint -> DisplayPixelSurface.draw(sx, sy, sw, sh, pitch, () -> {
                GuiDraw.drawVerticalGradientRect(sx, sy, sw, sh, 0xFF141C24, 0xFF060A0E);
                paint.run();
            }));
        GuiDraw.drawRect(sx, sy, sw, 1, 0xFF010508);
        GuiDraw.drawRect(sx + 2, sy + 1, sw - 4, 1, 0xFF2D3640);
        GuiDraw.drawRect(sx + 1, sy + 2, 1, sh - 4, 0xFF1E2830);
        GuiDraw.drawRect(sx + sw - 2, sy + 2, 1, sh - 4, 0xFF111A21);
        GuiDraw.drawRect(sx + 2, sy + sh - 1, sw - 4, 1, 0xFF202B34);

        if (hasSignal) {
            drawSignal(sx + sw - 11, sy + (sh - 23) / 2, critical, amber, activeLed, critPulse);
        }

        if (hasLabel) {
            int ly = h - 13;
            GuiDraw.drawRect(sx, ly - 1, sw, 1, 0xFF1B212B);
            UiBehaviors.drawFittedSingleLine(
                label,
                sx + 2,
                ly,
                sw - 4,
                9,
                PixelDigitRenderer.brighten(activeLed, 0.30f),
                false,
                Alignment.Center);
        }
    }

    private static void drawSignal(int x, int y, boolean critical, boolean amber, int lit, float pulse) {
        PixelDigitRenderer.drawPixelBevelBox(x, y, 8, 23, 0xFF030608, 0xFF25303B, 0xFF1A2129, 0xFF0A0E12, false);
        int currentY = y + (critical ? 3 : amber ? 10 : 17);
        SegmentReadout.drawSignalHalo(x + 4, currentY + 2, 2f, lit, pulse);
        GuiDraw.drawCircle(x + 2, y + 3, 4, critical ? lit : 0xFF46282A, 10);
        GuiDraw.drawCircle(x + 2, y + 10, 4, amber ? lit : 0xFF463921, 10);
        GuiDraw.drawCircle(x + 2, y + 17, 4, !critical && !amber ? lit : 0xFF203A2F, 10);
        GuiDraw.drawCircle(x + 3, currentY + 0.5f, 1.8f, PixelDigitRenderer.brighten(lit, 0.7f), 8);
    }
}
