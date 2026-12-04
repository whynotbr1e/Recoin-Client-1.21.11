#version 150

#ifdef PLAYER_GLASS
#moj_import <minecraft:recoin_player_effect.glsl>
#endif

layout(std140) uniform SkyData {
    vec4 screen;
    vec4 camera;
    vec4 fog;
    vec4 tint;
    vec4 atmosphere;
    vec4 atmosphere2;
};

in vec3 skyDirection;
out vec4 fragColor;

const float PI = 3.14159265359;
const float TAU = 6.28318530718;

float hash21(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

float hash31(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float recoinNoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash31(i), hash31(i + vec3(1,0,0)), f.x),
                   mix(hash31(i + vec3(0,1,0)), hash31(i + vec3(1,1,0)), f.x), f.y),
               mix(mix(hash31(i + vec3(0,0,1)), hash31(i + vec3(1,0,1)), f.x),
                   mix(hash31(i + vec3(0,1,1)), hash31(i + vec3(1,1,1)), f.x), f.y), f.z);
}

float fbm3(vec3 p) {
    float value = 0.0;
    float amplitude = 0.52;
    for (int i = 0; i < 5; i++) {
        value += recoinNoise3(p) * amplitude;
        p = p * 2.03 + vec3(3.17, 1.91, 4.73);
        amplitude *= 0.49;
    }
    return value;
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash21(i), hash21(i + vec2(1.0, 0.0)), f.x),
               mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    float value = 0.0;
    float amplitude = 0.5;
    mat2 rotation = mat2(1.58, 1.18, -1.18, 1.58);
    for (int i = 0; i < 6; i++) {
        value += noise(p) * amplitude;
        p = rotation * p;
        amplitude *= 0.5;
    }
    return value;
}

vec3 viewDirection(vec2 screenUv) {
    vec2 p = screenUv * 2.0 - 1.0;
    float aspect = screen.x / max(screen.y, 1.0);
    float tanV = tan(radians(70.0) * 0.5);
    vec3 direction = normalize(vec3(p.x * tanV * aspect, p.y * tanV, 1.0));
    float yaw = radians(-camera.x);
    float pitch = radians(camera.y);
    float cx = cos(pitch), sx = sin(pitch);
    float cy = cos(yaw), sy = sin(yaw);
    mat3 rotX = mat3(1.0, 0.0, 0.0,
                     0.0, cx, sx,
                     0.0, -sx, cx);
    mat3 rotY = mat3(cy, 0.0, sy,
                     0.0, 1.0, 0.0,
                     -sy, 0.0, cy);
    return normalize(rotY * rotX * direction);
}

vec2 sphericalUv(vec3 direction) {
    return vec2(atan(direction.z, direction.x) / TAU + 0.5,
                asin(clamp(direction.y, -1.0, 1.0)) / PI + 0.5);
}

float starField(vec2 p, float density, float threshold) {
    vec2 grid = p * density;
    vec2 cell = floor(grid);
    vec2 local = fract(grid) - 0.5;
    float seed = hash21(cell);
    vec2 offset = vec2(hash21(cell + 2.13), hash21(cell + 8.71)) - 0.5;
    float core = smoothstep(0.055, 0.0, length(local - offset * 0.55));
    float twinkle = 0.72 + 0.28 * sin(screen.z * 1.25 + seed * 38.0);
    return core * step(threshold, seed) * twinkle;
}

float directionStars(vec3 direction, float density, float threshold) {
    vec3 grid = direction * density;
    vec3 cell = floor(grid);
    vec3 local = fract(grid) - 0.5;
    float seed = hash31(cell + 19.73);
    vec3 offset = vec3(hash31(cell + 2.13), hash31(cell + 8.71), hash31(cell + 15.37)) - 0.5;
    float core = smoothstep(0.075, 0.0, length(local - offset * 0.54));
    float twinkle = 0.72 + 0.28 * sin(screen.z * 1.25 + seed * 38.0);
    return core * step(threshold, seed) * twinkle;
}

vec2 wrappedDelta(vec2 point, vec2 center) {
    vec2 delta = point - center;
    delta.x = fract(delta.x + 0.5) - 0.5;
    delta.x *= 1.85;
    return delta;
}

vec3 deepStarfield(vec3 direction) {
    vec3 color = vec3(0.0012, 0.0016, 0.0042);
    vec3 galacticNormal = normalize(vec3(0.32, 0.86, -0.40));
    float band = exp(-pow(dot(direction, galacticNormal) / 0.24, 2.0));
    float dust = fbm3(direction * 6.0 + 3.1);
    float lanes = smoothstep(0.48, 0.70, fbm3(direction * 11.0 + 9.4));
    color += band * mix(vec3(0.030, 0.026, 0.040), vec3(0.11, 0.085, 0.07), dust) * (1.0 - lanes * 0.75);
    color += directionStars(direction, 150.0, 0.972) * vec3(0.70, 0.80, 1.0) * 0.8;
    color += directionStars(direction, 70.0, 0.985) * vec3(1.0, 0.86, 0.70) * 1.4;
    color += directionStars(direction, 260.0, 0.962) * band * vec3(0.8, 0.85, 1.0) * 0.5;
    return color;
}

