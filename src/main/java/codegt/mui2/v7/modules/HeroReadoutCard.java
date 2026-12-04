// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.text.TextRenderer;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Deluxe Shared Module: {@code HeroReadoutCard} ("巨幅大号概率／主指标数显卡").
 *
 * <p>
 * Designed with generous, commanding control-room proportions and ZERO scattered micro-clutter:
 * 1. Top row: Clean metric title + glowing corner status jewel (NO tiny floating delta clutter).
 * 2. Dominant Hero Screen: Auto-fits chunky 2x-3x (14px-21px tall!) glowing pixel numerals
 * inside a stepped recessed instrument window with restrained GLSL pixel-quantized glow.
 * 3. Chunky 10-brick dithered pixel LED progress bar + white next-second forecast marker.
 * 4. Single unified, aligned bottom line ({@code -> 54.156%} left, {@code +0.156%/s} right) on wide
 * cards, or omitted cleanly on compact narrow cards so the giant readout stays bold and uncluttered.
 */
public final class HeroReadoutCard extends Widget<HeroReadoutCard> {

    public enum ReadoutStyle {
        BOLD_HERO,
        TRAFFIC_LED,
        NIXIE,
        MFD_SCANLINE
    }

    private final UiSkin.Context skin;
    private Supplier<String> titleSupplier = () -> "";
    private Supplier<String> currentTextSupplier = () -> "0.00%";
    private Supplier<String> nextTextSupplier = () -> "";
    private Supplier<String> deltaTextSupplier = () -> "";
    private DoubleSupplier ratioSupplier = () -> Double.NaN;
    private DoubleSupplier nextRatioSupplier = () -> -1.0;
    private IntSupplier accentColorSupplier;
    private IntSupplier deltaColorSupplier;
    private Supplier<ReadoutStyle> styleSupplier = () -> ReadoutStyle.BOLD_HERO;
    private Supplier<String> tooltipSupplier = () -> "";

    public HeroReadoutCard(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(148, 66);
        tooltipBuilder(t -> {
            String tip = tooltipSupplier.get();
            if (tip != null && !tip.isEmpty()) t.addLine(IKey.str(tip));
        }).tooltipAutoUpdate(true);
    }

