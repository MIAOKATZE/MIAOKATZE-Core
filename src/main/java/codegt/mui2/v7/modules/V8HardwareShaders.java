// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.HashMap;
import java.util.Map;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.miaokatze.miaoui.core.UiClock;

/**
 * V8 Hardware GLSL 1.20 Glyph-Driven & Pixel-Dithered Lighting Pipeline ({@code V8HardwareShaders}).
 *
 * <p>
 * Core pixel-art lighting principles:
 * 1. Glyph-coupled emission: lights are computed directly from the active character's exact bitmap
 * or 14-segment mask in GLSL — a glowing '1' emits a narrow vertical aura, an '8' emits a figure-8
 * ring aura, and Nixie transitions cross-fade the exact old and new cathode discharge silhouettes!
 * 2. Hard pixel-art quantization: EVERY glow and reflection passes through 4x4 Bayer ordered dithering
 * and discrete stepped luminance bands (ZERO blurry airbrush gradients), blending natively with
 * Minecraft / GTNH pixel widgets.
 * 3. Safe automatic pure-pixel fallback whenever shaders are disabled or GL20 is unavailable.
 */
public final class V8HardwareShaders {

    private static final String VERT_COMMON = "#version 120\n" + "varying vec2 vUv;\n"
        + "void main() {\n"
        + "    vUv = gl_MultiTexCoord0.xy;\n"
        + "    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;\n"
        + "}\n";

    private static final String GLSL_BAYER4 = "float bayer4(vec2 p) {\n" + "    vec2 q = mod(floor(p), 4.0);\n"
        + "    float i = q.x + q.y * 4.0;\n"
        + "    if (i < 0.5) return 0.0 / 16.0;\n"
        + "    if (i < 1.5) return 8.0 / 16.0;\n"
        + "    if (i < 2.5) return 2.0 / 16.0;\n"
        + "    if (i < 3.5) return 10.0 / 16.0;\n"
        + "    if (i < 4.5) return 12.0 / 16.0;\n"
        + "    if (i < 5.5) return 4.0 / 16.0;\n"
        + "    if (i < 6.5) return 14.0 / 16.0;\n"
        + "    if (i < 7.5) return 6.0 / 16.0;\n"
        + "    if (i < 8.5) return 3.0 / 16.0;\n"
        + "    if (i < 9.5) return 11.0 / 16.0;\n"
        + "    if (i < 10.5) return 1.0 / 16.0;\n"
        + "    if (i < 11.5) return 9.0 / 16.0;\n"
        + "    if (i < 12.5) return 15.0 / 16.0;\n"
        + "    if (i < 13.5) return 7.0 / 16.0;\n"
        + "    if (i < 14.5) return 13.0 / 16.0;\n"
        + "    return 5.0 / 16.0;\n"
        + "}\n";

    /**
     * Glyph-coupled pixel-dithered glow shader: evaluates real distance to every lit pixel in the
     * active character's bitmask (up to 7x11), then quantizes falloff via 4x4 Bayer ordered dithering.
     */
    private static final String FRAG_GLYPH_GLOW = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform vec2 uPad;\n"
        + "uniform vec2 uGrid;\n"
        + "uniform float uRows[11];\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + "uniform float uPixelStep;\n"
        + GLSL_BAYER4
        + "float bitOn(float mask, float col) {\n"
        + "    return mod(floor(mask / exp2(col)), 2.0);\n"
        + "}\n"
        + "void main() {\n"
        + "    float stepPx = max(1.0, uPixelStep);\n"
        + "    vec2 px = floor(vUv * uSize / stepPx) * stepPx + vec2(stepPx * 0.5);\n"
        + "    vec2 innerSize = max(vec2(1.0), uSize - uPad * 2.0);\n"
        + "    vec2 cellSz = innerSize / max(uGrid, vec2(1.0));\n"
        + "    float minD = 999.0;\n"
        + "    for (int r = 0; r < 11; r++) {\n"
        + "        if (float(r) >= uGrid.y) break;\n"
        + "        float m = uRows[r];\n"
        + "        if (m < 0.5) continue;\n"
        + "        for (int c = 0; c < 7; c++) {\n"
        + "            if (float(c) >= uGrid.x) break;\n"
        + "            if (bitOn(m, float(c)) > 0.5) {\n"
        + "                vec2 center = uPad + (vec2(float(c) + 0.5, float(r) + 0.5) * cellSz);\n"
        + "                float d = length(px - center);\n"
        + "                if (d < minD) minD = d;\n"
        + "            }\n"
        + "        }\n"
        + "    }\n"
        + "    float radius = max(5.0, min(uPad.x, uPad.y) * 1.18);\n"
        + "    float raw = clamp(1.0 - minD / radius, 0.0, 1.0);\n"
        + "    float glow = raw * raw;\n"
        + "    float b = bayer4(floor(vUv * uSize / stepPx));\n"
        + "    float band = floor(glow * 4.0 + b) / 4.0;\n"
        + "    float breath = 0.94 + 0.06 * sin(uTime * 2.2);\n"
        + "    float alpha = clamp(band * breath * uIntensity * uColor.a, 0.0, 0.86);\n"
        + "    vec3 col = mix(uColor.rgb * 0.78, mix(uColor.rgb, vec3(1.0, 0.98, 0.90), 0.45), step(0.55, glow));\n"
        + "    gl_FragColor = vec4(col, alpha);\n"
        + "}\n";

