// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code AnnunciatorLampBank} ("控制室光字牌／带灯联锁状态矩阵").
 *
 * <p>
 * Tactile industrial backlit annunciator matrix with unmistakable ON vs OFF distinction:
 * 1. Stepped-corner 3D pixel keycaps with frosted-glass dither sheen and physical raised/recessed depth.
 * 2. Dedicated recessed 5x5 jewel lamp lens on the left (dark unlit lens when OFF, radiant core +
 * specular glint + localized GLSL bloom halo when ON).
 * 3. Smooth {@link V8MotionClock}-driven breathing & double-flash fault dynamics (zero harsh 1-bit blink).
 */
public final class AnnunciatorLampBank extends Widget<AnnunciatorLampBank> {

    public enum LampState {
        OFF,
        OK,
        INFO,
        WARN,
        FAULT,
        BLINK_WARN,
        BLINK_FAULT
    }

    public static final class Lamp {

        public final String id;
        public final Supplier<String> label;
        public final Supplier<LampState> state;

        public Lamp(String id, Supplier<String> label, Supplier<LampState> state) {
            this.id = id;
            this.label = label == null ? () -> "" : label;
            this.state = state == null ? () -> LampState.OFF : state;
        }
    }

    private final UiSkin.Context skin;
    private final List<Lamp> lamps = new ArrayList<Lamp>();
    private int columns = 4;
    private Supplier<String> titleSupplier = () -> "";

    public AnnunciatorLampBank(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(220, 46);
    }

    public AnnunciatorLampBank title(Supplier<String> supplier) {
        this.titleSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public AnnunciatorLampBank columns(int cols) {
        this.columns = Math.max(1, cols);
        return this;
    }

    public AnnunciatorLampBank addLamp(String id, Supplier<String> label, Supplier<LampState> state) {
        lamps.add(new Lamp(id, label, state));
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 44 || h < 22) return;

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
        PixelDigitRenderer.drawPixelScrew(2, 2, tk.bevelLight, tk.surfaceBg, tk.outline);
        PixelDigitRenderer.drawPixelScrew(w - 5, 2, tk.bevelLight, tk.surfaceBg, tk.outline);

        String title = titleSupplier.get();
        boolean hasTitle = title != null && !title.isEmpty() && h >= 34;
        int topY = 4;
        if (hasTitle) {
            UiBehaviors.drawFittedSingleLine(
                title,
                8,
                3,
                w - 16,
                9,
                tk.light ? tk.accent : tk.accentBright,
                !tk.light,
                Alignment.CenterLeft);
            GuiDraw.drawRect(4, 13, w - 8, 1, tk.outline);
            GuiDraw.drawRect(4, 14, w - 8, 1, PixelDigitRenderer.withAlpha(tk.bevelLight, 0x33));
            topY = 17;
        }

        int n = lamps.size();
        if (n == 0) return;
        int cols = Math.min(columns, n);
        int rows = (n + cols - 1) / cols;
        int pad = 4;
        int gap = 3;
        int availW = Math.max(16, w - pad * 2);
        int availH = Math.max(12, h - topY - pad);
        int cellW = Math.max(24, (availW - gap * (cols - 1)) / cols);
        int cellH = Math.max(13, (availH - gap * (rows - 1)) / rows);

        for (int i = 0; i < n; i++) {
            Lamp lamp = lamps.get(i);
            int r = i / cols;
            int c = i % cols;
            int lx = pad + c * (cellW + gap);
            int ly = topY + r * (cellH + gap);
            int lw = (c == cols - 1) ? Math.max(cellW, w - pad - lx) : cellW;
            drawTile(lx, ly, lw, cellH, lamp.label.get(), lamp.state.get(), i);
        }
    }

