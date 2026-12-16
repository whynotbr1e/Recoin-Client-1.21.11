#version 330

// 1.21.11: проход на весь экран пайплайном с vanilla core/screenquad; юниформы 1.21.4 собраны в блок ShahedUp
// (пишет ShahedStrike), ProjMat/ModelViewMat — ванильные Projection/DynamicTransforms.
// 26.3: глубина reversed-Z, NDC z — по устройству (recoin:depth.glsl, RENDERPEARL_DEPTH_IS_ZERO_TO_ONE); InvViewProj — обратная
// reversed-Z матрица, которой нарисован кадр.

#moj_import <recoin:depth.glsl>

layout(std140) uniform ShahedUp {
    mat4 InvViewProj;
    float scale;       // во сколько раз объём меньше экрана
};

// «Шахед»: объём взрыва из половинного разрешения — на экран, premultiplied. Из четырёх ближних
// текселей берутся те, у которых глубина мира та же, что у пикселя: дым не расплывается за край
// тела и земли. Не совпал ни один (тонкий край) — берётся самый близкий по глубине.

// проход на весь экран: vanilla core/screenquad отдаёт texCoord 0..1, NDC — из него
in vec2 texCoord;
#define ndc (texCoord * 2.0 - 1.0)

uniform sampler2D Volume;
uniform sampler2D SceneDepth;

out vec4 fragColor;

/** Расстояние вдоль взгляда по глубине: w после обратной проекции — 1 / глубина. */
float linear(float depth) {
    return 1.0 / (InvViewProj[2][3] * recoin_depth_to_ndc(depth) + InvViewProj[3][3]);
}

void main() {
    ivec2 full = textureSize(SceneDepth, 0);
    ivec2 low = textureSize(Volume, 0);
    float center = linear(texelFetch(SceneDepth, ivec2(gl_FragCoord.xy), 0).r);
    vec2 pos = gl_FragCoord.xy / scale - 0.5;
    ivec2 base = ivec2(floor(pos));
    vec2 f = pos - vec2(base);

    vec4 sum = vec4(0.0);
    float weights = 0.0;
    vec4 nearest = vec4(0.0);
    float nearestDiff = 1.0e9;
    for (int i = 0; i < 4; i++) {
        ivec2 o = ivec2(i & 1, i >> 1);
        ivec2 tap = clamp(base + o, ivec2(0), low - 1);
        vec4 v = texelFetch(Volume, tap, 0);
        // та же точка экрана, по которой объём резал луч
        float d = linear(texelFetch(SceneDepth, min(ivec2((vec2(tap) + 0.5) * scale), full - 1), 0).r);
        float diff = abs(d - center) / max(center, 1.0e-3);
        float w = (o.x == 1 ? f.x : 1.0 - f.x) * (o.y == 1 ? f.y : 1.0 - f.y) * (1.0 - smoothstep(0.02, 0.08, diff));
        sum += v * w;
        weights += w;
        if (diff < nearestDiff) {
            nearestDiff = diff;
            nearest = v;
        }
    }
    vec4 color = weights > 1.0e-3 ? sum / weights : nearest;
    if (color.a < 0.002 && max(color.r, max(color.g, color.b)) < 0.002) discard;
    fragColor = color;
}
