// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.widget.sizer.Area;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * V8 Core Pixel-Art Display Rendering Engine ({@code PixelDigitRenderer}).
 *
 * <p>
 * Provides integer-grid crisp pixel typography and hardware casings with authentic Minecraft/GTNH
 * pixel texture (zero blurry anti-aliasing or smooth plastic flats):
 * 1. Compact 5x7 glyphs for HeroReadoutCard & compact panels (plus bitmask export for GLSL glyph glow).
 * 2. Bent-wire Nixie cathodes and the legacy 7x11 bitmap export.
 * 3. Tall 7x11 bold industrial glyphs for SplitFlapCounter & TrafficLedDisplay.
 * 4. 14-segment crisp VFD character strokes & bitmask export for GLSL segment glow.
 * 5. Textured 5-skin pixel hardware bezels with stepped corners, rivets, vent grooves, and dither tooth.
 */
public final class PixelDigitRenderer {

    private static final Map<Character, String[]> FONT_5X7 = new HashMap<Character, String[]>();
    private static final Map<Character, String[]> HERO_5X7 = new HashMap<Character, String[]>();
    private static final Map<Character, String[]> NIXIE_7X11 = new HashMap<Character, String[]>();
    private static final Map<Character, String[]> TALL_7X11 = new HashMap<Character, String[]>();
    private static final int MATRIX_SOCKET_COLOR = 0xFF292E34;
    private static final int FINE_MATRIX_SOCKET_COLOR = 0xFF22272D;

