#version 330

// 1.21.11: рисуется пайплайном через VertexBatch; юниформы 1.21.4 собраны в блок PrisonParams
// (пишет PrisonRealm), ProjMat/ModelViewMat — ванильные Projection/DynamicTransforms.

layout(std140) uniform PrisonParams {
    mat4 WorldMat;
    int part;
    vec3 cameraLocal;
    float pixelAngle;
    float time;
    float seed;
    vec3 lightDir;
    float ambient;     // свет мира у цели
    float dissolve;    // куб рассыпается
    vec4 crack;        // трещины: xy — центр, z — докуда дошли, w — видимость
    float crater;      // радиус ямы под кубом
    vec4 seams[3];     // швы разрыва: 12 углов в осях врат (PrisonRig.seams)
    float tearing;     // докуда от глаза доползли швы, 0..1
};

// «Тюремное царство» (獄門疆) из «Магической битвы». Координаты — от точки на земле под целью.
// part 0 — куб, врата и ленты с кубами; part 1 — их контур; part 2 — трещины на земле (смешиванием).
// Экран не трогаем.
//
// Заливка — аниме, как в серии: два тона, тень холодная, кромки брусков — тёмной линией, контур
// силуэта — отдельным проходом. Материалы (Mat.x): 0 — кубы на лентах и глыбы врат, ярко-красные,
// чистой заливкой, лишь крупными пятнами чуть темнее (кадры 0:29.4–0:35); 1 — ленты, тёмно-бордовые,
// с длинными красными бликами вдоль; 2 — сам куб, лаково-красный, с бликом по скруглённым рёбрам;
// 3 — полотно врат: тёмно-красная плоть, складки кольцами вокруг
// глаза, по рукавам тяжи, лиловые жилы и светлые мазки, из-под глаза потёки крови (Face.xy — точка
// в осях врат, Look.xy — полуоси глаза, Look.z — длина потёков, Mat.z — лицо 1, изнанка 0, кромка
// −1); 4 — глаз врат (Face.xy в тех же осях, Face.zw — полуоси, Look.xy — взгляд, Mat.z —
// расширение зрачка, Mat.w — раскрытие); 5 — штыри, сталь. У кости Look.z — уровень камня в её
// осях: проломив землю, она плавно сереет снизу вверх — голубовато-серый камень, глаза на нём —
// тёмные сомкнутые серпы, как на кадре с кубом в руке (серия 10).
//
// Глаза (Mat.z): у кости — число точек 1..6, разложены как на игральной кости (единица — один
// большой глаз); у кубов на лентах — 10 + число глаз. Открытый глаз — миндаль, как на кубах в кадре
// 0:30: белок, красная радужка с тёмным ободком и зрачком, толстое тёмное верхнее веко с хвостами за
// уголками, тонкое нижнее. Закрытый — тёмная прорезь дугой. Без складок и ресниц: на мелком кубе
// они рябят. Mat.w — раскрытие, Look.xy — куда смотрят зрачки.

in vec3 vPos;
in vec3 vNormal;
in vec4 vFace;
in vec4 vMat;
in vec4 vLook;
in vec3 vLocal;
in vec2 vUv;


out vec4 fragColor;

const vec3 INK = vec3(0.075, 0.012, 0.025);
const vec3 STONE_INK = vec3(0.12, 0.14, 0.17);
const float TAU = 6.2831853;

// ===================== шум =====================

float hash11(float x) {
    return fract(sin(x * 91.3458) * 47453.5453);
}

float hash13(vec3 p) {
    p = fract(p * 0.3183099 + 0.1);
    p *= 17.0;
    return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
}

float p_noise3(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash13(i), hash13(i + vec3(1, 0, 0)), f.x),
                   mix(hash13(i + vec3(0, 1, 0)), hash13(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash13(i + vec3(0, 0, 1)), hash13(i + vec3(1, 0, 1)), f.x),
                   mix(hash13(i + vec3(0, 1, 1)), hash13(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}

float p_noise2(vec2 x) {
    return p_noise3(vec3(x, 0.5));
}

float fbm(vec3 p) {
    float sum = 0.0, amp = 0.5;
    for (int i = 0; i < 4; i++) {
        sum += p_noise3(p) * amp;
        p = p * 2.03 + vec3(1.7, 9.2, 3.1);
        amp *= 0.5;
    }
    return sum / 0.9375;
}

/** Расстояние до ближайшей точки ячеистого шума: пятна-клетки. */
float cells(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    float best = 8.0;
    for (int z = -1; z <= 1; z++) {
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                vec3 o = vec3(x, y, z);
                vec3 r = o + vec3(hash13(i + o), hash13(i + o + 7.1), hash13(i + o + 3.3)) - f;
                best = min(best, dot(r, r));
            }
        }
    }
    return sqrt(best);
}

float band(float distance, float width, float px) {
    return 1.0 - smoothstep(width - px * 0.5, width + px * 0.5, abs(distance));
}

/** Ломаная: случайные значения в целых точках x, между ними — прямо. */
float jag(float x, float s) {
    float i = floor(x);
    return mix(hash11(i * 1.37 + s), hash11((i + 1.0) * 1.37 + s), fract(x)) - 0.5;
}

/** Расстояние от p до отрезка ab. */
float segment(vec2 p, vec2 a, vec2 b) {
    vec2 ab = b - a;
    float t = clamp(dot(p - a, ab) / max(dot(ab, ab), 1.0e-6), 0.0, 1.0);
    return length(p - a - ab * t);
}

