// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.ui.hud;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;

import org.lwjgl.opengl.GL11;

import com.miaokatze.miaokatzecore.api.camera.ViewportCoordinates;
import com.miaokatze.miaokatzecore.api.ui.component.UiRect;
import com.miaokatze.miaokatzecore.api.ui.hud.MiaoTopHUD;
import com.miaokatze.miaokatzecore.api.ui.hud.MiaoTopHUD.Card;
import com.miaokatze.miaokatzecore.api.ui.hud.TopHudLayout;
import com.miaokatze.miaokatzecore.client.camera.hud.MinimapBounds;
import com.miaokatze.miaokatzecore.client.render.GlScope;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** One world pass after optional overlays have reported their real extents. All rectangles are scaled GUI pixels. */
public final class MinecraftTopHudRenderer implements MiaoTopHUD.Painter {

    private static final MinecraftTopHudRenderer INSTANCE = new MinecraftTopHudRenderer();
    private final MinimapBounds map = new MinimapBounds();
    private final List<UiRect> previous = new ArrayList<>();
    private Card content;
    private UiRect area;
    private FontRenderer font;
    private TopHudLayout cached;
    private Object world;
    private UiRect viewport;
    private int screenWidth, screenHeight, guiScale;
    private int scaledWidth, scaledHeight;
    private ViewportCoordinates mapBounds;
    private UiRect minimap;

    private MinecraftTopHudRenderer() {}

    public static void install() {
        FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
    }

    public static void invalidate() {
        INSTANCE.content = null;
        INSTANCE.viewport = null;
        INSTANCE.cached = null;
        INSTANCE.previous.clear();
        MiaoTopHUD.reset(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void start(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Object current = Minecraft.getMinecraft().theWorld;
        if (world != current) {
            world = current;
            invalidate();
        } else MiaoTopHUD.reset(false);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void finish(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        MiaoTopHUD.finishFrame(
            mc.theWorld != null && world == mc.theWorld && mc.thePlayer != null && !mc.gameSettings.hideGUI,
            mc.currentScreen == null,
            this);
    }

    @Override
    public TopHudLayout draw(Card card, List<UiRect> reserved) {
        Minecraft mc = Minecraft.getMinecraft();
        if (viewport == null || screenWidth != mc.displayWidth
            || screenHeight != mc.displayHeight
            || guiScale != mc.gameSettings.guiScale) {
            screenWidth = mc.displayWidth;
            screenHeight = mc.displayHeight;
            guiScale = mc.gameSettings.guiScale;
            ScaledResolution screen = new ScaledResolution(mc, screenWidth, screenHeight);
            int w = scaledWidth = screen.getScaledWidth(), h = scaledHeight = screen.getScaledHeight();
            viewport = new UiRect(4, 8, Math.max(0, w - 8), Math.max(0, h / 3 - 8));
            content = null;
        }
        ViewportCoordinates bounds = map.sample(scaledWidth, scaledHeight);
        if (mapBounds != bounds) {
            mapBounds = bounds;
            minimap = bounds == null ? null : new UiRect(bounds.x(), bounds.y(), bounds.width(), bounds.height());
        }
        MiaoTopHUD.reserve(minimap);
        return paint(mc.fontRenderer, card, viewport, reserved);
    }

    /** Card on an exclusive, possibly transformed GUI canvas. The supplied viewport includes its own margins. */
    public static UiRect draw(FontRenderer font, Card card, UiRect viewport, UiRect... reserved) {
        TopHudLayout layout = INSTANCE.paint(font, card, viewport, Arrays.asList(reserved));
        return layout == null ? null : layout.bounds;
    }

    private static boolean same(UiRect a, UiRect b) {
        return a == b
            || a != null && b != null && a.x == b.x && a.y == b.y && a.width == b.width && a.height == b.height;
    }

    private boolean unchanged(List<UiRect> reserved) {
        if (previous.size() != reserved.size()) return false;
        for (int i = 0; i < previous.size(); i++) if (!same(previous.get(i), reserved.get(i))) return false;
        return true;
    }

    private TopHudLayout paint(FontRenderer next, Card card, UiRect region, List<UiRect> reserved) {
        if (font != next || !same(area, region) || !card.sameContent(content) || !unchanged(reserved)) {
            font = next;
            content = card;
            area = region;
            previous.clear();
            previous.addAll(reserved);
            cached = TopHudLayout.place(card, font::getStringWidth, region, previous);
        }
        TopHudLayout l = cached;
        if (l == null) return null;
        try (GlScope scope = new GlScope()) {
            GL11.glTranslated(l.bounds.x, l.bounds.y, 0);
            GL11.glScaled(l.scale, l.scale, 1);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Gui.drawRect(0, 0, l.width, l.height, 0x99000000);
            for (int i = 0; i < l.rows.length; i++)
                font.drawStringWithShadow(l.rows[i], (l.width - l.widths[i]) / 2, 4 + 11 * i, 0xFFFFFF);
            if (card.progress() >= 0) {
                Gui.drawRect(8, l.height - 5, l.width - 8, l.height - 3, 0x66555555);
                Gui.drawRect(8, l.height - 5, 8 + (int) ((l.width - 16) * card.progress()), l.height - 3, 0xFF55FFFF);
            }
        }
        return l;
    }
}
