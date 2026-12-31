// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Map;
import java.util.WeakHashMap;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import com.miaokatze.miaokatzecore.client.render.FramebufferRead;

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
            if ((right - left <= cols && top - bottom <= rows) || FramebufferRead.multisampled()) return;

            try (FramebufferRead source = FramebufferRead.open()) {
                if (source != null) resample(source.source(), left, bottom, right, top, cols, rows);
            }
        }

        private void resample(int draw, int left, int bottom, int right, int top, int cols, int rows) {
            boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
            try {
                if (!prepare(cols, rows)) return;
                if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
                blit(left, bottom, right, top, 0, 0, cols, rows, GL11.GL_LINEAR);
                bind(GL30.GL_READ_FRAMEBUFFER, framebuffer);
                bind(GL30.GL_DRAW_FRAMEBUFFER, draw);
                if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
                blit(0, 0, cols, rows, left, bottom, right, top, GL11.GL_NEAREST);
            } finally {
                bind(GL30.GL_DRAW_FRAMEBUFFER, draw);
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
                color = GL11.glGenTextures();
            }
            bind(GL30.GL_DRAW_FRAMEBUFFER, framebuffer);
            if (cols <= width && rows <= height) return true;
            int newWidth = Math.max(width, cols), newHeight = Math.max(height, rows);
            int target = GL30.GL_DRAW_FRAMEBUFFER;
            // SDL GPU cannot query the bound renderbuffer. Attach a texture without touching that binding.
            int binding = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            ContextCapabilities caps = GLContext.getCapabilities();
            int unpack = caps.OpenGL21 || caps.GL_ARB_pixel_buffer_object
                ? GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING)
                : 0;
            try {
                if (unpack != 0) GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, color);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
                GL11.glTexImage2D(
                    GL11.GL_TEXTURE_2D,
                    0,
                    GL11.GL_RGBA8,
                    newWidth,
                    newHeight,
                    0,
                    GL11.GL_RGBA,
                    GL11.GL_UNSIGNED_BYTE,
                    (ByteBuffer) null);
            } finally {
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, binding);
                if (unpack != 0) GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, unpack);
            }
            if (ext) {
                EXTFramebufferObject
                    .glFramebufferTexture2DEXT(target, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, color, 0);
                if (EXTFramebufferObject.glCheckFramebufferStatusEXT(target) != GL30.GL_FRAMEBUFFER_COMPLETE)
                    return false;
            } else {
                GL30.glFramebufferTexture2D(target, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, color, 0);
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
            FramebufferRead.blit(x0, y0, x1, y1, dx0, dy0, dx1, dy1, GL11.GL_COLOR_BUFFER_BIT, filter);
        }
    }
}