    // Optical mask of one recessed LED lens; sampled in the panel's own coordinate system.
    private static final String FRAG_MATRIX_LENS = "#version 120\n"
        + "varying vec2 vUv; uniform vec2 uSize, uOffset; uniform float uPitch, uLens;\n"
        + "void main() {\n"
        + "  vec2 q = mod(floor((vUv * uSize + uOffset) * 2.0) * 0.5 + 0.25, uPitch);\n"
        + "  if (max(q.x,q.y) >= uLens) discard;\n"
        + "  vec2 uv = q / uLens; vec2 d = 2.0 * uv - 1.0;\n"
        + "  float rim = smoothstep(0.72,1.32,length(d));\n"
        + "  float cut = smoothstep(0.74,1.0, max(uv.y,uv.x)) * .12;\n"
        + "  float glint = (1.0-smoothstep(.16,.33,distance(uv,vec2(.33,.23)))) * .16;\n"
        + "  float a = max(rim*.38 + cut,glint);\n"
        + "  gl_FragColor = vec4(glint > rim*.38 + cut ? vec3(.80,.84,.82) : vec3(.025,.035,.045),a);\n"
        + "}\n";

    private static final String FRAG_CRT_DOT_GLOW = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform vec2 uGrid;\n"
        + "uniform vec2 uDot;\n" // lit square size and center-to-center spacing
        + "uniform float uRows[11];\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + "void main() {\n"
        + "    vec2 margin = (uSize - ((uGrid - 1.0) * uDot.y + uDot.x)) * 0.5;\n"
        + "    vec2 point = floor(vUv * uSize) + 0.5 - margin;\n"
        + "    float distanceToDot = 3.0;\n"
        + "    for (int r = 0; r < 11; r++) {\n"
        + "        if (float(r) >= uGrid.y) break;\n"
        + "        float mask = uRows[r];\n"
        + "        if (mask < 0.5) continue;\n"
        + "        for (int c = 0; c < 7; c++) {\n"
        + "            if (float(c) >= uGrid.x) break;\n"
        + "            if (mod(floor(mask / exp2(float(c))), 2.0) < 0.5) continue;\n"
        + "            vec2 local = point - vec2(float(c), float(r)) * uDot.y;\n"
        + "            vec2 outside = max(max(-local, local - uDot.x), 0.0);\n"
        + "            distanceToDot = min(distanceToDot, length(outside));\n"
        + "        }\n"
        + "    }\n"
        + "    if (distanceToDot <= 0.0 || distanceToDot >= 2.5) discard;\n"
        + "    float nearLight = 1.0 - smoothstep(0.0, 1.0, distanceToDot);\n"
        + "    float glassLight = 1.0 - smoothstep(0.25, 2.5, distanceToDot);\n"
        + "    float alpha = (0.33 * nearLight + 0.085 * glassLight) * uIntensity * uColor.a;\n"
        + "    vec3 tint = mix(uColor.rgb, vec3(1.0), 0.22 * nearLight);\n"
        + "    gl_FragColor = vec4(tint, alpha);\n"
        + "}\n";

    /**
     * Authentic IN-18 cold-cathode neon gas discharge shader: computes exact distance to both the
     * active 7x11 wire numeral AND fading previous wire numeral, enveloping the lit wire contour
     * in quantized 3-band neon plasma (white-gold core -> vivid neon orange -> Bayer-dithered deep coral).
     */
    private static final String FRAG_NIXIE_DISCHARGE = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform vec2 uPad;\n"
        + "uniform vec2 uGrid;\n"
        + "uniform float uCurRows[11];\n"
        + "uniform float uPrevRows[11];\n"
        + "uniform float uMix;\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + GLSL_BAYER4
        + "float bitOn(float mask, float col) {\n"
        + "    return mod(floor(mask / exp2(col)), 2.0);\n"
        + "}\n"
        + "float glyphField(vec2 px, vec2 cellSz, float rows[11]) {\n"
        + "    float minD = 999.0;\n"
        + "    for (int r = 0; r < 11; r++) {\n"
        + "        if (float(r) >= uGrid.y) break;\n"
        + "        float m = rows[r];\n"
        + "        if (m < 0.5) continue;\n"
        + "        for (int c = 0; c < 7; c++) {\n"
        + "            if (float(c) >= uGrid.x) break;\n"
        + "            if (bitOn(m, float(c)) > 0.5) {\n"
        + "                vec2 center = uPad + (vec2(float(c) + 0.5, float(r) + 0.5) * cellSz);\n"
        + "                float d = length(px - center);\n"
        + "                if (d < minD) minD = d;\n"
        + "            }\n"
        + "        }\n"
        + "    }\n"
        + "    return minD;\n"
        + "}\n"
        + "void main() {\n"
        + "    vec2 cell = floor(vUv * uSize);\n"
        + "    vec2 px = cell + vec2(0.5);\n"
        + "    vec2 innerSize = max(vec2(1.0), uSize - uPad * 2.0);\n"
        + "    vec2 cellSz = innerSize / max(uGrid, vec2(1.0));\n"
        + "    float dCur = glyphField(px, cellSz, uCurRows);\n"
        + "    float radius = max(5.5, min(uSize.x, uSize.y) * 0.24);\n"
        + "    float fCur = clamp(1.0 - dCur / radius, 0.0, 1.0);\n"
        + "    float plasma = pow(fCur, 1.35) * uMix;\n"
        + "    if (uMix < 0.98) {\n"
        + "        float dPrev = glyphField(px, cellSz, uPrevRows);\n"
        + "        float fPrev = clamp(1.0 - dPrev / radius, 0.0, 1.0);\n"
        + "        plasma = max(plasma, pow(fPrev, 1.45) * (1.0 - uMix) * 0.72);\n"
        + "    }\n"
        + "    // Subtle neon ionization shimmer\n"
        + "    float hum = 0.95 + 0.05 * sin(uTime * 13.0 + floor(cell.y * 0.5));\n"
        + "    float b = bayer4(cell);\n"
        + "    float stepped = floor(plasma * hum * 5.0 + b) / 5.0;\n"
        + "    // Authentic neon spectrum: deep coral outer -> fiery orange mid -> pale gold tight sheath\n"
        + "    vec3 deepCoral = vec3(0.84, 0.16, 0.02);\n"
        + "    vec3 neonOrange = uColor.rgb;\n"
        + "    vec3 hotGold = vec3(1.0, 0.93, 0.68);\n"
        + "    vec3 col = (plasma > 0.68) ? hotGold : ((plasma > 0.36) ? neonOrange : deepCoral);\n"
        + "    float alpha = clamp(stepped * uIntensity * uColor.a, 0.0, 0.92);\n"
        + "    gl_FragColor = vec4(col, alpha);\n"
        + "}\n";

    /**
     * Exact 14-segment VFD phosphor glow shader: computes pixel distance to ONLY the illuminated
     * segments in {@code uMask} and applies 4x4 Bayer pixel-dithered cyan-mint phosphor scatter.
     */
    private static final String FRAG_VFD_SEG_GLOW = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform vec2 uPad;\n"
        + "uniform float uMask;\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + GLSL_BAYER4
        + "float segOn(float bit) { return mod(floor(uMask / exp2(bit)), 2.0); }\n"
        + "float segDist(vec2 p, vec2 a, vec2 b) {\n"
        + "    vec2 ab = b - a;\n"
        + "    float t = clamp(dot(p - a, ab) / max(0.0001, dot(ab, ab)), 0.0, 1.0);\n"
        + "    return length(p - (a + ab * t));\n"
        + "}\n"
        + "void main() {\n"
        + "    vec2 cell = floor(vUv * uSize);\n"
        + "    vec2 p = cell + vec2(0.5);\n"
        + "    vec2 a0 = uPad + vec2(1.0, 1.0);\n"
        + "    vec2 a1 = uSize - uPad - vec2(1.0, 1.0);\n"
        + "    vec2 m = (a0 + a1) * 0.5;\n"
        + "    float minD = 999.0;\n"
        + "    if (segOn(0.0) > 0.5) minD = min(minD, segDist(p, vec2(a0.x, a0.y), vec2(a1.x, a0.y)));\n"
        + "    if (segOn(1.0) > 0.5) minD = min(minD, segDist(p, vec2(a1.x, a0.y), vec2(a1.x, m.y)));\n"
        + "    if (segOn(2.0) > 0.5) minD = min(minD, segDist(p, vec2(a1.x, m.y), vec2(a1.x, a1.y)));\n"
        + "    if (segOn(3.0) > 0.5) minD = min(minD, segDist(p, vec2(a0.x, a1.y), vec2(a1.x, a1.y)));\n"
        + "    if (segOn(4.0) > 0.5) minD = min(minD, segDist(p, vec2(a0.x, m.y), vec2(a0.x, a1.y)));\n"
        + "    if (segOn(5.0) > 0.5) minD = min(minD, segDist(p, vec2(a0.x, a0.y), vec2(a0.x, m.y)));\n"
        + "    if (segOn(6.0) > 0.5) minD = min(minD, segDist(p, vec2(a0.x, m.y), vec2(m.x, m.y)));\n"
        + "    if (segOn(7.0) > 0.5) minD = min(minD, segDist(p, vec2(m.x, m.y), vec2(a1.x, m.y)));\n"
        + "    if (segOn(8.0) > 0.5) minD = min(minD, segDist(p, vec2(m.x, a0.y), vec2(m.x, m.y)));\n"
        + "    if (segOn(9.0) > 0.5) minD = min(minD, segDist(p, vec2(m.x, m.y), vec2(m.x, a1.y)));\n"
        + "    if (segOn(10.0) > 0.5) minD = min(minD, segDist(p, vec2(a0.x, a0.y), m));\n"
        + "    if (segOn(11.0) > 0.5) minD = min(minD, segDist(p, vec2(a1.x, a0.y), m));\n"
        + "    if (segOn(12.0) > 0.5) minD = min(minD, segDist(p, m, vec2(a0.x, a1.y)));\n"
        + "    if (segOn(13.0) > 0.5) minD = min(minD, segDist(p, m, vec2(a1.x, a1.y)));\n"
        + "    float raw = clamp(1.0 - minD / 4.8, 0.0, 1.0);\n"
        + "    float b = bayer4(cell);\n"
        + "    float band = floor(raw * raw * 4.0 + b) / 4.0;\n"
        + "    float alpha = clamp(band * uIntensity * uColor.a, 0.0, 0.80);\n"
        + "    gl_FragColor = vec4(uColor.rgb, alpha);\n"
        + "}\n";

    /** Pixel-dithered localized lamp halo for indicator jewels and annunciator lenses (hard Bayer steps). */
    private static final String FRAG_LAMP_BLOOM = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + "uniform float uPixelStep;\n"
        + GLSL_BAYER4
        + "void main() {\n"
        + "    float stepPx = max(1.0, uPixelStep);\n"
        + "    vec2 px = floor(vUv * uSize / stepPx);\n"
        + "    vec2 uv = (px + 0.5) * stepPx / max(uSize, vec2(1.0));\n"
        + "    vec2 d = (uv - vec2(0.5)) * 2.0;\n"
        + "    float dist = length(d * vec2(0.92, 1.04));\n"
        + "    float core = clamp(1.0 - dist * 0.92, 0.0, 1.0);\n"
        + "    float b = bayer4(px);\n"
        + "    float stepped = floor(core * core * 4.0 + b) / 4.0;\n"
        + "    float breath = 0.93 + 0.07 * sin(uTime * 2.1);\n"
        + "    float alpha = stepped * breath * uIntensity * uColor.a;\n"
        + "    vec3 hotCore = mix(uColor.rgb, vec3(1.0, 0.98, 0.92), step(0.68, core) * 0.48);\n"
        + "    gl_FragColor = vec4(hotCore, clamp(alpha, 0.0, 0.85));\n"
        + "}\n";

    /** Hard pixel-dithered CRT aperture-grille + traveling scan beam (no soft blurry fog). */
    private static final String FRAG_CRT_PHOSPHOR = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + GLSL_BAYER4
        + "void main() {\n"
        + "    vec2 px = floor(vUv * uSize / 2.0);\n"
        + "    vec2 uv = (px + 0.5) * 2.0 / max(uSize, vec2(1.0));\n"
        + "    float beamY = fract(uTime * 0.22);\n"
        + "    float beam = clamp(1.0 - abs(uv.y - beamY) * 18.0, 0.0, 1.0);\n"
        + "    float grille = (mod(px.x, 2.0) < 0.5) ? 1.0 : 0.72;\n"
        + "    float scan = (mod(px.y, 2.0) < 0.5) ? 1.0 : 0.82;\n"
        + "    float b = bayer4(px);\n"
        + "    float stepped = floor((beam * 0.44 + 0.05) * grille * scan * 4.0 + b) / 4.0;\n"
        + "    gl_FragColor = vec4(uColor.rgb, clamp(stepped * uIntensity * uColor.a, 0.0, 0.34));\n"
        + "}\n";

    /** A room light reflected by convex, smoked glass. Its light stays fixed as phosphor values change. */
    private static final String FRAG_SMOKED_CRT_GLASS = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + GLSL_BAYER4
        + "void main() {\n"
        + "    vec2 cell = floor(vUv * uSize);\n"
        + "    vec2 p = cell + 0.5 - 0.5 * uSize;\n"
        + "    float radius = clamp(min(uSize.x, uSize.y) * 0.10, 3.0, 10.0);\n"
        + "    vec2 corner = abs(p) - (0.5 * uSize - radius);\n"
        + "    float depth = radius - length(max(corner, 0.0)) - min(max(corner.x, corner.y), 0.0);\n"
        + "    if (depth <= 0.0) discard;\n"
        + "    vec2 s = p / (0.5 * uSize);\n"
        + "    vec3 normal = normalize(vec3(s.x * (0.37 + 0.16*s.y*s.y), s.y * (0.54 + 0.12*s.x*s.x), 1.0));\n"
        + "    vec2 reflected = reflect(vec3(0.0, 0.0, -1.0), normal).xy;\n"
        + "    vec2 offset = (reflected - vec2(-0.39, -0.61)) * vec2(1.7, 3.1);\n"
        + "    float room = 0.155 * exp(-1.7 * dot(offset, offset));\n"
        + "    float bandY = -0.68 + 0.14*reflected.x + 0.26*reflected.x*reflected.x;\n"
        + "    float dist = abs(reflected.y - bandY);\n"
        + "    float reach = 1.0 - smoothstep(-0.44, 0.27, reflected.x);\n"
        + "    float strip = reach * (0.14 * (1.0 - smoothstep(0.018, 0.085, dist))\n"
        + "                         + 0.15 * (1.0 - smoothstep(0.003, 0.016, dist)));\n"
        + "    float rim = (1.0 - smoothstep(0.7, 3.3, depth)) * max(0.0, dot(-s, vec2(0.62,0.68))) * 0.30;\n"
        + "    float shade = (1.0 - smoothstep(0.0, 7.0, depth)) * clamp(0.23 + 0.4*s.x + 0.26*s.y, 0.0, 0.69);\n"
        + "    float light = (room + strip + rim) * smoothstep(0.0, 1.0, depth);\n"
        + "    float alpha = light + shade;\n"
        + "    vec3 color = (light * vec3(0.68, 0.79, 0.83) + shade * vec3(0.012, 0.018, 0.023)) / max(0.001, alpha);\n"
        + "    gl_FragColor = vec4(color, floor(alpha * 36.0 + bayer4(cell)) / 36.0);\n"
        + "}\n";

    /** Pixel-quantized cylindrical glass tube reflection (sharp vertical specular + subtle dithered rim). */
    private static final String FRAG_NIXIE_GLASS = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + GLSL_BAYER4
        + "void main() {\n"
        + "    vec2 cell = floor(vUv * uSize);\n"
        + "    vec2 uv = (cell + 0.5) / max(uSize, vec2(1.0));\n"
        + "    float cy = abs(uv.y - 0.52) * 2.0;\n"
        + "    // Crisp pixel-stepped cylindrical cold-glass reflection on left & subtle orange rim bounce on right\n"
        + "    float leftSpec = step(abs(uv.x - 0.15), 0.045) * step(cy, 0.84) * 0.42;\n"
        + "    float rightRim = step(abs(uv.x - 0.89), 0.045) * step(cy, 0.82) * 0.28;\n"
        + "    float b = bayer4(cell);\n"
        + "    float baseBounce = floor(clamp(1.0 - (1.0 - uv.y) * 4.2, 0.0, 1.0) * 3.0 + b) / 3.0 * 0.26;\n"
        + "    vec3 col = vec3(0.86, 0.94, 1.0) * leftSpec + uColor.rgb * (rightRim + baseBounce);\n"
        + "    float alpha = clamp((leftSpec + rightRim + baseBounce) * uIntensity * uColor.a, 0.0, 0.65);\n"
        + "    gl_FragColor = vec4(col, alpha);\n"
        + "}\n";

    /** Hard pixel-dithered VFD smoked glass mesh reflection. */
    private static final String FRAG_VFD_PHOSPHOR = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform float uTime;\n"
        + "uniform vec4 uColor;\n"
        + "uniform float uIntensity;\n"
        + GLSL_BAYER4
        + "void main() {\n"
        + "    vec2 cell = floor(vUv * uSize);\n"
        + "    vec2 uv = (cell + 0.5) / max(uSize, vec2(1.0));\n"
        + "    float mesh = (mod(cell.x, 2.0) < 0.5 && mod(cell.y, 2.0) < 0.5) ? 0.16 : 0.0;\n"
        + "    float diag = step(abs(uv.x * 0.45 + uv.y - 0.30), 0.035) * 0.18;\n"
        + "    vec3 col = uColor.rgb * mesh + vec3(0.85, 1.0, 0.98) * diag;\n"
        + "    gl_FragColor = vec4(col, clamp((mesh + diag) * uIntensity * uColor.a, 0.0, 0.35));\n"
        + "}\n";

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
        + "    float h = hash(vec2(px.x * 0.45, px.y * 1.7));\n"
        + "    float grain = (h > 0.65) ? 0.16 : 0.0;\n"
        + "    gl_FragColor = vec4(uColor.rgb, clamp(grain * uIntensity * uColor.a, 0.0, 0.25));\n"
        + "}\n";

    private static final String KEY_BACKLIGHT = "#version 120\n" + "varying vec2 vUv;\n"
        + "uniform vec2 uSize;\n"
        + "uniform float uTime;\n"
        + "uniform float uIntensity;\n"
        + "uniform vec4 uColor;\n"
        + "void main() {\n"
        + "    vec2 cell = floor(vUv * uSize);\n"
        + "    vec2 inset = min(cell, uSize - vec2(1.0) - cell);\n"
        + "    float minEdge = min(inset.x, inset.y);\n"
        + "    float rimBand = 1.0 - step(3.0, minEdge);\n"
        + "    float innerRim = (1.0 - step(5.0, minEdge)) * step(3.0, minEdge);\n"
        + "    float grain = mod(cell.x + cell.y, 2.0);\n"
        + "    vec2 c = abs((cell + 0.5) / max(uSize, vec2(1.0)) - vec2(0.5)) * 2.0;\n"
        + "    float edgeBias = smoothstep(0.15, 0.95, max(c.x, c.y));\n"
        + "    float breath = 0.93 + 0.07 * sin(uTime * 2.8);\n"
        + "    float baseFace = (0.34 + 0.14 * edgeBias + 0.12 * grain) * breath;\n"
        + "    float alpha = min(0.84, (baseFace + 0.26 * rimBand + 0.10 * innerRim) * uIntensity);\n"
        + "    vec3 col = mix(uColor.rgb, vec3(1.0, 0.99, 0.96), rimBand * 0.28);\n"
        + "    gl_FragColor = vec4(col, alpha * uColor.a);\n"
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
    private static boolean simulatedNoGl20;

    private V8HardwareShaders() {}

    public static void setSimulatedNoGl20(boolean disableGl20) {
        simulatedNoGl20 = disableGl20;
    }

    public static boolean isSimulatedNoGl20() {
        return simulatedNoGl20;
    }

    public static boolean isAvailable() {
        if (!UiClock.shadersEnabled() || simulatedNoGl20) return false;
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

    @FunctionalInterface
    private interface UniformBinder {

        void bind(Program p);
    }

    private static void drawShaderQuad(Program p, int x, int y, int w, int h, int colorArgb, float intensity,
        float pixelStep, boolean additive, UniformBinder extra) {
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
            if (locTime >= 0) GL20.glUniform1f(locTime, V8MotionClock.seconds());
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
            if (extra != null) extra.bind(p);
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

    private static void uploadRowArray(Program p, String baseName, int[] rows) {
        for (int i = 0; i < 11; i++) {
            int loc = p.loc(baseName + "[" + i + "]");
            if (loc >= 0) {
                GL20.glUniform1f(loc, (rows != null && i < rows.length) ? (float) rows[i] : 0f);
            }
        }
    }

    /**
     * Exact glyph-coupled pixel-dithered glow: computes real distance to each lit pixel in the
     * character's bitmask and renders stepped Bayer-dithered emission hugging the numeral contour.
     */
    public static void drawGlyphGlow(int x, int y, int w, int h, int[] rowMasks, int cols, int rowCount, int padX,
        int padY, int colorArgb, float intensity, float pixelStep) {
        if (w < 6 || h < 6 || intensity <= 0.01f || UiClock.glowIntensity() <= 0.01f) return;
        Program p = getProgram("glyph_glow", FRAG_GLYPH_GLOW);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, colorArgb, intensity, pixelStep, true, prog -> {
                int lp = prog.loc("uPad");
                if (lp >= 0) GL20.glUniform2f(lp, padX, padY);
                int lg = prog.loc("uGrid");
                if (lg >= 0) GL20.glUniform2f(lg, cols, rowCount);
                uploadRowArray(prog, "uRows", rowMasks);
            });
            return;
        }
        // Safe pixel-contour fallback when GLSL is disabled or unavailable
        drawGlyphGlowFallback(
            x + padX,
            y + padY,
            Math.max(1, w - padX * 2),
            Math.max(1, h - padY * 2),
            rowMasks,
            cols,
            rowCount,
            colorArgb,
            intensity);
    }

    /** Adds light at the edge of each visible CRT cell after its pixelated face has been drawn. */
    static boolean drawMatrixLens(int x, int y, int w, int h, float originX, float originY, float lens, float pitch) {
        if (lens < 1.5f) return true;
        Program program = getProgram("matrix_lens", FRAG_MATRIX_LENS);
        if (program == null) return false;
        drawShaderQuad(program, x, y, w, h, 0xFFFFFFFF, 1f, 1f, false, shader -> {
            GL20.glUniform2f(shader.loc("uOffset"), x - originX, y - originY);
            GL20.glUniform1f(shader.loc("uPitch"), pitch);
            GL20.glUniform1f(shader.loc("uLens"), lens);
        });
        return true;
    }

    static void drawCrtDotGlow(int x, int y, int dot, int gap, int[] rowMasks, int columns, int phosphor,
        float intensity) {
        float glow = UiClock.glowIntensity();
        if (glow <= 0.01f) return;
        int step = dot + gap;
        Program p = getProgram("crt_dot_glow", FRAG_CRT_DOT_GLOW);
        if (p != null) {
            int pad = 3;
            int w = columns * step - gap;
            int h = rowMasks.length * step - gap;
            drawShaderQuad(p, x - pad, y - pad, w + pad * 2, h + pad * 2, phosphor, intensity, 1f, true, prog -> {
                GL20.glUniform2f(prog.loc("uGrid"), columns, rowMasks.length);
                GL20.glUniform2f(prog.loc("uDot"), dot, step);
                uploadRowArray(prog, "uRows", rowMasks);
            });
            return;
        }

        // A single low-intensity edge keeps the same cell positions on fixed-function hardware.
        float alpha = 0.135f * intensity * glow * (phosphor >>> 24) / 255f;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
            GL11.glColor4f(
                (phosphor >>> 16 & 255) / 255f,
                (phosphor >>> 8 & 255) / 255f,
                (phosphor & 255) / 255f,
                alpha);
            GL11.glBegin(GL11.GL_QUADS);
            for (int row = 0; row < rowMasks.length; row++) {
                int top = y + row * step;
                for (int col = 0; col < columns; col++) {
                    if ((rowMasks[row] & (1 << col)) == 0) continue;
                    int left = x + col * step;
                    drawUntexturedQuad(left, top - 1, left + dot, top);
                    drawUntexturedQuad(left, top + dot, left + dot, top + dot + 1);
                    drawUntexturedQuad(left - 1, top, left, top + dot);
                    drawUntexturedQuad(left + dot, top, left + dot + 1, top + dot);
                }
            }
            GL11.glEnd();
        } finally {
            GL11.glPopAttrib();
        }
    }

