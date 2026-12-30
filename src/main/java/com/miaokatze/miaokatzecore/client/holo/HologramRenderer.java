// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.holo;

import java.nio.FloatBuffer;
import java.util.Collection;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.culling.Frustrum;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraftforge.client.event.MouseEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.client.camera.WorldCameras;
import com.miaokatze.miaokatzecore.client.render.MatrixAttributeScope;
import com.miaokatze.miaokatzecore.holo.HoloView;
import com.miaokatze.miaokatzecore.holo.Holograms;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/** Client-only world labels. No entities, tile entities, polling tasks or chunk requests. */
public final class HologramRenderer {

    private static final int MASK = GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
        | GL11.GL_DEPTH_BUFFER_BIT
        | GL11.GL_CURRENT_BIT
        | GL11.GL_TEXTURE_BIT;

    private static HologramRenderer instance;
    private final Map<HoloView, HoloRows> layouts = new WeakHashMap<>();
    private final FloatBuffer model = BufferUtils.createFloatBuffer(16);
    private FontRenderer measured;
    private boolean unicode;
    private HoloView target;
    private double hit;

    private HologramRenderer() {}

    public static void install() {
        if (instance != null) return;
        instance = new HologramRenderer();
        MinecraftForge.EVENT_BUS.register(instance);
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.getResourceManager() instanceof IReloadableResourceManager) {
            ((IReloadableResourceManager) mc.getResourceManager()).registerReloadListener(manager -> instance.clear());
        }
    }

    private void clear() {
        target = null;
        measured = null;
        layouts.clear();
    }

    @SubscribeEvent
    public void unload(WorldEvent.Unload event) {
        if (event.world.isRemote) clear();
    }

    /** Draw the same rows in the editor, without publishing the draft or creating click targets in the world. */
    public static void preview(HoloView view, int centerX, int bottomY, int maxWidth, int maxHeight) {
        if (instance == null || view == null || maxWidth <= 0 || maxHeight <= 0) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null) return;
        FontRenderer font = mc.fontRenderer;
        HoloRows rows = instance.layout(view, font);
        double scale = Math.min(maxWidth / (2.0 * HoloLayout.EDGE), maxHeight / (double) rows.height(view));
        try (MatrixAttributeScope ignored = new MatrixAttributeScope(MASK)) {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glTranslated(centerX, bottomY - scale * HoloLayout.STEP / 2, 0);
            GL11.glScaled(scale, scale, 1);
            rows.draw(view, font, System.currentTimeMillis(), mc.theWorld.getWorldTime(), 0);
        }
    }

    private HoloRows layout(HoloView view, FontRenderer font) {
        if (font != measured || unicode != font.getUnicodeFlag()) {
            layouts.clear();
            measured = font;
            unicode = font.getUnicodeFlag();
        }
        HoloRows rows = layouts.get(view);
        if (rows == null) {
            rows = new HoloRows(view, font);
            layouts.put(view, rows);
        }
        return rows;
    }

    @SubscribeEvent
    public void render(RenderWorldLastEvent event) {
        target = null;
        Collection<HoloView> views = Holograms.visible();
        if (views.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null || mc.renderViewEntity == null || mc.gameSettings.hideGUI)
            return;
        FontRenderer font = mc.fontRenderer;
        long now = System.currentTimeMillis();
        long ticks = mc.theWorld.getWorldTime();
        Frustrum frustum = null;
        for (HoloView view : views) {
            if (mc.thePlayer.dimension != view.dimension) continue;
            double dx = view.x - RenderManager.renderPosX, dy = view.y - RenderManager.renderPosY,
                dz = view.z - RenderManager.renderPosZ;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (distanceSq > view.range * (double) view.range) continue;
            if (frustum == null) frustum = new Frustrum();
            // Bound all orientations and the extra component rows. Coordinates are relative to the render origin.
            double radius = (HoloLayout.EDGE + (view.lines.size() + 2) * HoloLayout.STEP) * HoloLayout.SCALE;
            if (!frustum.isBoxInFrustum(dx - radius, dy - radius, dz - radius, dx + radius, dy + radius, dz + radius))
                continue;
            HoloRows rows = layout(view, font);
            try (MatrixAttributeScope ignored = new MatrixAttributeScope(MASK)) {
                GL11.glEnable(GL11.GL_DEPTH_TEST);
                GL11.glDepthMask(false);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDisable(GL11.GL_CULL_FACE);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glTranslated(dx, dy, dz);
                GL11.glRotatef(-RenderManager.instance.playerViewY, 0, 1, 0);
                GL11.glRotatef(RenderManager.instance.playerViewX, 1, 0, 0);
                GL11.glScaled(-HoloLayout.SCALE, -HoloLayout.SCALE, HoloLayout.SCALE);
                int hover = 0;
                if (rows.voteEdge() != 0 && distanceSq <= 36 && canVote(mc)) {
                    GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, model);
                    double candidate = HoloLayout.pick(model, rows.voteEdge());
                    if (candidate != 0 && (target == null || Math.abs(candidate) < Math.abs(hit))) {
                        target = view;
                        hit = candidate;
                        hover = candidate < 0 ? -1 : 1;
                    }
                }
                rows.draw(view, font, now, ticks, hover);
            }
        }
    }

    private static boolean canVote(Minecraft mc) {
        return mc.theWorld != null && mc.thePlayer != null
            && mc.inGameHasFocus
            && mc.currentScreen == null
            && !mc.gameSettings.hideGUI
            && !mc.gameSettings.debugCamEnable
            && mc.gameSettings.thirdPersonView == 0
            && mc.renderViewEntity == mc.thePlayer
            && WorldCameras.currentOwnerId() == null
            && mc.thePlayer.isEntityAlive()
            && !mc.thePlayer.isPlayerSleeping()
            && mc.thePlayer.getHeldItem() == null
            && mc.thePlayer.isSneaking();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void vote(MouseEvent event) {
        if (target == null || !event.buttonstate || event.button != 1) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (!canVote(mc) || mc.thePlayer.dimension != target.dimension
            || !Holograms.visible()
                .contains(target))
            return;
        Vec3 eye = mc.thePlayer.getPosition(1);
        Vec3 anchor = Vec3.createVectorHelper(target.x, target.y, target.z);
        if (eye.distanceTo(anchor) > Math.min(6, target.range)) return;
        MovingObjectPosition selected = mc.objectMouseOver;
        if (selected != null && selected.typeOfHit != MovingObjectPosition.MovingObjectType.MISS
            && selected.hitVec != null
            && eye.distanceTo(selected.hitVec) <= Math.abs(hit)) return;
        // Vanilla block selection can stop short of the 6-block voting range. Check both the clicked
        // point and the center (the latter must also be visible to the server).
        Vec3 look = mc.thePlayer.getLook(1);
        double depth = Math.abs(hit);
        Vec3 point = eye.addVector(look.xCoord * depth, look.yCoord * depth, look.zCoord * depth);
        if (mc.theWorld.rayTraceBlocks(eye.addVector(0, 0, 0), point) != null
            || mc.theWorld.rayTraceBlocks(eye, anchor) != null) return;
        Holograms.vote(target, hit < 0);
        target = null;
        event.setCanceled(true);
    }
}
