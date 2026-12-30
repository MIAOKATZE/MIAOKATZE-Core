// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.widget.sizer.Area;
import com.miaokatze.miaoui.core.UiClock;

/** Optical segments shared by the LED and VFD displays. */
final class SegmentReadout {

    enum Face {

        LED(0.58f, 52, 10),
        VFD(0.49f, 52, 11);

        final float aspect;
        final int maxHeight;
        final int minHeight;

        Face(float aspect, int maxHeight, int minHeight) {
            this.aspect = aspect;
            this.maxHeight = maxHeight;
            this.minHeight = minHeight;
        }
    }

    // Same segment numbering as PixelDigitRenderer.vfd14Mask for the existing alphanumeric repertoire.
    private static final int TOP = 1;
    private static final int RIGHT_TOP = 1 << 1;
    private static final int RIGHT_BOTTOM = 1 << 2;
    private static final int BOTTOM = 1 << 3;
    private static final int LEFT_BOTTOM = 1 << 4;
    private static final int LEFT_TOP = 1 << 5;
    private static final int MID_LEFT = 1 << 6;
    private static final int MID_RIGHT = 1 << 7;
    private static final int MID = MID_LEFT | MID_RIGHT;
    private static final int CENTER_TOP = 1 << 8;
    private static final int CENTER_BOTTOM = 1 << 9;
    private static final int DIAGONAL_TOP_LEFT = 1 << 10;
    private static final int DIAGONAL_TOP_RIGHT = 1 << 11;
    private static final int DIAGONAL_BOTTOM_LEFT = 1 << 12;
    private static final int DIAGONAL_BOTTOM_RIGHT = 1 << 13;

    private static final int[] DIGIT_MASKS = { TOP | RIGHT_TOP | RIGHT_BOTTOM | BOTTOM | LEFT_BOTTOM | LEFT_TOP,
        RIGHT_TOP | RIGHT_BOTTOM, TOP | RIGHT_TOP | MID | LEFT_BOTTOM | BOTTOM,
        TOP | RIGHT_TOP | RIGHT_BOTTOM | BOTTOM | MID, LEFT_TOP | MID | RIGHT_TOP | RIGHT_BOTTOM,
        TOP | LEFT_TOP | MID | RIGHT_BOTTOM | BOTTOM, TOP | LEFT_TOP | LEFT_BOTTOM | BOTTOM | RIGHT_BOTTOM | MID,
        TOP | RIGHT_TOP | RIGHT_BOTTOM, 0xFF, TOP | LEFT_TOP | MID | RIGHT_TOP | RIGHT_BOTTOM | BOTTOM };
    private static final int[] DIGIT_ELECTRODES = { TOP, RIGHT_TOP, RIGHT_BOTTOM, BOTTOM, LEFT_BOTTOM, LEFT_TOP, MID };
    private static final float DIAG = 0.70710678f;
    private static final float[] CIRCLE_X = { 1, DIAG, 0, -DIAG, -1, -DIAG, 0, DIAG };
    private static final float[] CIRCLE_Y = { 0, DIAG, 1, DIAG, 0, -DIAG, -1, -DIAG };
    private static final Runnable NO_GLYPHS = () -> {};
    // Optical spill on the glass. The broadest pass is deliberately faint, then the same
    // luminous shape is drawn in decreasing radii to keep the segment and its sharp core distinct.
    private static final float[] HALO_RADIUS = { 6.75f, 5f, 3.5f, 2.3f, 1.15f };
    private static final float[] HALO_WEIGHT = { 0.12f, 0.19f, 0.29f, 0.43f, 0.64f };
    private static final float NEAR_ALPHA_LED = 183f;
    private static final float NEAR_ALPHA_VFD = 191f;
    private static final int HALO_LEVELS = 31;
    private static final Map<HaloKey, HaloMask> HALO_MASKS = new LinkedHashMap<HaloKey, HaloMask>(32, 0.75f, true) {

        @Override
        protected boolean removeEldestEntry(Map.Entry<HaloKey, HaloMask> eldest) {
            return size() > 192;
        }
    };
    private static final ThreadLocal<byte[]> HALO_PIXELS = new ThreadLocal<>();
    private static final Electrode[][] LED_DIGITS = digitSizes(Face.LED);

    private SegmentReadout() {}

    static void draw(Face face, ReadoutText supplied, int x, int y, int w, int h, int color, float sweep,
        Consumer<Runnable> surface) {
        draw(face, supplied, x, y, w, h, color, sweep, 1, null, surface);
    }

    static void draw(Face face, ReadoutText supplied, int x, int y, int w, int h, int color, float sweep,
        int pixelPitch, Area haloBounds, Consumer<Runnable> surface) {
        String text = supplied.onFace();
        Layout layout = fit(face, text, x, y, w, h, pixelPitch);
        if (layout == null) {
            surface.accept(NO_GLYPHS);
            int inset = face == Face.VFD ? 2 : 0;
            drawScaledLine(
                face,
                text,
                x + inset,
                y + inset,
                w - 2 * inset,
                h - 2 * inset,
                color,
                sweep,
                haloBounds == null ? new Area(x, y, w, h) : haloBounds);
            return;
        }
        Paint paint = new Paint(face, color, sweep, layout);
        surface.accept(() -> drawBatch(() -> {
            if (paint.haloAlpha > 0) {
                drawReadoutHalo(text, layout, paint, haloBounds == null ? new Area(x, y, w, h) : haloBounds);
            }
            drawGlyphs(text, layout, paint);
        }));
    }

