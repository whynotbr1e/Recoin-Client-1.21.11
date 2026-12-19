#version 150

layout(std140) uniform GlowData {
    vec4 data;
    vec4 options;
    vec4 style;
    vec4 tint;
    vec4 pairedTaps[10];
};
#if !defined(HORIZONTAL) && !defined(VERTICAL)
uniform sampler2D MaskSampler;
#endif
uniform sampler2D GlowSampler;
in vec2 texCoord;
out vec4 fragColor;

#ifdef SPARSE
uniform sampler2D CoverageSampler;
// Each paired tap spans at most two source texels. Pad for linear filtering
// and use the original path along texture edges regardless of addressing mode.
bool hasEmission() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    int radius = 2 * int(options.z);
#ifdef HORIZONTAL
    ivec2 extent = ivec2(radius + 2, 2);
#else
    ivec2 extent = ivec2(2, radius + 2);
#endif
    ivec2 lo = pixel - extent, hi = pixel + extent;
    if (any(lessThan(lo, ivec2(0))) || any(greaterThanEqual(hi, textureSize(GlowSampler, 0)))) return true;
    lo /= 16;
    hi /= 16;
    for (int y = lo.y; y <= hi.y; ++y)
        for (int x = lo.x; x <= hi.x; ++x)
            if (texelFetch(CoverageSampler, ivec2(x, y), 0).r > 0.0) return true;
    return false;
}
#endif

vec3 gaussianGlow(vec2 stepSize) {
#ifdef SPARSE
    if (!hasEmission()) return vec3(0.0);
#endif
    vec3 result = texture(GlowSampler, texCoord).rgb * options.y;
    for (int pair = 0; pair < int(options.z); pair++) {
        vec4 packedPair = pairedTaps[pair / 2];
        vec2 tap = (pair % 2 == 0) ? packedPair.xy : packedPair.zw;
        vec2 offset = stepSize * tap.x;
        result += (texture(GlowSampler, texCoord - offset).rgb
                + texture(GlowSampler, texCoord + offset).rgb) * tap.y;
    }
    return result;
}

#if !defined(HORIZONTAL) && !defined(VERTICAL)
bool selected(vec4 sampleColor) {
    return (sampleColor.a > 0.20 && sampleColor.a < 0.30)
            || (sampleColor.a > 0.45 && sampleColor.a < 0.55);
}

vec3 modelColor(vec4 sampleColor) {
    bool friend = sampleColor.a > 0.45 && sampleColor.a < 0.55;
    vec3 color = tint.a >= 0.0 && !friend ? tint.rgb * tint.a : sampleColor.rgb;
    return color + 0.17 * sqrt(color);
}

void edgeSample(ivec2 pixel, float weight, inout vec3 color, inout float coverage) {
    vec4 nearby = texelFetch(MaskSampler, pixel, 0);
    if (selected(nearby)) {
        color = max(color, modelColor(nearby) * weight);
        coverage += weight;
    }
}

vec3 silhouetteEdge(ivec2 pixel, ivec2 limit) {
    vec3 color = vec3(0.0);
    float coverage = 0.0;
    // The center was rejected by selected() in main. Clamp only once per axis.
    ivec2 lo = max(pixel - 1, ivec2(0));
    ivec2 hi = min(pixel + 1, limit);
    edgeSample(lo, 0.45, color, coverage);
    edgeSample(ivec2(pixel.x, lo.y), 0.85, color, coverage);
    edgeSample(ivec2(hi.x, lo.y), 0.45, color, coverage);
    edgeSample(ivec2(lo.x, pixel.y), 0.85, color, coverage);
    edgeSample(ivec2(hi.x, pixel.y), 0.85, color, coverage);
    edgeSample(ivec2(lo.x, hi.y), 0.45, color, coverage);
    edgeSample(ivec2(pixel.x, hi.y), 0.85, color, coverage);
    edgeSample(hi, 0.45, color, coverage);
    return color * smoothstep(0.0, 1.35, coverage);
}
#endif

void main() {
#ifdef HORIZONTAL
    fragColor = vec4(gaussianGlow(vec2(1.0 / data.x, 0.0)), 1.0);
#elif defined(VERTICAL)
    fragColor = vec4(gaussianGlow(vec2(0.0, 1.0 / data.y)), 1.0);
#else
    ivec2 maskSize = textureSize(MaskSampler, 0);
    ivec2 pixel = clamp(ivec2(texCoord * vec2(maskSize)), ivec2(0), maskSize - 1);
    vec4 model = texelFetch(MaskSampler, pixel, 0);
    bool inside = selected(model);
    vec3 emission = inside ? modelColor(model) * options.x * 0.65 : vec3(0.0);
    if (!inside && data.w > 0.0) {
#ifdef RESOLVED
        vec2 glowUv = texCoord * vec2(maskSize) / (data.xy * options.w);
        vec3 bloom = texture(GlowSampler, glowUv).rgb;
#else
        vec3 bloom = gaussianGlow(vec2(0.0, 1.0 / data.y));
#endif
        emission += bloom * data.w * 1.85;
    }
    if (!inside && style.x > 0.5) emission += silhouetteEdge(pixel, maskSize - 1) * 0.72;
    if (style.z > 0.5 && any(notEqual(emission, vec3(0.0)))) {
        float band = 0.5 + 0.5 * cos(6.2831853 * (texCoord.y * 2.2 - texCoord.x * 1.4 - style.w));
        emission *= 0.83 + 0.42 * pow(band, 4.0);
    }
    fragColor = vec4(emission * style.y, 1.0);
#endif
}