vec3 diskEmission(vec3 hit, vec3 rayDir, float time) {
    float r = length(hit.xz);
    float phi = atan(hit.z, hit.x);
    float omega = 2.6 / pow(r, 1.5);
    float swirl = phi + time * omega;
    float rings = fbm(vec2(log(r) * 9.0, swirl * 2.2));
    float clumps = fbm(vec2(log(r) * 22.0 + 4.0, swirl * 5.0 - 1.3));
    float density = (0.45 + 0.75 * rings) * (0.65 + 0.55 * clumps);
    float temperature = pow(3.0 / r, 0.75);
    vec3 cool = vec3(1.0, 0.32, 0.08);
    vec3 warm = vec3(1.0, 0.68, 0.36);
    vec3 hot = vec3(0.92, 0.95, 1.0);
    vec3 color = mix(cool, warm, smoothstep(0.35, 0.7, temperature));
    color = mix(color, hot, smoothstep(0.7, 1.0, temperature));
    vec3 orbit = normalize(vec3(-hit.z, 0.0, hit.x));
    float speed = clamp(sqrt(0.5 / max(r - 1.0, 0.3)), 0.0, 0.6);
    float g = 1.0 / max(0.35, 1.0 - speed * dot(orbit, -normalize(rayDir)));
    float beaming = g * g * g;
    color = mix(color, color * vec3(0.75, 0.9, 1.25), clamp(g - 1.0, 0.0, 1.0));
    float edges = smoothstep(2.6, 3.4, r) * (1.0 - smoothstep(10.0, 15.0, r));
    return color * density * edges * temperature * temperature * beaming * 2.4;
}

vec3 blackHole(vec3 direction) {
    vec3 forward = normalize(vec3(0.62, 0.30, -0.72));
    vec3 right = normalize(cross(vec3(0.0, 1.0, 0.0), forward));
    vec3 up = cross(forward, right);
    vec3 local = vec3(dot(direction, right), dot(direction, up), dot(direction, forward));
    float time = screen.z * 0.35;
    const float CAMERA_DISTANCE = 42.0;

    if (local.z < 0.90) {
        float angle = acos(clamp(local.z, -1.0, 1.0));
        float b = CAMERA_DISTANCE * sin(angle);
        float bend = 2.0 / max(b, 1.0);
        vec3 away = normalize(direction - forward * local.z);
        return deepStarfield(normalize(direction * cos(bend) - away * sin(bend) * step(0.0, local.z)));
    }

    vec3 camPos = vec3(0.0, 3.2, -CAMERA_DISTANCE);
    vec3 camF = normalize(-camPos);
    vec3 camR = normalize(cross(vec3(0.0, 1.0, 0.0), camF));
    vec3 camU = cross(camF, camR);
    vec2 slope = local.xy / local.z;
    vec3 pos = camPos;
    vec3 vel = normalize(camF + camR * slope.x + camU * slope.y);
    vec3 hc = cross(pos, vel);
    float h2 = dot(hc, hc);

    vec3 color = vec3(0.0);
    float transmittance = 1.0;
    bool captured = false;
    for (int i = 0; i < 140; i++) {
        float r2 = dot(pos, pos);
        float r = sqrt(r2);
        if (r < 1.0) { captured = true; break; }
        if (r > CAMERA_DISTANCE + 6.0 && dot(pos, vel) > 0.0) break;
        float dt = clamp(0.07 * r, 0.015, 2.0);
        vec3 previous = pos;
        vel += -1.5 * h2 * pos / (r2 * r2 * r) * dt;
        pos += vel * dt;
        if (previous.y * pos.y < 0.0) {
            vec3 hit = mix(previous, pos, previous.y / (previous.y - pos.y));
            float hr = length(hit.xz);
            if (hr > 2.6 && hr < 15.0) {
                vec3 emission = diskEmission(hit, vel, time);
                float opacity = clamp(dot(emission, vec3(0.3333)) * 1.6, 0.0, 0.92);
                color += transmittance * emission;
                transmittance *= 1.0 - opacity;
                if (transmittance < 0.02) break;
            }
        }
    }
    if (!captured && transmittance > 0.02) {
        vec3 out_ = normalize(vel);
        vec3 worldOut = normalize(right * dot(out_, camR) + up * dot(out_, camU) + forward * dot(out_, camF));
        color += transmittance * deepStarfield(worldOut);
    }
    float blend = smoothstep(0.90, 0.915, local.z);
    if (blend < 1.0) {
        float angle = acos(clamp(local.z, -1.0, 1.0));
        float bend = 2.0 / max(CAMERA_DISTANCE * sin(angle), 1.0);
        vec3 away = normalize(direction - forward * local.z);
        color = mix(deepStarfield(normalize(direction * cos(bend) - away * sin(bend))), color, blend);
    }
    return color;
}

