#version 150

layout(std140) uniform Uniforms {
    mat4 uInvProjection;
    mat4 uProjection;
    mat4 uViewRot;
    vec4 uCameraPos;
    vec4 uScreen;
    vec4 uSun;
    vec4 uParams;
};

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
in vec2 vUV;
out vec4 fragColor;

vec3 viewPosition(vec2 uv, float depth) {
    vec4 position = uInvProjection * vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    return position.xyz / (abs(position.w) < 0.00001 ? 0.00001 : position.w);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    vec4 h = fract(sin(vec4(dot(i, vec2(127.1, 311.7)), dot(i + vec2(1.0, 0.0), vec2(127.1, 311.7)),
            dot(i + vec2(0.0, 1.0), vec2(127.1, 311.7)), dot(i + vec2(1.0), vec2(127.1, 311.7)))) * 43758.5453);
    return mix(mix(h.x, h.y, f.x), mix(h.z, h.w, f.x), f.y);
}

void main() {
    float time = uScreen.z;
    float slow = uParams.w;
    vec3 color = texture(Sampler0, vUV).rgb;
    if (slow > 0.001) {
        vec2 shift = (vUV - 0.5) * 0.007 * slow;
        color = vec3(texture(Sampler0, vUV + shift).r, color.g, texture(Sampler0, vUV - shift).b);
    }
    float depth = texture(Sampler1, vUV).r;
    vec3 position = viewPosition(vUV, depth);
    vec3 worldPosition = (uViewRot * vec4(position, 0.0)).xyz + uCameraPos.xyz;
    float sky = step(0.99999, depth);
    float distance = length(position);
    float night = uParams.z;

    if (uParams.y > 0.0) {
        float fogTop = 67.0;
        float pointLow = clamp((fogTop - worldPosition.y) / 7.0, 0.0, 1.0);
        float cameraLow = clamp((fogTop - uCameraPos.y) / 7.0, 0.0, 1.0);
        float drift = noise(worldPosition.xz * 0.045 + vec2(time * 0.05, time * 0.02)) * 0.6
                    + noise(worldPosition.xz * 0.12 - vec2(time * 0.07, 0.0)) * 0.4;
        float lowness = sky > 0.5 ? cameraLow * 0.6 : max(pointLow, cameraLow * 0.5);
        float amount = (1.0 - exp(-min(distance, 220.0) * 0.03 * uParams.y)) * lowness * mix(0.65, 1.15, drift);
        vec3 fogDay = vec3(0.84, 0.88, 0.93) * (0.85 + uSun.w * 0.15);
        vec3 fogNight = vec3(0.11, 0.13, 0.2);
        vec3 fogColor = mix(fogDay, fogNight, night);
        color = mix(color, fogColor, clamp(amount, 0.0, 0.88));
    }

    if (uParams.x > 0.0 && uSun.w > 0.01) {
        vec3 sunView = transpose(mat3(uViewRot)) * uSun.xyz;
        vec4 clip = uProjection * vec4(sunView * 100.0, 1.0);
        if (clip.w > 0.0) {
            vec2 sunUV = clip.xy / clip.w * 0.5 + 0.5;
            vec2 aspect = vec2(uScreen.x / max(uScreen.y, 1.0), 1.0);
            float facing = exp(-length((sunUV - vec2(0.5)) * aspect) * 1.1);
            vec2 stepUV = (sunUV - vUV) / 16.0;
            vec2 sampleUV = vUV + stepUV * (fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5);
            float light = 0.0;
            float weight = 1.0;
            for (int i = 0; i < 16; i++) {
                sampleUV += stepUV;
                if (sampleUV.x > 0.0 && sampleUV.x < 1.0 && sampleUV.y > 0.0 && sampleUV.y < 1.0) {
                    light += step(0.99999, texture(Sampler1, sampleUV).r) * weight;
                }
                weight *= 0.897;
            }
            light /= 7.0;
            float strength = uParams.x * uSun.w * facing;
            vec3 rayColor = mix(vec3(1.0, 0.9, 0.7), vec3(1.0, 0.62, 0.36), clamp(1.0 - uSun.y * 3.0, 0.0, 1.0));
            color += rayColor * light * strength * 0.45 * (1.0 - sky * 0.6);
        }
    }

    if (slow > 0.001) {
        float luminance = dot(color, vec3(0.2126, 0.7152, 0.0722));
        float redness = clamp((color.r - max(color.g, color.b)) * 2.5, 0.0, 1.0);
        vec3 graded = mix(vec3(luminance), color, redness);
        graded = (graded - 0.5) * 1.12 + 0.5;
        color = mix(color, graded, slow * 0.85);
        float edge = smoothstep(0.22, 0.78, length((vUV - 0.5) * vec2(uScreen.x / max(uScreen.y, 1.0), 1.0) * 0.8));
        color *= 1.0 - edge * 0.65 * slow;
    }
    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
