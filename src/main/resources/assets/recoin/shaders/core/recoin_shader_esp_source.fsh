#version 150

uniform sampler2D MaskSampler;
in vec2 texCoord;
out vec4 fragColor;

#ifndef STRIP_GLOW_MODELS
layout(std140) uniform GlowSourceData {
    vec4 glowColor;
    vec4 sourceData;
};
#endif

bool isFriend(vec4 model) {
    return model.a > 0.45 && model.a < 0.55;
}

bool isSelected(vec4 model) {
    return isFriend(model) || (model.a > 0.2 && model.a < 0.3);
}

bool isItem(vec4 model) {
    return model.a > 0.73 && model.a < 0.77;
}

#ifndef STRIP_GLOW_MODELS
vec3 emissionAt(ivec2 position) {
    vec4 model = texelFetch(MaskSampler, position, 0);
    if (sourceData.z > 0.5) {
        if (!isItem(model)) return vec3(0.0);
        return sourceData.x > 0.5 ? glowColor.rgb : model.rgb;
    }
    if (!isSelected(model)) return vec3(0.0);
    return sourceData.x > 0.5 && !isFriend(model) ? glowColor.rgb * glowColor.a : model.rgb;
}
#endif

void main() {
    ivec2 position = ivec2(gl_FragCoord.xy);
#ifdef STRIP_GLOW_MODELS
    vec4 model = texelFetch(MaskSampler, position, 0);
    if (!isSelected(model) && !isItem(model)) discard;
    fragColor = vec4(0.0);
#elif defined(DOWNSAMPLED_SOURCE)
    int divisor = int(sourceData.y);
    ivec2 origin = position * divisor;
    ivec2 extent = min(ivec2(divisor), textureSize(MaskSampler, 0) - origin);
    vec3 sum = vec3(0.0);
    for (int y = 0; y < extent.y; y++) {
        for (int x = 0; x < extent.x; x++) {
            sum += emissionAt(origin + ivec2(x, y));
        }
    }
    fragColor = vec4(sum / float(extent.x * extent.y), 1.0);
#else
    fragColor = vec4(emissionAt(position), 1.0);
#endif
}
