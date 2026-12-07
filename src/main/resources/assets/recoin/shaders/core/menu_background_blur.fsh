#version 150

uniform sampler2D Sampler0;
in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec2 texel = 1.0 / vec2(textureSize(Sampler0, 0));
#ifdef HORIZONTAL
    vec2 direction = vec2(texel.x, 0.0);
#else
    vec2 direction = vec2(0.0, texel.y);
#endif
    vec4 color = vec4(0.0);
    float totalWeight = 0.0;
    // Adjacent texels: no sparse grid and no downsampling.
    for (int i = -20; i <= 20; ++i) {
        float weight = exp(-float(i * i) / (2.0 * 6.5 * 6.5));
        vec2 uv = clamp(texCoord + direction * float(i), texel * 0.5, vec2(1.0) - texel * 0.5);
        color += texture(Sampler0, uv) * weight;
        totalWeight += weight;
    }
    fragColor = color / totalWeight;
}
