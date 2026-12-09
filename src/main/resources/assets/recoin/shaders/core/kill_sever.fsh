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
    float flash = 1.0 - smoothstep(0.0, 0.32, progress);
    vec3 tint = mix(skin.rgb * tintColor, color.rgb, 0.65 * flash);
    fragColor = vec4(tint, skin.a * color.a * (1.0 - smoothstep(0.62, 1.0, progress)));
}
