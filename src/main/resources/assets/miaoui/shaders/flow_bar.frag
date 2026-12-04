#version 120
// Chunky pixel-segmented Minecraft flowing energy progress bar (GLSL 1.20)

varying vec2 vUv;

uniform vec2 uSize;
uniform float uTime;
uniform float uProgress;
uniform vec4 uColorA;
uniform vec4 uColorB;
uniform vec4 uHighlight;

void main() {
    vec2 px = floor(vUv * uSize);
    float fillPx = floor(uProgress * uSize.x);
    if (px.x >= fillPx || fillPx < 1.0) discard;

    // Crisp pixel-stepped flowing chevrons (quantized to integer pixels)
    float shift = floor(uTime * 14.0);
    float band = mod(floor((px.x + px.y - shift) / 2.0), 4.0);
    vec3 col = (band < 2.0) ? uColorA.rgb : uColorB.rgb;

    // Subtle 1px cell groove every 8px for authentic GTNH/MC bar rhythm
    if (mod(px.x, 8.0) > 6.5 && uSize.y >= 6.0) {
        col *= 0.84;
    }

    // Traveling 2px highlight glint pixel
    float glintX = floor(fract(uTime * 0.55) * max(8.0, fillPx));
    if (abs(px.x - glintX) < 1.5) {
        col = mix(col, uHighlight.rgb, 0.45);
    }

    // Crisp 1px top highlight bevel & 1px bottom shadow bevel
    if (px.y < 1.0) {
        col = mix(col, uHighlight.rgb, 0.48);
    } else if (px.y >= uSize.y - 1.0) {
        col *= 0.72;
    }

    // Bright 1px leading edge pixel cap
    if (px.x >= fillPx - 1.5) {
        col = mix(col, uHighlight.rgb, 0.72);
    }

    gl_FragColor = vec4(clamp(col, 0.0, 1.0), uColorA.a);
}
