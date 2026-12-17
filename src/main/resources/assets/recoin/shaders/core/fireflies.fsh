#version 330
#moj_import <minecraft:dynamictransforms.glsl>

in vec2 texCoord0;
in vec4 vertexColor;
out vec4 fragColor;

void main() {
    // Each UV band selects the falloff for an orb, halo, trail core or soft dot.
    vec2 uv = vec2(texCoord0.x, texCoord0.y - 2.0 * floor(texCoord0.y * 0.5));
    vec2 p = 2.0 * uv - 1.0;
    float radius = dot(p, p);
    float alpha;
    float white = 0.0;
    if (texCoord0.y < 1.5) {
        float core = exp(-46.0 * radius);
        float glow = 0.5 * exp(-7.0 * radius);
        vec2 axis = abs(p);
        float rays = 0.22 * (exp(-34.0 * axis.x - 4.2 * axis.y) + exp(-34.0 * axis.y - 4.2 * axis.x));
        alpha = (core + glow + 0.11 / (1.0 + 16.0 * radius) + rays)
            * (1.0 - smoothstep(0.55, 1.0, sqrt(radius)));
        white = clamp(core * 0.95 + rays * 0.6 + glow * 0.25, 0.0, 1.0);
    } else if (texCoord0.y < 3.5) {
        alpha = exp(-3.5 * p.y * p.y) * (1.0 - smoothstep(0.7, 1.0, abs(p.y)));
    } else if (texCoord0.y < 5.5) {
        alpha = 1.0 - smoothstep(0.55, 1.0, abs(p.y));
    } else {
        alpha = exp(-5.0 * radius) * (1.0 - smoothstep(0.6, 1.0, radius));
    }
    fragColor = vec4(mix(vertexColor.rgb, vec3(1.0), white), min(vertexColor.a * alpha, 1.0)) * ColorModulator;
    if (fragColor.a < 0.003) discard;
}
