// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaoui.widget;

import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.fx.UiShaders;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.PixelDial;
import codegt.mui2.v7.modules.V7ModuleSkinAssets;
import codegt.mui2.v7.modules.V7ModuleSkinAssets.Tokens;

/**
 * V7 Chunky 2px-Quantized Minecraft Pixel-Art Instrument & Exotic Widget Library:
 * Every bezel, needle, tick, dial ring, 7-segment digit, HUD bracket & sight-glass uses bold chunky
 * 2px+ pixel strokes (zero spindly 1px CAD wireframes!) for authentic Minecraft pixel-art heft.
 */
public final class MiaoExotic {

    private MiaoExotic() {}

    // =========================================================================
    // 1. Chunky Pixel Analog Needle Voltmeter / VU Meter (粗像素模拟指针电压表)
    // =========================================================================
    public static final class MiaoVoltmeter extends Widget<MiaoVoltmeter> {

        private final UiSkin.Context skinCtx;
        private final String title;
        private final String unit;
        private final double maxVal;
        private final DoubleSupplier progressSupplier;
        private final Motion.AnimatedFloat anim;

        public MiaoVoltmeter(UiSkin.Context skinCtx, String title, String unit, double maxVal,
            DoubleSupplier progressSupplier) {
            this.skinCtx = skinCtx;
            this.title = title;
            this.unit = unit == null ? "kV" : unit;
            this.maxVal = maxVal;
            this.progressSupplier = progressSupplier;
            this.anim = new Motion.AnimatedFloat((float) progressSupplier.getAsDouble(), 85f);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            if (w < 44 || h < 34) return;

            double target = Math.max(0.0, Math.min(1.0, progressSupplier.getAsDouble()));
            anim.setTarget((float) target);
            float p = anim.sample();

            Tokens colors = instrumentColors(skin);
            drawChunkyBezel(0, 0, w, h, skin, colors);
            drawCornerScrews(3, 3, w - 6, h - 6, skin, colors);

            int winX = 5;
            int winY = 5;
            int winW = w - 10;
            int winH = Math.max(20, h - 20);
            boolean lightDial = lightFace(skin, colors);
            int dialBg = colors == null ? classicDial(skin, false) : colors.chartBg;
            int scaleInk = colors == null ? (lightDial ? 0xFF42260E : pal.textLabel()) : colors.axisLine;
            int dangerCol = colors == null ? 0xFFD93E30 : colors.statusError;

            GuiDraw.drawRect(winX, winY, winW, winH, dialBg);
            GuiDraw.drawBorderInsideXYWH(winX, winY, winW, winH, colors == null ? 0xFF0E1116 : colors.outline);
            GuiDraw.drawBorderInsideXYWH(winX + 1, winY + 1, winW - 2, winH - 2, 0x44000000);

            int cx = winX + winW / 2;
            int pivotY = winY + winH - 3;
            int radius = Math.max(12, Math.min(winW / 2 - 7, winH - 8));
            double startDeg = -144.0;
            double endDeg = -36.0;
            double spanDeg = endDeg - startDeg;

            // Bold chunky 2px-quantized curved scale band + thick crimson overload zone!
            int arcSteps = Math.max(28, radius * 2);
            for (int i = 0; i <= arcSteps; i++) {
                double f = i / (double) arcSteps;
                double rad = Math.toRadians(startDeg + spanDeg * f);
                boolean danger = f >= 0.74;
                int thickness = danger ? 4 : 2;
                int ax = (cx + (int) Math.round(Math.cos(rad) * radius)) & ~1;
                int ay = (pivotY + (int) Math.round(Math.sin(rad) * radius)) & ~1;
                GuiDraw.drawRect(ax, ay, thickness, thickness, danger ? dangerCol : scaleInk);
            }
            // Bold chunky 2px radial graduation ticks (major & minor)
            for (int i = 0; i <= 8; i++) {
                double f = i / 8.0;
                double rad = Math.toRadians(startDeg + spanDeg * f);
                boolean major = (i % 2 == 0);
                int rIn = radius - (major ? 6 : 3);
                int x0 = cx + (int) Math.round(Math.cos(rad) * rIn);
                int y0 = pivotY + (int) Math.round(Math.sin(rad) * rIn);
                int x1 = cx + (int) Math.round(Math.cos(rad) * (radius + 2));
                int y1 = pivotY + (int) Math.round(Math.sin(rad) * (radius + 2));
                drawChunkyPixelLine(x0, y0, x1, y1, f >= 0.74 ? dangerCol : scaleInk, 2);
            }

            // Engraved unit stamp on dial face
            if (winH >= 28) {
                UiBehaviors.drawFittedSingleLine(
                    unit,
                    winX + 4,
                    pivotY - Math.max(13, radius / 2 + 2),
                    winW - 8,
                    9,
                    Motion.withAlpha(scaleInk, 0.85f),
                    false,
                    Alignment.Center);
            }

            // Chunky 2px pixel needle with bold 2px drop shadow!
            double microJitter = Math.sin(UiClock.seconds() * 7.0) * 0.005;
            double nFrac = Math.max(0.0, Math.min(1.0, p + microJitter));
            double nRad = Math.toRadians(startDeg + spanDeg * nFrac);
            int nx = cx + (int) Math.round(Math.cos(nRad) * (radius - 1));
            int ny = pivotY + (int) Math.round(Math.sin(nRad) * (radius - 1));
            drawChunkyPixelLine(cx + 2, pivotY - 1, nx + 2, ny + 1, 0x44000000, 2);
            int needleCol = colors == null ? (lightDial ? 0xFFC82A1E : pal.progressHighlight()) : colors.accent;
            if (nFrac >= 0.74) needleCol = colors == null ? 0xFFFF4638 : colors.statusError;
            drawChunkyPixelLine(cx, pivotY - 1, nx, ny, needleCol, 2);

            // Chunky 14x7 beveled 3D metallic pivot housing at bottom of glass
            int hub = colors == null ? (lightDial ? 0xFFC28C32 : 0xFF5D6D7E) : colors.bevelLight;
            GuiDraw.drawRect(cx - 7, pivotY - 5, 14, 6, colors == null ? 0xFF14181E : colors.outline);
            GuiDraw.drawRect(cx - 5, pivotY - 4, 10, 5, hub);
            GuiDraw.drawRect(cx - 4, pivotY - 4, 6, 2, 0xCCFFFFFF);

            // Chunky diagonal glass glare bar across top-left
            drawChunkyGlassGlare(winX + 3, winY + 3, winW - 6, winH - 6);

            // Bottom recessed nameplate strip
            int botY = winY + winH + 2;
            int botH = Math.max(10, h - botY - 2);
            GuiDraw.drawRect(winX, botY, winW, botH, colors == null ? 0x38000000 : colors.chartBg);
            String valStr = String.format("%.1f%s", p * maxVal, unit);
            UiBehaviors.drawFittedSingleLine(
                title,
                winX + 3,
                botY,
                winW / 2 - 2,
                botH,
                pal.textLabel(),
                pal.textShadowOnSurface(),
                Alignment.CenterLeft,
                false);
            UiBehaviors.drawFittedSingleLine(
                valStr,
                winX + winW / 2,
                botY,
                winW / 2 - 3,
                botH,
                nFrac >= 0.74 ? pal.statusError() : pal.textTitle(),
                pal.textShadowOnSurface(),
                Alignment.CenterRight);
        }
    }

    // =========================================================================
    // 2. Chunky Pixel Mechanical Speedometer / Pressure Gauge (粗像素圆形压力表)
    // =========================================================================
    public static final class MiaoSpeedPressureDial extends Widget<MiaoSpeedPressureDial> {

        private final UiSkin.Context skinCtx;
        private final String title;
        private final String unit;
        private final double maxVal;
        private final DoubleSupplier progressSupplier;
        private final Motion.AnimatedFloat anim;

