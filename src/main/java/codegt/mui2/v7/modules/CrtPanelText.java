// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.HashMap;
import java.util.Map;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.utils.Alignment;
import com.miaokatze.miaoui.core.UiClock;

/** Phosphor cells for the main CRT readout and connected pixel lettering for its small legends. */
final class CrtPanelText {

    private static final int FONT_HEIGHT = 7;
    private static final String MATRIX_CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ .,:/%+-";
    private static final Map<Character, String[]> SMALL_GLYPHS = new HashMap<>();
    private static final String[] MATRIX_ONE = matrixOne();

    static {
        put(' ', "000", "000", "000", "000", "000", "000", "000");
        put('a', "00000", "00000", "01110", "00001", "01111", "10001", "01111");
        put('b', "10000", "10000", "10110", "11001", "10001", "10001", "11110");
        put('c', "00000", "00000", "01110", "10000", "10000", "10000", "01110");
        put('d', "00001", "00001", "01101", "10011", "10001", "10001", "01111");
        put('e', "00000", "00000", "01110", "10001", "11111", "10000", "01110");
        put('f', "0011", "0100", "1110", "0100", "0100", "0100", "0100");
        put('g', "00000", "01111", "10001", "10001", "01111", "00001", "01110");
        put('h', "10000", "10000", "10110", "11001", "10001", "10001", "10001");
        put('i', "010", "000", "110", "010", "010", "010", "111");
        put('j', "001", "000", "001", "001", "001", "101", "010");
        put('k', "10000", "10000", "10010", "10100", "11000", "10100", "10010");
        put('l', "110", "010", "010", "010", "010", "010", "111");
        put('m', "00000", "00000", "11010", "10101", "10101", "10101", "10101");
        put('n', "00000", "00000", "10110", "11001", "10001", "10001", "10001");
        put('o', "00000", "00000", "01110", "10001", "10001", "10001", "01110");
        put('p', "00000", "11110", "10001", "10001", "11110", "10000", "10000");
        put('q', "00000", "01111", "10001", "10001", "01111", "00001", "00001");
        put('r', "0000", "0000", "1011", "1100", "1000", "1000", "1000");
        put('s', "00000", "00000", "01111", "10000", "01110", "00001", "11110");
        put('t', "0100", "0100", "1110", "0100", "0100", "0100", "0011");
        put('u', "00000", "00000", "10001", "10001", "10001", "10011", "01101");
        put('v', "00000", "00000", "10001", "10001", "10001", "01010", "00100");
        put('w', "00000", "00000", "10001", "10001", "10101", "10101", "01010");
        put('x', "00000", "00000", "10001", "01010", "00100", "01010", "10001");
        put('y', "00000", "10001", "10001", "10001", "01111", "00001", "01110");
        put('z', "00000", "00000", "11111", "00010", "00100", "01000", "11111");
        put('·', "0", "0", "0", "1", "0", "0", "0");
        put('°', "010", "101", "010", "000", "000", "000", "000");
        put('−', "00000", "00000", "00000", "11111", "00000", "00000", "00000");
        put('±', "00100", "11111", "00100", "00000", "00000", "11111", "00000");
        put('×', "00000", "10001", "01010", "00100", "01010", "10001", "00000");
        put('÷', "00000", "00100", "00000", "11111", "00000", "00100", "00000");
        put('=', "00000", "00000", "11111", "00000", "11111", "00000", "00000");
    }

    private CrtPanelText() {}

    static void drawReading(String text, String unit, int x, int y, int width, int height, int pitch, boolean compact,
        int phosphor, int unitColor, float refreshPulse) {
        if (!drawMatrixReading(text, unit, x, y, width, height, pitch, compact, phosphor, unitColor, refreshPulse)) {
            CrtPhosphorText.draw(text, unit, x, y, width, height, phosphor, unitColor, refreshPulse);
        }
    }

