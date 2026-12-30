// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GLContext;

import com.cleanroommc.modularui.utils.Alignment;
import com.miaokatze.miaoui.core.UiClock;

/** Bent cathode paths and their fixed-function drawing primitives. */
final class TubeCathodes {

    private static final float CAP_HEIGHT = .065f;
    private static final float BASELINE = .935f;

    // The centerlines share the same projection and the same cap height and baseline.
    private static final float[][][] DIGITS = {
        { curve(
            .50f,
            CAP_HEIGHT,
            .77f,
            CAP_HEIGHT,
            .86f,
            .232f,
            .86f,
            .50f,
            .86f,
            .768f,
            .77f,
            BASELINE,
            .50f,
            BASELINE,
            .23f,
            BASELINE,
            .14f,
            .768f,
            .14f,
            .50f,
            .14f,
            .232f,
            .23f,
            CAP_HEIGHT,
            .50f,
            CAP_HEIGHT) },
        { curve(.255f, .223f, .36f, .184f, .46f, .115f, .525f, CAP_HEIGHT, .525f, .34f, .525f, .66f, .525f, BASELINE),
            { .27f, BASELINE, .735f, BASELINE } },
        { curve(
            .153f,
            .235f,
            .216f,
            .122f,
            .35f,
            CAP_HEIGHT,
            .516f,
            CAP_HEIGHT,
            .711f,
            CAP_HEIGHT,
            .838f,
            .149f,
            .838f,
            .285f,
            .838f,
            .465f,
            .477f,
            .60f,
            .25f,
            .791f,
            .19f,
            .84f,
            .146f,
            .888f,
            .146f,
            BASELINE,
            .37f,
            BASELINE,
            .64f,
            BASELINE,
            .854f,
            BASELINE) },
        { curve(
            .161f,
            .198f,
            .25f,
            .102f,
            .369f,
            CAP_HEIGHT,
            .517f,
            CAP_HEIGHT,
            .713f,
            CAP_HEIGHT,
            .823f,
            .149f,
            .823f,
            .279f,
            .823f,
            .411f,
            .697f,
            .478f,
            .465f,
            .478f,
            .695f,
            .478f,
            .854f,
            .553f,
            .854f,
            .713f,
            .854f,
            .853f,
            .736f,
            BASELINE,
            .511f,
            BASELINE,
            .355f,
            BASELINE,
            .224f,
            .887f,
            .149f,
            .79f) },
        { curve(.656f, CAP_HEIGHT, .53f, .208f, .297f, .431f, .139f, .609f, .373f, .609f, .632f, .609f, .871f, .609f),
            { .656f, CAP_HEIGHT, .656f, BASELINE } },
        { curve(
            .827f,
            CAP_HEIGHT,
            .617f,
            CAP_HEIGHT,
            .385f,
            CAP_HEIGHT,
            .182f,
            CAP_HEIGHT,
            .172f,
            .22f,
            .16f,
            .359f,
            .148f,
            .472f,
            .246f,
            .434f,
            .379f,
            .41f,
            .511f,
            .41f,
            .716f,
            .41f,
            .854f,
            .494f,
            .854f,
            .657f,
            .854f,
            .835f,
            .728f,
            BASELINE,
            .506f,
            BASELINE,
            .351f,
            BASELINE,
            .229f,
            .884f,
            .146f,
            .795f) },
        { curve(
            .762f,
            .116f,
            .698f,
            .082f,
            .628f,
            CAP_HEIGHT,
            .539f,
            CAP_HEIGHT,
            .289f,
            CAP_HEIGHT,
            .144f,
            .245f,
            .144f,
            .554f,
            .144f,
            .798f,
            .262f,
            BASELINE,
            .506f,
            BASELINE,
            .733f,
            BASELINE,
            .855f,
            .815f,
            .855f,
            .659f,
            .855f,
            .487f,
            .701f,
            .403f,
            .518f,
            .403f,
            .35f,
            .403f,
            .226f,
            .463f,
            .149f,
            .55f) },
        { curve(
            .143f,
            CAP_HEIGHT,
            .37f,
            CAP_HEIGHT,
            .626f,
            CAP_HEIGHT,
            .856f,
            CAP_HEIGHT,
            .796f,
            .208f,
            .657f,
            .366f,
            .556f,
            .516f,
            .474f,
            .647f,
            .445f,
            .781f,
            .445f,
            BASELINE) },
        { curve(
            .50f,
            .461f,
            .696f,
            .426f,
            .816f,
            .354f,
            .816f,
            .248f,
            .816f,
            .12f,
            .689f,
            CAP_HEIGHT,
            .50f,
            CAP_HEIGHT,
            .311f,
            CAP_HEIGHT,
            .184f,
            .12f,
            .184f,
            .248f,
            .184f,
            .354f,
            .304f,
            .426f,
            .50f,
            .461f,
            .729f,
            .507f,
            .872f,
            .589f,
            .872f,
            .738f,
            .872f,
            .866f,
            .734f,
            BASELINE,
            .50f,
            BASELINE,
            .266f,
            BASELINE,
            .128f,
            .866f,
            .128f,
            .738f,
            .128f,
            .589f,
            .271f,
            .507f,
            .50f,
            .461f) },
        { curve(
            .238f,
            .884f,
            .302f,
            .918f,
            .372f,
            BASELINE,
            .461f,
            BASELINE,
            .711f,
            BASELINE,
            .856f,
            .755f,
            .856f,
            .446f,
            .856f,
            .202f,
            .738f,
            CAP_HEIGHT,
            .494f,
            CAP_HEIGHT,
            .267f,
            CAP_HEIGHT,
            .145f,
            .185f,
            .145f,
            .341f,
            .145f,
            .513f,
            .299f,
            .597f,
            .482f,
            .597f,
            .65f,
            .597f,
            .774f,
            .537f,
            .851f,
            .45f) } };
    // Small offsets balance the silhouette and the projected length of each bend.
    private static final float[] OPTICAL_OFFSET = { 0f, .003f, -.006f, -.049f, -.022f, .010f, .027f, -.034f, 0f,
        -.027f };
    private static final float[][] MINUS = { { .23f, .50f, .77f, .50f } };
    private static final float[][] PLUS = { { .23f, .50f, .77f, .50f }, { .50f, .32f, .50f, .68f } };
    private static final float[][] PLUS_MINUS = { { .16f, .32f, .84f, .32f }, { .50f, .08f, .50f, .55f },
        { .16f, .83f, .84f, .83f } };
    private static final float[][] SLASH = { { .22f, .88f, .78f, .12f } };
    private static final float[][] MULTIPLY = { { .19f, .24f, .81f, .76f }, { .19f, .76f, .81f, .24f } };
    private static final float[][] DIVIDE = { { .16f, .50f, .84f, .50f },
        { .40f, .11f, .60f, .11f, .60f, .23f, .40f, .23f, .40f, .11f },
        { .40f, .77f, .60f, .77f, .60f, .89f, .40f, .89f, .40f, .77f } };
    private static final float[][] EQUAL = { { .15f, .33f, .85f, .33f }, { .15f, .67f, .85f, .67f } };
    private static final float[][] DEGREE = {
        curve(.50f, .08f, .90f, .08f, .90f, .405f, .50f, .405f, .10f, .405f, .10f, .08f, .50f, .08f) };
    private static final float[][] K = { { .19f, .07f, .19f, .93f }, { .85f, .10f, .19f, .55f, .87f, .93f } };
    private static final float[][] PERCENT = { { .19f, .89f, .81f, .11f },
        curve(.29f, .09f, .57f, .09f, .57f, .37f, .29f, .37f, .01f, .37f, .01f, .09f, .29f, .09f),
        curve(.71f, .63f, .99f, .63f, .99f, .91f, .71f, .91f, .43f, .91f, .43f, .63f, .71f, .63f) };
    // The positions of the real wires remain fixed when the lit digit changes.
    private static final String STACK = "6295173084";
    private static final int ROUND_SEGMENTS = 16;
    private static final Map<ContextCapabilities, WireHalo> WIRE_HALOS = new WeakHashMap<>();

