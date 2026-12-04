// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Core Pixel-Art Display Rendering Engine ({@code PixelDigitRenderer}).
 *
 * <p>
 * Provides integer-grid crisp pixel digits (ZERO blurry upscaling) for:
 * 1. Traffic-light / LED dot-matrix counters (5x7 chunky lamp sockets + glowing cores).
 * 2. Vintage Nixie vacuum-tube glowing filaments (3-layer incandescent bloom + cathode mesh).
 * 3. Bold 7-segment industrial readouts.
 * 4. Mechanical split-flap crisp ivory numerals with center hinge shadow.
 * 5. Authentic 5-skin hardware bezels that preserve real instrument identity while adapting frames
 * and accents across neko, scifi, industrial, kraft, and enamel skins.
 */
public final class PixelDigitRenderer {

    private static final Map<Character, String[]> FONT_5X7 = new HashMap<Character, String[]>();

    static {
        put('0', "01110", "10001", "10011", "10101", "11001", "10001", "01110");
        put('1', "00100", "01100", "00100", "00100", "00100", "00100", "01110");
        put('2', "01110", "10001", "00001", "00110", "01000", "10000", "11111");
        put('3', "11110", "00001", "00001", "01110", "00001", "00001", "11110");
        put('4', "00010", "00110", "01010", "10010", "11111", "00010", "00010");
        put('5', "11111", "10000", "11110", "00001", "00001", "10001", "01110");
        put('6', "01110", "10000", "11110", "10001", "10001", "10001", "01110");
        put('7', "11111", "00001", "00010", "00100", "01000", "01000", "01000");
        put('8', "01110", "10001", "10001", "01110", "10001", "10001", "01110");
        put('9', "01110", "10001", "10001", "01111", "00001", "00010", "01100");
        put('.', "000", "000", "000", "000", "000", "011", "011");
        put(',', "000", "000", "000", "000", "000", "010", "100");
        put(':', "000", "010", "010", "000", "010", "010", "000");
        put('%', "11001", "11010", "00100", "00100", "01011", "10011", "00000");
        put('+', "00000", "00100", "00100", "11111", "00100", "00100", "00000");
        put('-', "00000", "00000", "00000", "11111", "00000", "00000", "00000");
        put('/', "00001", "00010", "00100", "00100", "01000", "10000", "00000");
        put(' ', "000", "000", "000", "000", "000", "000", "000");
        put('A', "01110", "10001", "10001", "11111", "10001", "10001", "10001");
        put('B', "11110", "10001", "10001", "11110", "10001", "10001", "11110");
        put('C', "01110", "10001", "10000", "10000", "10000", "10001", "01110");
        put('D', "11100", "10010", "10001", "10001", "10001", "10010", "11100");
        put('E', "11111", "10000", "10000", "11110", "10000", "10000", "11111");
        put('F', "11111", "10000", "10000", "11110", "10000", "10000", "10000");
        put('G', "01110", "10001", "10000", "10111", "10001", "10001", "01110");
        put('H', "10001", "10001", "10001", "11111", "10001", "10001", "10001");
        put('I', "01110", "00100", "00100", "00100", "00100", "00100", "01110");
        put('K', "10001", "10010", "10100", "11000", "10100", "10010", "10001");
        put('L', "10000", "10000", "10000", "10000", "10000", "10000", "11111");
        put('M', "10001", "11011", "10101", "10101", "10001", "10001", "10001");
        put('N', "10001", "11001", "10101", "10011", "10001", "10001", "10001");
        put('O', "01110", "10001", "10001", "10001", "10001", "10001", "01110");
        put('P', "11110", "10001", "10001", "11110", "10000", "10000", "10000");
        put('R', "11110", "10001", "10001", "11110", "10100", "10010", "10001");
        put('S', "01111", "10000", "10000", "01110", "00001", "00001", "11110");
        put('T', "11111", "00100", "00100", "00100", "00100", "00100", "00100");
        put('U', "10001", "10001", "10001", "10001", "10001", "10001", "01110");
        put('V', "10001", "10001", "10001", "10001", "10001", "01010", "00100");
        put('W', "10001", "10001", "10001", "10101", "10101", "11011", "10001");
        put('X', "10001", "01010", "00100", "00100", "01010", "10001", "10001");
        put('Y', "10001", "01010", "00100", "00100", "00100", "00100", "00100");
        put('Z', "11111", "00001", "00010", "00100", "01000", "10000", "11111");
    }