// ===================== глаза =====================

int eyeCount(float code) {
    int n = int(code + 0.5);
    return n < 10 ? n : n - 10;
}

/**
 * Где на грани i-й глаз: center — в долях полуразмеров грани, size — полудлина разреза в долях
 * меньшего полуразмера, tilt — наклон. У кости — раскладка точек игральной кости.
 */
void slot(float code, int i, float faceSeed, out vec2 center, out float size, out float tilt) {
    int n = int(code + 0.5);
    float r = hash11(faceSeed * 31.7 + float(i) * 7.13);
    center = vec2(0.0);
    if (n < 10) {
        if (n == 1) {
            size = 0.6;
            tilt = 0.06;
            return;
        }
        size = n >= 5 ? 0.3 : 0.34;
        // разрезы на гранях кости — чуть наискось, внешний уголок кверху
        tilt = 0.22 + 0.14 * (r - 0.5);
        if (n == 2) center = i == 0 ? vec2(-0.48, 0.48) : vec2(0.48, -0.48);
        else if (n == 3) center = (float(i) - 1.0) * vec2(0.54, -0.54);
        else if (n == 4) center = vec2(i % 2 == 0 ? -0.5 : 0.5, i < 2 ? 0.5 : -0.5);
        else if (n == 5) center = i == 4 ? vec2(0.0) : vec2(i % 2 == 0 ? -0.56 : 0.56, i < 2 ? 0.56 : -0.56);
        else center = vec2(i % 2 == 0 ? -0.5 : 0.5, (float(i / 2) - 1.0) * -0.6);
        return;
    }
    int k = n - 10;
    float r2 = hash11(faceSeed * 17.3 + float(i) * 3.7);
    tilt = (r2 > 0.5 ? 1.0 : -1.0) * (0.05 + 0.18 * r);
    if (k == 1) {
        center = vec2(0.24 * (r2 - 0.5), 0.2 * (r - 0.5));
        size = 0.6;
    } else if (k == 2) {
        center = i == 0 ? vec2(-0.26, 0.38) : vec2(0.24, -0.34);
        size = 0.44;
    } else {
        // три — лесенкой вдоль длинной стороны грани, как на кубе в кадре 0:30
        center = vec2((r - 0.5) * 0.36, 0.58 - 0.58 * float(i));
        size = 0.32;
    }
}

/** Сколько камня в точке кости: Look.z — докуда он поднялся, край неровный. У прочего — ноль. */
float stoneMask() {
    if (abs(vMat.x - 2.0) > 0.5 || vLook.z < -5.0) return 0.0;
    if (vLook.z > 5.0) return 1.0;
    float edge = vLocal.y + (fbm(vLocal * 3.1 + 4.0) - 0.5) * 0.45;
    return smoothstep(-0.12, 0.12, vLook.z - edge);
}

/**
 * Глаз в своих осях: x — вдоль разреза (уголки — ±1), y — к верхнему веку. open — раскрытие,
 * gaze — куда смотрит зрачок; px — пиксель в этих же единицах; stone — сколько камня: веки и
 * обводка уходят в серо-синий, над веком — складка. Красит поверх base.
 */
vec3 paintEye(vec3 base, vec2 q, float open, vec2 gaze, float px, float stone) {
    float x = q.x, y = q.y;
    float ax = abs(x);
    float hx = max(1.0 - x * x, 0.0);
    // закрытое веко провисает дугой
    float sag = -0.12 * hx * (1.0 - open);
    float top = sag + 0.4 * open * pow(hx, 0.72) * (1.0 + 0.12 * x);
    float bottom = sag - 0.25 * open * pow(hx, 0.95);
    vec3 ink = mix(vec3(0.16, 0.012, 0.03), vec3(0.15, 0.18, 0.22), stone);
    vec3 col = base;

    // глазница темнее вокруг разреза
    float sx = x / 1.3;
    float shx = max(1.0 - sx * sx, 0.0);
    float socketTop = sag + 0.62 * pow(shx, 0.7) * max(open, 0.4);
    float socketBottom = sag - 0.4 * pow(shx, 0.9) * max(open, 0.35);
    float socket = step(abs(sx), 1.0) * smoothstep(0.0, 0.14, min(socketTop - y, y - socketBottom));
    col *= 1.0 - 0.22 * socket * (1.0 - 0.5 * stone);

    // белок и радужка
    float inside = min(top - y, y - bottom);
    if (ax < 1.0 && inside > -px) {
        vec3 white = vec3(0.94, 0.91, 0.86);
        white = mix(white, white * vec3(0.7, 0.64, 0.66), smoothstep(0.17, 0.0, top - y) * 0.75);
        vec2 c = vec2(gaze.x * 0.42, gaze.y * 0.12 + 0.02);
        float radius = 0.19;
        float d = length(q - c);
        vec3 iris = mix(vec3(0.98, 0.45, 0.4), vec3(0.8, 0.09, 0.1), smoothstep(0.06, 0.14, d));
        iris = mix(iris, vec3(0.3, 0.02, 0.05), smoothstep(radius - 0.05, radius - 0.02, d));
        iris = mix(vec3(0.14, 0.0, 0.02), iris, smoothstep(0.055, 0.075, d));
        float irisMask = 1.0 - smoothstep(radius - px, radius, d);
        vec3 eye = mix(white, iris, irisMask);
        eye = mix(eye, vec3(1.0), (1.0 - smoothstep(0.028, 0.045, length(q - c - vec2(-0.07, 0.07)))) * irisMask);
        col = mix(col, eye, smoothstep(-px, px, inside));
    }

    // закрытый — тёмный серп века, как в кадре 37.2: толстый посередине, острый к уголкам
    float closed = 1.0 - smoothstep(0.0, 0.4, open);
    if (closed > 0.0 && ax < 1.12) {
        float lx = max(1.0 - (x / 1.12) * (x / 1.12), 0.0);
        float lidTop = sag + 0.26 * pow(lx, 0.7) + 0.03 * x;
        float lidBottom = sag - 0.11 * pow(lx, 0.85);
        float lid = smoothstep(-px, px, min(lidTop - y, y - lidBottom));
        col = mix(col, mix(vec3(0.2, 0.025, 0.04), vec3(0.26, 0.3, 0.36), stone), lid * closed);
    }

    float lines = 0.0;
    // на камне над сомкнутым веком — складка, как на кадре с кубом в руке
    if (closed > 0.0 && stone > 0.0 && ax < 0.92) {
        float cx = max(1.0 - (x / 0.92) * (x / 0.92), 0.0);
        float crease = sag + 0.4 * pow(cx, 0.75) + 0.04 * x;
        lines = max(lines, band(y - crease, 0.022 * pow(cx, 0.5), px) * closed * stone);
    }
    // верхнее веко: толстая линия над разрезом, за уголками — острые хвосты
    float thick = (0.035 + 0.085 * pow(hx, 0.6)) * (1.0 + 0.4 * closed);
    if (ax < 1.0) {
        lines = max(lines, band(y - (top + 0.3 * thick), thick * 0.65, px));
    } else if (ax < 1.22) {
        float k = (ax - 1.0) / 0.22;
        float wing = (x > 0.0 ? 0.07 : -0.02) * k * 1.6;
        lines = max(lines, band(y - wing, 0.035 * (1.0 - k) + px * 0.2, px));
    }
    // нижнее веко — тоньше верхнего, но белок обведён целиком
    if (ax < 1.0) lines = max(lines, band(y - (bottom - 0.016), 0.018 + 0.03 * hx, px));
    return mix(col, ink, lines);
}

