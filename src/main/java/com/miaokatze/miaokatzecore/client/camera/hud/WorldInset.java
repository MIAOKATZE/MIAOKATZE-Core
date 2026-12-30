// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
package com.miaokatze.miaokatzecore.client.camera.hud;

import java.nio.DoubleBuffer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteRenderScope;
import com.miaokatze.miaokatzecore.client.miaovisonlite.MiaoVisonLiteTarget;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Client-only orthographic view. The primary viewport, renderViewEntity and input owner never change. */
public final class WorldInset implements AutoCloseable {

    private final InsetTerrain terrain = new InsetTerrain();
    private final DoubleBuffer plane = BufferUtils.createDoubleBuffer(4);
    private int width, height;
    private MiaoVisonLiteTarget target;
    private boolean listening, failed, changed, presented;
    private long last, frames, entityStamp, sampledTick = Long.MIN_VALUE;
    private long sceneChanges, terrainChanges, viewChanges;
    private double cx, cy, cz, span, azimuth, elevation, cut;

    public WorldInset(int width, int height) {
        resize(width, height);
    }

    /** Keep the world lease and resident geometry when the HUD or framebuffer changes size. */
    public void resize(int width, int height) {
        if (width <= 0 || height <= 0 || width > 1024 || height > 1024) throw new IllegalArgumentException();
        if (this.width == width && this.height == height) return;
        changed = true;
        presented = false;
        this.width = width;
        this.height = height;
    }

    public boolean ready() {
        return presented && !failed;
    }

    public boolean available() {
        return !failed && OpenGlHelper.isFramebufferEnabled();
    }

    public int sections() {
        return terrain.loaded();
    }

    public int sharedSections() {
        return terrain.sharedSections();
    }

    public long sharedDraws() {
        return terrain.sharedDraws;
    }

    public int failedSections() {
        return terrain.failed();
    }

    public long frames() {
        return frames;
    }

    /** Counts invalidations separately from actual framebuffer submissions. */
    public long sceneChanges() {
        return sceneChanges;
    }

    public long terrainChanges() {
        return terrainChanges;
    }

    public long viewChanges() {
        return viewChanges;
    }

    public long initialSections() {
        return terrain.newSections;
    }

    public long tileChanges() {
        return terrain.tileChanges;
    }

    public long blockChanges() {
        return terrain.blockChanges;
    }

    public long lightingChanges() {
        return terrain.lightingChanges;
    }

    public boolean settled() {
        return ready() && !terrain.pending() && !changed;
    }

    @SubscribeEvent
    public void reload(TextureStitchEvent.Post event) {
        terrain.close();
        changed = true;
    }

