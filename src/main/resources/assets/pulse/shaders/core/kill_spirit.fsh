#version 150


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
    float alphaCode = floor(texCoord.x * 0.5);
    vec4 color = vec4(vertexColor.rgb, alphaCode / 255.0);
    vec2 effectUv = vec2(texCoord.x - alphaCode * 2.0, texCoord.y);
    vec2 uv = effectUv;
    vec2 c = uv - 0.5;
    float t = time;

    float fadeIn = smoothstep(0.0, 0.2, t);
    float fadeOut = smoothstep(1.0, 0.5, t);
    float fade = fadeIn * fadeOut;

    float edgeFade = smoothstep(0.5, 0.35, abs(c.x)) * smoothstep(0.5, 0.35, abs(c.y));

    float wobbleX = sin(t * 8.0) * 0.03;
    float wobbleY = cos(t * 6.0) * 0.02;
    vec2 bodyCenter = c - vec2(wobbleX, wobbleY - 0.03);

    float n1 = fbm(vec2(uv.x * 3.0 + t * 1.5, uv.y * 4.0 - t * 4.0));
    float n2 = fbm(vec2(uv.x * 5.0 - t * 2.0, uv.y * 3.0 - t * 3.5));
    vec2 distorted = bodyCenter + vec2((n1 - 0.5) * 0.08, (n2 - 0.5) * 0.06);
    float bodyDist = length(distorted * vec2(2.2, 1.3));
    float body = smoothstep(0.3, 0.06, bodyDist);

    float coreDist = length(bodyCenter * vec2(2.5, 1.5));
    float core = exp(-coreDist * coreDist / 0.018);

    float wisps = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float wx = c.x + sin(t * (2.5 + fi) + fi * 1.7) * (0.02 + fi * 0.015);
        float wy = c.y - 0.08 * (fi + 1.0);
        vec2 wp = vec2(wx * (2.0 + fi * 0.5), wy * 0.8);
        float wd = length(wp);
        float wn = fbm(vec2(wx * 4.0 + fi * 2.0, wy * 3.0 - t * (3.0 + fi * 0.5)));
        wisps += smoothstep(0.2 + fi * 0.02, 0.0, wd) * wn * (0.4 - fi * 0.08);
    }

    float sparks = 0.0;
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        vec2 sp = vec2(c.x + sin(fi * 3.0 + t * 4.0) * 0.06,
                       c.y + 0.1 + fi * 0.05 - fract(t * (1.5 + fi * 0.3)) * 0.25);
        float sd = length(sp * vec2(4.0, 2.0));
        sparks += exp(-sd * sd / 0.002) * 0.25;
    }

    float intensity = body + wisps + core * 1.2 + sparks;

    vec3 coreCol = vec3(1.0);
    vec3 bodyCol = mix(color.rgb, vec3(1.0), 0.5);
    vec3 wispCol = color.rgb * 0.8;
    vec3 col = mix(wispCol, bodyCol, clamp(body, 0.0, 1.0));
    col = mix(col, coreCol, clamp(core * 0.9, 0.0, 1.0));

    float a = clamp(intensity * fade * edgeFade, 0.0, 1.0) * 0.9;
    // color.a — прозрачность из пикера
    fragColor = vec4(col, a * color.a);
}