        public MiaoSpeedPressureDial(UiSkin.Context skinCtx, String title, String unit, double maxVal,
            DoubleSupplier progressSupplier) {
            this.skinCtx = skinCtx;
            this.title = title;
            this.unit = unit == null ? "bar" : unit;
            this.maxVal = maxVal;
            this.progressSupplier = progressSupplier;
            this.anim = new Motion.AnimatedFloat((float) progressSupplier.getAsDouble(), 85f);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            if (w < 28 || h < 28) return;

            double target = Math.max(0.0, Math.min(1.0, progressSupplier.getAsDouble()));
            anim.setTarget((float) target);
            float p = anim.sample();

            int footerH = (title != null && !title.isEmpty()) ? 11 : 0;
            int plateSz = Math.min(Math.min(w - 2, h - footerH - 2), 88) & ~1;
            int px = (w - plateSz) / 2;
            int py = Math.max(0, (h - footerH - plateSz) / 2);

            Tokens colors = instrumentColors(skin);
            drawChunkyBezel(px, py, plateSz, plateSz, skin, colors);
            drawCornerScrews(px + 3, py + 3, plateSz - 6, plateSz - 6, skin, colors);

            int cx = px + plateSz / 2;
            int cy = py + plateSz / 2;
            int outerR = Math.max(16, plateSz / 2 - 4);
            int innerR = outerR - 4;

            boolean lightDial = lightFace(skin, colors);
            int bezelHi = colors == null ? (lightDial ? 0xFFF2D28B : 0xFF94AAC0) : colors.bevelLight;
            int bezelLo = colors == null ? (lightDial ? 0xFF6B4214 : 0xFF283440) : colors.bevelDark;
            int dialFace = colors == null ? classicDial(skin, true) : colors.chartBg;
            int tickCol = colors == null ? (lightDial ? 0xFF42260E : pal.textLabel()) : colors.axisLine;
            int arcCol = colors == null ? pal.progressA() : colors.seriesPrimary;
            int warnCol = colors == null ? 0xFFE8A428 : colors.statusWarn;
            int dangerCol = colors == null ? 0xFFD93E30 : colors.statusError;

            // Chunky 2px-quantized pixel-circle metallic bezel & recessed dial face!
            drawChunkyPixelDisc(cx, cy, outerR + 2, colors == null ? 0xFF0E1116 : colors.outline, 2);
            drawChunkyBeveledRing(cx, cy, outerR, innerR, bezelHi, bezelLo, 2);
            drawChunkyPixelDisc(cx, cy, innerR, dialFace, 2);

            // 250° sweep scale with chunky 3px redline zone & 2px active arc
            double startDeg = 145.0;
            double sweepDeg = 250.0;
            int tickOuter = innerR - 2;
            int arcR = innerR - 4;

            int steps = Math.max(32, innerR * 2);
            for (int i = 0; i <= steps; i++) {
                double f = i / (double) steps;
                double rad = Math.toRadians(startDeg + sweepDeg * f);
                int ax = (cx + (int) Math.round(Math.cos(rad) * arcR)) & ~1;
                int ay = (cy + (int) Math.round(Math.sin(rad) * arcR)) & ~1;
                if (f >= 0.76) {
                    GuiDraw.drawRect(ax, ay, 3, 3, dangerCol);
                } else if (f <= p) {
                    int col = f >= 0.60 ? warnCol : arcCol;
                    GuiDraw.drawRect(ax, ay, 2, 2, col);
                }
            }

            // 9 bold chunky 2px radial tick blocks
            for (int i = 0; i <= 8; i++) {
                double f = i / 8.0;
                double rad = Math.toRadians(startDeg + sweepDeg * f);
                boolean major = (i % 2 == 0);
                int r0 = tickOuter - (major ? 5 : 3);
                int x0 = cx + (int) Math.round(Math.cos(rad) * r0);
                int y0 = cy + (int) Math.round(Math.sin(rad) * r0);
                int x1 = cx + (int) Math.round(Math.cos(rad) * tickOuter);
                int y1 = cy + (int) Math.round(Math.sin(rad) * tickOuter);
                int tick = f >= 0.76 ? (colors == null ? 0xFFE04032 : dangerCol) : tickCol;
                drawChunkyPixelLine(x0, y0, x1, y1, tick, 2);
            }

            // Bold 2px-framed dark digital odometer sub-window
            String odoText = Math.round(p * maxVal) + unit;
            int digitWidth = com.cleanroommc.modularui.drawable.text.TextRenderer.getFontRenderer()
                .getStringWidth(odoText);
            int odoW = Math.min(w - 4, Math.max(digitWidth + 4, Math.max(22, Math.min(36, innerR * 2 - 4))));
            int odoH = innerR >= 22 ? 10 : 8;
            int odoX = cx - odoW / 2;
            int odoY = cy + Math.max(4, innerR / 2 - 3);
            int reading = colors == null ? 0xFFEAF6FF : readoutInk(colors);
            int warning = colors == null || colors.light ? 0xFFFF7A6A : colors.statusError;
            GuiDraw.drawRect(odoX, odoY, odoW, odoH, colors == null ? 0xFF0C1016 : readoutBg(colors));
            GuiDraw.drawBorderInsideXYWH(odoX, odoY, odoW, odoH, colors == null ? 0xFF5A6B7A : colors.bevelLight);
            UiBehaviors.drawFittedSingleLine(
                odoText,
                odoX + 1,
                odoY,
                odoW - 2,
                odoH,
                p >= 0.76f ? warning : reading,
                false,
                Alignment.Center);

            // Chunky 2px pixel needle with counterweight tail & bold drop shadow!
            double nRad = Math.toRadians(startDeg + sweepDeg * p);
            int tipX = cx + (int) Math.round(Math.cos(nRad) * (innerR - 4));
            int tipY = cy + (int) Math.round(Math.sin(nRad) * (innerR - 4));
            int tailX = cx - (int) Math.round(Math.cos(nRad) * 5);
            int tailY = cy - (int) Math.round(Math.sin(nRad) * 5);
            drawChunkyPixelLine(tailX + 2, tailY + 2, tipX + 2, tipY + 2, 0x44000000, 2);
            int needleCol = colors == null ? (skin.style() == UiSkin.SkinStyle.SCIFI ? 0xFFE8F4FB : 0xFFE63D2E)
                : (p >= 0.76f ? colors.statusError : colors.accent);
            drawChunkyPixelLine(tailX, tailY, tipX, tipY, needleCol, 2);

            // Chunky 7x7 3D metallic center hub cap
            int hub = colors == null ? (lightDial ? 0xFFD99A2E : 0xFF9CB2C4) : colors.accent;
            GuiDraw.drawRect(cx - 3, cy - 3, 7, 7, colors == null ? 0xFF14181E : colors.outline);
            GuiDraw.drawRect(cx - 2, cy - 2, 5, 5, hub);
            GuiDraw.drawRect(cx - 2, cy - 2, 2, 2, 0xEEFFFFFF);

            // Chunky glass specular highlight
            GuiDraw.drawRect(cx - innerR / 2, cy - innerR / 2, 4, 2, 0x55FFFFFF);
            GuiDraw.drawRect(cx - innerR / 2 - 2, cy - innerR / 2 + 2, 2, 2, 0x33FFFFFF);

            if (footerH > 0) {
                UiBehaviors.drawFittedSingleLine(
                    title,
                    2,
                    h - footerH,
                    w - 4,
                    footerH,
                    pal.textLabel(),
                    pal.textShadowOnSurface(),
                    Alignment.Center);
            }
        }
    }

    // =========================================================================
    // 3. Chunky Big-Digit 7-Segment Electronic Cluster + Tall VU Bar (粗像素电子仪)
    // =========================================================================
    public static final class MiaoDigitalCluster extends Widget<MiaoDigitalCluster> {

        private final UiSkin.Context skinCtx;
        private final String title;
        private final String unit;
        private final double maxVal;
        private final DoubleSupplier progressSupplier;
        private final Motion.AnimatedFloat anim;

