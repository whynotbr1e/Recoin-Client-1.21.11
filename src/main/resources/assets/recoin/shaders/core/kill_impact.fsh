#version 330

// Adapted from pulse-1.21.4. time = vertexColor.a, color = vertexColor.rgb.

in vec4 vertexColor;
in vec2 texCoord;
out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

void main() {
    float time = vertexColor.a;
    vec3 baseColor = vertexColor.rgb;

    // целая часть u (шаг 2) — прозрачность из пикера 0..255, дробная — координата квада
    float alphaCode = floor(texCoord.x * 0.5);
    float pickAlpha = alphaCode / 255.0;
    vec2 uv = vec2(texCoord.x - alphaCode * 2.0, texCoord.y);
    vec2 c = uv - 0.5;
    float dist = length(c);
    float angle = atan(c.y, c.x);

    float t = time;
    float fade = smoothstep(0.0, 0.05, t) * smoothstep(1.0, 0.25, t);

    float flashSize = 0.06 + 0.04 * (1.0 - t);
    float flash = exp(-dist * dist / (flashSize * flashSize)) * 2.0;

    float ripple = sin(dist * 40.0 - t * 15.0) * 0.5 + 0.5;
    float rippleMask = exp(-dist * dist / 0.04);
    float rings = ripple * rippleMask * 0.6;

    float n = noise(vec2(angle * 3.0 + t * 4.0, dist * 15.0));
    float energyGlow = exp(-dist * dist / 0.025) * (0.5 + n * 0.3);

    float sparks = 0.0;
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float sa = fi * 1.047 + t * (2.0 + fi * 0.5);
        float sr = 0.08 + 0.04 * sin(t * 5.0 + fi);
        vec2 sp = c - vec2(cos(sa) * sr, sin(sa) * sr);
        sparks += exp(-dot(sp, sp) / 0.0008) * 0.4;
    }

    float intensity = flash + rings + energyGlow + sparks;
    float mask = smoothstep(0.45, 0.3, dist);

    vec3 col = mix(baseColor, vec3(1.0), clamp(flash * 0.4, 0.0, 1.0));
    float a = clamp(intensity * fade * mask, 0.0, 1.0);
    if (a < 0.01) discard;
    // pickAlpha — прозрачность из пикера
    fragColor = vec4(col, a * pickAlpha);
}
