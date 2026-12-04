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
import com.cleanroommc.modularui.widget.sizer.Area;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/** Primary metric with an interchangeable readout, optional scale and forecast. */
public final class HeroReadoutCard extends Widget<HeroReadoutCard> {

    public enum ReadoutStyle {
        BOLD_HERO,
        TRAFFIC_LED,
        NIXIE,
        MFD_SCANLINE,
        LCD
    }

    private static final float PULSE_MS = 240f;
    // Dot size, intra-letter gap and gap between letters, from the roomy glass to the smallest well.
    private static final int[][] MATRIX_SIZES = { { 4, 2, 8 }, { 3, 2, 7 }, { 2, 2, 6 }, { 2, 1, 4 }, { 1, 1, 3 },
        { 1, 0, 1 } };
    private static final int[][] EXPANDED_LENSES = { { 3, 2 }, { 3, 1 }, { 2, 1 } };
    private static final float[][] MIXED_LENSES = { { 3, 1 }, { 2, 1 }, { 1.5f, 0.5f }, { 1, 0.5f }, { 0.5f, 0.5f } };

    private final UiSkin.Context skin;
    private final SegmentReadout.LcdInk lcdInk = new SegmentReadout.LcdInk();
    private Supplier<String> titleSupplier = () -> "";
    private Supplier<String> currentTextSupplier = () -> "0.00%";
    private Supplier<String> unitSupplier;
    private Supplier<String> nextTextSupplier = () -> "";
    private Supplier<String> deltaTextSupplier = () -> "";
    private DoubleSupplier ratioSupplier = () -> Double.NaN;
    private DoubleSupplier nextRatioSupplier = () -> -1.0;
    private IntSupplier accentColorSupplier;
    private IntSupplier deltaColorSupplier;
    private Supplier<ReadoutStyle> styleSupplier = () -> ReadoutStyle.BOLD_HERO;
    private Supplier<String> tooltipSupplier = () -> "";

    private String lastCurText;
    private String previousCurText = "";
    private long curChangedAtMs = Long.MIN_VALUE;
    private double displayedRatio = Double.NaN;
    private double displayedNextRatio = Double.NaN;
    private long lastFrameMs;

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

