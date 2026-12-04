#version 120
// Pixel-stepped Minecraft button sheen & rim highlight shader (GLSL 1.20)

varying vec2 vUv;

uniform vec2 uSize;
uniform float uTime;
uniform float uHover;
uniform float uPress;
uniform float uPrimary;
uniform vec4 uSheenColor;
uniform vec4 uRimColor;

void main() {
    vec2 px = floor(vUv * uSize);
    float edge = min(min(px.x, uSize.x - 1.0 - px.x), min(px.y, uSize.y - 1.0 - px.y));

    // Crisp 1px Minecraft inner rim glow (stepped, zero blur)
    float rim = step(edge, 1.1) * (uHover * 0.45 + uPrimary * (0.18 + 0.10 * step(0.0, sin(uTime * 2.4)))) * (1.0 - uPress * 0.6);

    // Crisp stepped 45-degree pixel diagonal specular band!
    float diagPx = px.x + px.y;
    float span = uSize.x + uSize.y;
    float hoverPos = floor(fract(uTime * 0.78) * (span + 24.0)) - 12.0;
    float primPos = floor(fract(uTime * 0.36) * (span + 40.0)) - 20.0;

    float hoverDist = abs(diagPx - hoverPos);
    float hoverBand = (hoverDist < 2.0 ? 0.42 : (hoverDist < 4.0 ? 0.18 : 0.0)) * uHover;

    float primDist = abs(diagPx - primPos);
    float primBand = (primDist < 2.0 ? 0.24 : (primDist < 3.5 ? 0.10 : 0.0)) * uPrimary;

    // 1px crisp top pixel glint on hover
    float topLine = (px.y >= 1.0 && px.y < 2.0 && px.x >= 2.0 && px.x < uSize.x - 2.0) ? (uHover * 0.22 * (1.0 - uPress)) : 0.0;

    float sheenA = clamp(hoverBand + primBand + topLine, 0.0, 0.62) * uSheenColor.a;
    float rimA = clamp(rim, 0.0, 0.65) * uRimColor.a;

    vec3 outCol = uSheenColor.rgb * sheenA + uRimColor.rgb * rimA;
    float outAlpha = clamp(sheenA + rimA, 0.0, 0.72);
    if (outAlpha > 0.001) outCol /= outAlpha;

    gl_FragColor = vec4(outCol, outAlpha);
}
