// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.miaovisonlite;

import java.nio.IntBuffer;

import net.minecraft.client.renderer.OpenGlHelper;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

/**
 * Draw a native layer against a copy of the current scene depth. Composite its color once without writing
 * scene depth or alpha. One instance per render target, within a MiaoVisonLiteRenderScope on the render thread.
 */
public class MiaoVisonLiteComposite implements AutoCloseable {

    private final MiaoVisonLiteSession<Void, Void> lite = new MiaoVisonLiteSession<>();
    private MiaoVisonLiteTarget layer;
    private IntBuffer viewport;
    private int destination = -1, width, height;
    private String failure = "";
    protected int priorGlError, copyGlError;
    protected long composites, depthCopies, inheritedGlErrors, depthCopyGlErrors;

    protected void beforeDepthCopy(int destination, int width, int height) {}

    protected void afterDepthCopy() {}

    protected void sampleLayer() {}

    protected void beforeComposite() {}

    protected void afterComposite() {}

    protected void reset() {}

    public static boolean supported() {
        return OpenGlHelper.isFramebufferEnabled() && MiaoVisonLiteTarget.supportsDepthCopy();
    }

    /** Full world and inset targets are both zero-origin, but have independent dimensions. */
    public boolean beginViewport() {
        if (viewport == null) viewport = BufferUtils.createIntBuffer(16);
        GL11.glGetInteger(GL11.GL_VIEWPORT, viewport);
        if (viewport.get(0) != 0 || viewport.get(1) != 0) return false;
        return begin(viewport.get(2), viewport.get(3));
    }

    public final boolean begin(int width, int height) {
        destination = -1;
        if (!supported() || width <= 0 || height <= 0) {
            failure = "Native composite requires framebuffer depth-copy support; preview unavailable";
            return false;
        }
        destination = GL11.glGetInteger(0x8ca6);
        // Retain an inherited error separately; never silently claim a depth copy succeeded through GL errors.
        priorGlError = GL11.glGetError();
        if (priorGlError != GL11.GL_NO_ERROR) {
            inheritedGlErrors++;
            failure = "Inherited GL error before native composite: " + priorGlError + "; preview unavailable";
            return false;
        }
        failure = "";
        this.width = width;
        this.height = height;
        boolean allocate = layer == null || !layer.sizeMatches(width, height);
        if (allocate) close();
        beforeDepthCopy(destination, width, height);
        if (allocate) {
            // Forge's Framebuffer uses getStencilBits() to choose DEPTH24 or DEPTH24_STENCIL8, exactly as
            // Minecraft's scene framebuffer does. A mod-replaced incompatible target fails the checked copy below.
            layer = lite.target(width, height);
            // Nearest filtering keeps the coverage mask and native texels exact at this 1:1 screen composite.
            layer.nearestFiltering();
        }
        layer.bind(false);
        if (!layer.complete()) {
            failure = "Native composite framebuffer is incomplete";
            bindDestination();
            return false;
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glDisable(GL11.GL_COLOR_LOGIC_OP);
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_LINE);
        GL11.glDisable(GL11.GL_POLYGON_OFFSET_POINT);
        GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_FILL);
        GL11.glColorMask(true, true, true, true);
        GL11.glDepthMask(true);
        GL11.glClearColor(0, 0, 0, 0);
        GL11.glClearDepth(1);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        layer.copyDepthFrom(destination);
        copyGlError = GL11.glGetError();
        if (copyGlError != GL11.GL_NO_ERROR) {
            depthCopyGlErrors++;
            failure = "Native composite depth-copy GL error: " + copyGlError + "; preview unavailable";
            bindDestination();
            return false;
        }
        depthCopies++;
        layer.bind(false);
        afterDepthCopy();
        return true;
    }

    /** The nearest solid fragments own depth only inside this layer. Native glass preserves its own opacity. */
    public static void nativePass(int pass) {
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glAlphaFunc(GL11.GL_GREATER, .01f);
        GL11.glDepthMask(pass == 0);
        // Store premultiplied RGBA for both passes. Solid fragments replace the old surface.
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendEquation(GL14.GL_FUNC_ADD);
        int behind = pass == 0 ? GL11.GL_ZERO : GL11.GL_ONE_MINUS_SRC_ALPHA;
        GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, behind, GL11.GL_ONE, behind);
    }

    public final void composite(MiaoVisonLiteRenderScope scope, float opacity) {
        composite(scope, opacity, 1, 1, 1);
    }

    protected final void composite(MiaoVisonLiteRenderScope scope, float opacity, float red, float green, float blue) {
        sampleLayer();
        bindDestination();
        GL11.glReadBuffer(destination == 0 ? GL11.GL_BACK : 0x8ce0);
        beforeComposite();
        scope.useProgram(0);
        scope.cleanTextureUnits();
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        try {
            GL11.glViewport(0, 0, width, height);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_DITHER);
            GL11.glDisable(GL11.GL_COLOR_LOGIC_OP);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_LINE);
            GL11.glDisable(GL11.GL_POLYGON_OFFSET_POINT);
            GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_FILL);
            for (int plane = 0; plane < 6; plane++) GL11.glDisable(GL11.GL_CLIP_PLANE0 + plane);
            // Keep the real scene's alpha too; only the temporary layer needs native alpha writes.
            GL11.glColorMask(true, true, true, false);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL14.glBlendEquation(GL14.GL_FUNC_ADD);
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            layer.bindColorTexture();
            GL11.glColor4f(red * opacity, green * opacity, blue * opacity, opacity);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0, 0);
            GL11.glVertex2f(-1, -1);
            GL11.glTexCoord2f(1, 0);
            GL11.glVertex2f(1, -1);
            GL11.glTexCoord2f(1, 1);
            GL11.glVertex2f(1, 1);
            GL11.glTexCoord2f(0, 1);
            GL11.glVertex2f(-1, 1);
            GL11.glEnd();
            composites++;
            afterComposite();
        } finally {
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
        }
    }

    public final String failure() {
        return failure;
    }

    public final void bindDestination() {
        if (destination >= 0) OpenGlHelper.func_153171_g(GL30.GL_FRAMEBUFFER, destination);
    }

    @Override
    public final void close() {
        if (layer == null) {
            reset();
            return;
        }
        try (MiaoVisonLiteRenderScope ignored = MiaoVisonLiteRenderScope.enter()) {
            // Vanilla deletion unbinds the active texture and framebuffer; cancellation must not leak those changes.
            lite.releaseTarget();
        } finally {
            layer = null;
            reset();
        }
    }

}
