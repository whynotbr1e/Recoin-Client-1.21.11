#version 150

#ifdef RECOIN_RECT_BATCH_SIZE
struct Rect {
    vec4 rect;
    vec4 screen;
    vec4 radii;
    vec4 colors[9];
};
layout(std140) uniform RectData {
    Rect rectangles[RECOIN_RECT_BATCH_SIZE];
};
#else
layout(std140) uniform RectData {
    vec4 rect;
    vec4 screen;
    vec4 radii;
    vec4 colors[9];
};
#endif

out vec2 fragCoord;
out vec2 pixelCoord;
out vec2 rectSize;
out vec4 cornerRadii;
flat out vec4 fragColors[9];
out float guiScale;
out float innerBlur;

void main() {
    vec2 positions[6] = vec2[](
        vec2(0.0, 0.0),
        vec2(1.0, 0.0),
        vec2(1.0, 1.0),
        vec2(0.0, 0.0),
        vec2(1.0, 1.0),
        vec2(0.0, 1.0)
    );

#ifdef RECOIN_RECT_BATCH_SIZE
    Rect entry = rectangles[gl_VertexID / 6];
    vec4 rect = entry.rect;
    vec4 screen = entry.screen;
    vec4 radii = entry.radii;
    vec4 colors[9] = entry.colors;
    vec2 pos = positions[gl_VertexID % 6];
#else
    vec2 pos = positions[gl_VertexID];
#endif

    float aaPadding = screen.w < 0.0
        ? 2.0 / max(screen.z, 0.001)
        : 1.0 / max(screen.z, 0.001);
    vec2 drawOrigin = rect.xy - vec2(aaPadding);
    vec2 drawSize = rect.zw + vec2(aaPadding * 2.0);
    vec2 screenPos = drawOrigin + pos * drawSize;
    vec2 ndcPos = (screenPos / screen.xy) * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;

    gl_Position = vec4(ndcPos, 0.0, 1.0);
    pixelCoord = pos * drawSize - vec2(aaPadding);
    fragCoord = pixelCoord / rect.zw;
    rectSize = rect.zw;
    cornerRadii = radii;
    guiScale = screen.z;
    innerBlur = screen.w;

    for (int i = 0; i < 9; i++) {
        fragColors[i] = vec4(pow(colors[i].rgb, vec3(2.2)), colors[i].a);
    }
}
