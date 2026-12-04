#version 330

#define MAX_BOLTS 4
#define PI 3.14159265
#define TAU 6.2831853

layout(std140) uniform LightningData {
    vec4 uResolution;
    vec4 uForward;
    vec4 uRight;
    vec4 uUp;
    vec4 uColor;
    vec4 uParams;
    vec4 uBoltA[MAX_BOLTS];
    vec4 uBoltB[MAX_BOLTS];
};

out vec4 fragColor;

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(vec2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int k = 0; k < 5; k++) {
        v += valueNoise(p) * a;
        p = p * 2.07 + vec2(13.1, 7.7);
        a *= 0.5;
    }
    return v;
}

float jag(float x, float seed) {
    float i = floor(x);
    float f = fract(x);
    return mix(hash21(vec2(i, seed)), hash21(vec2(i + 1.0, seed)), f) * 2.0 - 1.0;
}

float channel(float t, float seed) {
    float o = 0.0;
    float a = 0.55;
    float fr = 2.5;
    for (int k = 0; k < 6; k++) {
        o += jag(t * fr, seed + float(k) * 17.31) * a;
        fr *= 2.2;
        a *= 0.47;
    }
    return o;
}

vec2 channelDistance(vec2 p, float top, float span, float seed, float lean, float spread) {
    float t = (top - p.y) / span;
    float e = 0.004;
    float c = channel(t, seed) * spread + lean * t;
    float dc = (channel(t + e, seed) - channel(t - e, seed)) * spread / (2.0 * e * span) + lean / span;
    float d = abs(p.x - c) / sqrt(1.0 + dc * dc);
    return vec2(d, t);
}

float strokeLight(float d, float w) {
    float core = exp(-(d * d) / (w * w));
    float glow = w * 2.5 / (d + w * 2.5);
    return core * 1.6 + glow * glow * 0.55;
}

void main() {
    vec2 sp = gl_FragCoord.xy / uResolution.xy * 2.0 - 1.0;
    float aspect = uResolution.x / uResolution.y;
    float tanV = uResolution.w;
    vec3 dir = normalize(uForward.xyz + uRight.xyz * sp.x * tanV * aspect + uUp.xyz * sp.y * tanV);

    float elevation = asin(clamp(dir.y, -1.0, 1.0));
    if (elevation < -0.08) discard;
    float azimuth = atan(dir.x, dir.z);
    float pixel = 2.0 * tanV / uResolution.y;

    vec3 tint = uColor.rgb;
    vec3 coreColor = mix(tint, vec3(1.0), 0.78);
    vec3 result = vec3(0.0);
    int count = int(uParams.z);
    int branches = int(uParams.x);

    for (int i = 0; i < MAX_BOLTS; i++) {
        if (i >= count) break;
        vec4 a = uBoltA[i];
        vec4 b = uBoltB[i];
        float bright = b.x;
        float flash = b.z;
        if (bright <= 0.001 && flash <= 0.001) continue;

        float dAz = mod(azimuth - a.x + PI, TAU) - PI;
        vec2 p = vec2(dAz * cos(elevation), elevation);
        float top = a.y;
        float bottom = a.z;
        float span = top - bottom;
        float seed = a.w;

        vec2 cloudUv = vec2(azimuth * 4.0, elevation * 9.0) + seed * 3.7;
        float cloud = fbm(cloudUv + vec2(uResolution.z * 0.03, 0.0));
        float cloudDetail = fbm(cloudUv * 2.3 - 5.0);
        vec2 toTop = vec2(p.x - b.w * 0.4, (p.y - top) * 1.6);
        float blob = exp(-dot(toTop, toTop) / (0.09 + span * 0.05));
        float wide = exp(-dot(toTop, toTop) / 0.9);
        float above = smoothstep(top - 0.25, top + 0.05, elevation);
        float cloudLit = blob * (0.35 + 1.3 * cloud * cloudDetail) * (0.4 + 0.6 * above);
        result += tint * flash * (cloudLit * 1.4 + wide * 0.10 * (0.5 + cloud));
        result += vec3(0.9, 0.93, 1.0) * flash * smoothstep(-0.05, 0.35, elevation) * 0.035;

        if (bright <= 0.001) continue;
        float spread = span * 0.16;
        if (abs(p.x) > span * 0.9 + 0.15) continue;

        float width = pixel * 0.9 * uColor.w;
        float leader = b.y;

        vec2 mainCh = channelDistance(p, top, span, seed, b.w, spread);
        if (mainCh.y > -0.02 && mainCh.y < 1.0) {
            float visible = 1.0 - smoothstep(leader - 0.02, leader + 0.02, mainCh.y);
            float ends = smoothstep(-0.02, 0.04, mainCh.y);
            float taper = mix(1.25, 0.85, mainCh.y);
            float flicker = 0.85 + 0.15 * jag(mainCh.y * 40.0 + uResolution.z * 60.0, seed);
            float light = strokeLight(mainCh.x, width * taper) * visible * ends * flicker;
            result += coreColor * light * bright;
            result += tint * exp(-mainCh.x / (span * 0.05)) * 0.22 * bright * visible * ends;
        }

        for (int j = 0; j < 7; j++) {
            if (j >= branches) break;
            float bs = seed + float(j) * 11.17 + 3.0;
            float t0 = 0.08 + hash21(vec2(bs, 1.0)) * 0.62;
            float startY = top - t0 * span;
            float startX = channel(t0, seed) * spread + b.w * t0;
            float blen = span * (0.12 + hash21(vec2(bs, 2.0)) * 0.28);
            float side = hash21(vec2(bs, 3.0)) > 0.5 ? 1.0 : -1.0;
            float drift = side * blen * (0.35 + hash21(vec2(bs, 4.0)) * 0.7);
            vec2 local = vec2(p.x - startX, p.y);
            vec2 br = channelDistance(local, startY, blen, bs, drift, blen * 0.2);
            if (br.y < 0.0 || br.y > 1.0) continue;
            float visible = 1.0 - smoothstep(leader - 0.02, leader + 0.02, t0 + br.y * blen / span);
            float fade = pow(1.0 - br.y, 1.6);
            float light = strokeLight(br.x, width * 0.6 * (1.0 - br.y * 0.5)) * fade * visible;
            result += mix(coreColor, tint, 0.35) * light * bright * 0.6;
        }
    }

    float horizon = smoothstep(-0.08, 0.0, elevation);
    result *= horizon;
    result = result / (1.0 + max(max(result.r, result.g), result.b) * 0.15);
    fragColor = vec4(result, 1.0);
}
