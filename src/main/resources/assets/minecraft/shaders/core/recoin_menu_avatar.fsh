#version 150

uniform sampler2D AvatarSampler;
uniform sampler2D BackgroundSampler;
layout(std140) uniform AvatarData {
    vec4 screenRect;
    vec4 color;
    vec4 effect;
    vec4 glowStyle;
};
in vec2 texCoord;
out vec4 fragColor;

void main() {
    vec4 avatar = texture(AvatarSampler, texCoord);
    int mode = int(effect.x);
    if (mode == 0) {
        fragColor = avatar.a > 0.5 ? vec4(3.0 / 255.0, 251.0 / 255.0, 7.0 / 255.0, 1.0) : vec4(0.0);
    } else if (mode == 1) {
        fragColor = texture(BackgroundSampler, clamp(screenRect.xy + texCoord * screenRect.zw, 0.0, 1.0));
    } else if (mode == 2) {
        vec2 pixel = 1.0 / vec2(textureSize(AvatarSampler, 0));
        vec2 radius = vec2(effect.y) * pixel;
        float halo = 0.0;
        vec3 tint = vec3(0.0);
        float weight = 0.0;
        float edge = 0.0;
        for (int i = 0; i < 12; i++) {
            float angle = float(i) * 6.2831853 / 12.0;
            vec2 direction = vec2(cos(angle), sin(angle));
            if (effect.z > 0.0) {
                vec2 stepUV = direction * radius;
                vec4 near = texture(AvatarSampler, texCoord + stepUV * 0.38);
                vec4 far = texture(AvatarSampler, texCoord + stepUV);
                halo += near.a * 0.7 + far.a * 0.3;
                tint += near.rgb * near.a * 0.7 + far.rgb * far.a * 0.3;
                weight += near.a * 0.7 + far.a * 0.3;
            }
            if (glowStyle.x > 0.5) {
                vec4 sampleColor = texture(AvatarSampler, texCoord + direction * pixel * 1.4);
                edge = max(edge, sampleColor.a);
                tint += sampleColor.rgb * sampleColor.a;
                weight += sampleColor.a;
            }
        }
        vec3 glow = color.a > 0.5 ? color.rgb : clamp(tint / max(weight, 0.01) + vec3(0.15), 0.0, 1.0);
        float band = 0.5 + 0.5 * cos(6.2831853 * (texCoord.y * 2.2 - texCoord.x * 1.4 - glowStyle.w));
        float brightness = glowStyle.y * (glowStyle.z > 0.5 ? 0.83 + 0.42 * pow(band, 4.0) : 1.0);
        float alpha = clamp((halo * effect.z / 14.0 + edge * 0.65) * brightness, 0.0, 0.9) * (1.0 - avatar.a);
        vec3 fillColor = color.a > 0.5 ? color.rgb : avatar.rgb + 0.17 * sqrt(avatar.rgb);
        vec3 body = clamp(avatar.rgb + fillColor * avatar.a * effect.w * 0.65 * brightness, 0.0, 1.0);
        fragColor = vec4(body + glow * alpha, avatar.a + alpha);
    } else if (mode == 3) {
        fragColor = vec4(mix(avatar.rgb, color.rgb * avatar.a, color.a), avatar.a);
    } else {
        fragColor = avatar;
    }
}
