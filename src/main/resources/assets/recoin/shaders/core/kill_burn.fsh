#version 330

// 1.21.11: рисуется пайплайном через VertexBatch; юниформы 1.21.4 собраны в блок KillFormParams
// (пишет KillFormRenderer), ProjMat/ModelViewMat — ванильные Projection/DynamicTransforms.

layout(std140) uniform KillFormParams {
    mat4 WorldMat;
    float progress;
    float duration;    // секунды на весь эффект
    float seed;
    float height;
    vec3 wind;         // куда сносит пепел, горизонтально, единичный
    vec3 sweep;        // куда идёт фронт распада, единичный
    vec2 keyRange;     // проекция модели на sweep: от и до
    float voxelSize;
    vec3 cameraLocal;  // камера в координатах от ног цели
    vec4 color;        // rgb — цвет огня, a — прозрачность из пикера
};

// Kill Effect «Сгорание»: огонь ползёт от ног, за ним тело чернеет углём с тлеющими
// прожилками; фронт распада светится раскалённой кромкой и срывает кубики — те горят,
// остывают углём и сереют пеплом. Языки пламени рисуются отдельным проходом (сложение).

uniform sampler2D Sampler0;

in vec2 texCoord;
in vec3 localPos;
in vec3 viewPos;
in vec3 tint;
in float kind;
in float age01;
in float flameLife;
in float rnd;
out vec4 fragColor;

// те же функции, что в kill_burn.vsh
float sweepKey(vec3 p) {
    float k = clamp((dot(p, sweep) - keyRange.x) / max(keyRange.y - keyRange.x, 0.001), 0.0, 1.0);
    float n = 0.5 + 0.25 * sin(p.x * 23.1 + p.y * 17.3 + seed * 6.2832)
                  + 0.25 * sin(p.z * 19.7 - p.y * 13.9 + seed * 12.1);
    return k * 0.82 + n * 0.18;
}

float front(float p) {
    return clamp((p - 0.3) / 0.52, 0.0, 1.0) * 1.15 - 0.05;
}

float igniteAt(vec3 p) {
    return 0.02 + 0.22 * clamp(p.y / height, 0.0, 1.0);
}

float hash3(vec3 p) {
    return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453);
}

float p_noise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = mix(mix(hash3(i), hash3(i + vec3(1, 0, 0)), f.x), mix(hash3(i + vec3(0, 1, 0)), hash3(i + vec3(1, 1, 0)), f.x), f.y);
    float b = mix(mix(hash3(i + vec3(0, 0, 1)), hash3(i + vec3(1, 0, 1)), f.x), mix(hash3(i + vec3(0, 1, 1)), hash3(i + vec3(1, 1, 1)), f.x), f.y);
    return mix(a, b, f.z);
}

