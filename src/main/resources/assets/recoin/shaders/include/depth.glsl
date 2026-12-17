#ifndef RECOIN_DEPTH_GLSL
#define RECOIN_DEPTH_GLSL

const float RECOIN_DEPTH_FAR = 1.0;

float recoin_depth_to_ndc(float deviceDepth) {
    return deviceDepth * 2.0 - 1.0;
}

#endif