    private static void drawUntexturedQuad(int left, int top, int right, int bottom) {
        GL11.glVertex2f(left, top);
        GL11.glVertex2f(left, bottom);
        GL11.glVertex2f(right, bottom);
        GL11.glVertex2f(right, top);
    }

    /**
     * Authentic IN-18 cold-cathode neon gas discharge shader hugging the active (and transitioning
     * previous) 7x11 wire numeral contours with Bayer-dithered neon plasma!
     */
    public static void drawNixieDischarge(int x, int y, int w, int h, int[] curRows, int[] prevRows, int cols,
        int rowCount, int padX, int padY, float mix, int colorArgb, float intensity) {
        if (w < 6 || h < 10 || intensity <= 0.01f || UiClock.glowIntensity() <= 0.01f) return;
        Program p = getProgram("nixie_discharge", FRAG_NIXIE_DISCHARGE);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, colorArgb, intensity, 1.0f, true, prog -> {
                int lp = prog.loc("uPad");
                if (lp >= 0) GL20.glUniform2f(lp, padX, padY);
                int lg = prog.loc("uGrid");
                if (lg >= 0) GL20.glUniform2f(lg, cols, rowCount);
                int lm = prog.loc("uMix");
                if (lm >= 0) GL20.glUniform1f(lm, mix);
                uploadRowArray(prog, "uCurRows", curRows);
                uploadRowArray(prog, "uPrevRows", prevRows);
            });
            return;
        }
        drawGlyphGlowFallback(
            x + padX,
            y + padY,
            Math.max(1, w - padX * 2),
            Math.max(1, h - padY * 2),
            curRows,
            cols,
            rowCount,
            colorArgb,
            intensity);
    }

    /** Exact 14-segment VFD phosphor glow computed from ONLY the lit segments in {@code segMask}. */
    public static void drawVfdSegmentGlow(int x, int y, int w, int h, int padX, int padY, int segMask, int colorArgb,
        float intensity) {
        if (w < 8 || h < 10 || segMask == 0 || intensity <= 0.01f || UiClock.glowIntensity() <= 0.01f) return;
        Program p = getProgram("vfd_seg_glow", FRAG_VFD_SEG_GLOW);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, colorArgb, intensity, 1.0f, true, prog -> {
                int lp = prog.loc("uPad");
                if (lp >= 0) GL20.glUniform2f(lp, padX, padY);
                int lm = prog.loc("uMask");
                if (lm >= 0) GL20.glUniform1f(lm, (float) segMask);
            });
            return;
        }
        int faint = PixelDigitRenderer.withAlpha(colorArgb, Math.min(48, Math.round(intensity * 36f)));
        PixelDigitRenderer.drawDitherStrip(
            x + padX,
            y + padY,
            Math.max(2, w - padX * 2),
            Math.max(2, h - padY * 2),
            faint,
            0x00000000,
            2);
    }

    private static void drawGlyphGlowFallback(int x, int y, int w, int h, int[] rowMasks, int cols, int rowCount,
        int colorArgb, float intensity) {
        if (rowMasks == null || cols <= 0 || rowCount <= 0) return;
        int alpha = Math.min(84, Math.round(intensity * UiClock.glowIntensity() * 64f));
        if (alpha <= 4) return;
        int halo = PixelDigitRenderer.withAlpha(colorArgb, alpha);
        int cellW = Math.max(1, w / cols);
        int cellH = Math.max(1, h / rowCount);
        for (int r = 0; r < rowCount && r < rowMasks.length; r++) {
            int m = rowMasks[r];
            if (m == 0) continue;
            for (int c = 0; c < cols; c++) {
                if (((m >>> c) & 1) != 0) {
                    int px = x + c * cellW;
                    int py = y + r * cellH;
                    GuiDraw.drawRect(px - 1, py - 1, cellW + 2, cellH + 2, halo);
                }
            }
        }
    }

    static boolean drawKeyBacklight(int x, int y, int width, int height, int tint, float pulse) {
        if (width < 4 || height < 4 || pulse <= 0 || UiClock.glowIntensity() <= 0f) return false;
        Program program = getProgram("key_backlight", KEY_BACKLIGHT);
        if (program == null) return false;
        drawShaderQuad(program, x, y, width, height, tint, pulse, 1f, false, null);
        return true;
    }

    public static void drawLampBloom(int x, int y, int w, int h, int colorArgb, float intensity, float pixelStep) {
        if (w < 4 || h < 4 || intensity <= 0.01f || UiClock.glowIntensity() <= 0.01f) return;
        Program p = getProgram("lamp_bloom", FRAG_LAMP_BLOOM);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, colorArgb, intensity, pixelStep, true, null);
            return;
        }
        int alpha = Math.min(82, Math.round(intensity * UiClock.glowIntensity() * 68f));
        if (alpha > 4) {
            int halo = PixelDigitRenderer.withAlpha(colorArgb, alpha);
            PixelDigitRenderer
                .drawDitherStrip(x + 2, y + 2, Math.max(2, w - 4), Math.max(2, h - 4), halo, 0x00000000, 2);
        }
    }

    public static void drawCrtPhosphor(int x, int y, int w, int h, int phosphorArgb, float intensity) {
        if (w < 12 || h < 12 || intensity <= 0.01f || UiClock.glowIntensity() <= 0.01f) return;
        Program p = getProgram("crt_phosphor", FRAG_CRT_PHOSPHOR);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, phosphorArgb, intensity, 2.0f, true, null);
            return;
        }
        int faint = PixelDigitRenderer.withAlpha(phosphorArgb, 0x1A);
        GuiDraw.drawRect(x + 2, y + 2, Math.max(2, w - 4), 2, faint);
    }

    static boolean drawSmokedCrtGlass(int x, int y, int w, int h) {
        if (w < 14 || h < 12) return false;
        Program program = getProgram("smoked_crt_glass", FRAG_SMOKED_CRT_GLASS);
        if (program == null) return false;
        drawShaderQuad(program, x, y, w, h, 0xFFFFFFFF, 1.0f, 1.0f, false, null);
        return true;
    }

    public static void drawNixieGlass(int x, int y, int w, int h, int filamentArgb, float intensity) {
        if (w < 6 || h < 10 || intensity <= 0.01f || UiClock.glowIntensity() <= 0.01f) return;
        Program p = getProgram("nixie_glass", FRAG_NIXIE_GLASS);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, filamentArgb, intensity, 1.0f, true, null);
            return;
        }
        GuiDraw.drawRect(x + 1, y + 2, 1, Math.max(2, h - 4), 0x55FFFFFF);
    }

    public static void drawVfdPhosphor(int x, int y, int w, int h, int phosphorArgb, float intensity) {
        if (w < 10 || h < 10 || intensity <= 0.01f || UiClock.glowIntensity() <= 0.01f) return;
        Program p = getProgram("vfd_phosphor", FRAG_VFD_PHOSPHOR);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, phosphorArgb, intensity, 1.0f, true, null);
            return;
        }
        int faint = PixelDigitRenderer.withAlpha(phosphorArgb, Math.min(40, Math.round(intensity * 32f)));
        PixelDigitRenderer.drawDitherStrip(x + 2, y + 2, Math.max(2, w - 4), Math.max(2, h - 4), faint, 0x00000000, 2);
    }

    public static void drawSurfaceGrain(int x, int y, int w, int h, int tintArgb, float intensity) {
        if (w < 8 || h < 8 || intensity <= 0.01f || UiClock.glowIntensity() <= 0.01f) return;
        Program p = getProgram("surface_grain", FRAG_SURFACE_GRAIN);
        if (p != null) {
            drawShaderQuad(p, x, y, w, h, tintArgb, intensity, 2.0f, false, null);
        }
    }
}
