// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.HashMap;
import java.util.Map;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.utils.Alignment;
import com.miaokatze.miaoui.core.UiClock;

/** Connected strokes for CRT readouts. Local coordinates are in a 14-unit line box. */
final class CrtPhosphorText {

    private static final float LINE_HEIGHT = 14f;
    private static final float TRACKING = 1.05f;
    private static final float STROKE_RADIUS = 0.81f;
    private static final Map<Character, Glyph> GLYPHS = new HashMap<>();
    private static final float[] ROUND_JOIN = { 1, 0, 0.7071f, 0.7071f, 0, 1, -0.7071f, 0.7071f, -1, 0, -0.7071f,
        -0.7071f, 0, -1, 0.7071f, -0.7071f, 1, 0 };

    static {
        glyph(
            '0',
            8.6f,
            path(
                3.2f,
                1.7f,
                5.4f,
                1.7f,
                7.1f,
                3.4f,
                7.1f,
                9.7f,
                5.4f,
                11.4f,
                3.2f,
                11.4f,
                1.5f,
                9.7f,
                1.5f,
                3.4f,
                3.2f,
                1.7f));
        glyph('1', 8.6f, path(2.4f, 3.8f, 4.5f, 1.7f, 4.5f, 11.4f), path(2.3f, 11.4f, 6.8f, 11.4f));
        glyph(
            '2',
            8.6f,
            path(
                1.6f,
                3.6f,
                2.7f,
                2.0f,
                4.7f,
                1.7f,
                6.5f,
                2.5f,
                7.0f,
                4.2f,
                6.4f,
                5.8f,
                1.5f,
                10.4f,
                1.5f,
                11.4f,
                7.0f,
                11.4f));
        glyph(
            '3',
            8.6f,
            path(1.6f, 2.6f, 3.5f, 1.7f, 5.6f, 1.7f, 7.0f, 3.1f, 7.0f, 4.5f, 5.5f, 6.3f, 3.5f, 6.3f),
            path(5.5f, 6.3f, 7.1f, 7.9f, 7.1f, 9.7f, 5.5f, 11.4f, 3.2f, 11.4f, 1.5f, 10.5f));
        glyph('4', 8.6f, path(5.9f, 11.4f, 5.9f, 1.7f, 1.0f, 8.0f, 7.6f, 8.0f));
        glyph(
            '5',
            8.6f,
            path(
                6.9f,
                1.7f,
                2.1f,
                1.7f,
                1.7f,
                6.4f,
                4.8f,
                6.0f,
                6.6f,
                6.9f,
                7.1f,
                8.3f,
                7.1f,
                9.6f,
                5.5f,
                11.4f,
                3.1f,
                11.4f,
                1.5f,
                10.4f));
        glyph(
            '6',
            8.6f,
            path(
                6.4f,
                1.7f,
                4.7f,
                1.7f,
                2.5f,
                3.3f,
                1.5f,
                5.8f,
                1.5f,
                9.7f,
                3.2f,
                11.4f,
                5.5f,
                11.4f,
                7.1f,
                9.8f,
                7.1f,
                7.6f,
                5.6f,
                6.1f,
                3.6f,
                6.1f,
                1.5f,
                7.3f));
        glyph('7', 8.6f, path(1.4f, 1.7f, 7.1f, 1.7f, 3.0f, 11.4f));
        glyph(
            '8',
            8.6f,
            path(
                4.3f,
                1.7f,
                5.9f,
                1.7f,
                7.0f,
                3.0f,
                7.0f,
                4.7f,
                5.7f,
                6.2f,
                3.0f,
                6.7f,
                1.5f,
                8.1f,
                1.5f,
                9.9f,
                3.1f,
                11.4f,
                5.6f,
                11.4f,
                7.1f,
                9.9f,
                7.1f,
                8.1f,
                5.7f,
                6.7f,
                3.0f,
                6.2f,
                1.6f,
                4.7f,
                1.6f,
                3.0f,
                2.8f,
                1.7f,
                4.3f,
                1.7f));
        glyph(
            '9',
            8.6f,
            path(
                2.3f,
                11.4f,
                4.0f,
                11.4f,
                6.1f,
                9.8f,
                7.1f,
                7.3f,
                7.1f,
                3.4f,
                5.4f,
                1.7f,
                3.1f,
                1.7f,
                1.5f,
                3.3f,
                1.5f,
                5.5f,
                3.0f,
                7.0f,
                5.0f,
                7.0f,
                7.1f,
                5.8f));

        glyph('.', 3.2f, path(1.5f, 11.4f));
        glyph(',', 3.4f, path(1.9f, 10.9f, 1.2f, 12.8f));
        glyph(':', 3.5f, path(1.7f, 4.7f), path(1.7f, 9.4f));
        glyph('-', 6.6f, path(1.3f, 6.6f, 5.4f, 6.6f));
        GLYPHS.put('−', GLYPHS.get('-'));
        GLYPHS.put('–', GLYPHS.get('-'));
        glyph('—', 8.6f, path(1.3f, 6.6f, 7.3f, 6.6f));
        glyph('+', 7.5f, path(1.3f, 6.6f, 6.2f, 6.6f), path(3.75f, 4.1f, 3.75f, 9.1f));
        glyph('/', 7.5f, path(1.4f, 11.4f, 6.1f, 1.7f));
        glyph(
            '%',
            11.6f,
            path(1.9f, 11.4f, 9.7f, 1.7f),
            path(
                2.2f,
                1.7f,
                3.7f,
                1.7f,
                4.5f,
                2.6f,
                4.5f,
                4.0f,
                3.7f,
                4.9f,
                2.2f,
                4.9f,
                1.4f,
                4.0f,
                1.4f,
                2.6f,
                2.2f,
                1.7f),
            path(
                7.9f,
                8.2f,
                9.4f,
                8.2f,
                10.2f,
                9.1f,
                10.2f,
                10.5f,
                9.4f,
                11.4f,
                7.9f,
                11.4f,
                7.1f,
                10.5f,
                7.1f,
                9.1f,
                7.9f,
                8.2f));
        glyph(
            '°',
            5.4f,
            path(
                2.0f,
                1.7f,
                3.4f,
                1.7f,
                4.1f,
                2.4f,
                4.1f,
                3.7f,
                3.4f,
                4.4f,
                2.0f,
                4.4f,
                1.3f,
                3.7f,
                1.3f,
                2.4f,
                2.0f,
                1.7f));
        glyph(' ', 3.9f);

        // Engineering suffixes and signed/exponential notation retain their exact case.
        glyph('A', 8.6f, path(1.1f, 11.4f, 4.3f, 1.7f, 7.5f, 11.4f), path(2.1f, 8.2f, 6.5f, 8.2f));
        glyph(
            'B',
            8.6f,
            path(
                1.6f,
                6.3f,
                5.6f,
                6.3f,
                6.9f,
                4.8f,
                6.9f,
                3.0f,
                5.5f,
                1.7f,
                1.6f,
                1.7f,
                1.6f,
                11.4f,
                5.5f,
                11.4f,
                7.1f,
                9.9f,
                7.1f,
                7.8f,
                5.6f,
                6.3f));
        glyph(
            'C',
            8.6f,
            path(7.0f, 2.8f, 5.8f, 1.7f, 3.1f, 1.7f, 1.5f, 3.3f, 1.5f, 9.8f, 3.1f, 11.4f, 5.8f, 11.4f, 7.0f, 10.3f));
        glyph('E', 8.6f, path(7.0f, 1.7f, 1.6f, 1.7f, 1.6f, 11.4f, 7.0f, 11.4f), path(1.6f, 6.2f, 6.2f, 6.2f));
        glyph('F', 8.6f, path(7.0f, 1.7f, 1.6f, 1.7f, 1.6f, 11.4f), path(1.6f, 6.2f, 6.2f, 6.2f));
        glyph(
            'G',
            8.6f,
            path(
                7.0f,
                2.8f,
                5.8f,
                1.7f,
                3.1f,
                1.7f,
                1.5f,
                3.3f,
                1.5f,
                9.8f,
                3.1f,
                11.4f,
                5.7f,
                11.4f,
                7.1f,
                10.1f,
                7.1f,
                7.0f,
                4.6f,
                7.0f));
        glyph('H', 8.6f, path(1.6f, 1.7f, 1.6f, 11.4f), path(1.6f, 6.5f, 7.0f, 6.5f), path(7.0f, 1.7f, 7.0f, 11.4f));
        glyph('J', 8.6f, path(6.7f, 1.7f, 6.7f, 9.8f, 5.1f, 11.4f, 3.1f, 11.4f, 1.6f, 9.8f));
        glyph('K', 8.6f, path(1.6f, 1.7f, 1.6f, 11.4f), path(7.0f, 1.7f, 1.6f, 7.5f), path(3.6f, 5.7f, 7.1f, 11.4f));
        glyph('L', 8.6f, path(1.6f, 1.7f, 1.6f, 11.4f, 7.0f, 11.4f));
        glyph('M', 9.6f, path(1.5f, 11.4f, 1.5f, 1.7f, 4.8f, 7.5f, 8.1f, 1.7f, 8.1f, 11.4f));
        glyph('N', 8.6f, path(1.5f, 11.4f, 1.5f, 1.7f, 7.1f, 11.4f, 7.1f, 1.7f));
        glyph('P', 8.6f, path(1.6f, 11.4f, 1.6f, 1.7f, 5.5f, 1.7f, 7.1f, 3.2f, 7.1f, 5.1f, 5.5f, 6.6f, 1.6f, 6.6f));
        glyph(
            'S',
            8.6f,
            path(
                7.0f,
                2.7f,
                5.6f,
                1.7f,
                3.0f,
                1.7f,
                1.5f,
                3.2f,
                1.5f,
                4.8f,
                2.9f,
                6.1f,
                5.7f,
                7.0f,
                7.1f,
                8.3f,
                7.1f,
                9.9f,
                5.6f,
                11.4f,
                3.0f,
                11.4f,
                1.5f,
                10.4f));
        glyph('T', 8.6f, path(1.2f, 1.7f, 7.4f, 1.7f), path(4.3f, 1.7f, 4.3f, 11.4f));
        glyph('U', 8.6f, path(1.5f, 1.7f, 1.5f, 9.8f, 3.1f, 11.4f, 5.5f, 11.4f, 7.1f, 9.8f, 7.1f, 1.7f));
        glyph('V', 8.6f, path(1.3f, 1.7f, 4.3f, 11.4f, 7.3f, 1.7f));
        glyph('W', 10.7f, path(1.2f, 1.7f, 3.0f, 11.4f, 5.35f, 4.2f, 7.7f, 11.4f, 9.5f, 1.7f));
        glyph(
            'a',
            7.6f,
            path(1.7f, 5.7f, 3.0f, 4.9f, 5.3f, 4.9f, 6.2f, 6.3f, 6.2f, 11.4f),
            path(6.2f, 7.6f, 3.0f, 7.6f, 1.5f, 8.7f, 1.5f, 10.0f, 2.8f, 11.4f, 4.7f, 11.4f, 6.2f, 10.3f));
        glyph(
            'e',
            7.6f,
            path(
                1.5f,
                8.0f,
                6.2f,
                8.0f,
                6.2f,
                6.3f,
                5.0f,
                4.9f,
                2.9f,
                4.9f,
                1.5f,
                6.3f,
                1.5f,
                10.0f,
                2.9f,
                11.4f,
                5.3f,
                11.4f,
                6.2f,
                10.7f));
        glyph(
            'h',
            7.6f,
            path(1.5f, 1.7f, 1.5f, 11.4f),
            path(1.5f, 6.5f, 3.0f, 4.9f, 5.1f, 4.9f, 6.2f, 6.3f, 6.2f, 11.4f));
        glyph('k', 7.6f, path(1.5f, 1.7f, 1.5f, 11.4f), path(6.1f, 4.9f, 1.5f, 9.2f), path(3.5f, 7.3f, 6.2f, 11.4f));
        glyph(
            'm',
            10.7f,
            path(1.5f, 4.9f, 1.5f, 11.4f),
            path(1.5f, 6.3f, 2.8f, 4.9f, 4.3f, 4.9f, 5.4f, 6.3f, 5.4f, 11.4f),
            path(5.4f, 6.3f, 6.7f, 4.9f, 8.2f, 4.9f, 9.3f, 6.3f, 9.3f, 11.4f));
        glyph(
            's',
            7.3f,
            path(
                6.0f,
                5.6f,
                4.8f,
                4.9f,
                2.6f,
                4.9f,
                1.5f,
                6.1f,
                2.4f,
                7.6f,
                5.0f,
                8.6f,
                5.9f,
                9.7f,
                4.8f,
                11.4f,
                2.6f,
                11.4f,
                1.4f,
                10.7f));
        glyph('z', 7.6f, path(1.4f, 4.9f, 6.2f, 4.9f, 1.4f, 11.4f, 6.2f, 11.4f));
    }