    static void drawSignalHalo(float x, float y, float radius, int color, float intensity) {
        int alpha = Math.round(151f * UiClock.glowIntensity() * intensity);
        if (alpha <= 0) return;
        drawBatch(() -> haloCircle(x, y, radius, 0f, color, alpha, 0.72f));
    }

    static boolean fitsMiniVfdAtFullHeight(String text, int w, int h, int pitch) {
        Layout single = fit(Face.VFD, "8", 0, 0, w, h, pitch);
        Layout reading = fit(Face.VFD, text, 0, 0, w, h, pitch);
        return single != null && reading != null && reading.height == single.height;
    }

    private static Layout fit(Face face, String text, int x, int y, int w, int h, int pixelPitch) {
        if (text.isEmpty() || text.codePointCount(0, text.length()) > w / 2
            || !PixelDigitRenderer.supportsReadoutGlyphs(text)) {
            return null;
        }

        boolean vfd = face == Face.VFD;
        boolean shallowVfd = vfd && h <= 28;
        for (int height = Math.min(face.maxHeight, h); height >= face.minHeight; height--) {
            float spill = vfd ? vfdFitInset(height) : 0f;
            // Allow for half-pixel segment alignment and leave a dark sample inside the glass rim.
            int inset = shallowVfd ? 2 : (vfd ? (int) Math.ceil(spill + (1 + pixelPitch) * 0.5f) : 0);
            if (height > h - 2 * inset) continue;
            int available = w - 2 * inset;
            int charW = Math.round(height * (shallowVfd ? .68f : face.aspect));
            int gap = Math.max(2, Math.round(height * (vfd ? 0.12f : 0.075f)));
            int width = measure(face, text, charW, height, gap);
            if (width <= available) {
                return new Layout(x + inset + (available - width) / 2, y + (h - height) / 2, charW, height, gap, width);
            }
        }
        return null;
    }

