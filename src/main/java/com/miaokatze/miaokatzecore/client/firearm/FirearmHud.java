// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.firearm;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.client.render.GlScope;

/**
 * Render-thread readout. Keep one per changed receipt. A custom gun owns its overlay events:
 * call draw once per frame, then append hints, meters and cooldowns in the same viewport.
 * Direct-feed weapons show their inventory count without a fictitious magazine.
 */
public final class FirearmHud {

    private static final int WHITE = 0xfffbed, ORANGE = 0xffad39, RED = 0xff5549, GOLD = 0xffce67;
    private static final int SPAN = 158;
    private final String weapon, mode, ammo, speed, stock, loaded, reserve;
    private final int capacity, magazine, spare;
    private final boolean direct;
    private int width, height, row;
    private FontRenderer font;

    public FirearmHud(String weapon, String mode, String ammo, String speed, String stock, int capacity, int loaded,
        int spare, boolean direct) {
        if (capacity < (direct ? 0 : 1) || loaded < 0 || spare < 0) throw new IllegalArgumentException("ammunition");
        this.weapon = weapon;
        this.mode = mode;
        this.ammo = ammo;
        this.speed = speed;
        this.stock = stock;
        this.capacity = capacity;
        this.magazine = loaded;
        this.spare = spare;
        this.direct = direct;
        this.loaded = Integer.toString(loaded);
        this.reserve = (direct ? "×" : "") + spare;
    }

    /** Age in ticks since the most recent paid shot. */
    public static int gap(float focus, float age) {
        return Math.round(2 + (3 + Math.max(0, 3 - Math.max(0, age))) * (1 - unit(focus)));
    }

    public static void crosshair(int x, int y, float focus, float age) {
        reticle(x, y, gap(focus, age), 4, 0xfffef1, true);
    }

    public static void reticle(int x, int y, int radius, int length, int tint, boolean center) {
        try (GlScope scope = new GlScope()) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            for (int edge = 1; edge >= 0; edge--) {
                t.setColorRGBA_I(edge == 1 ? 0x101212 : tint, edge == 1 ? 176 : 255);
                if (center) quad(t, x, y, 1, 1, edge);
                for (int side = -1; side <= 1; side += 2) {
                    int a = side < 0 ? 1 - radius - length : radius;
                    quad(t, x + a, y, length, 1, edge);
                    quad(t, x, y + a, 1, length, edge);
                }
            }
            t.draw();
        }
    }

    private static void quad(Tessellator t, int x, int y, int w, int h, int edge) {
        t.addVertex(x - edge, y + h + edge, 0);
        t.addVertex(x + w + edge, y + h + edge, 0);
        t.addVertex(x + w + edge, y - edge, 0);
        t.addVertex(x - edge, y - edge, 0);
    }

    static int segments(int limit, int magazine) {
        if (limit <= 0 || magazine <= 0) return 0;
        int count = Math.min(28, limit);
        return (int) Math.min(count, ((long) magazine * count + limit - 1) / limit);
    }

    public static void rounds(int x, int y, int span, int limit, int magazine, int color) {
        int count = Math.min(28, limit), filled = segments(limit, magazine);
        for (int i = 0; i < count; i++) {
            int a = x + span * i / count, b = x + span * (i + 1) / count - 1;
            Gui.drawRect(a, y, b, y + 4, 0xb0141414);
            Gui.drawRect(a, y, b, y + 3, i < filled ? 0xff000000 | color : 0x68d5cebc);
        }
    }

    private static int tint(int count, int threshold) {
        return count > threshold ? WHITE : count == 0 ? RED : ORANGE;
    }

    private GlScope begin() {
        if (font == null) throw new IllegalStateException("Call draw first");
        GlScope scope = new GlScope();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glTranslatef(width - 11, height - (width < 450 ? 49 : 13), 0);
        if (width < 450) GL11.glScalef(.8f, .8f, 1);
        return scope;
    }

    public void draw(Minecraft mc, int width, int height, boolean overheated) {
        this.width = width;
        this.height = height;
        font = mc.fontRenderer;
        row = -91;
        int color = overheated ? RED : tint(magazine, capacity / 5);
        int stockColor = tint(spare, capacity);
        try (GlScope scope = begin()) {
            IIcon icon = mc.thePlayer.getHeldItem()
                .getIconIndex();
            if (icon != null) {
                mc.getTextureManager()
                    .bindTexture(TextureMap.locationItemsTexture);
                GL11.glColor4f(1, 1, 1, 1);
                mc.ingameGUI.drawTexturedModelRectFromIcon(-SPAN, -76, icon, 16, 16);
            }
            text(weapon, -138, -71, 138, WHITE, 1, true);
            Gui.drawRect(-SPAN, -59, 0, -58, 0xd0fffbea);
            Gui.drawRect(-SPAN, -59, 24 - SPAN, -58, 0xffffce67);
            text(ammo, -SPAN, -54, SPAN, GOLD, 1.1f, false);
            text(mode, -SPAN, -40, direct ? SPAN : 114, WHITE, 1.15f, false);
            if (direct) {
                text(reserve, -58, -29, 58, stockColor, 2, true);
            } else {
                text(stock, -40, -37, 40, stockColor, 1, true);
                text(reserve, -40, -20, 40, stockColor, 1.6f, true);
                Gui.drawRect(-44, -30, -43, -6, 0xbaffffef);
                text(loaded, -84, -27, 36, color, 2.5f, true);
                rounds(-SPAN, 0, SPAN, capacity, magazine, color);
            }
            text(speed, -SPAN, -19, 70, WHITE, 1, false);
        }
    }

    public void hint(String label) {
        try (GlScope scope = begin()) {
            text(label, -SPAN, row, SPAN, tint(magazine, capacity / 5), 1, true);
            row -= 15;
        }
    }

    public void detail(String label, int rgb) {
        try (GlScope scope = begin()) {
            text(label, -SPAN, -19, 100, rgb, 1, false);
        }
    }

    public void meter(String label, float progress, int rgb) {
        try (GlScope scope = begin()) {
            text(label + " " + Math.round(unit(progress) * 100) + "%", -SPAN, row, SPAN, rgb, 1, false);
            fill(row + 10, progress, rgb);
            row -= 15;
        }
    }

    public void bar(int y, float progress, int rgb) {
        try (GlScope scope = begin()) {
            fill(y, progress, rgb);
        }
    }

    private static float unit(float f) {
        return f > 0 ? Math.min(1, f) : 0;
    }

    private static void fill(int y, float value, int color) {
        Gui.drawRect(-SPAN, y, 0, y + 2, 0xff333333);
        Gui.drawRect(-SPAN, y, Math.round(SPAN * (unit(value) - 1)), y + 2, 0xff000000 | color);
    }

    private void text(String label, int x, int y, int available, int color, float scale, boolean right) {
        if (label.isEmpty()) return;
        int pixels = font.getStringWidth(label);
        scale = Math.min(scale, (float) available / Math.max(1, pixels));
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(right ? x + available : x, y, 0);
            GL11.glScalef(scale, scale, 1);
            font.drawStringWithShadow(label, right ? -pixels : 0, 0, color);
        } finally {
            GL11.glPopMatrix();
        }
    }
}
