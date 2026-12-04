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
in vec2 blurDirection;
in vec2 blurStyle;

out vec4 fragColor;

uniform sampler2D Sampler0;

float roundedBoxSDF(vec2 p, vec2 b, vec4 r) {
    r.xy = (p.x > 0.0) ? r.yz : r.xw;
    r.x = (p.y > 0.0) ? r.y : r.x;

    vec2 q = abs(p) - b + r.x;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r.x;
}

vec4 sampleBlur(vec2 uv, vec2 offset) {
    return texture(Sampler0, clamp(uv + offset, vec2(0.001), vec2(0.999)));
}

const float WEIGHTS[13] = float[13](1.0000000, 0.9862071, 0.9459595, 0.8824969, 0.8007374, 0.7066483,
        0.6065307, 0.5063356, 0.4111123, 0.3246525, 0.2493522, 0.1862705, 0.1353353);
const float INVERSE_TOTAL = 0.069045151;

vec4 gaussianBlur(vec2 uv, float radius) {
    float stepPixels = max(0.0, radius / 8.4);
    vec2 direction = normalize(max(abs(blurDirection), vec2(0.0001)) * sign(blurDirection));
    vec2 stepOffset = direction * texelSize * stepPixels;

    vec4 col = sampleBlur(uv, vec2(0.0));
    for (int i = 1; i <= 12; i++) {
        vec2 offset = stepOffset * float(i);
        col += (sampleBlur(uv, offset) + sampleBlur(uv, -offset)) * WEIGHTS[i];
    }

    return col * INVERSE_TOTAL;
}

void main() {
    if (abs(blurDirection.x) + abs(blurDirection.y) > 0.5) {
        vec4 blurredPass = gaussianBlur(texCoord, blurRadius);
        fragColor = vec4(blurredPass.rgb, 1.0);
        return;
    }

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

    vec4 blurred = texture(Sampler0, texCoord);

    float renderOpacity = clamp(blurStyle.y, 0.0, 1.0);
    float tintStrength = clamp(blurStyle.x, 0.0, 1.0);
    bool colorlessBlur = tintColor.r > 0.97 && tintColor.r < 0.99
            && tintColor.g > 0.99 && tintColor.b > 0.99;
    vec3 finalColor = colorlessBlur
            ? blurred.rgb
            : mix(blurred.rgb, tintColor.rgb, tintStrength);

    fragColor = vec4(finalColor, alpha * renderOpacity);
}
