#version 330

// 1.21.11: рисуется пайплайном через VertexBatch; юниформы 1.21.4 собраны в блок KillFormParams
// (пишет KillFormRenderer), ProjMat/ModelViewMat — ванильные Projection/DynamicTransforms.

layout(std140) uniform KillFormParams {
    mat4 WorldMat;
    int part;
    float progress;
    float height;
    vec3 holeCenter;
    vec3 diskNormal;
    float time;
    float seed;
    vec4 color;        // rgb — цвет диска, a — прозрачность из пикера
    float holeRadius;
    vec3 cameraLocal;  // камера в координатах от ног цели
    vec2 diskAxis;     // нормаль диска в осях квадрата горизонта
    float flash;
};

// Kill Effect «Сингулярность»: чёрная дыра с аккреционным диском затягивает тело цели,
// схлопывается вспышкой и отпускает ударное кольцо.
// part: 0 — тело, 1 — дальняя половина диска, 2 — горизонт, 3 — ближняя половина диска,
// 4 — ударное кольцо, 5 — вспышка. У частей 1–5 texCoord — от -1 до 1 по квадрату.

uniform sampler2D Sampler0;

in vec2 texCoord;
in vec3 localPos;
in vec3 viewPos;
in float pull;
in vec3 tint;
out vec4 fragColor;

const float DISK_OUTER = 3.4;   // то же число в KillForms.DISK_OUTER

float sq(float x) {
    return x * x;
}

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
        p = p * 2.03 + vec2(17.1, 9.3);
        a *= 0.5;
    }
    return v;
}

// тело: раскаляется по мере затягивания, внутри горизонта не видно
vec4 body() {
    vec4 skin = texture(Sampler0, texCoord);
    if (skin.a < 0.1) discard;
    if (length(localPos - holeCenter) < holeRadius * 1.02) discard;
    vec3 hot = mix(color.rgb, vec3(1.0), 0.3) * 1.5;
    vec3 col = mix(skin.rgb * tint, hot, smoothstep(0.2, 0.9, pull));
    return vec4(col, 1.0 - smoothstep(0.8, 1.0, pull));
}

// диск: внутренние кольца крутятся быстрее внешних, сторона, летящая на камеру, ярче
vec4 disk(bool nearHalf) {
    vec3 rel = localPos - holeCenter;
    if ((dot(rel, cameraLocal - holeCenter) > 0.0) != nearHalf) discard;
    float rr = max(length(texCoord) * DISK_OUTER * 1.05, 0.3);
    float spin = -time * 3.8 / (rr * sqrt(rr));
    vec2 q = mat2(cos(spin), sin(spin), -sin(spin), cos(spin)) * texCoord;
    // пятна шума размазываются разной скоростью вращения в дуги-струи
    float n = smoothstep(0.25, 0.85, fbm(q * 7.0 + seed * 17.0));
    float band = smoothstep(1.35, 1.8, rr) * (1.0 - smoothstep(2.4, DISK_OUTER, rr));
    float heat = 1.0 - smoothstep(1.4, DISK_OUTER, rr);
    vec3 tangent = cross(diskNormal, rel);
    float tl = length(tangent);
    float doppler = tl > 1e-5 ? dot(tangent / tl, normalize(cameraLocal - localPos)) : 0.0;
    vec3 col = mix(color.rgb, vec3(1.0, 0.97, 0.9), heat * 0.75) * (0.85 + 0.45 * doppler);
    float bright = (0.4 + 0.9 * n) * band * (1.0 + 0.6 * doppler);
    return vec4(col, clamp(bright, 0.0, 1.0));
}

// горизонт: чёрный диск, тонкое фотонное кольцо и дуги дальней стороны диска над и под ним
vec4 horizon() {
    float d = length(texCoord) * 3.0;
    float aa = fwidth(d);
    float core = 1.0 - smoothstep(1.0 - aa, 1.0 + aa, d);
    float ring = exp(-sq((d - 1.07) / 0.04));
    float across = abs(dot(texCoord / max(length(texCoord), 0.0001), diskAxis));
    float arc = exp(-sq((d - 1.35) / 0.13)) * smoothstep(0.3, 0.9, across);
    float halo = exp(-(d - 1.0) * 1.6) * 0.25 * step(1.0, d);
    vec3 glow = mix(color.rgb, vec3(1.0), 0.6) * (ring * 1.4 + arc * 1.3) + color.rgb * halo;
    float alpha = max(core, clamp(ring * 1.2 + arc * 1.1 + halo, 0.0, 1.0));
    return vec4(mix(glow, vec3(0.0), core), alpha);
}

vec4 shock() {
    float d = length(texCoord) * 1.15;
    float k = clamp((progress - 0.83) / 0.17, 0.0, 1.0);
    float ring = exp(-sq((d - 1.0) / (0.04 + 0.05 * k)));
    float fill = (1.0 - smoothstep(0.0, 1.0, d)) * 0.15;
    vec3 col = mix(color.rgb, vec3(1.0), ring * 0.5);
    return vec4(col, clamp(ring + fill, 0.0, 1.0) * (1.0 - k));
}

vec4 burst() {
    vec2 uv = texCoord;
    float r2 = dot(uv, uv);
    float core = exp(-r2 * 30.0);
    float glow = exp(-r2 * 5.0) * 0.5;
    float rays = exp(-abs(uv.x) * 40.0) * exp(-abs(uv.y) * 3.0) + exp(-abs(uv.y) * 40.0) * exp(-abs(uv.x) * 3.0);
    vec3 col = mix(color.rgb, vec3(1.0), clamp(core + 0.5 * rays, 0.0, 1.0));
    return vec4(col, clamp(core + glow + rays * 0.8, 0.0, 1.0) * flash);
}

void main() {
    if (part == 0) fragColor = body();
    else if (part == 1) fragColor = disk(false);
    else if (part == 2) fragColor = horizon();
    else if (part == 3) fragColor = disk(true);
    else if (part == 4) fragColor = shock();
    else fragColor = burst();
    fragColor.a *= color.a;
    if (fragColor.a < 0.003) discard;
}
