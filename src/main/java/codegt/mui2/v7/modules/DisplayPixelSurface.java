// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Map;
import java.util.WeakHashMap;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.EXTFramebufferBlit;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

/** Samples a finished instrument face at its logical resolution and enlarges the result with nearest filtering. */
public final class DisplayPixelSurface {

    private static final Map<ContextCapabilities, Surface> SURFACES = new WeakHashMap<>();
    private static final ThreadLocal<Boolean> PREVIEW_NATIVE = new ThreadLocal<>();

    private DisplayPixelSurface() {}

    public static int pitch(int widgetWidth, int widgetHeight) {
        return widgetWidth >= 180 && widgetHeight >= 86 ? 2 : 1;
    }

    /** Lets the isolated review show the same device at the original resolution. */
    public static void setPreviewNativeResolution(boolean enabled) {
        if (enabled) PREVIEW_NATIVE.set(Boolean.TRUE);
        else PREVIEW_NATIVE.remove();
    }

    public static void draw(int x, int y, int w, int h, int pitch, Runnable paint) {
        paint.run();
        if (w < 2 || h < 2 || pitch < 1 || Boolean.TRUE.equals(PREVIEW_NATIVE.get())) return;
        ContextCapabilities caps = GLContext.getCapabilities();
        boolean ext = !(caps.OpenGL30 || caps.GL_ARB_framebuffer_object);
        if (ext && !(caps.GL_EXT_framebuffer_object && caps.GL_EXT_framebuffer_blit)) return;
        Surface surface;
        synchronized (SURFACES) {
            surface = SURFACES.get(caps);
            if (surface == null) {
                surface = new Surface(ext);
                SURFACES.put(caps, surface);
            }
        }
        surface.sample(x, y, w, h, pitch);
    }

    private static final class Surface {

        final boolean ext;
        final FloatBuffer model = BufferUtils.createFloatBuffer(16);
        final FloatBuffer projection = BufferUtils.createFloatBuffer(16);
        final IntBuffer viewport = BufferUtils.createIntBuffer(16);
        int framebuffer;
        int color;
        int width;
        int height;

        Surface(boolean ext) {
            this.ext = ext;
        }

        void sample(int x, int y, int w, int h, int pitch) {
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, model);
            GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projection);
            GL11.glGetInteger(GL11.GL_VIEWPORT, viewport);
            double[] tl = project(x, y), tr = project(x + w, y), br = project(x + w, y + h);
            // Avoid resampling the world behind rotated, clipped or perspective displays.
            if (tl == null || tr == null
                || br == null
                || Math.abs(tl[1] - tr[1]) > 0.01
                || Math.abs(tr[0] - br[0]) > 0.01) return;
            int left = (int) Math.round(tl[0]), top = (int) Math.round(tl[1]);
            int right = (int) Math.round(br[0]), bottom = (int) Math.round(br[1]);
            if (left < viewport.get(0) || bottom < viewport.get(1)
                || right > viewport.get(0) + viewport.get(2)
                || top > viewport.get(1) + viewport.get(3)
                || right <= left
                || top <= bottom) return;
            int cols = (w + pitch - 1) / pitch, rows = (h + pitch - 1) / pitch;
            if ((right - left <= cols && top - bottom <= rows) || GL11.glGetInteger(GL13.GL_SAMPLE_BUFFERS) > 0) return;

