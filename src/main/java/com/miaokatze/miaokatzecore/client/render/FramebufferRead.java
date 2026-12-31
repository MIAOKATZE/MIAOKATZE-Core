// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.render;

import java.util.function.IntPredicate;

import org.lwjgl.opengl.ARBFramebufferObject;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.EXTFramebufferBlit;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import com.miaokatze.miaokatzecore.client.render.internal.AngelicaFfpBridge;

/** Temporarily read color output zero of the current draw target. The caller owns draw bindings. */
public final class FramebufferRead implements AutoCloseable {

    private final boolean split, ext, sdl;
    private final int read, draw, previous, color;

    /** Returns null without changing state when there is no readable color output. */
    public static FramebufferRead open() {
        ContextCapabilities caps = GLContext.getCapabilities();
        boolean ext = !caps.OpenGL30 && !caps.GL_ARB_framebuffer_object;
        boolean split = !ext || caps.GL_EXT_framebuffer_blit;
        boolean sdl = AngelicaFfpBridge.isSDLGPU();
        int draw = sdl ? Sdl.draw()
            : split || caps.GL_EXT_framebuffer_object ? GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) : 0;
        int color = output(caps, sdl);
        if (!readable(draw, color)) return null;
        if (draw != 0 && attachment(ext, split, color) == GL11.GL_NONE) return null;
        return new FramebufferRead(split, ext, sdl, draw, color);
    }

    private static int attachment(boolean ext, boolean split, int color) {
        int type = GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE;
        return ext ? Legacy.attachment(split, color, type)
            : GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, color, type);
    }

    private static int output(ContextCapabilities caps, boolean sdl) {
        // GL_DRAW_BUFFER may be the cached window value. SDL only implements the unindexed backend query.
        return sdl ? Sdl.color() : GL11.glGetInteger(selector(caps.OpenGL20 || caps.GL_ARB_draw_buffers));
    }

    /** Keep the query in a normal class so Angelica can redirect it even for late mixin callers. */
    public static boolean depthWritable() {
        return GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    }

    /** Angelica SDL GPU implements single-sample targets and has no GL_SAMPLE_BUFFERS query. */
    public static boolean multisampled() {
        return !AngelicaFfpBridge.isSDLGPU() && GL11.glGetInteger(GL13.GL_SAMPLE_BUFFERS) > 0;
    }

    /** SDL does not expose indexed outputs. Require a unique attached color image before drawing. */
    public static boolean singleColorTarget() {
        ContextCapabilities caps = GLContext.getCapabilities();
        boolean sdl = AngelicaFfpBridge.isSDLGPU();
        int color = output(caps, sdl);
        if (color == GL11.GL_NONE) return false;
        if (sdl) {
            int draw = Sdl.draw();
            if (!readable(draw, color)) return false;
            if (draw == 0) return true;
            int count = GL11.glGetInteger(GL30.GL_MAX_COLOR_ATTACHMENTS);
            return unique(color, count, slot -> attachment(false, true, slot) != GL11.GL_NONE);
        } else if (caps.OpenGL20 || caps.GL_ARB_draw_buffers) {
            int count = GL11.glGetInteger(GL20.GL_MAX_DRAW_BUFFERS);
            for (int i = 1; i < count; i++)
                if (GL11.glGetInteger(GL20.GL_DRAW_BUFFER0 + i) != GL11.GL_NONE) return false;
        }
        return true;
    }

    /** Blit between the caller's current read and draw targets. Only old native GL loads extension entry points. */
    public static void blit(int x0, int y0, int x1, int y1, int dx0, int dy0, int dx1, int dy1, int mask, int filter) {
        ContextCapabilities caps = GLContext.getCapabilities();
        if (caps.OpenGL30) GL30.glBlitFramebuffer(x0, y0, x1, y1, dx0, dy0, dx1, dy1, mask, filter);
        else Legacy.blit(caps.GL_ARB_framebuffer_object, x0, y0, x1, y1, dx0, dy0, dx1, dy1, mask, filter);
    }

    private static final class Sdl {

        static int draw() {
            return com.gtnewhorizons.angelica.glsm.GLSMFramebuffer.getDrawFramebuffer();
        }

        static int read() {
            return com.gtnewhorizons.angelica.glsm.GLSMFramebuffer.getReadFramebuffer();
        }

        static int color() {
            return com.gtnewhorizons.angelica.glsm.backend.BackendManager.RENDER_BACKEND
                .getInteger(GL11.GL_DRAW_BUFFER);
        }
    }

    private static final class Legacy {

        static int attachment(boolean split, int color, int type) {
            return EXTFramebufferObject.glGetFramebufferAttachmentParameteriEXT(
                split ? GL30.GL_DRAW_FRAMEBUFFER : GL30.GL_FRAMEBUFFER,
                color,
                type);
        }

        static void blit(boolean arb, int x0, int y0, int x1, int y1, int dx0, int dy0, int dx1, int dy1, int mask,
            int filter) {
            if (arb) ARBFramebufferObject.glBlitFramebuffer(x0, y0, x1, y1, dx0, dy0, dx1, dy1, mask, filter);
            else EXTFramebufferBlit.glBlitFramebufferEXT(x0, y0, x1, y1, dx0, dy0, dx1, dy1, mask, filter);
        }
    }

    static boolean unique(int color, int count, IntPredicate attached) {
        int index = color - GL30.GL_COLOR_ATTACHMENT0;
        if (index < 0 || index >= count) return false;
        for (int i = 0; i < count; i++) {
            if (attached.test(GL30.GL_COLOR_ATTACHMENT0 + i) != (i == index)) return false;
        }
        return true;
    }

    static int selector(boolean indexed) {
        return indexed ? GL20.GL_DRAW_BUFFER0 : GL11.GL_DRAW_BUFFER;
    }

    static boolean readable(int draw, int color) {
        if (draw != 0) return color >= GL30.GL_COLOR_ATTACHMENT0 && color < GL30.GL_COLOR_ATTACHMENT0 + 32;
        return color >= GL11.GL_FRONT_LEFT && color <= GL11.GL_RIGHT;
    }

    private FramebufferRead(boolean split, boolean ext, boolean sdl, int draw, int color) {
        this.split = split;
        this.ext = ext;
        this.sdl = sdl;
        this.draw = draw;
        this.color = color;
        read = readTarget();
        if (read != draw) bind(draw);
        try {
            previous = GL11.glGetInteger(GL11.GL_READ_BUFFER);
            if (previous != color) GL11.glReadBuffer(color);
        } catch (RuntimeException | Error ex) {
            if (read != draw) bind(read);
            throw ex;
        }
    }

    private int readTarget() {
        return sdl ? Sdl.read() : split ? GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) : draw;
    }

    public int source() {
        return draw;
    }

    private void bind(int target) {
        if (ext) EXTFramebufferObject.glBindFramebufferEXT(GL30.GL_READ_FRAMEBUFFER, target);
        else GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target);
    }

    @Override
    public void close() {
        // The caller may have rebound READ for a second blit. Restore the selector on its own FBO.
        int bound = readTarget();
        try {
            if (previous != color) {
                if (bound != draw) bind(draw);
                bound = draw;
                GL11.glReadBuffer(previous);
            }
        } finally {
            if (bound != read) bind(read);
        }
    }
}