    private TubeCathodes() {}

    static boolean isDigit(char ch) {
        return ch >= '0' && ch <= '9';
    }

    static boolean isSeparator(char ch) {
        return ch == '.' || ch == ':' || ch == ',';
    }

    static boolean isSign(char ch) {
        return ch == '+' || ch == '-' || ch == '\u2212' || ch == '\u00B1';
    }

    static boolean isPanelSymbol(char ch) {
        return isSign(ch) || ch == '%' || ch == '\u00B0' || ch == '/' || ch == '\u00D7' || ch == '\u00F7' || ch == '=';
    }

    static boolean supportsGlyph(char ch) {
        return wires(ch).length > 0 || isSeparator(ch) || Character.isWhitespace(ch);
    }

    static void drawGlyph(char current, char previous, float mix, int x, int y, int w, int h, int color,
        float intensity, float flare) {
        drawGlyph(current, previous, mix, x, y, w, h, color, intensity, flare, 1);
    }

    static void drawGlyph(char current, char previous, float mix, int x, int y, int w, int h, int color,
        float intensity, float flare, int pixelPitch) {
        if (w < 3 || h < 9 || intensity <= .02f) return;
        float previousCharge = previous == current ? 0f : intensity * remainingCharge(mix);
        float currentCharge = intensity * (previous == current ? 1f : V8MotionClock.clamp01(mix));
        float glow = wireGlow(color);
        if (glow > 0f) {
            begin();
            try {
                WireHalo halo = prepareHalo(x, y, w, h);
                addGlyphHalo(halo, previous, x, y, w, h, previousCharge * glow, pixelPitch);
                addGlyphHalo(halo, current, x, y, w, h, currentCharge * glow * flareMultiplier(flare), pixelPitch);
                halo.draw(haloColor(color));
            } finally {
                end();
            }
        }
        if (previous != current) {
            drawGlyphLayer(previous, x, y, w, h, color, previousCharge, pixelPitch);
        }
        drawGlyphLayer(current, x, y, w, h, color, currentCharge, pixelPitch);
    }

