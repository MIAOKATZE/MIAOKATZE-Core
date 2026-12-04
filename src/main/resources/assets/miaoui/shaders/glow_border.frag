#version 120
// Pixel-snapped traveling rune/energy perimeter border (GLSL 1.20)

varying vec2 vUv;

uniform vec2 uSize;
uniform float uTime;
uniform float uThickness;
uniform float uIntensity;
uniform vec4 uColorA;
uniform vec4 uColorB;

void main() {
    vec2 px = floor(vUv * uSize);
    float edge = min(min(px.x, uSize.x - 1.0 - px.x), min(px.y, uSize.y - 1.0 - px.y));
    if (edge > uThickness + 1.5) discard;

    // Quantized perimeter progress around the rectangle
    vec2 c = (px + 0.5) / max(vec2(1.0), uSize) - 0.5;
    float angle = fract(atan(c.y, c.x) / 6.2831853 + 1.0 - floor(uTime * 16.0) * 0.022);
    // 3-step crisp pixel energy comet
    float comet = angle > 0.72 ? 1.0 : (angle > 0.48 ? 0.62 : 0.30);

    float core = step(edge, max(0.9, uThickness - 0.2));
    float halo = (1.0 - core) * step(edge, uThickness + 0.9) * 0.32 * step(0.5, mod(px.x + px.y, 2.0));

    vec3 col = mix(uColorA.rgb, uColorB.rgb, step(0.8, comet));
    float alpha = (core * comet + halo * comet) * uIntensity * uColorA.a;
    gl_FragColor = vec4(col, clamp(alpha, 0.0, 0.92));
}