    static boolean drawMatrixReading(String text, String unit, int x, int y, int width, int height, int pitch,
        boolean compact, int phosphor, int unitColor, float refreshPulse) {
        String reading = ReadoutText.of(text, unit)
            .onFace();
        if (supports(reading)) {
            for (int dot = pitch == 2 ? 4 : 3; dot >= 1; dot--) {
                if (compact && pitch == 2 && dot == 3) continue;
                int cellPitch = !compact && dot == 3 ? 1 : Math.min(pitch, dot);
                int charGap = compact ? Math.max(2, cellPitch) : Math.max(3, dot + cellPitch);
                int glyphH = PixelDigitRenderer.measureDotMatrixHeight(dot, cellPitch);
                if (glyphH + 2 > height) continue;
                int glyphW = matrixWidth(reading, dot, cellPitch, charGap, compact);
                if (glyphW + 4 > width) continue;
                int gx = x + (width - glyphW) / 2;
                int gy = y + (height - glyphH) / 2;
                int dotSize = dot;
                DisplayPixelSurface.draw(
                    gx - cellPitch,
                    gy - cellPitch,
                    glyphW + cellPitch * 2,
                    glyphH + cellPitch * 2,
                    cellPitch,
                    () -> drawMatrix(reading, gx, gy, dotSize, cellPitch, charGap, compact, phosphor, refreshPulse));
                // The glass receives the halo at its own resolution after the phosphor cells are sampled.
                drawMatrixGlow(reading, gx, gy, dot, cellPitch, charGap, compact, phosphor, refreshPulse);
                return true;
            }
        }
        return false;
    }

    private static int matrixWidth(String text, int dot, int gap, int charGap, boolean compact) {
        int width = -charGap;
        for (int i = 0; i < text.length(); i++) {
            width += matrixGlyph(text.charAt(i), compact)[0].length() * (dot + gap) - gap + charGap;
        }
        return width;
    }

    private static void drawMatrix(String text, int x, int y, int dot, int gap, int charGap, boolean compact,
        int phosphor, float refreshPulse) {
        int step = dot + gap;
        int body = PixelDigitRenderer.brighten(phosphor, 0.20f + refreshPulse * 0.18f);
        int core = PixelDigitRenderer.brighten(body, 0.54f);
        int dark = darkCell(phosphor, 0f);
        int reflected = darkCell(phosphor, reflectedLight());
        for (int i = 0; i < text.length(); i++) {
            String[] rows = matrixGlyph(text.charAt(i), compact);
            int columns = rows[0].length();
            int cellW = columns * step - gap;
            for (int row = 0; row < FONT_HEIGHT; row++) {
                for (int col = 0; col < columns; col++) {
                    int px = x + col * step;
                    int py = y + row * step;
                    boolean lit = rows[row].charAt(col) == '1';
                    int tint = lit ? body : (touchesLitCell(rows, row, col) ? reflected : dark);
                    GuiDraw.drawRect(px, py, dot, dot, tint);
                    if (lit && dot > gap) GuiDraw.drawRect(px, py, dot - gap, dot - gap, core);
                }
            }
            x += cellW + charGap;
        }
    }

    static int darkCell(int phosphor, float reflection) {
        int graphite = V8MotionClock.mixArgb(0xFF303236, phosphor, .045f);
        return PixelDigitRenderer.withAlpha(V8MotionClock.mixArgb(graphite, phosphor, reflection), 0x8A);
    }

    static float reflectedLight() {
        return Math.min(1.35f, UiClock.glowIntensity()) * .11f;
    }

    private static boolean touchesLitCell(String[] rows, int row, int col) {
        return (col > 0 && rows[row].charAt(col - 1) == '1')
            || (col + 1 < rows[row].length() && rows[row].charAt(col + 1) == '1')
            || (row > 0 && rows[row - 1].charAt(col) == '1')
            || (row + 1 < rows.length && rows[row + 1].charAt(col) == '1');
    }

