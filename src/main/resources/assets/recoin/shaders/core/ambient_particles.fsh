#version 330
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
in vec2 texCoord0;
in vec4 vertexColor;
out vec4 fragColor;

void main() {
    vec4 base = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    // Vertex RGB carries tint * brightness / 3, keeping the full slider range in UNORM.
    fragColor = vec4(base.rgb * 3.0 * base.a, base.a);
}
