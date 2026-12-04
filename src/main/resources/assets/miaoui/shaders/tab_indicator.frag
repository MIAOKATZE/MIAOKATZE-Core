#version 120
// Crisp pixel-stepped tab indicator crest (GLSL 1.20)

varying vec2 vUv;

uniform float uTime;
uniform float uHorizontal;
uniform vec4 uColorA;
uniform vec4 uColorB;

void main() {
    float along = (uHorizontal > 0.5) ? vUv.x : vUv.y;
    float pulse = step(0.0, sin(floor(along * 8.0) * 0.8 - floor(uTime * 10.0) * 0.5));
    vec3 col = mix(uColorA.rgb, uColorB.rgb, pulse * 0.45);
    float ends = step(0.04, along) * step(along, 0.96);
    gl_FragColor = vec4(col, ends * uColorA.a);
}