/** Все глаза грани поверх base. */
vec3 eyes(vec3 base, float pxMeters) {
    int count = eyeCount(vMat.z);
    if (count <= 0) return base;
    float stone = stoneMask();
    vec2 uv = vFace.xy;
    vec2 halfSize = vFace.zw;
    float unit = min(halfSize.x, halfSize.y);
    vec3 col = base;
    // зерно грани одно на все её вершины, но после интерполяции плывёт в последних знаках, а хеш
    // раздувает это в рябь по краям глаз — округляем
    float faceSeed = floor(vMat.y * 4096.0 + 0.5) / 4096.0;
    for (int i = 0; i < 6; i++) {
        if (i >= count) break;
        vec2 center;
        float size, tilt;
        slot(vMat.z, i, faceSeed, center, size, tilt);
        // у кубов на лентах раскладка — вдоль длинной стороны грани
        if (vMat.z > 9.5 && halfSize.x > halfSize.y) center = center.yx;
        float scale = size * unit;
        vec2 d = (uv - center * halfSize) / scale;
        float cs = cos(tilt), sn = sin(tilt);
        vec2 q = vec2(cs * d.x + sn * d.y, -sn * d.x + cs * d.y);
        if (abs(q.x) > 1.35 || abs(q.y) > 1.0) continue;
        // у куба веки поднимаются не разом — каждый глаз в свой миг
        float open = vMat.w;
        if (vMat.x > 1.5) {
            float k = hash11(faceSeed * 13.1 + float(i) * 1.37);
            open = clamp(open * 1.8 - 0.8 * k, 0.0, 1.0);
        }
        col = paintEye(col, q, open, vLook.xy, pxMeters / scale, stone);
    }
    return col;
}

// ===================== материалы =====================

bool isDie(float material) {
    return abs(material - 2.0) < 0.5;
}

/**
 * Камень, как на кадре с кубом в руке: голубовато-серый, на свету ~(0.6, 0.66, 0.73), в тени
 * ~(0.4, 0.46, 0.54); у рёбер — мягкие пятна тени кистью, редкие тёмные щербинки. Без мелкого шума.
 */
vec3 stoneColor(vec3 q, float lit) {
    vec3 col = mix(vec3(0.4, 0.46, 0.54), vec3(0.6, 0.66, 0.73), lit);
    col *= 0.93 + 0.1 * fbm(q * 2.2 + 11.0);
    vec2 f = vFace.xy / max(vFace.zw, vec2(1.0e-4));
    float inward = 1.0 - max(abs(f.x), abs(f.y));
    float blot = fbm(q * 3.4 + 2.0) + (0.3 - inward) * 0.8;
    col = mix(col, col * vec3(0.8, 0.83, 0.88), smoothstep(0.52, 0.64, blot) * 0.8);
    float chip = smoothstep(0.8, 0.84, p_noise3(q * 4.5 + 7.0));
    return mix(col, vec3(0.3, 0.34, 0.4), chip * 0.6);
}

// Цвета сняты с кадров 0:30–0:33: кубы на свету ~(0.78, 0.2, 0.13), в тени ~(0.4, 0.07, 0.06),
// ленты ~(0.3, 0.06, 0.06) с бликами ~(0.65, 0.12, 0.09), кость на свету ~(0.55, 0.13, 0.16).
// Мелкого шума нет: на кубе в полметра он рябит.