    private static void drawScaledLine(Face face, String text, int x, int y, int w, int h, int color, float sweep,
        Area glass) {
        if (text.isEmpty() || w <= 0 || h <= 0) return;
        int height = 20;
        int cell = Math.round(height * face.aspect);
        int gap = 2;
        int width = measure(face, text, cell, height, gap);
        Layout line = new Layout(0, 0, cell, height, gap, width);
        float scale = Math.min(w / (float) width, h / (float) height);
        float left = x + (w - width * scale) * .5f;
        float top = y + (h - height * scale) * .5f;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(left, top, 0);
            GL11.glScalef(scale, scale, 1f);
            drawBatch(() -> {
                Paint paint = new Paint(face, color, sweep, line);
                if (glass != null && paint.haloAlpha > 0) {
                    int gx = (int) Math.ceil((glass.x - left) / scale);
                    int gy = (int) Math.ceil((glass.y - top) / scale);
                    int right = (int) Math.floor((glass.x + glass.width - left) / scale);
                    int bottom = (int) Math.floor((glass.y + glass.height - top) / scale);
                    drawReadoutHalo(text, line, paint, new Area(gx, gy, right - gx, bottom - gy));
                }
                drawGlyphs(text, line, paint);
            });
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static int measure(Face face, String text, int width, int height, int gap) {
        int total = 0;
        for (int i = 0; i < text.length();) {
            int c = text.codePointAt(i);
            total += widthOf(face, c, width, height);
            i += Character.charCount(c);
            if (i < text.length()) total += gapBetween(face, c, text.codePointAt(i), gap);
        }
        return total;
    }

    private static int widthOf(Face face, int c, int width, int height) {
        switch (c) {
            case '.':
                return Math.max(2, Math.round(height * 0.15f));
            case ',':
            case ':':
                return Math.max(3, Math.round(height * .22f));
            case '°':
                return Math.max(3, Math.round(height * .22f));
            case ' ':
                return Math.max(3, Math.round(height * .34f));
            case '%':
                return width + 1;
            case '+':
            case '−':
            case '–':
            case '—':
            case '-':
            case '±':
            case '×':
            case '÷':
            case '=':
                return Math.max(4, Math.round(width * 0.86f));
            default:
                return width;
        }
    }

    private static int gapBetween(Face face, int left, int right, int gap) {
        if (left == ' ' || right == ' ') return 0;
        if (left == '.' || right == '.' || left == ',' || right == ',' || right == '%') return Math.max(1, gap - 1);
        if (face != Face.VFD && (left == ':' || right == ':')) return gap + 1;
        return gap;
    }

    private static void drawGlyphs(String text, Layout layout, Paint paint) {
        int x = layout.x;
        for (int i = 0; i < text.length();) {
            int c = text.codePointAt(i);
            int width = widthOf(paint.face, c, layout.charWidth, layout.height);
            if (c != ' ' && c != ReadoutText.FIGURE_SPACE) drawGlyph(c, x, layout.y, width, layout.height, paint);
            x += width;
            i += Character.charCount(c);
            if (i < text.length()) x += gapBetween(paint.face, c, text.codePointAt(i), layout.gap);
        }
    }

    private static void drawBatch(Runnable draw) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glBegin(GL11.GL_TRIANGLES);
            try {
                draw.run();
            } finally {
                GL11.glEnd();
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void drawGlyph(int c, float x, float y, float w, float h, Paint paint) {
        boolean digit = c >= '0' && c <= '9';
        if (digit && paint.digitElectrodes != null) {
            paint.miteredDigit(DIGIT_MASKS[c - '0'], x, y);
            return;
        }
        if (digit || c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z') {
            int mask = digit ? DIGIT_MASKS[c - '0'] : emittingLetterMask((char) c);
            if (digit && paint.haloMask == null) {
                drawSegments(DIGIT_MASKS[8] & ~mask, x, y, w, h, paint, false);
            }
            if (paint.face == Face.LED && !digit) {
                // All alphanumeric cells use the same six outside lenses as the numerals.
                // A half waist (K, R) has its own lens. Only a complete waist uses the long lens.
                int shared = (mask & 0x3f) | ((mask & MID) == MID ? MID : 0);
                paint.miteredDigit(shared, x, y);
                mask &= ~shared;
            }
            drawSegments(mask, x, y, w, h, paint, true);
        } else if (ReadoutText.SEGMENT_MARKS.indexOf(c) >= 0) {
            drawSymbol((char) c, x, y, w, h, paint);
        } else {
            // Separate annunciator electrodes share the digit's cell and optical material.
            float stroke = Math.max(.65f, paint.thickness * .65f);
            for (float[] wire : InstrumentStrokes.forCharacter((char) c)) {
                for (int i = 2; i < wire.length; i += 2) {
                    paint.bar(
                        x + wire[i - 2] * w,
                        y + wire[i - 1] * h,
                        x + wire[i] * w,
                        y + wire[i + 1] * h,
                        stroke,
                        true);
                }
            }
        }
    }

    // LED-Segment-ASCII's fourteen-electrode font in this renderer's contact order.
    // The mini glass wires k to the full left stem so its two arms stay visible.
    private static final int[] EMITTING_UPPER = { 0x00f7, 0x038f, 0x0039, 0x030f, 0x0079, 0x0071, 0x00bd, 0x00f6,
        0x0309, 0x001e, 0x2870, 0x0038, 0x0c36, 0x2436, 0x003f, 0x00f3, 0x203f, 0x20f3, 0x00ed, 0x0301, 0x003e, 0x1830,
        0x3036, 0x3c00, 0x00ee, 0x1809 };
    private static final int[] EMITTING_LOWER = { 0x0258, 0x2078, 0x00d8, 0x108e, 0x1058, 0x0ac0, 0x088e, 0x0270,
        0x0200, 0x1110, 0x2870, 0x0030, 0x02d4, 0x0250, 0x00dc, 0x0470, 0x0886, 0x0050, 0x2088, 0x0078, 0x001c, 0x1010,
        0x3014, 0x3c00, 0x018e, 0x1048 };

    private static int emittingLetterMask(char c) {
        // A half-cell bowl on the 14-segment font loses its counter at mini size (especially kPa and rpm).
        // Use the existing full-width seven-segment alternative where the same outer contacts carry it.
        switch (c) {
            case 'a':
                return 0xdf;
            case 'b':
                return 0xfc;
            case 'd':
                return 0xde;
            case 'e':
                return 0xfb;
            case 'g':
                return 0xef;
            case 'h':
                return 0xf4;
            case 'n':
                return 0xd4;
            case 'p':
                return 0xf3;
            case 'q':
                return 0xe7;
            case 's':
                return 0xed;
        }
        if (c == 'Y') return DIAGONAL_TOP_LEFT | DIAGONAL_TOP_RIGHT | CENTER_BOTTOM;
        return c >= 'a' ? EMITTING_LOWER[c - 'a'] : EMITTING_UPPER[c - 'A'];
    }

    private static Electrode[][] digitSizes(Face face) {
        Electrode[][] sizes = new Electrode[face.maxHeight + 1][];
        for (int h = face.minHeight; h <= face.maxHeight; h++) {
            int w = Math.round(h * face.aspect);
            sizes[h] = miteredElectrodes(w, h, Math.min(stemWidth(face, h), w * 0.37f), face);
        }
        return sizes;
    }

    private static float stemWidth(Face face, int height) {
        float proportion = face == Face.LED ? 0.15f : 0.084f;
        if (face == Face.VFD && height <= 21) return 2f;
        return Math.max(1.5f, Math.round(height * proportion));
    }

    private static float vfdFitInset(int height) {
        float halfCounter = Math.round(height * Face.VFD.aspect) * 0.5f - stemWidth(Face.VFD, height);
        return Math.min(height <= 24 ? 1.65f : 5.5f, halfCounter * 0.72f);
    }

    private static Electrode[] miteredElectrodes(float w, float h, float t, Face face) {
        float halfGap = 0.5f;
        float miterGap = 2f * halfGap * DIAG;
        float chamfer = face == Face.LED && w >= 18f ? 2f : 1f;
        float cutNear = (chamfer - miterGap) * 0.5f;
        float cutFar = (chamfer + miterGap) * 0.5f;

        Electrode top = new Electrode(
            true,
            chamfer,
            0,
            w - chamfer,
            0,
            w - cutFar,
            cutNear,
            w - t - miterGap,
            t,
            t + miterGap,
            t,
            cutFar,
            cutNear);

        // The middle electrode meets both uprights on a shared wedge at each end.
        float mid = h * 0.5f;
        float halfStem = t * 0.5f;
        float junctionSlope = 0.46f;
        float junctionX = t - halfStem * junctionSlope;
        float sideGap = halfGap * (float) Math.sqrt(1f + junctionSlope * junctionSlope);
        float upperJoin = mid - halfStem - sideGap / junctionSlope;
        float uprightTip = junctionX + junctionSlope * halfGap - sideGap;

        Electrode upperLeft = new Electrode(
            false,
            0,
            chamfer,
            cutNear,
            cutFar,
            t,
            t + miterGap,
            t,
            upperJoin,
            uprightTip,
            mid - halfGap,
            0,
            mid - halfGap);
        Electrode middle = new Electrode(
            true,
            junctionX + sideGap,
            mid,
            t + sideGap,
            mid - halfStem,
            w - t - sideGap,
            mid - halfStem,
            w - junctionX - sideGap,
            mid,
            w - t - sideGap,
            mid + halfStem,
            t + sideGap,
            mid + halfStem);

        return new Electrode[] { top, upperLeft.mirror(w, 0), upperLeft.mirror(w, h), top.mirror(0, h),
            upperLeft.mirror(0, h), upperLeft, middle };
    }

    private static void drawSegments(int mask, float x, float y, float w, float h, Paint p, boolean lit) {
        if (mask == 0) return;
        float t = p.thickness;
        boolean vfd = p.face == Face.VFD;
        float shorten = Math.max(0.5f, t * (vfd && h > 21 ? 0.67f : 0.36f));
        float midClearance = 0.5f;
        float l = x + t * 0.5f;
        float r = x + w - t * 0.5f;
        float top = y + t * 0.5f;
        float bottom = y + h - t * 0.5f;
        float m = x + w * 0.5f;
        float yMid = y + h * 0.5f;
        float split = Math.min(0.75f, t * 0.22f);

        if ((mask & TOP) != 0) p.bar(l + shorten, top, r - shorten, top, t, lit);
        if ((mask & BOTTOM) != 0) p.bar(l + shorten, bottom, r - shorten, bottom, t, lit);
        if ((mask & MID) == MID) {
            p.bar(l + shorten, yMid, r - shorten, yMid, t, lit);
        } else {
            if ((mask & MID_LEFT) != 0) p.bar(l + shorten, yMid, m - split, yMid, t, lit);
            if ((mask & MID_RIGHT) != 0) p.bar(m + split, yMid, r - shorten, yMid, t, lit);
        }
        if ((mask & LEFT_TOP) != 0) p.bar(l, top + shorten, l, yMid - midClearance, t, lit);
        if ((mask & LEFT_BOTTOM) != 0) p.bar(l, yMid + midClearance, l, bottom - shorten, t, lit);
        if ((mask & RIGHT_TOP) != 0) p.bar(r, top + shorten, r, yMid - midClearance, t, lit);
        if ((mask & RIGHT_BOTTOM) != 0) p.bar(r, yMid + midClearance, r, bottom - shorten, t, lit);
        if ((mask & CENTER_TOP) != 0) p.bar(m, top + shorten, m, yMid - midClearance, t, lit);
        if ((mask & CENTER_BOTTOM) != 0) p.bar(m, yMid + midClearance, m, bottom - shorten, t, lit);
        // Move the slants up to the contact. Long horizontal offsets leave a visible break on mini glass.
        shorten = Math.min(shorten, .5f);
        t = Math.max(1f, t * .76f);
        split = Math.min(split, .35f);
        if ((mask & DIAGONAL_TOP_LEFT) != 0) p.bar(l + shorten, top + shorten, m - split, yMid - split, t, lit);
        if ((mask & DIAGONAL_TOP_RIGHT) != 0) p.bar(r - shorten, top + shorten, m + split, yMid - split, t, lit);
        if ((mask & DIAGONAL_BOTTOM_LEFT) != 0) p.bar(m - split, yMid + split, l + shorten, bottom - shorten, t, lit);
        if ((mask & DIAGONAL_BOTTOM_RIGHT) != 0) p.bar(m + split, yMid + split, r - shorten, bottom - shorten, t, lit);
    }

    private static void drawSymbol(char c, float x, float y, float w, float h, Paint p) {
        boolean vfd = p.face == Face.VFD;
        float t = Math.min(p.thickness * (vfd ? 1f : 0.64f), w * 0.32f);
        float center = x + w / 2f;
        float middle = y + h / 2f;
        float radius = Math.min(w * 0.46f, Math.max(1.15f, p.thickness * 0.55f));
        float inset = vfd ? Math.min(t, w * .15f) : Math.max(0.9f, w * 0.14f);
        float left = x + inset;
        float right = x + w - inset;
        switch (c) {
            case '.':
                p.dot(center, y + h - radius, radius);
                break;
            case ',':
                p.bar(
                    center + radius * 0.3f,
                    y + h - radius * 2.4f,
                    center - radius * 0.4f,
                    y + h - radius * 0.48f,
                    radius * 1.15f,
                    true);
                break;
            case ':':
                p.dot(center, y + h * 0.32f, radius);
                p.dot(center, y + h * 0.68f, radius);
                break;
            case '°':
                float degreeRadius = Math.min(w * 0.44f, h * 0.10f);
                p.ring(center, y + degreeRadius * 1.15f, degreeRadius);
                break;
            case '/':
                p.bar(left, y + h - t, right, y + t, t, true);
                break;
            case '%': {
                float rateR = Math.min(w * 0.2f, h * 0.14f);
                p.ring(x + rateR, y + rateR * 1.1f, rateR);
                p.ring(x + w - rateR, y + h - rateR * 1.1f, rateR);
                p.bar(left, y + h - t, right, y + t, t * 0.68f, true);
                break;
            }
            case '+':
            case '±':
                float plusY = c == '+' ? middle : y + h * 0.37f;
                float arm = Math.min(w * 0.34f, h * 0.19f);
                p.bar(left, plusY, right, plusY, t, true);
                p.bar(center, plusY - arm, center, plusY + arm, t, true);
                if (c == '±') p.bar(left, y + h * 0.78f, right, y + h * 0.78f, t, true);
                break;
            case '×':
                float half = Math.min(w * (vfd ? 0.36f : 0.40f), h * 0.24f);
                p.bar(left, middle - half, right, middle + half, t, true);
                p.bar(left, middle + half, right, middle - half, t, true);
                break;
            case '÷':
                p.bar(left, middle, right, middle, t, true);
                p.dot(center, middle - h * 0.25f, Math.min(radius, h * 0.10f));
                p.dot(center, middle + h * 0.25f, Math.min(radius, h * 0.10f));
                break;
            case '=':
                float separation = h * (vfd ? 0.13f : 0.155f);
                p.bar(left, middle - separation, right, middle - separation, t, true);
                p.bar(left, middle + separation, right, middle + separation, t, true);
                break;
            case '-':
            case '−':
            case '–':
            case '—':
                p.bar(left, middle, right, middle, t, true);
                break;
        }
    }

    private static final class Layout {

        final int x;
        final int y;
        final int charWidth;
        final int height;
        final int gap;
        final int width;

        Layout(int x, int y, int charWidth, int height, int gap, int width) {
            this.x = x;
            this.y = y;
            this.charWidth = charWidth;
            this.height = height;
            this.gap = gap;
            this.width = width;
        }

        boolean sameGeometry(Layout other) {
            return other != null && x == other.x
                && y == other.y
                && charWidth == other.charWidth
                && height == other.height
                && gap == other.gap
                && width == other.width;
        }

    }

    private static final class Electrode {

        final boolean horizontal;
        final float[] vertices;
        final float middleX;
        final float middleY;
        final float width;
        final float height;

        Electrode(boolean horizontal, float... vertices) {
            this.horizontal = horizontal;
            this.vertices = vertices;
            float left = vertices[0], right = left;
            float top = vertices[1], bottom = top;
            for (int i = 2; i < vertices.length; i += 2) {
                left = Math.min(left, vertices[i]);
                right = Math.max(right, vertices[i]);
                top = Math.min(top, vertices[i + 1]);
                bottom = Math.max(bottom, vertices[i + 1]);
            }
            middleX = (left + right) * 0.5f;
            middleY = (top + bottom) * 0.5f;
            width = right - left;
            height = bottom - top;
        }

        Electrode mirror(float w, float h) {
            float[] reflected = vertices.clone();
            for (int i = 0; i < reflected.length; i += 2) {
                if (w > 0f) reflected[i] = w - reflected[i];
                if (h > 0f) reflected[i + 1] = h - reflected[i + 1];
            }
            return new Electrode(horizontal, reflected);
        }

        void draw(float x, float y, float lengthChange, float thicknessChange, int color) {
            float sx = 1f + (horizontal ? lengthChange : thicknessChange) / width;
            float sy = 1f + (horizontal ? thicknessChange : lengthChange) / height;
            float left = x + middleX * (1f - sx);
            float top = y + middleY * (1f - sy);
            setColor(color);
            for (int i = 2; i + 3 < vertices.length; i += 2) {
                triangle(
                    left + vertices[0] * sx,
                    top + vertices[1] * sy,
                    left + vertices[i] * sx,
                    top + vertices[i + 1] * sy,
                    left + vertices[i + 2] * sx,
                    top + vertices[i + 3] * sy);
            }
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof Electrode)) return false;
            Electrode other = (Electrode) obj;
            return horizontal == other.horizontal && Arrays.equals(vertices, other.vertices);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(vertices) + Boolean.hashCode(horizontal);
        }
    }

