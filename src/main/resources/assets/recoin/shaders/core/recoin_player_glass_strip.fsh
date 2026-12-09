#version 150

uniform sampler2D MaskSampler;
in vec2 texCoord;
out vec4 fragColor;

const vec3 MARKER = vec3(3.0, 251.0, 7.0) / 255.0;

void main() {
    vec4 c = texelFetch(MaskSampler, ivec2(gl_FragCoord.xy), 0);
    if (c.a <= 0.5 || any(greaterThanEqual(abs(c.rgb - MARKER), vec3(2.5 / 255.0)))) discard;
    fragColor = vec4(0.0);
}