vec3 flesh(vec3 q, float lit, float ndl) {
    vec3 col = mix(vec3(0.38, 0.065, 0.055), vec3(0.76, 0.18, 0.12), lit);
    col *= 0.9 + 0.1 * clamp(ndl, 0.0, 1.0);
    return col * mix(0.86, 1.03, smoothstep(0.3, 0.7, fbm(q * 1.2)));
}

vec3 dieSkin(vec3 q, float lit) {
    vec3 col = mix(vec3(0.2, 0.045, 0.06), vec3(0.58, 0.13, 0.16), lit);
    return col * mix(0.88, 1.04, smoothstep(0.3, 0.7, fbm(q * 1.4 + 3.0)));
}

vec3 stalk(float share, float lit, float pxMeters) {
    float across = vFace.x / max(vFace.z, 1.0e-4);
    if (vMat.z < -0.5) {
        // тонкий жгут — ровный красный, как в кадре 28.83
        vec3 rope = mix(vec3(0.2, 0.04, 0.05), vec3(0.45, 0.1, 0.1), lit);
        return rope * (0.85 + 0.25 * p_noise2(vec2(across * 3.0 + vMat.y * 19.0, vFace.y * 2.5)));
    }
    // тёмно-бордовая, на свету — длинные красные блики вдоль ленты, как в кадре 0:33
    vec3 col = mix(vec3(0.11, 0.022, 0.028), vec3(0.3, 0.06, 0.06), lit);
    col *= 0.9 + 0.16 * p_noise2(vec2(across * 1.5 + vMat.y * 19.0, vFace.y * 1.1));
    float streak = smoothstep(0.62, 0.72, p_noise2(vec2(across * 1.3 + vMat.y * 23.0, vFace.y * 0.8)));
    return mix(col, vec3(0.65, 0.12, 0.09), streak * lit * 0.7);
}

// ===================== врата =====================

/** Линия по уровню 0.5 шума n полушириной width, м: расстояние — через наклон шума на пиксель. */
float isoLine(float n, float width, float px) {
    return band(abs(n - 0.5) * px / max(fwidth(n), 1.0e-6), width, px);
}

/**
 * Плоть врат (кадр 0:07): тёмно-красная в разводах; дальше от глаза — рваные тяжи вдоль лучей к
 * глыбам, короткие светлые мазки и лиловые жилы; у глаза (front = 1) — две-три рваные складки
 * дугами и глазница с лиловыми серпами в уголках (кадр 0:05.6). p — точка в осях врат, м; eyeHalf
 * — полуоси глаза; px — пиксель, м.
 */
vec3 gateSkin(vec2 p, vec2 eyeHalf, float lit, float front, float px) {
    vec3 col = mix(vec3(0.16, 0.038, 0.048), vec3(0.4, 0.11, 0.13), lit);
    col *= mix(0.74, 1.1, smoothstep(0.3, 0.7, fbm(vec3(p * 1.7, seed * 7.0))));
    float len = length(p);
    vec2 dir = p / max(len, 1.0e-4);
    vec2 e2 = p / eyeHalf;
    float e = length(e2);
    vec2 ed = e2 / max(e, 1.0e-4);
    float far = smoothstep(1.3, 2.1, e);
    float unit = eyeHalf.y;

    // тяжи: тёмные борозды вдоль лучей от глаза, с разрывами
    float fibre = p_noise2(dir * 6.0 + vec2(seed * 13.0, len * 0.5));
    float dash = smoothstep(0.35, 0.6, p_noise2(vec2(len * 3.0 / unit, dot(dir, vec2(3.1, 4.7)) * 3.0 + seed)));
    col = mix(col, col * 0.45, isoLine(fibre, 0.012 * unit, px) * far * dash * 0.85);
    // светлые мазки — короткие, вдоль тех же лучей
    float stroke = p_noise2(dir * 17.0 + vec2(len * 0.4, seed * 5.0));
    float strokeLength = smoothstep(0.6, 0.78, p_noise2(vec2(len * 2.4 / unit, dot(dir, vec2(5.1, 3.7)) * 6.0 + seed)));
    col = mix(col, vec3(0.66, 0.27, 0.3) * mix(0.55, 1.0, lit), isoLine(stroke, 0.01 * unit, px) * strokeLength * far * 0.8);
    // лиловые жилы
    float vein = p_noise2(dir * 3.5 + vec2(len * 0.5, seed * 3.0));
    col = mix(col, vec3(0.26, 0.11, 0.36) * mix(0.6, 1.0, lit), isoLine(vein, 0.02 * unit, px) * smoothstep(1.2, 1.8, e) * 0.6);
    if (front < 0.5) return col;

    // складки у глаза: валик светлеет к внешнему краю, борозда — тёмная и рваная
    float rings = log(max(e, 1.0e-3)) * 3.2 + 0.6 * (p_noise2(ed * 2.5 + seed * 3.0) - 0.5);
    float roll = fract(rings);
    float folds = (1.0 - smoothstep(1.6, 2.4, e)) * step(1.0, e);
    col *= mix(1.0, mix(0.82, 1.08, smoothstep(0.05, 0.9, roll)), folds);
    float broken = smoothstep(0.35, 0.55, p_noise2(ed * 3.0 + vec2(floor(rings) * 7.3, seed)));
    col = mix(col, INK * 1.4, band(min(roll, 1.0 - roll), 0.04, fwidth(rings) * 1.2) * folds * broken * 0.8);
    // глазница: тёмная щель вокруг яблока, в уголках — лиловые серпы
    float socket = (1.0 - smoothstep(1.0, 1.14, e)) * step(0.97, e);
    float corner = smoothstep(0.55, 0.92, abs(ed.x));
    col = mix(col, mix(vec3(0.08, 0.015, 0.03), vec3(0.3, 0.22, 0.48) * mix(0.6, 1.0, lit), corner), socket * 0.85);
    return col;
}

