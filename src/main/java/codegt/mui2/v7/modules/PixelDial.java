// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

/** Knurled 270-degree dial. Can be painted directly as a readout or bound to a MiaoRotaryKnob. */
public final class PixelDial {

    private static final int[] LIGHT = { 0x445467, 0x586d7a, 0x728796, 0x8fa1ab, 0xacbcc1, 0xcfdbdb };
    private static final int[] SHADE = { 0x08121b, 0x101f29, 0x192c39, 0x263d4f, 0x364e5f, 0x526b78 };
    private static final int[][] GLINT = { { -4, -16, 7, 1 }, { -9, -14, 4, 1 }, { -14, -9, 1, 4 }, { -15, -4, 1, 5 },
        { -5, -13, 6, 1 }, { -7, -12, 5, 1 }, { -8, -11, 3, 1 }, { -9, -10, 3, 1 }, { -10, -9, 2, 2 },
        { -11, -7, 1, 4 } };

    private PixelDial() {}

    static double fraction(double min, double max, double value) {
        return max > min ? Math.max(0, Math.min(1, (value - min) / (max - min))) : 0;
    }

    public static void draw(int cx, int cy, int radius, double min, double max, double value, int intervals,
        boolean active) {
        if (radius < 1 || intervals < 1) return;
        double s = radius / 27d, f = fraction(min, max, value);
        double a = Math.toRadians(-135 + 270 * f);
        try (InstrumentCanvas g = new InstrumentCanvas(cx, cy)) {
            for (int i = 0; i <= intervals; i++) {
                double tick = (double) i / intervals;
                boolean major = i % 3 == 0 || intervals <= 4;
                spoke(
                    g,
                    s,
                    Math.toRadians(-135 + 270 * tick),
                    25,
                    0,
                    major ? 28 : 27,
                    0,
                    tick <= f ? InstrumentCanvas.CYAN : 0x85abc0,
                    major ? 1.5 : 1);
            }
            disk(g, s, 0, 1, 22, active ? InstrumentCanvas.CYAN : 0x4f7286);
            disk(g, s, 0, 0, 22, 0x09151f);
            disk(g, s, 0, 1, 20, 0x030a10);
            disk(g, s, 0, 0, 20, 0x364859);
            for (int i = 0; i < 23; i++) {
                double t = a + i * 2 * Math.PI / 23;
                int h = (int) Math.round(2.5 + 2.5 * Math.cos(t + .82));
                spoke(g, s, t, 14.5, -2, 20.4, .6, SHADE[h], 3.8 * s);
                spoke(g, s, t - .06, 15, -2, 20, .55, LIGHT[h], 1.6 * s);
            }
            disk(g, s, 0, -1, 16, 0x192936);
            disk(g, s, 0, -2, 16, 0x6b7f8f);
            disk(g, s, -1, -3, 15, 0xf0f4ed);
            disk(g, s, 0, -2, 14, 0x8da1a8);
            disk(g, s, 0, -3, 13, 0xa8b8bf);
            disk(g, s, 0, -3, 12, 0xc9d1cd);
            for (int i = 0; i < GLINT.length; i++) {
                int[] p = GLINT[i];
                g.box(
                    Math.round(s * p[0]),
                    Math.round(s * p[1]),
                    Math.round(s * p[2]),
                    Math.round(s * p[3]),
                    i < 4 ? 0xffffff : 0xe7ebe1);
            }
            spoke(g, s, a, 3, -2, 18.5, -2, 0x0a2233, 4.3 * s);
            long r = Math.max(1, Math.round(s));
            g.box(
                Math.round(s * 17 * Math.sin(a)) - r,
                Math.round(s * (-2 - 17 * Math.cos(a))) - r,
                2 * r + 1,
                2 * r + 1,
                active ? 0x65eeff : 0xfff4ad);
        }
    }

    private static void spoke(InstrumentCanvas g, double s, double a, double r, double dy, double end, double shift,
        int color, double weight) {
        double x = Math.sin(a), y = -Math.cos(a);
        g.line(
            Math.round(s * r * x) + .5,
            Math.round(s * (dy + r * y)) + .5,
            Math.round(s * end * x) + .5,
            Math.round(s * (shift + end * y)) + .5,
            color,
            weight);
    }

    private static void disk(InstrumentCanvas g, double s, int dx, int dy, int radius, int color) {
        long x = Math.round(s * dx), y = Math.round(s * dy), r = Math.round(s * radius);
        long prev = -1;
        for (long j = Math.round(r * .707); j >= 0; j--) {
            long k = Math.round(Math.sqrt(r * r - j * j));
            if (j > k || k == prev) continue;
            prev = k;
            g.box(x - k, y - j, 2 * k + 1, 2 * j + 1, color);
            if (j < k) g.box(x - j, y - k, 2 * j + 1, 2 * k + 1, color);
        }
    }
}
