#version 150

uniform sampler2D SourceSampler;
uniform sampler2D MaskSampler;

in vec2 TexCoord;
out vec4 fragColor;

void main() {
    float visible = 1.0 - texture(MaskSampler, TexCoord).r;
    fragColor = texture(SourceSampler, TexCoord) * visible;
}