    private static final class Paint {

        final Face face;
        final int color;
        final int ghost;
        final int haloAlpha;
        final float sweep;
        final int x;
        final int y;
        final int width;
        final int height;
        final float thickness;
        final float haloReach;
        final Electrode[] digitElectrodes;
        HaloMask haloMask;

        Paint(Face face, int color, float sweep, Layout layout) {
            this.face = face;
            this.color = color;
            this.ghost = PixelDigitRenderer.withAlpha(color, (color >>> 24) * (face == Face.VFD ? 0x14 : 0x18) / 255);
            this.haloAlpha = Math
                .min(255, Math.round((face == Face.VFD ? NEAR_ALPHA_VFD : NEAR_ALPHA_LED) * UiClock.glowIntensity()));
            this.sweep = sweep;
            this.x = layout.x;
            this.y = layout.y;
            this.width = layout.width;
            this.height = layout.height;
            this.thickness = stemWidth(face, height);
            // The glass scatters beyond the electrode cutout, even on a short panel.
            this.haloReach = face == Face.VFD ? Math.min(7.5f, 1.8f + height * .21f)
                : Math.min(6.5f, 1.4f + height * .19f);
            this.digitElectrodes = face == Face.LED ? LED_DIGITS[height] : null;
        }

        int lightAt(float px, float py) {
            if (sweep >= 1f) return color;
            float position = face == Face.VFD ? (px - x) / width : (py - y) / height;
            float distance = position - (sweep * 1.28f - 0.14f);
            if (distance >= 0.14f) return PixelDigitRenderer.darken(color, face == Face.LED ? 0.76f : 0.62f);
            float energy = Math.max(0f, 1f - Math.abs(distance) / 0.14f);
            return PixelDigitRenderer.brighten(color, energy * 0.36f);
        }

