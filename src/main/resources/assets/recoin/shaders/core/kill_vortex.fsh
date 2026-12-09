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
    for (int i = 0; i < 4; i++) {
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
    float dist = length(c);
    float angle = atan(c.y, c.x);

    float t = time;
    float fadeIn = smoothstep(0.0, 0.15, t);
    float fadeOut = smoothstep(1.0, 0.65, t);
    float fade = fadeIn * fadeOut;

    float rotSpeed = 8.0 + t * 20.0;

    float spiral = angle + dist * (6.0 + t * 12.0) - t * rotSpeed;
    float arms = pow(sin(spiral * 3.0) * 0.5 + 0.5, 1.5);

    float innerR = 0.05 + 0.1 * (1.0 - t);
    float outerR = 0.42 - 0.08 * t;
    float ring = smoothstep(outerR, outerR - 0.08, dist) * smoothstep(innerR - 0.04, innerR, dist);

    float coreR = max(0.01, 0.15 * (1.0 - t * t));
    float core = exp(-dist * dist / (coreR * coreR));

    float n = fbm(vec2(angle * 2.0 + t * 3.0, dist * 8.0 - t * 10.0));

    float intensity = (arms * ring * (0.6 + n * 0.4)) + core * 1.5;

    float holeR = t * t * 0.12;
    float hole = smoothstep(holeR, holeR * 0.3, dist);
    intensity *= hole;

    float edgeN = noise(vec2(angle * 5.0 + t * 4.0, dist * 20.0));
    float edgeGlow = smoothstep(0.45, 0.38, dist) * smoothstep(0.3, 0.38, dist) * edgeN;
    intensity += edgeGlow * 0.5;

    float mask = smoothstep(0.5, 0.44, dist);

    vec3 coreCol = vec3(1.0);
    vec3 armCol = color.rgb;
    vec3 col = mix(armCol, coreCol, clamp(core * 0.8, 0.0, 1.0));

    float a = clamp(intensity * fade * mask, 0.0, 1.0);
    // color.a — прозрачность из пикера
    fragColor = vec4(col, a * color.a);
}
