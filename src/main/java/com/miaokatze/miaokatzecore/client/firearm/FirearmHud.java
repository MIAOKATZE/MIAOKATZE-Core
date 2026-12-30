// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.firearm;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.api.camera.ViewportCoordinates;
import com.miaokatze.miaokatzecore.client.camera.WorldCameras;
import com.miaokatze.miaokatzecore.client.camera.hud.MinimapBounds;
import com.miaokatze.miaokatzecore.client.render.GlScope;

/**
 * Render-thread readout. Keep one per changed receipt. A custom gun owns its overlay events:
 * call draw once per frame, then append hints, meters and cooldowns in the same viewport.
 * Direct-feed weapons show their inventory count without a fictitious magazine.
 */
public final class FirearmHud {

    private static final int WHITE = 0xfffbed, ORANGE = 0xffad39, RED = 0xff5549, GOLD = 0xffce67;
    private static final int SPAN = 158;
    private final String weapon, mode, ammo, speed, stock;
    private String loaded, reserve;
    private Icon silhouette, cartridge, supply;
    private boolean different;
    private int layout = -1, bullets;

    @FunctionalInterface
    public interface Icon {

        void draw(int x, int y, int width, int height);
    }

    /** Set custom readouts such as an unlimited reserve, remaining fuel or charging units. */
    public FirearmHud counts(String loaded, String reserve) {
        this.loaded = loaded;
        this.reserve = reserve;
        return this;
    }

    /** Combined (0), classic (1), tactical (2). Optional icons use HUD-local coordinates. */
    public FirearmHud layout(int layout, int bullets, Icon silhouette, Icon magazine, Icon reserve, boolean different) {
        if (layout < 0 || layout > 2) throw new IllegalArgumentException("layout");
        this.layout = layout;
        this.bullets = Math.min(4, Math.max(1, bullets));
        this.silhouette = silhouette;
        this.cartridge = magazine;
        this.supply = reserve;
        this.different = different;
        return this;
    }

    private final int capacity, magazine, spare;
    private final boolean direct;
    private int width, height, row;
    private FontRenderer font;
    private float scale;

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

