#version 150

layout(std140) uniform KillEffectProjection {
    mat4 ProjMat;
};

layout(std140) uniform KillFormParams {
    mat4 WorldMat;
    float progress;
    vec4 color;
};

in vec3 Position;
in vec2 UV0;
in vec3 Tint;

out vec2 texCoord;
out vec3 tintColor;

void main() {
    texCoord = UV0;
    tintColor = Tint;
    gl_Position = ProjMat * WorldMat * vec4(Position, 1.0);
}
