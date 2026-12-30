// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.function.Supplier;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.core.UiBehaviors;
import com.miaokatze.miaoui.skin.UiSkin;

/** Recessed mechanical counter with independent upper and lower leaves for each character. */
public final class SplitFlapCounter extends Widget<SplitFlapCounter> {

    private static final float FLIP_MS = 220f;
    private static final int CARRY_DELAY_MS = 24;

    private final UiSkin.Context skin;
    private Supplier<String> titleSupplier = () -> "";
    private Supplier<String> valueSupplier = () -> "";
    private Supplier<String> unitSupplier = () -> "";
    private boolean highlightLastFlap = true;

    private String lastText;
    private Flip[] flips = new Flip[0];

    public SplitFlapCounter(UiSkin.Context skin, String name) {
        this.skin = skin;
        name(name);
        size(144, 46);
    }

    public SplitFlapCounter title(Supplier<String> supplier) {
        this.titleSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public SplitFlapCounter value(Supplier<String> supplier) {
        this.valueSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public SplitFlapCounter unit(Supplier<String> supplier) {
        this.unitSupplier = supplier == null ? () -> "" : supplier;
        return this;
    }

    public SplitFlapCounter highlightLastFlap(boolean enable) {
        this.highlightLastFlap = enable;
        return this;
    }

    /** Optional helper for workbench replays to preview a deterministic mid-flip frame. */
    public SplitFlapCounter previewFlip(String fromText, long elapsedMs) {
        startFlips(
            displayValue(
                ReadoutText.of(fromText, unitSupplier.get())
                    .onFace()),
            displayValue(
                ReadoutText.of(valueSupplier.get(), unitSupplier.get())
                    .onFace()),
            V8MotionClock.nowMs() - Math.max(0L, elapsedMs),
            false);
        return this;
    }

    private void syncFlips(String text) {
        if (lastText == null) {
            lastText = text;
            flips = new Flip[text.length()];
        } else if (!text.equals(lastText)) {
            startFlips(lastText, text, V8MotionClock.nowMs(), true);
        }
    }

    private void startFlips(String previous, String text, long start, boolean preserveRunningFlips) {
        boolean carry = isCarry(previous, text) || isCarry(text, previous);
        int offset = carry ? previous.length() - text.length() : 0;
        int n = text.length();
        Flip[] next = new Flip[n];
        for (int i = 0; i < n; i++) {
            int oldIndex = i + offset;
            char previousChar = oldIndex >= 0 && oldIndex < previous.length() ? previous.charAt(oldIndex) : ' ';
            if (previousChar != text.charAt(i)) {
                next[i] = new Flip(previousChar, start, carry ? (n - 1 - i) * CARRY_DELAY_MS : 0);
            } else if (preserveRunningFlips && oldIndex >= 0 && oldIndex < flips.length) {
                next[i] = flips[oldIndex];
            }
        }
        flips = next;
        lastText = text;
    }

    /** Checks a unit increment through a trailing nine without parsing into a fixed-width number. */
    private static boolean isCarry(String previous, String next) {
        if (!previous.endsWith("9") || !next.endsWith("0")) return false;
        int before = previous.length() - 1;
        int after = next.length() - 1;
        int carry = 1;
        while (before >= 0 || after >= 0) {
            int oldDigit = before < 0 ? 0 : previous.charAt(before--) - '0';
            int newDigit = after < 0 ? 0 : next.charAt(after--) - '0';
            if (oldDigit == ReadoutText.FIGURE_SPACE - '0') oldDigit = 0;
            if (newDigit == ReadoutText.FIGURE_SPACE - '0') newDigit = 0;
            if (oldDigit < 0 || oldDigit > 9 || newDigit < 0 || newDigit > 9) return false;
            if ((oldDigit + carry) % 10 != newDigit) return false;
            carry = (oldDigit + carry) / 10;
        }
        return carry == 0;
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        drawFace(getArea().width, getArea().height);
    }

    /** Draws at the current GUI origin for a native container that owns its slots and pointer events. */
    public void drawFace(int w, int h) {
        if (w < 20 || h < 12) return;
        boolean mini = h < 32 || w < 54;

        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        PixelDigitRenderer.drawHardwareBezel(0, 0, w, h, skin, 0xFF0A0D12, tk.accentBright, false);

        String title = titleSupplier.get();
        boolean hasTitle = title != null && !title.isEmpty() && h >= 38;
        if (hasTitle) {
            UiBehaviors.drawFittedSingleLine(title, 6, 4, w - 12, 9, 0xFFDDE3EC, false, Alignment.CenterLeft);
        }

        ReadoutText reading = ReadoutText.of(valueSupplier.get(), unitSupplier.get());
        String text = displayValue((mini ? reading.miniField() : reading).onFace());
        syncFlips(text);

        int n = text.length();
        int padX = mini ? 3 : 6;
        int availY = hasTitle ? 15 : (mini ? 2 : 5);
        int availW = w - padX * 2;
        int cellsW = availW;
        int availH = h - availY - (mini ? 3 : 5);
        int gapWidth = PixelDigitRenderer.bezelDetailWidth(w, h) - padX * 2;
        int gap = Math.min(gapWidth >= n * 19 ? 3 : 2, Math.max(0, (cellsW - n * 8) / Math.max(1, n - 1)));
        int spaces = 0;
        if (mini) for (int i = 0; i < n; i++) if (text.charAt(i) == ' ') spaces++;
        int leaves = n - spaces;
        int spacer = 2;
        int flapW = Math.min(26, (cellsW - gap * (n - 1) - spaces * spacer) / Math.max(1, leaves));
        if (mini) flapW = Math.min(flapW, Math.max(7, Math.round(availH / 1.48f)));
        boolean drawLeaves = flapW >= 7;
        int flapH = Math.min(availH, drawLeaves ? Math.round(flapW * 1.48f) : 20);
        int flapY = availY + (availH - flapH) / 2;
        int totalW = drawLeaves ? leaves * flapW + spaces * spacer + gap * (n - 1) : cellsW;
        int startX = padX + (availW - totalW) / 2;

        // Recessed mechanical carousel housing behind all flaps
        GuiDraw.drawRect(startX - 3, flapY - 2, totalW + 6, flapH + 4, 0xFF06080B);
        GuiDraw.drawBorderInsideXYWH(startX - 3, flapY - 2, totalW + 6, flapH + 4, 0xFF1F2630);

        if (drawLeaves) {
            final int tileW = flapW;
            int pitch = DisplayPixelSurface.pitch(w, h);
            DisplayPixelSurface.draw(
                startX,
                flapY,
                totalW,
                flapH + 1,
                pitch,
                () -> drawLeaves(text, startX, flapY, tileW, flapH, gap, pitch, mini, spacer));
        } else {
            ReadoutText
                .drawFaceText(text, startX, flapY, totalW, flapH, 0xFFF7F3E8, ReadoutText.Face.FLAP, Alignment.Center);
        }
    }

    private void drawLeaves(String text, int x, int y, int w, int h, int gap, int pitch, boolean mini, int spacer) {
        int accent = text.length() - 1;
        if (mini) {
            for (int j = accent; j >= 0; j--) {
                if (Character.isDigit(text.charAt(j))) {
                    accent = j;
                    break;
                }
            }
        }
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (mini && ch == ' ') {
                x += spacer + gap;
                continue;
            }
            Flip flip = flips[i];
            boolean hasPrevious = flip != null;
            char previous = hasPrevious ? flip.previous : ch;
            float elapsed = hasPrevious ? V8MotionClock.elapsedScaledMs(flip.start) - flip.delayMs : FLIP_MS;
            char face = elapsed <= 0f ? previous : ch;
            boolean accentFlap = highlightLastFlap && i == accent && text.length() >= 2 && ch != '%';
            drawFlapTile(x, y, w, h, pitch, face, previous, elapsed, accentFlap);
            x += w + gap;
        }
    }

    private static void drawFlapTile(int fx, int fy, int fw, int fh, int pitch, char ch, char prevCh, float elapsedMs,
        boolean accentFlap) {
        int topBg = accentFlap ? 0xFF6B2A1A : 0xFF282E38;
        int botBg = accentFlap ? 0xFF4D1D12 : 0xFF1B2028;
        int topFg = accentFlap ? 0xFFFFEBC4 : 0xFFF7F3E8;
        int botFg = accentFlap ? 0xFFE8C58E : 0xFFD9D2C4;

        int halfH = fh / 2;
        int seamY = fy + halfH;
        boolean flipping = prevCh != ch && elapsedMs >= 0f && elapsedMs < FLIP_MS;
        float t = flipping ? V8MotionClock.clamp01(elapsedMs / FLIP_MS) : 1.0f;

        // Layered card-stack edge thickness along bottom
        GuiDraw.drawRect(fx + 1, fy + fh, Math.max(2, fw - 2), 1, 0xFF10141B);

        // Static base plates with subtle 2x2 pixel-dithered matte metal tooth (no smooth plastic flat!)
        GuiDraw.drawRect(fx, fy, fw, halfH, topBg);
        GuiDraw.drawRect(fx, seamY, fw, fh - halfH, botBg);
        PixelDigitRenderer
            .drawDitherStrip(fx + 1, fy + 2, Math.max(2, fw - 2), Math.max(2, halfH - 3), 0x14FFFFFF, 0x00000000, 2);
        PixelDigitRenderer.drawDitherStrip(
            fx + 1,
            seamY + 2,
            Math.max(2, fw - 2),
            Math.max(2, fh - halfH - 4),
            0x1A000000,
            0x00000000,
            2);
        GuiDraw.drawRect(fx + 1, fy + 1, Math.max(1, fw - 2), 1, 0x30FFFFFF);
        GuiDraw.drawRect(fx + 1, fy + fh - 2, Math.max(1, fw - 2), 1, 0x42000000);

        drawHalf(ch, fx, seamY, fw, fh, true, 1f, topFg);
        drawHalf(flipping ? prevCh : ch, fx, seamY, fw, fh, false, 1f, botFg);
        if (flipping && t < 0.48f) {
            // The old upper leaf folds toward the hinge and reveals the next print.
            float fold = 1.0f - V8MotionClock.easeInCubic(t / 0.48f);
            int flapH = Math.max(1, Math.round(halfH * fold));
            int foldTopY = seamY - flapH;
            int shadedTop = PixelDigitRenderer.darken(topBg, 0.52f + 0.48f * fold);
            int shadedFg = PixelDigitRenderer.darken(topFg, 0.60f + 0.40f * fold);
            // Cast shadow onto newly revealed top half
            GuiDraw.drawRect(
                fx + 1,
                fy + 1,
                fw - 2,
                Math.max(1, foldTopY - fy - 1),
                PixelDigitRenderer.withAlpha(0xFF000000, Math.round(70f * fold)));
            // Folding upper leaf
            GuiDraw.drawRect(fx + 1, foldTopY, fw - 2, flapH, shadedTop);
            if (flapH >= 4) {
                PixelDigitRenderer.drawDitherStrip(fx + 2, foldTopY + 1, fw - 4, flapH - 2, 0x14FFFFFF, 0x00000000, 2);
            }
            drawHalf(prevCh, fx, seamY, fw, fh, true, fold, shadedFg);
            GuiDraw.drawRect(fx + 1, foldTopY, fw - 2, 1, 0x44FFFFFF);
        } else if (flipping) {
            // The new lower leaf swings down from the hinge and covers the old print.
            float unfold = V8MotionClock.easeOutCubic(Math.min(1f, (t - 0.48f) / 0.42f));
            int botHalf = fh - halfH;
            int flapH = Math.max(1, Math.round(botHalf * unfold));
            int litBot = PixelDigitRenderer.brighten(botBg, (1f - unfold) * 0.25f);
            // Cast shadow below swinging leaf
            if (flapH < botHalf) {
                GuiDraw.drawRect(fx + 1, seamY + flapH, fw - 2, Math.min(3, botHalf - flapH), 0x66000000);
            }
            GuiDraw.drawRect(fx + 1, seamY, fw - 2, flapH, litBot);
            if (flapH >= 4) {
                PixelDigitRenderer.drawDitherStrip(fx + 2, seamY + 2, fw - 4, flapH - 3, 0x1A000000, 0x00000000, 2);
            }
            drawHalf(ch, fx, seamY, fw, fh, false, unfold, botFg);
            if (unfold < 0.92f) {
                GuiDraw.drawRect(fx + 1, seamY + flapH - 1, fw - 2, 1, 0x33FFFFFF);
            }
        }

        // The hinge takes up one cell of the final raster.
        GuiDraw.drawBorderInsideXYWH(fx, fy, fw, fh, 0xFF05070A);
        GuiDraw.drawRect(fx + 1, seamY, fw - 2, pitch, pitch > 1 ? 0x78030406 : 0x99030406);
        GuiDraw.drawRect(fx + 1, seamY - 1, pitch, 2, 0xFF9EACBE);
        GuiDraw.drawRect(fx + fw - pitch - 1, seamY - 1, pitch, 2, 0xFF9EACBE);
    }

    private static void drawHalf(char ch, int x, int seam, int w, int h, boolean upper, float fold, int color) {
        if (fold <= 0f) return;
        String[] glyph = leafGlyph(ch);
        if (glyph.length != 7 && glyph.length != 11) {
            drawDetailedHalf(glyph, x, seam, w, h, upper, fold, color);
            return;
        }
        int columns = glyph[0].length();
        float scale = Math.min(w * 0.70f / 7f, h * 0.74f / 11f);
        float columnStep = glyph.length == 7 ? scale * 7f / 5f : scale;
        float rowStep = 11f * scale / glyph.length;
        int glyphW = Math.round(columns * columnStep);
        int glyphH = Math.round(glyph.length * rowStep);
        int left = x + (w - glyphW) / 2;
        int top = seam - glyphH / 2;
        for (int row = 0; row < glyph.length; row++) {
            int startY = top + Math.round(row * rowStep);
            int endY = top + Math.round((row + 1) * rowStep);
            int clippedY = upper ? startY : Math.max(startY, seam);
            int clippedEnd = upper ? Math.min(endY, seam) : endY;
            if (clippedEnd <= clippedY) continue;
            int dy = seam + Math.round((clippedY - seam) * fold);
            int dh = seam + Math.round((clippedEnd - seam) * fold) - dy;
            if (dh <= 0) continue;

            String strokes = glyph[row];
            int runStart = -1;
            for (int c = 0; c <= strokes.length(); c++) {
                if (c < strokes.length() && strokes.charAt(c) == '1') {
                    if (runStart < 0) runStart = c;
                } else if (runStart >= 0) {
                    int startX = Math.round(runStart * columnStep);
                    int width = Math.round(c * columnStep) - startX;
                    if (width > 0) GuiDraw.drawRect(left + startX, dy, width, dh, color);
                    runStart = -1;
                }
            }
        }
    }

    private static void drawDetailedHalf(String[] glyph, int x, int seam, int w, int h, boolean upper, float fold,
        int color) {
        int columns = glyph[0].length();
        float zoom = Math.min(w * .78f / columns, h * .78f / glyph.length);
        float left = x + (w - columns * zoom) * .5f;
        float top = seam - glyph.length * zoom * .5f;
        for (int row = 0; row < glyph.length; row++) {
            float firstY = top + row * zoom;
            float lastY = firstY + zoom;
            if (upper) lastY = Math.min(lastY, seam);
            else firstY = Math.max(firstY, seam);
            if (lastY <= firstY) continue;
            String ink = glyph[row];
            for (int start = ink.indexOf('1'); start >= 0;) {
                int end = ink.indexOf('0', start);
                if (end < 0) end = columns;
                GuiDraw.drawRect(
                    left + start * zoom,
                    seam + (firstY - seam) * fold,
                    (end - start) * zoom,
                    (lastY - firstY) * fold,
                    color);
                start = ink.indexOf('1', end);
            }
        }
    }

    private static String[] leafGlyph(char ch) {
        if ("0123456789.:%K ".indexOf(ch) >= 0) return PixelDigitRenderer.tallGlyph7x11(ch);
        String[] glyph = PixelDigitRenderer.faceGlyph(ch);
        return glyph != null ? glyph : PixelDigitRenderer.readoutGlyph('?');
    }

    private static String displayValue(String value) {
        return value == null || value.isEmpty() ? "-" : value;
    }

    private static final class Flip {

        final char previous;
        final long start;
        final int delayMs;

        Flip(char previous, long start, int delayMs) {
            this.previous = previous;
            this.start = start;
            this.delayMs = delayMs;
        }
    }
}
