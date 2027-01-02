// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import com.cleanroommc.modularui.utils.Alignment;

/** Dual-channel 10 × 8 CRT. Sweep and measurement state are owned by the caller. */
public final class DualTraceScope {

    private static final int CH1 = 0xffffd472, CH2 = 0xff6af5cf, LAMP = 0xff99ebc1;
    private static final int CROSS = 0x74a48a, GRID = 0x2f5845;
    private static final int[] GLASS = { 0x072016, 0x082118, 0x082319, 0x08251b, 0x09271d, 0x09291e };
    private static final int[][] COLORS = { { 0x283721, 0x0a3829 }, { 0x46452a, 0x11543d }, { 0x64532e, 0x1c7555 },
        { 0x836a37, 0x2a9c70 }, { 0xad8c4a, 0x39bb87 }, { CH1, CH2 }, { 0xffe9ad, 0xafffe1 }, { 0xfff4cf, 0xd8fff0 } };
    private static final double[][] WIDTHS = { { 7, 6 }, { 4.5, 4 }, { 3.5, 3 }, { 3.25, 2.75 }, { 3, 2.5 },
        { 1.75, 1.25 }, { 1.75, 1.5 }, { 2, 1.75 } };
    private static final double[] TAIL = { 0, 0, .34, .18, .075, 0, .15, .045 };

    private final int w, h, width, height;
    private final double mx, my, xdiv;
    private final int vdiv;
    private final boolean xy;

    private DualTraceScope(int width, int height, boolean xy, double ref, double[][] samples) {
        this.width = width;
        this.height = height;
        this.xy = xy;
        w = width - 64;
        h = height - 48;
        mx = width / 2d;
        my = height / 2d;
        xdiv = ref > 2.45 ? 1 : .5;
        int scale = 1;
        for (double[] sample : samples) {
            if (Math.max(Math.abs(sample[0]), Math.abs(sample[1])) > 3.96) {
                scale = 2;
                break;
            }
        }
        vdiv = scale;
    }

    /**
     * Sample rows are [CH1,CH2] in volts. Optional bounds contain one row per envelope.
     * Sweep and cursor positions are fractions. The two lower captions belong to the host.
     */
    public static void draw(int x, int y, int width, int height, double[][] samples, double[][] bounds, int ms,
        int trigger, boolean hold, boolean xy, double sweep, double[] cursors, double ref, String first,
        String second) {
        if (width < 300 || height < 120 || samples.length < 2) return;
        DualTraceScope scope = new DualTraceScope(width, height, xy, ref, samples);
        try (InstrumentCanvas g = new InstrumentCanvas(x, y)) {
            scope.graticule(g);
            scope.traces(g, samples, bounds, sweep, ref);
            scope.readouts(g, samples, xy ? null : cursors, trigger, ms, hold, first, second);
        }
    }

    private static double half(double a) {
        return Math.round(a * 2) / 2d;
    }

    private double tx(double t) {
        return half(32 + w * t);
    }

    private double vx(double voltage) {
        return half(mx + voltage * w / (10 * xdiv));
    }

    private double vy(double voltage) {
        return half(my - voltage * h / (8 * vdiv));
    }

    private void rim(InstrumentCanvas g, int b, int r, int color) {
        int a = width - 2 * b, d = height - 2 * b;
        g.box(b + r, b, a - 2 * r, d, color);
        g.box(b, b + r, a, d - 2 * r, color);
        int j = (int) Math.round(r * .5), k = (int) Math.round(r * .17);
        g.box(b + j, b + k, a - 2 * j, d - 2 * k, color);
        g.box(b + k, b + j, a - 2 * k, d - 2 * j, color);
    }

