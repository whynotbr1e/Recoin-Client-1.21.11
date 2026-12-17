#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
in vec4 vertexColor;
in vec2 texCoord0;
out vec4 fragColor;

void main() {
    vec4 texel = texture(Sampler0, texCoord0);
    if (texel.a == 0.0) discard;
    bool textured = all(lessThan(abs(vertexColor.rgb - vec3(252.0, 2.0, 253.0) / 255.0), vec3(1.5 / 255.0)));
    bool friend = all(lessThan(abs(vertexColor.rgb - vec3(2.0, 253.0, 4.0) / 255.0), vec3(1.5 / 255.0)));
    ivec3 marker = ivec3(round(vertexColor.rgb * 255.0));
    if (marker.r == 251 && marker.g == 5 && marker.b >= 224 && marker.b <= 227) {
        vec3 rarity = marker.b == 227 ? vec3(0.87, 0.44, 1.0)
                    : marker.b == 226 ? vec3(0.32, 0.88, 1.0)
                    : marker.b == 225 ? vec3(1.0, 0.85, 0.28) : vec3(0.89, 0.92, 1.0);
        fragColor = vec4(rarity, 0.75);
    } else if (textured || friend) {
        vec3 emission = friend ? vec3(0.12, 1.0, 0.25) : texel.rgb;
        fragColor = vec4(emission, friend ? 0.5 : 0.25);
    } else {
        fragColor = vec4(ColorModulator.rgb * vertexColor.rgb, ColorModulator.a);
    }
}
