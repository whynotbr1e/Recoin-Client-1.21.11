layout(std140) uniform GlassData {
    vec4 playerScreen;
    vec4 playerTint;
    vec4 playerParams;
    vec4 playerExtra;
};

uniform sampler2D SceneDepthSampler;
uniform sampler2D MainDepthSampler;
#ifndef PLAYER_HAND
uniform sampler2D MaskSampler;
in vec2 texCoord;
#endif

float playerMask(vec2 uv) {
    vec4 marker = texture(MaskSampler, clamp(uv, vec2(0.0), vec2(1.0)));
    return marker.a > 0.5 && all(lessThan(abs(marker.rgb - vec3(3.0, 251.0, 7.0) / 255.0), vec3(2.5 / 255.0))) ? 1.0 : 0.0;
}

void playerClip() {
    if (playerMask(texCoord) < 0.5) discard;
    if (texture(MainDepthSampler, texCoord).r >= texture(SceneDepthSampler, texCoord).r - 0.0000005) discard;
}

vec3 playerDirection() {
    vec2 p = (texCoord * 2.0 - 1.0) * vec2(playerScreen.x / max(playerScreen.y, 1.0), 1.0);
    return normalize(vec3(p.x, p.y * 0.45 + 0.65, 1.0));
}

vec4 playerColor(vec3 color) {
    vec3 tinted = color * (vec3(0.3) + playerTint.rgb * 0.92);
    color = mix(color, tinted, playerTint.a) * playerExtra.y;
    return vec4(clamp(color, 0.0, 1.0), clamp(playerParams.w, 0.0, 1.0));
}

float playerEdge() {
    vec2 pixel = 2.0 / playerScreen.xy;
    float fill = playerMask(texCoord + vec2(pixel.x, 0.0)) + playerMask(texCoord - vec2(pixel.x, 0.0))
            + playerMask(texCoord + vec2(0.0, pixel.y)) + playerMask(texCoord - vec2(0.0, pixel.y));
    return 1.0 - fill * 0.25;
}