    private void graticule(InstrumentCanvas g) {
        rim(g, 1, 7, 0x050d14);
        rim(g, 2, 7, 0x2d424c);
        for (int k = 2; k <= 8; k++) {
            int j = k + 5, r = width - k - 1, b = height - k - 1;
            g.box(j, k, width - 2 * j, 1, k < 5 ? 0x0d1b25 : k < 7 ? 0x081018 : 0x03090c);
            g.box(j, b, width - 2 * j, 1, k < 4 ? 0x628591 : k < 6 ? 0x476873 : k < 7 ? 0x2e4c56 : 0x192e35);
            g.box(k, j, 1, height - 2 * j, 0x101f29);
            g.box(r, j, 1, height - 2 * j, k < 5 ? 0x42606b : k < 7 ? 0x304851 : 0x11242b);
            g.box(k + 2, k + 2, 3, 3, 0x081218);
            g.box(r - 4, k + 2, 3, 3, 0x263945);
            g.box(k + 2, b - 4, 3, 3, 0x293f47);
            g.box(r - 4, b - 4, 3, 3, 0x506d76);
        }
        rim(g, 8, 8, 0x030b0d);
        rim(g, 10, 9, 0x041710);
        rim(g, 12, 10, 0x061b14);
        for (int k = 0; k < GLASS.length; k++) {
            int a = 20 + k * 9, b = 16 + k * 5;
            g.box(a + 19, b, width - 2 * a - 38, height - 2 * b, GLASS[k]);
            g.box(a + 7, b + 6, width - 2 * a - 14, height - 2 * b - 12, GLASS[k]);
            g.box(a, b + 15, width - 2 * a, height - 2 * b - 30, GLASS[k]);
        }
        for (int k = 15; k < height - 13; k += 2) g.line(11, k, width - 11, k, 0x061d16, .5);
        g.line(19, 10, 74, 10, 0x315249, .75);
        g.line(10, 19, 10, 38, 0x204039, .75);
        for (int j = 0; j <= 10; j++) {
            double z = tx(j / 10d);
            g.line(z, 24, z, 24 + h, j == 5 ? CROSS : GRID, j == 5 ? 1 : .75);
        }
        for (int j = 0; j <= 8; j++) {
            double z = 24 + j * h / 8d;
            g.line(32, z, 32 + w, z, j == 4 ? CROSS : GRID, j == 4 ? 1 : .75);
        }
        for (int j = 1; j < 50; j++) {
            if (j == 25) continue;
            double z = tx(j / 50d), r = j % 5 == 0 ? 3 : 1.5;
            g.line(z, my - r, z, my + r, CROSS, .75);
        }
        for (int j = 1; j < 40; j++) {
            if (j == 20) continue;
            double z = half(24 + h * j / 40d), r = j % 5 == 0 ? 3 : 1.5;
            g.line(mx - r, z, mx + r, z, CROSS, .75);
        }
        g.text(9, (int) my - 16, 23, "CH1", CH1, Alignment.Center);
        g.text(9, (int) my + 4, 23, "CH2", CH2, Alignment.Center);
        for (int k = 0; k < 5; k++) {
            g.box(25 + k, my - 5 + k, 1, 5 - k, CH1);
            g.box(25 + k, my, 1, 5 - k, CH2);
            if (!xy) {
                g.box(w + 34 + k, my - k, 1, 2 * k + 1, LAMP);
                g.box(mx - k, 23 - k, 2 * k + 1, 1, 0x6dab90);
            }
        }
        if (!xy) g.text(w + 42, (int) my - 6, 11, "T", LAMP, Alignment.Center);
    }

    private static void dash(InstrumentCanvas g, double x, double y, double a, double b, int color, double weight) {
        int n = (int) Math.ceil(Math.hypot(a - x, b - y) / 6);
        for (int k = 0; k < n; k++) {
            g.line(
                Math.round(x + (a - x) * k / n),
                Math.round(y + (b - y) * k / n),
                Math.round(x + (a - x) * (k + .55) / n),
                Math.round(y + (b - y) * (k + .55) / n),
                color,
                weight);
        }
    }