        void miteredDigit(int mask, float x, float y) {
            for (int i = 0; i < DIGIT_ELECTRODES.length; i++) {
                Electrode electrode = digitElectrodes[i];
                boolean lit = (mask & DIGIT_ELECTRODES[i]) != 0;
                electrode(electrode, x, y, lit);
            }
        }

        private void electrode(Electrode shape, float x, float y, boolean lit) {
            if (lit) {
                drawLitElectrode(shape, x, y);
            } else if (haloMask == null) {
                shape.draw(x, y, 0f, 0f, ghost);
            }
        }

        private void drawLitElectrode(Electrode electrode, float x, float y) {
            if (haloMask != null) {
                haloMask.polygon(x, y, haloReach, electrode.vertices);
                return;
            }
            int light = lightAt(x + electrode.middleX, y + electrode.middleY);
            electrode.draw(x, y, 0f, 0f, light);
            float stem = electrode.horizontal ? electrode.height : electrode.width;
            if (stem >= 2f) {
                electrode.draw(x, y, -stem * 0.62f, -stem * 0.48f, PixelDigitRenderer.brighten(light, 0.30f));
            }
        }

        void bar(float x0, float y0, float x1, float y1, float t, boolean lit) {
            x0 = halfPixel(x0);
            y0 = halfPixel(y0);
            x1 = halfPixel(x1);
            y1 = halfPixel(y1);
            float cap = face == Face.LED ? 0.20f : 0.13f;
            float tip = face == Face.LED ? 0.60f : 0f;
            if (!lit) {
                stroke(x0, y0, x1, y1, t, cap, tip, ghost);
                return;
            }
            if (haloMask != null) {
                stroke(x0, y0, x1, y1, t, cap, tip, 0, haloMask, haloReach);
                return;
            }
            int light = lightAt((x0 + x1) / 2f, (y0 + y1) / 2f);
            stroke(x0, y0, x1, y1, t, cap, tip, light);
            if (t >= 2f) {
                int core = PixelDigitRenderer.brighten(light, face == Face.VFD ? 0.44f : 0.30f);
                float coreWidth = face == Face.VFD ? Math.max(1f, halfPixel(t * 0.48f)) : halfPixel(t * 0.50f);
                stroke(x0, y0, x1, y1, coreWidth, cap * 1.6f, tip, core);
            }
        }

