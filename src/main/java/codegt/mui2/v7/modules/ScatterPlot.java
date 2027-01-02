// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import static codegt.mui2.v7.modules.InstrumentCanvas.*;

import com.cleanroommc.modularui.utils.Alignment;

/** Percent axes with source-specific points, region guides and marginal histograms. */
public final class ScatterPlot {

    private static final int EDGE = 0xff486982;
    private final int x, y, w, h;

    private ScatterPlot(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    public static final class Layout {

        public final int[][] handles;
        public final int[] arrow;

        private Layout(int[][] handles, int[] arrow) {
            this.handles = handles;
            this.arrow = arrow;
        }
    }

    private static int clamp(int n, int min, int max) {
        return Math.max(min, Math.min(max, n));
    }

    private int u(double p) {
        return x + clamp((int) Math.round(w * p / 100), 0, w);
    }

    private int v(double p) {
        return y + h - clamp((int) Math.round(h * p / 100), 0, h);
    }

    /**
     * Rows of points are [x,y,source,region], sources [id,x,y], regions [x,y].
     * Optional guide [index,dx,dy], origin [x,y,step,radius] and aim [dx,dy] are in grid units.
     * Returns painted handle positions in the same coordinate system as the supplied rectangle.
     */
    public static Layout draw(int x, int y, int w, int h, double[][] points, double[][][] zones, String[] labels,
        double[][] regions, double[][] handles, int active, int hot, int hover, double[] guide, double[] origin,
        double[] aim) {
        ScatterPlot p = new ScatterPlot(x, y, w, h);
        Layout layout = p.arrange(handles, active, guide);
        try (InstrumentCanvas g = new InstrumentCanvas()) {
            p.axes(g, zones);
            int selected = hover >= 0 && hover < handles.length ? (int) handles[hover][0] : active;
            p.samples(g, points, selected, hot, origin, aim);
            for (int j = 0; j < regions.length; j++) {
                int a = p.u(regions[j][0]), b = p.v(regions[j][1]);
                g.box(a - 5, b - 5, 10, 10, WELL);
                g.text(a - 5, b - 6, 10, labels[j], hot == j ? GOLD : MUTED, Alignment.Center);
            }
            p.markers(g, handles, layout, active, hover, guide);
        }
        return layout;
    }

    private void axes(InstrumentCanvas g, double[][][] zones) {
        for (int i = 0; i <= 100; i += 25) {
            int a = u(i), b = v(i);
            if (i > 0) {
                g.line(a, y, a, y + h, GRID, 1);
                g.line(x, b, x + w, b, GRID, 1);
            }
            g.box(a, y + h, 1, 3, AXIS);
            g.box(x - 2, b, 3, 1, AXIS);
            g.text(a - 9, y + h + 4, 19, Integer.toString(i), MUTED, Alignment.Center);
            g.text(x - 19, b - 6, 15, Integer.toString(i), MUTED, Alignment.CenterRight);
        }
        g.box(x, y, 1, h, AXIS);
        g.box(x, y + h, w + 1, 1, AXIS);
        for (double[][] zone : zones) {
            double[] xy = new double[zone.length * 2];
            int i = 0;
            for (double[] point : zone) {
                xy[i++] = u(point[0]);
                xy[i++] = v(point[1]);
            }
            g.path(EDGE, 1, xy);
        }
    }

    private void samples(InstrumentCanvas g, double[][] points, int active, int hot, double[] origin, double[] aim) {
        int[] top = new int[Math.max(1, w / 5)], side = new int[Math.max(1, h / 5)];
        int maxX = 1, maxY = 1;
        for (double[] point : points) {
            maxX = Math.max(maxX, ++top[clamp((int) (point[0] * top.length / 100), 0, top.length - 1)]);
            maxY = Math.max(maxY, ++side[clamp((int) ((100 - point[1]) * side.length / 100), 0, side.length - 1)]);
            if (!highlight(point, active, hot)) dot(g, point, 1, hot < 0 ? 0x789eb8 : EDGE);
        }
        for (int i = 0; i < top.length; i++) {
            if (top[i] == 0) continue;
            long height = Math.max(1, Math.round(8d * top[i] / maxX));
            g.box(x + Math.round((double) i * w / top.length), y - 1 - height, 4, height, 0x568ba8);
        }
        for (int i = 0; i < side.length; i++) {
            if (side[i] > 0) g.box(
                x + w + 2,
                y + Math.round((double) i * h / side.length),
                Math.max(1, Math.round(8d * side[i] / maxY)),
                4,
                0x568ba8);
        }
        if (origin != null) {
            int limit = (int) origin[3];
            for (int i = -limit; i <= limit; i++) {
                for (int j = -limit; j <= limit; j++) {
                    double a = origin[0] + i * origin[2], b = origin[1] + j * origin[2];
                    if (a > 0 && a < 100 && b > 0 && b < 100) g.box(u(a), v(b), 1, 1, 0x5a7e95);
                }
            }
            if (aim != null) {
                int a = u(origin[0] + aim[0] * origin[2]), b = v(origin[1] + aim[1] * origin[2]);
                g.box(a - 3, b, 7, 1, GOLD);
                g.box(a, b - 3, 1, 7, GOLD);
            }
        }
        for (double[] point : points) if (highlight(point, active, hot)) dot(g, point, 1.5, CYAN);
    }

    private static boolean highlight(double[] point, int active, int hot) {
        return hot >= 0 ? point[3] == hot : active < 0 || point[2] == active;
    }

    private void dot(InstrumentCanvas g, double[] point, double size, int color) {
        g.box(clamp(u(point[0]), x + 1, x + w - 1), clamp(v(point[1]), y + 1, y + h - 1), size, size, color);
    }

    private static boolean free(int[][] handles, int a, int b) {
        for (int[] p : handles) if (p != null && Math.abs(p[0] - a) < 12 && Math.abs(p[1] - b) < 13) return false;
        return true;
    }

    /** Same layout as draw, for hit testing before the first paint. */
    public static Layout layout(int x, int y, int w, int h, double[][] handles, int active, double[] guide) {
        return new ScatterPlot(x, y, w, h).arrange(handles, active, guide);
    }

    private Layout arrange(double[][] handles, int active, double[] guide) {
        int[][] placed = new int[handles.length][];
        // Keep the selected point at its true position before displacing coincident labels.
        for (int pass = 0; pass < 2; pass++) {
            for (int j = 0; j < handles.length; j++) {
                if ((handles[j][0] == active) != (pass == 0)) continue;
                int u = u(handles[j][1]), v = v(handles[j][2]);
                for (int i = 0; i <= 40; i++) {
                    int r = 13 * ((i + 7) / 8);
                    int a = clamp(u + (int) Math.round(r * Math.cos(i * Math.PI / 4)), x + 6, x + w - 6);
                    int b = clamp(v + (int) Math.round(r * Math.sin(i * Math.PI / 4)), y + 6, y + h - 6);
                    if (i == 40 || free(placed, a, b)) {
                        placed[j] = new int[] { a, b };
                        break;
                    }
                }
            }
        }
        if (guide != null && guide[0] >= 0 && guide[0] < placed.length) {
            int[] p = placed[(int) guide[0]];
            for (int sign = 1; sign >= -1; sign -= 2) {
                int a = p[0] + sign * 15 * (int) Math.signum(guide[1]);
                int b = p[1] - sign * 15 * (int) Math.signum(guide[2]);
                if (a < x + 5 || a > x + w - 5 || b < y + 5 || b > y + h - 5) continue;
                boolean clear = true;
                for (int[] q : placed) if (Math.hypot(q[0] - a, q[1] - b) < 11) clear = false;
                if (clear) return new Layout(placed, new int[] { a, b });
            }
        }
        return new Layout(placed, null);
    }

    private void markers(InstrumentCanvas g, double[][] sources, Layout layout, int active, int hover, double[] guide) {
        for (int i = 0; i < sources.length; i++) {
            int a = u(sources[i][1]), b = v(sources[i][2]);
            int[] p = layout.handles[i];
            if (p[0] != a || p[1] != b) g.line(a, b, p[0], p[1], AXIS, 1);
        }
        for (int j = 0; j < sources.length; j++) {
            int a = layout.handles[j][0], b = layout.handles[j][1];
            boolean selected = sources[j][0] == active;
            int color = selected ? CYAN : hover == j ? WHITE : AXIS;
            if (selected) {
                g.box(a - 8, b, 17, 1, CYAN);
                g.box(a, b - 8, 1, 17, CYAN);
            }
            g.box(a - 5, b - 5, 11, 11, color);
            g.box(a - 4, b - 4, 9, 9, WELL);
            g.text(a - 4, b - 6, 9, Integer.toString(j + 1), color, Alignment.Center);
        }
        if (layout.arrow == null) return;
        int a = layout.arrow[0], b = layout.arrow[1];
        int dx = (int) Math.signum(guide[1]) * 4, dy = -(int) Math.signum(guide[2]) * 4;
        g.box(a - 5, b - 5, 11, 11, WELL);
        g.line(a - dx, b - dy, a + dx, b + dy, GOLD, 2);
        g.path(GOLD, 2, a + dy, b - dx, a + dx, b + dy, a - dy, b + dx);
    }
}
