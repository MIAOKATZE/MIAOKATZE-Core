// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package com.miaokatze.miaokatzecore.client.camera.slice;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import com.miaokatze.miaokatzecore.api.camera.CameraBasis;
import com.miaokatze.miaokatzecore.api.camera.CameraPose;
import com.miaokatze.miaokatzecore.api.camera.Cutaway;
import com.miaokatze.miaokatzecore.api.camera.OrthographicProjection;
import com.miaokatze.miaokatzecore.api.camera.SliceSurfaceRule;

/** Default-terrain and emulated-FFP slice bridge. Mutable state belongs to the render thread. */
public final class SliceShaders {

    public enum Domain {
        TERRAIN,
        TILE_ENTITIES,
        WORLD_PREVIEW
    }

    private static final Map<Integer, Locations> LOCATIONS = new HashMap<>();
    private static FrameData frame;
    private static Domain currentDomain;
    private static long generation;
    private static int enabledPrograms;

    private SliceShaders() {}

    /** No GL or optional renderer classes are initialized by constructing a frame. */
    public static final class FrameData {

        public final boolean enabled;
        final float lower, upper, band, upY, upZ, eyeOffset, inverseX, inverseY, inverseZ, inverseOffsetZ;
        final boolean featheredCaps, fillShadows;
        final float layerOffset;
        final Cutaway cutaway;
        final CameraBasis axes;
        final float depthOffset;
        public final int viewportX, viewportY, viewportWidth, viewportHeight;

        public FrameData(boolean enabled, double lowerBound, double upperBound, double bandWidth, CameraPose pose,
            OrthographicProjection projection, int viewportX, int viewportY, int viewportWidth, int viewportHeight) {
            this(
                enabled,
                lowerBound,
                upperBound,
                bandWidth,
                pose,
                projection,
                viewportX,
                viewportY,
                viewportWidth,
                viewportHeight,
                false);
        }

        public FrameData(boolean enabled, double lowerBound, double upperBound, double bandWidth, CameraPose pose,
            OrthographicProjection projection, int viewportX, int viewportY, int viewportWidth, int viewportHeight,
            boolean featheredCaps) {
            this(
                enabled,
                lowerBound,
                upperBound,
                bandWidth,
                pose,
                projection,
                viewportX,
                viewportY,
                viewportWidth,
                viewportHeight,
                featheredCaps,
                Cutaway.NONE,
                false);
        }

        FrameData(boolean enabled, double lowerBound, double upperBound, double bandWidth, CameraPose pose,
            OrthographicProjection projection, int viewportX, int viewportY, int viewportWidth, int viewportHeight,
            boolean featheredCaps, Cutaway cutaway, boolean fillShadows) {
            Objects.requireNonNull(pose, "pose");
            Objects.requireNonNull(projection, "projection");
            if (!Double.isFinite(lowerBound) || !Double.isFinite(upperBound)
                || lowerBound >= upperBound
                || !Double.isFinite(bandWidth)
                || bandWidth < 0
                || viewportWidth <= 0
                || viewportHeight <= 0) {
                throw new IllegalArgumentException("Invalid slice shader frame");
            }
            this.cutaway = cutaway;
            this.fillShadows = fillShadows;
            axes = cutaway.size() == 0 ? null : new CameraBasis(pose);
            depthOffset = (float) projection.depthOffset();
            this.enabled = enabled;
            this.featheredCaps = featheredCaps;
            layerOffset = (float) (pose.anchorY() - Math.floor(pose.anchorY()));
            // Retain precision at large world coordinates by making heights relative to the camera anchor.
            lower = (float) (lowerBound - pose.anchorY());
            upper = (float) (upperBound - pose.anchorY());
            band = (float) bandWidth;
            double pitch = Math.toRadians(pose.pitchDegrees());
            upY = (float) Math.cos(pitch);
            upZ = (float) Math.sin(pitch);
            eyeOffset = (float) (Math.sin(pitch) * projection.depthOffset());
            inverseX = (float) projection.halfWidth();
            inverseY = (float) projection.halfHeight();
            inverseZ = (float) (-(projection.far() - projection.near()) * .5);
            inverseOffsetZ = (float) (-(projection.far() + projection.near()) * .5);
            this.viewportX = viewportX;
            this.viewportY = viewportY;
            this.viewportWidth = viewportWidth;
            this.viewportHeight = viewportHeight;
        }
    }