vec3 aurora(vec2 skyUv, vec3 direction) {
    float longitude = atan(direction.z, direction.x);
    float latitude = asin(clamp(direction.y, -1.0, 1.0));
    vec2 p = vec2(longitude, latitude * 2.25);
    float time = screen.z * 0.07;
    float baseStars = directionStars(direction, 92.0, 0.958);
    vec3 color = mix(vec3(0.003, 0.009, 0.035), vec3(0.01, 0.035, 0.075), max(direction.y, 0.0));
    color += baseStars * vec3(0.72, 0.86, 1.0);

    float directionalNoise = fbm3(direction * 2.4 + vec3(0.0, time * 0.18, 0.0));
    float waveA = sin(p.x * 2.0 + time + directionalNoise * 5.0);
    float waveB = sin(p.x * 4.0 - time * 0.7 + directionalNoise * 3.4);
    float curtainCenter = 0.28 + waveA * 0.12 + waveB * 0.055;
    float curtain = exp(-pow((p.y - curtainCenter) / 0.34, 2.0));
    float folds = pow(0.35 + 0.65 * abs(sin(p.x * 9.0 + directionalNoise * 5.5)), 2.2);
    float wisps = fbm3(direction * 4.3 + vec3(time * 0.11, -time * 0.05, 0.0));
    float altitudeMask = smoothstep(-0.12, 0.16, direction.y) * smoothstep(0.92, 0.15, direction.y);
    float intensity = curtain * (0.32 + folds * 0.95) * (0.5 + wisps * 0.7) * altitudeMask;

    vec3 auroraColor = mix(vec3(0.02, 1.35, 0.62), vec3(0.36, 0.28, 1.55),
                           0.5 + 0.5 * sin(p.x * 2.0 + time));
    color += auroraColor * intensity;
    color += vec3(0.16, 0.85, 1.0) * exp(-pow((p.y - curtainCenter + 0.18) / 0.62, 2.0)) * 0.11;
    return color;
}

vec3 nebula(vec2 skyUv, vec3 direction) {
    vec3 p = direction * 4.8;
    float n = fbm3(p * 1.35 + vec3(screen.z * 0.005, 0.0, 0.0));
    float veins = pow(max(0.0, 1.0 - abs(fbm3(p * 2.2 + 6.0) - 0.52) * 3.5), 2.2);
    vec3 color = mix(vec3(0.008, 0.004, 0.042), vec3(0.48, 0.035, 0.64), n);
    color += veins * vec3(0.06, 0.38, 0.9);
    color += directionStars(direction, 88.0, 0.96) * vec3(0.92, 0.82, 1.0);
    return color;
}

vec3 deepSpace(vec2 skyUv, vec3 direction) {
    vec2 p = vec2(skyUv.x * TAU, (skyUv.y - 0.5) * PI);
    float band = exp(-pow((p.y + 0.15 * sin(p.x * 2.0)) / 0.22, 2.0));
    float dust = fbm3(direction * 5.2);
    vec3 color = vec3(0.0015, 0.006, 0.021);
    color += band * dust * vec3(0.018, 0.26, 0.42);
    color += directionStars(direction, 108.0, 0.965) * vec3(0.7, 0.92, 1.0);
    return color;
}

vec3 ambientPlane(vec2 p, float time, int mode) {
    p *= 5.2;
    float n = fbm(p * 0.62 + vec2(time * 0.035, -time * 0.024));
    float d = fbm(p * 1.48 + vec2(-time * 0.021, time * 0.029) + n * 1.7);
    if (mode == 7) {
        float folds = pow(max(0.0, sin((p.x * 0.7 + p.y * 0.45 + d * 3.2) * 3.9 + time * 0.2)), 2.2);
        float sunset = smoothstep(-1.2, 1.1, p.y);
        vec3 lower = vec3(0.40, 0.14, 0.10);
        vec3 upper = vec3(0.12, 0.30, 0.57);
        return mix(lower, upper, sunset) + mix(vec3(1.0, 0.38, 0.13), vec3(0.88, 0.91, 1.08), sunset)
                * smoothstep(0.2, 0.88, n + d * 0.45) + folds * 0.18;
    }
    float shardA = pow(max(0.0, 1.0 - abs(sin((p.x + p.y * 0.38 + n * 2.2) * 2.8))), 5.0);
    float shardB = pow(max(0.0, 1.0 - abs(sin((p.x * 0.44 - p.y + d * 2.8) * 3.6))), 6.0);
    return vec3(0.07, 0.15, 0.30) + vec3(0.65, 0.94, 1.25) * (shardA + shardB * 0.8 + n * 0.22);
}