        public MiaoDigitalCluster(UiSkin.Context skinCtx, String title, String unit, double maxVal,
            DoubleSupplier progressSupplier) {
            this.skinCtx = skinCtx;
            this.title = title;
            this.unit = unit == null ? "EU" : unit;
            this.maxVal = maxVal;
            this.progressSupplier = progressSupplier;
            this.anim = new Motion.AnimatedFloat((float) progressSupplier.getAsDouble(), 85f);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            if (w < 54 || h < 36) return;

            double target = Math.max(0.0, Math.min(1.0, progressSupplier.getAsDouble()));
            anim.setTarget((float) target);
            float p = anim.sample();
            float t = UiClock.seconds();

            Tokens colors = instrumentColors(skin);
            drawChunkyBezel(0, 0, w, h, skin, colors);
            drawCornerScrews(3, 3, w - 6, h - 6, skin, colors);

            int sx = 5;
            int sy = 5;
            int sw = w - 10;
            int sh = Math.max(22, h - 19);
            int screenBg = colors == null ? classicScreen(skin, false) : readoutBg(colors);
            int ledCol = colors == null ? classicLed(skin, false) : readoutInk(colors);
            int ghostCol = Motion.withAlpha(ledCol, 0.065f);

            GuiDraw.drawRect(sx, sy, sw, sh, screenBg);
            GuiDraw.drawBorderInsideXYWH(sx, sy, sw, sh, colors == null ? 0xFF0A0D10 : colors.outline);
            GuiDraw.drawBorderInsideXYWH(sx + 1, sy + 1, sw - 2, sh - 2, 0x33000000);
            for (int y = sy + 2; y < sy + sh - 2; y += 3) {
                GuiDraw.drawRect(sx + 2, y, sw - 4, 1, 0x18000000);
            }

            // Chunky framed 5x4 status LEDs on top-right
            boolean hiWarn = p >= 0.78f && (((int) Math.floor(t * 1.15f)) & 1) == 0;
            drawChunkyLed(sx + sw - 22, sy + 3, 5, 4, 0xFF5AE880);
            drawChunkyLed(sx + sw - 15, sy + 3, 5, 4, p > 0.2f ? ledCol : 0xFF28303A);
            drawChunkyLed(sx + sw - 8, sy + 3, 5, 4, hiWarn ? 0xFFFF5242 : 0xFF3A1D1B);

            // Bold dynamically-scaled chunky 7-segment pixel LED digits (scales up to 3x on 1080p!)
            double val = p * maxVal;
            String digits = (maxVal >= 100.0) ? String.format("%03d", Math.round(val)) : String.format("%04.1f", val);
            int dScale = (sw >= 120 && sh >= 54) ? 3 : ((sw >= 78 && sh >= 32) ? 2 : 1);
            int dw = 5 * dScale;
            int dh = 9 * dScale;
            int gap = 2 * dScale;
            int totalW = 0;
            for (int i = 0; i < digits.length(); i++) {
                totalW += (digits.charAt(i) == '.' ? (2 * dScale) : dw) + (i < digits.length() - 1 ? gap : 0);
            }
            int unitW = 20;
            int vuH = sh >= 50 ? 9 : 6;
            int startX = sx + Math.max(5, (sw - totalW - unitW) / 2);
            int digitY = sy + Math.max(4, (sh - vuH - 6 - dh) / 2);

            int curX = startX;
            for (int i = 0; i < digits.length(); i++) {
                char ch = digits.charAt(i);
                if (ch == '.') {
                    GuiDraw.drawRect(curX, digitY + dh - dScale, dScale, dScale, ledCol);
                    curX += 2 * dScale + gap;
                } else {
                    drawSevenSegDigit(curX, digitY, dScale, ch, ledCol, ghostCol);
                    curX += dw + gap;
                }
            }
            UiBehaviors.drawFittedSingleLine(
                unit,
                curX + 2,
                digitY + Math.max(0, dh - 10),
                Math.max(14, sx + sw - curX - 4),
                10,
                Motion.withAlpha(ledCol, 0.88f),
                false,
                Alignment.CenterLeft);

            // Chunky tall segmented Peak-Hold VU / RPM block bar!
            int vuY = sy + sh - vuH - 3;
            int vuW = sw - 8;
            int blockPitch = sw >= 120 ? 7 : 6;
            int segs = Math.max(10, vuW / blockPitch);
            int segW = Math.max(3, (vuW - 2 * (segs - 1)) / segs);
            int litSegs = Math.round(segs * p);
            int peakSeg = Math.min(segs - 1, litSegs + (p > 0.1f ? 1 : 0));
            for (int i = 0; i < segs; i++) {
                int bx = sx + 4 + i * (segW + 2);
                if (bx + segW > sx + sw - 4) break;
                float f = i / (float) Math.max(1, segs - 1);
                int col = f < 0.60f ? 0xFF56DC80 : (f < 0.80f ? 0xFFF0BC3E : 0xFFE84C3C);
                if (i < litSegs) {
                    GuiDraw.drawRect(bx, vuY, segW, vuH, col);
                    GuiDraw.drawRect(bx, vuY, segW, 2, 0x66FFFFFF);
                } else if (i == peakSeg && p > 0.05f) {
                    GuiDraw.drawRect(bx, vuY, segW, vuH, 0xEEF4FAFF);
                } else {
                    GuiDraw.drawRect(bx, vuY, segW, vuH, Motion.withAlpha(col, 0.16f));
                }
            }

            int botY = sy + sh + 2;
            int botH = Math.max(10, h - botY - 2);
            UiBehaviors.drawFittedSingleLine(
                title,
                sx,
                botY,
                sw,
                botH,
                pal.textLabel(),
                pal.textShadowOnSurface(),
                Alignment.Center);
        }
    }

    // =========================================================================
    // 4. Chunky Pixel Tactical / Sci-Fi HUD Display (粗像素战术 HUD 抬头仪)
    // =========================================================================
    public static final class MiaoHudDisplay extends Widget<MiaoHudDisplay> {

        private final UiSkin.Context skinCtx;
        private final String title;
        private final DoubleSupplier progressSupplier;
        private final Motion.AnimatedFloat anim;