    public static void beginFrame(FrameData data) {
        endFrame();
        if (data != null && data.enabled && unsupportedReason() == null) frame = data;
    }

    public static void endFrame() {
        boolean owned = frame != null || currentDomain != null;
        frame = null;
        currentDomain = null;
        generation++;
        if (owned && enabledPrograms != 0) Bridge.disableCurrentProgram();
    }

    /** Null means the default shader path is available. SDL GPU and active shader packs are unsupported. */
    public static String unsupportedReason() {
        try {
            return Bridge.unsupportedReason();
        } catch (LinkageError missingRenderer) {
            return "Angelica default shader backend is unavailable";
        }
    }

    public static Scope domain(Domain domain) {
        Objects.requireNonNull(domain, "domain");
        if (frame == null) return new Scope(null, generation, false);
        Domain previous = currentDomain;
        if (enabledPrograms != 0) Bridge.disableCurrentProgram();
        // No Scope exists to unwind an entry whose native preparation fails.
        currentDomain = domain;
        return new Scope(previous, generation, true);
    }

    public static final class Scope implements AutoCloseable {

        private final Domain previous;
        private final long frameGeneration;
        private final boolean participating;
        private boolean closed;

        private Scope(Domain previous, long frameGeneration, boolean participating) {
            this.previous = previous;
            this.frameGeneration = frameGeneration;
            this.participating = participating;
        }

        @Override
        public void close() {
            if (closed) return;
            closed = true;
            if (!participating || frameGeneration != generation) return;
            currentDomain = previous;
            if (enabledPrograms != 0) Bridge.disableCurrentProgram();
        }
    }

    /** Called after the actual FFP bind/upload, never with GLSM's logical activeProgram=0. */
    public static void upload(int program) {
        if (program > 0 && (wantsEnabled() || enabledPrograms != 0)) Bridge.upload(program);
    }

    public static void uploadCurrentProgram() {
        if (wantsEnabled() || enabledPrograms != 0) Bridge.uploadCurrentProgram();
    }

    public static void forgetProgram(int program) {
        Locations removed = LOCATIONS.remove(program);
        if (removed != null && removed.enabledValue) enabledPrograms--;
    }

    public static void resourceReloaded() {
        endFrame();
        // Resource reload does not destroy Angelica's cached FFP programs. Retain pending disables until
        // their next real bind, or until the existing program-deletion hook calls forgetProgram.
        LOCATIONS.entrySet()
            .removeIf(entry -> !entry.getValue().enabledValue);
    }

    private static boolean wantsEnabled() {
        return frame != null && (currentDomain == Domain.TERRAIN || currentDomain == Domain.TILE_ENTITIES
            || currentDomain == Domain.WORLD_PREVIEW);
    }

    public static String terrainSource(String resource, String source) {
        if (isSDLGPU()) return source;
        if ("sodium:blocks/block_layer_opaque.vsh".equals(resource)) return vertexSource(source, false);
        if ("angelica:blocks/block_layer_opaque.fsh".equals(resource)) return fragmentSource(source);
        return source;
    }