vec3 ambientSky(vec3 direction, int mode) {
    vec3 d = normalize(direction);
    vec3 w = pow(max(abs(d), vec3(0.001)), vec3(4.0));
    w /= w.x + w.y + w.z;
    float t = screen.z * 0.18;
    vec3 color = ambientPlane(d.yz, t, mode) * w.x
               + ambientPlane(d.xz + 2.7, t, mode) * w.y
               + ambientPlane(d.xy + 5.4, t, mode) * w.z;
    color += directionStars(direction, 96.0, 0.968) * vec3(0.75, 0.88, 1.0);
    return color;
}

vec3 stardustAtmosphere(vec3 direction) {
    float windAngle = radians(atmosphere.y);
    vec2 wind = vec2(cos(windAngle), sin(windAngle));
    float horizon = pow(clamp(1.0 - abs(direction.y) * 1.12, 0.0, 1.0), 1.36);
    float lowSky = clamp(1.0 - direction.y * 2.2, 0.0, 1.0);
    vec3 deepBlue = tint.rgb * vec3(0.50, 0.58, 0.86) + vec3(0.012, 0.016, 0.030);
    vec3 fogBlue = tint.rgb * vec3(0.78, 0.84, 1.05) + vec3(0.018, 0.018, 0.030);
    vec3 color = mix(deepBlue, fogBlue, smoothstep(0.0, 0.70, horizon));
    color = mix(color, vec3(0.68, 0.56, 0.84), horizon * 0.32);
    color = mix(color, vec3(0.98, 0.62, 0.72), horizon * lowSky * 0.48);
    float lift = atmosphere2.x;
    color = mix(color, tint.rgb * vec3(0.92, 1.02, 1.18), lift * horizon);
    float drift = screen.z * (0.020 + atmosphere.x * 0.060);
    vec2 p = sphericalUv(direction) * 22.0;
    float ribbon = sin(dot(p, wind) * 1.8 - drift * 3.4 + fbm(p * 0.34) * 4.0);
    ribbon = pow(max(0.0, ribbon), 6.0) * atmosphere.x * smoothstep(-0.2, 0.55, direction.y);
    color += ribbon * mix(tint.rgb, vec3(0.82, 0.93, 1.0), 0.70) * 0.22;
    float fogPower = clamp(atmosphere.z * 7.2 * (0.18 + horizon * 0.74 + lowSky * 0.16), 0.0, 1.0);
    color = mix(color, fog.rgb, fogPower * (0.55 + atmosphere.w * 0.35));
    color += directionStars(direction, 96.0, 0.968) * vec3(0.75, 0.88, 1.0) * (1.0 - fogPower);
    return color;
}

const float EARTH_RADIUS = 6360e3;
const float ATMO_RADIUS = 6420e3;
const vec3 RAYLEIGH = vec3(5.5e-6, 13.0e-6, 22.4e-6);
const float MIE = 21e-6;

vec2 raySphere(vec3 origin, vec3 dir, float radius) {
    float b = dot(origin, dir);
    float c = dot(origin, origin) - radius * radius;
    float d = b * b - c;
    if (d < 0.0) return vec2(1e9, -1e9);
    d = sqrt(d);
    return vec2(-b - d, -b + d);
}

vec3 scatterSky(vec3 dir, vec3 sun) {
    vec3 origin = vec3(0.0, EARTH_RADIUS + 400.0, 0.0);
    vec2 hit = raySphere(origin, dir, ATMO_RADIUS);
    float len = hit.y;
    vec2 ground = raySphere(origin, dir, EARTH_RADIUS);
    if (ground.x > 0.0) len = min(len, ground.x);
    float stepLen = len / 12.0;
    vec3 sumR = vec3(0.0);
    vec3 sumM = vec3(0.0);
    float depthR = 0.0;
    float depthM = 0.0;
    for (int i = 0; i < 12; i++) {
        vec3 p = origin + dir * (stepLen * (float(i) + 0.5));
        float height = length(p) - EARTH_RADIUS;
        float hr = exp(-height / 8000.0) * stepLen;
        float hm = exp(-height / 1200.0) * stepLen;
        depthR += hr;
        depthM += hm;
        float lightLen = raySphere(p, sun, ATMO_RADIUS).y / 6.0;
        float lightR = 0.0;
        float lightM = 0.0;
        bool lit = true;
        for (int j = 0; j < 6; j++) {
            vec3 q = p + sun * (lightLen * (float(j) + 0.5));
            float h = length(q) - EARTH_RADIUS;
            if (h < 0.0) { lit = false; break; }
            lightR += exp(-h / 8000.0) * lightLen;
            lightM += exp(-h / 1200.0) * lightLen;
        }
        if (!lit) continue;
        vec3 tau = RAYLEIGH * (depthR + lightR) + MIE * 1.1 * (depthM + lightM);
        vec3 attenuation = exp(-tau);
        sumR += hr * attenuation;
        sumM += hm * attenuation;
    }
    float mu = dot(dir, sun);
    float phaseR = 3.0 / (16.0 * PI) * (1.0 + mu * mu);
    float g = 0.76;
    float phaseM = 3.0 / (8.0 * PI) * ((1.0 - g * g) * (1.0 + mu * mu))
            / ((2.0 + g * g) * pow(1.0 + g * g - 2.0 * g * mu, 1.5));
    return 22.0 * (sumR * RAYLEIGH * phaseR + sumM * MIE * phaseM);
}

