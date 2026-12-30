// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Bent single-wire cathodes and auxiliary symbol electrodes in one instrument cell.
 * Each coordinate pair is a bend on a ten-by-ten jig. A slash separates wires.
 */
final class InstrumentStrokes {

    private static final Map<Character, float[][]> WIRES = new HashMap<>();
    private static final float[][] EMPTY = new float[0][];

    static {
        wire('A', "09 40 50 99 / 25 75");
        wire('B', "09 00 60 81 82 64 04 / 64 85 87 69 09");
        wire('C', "91 70 30 11 02 07 18 39 79 98");
        wire('D', "09 00 50 81 93 96 88 59 09");
        wire('E', "90 00 09 99 / 04 74");
        wire('F', "90 00 09 / 04 74");
        wire('G', "91 70 30 11 02 07 18 39 79 98 95 55");
        wire('H', "00 09 / 90 99 / 04 94");
        wire('I', "10 80 / 50 59 / 19 89");
        wire('J', "40 90 97 88 69 39 18 07");
        wire('K', "00 09 / 90 05 / 34 99");
        wire('L', "00 09 99");
        wire('M', "09 00 45 55 90 99");
        wire('N', "09 00 99 90");
        wire('O', "30 60 81 92 97 88 69 39 18 07 02 11 30");
        wire('P', "09 00 60 81 92 83 64 04");
        wire('Q', "30 60 81 92 97 88 69 39 18 07 02 11 30 / 56 99");
        wire('R', "09 00 60 81 92 83 64 04 / 44 99");
        wire('S', "91 70 30 11 02 13 34 66 87 88 69 39 18");
        wire('T', "00 90 / 50 59");
        wire('U', "00 07 18 39 69 88 97 90");
        wire('V', "00 49 59 90");
        wire('W', "00 29 54 79 90");
        wire('X', "00 99 / 90 09");
        wire('Y', "00 45 55 90 / 55 59");
        wire('Z', "00 90 09 99");
        wire('a', "14 33 63 84 89 / 85 45 16 07 18 39 68 86");
        wire('b', "10 19 / 15 34 53 74 85 87 78 59 38 17");
        wire('c', "94 73 43 24 15 17 28 49 79 98");
        wire('d', "90 99 / 94 73 43 24 15 17 28 49 78 97");
        wire('e', "16 96 85 74 53 34 25 16 17 38 59 79 98");
        wire('f', "80 60 41 32 39 / 04 74");
        wire('g', "84 63 43 24 15 26 47 67 85 / 83 88 69 39 18");
        wire('h', "10 19 / 15 34 53 74 85 89");
        wire('i', "41 51 / 43 49 / 29 69");
        wire('j', "71 81 / 73 78 59 39 18");
        wire('k', "10 19 / 83 16 / 45 89");
        wire('l', "30 40 48 59 69");
        wire('m', "03 09 / 04 23 34 45 49 / 45 64 73 84 95 99");
        wire('n', "13 19 / 15 34 53 74 85 89");
        wire('o', "43 63 84 95 97 88 69 49 28 17 15 24 43");
        wire('p', "12 19 / 13 32 52 73 84 85 76 57 36 15");
        wire('q', "82 89 / 83 62 42 23 14 15 26 47 66 85");
        wire('r', "13 19 / 15 34 53 73 84");
        wire('s', "84 63 43 24 25 46 67 88 69 39 18");
        wire('t', "41 47 58 69 88 / 14 84");
        wire('u', "13 17 28 49 78 87 / 83 89");
        wire('v', "03 49 59 93");
        wire('w', "03 29 55 79 93");
        wire('x', "13 89 / 83 19");
        wire('y', "12 16 27 47 76 85 / 82 87 78 59 39");
        wire('z', "13 83 19 89");
        wire('>', "21 84 28");
        wire('<', "71 14 78");
        wire('≥', "11 83 16 / 19 89");
        wire('≤', "81 13 86 / 19 89");
        wire('≠', "14 84 / 17 87 / 80 19");
        wire('≈', "04 23 43 64 84 93 / 07 26 46 67 87 96");
        wire('∞', "45 34 23 13 04 06 17 27 36 54 63 73 84 86 77 67 56 45");
        wire('√', "06 16 29 60 90");
        wire('π', "13 83 / 33 38 29 / 73 78 89 99");
        wire('∑', "90 10 55 19 99");
        wire('∫', "90 70 51 48 39 19");
        wire('μ', "12 19 / 13 17 38 58 87 / 83 89");
        wire('Ω', "09 39 37 15 03 12 31 61 82 93 85 67 69 99");
        wire('Δ', "50 99 09 50");
        wire('∏', "00 90 / 10 19 / 80 89");
        wire('∂', "20 50 72 84 87 78 59 39 18 17 25 44 64 85");
        wire('→', "05 95 / 62 95 68");
        wire('↔', "05 95 / 32 05 38 / 62 95 68");
        wire('∝', "96 86 75 54 43 23 14 16 27 47 56 74 83 93");
        wire('∈', "91 51 32 13 06 17 38 89 / 15 75");
        wire('!', "50 56 / 58 59");
        wire('?', "11 30 60 81 82 73 54 45 46 / 48 49");
        wire('.', "48 49");
        wire(',', "57 48 39");
        wire(':', "42 43 / 47 48");
        wire(';', "42 43 / 57 48 39");
        wire('\'', "40 42");
        wire('"', "30 32 / 70 72");
        wire('(', "70 41 23 16 28 59");
        wire(')', "20 51 73 86 78 49");
        wire('[', "70 30 39 79");
        wire(']', "20 60 69 29");
        wire('{', "80 60 41 43 15 47 48 59 79");
        wire('}', "10 30 51 53 85 57 58 49 29");
        wire('/', "19 80");
        wire('\\', "10 89");
        wire('|', "50 59");
        wire('^', "13 50 83");
        wire('_', "09 99");
        wire('~', "06 34 54 66 76 94");
        wire('`', "20 42");
        wire('*', "50 59 / 12 88 / 82 18");
        wire('#', "30 19 / 70 59 / 03 93 / 06 96");
        wire('$', "91 70 30 11 02 13 34 65 86 87 68 38 17 / 50 59");
        wire('&', "99 23 12 21 40 51 52 34 15 06 17 38 58 77 95");
        wire('@', "87 69 39 18 07 03 12 31 61 82 93 96 77 66 73 53 34 25 26 47 66");
        wire('·', "45 55");
        wire('°', "30 50 61 62 53 33 22 21 30");
        wire('-', "15 85");
        wire('+', "15 85 / 51 59");
        wire('=', "13 83 / 17 87");
        wire('±', "13 83 / 50 56 / 19 89");
        wire('×', "12 88 / 82 18");
        wire('÷', "15 85 / 51 52 / 58 59");
        wire('%', "09 90 / 20 30 41 42 33 23 12 11 20 / 66 76 87 88 79 69 58 57 66");
        wire('‰', "09 70 / 10 20 31 32 23 13 02 01 10 / 46 57 58 49 38 37 46 / 76 87 88 79 68 67 76");
        wire('。', "47 57 68 59 49 38 47");
        wire('、', "36 58");
        wire('《', "41 14 48 / 81 54 88");
        wire('》', "11 44 18 / 51 84 58");
        for (char c : "−–—".toCharArray()) WIRES.put(c, WIRES.get('-'));
        WIRES.put('µ', WIRES.get('μ'));
        WIRES.put('Ω', WIRES.get('Ω'));
        WIRES.put('∆', WIRES.get('Δ'));
        WIRES.put('【', WIRES.get('['));
        WIRES.put('】', WIRES.get(']'));
    }