    private static void put(char c, String... rows) {
        FONT_5X7.put(c, rows);
    }

    private PixelDigitRenderer() {}

    public static String[] glyph(char c) {
        char up = Character.toUpperCase(c);
        String[] g = FONT_5X7.get(up);
        return g != null ? g : FONT_5X7.get(' ');
    }

    public static int measureDotMatrixWidth(String text, int dotSize, int dotGap, int charGap) {
        if (text == null || text.isEmpty()) return 0;
        int total = 0;
        int step = dotSize + dotGap;
        for (int i = 0; i < text.length(); i++) {
            String[] g = glyph(text.charAt(i));
            int cols = g[0].length();
            total += cols * step - dotGap;
            if (i < text.length() - 1) total += charGap;
        }
        return total;
    }

    public static int measureDotMatrixHeight(int dotSize, int dotGap) {
        return 7 * (dotSize + dotGap) - dotGap;
    }

    /**
     * Draws a traffic-light / industrial LED dot-matrix string with unlit ghost lamp sockets,
     * luminous active dots, and a crisp bright inner highlight core on every lit lamp.
     */
    public static void drawDotMatrixString(String text, int x, int y, int dotSize, int dotGap, int charGap,
        int litColor, int unlitColor, boolean drawGhostSockets) {
        if (text == null || text.isEmpty()) return;
        int step = dotSize + dotGap;
        int coreColor = brighten(litColor, 0.45f);
        int haloColor = withAlpha(litColor, 0x3A);
        int cx = x;
        for (int i = 0; i < text.length(); i++) {
            String[] g = glyph(text.charAt(i));
            int cols = g[0].length();
            for (int r = 0; r < 7; r++) {
                String row = g[r];
                int py = y + r * step;
                for (int c = 0; c < cols; c++) {
                    int px = cx + c * step;
                    boolean on = c < row.length() && row.charAt(c) == '1';
                    if (on) {
                        if (dotSize >= 2) {
                            GuiDraw.drawRect(px - 1, py - 1, dotSize + 2, dotSize + 2, haloColor);
                        }
                        GuiDraw.drawRect(px, py, dotSize, dotSize, litColor);
                        if (dotSize >= 2) {
                            GuiDraw.drawRect(px, py, Math.max(1, dotSize - 1), Math.max(1, dotSize - 1), coreColor);
                        }
                    } else if (drawGhostSockets) {
                        GuiDraw.drawRect(px, py, dotSize, dotSize, unlitColor);
                    }
                }
            }
            cx += cols * step - dotGap + charGap;
        }
    }

    /**
     * Draws a single character as a glowing incandescent Nixie-tube filament (warm bloom + body + golden-white core).
     */
    public static void drawNixieGlyph(char ch, int x, int y, int w, int h, int filamentColor) {
        String[] g = glyph(ch);
        int cols = g[0].length();
        int cellW = Math.max(1, (w - 4) / Math.max(3, cols));
        int cellH = Math.max(1, (h - 4) / 7);
        int stroke = Math.max(1, Math.min(cellW, cellH));
        int drawW = cols * stroke;
        int drawH = 7 * stroke;
        int ox = x + (w - drawW) / 2;
        int oy = y + (h - drawH) / 2;

        int outerBloom = withAlpha(0xFFFF4800, 0x42);
        int midGlow = filamentColor;
        int hotCore = 0xFFFFF0C8;

        // Pass 1: warm atmospheric orange bloom
        for (int r = 0; r < 7; r++) {
            String row = g[r];
            for (int c = 0; c < cols; c++) {
                if (c < row.length() && row.charAt(c) == '1') {
                    GuiDraw.drawRect(ox + c * stroke - 1, oy + r * stroke - 1, stroke + 2, stroke + 2, outerBloom);
                }
            }
        }
        // Pass 2: glowing orange filament body
        for (int r = 0; r < 7; r++) {
            String row = g[r];
            for (int c = 0; c < cols; c++) {
                if (c < row.length() && row.charAt(c) == '1') {
                    GuiDraw.drawRect(ox + c * stroke, oy + r * stroke, stroke, stroke, midGlow);
                }
            }
        }
        // Pass 3: incandescent golden-white inner wire core
        int coreSize = Math.max(1, stroke - 1);
        for (int r = 0; r < 7; r++) {
            String row = g[r];
            for (int c = 0; c < cols; c++) {
                if (c < row.length() && row.charAt(c) == '1') {
                    GuiDraw.drawRect(ox + c * stroke, oy + r * stroke, coreSize, coreSize, hotCore);
                }
            }
        }
    }