    private CrtPhosphorText() {}

    static void draw(String text, int x, int y, int width, int height, int phosphor, float refreshPulse) {
        draw(text, "", x, y, width, height, phosphor, phosphor, refreshPulse);
    }

    static void draw(String text, String unit, int x, int y, int width, int height, int phosphor, int unitColor,
        float refreshPulse) {
        if (width < 5 || height < 7) return;
        text = ReadoutText.of(text, unit)
            .onFace();
        if (text.isEmpty()) return;
        int bright = PixelDigitRenderer.brighten(phosphor, 0.27f + refreshPulse * 0.16f);
        InkBounds bounds = measure(text);
        if (bounds == null) {
            // Compact embedded CRTs use the same phosphor glyphs for extra letters and math.
            if (!CrtPanelText
                .drawMatrixReading(text, "", x, y, width, height, 1, true, phosphor, unitColor, refreshPulse)) {
                ReadoutText.drawFaceText(text, x, y, width, height, bright, ReadoutText.Face.CRT, Alignment.Center);
            }
            return;
        }

        float textWidth = bounds.right - bounds.left;
        float scale = Math.min((width - 4f) / textWidth, (height - 2f) / LINE_HEIGHT);
        float inkH = (bounds.bottom - bounds.top) * scale;
        float inkX = x + (width - textWidth * scale) * .5f;
        float inkY = y + (height - inkH) * .5f;
        drawLit(text, inkX - bounds.left * scale, inkY - bounds.top * scale, scale, phosphor, bright, refreshPulse);
    }