    /** Use transformed centerline coordinates before wide-line screen-space expansion. */
    public static String vertexSource(String source, boolean fixedFunction) {
        if (isSDLGPU()) return source;
        if (source.contains("v_CoreSliceEye")) return source;
        String declarations = "out vec3 v_CoreSliceEye;\n";
        String assignment;
        if (fixedFunction) {
            declarations += "uniform vec4 u_CoreSliceInverseProjection;\n";
            String position = "gl_Position";
            if (source.contains("  gl_Position = angelica_lineQuad(")) {
                String widening = "  gl_Position = angelica_lineQuad(gl_Position, lineOther, lineCorner, u_ViewportSize, u_LineWidth, lineT);";
                if (!source.contains(widening)) throw new IllegalStateException("Unsupported wide-line vertex layout");
                source = source.replace(
                    widening,
                    "  vec4 coreSliceLineThis = gl_Position;\n" + widening
                        + "\n  vec4 coreSliceLineCenter = mix(lineStart ? coreSliceLineThis : lineOther, "
                        + "lineStart ? lineOther : coreSliceLineThis, lineT);");
                position = "coreSliceLineCenter";
            }
            assignment = "\n  v_CoreSliceEye = (" + position
                + ".xyz / "
                + position
                + ".w) * "
                + "u_CoreSliceInverseProjection.xyz + vec3(0.0, 0.0, u_CoreSliceInverseProjection.w);\n";
        } else {
            // A sky-only correction misses the Nether floor. Adjust the native light sample
            // before tint, face shading and AO, without touching the shared lightmap or gamma.
            String light = "vec4 lightColor = _light_color(_vert_tex_light_coord);";
            if (source.contains(light)) {
                declarations += "uniform int u_CoreSliceEnabled;\nuniform int u_CoreFillShadows;\n";
                source = source.replace(
                    light,
                    light + "\n    if (u_CoreSliceEnabled != 0 && u_CoreFillShadows != 0) {"
                        + "\n        float shade = max(0.0, 1.0 - max(lightColor.r, max(lightColor.g, lightColor.b)));"
                        + "\n        lightColor.rgb += 0.45 * shade * shade;"
                        + "\n    }");
            }
            assignment = "\n  v_CoreSliceEye = (u_ModelViewMatrix * vec4(position, 1.0)).xyz;\n";
        }
        int main = source.indexOf("void main() {");
        int end = source.lastIndexOf('}');
        if (main < 0 || end < main) throw new IllegalStateException("Unsupported vertex shader layout");
        return source.substring(0, main) + declarations
            + source.substring(main, end)
            + assignment
            + source.substring(end);
    }

    public static String fragmentSource(String source) {
        if (isSDLGPU()) return source;
        if (source.contains("coreSliceDiscard")) return source;
        int main = source.indexOf("void main() {");
        if (main < 0) throw new IllegalStateException("Unsupported fragment shader layout");
        return source.substring(0, main) + FragmentSource.VALUE
            + source.substring(main)
                .replace("void main() {", "void main() {\n  coreSliceDiscard();");
    }

    private static boolean isSDLGPU() {
        try {
            return Bridge.isSDLGPU();
        } catch (LinkageError missingRenderer) {
            // Preserve standalone source transformation when the optional renderer is absent.
            return false;
        }
    }

    /** Forward the new varying through wide-line near-plane interpolation. */
    public static String geometrySource(String source) {
        int main = source.indexOf("void main() {");
        if (main < 0) throw new IllegalStateException("Unsupported RC geometry shader layout");
        String result = source.substring(0, main) + "in vec3 v_CoreSliceEye_gs[];\nout vec3 v_CoreSliceEye;\n"
            + source.substring(main);
        // RC1 emits the original endpoints; RC2 clips near-plane endpoints and interpolates their varyings.
        boolean interpolated = source.contains("v_Color = mix(v_Color_gs[0], v_Color_gs[1], t0);");
        for (int i = 0; i < 2; i++) {
            String anchor = interpolated ? "v_Color = mix(v_Color_gs[0], v_Color_gs[1], t" + i + ");"
                : "v_Color = v_Color_gs[" + i + "];";
            if (!result.contains(anchor)) throw new IllegalStateException("Unsupported RC wide-line varying layout");
            String varying = interpolated ? "mix(v_CoreSliceEye_gs[0], v_CoreSliceEye_gs[1], t" + i + ")"
                : "v_CoreSliceEye_gs[" + i + "]";
            result = result.replace(anchor, anchor + "\n    v_CoreSliceEye = " + varying + ";");
        }
        return result;
    }

