#version 150

out vec2 texCoord;

#ifdef ITEM_COMPOSITE
layout(std140) uniform GlowData {
    vec4 data;
    vec4 options;
    vec4 style;
    vec4 tint;
    vec4 pairedTaps[10];
};
uniform sampler2D MaskSampler;
flat out vec4 mistTaps[12];

// These factors are identical for the entire screen. Keep the two weights
// separate so the fragment stage still multiplies the sampled color in order.
void prepareMist() {
    float time = style.w * style.x;
    float py = 1.0 / float(textureSize(MaskSampler, 0).y);
    float height = clamp(80.0 / py / 1080.0, 48.0, 144.0);
    for (int i = 1; i <= 12; ++i) {
        float h = float(i) / 13.0;
        float phase = h * 7.0 - time * 2.6;
        float bend = h * height * (0.045 * sin(phase) + 0.022 * sin(phase * 1.7));
        float fade = (1.0 - h) * (1.0 - h);
        float pulse = 0.85 + 0.15 * sin(phase * 1.4);
        mistTaps[i - 1] = vec4(bend, h * height, fade, pulse);
    }
}
#endif

void main() {
    vec2 positions[6] = vec2[](
        vec2(-1.0,-1.0), vec2(1.0,-1.0), vec2(1.0,1.0),
        vec2(-1.0,-1.0), vec2(1.0,1.0), vec2(-1.0,1.0));
    vec2 uvs[6] = vec2[](
        vec2(0.0,0.0), vec2(1.0,0.0), vec2(1.0,1.0),
        vec2(0.0,0.0), vec2(1.0,1.0), vec2(0.0,1.0));
    gl_Position = vec4(positions[gl_VertexID], 0.0, 1.0);
    texCoord = uvs[gl_VertexID];
#ifdef ITEM_COMPOSITE
    if (data.z == 2.0) prepareMist();
#endif
}