    private InstrumentStrokes() {}

    static float[][] forCharacter(char ch) {
        float[][] paths = WIRES.get(ch);
        return paths == null ? EMPTY : paths;
    }

    private static void wire(char ch, String specification) {
        String[] runs = specification.split(" / ");
        float[][] paths = new float[runs.length][];
        for (int i = 0; i < runs.length; i++) paths[i] = bend(runs[i].split(" "));
        WIRES.put(ch, paths);
    }

    private static float[] bend(String[] points) {
        int last = points.length - 1;
        boolean closed = points[0].equals(points[last]);
        List<Float> coords = new ArrayList<>();
        for (int j = 0; j <= last; j++) {
            String point = points[j];
            float x = point.charAt(0) - '0', y = point.charAt(1) - '0';
            if (!closed && (j == 0 || j == last)) {
                add(coords, x, y);
                continue;
            }
            String before = points[j == 0 ? last - 1 : j - 1];
            String after = points[j == last ? 1 : j + 1];
            float ax = x + .18f * (before.charAt(0) - point.charAt(0));
            float ay = y + .18f * (before.charAt(1) - point.charAt(1));
            float bx = x + .18f * (after.charAt(0) - point.charAt(0));
            float by = y + .18f * (after.charAt(1) - point.charAt(1));
            add(coords, ax, ay);
            if (closed && j == last) break;
            add(coords, (ax + 2f * x + bx) * .25f, (ay + 2f * y + by) * .25f);
            add(coords, bx, by);
        }
        float[] result = new float[coords.size()];
        for (int i = 0; i < result.length; i++) result[i] = coords.get(i);
        return result;
    }

    private static void add(List<Float> points, float x, float y) {
        points.add(.09f + .82f * x / 9f);
        points.add(.065f + .87f * y / 9f);
    }
}
