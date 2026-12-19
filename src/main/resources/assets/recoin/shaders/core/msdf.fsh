#version 150

in vec2 texCoord;
in vec4 charColor;
in float outlineWidth;
in vec4 outColor;
in float pxRange;
in vec2 atlasSize;
in vec2 quadCoord;

out vec4 fragColor;

uniform sampler2D Sampler0;

float median(float r, float g, float b) {
    return max(min(r, g), min(max(r, g), b));
}

float screenPxRange() {
    vec2 dx = dFdx(texCoord) * atlasSize;
    vec2 dy = dFdy(texCoord) * atlasSize;
    float footprint = max(dot(dx, dx) + dot(dy, dy), 0.000001);
    return max(pxRange * inversesqrt(footprint), 1.0);
}

vec2 coverage(vec2 uv, float range) {
    vec3 msd = texture(Sampler0, uv).rgb;
    float bias = max(0.0, 2.0 - range) * 0.02;
    float sd = median(msd.r, msd.g, msd.b) - 0.5 + bias;
    float distance = range * sd;
    vec2 t = smoothstep(vec2(-0.5), vec2(0.5), vec2(distance, distance + outlineWidth));
    t.x *= smoothstep(-0.45, -0.15, sd);
    return t;
}

float insideAxis(float position, float offset) {
    float target = position + offset;
    if (target > 1.0) return (1.0 - position) / offset;
    if (target < 0.0) return -position / offset;
    return 1.0;
}

vec2 insideQuad(vec2 uvOffset, vec2 quadOffset) {
    float scale = min(insideAxis(quadCoord.x, quadOffset.x), insideAxis(quadCoord.y, quadOffset.y));
    return texCoord + uvOffset * clamp(scale, 0.0, 1.0);
}

void main() {
    float range = screenPxRange();
    // At range <= 6 the centre sample has zero weight.
    vec2 alpha = range > 6.0 ? coverage(texCoord, range) : vec2(0.0);
    if (range < 8.0) {
        vec2 dx = dFdx(texCoord);
        vec2 dy = dFdy(texCoord);
        vec2 quadDx = dFdx(quadCoord);
        vec2 quadDy = dFdy(quadCoord);
        vec2 sx = dx * 0.125 + dy * 0.375;
        vec2 sy = dx * -0.375 + dy * 0.125;
        vec2 quadSx = quadDx * 0.125 + quadDy * 0.375;
        vec2 quadSy = quadDx * -0.375 + quadDy * 0.125;
        vec2 filtered = (coverage(insideQuad(sx, quadSx), range)
                + coverage(insideQuad(-sx, -quadSx), range)
                + coverage(insideQuad(sy, quadSy), range)
                + coverage(insideQuad(-sy, -quadSy), range)) * 0.25;
        alpha = mix(filtered, alpha, smoothstep(6.0, 8.0, range));
    }
    float opacity = alpha.x;

    if (outlineWidth > 0.0) {
        float outlineOpacity = alpha.y;

        vec4 fill = vec4(charColor.rgb, charColor.a * opacity);
        vec4 outline = vec4(outColor.rgb, outColor.a * max(0.0, outlineOpacity - opacity));

        fragColor = fill + outline * (1.0 - fill.a);
    } else {
        fragColor = vec4(charColor.rgb, charColor.a * opacity);
    }

    if (fragColor.a < 0.004) {
        discard;
    }
}