    /** Optional unit placed beside the value. */
    public HeroReadoutCard unit(Supplier<String> supplier) {
        this.unitSupplier = supplier;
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

    /** Optional helper for workbench replays to preview a deterministic value-change surge. */
    public HeroReadoutCard previewChangePulse(long elapsedMs) {
        lastCurText = safe(currentTextSupplier.get());
        previousCurText = lastCurText;
        curChangedAtMs = V8MotionClock.nowMs() - Math.max(0L, elapsedMs);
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

        String title = safe(titleSupplier.get());
        String cur = safe(currentTextSupplier.get());
        String unit = unitSupplier != null ? safe(unitSupplier.get()) : "";
        String next = safe(nextTextSupplier.get());
        String delta = safe(deltaTextSupplier.get());
        double targetRatio = ratioSupplier.getAsDouble();
        double targetNext = nextRatioSupplier.getAsDouble();
        boolean hasBar = Double.isFinite(targetRatio);

        long now = V8MotionClock.nowMs();
        if (lastCurText != null && !cur.equals(lastCurText)) {
            previousCurText = lastCurText;
            curChangedAtMs = now;
        }
        lastCurText = cur;
        float change = curChangedAtMs == Long.MIN_VALUE ? 1f
            : V8MotionClock.clamp01(V8MotionClock.elapsedScaledMs(curChangedAtMs) / PULSE_MS);
        float changePulse = 1f - V8MotionClock.easeOutCubic(change);

        double drawRatio = targetRatio;
        double drawNext = targetNext;
        if (hasBar) {
            if (!Double.isFinite(displayedRatio) || lastFrameMs == 0L || V8MotionClock.isPinned()) {
                displayedRatio = targetRatio;
            } else {
                float dt = Math.min(0.25f, Math.max(0.001f, (now - lastFrameMs) * 0.001f));
                double alpha = 1.0 - Math.exp(-dt * 12.0);
                displayedRatio += (targetRatio - displayedRatio) * alpha;
            }
            drawRatio = displayedRatio;
        }
        if (targetNext >= 0.0) {
            if (!Double.isFinite(displayedNextRatio) || lastFrameMs == 0L || V8MotionClock.isPinned()) {
                displayedNextRatio = targetNext;
            } else {
                float dt = Math.min(0.25f, Math.max(0.001f, (now - lastFrameMs) * 0.001f));
                double alpha = 1.0 - Math.exp(-dt * 12.0);
                displayedNextRatio += (targetNext - displayedNextRatio) * alpha;
            }
            drawNext = displayedNextRatio;
        }
        lastFrameMs = now;

        ReadoutText readout = ReadoutText.of(cur, unit);
        if (style == ReadoutStyle.LCD) {
            drawLcdCard(w, h, readout, title, next, delta, tk, rawAccent, titleCol, deltaCol, drawRatio, drawNext);
            return;
        }

        lcdInk.clear();
        drawCardFrame(0, 0, w, h, tk, rawAccent);
        int pitch = DisplayPixelSurface.pitch(w, h);
        int pad = 4;
        int innerW = Math.max(20, w - pad * 2);

        if (h >= 54) {
            UiBehaviors.drawFittedSingleLine(
                title,
                pad + 1,
                5,
                Math.max(24, innerW - 12),
                9,
                titleCol,
                !tk.light,
                Alignment.CenterLeft);
            float jewelBreath = V8MotionClock.breath(2100L, 0.72f, 1.0f, 0L);
            int jx = w - pad - 5;
            GuiDraw.drawRect(jx, 7, 4, 4, PixelDigitRenderer.brighten(rawAccent, changePulse * 0.45f));
            GuiDraw.drawRect(jx, 7, 1, 1, 0xEEFFFFFF);
            V8HardwareShaders
                .drawLampBloom(jx - 3, 4, 10, 10, rawAccent, (0.42f * jewelBreath) + changePulse * 0.45f, 1.0f);

            boolean hasFooter = !next.isEmpty() || !delta.isEmpty();
            int bottom = hasFooter ? h - 13 : h - 3;
            int barH = 7;
            int barY = bottom - barH;
            int wellY = 15;
            int wellH = (hasBar ? barY - 3 : bottom) - wellY;
            drawHeroScreenWell(pad, wellY, innerW, wellH, readout, rawAccent, style, change, changePulse, pitch);

            if (hasBar) {
                drawSegmentedBar(pad, barY, innerW, barH, drawRatio, drawNext, rawAccent, tk, changePulse);
            }

            int footY = h - 11;
            int leftW = next.isEmpty() ? 0 : (delta.isEmpty() ? innerW : innerW / 2);
            if (!next.isEmpty()) {
                UiBehaviors
                    .drawFittedSingleLine(next, pad, footY, leftW, 9, tk.textMuted, !tk.light, Alignment.CenterLeft);
            }
            if (!delta.isEmpty()) {
                UiBehaviors.drawFittedSingleLine(
                    delta,
                    pad + leftW,
                    footY,
                    innerW - leftW,
                    9,
                    deltaCol,
                    !tk.light,
                    Alignment.CenterRight);
            }
        } else {
            UiBehaviors
                .drawFittedSingleLine(title, pad + 1, 4, innerW - 2, 9, titleCol, !tk.light, Alignment.CenterLeft);

            int wellY = 14;
            int barH = h < 38 ? 5 : 6;
            int barY = h - barH - 2;
            int wellH = (hasBar ? barY - 2 : h - 4) - wellY;
            drawHeroScreenWell(pad, wellY, innerW, wellH, readout, rawAccent, style, change, changePulse, pitch);

            if (hasBar) {
                drawSegmentedBar(pad, barY, innerW, barH, drawRatio, drawNext, rawAccent, tk, changePulse);
            }
        }
    }

    private static void drawCardFrame(int x, int y, int w, int h, V7ModuleSkinAssets.Tokens tk, int accent) {
        PixelDigitRenderer.drawPixelBevelBox(
            x,
            y,
            w,
            h,
            tk.outline,
            PixelDigitRenderer.brighten(tk.bevelDark, 0.34f),
            PixelDigitRenderer.darken(tk.bevelDark, 0.62f),
            tk.surfaceBg,
            true);
        GuiDraw.drawRect(x + 3, y + 2, w - 6, 2, accent);
    }

    private void drawHeroScreenWell(int x, int y, int w, int h, ReadoutText text, int accent, ReadoutStyle style,
        float change, float pulse, int pitch) {
        boolean bold = style == ReadoutStyle.BOLD_HERO;
        boolean nixie = style == ReadoutStyle.NIXIE;
        int bg = bold ? 0xFF0A0F15 : (nixie ? 0xFF160D0A : 0xFF0A131A);
        int lit = PixelDigitRenderer.brighten(accent, pulse * 0.25f);
        PixelDigitRenderer.drawPixelBevelBox(
            x,
            y,
            w,
            h,
            0xFF040609,
            0xFF05080C,
            PixelDigitRenderer.withAlpha(accent, bold ? 0x35 : 0x3D),
            bg,
            false);
        GuiDraw.drawRect(x + 1, y + 2, 2, h - 4, PixelDigitRenderer.withAlpha(lit, Math.round(188 + pulse * 67)));

        if (bold) {
            for (int sy = y + 2; sy < y + h - 1; sy += 2) {
                GuiDraw.drawRect(x + 3, sy, w - 4, 1, 0x16000000);
            }
            int verticalPad = h >= 19 ? 3 : 1;
            drawMatrixReadout(
                text,
                x + 5,
                y + verticalPad,
                w - 10,
                h - verticalPad * 2,
                PixelDigitRenderer.brighten(lit, 0.16f),
                accent,
                new Area(x + 3, y + 2, w - 4, h - 4));
        } else if (style == ReadoutStyle.TRAFFIC_LED) {
            SegmentReadout.draw(
                SegmentReadout.Face.LED,
                text,
                x + 5,
                y + 2,
                w - 9,
                h - 4,
                accent,
                change,
                paint -> DisplayPixelSurface.draw(x + 3, y + 2, w - 5, h - 4, pitch, () -> {
                    GuiDraw.drawVerticalGradientRect(x + 3, y + 2, w - 5, h - 4, 0xFF151E28, 0xFF080D12);
                    paint.run();
                }));
            GuiDraw.drawRect(x + 4, y + 2, w - 7, 1, 0xFF29343F);
        } else if (nixie) {
            drawNixie(text, x + 5, y + 2, w - 9, h - 4, change, pulse, pitch);
        } else {
            DisplayPixelSurface.draw(x + 3, y + 2, w - 5, h - 4, pitch, () -> {
                V8HardwareShaders.drawCrtPhosphor(x + 3, y + 2, w - 5, h - 4, lit, 0.18f);
                CrtPhosphorText.draw(text.onFace(), "", x + 5, y + 2, w - 9, h - 4, lit, lit, pulse);
            });
            int pip = PixelDigitRenderer.withAlpha(lit, 0x66);
            GuiDraw.drawRect(x + 5, y + 2, 4, 1, pip);
            GuiDraw.drawRect(x + w - 9, y + 2, 4, 1, pip);
            GuiDraw.drawRect(x + 5, y + h - 3, 4, 1, pip);
            GuiDraw.drawRect(x + w - 9, y + h - 3, 4, 1, pip);
        }
    }

    private static void drawMatrixReadout(ReadoutText supplied, int x, int y, int w, int h, int color, int haloColor,
        Area glass) {
        ReadoutText text = supplied;
        if (!text.onFace()
            .isEmpty()) {
            boolean expanded = w >= 288 && h >= 126;
            boolean predefined = PixelDigitRenderer.supportsReadoutGlyphs(text.onFace());
            if ((expanded || !predefined) && drawFineMatrix(text, x, y, w, h, color, haloColor, glass, expanded))
                return;
            if (predefined) {
                for (int[] size : MATRIX_SIZES) {
                    if (size[1] == 2 && h < 40) continue;
                    if (drawFittedMatrix(text, x, y, w, h, size[0], size[1], size[2], color, haloColor, glass)) return;
                }
            }
        }
        PixelDigitRenderer.drawEmptyHeroSocketField(glass, haloColor);
        text.drawFallback(x, y, w, h, color, ReadoutText.Face.MATRIX);
    }

    private static boolean drawFineMatrix(ReadoutText text, int x, int y, int w, int h, int color, int haloColor,
        Area glass, boolean expanded) {
        String[][] glyphs = PixelDigitRenderer.heroMatrixRasters(text.onFace());
        int rows = glyphs[0].length;
        int columns = glyphs.length - 1;
        for (String[] glyph : glyphs) columns += glyph[0].length();
        int available = w;
        int scale = 0;
        float dot = 0f;
        float gap = 0f;

        if (expanded) {
            float maxWidth = available * 0.88f;
            float maxHeight = h * 0.72f;
            float bestExtent = 0f;
            for (int[] lens : EXPANDED_LENSES) {
                int step = lens[0] + lens[1];
                int repetition = Math.min(
                    (int) ((maxWidth + lens[1]) / (columns * step)),
                    (int) ((maxHeight + lens[1]) / (rows * step)));
                float extent = repetition * step;
                if (extent > bestExtent || extent == bestExtent && repetition > scale) {
                    scale = repetition;
                    bestExtent = extent;
                    dot = lens[0];
                    gap = lens[1];
                }
            }
        }
        if (scale == 0) {
            for (float[] lens : MIXED_LENSES) {
                float step = lens[0] + lens[1];
                if (columns * step - lens[1] <= available && rows * step - lens[1] <= h) {
                    dot = lens[0];
                    gap = lens[1];
                    scale = 1;
                    break;
                }
            }
        }
        if (scale == 0) return false;

        float step = dot + gap;
        float width = columns * scale * step - gap;
        float height = rows * scale * step - gap;
        float tx = x + Math.round(available - width) * 0.5f;
        float ty = y + Math.round(h - height) * 0.5f;
        PixelDigitRenderer.drawHeroFineMatrix(glyphs, scale, tx, ty, dot, gap, color, haloColor, glass);
        return true;
    }

    private static boolean drawFittedMatrix(ReadoutText text, int x, int y, int w, int h, int dotSize, int dotGap,
        int charGap, int color, int haloColor, Area glass) {
        int height = PixelDigitRenderer.measureDotMatrixHeight(dotSize, dotGap);
        if (height > h) return false;
        int available = w;
        int width = PixelDigitRenderer.measureHeroMatrixWidth(text.onFace(), dotSize, dotGap, charGap);
        if (width > available) return false;

        int tx = x + (available - width) / 2;
        int ty = y + (h - height) / 2;
        PixelDigitRenderer
            .drawHeroMatrixString(text.onFace(), tx, ty, dotSize, dotGap, charGap, color, haloColor, glass);
        return true;
    }

    private void drawLcdCard(int w, int h, ReadoutText text, String title, String next, String delta,
        V7ModuleSkinAssets.Tokens tk, int accent, int titleCol, int deltaCol, double ratio, double nextRatio) {
        boolean hasBar = Double.isFinite(ratio);
        boolean hasFooter = h >= 54 && (!next.isEmpty() || !delta.isEmpty());
        int headerH = title.isEmpty() ? 4 : 13;
        int barH = h < 38 ? 5 : 6;
        int lowerH = 2 + (hasBar ? barH + 2 : 0) + (hasFooter ? 11 : 0);
        int base = V8MotionClock.mixArgb(0xFFC9D5AE, tk.bevelLight, 0.24f);
        int top = V8MotionClock.mixArgb(base, 0xFFF6F7DC, 0.29f);
        int bottom = V8MotionClock.mixArgb(base, 0xFF82916D, 0.28f);
        int ink = V8MotionClock.mixArgb(0xFF142019, tk.outline, 0.15f);
        int rail = V8MotionClock.mixArgb(ink, accent, 0.47f);
        SegmentReadout.drawLcd(lcdInk, text, 4, headerH, w - 8, h - headerH - lowerH, ink, (glass, paint) -> {
            int gx = glass.x;
            int gy = glass.y;
            int gw = glass.width;
            int gh = glass.height;
            int labelW = TextRenderer.getFontRenderer()
                .getStringWidth(title) + 10;
            if (hasFooter) {
                int nextW = TextRenderer.getFontRenderer()
                    .getStringWidth(next);
                int deltaW = TextRenderer.getFontRenderer()
                    .getStringWidth(delta);
                int footerW = next.isEmpty() || delta.isEmpty() ? nextW + deltaW : 2 * Math.max(nextW, deltaW);
                labelW = Math.max(labelW, footerW + 8);
            }
            int frameW = Math.max(gw + 8, Math.min(gw + 24, labelW));
            frameW = Math.min(w, Math.max(frameW, hasBar ? 42 : 0));
            int frameX = (w - frameW) / 2;
            int frameY = gy - headerH;
            int frameH = headerH + gh + lowerH;
            drawCardFrame(frameX, frameY, frameW, frameH, tk, accent);
            if (!title.isEmpty()) {
                UiBehaviors.drawFittedSingleLine(
                    title,
                    frameX + 5,
                    frameY + 4,
                    frameW - 10,
                    9,
                    titleCol,
                    !tk.light,
                    Alignment.CenterLeft);
            }

            PixelDigitRenderer.drawPixelBevelBox(gx, gy, gw, gh, tk.outline, 0xFF3B4335, 0xFF768568, base, false);
            GuiDraw.drawVerticalGradientRect(gx + 2, gy + 2, gw - 4, gh - 4, top, bottom);
            paint.run();
            GuiDraw.drawRect(gx + 3, gy + 2, gw - 6, 1, 0x60F7FAE5);
            GuiDraw.drawRect(gx + 3, gy + gh - 3, gw - 6, 1, 0x3044513D);
            GuiDraw.drawRect(gx + 2, gy + 3, 1, gh - 6, rail);

            if (hasBar) {
                drawSegmentedBar(frameX + 4, gy + gh + 2, frameW - 8, barH, ratio, nextRatio, accent, tk, 0f);
            }
            if (hasFooter) {
                int footY = frameY + frameH - 11;
                int footW = frameW - 8;
                int leftW = next.isEmpty() ? 0 : (delta.isEmpty() ? footW : footW / 2);
                if (!next.isEmpty()) {
                    UiBehaviors.drawFittedSingleLine(
                        next,
                        frameX + 4,
                        footY,
                        leftW,
                        9,
                        tk.textMuted,
                        !tk.light,
                        Alignment.CenterLeft);
                }
                if (!delta.isEmpty()) {
                    UiBehaviors.drawFittedSingleLine(
                        delta,
                        frameX + 4 + leftW,
                        footY,
                        footW - leftW,
                        9,
                        deltaCol,
                        !tk.light,
                        Alignment.CenterRight);
                }
            }
        });
    }

    private void drawNixie(ReadoutText supplied, int x, int y, int w, int h, float change, float pulse, int pitch) {
        String value = supplied.onFace();
        for (int i = 0; i < value.length(); i++) {
            if (!TubeCathodes.supportsGlyph(value.charAt(i))) {
                supplied.drawFallback(x, y, w, h, 0xFFFFB866, ReadoutText.Face.NIXIE);
                return;
            }
        }

        if (!value.isEmpty()) {
            int available = w;
            for (int height = Math.min(32, h); height >= 9; height--) {
                int tubeW = Math.max(6, Math.round(height * 0.57f));
                int lampW = Math.max(3, tubeW / 3);
                int width = 0;
                for (int i = 0; i < value.length(); i++) {
                    width += isNixieLamp(value.charAt(i)) ? lampW : tubeW;
                }
                if (width > available) continue;

                int cx = x + (available - width) / 2;
                int cy = y + (h - height) / 2;
                String previous = ReadoutText.of(previousCurText, unitSupplier == null ? "" : unitSupplier.get())
                    .onFace();
                float mix = V8MotionClock.easeInOutSine(change);
                int tubeHeight = height;
                DisplayPixelSurface.draw(
                    x,
                    y,
                    w,
                    h,
                    pitch,
                    () -> drawNixieCells(value, previous, cx, cy, tubeW, lampW, tubeHeight, mix, pulse));
                return;
            }
        }
        supplied.drawFallback(x, y, w, h, 0xFFFFB866, ReadoutText.Face.NIXIE);
    }

    private static void drawNixieCells(String value, String previous, int x, int y, int tubeW, int lampW, int height,
        float mix, float pulse) {
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            boolean lamp = isNixieLamp(current);
            int cellW = lamp ? lampW : tubeW;
            if (current != ' ') {
                char old = previous.length() == value.length() ? previous.charAt(i) : current;
                if (!TubeCathodes.supportsGlyph(old) || isNixieLamp(old) != lamp) old = current;
                if (!lamp) drawNixieEnvelope(x, y, cellW, height, current);
                PixelDigitRenderer
                    .drawNixieWireCathode(current, old, mix, x, y, cellW, height, 0xFFFF781C, 1f, pulse * 0.65f);
            }
            x += cellW;
        }
    }

