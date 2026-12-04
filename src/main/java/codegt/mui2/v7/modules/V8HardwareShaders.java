// SPDX-License-Identifier: AGPL-3.0-only
// Additional terms: see AGPL-ADDITIONAL-TERMS.md in the project root.

package codegt.mui2.v7.modules;

import java.util.HashMap;
import java.util.Map;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.miaokatze.miaoui.core.UiClock;

/**
 * V8 Hardware GLSL 1.20 Pixel-Quantized Lighting & Material Shader Pipeline ({@code V8HardwareShaders}).
 *
 * <p>
 * Delivers authentic luminous halos, CRT phosphor glass curvature, cylindrical Nixie vacuum-tube
 * bloom, frosted backlit annunciator diffusion, and subtle micro-grain surface texture while
 * keeping every effect quantized to crisp pixel art cells (never blurry or muddy).
 *
 * <p>
 * Strict safety guarantees:
 * 1. Respects {@link UiClock#shadersEnabled()} and {@link UiClock#glowIntensity()}.
 * 2. Full OpenGL attribute isolation ({@code glPushAttrib} / {@code glPopAttrib} + {@code glUseProgram(0)}).
 * 3. Automatic zero-crash pixel-art fixed-pipeline fallback whenever GL20 is unavailable or disabled.
 */
public final class V8HardwareShaders {

    private static final String VERT_COMMON = "#version 120\n" + "varying vec2 vUv;\n"
        + "void main() {\n"
        + "    vUv = gl_MultiTexCoord0.xy;\n"
        + "    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n"
        + "}\n";

    /**
     * Pixel-quantized additive radial bloom + frosted diffuser micro-grain for backlit lamps,
     * LED displays, hero screen wells, and glowing jewel pips.
     */
    private static final String FRAG_LAMP_BLOOM = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + "uniform float uPixelStep;\n"
        + "float bayer2(vec2 p) {\n"
        + "    vec2 q = mod(floor(p), 2.0);\n"
        + "    return (q.x + q.y * 2.0) * 0.25;\n"
        + "}\n"
        + "float hash(vec2 p) {\n"
        + "    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);\n"
        + "}\n"
        + "void main() {\n"
        + "    float stepPx = max(1.0, uPixelStep);\n"
        + "    vec2 px = floor(vUv * uSize / stepPx);\n"
        + "    vec2 uv = (px + 0.5) * stepPx / max(uSize, vec2(1.0));\n"
        + "    vec2 d = (uv - vec2(0.5)) * 2.0;\n"
        + "    float dist = length(d * vec2(0.88, 1.05));\n"
        + "    float core = clamp(1.0 - dist * 0.85, 0.0, 1.0);\n"
        + "    float halo = pow(core, 1.65);\n"
        + "    float edgeFade = smoothstep(1.0, 0.72, max(abs(d.x), abs(d.y)));\n"
        + "    float grain = 0.88 + 0.24 * hash(px);\n"
        + "    float dither = bayer2(px);\n"
        + "    float stepped = floor(halo * 5.0 + dither) / 5.0;\n"
        + "    float breath = 0.92 + 0.08 * sin(uTime * 1.9);\n"
        + "    float alpha = stepped * edgeFade * grain * breath * uIntensity * uColor.a;\n"
        + "    vec3 hotCore = mix(uColor.rgb, vec3(1.0, 0.98, 0.92), clamp(pow(core, 3.2) * 0.55, 0.0, 0.55));\n"
        + "    gl_FragColor = vec4(hotCore, clamp(alpha, 0.0, 0.92));\n"
        + "}\n";

