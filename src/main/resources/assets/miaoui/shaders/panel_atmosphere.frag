#version 120
// Pixel-quantized & Bayer-dithered Minecraft panel atmosphere shader (GLSL 1.20)

varying vec2 vUv;

uniform vec2 uSize;
uniform float uTime;
uniform vec4 uColorA;
uniform vec4 uColorB;
uniform vec4 uVignette;
uniform float uParticleAmount;
uniform float uStyleMode;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

// 4x4 ordered Bayer matrix for crisp Minecraft pixel dithering
float bayer4(vec2 p) {
    vec2 m = mod(floor(p), 4.0);
    int idx = int(m.x) + int(m.y) * 4;
    if (idx == 0) return 0.0 / 16.0;
    if (idx == 1) return 8.0 / 16.0;
    if (idx == 2) return 2.0 / 16.0;
    if (idx == 3) return 10.0 / 16.0;
    if (idx == 4) return 12.0 / 16.0;
    if (idx == 5) return 4.0 / 16.0;
    if (idx == 6) return 14.0 / 16.0;
    if (idx == 7) return 6.0 / 16.0;
    if (idx == 8) return 3.0 / 16.0;
    if (idx == 9) return 11.0 / 16.0;
    if (idx == 10) return 1.0 / 16.0;
    if (idx == 11) return 9.0 / 16.0;
    if (idx == 12) return 15.0 / 16.0;
    if (idx == 13) return 7.0 / 16.0;
    if (idx == 14) return 13.0 / 16.0;
    return 5.0 / 16.0;
}

void main() {
    // Snap strictly to integer logical MC pixels
    vec2 px = floor(vUv * uSize);
    vec2 qUv = (px + 0.5) / max(vec2(1.0), uSize);
    float dither = bayer4(px);

    // 1. Subtle stepped pixel-dithered edge vignette (clean on both dark and light MC surfaces)
    vec2 centered = (qUv - 0.5) * 2.0;
    float radial = dot(centered, centered);
    float rawVig = smoothstep(1.02, 1.94, radial) * uVignette.a * 0.40;
    float vig = floor(rawVig * 32.0 + dither) / 32.0;

    // 2. Stepped corner aura (pixel-dithered)
    float breath = 0.78 + 0.22 * sin(uTime * 1.1);
    float g1 = exp(-length((qUv - vec2(0.10, 0.08)) * vec2(1.7, 2.3)) * 2.8) * uColorA.a * breath * 0.78;
    float g2 = exp(-length((qUv - vec2(0.90, 0.92)) * vec2(1.7, 2.3)) * 2.8) * uColorB.a * (1.2 - breath * 0.35) * 0.78;
    float auraA = floor(g1 * 22.0 + dither) / 32.0;
    float auraB = floor(g2 * 22.0 + dither) / 32.0;

    // The caller uses SRC_ALPHA. Keep RGB unassociated so fine dither does not turn into black specks.
    float weight = vig + auraA + auraB;
    vec3 col = (uVignette.rgb * vig + uColorA.rgb * auraA + uColorB.rgb * auraB) / max(weight, 0.0001);
    float alpha = min(weight, 0.48);

    // 3. Crisp 1px / 2px Minecraft pixel sparkles (hard square pixels, NEVER blurry circles!)
    if (uParticleAmount > 0.01) {
        float stepT = floor(uTime * 10.0) / 10.0;
        float driftY = (uStyleMode < 1.5) ? stepT * 5.0 : -stepT * 4.0;
        vec2 shifted = floor(px + vec2(0.0, driftY));
        vec2 cell = floor(shifted / 32.0);
        vec2 local = mod(shifted, 32.0);
        float rnd = hash21(cell);
        if (rnd > 0.74) {
            vec2 sp = floor(vec2(hash21(cell + 13.7), hash21(cell + 41.3)) * 26.0) + 3.0;
            vec2 d = abs(local - sp);
            float twinkle = step(0.35, 0.5 + 0.5 * sin(uTime * (2.0 + rnd * 2.0) + rnd * 15.0));
            // Plus-shaped pixel sparkle or crisp 1px pixel mote
            bool isSpark = (d.x < 0.5 && d.y < 0.5) || (twinkle > 0.5 && ((d.x < 1.5 && d.y < 0.5) || (d.y < 1.5 && d.x < 0.5)));
            if (isSpark) {
                float pA = (d.x < 0.5 && d.y < 0.5) ? 0.65 * uParticleAmount : 0.28 * uParticleAmount;
                vec3 pCol = mix(uColorA.rgb, uColorB.rgb, hash21(cell + 7.1));
                col = pCol;
                alpha = max(alpha, pA);
            }
        }
    }

    // 4. Enamel stepped pixel radar scan line (mode 2)
    if (abs(uStyleMode - 2.0) < 0.25) {
        float scanX = floor(fract(uTime * 0.16) * uSize.x);
        float dist = abs(px.x - scanX);
        if (dist < 1.5) {
            col = uColorA.rgb;
            alpha = max(alpha, 0.085);
        } else if (dist < 4.5 && dither > 0.5) {
            col = uColorA.rgb;
            alpha = max(alpha, 0.04);
        }
    }

    // 5. Sci-Fi soft frosted mist-blue horizontal holographic scan wave (mode 3)
    if (abs(uStyleMode - 3.0) < 0.25) {
        float scanY = floor(fract(uTime * 0.11) * uSize.y);
        float dy = abs(px.y - scanY);
        if (dy < 1.5) {
            col = mix(uColorA.rgb, vec3(0.90, 0.96, 0.99), 0.35);
            alpha = max(alpha, 0.075);
        } else if (dy < 5.0 && dither > 0.5) {
            col = uColorA.rgb;
            alpha = max(alpha, 0.03);
        }
    }

    gl_FragColor = vec4(col, alpha);
}
