#version 150

in vec2 uv;
in float time;
in vec3 pointer;
out vec4 fragColor;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise21(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash21(i), hash21(i + vec2(1.0, 0.0)), f.x),
               mix(hash21(i + vec2(0.0, 1.0)), hash21(i + 1.0), f.x), f.y);
}

float fbm(vec2 p) {
    float value = 0.0;
    float amplitude = 0.5;
    mat2 rotation = mat2(0.80, -0.60, 0.60, 0.80);
    for (int i = 0; i < 5; i++) {
        value += noise21(p) * amplitude;
        p = rotation * p * 2.03 + 17.17;
        amplitude *= 0.5;
    }
    return value;
}

float softLine(float distanceToLine, float width) {
    return exp(-pow(distanceToLine / width, 2.0));
}

void main() {
    vec2 q = vec2(uv.x, 1.0 - uv.y);
    float aspect = abs(dFdy(uv.y) / max(abs(dFdx(uv.x)), 0.000001));
    vec2 p = (q - 0.5) * vec2(aspect, 1.0);
    vec2 mouse = (pointer.xy - 0.5) * vec2(aspect, 1.0);
    float phase = time * 0.104719755;
    vec2 orbitA = vec2(cos(phase), sin(phase));
    vec2 orbitB = vec2(cos(phase * 2.0 + 2.2), sin(phase * 2.0 + 2.2));

    vec2 fromMouse = p - mouse;
    float mouseInfluence = exp(-dot(fromMouse, fromMouse) * 3.8);
    vec2 fluidPoint = p + mouse * 0.022 - fromMouse * mouseInfluence * 0.055;

    float broadNoise = fbm(fluidPoint * 1.28 + orbitA * 0.21);
    float detailNoise = fbm(fluidPoint * 3.05 - orbitB * 0.13 + 9.4);
    float microNoise = fbm(fluidPoint * 5.80 + orbitA * 0.08 + 21.7);

    vec3 top = vec3(0.002, 0.007, 0.021);
    vec3 bottom = vec3(0.006, 0.022, 0.058);
    vec3 color = mix(bottom, top, smoothstep(0.0, 1.0, q.y));

    vec2 leftLightPosition = vec2(-aspect * 0.46, -0.30) + orbitA * 0.11 - mouse * 0.035;
    vec2 rightLightPosition = vec2(aspect * 0.48, 0.24) + orbitB * 0.09 - mouse * 0.020;
    float leftLight = exp(-dot(p - leftLightPosition, p - leftLightPosition) * 1.45);
    float rightLight = exp(-dot(p - rightLightPosition, p - rightLightPosition) * 1.80);
    color += vec3(0.018, 0.100, 0.310) * leftLight * 0.80;
    color += vec3(0.075, 0.070, 0.275) * rightLight * 0.62;

    float mainFlow = fluidPoint.y + fluidPoint.x * 0.13 + 0.08;
    mainFlow += sin(fluidPoint.x * 1.12 + phase * 2.0) * 0.078;
    mainFlow += sin(fluidPoint.x * 0.41 - phase) * 0.052;
    mainFlow += (broadNoise - 0.5) * 0.155;
    float flowBody = softLine(mainFlow, 0.205);
    float flowEdgeA = softLine(mainFlow + 0.020, 0.038);
    float flowEdgeB = softLine(mainFlow - 0.060, 0.024);
    vec3 blue = vec3(0.424, 0.604, 0.992);
    vec3 violet = vec3(0.549, 0.498, 1.000);
    vec3 flowColor = mix(blue, violet, smoothstep(-aspect * 0.38, aspect * 0.42, p.x));
    color += flowColor * flowBody * (0.040 + detailNoise * 0.045);
    color += flowColor * flowEdgeA * 0.070;
    color += vec3(0.16, 0.38, 0.92) * flowEdgeB * 0.040;

    float lowerFlow = fluidPoint.y + 0.43 - fluidPoint.x * 0.08;
    lowerFlow += sin(fluidPoint.x * 0.78 - phase * 2.0) * 0.068;
    lowerFlow += (detailNoise - 0.5) * 0.105;
    float lowerBody = softLine(lowerFlow, 0.145);
    float lowerCore = softLine(lowerFlow - 0.015, 0.026);
    color += vec3(0.025, 0.095, 0.285) * lowerBody * 0.13;
    color += mix(blue, violet, q.x) * lowerCore * 0.045;

    float upperFlow = fluidPoint.y - 0.40 + fluidPoint.x * 0.06;
    upperFlow += sin(fluidPoint.x * 0.67 + phase) * 0.055;
    upperFlow += (microNoise - 0.5) * 0.080;
    color += vec3(0.040, 0.090, 0.260) * softLine(upperFlow, 0.125) * 0.10;

    float atmosphericBody = smoothstep(0.45, 0.83, broadNoise);
    atmosphericBody *= exp(-dot(p * vec2(0.62, 1.0), p * vec2(0.62, 1.0)) * 1.35);
    color += mix(vec3(0.010, 0.045, 0.140), vec3(0.070, 0.055, 0.210), detailNoise)
           * atmosphericBody * 0.20;

    float rayPattern = 0.5 + 0.5 * sin(p.x * 6.5 + p.y * 2.2 + phase + broadNoise * 2.4);
    float rayMask = pow(rayPattern, 10.0) * smoothstep(0.55, -0.35, p.y);
    rayMask *= exp(-abs(p.x) * 1.25);
    color += vec3(0.030, 0.085, 0.230) * rayMask * 0.035;

    float cursorAura = exp(-dot(fromMouse, fromMouse) * 5.2);
    float cursorCore = exp(-dot(fromMouse, fromMouse) * 24.0);
    color += vec3(0.035, 0.120, 0.340) * cursorAura * 0.16;
    color += flowColor * cursorCore * 0.045;

    float centerDistance = length(p * vec2(0.74, 1.0));
    float interfaceFocus = 1.0 - smoothstep(0.12, 0.52, centerDistance);
    color *= mix(1.0, 0.80, interfaceFocus);

    float vignette = 1.0 - smoothstep(0.22, 1.14, length(p * vec2(0.67, 1.0)));
    color *= 0.66 + vignette * 0.40;
    float grain = hash21(gl_FragCoord.xy + fract(time) * 59.0) - 0.5;
    color += grain / 590.0;
    color = pow(max(color * 0.82, 0.0), vec3(0.94));
    fragColor = vec4(color, 1.0);
}