vec3 horizonSky(vec3 direction) {
    float sunAzimuth = 0.9 + screen.z * 0.0015;
    float sunElevation = 0.045 + 0.03 * sin(screen.z * 0.004);
    vec3 sun = normalize(vec3(cos(sunAzimuth) * cos(sunElevation), sin(sunElevation),
            sin(sunAzimuth) * cos(sunElevation)));
    vec3 dir = direction;
    dir.y = max(dir.y, -0.02);
    dir = normalize(dir);
    vec3 color = scatterSky(dir, sun);

    float sunDot = dot(direction, sun);
    float disc = smoothstep(0.99955, 0.99975, sunDot);
    color += disc * vec3(18.0, 13.0, 8.5) * (0.6 + 0.4 * smoothstep(0.99975, 0.99995, sunDot));

    if (direction.y > 0.01) {
        vec2 uv = direction.xz / (direction.y + 0.08) * 1.6 + vec2(screen.z * 0.006, screen.z * 0.002);
        float shape = fbm(uv * 0.7);
        float detail = fbm(uv * 2.4 + shape * 1.5);
        float coverage = smoothstep(0.48, 0.78, shape * 0.7 + detail * 0.38);
        float thickness = smoothstep(0.55, 0.95, shape * 0.6 + detail * 0.5);
        float toward = pow(max(dot(normalize(vec3(direction.x, 0.0, direction.z)),
                normalize(vec3(sun.x, 0.0, sun.z))), 0.0), 3.0);
        vec3 sunLit = mix(vec3(1.0, 0.45, 0.22), vec3(1.0, 0.78, 0.58), toward) * (0.55 + 0.9 * toward);
        vec3 shadowSide = color * 0.55 + vec3(0.09, 0.07, 0.12);
        vec3 cloud = mix(sunLit, shadowSide, thickness * 0.75);
        float fade = smoothstep(0.01, 0.16, direction.y);
        color = mix(color, cloud, coverage * fade * 0.9);
    }

    float darkness = 1.0 - smoothstep(0.02, 0.25, dot(color, vec3(0.3333)));
    color += directionStars(direction, 120.0, 0.972) * vec3(0.8, 0.88, 1.0) * darkness
            * smoothstep(0.05, 0.4, direction.y);
    return color;
}

vec3 crimson(vec2 skyUv, vec3 direction);
vec3 cosmicNebula(vec2 skyUv, vec3 direction);

vec3 crimson(vec2 skyUv, vec3 direction) {
    float clouds = fbm3(direction * 5.4 + vec3(screen.z * 0.007, 0.0, 0.0));
    vec2 sunDelta = wrappedDelta(skyUv, vec2(0.72, 0.62));
    float flare = exp(-length(sunDelta) * 11.0);
    vec3 color = mix(vec3(0.018, 0.001, 0.006), vec3(0.58, 0.018, 0.03), clouds) * 0.78;
    color += flare * vec3(1.7, 0.22, 0.045);
    color += directionStars(direction, 82.0, 0.966) * vec3(1.0, 0.48, 0.4);
    return color;
}

vec3 cosmicNebula(vec2 skyUv, vec3 direction) {
    vec3 drift = vec3(screen.z * 0.0035, -screen.z * 0.0018, screen.z * 0.0012);
    float broad = fbm3(direction * 3.15 + drift);
    float detail = fbm3(direction * 8.6 - drift * 1.7);
    float filament = pow(max(0.0, 1.0 - abs(detail - 0.50) * 4.6), 2.8);
    float voids = smoothstep(0.22, 0.72, broad);
    vec3 cold = vec3(0.006, 0.018, 0.085);
    vec3 violet = vec3(0.34, 0.035, 0.72);
    vec3 cyan = vec3(0.02, 0.62, 0.92);
    vec3 color = mix(cold, violet, voids * 0.82);
    color += cyan * filament * (0.22 + broad * 0.82);
    color += vec3(0.95, 0.55, 1.0) * pow(filament, 3.0) * 0.52;
    color += directionStars(direction, 102.0, 0.965) * vec3(0.76, 0.9, 1.0);
    return color;
}

