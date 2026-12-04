#version 330

// Adapted from pulse-1.21.4. 1.21.11 has no per-draw `time`/`color` uniforms in our
// custom pipelines, so we encode them per-vertex:
//   vertexColor.rgb = effect color, vertexColor.a = animation time in [0..1] (8-bit).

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

float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) {
        v += a * noise(p);
        p *= 2.0;
        a *= 0.5;
    }
    return v;
}

void main() {
    float time = vertexColor.a;
    vec3 baseColor = vertexColor.rgb;

    // целая часть u (шаг 2) — прозрачность из пикера 0..255, дробная — координата квада
    float alphaCode = floor(texCoord.x * 0.5);
    float pickAlpha = alphaCode / 255.0;
    vec2 uv = vec2(texCoord.x - alphaCode * 2.0, texCoord.y);
    float cx = uv.x - 0.5;

    float t = time;
    float fadeIn = smoothstep(0.0, 0.1, t);
    float fadeOut = smoothstep(1.0, 0.5, t);
    float fade = fadeIn * fadeOut;

    float beamW = 0.015 + 0.008 * sin(t * 50.0);
    float beam = exp(-cx * cx / (beamW * beamW));

    float n1 = fbm(vec2(cx * 18.0, uv.y * 10.0 - t * 35.0));
    float off1 = (n1 - 0.5) * 0.3;
    float branch1 = exp(-(cx - off1) * (cx - off1) / 0.004);

    float n2 = fbm(vec2(cx * 22.0 + 5.0, uv.y * 8.0 - t * 28.0 + 3.0));
    float off2 = (n2 - 0.5) * 0.4;
    float branch2 = exp(-(cx - off2) * (cx - off2) / 0.006) * 0.5;

    float n3 = fbm(vec2(cx * 30.0 - 2.0, uv.y * 12.0 - t * 40.0 - 1.0));
    float off3 = (n3 - 0.5) * 0.2;
    float branch3 = exp(-(cx - off3) * (cx - off3) / 0.002) * 0.4;

    float intensity = beam * 2.0 + branch1 + branch2 + branch3;
    intensity *= 0.75 + 0.25 * noise(vec2(t * 60.0, uv.y * 15.0));

    float vertFade = smoothstep(0.0, 0.05, uv.y);

    vec3 core = vec3(1.0, 1.0, 1.0);
    vec3 col = mix(baseColor, core, clamp(intensity * 0.5, 0.0, 1.0));

    float a = clamp(intensity * fade * vertFade, 0.0, 1.0);
    if (a < 0.01) discard;
    // pickAlpha — прозрачность из пикера
    fragColor = vec4(col, a * pickAlpha);
}
