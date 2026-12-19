#version 150

struct Wave {
    vec4 centerAndRadius;
    vec4 fade;
};

layout(std140) uniform ScanWave {
    mat4 clipToWorld;
    vec4 waveColor;
    vec4 settings;
    vec4 cameraGridOffset;
    Wave waves[12];
};

uniform sampler2D WorldDepth;
in vec2 texCoord;
out vec4 fragColor;

vec3 reconstruct(vec2 uv, float depth) {
    vec4 point = clipToWorld * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return point.xyz / max(point.w, 0.000001);
}

float blockGrid(vec3 point) {
    vec3 footprint = max(fwidth(point), vec3(0.0001));
    vec3 distanceToEdge = abs(point - round(point)) / footprint;
    vec3 line = 1.0 - smoothstep(vec3(0.0), vec3(1.5), distanceToEdge);
    // A solid face already lies on one grid plane. Lines go along the other two axes.
    return max(line.x * line.y, max(line.x * line.z, line.y * line.z));
}

float cellNoise(vec3 cell) {
    vec3 key = fract(cell * vec3(0.1031, 0.11369, 0.13787));
    key += dot(key, key.yzx + 19.19);
    return fract((key.x + key.y) * key.z);
}

void main() {
    float depth = texture(WorldDepth, texCoord).r;
    vec3 point = reconstruct(texCoord, depth);
    vec3 blockPoint = point + cameraGridOffset.xyz;
    int mode = int(settings.z);
    float grid = (mode == 0 || mode >= 3) ? blockGrid(blockPoint) : 0.0;
    float discontinuity = mode == 1 ? smoothstep(0.15, 0.60, length(fwidth(point)) / max(1.0, length(point) * 0.04)) : 0.0;
    if (depth >= 1.0 || depth <= 0.0) discard;

    vec3 result = vec3(0.0);
    for (int i = 0; i < int(settings.w); ++i) {
        vec4 wave = waves[i].centerAndRadius;
        float band = (wave.w - distance(point, wave.xyz)) / settings.x;
        float tail = max(1.0 - band, 0.0);
        float strength;
        float white;
        if (mode == 0) {
            if (band < -0.05 || band > 1.0) continue;
            float edge = exp(-40.0 * abs(band));
            strength = 1.4 * edge + tail * tail * (0.24 + 0.95 * grid);
            white = 0.6 * edge;
        } else if (mode == 1) {
            if (band < -0.02 || band > 1.0) continue;
            float stripe = sin(blockPoint.y * 40.0 - settings.y * 12.0) * 0.5 + 0.5;
            float edge = exp(-30.0 * abs(band));
            strength = edge + tail * (0.18 + stripe * 0.34 + 1.2 * discontinuity);
            white = 0.45 * edge + 0.4 * discontinuity;
        } else if (mode == 2) {
            if (band < -0.05 || band > 3.0) continue;
            float rings = 0.0;
            float amplitude = 1.0;
            for (int ring = 0; ring < 4; ++ring) {
                rings += amplitude * exp(-abs(band - 0.7 * ring) * (30.0 + 10.0 * ring));
                amplitude *= 0.55;
            }
            strength = 1.3 * rings + 0.12 * exp(-2.0 * max(band, 0.0));
            white = clamp((rings - 0.6) * 0.5, 0.0, 0.5);
        } else {
            vec3 cell = floor(blockPoint - sign(point) * 0.001);
            float stepAge = band - cellNoise(cell) * 0.6;
            if (stepAge < 0.0 || stepAge > 1.2) continue;
            float spark = smoothstep(0.0, 0.08, stepAge) * exp(-3.5 * stepAge);
            strength = spark * (0.25 + 1.2 * grid);
            white = 0.4 * spark * grid;
        }
        result += mix(waveColor.rgb, vec3(1.0), white) * strength * waves[i].fade.x;
    }
    fragColor = vec4(result * waveColor.a, 0.0);
}