vec3 realisticNebula(vec3 direction) {
    vec3 drift = vec3(screen.z * 0.00022, -screen.z * 0.00009, screen.z * 0.00013);
    vec3 p = direction * 3.05;
    float domainA = fbm3(p * 0.92 + vec3(2.7, 7.1, 4.3) + drift);
    float domainB = fbm3(p * 1.85 + vec3(domainA * 2.4, -domainA * 1.7, domainA * 1.25));
    vec3 warped = p + vec3(domainB - 0.5, domainA - 0.5, domainB - domainA) * 1.65;
    float gas = fbm3(warped * 1.38 - drift * 0.7);
    float fine = fbm3(warped * 4.9 + vec3(9.2, 3.8, 12.6));
    float cloud = smoothstep(0.35, 0.76, gas * 0.76 + domainA * 0.24);
    float denseCloud = smoothstep(0.57, 0.86, gas * 0.68 + fine * 0.32);
    float laneNoise = fbm3(warped * 2.25 + vec3(18.4, 5.6, 1.9));
    float dustLane = smoothstep(0.50, 0.72, laneNoise) * smoothstep(0.32, 0.66, cloud);
    float shellNoise = fbm3(warped * 7.5 + vec3(domainA * 3.7));
    float ionFront = pow(max(0.0, 1.0 - abs(shellNoise - 0.51) * 6.2), 3.4) * cloud;

    vec3 color = vec3(0.0012, 0.0021, 0.0075);
    color += vec3(0.055, 0.012, 0.075) * cloud * 0.72;
    color += vec3(0.72, 0.075, 0.16) * denseCloud * 0.92;
    color += vec3(1.05, 0.31, 0.24) * denseCloud * denseCloud * 0.38;
    color += vec3(0.08, 0.48, 0.82) * ionFront * 0.64;
    color += vec3(0.62, 0.82, 1.10) * pow(ionFront, 2.3) * 0.28;
    color *= 1.0 - dustLane * 0.82;
    color += vec3(0.015, 0.006, 0.012) * dustLane;

    float fineStars = directionStars(direction, 126.0, 0.972);
    float brightStars = directionStars(direction, 63.0, 0.982);
    color += fineStars * vec3(0.68, 0.79, 1.0) * 0.72;
    color += brightStars * vec3(1.0, 0.82, 0.62) * 1.35;
    return color;
}

vec3 synthwaveSky(vec3 direction) {
    float time = screen.z;
    float h = direction.y;
    vec3 top = vec3(0.025, 0.008, 0.09);
    vec3 mid = vec3(0.36, 0.045, 0.42);
    vec3 low = vec3(1.15, 0.30, 0.32);
    vec3 color = mix(low, mid, smoothstep(0.0, 0.22, h));
    color = mix(color, top, smoothstep(0.18, 0.78, h));
    color += directionStars(direction, 110.0, 0.974) * vec3(0.95, 0.82, 1.0) * smoothstep(0.18, 0.5, h);

    vec3 sunDir = normalize(vec3(0.0, 0.26, -1.0));
    float sunRadius = 0.21;
    float sunAngle = acos(clamp(dot(direction, sunDir), -1.0, 1.0));
    float sunLocal = (h - sunDir.y) / sunRadius;
    vec3 sunColor = mix(vec3(1.5, 0.22, 0.62), vec3(1.6, 1.0, 0.28), smoothstep(-0.9, 0.8, sunLocal));
    float disc = 1.0 - smoothstep(sunRadius - 0.004, sunRadius, sunAngle);
    float gap = clamp(-sunLocal * 0.75, 0.0, 0.62);
    float stripe = sunLocal < 0.0 ? step(gap, fract(sunLocal * 7.0 + time * 0.15)) : 1.0;
    color = mix(color, sunColor, disc * stripe);
    color += sunColor * exp(-sunAngle * 6.5) * 0.32;

    float azimuth = atan(direction.z, direction.x);
    float peaks = 1.0 - abs(noise(vec2(azimuth * 9.0, 1.7)) * 2.0 - 1.0);
    float ridge = 0.008 + 0.06 * peaks * peaks * (0.45 + 0.55 * fbm(vec2(azimuth * 3.2, 4.1)));
    if (h > -0.002 && h < ridge) {
        float rim = smoothstep(0.006, 0.0, ridge - h);
        color = vec3(0.045, 0.004, 0.08) + vec3(1.2, 0.25, 1.1) * rim * 0.9;
    }

    if (h < 0.0) {
        vec2 plane = direction.xz / max(-h, 0.015);
        plane.y += time * 1.6;
        vec2 cellUv = plane * 0.5;
        vec2 lines = abs(fract(cellUv) - 0.5);
        vec2 width = fwidth(cellUv) * 1.4 + 0.02;
        float grid = max(1.0 - smoothstep(0.0, width.x, lines.x), 1.0 - smoothstep(0.0, width.y, lines.y));
        float fade = exp(-length(direction.xz / max(-h, 0.015)) * 0.035);
        color = vec3(0.025, 0.0, 0.055) + vec3(1.15, 0.18, 1.0) * grid * fade * 1.5;
        color += low * exp(h * 28.0) * 0.55;
    }
    return color;
}