        void dot(float px, float py, float r) {
            if (haloMask != null) {
                haloMask.circle(px, py, r, haloReach);
                return;
            }
            int light = lightAt(px, py);
            circle(px, py, r, 0f, light);
            if (face == Face.VFD && r >= 1.65f) {
                circle(px, py, r * 0.45f, 0f, PixelDigitRenderer.brighten(light, 0.44f));
            }
        }

        void ring(float px, float py, float r) {
            float inner = r * 0.45f;
            if (haloMask != null) {
                haloMask.circle(px, py, r, haloReach);
                haloMask.circle(px, py, inner, Math.min(inner, haloReach));
                return;
            }
            circle(px, py, r, inner, lightAt(px, py));
        }
    }

    private static void drawOpticalBlock(float left, float top, float right, float bottom, int color) {
        setColor(color);
        triangle(left, top, right, top, right, bottom);
        triangle(left, top, right, bottom, left, bottom);
    }

    private static int haloColor(int light, float alpha) {
        return PixelDigitRenderer.withAlpha(light, Math.round((light >>> 24) * alpha / 255f));
    }

    private static void drawReadoutHalo(String text, Layout layout, Paint paint, Area glass) {
        int pad = (int) Math.ceil(paint.haloReach + 0.5f);
        int left = Math.max(glass.x, layout.x - pad);
        int top = Math.max(glass.y, layout.y - pad);
        int right = Math.min(glass.x + glass.width, layout.x + layout.width + pad);
        int bottom = Math.min(glass.y + glass.height, layout.y + layout.height + pad);
        int width = right - left;
        if (width <= 0 || bottom <= top) return;
        int size = width * (bottom - top);
        byte[] pixels = HALO_PIXELS.get();
        if (pixels == null || pixels.length < size) {
            pixels = new byte[size];
            HALO_PIXELS.set(pixels);
        } else {
            Arrays.fill(pixels, 0, size, (byte) 0);
        }

        int glyphX = layout.x;
        for (int i = 0; i < text.length();) {
            int c = text.codePointAt(i);
            i += Character.charCount(c);
            int glyphWidth = widthOf(paint.face, c, layout.charWidth, layout.height);
            if (c != ' ' && c != ReadoutText.FIGURE_SPACE) {
                HaloMask mask = glyphHalo(c, glyphWidth, layout.height, pad, paint);
                mask.merge(pixels, left, top, right, bottom, glyphX - pad, layout.y - pad);
            }
            glyphX += glyphWidth;
            if (i < text.length()) glyphX += gapBetween(paint.face, c, text.codePointAt(i), layout.gap);
        }

        // A final sample at the glass edge tapers into the rim on very short LED windows.
        for (int py = top; py < bottom; py++) {
            int row = (py - top) * width;
            int edgeY = Math.min(py - glass.y, glass.y + glass.height - 1 - py);
            int px = left;
            while (px < right) {
                int level = glassLevel(pixels[row + px - left], px, glass, edgeY);
                int end = px + 1;
                while (end < right && glassLevel(pixels[row + end - left], end, glass, edgeY) == level) end++;
                if (level > 0) {
                    int light = paint.lightAt((px + end) * 0.5f, py + 0.5f);
                    int color = haloColor(light, paint.haloAlpha * level / (float) HALO_LEVELS);
                    drawOpticalBlock(px, py, end, py + 1, color);
                }
                px = end;
            }
        }
    }