    private static void drawGlyphLayer(char ch, int x, int y, int w, int h, int color, float intensity,
        int pixelPitch) {
        if (intensity <= .02f || Character.isWhitespace(ch)) return;
        float[][] paths = wires(ch);
        begin();
        try {
            if (isSeparator(ch)) {
                float radius = pixelPitch > 1 ? 1.55f : Math.min(1.35f, (w - .2f) / 3.7f);
                float lower = y + Math.min(h * .85f, h - radius * 1.85f);
                drawSeparator(ch, x + w * .5f, y + h * .46f, lower, radius, color, intensity, pixelPitch);
            } else if (w >= 6) {
                float cw = glyphWidth(w, h);
                float chh = Math.min(h - 2f, cw * 2.0f);
                drawDischarge(
                    paths,
                    alignX(ch, x + (w - cw) / 2, cw),
                    y + (h - chh) / 2,
                    cw,
                    chh,
                    color,
                    intensity,
                    pixelPitch);
            }
        } finally {
            end();
        }
    }

    static void drawUnlitGlyph(char ch, int x, int y, int w, int h, int color) {
        if (w < 6 || h < 9 || Character.isWhitespace(ch)) return;
        float[][] paths = wires(ch);
        if (paths.length == 0) return;
        float cw = Math.min(w - 2f, (h - 2f) * .65f);
        float chh = Math.min(h - 2f, cw * 2.0f);
        begin();
        try {
            drawPaths(paths, alignX(ch, x + (w - cw) / 2, cw), y + (h - chh) / 2, cw, chh, .28f, .28f, color);
        } finally {
            end();
        }
    }

    static void drawLine(String value, int x, int y, int w, int h, int color, Alignment alignment) {
        if (value.isEmpty() || w < 2 || h < 2) return;
        float cell = Math.min(h * .56f, w / (float) value.length());
        float height = Math.min(h, cell / .56f);
        float left = x + (w - cell * value.length()) * alignment.x;
        float top = y + (h - height) * alignment.y;
        begin();
        try {
            for (int i = 0; i < value.length(); i++) {
                char ch = value.charAt(i);
                drawDischarge(wires(ch), left + cell * i, top, cell, height, color, 1f, 1);
            }
        } finally {
            end();
        }
    }

