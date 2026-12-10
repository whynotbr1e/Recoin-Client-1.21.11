#version 150
layout(std140) uniform Uniforms {
    mat4 sys_InvViewProj;
    vec4 sys_CamPos;
    vec4 sys_Resolution;
    vec4 sys_Time;
    vec4 sys_SunDir;
    vec4 sys_SunScreen;
    vec4 sys_FogDensity;
    vec4 sys_FogMinHeight;
    vec4 sys_FogMaxHeight;
    vec4 sys_ViewDistance;
    vec4 sys_PalZenith;
    vec4 sys_PalHorizonWarm;
    vec4 sys_PalHorizonCool;
    vec4 sys_PalFogWarm;
    vec4 sys_PalFogCool;
    vec4 sys_PalRay;
    vec4 sys_GodRays;
    vec4 sys_Softness;
    vec4 sys_ReversedDepth;
    vec4 sys_PixelWorld;
    vec4 sys_GroundY;
    vec4 sys_Amount;
    vec4 sys_Speed;
    vec4 sys_Haze;
    vec4 sys_Grade;
    vec4 sys_Lights;
    vec4 sys_Vignette;
    vec4 sys_Rays;
    vec4 sys_Shimmer;
    vec4 sys_SkyMix;
    vec4 sys_Chroma;
    vec4 sys_Relight;
    vec4 sys_Occlusion;
    vec4 sys_SnowCover;
    vec4 sys_Ground;
    vec4 sys_MoodDetail[8];
    vec4 sys_Beams[45];
    vec4 sys_Lamps[32];
    vec4 sys_LampCount;
    vec4 sys_LampReach;
    vec4 sys_HasMap;
    vec4 sys_MapOrigin;
    vec4 sys_SkyTop;
    vec4 sys_SkyHorizon;
    vec4 sys_SkySun;
    vec4 sys_HazeColor;
    vec4 sys_ParticleColor;
    vec4 sys_ShadowTint;
    vec4 sys_LightTint;
    vec4 sys_LightDir;
    vec4 sys_LightGain;
    vec4 sys_GradeParams;
    vec4 sys_OutSize;
    vec4 sys_MaxRadius;
    vec4 sys_Gain;
    vec4 sys_SourceTexel;
    vec4 sys_Threshold;
    vec4 sys_Focus;
    vec4 sys_Step;
    vec4 sys_Mix;
    vec4 sys_Tint;
    vec4 sys_Kind;
    vec4 sys_FallDetail[8];
    mat4 sys_ViewProj;
    vec4 sys_GridOrigin;
    vec4 sys_BoxOrigin;
    vec4 sys_BoxSize;
    vec4 sys_PropDetail[8];
    vec4 sys_Props[96];
    vec4 sys_PropVerts;
    vec4 sys_ColumnBaseY;
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(vec3(cell, 1.0)), hash(vec3(cell + vec2(1.0, 0.0), 1.0)), f.x),
               mix(hash(vec3(cell + vec2(0.0, 1.0), 1.0)), hash(vec3(cell + 1.0, 1.0)), f.x), f.y);
}

vec3 stars(vec3 ray, float time, float amount, float pixelSize) {
    vec3 p = ray * 185.0;
    vec3 cell = floor(p);
    float seed = hash(cell);
    vec3 center = vec3(hash(cell + 7.1), hash(cell + 19.3), hash(cell + 41.7)) * 0.6 + 0.2;
    float size = 0.055 + 0.04 * hash(cell + 67.0);
    float distanceToStar = length(fract(p) - center);
    float point = 1.0 - smoothstep(size, size + pixelSize, distanceToStar);
    float present = step(0.975 - amount * 0.055, seed);
    float twinkle = 0.8 + 0.2 * sin(time * 0.6 + seed * 280.0);
    vec3 tint = mix(vec3(0.65, 0.78, 1.0), vec3(1.0, 0.91, 0.8), hash(cell + 93.0));
    return tint * point * present * twinkle * amount * smoothstep(-0.02, 0.2, ray.y);
}