        public MiaoHudDisplay(UiSkin.Context skinCtx, String title, DoubleSupplier progressSupplier) {
            this.skinCtx = skinCtx;
            this.title = title;
            this.progressSupplier = progressSupplier;
            this.anim = new Motion.AnimatedFloat((float) progressSupplier.getAsDouble(), 85f);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            if (w < 54 || h < 42) return;

            double target = Math.max(0.0, Math.min(1.0, progressSupplier.getAsDouble()));
            anim.setTarget((float) target);
            float p = anim.sample();
            float t = UiClock.seconds();

            int footerH = (title != null && !title.isEmpty()) ? 11 : 0;
            int vh = h - footerH - 2;

            Tokens colors = instrumentColors(skin);
            int hudBg = colors == null ? classicScreen(skin, true) : readoutBg(colors);
            int hudFg = colors == null ? classicLed(skin, true) : readoutInk(colors);
            int hudSoft = Motion.withAlpha(hudFg, 0.44f);
            int hudDim = Motion.withAlpha(hudFg, 0.20f);

            GuiDraw.drawRect(0, 0, w, vh, colors == null ? 0xFF0E1218 : colors.outline);
            GuiDraw.drawRect(2, 2, w - 4, vh - 4, hudBg);
            GuiDraw.drawBorderInsideXYWH(2, 2, w - 4, vh - 4, hudSoft);

            // Chunky 2x2 HUD pixel dot grid
            for (int gy = 10; gy < vh - 8; gy += 10) {
                for (int gx = 12; gx < w - 10; gx += 12) {
                    GuiDraw.drawRect(gx, gy, 2, 2, hudDim);
                }
            }

            // Bold 2px-thick iconic pixel corner framing brackets [ ]
            int bLen = 9;
            GuiDraw.drawRect(4, 4, bLen, 2, hudFg);
            GuiDraw.drawRect(4, 4, 2, bLen, hudFg);
            GuiDraw.drawRect(w - 4 - bLen, 4, bLen, 2, hudFg);
            GuiDraw.drawRect(w - 6, 4, 2, bLen, hudFg);
            GuiDraw.drawRect(4, vh - 6, bLen, 2, hudFg);
            GuiDraw.drawRect(4, vh - 4 - bLen, 2, bLen, hudFg);
            GuiDraw.drawRect(w - 4 - bLen, vh - 6, bLen, 2, hudFg);
            GuiDraw.drawRect(w - 6, vh - 4 - bLen, 2, bLen, hudFg);

            // Bold 2px left scrolling altitude/thrust ladder tape + chunky 5x5 caret
            int tapeTop = 12;
            int tapeBot = vh - 12;
            int tapeH = Math.max(12, tapeBot - tapeTop);
            int leftX = 12;
            GuiDraw.drawRect(leftX, tapeTop, 2, tapeH, hudSoft);
            int scrollOff = ((int) Math.floor((t * 4.0f) % 6.0f)) & ~1;
            for (int y = tapeTop + scrollOff; y < tapeBot - 1; y += 6) {
                boolean major = ((y - tapeTop) % 12) < 6;
                int tw = major ? 6 : 3;
                GuiDraw.drawRect(leftX - tw, y, tw, 2, hudFg);
            }
            int caretY = tapeBot - Math.round(tapeH * p);
            GuiDraw.drawRect(leftX + 2, caretY - 2, 5, 5, hudFg);
            GuiDraw.drawRect(leftX + 4, caretY - 1, 2, 2, 0xFFFFFFFF);

            // Chunky 6px-wide right segmented flux bar
            int rightX = w - 15;
            GuiDraw.drawRect(rightX, tapeTop, 6, tapeH, hudDim);
            int fillH = Math.round(tapeH * p);
            for (int dy = 0; dy < fillH; dy += 4) {
                int segY = tapeBot - dy - 3;
                if (segY >= tapeTop) {
                    GuiDraw.drawRect(rightX + 1, segY, 4, 3, hudFg);
                }
            }

            // Chunky 2px dashed circular HUD lock-on reticle + bold cardinal ticks + artificial horizon!
            int cx = w / 2;
            int cy = vh / 2 + 1;
            int retR = Math.max(10, Math.min(20, Math.min(w / 2 - 22, vh / 2 - 10)));
            drawChunkyDashedCircle(cx, cy, retR, hudSoft, 2);

            // Bold 2px cardinal crosshair bars
            GuiDraw.drawRect(cx - retR - 6, cy - 1, 6, 2, hudFg);
            GuiDraw.drawRect(cx + retR + 1, cy - 1, 6, 2, hudFg);
            GuiDraw.drawRect(cx - 1, cy - retR - 6, 2, 6, hudFg);
            GuiDraw.drawRect(cx - 1, cy + retR + 1, 2, 6, hudFg);

            // Bold 2px banking artificial horizon wings + chunky 5x5 center lock square
            int pitchOff = ((int) Math.round(Math.sin(t * 1.3f) * 2.0)) & ~1;
            int hSpan = Math.max(6, retR - 4);
            GuiDraw.drawRect(cx - hSpan, cy + pitchOff - 1, hSpan - 4, 2, hudFg);
            GuiDraw.drawRect(cx + 5, cy + pitchOff - 1, hSpan - 4, 2, hudFg);
            GuiDraw.drawRect(cx - 2, cy - 2, 5, 5, hudSoft);
            GuiDraw.drawRect(cx - 1, cy - 1, 3, 3, 0xFFFFFFFF);

            int hdg = (int) Math.round((p * 360.0) % 360.0);
            UiBehaviors.drawFittedSingleLine(
                String.format("HDG %03d", hdg),
                8,
                4,
                w / 2 - 8,
                9,
                hudFg,
                false,
                Alignment.CenterLeft,
                false);
            boolean lockOn = p >= 0.50f;
            UiBehaviors.drawFittedSingleLine(
                lockOn ? "LOCK" : "SCAN",
                w / 2,
                4,
                w / 2 - 8,
                9,
                lockOn ? 0xFF72F0A0 : hudFg,
                false,
                Alignment.CenterRight);
            UiBehaviors.drawFittedSingleLine(
                "PWR " + Math.round(p * 100) + "%",
                14,
                vh - 11,
                w - 28,
                9,
                hudFg,
                false,
                Alignment.Center);

            if (footerH > 0) {
                UiBehaviors.drawFittedSingleLine(
                    title,
                    2,
                    h - footerH,
                    w - 4,
                    footerH,
                    pal.textLabel(),
                    pal.textShadowOnSurface(),
                    Alignment.Center);
            }
        }
    }

    /** Backwards-compatible alias pointing to MiaoSpeedPressureDial. */
    public static final class MiaoArcGauge extends Widget<MiaoArcGauge> {

        public enum ArcMode {
            HORSESHOE_270,
            SEMI_ARC_180,
            FULL_RING_360
        }

        private final MiaoSpeedPressureDial delegate;

        public MiaoArcGauge(UiSkin.Context skinCtx, String title, String unit, ArcMode mode, boolean showNeedle,
            DoubleSupplier progressSupplier) {
            this.delegate = new MiaoSpeedPressureDial(skinCtx, title, unit, 100.0, progressSupplier);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            delegate.getArea().width = getArea().width;
            delegate.getArea().height = getArea().height;
            delegate.draw(context, widgetThemeEntry);
        }
    }

    // =========================================================================
    // 5. Chunky Heavy Bolted Industrial Sight-Glass Tank (粗像素液位视镜)
    // =========================================================================
    public static final class MiaoFluidTank extends Widget<MiaoFluidTank> {

        private final UiSkin.Context skinCtx;
        private final String label;
        private final int fluidBase;
        private final int fluidAccent;
        private final DoubleSupplier levelSupplier;
        private final Motion.AnimatedFloat anim;

        public MiaoFluidTank(UiSkin.Context skinCtx, String label, int fluidBase, int fluidAccent,
            DoubleSupplier levelSupplier) {
            this.skinCtx = skinCtx;
            this.label = label;
            this.fluidBase = fluidBase;
            this.fluidAccent = fluidAccent;
            this.levelSupplier = levelSupplier;
            this.anim = new Motion.AnimatedFloat((float) levelSupplier.getAsDouble(), 85f);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            double target = Math.max(0.0, Math.min(1.0, levelSupplier.getAsDouble()));
            anim.setTarget((float) target);
            float lvl = anim.sample();

            int labelH = (label != null && !label.isEmpty()) ? 11 : 0;
            int tankW = Math.min(w - 2, 36) & ~1;
            int tankH = Math.min(Math.max(42, h - labelH - 3), 112);
            int tx = (w - tankW) / 2;
            int ty = Math.max(1, (h - labelH - 2 - tankH) / 2);

            int capH = 8;
            int bodyY = ty + capH;
            int bodyH = Math.max(22, tankH - capH * 2);

            // Chunky bolted flanges
            Tokens colors = instrumentColors(skin);
            drawChunkyBezel(tx, ty, tankW, capH, skin, colors);
            drawChunkyBezel(tx, ty + tankH - capH, tankW, capH, skin, colors);
            int boltCol = colors == null ? (lightFace(skin, null) ? 0xFFFFE69A : 0xFFA2B8C8) : colors.accent;
            GuiDraw.drawRect(tx + 3, ty + 3, 3, 2, boltCol);
            GuiDraw.drawRect(tx + tankW - 6, ty + 3, 3, 2, boltCol);
            GuiDraw.drawRect(tx + 3, ty + tankH - capH + 3, 3, 2, boltCol);
            GuiDraw.drawRect(tx + tankW - 6, ty + tankH - capH + 3, 3, 2, boltCol);

            // Chunky 2px-bordered recessed sight-glass tube
            int tubeX = tx + 2;
            int tubeW = tankW - 4;
            GuiDraw.drawRect(tubeX, bodyY, tubeW, bodyH, colors == null ? 0xFF12181F : readoutBg(colors));
            GuiDraw.drawBorderInsideXYWH(tubeX, bodyY, tubeW, bodyH, colors == null ? 0xFF0A0D10 : colors.outline);
            GuiDraw.drawBorderInsideXYWH(tubeX + 1, bodyY + 1, tubeW - 2, bodyH - 2, 0x44000000);

            int innerW = Math.max(4, tubeW - 4);
            int innerH = Math.max(4, bodyH - 4);
            int fillH = Math.round(innerH * lvl);
            float t = UiClock.seconds();
            int scrollY = (int) Math.floor(t * 4.5f);
            if (fillH > 0) {
                int fillY = bodyY + 2 + (innerH - fillH);
                GuiDraw.drawRect(tubeX + 2, fillY, innerW, fillH, fluidBase);
                for (int py = 0; py < fillH; py += 4) {
                    int rowH = Math.min(4, fillH - py);
                    for (int px = 0; px < innerW; px += 4) {
                        int colW = Math.min(4, innerW - px);
                        if (((px / 4 + (py + scrollY) / 4) & 1) == 0) {
                            GuiDraw.drawRect(tubeX + 2 + px, fillY + py, colW, rowH, fluidAccent);
                        }
                    }
                }
                for (int b = 0; b < 3; b++) {
                    float life = (t * 0.42f + b * 0.33f) % 1.0f;
                    int by = fillY + fillH - 3 - (int) Math.floor(life * Math.max(2, fillH - 5));
                    int bx = tubeX + 3 + ((b * 7) % Math.max(3, innerW - 6));
                    if (by > fillY + 2) GuiDraw.drawRect(bx, by, 3, 3, 0x88FFFFFF);
                }
                for (int wx = 0; wx < innerW; wx += 4) {
                    int step = ((int) Math.floor(t * 3.2f + wx) & 1);
                    GuiDraw.drawRect(
                        tubeX + 2 + wx,
                        Math.max(bodyY + 2, fillY - step),
                        Math.min(4, innerW - wx),
                        2,
                        0xEEFFFFFF);
                }
            }

            // Bold 2px horizontal reinforcing bands + graduated sight-glass tick marks
            for (int i = 1; i <= 3; i++) {
                int gy = bodyY + (bodyH * i) / 4;
                GuiDraw.drawRect(tubeX, gy, tubeW, 2, 0x8810141A);
                GuiDraw.drawRect(tubeX + tubeW - 8, gy - 1, 6, 2, 0xCCFFFFFF);
            }
            GuiDraw.drawRect(tubeX + 3, bodyY + 3, 3, Math.max(2, bodyH - 6), 0x35FFFFFF);

            UiBehaviors.drawOutlinedSingleLine(
                Math.round(lvl * 100) + "%",
                tx,
                bodyY + bodyH / 2 - 5,
                tankW,
                10,
                0xFFFFFFFF,
                0xEE100C0A,
                Alignment.Center);
            if (labelH > 0) {
                UiBehaviors.drawFittedSingleLine(
                    label,
                    0,
                    h - labelH,
                    w,
                    labelH,
                    pal.textLabel(),
                    pal.textShadowOnSurface(),
                    Alignment.Center,
                    false);
            }
        }
    }

