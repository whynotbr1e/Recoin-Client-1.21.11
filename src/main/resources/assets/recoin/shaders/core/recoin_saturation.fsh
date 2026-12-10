#version 150

uniform sampler2D MainSampler;

layout(std140) uniform SaturationData {
    vec4 Params;
};

in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 color = texture(MainSampler, texCoord);
    float luma = dot(color.rgb, vec3(0.3, 0.59, 0.11));
    vec3 rgb = vec3(luma) + (color.rgb - vec3(luma)) * Params.x;
    fragColor = vec4(rgb, color.a);
}
