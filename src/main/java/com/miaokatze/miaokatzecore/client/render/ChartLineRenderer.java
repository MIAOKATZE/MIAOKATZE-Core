// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.render;

import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.api.tooltip.component.TooltipChart;

/** Pixel-line rasterization shared by native tooltips and ModularUI. Coordinates are local GUI pixels. */
public final class ChartLineRenderer {

    private static final int[] COLORS = { 0xff87ccce, 0xffe1ad69, 0xffbc94d3, 0xff9cbd76, 0xff8c9bd6 };

    private ChartLineRenderer() {}

    private static int scale(double v, double max, int pixels) {
        return max <= 0 ? 0 : (int) Math.round(Math.min(1, v / max) * pixels);
    }

    private static void segment(Tessellator mesh, int x, int y, int x1, int y1) {
        int dx = Math.abs(x1 - x), sx = x < x1 ? 1 : -1, dy = -Math.abs(y1 - y), sy = y < y1 ? 1 : -1, e = dx + dy;
        while (true) {
            mesh.addVertex(x, y, 0);
            mesh.addVertex(x, y + 1, 0);
            mesh.addVertex(x + 1, y + 1, 0);
            mesh.addVertex(x + 1, y, 0);
            if (x == x1 && y == y1) break;
            int e2 = 2 * e;
            if (e2 >= dy) {
                e += dy;
                x += sx;
            }
            if (e2 <= dx) {
                e += dx;
                y += sy;
            }
        }
    }

    public static int color(TooltipChart chart, int series) {
        return chart.colors.isEmpty() ? COLORS[series % COLORS.length] : chart.colors.get(series);
    }

    public static void draw(TooltipChart chart, int left, int right, int top, int bottom) {
        if (chart.kind != TooltipChart.Kind.LINES || left >= right || top >= bottom) return;
        // Batch the complete rasterized plot; individual pixels must not become individual GL draws.
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_CULL_FACE);
            Tessellator mesh = Tessellator.instance;
            mesh.startDrawingQuads();
            for (int s = 0; s < chart.legends.size(); s++) {
                int px = 0, py = 0;
                boolean valid = false;
                mesh.setColorOpaque_I(color(chart, s));
                for (int i = 0; i < chart.points(s); i++) {
                    double val = chart.value(s, i);
                    if (Double.isNaN(val) || chart.x(s, i) > chart.xMax || val > chart.yMax) {
                        valid = false;
                        continue;
                    }
                    int xx = left + scale(chart.x(s, i), chart.xMax, right - left),
                        yy = bottom - scale(val, chart.yMax, bottom - top);
                    segment(mesh, valid ? px : xx, valid ? py : yy, xx, yy);
                    px = xx;
                    py = yy;
                    valid = true;
                }
            }
            mesh.draw();
        } finally {
            GL11.glPopAttrib();
        }
    }

}
