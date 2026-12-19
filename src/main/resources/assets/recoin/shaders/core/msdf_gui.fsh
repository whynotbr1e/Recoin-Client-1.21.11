#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec2 texCoord;
in vec4 charColor;
in float pxRange;
in vec2 quadCoord;

out vec4 fragColor;

float median(float r, float g, float b) {
    return max(min(r, g), min(max(r, g), b));
}

float screenPxRange() {
    vec2 atlasSize = vec2(textureSize(Sampler0, 0));
    float range = pxRange > 0.1 ? pxRange : 4.0;
    vec2 dx = dFdx(texCoord) * atlasSize;
    vec2 dy = dFdy(texCoord) * atlasSize;
    float footprint = max(dot(dx, dx) + dot(dy, dy), 0.000001);
    return max(range * inversesqrt(footprint), 1.0);
}

float coverage(vec2 uv, float range) {
    vec3 msd = texture(Sampler0, uv).rgb;
    float bias = max(0.0, 2.0 - range) * 0.02;
    float sd = median(msd.r, msd.g, msd.b) - 0.5 + bias;
    return smoothstep(-0.5, 0.5, range * sd) * smoothstep(-0.45, -0.15, sd);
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
#ifdef MSDF_GLOW
    vec3 msd = texture(Sampler0, texCoord).rgb;
    float sdf = median(msd.r, msd.g, msd.b);
    float distance = max(0.5 - sdf, 0.0);
    float opacity = exp(-distance * distance / 0.045) * smoothstep(0.0, 0.12, sdf);
#else
    float range = screenPxRange();
    // At range <= 6 the centre sample has zero weight.
    float opacity = range > 6.0 ? coverage(texCoord, range) : float(0.0);
    if (range < 8.0) {
        vec2 dx = dFdx(texCoord);
        vec2 dy = dFdy(texCoord);
        vec2 quadDx = dFdx(quadCoord);
        vec2 quadDy = dFdy(quadCoord);
        vec2 sx = dx * 0.125 + dy * 0.375;
        vec2 sy = dx * -0.375 + dy * 0.125;
        vec2 quadSx = quadDx * 0.125 + quadDy * 0.375;
        vec2 quadSy = quadDx * -0.375 + quadDy * 0.125;
        float filtered = (coverage(insideQuad(sx, quadSx), range)
                + coverage(insideQuad(-sx, -quadSx), range)
                + coverage(insideQuad(sy, quadSy), range)
                + coverage(insideQuad(-sy, -quadSy), range)) * 0.25;
        opacity = mix(filtered, opacity, smoothstep(6.0, 8.0, range));
    }
#endif
    vec4 color = charColor * ColorModulator;

    fragColor = vec4(color.rgb, color.a * opacity);
    if (fragColor.a < 0.004) {
        discard;
    }
}
