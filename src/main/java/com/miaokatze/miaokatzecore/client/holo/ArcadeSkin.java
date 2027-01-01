// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.holo;

import java.util.Arrays;

import com.miaokatze.miaokatzecore.holo.HoloPanel;

/**
 * Opaque cut metal, glass and keycaps at two texture pixels per layout unit. The playfield lives in its
 * own texture. A moving ball does not redraw the cabinet.
 */
final class ArcadeSkin {

    static final int WIDTH = HoloPanel.ARCADE_FRAME_WIDTH * 2;
    static final int HEIGHT = HoloPanel.ARCADE_FRAME_HEIGHT * 2;
    private static final int INK = 0x071625, DEEP = 0x030E1B, STEEL = 0x25405A, LINE = 0x517089;
    private static final int SNOW = 0xF5F5DD, BRASS = 0xFFA64B, HONEY = 0xFFDB77, LIME = 0x67F3C8;
    private static final int[] NUMBERS = { 0x7b6f, 0x2c97, 0x73e7, 0x73cf, 0x5bc9, 0x79cf, 0x79ef, 0x7249, 0x7bef,
        0x7bcf };
    private static final String[] TURN = { "      ####    ", "    ########  ", "   ###    ### ", "  ###      ###",
        "  ##       ###", "  ##          ", "# ## #        ", "######        ", " ####       ##", "  ##       ###",
        "    #     ### ", "    ########  ", "      ####    " };
    private static final String[] CAT = { "##           ##", "###         ###", "####       ####", "###############",
        "###############", "###  #####  ###", "###  ## ##  ###", "######   ######", " ############# ",
        "   #########   " };
    private int[] out;
    private int n, focus, down, score, time, page, lines;

    void clear() {
        out = null;
    }

    boolean update(int[] target, int count, int hover, int pressed, int points, int seconds) {
        return update(target, count, hover, pressed, points, seconds, 0, 0);
    }

    boolean update(int[] target, int count, int hover, int pressed, int points, int seconds, int tab, int rows) {
        if (out == target && page == tab
            && lines == rows
            && n == count
            && focus == hover
            && down == pressed
            && score == points
            && time == seconds) return false;
        n = count;
        page = tab;
        lines = rows;
        focus = hover;
        down = pressed;
        time = seconds;
        score = points;
        out = target;
        paint();
        return true;
    }

    private void paint() {
        Arrays.fill(out, 0);
        boolean playing = score >= 0;
        // Split shell with a recessed screen and a separate control deck.
        cut(0, 0, 540, 360, 14, INK);
        cut(2, 2, 536, 356, 13, 0x538293);
        cut(3, 4, 534, 351, 12, 0x172E47);
        cut(6, 6, 528, 346, 10, 0x33526B);
        cut(8, 7, 524, 342, 8, 0x10273C);
        box(17, 3, 506, 2, 0xA5D5CE);
        box(37, 6, 466, 1, 0x58929E);
        // Lacquered header and riveted corner guards.
        cut(10, 9, 520, 33, 7, INK);
        bar(17, 39, 506, 0x2F5B71, 0x0A1726);
        for (int x : new int[] { 5, 531 }) {
            box(x, 48, 4, 42, BRASS);
            box(x, 49, 2, 32, HONEY);
            box(x, 190, 4, 42, BRASS);
            box(x, 197, 2, 29, HONEY);
            for (int i = 0; i < 5; ++i) box(x, 121 + 8 * i, 4, 4, 0x41738A);
        }
        draw(CAT, 23, 15, 2, HONEY);
        box(23, 27, 4, 3, BRASS);
        box(49, 27, 4, 3, BRASS);
        for (int i = 0; i < 3; i++) {
            cut(477 + i * 14, 18, 11, 12, 3, STEEL);
            cut(479 + i * 14, 20, 7, 7, 2, i == 0 ? LIME : i == 1 ? HONEY : 0xFB7B76);
            box(481 + i * 14, 21, 3, 1, SNOW);
        }
        if (playing) {
            for (int i = 0; i < 8; i++) slant(66 + i * 10, 18, i < 5 ? 0x236478 : 0x173D56);
            int length = Math.max(6, digits(score));
            counter(Math.min(260, 316 - length * 15 / 2), score, length, HONEY);
            clock(390, time);
        } else {
            box(258, 16, 2, 18, 0x355571);
            box(259, 18, 1, 14, 0x6A95A2);
        }
        cut(10, 43, 520, 201, 5, 0x42647B);
        cut(10, 42, 520, 200, 5, DEEP);
        box(13, 45, 514, 194, 0x316879);
        box(14, 46, 512, 192, 0x091D30);
        if (!playing) {
            for (int y = 0; y < 192; y += 4) box(14, 46 + y, 512, 1, 0x0D2539);
            if (lines > 0) sheet();
            for (int x = 18; x <= 518; x += 500) {
                box(x, 51, 4, 20, 0x46C4B3);
                box(x, 213, 4, 20, 0x46C4B3);
            }
        }
        cut(9, 247, 522, 102, 8, 0x426078);
        cut(9, 249, 522, 100, 8, 0x203B54);
        cut(11, 256, 518, 93, 8, 0x172F49);
        for (int y = 259; y < 345; y += 5) box(15, y, 510, 1, 0x1A334D);
        for (int x : new int[] { 18, 516 }) {
            screw(x, 255);
            screw(x, 338);
        }
        if (playing) {
            bar(29, 258, 50, LINE, INK);
            bar(29, 331, 50, LINE, INK);
            for (int y = 267; y < 330; y += 8) box(98, y, 2, 4, 0x3E5E72);
            for (int i = 0; i < 5; i++) {
                cut(468 + i * 9, 281, 6, 36, 2, LINE);
                cut(468 + i * 9, 280, 6, 35, 2, INK);
            }
        } else {
            for (int y = 276; y < 321; y += 8) {
                cut(32, y, 27, 5, 2, INK);
                cut(474, y, 27, 5, 2, INK);
            }
            box(217, 333, 106, 2, 0x355670);
            box(247, 333, 46, 2, 0x9DC9C8);
        }
        for (int i = 0; i < n; i++) cap(i, playing);
    }