    private void traces(InstrumentCanvas g, double[][] samples, double[][] bounds, double sweep, double ref) {
        int n = samples.length - 1;
        int head = (int) Math.round(n * Math.max(0, Math.min(1, sweep)));
        double[][] paths = { xy ? null : new double[samples.length * 2], new double[samples.length * 2] };
        for (int i = 0; i <= n; i++) {
            double x = xy ? vx(samples[i][0]) : tx((double) i / n);
            if (!xy) {
                paths[0][i * 2] = x;
                paths[0][i * 2 + 1] = vy(samples[i][0]);
            }
            paths[1][i * 2] = x;
        }
        if (bounds != null) {
            for (double[] edge : bounds) {
                for (int i = 0; i <= n; i++) paths[1][i * 2 + 1] = vy(edge[i]);
                g.path(0x258765, .75, paths[1]);
            }
        }
        for (int i = 0; i <= n; i++) paths[1][i * 2 + 1] = vy(samples[i][1]);
        if (xy) dash(g, vx(-ref), vy(-ref), vx(ref), vy(ref), CH1, 1.5);
        for (int pass = 0; pass < TAIL.length; pass++) {
            int start = head - (int) Math.round(TAIL[pass] * n);
            for (int j = xy ? 1 : 0; j < 2; j++) {
                int color = COLORS[pass][j];
                double weight = WIDTHS[pass][j];
                if (TAIL[pass] == 0) {
                    g.path(color, weight, paths[j]);
                } else {
                    if (start < 0) g.path(color, weight, paths[j], n + start, n);
                    g.path(color, weight, paths[j], Math.max(0, start), head);
                }
            }
        }
        for (int j = xy ? 1 : 0; j < 2; j++) {
            double u = paths[j][2 * head], v = paths[j][2 * head + 1];
            int color = j == 1 ? 0x70efb7 : 0xffdc89;
            g.box(u - 3, v - 1, 6, 2, color);
            g.box(u - 1, v - 3, 2, 6, color);
            g.box(u - 2, v - 1.5, 4, 3, 0xfaffee);
            g.box(u - 1.5, v - 2, 3, 4, 0xfaffee);
        }
    }

    private void readouts(InstrumentCanvas g, double[][] samples, double[] cursors, int trigger, int ms, boolean hold,
        String first, String second) {
        if (cursors != null) {
            for (int j = 0; j < 2; j++) {
                double t = Math.max(0, Math.min(1, cursors[j]));
                double u = tx(t), v = vy(samples[(int) Math.round((samples.length - 1) * t)][j]);
                int color = j == 0 ? CH1 : CH2;
                dash(g, u, 24, u, 24 + h, color, 1);
                g.box(u - 3, v - 3, 6, 6, 0x04140f);
                g.box(u - 2, v - 2, 4, 4, color);
            }
        }
        g.box(16, 14, 4, 4, hold ? CH1 : LAMP);
        g.text(24, 10, 31, hold ? "HOLD" : "RUN", hold ? CH1 : LAMP, Alignment.CenterLeft);
        g.text(54, 10, 64, xy ? "X  CH1" : "TRIG   CH1", LAMP, Alignment.CenterLeft);
        if (xy) {
            g.text(130, 10, 52, "Y  CH2", LAMP, Alignment.CenterLeft);
        } else {
            int r = trigger > 0 ? 3 : -3;
            g.path(LAMP, 1, 117, 16 + r, 122, 16 + r, 122, 16 - r, 127, 16 - r);
            g.text(133, 10, 37, "0.00 V", LAMP, Alignment.CenterLeft);
        }
        String scale = xy ? "X   " + (xdiv == 1 ? "1" : "0.5") + " V/DIV" : "TIME   " + ms + " ms/DIV";
        g.text(width - 134, 10, 117, scale, LAMP, Alignment.CenterRight);
        g.text(17, height - 22, 108, first, CH1, Alignment.CenterLeft);
        g.text(124, height - 22, 115, second, CH2, Alignment.CenterLeft);
        String bottom = (xy ? "Y   " : "") + vdiv + " V/DIV";
        if (cursors != null) {
            long dt = Math.round(Math.abs(cursors[1] - cursors[0]) * ms * 100);
            bottom = "A-B   " + (dt % 10 == 0 ? Long.toString(dt / 10) : Double.toString(dt / 10d)) + " ms";
        }
        g.text(width - 117, height - 22, 100, bottom, LAMP, Alignment.CenterRight);
    }
}