    private static boolean isNixieLamp(char c) {
        return c == ' ' || TubeCathodes.isSeparator(c);
    }

    private static void drawNixieEnvelope(int x, int y, int w, int h, char current) {
        GuiDraw.drawVerticalGradientRect(x, y, w - 1, h, 0xFF32231B, 0xFF1B110E);
        GuiDraw.drawBorderInsideXYWH(x, y, w - 1, h, 0xFF49372B);
        GuiDraw.drawRect(x + 1, y + 1, Math.max(1, w / 3), 1, 0x77FFCDA3);
        char ghost = current == '8' ? '5' : '8';
        PixelDigitRenderer.drawNixieGhostCathode(ghost, x, y, w, h, 0x70554133);
    }

    private static void drawSegmentedBar(int x, int y, int w, int h, double ratio, double nextRatio, int fillCol,
        V7ModuleSkinAssets.Tokens tk, float pulse) {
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
        int boostedFill = PixelDigitRenderer.brighten(fillCol, pulse * 0.25f);
        int hi = PixelDigitRenderer.brighten(boostedFill, 0.35f);
        int lo = PixelDigitRenderer.darken(boostedFill, 0.68f);

        for (int i = 0; i < segs; i++) {
            int sx = x + 2 + i * (segW + gap);
            if (sx + segW > x + w - 2) break;
            if (i < lit) {
                PixelDigitRenderer.drawDitherStrip(
                    sx,
                    y + 1,
                    segW,
                    innerH,
                    boostedFill,
                    PixelDigitRenderer.darken(boostedFill, 0.82f),
                    2);
                GuiDraw.drawRect(sx, y + 1, segW, 1, hi);
                GuiDraw.drawRect(sx, y + innerH, segW, 1, lo);
            } else if (i == lit && partial > 0.10) {
                int pw = Math.max(2, (int) Math.round(segW * partial));
                GuiDraw.drawRect(sx, y + 1, segW, innerH, 0xFF151C24);
                GuiDraw.drawRect(sx, y + 1, pw, innerH, boostedFill);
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
