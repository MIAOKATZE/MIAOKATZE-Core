// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.render;

import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

/** Temporarily read color output zero of the current draw target. The caller owns draw bindings. */
public final class FramebufferRead implements AutoCloseable {

    private final boolean split, ext;
    private final int read, draw, previous, color;

    /** Returns null without changing state when there is no readable color output. */
    public static FramebufferRead open() {
        ContextCapabilities caps = GLContext.getCapabilities();
        boolean ext = !caps.OpenGL30 && !caps.GL_ARB_framebuffer_object;
        boolean split = !ext || caps.GL_EXT_framebuffer_blit;
        int draw = split || caps.GL_EXT_framebuffer_object ? GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) : 0;
        // Angelica may cache GL_DRAW_BUFFER as the window's GL_BACK even while drawing to an FBO.
        int color = GL11.glGetInteger(selector(caps.OpenGL20 || caps.GL_ARB_draw_buffers));
        if (!readable(draw, color)) return null;
        if (draw != 0) {
            int type = GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE;
            int object = ext ? EXTFramebufferObject.glGetFramebufferAttachmentParameteriEXT(
                split ? GL30.GL_DRAW_FRAMEBUFFER : GL30.GL_FRAMEBUFFER,
                color,
                type) : GL30.glGetFramebufferAttachmentParameteri(GL30.GL_DRAW_FRAMEBUFFER, color, type);
            if (object == GL11.GL_NONE) return null;
        }
        return new FramebufferRead(split, ext, draw, color);
    }

    static int selector(boolean indexed) {
        return indexed ? GL20.GL_DRAW_BUFFER0 : GL11.GL_DRAW_BUFFER;
    }

    static boolean readable(int draw, int color) {
        if (draw != 0) return color >= GL30.GL_COLOR_ATTACHMENT0 && color < GL30.GL_COLOR_ATTACHMENT0 + 32;
        return color >= GL11.GL_FRONT_LEFT && color <= GL11.GL_RIGHT;
    }

    private FramebufferRead(boolean split, boolean ext, int draw, int color) {
        this.split = split;
        this.ext = ext;
        this.draw = draw;
        this.color = color;
        read = split ? GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) : draw;
        if (read != draw) bind(draw);
        try {
            previous = GL11.glGetInteger(GL11.GL_READ_BUFFER);
            if (previous != color) GL11.glReadBuffer(color);
        } catch (RuntimeException | Error ex) {
            if (read != draw) bind(read);
            throw ex;
        }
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
        int bound = split ? GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) : draw;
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