    static int rowCenter(int row, int count) {
        int step = count == 2 ? 32 : count == 3 ? 24 : count == 4 ? 21 : 18;
        return 142 + (2 * row - count + 1) * step;
    }

    static int medal(int rank) {
        return rank == 1 ? HONEY : rank == 2 ? 0xCBEBFF : 0xFFB090;
    }

    private void sheet() {
        if (page == 0) {
            // Pair the final score with its reward. Leave the center line free for the crosshair.
            for (int y : new int[] { 73, 211 }) {
                bar(72, y, 161, 0x35748B, DEEP);
                bar(307, y, 161, 0x35748B, DEEP);
                for (int j = -1; j <= 1; j++) {
                    int x = 265 + 18 * j;
                    cut(x, y - 4, 10, 10, 3, j == 0 ? HONEY : 0x498596);
                }
            }
            return;
        }
        for (int i = 0; i < lines; i++) {
            int y = rowCenter(i, lines);
            boolean podium = page == 1 && i > 0, prize = page == 2 && i < 3;
            int color = podium ? medal(i) : prize ? medal(3 - i) : 0x36738B;
            cut(31, y - 16, 478, 33, 5, i % 2 == 0 ? 0x12344C : 0x102D46);
            box(32, y - 10, 3, 22, color);
            box(505, y - 10, 3, 22, color);
            if (podium) {
                box(52, y + 3, 6, 10, 0x388CAF);
                box(60, y + 3, 6, 10, 0x388CAF);
                cut(48, y - 12, 22, 20, 6, color);
                cut(51, y - 9, 16, 14, 4, 0x795243);
                cut(53, y - 7, 12, 10, 3, color);
                box(54, y - 7, 7, 2, SNOW);
            } else if (prize) {
                for (int j = 0; j < 3; j++) cut(45 + 10 * j, y - 5, 8, 12, 2, j <= i ? color : DEEP);
            }
        }
    }

