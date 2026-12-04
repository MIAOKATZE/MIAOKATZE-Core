// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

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
 * V8 Deluxe Shared Module: {@code AnnunciatorLampBank} ("控制室光字牌／联锁报警灯矩阵").
 *
 * <p>
 * Tactile chunky pixel-art control-room backlit push-button annunciator matrix.
 * Each tile is rendered as a stepped-corner 3D pixel keycap ({@link PixelDigitRenderer#drawPixelKeycap})
 * with 2px raised specular cap, 2px dark physical bottom skirt, 2x2 frosted-glass pixel dither sheen,
 * and a 3x3 glowing status jewel LED pip on the left edge.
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
        // Subtle pixel corner bolts on the annunciator chassis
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
        boolean slowPulseOn = ((System.currentTimeMillis() / 1100L) & 1L) == 0L;

        for (int i = 0; i < n; i++) {
            Lamp lamp = lamps.get(i);
            int r = i / cols;
            int c = i % cols;
            int lx = pad + c * (cellW + gap);
            int ly = topY + r * (cellH + gap);
            int lw = (c == cols - 1) ? Math.max(cellW, w - pad - lx) : cellW;
            drawTile(lx, ly, lw, cellH, lamp.label.get(), lamp.state.get(), slowPulseOn);
        }
    }

    private void drawTile(int x, int y, int w, int h, String label, LampState state, boolean pulseOn) {
        if (state == null) state = LampState.OFF;
        int bg;
        int hiRim;
        int loSkirt;
        int pipCol;
        int fg;
        boolean recessed = false;
        boolean lit = true;
        switch (state) {
            case OK:
                bg = 0xFF1A5231;
                hiRim = 0xFF5CF298;
                loSkirt = 0xFF0D2E1B;
                pipCol = 0xFF7CFFB0;
                fg = 0xFFECFFF3;
                break;
            case INFO:
                bg = 0xFF18435D;
                hiRim = 0xFF7AD6FF;
                loSkirt = 0xFF0D2536;
                pipCol = 0xFFAEEBFF;
                fg = 0xFFEAF8FF;
                break;
            case WARN:
                bg = 0xFF664412;
                hiRim = 0xFFFFCC52;
                loSkirt = 0xFF382307;
                pipCol = 0xFFFFE082;
                fg = 0xFFFFF6DB;
                break;
            case FAULT:
                bg = 0xFF681E1E;
                hiRim = 0xFFFF685C;
                loSkirt = 0xFF380D0D;
                pipCol = 0xFFFF9086;
                fg = 0xFFFFECEA;
                break;
            case BLINK_WARN:
                if (pulseOn) {
                    bg = 0xFF785112;
                    hiRim = 0xFFFFD45E;
                    loSkirt = 0xFF402907;
                    pipCol = 0xFFFFE899;
                    fg = 0xFFFFF8E0;
                } else {
                    bg = 0xFF342716;
                    hiRim = 0xFF9C762A;
                    loSkirt = 0xFF1B140B;
                    pipCol = 0xFFA88438;
                    fg = 0xFFD4BA84;
                }
                break;
            case BLINK_FAULT:
                if (pulseOn) {
                    bg = 0xFF7C2020;
                    hiRim = 0xFFFF6258;
                    loSkirt = 0xFF400E0E;
                    pipCol = 0xFFFF9B94;
                    fg = 0xFFFFEFED;
                } else {
                    bg = 0xFF32181A;
                    hiRim = 0xFF963A3A;
                    loSkirt = 0xFF1A0C0E;
                    pipCol = 0xFFA84848;
                    fg = 0xFFD49898;
                }
                break;
            case OFF:
            default:
                bg = 0xFF191E25;
                hiRim = 0xFF3B4452;
                loSkirt = 0xFF0C0F14;
                pipCol = 0xFF2B323D;
                fg = 0xFF6B7788;
                recessed = true;
                lit = false;
                break;
        }

        PixelDigitRenderer.drawPixelKeycap(x, y, w, h, bg, hiRim, loSkirt, 0xFF07090D, recessed, true);

        if (lit) {
            // Pixel-quantized GLSL backlit diffuser bloom & soft outer halo bleeding onto bezel!
            float bloomAmt = (state == LampState.BLINK_WARN || state == LampState.BLINK_FAULT)
                ? (pulseOn ? 0.62f : 0.16f)
                : 0.48f;
            V8HardwareShaders.drawLampBloom(x - 2, y - 2, w + 4, h + 4, hiRim, bloomAmt, 2.0f);
        }

        int textX = x + 4;
        int textW = Math.max(12, w - 8);
        if (w >= 46) {
            // Left 3x3 pixel LED jewel pip inside the tactile keycap
            int px = x + 5;
            int py = y + (h - 4) / 2;
            GuiDraw.drawRect(px - 1, py - 1, 5, 5, 0x8805070A);
            GuiDraw.drawRect(px, py, 3, 3, pipCol);
            if (lit) {
                GuiDraw.drawRect(px, py, 1, 1, 0xFFFFFFFF);
            }
            textX = x + 11;
            textW = Math.max(10, w - 15);
        }
        int ty = y + Math.max(1, (h - (recessed ? 8 : 10)) / 2);
        UiBehaviors.drawFittedSingleLine(label == null ? "" : label, textX, ty, textW, 9, fg, true, Alignment.Center);
    }
}
