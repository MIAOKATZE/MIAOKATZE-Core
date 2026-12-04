// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code PixelMfdScreen} ("纯粹像素多功能显示屏").
 *
 * <p>
 * Crunchy, tactile avionics / industrial control-room multifunction display (MFD):
 * 1. Stepped-corner 5-skin hardware bezel with 3x3 slotted screws & bottom bezel soft-keys ([F1][F2][F3]).
 * 2. Phosphor CRT cavity with faint tactical '+' grid dots, pixel diagonal glass glare streaks,
 * and subtle 2px scanlines.
 * 3. Asymmetric control-room layout: giant 1x-3x pixel-matrix primary readout, right-side chunky
 * segmented pixel LED sub-channels, and a chunky 2px stepped waveform with pixel-dithered underfill.
 */
public final class PixelMfdScreen extends Widget<PixelMfdScreen> implements Interactable {

    public enum MfdMode {

        TELEMETRY("DATA"),
        SPECTRUM("SPEC"),
        ALERT("WARN");

        public final String tag;

        MfdMode(String tag) {
            this.tag = tag;
        }

        public MfdMode next() {
            MfdMode[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    private final UiSkin.Context skin;
    private Supplier<String> headerSupplier = () -> "MFD-01";
    private Supplier<String> primaryValueSupplier = () -> "54.0%";
    private Supplier<String> primaryUnitSupplier = () -> "CORE";
    private Supplier<String> sub1LabelSupplier = () -> "TEMP";
    private Supplier<String> sub1ValueSupplier = () -> "1420K";
    private Supplier<String> sub2LabelSupplier = () -> "FLOW";
    private Supplier<String> sub2ValueSupplier = () -> "4.0k/s";
    private Supplier<double[]> samplesSupplier = () -> new double[] { 0.35, 0.48, 0.52, 0.61, 0.58, 0.72, 0.66, 0.78,
        0.74, 0.82, 0.69, 0.75 };
    private DoubleSupplier fillRatioSupplier = () -> 0.54;
    private IntSupplier phosphorColorSupplier;
    private MfdMode mode = MfdMode.TELEMETRY;
    private Runnable onModeToggle;
    private boolean readoutOnly;

    public PixelMfdScreen(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(180, 96);
    }

    public PixelMfdScreen header(Supplier<String> s) {
        this.headerSupplier = s == null ? () -> "" : s;
        return this;
    }

    public PixelMfdScreen primary(Supplier<String> value, Supplier<String> unit) {
        this.primaryValueSupplier = value == null ? () -> "" : value;
        this.primaryUnitSupplier = unit == null ? () -> "" : unit;
        return this;
    }

    public PixelMfdScreen subChannels(Supplier<String> l1, Supplier<String> v1, Supplier<String> l2,
        Supplier<String> v2) {
        this.sub1LabelSupplier = l1 == null ? () -> "" : l1;
        this.sub1ValueSupplier = v1 == null ? () -> "" : v1;
        this.sub2LabelSupplier = l2 == null ? () -> "" : l2;
        this.sub2ValueSupplier = v2 == null ? () -> "" : v2;
        return this;
    }

    public PixelMfdScreen samples(Supplier<double[]> supplier) {
        this.samplesSupplier = supplier;
        return this;
    }

    public PixelMfdScreen fillRatio(DoubleSupplier supplier) {
        this.fillRatioSupplier = supplier == null ? () -> 0.0 : supplier;
        return this;
    }

    public PixelMfdScreen phosphorColor(IntSupplier supplier) {
        this.phosphorColorSupplier = supplier;
        return this;
    }

    public PixelMfdScreen mode(MfdMode mode) {
        this.mode = mode == null ? MfdMode.TELEMETRY : mode;
        return this;
    }

    public MfdMode mode() {
        return mode;
    }

    public PixelMfdScreen onModeToggle(Runnable r) {
        this.onModeToggle = r;
        return this;
    }

    /** Use the hardware display for a single value where the host has no graph or mode controls. */
    public PixelMfdScreen readoutOnly() {
        this.readoutOnly = true;
        return this;
    }

    @Override
    public Result onMousePressed(int mouseButton) {
        if (!readoutOnly && mouseButton == 0) {
            mode = mode.next();
            if (onModeToggle != null) onModeToggle.run();
            return Result.SUCCESS;
        }
        return Result.IGNORE;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 84 || h < 58) return;

        String skinId = V7ModuleSkinAssets.normalizeSkinId(skin);
        int defaultPhosphor = "scifi".equals(skinId) ? 0xFF7BE3FF
            : ("industrial".equals(skinId) ? 0xFF56F09B
                : ("neko".equals(skinId) ? 0xFFFFD066 : ("kraft".equals(skinId) ? 0xFFEBC16E : 0xFF6EF0B8)));
        int phosphor = phosphorColorSupplier != null ? phosphorColorSupplier.getAsInt() : defaultPhosphor;
        if (!readoutOnly && mode == MfdMode.ALERT) {
            phosphor = 0xFFFF5A4E;
        }
        int dimPhosphor = PixelDigitRenderer.withAlpha(phosphor, 0x99);
        int screenBg = "scifi".equals(skinId) ? 0xFF07111A
            : ("industrial".equals(skinId) ? 0xFF07110D
                : ("neko".equals(skinId) ? 0xFF140E08 : ("kraft".equals(skinId) ? 0xFF14100A : 0xFF07130E)));

        PixelDigitRenderer.drawHardwareBezel(0, 0, w, h, skin, screenBg, phosphor, false);

        int sx = 5;
        int sy = 5;
        int sw = w - 10;
        boolean showSoftKeys = !readoutOnly && h >= 104 && w >= 140;
        int softKeyH = showSoftKeys ? 13 : 0;
        int sh = h - 10 - softKeyH;

        // Tactical '+' pixel grid markers inside CRT cavity (breaks sterile flat blackness)
        int gridCol = PixelDigitRenderer.withAlpha(phosphor, 0x1E);
        for (int gy = sy + 20; gy < sy + sh - 18; gy += 18) {
            for (int gx = sx + 16; gx < sx + sw - 12; gx += 22) {
                GuiDraw.drawRect(gx - 1, gy, 3, 1, gridCol);
                GuiDraw.drawRect(gx, gy - 1, 1, 3, gridCol);
            }
        }
        // Subtle 2px CRT scanlines
        for (int ly = sy + 1; ly < sy + sh - 1; ly += 2) {
            GuiDraw.drawRect(sx + 1, ly, sw - 2, 1, 0x1A000000);
        }
        // Retro stepped pixel glass glare reflection in top-left corner
        GuiDraw.drawRect(sx + 2, sy + 16, 2, 10, 0x18FFFFFF);
        GuiDraw.drawRect(sx + 4, sy + 16, 6, 2, 0x14FFFFFF);

        // Stepped calibration brackets (2px chunky)
        int brk = PixelDigitRenderer.withAlpha(phosphor, 0x66);
        GuiDraw.drawRect(sx + 2, sy + 2, 6, 2, brk);
        GuiDraw.drawRect(sx + 2, sy + 2, 2, 6, brk);
        GuiDraw.drawRect(sx + sw - 8, sy + 2, 6, 2, brk);
        GuiDraw.drawRect(sx + sw - 4, sy + 2, 2, 6, brk);

        // Header strip: chunky 4x4 blinking jewel pip + channel title + stepped mode tag
        long pulse = (System.currentTimeMillis() / 750L) & 1L;
        int pipCol = pulse == 0 ? phosphor : dimPhosphor;
        GuiDraw.drawRect(sx + 6, sy + 5, 4, 4, pipCol);
        GuiDraw.drawRect(sx + 6, sy + 5, 2, 1, 0xCCFFFFFF);
        int headerWidth = readoutOnly ? sw - 22 : sw - 52;
        UiBehaviors.drawFittedSingleLine(
            safe(headerSupplier.get()),
            sx + 13,
            sy + 3,
            Math.max(24, headerWidth),
            9,
            phosphor,
            false,
            Alignment.CenterLeft);
        if (!readoutOnly) {
            int tagW = 32;
            PixelDigitRenderer.drawPixelKeycap(
                sx + sw - tagW - 4,
                sy + 2,
                tagW,
                10,
                PixelDigitRenderer.withAlpha(phosphor, 0x30),
                phosphor,
                0xFF04080B,
                0xFF040609,
                false,
                false);
            UiBehaviors.drawFittedSingleLine(
                mode.tag,
                sx + sw - tagW - 3,
                sy + 2,
                tagW - 2,
                9,
                PixelDigitRenderer.brighten(phosphor, 0.35f),
                false,
                Alignment.Center);
        }
        // Dashed pixel divider line under header
        for (int dx = sx + 4; dx < sx + sw - 6; dx += 4) {
            GuiDraw.drawRect(dx, sy + 14, 3, 1, PixelDigitRenderer.withAlpha(phosphor, 0x55));
        }

        // Asymmetric middle telemetry area: dominant left hero readout (58%) + stacked chunky right sub-cards (42%)
        int midY = sy + 17;
        if (readoutOnly) {
            drawPrimary(sx, sy, sw, sh, midY, sw - 1, sh - 19, phosphor, dimPhosphor);
            return;
        }
        int waveH = Math.max(18, Math.min(28, sh / 3));
        int midH = Math.max(22, sh - 20 - waveH - 3);
        boolean splitRight = sw >= 136;
        int leftW = splitRight ? (sw * 58 / 100) : (sw - 8);
        drawPrimary(sx, sy, sw, sh, midY, leftW, midH, phosphor, dimPhosphor);

        if (splitRight) {
            int rx = sx + leftW + 4;
            int rw = sw - leftW - 8;
            // Dashed vertical separator
            for (int dy = midY; dy < midY + midH; dy += 4) {
                GuiDraw.drawRect(rx - 2, dy, 1, 2, PixelDigitRenderer.withAlpha(phosphor, 0x44));
            }
            int blockH = Math.min(32, Math.max(22, (midH - 6) / 2));
            int stackY = midY + Math.max(2, (midH - (blockH * 2 + 6)) / 2);
            drawSubChannel(
                rx + 1,
                stackY,
                rw - 2,
                blockH,
                safe(sub1LabelSupplier.get()),
                safe(sub1ValueSupplier.get()),
                0.72,
                phosphor,
                dimPhosphor);
            drawSubChannel(
                rx + 1,
                stackY + blockH + 6,
                rw - 2,
                blockH,
                safe(sub2LabelSupplier.get()),
                safe(sub2ValueSupplier.get()),
                Math.max(0.12, Math.min(1.0, fillRatioSupplier.getAsDouble())),
                phosphor,
                dimPhosphor);
        }

        // Bottom chunky stepped pixel waveform / bar spectrum with dithered phosphor underfill
        int waveY = sy + sh - waveH - 2;
        PixelDigitRenderer.drawPixelBevelBox(
            sx + 3,
            waveY,
            sw - 6,
            waveH,
            0xFF04070B,
            0xFF070C12,
            PixelDigitRenderer.withAlpha(phosphor, 0x33),
            0x88000000,
            false);
        drawBottomGraph(sx + 6, waveY + 2, sw - 12, waveH - 4, phosphor);

        // Tactile hardware soft-key strip along the bottom bezel ([F1 DATA] [F2 SPEC] [F3 WARN])
        if (showSoftKeys) {
            int ky = sy + sh + 1;
            MfdMode[] modes = MfdMode.values();
            int kw = Math.min(54, (sw - 12) / 3);
            int startX = sx + sw - (kw * 3 + 6) - 2;
            // Left micro hardware LED cluster breaking symmetry!
            GuiDraw.drawRect(sx + 4, ky + 3, 4, 4, phosphor);
            GuiDraw.drawRect(sx + 10, ky + 3, 4, 4, mode == MfdMode.ALERT ? 0xFFFF4D48 : 0xFF28342E);
            GuiDraw.drawRect(sx + 16, ky + 3, 4, 4, 0xFF28342E);

            for (int i = 0; i < 3; i++) {
                boolean active = modes[i] == mode;
                int kx = startX + i * (kw + 3);
                int kBg = active ? PixelDigitRenderer.darken(phosphor, 0.35f) : 0xFF1A2028;
                int kHi = active ? phosphor : 0xFF4A5666;
                int kLo = 0xFF0A0D12;
                PixelDigitRenderer.drawPixelKeycap(kx, ky, kw, 11, kBg, kHi, kLo, 0xFF06080C, active, false);
                UiBehaviors.drawFittedSingleLine(
                    "F" + (i + 1) + " " + modes[i].tag,
                    kx + 2,
                    ky + 1,
                    kw - 4,
                    9,
                    active ? PixelDigitRenderer.brighten(phosphor, 0.4f) : 0xFF8C9AAD,
                    false,
                    Alignment.Center);
            }
        }
    }

    private void drawPrimary(int sx, int sy, int sw, int sh, int midY, int leftW, int midH, int phosphor,
        int dimPhosphor) {
        String pVal = safe(primaryValueSupplier.get());
        int textAreaH = Math.max(16, midH - 13);
        int dot = 1;
        int gap = 1;
        int cGap = 1;
        for (int cand = 3; cand >= 1; cand--) {
            int cg = cand >= 2 ? cand : 1;
            int cw = PixelDigitRenderer.measureDotMatrixWidth(pVal, cand, gap, cg);
            int ch = PixelDigitRenderer.measureDotMatrixHeight(cand, gap);
            if (cw <= leftW - 10 && ch <= textAreaH - 4) {
                dot = cand;
                cGap = cg;
                break;
            }
        }
        int tw = PixelDigitRenderer.measureDotMatrixWidth(pVal, dot, gap, cGap);
        int th = PixelDigitRenderer.measureDotMatrixHeight(dot, gap);
        int ox = sx + 4 + Math.max(1, (leftW - 8 - tw) / 2);
        int oy = midY + Math.max(2, (textAreaH - th) / 2);
        GuiDraw.drawRect(ox - 4, oy - 4, tw + 8, th + 8, 0x55000000);
        GuiDraw.drawBorderInsideXYWH(ox - 4, oy - 4, tw + 8, th + 8, PixelDigitRenderer.withAlpha(phosphor, 0x33));
        V8HardwareShaders.drawLampBloom(ox - 8, oy - 8, tw + 16, th + 16, phosphor, 0.42f, 2.0f);
        if (tw <= leftW - 6) {
            PixelDigitRenderer.drawDotMatrixString(
                pVal,
                ox,
                oy,
                dot,
                gap,
                cGap,
                phosphor,
                PixelDigitRenderer.withAlpha(phosphor, 0x1E),
                true);
        } else {
            PixelDigitRenderer.drawScaledHeroText(pVal, sx + 4, midY, leftW - 6, textAreaH, 1.5f, phosphor, true);
        }
        V8HardwareShaders.drawCrtPhosphor(sx + 1, sy + 1, sw - 2, sh - 2, phosphor, 0.55f);
        UiBehaviors.drawFittedSingleLine(
            safe(primaryUnitSupplier.get()),
            sx + 5,
            midY + midH - 10,
            leftW - 8,
            9,
            dimPhosphor,
            false,
            Alignment.Center);
    }

    private void drawSubChannel(int x, int y, int w, int h, String label, String value, double barRatio, int bright,
        int dim) {
        if (w < 20 || h < 16) return;
        PixelDigitRenderer.drawPixelBevelBox(
            x,
            y,
            w,
            h,
            0xFF04070B,
            PixelDigitRenderer.withAlpha(bright, 0x38),
            0xFF060A0E,
            PixelDigitRenderer.withAlpha(bright, 0x12),
            false);
        // Tiny corner LED pip
        GuiDraw.drawRect(x + 3, y + 4, 2, 2, bright);
        UiBehaviors
            .drawFittedSingleLine(label, x + 7, y + 2, Math.max(12, w - 10), 8, dim, false, Alignment.CenterLeft);
        UiBehaviors.drawFittedSingleLine(
            value,
            x + 4,
            y + 10,
            Math.max(12, w - 8),
            9,
            PixelDigitRenderer.brighten(bright, 0.25f),
            false,
            Alignment.CenterRight);
        if (h >= 22) {
            // Chunky segmented 4px pixel LED bricks instead of a flat 2px line!
            int bw = Math.max(12, w - 8);
            int by = y + h - 6;
            int segW = 4;
            int segGap = 2;
            int segs = Math.max(4, (bw + segGap) / (segW + segGap));
            int lit = (int) Math.round(barRatio * segs);
            for (int i = 0; i < segs; i++) {
                int bx = x + 4 + i * (segW + segGap);
                if (bx + 2 > x + 4 + bw) break;
                int cw = Math.min(segW, x + 4 + bw - bx);
                if (i < lit) {
                    GuiDraw.drawRect(bx, by, cw, 4, bright);
                    GuiDraw.drawRect(bx, by, cw, 1, 0x88FFFFFF);
                } else {
                    GuiDraw.drawRect(bx, by, cw, 4, PixelDigitRenderer.withAlpha(bright, 0x20));
                }
            }
        }
    }

    private void drawBottomGraph(int x, int y, int w, int h, int phosphor) {
        if (w < 12 || h < 8) return;
        double[] data = samplesSupplier != null ? samplesSupplier.get() : null;
        if (data == null || data.length == 0) return;

        // Dashed horizontal midline
        for (int dx = x; dx < x + w - 4; dx += 4) {
            GuiDraw.drawRect(dx, y + h / 2, 2, 1, PixelDigitRenderer.withAlpha(phosphor, 0x2A));
        }

        if (mode == MfdMode.SPECTRUM) {
            int n = data.length;
            int gap = 2;
            int bw = Math.max(4, (w - gap * (n - 1)) / n);
            for (int i = 0; i < n; i++) {
                int bx = x + i * (bw + gap);
                if (bx + bw > x + w) break;
                double v = Math.max(0.08, Math.min(1.0, data[i]));
                int bh = Math.max(3, (int) Math.round(v * h));
                PixelDigitRenderer.drawDitherStrip(
                    bx,
                    y + h - bh,
                    bw,
                    bh,
                    PixelDigitRenderer.withAlpha(phosphor, 0xCC),
                    PixelDigitRenderer.withAlpha(phosphor, 0x88),
                    2);
                GuiDraw.drawRect(bx, y + h - bh, bw, 2, PixelDigitRenderer.brighten(phosphor, 0.45f));
            }
        } else {
            // Chunky 2px stepped pixel oscilloscope trace + 2x2 pixel-dithered area underfill!
            int prevX = -1;
            int prevY = -1;
            int n = data.length;
            int fillCol = PixelDigitRenderer.withAlpha(phosphor, 0x2C);
            for (int i = 0; i < n; i++) {
                double v = Math.max(0.0, Math.min(1.0, data[i]));
                int px = x + (n == 1 ? w / 2 : i * (w - 4) / (n - 1));
                int py = y + h - 2 - (int) Math.round(v * (h - 4));
                if (prevX >= 0) {
                    // Dithered pixel underfill column between prevX and px
                    int midH = Math.max(1, (y + h) - ((prevY + py) / 2));
                    PixelDigitRenderer.drawDitherStrip(
                        prevX,
                        (prevY + py) / 2,
                        Math.max(2, px - prevX),
                        midH,
                        fillCol,
                        0x00000000,
                        2);
                    // Chunky 2px pixel line!
                    V7ModuleSkinAssets.drawPixelLine(prevX, prevY, px, py, phosphor, 2);
                }
                prevX = px;
                prevY = py;
            }
            if (prevX >= 0) {
                GuiDraw.drawRect(prevX - 2, prevY - 2, 5, 5, PixelDigitRenderer.withAlpha(phosphor, 0x55));
                GuiDraw.drawRect(prevX - 1, prevY - 1, 3, 3, PixelDigitRenderer.brighten(phosphor, 0.55f));
            }
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
