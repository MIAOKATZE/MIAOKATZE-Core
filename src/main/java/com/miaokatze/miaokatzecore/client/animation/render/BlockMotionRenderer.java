// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.animation.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.client.render.GlScope;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Short-lived copies of the local terrain, batched once per world pass. Begin before translating the view by the
 * render origin. Always call end in a finally block. A culled or empty pass does not touch the GL or tessellator.
 */
@SideOnly(Side.CLIENT)
public final class BlockMotionRenderer {

    // Corner bits are X, Z, Y. Faces follow the native down/up/north/south/west/east icon order.
    private static final int[] CORNERS = { 0, 1, 3, 2, 4, 6, 7, 5, 0, 4, 5, 1, 2, 3, 7, 6, 0, 2, 6, 4, 1, 5, 7, 3 };
    private final double[] vertices = new double[8 * 3];
    private final VertexSink sink = this::write;
    private Minecraft client;
    private float partial;
    private double ox, oy, oz, eyeX, eyeY, eyeZ;
    private int budget, used;
    private GlScope state;
    private Tessellator buffer;

    public void begin(Minecraft client, float partialTicks, double x, double y, double z, int vertexBudget) {
        if (this.client != null) throw new IllegalStateException("Already in a block motion pass");
        this.client = client;
        partial = partialTicks;
        ox = x;
        oy = y;
        oz = z;
        eyeX = x + ActiveRenderInfo.objectX;
        eyeY = y + ActiveRenderInfo.objectY;
        eyeZ = z + ActiveRenderInfo.objectZ;
        budget = vertexBudget;
        used = 0;
    }

    /** Reject a whole rigid body if its last part cannot fit. Never split a step between two frames. */
    public boolean add(BlockMotionSample sample, double lift, double tiltDegrees, double dx, double dz) {
        if (client == null) throw new IllegalStateException("Call begin before adding a block");
        int cost = sample.boxCount() * CORNERS.length;
        if (cost > budget - used || !(lift >= .002)) return false;
        double scale = distanceScale(sample.distanceSquared(eyeX, eyeY, eyeZ));
        if (lift * scale < .002 || !sample.motion.sample(lift * scale, tiltDegrees * scale, dx, dz)) return false;
        if (buffer == null) startBatch();
        buffer.setBrightness(sample.packedLight);
        for (int i = 0; i < sample.boxCount(); i++) emitBox(sample, sample.box(i), sink);
        used += cost;
        return true;
    }

    // Fade displacement instead of alpha. The terrain stays opaque even directly under the camera.
    static double distanceScale(double squared) {
        if (!(squared > 1.45 * 1.45 && squared < 48 * 48)) return 0;
        if (squared >= 2.9 * 2.9 && squared <= 40 * 40) return 1;
        double d = Math.sqrt(squared);
        return d < 2.9 ? (d - 1.45) / 1.45 : (48 - d) / 8;
    }

    private void startBatch() {
        state = new GlScope();
        client.entityRenderer.enableLightmap(partial);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glAlphaFunc(GL11.GL_GREATER, .1F);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDepthMask(true);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        client.getTextureManager()
            .bindTexture(TextureMap.locationBlocksTexture);
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        buffer = tess;
    }

    /** Flush once and return the number of vertices charged to the caller. */
    public int end() {
        try {
            if (buffer != null) buffer.draw();
            return used;
        } finally {
            buffer = null;
            try {
                if (state != null) {
                    try {
                        client.entityRenderer.disableLightmap(partial);
                    } finally {
                        state.close();
                    }
                }
            } finally {
                state = null;
                client = null;
            }
        }
    }

    interface VertexSink {

        void vertex(double x, double y, double z, float u, float v, int color, float shade);
    }

    private void write(double x, double y, double z, float u, float v, int color, float shade) {
        float k = shade / 255;
        buffer.setColorOpaque_F((color >> 16 & 255) * k, (color >> 8 & 255) * k, (color & 255) * k);
        buffer.addVertexWithUV(x - ox, y - oy, z - oz, u, v);
    }

    void emitBox(BlockMotionSample sample, AxisAlignedBB box, VertexSink out) {
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? box.minX : box.maxX;
            double z = (i & 2) == 0 ? box.minZ : box.maxZ;
            double y = (i & 4) == 0 ? box.minY : box.maxY;
            sample.motion.transform(x, y, z, vertices, i * 3);
        }
        // Sample UVs in the original cell, before the transform. A half step uses half of its side texture.
        for (int face = 0; face < 6; face++) {
            IIcon icon = sample.icon(face);
            for (int i = face * 4; i < face * 4 + 4; i++) {
                int corner = CORNERS[i];
                double x = ((corner & 1) == 0 ? box.minX : box.maxX) - sample.x;
                double z = ((corner & 2) == 0 ? box.minZ : box.maxZ) - sample.z;
                double y = ((corner & 4) == 0 ? box.minY : box.maxY) - sample.y;
                double u = face >= 4 ? z : x;
                if (face == 2 || face == 5) u = 1 - u;
                double v = face <= 1 ? z : 1 - y;
                float shade = face == 0 ? .4F : face == 1 ? 1F : (face < 4 ? .8F : .66F) * (.53F + .47F * (float) y);
                int start = corner * 3;
                out.vertex(
                    vertices[start],
                    vertices[start + 1],
                    vertices[start + 2],
                    icon.getInterpolatedU(u * 16),
                    icon.getInterpolatedV(v * 16),
                    sample.color,
                    shade);
            }
        }
    }
}