    private static final class FragmentSource {

        static final String VALUE = load();

        private static String load() {
            String path = "/assets/miaokatzecore/shaders/slice_fragment.glsl";
            try (InputStream input = SliceShaders.class.getResourceAsStream(path)) {
                if (input == null) throw new IllegalStateException("Missing " + path);
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[2048];
                int count;
                while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
                String text = new String(bytes.toByteArray(), StandardCharsets.UTF_8);
                StringBuilder thresholds = new StringBuilder("const float coreSliceBayer[16] = float[16](");
                for (int y = 0; y < 4; y++) {
                    for (int x = 0; x < 4; x++) {
                        if (x != 0 || y != 0) thresholds.append(',');
                        thresholds.append(SliceSurfaceRule.thresholdAt(x, y));
                    }
                }
                thresholds.append(");\n");
                text = text.replace("CORE_WINDOW_COUNT", Integer.toString(Cutaway.MAX_WINDOWS));
                return text.replace(
                    "// CORE_SLICE_CONSTANTS",
                    thresholds.toString() + "const float coreSliceCapEpsilon = "
                        + SliceSurfaceRule.CAP_EPSILON
                        + ";\n"
                        + "const float coreSliceNormalThreshold = "
                        + SliceSurfaceRule.NORMAL_Y_THRESHOLD
                        + ";\n");
            } catch (IOException failure) {
                throw new IllegalStateException("Cannot read slice shader", failure);
            }
        }
    }

    private static final class Locations {

        final int enabled, bounds, worldUp, inverseProjection, featheredCaps;
        final int cutInfo, kept, axisX, axisZ, fillShadows;
        final int[] windows = new int[Cutaway.MAX_WINDOWS * 2];
        boolean enabledValue;
        FrameData uploadedData;

        Locations(int program) {
            enabled = Bridge.location(program, "u_CoreSliceEnabled");
            bounds = Bridge.location(program, "u_CoreSliceBounds");
            worldUp = Bridge.location(program, "u_CoreSliceWorldUp");
            inverseProjection = Bridge.location(program, "u_CoreSliceInverseProjection");
            featheredCaps = Bridge.location(program, "u_CoreSliceFeatheredCaps");
            cutInfo = Bridge.location(program, "u_CoreCutInfo");
            fillShadows = Bridge.location(program, "u_CoreFillShadows");
            kept = Bridge.location(program, "u_CoreKept");
            axisX = Bridge.location(program, "u_CoreAxisX");
            axisZ = Bridge.location(program, "u_CoreAxisZ");
            if (cutInfo >= 0) for (int i = 0; i < windows.length; i++) {
                windows[i] = Bridge.location(program, "u_CoreWindows[" + i + "]");
            }
        }
    }

    /** Optional Angelica symbols stay in this lazy class; public lifecycle calls are safe without Angelica. */
    private static final class Bridge {

        private static boolean isSDLGPU() {
            return com.gtnewhorizons.angelica.glsm.backend.BackendManager.RENDER_BACKEND.isSDLGPU();
        }

        private static String unsupportedReason() {
            // Bare slice uniforms change SDL's UBO layout even when no slice frame is active.
            if (isSDLGPU()) return "Height slicing does not support the SDL GPU backend";
            return com.gtnewhorizons.angelica.rendering.celeritas.api.IrisShaderProviderHolder.isActive()
                ? "Height slicing does not support active Iris shader packs"
                : null;
        }

        private static int location(int program, String name) {
            return com.gtnewhorizons.angelica.glsm.backend.BackendManager.RENDER_BACKEND
                .getUniformLocation(program, name);
        }

        private static void uploadCurrentProgram() {
            upload(com.gtnewhorizons.angelica.glsm.backend.BackendManager.RENDER_BACKEND.getInteger(0x8B8D));
        }

