// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package com.miaokatze.miaokatzecore.client.holo;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.texture.DynamicTexture;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.drawable.BufferBuilder;
import com.miaokatze.miaokatzecore.holo.HoloPanel;
import com.miaokatze.miaoui.core.PixelFrame;

/** One colored batch, an optional game texture and the native font on the same plane. */
final class PanelRows {

    private static final int[] BUTTONS = { 0xFF185F63, 0xFF234D76, 0xFF5B4771, 0xFF7B4E44, 0xFF365F48 };
    private final ArcadeSkin cabinet = new ArcadeSkin();
    private DynamicTexture game, skin;
    private int[] uploaded;

    void clear() {
        if (game != null) game.deleteGlTexture();
        if (skin != null) skin.deleteGlTexture();
        cabinet.clear();
        skin = null;
        game = null;
        uploaded = null;
    }

    void draw(FontRenderer font, String title, String hint, String[] buttons, int[] pixels, String[] rows, int hover) {
        boolean large = pixels != null && pixels.length == HoloPanel.GAME_WIDTH * HoloPanel.GAME_HEIGHT;
        PixelFrame.pixels(b -> {
            PixelFrame.plate(
                b,
                -HoloPanel.FRAME_WIDTH / 2,
                -HoloPanel.FRAME_HEIGHT / 2,
                HoloPanel.FRAME_WIDTH,
                HoloPanel.FRAME_HEIGHT,
                0xFF85D1C6,
                0xED0A2533,
                0xFFB1E4DB,
                0xFF123442);
            PixelFrame.well(b, -129, -68, 258, 98, 0xFF081720, 0xFF020F16, 0xFF35535A);
            if (pixels != null && !large) scene(b, pixels);
            for (int i = 0; i < buttons.length; i++) {
                float left = (float) HoloPanel.buttonLeft(i, buttons.length);
                float width = (float) HoloPanel.buttonWidth(buttons.length);
                int y = HoloPanel.BUTTON_TOP, h = HoloPanel.BUTTON_HEIGHT;
                boolean lit = i == hover;
                PixelFrame.plate(
                    b,
                    left,
                    y,
                    width,
                    h,
                    lit ? 0xFFFFDD84 : 0xFF78ACA9,
                    lit ? 0xFF87632C : BUTTONS[i],
                    lit ? 0xFFFFF1AE : 0xFF9BCDCC,
                    0xFF122B35);
                if (lit) PixelFrame.box(b, left + 3, y + h - 3, width - 6, 2, 0xFFFFDD84);
            }
        });
        if (large) drawGame(pixels);
        text(font, title, 0, -80, 248, 1.8, 0xFFDF78);
        text(font, hint, 0, 42, 252, 1.5, 0x95F6EF);
        if (rows != null) {
            int n = Math.min(5, rows.length);
            for (int i = 0; i < n; i++) text(font, rows[i], 0, -19 + (2 * i - n + 1) * 9, 246, 1.5, 0xFFFFFF);
        }
        double width = HoloPanel.buttonWidth(buttons.length);
        for (int i = 0; i < buttons.length; i++) {
            double center = HoloPanel.buttonLeft(i, buttons.length) + width / 2;
            text(
                font,
                buttons[i],
                center,
                HoloPanel.BUTTON_TOP + HoloPanel.BUTTON_HEIGHT / 2.0,
                width - 6,
                1.8,
                i == hover ? 0xFFF1AE : 0xFFFFFF);
        }
    }

    void arcade(FontRenderer font, String title, String status, String[] buttons, int[] pixels, String[] rows, int tab,
        int score, int seconds, int hover, int pressed) {
        if (skin == null) skin = new DynamicTexture(ArcadeSkin.WIDTH, ArcadeSkin.HEIGHT);
        int size = rows == null ? 0 : Math.min(rows.length, 5);
        if (cabinet.update(skin.getTextureData(), buttons.length, hover, pressed, score, seconds, tab, size))
            skin.updateDynamicTexture();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, skin.getGlTextureId());
        int width = HoloPanel.ARCADE_FRAME_WIDTH, height = HoloPanel.ARCADE_FRAME_HEIGHT;
        Gui.func_146110_a(-width / 2, -height / 2, 0, 0, width, height, width, height);
        if (pixels != null) drawGame(pixels);
        if (score >= 0) return;
        text(font, title, -55, -78, 87, 1.30, 0xFFDF78);
        text(font, status, 48, -78, 96, 1.12, 0x95F6EF);
        for (int i = 0; i < size; ++i) {
            boolean podium = tab == 1 && i > 0;
            boolean award = tab == 2 && i < 3;
            double y = (ArcadeSkin.rowCenter(i, size) - ArcadeSkin.HEIGHT / 2) * 0.5;
            int color = podium ? ArcadeSkin.medal(i)
                : award ? ArcadeSkin.medal(3 - i) : i == 0 ? 0xFFDF78 : i == size - 1 ? 0x95F6EF : 0xF1FAFD;
            double scale = tab == 0 && i == 0 && size == 2 ? 2.40 : size <= 2 ? 1.68 : 1.45;
            text(font, rows[i], podium || award ? 7 : 0, y, podium || award ? 188 : 224, scale, color);
        }
        for (int i = 0; i < buttons.length; ++i) {
            HoloPanel.Key key = HoloPanel.key(i, buttons.length, false);
            text(
                font,
                buttons[i],
                key.x,
                key.y + (i == pressed ? 1.25 : 0),
                key.width - 5,
                1.5,
                i == hover ? 0xFFF1AE : 0xFFFFFF);
        }
    }

    private static void text(FontRenderer font, String value, double x, double y, double width, double scale,
        int color) {
        if (value == null || value.isEmpty()) return;
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x, y, 0);
            GL11.glScaled(scale, scale, 1);
            new HoloRows.Line(font, value).draw(font, 0, 0, (int) (width / scale), color);
        } finally {
            GL11.glPopMatrix();
        }
    }

    /** A single reusable texture bounds memory regardless of the number of stations visited. */
    private void drawGame(int[] pixels) {
        int width = HoloPanel.GAME_WIDTH, height = HoloPanel.GAME_HEIGHT;
        if (game == null) game = new DynamicTexture(width, height);
        if (uploaded != pixels) {
            boolean changed = updatePixels(pixels, game.getTextureData());
            if (uploaded == null || changed) game.updateDynamicTexture();
            uploaded = pixels;
        }
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, game.getGlTextureId());
        Gui.func_146110_a(-width / 2, -67, 0, 0, width, height, width, height);
    }

    static boolean updatePixels(int[] pixels, int[] target) {
        boolean changed = false;
        for (int i = 0; i < pixels.length; i++) {
            int color = pixels[i] == 0 ? 0 : pixels[i] | 0xFF000000;
            changed |= color != target[i];
            target[i] = color;
        }
        return changed;
    }

    private static void scene(BufferBuilder b, int[] pixels) {
        for (int y = 0; y < HoloPanel.HEIGHT; y++) {
            int row = y * HoloPanel.WIDTH;
            for (int start = 0, end; start < HoloPanel.WIDTH; start = end) {
                int rgb = pixels[row + start];
                end = start + 1;
                while (end < HoloPanel.WIDTH && pixels[row + end] == rgb) end++;
                if (rgb != 0) PixelFrame.box(b, 2 * start - 128, 2 * y - 67, 2 * (end - start), 2, rgb | 0xFF000000);
            }
        }
    }
}