    public HeroReadoutCard title(Supplier<String> supplier) {
        this.titleSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public HeroReadoutCard currentText(Supplier<String> supplier) {
        this.currentTextSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public HeroReadoutCard nextText(Supplier<String> supplier) {
        this.nextTextSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public HeroReadoutCard deltaText(Supplier<String> supplier) {
        this.deltaTextSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    /** Pass no ratio, or return NaN, for a readout without a defined scale. */
    public HeroReadoutCard ratio(DoubleSupplier supplier) {
        this.ratioSupplier = supplier == null ? () -> Double.NaN : supplier;
        return this;
    }

    public HeroReadoutCard nextRatio(DoubleSupplier supplier) {
        this.nextRatioSupplier = supplier == null ? () -> -1.0 : supplier;
        return this;
    }

    public HeroReadoutCard barColor(IntSupplier supplier) {
        this.accentColorSupplier = supplier;
        return this;
    }

    public HeroReadoutCard deltaColor(IntSupplier supplier) {
        this.deltaColorSupplier = supplier;
        return this;
    }

    public HeroReadoutCard readoutStyle(Supplier<ReadoutStyle> supplier) {
        this.styleSupplier = supplier == null ? () -> ReadoutStyle.BOLD_HERO : supplier;
        return this;
    }

    public HeroReadoutCard readoutStyle(ReadoutStyle style) {
        final ReadoutStyle s = style == null ? ReadoutStyle.BOLD_HERO : style;
        this.styleSupplier = () -> s;
        return this;
    }

    public HeroReadoutCard hoverSummary(Supplier<String> supplier) {
        this.tooltipSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        int w = getArea().width;
        int h = getArea().height;
        if (w < 56 || h < 32) return;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        int rawAccent = accentColorSupplier != null ? accentColorSupplier.getAsInt() : tk.accentBright;
        int titleCol = tk.light ? darkenForLightBg(rawAccent) : rawAccent;
        int deltaCol = deltaColorSupplier != null ? deltaColorSupplier.getAsInt() : tk.textMuted;
        if (tk.light) deltaCol = darkenForLightBg(deltaCol);

        ReadoutStyle style = styleSupplier.get();
        if (style == null) style = ReadoutStyle.BOLD_HERO;

        // Stepped-corner chunky pixel bevel card chassis
        PixelDigitRenderer.drawPixelBevelBox(
            0,
            0,
            w,
            h,
            tk.outline,
            PixelDigitRenderer.brighten(tk.bevelDark, 0.32f),
            PixelDigitRenderer.darken(tk.bevelDark, 0.65f),
            tk.surfaceBg,
            true);
        // Signature top color stripe
        GuiDraw.drawRect(3, 2, Math.max(4, w - 6), 2, rawAccent);

        String title = safe(titleSupplier.get());
        String cur = safe(currentTextSupplier.get());
        String next = safe(nextTextSupplier.get());
        String delta = safe(deltaTextSupplier.get());
        double ratio = ratioSupplier.getAsDouble();
        boolean hasBar = Double.isFinite(ratio);

        int pad = 4;
        int innerW = Math.max(20, w - pad * 2);

        if (h >= 54) {
            // FULL COMMANDING HERO MODE (wide control-room card, e.g. 58..72px tall)
            // Row 1: Clean metric title ONLY + right-corner glowing status jewel (NO scattered tiny numbers!)
            UiBehaviors.drawFittedSingleLine(
                title,
                pad + 1,
                5,
                Math.max(24, innerW - 12),
                9,
                titleCol,
                !tk.light,
                Alignment.CenterLeft);
            GuiDraw.drawRect(w - pad - 5, 7, 4, 4, rawAccent);
            GuiDraw.drawRect(w - pad - 5, 7, 1, 1, 0xEEFFFFFF);

            // Row 2: Generous recessed dark instrument screen housing MASSIVE 2x-3x (14px-21px!) glowing digits!
            int wellY = 15;
            int barH = 7;
            int footH = 10;
            int wellH = hasBar ? Math.max(22, h - wellY - barH - footH - 6)
                : h - wellY - (next.isEmpty() && delta.isEmpty() ? 4 : 15);
            drawHeroScreenWell(pad, wellY, innerW, wellH, cur, rawAccent, style);

            // Row 3: Chunky 10-brick dithered pixel LED bar + white next-second forecast marker
            if (hasBar) {
                int barY = wellY + wellH + 3;
                drawSegmentedBar(pad, barY, innerW, barH, ratio, nextRatioSupplier.getAsDouble(), rawAccent, tk);
            }

            // Row 4: Single clean unified forecast line (next on left, delta on right — ZERO clutter!)
            int footY = h - 11;
            int leftW = delta.isEmpty() ? innerW : Math.max(32, innerW * 52 / 100);
            UiBehaviors.drawFittedSingleLine(next, pad, footY, leftW, 9, tk.textMuted, !tk.light, Alignment.CenterLeft);
            if (!delta.isEmpty()) {
                UiBehaviors.drawFittedSingleLine(
                    delta,
                    pad + leftW,
                    footY,
                    Math.max(20, innerW - leftW),
                    9,
                    deltaCol,
                    !tk.light,
                    Alignment.CenterRight);
            }
        } else {
            // COMPACT BOLD MODE (narrow 380x240, e.g. 38..53px tall)
            // Row 1: Full-width clean title (ZERO truncation of 奇点超限 / 结构失稳 / 维度撕裂!)
            UiBehaviors
                .drawFittedSingleLine(title, pad + 1, 4, innerW - 2, 9, titleCol, !tk.light, Alignment.CenterLeft);

            // Row 2: Dedicated uncluttered hero screen well (BIG bold centered readout, NO squeezed tiny delta!)
            int wellY = 14;
            int barH = 6;
            int wellH = hasBar ? Math.max(16, h - wellY - barH - 4) : h - wellY - 4;
            drawHeroScreenWell(pad, wellY, innerW, wellH, cur, rawAccent, style);

            // Row 3: Chunky 8-brick pixel bar + white forecast marker
            if (hasBar) {
                drawSegmentedBar(
                    pad,
                    h - barH - 2,
                    innerW,
                    barH,
                    ratio,
                    nextRatioSupplier.getAsDouble(),
                    rawAccent,
                    tk);
            }
        }
    }

    private void drawHeroScreenWell(int x, int y, int w, int h, String text, int accent, ReadoutStyle style) {
        int bg = style == ReadoutStyle.NIXIE ? 0xFF140B08
            : (style == ReadoutStyle.TRAFFIC_LED ? 0xFF06080B : 0xFF0A0F15);
        PixelDigitRenderer.drawPixelBevelBox(
            x,
            y,
            w,
            h,
            0xFF040609,
            0xFF05080C,
            PixelDigitRenderer.withAlpha(accent, 0x35),
            bg,
            false);
        // Subtle 2px colored left edge indicator
        GuiDraw.drawRect(x + 1, y + 2, 2, Math.max(2, h - 4), PixelDigitRenderer.withAlpha(accent, 0xAA));

        if (style == ReadoutStyle.MFD_SCANLINE || style == ReadoutStyle.BOLD_HERO) {
            for (int sy = y + 2; sy < y + h - 1; sy += 2) {
                GuiDraw.drawRect(x + 3, sy, Math.max(1, w - 4), 1, 0x16000000);
            }
        }

        if (needsFontFallback(text)) {
            drawFontReadout(text, x, y, w, h, accent);
            return;
        }

        if (style == ReadoutStyle.TRAFFIC_LED) {
            V8HardwareShaders.drawLampBloom(x + 2, y + 1, Math.max(4, w - 4), Math.max(4, h - 2), accent, 0.28f, 2.0f);
            int dot = 1;
            int gap = 1;
            int charGap = 1;
            for (int cand = 3; cand >= 1; cand--) {
                int cg = cand >= 2 ? cand : 1;
                int tw = PixelDigitRenderer.measureDotMatrixWidth(text, cand, gap, cg);
                int th = PixelDigitRenderer.measureDotMatrixHeight(cand, gap);
                if (tw <= w - 10 && th <= h - 4) {
                    dot = cand;
                    charGap = cg;
                    break;
                }
            }
            int tw = PixelDigitRenderer.measureDotMatrixWidth(text, dot, gap, charGap);
            int th = PixelDigitRenderer.measureDotMatrixHeight(dot, gap);
            if (tw <= w - 6 && th <= h - 2) {
                int ox = x + 3 + (w - 6 - tw) / 2;
                int oy = y + (h - th) / 2;
                PixelDigitRenderer.drawDotMatrixString(text, ox, oy, dot, gap, charGap, accent, 0xFF151B22, true);
                return;
            }
        } else if (style == ReadoutStyle.NIXIE) {
            for (int mx = x + 4; mx < x + w - 2; mx += 4) {
                GuiDraw.drawRect(mx, y + 1, 1, h - 2, 0x26704220);
            }
            int len = Math.max(1, text.length());
            int cellW = Math.min(22, (w - 10) / len);
            if (cellW >= 7 && h >= 14) {
                int startX = x + 5 + ((w - 10) - cellW * len) / 2;
                for (int i = 0; i < len; i++) {
                    PixelDigitRenderer
                        .drawNixieGlyph(text.charAt(i), startX + i * cellW, y + 2, cellW, h - 4, 0xFFFF8822);
                }
                V8HardwareShaders
                    .drawNixieGlass(x + 1, y + 1, Math.max(4, w - 2), Math.max(4, h - 2), 0xFFFF7C1A, 0.50f);
                return;
            }
        }

        // BOLD_HERO & MFD_SCANLINE: Auto-scale from 3x (21px TALL!!) -> 2x (14px TALL!) -> 1x so digits dominate!
        V8HardwareShaders.drawLampBloom(x + 2, y + 1, Math.max(4, w - 4), Math.max(4, h - 2), accent, 0.24f, 2.0f);
        if (style == ReadoutStyle.MFD_SCANLINE) {
            V8HardwareShaders.drawCrtPhosphor(x + 1, y + 1, Math.max(4, w - 2), Math.max(4, h - 2), accent, 0.38f);
            int pip = PixelDigitRenderer.withAlpha(accent, 0x77);
            GuiDraw.drawRect(x + 5, y + 2, 4, 1, pip);
            GuiDraw.drawRect(x + w - 9, y + 2, 4, 1, pip);
            GuiDraw.drawRect(x + 5, y + h - 3, 4, 1, pip);
            GuiDraw.drawRect(x + w - 9, y + h - 3, 4, 1, pip);
        }

        int bestScale = 0;
        int bestGap = 2;
        for (int s = 3; s >= 1; s--) {
            if (7 * s > h - 4) continue;
            for (int cg = s; cg >= 1; cg--) {
                int sw = PixelDigitRenderer.measureSolidBoldWidth(text, s, cg);
                if (sw <= w - 10) {
                    bestScale = s;
                    bestGap = cg;
                    break;
                }
            }
            if (bestScale > 0) break;
        }

        if (bestScale > 0) {
            int sw = PixelDigitRenderer.measureSolidBoldWidth(text, bestScale, bestGap);
            int sh = 7 * bestScale;
            int ox = x + 3 + (w - 6 - sw) / 2;
            int oy = y + (h - sh) / 2;
            PixelDigitRenderer
                .drawSolidBoldString(text, ox, oy, bestScale, bestGap, PixelDigitRenderer.brighten(accent, 0.16f));
            return;
        }

        drawFontReadout(text, x, y, w, h, accent);
    }

    private static boolean needsFontFallback(String text) {
        String[] space = PixelDigitRenderer.glyph(' ');
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if (character != ' ' && PixelDigitRenderer.glyph(character) == space) return true;
        }
        return false;
    }

    private static void drawFontReadout(String text, int x, int y, int w, int h, int accent) {
        int color = PixelDigitRenderer.brighten(accent, 0.16f);
        int width = w - 8;
        int measured = TextRenderer.getFontRenderer()
            .getStringWidth(text);
        if (measured * 0.75f > width - 2) {
            UiBehaviors.drawFittedSingleLine(text, x + 4, y + 1, width, h - 2, color, true, Alignment.Center);
        } else {
            PixelDigitRenderer.drawScaledHeroText(text, x + 4, y + 1, width, h - 2, 2.0f, color, true);
        }
    }

    private static void drawSegmentedBar(int x, int y, int w, int h, double ratio, double nextRatio, int fillCol,
        V7ModuleSkinAssets.Tokens tk) {
        double clamped = Math.max(0.0, Math.min(1.0, ratio));
        GuiDraw.drawRect(x, y, w, h, 0xFF0A0E14);
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, tk.outline);
        int innerW = Math.max(4, w - 4);
        int innerH = Math.max(3, h - 2);
        int segs = innerW >= 72 ? 10 : 8;
        int gap = 2;
        int segW = Math.max(2, (innerW - gap * (segs - 1)) / segs);
        int lit = (int) Math.floor(clamped * segs + 0.0001);
        double partial = clamped * segs - lit;
        int hi = PixelDigitRenderer.brighten(fillCol, 0.35f);
        int lo = PixelDigitRenderer.darken(fillCol, 0.68f);

        for (int i = 0; i < segs; i++) {
            int sx = x + 2 + i * (segW + gap);
            if (sx + segW > x + w - 2) break;
            if (i < lit) {
                PixelDigitRenderer
                    .drawDitherStrip(sx, y + 1, segW, innerH, fillCol, PixelDigitRenderer.darken(fillCol, 0.82f), 2);
                GuiDraw.drawRect(sx, y + 1, segW, 1, hi);
                GuiDraw.drawRect(sx, y + innerH, segW, 1, lo);
            } else if (i == lit && partial > 0.10) {
                int pw = Math.max(2, (int) Math.round(segW * partial));
                GuiDraw.drawRect(sx, y + 1, segW, innerH, 0xFF151C24);
                GuiDraw.drawRect(sx, y + 1, pw, innerH, fillCol);
                GuiDraw.drawRect(sx, y + 1, pw, 1, hi);
            } else {
                GuiDraw.drawRect(sx, y + 1, segW, innerH, 0xFF151C24);
            }
        }
        if (nextRatio >= 0.0) {
            double nc = Math.max(0.0, Math.min(1.0, nextRatio));
            int tx = x + 2 + (int) Math.round(nc * (innerW - 2));
            GuiDraw.drawRect(tx - 1, y, 4, h, 0xAA05070A);
            GuiDraw.drawRect(tx, y, 2, h, 0xFFF5FAFF);
        }
    }

    private static int darkenForLightBg(int argb) {
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        int luma = (r * 299 + g * 587 + b * 114) / 1000;
        if (luma <= 120) return argb;
        float k = 0.58f;
        return 0xFF000000 | (Math.round(r * k) << 16) | (Math.round(g * k) << 8) | Math.round(b * k);
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