    /** The callback draws in coordinates relative to the supplied centre. Yaw and elevation are in radians. */
    public boolean render(double x, double y, double z, double scale, double yaw, double pitch, double ceiling,
        float partial, boolean refresh, Runnable overlay) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!available() || mc.theWorld == null || mc.thePlayer == null || !(scale > 0)) return false;
        if (!listening) {
            MinecraftForge.EVENT_BUS.register(this);
            listening = true;
        }
        double halfX = width * .5 / scale, halfY = height * .5 / scale;
        long now = System.nanoTime();
        boolean moved = x != cx || y != cy
            || z != cz
            || span != halfX
            || yaw != azimuth
            || pitch != elevation
            || ceiling != cut
            || !presented;
        if (refresh || moved) {
            azimuth = yaw;
            elevation = pitch;
            cut = ceiling;
            viewChanges++;
            cx = x;
            cy = y;
            cz = z;
            span = halfX;
            changed = true;
        }
        double reach = Math.min(80, Math.max(20, halfX * 1.65));
        if (terrain.focus(mc.theWorld, x, y, z, (int) Math.ceil(reach)) || moved) {
            terrain.viewport(x, y, z, halfX, halfY, yaw, pitch, ceiling);
            changed = true;
        }
        boolean terrainUpdated = terrain.synchronize(!Double.isFinite(ceiling));
        if (terrainUpdated) {
            terrainChanges++;
            changed = true;
        }
        long tick = mc.theWorld.getTotalWorldTime();
        if (tick != sampledTick && (changed || now - last >= 100_000_000L)) {
            sampledTick = tick;
            long stamp = mc.theWorld.skylightSubtracted;
            for (Object e : mc.theWorld.loadedEntityList) {
                if (!(e instanceof EntityLivingBase)) continue;
                EntityLivingBase entity = (EntityLivingBase) e;
                if (entity.getDistanceSq(x, y, z) < reach * reach) {
                    stamp = 31 * stamp + entity.getEntityId();
                    stamp = 31 * stamp + Math.round(entity.posX * 32);
                    stamp = 31 * stamp + Math.round(entity.posY * 32);
                    stamp = 31 * stamp + Math.round(entity.posZ * 32);
                    stamp = 31 * stamp + (int) entity.rotationYaw;
                }
            }
            if (stamp != entityStamp) {
                sceneChanges++;
                changed = true;
            }
            entityStamp = stamp;
        }
        if (!changed && !terrain.pending()) return false;
        try (MiaoVisonLiteRenderScope scope = MiaoVisonLiteRenderScope.enter()) {
            scope.useProgram(0);
            scope.cleanTextureUnits();
            if (terrain.pending() && terrain.advance(mc)) {
                if (!terrainUpdated) terrainChanges++;
                changed = true;
            }
            // Coalesce streaming updates while the initial scene fills in. Never delay a camera gesture.
            if (!changed || !refresh && presented && terrain.pending() && now - last < 100_000_000L) return false;
            if (target == null || !target.sizeMatches(width, height)) {
                if (target != null) target.close();
                target = new MiaoVisonLiteTarget(width, height);
                target.nearestFiltering();
            }
            target.bind(true);
            if (!target.complete()) throw new IllegalStateException("Incomplete world camera framebuffer");
            GL11.glViewport(0, 0, width, height);
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glColorMask(true, true, true, true);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glClearDepth(1);
            net.minecraft.util.Vec3 sky = mc.theWorld.getSkyColor(mc.thePlayer, partial);
            GL11.glClearColor((float) sky.xCoord, (float) sky.yCoord, (float) sky.zCoord, 1);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            SceneInset.orthographic(halfX, halfY, InsetFrustum.viewDepth(halfX), yaw, pitch);
            if (Double.isFinite(ceiling)) {
                plane.clear();
                plane.put(0)
                    .put(-1)
                    .put(0)
                    .put(ceiling - y + .001)
                    .flip();
                GL11.glClipPlane(GL11.GL_CLIP_PLANE0, plane);
                GL11.glEnable(GL11.GL_CLIP_PLANE0);
            }
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glCullFace(GL11.GL_BACK);
            GL11.glFrontFace(GL11.GL_CCW);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, .1f);
            GL11.glShadeModel(GL11.GL_SMOOTH);
            GL11.glColor4f(1, 1, 1, 1);
            mc.entityRenderer.enableLightmap(partial);
            try {
                terrain.draw(x, y, z, 0, ceiling);
                drawLiving(mc, reach, partial);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glDepthMask(false);
                terrain.draw(x, y, z, 1, ceiling);
            } finally {
                mc.entityRenderer.disableLightmap(partial);
            }
            GL11.glDepthMask(true);
            GL11.glColor4f(1, 1, 1, 1);
            if (overlay != null) overlay.run();
            frames++;
            last = now;
            changed = false;
            presented = true;
            return true;
        } catch (RuntimeException | LinkageError failure) {
            failed = true;
            org.apache.logging.log4j.LogManager.getLogger("WorldInset")
                .warn("Cannot render inset camera", failure);
            return false;
        }
    }

    private void drawLiving(Minecraft mc, double reach, float partial) {
        try (MiaoVisonLiteRenderScope scope = MiaoVisonLiteRenderScope.enter()) {
            RenderHelper.enableStandardItemLighting();
            for (Object e : mc.theWorld.loadedEntityList) {
                if (!(e instanceof EntityLivingBase)) continue;
                EntityLivingBase entity = (EntityLivingBase) e;
                if (entity.isDead || entity.getDistanceSq(cx, cy, cz) >= reach * reach) continue;
                double x = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partial - cx;
                double y = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partial - cy;
                double z = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partial - cz;
                float yaw = entity.prevRotationYaw + (entity.rotationYaw - entity.prevRotationYaw) * partial;
                int light = entity.getBrightnessForRender(partial);
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, light & 65535, light >>> 16);
                GL11.glColor4f(1, 1, 1, 1);
                RenderManager.instance.renderEntityWithPosYaw(entity, x, y, z, yaw, partial);
            }
        }
    }

    private long presentations;

    /** Successful screen submissions, including cached frames. */
    public long presentations() {
        return presentations;
    }

    public void present(int x, int y, int w, int h) {
        if (!ready()) return;
        target.bindColorTexture();
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.addVertexWithUV(x, y + h, 0, 0, 0);
        t.addVertexWithUV(x + w, y + h, 0, 1, 0);
        t.addVertexWithUV(x + w, y, 0, 1, 1);
        t.addVertexWithUV(x, y, 0, 0, 1);
        t.draw();
        presentations++;
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
    }

    @Override
    public void close() {
        if (listening) MinecraftForge.EVENT_BUS.unregister(this);
        listening = false;
        terrain.close();
        if (target != null) target.close();
        target = null;
        presented = false;
    }
}
