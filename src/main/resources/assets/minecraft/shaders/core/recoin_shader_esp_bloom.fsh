#version 150

layout(std140) uniform GlowData {
    vec4 data;
    vec4 options;
    vec4 pairedTaps[3];
};
#if !defined(HORIZONTAL) && !defined(VERTICAL)
uniform sampler2D MaskSampler;
#endif
uniform sampler2D GlowSampler;
in vec2 texCoord;
out vec4 fragColor;

vec3 gaussianGlow(vec2 stepSize) {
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

void main() {
#ifdef HORIZONTAL
    fragColor = vec4(gaussianGlow(vec2(1.0 / data.x, 0.0)), 1.0);
#elif defined(VERTICAL)
    fragColor = vec4(gaussianGlow(vec2(0.0, 1.0 / data.y)), 1.0);
#else
    vec4 model = texture(MaskSampler, texCoord);
    float inside = smoothstep(0.01, 0.2, model.a) * (1.0 - smoothstep(0.6, 0.85, model.a));
#ifdef RESOLVED
    vec2 glowUv = texCoord * vec2(textureSize(MaskSampler, 0)) / (data.xy * options.w);
    vec3 bloom = texture(GlowSampler, glowUv).rgb;
#else
    vec3 bloom = gaussianGlow(vec2(0.0, 1.0 / data.y));
#endif
    float fill = options.x > 0.5 ? 0.35 : 0.0;
    vec3 emission = bloom * data.w * 3.4 * mix(1.0, fill, inside);
    fragColor = vec4(emission, 1.0);
#endif
}