    private static InkBounds measure(String text) {
        InkBounds bounds = new InkBounds();
        float left = 0f;
        for (int i = 0; i < text.length(); i++) {
            Glyph glyph = GLYPHS.get(text.charAt(i));
            if (glyph == null) return null;
            bounds.include(glyph.bounds, left);
            left += glyph.width + TRACKING;
        }
        return bounds.left < bounds.right ? bounds : null;
    }

    private static void drawLit(String text, float left, float top, float scale, int phosphor, int bright,
        float refreshPulse) {
        float radius = STROKE_RADIUS * scale;
        float glow = Math.min(1.35f, UiClock.glowIntensity());
        int alpha = phosphor >>> 24;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            if (glow > 0.01f) {
                drawStrokes(
                    text,
                    left,
                    top,
                    scale,
                    radius + 1.15f,
                    PixelDigitRenderer
                        .withAlpha(phosphor, Math.round(alpha * glow * (0.032f + refreshPulse * 0.028f))));
                drawStrokes(
                    text,
                    left,
                    top,
                    scale,
                    radius + 0.42f,
                    PixelDigitRenderer.withAlpha(phosphor, Math.round(alpha * glow * (0.12f + refreshPulse * 0.06f))));
            }
            drawStrokes(text, left, top, scale, radius, bright);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void drawStrokes(String text, float left, float top, float scale, float radius, int color) {
        GL11.glColor4f(
            ((color >>> 16) & 255) / 255f,
            ((color >>> 8) & 255) / 255f,
            (color & 255) / 255f,
            (color >>> 24) / 255f);
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int i = 0; i < text.length(); i++) {
            Glyph glyph = GLYPHS.get(text.charAt(i));
            for (float[] path : glyph.paths) {
                float x = left + path[0] * scale;
                float y = top + path[1] * scale;
                roundJoin(x, y, radius);
                for (int p = 2; p < path.length; p += 2) {
                    float nextX = left + path[p] * scale;
                    float nextY = top + path[p + 1] * scale;
                    strokeSegment(x, y, nextX, nextY, radius);
                    roundJoin(nextX, nextY, radius);
                    x = nextX;
                    y = nextY;
                }
            }
            left += (glyph.width + TRACKING) * scale;
        }
        GL11.glEnd();
    }

