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
    for (int i = 0; i < 6; i++) {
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
    float baseStr = uv.y;
    float cx = uv.x - 0.5;

    float t = time;
    float fadeIn = smoothstep(0.0, 0.12, t);
    float fadeOut = smoothstep(1.0, 0.55, t);
    float fade = fadeIn * fadeOut;

    float rise = t * 10.0;

    float n1 = fbm(vec2(uv.x * 4.0 + 0.3, uv.y * 3.0 - rise));
    float n2 = fbm(vec2(uv.x * 6.0 - 1.5, uv.y * 5.0 - rise * 1.4));

    float halfW = 0.12 + 0.22 * baseStr + (n1 - 0.5) * 0.12;
    float shape = smoothstep(halfW, halfW * 0.2, abs(cx));

    float tipCutoff = 0.08 + n2 * 0.12;
    float heightFade = smoothstep(tipCutoff, tipCutoff + 0.3, uv.y);

    float intensity = shape * heightFade;

    float coreW = halfW * 0.35;
    float core = smoothstep(coreW, coreW * 0.1, abs(cx)) * heightFade;

    float ember = 0.0;
    for (int i = 0; i < 4; i++) {
        float fi = float(i);
        vec2 ep = vec2(uv.x * 5.0 + fi * 1.7, uv.y * 4.0 - rise * (1.0 + fi * 0.3) + fi * 2.0);
        float en = noise(ep);
        float spark = smoothstep(0.72, 0.78, en) * shape;
        ember += spark * 0.3;
    }

    intensity += ember;

    vec3 col;
    float heat = clamp(core * 1.5 + intensity * 0.3, 0.0, 1.0);
    vec3 white   = vec3(1.0, 1.0, 0.85);
    vec3 yellow  = vec3(1.0, 0.85, 0.2);
    vec3 orange  = vec3(1.0, 0.45, 0.05);
    vec3 tip     = color.rgb * 0.7;

    if (heat > 0.75) {
        col = mix(yellow, white, (heat - 0.75) / 0.25);
    } else if (heat > 0.45) {
        col = mix(orange, yellow, (heat - 0.45) / 0.3);
    } else if (heat > 0.15) {
        col = mix(tip, orange, (heat - 0.15) / 0.3);
    } else {
        col = tip * (heat / 0.15);
    }

    float a = clamp(intensity * fade, 0.0, 1.0);
    // color.a — прозрачность из пикера
    fragColor = vec4(col, a * color.a);
}
