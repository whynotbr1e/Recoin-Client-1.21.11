#version 150

in vec2 texCoord;
in vec2 texelSize;

out vec4 fragColor;

uniform sampler2D SceneSampler;
uniform sampler2D BlurSampler;
uniform sampler2D MaskSampler;

layout(std140) uniform GlassData {
    vec4 resolution;
    vec4 tintColor;
    vec4 settings;
    vec4 iceParams;
    vec4 smokeParams;
};

float maskAt(vec2 uv) {
    return texture(MaskSampler, clamp(uv, vec2(0.001), vec2(0.999))).r;
}

void main() {
    vec4 scene = texture(SceneSampler, texCoord);
    float maskValue = maskAt(texCoord);
    if (maskValue < 0.005) {
        fragColor = scene;
        return;
    }

    float edgeSoftness = clamp(settings.z, 0.0, 28.0);
    float filteredMask = maskValue;
    if (edgeSoftness > 0.5) {
        vec2 smoothingRadius = texelSize * edgeSoftness;
        filteredMask = (maskValue * 2.0
                + maskAt(texCoord + vec2(smoothingRadius.x, 0.0))
                + maskAt(texCoord - vec2(smoothingRadius.x, 0.0))
                + maskAt(texCoord + vec2(0.0, smoothingRadius.y))
                + maskAt(texCoord - vec2(0.0, smoothingRadius.y))) / 6.0;
    }
    float maskAA = max(fwidth(filteredMask), 0.006);
    float coverage = smoothstep(0.5 - maskAA, 0.5 + maskAA, filteredMask);
    if (coverage < 0.005) {
        fragColor = scene;
        return;
    }

    vec2 gradientStep = texelSize * max(1.0, edgeSoftness * 0.35);
    float leftMask = maskAt(texCoord - vec2(gradientStep.x, 0.0));
    float rightMask = maskAt(texCoord + vec2(gradientStep.x, 0.0));
    float downMask = maskAt(texCoord - vec2(0.0, gradientStep.y));
    float upMask = maskAt(texCoord + vec2(0.0, gradientStep.y));
    vec2 gradient = vec2(rightMask - leftMask, upMask - downMask);
    float gradientLength = length(gradient);
    vec2 normal = gradientLength > 0.0001 ? gradient / gradientLength : vec2(0.0, 1.0);
    float rim = clamp(gradientLength * 5.0, 0.0, 1.0);

    float time = settings.w;
    float refraction = clamp(iceParams.y, 0.0, 3.0);
    float refractionReach = clamp(iceParams.z, 0.0, 80.0);
    float chromatic = clamp(iceParams.w, 0.0, 1.0);
    float shimmer = clamp(smokeParams.y, 0.0, 1.0);
    float opacity = clamp(smokeParams.z, 0.0, 1.0);
    vec2 wave = vec2(
        sin(texCoord.y * 58.0 + time * 1.7),
        cos(texCoord.x * 51.0 - time * 1.3)
    ) * (shimmer * 0.45) * texelSize;
    vec2 bend = normal * texelSize * (refractionReach * refraction * 0.18 * rim) + wave;
    vec2 blurUV = texCoord + bend;
    if (resolution.w > 0.5) {
        vec2 fromCenter = texCoord - vec2(0.5);
        blurUV = vec2(0.5) + fromCenter * 0.82 + bend;
    }
    blurUV = clamp(blurUV, vec2(0.002), vec2(0.998));

    vec3 glassColor = texture(BlurSampler, blurUV).rgb;
    if (chromatic > 0.001 && gradientLength > 0.001) {
        vec2 fringe = normal * texelSize * (1.0 + refractionReach * 0.08) * chromatic * rim;
        glassColor.r = texture(BlurSampler, clamp(blurUV + fringe, vec2(0.002), vec2(0.998))).r;
        glassColor.b = texture(BlurSampler, clamp(blurUV - fringe, vec2(0.002), vec2(0.998))).b;
    }

    float gray = dot(glassColor, vec3(0.299, 0.587, 0.114));
    glassColor = mix(vec3(gray), glassColor, resolution.z);
    glassColor = mix(glassColor, tintColor.rgb, clamp(settings.x, 0.0, 0.8));
    glassColor *= 1.08;

    float glintWave = max(0.0, sin(texCoord.x * 142.0 + texCoord.y * 37.0 + time * 2.1));
    float glint = pow(glintWave, 14.0) * rim * shimmer * 0.8;
    vec3 rimColor = mix(tintColor.rgb, vec3(1.0), 0.72);
    glassColor += rimColor * rim * clamp(settings.y * 0.35, 0.0, 1.0);
    glassColor += vec3(glint);

    vec3 result = mix(scene.rgb, glassColor, coverage * opacity);
    fragColor = vec4(clamp(result, vec3(0.0), vec3(1.0)), 1.0);
}