    private static int glassLevel(int level, int x, Area glass, int edgeY) {
        // Taper only the reflected light in the last three glass samples. The lit electrode keeps its edge.
        int edge = Math.min(edgeY, Math.min(x - glass.x, glass.x + glass.width - 1 - x));
        if (edge == 0) return 0;
        if (edge == 1) return (level * 3 + 4) / 8;
        return edge == 2 ? (level * 7 + 4) / 8 : level;
    }

    private static HaloMask glyphHalo(int c, int width, int height, int pad, Paint paint) {
        HaloKey key = new HaloKey(paint.face, c, width, height, PixelDigitRenderer.faceGlyph(c));
        synchronized (HALO_MASKS) {
            HaloMask mask = HALO_MASKS.get(key);
            if (mask != null) return mask;
            mask = new HaloMask(width, height, pad);
            paint.haloMask = mask;
            try {
                drawGlyph(c, 0, 0, width, height, paint);
            } finally {
                paint.haloMask = null;
            }
            HALO_MASKS.put(key, mask);
            return mask;
        }
    }

    private static final class HaloKey {

        final Face face;
        final int glyph;
        final int width;
        final int height;
        final String[] rows;

        HaloKey(Face face, int glyph, int width, int height, String[] rows) {
            this.face = face;
            this.glyph = glyph;
            this.width = width;
            this.height = height;
            this.rows = rows;
        }

        @Override
        public boolean equals(Object obj) {
            if (!(obj instanceof HaloKey)) return false;
            HaloKey other = (HaloKey) obj;
            return face == other.face && glyph == other.glyph
                && width == other.width
                && height == other.height
                && rows == other.rows;
        }

        @Override
        public int hashCode() {
            int geometry = ((face.hashCode() * 31 + glyph) * 31 + width) * 31 + height;
            return geometry * 31 + System.identityHashCode(rows);
        }
    }

    private static final class HaloMask {

        final int pad;
        final int width;
        final int height;
        final byte[] levels;

        HaloMask(int glyphWidth, int glyphHeight, int pad) {
            this.pad = pad;
            this.width = glyphWidth + 2 * pad;
            this.height = glyphHeight + 2 * pad;
            this.levels = new byte[width * height];
        }

        void polygon(float x, float y, float reach, float... vertices) {
            int last = vertices.length - 2;
            for (int i = 0; i < vertices.length; i += 2) {
                edge(x + vertices[last], y + vertices[last + 1], x + vertices[i], y + vertices[i + 1], reach);
                last = i;
            }
        }

        void circle(float x, float y, float radius, float reach) {
            int last = CIRCLE_X.length - 1;
            for (int i = 0; i < CIRCLE_X.length; i++) {
                edge(
                    x + CIRCLE_X[last] * radius,
                    y + CIRCLE_Y[last] * radius,
                    x + CIRCLE_X[i] * radius,
                    y + CIRCLE_Y[i] * radius,
                    reach);
                last = i;
            }
        }