    static void drawStack(char current, char previous, float mix, float x, float y, float w, float h, int color,
        float flare, int pixelPitch) {
        float currentCharge = current == previous ? 1f : V8MotionClock.clamp01(mix);
        float previousCharge = current == previous ? 0f : remainingCharge(mix);
        float glow = wireGlow(color);
        if (glow > 0f && (current != ' ' || previous != ' ')) {
            WireHalo halo = prepareHalo(x, y, w, h);
            addStackHalo(halo, previous, x, y, w, h, previousCharge * glow, pixelPitch);
            addStackHalo(halo, current, x, y, w, h, currentCharge * glow * flareMultiplier(flare), pixelPitch);
            halo.draw(haloColor(color));
        }
        float metalVisibility = Math.min(1f, .58f + h * .021f);
        for (int level = 0; level < STACK.length(); level++) {
            char ch = STACK.charAt(level);
            float depth = level / (float) (STACK.length() - 1);
            float wireX = alignX(ch, x, w);
            float[][] paths = wires(ch);
            int metal = V8MotionClock.mixArgb(0x284D4945, 0x5F817060, depth);
            float wireRadius = pixelPitch > 1 ? .52f + depth * .15f : .18f + depth * .09f;
            float wireEdge = pixelPitch > 1 ? .51f : .21f;
            drawPaths(paths, wireX, y, w, h, wireRadius, wireEdge, opacity(metal, metalVisibility));

            float charge = ch == current ? currentCharge : (ch == previous ? previousCharge : 0f);
            if (charge > .02f) {
                drawDischarge(paths, wireX, y, w, h, color, charge, pixelPitch);
            }
        }
        if (previous != ' ' && !isDigit(previous) && previousCharge > .02f) {
            drawDischarge(wires(previous), x, y, w, h, color, previousCharge, pixelPitch);
        }
        if (current != ' ' && !isDigit(current) && currentCharge > .02f) {
            drawDischarge(wires(current), x, y, w, h, color, currentCharge, pixelPitch);
        }
    }

    private static float alignX(char ch, float x, float w) {
        return isDigit(ch) ? x + w * OPTICAL_OFFSET[ch - '0'] : x;
    }

    private static float remainingCharge(float mix) {
        float remaining = 1f - V8MotionClock.clamp01(mix);
        return remaining * remaining;
    }

    private static float[][] wires(char ch) {
        if (isDigit(ch)) return DIGITS[ch - '0'];
        switch (ch) {
            case '+':
                return PLUS;
            case '-':
            case '\u2212':
                return MINUS;
            case '\u00B1':
                return PLUS_MINUS;
            case '%':
                return PERCENT;
            case '\u00B0':
                return DEGREE;
            case '/':
                return SLASH;
            case '\u00D7':
                return MULTIPLY;
            case '\u00F7':
                return DIVIDE;
            case '=':
                return EQUAL;
            case 'K':
                return K;
            default:
                return InstrumentStrokes.forCharacter(ch);
        }
    }

    private static float glyphWidth(int w, int h) {
        return Math.min(w - 2f, (h - 2f) * .65f);
    }

    private static float orangeRadius(float width, int pixelPitch) {
        return Math.max(Math.max(.49f, width * .060f) * .81f, pixelPitch > 1 ? 1.02f : 0f);
    }

    private static float wireGlow(int color) {
        return Math.min(1.35f, UiClock.glowIntensity()) * (color >>> 24) / 255f;
    }

    private static float flareMultiplier(float flare) {
        return 1f + V8MotionClock.clamp01(flare) * .28f;
    }

    private static void drawDischarge(float[][] paths, float x, float y, float w, float h, int color, float intensity,
        int pixelPitch) {
        float gauge = Math.max(.49f, w * .060f);
        float light = V8MotionClock.clamp01(intensity) * (color >>> 24) / 255f;
        int neon = color | 0xFF000000;
        drawPaths(
            paths,
            x,
            y,
            w,
            h,
            orangeRadius(w, pixelPitch),
            pixelPitch > 1 ? .49f : .38f,
            opacity(neon, light * .98f));
        int hot = V8MotionClock.mixArgb(neon, 0xFFFFF1D0, .90f);
        float coreRadius = Math.max(gauge * .49f, pixelPitch > 1 ? .76f : 0f);
        drawPaths(paths, x, y, w, h, coreRadius, pixelPitch > 1 ? .49f : .29f, opacity(hot, light));
    }

    private static int haloColor(int neon) {
        return V8MotionClock.mixArgb(neon, 0xFFFFAD5C, .24f);
    }