    static {
        // ---- 5x7 Compact Pixel Font ----
        put5('0', "01110", "10001", "10011", "10101", "11001", "10001", "01110");
        put5('1', "00100", "01100", "00100", "00100", "00100", "00100", "01110");
        put5('2', "01110", "10001", "00001", "00110", "01000", "10000", "11111");
        put5('3', "11110", "00001", "00001", "01110", "00001", "00001", "11110");
        put5('4', "00010", "00110", "01010", "10010", "11111", "00010", "00010");
        put5('5', "11111", "10000", "11110", "00001", "00001", "10001", "01110");
        put5('6', "01110", "10000", "11110", "10001", "10001", "10001", "01110");
        put5('7', "11111", "00001", "00010", "00100", "01000", "01000", "01000");
        put5('8', "01110", "10001", "10001", "01110", "10001", "10001", "01110");
        put5('9', "01110", "10001", "10001", "01111", "00001", "00010", "01100");
        put5('.', "000", "000", "000", "000", "000", "011", "011");
        put5(',', "000", "000", "000", "000", "000", "010", "100");
        put5(':', "000", "010", "010", "000", "010", "010", "000");
        put5('%', "11001", "11010", "00100", "00100", "01011", "10011", "00000");
        put5('+', "00000", "00100", "00100", "11111", "00100", "00100", "00000");
        put5('-', "00000", "00000", "00000", "11111", "00000", "00000", "00000");
        put5('/', "00001", "00010", "00100", "00100", "01000", "10000", "00000");
        put5(' ', "000", "000", "000", "000", "000", "000", "000");
        put5('\u2007', "00000", "00000", "00000", "00000", "00000", "00000", "00000");
        put5('A', "01110", "10001", "10001", "11111", "10001", "10001", "10001");
        put5('B', "11110", "10001", "10001", "11110", "10001", "10001", "11110");
        put5('C', "01110", "10001", "10000", "10000", "10000", "10001", "01110");
        put5('D', "11100", "10010", "10001", "10001", "10001", "10010", "11100");
        put5('E', "11111", "10000", "10000", "11110", "10000", "10000", "11111");
        put5('F', "11111", "10000", "10000", "11110", "10000", "10000", "10000");
        put5('G', "01110", "10001", "10000", "10111", "10001", "10001", "01110");
        put5('H', "10001", "10001", "10001", "11111", "10001", "10001", "10001");
        put5('I', "01110", "00100", "00100", "00100", "00100", "00100", "01110");
        put5('J', "00111", "00010", "00010", "00010", "10010", "10010", "01100");
        put5('K', "10001", "10010", "10100", "11000", "10100", "10010", "10001");
        put5('L', "10000", "10000", "10000", "10000", "10000", "10000", "11111");
        put5('M', "10001", "11011", "10101", "10101", "10001", "10001", "10001");
        put5('N', "10001", "11001", "10101", "10011", "10001", "10001", "10001");
        put5('O', "01110", "10001", "10001", "10001", "10001", "10001", "01110");
        put5('P', "11110", "10001", "10001", "11110", "10000", "10000", "10000");
        put5('Q', "01110", "10001", "10001", "10001", "10101", "10010", "01101");
        put5('R', "11110", "10001", "10001", "11110", "10100", "10010", "10001");
        put5('S', "01111", "10000", "10000", "01110", "00001", "00001", "11110");
        put5('T', "11111", "00100", "00100", "00100", "00100", "00100", "00100");
        put5('U', "10001", "10001", "10001", "10001", "10001", "10001", "01110");
        put5('V', "10001", "10001", "10001", "10001", "10001", "01010", "00100");
        put5('W', "10001", "10001", "10001", "10101", "10101", "11011", "10001");
        put5('X', "10001", "01010", "00100", "00100", "01010", "10001", "10001");
        put5('Y', "10001", "01010", "00100", "00100", "00100", "00100", "00100");
        put5('Z', "11111", "00001", "00010", "00100", "01000", "10000", "11111");

        // Hero meters use the same digits and capitals, with case-sensitive suffixes and symbols.
        HERO_5X7.putAll(FONT_5X7);
        putHero('a', "00000", "00000", "01110", "00001", "01111", "10001", "01111");
        putHero('b', "10000", "10000", "10110", "11001", "10001", "10001", "11110");
        putHero('c', "00000", "00000", "01110", "10001", "10000", "10001", "01110");
        putHero('d', "00001", "00001", "01101", "10011", "10001", "10001", "01111");
        putHero('e', "00000", "00000", "01110", "10001", "11111", "10000", "01110");
        putHero('f', "00110", "01001", "01000", "11100", "01000", "01000", "01000");
        putHero('g', "00000", "01111", "10001", "10001", "01111", "00001", "01110");
        putHero('h', "10000", "10000", "10110", "11001", "10001", "10001", "10001");
        putHero('i', "010", "000", "110", "010", "010", "010", "111");
        putHero('j', "00010", "00000", "00110", "00010", "00010", "10010", "01100");
        putHero('k', "10000", "10000", "10001", "10010", "11100", "10010", "10001");
        putHero('l', "110", "010", "010", "010", "010", "010", "111");
        putHero('m', "00000", "00000", "11010", "10101", "10101", "10101", "10101");
        putHero('n', "00000", "00000", "10110", "11001", "10001", "10001", "10001");
        putHero('o', "00000", "00000", "01110", "10001", "10001", "10001", "01110");
        putHero('p', "00000", "11110", "10001", "10001", "11110", "10000", "10000");
        putHero('q', "00000", "01111", "10001", "10001", "01111", "00001", "00001");
        putHero('r', "00000", "00000", "10110", "11001", "10000", "10000", "10000");
        putHero('s', "00000", "00000", "01111", "10000", "01110", "00001", "11110");
        putHero('t', "01000", "01000", "11100", "01000", "01000", "01001", "00110");
        putHero('u', "00000", "00000", "10001", "10001", "10001", "10011", "01101");
        putHero('v', "00000", "00000", "10001", "10001", "10001", "01010", "00100");
        putHero('w', "00000", "00000", "10001", "10001", "10101", "10101", "01010");
        putHero('x', "00000", "00000", "10001", "01010", "00100", "01010", "10001");
        putHero('y', "00000", "10001", "10001", "10001", "01111", "00001", "01110");
        putHero('z', "00000", "00000", "11111", "00010", "00100", "01000", "11111");

        putHero('.', "00", "00", "00", "00", "00", "11", "11");
        putHero('%', "11001", "11001", "00010", "00100", "01000", "10011", "10011");
        putHero('!', "1", "1", "1", "1", "1", "0", "1");
        putHero('"', "101", "101", "101", "000", "000", "000", "000");
        putHero('#', "01010", "01010", "11111", "01010", "11111", "01010", "01010");
        putHero('$', "00100", "01111", "10100", "01110", "00101", "11110", "00100");
        putHero('&', "01100", "10010", "10100", "01000", "10101", "10010", "01101");
        putHero('\'', "1", "1", "1", "0", "0", "0", "0");
        putHero('(', "001", "010", "100", "100", "100", "010", "001");
        putHero(')', "100", "010", "001", "001", "001", "010", "100");
        putHero('*', "00000", "10101", "01110", "11111", "01110", "10101", "00000");
        putHero(';', "000", "010", "010", "000", "010", "010", "100");
        putHero('<', "00010", "00100", "01000", "10000", "01000", "00100", "00010");
        putHero('=', "00000", "00000", "11111", "00000", "11111", "00000", "00000");
        putHero('>', "01000", "00100", "00010", "00001", "00010", "00100", "01000");
        putHero('?', "01110", "10001", "00001", "00010", "00100", "00000", "00100");
        putHero('@', "01110", "10001", "10111", "10101", "10111", "10000", "01110");
        putHero('[', "111", "100", "100", "100", "100", "100", "111");
        putHero('\\', "10000", "01000", "00100", "00100", "00010", "00001", "00000");
        putHero(']', "111", "001", "001", "001", "001", "001", "111");
        putHero('^', "00100", "01010", "10001", "00000", "00000", "00000", "00000");
        putHero('_', "00000", "00000", "00000", "00000", "00000", "00000", "11111");
        putHero('`', "100", "010", "001", "000", "000", "000", "000");
        putHero('{', "0011", "0100", "0100", "1000", "0100", "0100", "0011");
        putHero('|', "1", "1", "1", "1", "1", "1", "1");
        putHero('}', "1100", "0010", "0010", "0001", "0010", "0010", "1100");
        putHero('~', "00000", "00000", "01001", "10110", "00000", "00000", "00000");
        HERO_5X7.put('−', FONT_5X7.get('-'));
        HERO_5X7.put('–', FONT_5X7.get('-'));
        HERO_5X7.put('—', FONT_5X7.get('-'));
        putHero('±', "00100", "00100", "11111", "00100", "00100", "00000", "11111");
        putHero('×', "00000", "10001", "01010", "00100", "01010", "10001", "00000");
        putHero('÷', "00000", "00100", "00000", "11111", "00000", "00100", "00000");
        putHero('°', "010", "101", "010", "000", "000", "000", "000");
        putHero('≠', "00001", "00010", "11111", "00100", "11111", "01000", "10000");
        putHero('≈', "00000", "01001", "10110", "00000", "01001", "10110", "00000");
        putHero('≤', "00011", "01100", "10000", "01100", "00011", "00000", "11111");
        putHero('≥', "11000", "00110", "00001", "00110", "11000", "00000", "11111");
        putHero('∞', "00000", "00000", "01010", "10101", "10101", "01010", "00000");
        putHero('√', "00011", "00100", "00100", "10100", "10100", "01000", "01000");
        putHero('π', "00000", "00000", "11111", "01010", "01010", "01010", "10011");
        putHero('∑', "11111", "10000", "01000", "00100", "01000", "10000", "11111");
        putHero('∫', "011", "010", "010", "010", "010", "010", "110");
        putHero('μ', "00000", "00000", "10001", "10001", "10001", "11110", "10000");
        putHero('Ω', "01110", "10001", "10001", "10001", "01010", "01010", "11011");
        putHero('Δ', "00100", "01010", "01010", "10001", "10001", "10001", "11111");
        putHero('∏', "11111", "10001", "10001", "10001", "10001", "10001", "10001");
        putHero('∂', "01100", "00010", "00001", "01111", "10001", "10001", "01110");
        putHero('→', "00000", "00100", "00010", "11111", "00010", "00100", "00000");
        putHero('↔', "00000", "00000", "01010", "11111", "01010", "00000", "00000");
        putHero('·', "00", "00", "00", "11", "11", "00", "00");
        putHero('‰', "10001", "10010", "00100", "00100", "01000", "10101", "10101");
        putHero('∝', "00000", "00000", "01011", "10100", "10100", "01011", "00000");
        putHero('∈', "01111", "10000", "10000", "11111", "10000", "10000", "01111");
        putHero('。', "000", "000", "000", "000", "010", "101", "010");
        putHero('、', "000", "000", "000", "000", "100", "010", "001");
        putHero('《', "00000", "01001", "10010", "10010", "10010", "01001", "00000");
        putHero('》', "00000", "10010", "01001", "01001", "01001", "10010", "00000");
        HERO_5X7.put('µ', HERO_5X7.get('μ'));
        HERO_5X7.put('Ω', HERO_5X7.get('Ω'));
        HERO_5X7.put('∆', HERO_5X7.get('Δ'));
        HERO_5X7.put('【', HERO_5X7.get('['));
        HERO_5X7.put('】', HERO_5X7.get(']'));
        HERO_5X7.put('　', HERO_5X7.get(' '));
        for (char c = '!'; c <= '~'; c++) {
            HERO_5X7.put((char) (c + 0xFEE0), HERO_5X7.get(c));
        }

        // ---- Legacy Nixie 7x11 bitmap export ----
        putNixie(
            '0',
            "0011100",
            "0100010",
            "1000001",
            "1000001",
            "1000001",
            "1000001",
            "1000001",
            "1000001",
            "1000001",
            "0100010",
            "0011100");
        putNixie(
            '1',
            "0001000",
            "0011000",
            "0101000",
            "0001000",
            "0001000",
            "0001000",
            "0001000",
            "0001000",
            "0001000",
            "0001000",
            "0011100");
        putNixie(
            '2',
            "0111100",
            "1000010",
            "0000001",
            "0000001",
            "0000010",
            "0000100",
            "0001000",
            "0010000",
            "0100000",
            "1000000",
            "1111111");
        putNixie(
            '3',
            "0111110",
            "1000001",
            "0000010",
            "0000100",
            "0011100",
            "0000010",
            "0000001",
            "0000001",
            "0000001",
            "1000010",
            "0111100");
        putNixie(
            '4',
            "0000100",
            "0001100",
            "0010100",
            "0100100",
            "1000100",
            "1000100",
            "1111111",
            "0000100",
            "0000100",
            "0000100",
            "0000100");
        putNixie(
            '5',
            "1111110",
            "1000000",
            "1000000",
            "1000000",
            "1111100",
            "0000010",
            "0000001",
            "0000001",
            "0000001",
            "1000010",
            "0111100");
        putNixie(
            '6',
            "0011110",
            "0100000",
            "1000000",
            "1000000",
            "1011100",
            "1100010",
            "1000001",
            "1000001",
            "1000001",
            "0100010",
            "0011100");
        putNixie(
            '7',
            "1111111",
            "0000001",
            "0000010",
            "0000010",
            "0000100",
            "0001000",
            "0001000",
            "0010000",
            "0010000",
            "0010000",
            "0010000");
        putNixie(
            '8',
            "0111110",
            "1000001",
            "1000001",
            "1000001",
            "0100010",
            "0011100",
            "0100010",
            "1000001",
            "1000001",
            "1000001",
            "0111110");
        putNixie(
            '9',
            "0011100",
            "0100010",
            "1000001",
            "1000001",
            "1000001",
            "0100011",
            "0011101",
            "0000001",
            "0000010",
            "0000100",
            "0111000");
        putNixie(
            '%',
            "0100001",
            "1010001",
            "0100010",
            "0000010",
            "0000100",
            "0001000",
            "0010000",
            "0010000",
            "0100010",
            "1000101",
            "1000010");
        putNixie(
            'K',
            "1000001",
            "1000010",
            "1000100",
            "1001000",
            "1010000",
            "1100000",
            "1010000",
            "1001000",
            "1000100",
            "1000010",
            "1000001");
        putNixie(
            '+',
            "0000000",
            "0000000",
            "0001000",
            "0001000",
            "0001000",
            "1111111",
            "0001000",
            "0001000",
            "0001000",
            "0000000",
            "0000000");
        putNixie(
            '-',
            "0000000",
            "0000000",
            "0000000",
            "0000000",
            "0000000",
            "0111110",
            "0000000",
            "0000000",
            "0000000",
            "0000000",
            "0000000");
        putNixie(
            ' ',
            "0000000",
            "0000000",
            "0000000",
            "0000000",
            "0000000",
            "0000000",
            "0000000",
            "0000000",
            "0000000",
            "0000000",
            "0000000");

        // ---- Tall Bold 7x11 Industrial Font (Split-Flap & Street Traffic LED Countdown) ----
        putTall(
            '0',
            "0111110",
            "1100011",
            "1100011",
            "1100111",
            "1101011",
            "1101011",
            "1110011",
            "1100011",
            "1100011",
            "1100011",
            "0111110");
        putTall(
            '1',
            "0001100",
            "0011100",
            "0111100",
            "0001100",
            "0001100",
            "0001100",
            "0001100",
            "0001100",
            "0001100",
            "0001100",
            "0111111");
        putTall(
            '2',
            "0111110",
            "1100011",
            "0000011",
            "0000011",
            "0000110",
            "0001100",
            "0011000",
            "0110000",
            "1100000",
            "1100011",
            "1111111");
        putTall(
            '3',
            "0111110",
            "1100011",
            "0000011",
            "0000011",
            "0011110",
            "0011110",
            "0000011",
            "0000011",
            "0000011",
            "1100011",
            "0111110");
        putTall(
            '4',
            "0000110",
            "0001110",
            "0011110",
            "0110110",
            "1100110",
            "1100110",
            "1111111",
            "0000110",
            "0000110",
            "0000110",
            "0000110");
        putTall(
            '5',
            "1111111",
            "1100000",
            "1100000",
            "1100000",
            "1111110",
            "0000011",
            "0000011",
            "0000011",
            "0000011",
            "1100011",
            "0111110");
        putTall(
            '6',
            "0111110",
            "1100011",
            "1100000",
            "1100000",
            "1111110",
            "1100011",
            "1100011",
            "1100011",
            "1100011",
            "1100011",
            "0111110");
        putTall(
            '7',
            "1111111",
            "1100011",
            "0000011",
            "0000110",
            "0000110",
            "0001100",
            "0001100",
            "0011000",
            "0011000",
            "0011000",
            "0011000");
        putTall(
            '8',
            "0111110",
            "1100011",
            "1100011",
            "1100011",
            "0111110",
            "0111110",
            "1100011",
            "1100011",
            "1100011",
            "1100011",
            "0111110");
        putTall(
            '9',
            "0111110",
            "1100011",
            "1100011",
            "1100011",
            "1100011",
            "0111111",
            "0000011",
            "0000011",
            "0000011",
            "1100011",
            "0111110");
        putTall(':', "000", "000", "011", "011", "000", "000", "000", "011", "011", "000", "000");
        putTall('.', "000", "000", "000", "000", "000", "000", "000", "000", "000", "011", "011");
        putTall(
            '%',
            "1100001",
            "1100011",
            "0000110",
            "0000110",
            "0001100",
            "0001100",
            "0011000",
            "0011000",
            "0110000",
            "1100011",
            "1000011");
        putTall(
            'K',
            "1100011",
            "1100110",
            "1101100",
            "1111000",
            "1110000",
            "1110000",
            "1111000",
            "1101100",
            "1100110",
            "1100011",
            "1100011");
        putTall(' ', "000", "000", "000", "000", "000", "000", "000", "000", "000", "000", "000");
    }

