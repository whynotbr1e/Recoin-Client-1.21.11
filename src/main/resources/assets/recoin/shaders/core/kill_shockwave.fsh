#version 330

// Adapted from pulse-1.21.4. time = vertexColor.a, color = vertexColor.rgb.

in vec4 vertexColor;
in vec2 texCoord;
out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
               mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

void main() {
    float time = vertexColor.a;
    vec3 baseColor = vertexColor.rgb;

    // целая часть u (шаг 2) — прозрачность из пикера 0..255, дробная — координата квада
    float alphaCode = floor(texCoord.x * 0.5);
    float pickAlpha = alphaCode / 255.0;
    vec2 uv = vec2(texCoord.x - alphaCode * 2.0, texCoord.y);
    vec2 c = uv - 0.5;
    float dist = length(c);
    float angle = atan(c.y, c.x);

    float t = time;
    float eased = 1.0 - pow(1.0 - t, 3.0);

    float ringR = eased * 0.4;
    float ringW = max(0.005, 0.035 * (1.0 - eased));
    float ring = exp(-(dist - ringR) * (dist - ringR) / (ringW * ringW));

    float ring2R = eased * 0.28;
    float ring2W = max(0.003, 0.02 * (1.0 - eased));
    float ring2 = exp(-(dist - ring2R) * (dist - ring2R) / (ring2W * ring2W)) * 0.4;

    float n = noise(vec2(angle * 4.0 + t * 6.0, dist * 25.0 - t * 10.0));
    float energy = ring * (0.6 + n * 0.4) + ring2;

    float flash = exp(-dist * dist / 0.008) * (1.0 - smoothstep(0.0, 0.2, t)) * 3.0;
    energy += flash;

    float rays = pow(max(0.0, sin(angle * 12.0 + t * 5.0)), 8.0);
    float rayMask = exp(-dist * dist / 0.015) * (1.0 - smoothstep(0.0, 0.35, t));
    energy += rays * rayMask * 0.4;

    float fade = smoothstep(1.0, 0.2, t);
    float ringFade = 1.0 - eased * 0.6;
    energy *= ringFade;

    float mask = smoothstep(0.5, 0.44, dist);

    vec3 col = mix(baseColor, vec3(1.0), clamp(flash * 0.3 + ring * 0.15, 0.0, 1.0));

    float a = clamp(energy * fade * mask, 0.0, 1.0);
    if (a < 0.01) discard;
    // pickAlpha — прозрачность из пикера
    fragColor = vec4(col, a * pickAlpha);
}
