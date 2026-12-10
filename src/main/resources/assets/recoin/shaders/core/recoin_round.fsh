#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec2 localCoord;
flat in vec2 halfSize;
flat in vec4 cornerRadii;
flat in float outlineThickness;
in vec4 vertexColor;

out vec4 fragColor;

float roundedBoxSDF(vec2 center, vec2 size, vec4 radii) {
    float r = (center.x > 0.0) ? ((center.y > 0.0) ? radii.w : radii.y)
                               : ((center.y > 0.0) ? radii.z : radii.x);
    float maxR = min(size.x, size.y);
    r = min(r, maxR);
    vec2 q = abs(center) - size + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

void main() {
    float distance = roundedBoxSDF(localCoord, halfSize, cornerRadii);
    float smoothing = max(length(vec2(dFdx(distance), dFdy(distance))) * 0.75, 0.0001);
    float alpha = 1.0 - smoothstep(-smoothing, smoothing, distance);

#ifdef HUD_SHIMMER
    float beamDistance = abs(dot(localCoord, vec2(0.9044, -0.4267)) - outlineThickness);
    alpha *= 1.0 - smoothstep(0.0, 24.0, beamDistance);
#elif !defined(DARK_TAG)
    if (outlineThickness > 0.0) {
        vec2 innerHalfSize = max(halfSize - vec2(outlineThickness), vec2(0.0));
        vec4 innerRadii = max(cornerRadii - vec4(outlineThickness), vec4(0.0));
        float innerDist = roundedBoxSDF(localCoord, innerHalfSize, innerRadii);
        float innerAlpha = 1.0 - smoothstep(-smoothing, smoothing, innerDist);
        alpha *= (1.0 - innerAlpha);
    }
#endif

    vec4 color = vertexColor * ColorModulator;
#ifdef DARK_TAG
    float border = smoothstep(-0.9 - smoothing, -0.9 + smoothing, distance);
    float beamDistance = abs(dot(localCoord, vec2(0.9044, -0.4267)) - outlineThickness);
    float sheen = 1.0 - smoothstep(0.0, 24.0, beamDistance);
    color.rgb = mix(color.rgb, vec3(1.0), border * 0.07 + sheen * 0.16);
#endif

    if (color.a * alpha <= 0.0005) {
        discard;
    }

    fragColor = vec4(color.rgb, color.a * alpha);
}
