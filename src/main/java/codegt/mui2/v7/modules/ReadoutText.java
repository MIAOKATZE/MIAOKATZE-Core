// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.utils.Alignment;

/** Keeps the measured value and its unit together when a display changes size or face. */
final class ReadoutText {

    enum Face {

        MATRIX(false, 0.22f, 0.22f, 0.36f),
        LED(true, 0.10f, 0.15f, 0.50f),
        NIXIE(true, 0.19f, 0.18f, 0.68f),
        FLAP(true, 0f, 0f, 0f),
        VFD(true, 0.14f, 0.09f, 0.56f),
        CRT(false, 0.27f, 0.24f, 0.46f);

        final boolean joinColumns;
        final float gapX;
        final float gapY;
        final float core;

        Face(boolean joinColumns, float gapX, float gapY, float core) {
            this.joinColumns = joinColumns;
            this.gapX = gapX;
            this.gapY = gapY;
            this.core = core;
        }
    }

    private static final float GLYPH_GAP = 0.16f;
    static final String SEGMENT_MARKS = ".,:%+−±–—-/°×÷=";
    private static final String MISSING = "—";
    private final String reading;

    private ReadoutText(String reading) {
        this.reading = displayable(reading);
    }

    static ReadoutText of(String value, String unit) {
        String text = clean(value);
        String suffix = clean(unit);
        if (text.isEmpty()) return new ReadoutText(suffix);
        if (suffix.startsWith("%") && text.endsWith("%")) suffix = suffix.substring(1);
        if (suffix.isEmpty()) return new ReadoutText(text);
        if (suffix.length() == 1 && SEGMENT_MARKS.indexOf(suffix.charAt(0)) >= 0) {
            return new ReadoutText(text.endsWith(suffix) ? text : text + suffix);
        }
        boolean attached = suffix.charAt(0) == '%' || suffix.charAt(0) == '/';
        return new ReadoutText(text + (attached ? "" : " ") + suffix);
    }

    private static String clean(String text) {
        if (text == null) return "";
        String normalized = text.replace('\n', ' ')
            .replace('\r', ' ')
            .replace('\t', ' ')
            .replace('\u00a0', ' ')
            .replace('\u202f', ' ')
            .trim();
        StringBuilder out = null;
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            if (c != '\u3000' && (c < '\uff01' || c > '\uff5e')) continue;
            if (out == null) out = new StringBuilder(normalized);
            out.setCharAt(i, c == '\u3000' ? ' ' : (char) (c - 0xfee0));
        }
        return out == null ? normalized : out.toString();
    }

    String onFace() {
        return reading;
    }

    // A figure space occupies a complete digit electrode. It never changes the supplied value.
    static final char FIGURE_SPACE = '\u2007';

    ReadoutText miniField() {
        return miniField(reading.indexOf('.') >= 0 ? 2 : 3);
    }

    ReadoutText miniField(int places) {
        int start = !reading.isEmpty() && "+-−".indexOf(reading.charAt(0)) >= 0 ? 1 : 0;
        int end = start;
        while (end < reading.length() && reading.charAt(end) >= '0' && reading.charAt(end) <= '9') end++;
        if (end == start) return this;
        int blank = places - end;
        if (blank <= 0) return this;
        return new ReadoutText((blank == 2 ? "\u2007\u2007" : "\u2007") + reading);
    }

    void drawFallback(int x, int y, int width, int height, int color, Face face) {
        drawFaceText(reading, x, y, width, height, color, face, Alignment.Center);
    }

    static int faceTextWidth(String text, int maxHeight) {
        return text == null || text.isEmpty() || maxHeight <= 0 ? 0
            : (int) Math.ceil(naturalWidth(displayable(text)) * maxHeight);
    }

    private static float naturalWidth(String text) {
        float width = 0f;
        for (int i = 0; i < text.length(); i++) {
            String[] rows = PixelDigitRenderer.readoutGlyph(text.charAt(i));
            if (i > 0) width += GLYPH_GAP;
            width += rows[0].length() / (float) rows.length;
        }
        return width;
    }

    private static String displayable(String text) {
        return PixelDigitRenderer.supportsReadoutGlyphs(text) ? text : MISSING;
    }

    static void drawFaceText(String text, int x, int y, int w, int h, int color, Face face, Alignment alignment) {
        if (text == null || text.isEmpty() || w <= 0 || h <= 0) return;
        text = displayable(text);
        if (face == Face.NIXIE) {
            TubeCathodes.drawLine(text, x, y, w, h, color, alignment);
            return;
        }
        float width = naturalWidth(text);
        float inkH = Math.min(h, w / width);
        float left = x + Math.max(0f, w - width * inkH) * alignment.x;
        float top = y + (h - inkH) * alignment.y;
        int core = PixelDigitRenderer.brighten(color, face.core);
        int upper = face == Face.FLAP ? PixelDigitRenderer.brighten(color, 0.08f) : color;
        int lower = face == Face.FLAP ? PixelDigitRenderer.darken(color, 0.83f) : color;

        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glBegin(GL11.GL_QUADS);
            try {
                for (int i = 0; i < text.length(); i++) {
                    String[] rows = PixelDigitRenderer.readoutGlyph(text.charAt(i));
                    drawFaceGlyph(rows, left, top, inkH, face, upper, lower, core);
                    left += inkH * (rows[0].length() / (float) rows.length + GLYPH_GAP);
                }
            } finally {
                GL11.glEnd();
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void drawFaceGlyph(String[] rows, float x, float y, float h, Face face, int upper, int lower,
        int core) {
        float step = h / rows.length;
        // Keep complete strokes when the whole reading must shrink into a narrow fixture.
        float gapX = step < 1f ? 0f : face.gapX * step;
        float gapY = step < 1f ? 0f : face.gapY * step;
        for (int row = 0; row < rows.length; row++) {
            String bits = rows[row];
            float top = y + row * step + gapY * 0.5f;
            int first = bits.indexOf('1');
            while (first >= 0) {
                int end = face.joinColumns ? bits.indexOf('0', first + 1) : first + 1;
                if (end < 0) end = bits.length();
                float left = x + first * step + gapX * 0.5f;
                float right = x + end * step - gapX * 0.5f;
                float bottom = top + step - gapY;
                int body = row < rows.length / 2 ? upper : lower;
                rect(left, top, right, bottom, body);
                if (face.core > 0f && step >= 1.15f) {
                    float inset = step * (face == Face.NIXIE ? 0.19f : 0.12f);
                    rect(left + inset, top + inset, right - inset, bottom - inset, core);
                }
                first = bits.indexOf('1', end);
            }
        }
    }

    private static void rect(float left, float top, float right, float bottom, int color) {
        GL11.glColor4ub((byte) (color >>> 16), (byte) (color >>> 8), (byte) color, (byte) (color >>> 24));
        GL11.glVertex2f(left, top);
        GL11.glVertex2f(left, bottom);
        GL11.glVertex2f(right, bottom);
        GL11.glVertex2f(right, top);
    }
}
