#version 150

layout(std140) uniform KillFormParams {
    mat4 WorldMat;
    float progress;
    vec4 color;
};

uniform sampler2D Sampler0;
in vec2 texCoord;
in vec3 tintColor;
out vec4 fragColor;

void main() {
    vec4 skin = texture(Sampler0, texCoord);
    if (skin.a < 0.1) discard;
    fragColor = vec4(skin.rgb * tintColor * color.rgb, skin.a);
}