vec3 aurora(vec3 ray, float time, float brightness) {
    if (ray.y <= 0.015 || brightness <= 0.0) return vec3(0.0);
    vec3 light = vec3(0.0);
    float opacity = 0.0;
    vec2 direction = ray.xz / max(ray.y, 0.06);
    direction = mat2(0.94, -0.342, 0.342, 0.94) * direction;
    float footprint = (abs(direction.y) + abs(direction.x) * 0.9) * 0.05;
    vec3 widths = sqrt(vec3(0.02778, 0.02041, 0.04) + footprint * footprint * 0.25);
    vec3 weights = vec3(0.16667, 0.10714, 0.1) / widths;
    for (int i = 0; i < 36; i++) {
        float layer = (float(i) + 0.5) / 36.0;
        float altitude = 0.8 + layer * 1.8;
        vec2 p = direction * altitude;
        float bend = sin(p.x * 1.2 + time * 0.16) * 0.65
                   + sin(p.x * 2.7 - time * 0.23) * 0.24;
        float ridge = p.y + bend + (noise(p * 0.8 + time * 0.04) - 0.5) * 0.6;
        vec3 distances = vec3(ridge + 1.6, ridge - 1.05, ridge + 3.8) / widths;
        float sheet = dot(exp(-distances * distances), weights);
        float folds = 0.4 + 0.6 * noise(vec2(p.x * 18.0 + time * 0.24, time * 0.12));
        float rays = 0.65 + 0.35 * noise(vec2(p.x * 55.0 + time * 0.15, 4.0));
        float fade = smoothstep(0.0, 0.12, layer) * exp(-layer * 2.8);
        float density = sheet * folds * rays * fade * 0.155;
        vec3 tint = mix(sys_ParticleColor.rgb, sys_LightTint.rgb, smoothstep(0.1, 0.85, layer));
        light += (1.0 - opacity) * tint * density;
        opacity += (1.0 - opacity) * density * 0.5;
    }
    return light * brightness * 2.4 * smoothstep(0.015, 0.18, ray.y);
}

void main() {
    vec2 uv = gl_FragCoord.xy / max(sys_Resolution.xy, vec2(1.0));
    vec4 scene = texture(Sampler0, uv);
    float depth = texture(Sampler1, uv).r;
    bool reversed = sys_ReversedDepth.x > 0.5;
    bool sky = reversed ? depth <= 0.000001 : depth >= 0.999999;
    float nearDepth = reversed ? 1.0 : -1.0;
    vec4 nearPosition = sys_InvViewProj * vec4(uv * 2.0 - 1.0, nearDepth, 1.0);
    vec3 ray = normalize(nearPosition.xyz / nearPosition.w);
    float starPixel = clamp(length(fwidth(ray * 185.0)) * 0.5, 0.015, 0.35);
    float time = sys_Time.x * sys_MoodDetail[0].y;
    float haze = sys_MoodDetail[0].w;
    vec3 color = scene.rgb;
    if (sky) {
        color = mix(sys_SkyHorizon.rgb, sys_SkyTop.rgb, pow(max(ray.y, 0.0), 0.45));
        vec3 glow = aurora(ray, time, sys_MoodDetail[0].x);
        color += stars(ray, sys_Time.x, sys_MoodDetail[0].z, starPixel) * exp(-dot(glow, vec3(0.7)));
        color += glow;
        float horizon = exp(-abs(ray.y) * 13.0) * haze;
        color = mix(color, vec3(0.13, 0.19, 0.26), horizon * 0.45);
    } else if (haze > 0.0) {
        float ndcDepth = reversed ? depth : depth * 2.0 - 1.0;
        vec4 position = sys_InvViewProj * vec4(uv * 2.0 - 1.0, ndcDepth, 1.0);
        float distanceToSurface = length(position.xyz / position.w);
        float fog = (1.0 - exp(-distanceToSurface / max(sys_ViewDistance.x, 32.0) * 1.2))
                  * exp(-abs(ray.y) * 4.0) * haze * 0.35;
        color = mix(color, sys_SkyHorizon.rgb, fog);
    }
    float dither = (hash(vec3(gl_FragCoord.xy, 17.0)) - 0.5) / 255.0;
    fragColor = vec4(max(color + dither, vec3(0.0)), scene.a);
}
