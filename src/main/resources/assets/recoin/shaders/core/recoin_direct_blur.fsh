#version 150

in vec2 fragCoord;
in vec2 pixelCoord;
in vec2 texCoord;
in vec2 rectSize;
in vec4 cornerRadii;
in float guiScale;
in float blurRadius;
in vec2 texelSize;
in vec4 tintColor;
in vec2 resolution;

out vec4 fragColor;

uniform sampler2D Sampler0;

float roundedBoxSDF(vec2 p, vec2 b, vec4 r) {
    r.xy = (p.x > 0.0) ? r.yz : r.xw;
    r.x = (p.y > 0.0) ? r.y : r.x;

    vec2 q = abs(p) - b + r.x;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;
}

vec4 gaussianBlur(vec2 uv, float radius, bool horizontal) {
    vec4 col = vec4(0.0);
    float total = 0.0;

    float sigma = max(radius * 0.5, 0.1);
    float twoSigma2 = 2.0 * sigma * sigma;

    int samples = int(ceil(radius));
    samples = clamp(samples, 1, 10);
    int taps = samples + 1;

    for (int i = -samples; i <= samples; i++) {
        float weight = exp(-float(i * i) / twoSigma2);
        vec2 sampleUV = horizontal
                ? vec2(clamp(uv.x + float(i) * texelSize.x, 0.001, 0.999), uv.y)
                : vec2(uv.x, clamp(uv.y + float(i) * texelSize.y, 0.001, 0.999));
        col += texture(Sampler0, sampleUV) * weight;
        total += weight;
    }

    return col / total;
}

#ifdef BLUR_PREPASS
void main() {
    fragColor = gaussianBlur(texCoord, blurRadius, true);
}
#else
void main() {
    vec2 halfSize = rectSize * 0.5;
    vec2 center = pixelCoord - halfSize;

    float maxRadius = min(halfSize.x, halfSize.y);
    vec4 rRadii = min(cornerRadii, vec4(maxRadius));

    float alpha;
    if (cornerRadii.x < 0.0) {
        float innerRadius = -cornerRadii.x;
        float outerRadius = cornerRadii.y;
        float gapRadians = radians(max(cornerRadii.z, 0.0));
        float radius = length(center);
        float angle = atan(center.y, center.x) + 1.57079632679;
        float sectorCount = cornerRadii.w > 0.0 ? cornerRadii.w : 3.0;
        float sector = 6.28318530718 / sectorCount;
        float localAngle = abs(mod(angle + sector * 0.5, sector) - sector * 0.5);
        float angularLimit = sector * 0.5 - gapRadians * 0.5;
        float corner = 5.0;
        float bandMiddle = (innerRadius + outerRadius) * 0.5;
        float bandHalf = (outerRadius - innerRadius) * 0.5;
        vec2 q = vec2(abs(radius - bandMiddle) - bandHalf + corner, (localAngle - angularLimit) * radius + corner);
        float sectorDist = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - corner;
        alpha = 1.0 - smoothstep(-0.7, 0.7, sectorDist);
    } else {
        float dist = roundedBoxSDF(center, halfSize, rRadii);
        float pixelWidth = length(vec2(dFdx(dist), dFdy(dist)));
        float smoothing = max(pixelWidth * 0.75, 0.0001);
        alpha = 1.0 - smoothstep(-smoothing, smoothing, dist);
    }

    if (alpha < 0.01) {
        discard;
    }

    vec4 blurred = gaussianBlur(texCoord, blurRadius, false);

    bool colorlessBlur = tintColor.r > 0.97 && tintColor.r < 0.99
            && tintColor.g > 0.99 && tintColor.b > 0.99;
    bool neutralBlur = all(greaterThan(tintColor.rgb, vec3(0.99)));
    vec3 finalColor = colorlessBlur
            ? blurred.rgb
            : neutralBlur
                    ? mix(blurred.rgb, vec3(0.0), 0.58)
                    : mix(blurred.rgb, tintColor.rgb, tintColor.a);

    fragColor = vec4(finalColor, alpha);
}
#endif
