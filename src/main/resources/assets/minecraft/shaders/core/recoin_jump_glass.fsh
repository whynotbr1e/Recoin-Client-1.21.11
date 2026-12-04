#version 150

layout(std140) uniform JumpGlassData {
    vec4 Screen;
    vec4 Center;
    vec4 AxisX;
    vec4 AxisY;
    vec4 AxisZ;
    vec4 Ring;
    vec4 Shape;
    vec4 Extra;
    vec4 Ground[8];
};
uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;

flat in mat4 viewProj;
flat in mat4 invViewProj;
out vec4 fragColor;

const vec3 LIGHT = vec3(-0.3487, 0.8476, 0.3990);
const float IOR = 1.45;
const float TAU = 6.2831853;
const float SAMPLES = 32.0;
const float NO_GROUND = 100.0;

float time;
float settle;

vec3 unproject(vec3 ndc) {
    vec4 h = invViewProj * vec4(ndc, 1.0);
    return h.xyz / (abs(h.w) < 1.0e-6 ? 1.0e-6 : h.w);
}

vec3 toLocal(vec3 v) {
    return vec3(dot(v, AxisX.xyz), dot(v, AxisY.xyz), dot(v, AxisZ.xyz));
}

vec3 toDraw(vec3 v) {
    return AxisX.xyz * v.x + AxisY.xyz * v.y + AxisZ.xyz * v.z;
}

vec2 screenOf(vec3 local) {
    vec4 clip = viewProj * vec4(Center.xyz + toDraw(local), 1.0);
    return clip.xy / max(clip.w, 1.0e-4) * 0.5 + 0.5;
}

vec2 groundAt(float angle) {
    float f = (angle < 0.0 ? angle + TAU : angle) / TAU * SAMPLES;
    int i0 = int(floor(f));
    float w = f - float(i0);
    i0 = i0 & 31;
    int i1 = (i0 + 1) & 31;
    float a = Ground[i0 >> 2][i0 & 3];
    float b = Ground[i1 >> 2][i1 & 3];
    float pa = a > NO_GROUND * 0.5 ? 0.0 : 1.0;
    float pb = b > NO_GROUND * 0.5 ? 0.0 : 1.0;
    a -= (1.0 - pa) * NO_GROUND;
    b -= (1.0 - pb) * NO_GROUND;
    w = smoothstep(0.0, 1.0, w);
    return vec2(mix(a, b, w), mix(pa, pb, w));
}

float ringRadius(float angle) {
    return Center.w + (sin(angle * 3.0 + time * 2.4) * 0.6 + sin(angle * 7.0 - time * 3.3) * 0.3)
            * Shape.x * 0.35 * settle;
}

float glassDistance(vec3 p) {
    float angle = atan(p.z, p.x);
    vec2 ground = groundAt(angle);
    float presence = smoothstep(0.0, 1.0, ground.y);
    float h = Shape.y * (1.0 + 0.18 * sin(angle * 5.0 - time * 4.0) * settle);
    vec2 e = max(vec2(Shape.x, h) * presence, vec2(1.0e-4));
    vec2 q = vec2(length(p.xz) - ringRadius(angle), p.y - Shape.z - ground.x);
    return (length(q / e) - 1.0) * min(e.x, e.y);
}

vec3 glassNormal(vec3 p) {
    const vec2 k = vec2(1.0, -1.0);
    float eps = max(Shape.y * 0.02, 0.0004);
    return normalize(k.xyy * glassDistance(p + k.xyy * eps)
                   + k.yyx * glassDistance(p + k.yyx * eps)
                   + k.yxy * glassDistance(p + k.yxy * eps)
                   + k.xxx * glassDistance(p + k.xxx * eps));
}

vec3 sampleScene(vec2 uv, vec2 lower, vec2 upper) {
    return texture(SceneSampler, clamp(uv, lower, upper)).rgb;
}