    private static void drawMatrixGlow(String text, int x, int y, int dot, int gap, int charGap, boolean compact,
        int phosphor, float refreshPulse) {
        float intensity = 1f + refreshPulse * 0.20f;
        for (int i = 0; i < text.length(); i++) {
            String[] rows = matrixGlyph(text.charAt(i), compact);
            int columns = rows[0].length();
            V8HardwareShaders
                .drawCrtDotGlow(x, y, dot, gap, PixelDigitRenderer.packBitmasks(rows), columns, phosphor, intensity);
            x += columns * (dot + gap) - gap + charGap;
        }
    }

    static int preferredWidth(String text) {
        int pixels = lineWidth(text);
        return pixels >= 0 ? pixels : ReadoutText.faceTextWidth(text, 9);
    }

    static int captionWidth(String label) {
        if (PixelDigitRenderer.supportsReadoutGlyphs(label)) return preferredWidth(label);
        return net.minecraft.client.Minecraft.getMinecraft().fontRenderer.getStringWidth(label);
    }

    static void drawCaption(String label, int x, int y, int w, int h, int color, Alignment alignment) {
        if (PixelDigitRenderer.supportsReadoutGlyphs(label)) drawLine(label, x, y, w, h, color, alignment);
        else com.miaokatze.miaoui.core.UiBehaviors.drawFittedSingleLine(label, x, y, w, h, color, false, alignment);
    }

    static void drawLine(String text, int x, int y, int width, int height, int color, Alignment alignment) {
        drawLine(text, x, y, width, height, 1, color, alignment);
    }

    private static void drawLine(String text, int x, int y, int width, int height, int scale, int color,
        Alignment alignment) {
        if (text.isEmpty() || width < 3 || height < 3) return;
        int pixels = lineWidth(text) * scale;
        if (pixels < 0 || pixels > width || height < FONT_HEIGHT * scale) {
            ReadoutText.drawFaceText(text, x, y, width, height, color, ReadoutText.Face.CRT, alignment);
            return;
        }
        int left = x;
        if (alignment == Alignment.Center) left += (width - pixels) / 2;
        else if (alignment == Alignment.CenterRight) left += width - pixels;
        int top = y + (height - FONT_HEIGHT * scale) / 2;
        for (int i = 0; i < text.length(); i++) {
            String[] rows = glyph(text.charAt(i));
            for (int row = 0; row < rows.length; row++) {
                for (int col = 0; col < rows[row].length(); col++) {
                    if (rows[row].charAt(col) == '1') {
                        GuiDraw.drawRect(left + col * scale, top + row * scale, scale, scale, color);
                    }
                }
            }
            left += (rows[0].length() + 1) * scale;
        }
    }

    private static int lineWidth(String text) {
        if (text.isEmpty()) return 0;
        int width = -1;
        for (int i = 0; i < text.length(); i++) {
            String[] rows = glyph(text.charAt(i));
            if (rows == null) return -1;
            width += rows[0].length() + 1;
        }
        return width;
    }

    static boolean supports(String text) {
        if (text.isEmpty()) return false;
        for (int i = 0; i < text.length(); i++) {
            if (glyph(text.charAt(i)) == null) return false;
        }
        return true;
    }

    static String[] glyph(char ch) {
        if (MATRIX_CHARS.indexOf(ch) >= 0 && ch != ' ') return PixelDigitRenderer.glyph(ch);
        String[] original = SMALL_GLYPHS.get(ch);
        return original != null ? original : PixelDigitRenderer.readoutGlyph(ch);
    }

    private static String[] matrixGlyph(char ch, boolean compact) {
        return !compact && ch == '1' ? MATRIX_ONE : glyph(ch);
    }

    private static String[] matrixOne() {
        String[] rows = PixelDigitRenderer.glyph('1')
            .clone();
        for (int row = 0; row < rows.length; row++) rows[row] = rows[row].substring(1, 4);
        return rows;
    }

    private static void put(char ch, String... rows) {
        SMALL_GLYPHS.put(ch, rows);
    }
}