vec3 gasGiantSky(vec3 direction) {
    float time = screen.z;
    vec3 color = deepStarfield(direction) * 1.25;
    vec3 sunDir = normalize(vec3(0.85, 0.28, 0.25));
    vec3 center = normalize(vec3(-0.55, 0.36, -0.75)) * 3.0;
    float radius = 3.0 * sin(0.36);
    vec3 ringNormal = normalize(vec3(0.28, 1.0, 0.32));

    float b = dot(-center, direction);
    float c = dot(center, center) - radius * radius;
    float disc = b * b - c;
    float planetT = disc > 0.0 ? -b - sqrt(disc) : -1.0;

    float denom = dot(direction, ringNormal);
    float ringT = abs(denom) > 0.0001 ? dot(center, ringNormal) / denom : -1.0;
    float ringR = length(direction * ringT - center) / radius;
    float ringAlpha = 0.0;
    vec3 ringColor = vec3(0.0);
    if (ringT > 0.0 && ringR > 1.32 && ringR < 2.4) {
        float bands = 0.55 + 0.45 * sin(ringR * 46.0) * (0.6 + 0.4 * noise(vec2(ringR * 28.0, 2.0)));
        float gapMask = 1.0 - exp(-pow((ringR - 1.86) / 0.035, 2.0)) * 0.9;
        float edge = smoothstep(1.32, 1.42, ringR) * (1.0 - smoothstep(2.25, 2.4, ringR));
        ringAlpha = bands * gapMask * edge * 0.85;
        ringColor = mix(vec3(0.62, 0.52, 0.42), vec3(0.95, 0.86, 0.72), bands) * (0.35 + 0.85 * max(dot(ringNormal, sunDir), 0.15));
    }

    if (planetT > 0.0) {
        vec3 normal = (direction * planetT - center) / radius;
        float latitude = dot(normal, ringNormal);
        vec3 east = normalize(cross(ringNormal, vec3(0.0, 0.0, 1.0)));
        float longitude = atan(dot(normal, cross(ringNormal, east)), dot(normal, east));
        float swirl = fbm(vec2(latitude * 7.0, longitude * 1.5 + time * 0.01));
        float bands = sin(latitude * 24.0 + swirl * 4.5 + time * 0.03);
        vec3 bandColor = mix(vec3(0.62, 0.38, 0.22), vec3(0.96, 0.84, 0.62), 0.5 + 0.5 * bands);
        bandColor = mix(bandColor, vec3(0.45, 0.25, 0.18), smoothstep(0.62, 0.8, swirl) * 0.6);
        float stormDist = length(vec2(latitude + 0.32, (longitude - 0.6) * 0.45));
        bandColor = mix(bandColor, vec3(0.85, 0.32, 0.18), smoothstep(0.12, 0.06, stormDist));
        float light = smoothstep(-0.08, 0.35, dot(normal, sunDir));
        float rim = pow(1.0 - max(dot(normal, -direction), 0.0), 3.0);
        color = bandColor * (0.03 + light * 1.05) + vec3(0.45, 0.6, 1.0) * rim * light * 0.5;
        if (ringT > 0.0 && ringT < planetT) color = mix(color, ringColor, ringAlpha);
    } else {
        color = mix(color, ringColor, ringAlpha);
    }
    return color;
}

vec3 riftSky(vec3 direction) {
    float time = screen.z;
    vec3 riftNormal = normalize(vec3(0.35, 0.28, 0.9));
    vec3 u = normalize(cross(riftNormal, vec3(0.0, 1.0, 0.0)));
    vec3 v = cross(riftNormal, u);
    float along = atan(dot(direction, v), dot(direction, u));
    float across = dot(direction, riftNormal);
    float wobble = (fbm(vec2(along * 2.4, time * 0.04)) - 0.5) * 0.2;
    float d = abs(across - wobble);
    float width = 0.008 + 0.05 * smoothstep(0.35, 0.8, fbm(vec2(along * 4.5 + 3.0, time * 0.06)));
    float core = exp(-pow(d / width, 2.0));
    float glow = exp(-d * 8.5);
    float energy = fbm(vec2(along * 13.0 - time * 0.55, d * 38.0 + time * 0.2));
    float shards = pow(max(0.0, 1.0 - abs(sin(along * 36.0 + energy * 6.0))), 14.0) * exp(-d * 6.0);
    vec3 color = vec3(0.004, 0.003, 0.012);
    color += directionStars(direction, 120.0, 0.97) * vec3(0.7, 0.75, 1.0) * (0.35 + 0.65 * smoothstep(0.0, 0.3, d));
    color += vec3(0.42, 0.16, 1.0) * glow * (0.3 + energy * 0.6);
    color += vec3(0.75, 0.5, 1.2) * shards * 0.45;
    color += vec3(1.1, 0.95, 1.3) * core * (1.6 + energy);
    return color;
}