            int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int binding = GL11.glGetInteger(GL30.GL_RENDERBUFFER_BINDING);
            boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
            int drawBuffer = GL11.glGetInteger(GL11.GL_DRAW_BUFFER);
            bind(GL30.GL_READ_FRAMEBUFFER, draw);
            int oldReadBuffer = GL11.glGetInteger(GL11.GL_READ_BUFFER);
            try {
                if (!prepare(cols, rows)) return;
                if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
                if (drawBuffer != GL11.GL_FRONT_AND_BACK && drawBuffer != GL11.GL_NONE) GL11.glReadBuffer(drawBuffer);
                blit(left, bottom, right, top, 0, 0, cols, rows, GL11.GL_LINEAR);
                bind(GL30.GL_READ_FRAMEBUFFER, framebuffer);
                bind(GL30.GL_DRAW_FRAMEBUFFER, draw);
                if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
                blit(0, 0, cols, rows, left, bottom, right, top, GL11.GL_NEAREST);
            } finally {
                bind(GL30.GL_READ_FRAMEBUFFER, draw);
                GL11.glReadBuffer(oldReadBuffer);
                bind(GL30.GL_READ_FRAMEBUFFER, read);
                bind(GL30.GL_DRAW_FRAMEBUFFER, draw);
                if (ext) EXTFramebufferObject.glBindRenderbufferEXT(GL30.GL_RENDERBUFFER, binding);
                else GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, binding);
                if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }
        }

        private double[] project(int x, int y) {
            double vx = model.get(0) * x + model.get(4) * y + model.get(12);
            double vy = model.get(1) * x + model.get(5) * y + model.get(13);
            double vz = model.get(2) * x + model.get(6) * y + model.get(14);
            double vw = model.get(3) * x + model.get(7) * y + model.get(15);
            double cw = projection.get(3) * vx + projection.get(7) * vy
                + projection.get(11) * vz
                + projection.get(15) * vw;
            if (cw <= 0) return null;
            double cx = projection.get(0) * vx + projection.get(4) * vy
                + projection.get(8) * vz
                + projection.get(12) * vw;
            double cy = projection.get(1) * vx + projection.get(5) * vy
                + projection.get(9) * vz
                + projection.get(13) * vw;
            return new double[] { viewport.get(0) + (cx / cw + 1) * viewport.get(2) * .5,
                viewport.get(1) + (cy / cw + 1) * viewport.get(3) * .5 };
        }

        private boolean prepare(int cols, int rows) {
            if (framebuffer == 0) {
                framebuffer = ext ? EXTFramebufferObject.glGenFramebuffersEXT() : GL30.glGenFramebuffers();
                color = ext ? EXTFramebufferObject.glGenRenderbuffersEXT() : GL30.glGenRenderbuffers();
            }
            bind(GL30.GL_DRAW_FRAMEBUFFER, framebuffer);
            if (cols <= width && rows <= height) return true;
            int newWidth = Math.max(width, cols), newHeight = Math.max(height, rows);
            int target = GL30.GL_DRAW_FRAMEBUFFER;
            if (ext) {
                EXTFramebufferObject.glBindRenderbufferEXT(GL30.GL_RENDERBUFFER, color);
                EXTFramebufferObject.glRenderbufferStorageEXT(GL30.GL_RENDERBUFFER, GL11.GL_RGBA8, newWidth, newHeight);
                EXTFramebufferObject
                    .glFramebufferRenderbufferEXT(target, GL30.GL_COLOR_ATTACHMENT0, GL30.GL_RENDERBUFFER, color);
                if (EXTFramebufferObject.glCheckFramebufferStatusEXT(target) != GL30.GL_FRAMEBUFFER_COMPLETE)
                    return false;
            } else {
                GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, color);
                GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, GL11.GL_RGBA8, newWidth, newHeight);
                GL30.glFramebufferRenderbuffer(target, GL30.GL_COLOR_ATTACHMENT0, GL30.GL_RENDERBUFFER, color);
                if (GL30.glCheckFramebufferStatus(target) != GL30.GL_FRAMEBUFFER_COMPLETE) return false;
            }
            width = newWidth;
            height = newHeight;
            return true;
        }

        private void bind(int target, int name) {
            if (ext) EXTFramebufferObject.glBindFramebufferEXT(target, name);
            else GL30.glBindFramebuffer(target, name);
        }

        private void blit(int x0, int y0, int x1, int y1, int dx0, int dy0, int dx1, int dy1, int filter) {
            if (ext) EXTFramebufferBlit
                .glBlitFramebufferEXT(x0, y0, x1, y1, dx0, dy0, dx1, dy1, GL11.GL_COLOR_BUFFER_BIT, filter);
            else GL30.glBlitFramebuffer(x0, y0, x1, y1, dx0, dy0, dx1, dy1, GL11.GL_COLOR_BUFFER_BIT, filter);
        }
    }
}
