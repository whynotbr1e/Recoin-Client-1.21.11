#version 330

layout(std140) uniform AuroraData {
    vec4 uResolution;
    vec4 uForward;
    vec4 uRight;
    vec4 uUp;
    vec4 uColorA;
    vec4 uColorB;
    vec4 uParams;
};

out vec4 fragColor;

const mat2 ROT = mat2(0.95534, 0.29552, -0.29552, 0.95534);

mat2 rotate(float a) {
    float c = cos(a), s = sin(a);
    return mat2(c, s, -s, c);
}

float tri(float x) {
    return clamp(abs(fract(x) - 0.5), 0.01, 0.49);
}

vec2 tri2(vec2 p) {
    return vec2(tri(p.x) + tri(p.y), tri(p.y + tri(p.x)));
}

float ribbonNoise(vec2 p, float speed, float time) {
    float z = 1.8;
    float z2 = 2.5;
    float result = 0.0;
    p *= rotate(p.x * 0.06);
    vec2 bp = p;
    for (int i = 0; i < 5; i++) {
        vec2 dg = tri2(bp * 1.85) * 0.75;
        dg *= rotate(time * speed);
        p -= dg / z2;
        bp *= 1.3;
        z2 *= 0.45;
        z *= 0.42;
        p *= 1.21 + (result - 1.0) * 0.02;
        result += tri(p.x + tri(p.y)) * z;
        p *= -ROT;
    }
    return clamp(1.0 / pow(result * 29.0, 1.3), 0.0, 0.55);
}

float hash21(vec2 n) {
    return fract(sin(dot(n, vec2(12.9898, 4.1414))) * 43758.5453);
}

vec3 aurora(vec3 dir, float time) {
    vec3 origin = vec3(0.0, 0.0, -6.7);
    vec3 total = vec3(0.0);
    vec3 average = vec3(0.0);
    float slices = uParams.y;
    float dither = hash21(gl_FragCoord.xy);
    for (int k = 0; k < 64; k++) {
        float i = float(k);
        if (i >= slices) break;
        float jitter = 0.006 * dither * smoothstep(0.0, 15.0, i);
        float t = ((uColorB.w + pow(i, 1.4) * 0.002) - origin.y) / (dir.y * 2.0 + 0.4) - jitter;
        vec3 position = origin + t * dir;
        float density = ribbonNoise(position.zx, 0.06 * uParams.x, time);
        float mixer = smoothstep(0.0, slices, i) * 1.15 + sin(i * 0.11 + time * 0.3) * 0.12;
        vec3 color = mix(uColorA.rgb, uColorB.rgb, clamp(mixer, 0.0, 1.0)) * density;
        average = mix(average, color, 0.5);
        total += average * exp2(-i * 0.065 - 2.5) * smoothstep(0.0, 5.0, i);
    }
    total *= clamp(dir.y * 15.0 + 0.4, 0.0, 1.0);
    return total * 1.8 * (50.0 / max(slices, 1.0));
}

void main() {
    vec2 uv = (gl_FragCoord.xy / uResolution.xy) * 2.0 - 1.0;
    float aspect = uResolution.x / uResolution.y;
    vec3 dir = normalize(uForward.xyz
            + uRight.xyz * uv.x * aspect * uResolution.w
            + uUp.xyz * uv.y * uResolution.w);
    float visibility = uParams.z * uColorA.w;
    if (visibility <= 0.001 || dir.y < -0.05) discard;

    vec3 color = vec3(0.0);
    if (dir.y > 0.0) color = aurora(dir, uResolution.z);

    float horizon = exp(-abs(dir.y - 0.04) * 18.0) * uParams.w;
    color += mix(uColorA.rgb, uColorB.rgb, 0.35) * horizon * 0.18;

    fragColor = vec4(color * visibility, 1.0);
}
