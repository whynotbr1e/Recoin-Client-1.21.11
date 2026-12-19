#version 150

layout(std140) uniform GlowData {
    vec4 data;     // blur dimensions, mode, aura
    vec4 options;  // density, kernel weights, resolution divisor
    vec4 style;    // drift, glitch, lines, seconds
    vec4 tint;
    vec4 pairedTaps[10];
};
uniform sampler2D MaskSampler;
uniform sampler2D GlowSampler;
in vec2 texCoord;
flat in vec4 mistTaps[12];
out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float coverage(vec2 uv) {
    float a = texture(MaskSampler, uv).a;
    return float(a > 0.73 && a < 0.77);
}

float peak(vec3 c) {
    return max(c.r, max(c.g, c.b));
}

// Integrate along the silhouette below this pixel. The animation phase
// depends on distance from the source, so camera motion cannot scroll it.
vec3 risingMist(vec2 uv, vec2 px, vec2 glowScale) {
    vec3 mist = vec3(0.0);
    for (int i = 0; i < 12; ++i) {
        vec4 tap = mistTaps[i];
        float y = uv.y - tap.y * px.y;
        if (y < 0.0) break;
        vec2 source = vec2(uv.x + tap.x * px.x, y);
        if (source.x < 0.0 || source.x > 1.0) continue;
        vec3 sampleGlow = texture(GlowSampler, source * glowScale).rgb;
        mist += sampleGlow * tap.z * tap.w;
    }
    return mist * 0.39;
}

void main() {
    vec2 size = vec2(textureSize(MaskSampler, 0));
    vec2 px = 1.0 / size;
    vec2 glowScale = size / (data.xy * options.w);
    vec2 uv = texCoord;
    vec2 p = gl_FragCoord.xy;
    float time = style.w;
    bool hologram = data.z == 1.0;
    bool ghost = data.z == 2.0;
    if (hologram && style.y > 0.0) {
        float slice = hash(vec2(floor(p.y / 9.0), floor(time * 13.0)));
        uv.x += step(0.925, slice) * (slice - 0.9625) * 500.0 * style.y * px.x;
    }
    vec4 maskSample = texture(MaskSampler, uv);
    float inside = float(maskSample.a > 0.73 && maskSample.a < 0.77);
    // Only the ghost body actually uses bloom inside the silhouette.
    vec3 glow = vec3(0.0);
    if (inside == 0.0 || ghost) glow = texture(GlowSampler, uv * glowScale).rgb;
    float strength = peak(glow);
    if (inside == 0.0 && strength < 0.001 && !ghost) discard;
    vec3 haze = vec3(0.0);
    if (ghost && inside == 0.0) {
        haze = risingMist(uv, px, glowScale);
        if (max(strength, peak(haze)) < 0.001) discard;
    }

    vec3 color = tint.a >= 0.0 ? tint.rgb : maskSample.rgb;
    float reach = ghost ? 2.0 : 1.0;
    vec2 dx = vec2(px.x * reach, 0.0);
    vec2 dy = vec2(0.0, px.y * reach);
    // Binary coverage: one differing neighbour already saturates the rim.
    float rim = 0.0;
    if (inside != 0.0 || any(notEqual(glow, vec3(0.0)))) {
        if (coverage(uv + dx) != inside || coverage(uv - dx) != inside ||
            coverage(uv + dy) != inside || coverage(uv - dy) != inside) rim = 1.0;
    }
    float halo = ghost ? 0.24 : (hologram ? 0.52 : 1.48);
    vec3 emission = (glow * halo + haze) * data.w;
    if (inside == 0.0) {
        emission += glow / max(strength, 0.01) * rim * (ghost ? 0.54 : 0.32);
        float alpha = clamp(peak(emission), 0.0, 1.0);
        fragColor = vec4(emission / max(alpha, 0.001), alpha);
        return;
    }

    vec3 body = color * (ghost ? 0.23 : 0.055);
    float opacity = options.x;
    if (hologram) {
        float scan = style.z * (0.5 + 0.5 * cos(p.y * 2.0944 - time * 3.0));
        float sweep = pow(max(0.0, cos(p.y * 0.027 - time * 2.2)), 12.0);
        body = mix(color, vec3(0.83, 0.41, 0.95), 0.28) * (0.85 + 0.18 * scan + 0.3 * sweep);
        opacity *= 0.89 + 0.11 * scan;
    } else if (ghost) {
        body += glow * 0.16;
    } else {
        opacity = sqrt(opacity);
    }
    vec3 edge = mix(color, vec3(1.0), hologram ? 0.57 : 0.22);
    fragColor = vec4(mix(body, edge, rim), max(opacity, rim));
}