    private static void addGlyphHalo(WireHalo halo, char ch, int x, int y, int w, int h, float strength, int pitch) {
        if (strength <= 0f || Character.isWhitespace(ch) || isSeparator(ch)) return;
        float[][] paths = wires(ch);
        if (paths.length > 0 && w >= 6) {
            float cw = glyphWidth(w, h);
            float chh = Math.min(h - 2f, cw * 2.0f);
            halo.addPaths(
                paths,
                alignX(ch, x + (w - cw) / 2, cw),
                y + (h - chh) / 2,
                cw,
                chh,
                orangeRadius(cw, pitch),
                strength);
        }
    }

    private static void addStackHalo(WireHalo halo, char ch, float x, float y, float w, float h, float strength,
        int pitch) {
        if (strength <= 0f || ch == ' ') return;
        halo.addPaths(wires(ch), alignX(ch, x, w), y, w, h, orangeRadius(w, pitch), strength);
    }

    private static WireHalo prepareHalo(float x, float y, float width, float height) {
        ContextCapabilities context = GLContext.getCapabilities();
        WireHalo halo;
        synchronized (WIRE_HALOS) {
            halo = WIRE_HALOS.computeIfAbsent(context, unused -> new WireHalo());
        }
        halo.reset(x, y, width, height);
        return halo;
    }

    /** One tube's reusable alpha mask. Each lit segment stamps a wider round-ended stroke. */
    private static final class WireHalo {

        private static final float STEP = .5f;
        private int[] coverage = new int[0];
        private IntBuffer upload;
        private float left;
        private float top;
        private int columns;
        private int rows;
        private int texture;
        private int textureWidth;
        private int textureHeight;
        private boolean visible;

        void reset(float x, float y, float w, float h) {
            float pad = 7f + w * .10f;
            left = x - pad;
            top = y - pad;
            columns = (int) Math.ceil((w + pad * 2f) / STEP);
            rows = (int) Math.ceil((h + pad * 2f) / STEP);
            int size = columns * rows;
            if (coverage.length < size) coverage = new int[size];
            // Sample the same white RGB at the border, with zero coverage outside the wires.
            Arrays.fill(coverage, 0, size, 0xFFFFFF00);
            visible = false;
        }

        void addPaths(float[][] paths, float x, float y, float w, float h, float radius, float strength) {
            // Keep the wire's round halo inside the counter of a tiny digit such as 0 or 8.
            float spread = Math.max(.4f, Math.min(1f, Math.min(w, h) / 12f));
            for (float[] path : paths) {
                for (int p = 2; p < path.length; p += 2) {
                    addCapsule(
                        x + path[p - 2] * w,
                        y + path[p - 1] * h,
                        x + path[p] * w,
                        y + path[p + 1] * h,
                        radius,
                        spread,
                        strength);
                }
            }
        }

        private void addCapsule(float ax, float ay, float bx, float by, float radius, float spread, float strength) {
            float outer = radius + 5.5f * spread;
            float inner = radius + 1.65f * spread;
            float outerSquared = outer * outer;
            float innerSquared = inner * inner;
            int x0 = Math.max(0, (int) Math.floor((Math.min(ax, bx) - outer - left) / STEP));
            int x1 = Math.min(columns, (int) Math.ceil((Math.max(ax, bx) + outer - left) / STEP));
            int y0 = Math.max(0, (int) Math.floor((Math.min(ay, by) - outer - top) / STEP));
            int y1 = Math.min(rows, (int) Math.ceil((Math.max(ay, by) + outer - top) / STEP));
            float dx = bx - ax;
            float dy = by - ay;
            float lengthSquared = dx * dx + dy * dy;
            float inverseLength = lengthSquared > 0f ? 1f / lengthSquared : 0f;
            float gain = strength * 255f;
            for (int row = y0; row < y1; row++) {
                float py = top + (row + .5f) * STEP - ay;
                for (int col = x0; col < x1; col++) {
                    float px = left + (col + .5f) * STEP - ax;
                    float along = V8MotionClock.clamp01((px * dx + py * dy) * inverseLength);
                    float ox = px - along * dx;
                    float oy = py - along * dy;
                    float distanceSquared = ox * ox + oy * oy;
                    if (distanceSquared >= outerSquared) continue;
                    float halo = .51f * fade(distanceSquared / innerSquared)
                        + .25f * fade(distanceSquared / outerSquared);
                    int alpha = Math.min(255, Math.round(halo * gain));
                    int pixel = row * columns + col;
                    // A join belongs to both strokes, so retain one contribution at that sample.
                    if (alpha > (coverage[pixel] & 255)) {
                        coverage[pixel] = 0xFFFFFF00 | alpha;
                        visible = true;
                    }
                }
            }
        }

