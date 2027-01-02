// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import static codegt.mui2.v7.modules.InstrumentCanvas.*;

/**
 * Three-input switch fabric on a 490 × 189 instrument inset. Each input selects a relay and an output.
 * The caller supplies transmission measurements and overlays labels and controls at the three port columns.
 */
public final class CircuitBoard {

    private static final int[] COLORS = { CYAN, GOLD, 0xffc2abff };
    private static final int WARN = 0xffff9885;
    private static final int[] LANES = { 0, 1, 2 };
    private static final int[][] PERMUTATIONS = { { 0, 1, 2 }, { 0, 2, 1 }, { 1, 0, 2 }, { 1, 2, 0 }, { 2, 0, 1 },
        { 2, 1, 0 } };
    private static final int[][] SPOTS = { {}, { 144 }, { 126, 166 }, { 117, 145, 173 } };
    // Bounded by all 3^6 bank assignments. Plans are immutable once built.
    private static final Track[][][] BANKS = new Track[2][729][];

    private CircuitBoard() {}

    private static int row(int lane) {
        return 77 + lane * 56;
    }

    private static final class Track {

        final double[] xy;
        final double[] distance;
        final double length;

        Track(double... points) {
            xy = points;
            distance = new double[xy.length / 2];
            for (int i = 1; i < distance.length; i++) {
                int j = i * 2;
                distance[i] = distance[i - 1] + Math.hypot(xy[j] - xy[j - 2], xy[j + 1] - xy[j - 1]);
            }
            length = distance[distance.length - 1];
        }

        double at(double d, int axis) {
            for (int j = 1; j < distance.length; j++) {
                if (distance[j] < d || distance[j] == distance[j - 1]) continue;
                int i = 2 * j + axis;
                return xy[i - 2]
                    + (xy[i] - xy[i - 2]) * Math.max(0, d - distance[j - 1]) / (distance[j] - distance[j - 1]);
            }
            return xy[xy.length - 2 + axis];
        }
    }

    private static Track route(int x, int y, int bend, int z, int end, double bevel) {
        if (y == z) return new Track(x, y, end, z);
        double h = Math.min(Math.abs(z - y) * .5, bevel), n = Math.signum(z - y) * h;
        return new Track(x, y, bend - h, y, bend, y + n, bend, z - n, bend + h, z, end, z);
    }

    private static int pin(int[] inputs, int[] outputs, int r, int k) {
        int count = 0, index = 0;
        for (int j : LANES) {
            if (inputs[j] != r && outputs[j] != r) continue;
            count++;
            int d = inputs[j] + outputs[j] - inputs[k] - outputs[k];
            if (d < 0 || (d == 0 && j < k)) index++;
        }
        return row(r) + 6 * (2 * index - count + 1);
    }

    private static int key(int[] p) {
        return p[0] * 9 + p[1] * 3 + p[2];
    }

    private static Track[] bank(int[] inputs, int[] outputs, boolean mirror) {
        int index = key(inputs) * 27 + key(outputs);
        Track[][] cache = BANKS[mirror ? 1 : 0];
        if (cache[index] != null) return cache[index];
        int[] start = new int[3], end = new int[3];
        int moving = 0;
        for (int k : LANES) {
            start[k] = pin(inputs, outputs, inputs[k], k);
            end[k] = pin(inputs, outputs, outputs[k], k);
            if (start[k] != end[k]) moving++;
        }
        int best = Integer.MAX_VALUE;
        Track[] plan = new Track[3];
        // Choose the fewest crossings. Penalise a crossing too close to a chamfer.
        for (int[] order : PERMUTATIONS) {
            int[] rows = start.clone(), x = new int[3], bevel = new int[3];
            int cost = 0, slot = 0;
            for (int k : order) {
                int a = start[k], b = end[k];
                if (a == b) continue;
                x[k] = SPOTS[moving][slot++];
                bevel[k] = moving == 3 ? 11 : 16;
                for (int j : LANES) {
                    if (j == k || rows[j] < Math.min(a, b) || rows[j] > Math.max(a, b)) continue;
                    int edge = Math.min(Math.abs(a - rows[j]), Math.abs(b - rows[j]));
                    bevel[k] = Math.min(bevel[k], edge - 6);
                    cost += 100 + Math.max(0, 25 - edge);
                }
                rows[k] = b;
            }
            if (cost >= best) continue;
            best = cost;
            for (int k : LANES) {
                plan[k] = mirror ? route(278, end[k], 500 - x[k], start[k], 434, bevel[k])
                    : route(66, start[k], x[k], end[k], 222, bevel[k]);
            }
        }
        cache[index] = plan;
        return plan;
    }