    // =========================================================================
    // 6. Chunky Pixel Knurled Rotary Potentiometer (粗像素精密机械旋钮)
    // =========================================================================
    public static final class MiaoRotaryKnob extends Widget<MiaoRotaryKnob> implements Interactable {

        private final UiSkin.Context skinCtx;
        private final String label;
        private final DoubleSupplier getter;
        private final DoubleConsumer setter;
        private final UiBehaviors.HoverWheelStep wheel = new UiBehaviors.HoverWheelStep();
        private boolean dragging;
        private int dragStartY;
        private double dragStartVal;
        private int dialMarks;
        private int steps = 20;
        private double dragAngle;
        private boolean centerDrag;

        public MiaoRotaryKnob(UiSkin.Context skinCtx, String label, DoubleSupplier getter, DoubleConsumer setter) {
            this.skinCtx = skinCtx;
            this.label = label;
            this.getter = getter;
            this.setter = setter;
            this.wheel.setEnabled(true);
        }

        /** Show the ceramic instrument face. Pass a null setter for a read-only display. */
        public MiaoRotaryKnob precisionDial(int marks, int steps) {
            if (marks < 1 || steps < 1) throw new IllegalArgumentException("Invalid dial divisions");
            this.dialMarks = marks;
            this.steps = steps;
            return this;
        }

        private void apply(double val) {
            double snapped = Math.round(Math.max(0.0, Math.min(1.0, val)) * steps) / (double) steps;
            setter.accept(snapped);
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (setter == null) return Result.IGNORE;
            if (mouseButton == 0) {
                dragging = true;
                dragStartY = getContext().getMouseY();
                dragStartVal = getter.getAsDouble();
                if (dialMarks == 0) apply(dragStartVal + 0.1);
                else {
                    int x = getContext().getMouseX() - getArea().width / 2;
                    int y = dragStartY - getArea().height / 2;
                    double radius = Math.min(getArea().width, getArea().height) / 2d;
                    centerDrag = Math.hypot(x, y) < radius * .23;
                    dragAngle = Math.atan2(x, -y);
                    if (Math.hypot(x, y) > radius * .65) {
                        dragStartVal = Math.max(0, Math.min(1, .5 + dragAngle / (1.5 * Math.PI)));
                        apply(dragStartVal);
                    }
                }
                return Result.SUCCESS;
            }
            if (mouseButton == 1) {
                apply(0.5);
                return Result.SUCCESS;
            }
            return Result.IGNORE;
        }

        @Override
        public void onMouseDrag(int mouseButton, long timeSinceClick) {
            if (dragging && mouseButton == 0) {
                int dy = dragStartY - getContext().getMouseY();
                if (dialMarks == 0 || centerDrag) {
                    apply(dragStartVal + dy * (dialMarks == 0 ? .015 : .007));
                    return;
                }
                int x = getContext().getMouseX() - getArea().width / 2;
                int y = getContext().getMouseY() - getArea().height / 2;
                if (Math.hypot(x, y) < 3) return;
                double angle = Math.atan2(x, -y);
                double delta = angle - dragAngle;
                dragAngle = angle;
                double arc = Math.atan2(Math.sin(delta), Math.cos(delta));
                dragStartVal = Math.max(0, Math.min(1, dragStartVal + arc / (1.5 * Math.PI)));
                apply(dragStartVal);
            }
        }

        @Override
        public boolean onMouseRelease(int mouseButton) {
            if (setter == null) return false;
            dragging = false;
            return true;
        }

        @Override
        public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
            if (setter == null || !wheel.shouldHandle(isHovering(), true)) return false;
            apply(getter.getAsDouble() + (scrollDirection == UpOrDown.UP ? 1d / steps : -1d / steps));
            return true;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            double v = Math.max(0.0, Math.min(1.0, getter.getAsDouble()));

            if (dialMarks > 0) {
                PixelDial.draw(w / 2, h / 2, Math.min(w, h) / 2 - 2, 0, 1, v, dialMarks, dragging);
                return;
            }

            int plateSz = Math.min(88, Math.min(w - 2, h - 14)) & ~1;
            int px = (w - plateSz) / 2;
            int py = Math.max(1, (h - 12 - plateSz) / 2);
            Tokens colors = instrumentColors(skin);
            drawChunkyBezel(px, py, plateSz, plateSz, skin, colors);
            drawCornerScrews(px + 3, py + 3, plateSz - 6, plateSz - 6, skin, colors);

            int cx = px + plateSz / 2;
            int cy = py + plateSz / 2 - 2;
            int knobR = Math.max(10, Math.min(18, plateSz / 2 - 13));
            int ledR = knobR + 7;

            // 9 chunky 4x4 outlined radial LED pips
            int dots = 9;
            for (int i = 0; i < dots; i++) {
                double frac = i / (double) (dots - 1);
                double rad = Math.toRadians(135.0 + 270.0 * frac);
                int dx = (cx + (int) Math.round(Math.cos(rad) * ledR)) & ~1;
                int dy = (cy + (int) Math.round(Math.sin(rad) * ledR)) & ~1;
                boolean lit = frac <= v + 0.01;
                int ledCol = frac >= 0.78 ? 0xFFE85240 : pal.progressA();
                GuiDraw.drawRect(dx - 2, dy - 2, 4, 4, 0xEE0D1116);
                GuiDraw.drawRect(dx - 1, dy - 1, 2, 2, lit ? ledCol : 0xFF28323C);
            }