    private void cap(int i, boolean playing) {
        HoloPanel.Key key = HoloPanel.key(i, n, playing);
        int x = WIDTH / 2 + key.x * 2, y = HEIGHT / 2 + key.y * 2;
        int w = key.width * 2, h = key.height * 2, left = x - w / 2, top = y - h / 2;
        boolean pressed = down == i, hot = i == focus;
        boolean finish = playing && i == n - 1;
        boolean special = playing && (i == 4 && n == 7 || i == 1 && n == 4);
        boolean speed = playing && n == 7 && i == 5;
        int fill = finish ? 0xFFAA8C
            : special ? HONEY : speed ? LIME : playing ? 0xD7EEE9 : i == 0 ? 0x137F76 : 0x324F68;
        int wall = finish ? 0x9C4C45
            : special ? 0xB77326 : speed ? 0x208875 : playing ? 0x648A9A : i == 0 ? 0x15706A : 0x102030;
        int rise = pressed ? 1 : 6;
        cut(left - 2, top - 2, w + 4, h + 5, 8, hot ? HONEY : 0x0A1C31);
        cut(left, top + 2, w, h, 7, wall);
        cut(left, top + 2, w, h - rise, 7, hot ? playing ? 0xFFFFD4 : 0x4F8792 : fill);
        box(left + 7, top + 3, w - 14, 2, hot || playing ? 0xFFFEF1 : i == 0 ? 0x93F5D8 : 0x60889D);
        if (hot) box(left + 8, top + h - 1, w - 16, 2, HONEY);
        if (!playing && page > 0 && i == page) box(left + 10, top + h + 6, w - 20, 3, LIME);
        if (!playing) return;
        int cy = y + 2 - rise / 2;
        if (finish) {
            // Chequered finish flag. Kept well apart from the play controls.
            box(x - 12, cy - 12, 3, 26, INK);
            box(x - 15, cy + 12, 10, 2, INK);
            for (int a = 0; a < 4; ++a) {
                for (int j = 0; j < 3; ++j)
                    box(x - 9 + a * 6, cy - 12 + j * 6 + (a == 2 ? 2 : 0), 6, 6, ((a + j) & 1) == 0 ? INK : SNOW);
            }
        } else if (n == 4 && i == 1) {
            cut(x - 9, cy - 13, 18, 18, 6, INK);
            cut(x - 5, cy - 10, 6, 5, 2, SNOW);
            box(x - 2, cy + 8, 4, 7, INK);
            box(x - 9, cy + 7, 3, 5, INK);
            box(x + 6, cy + 7, 3, 5, INK);
        } else if (n == 7 && i == 4) {
            draw(TURN, x - 14, cy - 13, 2, INK);
        } else if (speed) {
            for (int dy : new int[] { -12, -3 }) {
                for (int j = 0; j < 6; j++) {
                    box(x - 12 + j * 2, cy + dy + j * 2, 5, 3, INK);
                    box(x + 7 - j * 2, cy + dy + j * 2, 5, 3, INK);
                }
            }
            box(x - 13, cy + 12, 26, 3, INK);
        } else {
            int dir = n == 4 ? (i == 0 ? 0 : 3) : i;
            boolean vertical = dir == 1 || dir == 2;
            for (int j = 0; j < 7; ++j) {
                int d = (dir < 2 ? -1 : 1) * (10 - j * 2);
                if (vertical) box(x - 2 - 2 * j, cy + d - 1, 4 + 4 * j, 3, INK);
                else box(x + d - 1, cy - 2 - 2 * j, 3, 4 + 4 * j, INK);
            }
            if (vertical) box(x - 4, cy + (dir == 1 ? 1 : -11), 8, 11, INK);
            else box(x + (dir == 0 ? 1 : -11), cy - 4, 11, 8, INK);
        }
    }

    private static int digits(int value) {
        int length = 1;
        while (value >= 10) {
            length++;
            value /= 10;
        }
        return length;
    }

    private void counter(int x, int value, int length, int color) {
        int width = length * 15 + 12;
        cut(x - width / 2, 10, width, 28, 4, DEEP);
        for (int i = length - 1; i >= 0; i--) {
            digit(x - length * 15 / 2 + i * 15 + 1, value % 10, color);
            value /= 10;
        }
    }

    private void clock(int x, int seconds) {
        int color = seconds <= 15 ? 0xFF897C : LIME;
        for (int i = 0; i < 4; i++) {
            int n = (i < 2 ? seconds / 60 : seconds % 60);
            digit(x - 32 + i * 15 + (i >= 2 ? 6 : 0), i % 2 == 0 ? n / 10 % 10 : n % 10, color);
        }
        box(x - 2, 18, 3, 4, color);
        box(x - 2, 27, 3, 4, color);
        cut(x - 64, 15, 19, 19, 6, color);
        cut(x - 61, 18, 13, 13, 4, INK);
        box(x - 56, 19, 3, 7, color);
        box(x - 56, 24, 7, 3, color);
    }

    private void digit(int x, int value, int color) {
        for (int bit = 0; bit < 15; bit++) {
            if ((NUMBERS[value] & (1 << (14 - bit))) != 0) box(x + bit % 3 * 4, 14 + bit / 3 * 4, 4, 4, color);
        }
    }

    private void screw(int x, int y) {
        cut(x - 1, y - 1, 8, 8, 2, INK);
        cut(x, y, 6, 6, 2, LINE);
        box(x + 1, y + 2, 4, 2, INK);
    }

    private void slant(int x, int y, int color) {
        for (int j = 0; j < 5; j++) box(x + 8 - j * 2, y + j * 3, 6, 3, color);
    }

    private void bar(int x, int y, int w, int light, int dark) {
        box(x, y, w, 1, light);
        box(x, y + 1, w, 1, dark);
    }

    private void draw(String[] glyph, int x, int y, int scale, int color) {
        for (String line : glyph) {
            for (int i = 0; i < line.length(); i++)
                if (line.charAt(i) == '#') box(x + i * scale, y, scale, scale, color);
            y += scale;
        }
    }

    private void cut(int x, int y, int w, int h, int r, int color) {
        for (int i = 0; i < r; i++) {
            box(x + r - i, y + i, w - 2 * (r - i), 1, color);
            box(x + r - i, y + h - i - 1, w - 2 * (r - i), 1, color);
        }
        box(x, y + r, w, h - r * 2, color);
    }

    private void box(int x, int y, int w, int h, int color) {
        for (int i = 0; i < h; i++) {
            int start = (y + i) * WIDTH + x;
            Arrays.fill(out, start, start + w, color | 0xFF000000);
        }
    }
}
