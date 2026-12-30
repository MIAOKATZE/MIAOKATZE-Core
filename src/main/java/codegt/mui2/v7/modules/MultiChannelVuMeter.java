// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code MultiChannelVuMeter} ("多通道粗颗粒像素电平柱／流体负载柱阵").
 *
 * <p>
 * Crunchy Minecraft-pixel segmented LED bargraph bank:
 * 1. Thick 4px pixel bricks separated by crisp 2px dark grooves (each lit brick shaded with
 * top-left specular bevel and bottom-right shade, zero thin hairline slices).
 * 2. Left-hand chunky pixel ruler scale ticks (100% / 50% / 0%) breaking monotonous symmetry.
 * 3. Outlined 3px white Peak-Hold pixel markers + channel labels & numeric readouts.
 */
public final class MultiChannelVuMeter extends Widget<MultiChannelVuMeter> {

    public static final class Channel {

        public final Supplier<String> label;
        public final Supplier<String> valueText;
        public final DoubleSupplier level;
        public final DoubleSupplier peak;
        public final int accentOverride;

        public Channel(Supplier<String> label, Supplier<String> valueText, DoubleSupplier level, DoubleSupplier peak,
            int accentOverride) {
            this.label = label == null ? () -> "" : label;
            this.valueText = valueText == null ? () -> "" : valueText;
            this.level = level == null ? () -> 0.0 : level;
            this.peak = peak;
            this.accentOverride = accentOverride;
        }
    }

    private final UiSkin.Context skin;
    private final List<Channel> channels = new ArrayList<Channel>();
    private Supplier<String> titleSupplier = () -> "";

    public MultiChannelVuMeter(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(146, 90);
    }

