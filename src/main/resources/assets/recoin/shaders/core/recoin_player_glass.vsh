#version 150

out vec2 texCoord;
#ifdef PLAYER_GLASS
layout(std140) uniform GlassData {
    vec4 playerScreen;
    vec4 playerTint;
    vec4 playerParams;
    vec4 playerExtra;
};
out vec2 texelSize;
out vec3 skyDirection;
out vec3 vDir;
out vec3 vProjectionDir;
#endif

void main() {
    vec2 positions[6] = vec2[](
        vec2(-1.0,-1.0), vec2(1.0,-1.0), vec2(1.0,1.0),
        vec2(-1.0,-1.0), vec2(1.0,1.0), vec2(-1.0,1.0));
    vec2 uvs[6] = vec2[](
        vec2(0.0,0.0), vec2(1.0,0.0), vec2(1.0,1.0),
        vec2(0.0,0.0), vec2(1.0,1.0), vec2(0.0,1.0));
    gl_Position = vec4(positions[gl_VertexID], 0.0, 1.0);
    texCoord = uvs[gl_VertexID];
#ifdef PLAYER_GLASS
    texelSize = 1.0 / playerScreen.xy;
    vec2 p = (texCoord * 2.0 - 1.0) * vec2(playerScreen.x / max(playerScreen.y, 1.0), 1.0);
    skyDirection = vec3(p.x, p.y * 0.45 + 0.65, 1.0);
    vDir = skyDirection;
    vProjectionDir = skyDirection;
#endif
}