    /**
     * Draws a crisp pixel numeral inside a mechanical split-flap tile, shading the lower half
     * slightly darker and slicing across the exact horizontal hinge seam.
     */
    public static void drawSplitFlapGlyph(char ch, int x, int y, int w, int h, int topColor, int bottomColor) {
        String[] g = glyph(ch);
        int cols = g[0].length();
        int step = Math.max(1, Math.min((w - 4) / Math.max(3, cols), (h - 4) / 7));
        int drawW = cols * step;
        int drawH = 7 * step;
        int ox = x + (w - drawW) / 2;
        int oy = y + (h - drawH) / 2;
        int midY = y + h / 2;
        for (int r = 0; r < 7; r++) {
            String row = g[r];
            int py = oy + r * step;
            int col = (py + step / 2 < midY) ? topColor : bottomColor;
            for (int c = 0; c < cols; c++) {
                if (c < row.length() && row.charAt(c) == '1') {
                    GuiDraw.drawRect(ox + c * step, py, step, step, col);
                }
            }
        }
    }

    /**
     * Draws bold, solid, chunky glowing pixel numerals (no inter-dot gaps inside strokes) for
     * high-impact hero percentages like GTSR {@code 54.00%}. Renders at crisp integer pixel scale
     * with soft colored glow backdrop + top highlight bevel so every digit pops like control-room LEDs.
     */
    public static int measureSolidBoldWidth(String text, int scale, int charGap) {
        if (text == null || text.isEmpty()) return 0;
        int total = 0;
        for (int i = 0; i < text.length(); i++) {
            String[] g = glyph(text.charAt(i));
            total += g[0].length() * scale;
            if (i < text.length() - 1) total += charGap;
        }
        return total;
    }

    public static void drawSolidBoldString(String text, int x, int y, int scale, int charGap, int color) {
        if (text == null || text.isEmpty()) return;
        int s = Math.max(1, scale);
        int halo = withAlpha(color, 0x2E);
        int topBevel = brighten(color, 0.36f);
        int botShade = darken(color, 0.74f);
        int cx = x;
        for (int i = 0; i < text.length(); i++) {
            String[] g = glyph(text.charAt(i));
            int cols = g[0].length();
            // Pass 1: crisp tight dark drop-shadow + subtle colored rim glow
            for (int r = 0; r < 7; r++) {
                String row = g[r];
                int py = y + r * s;
                for (int c = 0; c < cols; c++) {
                    if (c < row.length() && row.charAt(c) == '1') {
                        int px = cx + c * s;
                        GuiDraw.drawRect(px - 1, py - 1, s + 2, s + 2, halo);
                        GuiDraw.drawRect(px + 1, py + 1, s, s, 0xCC04060A);
                    }
                }
            }
            // Pass 2: chunky solid pixel body + crisp top highlight + bottom pixel shade
            for (int r = 0; r < 7; r++) {
                String row = g[r];
                int py = y + r * s;
                for (int c = 0; c < cols; c++) {
                    if (c < row.length() && row.charAt(c) == '1') {
                        int px = cx + c * s;
                        GuiDraw.drawRect(px, py, s, s, color);
                        if (s >= 2 && (r == 0 || g[r - 1].charAt(c) == '0')) {
                            GuiDraw.drawRect(px, py, s, 1, topBevel);
                        }
                        if (s >= 2 && (r == 6 || g[r + 1].charAt(c) == '0')) {
                            GuiDraw.drawRect(px, py + s - 1, s, 1, botShade);
                        }
                    }
                }
            }
            cx += cols * s + charGap;
        }
    }

    /**
     * Draws a crisp scaled hero readout using Minecraft's FontRenderer (ideal for bold glowing
     * percentages like GTSR {@code 54.00%} that scale cleanly at 1.35x-2.0x inside a dark well).
     */
    public static void drawScaledHeroText(String text, int x, int y, int width, int height, float preferredScale,
        int color, boolean centered) {
        if (text == null || text.isEmpty() || width < 8 || height < 8) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRenderer == null) return;
        FontRenderer fr = mc.fontRenderer;
        int rawW = Math.max(1, fr.getStringWidth(text));
        int rawH = Math.max(8, fr.FONT_HEIGHT);