    /**
     * Pixel-quantized CRT phosphor monitor overlay: curved glass sheen, corner vignette,
     * faint traveling horizontal phosphor scan beam, and subtle aperture-grille texture.
     */
    private static final String FRAG_CRT_PHOSPHOR = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + "void main() {\n"
        + "    vec2 px = floor(vUv * uSize / 2.0);\n"
        + "    vec2 uv = (px + 0.5) * 2.0 / max(uSize, vec2(1.0));\n"
        + "    vec2 d = (uv - vec2(0.5)) * 2.0;\n"
        + "    float radial = clamp(1.0 - dot(d, d) * 0.45, 0.0, 1.0);\n"
        + "    float beamY = fract(uTime * 0.14);\n"
        + "    float beamDist = abs(uv.y - beamY);\n"
        + "    float beam = exp(-beamDist * 26.0) * 0.42;\n"
        + "    float grille = (mod(px.x, 2.0) < 0.5) ? 1.0 : 0.84;\n"
        + "    // Top-left stepped glass reflection arc\n"
        + "    float glint = smoothstep(0.52, 0.15, length((uv - vec2(0.18, 0.14)) * vec2(1.2, 2.2))) * 0.16;\n"
        + "    vec3 col = uColor.rgb * (radial * 0.34 + beam) * grille + vec3(0.92, 0.97, 1.0) * glint;\n"
        + "    float alpha = clamp((radial * 0.24 + beam + glint) * uIntensity * uColor.a, 0.0, 0.65);\n"
        + "    gl_FragColor = vec4(col, alpha);\n"
        + "}\n";

    /**
     * Cylindrical Nixie vacuum-tube glass shader: vertical Fresnel rim glow, warm incandescent
     * plasma cavity scatter, and subtle curved glass specular streak.
     */
    private static final String FRAG_NIXIE_GLASS = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + "void main() {\n"
        + "    vec2 px = floor(vUv * uSize);\n"
        + "    vec2 uv = (px + 0.5) / max(uSize, vec2(1.0));\n"
        + "    float cx = abs(uv.x - 0.5) * 2.0;\n"
        + "    float cy = abs(uv.y - 0.5) * 2.0;\n"
        + "    // Warm volumetric plasma cloud around filament center\n"
        + "    float plasma = clamp(1.0 - length(vec2(cx * 0.9, cy * 0.95)), 0.0, 1.0);\n"
        + "    plasma = pow(plasma, 1.45) * (0.93 + 0.07 * sin(uTime * 3.1));\n"
        + "    // Cylindrical glass left specular streak & right warm Fresnel edge\n"
        + "    float leftSpec = smoothstep(0.18, 0.0, abs(uv.x - 0.18)) * smoothstep(0.95, 0.12, cy) * 0.38;\n"
        + "    float rightRim = smoothstep(0.16, 0.0, abs(uv.x - 0.86)) * smoothstep(0.92, 0.15, cy) * 0.24;\n"
        + "    vec3 col = uColor.rgb * (plasma * 0.88 + rightRim) + vec3(1.0, 0.96, 0.88) * leftSpec;\n"
        + "    float alpha = clamp((plasma * 0.42 + leftSpec + rightRim) * uIntensity * uColor.a, 0.0, 0.82);\n"
        + "    gl_FragColor = vec4(col, alpha);\n"
        + "}\n";

    /**
     * Pixel-quantized brushed-metal / ceramic / parchment micro-grain + subtle diagonal specular
     * sheen so panels, buttons, and instrument bezels have authentic tactile surface tooth.
     */
    private static final String FRAG_SURFACE_GRAIN = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + "float hash(vec2 p) {\n"
        + "    return fract(sin(dot(p, vec2(91.7, 269.5))) * 43758.5453);\n"
        + "}\n"
        + "void main() {\n"
        + "    vec2 px = floor(vUv * uSize / 2.0);\n"
        + "    vec2 uv = (px + 0.5) * 2.0 / max(uSize, vec2(1.0));\n"
        + "    float h = hash(vec2(px.x * 0.45, px.y * 1.7));\n"
        + "    float grain = (h > 0.62) ? 0.16 : ((h < 0.28) ? -0.10 : 0.0);\n"
        + "    float diag = abs((uv.x * 0.7 + uv.y * 0.45) - fract(uTime * 0.12) * 1.6 + 0.2);\n"
        + "    float sheen = smoothstep(0.12, 0.0, diag) * 0.18;\n"
        + "    float a = clamp((max(0.0, grain) + sheen) * uIntensity * uColor.a, 0.0, 0.35);\n"
        + "    gl_FragColor = vec4(uColor.rgb, a);\n"
        + "}\n";

    private static final class Program {

        static final Program INVALID = new Program(0, false);
        final int id;
        final boolean valid;
        final Map<String, Integer> uniforms = new HashMap<String, Integer>();

