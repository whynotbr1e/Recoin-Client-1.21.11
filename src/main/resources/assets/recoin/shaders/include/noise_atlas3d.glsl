#ifndef RECOIN_NOISE_ATLAS3D_GLSL
#define RECOIN_NOISE_ATLAS3D_GLSL

// 26.3 pipelines cannot sample 3D textures. The tiling 64^3 RG8 noise volume (former NoiseVolume:
// R - Perlin fbm, G - Worley fbm) lives in a 2D atlas (NoiseAtlas): slice z is a 66x66 tile, i.e.
// 64x64 voxels plus a 1-texel border copied from the opposite edge, at column z % 8, row z / 8 ->
// 528x528 RG8_UNORM, LINEAR, CLAMP_TO_EDGE, one mip level. noise3d(p) returns exactly what
// texture(sampler3D, p).rg returned with LINEAR filtering and REPEAT on all three axes.

uniform sampler2D NoiseAtlas;

const float NOISE3D_SIZE = 64.0;
const float NOISE3D_TILE = 66.0;
const float NOISE3D_COLUMNS = 8.0;
const float NOISE3D_ATLAS = 528.0;

vec2 noise3d(vec3 p) {
    vec3 t = fract(p);
    vec2 inTile = t.xy * NOISE3D_SIZE + 1.0;
    float z = t.z * NOISE3D_SIZE - 0.5;
    float z0 = floor(z);
    float s0 = mod(z0, NOISE3D_SIZE);
    float s1 = mod(z0 + 1.0, NOISE3D_SIZE);
    vec2 o0 = vec2(mod(s0, NOISE3D_COLUMNS), floor(s0 / NOISE3D_COLUMNS)) * NOISE3D_TILE;
    vec2 o1 = vec2(mod(s1, NOISE3D_COLUMNS), floor(s1 / NOISE3D_COLUMNS)) * NOISE3D_TILE;
    vec2 a = textureLod(NoiseAtlas, (o0 + inTile) / NOISE3D_ATLAS, 0.0).rg;
    vec2 b = textureLod(NoiseAtlas, (o1 + inTile) / NOISE3D_ATLAS, 0.0).rg;
    return mix(a, b, z - z0);
}

#endif
