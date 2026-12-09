#version 150

uniform sampler2D Scene;
uniform sampler2D SceneDepth;
layout(std140) uniform Distortion {
    mat4 InvMvp;
    vec4 BoxMin;
    vec4 BoxMax;
    vec4 Tint;
    vec4 Viewport;
};
in vec2 texCoord;
out vec4 fragColor;

vec3 unproject(float depth) {
    vec4 pos = InvMvp * vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return pos.xyz / pos.w;
}

void main() {
    vec3 origin = unproject(0.0);
    vec3 ray = normalize(unproject(0.999) - origin);
    vec3 invRay = mix(vec3(-1.0), vec3(1.0), step(vec3(0.0), ray)) / max(abs(ray), vec3(0.00001));
    vec3 a = (BoxMin.xyz - origin) * invRay;
    vec3 b = (BoxMax.xyz - origin) * invRay;
    vec3 enter = min(a, b);
    vec3 leave = max(a, b);
    float nearHit = max(0.0, max(enter.x, max(enter.y, enter.z)));
    float farHit = min(leave.x, min(leave.y, leave.z));
    if (farHit < nearHit) discard;

    float depth = texture(SceneDepth, texCoord).r;
    if (Viewport.z < 0.5 && depth < 0.99999) {
        if (dot(unproject(depth) - origin, ray) + 0.012 < nearHit) discard;
    }

    vec3 local = origin + nearHit * ray - BoxMin.xyz;
    vec2 wave = vec2(sin((local.y + local.z) * 9.0 + Viewport.w * 2.0),
                    cos((local.x + local.z) * 8.0 - Viewport.w * 1.7));
    vec2 uv = clamp(texCoord + wave * Viewport.xy * (5.0 * BoxMin.w), 0.0, 1.0);
    vec2 blur = Viewport.xy * (2.0 * BoxMax.w);
    vec4 original = texture(Scene, texCoord);
    vec3 refracted = texture(Scene, uv).rgb * 0.4;
    refracted += 0.15 * (texture(Scene, clamp(uv + vec2(blur.x, 0.0), 0.0, 1.0)).rgb
                       + texture(Scene, clamp(uv - vec2(blur.x, 0.0), 0.0, 1.0)).rgb
                       + texture(Scene, clamp(uv + vec2(0.0, blur.y), 0.0, 1.0)).rgb
                       + texture(Scene, clamp(uv - vec2(0.0, blur.y), 0.0, 1.0)).rgb);
    fragColor = vec4(mix(original.rgb, mix(refracted, Tint.rgb, 0.14), Tint.a), original.a);
}
