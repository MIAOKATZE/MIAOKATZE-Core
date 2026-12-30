// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaoui.fx;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.miaokatze.miaoui.core.MiaoI18n;
import com.miaokatze.miaoui.core.Motion;
import com.miaokatze.miaoui.core.UiClock;
import com.miaokatze.miaoui.skin.UiSkin;

/**
 * GLSL 1.20 / OpenGL 2.1+ pixel-quantized shader pipeline with strict state isolation
 * AND high-craft Minecraft fixed-pipeline fallback (scrolling baked pixel-art flow bars,
 * animated 4-corner pixel brackets, crisp pixel shimmer sweeps, and 1px floating sparkles).
 */
public final class UiShaders {

    public enum Status {
        STARTING,
        ACTIVE,
        DISABLED,
        UNSUPPORTED,
        PARTIAL_FAILURE,
        FAILED
    }

    private static final Map<String, Program> CACHE = new HashMap<>();
    private static boolean probed;
    private static boolean hardwareSupported;
    private static boolean hasReadyProgram;
    private static boolean hasFailedProgram;

    private UiShaders() {}

    /** Releases shader programs before the next draw loads the current resource pack's source. */
    public static void reload() {
        for (Program program : CACHE.values()) {
            if (program.valid) GL20.glDeleteProgram(program.id);
        }
        CACHE.clear();
        hasReadyProgram = false;
        hasFailedProgram = false;
    }

    public static boolean isHardwareSupported() {
        ensureProbed();
        return hardwareSupported;
    }

    public static boolean isActive() {
        Status status = status();
        return status == Status.ACTIVE || status == Status.PARTIAL_FAILURE;
    }

    public static Status status() {
        if (!UiClock.shadersEnabled()) return Status.DISABLED;
        ensureProbed();
        if (!probed) return Status.STARTING;
        if (!hardwareSupported) return Status.UNSUPPORTED;
        if (!hasReadyProgram) return hasFailedProgram ? Status.FAILED : Status.STARTING;
        return hasFailedProgram ? Status.PARTIAL_FAILURE : Status.ACTIVE;
    }

    public static String statusSummary() {
        String message;
        switch (status()) {
            case STARTING:
                message = "miaoui.shader.status.starting";
                break;
            case ACTIVE:
                message = "miaoui.shader.status.active";
                break;
            case DISABLED:
                message = "miaoui.shader.status.disabled";
                break;
            case UNSUPPORTED:
                message = "miaoui.shader.status.unsupported";
                break;
            case PARTIAL_FAILURE:
                message = "miaoui.shader.status.partial";
                break;
            case FAILED:
                message = "miaoui.shader.status.failed";
                break;
            default:
                throw new AssertionError();
        }
        return MiaoI18n.tr(message);
    }

    private static void ensureProbed() {
        if (probed) return;
        try {
            hardwareSupported = GLContext.getCapabilities().OpenGL20;
        } catch (RuntimeException noCurrentContext) {
            // A query before the render context is current should not cache a capability result.
            return;
        } catch (LinkageError unavailable) {
            hardwareSupported = false;
        }
        probed = true;
    }

    private static Program program(String fragName) {
        if (!UiClock.shadersEnabled() || !isHardwareSupported()) return null;
        Program cached = CACHE.get(fragName);
        if (cached != null) return cached.valid ? cached : null;
        Program compiled = compile(fragName);
        CACHE.put(fragName, compiled);
        if (compiled.valid) {
            hasReadyProgram = true;
            return compiled;
        }
        hasFailedProgram = true;
        return null;
    }