    /** Pass the age of an acknowledged hit in ticks. Flag bits are hit, critical and expanding. */
    public static void hit(int x, int y, float ageTicks, int flags) {
        if (flags == 0 || !(ageTicks >= 0 && ageTicks < 6)) return;
        float age = ageTicks / 6;
        int offset = 4 + ((flags & 4) == 0 ? 0 : Math.round(4 * age));
        try (GlScope scope = new GlScope()) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            for (int edge = 1; edge >= 0; edge--) {
                t.setColorRGBA_I(
                    edge == 1 ? 0x101212 : (flags & 2) != 0 ? RED : WHITE,
                    Math.round((edge == 1 ? 160 : 255) * (1 - age)));
                for (int i = offset; i < offset + 4; i++) {
                    for (int dx = -1; dx <= 1; dx += 2)
                        for (int dy = -1; dy <= 1; dy += 2) quad(t, x + dx * i, y + dy * i, 1, 1, edge);
                }
            }
            t.draw();
        }
    }

    /** One timer per independent count. Further shots within a band never extend a warning. */
    public static final class Warning {

        public static final int DURATION = 30;
        private int band;
        private long start;

        public void update(long tick, int count, int threshold) {
            int next = count > threshold ? 0 : count == 0 ? 2 : 1;
            if (band != next || tick < start) start = tick;
            band = next;
        }

        public float age(long tick, float partial) {
            return band == 0 || tick < start ? Float.POSITIVE_INFINITY : tick - start + partial;
        }

        public void clear() {
            band = 0;
        }
    }

    public static void alert(int x, int y, int radius, float ageTicks, String label, String key, int rgb) {
        alert(x, y, radius, ageTicks, label, key, rgb, 0);
    }

    /** Advance age from the warning transition, even when the triggering condition persists. */
    public static void alert(int x, int y, int radius, float ageTicks, String label, String key, int rgb, int row) {
        if (!(ageTicks >= 0 && ageTicks < Warning.DURATION) || label.isEmpty()) return;
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        int w = font.getStringWidth(label) + 12 + (key.isEmpty() ? 0 : font.getStringWidth(key) + 9);
        int offset = Math.max(20, radius + 9);
        if (x - offset < 56) offset = 20;
        float scale = Math.min(1, Math.max(1, x - offset - 3) / (float) w);
        try (GlScope scope = new GlScope()) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glTranslatef(x + offset, y - 23 - row * 15, 0);
            GL11.glScalef(scale, scale, 1);
            Gui.drawRect(0, 0, w, 13, 0xc0121416);
            Gui.drawRect(0, 0, 2, 13, rgb | 0xff000000);
            font.drawStringWithShadow(label, 7, 3, rgb);
            if (!key.isEmpty()) {
                int pos = w - font.getStringWidth(key) - 6;
                Gui.drawRect(pos - 2, 1, w - 3, 12, 0xfff1ead7);
                font.drawString(key, pos, 3, 0x242424);
            }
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

    /** GUI pixels from the bottom to the ammo bar origin. Keep the target tooltip lane clear even between targets. */
    public static int bottomInset(int width) {
        return width < 450 ? 58 : 64;
    }

    private static final class MapArea {

        static final MinimapBounds BOUNDS = new MinimapBounds();
    }

    static float panelScale(int width, int height, ViewportCoordinates map) {
        float base = width < 450 ? .8f : 1;
        if (map == null || map.x() + map.width() <= width - 11 - SPAN * base || map.y() >= height - bottomInset(width))
            return base;
        // Reserve the tallest layout and three status rows even when idle. Reloading must not resize the readout.
        double room = height - bottomInset(width) - map.y() - map.height() - 4;
        return Math.max(.6f, Math.min(base, (float) (room / 133)));
    }

    private GlScope begin() {
        if (font == null) throw new IllegalStateException("Call draw first");
        GlScope scope = new GlScope();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glTranslatef(width - 11, height - bottomInset(width), 0);
        if (scale != 1) GL11.glScalef(scale, scale, 1);
        return scope;
    }

    /** Append meters to a provider's custom supply panel, measured from its bottom edge. */
    public void supply(Minecraft mc, int width, int height, int offset) {
        this.width = width;
        this.height = height;
        font = mc.fontRenderer;
        scale = width < 450 ? .8f : 1;
        row = -offset;
    }

    public void draw(Minecraft mc, int width, int height, boolean overheated) {
        supply(mc, width, height, 91);
        scale = panelScale(width, height, MapArea.BOUNDS.sample(width, height));
        int color = overheated ? RED : tint(magazine, capacity / 5);
        int stockColor = tint(spare, capacity);
        try (GlScope scope = begin()) {
            if (layout >= 0 && !direct) {
                drawLayout(color, reserve.equals("∞") ? WHITE : stockColor);
                return;
            }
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

    public static boolean visible(Minecraft mc) {
        return mc.theWorld != null && mc.thePlayer != null
            && mc.currentScreen == null
            && !mc.gameSettings.hideGUI
            && mc.gameSettings.thirdPersonView == 0
            && !mc.gameSettings.debugCamEnable
            && !mc.thePlayer.isPlayerSleeping()
            && mc.renderViewEntity == mc.thePlayer
            && WorldCameras.currentOwnerId() == null;
    }

    private void drawLayout(int color, int stockColor) {
        boolean details = layout != 1;
        row = layout == 0 ? -103 : -75;
        int end = details ? 0 : -Math.min(53, Math.max(28, Math.round(font.getStringWidth(mode) * 1.25f) + 7));
        int icon = cartridge == null && supply == null ? 0 : 13;
        int span = 132 + 2 * icon;
        int sep = end - 37 - icon;
        if (layout != 2 && silhouette != null) {
            int top = details ? -87 : -58;
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(.06f, .06f, .08f, .76f);
            silhouette.draw(-75, top + 1, 76, 23);
            GL11.glColor4f(1, 1, 1, 1);
            silhouette.draw(-76, top, 76, 23);
        }
        if (details) {
            int available = span + sep - 44 - icon;
            text(weapon, -span, -59, span, WHITE, 1, true);
            Gui.drawRect(-span, -48, 0, -47, 0xd0fffbea);
            Gui.drawRect(-span, -48, 24 - span, -47, 0xffffce67);
            text(ammo, -span, -43, span, GOLD, 1.1f, false);
            text(speed, -span, -28, available, WHITE, 1, false);
            text(mode, -span, -15, available, WHITE, 1.25f, false);
            text(stock, end - 36, -31, 36, stockColor, 1, true);
        } else {
            text(mode, end + 7, -16, -end - 7, WHITE, 1.25f, true);
            for (int i = 0; i < bullets; i++) {
                int u = -3 - i * 4;
                Gui.drawRect(u, -29, u + 2, -23, 0xffffce67);
                Gui.drawRect(u, -22, u + 2, -21, 0xffffce67);
            }
        }
        float scale = reserve.equals("∞") ? 1.85f : 1.6f;
        text(reserve, end - 32, -19, 32, stockColor, scale, true);
        Gui.drawRect(sep, -29, sep + 1, -6, 0xbaffffef);
        text(loaded, sep - 40, -26, 36, color, 2.5f, true);
        if (cartridge != null)
            cartridge.draw(sep - 4 - Math.min(36, Math.round(font.getStringWidth(loaded) * 2.5f)) - icon, -21, 12, 12);
        if (supply != null) {
            int x = end - Math.min(32, Math.round(font.getStringWidth(reserve) * scale)) - icon;
            supply.draw(x, -19, 12, 12);
            if (different) Gui.drawRect(x, -7, x + 12, -6, 0xffffce67);
        }
        rounds(-span, 0, span, capacity, magazine, color);
    }

    public void heat(String label, float progress, boolean locked) {
        meter(label, progress, locked ? RED : ORANGE);
    }

    public void charge(String label, float progress) {
        meter(label, progress, 0x77ccff);
    }

    public void reload(String label, float progress) {
        meter(label, progress, GOLD);
    }

    public void cooldown(float progress) {
        bar(-5, progress, GOLD);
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