        private static float fade(float t) {
            float remaining = 1f - Math.min(1f, t);
            return remaining * remaining * (3f - remaining * 2f);
        }

        void draw(int tint) {
            if (!visible) return;
            int size = columns * rows;
            if (upload == null || upload.capacity() < size) upload = BufferUtils.createIntBuffer(size);
            upload.clear();
            upload.put(coverage, 0, size);
            upload.flip();

            int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glPushAttrib(GL11.GL_TEXTURE_BIT | GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
            GL11.glPushClientAttrib(GL11.GL_CLIENT_PIXEL_STORE_BIT);
            try {
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                if (texture == 0) texture = GL11.glGenTextures();
                GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
                GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
                GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
                if (columns > textureWidth || rows > textureHeight) {
                    textureWidth = Math.max(textureWidth, Integer.highestOneBit(columns - 1) << 1);
                    textureHeight = Math.max(textureHeight, Integer.highestOneBit(rows - 1) << 1);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                    GL11.glTexImage2D(
                        GL11.GL_TEXTURE_2D,
                        0,
                        GL11.GL_RGBA8,
                        textureWidth,
                        textureHeight,
                        0,
                        GL11.GL_RGBA,
                        GL12.GL_UNSIGNED_INT_8_8_8_8,
                        (IntBuffer) null);
                }
                GL11.glTexSubImage2D(
                    GL11.GL_TEXTURE_2D,
                    0,
                    0,
                    0,
                    columns,
                    rows,
                    GL11.GL_RGBA,
                    GL12.GL_UNSIGNED_INT_8_8_8_8,
                    upload);
                GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
                color(tint | 0xFF000000);
                float u0 = .5f / textureWidth;
                float v0 = .5f / textureHeight;
                float u1 = (columns - .5f) / textureWidth;
                float v1 = (rows - .5f) / textureHeight;
                float x0 = left + .5f * STEP;
                float y0 = top + .5f * STEP;
                float x1 = left + (columns - .5f) * STEP;
                float y1 = top + (rows - .5f) * STEP;
                GL11.glBegin(GL11.GL_QUADS);
                GL11.glTexCoord2f(u0, v0);
                GL11.glVertex2f(x0, y0);
                GL11.glTexCoord2f(u0, v1);
                GL11.glVertex2f(x0, y1);
                GL11.glTexCoord2f(u1, v1);
                GL11.glVertex2f(x1, y1);
                GL11.glTexCoord2f(u1, v0);
                GL11.glVertex2f(x1, y0);
                GL11.glEnd();
            } finally {
                GL11.glPopClientAttrib();
                GL11.glPopAttrib();
                GL13.glActiveTexture(active);
            }
        }
    }

    static void drawSeparator(char ch, float x, float upperY, float lowerY, float radius, int color, float intensity,
        int pixelPitch) {
        if (ch == ':') drawLamp(x, upperY, radius, color, intensity);
        drawLamp(x, lowerY, radius, color, intensity);
        if (ch == ',') {
            float tail = pixelPitch > 1 ? .61f : .24f;
            stroke(
                new float[] { x + .14f, lowerY + radius * .3f, x - radius * .65f, lowerY + radius * 1.65f },
                0f,
                0f,
                1f,
                1f,
                tail,
                pixelPitch > 1 ? .40f : .22f,
                opacity(color, intensity));
        }
    }

    private static void drawLamp(float x, float y, float r, int color, float intensity) {
        float light = V8MotionClock.clamp01(intensity) * (color >>> 24) / 255f;
        int neon = color | 0xFF000000;
        float glow = light * Math.min(1.35f, UiClock.glowIntensity());
        if (glow > 0f) {
            int amber = haloColor(neon);
            float nearRadius = r * 1.9f;
            radial(x, y, nearRadius + 3.7f, opacity(neon, glow * .30f), 0);
            radial(x, y, nearRadius + 1.6f, opacity(amber, glow * .48f), 0);
            radial(x, y, nearRadius, opacity(amber, glow * .82f), 0);
        }
        radial(x, y, r, opacity(0xFFFFF0CE, light), opacity(neon, light * .60f));
    }