    private static Track[] left(int[] via) {
        return bank(LANES, via, false);
    }

    private static Track[] right(int[] via, int[] dest) {
        return bank(dest, via, true);
    }

    public static final class Probe {

        public final int k, side;
        public final double x, y, d;

        private Probe(int k, int side, double x, double y, double d) {
            this.k = k;
            this.side = side;
            this.x = x;
            this.y = y;
            this.d = d;
        }
    }

    private static int order(int i, int focus) {
        return i == 2 ? focus : i >= focus ? i + 1 : i;
    }

    public static Probe nearest(int x, int y, int[] via, int[] target, int focus, double mouseX, double mouseY) {
        Probe best = null;
        for (int i = 2; i >= 0; i--) {
            int k = order(i, focus);
            for (int side = 0; side < 2; side++) {
                Track t = side == 0 ? left(via)[k] : right(via, target)[k];
                for (int j = 2; j < t.xy.length; j += 2) {
                    double a = t.xy[j - 2] + x - 5, b = t.xy[j - 1] + y - 31;
                    double dx = t.xy[j] - t.xy[j - 2], dy = t.xy[j + 1] - t.xy[j - 1];
                    double len2 = dx * dx + dy * dy;
                    if (len2 == 0) continue;
                    double f = Math.min(1, Math.max(0, ((mouseX - a) * dx + (mouseY - b) * dy) / len2));
                    a += f * dx;
                    b += f * dy;
                    double d = Math.hypot(a - mouseX, b - mouseY);
                    if (best == null || d < best.d) best = new Probe(k, side, a, b, d);
                    if (d < 4.25) return best;
                }
            }
        }
        return best;
    }

    private static void dashed(InstrumentCanvas g, Track t, int color, boolean failed) {
        for (int i = 0; i < t.length; i += 10) {
            g.line(
                Math.round(t.at(i, 0)),
                Math.round(t.at(i, 1)),
                Math.round(t.at(i + 5, 0)),
                Math.round(t.at(i + 5, 1)),
                color,
                1);
        }
        if (failed) {
            double x = Math.round(t.at(t.length * .44, 0)), y = Math.round(t.at(t.length * .44, 1));
            g.line(x - 3, y - 3, x + 3, y + 3, color, 2);
            g.line(x - 3, y + 3, x + 3, y - 3, color, 2);
        }
    }

    public static void preview(int x, int y, int[] via, int[] target, int focus, int color) {
        try (InstrumentCanvas g = new InstrumentCanvas(x - 5, y - 31)) {
            dashed(g, left(via)[focus], color, false);
            dashed(g, right(via, target)[focus], color, false);
        }
    }

    public static void drag(int x, int y, int lane, int relay, int mouseX, int mouseY) {
        int a = Math.max(9, Math.min(490, mouseX - x + 5)), b = Math.max(51, Math.min(215, mouseY - y + 31));
        int start = relay < 0 ? 66 : 278, v = row(relay < 0 ? lane : relay);
        if (a <= start + 5) return;
        try (InstrumentCanvas g = new InstrumentCanvas(x - 5, y - 31)) {
            dashed(
                g,
                route(start, v, (a + start + 1) / 2, b, a, Math.min(17, (a - start) * 2 / 5)),
                COLORS[lane],
                false);
            g.box(a - 2, b - 2, 4, 4, COLORS[lane]);
        }
    }