            // Chunky 2px-quantized pixel-circle knurled metallic dial knob!
            boolean lightSkin = lightFace(skin, colors);
            int rimHi = colors == null ? (lightSkin ? 0xFFFFE594 : 0xFF9EB4C6) : colors.bevelLight;
            int rimLo = colors == null ? (lightSkin ? 0xFF6A4012 : 0xFF222C36) : colors.bevelDark;
            boolean engaged = isHovering() || dragging;
            int capCol;
            if (colors == null) {
                capCol = engaged ? (lightSkin ? 0xFFF2BC44 : 0xFF4D667C) : (lightSkin ? 0xFFD99E2C : 0xFF3A4E60);
            } else {
                capCol = lightSkin ? colors.insetBg : colors.bevelDark;
                if (engaged) capCol = Motion.lerpColor(capCol, colors.accent, 0.20f);
            }
            drawChunkyPixelDisc(cx + 2, cy + 2, knobR + 2, 0x55000000, 2);
            drawChunkyPixelDisc(cx, cy, knobR + 2, colors == null ? 0xFF0E1116 : colors.outline, 2);
            drawChunkyBeveledRing(cx, cy, knobR, knobR - 4, rimHi, rimLo, 2);
            drawChunkyPixelDisc(cx, cy, knobR - 4, capCol, 2);

            // Bold 2x2 knurled grip teeth around rim
            for (int i = 0; i < 8; i++) {
                double ang = Math.toRadians(i * 45.0 + v * 270.0);
                int gx = (cx + (int) Math.round(Math.cos(ang) * (knobR - 1))) & ~1;
                int gy = (cy + (int) Math.round(Math.sin(ang) * (knobR - 1))) & ~1;
                GuiDraw.drawRect(gx, gy, 2, 2, 0x77000000);
            }

            // Bold chunky 2px pointer bar from center to rim
            double pRad = Math.toRadians(135.0 + 270.0 * v);
            int nx = cx + (int) Math.round(Math.cos(pRad) * (knobR - 3));
            int ny = cy + (int) Math.round(Math.sin(pRad) * (knobR - 3));
            drawChunkyPixelLine(cx, cy, nx, ny, colors == null ? 0xFF14181E : colors.outline, 3);
            drawChunkyPixelLine(cx, cy, nx, ny, colors == null ? pal.progressHighlight() : colors.textPrimary, 2);
            GuiDraw.drawRect(cx - 2, cy - 2, 4, 4, rimHi);

            // Recessed bold-framed digital readout box at bottom
            int readW = Math.min(plateSz - 12, 38);
            int readX = cx - readW / 2;
            int readY = py + plateSz - 12;
            GuiDraw.drawRect(readX, readY, readW, 9, colors == null ? 0xFF0E1318 : readoutBg(colors));
            GuiDraw.drawBorderInsideXYWH(readX, readY, readW, 9, colors == null ? 0xFF4C5B6B : colors.bevelLight);
            UiBehaviors.drawFittedSingleLine(
                Math.round(v * 100) + "%",
                readX + 1,
                readY,
                readW - 2,
                9,
                colors == null ? pal.progressHighlight() : readoutInk(colors),
                false,
                Alignment.Center);