        Program(int id, boolean valid) {
            this.id = id;
            this.valid = valid;
        }

        int loc(String name) {
            Integer cached = uniforms.get(name);
            if (cached != null) return cached.intValue();
            int loc = GL20.glGetUniformLocation(id, name);
            uniforms.put(name, Integer.valueOf(loc));
            return loc;
        }
    }

    private static final Map<String, Program> CACHE = new HashMap<String, Program>();
    private static boolean probed;
    private static boolean gl20Supported;

    private V8HardwareShaders() {}

    public static boolean isAvailable() {
        if (!UiClock.shadersEnabled()) return false;
        if (!probed) {
            try {
                gl20Supported = GLContext.getCapabilities().OpenGL20;
                probed = true;
            } catch (RuntimeException noContext) {
                return false;
            } catch (LinkageError unavailable) {
                gl20Supported = false;
                probed = true;
            }
        }
        return gl20Supported;
    }

    private static Program getProgram(String key, String fragSrc) {
        if (!isAvailable()) return null;
        Program p = CACHE.get(key);
        if (p != null) return p.valid ? p : null;
        p = compile(key, fragSrc);
        CACHE.put(key, p);
        return p.valid ? p : null;
    }

    private static Program compile(String key, String fragSrc) {
        int vert = 0;
        int frag = 0;
        int prog = 0;
        try {
            vert = compileStage(GL20.GL_VERTEX_SHADER, VERT_COMMON);
            frag = compileStage(GL20.GL_FRAGMENT_SHADER, fragSrc);
            prog = GL20.glCreateProgram();
            if (prog == 0) throw new IllegalStateException("glCreateProgram returned 0");
            GL20.glAttachShader(prog, vert);
            GL20.glAttachShader(prog, frag);
            GL20.glLinkProgram(prog);
            if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException(GL20.glGetProgramInfoLog(prog, 1024));
            }
            GL20.glDetachShader(prog, vert);
            GL20.glDetachShader(prog, frag);
            Program result = new Program(prog, true);
            prog = 0;
            return result;
        } catch (Throwable t) {
            System.err.println("[V8HardwareShaders] Compile failed (" + key + "): " + t.getMessage());
            return Program.INVALID;
        } finally {
            if (prog != 0) GL20.glDeleteProgram(prog);
            if (frag != 0) GL20.glDeleteShader(frag);
            if (vert != 0) GL20.glDeleteShader(vert);
        }
    }

    private static int compileStage(int type, String src) {
        int s = GL20.glCreateShader(type);
        if (s == 0) throw new IllegalStateException("glCreateShader returned 0");
        GL20.glShaderSource(s, src);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(s, 1024);
            GL20.glDeleteShader(s);
            throw new IllegalStateException(log);
        }
        return s;
    }

    private static void drawShaderQuad(Program p, int x, int y, int w, int h, int colorArgb, float intensity,
        float pixelStep, boolean additive) {
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            if (additive) {
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            } else {
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            }
            GL20.glUseProgram(p.id);
            int locSize = p.loc("uSize");
            if (locSize >= 0) GL20.glUniform2f(locSize, w, h);
            int locTime = p.loc("uTime");
            if (locTime >= 0) GL20.glUniform1f(locTime, UiClock.seconds());
            int locInt = p.loc("uIntensity");
            if (locInt >= 0) GL20.glUniform1f(locInt, intensity * UiClock.glowIntensity());
            int locStep = p.loc("uPixelStep");
            if (locStep >= 0) GL20.glUniform1f(locStep, pixelStep);
            int locCol = p.loc("uColor");
            if (locCol >= 0) {
                float a = ((colorArgb >>> 24) & 0xFF) / 255f;
                float r = ((colorArgb >>> 16) & 0xFF) / 255f;
                float g = ((colorArgb >>> 8) & 0xFF) / 255f;
                float b = (colorArgb & 0xFF) / 255f;
                GL20.glUniform4f(locCol, r, g, b, a);
            }
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glTexCoord2f(0f, 0f);
            GL11.glVertex2f(x, y);
            GL11.glTexCoord2f(0f, 1f);
            GL11.glVertex2f(x, y + h);
            GL11.glTexCoord2f(1f, 1f);
            GL11.glVertex2f(x + w, y + h);
            GL11.glTexCoord2f(1f, 0f);
            GL11.glVertex2f(x + w, y);
            GL11.glEnd();
        } finally {
            GL20.glUseProgram(previousProgram);
            GL11.glPopAttrib();
        }
    }

    /** Applies an even, pixel-screened backlight to an already lit key. Its caller owns event timing. */
    static boolean drawKeyBacklight(int x, int y, int width, int height, int tint, float pulse) {
        if (width < 4 || height < 4 || pulse <= 0 || UiClock.glowIntensity() <= 0f) return false;
        Program program = getProgram("key_backlight", KEY_BACKLIGHT);
        if (program == null) return false;
        drawShaderQuad(program, x, y, width, height, tint, pulse, 1f, false);
        return true;
    }

    private static final String KEY_BACKLIGHT = "#version 120\n"
        + "varying vec2 vUv;\nuniform vec2 uSize;\nuniform float uIntensity;\nuniform vec4 uColor;\n"
        + "void main() {\n"
        + "    vec2 cell = floor(vUv * uSize);\n"
        + "    vec2 inset = min(cell, uSize - vec2(1.0) - cell);\n"
        + "    float edge = 1.0 - step(3.0, min(inset.x, inset.y));\n"
        + "    float grain = mod(cell.x + cell.y, 2.0);\n"
        + "    float alpha = min(0.86, (0.49 + 0.16 * grain + 0.17 * edge) * uIntensity);\n"
        + "    gl_FragColor = vec4(uColor.rgb, alpha * uColor.a);\n"
        + "}\n";

    /**
     * Additive pixel-quantized radial halo + frosted diffuser glow for backlit lamps, traffic LEDs,
     * hero screen readouts, and glowing status indicators.
     */
    public static void drawLampBloom(int x, int y, int w, int h, int colorArgb, float intensity, float pixelStep) {
        if (w < 4 || h < 4 || intensity <= 0.01f) return;
        Program p = getProgram("lamp_bloom", FRAG_LAMP_BLOOM);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, colorArgb, intensity, pixelStep, true);
            return;
        }
        // Safe pixel fallback when GLSL is disabled
        int halo = PixelDigitRenderer.withAlpha(colorArgb, Math.min(80, Math.round(intensity * 70f)));
        PixelDigitRenderer.drawDitherStrip(x + 2, y + 2, Math.max(2, w - 4), Math.max(2, h - 4), halo, 0x00000000, 2);
    }

    /**
     * CRT phosphor glass overlay (subtle phosphor glow, traveling scan beam, curved glass glare)
     * for MFD screens and dark instrument wells.
     */
    public static void drawCrtPhosphor(int x, int y, int w, int h, int phosphorArgb, float intensity) {
        if (w < 12 || h < 12 || intensity <= 0.01f) return;
        Program p = getProgram("crt_phosphor", FRAG_CRT_PHOSPHOR);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, phosphorArgb, intensity, 2.0f, true);
            return;
        }
        int faint = PixelDigitRenderer.withAlpha(phosphorArgb, 0x16);
        GuiDraw.drawRect(x + 2, y + 2, Math.max(2, w - 4), 2, faint);
    }

    /**
     * Cylindrical Nixie vacuum glass overlay: warm plasma halo + curved left specular & right Fresnel rim.
     */
    public static void drawNixieGlass(int x, int y, int w, int h, int filamentArgb, float intensity) {
        if (w < 6 || h < 10 || intensity <= 0.01f) return;
        Program p = getProgram("nixie_glass", FRAG_NIXIE_GLASS);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, filamentArgb, intensity, 1.0f, true);
            return;
        }
        GuiDraw.drawRect(x + 1, y + 2, 1, Math.max(2, h - 4), 0x44FFFFFF);
    }

    /**
     * Subtle pixel-quantized brushed-metal / ceramic / parchment micro-grain + diagonal sheen
     * so panels and buttons carry authentic physical surface tooth.
     */
    public static void drawSurfaceGrain(int x, int y, int w, int h, int tintArgb, float intensity) {
        if (w < 8 || h < 8 || intensity <= 0.01f) return;
        Program p = getProgram("surface_grain", FRAG_SURFACE_GRAIN);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, tintArgb, intensity, 2.0f, false);
        }
    }
}