    /** The three incoming streams have independent rates and relay/destination assignments. */
    public static void draw(int x, int y, int[] via, int[] spare, int[] target, int focus, boolean spareMode, int fault,
        long timeMs, double[] load, double[] sent, double[] lag, double[] moved, double[] capacity) {
        int[] active = via;
        if (fault >= 0) {
            active = via.clone();
            for (int k : LANES) if (via[k] == fault) active[k] = spare[k];
        }
        try (InstrumentCanvas g = new InstrumentCanvas(x - 5, y - 31)) {
            fabric(g);
            for (int k : LANES) {
                if (via[k] == fault) {
                    dashed(g, left(via)[k], WARN, true);
                    dashed(g, right(via, target)[k], WARN, true);
                }
            }
            int alt = spareMode ? spare[focus] : via[focus];
            if (alt != fault && alt != active[focus]) {
                int[] mid = active.clone();
                mid[focus] = alt;
                dashed(g, left(mid)[focus], COLORS[focus], false);
                dashed(g, right(mid, target)[focus], COLORS[focus], false);
            }
            for (int i = 0; i < 3; i++) {
                int k = order(i, focus);
                for (int side = 0; side < 2; side++) {
                    Track track = side == 0 ? left(active)[k] : right(active, target)[k];
                    wire(g, track, k, side, focus);
                    if (load[k] > 0)
                        stream(g, track, k, side, timeMs, load[k], moved[k], sent[k], lag[k], capacity[active[k]]);
                }
            }
        }
    }