/**
 * Кровь на лице врат: натёк вдоль нижнего края глаза, под ним — струйки с каплями (гуще
 * посередине), от штырей — тонкие струйки вниз. run — длина потёков, м; gloss — блик.
 */
float bloodMask(vec2 p, vec2 eyeHalf, float run, float px, out float gloss) {
    gloss = 0.0;
    if (run <= 0.001) return 0.0;
    float mask = 0.0;
    float grow = clamp(run / (0.9 * eyeHalf.y), 0.0, 1.0);
    float ex = p.x / eyeHalf.x;
    if (abs(ex) < 1.0) {
        float below = -eyeHalf.y * sqrt(1.0 - ex * ex) - p.y;
        float pool = eyeHalf.y * (0.06 + 0.06 * p_noise2(vec2(ex * 5.0, seed * 9.0))) * grow * (1.0 - smoothstep(0.6, 0.98, abs(ex)));
        mask = step(-0.03 * eyeHalf.y, below) * (1.0 - smoothstep(pool - px, pool + px, below));
        float columnWidth = eyeHalf.x * 0.16;
        float ci = floor(p.x / columnWidth);
        float r = hash11(ci * 3.7 + seed * 11.0);
        float cx = (ci + 0.5 + 0.4 * (hash11(ci * 5.1 + seed) - 0.5)) * columnWidth;
        float runLength = run * (0.3 + 0.7 * r) * (1.0 - smoothstep(0.15, 0.8, abs(cx) / eyeHalf.x));
        if (r > 0.25 && runLength > 0.001) {
            float bead = 1.0 + 0.5 * smoothstep(0.4, 1.0, sin(below / eyeHalf.y * 26.0 + r * 6.0));
            float width = columnWidth * (0.12 + 0.1 * hash11(ci * 9.3 + seed)) * bead;
            float dx = p.x - cx;
            float drip = step(0.0, below) * step(below, runLength) * (1.0 - smoothstep(width - px, width + px, abs(dx)));
            drip = max(drip, 1.0 - smoothstep(width * 1.5 - px, width * 1.5 + px, distance(vec2(dx, below), vec2(0.0, runLength))));
            mask = max(mask, drip);
            gloss = drip * (1.0 - smoothstep(0.0, 0.25, abs(dx / width + 0.45)));
        }
    }
    // от штырей: из точки, где штырь входит в плоть, — вниз, с извивом
    for (int i = 0; i < 4; i++) {
        vec2 side = vec2(i % 2 == 0 ? -1.0 : 1.0, i < 2 ? 1.0 : -1.0);
        vec2 from = side * vec2(1.12, 1.22) * eyeHalf;
        float runLength = run * (i < 2 ? 0.75 : 0.45) * (0.7 + 0.3 * hash11(float(i) + seed * 5.0));
        float down = from.y - p.y;
        if (down < 0.0 || down > runLength + eyeHalf.y * 0.1) continue;
        float x = from.x + side.x * (0.06 * eyeHalf.x * sin(down / eyeHalf.y * 7.0 + float(i)) - 0.15 * down);
        float width = eyeHalf.x * 0.03 * (1.0 - 0.5 * down / max(runLength, 1.0e-3));
        float dx = abs(p.x - x);
        float trickle = (1.0 - smoothstep(width - px, width + px, dx)) * step(down, runLength);
        trickle = max(trickle, 1.0 - smoothstep(width * 1.4 - px, width * 1.4 + px, distance(vec2(dx, down), vec2(0.0, runLength))));
        mask = max(mask, trickle);
    }
    return mask;
}

vec3 bloodColor(float lit, float gloss) {
    vec3 col = mix(vec3(0.45, 0.02, 0.04), vec3(0.8, 0.06, 0.07), lit);
    return mix(col, vec3(1.0, 0.6, 0.55), gloss * 0.8);
}

/** Полотно врат: лицо — плоть, глазница и кровь; изнанка темнее; кромка почти чёрная. */
/**
 * Швы перед разрывом: от глаза к краю ползут рваные трещины — ровно там, где полотно разойдётся на
 * клинья; края натягиваются и светлеют, щель темнеет и раскрывается. p — точка в осях врат, м;
 * extent — полуразмах врат.
 */
vec3 tearSeams(vec3 col, vec2 p, vec2 extent, float px) {
    if (tearing <= 0.0) return col;
    float r = length(p);
    float rn = length(p / extent);
    float reach = 0.15 + 1.35 * tearing;
    if (rn > reach + 0.05) return col;
    float a = atan(p.y, p.x);
    float fade = 1.0 - smoothstep(reach - 0.15, reach, rn);
    float width = (0.004 + 0.022 * tearing * tearing) * extent.y;
    float gap = 0.0, lip = 0.0;
    for (int i = 0; i < 12; i++) {
        float da = mod(a - seams[i / 4][i % 4] + TAU * 1.5, TAU) - TAU * 0.5;
        float d = da * r + 0.035 * extent.y * jag(rn * 9.0, float(i) * 7.3 + seed * 5.0);
        gap = max(gap, band(d, width, px));
        lip = max(lip, band(d, width + 0.014 * extent.y + px, px));
    }
    col = mix(col, col * 1.4 + vec3(0.06, 0.0, 0.0), lip * fade * 0.6);
    return mix(col, vec3(0.05, 0.005, 0.012), gap * fade);
}

