#version 150

in vec2 pixelCoord;
in vec2 rectSize;
in vec4 cornerRadii;
in float guiScale;
in vec4 tintColor;
in vec2 resolution;
in vec2 blurStyle;
out vec4 fragColor;

uniform sampler2D Sampler0;

float softMaxZero(float value, float softness) {
    float h = max(softness - abs(value), 0.0) / max(softness, 1e-6);
    return max(value, 0.0) + 0.25 * softness * h * h;
}

float roundedBox(vec2 point, vec2 halfSize, vec4 radii) {
    vec2 side = step(vec2(0.0), point);
    float radius = mix(mix(radii.x, radii.y, side.x), mix(radii.w, radii.z, side.x), side.y);
    radius = clamp(radius, 0.0, min(halfSize.x, halfSize.y));
    vec2 q = abs(point) - halfSize + radius;
    vec2 softness = min(vec2(0.7 * radius), halfSize - radius);
    vec2 rounded = vec2(softMaxZero(q.x, softness.x), softMaxZero(q.y, softness.y));
    return min(max(q.x, q.y), 0.0) + length(rounded) - radius;
}

void main() {
    vec2 halfSize = rectSize * guiScale * 0.5;
    vec2 point = pixelCoord * guiScale - halfSize;
    float distanceToEdge = roundedBox(point, max(halfSize - 0.5, vec2(0.0)), cornerRadii * guiScale);
    float coverage = 1.0 - smoothstep(0.0, 1.0, distanceToEdge);
    if (coverage <= 0.0) discard;

    vec3 blurred = texture(Sampler0, gl_FragCoord.xy / resolution).rgb;
    vec3 color = mix(blurred, tintColor.rgb, clamp(blurStyle.x, 0.0, 1.0));
    fragColor = vec4(color, coverage * blurStyle.y);
}
