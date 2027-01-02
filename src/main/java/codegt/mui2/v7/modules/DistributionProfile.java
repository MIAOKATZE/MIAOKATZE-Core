// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import static codegt.mui2.v7.modules.InstrumentCanvas.*;

import com.cleanroommc.modularui.utils.Alignment;

/** Paired target and observation curves on a common percentage axis. */
public final class DistributionProfile {

    private DistributionProfile() {}

    public static void draw(int x, int y, int w, int h, String[] labels, double[] goals, double[] values, int hot) {
        if (w <= 0 || h <= 0 || labels.length == 0) return;
        double max = 40;
        for (int i = 0; i < labels.length; i++) max = Math.max(max, Math.max(goals[i], values[i]));
        max = Math.ceil(max / 20) * 20;
        double[] path = new double[2 * labels.length];
        try (InstrumentCanvas g = new InstrumentCanvas(x, y)) {
            for (int i = 0; i <= 2; i++) {
                int v = h - (int) Math.round(i * h * .5);
                g.text(-21, v - 6, 17, Integer.toString((int) (i * max / 2)), MUTED, Alignment.CenterRight);
                if (i > 0) for (int a = 0; a < w; a += 4) g.box(a, v, 2, 1, GRID);
            }
            for (int j = 0; j < labels.length; j++) {
                int u = (int) Math.round(w * (double) j / Math.max(1, labels.length - 1));
                path[2 * j] = u;
                if (j > 0) for (int b = 0; b < h; b += 4) g.box(u, b, 1, 2, hot == j ? GOLD : GRID);
                g.text(u - 7, h + 3, 15, labels[j], hot == j ? GOLD : MUTED, Alignment.Center);
            }
            g.box(-1, -1, 2, h + 3, AXIS);
            g.box(-1, h, w + 2, 2, AXIS);
            for (int curve = 0; curve < 2; curve++) {
                int color = curve == 0 ? GOLD : CYAN;
                double[] data = curve == 0 ? goals : values;
                for (int j = 0; j < labels.length; j++) path[2 * j + 1] = h - Math.round(data[j] * h / max);
                g.path(color, 2, path);
                for (int j = 0; j < path.length; j += 2) {
                    g.box(path[j] - 2, path[j + 1] - 2, 5, 5, WELL);
                    g.box(path[j] - 1, path[j + 1] - 1, 3, 3, color);
                }
            }
        }
    }
}