    private static int muted(int color) {
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            rgb |= (int) Math.round(((color >> shift) & 255) * .63) << shift;
        }
        return rgb;
    }

    private static void wire(InstrumentCanvas g, Track track, int lane, int side, int focus) {
        int tint = COLORS[lane], color = lane == focus ? tint : muted(tint);
        g.path(DARK, 9, track.xy);
        g.path(color, 5, track.xy);
        g.path(DARK, 3, track.xy);
        g.path(color, 1, track.xy);
        for (int i = 0; i < 2; i++) {
            double d = i == 0 ? (side == 0 ? 12 : 26) : track.length - (side == 0 ? 26 : 13);
            double x = track.at(d, 0), y = track.at(d, 1);
            g.box(x - 5, y - 4, 10, 8, DARK);
            g.path(tint, 1, x - 3, y - 3, x, y, x - 3, y + 3);
            g.path(tint, 1, x, y - 3, x + 3, y, x, y + 3);
            int j = i == 0 ? 0 : track.xy.length - 2;
            g.box(track.xy[j] - 2, track.xy[j + 1] - 4, 4, 8, DARK);
            g.box(track.xy[j] - 1, track.xy[j + 1] - 3, 2, 6, tint);
        }
    }

    private static void stream(InstrumentCanvas g, Track track, int k, int side, long time, double load, double moved,
        double sent, double lag, double capacity) {
        double accept = moved / load, deliver = moved == 0 ? 0 : sent / moved;
        int n = 3 + (int) Math.round(3 * load / Math.max(load, capacity));
        double head = (time / (1800 + 52 * lag) + (k + 1) * .33 + 1) * n * 2 - n * side;
        for (int i = 0; i < n; i++) {
            double a = Math.floor(head) - i, s = (head - a) / n;
            long before = Math.round(a * accept), after = Math.round((a + 1) * accept);
            boolean through = after > before;
            if (side == 1 && !through) continue;
            boolean passed = Math.round(after * deliver) > Math.round(before * deliver);
            boolean lost = !(side == 0 ? through : passed) && s > .78;
            int color = lost ? WARN : COLORS[k];
            double u = track.length * s;
            mark(g, track, u - 7, 2, color);
            mark(g, track, u, 5, color);
            mark(g, track, u, 3, lost ? DARK : WHITE);
        }
    }

    private static void mark(InstrumentCanvas g, Track track, double d, int width, int color) {
        if (d < 0 || d > track.length) return;
        g.box(Math.round(track.at(d, 0) - width * .5), Math.round(track.at(d, 1) - width * .5), width, width, color);
    }

    private static int mirror(int x, boolean flip) {
        return flip ? 500 - x : x;
    }

    private static final int[] PAD_ROWS = { 54, 105, 161, 212 };
    private static final double[][] PASSIVE = new double[18][];
    static {
        for (int i = 0; i < PASSIVE.length; i++) {
            int j = i / 3 % 3, k = i % 3;
            double[] xy = route(90, row(j) + 8 * (k - 1), 117 + 28 * k, row(k) + 8 * (j - 1), 210, 11).xy;
            if (i >= 9) for (int u = 0; u < xy.length; u += 2) xy[u] = 500 - xy[u];
            PASSIVE[i] = xy;
        }
    }

    private static void fabric(InstrumentCanvas g) {
        int board = 0x203b50, rim = 0x456880;
        for (int side = 0; side < 2; side++) {
            boolean flip = side == 1;
            int base = flip ? 290 : 90;
            g.box(base, 50, 120, 166, board);
            g.box(base + 1, 51, 118, 164, DARK);
            for (int j : LANES) {
                int y = row(j);
                for (int k : LANES) g.path(GRID, 1, PASSIVE[side * 9 + j * 3 + k]);
                for (int i = -2; i <= 2; i++) {
                    g.box(base - 5, y + 8 * i - 1, 6, 2, 0x385b72);
                    g.box(base + 119, y + 8 * i - 1, 6, 2, 0x385b72);
                }
                for (int dy = -16; dy <= 16; dy += 32) {
                    g.box(base + 4, y + dy - 1, 8, 2, board);
                    g.box(base + 108, y + dy - 1, 8, 2, board);
                }
            }
            for (int v : PAD_ROWS) {
                int dir = v == 212 || v == 105 ? -1 : 1;
                for (int q = 0; q <= 3; q += 3) {
                    int start = 101 + q * 2, stop = 122 + q * 2, h = v + dir * q;
                    g.path(
                        0x2b475c,
                        1,
                        mirror(90, flip),
                        h + 3 * dir,
                        mirror(start, flip),
                        h + 3 * dir,
                        mirror(start + 3, flip),
                        h,
                        mirror(stop, flip),
                        h);
                    g.path(
                        0x2b475c,
                        1,
                        mirror(206, flip),
                        h + 5 * dir,
                        mirror(190 - q, flip),
                        h + 5 * dir,
                        mirror(185 - q, flip),
                        h,
                        mirror(172 - q * 3, flip),
                        h);
                }
                for (int i = 122; i <= 172; i += 50) {
                    int u = mirror(i, flip);
                    g.box(u - 2, v - 2, 4, 4, 0x3f6177);
                    g.box(u - 1, v - 1, 2, 2, WELL);
                }
            }
        }
        for (int j : LANES) {
            for (int i = -3; i <= 3; i++) {
                int cy = row(j) + 6 * i;
                for (int p = 204; p <= 285; p += 81) {
                    g.box(p, cy - 2, 11, 4, WELL);
                    g.box(p, cy - 1, 11, 3, 0x38556d);
                    g.box(p + 1, cy - 1, 9, 1, 0x68879d);
                    g.box(p + 5, cy - 1, 1, 3, GRID);
                }
            }
        }
        g.box(214, 50, 72, 167, WELL);
        g.box(215, 51, 70, 165, rim);
        g.box(216, 52, 68, 163, 0x111f2d);
        g.box(244, 50, 12, 3, WELL);
        g.box(246, 53, 8, 2, WELL);
        g.path(rim, 1, 244, 51, 244, 53, 246, 55, 254, 55, 256, 53, 256, 51);
        g.box(218, 56, 2, 155, GRID);
        g.box(280, 56, 2, 155, GRID);
        g.box(219, 54, 3, 3, 0x7396aa);
        g.box(220, 55, 1, 1, WELL);
        for (int v = 106; v <= 162; v += 56) {
            for (int t = -1; t <= 1; t += 2) {
                int m = 250 + t * 9, n = 250 + t * 24;
                g.path(GRID, 1, n, v - 1, m + t * 6, v - 1, m, v + 2, 250 + t * 3, v + 2);
                g.path(GRID, 1, n, v + 2, m + t * 10, v + 2, m + t * 7, v);
            }
            g.box(247, v - 2, 6, 3, 0x314f63);
        }
    }
}