    public MultiChannelVuMeter title(Supplier<String> supplier) {
        this.titleSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public MultiChannelVuMeter addChannel(Supplier<String> label, Supplier<String> valueText, DoubleSupplier level,
        DoubleSupplier peak, int accentOverride) {
        channels.add(new Channel(label, valueText, level, peak, accentOverride));
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 64 || h < 50) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        PixelDigitRenderer.drawHardwareBezel(0, 0, w, h, skin, 0xFF0A0F14, tk.accentBright, false);

        String title = titleSupplier.get();
        int topY = 6;
        if (title != null && !title.isEmpty()) {
            GuiDraw.drawRect(7, 8, 3, 3, tk.accentBright);
            UiBehaviors.drawFittedSingleLine(title, 13, 5, w - 20, 9, 0xFFDCE6F2, false, Alignment.CenterLeft);
            for (int dx = 6; dx < w - 8; dx += 4) {
                GuiDraw.drawRect(dx, 15, 2, 1, 0xFF283748);
            }
            topY = 19;
        }

        int n = channels.size();
        if (n == 0) return;

        // Left-side chunky pixel ruler column (adds authentic hardware asymmetry!)
        boolean showRuler = w >= 120;
        int rulerW = showRuler ? 16 : 0;
        int padLeft = 7 + rulerW;
        int padRight = 7;
        int footH = 19;
        int barAreaH = Math.max(20, h - topY - footH - 6);
        int availW = Math.max(24, w - padLeft - padRight);
        int colW = Math.max(14, availW / n);
        int barW = Math.max(10, Math.min(22, colW - 6));

        // Left ruler spine + chunky graduation ticks (100% / 50% / 0%)
        if (showRuler) {
            int spineX = 7 + rulerW - 3;
            GuiDraw.drawRect(spineX, topY, 1, barAreaH, 0xFF2A3848);
            String[] marks = { "100", "50", "0" };
            int[] ys = { topY, topY + barAreaH / 2 - 4, topY + barAreaH - 8 };
            int[] ticks = { topY, topY + barAreaH / 2, topY + barAreaH - 1 };
            for (int m = 0; m < 3; m++) {
                GuiDraw.drawRect(spineX - 2, ticks[m], 4, 1, 0xFF5A7088);
                UiBehaviors
                    .drawFittedSingleLine(marks[m], 5, ys[m], rulerW - 4, 8, 0xFF6B8098, false, Alignment.CenterRight);
            }
        }

        // Dashed horizontal guide lines at 25%, 50%, 75%
        for (int t = 1; t <= 3; t++) {
            int gy = topY + barAreaH - (barAreaH * t) / 4;
            for (int dx = padLeft; dx < w - padRight; dx += 5) {
                GuiDraw.drawRect(dx, gy, 2, 1, 0x26FFFFFF);
            }
        }

        int segH = barAreaH >= 72 ? 4 : 3;
        int segGap = 2;
        int segs = Math.max(4, barAreaH / (segH + segGap));
        float timeSec = V8MotionClock.seconds();

        for (int i = 0; i < n; i++) {
            Channel ch = channels.get(i);
            int cx = padLeft + i * colW;
            int bx = cx + (colW - barW) / 2;

            // Recessed dark channel well behind each brick column
            GuiDraw.drawRect(bx - 1, topY - 1, barW + 2, barAreaH + 2, 0xFF06090D);
            GuiDraw.drawBorderInsideXYWH(bx - 1, topY - 1, barW + 2, barAreaH + 2, 0xFF1A2430);

            double rawLevel = Math.max(0.0, Math.min(1.0, ch.level.getAsDouble()));
            // Subtle living signal micro-ripple (±1.5%) when channel is active so VU columns breathe naturally
            double microRipple = rawLevel > 0.03 ? (0.015 * Math.sin(timeSec * 4.4 + i * 1.35)) : 0.0;
            double level = Math.max(0.0, Math.min(1.0, rawLevel + microRipple));
            double basePeak = ch.peak != null ? Math.max(level, Math.min(1.0, ch.peak.getAsDouble())) : -1.0;
            // Gentle Peak-Hold float ripple
            double peak = basePeak >= 0.0
                ? Math.max(level, Math.min(1.0, basePeak - 0.012 * (0.5 + 0.5 * Math.sin(timeSec * 1.9 + i * 0.8))))
                : -1.0;

            int litSegs = (int) Math.round(level * segs);
            int peakSeg = peak >= 0.0 ? Math.min(segs - 1, (int) Math.floor(peak * segs)) : -1;
            float redPulse = V8MotionClock.breath(1100L, 0.82f, 1.0f, i * 180L);

            for (int s = 0; s < segs; s++) {
                int sy = topY + barAreaH - (s + 1) * (segH + segGap) + segGap;
                if (sy < topY) break;
                double frac = (s + 1.0) / segs;
                int segCol;
                if (ch.accentOverride != 0 && frac < 0.85) {
                    segCol = ch.accentOverride;
                } else if (frac >= 0.82) {
                    segCol = PixelDigitRenderer.darken(0xFFFF4D48, redPulse);
                } else if (frac >= 0.60) {
                    segCol = 0xFFFFBE38;
                } else {
                    segCol = 0xFF42E68A;
                }

                if (s < litSegs) {
                    int hi = PixelDigitRenderer.brighten(segCol, 0.35f);
                    int lo = PixelDigitRenderer.darken(segCol, 0.68f);
                    GuiDraw.drawRect(bx, sy, barW, segH, segCol);
                    // 3D chunky pixel brick shading: bright top/left + dark bottom/right
                    GuiDraw.drawRect(bx, sy, barW, 1, hi);
                    GuiDraw.drawRect(bx, sy, 2, segH, hi);
                    GuiDraw.drawRect(bx, sy + segH - 1, barW, 1, lo);
                    GuiDraw.drawRect(bx + barW - 1, sy, 1, segH, lo);
                } else {
                    GuiDraw.drawRect(bx, sy, barW, segH, 0xFF141C25);
                    GuiDraw.drawRect(bx, sy + segH - 1, barW, 1, 0xFF0C1218);
                }
                if (s == peakSeg && peak > 0.02) {
                    GuiDraw.drawRect(bx - 1, sy, barW + 2, Math.min(3, segH), 0xFFF5FAFF);
                    GuiDraw.drawRect(bx, sy + Math.min(3, segH) - 1, barW, 1, 0xFFAEC4D8);
                }
            }

            if (litSegs > 0) {
                int litH = Math.min(barAreaH, litSegs * (segH + segGap));
                int glowCol = ch.accentOverride != 0 ? ch.accentOverride : 0xFF42E68A;
                V8HardwareShaders
                    .drawLampBloom(bx - 3, topY + barAreaH - litH - 2, barW + 6, litH + 4, glowCol, 0.32f, 2.0f);
            }

            // Channel label & compact numeric readout below bar
            int ly = topY + barAreaH + 3;
            UiBehaviors.drawFittedSingleLine(ch.label.get(), cx, ly, colW, 8, 0xFFA2B5CA, false, Alignment.Center);
            UiBehaviors.drawFittedSingleLine(
                ch.valueText.get(),
                cx,
                ly + 8,
                colW,
                8,
                ch.accentOverride != 0 ? PixelDigitRenderer.brighten(ch.accentOverride, 0.25f) : 0xFFE8F2FC,
                false,
                Alignment.Center);
        }
    }
}
