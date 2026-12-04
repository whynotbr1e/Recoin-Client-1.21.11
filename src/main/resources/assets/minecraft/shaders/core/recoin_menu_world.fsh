#version 150

uniform sampler2D MenuSampler;

layout(std140) uniform MenuWorldData {
    vec4 panel;
    vec4 rim;
    vec4 uv;
};

in vec2 panelCoord;
in vec4 panelColor;
out vec4 fragColor;

vec3 sampleFiltered(vec2 coord) {
    vec2 dx = dFdx(coord);
    vec2 dy = dFdy(coord);
    vec3 sum = vec3(0.0);
    for (int i = -1; i <= 1; i++) {
        for (int j = -1; j <= 1; j++) {
            sum += texture(MenuSampler, coord + dx * (float(i) / 3.0) + dy * (float(j) / 3.0)).rgb;
        }
    }
    return sum / 9.0;
}

void main() {
    vec2 size = panel.xy;
    vec2 halfSize = size * 0.5;
    float radius = min(panel.z, min(halfSize.x, halfSize.y));
    vec2 position = panelCoord * size;
    vec2 q = abs(position - halfSize) - halfSize + radius;
    float distance = length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
    float mask = 1.0 - smoothstep(-0.75, 0.75, distance);
    vec2 coord = vec2(mix(uv.x, uv.z, panelCoord.x), mix(uv.y, uv.w, panelCoord.y));
    vec3 color = sampleFiltered(coord);
    float edge = (1.0 - smoothstep(0.0, 3.0, -distance)) * panel.w;
    color = mix(color, rim.rgb, clamp(edge * rim.a, 0.0, 1.0));
    if (!gl_FrontFacing) color *= 0.35;
    fragColor = vec4(color * panelColor.rgb, mask * panelColor.a);
    if (fragColor.a <= 0.002) discard;
}