        float maxScaleW = (width - 2f) / rawW;
        float maxScaleH = (height - 1f) / rawH;
        float scale = Math.min(preferredScale, Math.min(maxScaleW, maxScaleH));
        scale = Math.max(0.75f, scale);

        float drawW = rawW * scale;
        float drawH = rawH * scale;
        float dx = centered ? (x + (width - drawW) * 0.5f) : (x + 1f);
        float dy = y + (height - drawH) * 0.5f + 0.5f;

        GL11.glPushMatrix();
        GL11.glTranslatef(dx, dy, 0f);
        GL11.glScalef(scale, scale, 1f);
        // Subtle glow back-drop + crisp dark shadow + luminous foreground
        fr.drawString(text, 1, 1, 0xCC06080C, false);
        fr.drawString(text, 0, 0, color, false);
        GL11.glPopMatrix();
    }

    /**
     * Draws an authentic 5-skin hardware casing around a dark instrument screen (MFD, Traffic LED,
     * Nixie rack, Split-Flap board) with stepped pixel corners, directional 2px metallic/wood bevels,
     * 4x4 slotted corner screws, and recessed inner cavity shadow.
     */
    public static void drawHardwareBezel(int x, int y, int w, int h, UiSkin.Context skin, int screenBg,
        int accentOverride, boolean sunHood) {
        if (w < 10 || h < 10) return;
        String id = V7ModuleSkinAssets.normalizeSkinId(skin);
        V7ModuleSkinAssets.Tokens tk = V7ModuleSkinAssets.tokens(skin);
        int accent = accentOverride != 0 ? accentOverride : tk.accentBright;

        int outerRim = tk.outline;
        int casingFill;
        int bevelHi;
        int bevelLo;
        int screwHi;
        int screwLo;
        if ("industrial".equals(id)) {
            casingFill = 0xFF2B323D;
            bevelHi = 0xFF6B788B;
            bevelLo = 0xFF171C24;
            screwHi = 0xFFA2B1C4;
            screwLo = 0xFF14181F;
        } else if ("scifi".equals(id)) {
            casingFill = 0xFF162B3E;
            bevelHi = 0xFF7FD1F5;
            bevelLo = 0xFF0C1824;
            screwHi = 0xFFB8EEFF;
            screwLo = 0xFF0D2030;
        } else if ("neko".equals(id)) {
            casingFill = 0xFF623B18;
            bevelHi = 0xFFE8A846;
            bevelLo = 0xFF3A2009;
            screwHi = 0xFFFFE599;
            screwLo = 0xFF3E220A;
        } else if ("kraft".equals(id)) {
            casingFill = 0xFF644222;
            bevelHi = 0xFFD9A65C;
            bevelLo = 0xFF3A2310;
            screwHi = 0xFFF2D499;
            screwLo = 0xFF3E2612;
        } else { // enamel
            casingFill = 0xFF19382A;
            bevelHi = 0xFF8CD4B0;
            bevelLo = 0xFF0D2017;
            screwHi = 0xFFF5D882;
            screwLo = 0xFF0E2118;
        }

        // Stepped-corner outer casing with strong directional pixel bevel
        drawPixelBevelBox(x, y, w, h, outerRim, bevelHi, bevelLo, casingFill, true);

        // Recessed screen cavity with deep top/left cast shadow & subtle bottom/right glass rim
        int pad = 4;
        int sx = x + pad;
        int sy = y + pad;
        int sw = Math.max(4, w - pad * 2);
        int sh = Math.max(4, h - pad * 2);
        GuiDraw.drawRect(sx, sy, sw, sh, screenBg);
        // Deep inset recess frame
        GuiDraw.drawRect(sx - 1, sy - 1, sw + 2, 1, 0xFF05070A);
        GuiDraw.drawRect(sx - 1, sy - 1, 1, sh + 2, 0xFF05070A);
        GuiDraw.drawRect(sx - 1, sy + sh, sw + 2, 1, withAlpha(bevelHi, 0x55));
        GuiDraw.drawRect(sx + sw, sy - 1, 1, sh + 2, withAlpha(bevelHi, 0x44));
        GuiDraw.drawBorderInsideXYWH(sx, sy, sw, sh, 0xFF030508);

        // Optional traffic-signal sun-hood top shadow inside the cavity
        if (sunHood && sh >= 12) {
            GuiDraw.drawRect(sx + 1, sy + 1, sw - 2, 2, 0xBB000000);
            drawDitherStrip(sx + 1, sy + 3, sw - 2, 2, 0x55000000, 0x00000000, 1);
        }

        // Corner hardware details: 3x3 pixel slotted screws (or sci-fi stepped brackets)
        if ("scifi".equals(id)) {
            GuiDraw.drawRect(x + 2, y + 2, 6, 1, screwHi);
            GuiDraw.drawRect(x + 2, y + 2, 1, 6, screwHi);
            GuiDraw.drawRect(x + w - 8, y + 2, 6, 1, screwHi);
            GuiDraw.drawRect(x + w - 3, y + 2, 1, 6, screwHi);
            GuiDraw.drawRect(x + 2, y + h - 3, 6, 1, screwHi);
            GuiDraw.drawRect(x + 2, y + h - 8, 1, 6, screwHi);
            GuiDraw.drawRect(x + w - 8, y + h - 3, 6, 1, screwHi);
            GuiDraw.drawRect(x + w - 3, y + h - 8, 1, 6, screwHi);
        } else {
            drawPixelScrew(x + 1, y + 1, screwHi, casingFill, screwLo);
            drawPixelScrew(x + w - 4, y + 1, screwHi, casingFill, screwLo);
            drawPixelScrew(x + 1, y + h - 4, screwHi, casingFill, screwLo);
            drawPixelScrew(x + w - 4, y + h - 4, screwHi, casingFill, screwLo);
        }

        // Top center recessed LED indicator bar (breaks sterile symmetry with tactile hardware detail)
        if (w >= 32) {
            int barW = Math.min(24, Math.max(10, w / 5));
            int bx = x + (w - barW) / 2;
            GuiDraw.drawRect(bx - 1, y + 1, barW + 2, 2, 0xFF07090D);
            GuiDraw.drawRect(bx, y + 1, barW, 1, accent);
            GuiDraw.drawRect(bx + 1, y + 2, Math.max(2, barW - 2), 1, withAlpha(accent, 0x77));
        }
    }

    /** Draws a 3x3 tactile pixel bolt/screw with top-left specular and dark diagonal slot. */
    public static void drawPixelScrew(int x, int y, int hi, int mid, int lo) {
        GuiDraw.drawRect(x, y, 3, 3, mid);
        GuiDraw.drawRect(x, y, 2, 1, hi);
        GuiDraw.drawRect(x, y + 1, 1, 1, hi);
        GuiDraw.drawRect(x + 1, y + 2, 2, 1, lo);
        GuiDraw.drawRect(x + 2, y + 1, 1, 1, lo);
        GuiDraw.drawRect(x + 1, y + 1, 1, 1, lo);
    }

    /**
     * Draws a chunky pixel-art beveled panel with optional stepped 1px notched corners and
     * directional 2px highlight/shadow depth (anti-flat-CSS primitive).
     */
    public static void drawPixelBevelBox(int x, int y, int w, int h, int outline, int hi, int lo, int fill,
        boolean cutCorners) {
        if (w < 6 || h < 6) return;
        if (cutCorners) {
            // Fill interior leaving 1px stepped corner notches
            GuiDraw.drawRect(x + 1, y, w - 2, h, fill);
            GuiDraw.drawRect(x, y + 1, w, h - 2, fill);
            // Stepped pixel outline
            GuiDraw.drawRect(x + 1, y, w - 2, 1, outline);
            GuiDraw.drawRect(x + 1, y + h - 1, w - 2, 1, outline);
            GuiDraw.drawRect(x, y + 1, 1, h - 2, outline);
            GuiDraw.drawRect(x + w - 1, y + 1, 1, h - 2, outline);
            // Corner step pixels
            GuiDraw.drawRect(x + 1, y + 1, 1, 1, outline);
            GuiDraw.drawRect(x + w - 2, y + 1, 1, 1, outline);
            GuiDraw.drawRect(x + 1, y + h - 2, 1, 1, outline);
            GuiDraw.drawRect(x + w - 2, y + h - 2, 1, 1, outline);
            // Directional inner bevel (bright top/left, dark bottom/right)
            GuiDraw.drawRect(x + 2, y + 1, Math.max(1, w - 4), 1, hi);
            GuiDraw.drawRect(x + 1, y + 2, 1, Math.max(1, h - 4), hi);
            GuiDraw.drawRect(x + 2, y + h - 2, Math.max(1, w - 4), 1, lo);
            GuiDraw.drawRect(x + w - 2, y + 2, 1, Math.max(1, h - 4), lo);
            // Secondary subtle shadow shelf for extra thickness
            if (w >= 12 && h >= 12) {
                GuiDraw.drawRect(x + 2, y + h - 3, Math.max(1, w - 4), 1, withAlpha(lo, 0x66));
                GuiDraw.drawRect(x + 2, y + 2, 1, 1, brighten(hi, 0.35f));
            }
        } else {
            GuiDraw.drawRect(x, y, w, h, fill);
            GuiDraw.drawBorderInsideXYWH(x, y, w, h, outline);
            GuiDraw.drawRect(x + 1, y + 1, Math.max(1, w - 2), 1, hi);
            GuiDraw.drawRect(x + 1, y + 1, 1, Math.max(1, h - 2), hi);
            GuiDraw.drawRect(x + 1, y + h - 2, Math.max(1, w - 2), 1, lo);
            GuiDraw.drawRect(x + w - 2, y + 1, 1, Math.max(1, h - 2), lo);
        }
    }

    /**
     * Draws a tactile 3D pixel keycap / backlit annunciator lamp / filter chip with stepped corners,
     * 2px raised specular cap, 2px dark physical bottom skirt, and 2x2 pixel checkerboard dither sheen.
     */
    public static void drawPixelKeycap(int x, int y, int w, int h, int baseFill, int hiRim, int loSkirt, int outline,
        boolean recessed, boolean frostedDither) {
        if (w < 8 || h < 8) return;
        int topCol = recessed ? loSkirt : hiRim;
        int botCol = recessed ? withAlpha(hiRim, 0x55) : loSkirt;
        drawPixelBevelBox(x, y, w, h, outline, topCol, botCol, baseFill, true);

        if (!recessed && h >= 11) {
            // Extra 1px raised bottom skirt thickness so buttons feel genuinely pressable!
            GuiDraw.drawRect(x + 2, y + h - 3, Math.max(1, w - 4), 1, loSkirt);
            // Bright top-left pixel glint
            GuiDraw.drawRect(x + 2, y + 2, 2, 1, brighten(hiRim, 0.45f));
            GuiDraw.drawRect(x + 2, y + 3, 1, 1, brighten(hiRim, 0.25f));
        }

        if (frostedDither && w >= 14 && h >= 12) {
            // Subtle 2x2 pixel dither sheen along top & bottom edges (breaks flat vector monotony)
            drawDitherStrip(x + 3, y + 2, Math.max(2, w - 6), 2, recessed ? 0x1E000000 : 0x26FFFFFF, 0x00000000, 2);
            drawDitherStrip(x + 3, y + h - 5, Math.max(2, w - 6), 2, 0x2A000000, 0x00000000, 2);
        }
    }

    /**
     * Draws a crisp pixel checkerboard dither block (cellSize 1 or 2) — authentic Minecraft/GTNH
     * pixel texture for fluid/thermal/progress bars and textured instrument panels.
     */
    public static void drawDitherStrip(int x, int y, int w, int h, int colorA, int colorB, int cellSize) {
        int cs = Math.max(1, cellSize);
        for (int py = 0; py < h; py += cs) {
            int rowIdx = py / cs;
            int rh = Math.min(cs, h - py);
            for (int px = 0; px < w; px += cs) {
                int colIdx = px / cs;
                int rw = Math.min(cs, w - px);
                int col = ((rowIdx + colIdx) & 1) == 0 ? colorA : colorB;
                if ((col >>> 24) != 0) {
                    GuiDraw.drawRect(x + px, y + py, rw, rh, col);
                }
            }
        }
    }

    public static int darken(int argb, float factor) {
        int a = (argb >>> 24) & 0xFF;
        int r = Math.max(0, Math.round(((argb >>> 16) & 0xFF) * factor));
        int g = Math.max(0, Math.round(((argb >>> 8) & 0xFF) * factor));
        int b = Math.max(0, Math.round((argb & 0xFF) * factor));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int brighten(int argb, float amount) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        r = Math.min(255, Math.round(r + (255 - r) * amount));
        g = Math.min(255, Math.round(g + (255 - g) * amount));
        b = Math.min(255, Math.round(b + (255 - b) * amount));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int withAlpha(int argb, int alpha) {
        return ((alpha & 0xFF) << 24) | (argb & 0x00FFFFFF);
    }
}