    private void drawTile(int x, int y, int w, int h, String label, LampState state, int idx) {
        if (state == null) state = LampState.OFF;
        int bg;
        int hiRim;
        int loSkirt;
        int pipCol;
        int fg;
        boolean recessed = false;
        boolean lit = true;
        float glowLevel = 0.50f;

        float steadyBreath = V8MotionClock.breath(2400L, 0.90f, 1.0f, idx * 290L);
        float warnWave = V8MotionClock.breath(1300L, 0.28f, 1.0f, idx * 170L);
        // Urgent double-pulse waveform for BLINK_FAULT
        long fPhase = Math.floorMod(V8MotionClock.nowMs(), 1200L);
        float faultPulse = (fPhase < 180L || (fPhase >= 280L && fPhase < 460L)) ? 1.0f : 0.26f;

        switch (state) {
            case OK:
                bg = 0xFF1A5834;
                hiRim = 0xFF62F59D;
                loSkirt = 0xFF0C2E1A;
                pipCol = 0xFF7EFFB2;
                fg = 0xFFF0FFF5;
                glowLevel = 0.52f * steadyBreath;
                break;
            case INFO:
                bg = 0xFF184864;
                hiRim = 0xFF7EDBFF;
                loSkirt = 0xFF0C2536;
                pipCol = 0xFFB2EEFF;
                fg = 0xFFEFF9FF;
                glowLevel = 0.48f * steadyBreath;
                break;
            case WARN:
                bg = 0xFF6B4712;
                hiRim = 0xFFFFD058;
                loSkirt = 0xFF382307;
                pipCol = 0xFFFFE588;
                fg = 0xFFFFF8E2;
                glowLevel = 0.54f * steadyBreath;
                break;
            case FAULT:
                bg = 0xFF6E1E1E;
                hiRim = 0xFFFF6A5E;
                loSkirt = 0xFF380D0D;
                pipCol = 0xFFFF968E;
                fg = 0xFFFFF0EE;
                glowLevel = 0.58f * steadyBreath;
                break;
            case BLINK_WARN:
                bg = V8MotionClock.mixArgb(0xFF342716, 0xFF7E5512, warnWave);
                hiRim = V8MotionClock.mixArgb(0xFF9E782C, 0xFFFFDC66, warnWave);
                loSkirt = 0xFF281B09;
                pipCol = V8MotionClock.mixArgb(0xFFA88438, 0xFFFFEE9E, warnWave);
                fg = V8MotionClock.mixArgb(0xFFD6BE88, 0xFFFFFAE6, warnWave);
                glowLevel = 0.18f + 0.52f * warnWave;
                break;
            case BLINK_FAULT:
                bg = V8MotionClock.mixArgb(0xFF32181A, 0xFF862020, faultPulse);
                hiRim = V8MotionClock.mixArgb(0xFF963A3A, 0xFFFF685C, faultPulse);
                loSkirt = 0xFF280B0C;
                pipCol = V8MotionClock.mixArgb(0xFFA84848, 0xFFFFA8A0, faultPulse);
                fg = V8MotionClock.mixArgb(0xFFD49898, 0xFFFFF2F0, faultPulse);
                glowLevel = 0.16f + 0.58f * faultPulse;
                break;
            case OFF:
            default:
                bg = 0xFF171C23;
                hiRim = 0xFF38414F;
                loSkirt = 0xFF0A0D12;
                pipCol = 0xFF232A34;
                fg = 0xFF728092;
                recessed = true;
                lit = false;
                glowLevel = 0f;
                break;
        }

        PixelDigitRenderer.drawPixelKeycap(x, y, w, h, bg, hiRim, loSkirt, 0xFF07090D, recessed, true);

        if (lit) {
            // Subtle bottom accent edge + soft backlit diffuser glow across tile
            GuiDraw.drawRect(x + 2, y + h - 3, Math.max(2, w - 4), 1, PixelDigitRenderer.withAlpha(hiRim, 0x88));
            V8HardwareShaders.drawLampBloom(x - 2, y - 2, w + 4, h + 4, hiRim, glowLevel, 2.0f);
        }

        int textX = x + 4;
        int textW = Math.max(12, w - 8);
        if (w >= 46) {
            // Recessed 5x5 physical jewel lamp window (dark glass when OFF, glowing lens when ON)
            int lensSize = h >= 18 ? 5 : 4;
            int px = x + 5;
            int py = y + (h - lensSize) / 2 - (recessed ? 0 : 1);
            GuiDraw.drawRect(px - 1, py - 1, lensSize + 2, lensSize + 2, 0xCC04060A);
            GuiDraw.drawRect(px, py, lensSize, lensSize, pipCol);
            if (lit) {
                GuiDraw.drawRect(px, py, 2, 1, 0xEEFFFFFF);
                GuiDraw.drawRect(px, py + 1, 1, 1, 0xCCFFFFFF);
                V8HardwareShaders.drawLampBloom(
                    px - 4,
                    py - 4,
                    lensSize + 8,
                    lensSize + 8,
                    pipCol,
                    Math.min(0.85f, glowLevel * 1.35f),
                    1.0f);
            } else {
                GuiDraw.drawRect(px + 1, py + 1, 1, 1, 0x33FFFFFF);
            }
            textX = x + 13;
            textW = Math.max(10, w - 17);
        }
        int ty = y + Math.max(1, (h - (recessed ? 9 : 11)) / 2);
        UiBehaviors.drawFittedSingleLine(label == null ? "" : label, textX, ty, textW, 9, fg, true, Alignment.Center);
    }
}