        private static void upload(int program) {
            if (program <= 0) return;
            boolean enabled = wantsEnabled();
            Locations locations = LOCATIONS.get(program);
            if (locations == null) {
                // No frame/owner means no location lookups. Shader-pack programs are never discovered or cached.
                if (!enabled
                    || com.gtnewhorizons.angelica.rendering.celeritas.api.IrisShaderProviderHolder.isActive()) {
                    return;
                }
                locations = new Locations(program);
                if (locations.enabled < 0) return;
                LOCATIONS.put(program, locations);
            }
            com.gtnewhorizons.angelica.glsm.backend.RenderBackend backend = com.gtnewhorizons.angelica.glsm.backend.BackendManager.RENDER_BACKEND;
            FrameData data = frame;
            if (locations.enabledValue != enabled) {
                backend.uniform1i(locations.enabled, enabled ? 1 : 0);
                locations.enabledValue = enabled;
                enabledPrograms += enabled ? 1 : -1;
            }
            if (!enabled) return;
            if (locations.uploadedData == data) return;
            backend.uniform3f(locations.bounds, data.lower, data.upper, data.band);
            if (locations.fillShadows >= 0) backend.uniform1i(locations.fillShadows, data.fillShadows ? 1 : 0);
            if (locations.featheredCaps >= 0) backend.uniform1i(locations.featheredCaps, data.featheredCaps ? 1 : 0);
            backend.uniform4f(locations.worldUp, 0, data.upY, data.upZ, data.eyeOffset);
            if (locations.inverseProjection >= 0) backend.uniform4f(
                locations.inverseProjection,
                data.inverseX,
                data.inverseY,
                data.inverseZ,
                data.inverseOffsetZ);
            if (locations.cutInfo >= 0) {
                backend.uniform3f(locations.cutInfo, data.cutaway.size(), data.depthOffset, data.layerOffset);
                if (data.cutaway.size() != 0) {
                    CameraBasis axes = data.axes;
                    CameraPose pose = axes.pose();
                    double x = Math.floor(pose.anchorX()), y = Math.floor(pose.anchorY()),
                        z = Math.floor(pose.anchorZ());
                    Cutaway.Focus kept = data.cutaway.kept();
                    if (kept == null) backend.uniform4f(locations.kept, 0, 0, 0, 0);
                    else backend
                        .uniform4f(locations.kept, (float) (kept.x - x), (float) (kept.y - y), (float) (kept.z - z), 1);
                    backend.uniform4f(
                        locations.axisX,
                        (float) axes.rightX(),
                        (float) axes.upX(),
                        (float) -axes.forwardX(),
                        (float) (pose.anchorX() - x));
                    backend.uniform4f(
                        locations.axisZ,
                        (float) axes.rightZ(),
                        (float) axes.upZ(),
                        (float) -axes.forwardZ(),
                        (float) (pose.anchorZ() - z));
                    for (int i = 0; i < data.cutaway.size(); i++) {
                        Cutaway.Window w = data.cutaway.window(i);
                        backend.uniform4f(
                            locations.windows[i * 2],
                            (float) (w.minX - x),
                            (float) (w.minY - y),
                            (float) (w.minZ - z),
                            0);
                        backend.uniform4f(
                            locations.windows[i * 2 + 1],
                            (float) (w.maxX - x),
                            (float) (w.maxY - y),
                            (float) (w.maxZ - z),
                            0);
                    }
                }
            }
            locations.uploadedData = data;
        }

        private static void disableCurrentProgram() {
            com.gtnewhorizons.angelica.glsm.backend.RenderBackend backend = com.gtnewhorizons.angelica.glsm.backend.BackendManager.RENDER_BACKEND;
            // The logical program is zero while an FFP program is physically bound.
            int current = backend.getInteger(0x8B8D);
            Locations locations = LOCATIONS.get(current);
            if (locations == null || !locations.enabledValue) return;
            backend.uniform1i(locations.enabled, 0);
            locations.enabledValue = false;
            enabledPrograms--;
        }
    }
}
