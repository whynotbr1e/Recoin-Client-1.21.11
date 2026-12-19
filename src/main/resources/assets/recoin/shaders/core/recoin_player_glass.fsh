#version 150

layout(std140) uniform GlassData {
    vec4 screen;
    vec4 tint;
    vec4 params;
    vec4 extra;
};
uniform sampler2D MaskSampler;
uniform sampler2D SceneSampler;
uniform sampler2D SceneDepthSampler;
uniform sampler2D MainDepthSampler;
in vec2 texCoord;
out vec4 fragColor;

const vec3 MARKER = vec3(3.0, 251.0, 7.0) / 255.0;

const vec2 DIRS[8] = vec2[8](
    vec2(1.0, 0.0), vec2(0.7071, 0.7071), vec2(0.0, 1.0), vec2(-0.7071, 0.7071),
    vec2(-1.0, 0.0), vec2(-0.7071, -0.7071), vec2(0.0, -1.0), vec2(0.7071, -0.7071)
);

float glass(vec2 uv) {
    vec4 c = texture(MaskSampler, uv);
    return (c.a > 0.5 && all(lessThan(abs(c.rgb - MARKER), vec3(2.5 / 255.0)))) ? 1.0 : 0.0;
}

vec3 scene(vec2 uv, float blur, vec2 texel) {
    uv = clamp(uv, texel, 1.0 - texel);
    if (blur < 0.05) return texture(SceneSampler, uv).rgb;
    vec3 sum = texture(SceneSampler, uv).rgb * 2.0;
    float weight = 2.0;
    for (int i = 0; i < 8; i++) {
        vec2 o = DIRS[i] * texel * blur;
        sum += texture(SceneSampler, clamp(uv + o, texel, 1.0 - texel)).rgb;
        sum += texture(SceneSampler, clamp(uv + o * 2.2, texel, 1.0 - texel)).rgb * 0.6;
        weight += 1.6;
    }
    return sum / weight;
}

void main() {
    if (glass(texCoord) < 0.5) discard;
    float sceneDepth = texture(SceneDepthSampler, texCoord).r;
    float mainDepth = texture(MainDepthSampler, texCoord).r;
    if (mainDepth >= sceneDepth - 0.0000005) discard;

    vec2 texel = 1.0 / screen.xy;
    float scale = screen.y / 1080.0;
    float time = screen.w;

    vec2 gradient = vec2(0.0);
    float fill = 0.0;
    float total = 0.0;
    // Without refraction, rim light or waves, the 32 mask taps cannot affect color.
    bool needShape = screen.z != 0.0 || params.y != 0.0 || extra.x != 0.0;
    if (needShape) for (int ring = 1; ring <= 4; ring++) {
        float radius = float(ring * ring) * 1.6 * max(scale, 0.5);
        float w = 1.0 / float(ring);
        for (int i = 0; i < 8; i++) {
            float m = glass(texCoord + DIRS[i] * texel * radius);
            gradient += DIRS[i] * m * w;
            fill += m * w;
            total += w;
        }
    }
    float depthIn = needShape ? fill / total : 1.0;
    float edge = clamp(1.0 - depthIn, 0.0, 1.0);
    vec2 normal = length(gradient) > 0.0001 ? -normalize(gradient) : vec2(0.0);
    float bulge = pow(edge, 1.4);

    vec2 wave = vec2(0.0);
    if (extra.x != 0.0) wave = vec2(sin(texCoord.y * 46.0 + time * 2.1) + sin(texCoord.x * 31.0 - time * 1.3),
                     cos(texCoord.x * 41.0 + time * 1.7) + cos(texCoord.y * 27.0 + time * 1.1));
    vec2 offset = -normal * bulge * 0.022 * screen.z
            + wave * 0.0016 * extra.x * (0.35 + depthIn);

    float chroma = params.z * 0.006 * (0.4 + bulge);
    float blur = params.x * 3.0 * max(scale, 0.6);
    vec2 centerUv = texCoord + offset;
    vec3 col = scene(centerUv, blur, texel);
    if (chroma != 0.0 && any(notEqual(offset, vec2(0.0)))) {
        vec2 redUv = texCoord + offset * (1.0 + chroma * 40.0);
        vec2 blueUv = texCoord + offset * (1.0 - chroma * 40.0);
        if (any(notEqual(redUv, centerUv))) col.r = scene(redUv, blur, texel).r;
        if (any(notEqual(blueUv, centerUv))) col.b = scene(blueUv, blur, texel).b;
    }

    col = mix(col, col * tint.rgb * 1.25 + tint.rgb * 0.12, tint.a);
    col = mix(col, col * 1.08 + 0.03, 0.5);

    if (params.y != 0.0 && edge != 0.0) {
        vec2 lightDir = normalize(vec2(-0.55, 0.83));
        float spec = pow(max(dot(normal, lightDir), 0.0), 5.0) * bulge;
        float rim = smoothstep(0.25, 0.9, edge);
        col += rim * params.y * mix(vec3(1.0), tint.rgb, 0.35) * 0.45;
        col += spec * params.y * 0.9;
    }
    if (extra.x != 0.0) {
        float caustic = 0.5 + 0.5 * sin((texCoord.x + texCoord.y) * 60.0 + time * 2.4 + depthIn * 8.0);
        col += caustic * depthIn * 0.035 * extra.x * tint.rgb;
    }

    float alpha = clamp(params.w, 0.0, 1.0);
    fragColor = vec4(clamp(col, 0.0, 1.0), alpha);
}
