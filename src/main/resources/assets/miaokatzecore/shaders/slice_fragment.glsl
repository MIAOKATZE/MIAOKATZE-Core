in vec3 v_CoreSliceEye;
uniform int u_CoreSliceEnabled;
uniform int u_CoreSliceFeatheredCaps;
uniform vec3 u_CoreSliceBounds; // lower, upper, inside feather width; relative to camera anchor Y
uniform vec4 u_CoreSliceWorldUp; // world +Y in eye coordinates, eye-to-anchor offset
uniform vec3 u_CoreCutInfo; // number of windows, depth offset, fractional anchor Y
uniform vec4 u_CoreKept; // preserved subject relative to anchor, w=1 when active
uniform vec4 u_CoreAxisX;
uniform vec4 u_CoreAxisZ;
uniform vec4 u_CoreWindows[2 * CORE_WINDOW_COUNT]; // minimum and exclusive maximum
// CORE_SLICE_CONSTANTS

void coreSliceDiscard() {
    if (u_CoreSliceEnabled == 0) return;
    float y = dot(v_CoreSliceEye, u_CoreSliceWorldUp.xyz) + u_CoreSliceWorldUp.w;
    vec3 crossNormal = cross(dFdx(v_CoreSliceEye), dFdy(v_CoreSliceEye));
    float lengthSquared = dot(crossNormal, crossNormal);
    if (u_CoreCutInfo.x > 0.0) {
        // Convert eye coordinates to anchor-relative cell indices. Bias every cut face into its owning voxel.
        vec3 eye = v_CoreSliceEye + vec3(0.0, 0.0, u_CoreCutInfo.y);
        if (lengthSquared > 1e-20)
            eye -= crossNormal * inversesqrt(lengthSquared) * (gl_FrontFacing ? coreSliceCapEpsilon : -coreSliceCapEpsilon);
        vec3 grid = vec3(dot(eye, u_CoreAxisX.xyz) + u_CoreAxisX.w,
            dot(eye, u_CoreSliceWorldUp.xyz) + u_CoreCutInfo.z,
            dot(eye, u_CoreAxisZ.xyz) + u_CoreAxisZ.w);
        vec3 cell = floor(grid);
        bool kept = u_CoreKept.w > 0.0 && all(equal(cell.xz, u_CoreKept.xz))
            && (cell.y == u_CoreKept.y || cell.y == u_CoreKept.y - 1.0);
        if (!kept) {
            for (int i = 0; i < int(u_CoreCutInfo.x); ++i) {
                if (all(greaterThanEqual(cell, u_CoreWindows[2 * i].xyz))
                    && all(lessThan(cell, u_CoreWindows[2 * i + 1].xyz))) discard;
            }
        }
        // Continue through the native height limit when a roof sits below a mountain.
    }
    float normalY = lengthSquared > 1e-20
        ? dot(crossNormal * inversesqrt(lengthSquared), u_CoreSliceWorldUp.xyz)
            * (gl_FrontFacing ? 1.0 : -1.0)
        : 0.0;
    if (u_CoreSliceFeatheredCaps != 0 && u_CoreSliceBounds.z > 0.0) {
        float insideY = y + (normalY >= coreSliceNormalThreshold ? -coreSliceCapEpsilon
            : normalY <= -coreSliceNormalThreshold ? coreSliceCapEpsilon : 0.0);
        // Bounds are relative to anchor Y; use the anchor's fractional part for world-aligned layers.
        y = floor(insideY + u_CoreCutInfo.z) + 0.5 - u_CoreCutInfo.z;
    }
    // Classify a coplanar underside explicitly. Interpolation error must never reveal it in stripes.
    if (abs(normalY) >= coreSliceNormalThreshold) {
        if (abs(y - u_CoreSliceBounds.y) <= coreSliceCapEpsilon) {
            if (normalY < 0.0) discard;
            return;
        }
        if (abs(y - u_CoreSliceBounds.x) <= coreSliceCapEpsilon) {
            if (normalY > 0.0) discard;
            return;
        }
    }
    if (y < u_CoreSliceBounds.x || y >= u_CoreSliceBounds.y) discard;
    float coverage = u_CoreSliceBounds.z > 0.0
        ? smoothstep(0.0, u_CoreSliceBounds.z,
            min(y - u_CoreSliceBounds.x, u_CoreSliceBounds.y - y))
        : 1.0;
    ivec2 pixel = ivec2(floor(gl_FragCoord.xy)) & ivec2(3);
    if (coverage < coreSliceBayer[pixel.y * 4 + pixel.x]) discard;
}
