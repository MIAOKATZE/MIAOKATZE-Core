// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaoui.widget;

import net.minecraft.client.Minecraft;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.viewport.GuiContext;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.widget.Widget;
import com.miaokatze.miaoui.skin.UiSkin;

import codegt.mui2.v7.modules.V8ControlGlyphs;

/** Low-level tinted 12x12 pixel icon renderer, sculpted Neko ear silhouette helper and custom-draw canvas. */
public final class MiaoDraw {

    @FunctionalInterface
    public interface Painter {

        void paint(ModularGuiContext context, int width, int height, WidgetTheme theme);
    }

    public static final class Canvas extends Widget<Canvas> {

        private final Painter painter;

        public Canvas(Painter painter) {
            this.painter = painter;
        }

        @Override
        public boolean canClickThrough() {
            return true;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            painter.paint(context, getArea().width, getArea().height, widgetTheme.getTheme());
        }
    }

    private MiaoDraw() {}

    public static Canvas canvas(Painter painter) {
        return new Canvas(painter);
    }

    public static void drawTintedIcon(UiSkin skin, GuiContext context, String iconName, int x, int y, int size,
        int argb, WidgetTheme theme) {
        if (skin.isV8()) {
            UITexture glyph = V8ControlGlyphs.icon(iconName);
            if (glyph != null) {
                glyph.withColorOverride(argb)
                    .draw(context, x, y, size, size, theme);
                return;
            }
        }
        drawTintedIcon(context, iconName, x, y, size, argb, theme);
    }

    public static void drawTintedIcon(GuiContext context, String iconName, int x, int y, int size, int argb,
        WidgetTheme theme) {
        UITexture tex = UiSkin.Icons.get(iconName);
        if (tex == null) return;
        float a = ((argb >>> 24) & 0xFF) / 255f;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        drawTextureQuad(tex, x, y, size, size, r, g, b, a, false);
    }

    /**
     * Draws sculpted golden pixel cat-ear caps fused seamlessly into the top silhouette of a panel.
     * Renders ONLY on skins with hasEarSilhouette() (i.e. NEKO); other 4 skins remain clean material frames.
     */
    public static void drawNekoEars(UiSkin skin, int leftX, int rightX, int topY) {
        if (!skin.decor()
            .hasEarSilhouette()) return;
        UITexture ear = skin.decor()
            .earCap();
        if (ear == null) return;
        if (skin.isV8()) {
            ear.draw(null, leftX, topY, 14, 8, null);
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(rightX + 14, topY, 0);
                GL11.glScalef(-1, 1, 1);
                ear.draw(null, 0, 0, 14, 8, null);
            } finally {
                GL11.glPopMatrix();
            }
            return;
        }
        drawTextureQuad(ear, leftX, topY, 14, 8, 1f, 1f, 1f, 1f, false);
        drawTextureQuad(ear, rightX, topY, 14, 8, 1f, 1f, 1f, 1f, true);
    }

    private static void drawTextureQuad(UITexture tex, int x, int y, int w, int h, float r, float g, float b, float a,
        boolean flipX) {
        GL11.glPushAttrib(GL11.GL_CURRENT_BIT | GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(tex.location);
            GL11.glColor4f(r, g, b, a);
            float u0 = flipX ? 1f : 0f;
            float u1 = flipX ? 0f : 1f;
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(u0, 0f);
            GL11.glVertex2f(x, y);
            GL11.glTexCoord2f(u0, 1f);
            GL11.glVertex2f(x, y + h);
            GL11.glTexCoord2f(u1, 1f);
            GL11.glVertex2f(x + w, y + h);
            GL11.glTexCoord2f(u1, 0f);
            GL11.glVertex2f(x + w, y);
            GL11.glEnd();
        } finally {
            GL11.glColor4f(1f, 1f, 1f, 1f);
            GL11.glPopAttrib();
        }
    }
}