vec3 bloodMoonSky(vec3 direction) {
    float time = screen.z;
    float h = direction.y;
    vec3 color = mix(vec3(0.17, 0.012, 0.01), vec3(0.012, 0.002, 0.006), smoothstep(-0.05, 0.6, h));
    vec3 moonDir = normalize(vec3(0.42, 0.3, -0.86));
    float moonRadius = 0.15;
    float moonAngle = acos(clamp(dot(direction, moonDir), -1.0, 1.0));
    vec3 mu = normalize(cross(moonDir, vec3(0.0, 1.0, 0.0)));
    vec3 mv = cross(mu, moonDir);
    vec2 local = vec2(dot(direction, mu), dot(direction, mv)) / sin(moonRadius);
    float r = length(local);
    bool onMoon = r < 1.0 && dot(direction, moonDir) > 0.0;
    if (onMoon) {
        float z = sqrt(max(1.0 - r * r, 0.0));
        float craters = fbm(local * 4.2 + 7.0);
        float maria = smoothstep(0.45, 0.7, fbm(local * 1.8 + 1.3));
        vec3 surface = mix(vec3(0.95, 0.11, 0.045), vec3(0.42, 0.035, 0.025), maria) * (0.62 + craters * 0.6);
        color = surface * pow(z, 0.5) + vec3(0.6, 0.06, 0.02) * pow(1.0 - z, 3.0);
    } else {
        color += directionStars(direction, 100.0, 0.98) * vec3(1.0, 0.6, 0.5) * 0.5 * smoothstep(0.1, 0.5, h);
    }
    float halo = exp(-max(moonAngle - moonRadius, 0.0) * 9.0);
    if (!onMoon) color += vec3(0.9, 0.08, 0.04) * halo * 0.6;
    if (h > 0.0) {
        vec2 uv = direction.xz / (h + 0.12) * 1.2 + vec2(time * 0.01, time * 0.004);
        float clouds = smoothstep(0.45, 0.85, fbm(uv) * 0.75 + fbm(uv * 2.3 + 3.0) * 0.35);
        vec3 cloudColor = mix(vec3(0.05, 0.0, 0.0), vec3(0.5, 0.05, 0.025), halo * 0.65 + 0.15);
        color = mix(color, cloudColor, clouds * smoothstep(0.0, 0.15, h) * (onMoon ? 0.45 : 0.85));
    }
    color += vec3(0.55, 0.05, 0.02) * exp(-abs(h) * 14.0) * 0.5;
    return color;
}

void main() {
#ifdef PLAYER_GLASS
    playerClip();
#endif
    vec3 direction = normalize(skyDirection);
    vec2 skyUv = sphericalUv(direction);
    int mode = int(screen.w + 0.5);

    vec3 color;
    if (mode == 10) color = stardustAtmosphere(direction);
    else if (mode == 1) color = aurora(skyUv, direction);
    else if (mode == 3) color = deepSpace(skyUv, direction);
    else if (mode == 9) color = horizonSky(direction);
    else if (mode == 11) color = synthwaveSky(direction);
    else if (mode == 12) color = gasGiantSky(direction);
    else if (mode == 13) color = riftSky(direction);
    else if (mode == 14) color = bloodMoonSky(direction);
    else if (mode == 15) color = crimson(skyUv, direction);
    else if (mode == 16) color = cosmicNebula(skyUv, direction);
    else if (mode >= 4) color = ambientSky(direction, mode);
    else color = blackHole(direction);

    float tintAmount = mode == 9 || mode == 0 || mode == 11 || mode == 12 || mode == 14 ? 0.18 : 0.72;
    float tintPeak = max(max(tint.r, tint.g), max(tint.b, 0.001));
    vec3 normalizedTint = tint.rgb / tintPeak;
    color *= mix(vec3(1.0), vec3(0.30) + normalizedTint * 0.92, tintAmount);
    if (fog.w > 0.5) {
        float horizon = 1.0 - smoothstep(0.015, 0.28, abs(direction.y));
        color = mix(color, fog.rgb, horizon * 0.78);
    }
    color = 1.0 - exp(-color * 1.22);
    fragColor = vec4(pow(max(color, 0.0), vec3(1.0 / 2.2)), 1.0);
#ifdef PLAYER_GLASS
    fragColor = playerColor(fragColor.rgb);
#endif
}
