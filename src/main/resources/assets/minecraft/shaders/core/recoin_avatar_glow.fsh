#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec4 vertexColor;
out vec4 fragColor;

#ifdef TEXTURED
uniform sampler2D Sampler0;
in vec2 texCoord0;
#endif

void main() {
    vec4 color = vertexColor * ColorModulator;
#ifdef TEXTURED
    color *= texture(Sampler0, texCoord0);
#endif

    vec3 glow = color.rgb * color.a;
    float alpha = max(max(glow.r, glow.g), glow.b);
    if (alpha < 0.002) discard;
    fragColor = vec4(glow, alpha);
}