    private static Program compile(String fragName) {
        int vertex = 0;
        int fragment = 0;
        int program = 0;
        try {
            String vertSrc = loadSource("shaders/ui_common.vert");
            String fragSrc = loadSource("shaders/" + fragName + ".frag");
            vertex = compileStage(GL20.GL_VERTEX_SHADER, vertSrc, "Vertex");
            fragment = compileStage(GL20.GL_FRAGMENT_SHADER, fragSrc, "Fragment");
            program = GL20.glCreateProgram();
            if (program == 0) throw new IllegalStateException("Could not allocate a program");
            GL20.glAttachShader(program, vertex);
            GL20.glAttachShader(program, fragment);
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException("Link failed: " + GL20.glGetProgramInfoLog(program, 1024));
            }
            GL20.glDetachShader(program, fragment);
            GL20.glDetachShader(program, vertex);
            Program linked = new Program(program, true);
            program = 0; // The cache owns the linked program from here.
            return linked;
        } catch (Exception | LinkageError failure) {
            System.err.println("[MiaoUI] Shader failed (" + fragName + "): " + failure);
            return Program.INVALID;
        } finally {
            if (program != 0) GL20.glDeleteProgram(program);
            if (fragment != 0) GL20.glDeleteShader(fragment);
            if (vertex != 0) GL20.glDeleteShader(vertex);
        }
    }

    private static int compileStage(int type, String src, String stage) {
        int shader = GL20.glCreateShader(type);
        if (shader == 0) throw new IllegalStateException("Could not allocate the " + stage + " shader");
        boolean compiled = false;
        try {
            GL20.glShaderSource(shader, src);
            GL20.glCompileShader(shader);
            if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException(
                    stage + " compilation failed: " + GL20.glGetShaderInfoLog(shader, 1024));
            }
            compiled = true;
            return shader;
        } finally {
            if (!compiled) GL20.glDeleteShader(shader);
        }
    }

    private static String loadSource(String path) throws Exception {
        IResource res = Minecraft.getMinecraft()
            .getResourceManager()
            .getResource(new ResourceLocation("miaoui", path));
        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(res.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line)
                .append('\n');
            return sb.toString();
        }
    }

    private static void drawQuad(int x, int y, int w, int h) {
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
    }

    private static void withShader(Program p, Runnable body) {
        int previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL20.glUseProgram(p.id);
            body.run();
        } finally {
            GL20.glUseProgram(previousProgram);
            GL11.glPopAttrib();
        }
    }

    private static void uniformColor(int loc, int argb, float alphaScale) {
        if (loc < 0) return;
        float a = ((argb >>> 24) & 0xFF) / 255f * alphaScale;
        float r = ((argb >>> 16) & 0xFF) / 255f;
        float g = ((argb >>> 8) & 0xFF) / 255f;
        float b = (argb & 0xFF) / 255f;
        GL20.glUniform4f(loc, r, g, b, Math.max(0f, Math.min(1f, a)));
    }

    public static void drawPanelAtmosphere(int x, int y, int w, int h, UiSkin skin) {
        if (w <= 2 || h <= 2) return;
        UiSkin.UiFxPalette fx = skin.fx();
        float glow = UiClock.glowIntensity();
        Program p = program("panel_atmosphere");
        if (p != null) {
            withShader(p, () -> {
                GL20.glUniform2f(p.loc("uSize"), w, h);
                GL20.glUniform1f(p.loc("uTime"), UiClock.seconds());
                uniformColor(p.loc("uColorA"), fx.auraPrimary(), glow);
                uniformColor(p.loc("uColorB"), fx.auraSecondary(), glow);
                uniformColor(p.loc("uVignette"), fx.vignette(), 1.0f);
                GL20.glUniform1f(
                    p.loc("uParticleAmount"),
                    UiClock.particlesEnabled() ? fx.particleAmount() * glow : 0f);
                GL20.glUniform1f(p.loc("uStyleMode"), fx.styleMode());
                drawQuad(x, y, w, h);
            });
            return;
        }
        // Crafted MC Pixel Fallback: crisp floating 1px/2px pixel sparkles + subtle inner accent rim + Enamel radar
        // line!
        float t = UiClock.seconds();
        int rim = Motion.withAlpha(fx.glowPrimary(), 0.20f * glow);
        GuiDraw.drawRect(x + 6, y + 6, Math.max(2, w - 12), 1, rim);
        if (UiClock.particlesEnabled() && fx.particleAmount() > 0.05f && w > 48 && h > 48) {
            int count = Math.min(18, Math.max(6, (w * h) / 6000));
            int drift = (int) Math.floor(t * 5.0f);
            for (int i = 0; i < count; i++) {
                int seed = i * 73856093 ^ (i * 19349663);
                int px = x + 8 + Math.floorMod(seed, Math.max(8, w - 16));
                int rawY = Math
                    .floorMod((seed >>> 8) + ((fx.styleMode() < 1.5f) ? -drift : drift), Math.max(8, h - 16));
                int py = y + 8 + rawY;
                boolean bright = ((int) Math.floor(t * 3.0f) + i) % 4 == 0;
                int c = Motion.withAlpha(
                    (i % 2 == 0) ? fx.glowPrimary() : fx.glowSecondary(),
                    (bright ? 0.55f : 0.24f) * fx.particleAmount() * glow);
                GuiDraw.drawRect(px, py, 1, 1, c);
                if (bright) {
                    int halo = Motion.withAlpha(c, 0.35f);
                    GuiDraw.drawRect(px - 1, py, 3, 1, halo);
                    GuiDraw.drawRect(px, py - 1, 1, 3, halo);
                }
            }
        }
        if (Math.abs(fx.styleMode() - 2.0f) < 0.25f) {
            int scanX = x + 6 + (int) Math.floor(((t * 0.16f) % 1.0f) * Math.max(1, w - 12));
            GuiDraw.drawRect(scanX, y + 6, 2, Math.max(2, h - 12), Motion.withAlpha(fx.auraPrimary(), 0.32f * glow));
        }
    }

    public static void drawButtonSheen(int x, int y, int w, int h, float hover, float press, boolean primary,
        UiSkin skin) {
        if (w <= 2 || h <= 2) return;
        if (hover <= 0.01f && !primary) return;
        UiSkin.UiFxPalette fx = skin.fx();
        float glow = UiClock.glowIntensity();
        Program p = program("button_sheen");
        if (p != null) {
            withShader(p, () -> {
                GL20.glUniform2f(p.loc("uSize"), w, h);
                GL20.glUniform1f(p.loc("uTime"), UiClock.seconds());
                GL20.glUniform1f(p.loc("uHover"), Motion.clamp01(hover));
                GL20.glUniform1f(p.loc("uPress"), Motion.clamp01(press));
                GL20.glUniform1f(p.loc("uPrimary"), primary ? 1.0f : 0.0f);
                uniformColor(p.loc("uSheenColor"), fx.sheenColor(), glow);
                uniformColor(p.loc("uRimColor"), fx.glowPrimary(), glow);
                drawQuad(x, y, w, h);
            });
            return;
        }
        // Crafted MC Pixel Fallback: animated stepped vertical pixel glint + corner sparkle pips + crisp rim!
        float t = UiClock.seconds();
        float sweepPhase = (t * (primary ? 0.55f : 1.0f)) % 1.0f;
        int sx = x + 2 + (int) Math.floor(sweepPhase * Math.max(1, w - 6));
        float sheenA = (hover * 0.28f + (primary ? 0.14f : 0f)) * glow * (1.0f - press * 0.45f);
        if (sheenA > 0.02f) {
            GuiDraw.drawRect(sx, y + 2, 2, Math.max(1, h - 4), Motion.withAlpha(fx.sheenColor(), sheenA));
            GuiDraw.drawRect(x + 2, y + 1, Math.max(1, w - 4), 1, Motion.withAlpha(fx.sheenColor(), sheenA * 1.15f));
        }
        if (hover > 0.12f) {
            int rimCol = Motion.withAlpha(fx.glowPrimary(), hover * 0.72f * glow);
            GuiDraw.drawBorderInsideXYWH(x, y, w, h, rimCol);
            GuiDraw.drawRect(x + 1, y + 1, 2, 2, Motion.withAlpha(fx.sheenColor(), hover * 0.85f));
        }
    }

    public static void drawGlowBorder(int x, int y, int w, int h, float thickness, float intensity, UiSkin skin) {
        if (w <= 3 || h <= 3 || intensity <= 0.01f) return;
        UiSkin.UiFxPalette fx = skin.fx();
        float eff = intensity * UiClock.glowIntensity();
        Program p = program("glow_border");
        if (p != null) {
            withShader(p, () -> {
                GL20.glUniform2f(p.loc("uSize"), w, h);
                GL20.glUniform1f(p.loc("uTime"), UiClock.seconds());
                GL20.glUniform1f(p.loc("uThickness"), thickness);
                GL20.glUniform1f(p.loc("uIntensity"), eff);
                uniformColor(p.loc("uColorA"), fx.glowPrimary(), 1.0f);
                uniformColor(p.loc("uColorB"), fx.glowSecondary(), 1.0f);
                drawQuad(x, y, w, h);
            });
            return;
        }
        // Crafted MC Pixel Fallback: stepped dual-tone border + pulsing 4-corner pixel brackets + traveling spark!
        float t = UiClock.seconds();
        float pulse = 0.76f + 0.24f * (float) Math.sin(t * 3.5);
        int baseCol = Motion.withAlpha(fx.glowPrimary(), Math.min(1f, eff * 0.72f * pulse));
        int hiCol = Motion.withAlpha(fx.glowSecondary(), Math.min(1f, eff * 0.95f));
        GuiDraw.drawBorderInsideXYWH(x, y, w, h, baseCol);
        int arm = Math.min(5, Math.max(2, Math.min(w, h) / 4));
        // 4 crisp bright pixel corner brackets
        GuiDraw.drawRect(x, y, arm, 1, hiCol);
        GuiDraw.drawRect(x, y, 1, arm, hiCol);
        GuiDraw.drawRect(x + w - arm, y, arm, 1, hiCol);
        GuiDraw.drawRect(x + w - 1, y, 1, arm, hiCol);
        GuiDraw.drawRect(x, y + h - 1, arm, 1, hiCol);
        GuiDraw.drawRect(x, y + h - arm, 1, arm, hiCol);
        GuiDraw.drawRect(x + w - arm, y + h - 1, arm, 1, hiCol);
        GuiDraw.drawRect(x + w - 1, y + h - arm, 1, arm, hiCol);
        // Traveling pixel spark along top & bottom edges
        int span = Math.max(1, w - 6);
        int sparkX = x + 2 + (int) Math.floor(((t * 0.45f) % 1.0f) * span);
        GuiDraw.drawRect(sparkX, y, Math.min(5, w - 2), 1, hiCol);
        GuiDraw.drawRect(x + w - 3 - (sparkX - x), y + h - 1, Math.min(5, w - 2), 1, hiCol);
    }

    public static void drawFlowBar(int x, int y, int w, int h, float progress, int colorA, int colorB, int highlight) {
        drawFlowBar(x, y, w, h, progress, colorA, colorB, highlight, null);
    }

    public static void drawFlowBar(int x, int y, int w, int h, float progress, int colorA, int colorB, int highlight,
        UiSkin skin) {
        if (w <= 2 || h <= 2 || progress <= 0.002f) return;
        float pVal = Motion.clamp01(progress);
        Program p = program("flow_bar");
        if (p != null) {
            withShader(p, () -> {
                GL20.glUniform2f(p.loc("uSize"), w, h);
                GL20.glUniform1f(p.loc("uTime"), UiClock.seconds());
                GL20.glUniform1f(p.loc("uProgress"), pVal);
                uniformColor(p.loc("uColorA"), colorA, 1.0f);
                uniformColor(p.loc("uColorB"), colorB, 1.0f);
                uniformColor(p.loc("uHighlight"), highlight, UiClock.glowIntensity());
                drawQuad(x, y, w, h);
            });
            return;
        }
        // Crafted MC Pixel Fallback: scrolling baked skin progress_fill.png OR crisp pixel-segmented cells!
        int fillW = Math.max(1, Math.round(w * pVal));
        float t = UiClock.seconds();
        int stepScroll = (int) Math.floor(t * 14.0f);
        if (skin != null && colorA == skin.palette()
            .progressA()) {
            drawTiledScrollTexture(
                skin.surfaces()
                    .progressFill().location,
                x,
                y,
                fillW,
                h,
                32f,
                -stepScroll);
        } else {
            // Crisp pixel-segmented bar for tone overrides (ONLINE/WARN/ERROR) — zero flat gradients!
            GuiDraw.drawRect(x, y, fillW, h, colorB);
            int cell = 6;
            int offset = Math.floorMod(stepScroll, cell);
            for (int cx = x - offset; cx < x + fillW; cx += cell) {
                int sx = Math.max(x, cx);
                int ex = Math.min(x + fillW, cx + cell - 2);
                if (ex > sx) {
                    GuiDraw.drawRect(sx, y, ex - sx, h, colorA);
                }
            }
            if (h >= 4) {
                GuiDraw.drawRect(x, y, fillW, 1, Motion.withAlpha(highlight, 0.52f));
                GuiDraw.drawRect(x, y + h - 1, fillW, 1, 0x44000000);
            }
        }
        // Crisp leading pixel cap
        if (fillW >= 2) {
            GuiDraw.drawRect(x + fillW - 1, y, 1, h, highlight);
        }
    }

    private static void drawTiledScrollTexture(ResourceLocation loc, int x, int y, int w, int h, float tileW,
        int scrollPx) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(loc);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP);
            GL11.glColor4f(1f, 1f, 1f, 1f);
            float u0 = scrollPx / tileW;
            float u1 = u0 + (w / tileW);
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
            GL11.glPopAttrib();
        }
    }

    public static void drawTabIndicator(int x, int y, int w, int h, boolean horizontal, UiSkin skin) {
        if (w <= 0 || h <= 0) return;
        UiSkin.UiFxPalette fx = skin.fx();
        Program p = program("tab_indicator");
        if (p != null) {
            withShader(p, () -> {
                GL20.glUniform1f(p.loc("uTime"), UiClock.seconds());
                GL20.glUniform1f(p.loc("uHorizontal"), horizontal ? 1.0f : 0.0f);
                uniformColor(p.loc("uColorA"), fx.glowPrimary(), Math.min(1f, 0.95f * UiClock.glowIntensity()));
                uniformColor(p.loc("uColorB"), fx.glowSecondary(), 1.0f);
                drawQuad(x, y, w, h);
            });
            return;
        }
        // Crafted MC Pixel Fallback: crisp primary bar + animated pixel crest glint
        GuiDraw.drawRect(x, y, w, h, fx.glowPrimary());
        float phase = (UiClock.seconds() * 0.8f) % 1.0f;
        if (horizontal && w >= 6) {
            int gx = x + (int) Math.floor(phase * (w - 4));
            GuiDraw.drawRect(gx, y, 4, h, fx.glowSecondary());
        } else if (!horizontal && h >= 6) {
            int gy = y + (int) Math.floor(phase * (h - 4));
            GuiDraw.drawRect(x, gy, w, 4, fx.glowSecondary());
        }
    }

    private static final class Program {

        static final Program INVALID = new Program(0, false);
        final int id;
        final boolean valid;
        final Map<String, Integer> uniforms = new HashMap<>();

        Program(int id, boolean valid) {
            this.id = id;
            this.valid = valid;
        }

        int loc(String name) {
            return uniforms.computeIfAbsent(name, key -> GL20.glGetUniformLocation(id, key));
        }
    }
}
