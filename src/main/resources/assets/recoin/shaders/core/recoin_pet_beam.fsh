#version 150

#moj_import <minecraft:dynamictransforms.glsl>

in vec2 trailUv;
in vec4 vertexColor;
out vec4 fragColor;

float aastep(float edge0, float edge1, float x) {
    float mid = 0.5 * (edge0 + edge1);
    float halfWidth = max(0.5 * abs(edge1 - edge0), fwidth(x));
    return smoothstep(mid - halfWidth, mid + halfWidth, x);
}

void main() {
    vec3 rgb = vertexColor.rgb;
    float light;
#if BEAM_MODE == 2
    vec2 p = trailUv * 2.0 - 1.0;
    float radius = dot(p, p);
    light = exp(-radius * 5.0) * (1.0 - aastep(0.6, 1.0, radius));
#elif BEAM_MODE == 1
    float across = abs(trailUv.y * 2.0 - 1.0);
    light = 1.0 - aastep(0.55, 1.0, across);
    rgb = mix(rgb, vec3(1.0), 0.3 * (1.0 - smoothstep(0.0, 0.5, across)));
#else
    float across = trailUv.y * 2.0 - 1.0;
    light = exp(-across * across * 3.5) * (1.0 - aastep(0.7, 1.0, abs(across)));
#endif
    vec4 color = vec4(rgb, vertexColor.a * light) * ColorModulator;
    if (color.a < 0.003) discard;
    fragColor = color;
}
