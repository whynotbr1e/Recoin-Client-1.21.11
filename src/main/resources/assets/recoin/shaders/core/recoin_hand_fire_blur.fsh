#version 150

uniform sampler2D SourceSampler;

#ifndef DOWNSAMPLE_MASK
layout(std140) uniform FireData {
    vec4 Direction;
};
#endif

in vec2 TexCoord;
out vec4 fragColor;

void main() {
#ifdef DOWNSAMPLE_MASK
    vec2 offset = 0.5 / vec2(textureSize(SourceSampler, 0));
    float mask = (texture(SourceSampler, TexCoord - offset).r
                + texture(SourceSampler, TexCoord + offset).r
                + texture(SourceSampler, TexCoord + vec2(offset.x, -offset.y)).r
                + texture(SourceSampler, TexCoord + vec2(-offset.x, offset.y)).r) * 0.25;
#else
    vec2 first = Direction.xy * 1.3616875;
    vec2 second = Direction.xy * 3.2099140;
    vec2 third = Direction.xy * 5.1107759;
    float mask = texture(SourceSampler, TexCoord).r * 0.2455149;
    mask += (texture(SourceSampler, TexCoord + first).r + texture(SourceSampler, TexCoord - first).r) * 0.3182814;
    mask += (texture(SourceSampler, TexCoord + second).r + texture(SourceSampler, TexCoord - second).r) * 0.0565333;
    mask += (texture(SourceSampler, TexCoord + third).r + texture(SourceSampler, TexCoord - third).r) * 0.0024279;
#endif
    fragColor = vec4(mask);
}
