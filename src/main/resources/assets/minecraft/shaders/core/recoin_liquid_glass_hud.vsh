#version 150

layout(std140) uniform GlassData {
    vec4 Rect;
    vec4 Screen;
    vec4 Frame;
    vec4 Radii;
    vec4 Tint;
    vec4 Params;
    vec4 Params2;
};

out vec2 guiPos;

void main() {
    vec2 positions[6] = vec2[](
        vec2(0.0, 0.0),
        vec2(1.0, 0.0),
        vec2(1.0, 1.0),
        vec2(0.0, 0.0),
        vec2(1.0, 1.0),
        vec2(0.0, 1.0)
    );

    float margin = Frame.z;
    vec4 quad = vec4(Rect.xy - vec2(margin), Rect.zw + vec2(margin * 2.0));
    vec2 screenPos = quad.xy + positions[gl_VertexID] * quad.zw;

    vec2 ndcPos = (screenPos / Screen.xy) * 2.0 - 1.0;
    ndcPos.y = -ndcPos.y;
    gl_Position = vec4(ndcPos, 0.0, 1.0);
    guiPos = screenPos;
}