    private static void put5(char c, String... rows) {
        FONT_5X7.put(c, rows);
    }

    private static void putHero(char c, String... rows) {
        HERO_5X7.put(c, rows);
    }

    private static void putNixie(char c, String... rows) {
        NIXIE_7X11.put(c, rows);
    }

    private static void putTall(char c, String... rows) {
        TALL_7X11.put(c, rows);
    }

    private PixelDigitRenderer() {}

    public static String[] glyph(char c) {
        char up = Character.toUpperCase(c);
        String[] g = FONT_5X7.get(up);
        return g != null ? g : FONT_5X7.get(' ');
    }

    /** Case-sensitive instrument glyph rows. The returned array is shared and may be absent. */
    /** All registered input code units, including full-width aliases and spacing cells, in Unicode order. */
    public static String supportedReadoutCharacters() {
        char[] characters = new char[HERO_5X7.size()];
        int index = 0;
        for (char c : HERO_5X7.keySet()) characters[index++] = c;
        Arrays.sort(characters);
        return new String(characters);
    }

    static String[] readoutGlyph(char c) {
        return HERO_5X7.get(c);
    }

    static String[] faceGlyph(int codePoint) {
        return Character.isBmpCodePoint(codePoint) ? readoutGlyph((char) codePoint) : null;
    }

    /** Returns the legacy 7x11 bitmap for existing callers. */
    public static String[] nixieGlyph7x11(char c) {
        char up = Character.toUpperCase(c);
        String[] g = NIXIE_7X11.get(up);
        if (g != null) return g;
        // Graceful stretch of 5x7 fallback into 7x11 for rare characters
        return upscale5x7To7x11(glyph(up));
    }

    public static String[] tallGlyph7x11(char c) {
        char up = Character.toUpperCase(c);
        String[] g = TALL_7X11.get(up);
        if (g != null) return g;
        return upscale5x7To7x11(glyph(up));
    }

    private static String[] upscale5x7To7x11(String[] src) {
        int cols = src[0].length();
        String[] out = new String[11];
        for (int r = 0; r < 11; r++) {
            int sr = Math.min(6, (r * 7) / 11);
            String row = src[sr];
            if (cols == 3) {
                out[r] = row;
            } else {
                StringBuilder sb = new StringBuilder(7);
                for (int c = 0; c < 7; c++) {
                    int sc = Math.min(cols - 1, (c * cols) / 7);
                    sb.append(row.charAt(sc));
                }
                out[r] = sb.toString();
            }
        }
        return out;
    }

