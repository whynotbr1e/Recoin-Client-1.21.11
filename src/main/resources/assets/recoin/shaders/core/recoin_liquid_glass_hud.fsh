#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(std140) uniform GlassData {
    vec4 Rect;
    vec4 Screen;
    vec4 Frame;
    vec4 Radii;
    vec4 Tint;
    vec4 Params;
    vec4 Params2;
};

in vec2 guiPos;
out vec4 fragColor;

const vec2 LIGHT_DIR = vec2(-0.5547, -0.8321);

float roundedBoxSDF(vec2 p, vec2 b, vec4 r) {
    r.xy = (p.x > 0.0) ? r.yz : r.xw;
    r.x = (p.y > 0.0) ? r.y : r.x;
    vec2 q = abs(p) - b + r.x;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;
}

float glassField(vec2 p) {
    vec2 halfSize = Rect.zw * 0.5;
    vec4 radii = min(Radii, vec4(min(halfSize.x, halfSize.y)));
    return roundedBoxSDF(p - (Rect.xy + halfSize), halfSize, radii);
}

vec2 toUv(vec2 gui) {
    vec2 fb = gui * Screen.z;
    vec2 uv = vec2(fb.x / Frame.x, 1.0 - fb.y / Frame.y);
    return clamp(uv, vec2(0.001), vec2(0.999));
}

vec3 sampleGlass(vec2 gui, float frost) {
    vec2 uv = toUv(gui);
    if (frost >= 0.999) return texture(Sampler0, uv).rgb;
    if (frost <= 0.001) return texture(Sampler1, uv).rgb;
    return mix(texture(Sampler1, uv).rgb, texture(Sampler0, uv).rgb, frost);
}

void main() {
    vec2 p = guiPos;
    float d = glassField(p);
    float opacity = clamp(Params2.y, 0.0, 1.0);
    float aa = max(0.6 / Screen.z, 0.35);

    if (d > aa) {
        float shadow = (1.0 - smoothstep(0.0, 7.5, glassField(p - vec2(0.0, 1.6)))) * 0.17 * opacity;
        if (shadow < 0.004) discard;
        fragColor = vec4(0.0, 0.0, 0.0, shadow);
        return;
    }

    float bezel = max(1.0, min(Params2.z, min(Rect.z, Rect.w) * 0.45));
    float depth = clamp(-d / bezel, 0.0, 1.0);
    float edge = 1.0 - depth;

    vec2 center = Rect.xy + Rect.zw * 0.5;
    vec2 offset = (center - p) * 0.035 * Params.x * depth;
    float frost = clamp(Params2.x, 0.0, 1.0) * (0.75 + 0.25 * depth);

    vec3 color;
    vec2 normal = vec2(0.0);
    if (edge <= 0.001) {
        color = sampleGlass(p + offset, frost);
    } else {
        vec2 e = vec2(0.6, 0.0);
        vec2 grad = vec2(glassField(p + e.xy) - glassField(p - e.xy),
                         glassField(p + e.yx) - glassField(p - e.yx));
        normal = dot(grad, grad) > 1.0e-8 ? normalize(grad) : vec2(0.0);

        float lens = pow(edge, 2.4);
        offset += normal * Params.x * bezel * 1.15 * lens;

        if (Params.y > 0.001) {
            float dispersion = Params.y * 2.2 * lens;
            color.r = sampleGlass(p + offset * (1.0 + 0.10 * Params.y) + normal * dispersion, frost).r;
            color.g = sampleGlass(p + offset, frost).g;
            color.b = sampleGlass(p + offset * (1.0 - 0.10 * Params.y) - normal * dispersion, frost).b;
        } else {
            color = sampleGlass(p + offset, frost);
        }
    }

    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(vec3(luma), color, 1.18);
    color = color * 1.03 + 0.012;

    color = mix(color, Tint.rgb, clamp(Tint.a, 0.0, 1.0));

    if (Params.z > 0.001) {
        float rim = pow(edge, 7.0);
        float facing = dot(normal, LIGHT_DIR);
        float specular = rim * (max(facing, 0.0) * 0.95 + max(-facing, 0.0) * 0.38) * Params.z;
        float hairline = (1.0 - smoothstep(0.0, 1.1, abs(d))) * 0.22 * Params.z;
        float sheen = (0.5 + 0.5 * sin((p.x + p.y) * 0.018 - Screen.w * 0.55)) * 0.025 * Params.z * depth;
        color += vec3(specular * 0.6 + hairline + sheen);
        color *= 1.0 - rim * 0.05 * (1.0 - max(facing, 0.0));
    }

    float coverage = 1.0 - smoothstep(-aa, aa, d);
    fragColor = vec4(clamp(color, 0.0, 1.0), coverage * opacity);
}
