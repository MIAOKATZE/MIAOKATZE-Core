// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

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
 * V8 Deluxe Shared Module: {@code ThermalZoneBar} ("多区段临界温度／压力像素游标刻度计").
 *
 * <p>
 * Chunky Minecraft-pixel multi-zone thermal/pressure scale bar:
 * 1. Discrete segmented pixel bricks with 2x2 pixel checkerboard dither shading (Cryo Blue ->
 * Nominal Emerald -> Caution Amber -> Critical Crimson) — zero flat CSS stripes.
 * 2. Deep 2px beveled recessed track with stepped graduation ruler ticks.
 * 3. Outlined 7x5 chunky pixel pointer head + recessed high-contrast readout window on right.
 */
public final class ThermalZoneBar extends Widget<ThermalZoneBar> {

    private final UiSkin.Context skin;
    private Supplier<String> titleSupplier = () -> "TEMP";
    private Supplier<String> valueTextSupplier = () -> "1,420 K";
    private DoubleSupplier ratioSupplier = () -> 0.54;
    private DoubleSupplier targetRatioSupplier = () -> -1.0;
    private Supplier<String> zoneLabelSupplier = () -> "";

    private double displayedRatio = Double.NaN;
    private long lastFrameMs;
    private String lastValueText = "";
    private long valueChangedAtMs;

    public ThermalZoneBar(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(220, 34);
    }

    public ThermalZoneBar title(Supplier<String> s) {
        this.titleSupplier = s == null ? () -> "" : s;
        return this;
    }

    public ThermalZoneBar valueText(Supplier<String> s) {
        this.valueTextSupplier = s == null ? () -> "" : s;
        return this;
    }

    public ThermalZoneBar ratio(DoubleSupplier s) {
        this.ratioSupplier = s == null ? () -> 0.0 : s;
        return this;
    }

    public ThermalZoneBar targetRatio(DoubleSupplier s) {
        this.targetRatioSupplier = s == null ? () -> -1.0 : s;
        return this;
    }

    public ThermalZoneBar zoneLabel(Supplier<String> s) {
        this.zoneLabelSupplier = s == null ? () -> "" : s;
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 84 || h < 26) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        PixelDigitRenderer.drawPixelBevelBox(
            0,
            0,
            w,
            h,
            tk.outline,
            PixelDigitRenderer.brighten(tk.bevelDark, 0.35f),
            PixelDigitRenderer.darken(tk.bevelDark, 0.65f),
            tk.surfaceBg,
            true);
        // Subtle 2x2 pixel texture strip on bottom frame edge
        PixelDigitRenderer.drawDitherStrip(3, h - 4, w - 6, 2, 0x22000000, 0x00000000, 2);

        double targetVal = Math.max(0.0, Math.min(1.0, ratioSupplier.getAsDouble()));
        long now = V8MotionClock.nowMs();
        if (!Double.isFinite(displayedRatio) || lastFrameMs == 0L || V8MotionClock.isPinned()) {
            displayedRatio = targetVal;
        } else {
            float dt = Math.min(0.25f, Math.max(0.001f, (now - lastFrameMs) * 0.001f));
            displayedRatio += (targetVal - displayedRatio) * (1.0 - Math.exp(-dt * 10.0));
        }
        lastFrameMs = now;
        double ratio = displayedRatio;

        String valText = safe(valueTextSupplier.get());
        if (lastValueText.isEmpty()) {
            lastValueText = valText;
        } else if (!valText.equals(lastValueText)) {
            lastValueText = valText;
            valueChangedAtMs = now;
        }
        float valFlash = 0f;
        if (valueChangedAtMs > 0L) {
            float age = V8MotionClock.elapsedScaledMs(valueChangedAtMs);
            if (age >= 0f && age < 220f) valFlash = 1f - V8MotionClock.easeOutCubic(age / 220f);
        }

        int zoneColor = ratio < 0.22 ? 0xFF56C8FF
            : (ratio < 0.62 ? 0xFF42E088 : (ratio < 0.84 ? 0xFFFFB838 : 0xFFFF4D48));
        float hotBreath = ratio >= 0.72 ? V8MotionClock.breath(1300L, 0.84f, 1.0f, 0L) : 1.0f;

        int pad = 5;
        int readoutW = Math.min(64, Math.max(46, w / 4));
        int leftW = w - pad * 2 - readoutW - 5;

        // Top line: indicator pip + title (left) + zone status pill (right)
        GuiDraw.drawRect(pad, 5, 3, 3, PixelDigitRenderer.brighten(zoneColor, valFlash * 0.45f));
        GuiDraw.drawRect(pad, 5, 1, 1, 0xCCFFFFFF);
        String zoneLbl = zoneLabelSupplier.get();
        UiBehaviors.drawFittedSingleLine(
            safe(titleSupplier.get()),
            pad + 6,
            3,
            leftW * 55 / 100 - 6,
            9,
            tk.textPrimary,
            !tk.light,
            Alignment.CenterLeft);
        if (zoneLbl != null && !zoneLbl.isEmpty()) {
            UiBehaviors.drawFittedSingleLine(
                zoneLbl,
                pad + leftW * 55 / 100,
                3,
                leftW * 45 / 100,
                9,
                tk.light ? tk.accent : zoneColor,
                !tk.light,
                Alignment.CenterRight);
        }

