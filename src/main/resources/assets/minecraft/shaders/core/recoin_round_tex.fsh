#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec2 texCoord;
in vec2 localCoord;
flat in vec2 halfSize;
flat in float radius;
flat in float blurStrength;
in vec4 vertexColor;

out vec4 fragColor;

float roundedBoxSDF(vec2 center, vec2 size, float r) {
    vec2 q = abs(center) - size + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

void main() {
    vec4 sampled = texture(Sampler0, texCoord);
    if (blurStrength > 0.005) {
        mat2 localGradient = mat2(dFdx(localCoord), dFdy(localCoord));
        mat2 uvGradient = mat2(dFdx(texCoord), dFdy(texCoord)) * inverse(localGradient);
        vec2 center = texCoord - uvGradient * localCoord;
        vec2 extent = abs(uvGradient[0]) * halfSize.x + abs(uvGradient[1]) * halfSize.y;
        vec2 pixel = 1.0 / vec2(textureSize(Sampler0, 0));
        vec2 minUv = center - extent + pixel * 0.5;
        vec2 maxUv = max(minUv, center + extent - pixel * 0.5);
        vec2 spread = pixel * blurStrength * 1.65;
        vec4 soft = vec4(0.0);
        float total = 0.0;
        for (int y = -2; y <= 2; y++) {
            for (int x = -2; x <= 2; x++) {
                float weight = exp(-float(x * x + y * y) * 0.5);
                soft += texture(Sampler0, clamp(texCoord + vec2(x, y) * spread, minUv, maxUv)) * weight;
                total += weight;
            }
        }
        sampled = mix(sampled, soft / total, blurStrength);
    }
    vec4 color = sampled * vertexColor * ColorModulator;
    if (radius > 0.0) {
        float r = min(radius, min(halfSize.x, halfSize.y));
        float distance = roundedBoxSDF(localCoord, halfSize, r);
        float smoothing = max(fwidth(distance), 0.75);
        float mask = 1.0 - smoothstep(-smoothing, smoothing, distance);
        if (color.a * mask <= 0.01) {
            discard;
        }
        fragColor = vec4(color.rgb, color.a * mask);
    } else {
        fragColor = vec4(color.rgb, vertexColor.a * ColorModulator.a);
    }
}