    private static void drawPaths(float[][] paths, float x, float y, float w, float h, float radius, float fringe,
        int color) {
        if ((color >>> 24) == 0) return;
        for (float[] path : paths) stroke(path, x, y, w, h, radius, fringe, color);
    }

    static int opacity(int color, float factor) {
        return (color & 0xFFFFFF) | (Math.round((color >>> 24) * V8MotionClock.clamp01(factor)) << 24);
    }

    static void begin() {
        GL11.glPushAttrib(GL11.GL_CURRENT_BIT | GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glShadeModel(GL11.GL_SMOOTH);
    }

    static void end() {
        GL11.glPopAttrib();
    }

    static void color(int argb) {
        GL11.glColor4ub((byte) (argb >> 16), (byte) (argb >> 8), (byte) argb, (byte) (argb >>> 24));
    }

    static void radial(float x, float y, float radius, int center, int rim) {
        // The transparent edge keeps the lamp color so interpolation fades alpha only.
        int edge = rim == 0 ? center & 0xFFFFFF : rim;
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        color(center);
        GL11.glVertex2f(x, y);
        color(edge);
        for (int i = 0; i <= ROUND_SEGMENTS; i++) {
            double angle = i * 2.0 * Math.PI / ROUND_SEGMENTS;
            GL11.glVertex2f(x + radius * (float) Math.cos(angle), y + radius * (float) Math.sin(angle));
        }
        GL11.glEnd();
    }

    static void stroke(float[] path, float x, float y, float w, float h, float radius, float fringe, int color) {
        int transparent = color & 0xFFFFFF;
        band(path, x, y, w, h, -radius - fringe, -radius, transparent, color);
        band(path, x, y, w, h, -radius, radius, color, color);
        band(path, x, y, w, h, radius, radius + fringe, color, transparent);
    }

    private static void band(float[] path, float x, float y, float w, float h, float inner, float outer, int innerColor,
        int outerColor) {
        int last = path.length - 2;
        boolean closed = isClosed(path);
        GL11.glBegin(GL11.GL_QUAD_STRIP);
        if (innerColor == outerColor) color(innerColor);
        for (int i = 0; i <= last; i += 2) {
            int before = i > 0 ? i - 2 : (closed ? last - 2 : 0);
            int after = i < last ? i + 2 : (closed ? 2 : last);
            float dx = (path[after] - path[before]) * w;
            float dy = (path[after + 1] - path[before + 1]) * h;
            float length = (float) Math.sqrt(dx * dx + dy * dy);
            float nx = length > 0f ? -dy / length : 0f;
            float ny = length > 0f ? dx / length : 1f;
            float px = x + path[i] * w;
            float py = y + path[i + 1] * h;
            if (innerColor != outerColor) color(innerColor);
            GL11.glVertex2f(px + nx * inner, py + ny * inner);
            if (innerColor != outerColor) color(outerColor);
            GL11.glVertex2f(px + nx * outer, py + ny * outer);
        }
        GL11.glEnd();
    }

    private static boolean isClosed(float[] path) {
        int last = path.length - 2;
        return path[0] == path[last] && path[1] == path[last + 1];
    }

    private static float[] curve(float x, float y, float... cubics) {
        int subdivisions = 7;
        float[] path = new float[2 + cubics.length / 6 * subdivisions * 2];
        path[0] = x;
        path[1] = y;
        int next = 2;
        for (int p = 0; p < cubics.length; p += 6) {
            for (int s = 1; s <= subdivisions; s++) {
                float t = s / (float) subdivisions;
                float u = 1f - t;
                path[next++] = u * u * u * x + 3f * u * u * t * cubics[p]
                    + 3f * u * t * t * cubics[p + 2]
                    + t * t * t * cubics[p + 4];
                path[next++] = u * u * u * y + 3f * u * u * t * cubics[p + 1]
                    + 3f * u * t * t * cubics[p + 3]
                    + t * t * t * cubics[p + 5];
            }
            x = cubics[p + 4];
            y = cubics[p + 5];
        }
        return path;
    }
}