void main() {
    vec2 texel = 1.0 / Screen.xy;
    vec2 uv = gl_FragCoord.xy * texel;
    vec2 ndc = uv * 2.0 - 1.0;
    float depth = texture(DepthSampler, uv).r;

    vec3 ro = unproject(vec3(ndc, -1.0));
    vec3 rd = normalize(unproject(vec3(ndc, 1.0)) - ro);
    vec3 scenePos = unproject(vec3(ndc, depth * 2.0 - 1.0));

    vec3 surfaceNormal = cross(dFdx(scenePos), dFdy(scenePos));
    float pixelAngle = length(fwidth(rd)) * 0.7;

    time = Screen.w;
    float age = clamp(Ring.w, 0.0, 1.0);
    settle = 1.0 - smoothstep(0.0, 0.85, age);
    float fade = smoothstep(0.0, 0.06, age) * (1.0 - smoothstep(0.55, 1.0, age));
    if (fade < 0.002) discard;

    bool sky = depth >= 0.99999;
    float tScene = sky ? 1.0e9 : dot(scenePos - ro, rd);
    vec3 lro = toLocal(ro - Center.xyz);
    vec3 lrd = toLocal(rd);

    vec3 tint = mix(vec3(1.0), Ring.rgb, 0.3);
    vec2 lower = texel * 0.5;
    vec2 upper = vec2(1.0) - lower;

    float glassA = 0.0;
    vec3 glassC = vec3(0.0);
    vec3 bmin = vec3(-Shape.w, Extra.y + Shape.z - Shape.y * 1.3, -Shape.w);
    vec3 bmax = vec3(Shape.w, Extra.z + Shape.z + Shape.y * 1.3, Shape.w);
    vec3 safeDir = mix(lrd, vec3(1.0e-6), lessThan(abs(lrd), vec3(1.0e-6)));
    vec3 ta = (bmin - lro) / safeDir;
    vec3 tb = (bmax - lro) / safeDir;
    vec3 tlo = min(ta, tb);
    vec3 thi = max(ta, tb);
    float t0 = max(max(max(tlo.x, tlo.y), tlo.z), 0.0);
    float t1 = min(min(min(thi.x, thi.y), thi.z), tScene);

    if (t1 > t0) {
        float t = t0;
        float best = 1.0e9;
        float bestT = t0;
        bool hit = false;
        for (int i = 0; i < 96; i++) {
            float d = glassDistance(lro + lrd * t);
            if (d < best) {
                best = d;
                bestT = t;
            }
            if (d < 0.0004 + t * 0.00005) {
                hit = true;
                break;
            }
            t += max(d * Extra.x, 0.0008);
            if (t > t1) break;
        }

        float cover = hit ? 1.0 : 1.0 - smoothstep(0.0, pixelAngle * bestT + 1.0e-4, best);
        if (cover > 0.001) {
            vec3 p = lro + lrd * bestT;
            vec3 n = glassNormal(p);
            vec3 v = -lrd;
            float ndv = clamp(dot(n, v), 0.0, 1.0);
            float fresnel = 0.04 + 0.96 * pow(1.0 - ndv, 5.0);

            float thickness = 2.0 * Shape.y * (0.35 + 0.65 * ndv);
            float reach = (0.25 + thickness * 3.0) * Screen.z;
            vec3 dr = refract(lrd, n, 1.0 / (IOR - 0.05));
            vec3 dg = refract(lrd, n, 1.0 / IOR);
            vec3 db = refract(lrd, n, 1.0 / (IOR + 0.05));
            if (dot(dg, dg) < 0.5) dg = reflect(lrd, n);
            if (dot(dr, dr) < 0.5) dr = dg;
            if (dot(db, db) < 0.5) db = dg;
            vec2 uvR = screenOf(p + normalize(lrd + (dr - lrd) * 2.0) * reach);
            vec2 uvG = screenOf(p + normalize(lrd + (dg - lrd) * 2.0) * reach);
            vec2 uvB = screenOf(p + normalize(lrd + (db - lrd) * 2.0) * reach);

            vec3 refracted = vec3(sampleScene(uvR, lower, upper).r,
                                  sampleScene(uvG, lower, upper).g,
                                  sampleScene(uvB, lower, upper).b);
            vec2 f = texel * 1.5 * (Screen.y / 1080.0);
            vec3 frost = sampleScene(uvG + vec2(f.x, f.y * 0.5), lower, upper)
                       + sampleScene(uvG + vec2(-f.x * 0.5, f.y), lower, upper)
                       + sampleScene(uvG + vec2(-f.x, -f.y * 0.5), lower, upper)
                       + sampleScene(uvG + vec2(f.x * 0.5, -f.y), lower, upper);
            vec3 body = mix(refracted, frost * 0.25, 0.3);
            float luma = dot(body, vec3(0.2126, 0.7152, 0.0722));
            body = mix(vec3(luma), body, 1.15) * 1.05;
            body *= mix(vec3(1.0), tint, 0.35 + 0.4 * ndv);

            vec3 r = reflect(lrd, n);
            vec3 env = mix(body * 0.55, vec3(0.92) + Ring.rgb * 0.08, smoothstep(-0.15, 0.75, r.y));

            vec3 halfVec = normalize(LIGHT + v);
            float nh = max(dot(n, halfVec), 0.0);
            float specular = pow(nh, 140.0) * 2.2 + pow(nh, 16.0) * 0.18;
            float rim = pow(1.0 - ndv, 3.0) * 0.35;
            float inner = smoothstep(0.1, -0.7, n.y) * (1.0 - ndv) * 0.25;

            glassC = mix(body, env, fresnel) + vec3(specular) + Ring.rgb * (rim + inner);
            glassA = cover * fade;
        }
    }

    float groundA = 0.0;
    vec3 groundC = vec3(0.0);
    if (!sky && glassA < 0.999) {
        vec3 s = toLocal(scenePos - Center.xyz);
        float upness = abs(dot(normalize(surfaceNormal + vec3(1.0e-6)), AxisY.xyz));
        float angle = atan(s.z, s.x);
        vec2 ground = groundAt(angle);
        float contact = exp(-abs(s.y - ground.x) * 8.0) * smoothstep(0.35, 0.85, upness) * ground.y;
        float rr = length(s.xz);
        float x = (rr - ringRadius(angle)) / max(Shape.x, 0.001);
        float shadow = exp(-(x - 0.2) * (x - 0.2) / 0.7) * 0.34;
        float caustic = exp(-(x + 1.5) * (x + 1.5) / 0.09) * 0.55 + exp(-(x - 1.9) * (x - 1.9) / 0.2) * 0.12;
        float mask = contact * fade * smoothstep(0.0, 0.02, shadow + caustic);
        if (mask > 0.002) {
            vec3 scene = texture(SceneSampler, uv).rgb;
            groundC = scene * (1.0 - shadow) + (scene * 1.4 + 0.25) * tint * caustic;
            groundA = mask;
        }
    }

    float alpha = glassA + groundA * (1.0 - glassA);
    if (alpha < 0.002) discard;
    vec3 color = (glassC * glassA + groundC * groundA * (1.0 - glassA)) / alpha;
    fragColor = vec4(clamp(color, 0.0, 1.0), alpha);
}