            if (label != null && !label.isEmpty()) {
                UiBehaviors.drawFittedSingleLine(
                    label,
                    0,
                    h - 11,
                    w,
                    10,
                    pal.textLabel(),
                    pal.textShadowOnSurface(),
                    Alignment.Center);
            }
        }
    }

    // =========================================================================
    // 7. Connected Pipeline Step Wizard
    // =========================================================================
    public static final class MiaoStepWizard extends Widget<MiaoStepWizard> implements Interactable {

        private final UiSkin.Context skinCtx;
        private final List<String> steps;
        private final IntSupplier getter;
        private final IntConsumer setter;

        public MiaoStepWizard(UiSkin.Context skinCtx, List<String> steps, IntSupplier getter, IntConsumer setter) {
            this.skinCtx = skinCtx;
            this.steps = steps;
            this.getter = getter;
            this.setter = setter;
            height(28);
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0 || steps.isEmpty()) return Result.IGNORE;
            int each = Math.max(20, getArea().width / steps.size());
            int idx = (getContext().getMouseX() - getArea().x) / each;
            if (idx >= 0 && idx < steps.size()) {
                setter.accept(idx);
                return Result.SUCCESS;
            }
            return Result.IGNORE;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            if (steps.isEmpty()) return;
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int current = Math.max(0, Math.min(steps.size() - 1, getter.getAsInt()));
            int count = steps.size();
            int each = w / count;
            int nodeY = 8;
            Tokens colors = instrumentColors(skin);
            int pending = colors == null ? 0x5512161E : Motion.withAlpha(colors.textMuted, 0.76f);
            int completed = colors == null ? pal.progressA() : colors.statusOnline;
            int mark = colors == null ? 0xFFFFFFFF : colors.chartBg;
            int idleFill = colors == null ? 0xFF282E38 : Motion.lerpColor(colors.surfaceBg, colors.textMuted, 0.10f);
            int frame = colors == null ? pal.scrollBorder() : colors.textMuted;
            int focus = colors == null ? pal.progressHighlight() : colors.textPrimary;
            int offset = current == 0 ? 0 : (int) Math.floor(UiClock.seconds() * 14f);

            for (int i = 0; i < count - 1; i++) {
                int x1 = i * each + each / 2 + 5;
                int x2 = (i + 1) * each + each / 2 - 5;
                if (x2 > x1) {
                    boolean done = i < current;
                    int thickness = done || colors == null ? 3 : 2;
                    GuiDraw.drawRect(x1, nodeY - 1, x2 - x1, thickness, done ? completed : pending);
                    if (done) {
                        int spark = x1 + Math.floorMod(offset, Math.max(1, x2 - x1 - 3));
                        GuiDraw.drawRect(spark, nodeY - 1, 3, 3, colors == null ? pal.progressHighlight() : mark);
                    }
                }
            }

            for (int i = 0; i < count; i++) {
                int cx = i * each + each / 2;
                boolean done = i < current;
                boolean active = i == current;
                int fill = active ? pal.textAccent() : (done ? pal.statusOnline() : idleFill);
                int rim = active ? focus : (done && colors != null ? completed : frame);
                GuiDraw.drawRect(cx - 5, nodeY - 5, 10, 10, rim);
                GuiDraw.drawRect(cx - 4, nodeY - 4, 8, 8, fill);
                if (done) {
                    MiaoDraw.drawTintedIcon(
                        skin,
                        context,
                        "check",
                        cx - 4,
                        nodeY - 4,
                        8,
                        mark,
                        widgetThemeEntry.getTheme());
                } else if (active) {
                    GuiDraw.drawRect(cx - 2, nodeY - 2, 4, 4, mark);
                }
                UiBehaviors.drawFittedSingleLine(
                    steps.get(i),
                    i * each + 1,
                    nodeY + 7,
                    Math.max(10, each - 2),
                    11,
                    active ? pal.textTitle() : (done ? pal.textBody() : pal.textMuted()),
                    pal.textShadowOnSurface(),
                    Alignment.Center);
            }
        }
    }

    // =========================================================================
    // 8. Exotic Cross-Shaped GTMB Hologram D-Pad
    // =========================================================================
    public static final class MiaoDirectionPad extends Widget<MiaoDirectionPad> implements Interactable {

        public enum Dir {
            UP,
            DOWN,
            LEFT,
            RIGHT,
            CENTER
        }

        private final UiSkin.Context skinCtx;
        private final java.util.function.Consumer<Dir> onDir;
        private Dir lastPressed;
        private long lastPressMs = -10_000L;

        public MiaoDirectionPad(UiSkin.Context skinCtx, java.util.function.Consumer<Dir> onDir) {
            this.skinCtx = skinCtx;
            this.onDir = onDir;
            size(54, 54);
        }

        private Dir hitDir(int mx, int my) {
            int cell = Math.max(12, Math.min(18, Math.min(getArea().width, getArea().height) / 3));
            int ox = (getArea().width - cell * 3) / 2;
            int oy = (getArea().height - cell * 3) / 2;
            int col = (mx - getArea().x - ox) / cell;
            int row = (my - getArea().y - oy) / cell;
            if (col == 1 && row == 0) return Dir.UP;
            if (col == 1 && row == 2) return Dir.DOWN;
            if (col == 0 && row == 1) return Dir.LEFT;
            if (col == 2 && row == 1) return Dir.RIGHT;
            if (col == 1 && row == 1) return Dir.CENTER;
            return null;
        }

        @Override
        public Result onMousePressed(int mouseButton) {
            if (mouseButton != 0) return Result.IGNORE;
            Dir hit = hitDir(getContext().getMouseX(), getContext().getMouseY());
            if (hit != null) {
                lastPressed = hit;
                lastPressMs = UiClock.nowMs();
                if (onDir != null) onDir.accept(hit);
                return Result.SUCCESS;
            }
            return Result.IGNORE;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme theme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            int cell = Math.max(13, Math.min(18, Math.min(getArea().width, getArea().height) / 3));
            int ox = (getArea().width - cell * 3) / 2;
            int oy = (getArea().height - cell * 3) / 2;
            Dir hovered = isHovering() ? hitDir(context.getMouseX(), context.getMouseY()) : null;
            boolean recent = (UiClock.nowMs() - lastPressMs) < 260L;

            drawArm(context, skin, theme, ox + cell, oy, cell, Dir.UP, "arrow_up", hovered, recent);
            drawArm(context, skin, theme, ox + cell, oy + cell * 2, cell, Dir.DOWN, "arrow_down", hovered, recent);
            drawArm(context, skin, theme, ox, oy + cell, cell, Dir.LEFT, "arrow_left", hovered, recent);
            drawArm(context, skin, theme, ox + cell * 2, oy + cell, cell, Dir.RIGHT, "arrow_right", hovered, recent);
            drawArm(context, skin, theme, ox + cell, oy + cell, cell, Dir.CENTER, "reset", hovered, recent);
        }

        private void drawArm(ModularGuiContext ctx, UiSkin skin, WidgetTheme theme, int x, int y, int sz, Dir dir,
            String icon, Dir hovered, boolean recent) {
            boolean act = recent && lastPressed == dir;
            boolean hov = hovered == dir;
            UiSkin.UiSurfaces surf = skin.surfaces();
            UITexture tex = act ? surf.toolActive() : (hov ? surf.toolHover() : surf.toolNormal());
            tex.draw(ctx, x, y, sz, sz, theme);
            if (act) UiShaders.drawGlowBorder(x, y, sz, sz, 1.0f, 0.9f, skin);
            int isz = Math.min(10, sz - 4);
            MiaoDraw.drawTintedIcon(
                skin,
                ctx,
                icon,
                x + (sz - isz) / 2,
                y + (sz - isz) / 2,
                isz,
                act ? skin.palette()
                    .iconTintAccent()
                    : skin.palette()
                        .iconTintOnButton(),
                theme);
        }
    }

    // =========================================================================
    // 9. Iconic GTNH Crafting Recipe Slot Flow Unit
    // =========================================================================
    public static final class MiaoRecipeSlotFlow extends Widget<MiaoRecipeSlotFlow> {

        private final UiSkin.Context skinCtx;
        private final String in1Icon;
        private final String in2Icon;
        private final String outIcon;
        private final DoubleSupplier progress;

        public MiaoRecipeSlotFlow(UiSkin.Context skinCtx, String in1Icon, String in2Icon, String outIcon,
            DoubleSupplier progress) {
            this.skinCtx = skinCtx;
            this.in1Icon = in1Icon;
            this.in2Icon = in2Icon;
            this.outIcon = outIcon;
            this.progress = progress;
            height(24);
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetThemeEntry) {
            WidgetTheme theme = widgetThemeEntry.getTheme();
            UiSkin skin = skinCtx.skin();
            UiSkin.UiPalette pal = skin.palette();
            int w = getArea().width;
            int h = getArea().height;
            int inSize = Math.min(18, h);
            int inIconSize = Math.min(12, inSize - 4);
            int inIconPad = (inSize - inIconSize) / 2;
            int sy = (h - inSize) / 2;
            int in2X = inSize + 10;
            skin.surfaces()
                .inset()
                .draw(context, 0, sy, inSize, inSize, theme);
            MiaoDraw.drawTintedIcon(
                skin,
                context,
                in1Icon,
                inIconPad,
                sy + inIconPad,
                inIconSize,
                pal.iconTintAccent(),
                theme);
            UiBehaviors.drawFittedSingleLine(
                "+",
                inSize + 1,
                sy,
                8,
                inSize,
                pal.textLabel(),
                pal.textShadowOnSurface(),
                Alignment.Center);
            skin.surfaces()
                .inset()
                .draw(context, in2X, sy, inSize, inSize, theme);
            MiaoDraw.drawTintedIcon(
                skin,
                context,
                in2Icon,
                in2X + inIconPad,
                sy + inIconPad,
                inIconSize,
                pal.iconTint(),
                theme);

            int arrowX = in2X + inSize + 4;
            int outSize = Math.min(22, h);
            int outX = w - outSize;
            int arrowW = Math.max(14, outX - arrowX - 5);
            float p = (float) Math.max(0.0, Math.min(1.0, progress.getAsDouble()));
            MiaoDisplay.MiaoProgressBar.drawRecipeArrow(skin, arrowX, (h - 12) / 2, arrowW, 12, p, pal.progressA());

            int outY = (h - outSize) / 2;
            skin.surfaces()
                .inset()
                .draw(context, outX, outY, outSize, outSize, theme);
            UiShaders.drawGlowBorder(outX, outY, outSize, outSize, 1.0f, p > 0.85f ? 1.0f : 0.45f, skin);
            int outIconSize = Math.min(12, outSize - 4);
            int outIconPad = (outSize - outIconSize) / 2;
            MiaoDraw.drawTintedIcon(
                skin,
                context,
                outIcon,
                outX + outIconPad,
                outY + outIconPad,
                outIconSize,
                pal.iconTintAccent(),
                theme);
        }
    }

    // =========================================================================
    // Shared Chunky 2px-Quantized Pixel-Art Instrument Primitives
    // =========================================================================
    /** V7 keeps its original per-instrument paints. V8 resolves the active skin once per draw. */
    private static Tokens instrumentColors(UiSkin skin) {
        return skin.isV8() ? V7ModuleSkinAssets.forSkin(skin) : null;
    }

    private static boolean lightFace(UiSkin skin, Tokens colors) {
        if (colors != null) return colors.light;
        return skin.style() == UiSkin.SkinStyle.NEKO || skin.style() == UiSkin.SkinStyle.KRAFT;
    }

    private static int readoutBg(Tokens colors) {
        return colors.light ? (colors.badgeBg | 0xFF000000) : colors.insetBg;
    }

    private static int readoutInk(Tokens colors) {
        return colors.light ? colors.badgeText : colors.accent;
    }

    private static int classicDial(UiSkin skin, boolean round) {
        switch (skin.style()) {
            case NEKO:
                return round ? 0xFFFFF5D4 : 0xFFFFF5D2;
            case KRAFT:
                return 0xFFF0DFB6;
            case INDUSTRIAL:
                return round ? 0xFF161B21 : 0xFF171C22;
            case ENAMEL:
                return round ? 0xFF132018 : 0xFF142119;
            case SCIFI:
                return 0xFF15222E;
            default:
                throw new AssertionError();
        }
    }

    private static int classicScreen(UiSkin skin, boolean hud) {
        switch (skin.style()) {
            case NEKO:
            case KRAFT:
                return hud ? 0xFF1D1710 : 0xFF1A140E;
            case INDUSTRIAL:
                return hud ? 0xFF14181E : 0xFF11151B;
            case ENAMEL:
                return hud ? 0xFF0E1C14 : 0xFF0E1B13;
            case SCIFI:
                return hud ? 0xFF152330 : 0xFF121F2B;
            default:
                throw new AssertionError();
        }
    }

    private static int classicLed(UiSkin skin, boolean hud) {
        switch (skin.style()) {
            case NEKO:
                return hud ? 0xFFF5C84C : 0xFFFFCC44;
            case KRAFT:
                return hud ? 0xFFE8BE68 : 0xFFFFB84C;
            case INDUSTRIAL:
                return hud ? 0xFFF0A632 : 0xFFFFA834;
            case ENAMEL:
                return hud ? 0xFF6CE894 : 0xFF66F090;
            case SCIFI:
                return 0xFFBBD8EA;
            default:
                throw new AssertionError();
        }
    }

    private static void drawChunkyBezel(int x, int y, int w, int h, UiSkin skin, Tokens colors) {
        int outer = colors == null ? 0xFF14181E : colors.outline;
        int body;
        int hi;
        int lo;
        if (colors != null) {
            body = colors.surfaceBg;
            hi = colors.bevelLight;
            lo = colors.bevelDark;
        } else {
            switch (skin.style()) {
                case NEKO:
                    body = 0xFFDCA236;
                    hi = 0xFFFFE594;
                    lo = 0xFF8C5614;
                    break;
                case KRAFT:
                    body = 0xFF9C7644;
                    hi = 0xFFC7A16B;
                    lo = 0xFF563A1C;
                    break;
                case INDUSTRIAL:
                    body = 0xFF3E4550;
                    hi = 0xFF6B7482;
                    lo = 0xFF20252C;
                    break;
                case ENAMEL:
                    body = 0xFF3E5046;
                    hi = 0xFF6E8477;
                    lo = 0xFF202C25;
                    break;
                case SCIFI:
                    body = 0xFF2D4256;
                    hi = 0xFF8FB4CC;
                    lo = 0xFF192836;
                    break;
                default:
                    throw new AssertionError();
            }
        }
        // Bold 2px outer frame + bold 2px beveled inner frame
        GuiDraw.drawRect(x, y, w, h, outer);
        GuiDraw.drawRect(x + 1, y + 1, w - 2, h - 2, body);
        GuiDraw.drawRect(x + 1, y + 1, w - 2, 2, hi);
        GuiDraw.drawRect(x + 1, y + 1, 2, h - 2, hi);
        GuiDraw.drawRect(x + 1, y + h - 3, w - 2, 2, lo);
        GuiDraw.drawRect(x + w - 3, y + 1, 2, h - 2, lo);
    }

    private static void drawCornerScrews(int x, int y, int w, int h, UiSkin skin, Tokens colors) {
        int col = colors == null ? (lightFace(skin, null) ? 0xFF5A3410 : 0xFF182028) : colors.outline;
        int glint = colors == null ? 0x99FFFFFF : colors.bevelLight;
        for (int i = 0; i < 4; i++) {
            int sx = (i & 1) == 0 ? x : x + w - 3;
            int sy = i < 2 ? y : y + h - 3;
            GuiDraw.drawRect(sx, sy, 3, 3, col);
            GuiDraw.drawRect(sx, sy, 1, 1, glint);
        }
    }

    private static void drawChunkyLed(int x, int y, int w, int h, int color) {
        GuiDraw.drawRect(x - 1, y - 1, w + 2, h + 2, 0xCC0A0D12);
        GuiDraw.drawRect(x, y, w, h, color);
        GuiDraw.drawRect(x, y, w, 1, 0x66FFFFFF);
    }

    private static void drawChunkyGlassGlare(int x, int y, int w, int h) {
        int len = Math.min(10, Math.min(w / 3, h / 2));
        for (int i = 0; i < len; i += 2) {
            GuiDraw.drawRect(x + 2 + i, y + len - i, 3, 2, 0x2EFFFFFF);
        }
    }

    private static void drawChunkyPixelDisc(int cx, int cy, int r, int color, int step) {
        int r2 = r * r;
        for (int dy = -r; dy <= r; dy += step) {
            for (int dx = -r; dx <= r; dx += step) {
                if (dx * dx + dy * dy <= r2) {
                    GuiDraw.drawRect((cx + dx) & ~(step - 1), (cy + dy) & ~(step - 1), step, step, color);
                }
            }
        }
    }

    private static void drawChunkyBeveledRing(int cx, int cy, int rOut, int rIn, int hiCol, int loCol, int step) {
        int out2 = rOut * rOut;
        int in2 = rIn * rIn;
        for (int dy = -rOut; dy <= rOut; dy += step) {
            for (int dx = -rOut; dx <= rOut; dx += step) {
                int d2 = dx * dx + dy * dy;
                if (d2 <= out2 && d2 >= in2) {
                    int col = (dx + dy < 0) ? hiCol : loCol;
                    GuiDraw.drawRect((cx + dx) & ~(step - 1), (cy + dy) & ~(step - 1), step, step, col);
                }
            }
        }
    }

    private static void drawChunkyDashedCircle(int cx, int cy, int r, int color, int step) {
        int segs = Math.max(20, r * 2);
        for (int i = 0; i < segs; i++) {
            if ((i % 3) == 2) continue;
            double a = (Math.PI * 2.0 * i) / segs;
            int px = (cx + (int) Math.round(Math.cos(a) * r)) & ~(step - 1);
            int py = (cy + (int) Math.round(Math.sin(a) * r)) & ~(step - 1);
            GuiDraw.drawRect(px, py, step, step, color);
        }
    }

    // 7-segment bitmask: bit0=top(a), bit1=topRight(b), bit2=botRight(c), bit3=bot(d), bit4=botLeft(e),
    // bit5=topLeft(f), bit6=mid(g)
    private static final int[] SEVEN_SEG = { 0b0111111, // 0
        0b0000110, // 1
        0b1011011, // 2
        0b1001111, // 3
        0b1100110, // 4
        0b1101101, // 5
        0b1111101, // 6
        0b0000111, // 7
        0b1111111, // 8
        0b1101111 // 9
    };

    private static void drawSevenSegDigit(int x, int y, int s, char ch, int litCol, int ghostCol) {
        int mask = (ch >= '0' && ch <= '9') ? SEVEN_SEG[ch - '0'] : 0;
        int hLen = 3 * s;
        int vLen = 3 * s;
        GuiDraw.drawRect(x + s, y, hLen, s, (mask & 1) != 0 ? litCol : ghostCol);
        GuiDraw.drawRect(x + 4 * s, y + s, s, vLen, (mask & 2) != 0 ? litCol : ghostCol);
        GuiDraw.drawRect(x + 4 * s, y + 5 * s, s, vLen, (mask & 4) != 0 ? litCol : ghostCol);
        GuiDraw.drawRect(x + s, y + 8 * s, hLen, s, (mask & 8) != 0 ? litCol : ghostCol);
        GuiDraw.drawRect(x, y + 5 * s, s, vLen, (mask & 16) != 0 ? litCol : ghostCol);
        GuiDraw.drawRect(x, y + s, s, vLen, (mask & 32) != 0 ? litCol : ghostCol);
        GuiDraw.drawRect(x + s, y + 4 * s, hLen, s, (mask & 64) != 0 ? litCol : ghostCol);
    }

    /**
     * Chunky quantized pixel-art Bresenham line (snaps onto 2px blocks so angled needles/curves feel authentically
     * pixelated!).
     */
    static void drawChunkyPixelLine(int x0, int y0, int x1, int y1, int color, int size) {
        int q = Math.max(1, size);
        int gx0 = x0 / q;
        int gy0 = y0 / q;
        int gx1 = x1 / q;
        int gy1 = y1 / q;
        int dx = Math.abs(gx1 - gx0);
        int dy = Math.abs(gy1 - gy0);
        int sx = gx0 < gx1 ? 1 : -1;
        int sy = gy0 < gy1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            GuiDraw.drawRect(gx0 * q, gy0 * q, q, q, color);
            if (gx0 == gx1 && gy0 == gy1) break;
            int e2 = err * 2;
            if (e2 > -dy) {
                err -= dy;
                gx0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                gy0 += sy;
            }
        }
    }

    static void drawPixelLine(int x0, int y0, int x1, int y1, int color, int size) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        while (true) {
            GuiDraw.drawRect(x0, y0, size, size, color);
            if (x0 == x1 && y0 == y1) break;
            int e2 = err * 2;
            if (e2 > -dy) {
                err -= dy;
                x0 += sx;
            }
            if (e2 < dx) {
                err += dx;
                y0 += sy;
            }
        }
    }
}