    /** Packs a glyph's rows into bitmasks (MSB = col 0) for exact GPU glyph-contour glow shaders. */
    public static int[] packBitmasks(String[] rows) {
        int[] masks = new int[rows.length];
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            int m = 0;
            int len = row.length();
            for (int c = 0; c < len; c++) {
                if (row.charAt(c) == '1') {
                    m |= (1 << c);
                }
            }
            masks[r] = m;
        }
        return masks;
    }

    public static int measureDotMatrixWidth(String text, int dotSize, int dotGap, int charGap) {
        return measureDotMatrixWidth(text, dotSize, dotGap, charGap, false);
    }

    static boolean supportsReadoutGlyphs(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (readoutGlyph(text.charAt(i)) == null) return false;
        }
        return true;
    }

    static int measureHeroMatrixWidth(String text, int dotSize, int dotGap, int charGap) {
        return measureDotMatrixWidth(text, dotSize, dotGap, charGap, true);
    }

    private static int measureDotMatrixWidth(String text, int dotSize, int dotGap, int charGap, boolean hero) {
        if (text == null || text.isEmpty()) return 0;
        int total = 0;
        int step = dotSize + dotGap;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            String[] g = hero ? readoutGlyph(c) : glyph(c);
            int cols = g[0].length();
            total += cols * step - dotGap;
            if (i < text.length() - 1) total += charGap;
        }
        return total;
    }

    public static int measureDotMatrixHeight(int dotSize, int dotGap) {
        return 7 * (dotSize + dotGap) - dotGap;
    }

    public static int measureTallDotMatrixWidth(String text, int dotSize, int dotGap, int charGap) {
        if (text == null || text.isEmpty()) return 0;
        int total = 0;
        int step = dotSize + dotGap;
        for (int i = 0; i < text.length(); i++) {
            String[] g = tallGlyph7x11(text.charAt(i));
            int cols = g[0].length();
            total += cols * step - dotGap;
            if (i < text.length() - 1) total += charGap;
        }
        return total;
    }

    public static int measureTallDotMatrixHeight(int dotSize, int dotGap) {
        return 11 * (dotSize + dotGap) - dotGap;
    }

    /**
     * Draws a traffic-light / industrial LED dot-matrix string with unlit ghost lamp sockets,
     * luminous active dots, and a crisp bright inner highlight core on every lit lamp.
     */
    /** Draws 5×7 glyphs. Tightly packed one-pixel glyphs without sockets are solid ink. */
    public static void drawDotMatrixString(String text, int x, int y, int dotSize, int dotGap, int charGap,
        int litColor, int unlitColor, boolean drawGhostSockets) {
        boolean glow = dotSize != 1 || dotGap != 0 || drawGhostSockets;
        drawDotMatrixString(text, x, y, dotSize, dotGap, charGap, litColor, unlitColor, drawGhostSockets, false, glow);
    }

    static void drawHeroMatrixString(String text, int x, int y, int dotSize, int dotGap, int charGap, int color,
        int haloColor, Area glass) {
        drawHeroSocketField(heroMatrixRasters(text), x, y, dotSize, dotGap, charGap, haloColor, glass, false);
        drawDotMatrixString(text, x, y, dotSize, dotGap, charGap, color, 0, false, true, false);
        float origin = x;
        float glow = UiClock.glowIntensity();
        if (dotGap == 0 || glow <= 0.01f) {
            drawLensSurface(glass, origin, y, dotSize, dotSize + dotGap);
            return;
        }

        // The optical pass follows each finished dot so its recess stays open and the core stays crisp.
        float intensity = Math.min(1.70f, 2.25f / glow);
        int step = dotSize + dotGap;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            String[] rows = readoutGlyph(ch);
            int columns = rows[0].length();
            if (ch != ' ') {
                V8HardwareShaders
                    .drawCrtDotGlow(x, y, dotSize, dotGap, packBitmasks(rows), columns, haloColor, intensity);
            }
            x += columns * step - dotGap + charGap;
        }
        drawLensSurface(glass, origin, y, dotSize, step);
    }

    static String[][] heroMatrixRasters(String text) {
        String[][] glyphs = new String[text.codePointCount(0, text.length())][];
        int rows = 7;
        for (int i = 0, at = 0; at < text.length(); i++) {
            int cp = text.codePointAt(at);
            String[] glyph = faceGlyph(cp);
            glyphs[i] = glyph == null ? readoutGlyph('?') : glyph;
            rows = Math.max(rows, glyphs[i].length);
            at += Character.charCount(cp);
        }
        for (int i = 0; i < glyphs.length; i++) {
            if (glyphs[i].length != rows) {
                glyphs[i] = scaleMatrixRaster(glyphs[i], rows / glyphs[i].length, rows);
            }
        }
        return glyphs;
    }

    private static String[] scaleMatrixRaster(String[] rows, int scale, int height) {
        String[] scaled = new String[height];
        if (height > rows.length * scale) {
            char[] blank = new char[rows[0].length() * scale];
            Arrays.fill(blank, '0');
            Arrays.fill(scaled, new String(blank));
        }
        int top = (height - rows.length * scale) / 2;
        for (int i = 0; i < rows.length; i++) {
            String row = rows[i];
            char[] bits = new char[row.length() * scale];
            for (int col = 0; col < row.length(); col++) {
                Arrays.fill(bits, col * scale, (col + 1) * scale, row.charAt(col));
            }
            Arrays.fill(scaled, top + i * scale, top + (i + 1) * scale, new String(bits));
        }
        return scaled;
    }

    static void drawHeroFineMatrix(String[][] glyphs, int scale, float x, float y, float dot, float gap, int color,
        int haloColor, Area glass) {
        float origin = x;
        String[][] scaled = glyphs;
        if (scale > 1) {
            scaled = new String[glyphs.length][];
            for (int i = 0; i < glyphs.length; i++) {
                scaled[i] = scaleMatrixRaster(glyphs[i], scale, glyphs[i].length * scale);
            }
        }
        float step = dot + gap;
        float glyphGap = step * scale + gap;
        drawHeroSocketField(scaled, x, y, dot, gap, glyphGap, haloColor, glass, true);

        int core = brighten(color, 0.42f);
        beginMatrixQuads();
        try {
            for (String[] glyph : scaled) {
                for (int row = 0; row < glyph.length; row++) {
                    String bits = glyph[row];
                    float top = y + row * step;
                    for (int bit = bits.indexOf('1'); bit >= 0; bit = bits.indexOf('1', bit + 1)) {
                        float left = x + bit * step;
                        matrixColor(color);
                        matrixQuad(left, top, left + dot, top + dot);
                        if (dot >= 1.5f) {
                            float brightEdge = dot - 0.5f;
                            matrixColor(core);
                            matrixQuad(left, top, left + brightEdge, top + brightEdge);
                        }
                    }
                }
                x += glyph[0].length() * step - gap + glyphGap;
            }
        } finally {
            endMatrixQuads();
        }
        drawLensSurface(glass, origin, y, dot, dot + gap);
    }

    static void drawEmptyHeroSocketField(Area glass, int haloColor) {
        drawHeroSocketField(new String[0][], glass.x + 1, glass.y + 1, 1, 1, 0, haloColor, glass, true);
    }

    private static void drawHeroSocketField(String[][] glyphs, float x, float y, float dotSize, float dotGap,
        float charGap, int haloColor, Area glass, boolean fine) {
        if (dotGap <= 0) return;
        float step = dotSize + dotGap;
        int firstCol = (int) Math.floor((glass.x - x) / step);
        int firstRow = (int) Math.floor((glass.y - y) / step);
        int lastCol = (int) Math.ceil((glass.x + glass.width - x) / step) - 1;
        int lastRow = (int) Math.ceil((glass.y + glass.height - y) / step) - 1;
        int columns = lastCol - firstCol + 1;
        int rows = lastRow - firstRow + 1;
        if (columns <= 0 || rows <= 0) return;
        int base = fine ? FINE_MATRIX_SOCKET_COLOR : MATRIX_SOCKET_COLOR;
        float glow = UiClock.glowIntensity();
        float[] reflection = glow > 0.01f && glyphs.length > 0 ? new float[columns * rows] : null;
        if (reflection != null) {
            int column = -firstCol;
            int spacing = Math.round((charGap - dotGap) / step);
            for (String[] glyph : glyphs) {
                for (int row = 0; row < glyph.length; row++) {
                    String bits = glyph[row];
                    for (int bit = bits.indexOf('1'); bit >= 0; bit = bits.indexOf('1', bit + 1)) {
                        reflectHeroDot(reflection, columns, rows, column + bit, row - firstRow);
                    }
                }
                column += glyph[0].length() + spacing;
            }
            drawHeroGlassBloom(
                reflection,
                columns,
                rows,
                x + firstCol * step + dotSize * .5f,
                y + firstRow * step + dotSize * .5f,
                step,
                glass,
                haloColor,
                glow);
        }

        beginMatrixQuads();
        try {
            int previousColor = 0;
            for (int row = 0; row < rows; row++) {
                float py = y + (row + firstRow) * step;
                float top = Math.max(glass.y, py);
                float bottom = Math.min(glass.y + glass.height, py + dotSize);
                if (bottom <= top) continue;
                for (int column = 0; column < columns; column++) {
                    float px = x + (column + firstCol) * step;
                    float left = Math.max(glass.x, px);
                    float right = Math.min(glass.x + glass.width, px + dotSize);
                    if (right <= left) continue;
                    int color = reflection == null ? base
                        : V8MotionClock
                            .mixArgb(base, haloColor, Math.min(.82f, reflection[row * columns + column] * glow * .77f));
                    if (color != previousColor) {
                        matrixColor(color);
                        previousColor = color;
                    }
                    matrixQuad(left, top, right, bottom);
                }
            }
        } finally {
            endMatrixQuads();
        }
    }

    private static void drawLensSurface(Area glass, float originX, float originY, float lens, float pitch) {
        if (V8HardwareShaders
            .drawMatrixLens(glass.x, glass.y, glass.width, glass.height, originX, originY, lens, pitch)) return;
        // Fixed-function diffuser. Clip the same upper-left glint and lower rim to the glass.
        float x0 = originX + (float) Math.floor((glass.x - originX) / pitch) * pitch;
        float y0 = originY + (float) Math.floor((glass.y - originY) / pitch) * pitch;
        float right = glass.x + glass.width, bottom = glass.y + glass.height;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glBegin(GL11.GL_QUADS);
            for (float y = y0; y < bottom; y += pitch) {
                for (float x = x0; x < right; x += pitch) {
                    GL11.glColor4ub((byte) 9, (byte) 12, (byte) 16, (byte) 90);
                    lensQuad(glass, x, y + lens * .77f, x + lens, y + lens);
                    lensQuad(glass, x + lens * .77f, y, x + lens, y + lens * .77f);
                    GL11.glColor4ub((byte) 206, (byte) 215, (byte) 209, (byte) 39);
                    lensQuad(glass, x + lens * .17f, y, x + lens * .54f, y + lens * .30f);
                }
            }
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void lensQuad(Area glass, float x, float y, float r, float b) {
        x = Math.max(x, glass.x);
        y = Math.max(y, glass.y);
        r = Math.min(r, glass.x + glass.width);
        b = Math.min(b, glass.y + glass.height);
        if (x < r && y < b) matrixQuad(x, y, r, b);
    }

    private static void beginMatrixQuads() {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glBegin(GL11.GL_QUADS);
    }

    private static void endMatrixQuads() {
        GL11.glEnd();
        GL11.glPopAttrib();
    }

    private static void matrixColor(int color) {
        GL11.glColor4ub((byte) (color >>> 16), (byte) (color >>> 8), (byte) color, (byte) 0xFF);
    }

    private static void matrixQuad(float left, float top, float right, float bottom) {
        GL11.glVertex2f(left, top);
        GL11.glVertex2f(left, bottom);
        GL11.glVertex2f(right, bottom);
        GL11.glVertex2f(right, top);
    }

    // Nearest lit lens, shared by its frosted socket and the glass between sockets.
    private static final float[] SOCKET_SPILL = { 1f, .57f, .39f, 0f, .21f, .15f, 0f, 0f, .065f, .04f };

    private static void reflectHeroDot(float[] reflection, int columns, int rows, int column, int row) {
        for (int dy = -3; dy <= 3; dy++) {
            int y = row + dy;
            if (y < 0 || y >= rows) continue;
            for (int dx = -3; dx <= 3; dx++) {
                int x = column + dx;
                int distance = dx * dx + dy * dy;
                if (x < 0 || x >= columns || distance >= SOCKET_SPILL.length) continue;
                float strength = SOCKET_SPILL[distance];
                int index = y * columns + x;
                reflection[index] = Math.max(reflection[index], strength);
            }
        }
    }

    private static void drawHeroGlassBloom(float[] field, int columns, int rows, float x, float y, float step,
        Area glass, int hue, float glow) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            GL11.glBegin(GL11.GL_QUADS);
            for (int r = -1; r < rows; r++) {
                float top = Math.max(glass.y, y + r * step);
                float bottom = Math.min(glass.y + glass.height, y + (r + 1) * step);
                if (bottom <= top) continue;
                for (int c = -1; c < columns; c++) {
                    float a = socketLight(field, columns, rows, c, r);
                    float b = socketLight(field, columns, rows, c + 1, r);
                    float d = socketLight(field, columns, rows, c, r + 1);
                    float e = socketLight(field, columns, rows, c + 1, r + 1);
                    if (a + b + d + e == 0) continue;
                    float left = Math.max(glass.x, x + c * step);
                    float right = Math.min(glass.x + glass.width, x + (c + 1) * step);
                    if (right <= left) continue;
                    bloomVertex(left, top, hue, a, glow);
                    bloomVertex(left, bottom, hue, d, glow);
                    bloomVertex(right, bottom, hue, e, glow);
                    bloomVertex(right, top, hue, b, glow);
                }
            }
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static float socketLight(float[] field, int width, int height, int x, int y) {
        return x < 0 || y < 0 || x >= width || y >= height ? 0f : field[y * width + x];
    }

    private static void bloomVertex(float x, float y, int hue, float light, float glow) {
        int alpha = Math.min(230, Math.round(170 * light * glow));
        GL11.glColor4ub((byte) (hue >>> 16), (byte) (hue >>> 8), (byte) hue, (byte) alpha);
        GL11.glVertex2f(x, y);
    }

    private static void drawDotMatrixString(String text, int x, int y, int dotSize, int dotGap, int charGap,
        int litColor, int unlitColor, boolean drawGhostSockets, boolean hero, boolean glow) {
        if (text == null || text.isEmpty()) return;
        int step = dotSize + dotGap;
        int coreColor = brighten(litColor, 0.45f);
        int cx = x;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            String[] g = hero ? readoutGlyph(ch) : glyph(ch);
            int cols = g[0].length();
            int charW = cols * step - dotGap;
            int charH = 7 * step - dotGap;
            if (glow) {
                V8HardwareShaders.drawGlyphGlow(
                    cx - 5,
                    y - 5,
                    charW + 10,
                    charH + 10,
                    packBitmasks(g),
                    cols,
                    7,
                    5,
                    5,
                    litColor,
                    0.56f,
                    2.0f);
            }
            for (int r = 0; r < 7; r++) {
                String row = g[r];
                int py = y + r * step;
                for (int c = 0; c < cols; c++) {
                    int px = cx + c * step;
                    boolean on = c < row.length() && row.charAt(c) == '1';
                    if (on) {
                        GuiDraw.drawRect(px, py, dotSize, dotSize, litColor);
                        if (dotSize >= 2) {
                            GuiDraw.drawRect(px, py, Math.max(1, dotSize - 1), Math.max(1, dotSize - 1), coreColor);
                        }
                    } else if (drawGhostSockets) {
                        GuiDraw.drawRect(px, py, dotSize, dotSize, unlitColor);
                    }
                }
            }
            cx += charW + charGap;
        }
    }

    /**
     * Draws a tall 7x11 intersection countdown LED string with exact per-digit GPU glyph glow
     * and an optional top-to-bottom scan-wipe refresh wave.
     */
    public static void drawTallDotMatrixStringSweep(String text, int x, int y, int dotSize, int dotGap, int charGap,
        int litColor, int unlitColor, boolean drawGhostSockets, float sweepProgress) {
        if (text == null || text.isEmpty()) return;
        int step = dotSize + dotGap;
        int charH = 11 * step - dotGap;
        float frontRow = sweepProgress * 11.5f;
        int cx = x;
        for (int i = 0; i < text.length(); i++) {
            String[] g = tallGlyph7x11(text.charAt(i));
            int cols = g[0].length();
            int charW = cols * step - dotGap;
            float glowBoost = sweepProgress < 0.99f ? 0.78f : 0.62f;
            V8HardwareShaders.drawGlyphGlow(
                cx - 6,
                y - 6,
                charW + 12,
                charH + 12,
                packBitmasks(g),
                cols,
                11,
                6,
                6,
                litColor,
                glowBoost,
                2.0f);
            for (int r = 0; r < 11; r++) {
                String row = g[r];
                int py = y + r * step;
                boolean swept = sweepProgress >= 0.99f || r <= frontRow;
                boolean waveFront = sweepProgress < 0.99f && Math.abs(r - frontRow) < 1.4f;
                int rowColor = waveFront ? brighten(litColor, 0.58f) : (swept ? litColor : darken(litColor, 0.45f));
                int coreColor = brighten(rowColor, waveFront ? 0.58f : 0.44f);
                for (int c = 0; c < cols; c++) {
                    int px = cx + c * step;
                    boolean on = c < row.length() && row.charAt(c) == '1';
                    if (on) {
                        GuiDraw.drawRect(px, py, dotSize, dotSize, rowColor);
                        if (dotSize >= 2 && (swept || waveFront)) {
                            GuiDraw.drawRect(px, py, Math.max(1, dotSize - 1), Math.max(1, dotSize - 1), coreColor);
                        }
                    } else if (drawGhostSockets) {
                        GuiDraw.drawRect(px, py, dotSize, dotSize, unlitColor);
                    }
                }
            }
            cx += charW + charGap;
        }
    }

    /** Legacy 5x7 sweep helper preserved for API compatibility. */
    public static void drawDotMatrixStringSweep(String text, int x, int y, int dotSize, int dotGap, int charGap,
        int litColor, int unlitColor, boolean drawGhostSockets, float sweepProgress) {
        if (sweepProgress >= 0.99f) {
            drawDotMatrixString(
                text,
                x,
                y,
                dotSize,
                dotGap,
                charGap,
                litColor,
                unlitColor,
                drawGhostSockets,
                false,
                true);
            return;
        }
        if (text == null || text.isEmpty()) return;
        int step = dotSize + dotGap;
        float frontRow = sweepProgress * 7.5f;
        int cx = x;
        for (int i = 0; i < text.length(); i++) {
            String[] g = glyph(text.charAt(i));
            int cols = g[0].length();
            int charW = cols * step - dotGap;
            int charH = 7 * step - dotGap;
            V8HardwareShaders.drawGlyphGlow(
                cx - 5,
                y - 5,
                charW + 10,
                charH + 10,
                packBitmasks(g),
                cols,
                7,
                5,
                5,
                litColor,
                0.65f,
                2.0f);
            for (int r = 0; r < 7; r++) {
                String row = g[r];
                int py = y + r * step;
                boolean swept = r <= frontRow;
                boolean waveFront = Math.abs(r - frontRow) < 1.15f;
                int rowColor = waveFront ? brighten(litColor, 0.55f) : (swept ? litColor : darken(litColor, 0.48f));
                int coreColor = brighten(rowColor, waveFront ? 0.55f : 0.42f);
                for (int c = 0; c < cols; c++) {
                    int px = cx + c * step;
                    boolean on = c < row.length() && row.charAt(c) == '1';
                    if (on) {
                        GuiDraw.drawRect(px, py, dotSize, dotSize, rowColor);
                        if (dotSize >= 2 && (swept || waveFront)) {
                            GuiDraw.drawRect(px, py, Math.max(1, dotSize - 1), Math.max(1, dotSize - 1), coreColor);
                        }
                    } else if (drawGhostSockets) {
                        GuiDraw.drawRect(px, py, dotSize, dotSize, unlitColor);
                    }
                }
            }
            cx += charW + charGap;
        }
    }

    /** Draws a lit bent-wire cathode within the given cell. */
    public static void drawNixieGlyph(char ch, int x, int y, int w, int h, int filamentColor) {
        drawNixieWireCathode(ch, ch, 1.0f, x, y, w, h, filamentColor, 1.0f, 0.0f);
    }

    /** Draws a lit bent-wire cathode with adjustable discharge. */
    public static void drawNixieGlyphAlpha(char ch, int x, int y, int w, int h, int filamentColor, float intensity,
        float flare) {
        drawNixieWireCathode(ch, ch, 1.0f, x, y, w, h, filamentColor, intensity, flare);
    }

    /** Fades the previous discharge and ignites the current cathode as mix advances from 0 to 1. */
    public static void drawNixieWireCathode(char curCh, char prevCh, float mix, int x, int y, int w, int h,
        int neonColor, float intensity, float flare) {
        TubeCathodes.drawGlyph(curCh, prevCh, mix, x, y, w, h, neonColor, intensity, flare);
    }

    /** Draws a single unlit wire cathode. */
    public static void drawNixieGhostCathode(char ghostChar, int x, int y, int w, int h, int ghostArgb) {
        TubeCathodes.drawUnlitGlyph(ghostChar, x, y, w, h, ghostArgb);
    }

    /** Draws a crisp tall 7x11 industrial numeral inside a mechanical split-flap tile. */
    public static void drawSplitFlapGlyph(char ch, int x, int y, int w, int h, int topColor, int bottomColor) {
        drawSplitFlapHalfGlyph(ch, x, y, w, h, true, 1.0f, topColor);
        drawSplitFlapHalfGlyph(ch, x, y, w, h, false, 1.0f, bottomColor);
    }

    /**
     * Draws either the upper or lower half of a tall 7x11 split-flap character, vertically
     * foreshortened toward the center hinge by {@code foldScale} in {@code (0, 1]}.
     */
    public static void drawSplitFlapHalfGlyph(char ch, int x, int y, int w, int h, boolean upperHalf, float foldScale,
        int color) {
        if (foldScale <= 0.04f) return;
        String[] g = tallGlyph7x11(ch);
        int cols = g[0].length();
        int rows = g.length; // 11
        int step = Math.max(1, Math.min((w - 4) / Math.max(3, cols), (h - 4) / rows));
        int drawW = cols * step;
        int drawH = rows * step;
        int ox = x + (w - drawW) / 2;
        int oy = y + (h - drawH) / 2;
        int midY = y + h / 2;

        for (int r = 0; r < rows; r++) {
            String row = g[r];
            int py0 = oy + r * step;
            int py1 = py0 + step;
            int clipTop = upperHalf ? py0 : Math.max(py0, midY);
            int clipBot = upperHalf ? Math.min(py1, midY) : py1;
            if (clipBot <= clipTop) continue;

            int dy0, dy1;
            if (upperHalf) {
                dy0 = midY - Math.round((midY - clipTop) * foldScale);
                dy1 = midY - Math.round((midY - clipBot) * foldScale);
            } else {
                dy0 = midY + Math.round((clipTop - midY) * foldScale);
                dy1 = midY + Math.round((clipBot - midY) * foldScale);
            }
            int dh = Math.max(1, dy1 - dy0);
            for (int c = 0; c < cols; c++) {
                if (c < row.length() && row.charAt(c) == '1') {
                    GuiDraw.drawRect(ox + c * step, dy0, step, dh, color);
                }
            }
        }
    }

    /**
     * Draws a crisp 14-segment Vacuum Fluorescent Display (VFD) character with exact segment-driven
     * GPU pixel-dithered phosphor glow ({@link V8HardwareShaders#drawVfdSegmentGlow}) and clean
     * recessed ghost phosphor segments.
     */
    public static void drawVfd14SegChar(char ch, int x, int y, int w, int h, int litColor, int ghostColor,
        float intensity) {
        if (w < 6 || h < 10) return;
        int mask = vfd14Mask(Character.toUpperCase(ch));
        int t = Math.max(1, Math.min(w, h) >= 18 ? 2 : 1);
        int x0 = x + 1;
        int x1 = x + w - 1;
        int y0 = y + 1;
        int y1 = y + h - 1;
        int xm = (x0 + x1) / 2;
        int ym = (y0 + y1) / 2;
        int hw = Math.max(2, x1 - x0 - t * 2);
        int hh = Math.max(2, ym - y0 - t);

        // Pass 1: Very faint unlit 14-segment phosphor coating (clean, never muddy)
        if ((ghostColor >>> 24) != 0) {
            drawVfdSegments(0x3FFF, x0, x1, y0, y1, xm, ym, hw, hh, t, ghostColor, false);
        }
        // Pass 2: Segment-accurate GPU pixel-dithered phosphor glow hugging ONLY active segments!
        if (intensity > 0.03f && mask != 0) {
            V8HardwareShaders.drawVfdSegmentGlow(x - 4, y - 4, w + 8, h + 8, 4, 4, mask, litColor, 0.68f * intensity);
            int alpha = Math.min(255, Math.round(255f * Math.min(1f, intensity)));
            int body = withAlpha(brighten(litColor, intensity > 1.0f ? 0.35f : 0.0f), alpha);
            drawVfdSegments(mask, x0, x1, y0, y1, xm, ym, hw, hh, t, body, true);
        }
    }

    private static void drawVfdSegments(int mask, int x0, int x1, int y0, int y1, int xm, int ym, int hw, int hh, int t,
        int col, boolean hotCore) {
        int core = hotCore ? brighten(col, 0.55f) : 0;
        if ((mask & (1 << 0)) != 0) vfdSegRect(x0 + t, y0, hw, t, col, core);
        if ((mask & (1 << 1)) != 0) vfdSegRect(x1 - t, y0 + t, t, hh, col, core);
        if ((mask & (1 << 2)) != 0) vfdSegRect(x1 - t, ym + 1, t, hh, col, core);
        if ((mask & (1 << 3)) != 0) vfdSegRect(x0 + t, y1 - t, hw, t, col, core);
        if ((mask & (1 << 4)) != 0) vfdSegRect(x0, ym + 1, t, hh, col, core);
        if ((mask & (1 << 5)) != 0) vfdSegRect(x0, y0 + t, t, hh, col, core);
        if ((mask & (1 << 6)) != 0) vfdSegRect(x0 + t, ym, Math.max(1, xm - x0 - t), t, col, core);
        if ((mask & (1 << 7)) != 0) vfdSegRect(xm, ym, Math.max(1, x1 - xm - t), t, col, core);
        if ((mask & (1 << 8)) != 0) vfdSegRect(xm - t / 2, y0 + t, t, hh, col, core);
        if ((mask & (1 << 9)) != 0) vfdSegRect(xm - t / 2, ym + 1, t, hh, col, core);
        if ((mask & (1 << 10)) != 0) V7ModuleSkinAssets.drawPixelLine(x0 + t + 1, y0 + t + 1, xm - 1, ym - 1, col, t);
        if ((mask & (1 << 11)) != 0) V7ModuleSkinAssets.drawPixelLine(x1 - t - 1, y0 + t + 1, xm + 1, ym - 1, col, t);
        if ((mask & (1 << 12)) != 0) V7ModuleSkinAssets.drawPixelLine(xm - 1, ym + 1, x0 + t + 1, y1 - t - 1, col, t);
        if ((mask & (1 << 13)) != 0) V7ModuleSkinAssets.drawPixelLine(xm + 1, ym + 1, x1 - t - 1, y1 - t - 1, col, t);
    }

    private static void vfdSegRect(int x, int y, int w, int h, int col, int core) {
        if (w <= 0 || h <= 0) return;
        GuiDraw.drawRect(x, y, w, h, col);
        if (core != 0 && (w >= 2 || h >= 2)) {
            GuiDraw.drawRect(x, y, Math.max(1, w - (w > h ? 0 : 1)), Math.max(1, h - (h > w ? 0 : 1)), core);
        }
    }

    public static int vfd14Mask(char c) {
        switch (c) {
            case '0':
                return 0x003F | (1 << 11) | (1 << 12);
            case '1':
                return (1 << 1) | (1 << 2);
            case '2':
                return (1 << 0) | (1 << 1) | (1 << 6) | (1 << 7) | (1 << 4) | (1 << 3);
            case '3':
                return (1 << 0) | (1 << 1) | (1 << 2) | (1 << 3) | (1 << 7);
            case '4':
                return (1 << 5) | (1 << 6) | (1 << 7) | (1 << 1) | (1 << 2);
            case '5':
                return (1 << 0) | (1 << 5) | (1 << 6) | (1 << 13) | (1 << 3);
            case '6':
                return (1 << 0) | (1 << 5) | (1 << 4) | (1 << 3) | (1 << 2) | (1 << 6) | (1 << 7);
            case '7':
                return (1 << 0) | (1 << 11) | (1 << 9);
            case '8':
                return 0x00FF;
            case '9':
                return (1 << 0) | (1 << 1) | (1 << 2) | (1 << 3) | (1 << 5) | (1 << 6) | (1 << 7);
            case 'A':
                return (1 << 0) | (1 << 1) | (1 << 2) | (1 << 4) | (1 << 5) | (1 << 6) | (1 << 7);
            case 'B':
                return (1 << 0) | (1 << 1) | (1 << 2) | (1 << 3) | (1 << 7) | (1 << 8) | (1 << 9);
            case 'C':
                return (1 << 0) | (1 << 5) | (1 << 4) | (1 << 3);
            case 'D':
                return (1 << 0) | (1 << 1) | (1 << 2) | (1 << 3) | (1 << 8) | (1 << 9);
            case 'E':
                return (1 << 0) | (1 << 5) | (1 << 4) | (1 << 3) | (1 << 6);
            case 'F':
                return (1 << 0) | (1 << 5) | (1 << 4) | (1 << 6);
            case 'G':
                return (1 << 0) | (1 << 5) | (1 << 4) | (1 << 3) | (1 << 2) | (1 << 7);
            case 'H':
                return (1 << 1) | (1 << 2) | (1 << 4) | (1 << 5) | (1 << 6) | (1 << 7);
            case 'I':
                return (1 << 0) | (1 << 3) | (1 << 8) | (1 << 9);
            case 'J':
                return (1 << 1) | (1 << 2) | (1 << 3) | (1 << 4);
            case 'K':
                return (1 << 5) | (1 << 4) | (1 << 6) | (1 << 11) | (1 << 13);
            case 'L':
                return (1 << 5) | (1 << 4) | (1 << 3);
            case 'M':
                return (1 << 5) | (1 << 4) | (1 << 1) | (1 << 2) | (1 << 10) | (1 << 11);
            case 'N':
                return (1 << 5) | (1 << 4) | (1 << 1) | (1 << 2) | (1 << 10) | (1 << 13);
            case 'O':
                return 0x003F;
            case 'P':
                return (1 << 0) | (1 << 1) | (1 << 4) | (1 << 5) | (1 << 6) | (1 << 7);
            case 'Q':
                return 0x003F | (1 << 13);
            case 'R':
                return (1 << 0) | (1 << 1) | (1 << 4) | (1 << 5) | (1 << 6) | (1 << 7) | (1 << 13);
            case 'S':
                return (1 << 0) | (1 << 5) | (1 << 6) | (1 << 7) | (1 << 2) | (1 << 3);
            case 'T':
                return (1 << 0) | (1 << 8) | (1 << 9);
            case 'U':
                return (1 << 5) | (1 << 4) | (1 << 3) | (1 << 2) | (1 << 1);
            case 'V':
                return (1 << 5) | (1 << 4) | (1 << 11) | (1 << 12);
            case 'W':
                return (1 << 5) | (1 << 4) | (1 << 1) | (1 << 2) | (1 << 12) | (1 << 13);
            case 'X':
                return (1 << 10) | (1 << 11) | (1 << 12) | (1 << 13);
            case 'Y':
                return (1 << 10) | (1 << 11) | (1 << 9);
            case 'Z':
                return (1 << 0) | (1 << 3) | (1 << 11) | (1 << 12);
            case '-':
                return (1 << 6) | (1 << 7);
            case '+':
                return (1 << 6) | (1 << 7) | (1 << 8) | (1 << 9);
            case '/':
                return (1 << 11) | (1 << 12);
            case '%':
                return (1 << 11) | (1 << 12) | (1 << 5) | (1 << 2);
            default:
                return 0;
        }
    }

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

    /**
     * Draws chunky pixel-beveled hero numerals WITH per-character GPU glyph-driven pixel-dithered glow!
     */
    public static void drawSolidBoldString(String text, int x, int y, int scale, int charGap, int color) {
        if (text == null || text.isEmpty()) return;
        int s = Math.max(1, scale);
        int topBevel = brighten(color, 0.38f);
        int botShade = darken(color, 0.72f);
        int cx = x;
        for (int i = 0; i < text.length(); i++) {
            String[] g = glyph(text.charAt(i));
            int cols = g[0].length();
            int cw = cols * s;
            int ch = 7 * s;
            // Per-digit glyph-hugging pixel-dithered GLSL halo (zero detached oval background fog!)
            V8HardwareShaders
                .drawGlyphGlow(cx - 4, y - 4, cw + 8, ch + 8, packBitmasks(g), cols, 7, 4, 4, color, 0.44f, 2.0f);
            // Crisp dark pixel drop-shadow
            for (int r = 0; r < 7; r++) {
                String row = g[r];
                int py = y + r * s;
                for (int c = 0; c < cols; c++) {
                    if (c < row.length() && row.charAt(c) == '1') {
                        int px = cx + c * s;
                        GuiDraw.drawRect(px + 1, py + 1, s, s, 0xCC04060A);
                    }
                }
            }
            // Chunky beveled pixel body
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
            cx += cw + charGap;
        }
    }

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
        fr.drawString(text, 1, 1, 0xCC06080C, false);
        fr.drawString(text, 0, 0, color, false);
        GL11.glPopMatrix();
    }

    /** Night instruments keep the Neko housing geometry and use the current skin's indigo and gold. */
    static V7ModuleSkinAssets.Tokens nightNeko(UiSkin.Context skin) {
        UiSkin current = skin == null ? null : skin.skin();
        if (current == null || current.style() != UiSkin.SkinStyle.NEKO) return null;
        V7ModuleSkinAssets.Tokens colors = V7ModuleSkinAssets.forSkin(current);
        return colors.light ? null : colors;
    }

    /**
     * Draws a Minecraft-pixel hardware casing around a recessed instrument chamber
     * with stepped corners, 2px metallic/wood bevels, textured pixel dither rim, and corner bolts.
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
            bevelHi = 0xFF758396;
            bevelLo = 0xFF151A22;
            screwHi = 0xFFA8B7CA;
            screwLo = 0xFF12161D;
        } else if ("scifi".equals(id)) {
            casingFill = 0xFF162B3E;
            bevelHi = 0xFF84D6FA;
            bevelLo = 0xFF0A1622;
            screwHi = 0xFFB8EEFF;
            screwLo = 0xFF0C1E2E;
        } else if (nightNeko(skin) != null) {
            casingFill = tk.surfaceBg;
            bevelHi = tk.bevelLight;
            bevelLo = tk.bevelDark;
            screwHi = tk.accentBright;
            screwLo = tk.outline;
        } else if ("neko".equals(id)) {
            casingFill = 0xFF6B411A;
            bevelHi = 0xFFF0B44E;
            bevelLo = 0xFF3A2009;
            screwHi = 0xFFFFE9A2;
            screwLo = 0xFF3E220A;
        } else if ("kraft".equals(id)) {
            casingFill = 0xFF684523;
            bevelHi = 0xFFE0AD62;
            bevelLo = 0xFF3A2310;
            screwHi = 0xFFF5D89E;
            screwLo = 0xFF3E2612;
        } else {
            casingFill = 0xFF1A3A2C;
            bevelHi = 0xFF90D8B4;
            bevelLo = 0xFF0D2017;
            screwHi = 0xFFF6DA88;
            screwLo = 0xFF0E2118;
        }

        drawPixelBevelBox(x, y, w, h, outerRim, bevelHi, bevelLo, casingFill, true);

        int pad = 4;
        int sx = x + pad;
        int sy = y + pad;
        int sw = Math.max(4, w - pad * 2);
        int sh = Math.max(4, h - pad * 2);
        GuiDraw.drawRect(sx, sy, sw, sh, screenBg);
        // Subtle pixel-dithered dark chamber floor & ceiling tooth (breaks smooth black flat void!)
        if (sw >= 16 && sh >= 16) {
            drawDitherStrip(sx + 1, sy + 1, sw - 2, 2, 0x22000000, 0x00000000, 1);
            drawDitherStrip(sx + 1, sy + sh - 3, sw - 2, 2, 0x16FFFFFF, 0x00000000, 2);
        }
        GuiDraw.drawRect(sx - 1, sy - 1, sw + 2, 1, 0xFF05070A);
        GuiDraw.drawRect(sx - 1, sy - 1, 1, sh + 2, 0xFF05070A);
        GuiDraw.drawRect(sx - 1, sy + sh, sw + 2, 1, withAlpha(bevelHi, 0x58));
        GuiDraw.drawRect(sx + sw, sy - 1, 1, sh + 2, withAlpha(bevelHi, 0x48));
        GuiDraw.drawBorderInsideXYWH(sx, sy, sw, sh, 0xFF030508);

        if (sunHood && sh >= 12) {
            GuiDraw.drawRect(sx + 1, sy + 1, sw - 2, 2, 0xCC000000);
            drawDitherStrip(sx + 1, sy + 3, sw - 2, 2, 0x66000000, 0x00000000, 1);
        }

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

        if (w >= 32) {
            int barW = Math.min(24, Math.max(10, bezelDetailWidth(w, h) / 5));
            int bx = x + (w - barW) / 2;
            GuiDraw.drawRect(bx - 1, y + 1, barW + 2, 2, 0xFF07090D);
            GuiDraw.drawRect(bx, y + 1, barW, 1, accent);
            GuiDraw.drawRect(bx + 1, y + 2, Math.max(2, barW - 2), 1, withAlpha(accent, 0x77));
        }
    }

    // Widen a low readout's glass between its fittings without enlarging the fittings.
    static int bezelDetailWidth(int w, int h) {
        return h >= 20 && h <= 26 ? Math.min(w, 3 * h) : w;
    }

    public static void drawPixelScrew(int x, int y, int hi, int mid, int lo) {
        GuiDraw.drawRect(x, y, 3, 3, mid);
        GuiDraw.drawRect(x, y, 2, 1, hi);
        GuiDraw.drawRect(x, y + 1, 1, 1, hi);
        GuiDraw.drawRect(x + 1, y + 2, 2, 1, lo);
        GuiDraw.drawRect(x + 2, y + 1, 1, 1, lo);
        GuiDraw.drawRect(x + 1, y + 1, 1, 1, lo);
    }

    public static void drawPixelBevelBox(int x, int y, int w, int h, int outline, int hi, int lo, int fill,
        boolean cutCorners) {
        if (w < 6 || h < 6) return;
        if (cutCorners) {
            GuiDraw.drawRect(x + 1, y, w - 2, h, fill);
            GuiDraw.drawRect(x, y + 1, w, h - 2, fill);
            GuiDraw.drawRect(x + 1, y, w - 2, 1, outline);
            GuiDraw.drawRect(x + 1, y + h - 1, w - 2, 1, outline);
            GuiDraw.drawRect(x, y + 1, 1, h - 2, outline);
            GuiDraw.drawRect(x + w - 1, y + 1, 1, h - 2, outline);
            GuiDraw.drawRect(x + 1, y + 1, 1, 1, outline);
            GuiDraw.drawRect(x + w - 2, y + 1, 1, 1, outline);
            GuiDraw.drawRect(x + 1, y + h - 2, 1, 1, outline);
            GuiDraw.drawRect(x + w - 2, y + h - 2, 1, 1, outline);
            GuiDraw.drawRect(x + 2, y + 1, Math.max(1, w - 4), 1, hi);
            GuiDraw.drawRect(x + 1, y + 2, 1, Math.max(1, h - 4), hi);
            GuiDraw.drawRect(x + 2, y + h - 2, Math.max(1, w - 4), 1, lo);
            GuiDraw.drawRect(x + w - 2, y + 2, 1, Math.max(1, h - 4), lo);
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

    public static void drawPixelKeycap(int x, int y, int w, int h, int baseFill, int hiRim, int loSkirt, int outline,
        boolean recessed, boolean frostedDither) {
        if (w < 8 || h < 8) return;
        int topCol = recessed ? loSkirt : hiRim;
        int botCol = recessed ? withAlpha(hiRim, 0x55) : loSkirt;
        drawPixelBevelBox(x, y, w, h, outline, topCol, botCol, baseFill, true);

        if (!recessed && h >= 11) {
            GuiDraw.drawRect(x + 2, y + h - 3, Math.max(1, w - 4), 1, loSkirt);
            GuiDraw.drawRect(x + 2, y + 2, 2, 1, brighten(hiRim, 0.45f));
            GuiDraw.drawRect(x + 2, y + 3, 1, 1, brighten(hiRim, 0.25f));
        }

        if (frostedDither && w >= 14 && h >= 12) {
            drawDitherStrip(x + 3, y + 2, Math.max(2, w - 6), 2, recessed ? 0x1E000000 : 0x26FFFFFF, 0x00000000, 2);
            drawDitherStrip(x + 3, y + h - 5, Math.max(2, w - 6), 2, 0x2A000000, 0x00000000, 2);
        }
    }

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
