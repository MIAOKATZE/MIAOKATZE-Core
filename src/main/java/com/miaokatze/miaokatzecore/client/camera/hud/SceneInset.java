// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.hud;

import net.minecraft.client.renderer.OpenGlHelper;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.util.glu.GLU;

import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteRenderScope;
import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteTarget;

/**
 * One render-thread lease per independent HUD camera. Call render with a monotonic clock, then present
 * on every HUD frame. Use a stable revision during motion and change it for cuts or discontinuities.
 * The callback owns scene content and camera-relative coordinates, including any InsetSection leases.
 * Invalidate on resource reload, close on world exit. No world or entity references are retained.
 */
public final class SceneInset implements AutoCloseable {

    private final Schedule schedule = new Schedule();
    private MiaoVisonLiteTarget target;
    private long renders, presentations, hits, renderNanos;

    public long frames() {
        return renders;
    }

    public long presentations() {
        return presentations;
    }

    public long cacheHits() {
        return hits;
    }

    /** CPU submission time, excluding composition and GPU completion. */
    public long renderNanos() {
        return renderNanos;
    }

    public boolean ready() {
        return schedule.valid;
    }

    public void invalidate() {
        schedule.valid = false;
    }

    /**
     * The callback receives a cleared depth-backed target at (0,0). A static scene (fps=0) only
     * updates on invalidation, resize or revision change. Returns true only for a fresh submission.
     * A false return with ready() means the cached image can still be presented.
     */
    public boolean render(int width, int height, long nowNanos, int fps, long revision, Runnable scene) {
        if (width < 1 || height < 1 || width > 4096 || height > 4096 || fps < 0 || fps > 1000)
            throw new IllegalArgumentException("Invalid inset dimensions or cadence");
        if (!OpenGlHelper.isFramebufferEnabled()) {
            invalidate();
            return false;
        }
        boolean resize = target == null || !target.sizeMatches(width, height);
        if (!resize && !schedule.due(nowNanos, fps, revision)) {
            hits++;
            return false;
        }
        long start = System.nanoTime();
        boolean reset = resize || schedule.reset(nowNanos, fps, revision);
        invalidate();
        try (MiaoVisonLiteRenderScope scope = MiaoVisonLiteRenderScope.enter()) {
            scope.useProgram(0);
            scope.cleanTextureUnits();
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glColorMask(true, true, true, true);
            GL11.glDepthMask(true);
            if (resize) {
                close();
                target = new MiaoVisonLiteTarget(width, height);
                target.nearestFiltering();
                target.bindColorTexture();
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
            }
            target.bind(true);
            if (!target.complete()) throw new IllegalStateException("Incomplete inset framebuffer");
            GL11.glViewport(0, 0, width, height);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glClearDepth(1);
            GL11.glClearColor(0, 0, 0, 0);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            scene.run();
        }
        schedule.complete(nowNanos, fps, revision, reset);
        renderNanos += System.nanoTime() - start;
        renders++;
        return true;
    }

    /** Bottom-left framebuffer pixels. Leave the host's projection, depth buffer and viewport intact. */
    public boolean present(int x, int y, int width, int height) {
        if (!ready() || width <= 0 || height <= 0) return false;
        try (MiaoVisonLiteRenderScope scope = MiaoVisonLiteRenderScope.enter()) {
            scope.useProgram(0);
            scope.cleanTextureUnits();
            GL11.glViewport(x, y, width, height);
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(x, y, width, height);
            GL11.glColorMask(true, true, true, true);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glLoadIdentity();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glLoadIdentity();
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            target.bindColorTexture();
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glBegin(GL11.GL_QUADS);
            corner(0, 0);
            corner(1, 0);
            corner(1, 1);
            corner(0, 1);
            GL11.glEnd();
        }
        presentations++;
        return true;
    }

    private static void corner(int u, int v) {
        GL11.glTexCoord2f(u, v);
        GL11.glVertex2f(2 * u - 1, 2 * v - 1);
    }

    /** Relative to the camera eye. Supply focus minus eye, with world Y up. */
    public static void perspective(double dx, double dy, double dz, double fov, double aspect, double near,
        double far) {
        if (!(near > 0 && far > near && aspect > 0 && fov > 0 && fov < 180)
            || !Double.isFinite(dx + dy + dz + aspect + far)
            || dx == 0 && dy == 0 && dz == 0) throw new IllegalArgumentException("Invalid perspective camera");
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glLoadIdentity();
        GLU.gluPerspective((float) fov, (float) aspect, (float) near, (float) far);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glLoadIdentity();
        boolean vertical = dx == 0 && dz == 0;
        GLU.gluLookAt(0, 0, 0, (float) dx, (float) dy, (float) dz, 0, vertical ? 0 : 1, vertical ? 1 : 0);
    }

    /** Relative to the centre of the view. Angles in radians, matching WorldInset. */
    public static void orthographic(double halfX, double halfY, double depth, double yaw, double pitch) {
        if (!(halfX > 0 && halfY > 0 && depth > 0) || !Double.isFinite(halfX + halfY + depth + yaw + pitch))
            throw new IllegalArgumentException("Invalid orthographic camera");
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glLoadIdentity();
        GL11.glOrtho(-halfX, halfX, -halfY, halfY, -depth, depth);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glLoadIdentity();
        GL11.glRotated(Math.toDegrees(pitch), 1, 0, 0);
        GL11.glRotated(-Math.toDegrees(yaw), 0, 1, 0);
    }

    @Override
    public void close() {
        invalidate();
        if (target != null) target.close();
        target = null;
    }

    // Anchor deadlines to elapsed time, not the last HUD frame. E.g. 24 Hz on a 60 Hz host
    // alternates two and three frames. Skip missed samples rather than replaying a backlog.
    static final class Schedule {

        boolean valid;
        private int rate;
        private long key, last, deadline;

        boolean reset(long now, int fps, long revision) {
            return !valid || key != revision || fps != rate || now - last < 0;
        }

        boolean due(long now, int fps, long revision) {
            return reset(now, fps, revision) || fps > 0 && now - deadline >= 0;
        }

        void complete(long now, int fps, long revision, boolean reset) {
            valid = true;
            last = now;
            rate = fps;
            key = revision;
            if (fps == 0) return;
            long period = 1_000_000_000L / fps;
            deadline = now + period - (reset ? 0 : (now - deadline) % period);
        }
    }
}