        // Right recessed pixel readout screen with stepped corners + corner glint + luminous halo
        int rx = w - pad - readoutW;
        PixelDigitRenderer.drawPixelBevelBox(
            rx,
            4,
            readoutW,
            h - 8,
            0xFF05070A,
            0xFF080C12,
            PixelDigitRenderer.withAlpha(tk.bevelLight, 0x44),
            0xFF0B1016,
            true);
        V8HardwareShaders
            .drawLampBloom(rx, 3, readoutW, h - 6, zoneColor, (0.34f * hotBreath) + valFlash * 0.35f, 2.0f);
        GuiDraw.drawRect(rx + 2, 6, 2, Math.max(4, h - 12), PixelDigitRenderer.brighten(zoneColor, valFlash * 0.45f));
        GuiDraw.drawRect(rx + 2, 6, 1, 2, 0xBBFFFFFF);
        UiBehaviors.drawFittedSingleLine(
            valText,
            rx + 5,
            4,
            readoutW - 8,
            h - 8,
            PixelDigitRenderer.brighten(zoneColor, 0.20f + valFlash * 0.25f),
            false,
            Alignment.Center);

        // Recessed chunky pixel brick scale well
        int barY = 16;
        int barH = Math.max(10, h - 22);
        PixelDigitRenderer.drawPixelBevelBox(
            pad,
            barY,
            leftW,
            barH,
            0xFF05070A,
            0xFF070A0F,
            PixelDigitRenderer.withAlpha(tk.bevelLight, 0x44),
            0xFF0C1016,
            false);

        int bx = pad + 2;
        int by = barY + 2;
        int iw = Math.max(12, leftW - 4);
        int ih = Math.max(5, barH - 4);

        // Discrete chunky pixel bricks (6px wide + 2px dark gap) with 2x2 pixel dither shading!
        int brickW = iw >= 120 ? 6 : 5;
        int gap = 2;
        int pitch = brickW + gap;
        int count = Math.max(6, (iw + gap) / pitch);
        int litCount = (int) Math.round(ratio * count);

        for (int i = 0; i < count; i++) {
            int sx = bx + i * pitch;
            if (sx + 2 > bx + iw) break;
            int bw = Math.min(brickW, bx + iw - sx);
            double frac = (i + 0.5) / count;
            int litCol;
            int dimCol;
            if (frac < 0.22) {
                litCol = 0xFF54C8FF;
                dimCol = 0xFF143144;
            } else if (frac < 0.62) {
                litCol = 0xFF40DE84;
                dimCol = 0xFF133723;
            } else if (frac < 0.84) {
                litCol = 0xFFFFB636;
                dimCol = 0xFF422F10;
            } else {
                litCol = 0xFFFF4C46;
                dimCol = 0xFF421616;
            }

            if (i < litCount) {
                int shade = PixelDigitRenderer.darken(litCol, 0.78f);
                int hi = PixelDigitRenderer.brighten(litCol, 0.35f);
                PixelDigitRenderer.drawDitherStrip(sx, by, bw, ih, litCol, shade, 2);
                GuiDraw.drawRect(sx, by, bw, 1, hi);
                GuiDraw.drawRect(sx, by, 1, ih, hi);
                GuiDraw.drawRect(sx, by + ih - 1, bw, 1, PixelDigitRenderer.darken(litCol, 0.58f));
            } else {
                GuiDraw.drawRect(sx, by, bw, ih, dimCol);
                GuiDraw.drawRect(sx, by + ih - 1, bw, 1, 0x44000000);
            }
            // Graduation ruler notch along bottom frame edge every 2 bricks
            if ((i & 1) == 0 && barY + barH + 1 < h - 1) {
                GuiDraw.drawRect(sx + bw / 2, barY + barH, 1, 2, tk.textMuted);
            }
        }

        // Optional chunky white target threshold notch
        double target = targetRatioSupplier.getAsDouble();
        if (target >= 0.0) {
            int tx = bx + (int) Math.round(Math.max(0.0, Math.min(1.0, target)) * (iw - 3));
            GuiDraw.drawRect(tx - 1, barY, 4, barH, 0xAA05070A);
            GuiDraw.drawRect(tx, barY, 2, barH, 0xFFF2F7FF);
        }

        // Chunky outlined 7x5 stepped pixel cursor pointer head!
        int px = bx + Math.max(3, Math.min(iw - 4, (int) Math.round(ratio * iw)));
        // Dark pixel outline for cursor
        GuiDraw.drawRect(px - 3, barY - 4, 7, 2, 0xFF05070A);
        GuiDraw.drawRect(px - 2, barY - 2, 5, 2, 0xFF05070A);
        GuiDraw.drawRect(px - 1, barY, 3, barH + 1, 0xCC05070A);
        // Bright stepped pixel chevron fill
        GuiDraw.drawRect(px - 2, barY - 3, 5, 1, 0xFFFFFFFF);
        GuiDraw.drawRect(px - 1, barY - 2, 3, 1, PixelDigitRenderer.brighten(zoneColor, 0.35f));
        GuiDraw.drawRect(px, barY - 1, 1, barH + 1, 0xFFFFFFFF);
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
