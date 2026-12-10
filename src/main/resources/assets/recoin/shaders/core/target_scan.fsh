#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(std140) uniform ScanParams {
    mat4 InvMvp;
    vec4 CenterRadius;
    vec4 BandTrail;
    vec4 BoundsAlpha;
    vec4 ScanColor;
};

in vec2 texCoord;

out vec4 fragColor;

const float BAND_HALF = 0.06;
const float WAVE_AMP = 0.03;
const float TRAIL_LEN = 0.5;
const float TRAIL_STRENGTH = 0.5;
const float GLOW_LEN = 0.12;
const float GLOW_STRENGTH = 0.6;
const float AMBIENT_LEN = 0.55;
const float AMBIENT_STRENGTH = 0.12;
const float HOT_MIX = 0.7;

void main() {
    float rawDepth = texture(Sampler0, texCoord).r;
    if (rawDepth >= 0.99999) {
        discard;
    }
    if (BoundsAlpha.w > 0.5 && rawDepth >= texture(Sampler1, texCoord).r - 0.0000001) {
        discard;
    }

    vec4 clip = vec4(texCoord * 2.0 - 1.0, rawDepth * 2.0 - 1.0, 1.0);
    vec4 wp = InvMvp * clip;
    vec3 pos = wp.xyz / wp.w;

    vec2 radial = pos.xz - CenterRadius.xz;
    if (dot(radial, radial) > CenterRadius.w * CenterRadius.w || pos.y < BoundsAlpha.x || pos.y > BoundsAlpha.y) {
        discard;
    }

    float bandY = BandTrail.x;
    float dirSign = BandTrail.y;
    float velocity = BandTrail.z;
    float scanTime = BandTrail.w;

    float theta = atan(radial.y, radial.x);
    float wave = WAVE_AMP * velocity * velocity
            * (sin(theta * 3.0 + scanTime * 2.6) + 0.45 * sin(theta * 5.0 - scanTime * 3.4));
    float d = pos.y - (bandY + wave);
    float dist = abs(d);

    float core = 1.0 - smoothstep(BAND_HALF * 0.7, BAND_HALF, dist);
    float hot = 1.0 - smoothstep(BAND_HALF * 0.25, BAND_HALF * 0.45, dist);
    float glow = exp(-dist / GLOW_LEN) * GLOW_STRENGTH;
    float ambient = exp(-dist / AMBIENT_LEN) * AMBIENT_STRENGTH;

    float trail = 0.0;
    float behind = -d * dirSign - BAND_HALF;
    if (behind > 0.0) {
        float trailLen = TRAIL_LEN * (0.25 + 0.75 * velocity);
        trail = (1.0 - clamp(behind / trailLen, 0.0, 1.0)) * TRAIL_STRENGTH
                * smoothstep(0.0, 0.25, velocity);
    }

    vec3 hotColor = mix(ScanColor.rgb, vec3(1.0), HOT_MIX);
    vec3 result = ScanColor.rgb * (core + glow + ambient + trail) + hotColor * hot;
    fragColor = vec4(result, ScanColor.a * BoundsAlpha.z);
}