float hash2(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float p_noise2(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash2(i), hash2(i + vec2(1.0, 0.0)), f.x), mix(hash2(i + vec2(0.0, 1.0)), hash2(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm2(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * p_noise2(p);
        p = p * 2.07 + vec2(13.3, 7.9);
        a *= 0.5;
    }
    return v;
}

// прожилки: гребни шума — сеть тонких извилистых линий, как трещины в угле
float veins(vec3 p) {
    float n1 = 1.0 - abs(p_noise3(p * 9.0 + seed * 11.0) * 2.0 - 1.0);
    float n2 = 1.0 - abs(p_noise3(p * 19.0 - seed * 7.0) * 2.0 - 1.0);
    return max(smoothstep(0.86, 0.98, n1), smoothstep(0.9, 0.99, n2) * 0.6);
}

vec4 flame() {
    vec2 uv = texCoord;   // x от -1 до 1, y от 0 (основание) до 1
    float time = progress * duration;
    float n = fbm2(vec2(uv.x * 2.2 + rnd * 17.0, uv.y * 3.0 - time * (4.0 + 1.5 * rnd)));
    // язык колышется сильнее к верху, кончик рвётся шумом
    float x = uv.x + (n - 0.5) * 0.8 * uv.y;
    float width = 0.62 * pow(clamp(1.0 - uv.y, 0.0, 1.0), 0.55) + 0.03;
    float shape = 1.0 - smoothstep(0.35, 1.0, abs(x) / width);
    shape *= smoothstep(0.0, 0.1, uv.y);
    shape *= 1.0 - smoothstep(0.35, 0.9, uv.y + (n - 0.45) * 0.6);
    // жар: у основания и по оси язык горячее
    float heat = shape * (1.15 - uv.y * 0.8) * (0.75 + 0.5 * n);
    vec3 deep = color.rgb * vec3(0.85, 0.35, 0.2);
    vec3 hot = mix(color.rgb, vec3(1.0, 0.93, 0.7), 0.65);
    vec3 col = mix(deep, color.rgb * 1.2, smoothstep(0.1, 0.5, heat));
    col = mix(col, hot, smoothstep(0.55, 0.95, heat));
    // premultiplied: края языка закрывают фон (на светлом небе огонь не белеет),
    // горячая середина больше светит, чем закрывает
    float cover = smoothstep(0.03, 0.35, heat) * flameLife;
    return vec4(col * cover, cover * mix(0.85, 0.4, smoothstep(0.5, 1.0, heat)));
}

void main() {
    if (kind > 2.5) {
        // проход языков смешивается как (ONE, ONE_MINUS_SRC_ALPHA)
        fragColor = flame() * color.a;
        if (fragColor.a < 0.003) discard;
        return;
    }
    vec4 skin = texture(Sampler0, texCoord);
    if (skin.a < 0.1) discard;
    vec3 ember = color.rgb * 1.6 + 0.12;
    vec3 coal = mix(vec3(0.05, 0.045, 0.04), skin.rgb * tint * 0.2, 0.3);
    float time = progress * duration;

    // грань к камере светлее боковых — кубики и тело читаются объёмом
    vec3 n = cross(dFdx(viewPos), dFdy(viewPos));
    float nl = length(n);
    float facing = nl > 1e-8 ? abs(n.z) / nl : 1.0;
    float shade = 0.62 + 0.38 * facing;

    if (kind < 0.5) {
        float k = sweepKey(localPos);
        float f = front(progress);
        if (k < f) discard;
        float ign = igniteAt(localPos) + (p_noise3(localPos * 6.0 + seed * 5.0) - 0.5) * 0.06;
        float charred = smoothstep(ign, ign + 0.14, progress);
        // кромка огня, ползущая снизу вверх
        float igniting = smoothstep(ign - 0.015, ign + 0.02, progress) * (1.0 - smoothstep(ign + 0.02, ign + 0.11, progress));
        float v = veins(localPos);
        float pulse = 0.6 + 0.4 * sin(time * 6.0 + dot(localPos, vec3(13.0, 7.0, 11.0)));
        // перед фронтом распада уголь раскаляется
        float heat = 1.0 - smoothstep(0.0, 0.18, k - f);
        float edge = 1.0 - smoothstep(0.0, 0.045, k - f);

        vec3 col = mix(skin.rgb * tint, coal, charred * 0.94) * shade;
        col += ember * (v * charred * pulse * (0.7 + 0.8 * heat) + igniting * 0.5 + heat * heat * 0.35 * charred);
        col = mix(col, ember * 1.25 + 0.15, edge);
        // короткая вспышка цветом огня в момент убийства
        col = mix(col, ember, (1.0 - smoothstep(0.0, 0.08, progress)) * 0.3);
        fragColor = vec4(col, color.a);
    } else {
        // кубик: раскалён, остывает углём, сереет пеплом; часть кубиков тлеет дольше — искры
        float hotFor = 0.22 + 0.35 * step(0.7, rnd);
        float hot = 1.0 - smoothstep(0.0, hotFor, age01);
        vec3 ash = mix(vec3(0.42, 0.4, 0.38), vec3(0.6, 0.58, 0.55), rnd);
        vec3 col = mix(coal * 1.6, ash, smoothstep(0.3, 0.85, age01)) * shade;
        col = mix(col, ember * (1.1 + 0.3 * rnd), hot);
        fragColor = vec4(col, (1.0 - smoothstep(0.75, 1.0, age01)) * color.a);
    }
}
