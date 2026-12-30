// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.drawable.GuiDraw;

/** The mask, curved glass and phosphor grille behind a CRT's illuminated data. */
final class CrtGlass {

    private CrtGlass() {}

    static void draw(int x, int y, int w, int h, boolean compact, int glass, int phosphor, float sweep) {
        int mask = V8MotionClock.mixArgb(0xFF171B1F, glass, 0.38f);
        PixelDigitRenderer.drawPixelBevelBox(x, y, w, h, 0xFF040507, 0xFF3A4348, 0xFF050709, mask, true);
        if (compact) {
            PixelDigitRenderer.drawDitherStrip(x + 5, y + 2, w - 10, 2, 0x18CCD7D5, 0x00000000, 2);
            PixelDigitRenderer.drawDitherStrip(x + 4, y + h - 3, w - 8, 1, 0x28000000, 0x00000000, 2);
        } else {
            GuiDraw.drawRect(x + 4, y + 2, w - 8, 4, 0xFF242B2F);
            GuiDraw.drawRect(x + 7, y + 3, w - 14, 3, 0xFF13191D);
            GuiDraw.drawRect(x + 4, y + h - 5, w - 8, 3, 0xFF101518);
            GuiDraw.drawRect(x + 8, y + h - 3, w - 16, 1, 0xFF242D30);
            PixelDigitRenderer.drawDitherStrip(x + 5, y + 2, w / 3, 2, 0x22D5DDDA, 0x00000000, 2);
        }

        int gx = x + (compact ? 2 : 3);
        int gy = y + (compact ? 3 : 5);
        int gw = w - (compact ? 4 : 6);
        int gh = h - (compact ? 5 : 8);
        int upper = V8MotionClock.mixArgb(glass, 0xFF536367, 0.18f);
        int lower = PixelDigitRenderer.darken(glass, 0.46f);
        for (int row = 0; row < gh; row++) {
            int inset = cornerInset(row, gh, compact);
            float depth = row / (float) (gh - 1);
            int base = V8MotionClock.mixArgb(upper, lower, depth);
            if (row % 3 == 2) base = PixelDigitRenderer.darken(base, 0.83f);
            if (inset > 0) base = PixelDigitRenderer.darken(base, 1f - inset * 0.075f);
            GuiDraw.drawRect(gx + inset, gy + row, gw - inset * 2, 1, base);
            GuiDraw.drawRect(gx + inset, gy + row, 2, 1, 0x64010406);
            GuiDraw.drawRect(gx + gw - inset - 3, gy + row, 3, 1, 0x98010406);
        }
        drawGrille(gx, gy, gw, gh, compact, phosphor);
        if (compact) {
            V8HardwareShaders.drawCrtPhosphor(gx + 4, gy + 4, gw - 8, gh - 8, phosphor, 0.085f);
            drawCompactReflection(gx, gy, gw, gh);
        } else if (!V8HardwareShaders.drawSmokedCrtGlass(gx, gy, gw, gh)) {
            drawReflectedSteps(gx, gy, gw, gh);
        }

        if (sweep < 1f) {
            int beamY = gy + 4 + Math.round((gh - 9) * sweep);
            int alpha = Math.round((1f - sweep) * 30f);
            GuiDraw.drawRect(gx + 4, beamY - 1, gw - 8, 3, PixelDigitRenderer.withAlpha(phosphor, alpha / 3));
            GuiDraw.drawRect(gx + 5, beamY, gw - 10, 1, PixelDigitRenderer.withAlpha(phosphor, alpha));
        }
    }

    private static int cornerInset(int row, int h, boolean compact) {
        int edgeDistance = Math.min(row, h - 1 - row);
        if (compact) {
            if (edgeDistance == 0) return 6;
            if (edgeDistance <= 2) return 3;
            return edgeDistance <= 4 ? 1 : 0;
        }
        if (edgeDistance < 2) return 9 - edgeDistance * 2;
        if (edgeDistance < 5) return 7 - edgeDistance;
        if (edgeDistance < 8) return 1;
        return 0;
    }

    private static void drawCompactReflection(int x, int y, int w, int h) {
        int depth = Math.min(14, h / 4);
        int reflectionWidth = h <= 17 ? Math.min(w, 4 * h + 4) : w;
        int reflectionX = x + (w - reflectionWidth) / 2;
        for (int row = 0; row < depth; row++) {
            float falloff = 1f - row / (float) depth;
            int rx = reflectionX + Math.max(3, cornerInset(row, h, true) + 2);
            int span = Math.max(3, Math.round(reflectionWidth * (0.23f + falloff * falloff * 0.43f)));
            int alpha = 5 + Math.round(23 * falloff * falloff);
            GuiDraw.drawRect(rx, y + row, span, 1, PixelDigitRenderer.withAlpha(0xFFD2E0DA, alpha));
        }
        GuiDraw.drawRect(reflectionX + 7, y + 1, reflectionWidth / 3, 1, 0x40D8E8E4);
        GuiDraw.drawRect(x + 4, y + 3, 3, 1, 0x48D8E8E4);
        GuiDraw.drawRect(x + 3, y + 4, 1, Math.max(2, h / 3), 0x26D8E8E4);
        GuiDraw.drawRect(x + 7, y + h - 2, w - 14, 1, 0x3B020406);
    }

    private static void drawReflectedSteps(int x, int y, int w, int h) {
        int depth = Math.min(12, h / 5);
        for (int row = 0; row < depth; row += 2) {
            float falloff = 1f - row / (float) depth;
            int left = x + cornerInset(row, h, false) + 2;
            int span = Math.round(w * (0.17f + falloff * falloff * 0.36f));
            int alpha = Math.round(21 * falloff * falloff);
            GuiDraw.drawRect(left, y + row, span, 2, PixelDigitRenderer.withAlpha(0xFFB9D3D1, alpha));
        }
        GuiDraw.drawRect(x + 5, y + 5, 1, Math.max(2, h / 5), 0x23BCCFCD);
    }

    private static void drawGrille(int x, int y, int w, int h, boolean compact, int phosphor) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            int grille = V8MotionClock.mixArgb(0xFF3A3C40, phosphor, 0.08f);
            GL11.glColor4f((grille >>> 16 & 255) / 255f, (grille >>> 8 & 255) / 255f, (grille & 255) / 255f, 0.28f);
            GL11.glBegin(GL11.GL_QUADS);
            for (int row = 4; row < h - 3; row += 3) {
                int inset = cornerInset(row, h, compact);
                int py = y + row;
                for (int col = 4 + ((row / 3) & 1) * 2; col < w - inset - 3; col += 4) {
                    if (!compact && col < inset + 2) continue;
                    int px = x + col;
                    GL11.glVertex2f(px, py);
                    GL11.glVertex2f(px + 1, py);
                    GL11.glVertex2f(px + 1, py + 1);
                    GL11.glVertex2f(px, py + 1);
                }
            }
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
    }
}