vec3 gate(float lit, float px) {
    vec2 p = vFace.xy;
    vec2 eyeHalf = vLook.xy;
    float face = vMat.z;
    vec3 col = gateSkin(p, eyeHalf, lit, face > 0.5 ? 1.0 : 0.0, px);
    // у кромок между глыбами плоть темнее
    float rim = max(abs(vLocal.x), abs(vLocal.y));
    col *= 1.0 - 0.35 * smoothstep(0.7, 1.0, rim);
    if (face < -0.5) return mix(col * 0.5, INK * 1.5, 0.5);
    if (face < 0.5) return col * 0.7;
    float gloss;
    float blood = bloodMask(p, eyeHalf, vLook.z, px, gloss);
    col = mix(col, bloodColor(lit, gloss), blood);
    return tearSeams(col, p, vFace.zw, px);
}

/**
 * Глаз врат (кадр 0:05.6): бледный зеленоватый белок, нижняя треть в тени, у края — ветвистые
 * жилки; красная радужка с тёмным ободком, штрихами и оранжевым низом, чёрный зрачок, розовый блик
 * у зрачка и большой белый сбоку; нижний край в крови. Пока не открыт — веки из плоти сомкнуты
 * щелью поперёк, расходятся вверх и вниз.
 */
vec3 eyeball(float ndl, float px) {
    vec2 m = vFace.xy;
    vec2 eyeHalf = vFace.zw;
    vec2 q = m / eyeHalf;
    float r = length(q);
    float lit = smoothstep(0.02, 0.08, ndl);
    vec3 col = mix(vec3(0.76, 0.84, 0.75), vec3(0.95, 0.98, 0.93), lit);
    col *= 1.0 - 0.16 * smoothstep(0.7, 1.0, r);

    float veins = 0.0;
    for (int i = 0; i < 9; i++) {
        float fi = float(i);
        float a0 = (fi + 0.7 * hash11(fi * 3.3 + seed)) * TAU / 9.0;
        float a1 = a0 + 0.3 * (hash11(fi * 5.7 + seed) - 0.5);
        float a2 = a1 + 0.35 * (hash11(fi * 7.9 + seed) - 0.5);
        float a3 = a1 + (hash11(fi * 2.1 + seed) > 0.5 ? 0.3 : -0.3);
        vec2 p0 = vec2(cos(a0), sin(a0)) * eyeHalf;
        vec2 p1 = vec2(cos(a1), sin(a1)) * eyeHalf * (0.82 - 0.06 * hash11(fi * 1.3 + seed));
        vec2 p2 = vec2(cos(a2), sin(a2)) * eyeHalf * (0.6 + 0.1 * hash11(fi * 4.4 + seed));
        vec2 p3 = vec2(cos(a3), sin(a3)) * eyeHalf * 0.72;
        float dv = min(min(segment(m, p0, p1), segment(m, p1, p2)), segment(m, p1, p3));
        veins = max(veins, band(dv, 0.0055 * eyeHalf.y + px * 0.25, px));
    }
    col = mix(col, vec3(0.6, 0.1, 0.1), veins * 0.85);

    float radius = 0.34 * eyeHalf.y;
    vec2 rel = m - vLook.xy * eyeHalf * 0.5;
    float d = length(rel) / radius;
    float aa = px / radius;
    if (d < 1.0 + aa) {
        vec3 iris = mix(vec3(0.88, 0.18, 0.15), vec3(0.6, 0.06, 0.08), smoothstep(0.3, 0.85, d));
        float angle = atan(rel.y, rel.x) / TAU * 32.0;
        float stripe = band(fract(angle) - 0.5, 0.11, min(fwidth(angle), 0.5)) * step(0.4, hash11(floor(angle) + seed * 7.0));
        stripe *= smoothstep(0.42, 0.5, d) * (1.0 - smoothstep(0.74, 0.8, d)) * step(-0.1 * radius, rel.y);
        iris = mix(iris, vec3(0.3, 0.02, 0.04), stripe * 0.8);
        vec2 low = (rel - vec2(0.0, -0.36 * radius)) / (vec2(0.55, 0.36) * radius);
        float orange = 1.0 - smoothstep(1.0 - aa * 2.0, 1.0 + aa * 2.0, length(low));
        iris = mix(iris, vec3(0.98, 0.7, 0.28), orange * (1.0 - smoothstep(0.8, 0.84, d)));
        iris = mix(iris, vec3(0.09, 0.12, 0.1), smoothstep(0.82 - aa, 0.86 + aa, d));
        float pupil = 0.27 * (1.0 + vMat.z);
        iris = mix(iris, vec3(0.05, 0.025, 0.03), 1.0 - smoothstep(pupil - aa, pupil + aa, length(rel - vec2(0.0, 0.07 * radius)) / radius));
        float mask = 1.0 - smoothstep(1.0 - aa, 1.0 + aa, d);
        col = mix(col, iris, mask);
        col = mix(col, vec3(1.0, 0.78, 0.8), (1.0 - smoothstep(0.07 - aa, 0.07 + aa, length(rel - vec2(-0.42, 0.02) * radius) / radius)) * mask);
    }
    vec2 shine = (rel - vec2(0.95, 0.14) * radius) / (vec2(0.5, 0.24) * radius);
    col = mix(col, vec3(1.0, 1.0, 0.98), 1.0 - smoothstep(1.0 - aa * 3.0, 1.0 + aa * 3.0, length(shine)));

    // кровь по нижнему краю
    float blood = clamp(vLook.z / (0.25 * eyeHalf.y), 0.0, 1.0);
    float lower = smoothstep(0.8, 0.9, r + 0.06 * (p_noise2(q * 7.0 + seed) - 0.5)) * smoothstep(-0.2, -0.5, q.y) * blood;
    col = mix(col, bloodColor(lit, 0.0), lower);

    // веки из плоти: сомкнуты щелью поперёк, расходятся вверх и вниз
    float open = vMat.w;
    if (open < 0.999) {
        float aaq = px / eyeHalf.y;
        float gap = open * 1.15 * sqrt(max(1.0 - q.x * q.x, 0.0));
        // щель чуть уже разреза: в сомкнутых веках не светится зрачок
        float lid = abs(q.y) - gap + 0.025;
        vec3 skin = gateSkin(m, eyeHalf, lit, 0.0, px);
        // морщины век — дугами вдоль щели
        float crease = abs(q.y) * 3.2 - q.x * q.x * 0.8;
        float wrinkle = band(min(fract(crease), 1.0 - fract(crease)), 0.06, fwidth(crease) * 1.2);
        skin = mix(skin, INK * 1.3, wrinkle * 0.5 * smoothstep(gap, gap + 0.15, abs(q.y)));
        col = mix(col, skin, smoothstep(-aaq, aaq, lid));
        col = mix(col, INK, band(lid, 0.03, aaq));
    }
    return col;
}

