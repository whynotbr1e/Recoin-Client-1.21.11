#ifndef PULSE_DEPTH_GLSL
#define PULSE_DEPTH_GLSL

const float PULSE_DEPTH_FAR = 1.0;

float pulse_depth_to_ndc(float deviceDepth) {
    return deviceDepth * 2.0 - 1.0;
}

#endif