    private static void strokeSegment(float x0, float y0, float x1, float y1, float radius) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length == 0f) return;
        float nx = -dy * radius / length;
        float ny = dx * radius / length;
        GL11.glVertex2f(x0 + nx, y0 + ny);
        GL11.glVertex2f(x0 - nx, y0 - ny);
        GL11.glVertex2f(x1 + nx, y1 + ny);
        GL11.glVertex2f(x0 - nx, y0 - ny);
        GL11.glVertex2f(x1 - nx, y1 - ny);
        GL11.glVertex2f(x1 + nx, y1 + ny);
    }

    private static void roundJoin(float x, float y, float radius) {
        for (int i = 0; i < ROUND_JOIN.length - 2; i += 2) {
            GL11.glVertex2f(x, y);
            GL11.glVertex2f(x + ROUND_JOIN[i] * radius, y + ROUND_JOIN[i + 1] * radius);
            GL11.glVertex2f(x + ROUND_JOIN[i + 2] * radius, y + ROUND_JOIN[i + 3] * radius);
        }
    }

    private static float[] path(float... points) {
        return points;
    }

    private static void glyph(char character, float width, float[]... paths) {
        GLYPHS.put(character, new Glyph(width, paths));
    }

    private static final class Glyph {

        final float width;
        final float[][] paths;
        final InkBounds bounds = new InkBounds();

        Glyph(float width, float[][] paths) {
            this.width = width;
            this.paths = paths;
            for (float[] path : paths) {
                for (int i = 0; i < path.length; i += 2) {
                    bounds.left = Math.min(bounds.left, path[i] - STROKE_RADIUS);
                    bounds.right = Math.max(bounds.right, path[i] + STROKE_RADIUS);
                    bounds.top = Math.min(bounds.top, path[i + 1] - STROKE_RADIUS);
                    bounds.bottom = Math.max(bounds.bottom, path[i + 1] + STROKE_RADIUS);
                }
            }
        }
    }

    private static final class InkBounds {

        float left = Float.POSITIVE_INFINITY;
        float right = Float.NEGATIVE_INFINITY;
        float top = Float.POSITIVE_INFINITY;
        float bottom = Float.NEGATIVE_INFINITY;

        void include(InkBounds tape, float x) {
            left = Math.min(left, tape.left + x);
            right = Math.max(right, tape.right + x);
            top = Math.min(top, tape.top);
            bottom = Math.max(bottom, tape.bottom);
        }
    }
}
