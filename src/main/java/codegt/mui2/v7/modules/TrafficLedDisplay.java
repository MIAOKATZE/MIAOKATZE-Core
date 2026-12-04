// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code TrafficLedDisplay} ("交通信号灯倒计时风格 LED 数显屏").
 *
 * <p>
 * Authentic street-intersection LED countdown board rendered in pure integer pixels:
 * deep hooded matte-black lamp cavity, full-grid unlit dark LED sockets visible behind active lamps,
 * chunky glowing dot-matrix numerals with bright pixel cores, and automatic 3-stage traffic-light
 * threshold coloring (Emerald Safe -> Amber Caution -> Crimson Critical with gentle slow pulse).
 */
public final class TrafficLedDisplay extends Widget<TrafficLedDisplay> {

    private final UiSkin.Context skin;
    private Supplier<String> valueSupplier = () -> "02:48";
    private Supplier<String> labelSupplier = () -> "";
    private DoubleSupplier severitySupplier = () -> 0.25; // 0..1: <0.55 green, <0.80 amber, >=0.80 red
    private IntSupplier customColorSupplier;
    private boolean reverseSeverity; // true for countdown where low ratio = red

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

    /** When true, low ratio (<=0.20) turns red and high ratio (>=0.50) stays green (countdown mode). */
    public TrafficLedDisplay countdownThresholds(boolean enable) {
        this.reverseSeverity = enable;
        return this;
    }

    public TrafficLedDisplay color(IntSupplier supplier) {
        this.customColorSupplier = supplier;
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 44 || h < 26) return;

        double sev = Math.max(0.0, Math.min(1.0, severitySupplier.getAsDouble()));
        boolean critical;
        int ledColor;
        if (customColorSupplier != null) {
            ledColor = customColorSupplier.getAsInt();
            critical = false;
        } else if (reverseSeverity) {
            critical = sev <= 0.20;
            ledColor = critical ? 0xFFFF3E3E : (sev <= 0.45 ? 0xFFFFB829 : 0xFF3BF078);
        } else {
            critical = sev >= 0.80;
            ledColor = critical ? 0xFFFF3E3E : (sev >= 0.55 ? 0xFFFFB829 : 0xFF3BF078);
        }

        // Gentle slow pulse on critical state (respects calm industrial pacing)
        if (critical && ((System.currentTimeMillis() / 900L) & 1L) == 1L) {
            ledColor = 0xFFD42C2C;
        }

        PixelDigitRenderer.drawHardwareBezel(0, 0, w, h, skin, 0xFF06080B, ledColor, true);

        int sx = 5;
        int sy = 5;
        int sw = w - 10;
        String label = labelSupplier.get();
        boolean hasLabel = label != null && !label.isEmpty() && h >= 40;
        int sh = h - 10 - (hasLabel ? 10 : 0);

        String text = valueSupplier.get();
        if (text == null) text = "";

        // Auto-fit dot size from 4 down to 1 so large traffic boards render BIG chunky intersection LEDs!
        int dot = 1;
        int gap = 1;
        int charGap = 1;
        int rightReserve = (sw >= 96 && sh >= 20) ? 12 : 4;
        for (int candidate = 4; candidate >= 1; candidate--) {
            int cg = candidate >= 2 ? candidate : 1;
            int candW = PixelDigitRenderer.measureDotMatrixWidth(text, candidate, gap, cg);
            int candH = PixelDigitRenderer.measureDotMatrixHeight(candidate, gap);
            if (candW <= sw - rightReserve - 6 && candH <= sh - 6) {
                dot = candidate;
                charGap = cg;
                break;
            }
        }

        // Background full-matrix dark unlit LED socket holes snapped to the exact active LED pitch!
        int step = dot + gap;
        int unlitSocket = 0xFF141921;
        int tw = PixelDigitRenderer.measureDotMatrixWidth(text, dot, gap, charGap);
        int th = PixelDigitRenderer.measureDotMatrixHeight(dot, gap);
        int ox = sx + Math.max(3, (sw - rightReserve - tw) / 2);
        int oy = sy + Math.max(2, (sh - th) / 2);

        int gridStartX = sx + 2 + ((ox - (sx + 2)) % step + step) % step;
        int gridStartY = sy + 2 + ((oy - (sy + 2)) % step + step) % step;
        for (int gy = gridStartY; gy + dot <= sy + sh - 1; gy += step) {
            for (int gx = gridStartX; gx + dot <= sx + sw - rightReserve; gx += step) {
                GuiDraw.drawRect(gx, gy, dot, dot, unlitSocket);
            }
        }

        // Additive pixel-quantized LED halo behind and over the illuminated intersection digits!
        V8HardwareShaders.drawLampBloom(ox - 10, oy - 8, tw + 20, th + 16, ledColor, 0.52f, 2.0f);
        PixelDigitRenderer.drawDotMatrixString(text, ox, oy, dot, gap, charGap, ledColor, unlitSocket, false);

        // Side traffic signal 3-dot status pips on wide boards
        if (sw >= 96 && sh >= 20) {
            int px = sx + sw - 5;
            int py = sy + (sh - 13) / 2;
            GuiDraw.drawRect(px, py, 3, 3, critical ? 0xFFFF4242 : 0xFF281214);
            GuiDraw.drawRect(px, py + 5, 3, 3, (!critical && ledColor == 0xFFFFB829) ? 0xFFFFB829 : 0xFF261E10);
            GuiDraw.drawRect(px, py + 10, 3, 3, (!critical && ledColor == 0xFF3BF078) ? 0xFF3BF078 : 0xFF102618);
            int litPy = critical ? py : (ledColor == 0xFFFFB829 ? py + 5 : py + 10);
            V8HardwareShaders.drawLampBloom(px - 4, litPy - 4, 11, 11, ledColor, 0.72f, 1.0f);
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
                PixelDigitRenderer.withAlpha(ledColor, 0xDD),
                false,
                Alignment.Center);
        }
    }
}