        void edge(float ax, float ay, float bx, float by, float reach) {
            float dx = bx - ax;
            float dy = by - ay;
            float lengthSquared = dx * dx + dy * dy;
            if (lengthSquared <= 0f || reach <= 0f) return;
            int left = Math.max(-pad, (int) Math.floor(Math.min(ax, bx) - reach));
            int top = Math.max(-pad, (int) Math.floor(Math.min(ay, by) - reach));
            int right = Math.min(width - pad, (int) Math.ceil(Math.max(ax, bx) + reach));
            int bottom = Math.min(height - pad, (int) Math.ceil(Math.max(ay, by) + reach));
            float reachSquared = reach * reach;
            for (int y = top; y < bottom; y++) {
                int row = (y + pad) * width + pad;
                float py = y + 0.5f - ay;
                for (int x = left; x < right; x++) {
                    float px = x + 0.5f - ax;
                    // Clamp to the segment endpoints, so a corner has the same reach as a straight edge.
                    float along = V8MotionClock.clamp01((px * dx + py * dy) / lengthSquared);
                    float offX = px - along * dx;
                    float offY = py - along * dy;
                    float distanceSquared = offX * offX + offY * offY;
                    if (distanceSquared < reachSquared) {
                        float remaining = 1f - (float) Math.sqrt(distanceSquared) / reach;
                        int level = Math.round(HALO_LEVELS * remaining * (.34f + .66f * remaining));
                        int index = row + x;
                        levels[index] = (byte) Math.max(levels[index], level);
                    }
                }
            }
        }

        void merge(byte[] target, int left, int top, int right, int bottom, int x, int y) {
            int endX = Math.min(x + width, right);
            int endY = Math.min(y + height, bottom);
            for (int py = Math.max(y, top); py < endY; py++) {
                int sourceRow = (py - y) * width - x;
                int targetRow = (py - top) * (right - left) - left;
                for (int px = Math.max(x, left); px < endX; px++) {
                    int index = targetRow + px;
                    target[index] = (byte) Math.max(target[index], levels[sourceRow + px]);
                }
            }
        }
    }

    private static void haloCircle(float x, float y, float radius, float inner, int light, int alpha, float scale) {
        for (int band = 0; band < HALO_RADIUS.length; band++) {
            circle(x, y, radius + HALO_RADIUS[band] * scale, inner, haloColor(light, alpha * HALO_WEIGHT[band]));
        }
    }

    private static float halfPixel(float coordinate) {
        return Math.round(coordinate * 2f) / 2f;
    }

    /** The cut ends give each optical segment its own edge. */
    private static void stroke(float x0, float y0, float x1, float y1, float t, float capRatio, float tipRatio,
        int color) {
        stroke(x0, y0, x1, y1, t, capRatio, tipRatio, color, null, 0f);
    }

    private static void stroke(float x0, float y0, float x1, float y1, float t, float capRatio, float tipRatio,
        int color, HaloMask halo, float reach) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length <= 0.001f) return;
        float radius = t / 2f;
        float nx = -dy / length * radius;
        float ny = dx / length * radius;
        float cap = Math.min(0.48f, t * capRatio / length);
        float ax = x0 + dx * cap;
        float ay = y0 + dy * cap;
        float bx = x1 - dx * cap;
        float by = y1 - dy * cap;
        float tipX = nx * tipRatio;
        float tipY = ny * tipRatio;

        if (halo != null) {
            halo.polygon(
                0f,
                0f,
                reach,
                x0 - tipX,
                y0 - tipY,
                ax - nx,
                ay - ny,
                bx - nx,
                by - ny,
                x1 - tipX,
                y1 - tipY,
                x1 + tipX,
                y1 + tipY,
                bx + nx,
                by + ny,
                ax + nx,
                ay + ny,
                x0 + tipX,
                y0 + tipY);
            return;
        }
        setColor(color);
        if (cap > 0f) {
            triangle(x0 - tipX, y0 - tipY, ax - nx, ay - ny, ax + nx, ay + ny);
            triangle(x1 + tipX, y1 + tipY, bx + nx, by + ny, bx - nx, by - ny);
            if (tipRatio > 0f) {
                triangle(x0 - tipX, y0 - tipY, ax + nx, ay + ny, x0 + tipX, y0 + tipY);
                triangle(x1 + tipX, y1 + tipY, bx - nx, by - ny, x1 - tipX, y1 - tipY);
            }
        }
        triangle(ax - nx, ay - ny, bx - nx, by - ny, bx + nx, by + ny);
        triangle(ax - nx, ay - ny, bx + nx, by + ny, ax + nx, ay + ny);
    }

    private static void circle(float x, float y, float outer, float inner, int color) {
        setColor(color);
        for (int i = 0; i < CIRCLE_X.length; i++) {
            int next = (i + 1) % CIRCLE_X.length;
            float dx = CIRCLE_X[i];
            float dy = CIRCLE_Y[i];
            float ex = CIRCLE_X[next];
            float ey = CIRCLE_Y[next];
            triangle(x + dx * inner, y + dy * inner, x + dx * outer, y + dy * outer, x + ex * outer, y + ey * outer);
            if (inner > 0f) {
                triangle(
                    x + dx * inner,
                    y + dy * inner,
                    x + ex * outer,
                    y + ey * outer,
                    x + ex * inner,
                    y + ey * inner);
            }
        }
    }

    private static void setColor(int color) {
        GL11.glColor4ub((byte) (color >>> 16), (byte) (color >>> 8), (byte) color, (byte) (color >>> 24));
    }

    private static void triangle(float ax, float ay, float bx, float by, float cx, float cy) {
        GL11.glVertex2f(ax, ay);
        GL11.glVertex2f(bx, by);
        GL11.glVertex2f(cx, cy);
    }
}
