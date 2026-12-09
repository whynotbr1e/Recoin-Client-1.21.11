#version 330

#moj_import <minecraft:dynamictransforms.glsl>

in vec2 localCoord;
flat in vec2 halfSize;
flat in float outerRadius;
flat in float strokeWidth;
flat in vec2 progressRange;
in vec4 vertexColor;

out vec4 fragColor;

const float HALF_PI = 1.5707963;
const float PI = 3.1415927;

float roundedBoxSDF(vec2 p, vec2 size, float r) {
    vec2 q = abs(p) - size + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

float pathPosition(vec2 p, vec2 b, float rc, float arc, float lx, float ly) {
    float ex = b.x - rc;
    float ey = b.y - rc;
    bool cornerX = abs(p.x) > ex;
    bool cornerY = abs(p.y) > ey;
    if (cornerX && cornerY) {
        vec2 c = vec2(sign(p.x) * ex, sign(p.y) * ey);
        float a = atan(p.y - c.y, p.x - c.x);
        if (p.x > 0.0 && p.y < 0.0) return (a + HALF_PI) * rc;
        if (p.x > 0.0) return arc + ly + a * rc;
        if (p.y > 0.0) return 2.0 * arc + ly + lx + (a - HALF_PI) * rc;
        return 3.0 * arc + 2.0 * ly + lx + (a + PI) * rc;
    }
    bool horizontal = cornerY || (!cornerX && b.y - abs(p.y) < b.x - abs(p.x));
    if (horizontal) {
        if (p.y > 0.0) return 2.0 * arc + ly + (ex - p.x);
        return 4.0 * arc + 2.0 * ly + lx + (p.x + ex);
    }
    if (p.x > 0.0) return arc + (p.y + ey);
    return 3.0 * arc + ly + lx + (ey - p.y);
}

void main() {
    float r = min(outerRadius, min(halfSize.x, halfSize.y));
    float outer = roundedBoxSDF(localCoord, halfSize, r);
    float pixel = max(length(vec2(dFdx(localCoord.x), dFdy(localCoord.x))), 0.0001);
    float band = abs(outer + strokeWidth * 0.5) - strokeWidth * 0.5;
    float alpha = 1.0 - smoothstep(-pixel * 0.5, pixel * 0.5, band);

    vec2 b = halfSize - vec2(strokeWidth * 0.5);
    float rc = max(r - strokeWidth * 0.5, 0.0);
    float arc = HALF_PI * rc;
    float lx = 2.0 * (b.x - rc);
    float ly = 2.0 * (b.y - rc);
    float total = 4.0 * arc + 2.0 * lx + 2.0 * ly;
    float s = pathPosition(localCoord, b, rc, arc, lx, ly);
    float fromLength = progressRange.x * total;
    float toLength = progressRange.y * total;
    float fromDistance = progressRange.x <= 0.0 ? 1.0e6 : s - fromLength;
    float toDistance = progressRange.y >= 1.0 ? 1.0e6 : toLength - s;
    float inside = min(fromDistance, toDistance);
    alpha *= clamp(inside / pixel + 0.5, 0.0, 1.0);

    if (alpha <= 0.001) discard;
    fragColor = vec4(vertexColor.rgb, vertexColor.a * alpha) * ColorModulator;
}