/** Штыри: сталь, светлая полоса вдоль и блик. */
vec3 metal(vec3 normal, vec3 view, float lit) {
    float across = vFace.x / max(vFace.z, 1.0e-4);
    vec3 col = mix(vec3(0.13, 0.15, 0.18), vec3(0.3, 0.33, 0.39), lit);
    vec3 halfway = normalize(lightDir + view);
    col += vec3(0.35) * smoothstep(0.7, 0.97, dot(normal, halfway)) * (1.0 - abs(across));
    return mix(col, vec3(0.72, 0.76, 0.82), band(across + 0.3, 0.14, 0.12) * lit * 0.45);
}

// ===================== проходы =====================

void solid() {
    vec3 normal = normalize(vNormal);
    vec3 toCamera = cameraLocal - vPos;
    float distance = length(toCamera);
    vec3 view = toCamera / max(distance, 1.0e-4);
    float pxMeters = pixelAngle * distance;
    float ndl = dot(normal, lightDir);
    float lit = smoothstep(-0.02, 0.1, ndl);
    float material = vMat.x;
    if (material > 2.5) {
        vec3 own;
        if (material < 3.5) own = gate(lit, pxMeters);
        else if (material < 4.5) own = eyeball(ndl, pxMeters);
        else own = metal(normal, view, lit);
        fragColor = vec4(own * ambient, 1.0);
        return;
    }

    if (isDie(material) && dissolve > 0.0) {
        float n = p_noise3(vLocal * 5.0 + seed * 7.0) * 0.7 + p_noise3(vLocal * 13.0) * 0.3;
        float cut = dissolve * 1.15 - 0.08 + (vLocal.y + 1.0) * 0.1 * dissolve;
        if (n < cut) discard;
    }

    vec3 col;
    if (material < 0.5) {
        col = flesh(vLocal * 1.4 + vMat.y * 5.0, lit, ndl);
    } else if (material < 1.5) {
        col = stalk(vMat.w, lit, pxMeters);
        // только что оторванный клин — ещё цвета полотна врат (Look.w), темнеет, стягиваясь в стержень
        col = mix(col, mix(vec3(0.16, 0.038, 0.048), vec3(0.4, 0.11, 0.13), lit), vLook.w);
    } else {
        col = dieSkin(vLocal * 1.6 + vMat.y * 4.0, lit);
        // мягкий блик по скруглённым рёбрам, как на кадре 34.0; камень не блестит
        float stone = stoneMask();
        vec3 halfway = normalize(lightDir + view);
        float spec = smoothstep(0.55, 0.98, dot(normal, halfway)) * 0.09 * (1.0 - stone);
        col += vec3(0.95, 0.55, 0.62) * spec;
        if (stone > 0.0) {
            vec3 rock = stoneColor(vLocal * 1.6 + 2.0, lit);
            // по краю камня — тёмная кайма, будто плоть под ним запеклась
            float rim = stone * (1.0 - stone) * 4.0;
            col = mix(col, rock, stone);
            col = mix(col, vec3(0.24, 0.13, 0.16), rim * 0.35);
        }
    }
    col = eyes(col, pxMeters);

    // кромки брусков — тёмной линией
    if (material < 1.5) {
        vec2 rim = vFace.zw - abs(vFace.xy);
        float edge = min(rim.x, rim.y);
        float width = material < 0.5 ? 1.0 : 0.6;
        col = mix(col, INK, (1.0 - smoothstep(width * pxMeters * 0.6, width * pxMeters * 1.6, edge)) * 0.8);
    }

    fragColor = vec4(col * ambient, 1.0);
}

