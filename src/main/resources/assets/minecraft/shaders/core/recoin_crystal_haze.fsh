#version 150

layout(std140) uniform BubbleData { vec4 data; };
uniform sampler2D SceneSampler;

in vec2 bubbleCoord;
in vec4 bubbleColor;
out vec4 fragColor;

void main() {
    float r = length(bubbleCoord);
    if (r >= 1.0) discard;
    float falloff = 1.0 - r;
    falloff *= falloff;
    float time = data.w;
    vec2 swirl = vec2(
        sin(bubbleCoord.y * 7.0 + time * 3.1) + sin((bubbleCoord.x + bubbleCoord.y) * 5.0 - time * 2.3) * 0.5,
        cos(bubbleCoord.x * 6.0 - time * 2.7) + sin((bubbleCoord.x - bubbleCoord.y) * 5.5 + time * 1.9) * 0.5);
    vec2 texel = 1.0 / data.xy;
    vec2 uv = gl_FragCoord.xy * texel;
    vec2 offset = swirl * falloff * 12.0 * data.z * bubbleColor.a * texel;
    vec3 refracted = texture(SceneSampler, clamp(uv + offset, texel * 0.5, vec2(1.0) - texel * 0.5)).rgb;
    fragColor = vec4(refracted, falloff * bubbleColor.a);
}
