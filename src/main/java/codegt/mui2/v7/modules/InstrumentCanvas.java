// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.utils.Alignment;
import com.miaokatze.miaoui.core.UiBehaviors;

/** Scoped opaque pixel layer. Consecutive points/rectangles share one batch, including marginal histograms. */
final class InstrumentCanvas implements AutoCloseable {

    static final int CYAN = 0xff7ad9ff, GOLD = 0xffffc86b, WHITE = 0xffeaf6ff, MUTED = 0xff9ec4de;
    static final int GRID = 0xff294459, AXIS = 0xff9acce8, WELL = 0xff0a141e, DARK = 0xff101f2e;

    // Only used by the GL render thread. Measure the current panel transform, including fractional zoom.
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final IntBuffer VIEW = BufferUtils.createIntBuffer(16);
    private final float pitch;
    private final int dx, dy;
    private boolean drawing;
    private boolean quads;

    InstrumentCanvas() {
        this(0, 0);
    }

    InstrumentCanvas(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, MATRIX);
        float px = MATRIX.get(0);
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        GL11.glGetInteger(GL11.GL_VIEWPORT, VIEW);
        pitch = Math.abs(px * MATRIX.get(0) * VIEW.get(2) * .5f);
    }

    private void begin() {
        if (drawing) return;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LINE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        drawing = true;
    }

    private void finishQuads() {
        if (quads) GL11.glEnd();
        quads = false;
    }

    @Override
    public void close() {
        finishQuads();
        if (drawing) GL11.glPopAttrib();
        drawing = false;
    }

    private void color(int rgb) {
        GL11.glColor4ub((byte) (rgb >> 16), (byte) (rgb >> 8), (byte) rgb, (byte) 255);
    }

    void box(double x, double y, double w, double h, int rgb) {
        if (w <= 0 || h <= 0) return;
        if (!quads) {
            begin();
            GL11.glBegin(GL11.GL_QUADS);
            quads = true;
        }
        color(rgb);
        float l = (float) x + dx, t = (float) y + dy, r = l + (float) w, b = t + (float) h;
        GL11.glVertex2f(l, t);
        GL11.glVertex2f(l, b);
        GL11.glVertex2f(r, b);
        GL11.glVertex2f(r, t);
    }

    private void stroke(int rgb, double weight) {
        finishQuads();
        begin();
        GL11.glLineWidth(Math.max(1, (float) weight * pitch));
        color(rgb);
        GL11.glBegin(GL11.GL_LINE_STRIP);
    }

    void line(double x, double y, double u, double v, int rgb, double weight) {
        stroke(rgb, weight);
        GL11.glVertex2f(dx + (float) x, dy + (float) y);
        GL11.glVertex2f(dx + (float) u, dy + (float) v);
        GL11.glEnd();
    }

    void path(int rgb, double weight, double... xy) {
        path(rgb, weight, xy, 0, xy.length / 2 - 1);
    }

    void path(int rgb, double weight, double[] xy, int first, int last) {
        if (last <= first) return;
        stroke(rgb, weight);
        try {
            for (int i = first * 2; i <= last * 2; i += 2) {
                GL11.glVertex2f(dx + (float) xy[i], dy + (float) xy[i + 1]);
            }
        } finally {
            GL11.glEnd();
        }
    }

    void text(int x, int y, int width, String text, int rgb, Alignment align) {
        close();
        UiBehaviors.drawFittedSingleLine(text, x + dx, y + dy, width, 12, rgb, false, align, true);
    }
}