void outline() {
    if (gl_FrontFacing) discard;
    if (isDie(vMat.x) && dissolve > 0.0) {
        float n = p_noise3(vLocal * 5.0 + seed * 7.0) * 0.7 + p_noise3(vLocal * 13.0) * 0.3;
        float cut = dissolve * 1.15 - 0.08 + (vLocal.y + 1.0) * 0.1 * dissolve;
        if (n < cut) discard;
    }
    fragColor = vec4(mix(INK, STONE_INK, stoneMask()) * mix(1.0, ambient, 0.5), 1.0);
}

/**
 * Трещины от упавшего куба, как в кадре 47.0: у ямы — паутина из частых лучей и рваных колец
 * хордами, дальше — длинные ломаные трещины с ответвлениями; тёмно-синие, тонкие.
 */
void cracks() {
    vec2 d = vPos.xz - crack.xy;
    float r = length(d);
    float grow = crack.z;
    if (crack.w <= 0.002 || r > grow + 0.2) discard;
    if (vUv.x > 0.5 && r > 1.2) discard;
    float px = pixelAngle * length(cameraLocal - vPos);
    float angle = atan(d.y, d.x);
    float lines = 0.0;

    // паутина: лучи с разбросом и кольца прямыми хордами между соседними лучами
    float web = min(grow, crater * 4.2);
    const float SPOKES = 22.0;
    if (r < web * 1.05) {
        float cell = floor(angle / TAU * SPOKES);
        float a0 = (cell + 0.3 * (hash11(mod(cell, SPOKES) * 3.1 + seed) - 0.5)) * TAU / SPOKES;
        float a1 = (cell + 1.0 + 0.3 * (hash11(mod(cell + 1.0, SPOKES) * 3.1 + seed) - 0.5)) * TAU / SPOKES;
        for (int s = 0; s < 2; s++) {
            float c = cell + float(s);
            float a = s == 0 ? a0 : a1;
            float spokeLength = web * (0.55 + 0.45 * hash11(mod(c, SPOKES) * 5.7 + seed * 3.0));
            vec2 tip = vec2(cos(a), sin(a)) * spokeLength;
            float width = mix(0.012, 0.003, clamp(r / web, 0.0, 1.0)) + px * 0.3;
            lines = max(lines, band(segment(d, vec2(0.0), tip), width, px));
        }
        for (int k = 0; k < 5; k++) {
            float fk = float(k);
            float ringR = web * (0.16 + 0.17 * fk);
            float r0 = ringR * (1.0 + 0.14 * (hash11(mod(cell, SPOKES) * 2.3 + fk * 9.1) - 0.5));
            float r1 = ringR * (1.0 + 0.14 * (hash11(mod(cell + 1.0, SPOKES) * 2.3 + fk * 9.1) - 0.5));
            float keep = step(0.3, hash11(mod(cell, SPOKES) * 7.7 + fk * 3.3 + seed));
            float chord = segment(d, vec2(cos(a0), sin(a0)) * r0, vec2(cos(a1), sin(a1)) * r1);
            lines = max(lines, band(chord, 0.0045 + px * 0.25, px) * keep);
        }
    }

    // длинные ломаные трещины
    for (int i = 0; i < 11; i++) {
        float fi = float(i);
        float reach = grow * (0.45 + 0.55 * hash11(fi * 3.1 + seed * 17.0));
        if (r > reach || r < web * 0.4) continue;
        float base = (fi + 0.5 * (hash11(fi * 7.3 + seed) - 0.5)) * TAU / 11.0;
        float lateral = 0.3 * jag(r * 1.7, fi * 13.0 + seed) + 0.07 * jag(r * 6.5, fi * 7.0);
        float da = mod(angle - base + TAU * 1.5, TAU) - TAU * 0.5;
        float along = r / max(reach, 1.0e-3);
        float width = mix(0.016, 0.003, along) + px * 0.3;
        lines = max(lines, band(da * r - lateral, width, px));
        // ответвления: два, расходятся под углом
        for (int j = 0; j < 2; j++) {
            float fj = float(j);
            float split = reach * (0.3 + 0.35 * hash11(fi * 1.7 + fj * 5.3));
            float branchLength = reach * (0.25 + 0.2 * hash11(fi * 2.9 + fj));
            if (r > split && r < split + branchLength) {
                float sign = hash11(fi * 4.9 + fj * 2.2) > 0.5 ? 1.0 : -1.0;
                float off = lateral + sign * (r - split) * 0.7 + 0.05 * jag(r * 7.0, fi * 3.0 + fj * 11.0);
                lines = max(lines, band(da * r - off, mix(0.01, 0.002, (r - split) / branchLength) + px * 0.3, px));
            }
        }
    }

    // яма: тёмная воронка с резким краем
    float pit = 1.0 - smoothstep(crater * 0.8, crater * 1.05, r);
    float shade = (1.0 - smoothstep(crater, web * 0.7, r)) * 0.28;
    float alpha = clamp(max(max(lines * 0.92, pit * 0.85), shade), 0.0, 1.0) * crack.w;
    vec3 col = mix(vec3(0.12, 0.15, 0.23), vec3(0.03, 0.035, 0.06), max(pit, 1.0 - lines)) * ambient;
    fragColor = vec4(col * alpha, alpha);
}

void main() {
    if (part == 0) solid();
    else if (part == 1) outline();
    else cracks();
}
