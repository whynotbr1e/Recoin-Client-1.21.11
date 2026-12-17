#version 330

// 1.21.11: рисуется пайплайном через VertexBatch; юниформы 1.21.4 собраны в блок KillFormParams
// (пишет KillFormRenderer), ProjMat/ModelViewMat — ванильные Projection/DynamicTransforms.

layout(std140) uniform KillEffectProjection {
    mat4 ProjMat;
};

layout(std140) uniform KillFormParams {
    mat4 WorldMat;
    float progress;
    float duration;    // секунды на весь эффект
    float seed;
    float height;
    vec3 wind;         // куда сносит пепел, горизонтально, единичный
    vec3 sweep;        // куда идёт фронт распада, единичный
    vec2 keyRange;     // проекция модели на sweep: от и до
    float voxelSize;
    vec3 cameraLocal;  // камера в координатах от ног цели
    vec4 color;        // rgb — цвет огня, a — прозрачность из пикера
};

// Kill Effect «Сгорание»: тело с бронёй (Aux.y = 0) обугливается снизу вверх, по нему бегут
// языки пламени (Aux.y = 3), потом фронт распада идёт сверху вниз по ветру и срывает кубики
// пепла (Aux.y = 1): они раскалены, поднимаются жаром, остывают и уносятся ветром.
// Координаты — от ног цели в осях мира.

in vec3 Position;   // вершина модели, угол кубика ±0.5 или угол языка (±1, 0..1)
in vec2 UV0;
in vec3 Pivot;      // у кубика — точка на теле, у языка — его основание
in vec4 Aux;        // x — случайное, y — вид, z — высота языка
in vec3 Tint;


out vec2 texCoord;
out vec3 localPos;
out vec3 viewPos;
out vec3 tint;
out float kind;
out float age01;
out float flameLife;
out float rnd;

// те же функции, что в kill_burn.fsh и KillForms.burnKey / burnRelease / burnIgnite
float sweepKey(vec3 p) {
    float k = clamp((dot(p, sweep) - keyRange.x) / max(keyRange.y - keyRange.x, 0.001), 0.0, 1.0);
    float n = 0.5 + 0.25 * sin(p.x * 23.1 + p.y * 17.3 + seed * 6.2832)
                  + 0.25 * sin(p.z * 19.7 - p.y * 13.9 + seed * 12.1);
    return k * 0.82 + n * 0.18;
}

float releaseAt(float k) {
    return 0.3 + (k + 0.05) / 1.15 * 0.52;
}

float igniteAt(vec3 p) {
    return 0.02 + 0.22 * clamp(p.y / height, 0.0, 1.0);
}

mat3 rotation(vec3 axis, float angle) {
    float s = sin(angle), c = cos(angle), t = 1.0 - c;
    return mat3(t * axis.x * axis.x + c,          t * axis.x * axis.y + s * axis.z, t * axis.x * axis.z - s * axis.y,
                t * axis.x * axis.y - s * axis.z, t * axis.y * axis.y + c,          t * axis.y * axis.z + s * axis.x,
                t * axis.x * axis.z + s * axis.y, t * axis.y * axis.z - s * axis.x, t * axis.z * axis.z + c);
}

void main() {
    vec3 p = Position;
    kind = Aux.y;
    age01 = 0.0;
    flameLife = 0.0;
    rnd = Aux.x;
    float time = progress * duration;
    if (Aux.y > 2.5) {
        // язык горит с момента, как огонь дошёл до его основания, и до прихода фронта распада
        float ign = igniteAt(Pivot);
        float rel = releaseAt(sweepKey(Pivot));
        flameLife = smoothstep(ign, ign + 0.06, progress) * (1.0 - smoothstep(rel - 0.05, rel + 0.01, progress));
        float flicker = 0.82 + 0.18 * sin(time * (9.0 + 7.0 * Aux.x) + Aux.x * 40.0);
        float size = Aux.z * flameLife * flicker;
        // стоит вертикально и смотрит на камеру, верх клонит ветром
        vec3 toCamera = cameraLocal - Pivot;
        toCamera.y = 0.0;
        vec3 side = length(toCamera) > 1e-4 ? normalize(vec3(toCamera.z, 0.0, -toCamera.x)) : vec3(1.0, 0.0, 0.0);
        p = Pivot + side * (Position.x * size * 0.5)
                + vec3(0.0, Position.y * size - size * 0.2, 0.0)
                + wind * (Position.y * Position.y * size * 0.3);
    } else if (Aux.y > 0.5) {
        float rel = releaseAt(sweepKey(Pivot));
        float age = (progress - rel) * duration;
        // кубик успевает догореть до конца эффекта
        float life = min(0.8 + 0.8 * Aux.x, max((1.0 - rel) * duration * 0.97, 0.05));
        float a = age / life;
        age01 = a;
        float size = (age <= 0.0 || a >= 1.0) ? 0.0 : voxelSize * (1.0 - a * a);
        float r2 = fract(Aux.x * 7.13), r3 = fract(Aux.x * 3.71);
        vec3 axis = normalize(vec3(Aux.x - 0.5, 0.8, r2 - 0.5));
        float ag = max(age, 0.0);
        // сначала жар поднимает, потом подхватывает ветер; облако расползается вширь
        vec3 across = vec3(-wind.z, 0.0, wind.x);
        vec3 drift = wind * (0.25 * ag + (0.5 + 0.7 * r2) * ag * ag)
                + vec3(0.0, (0.45 + 0.6 * r3) * ag + 0.05 * ag * ag, 0.0)
                + across * (r2 - 0.5) * 1.1 * ag;
        vec3 swirl = vec3(sin(ag * 5.0 + Aux.x * 20.0), 0.5 * sin(ag * 4.0 + r2 * 13.0), cos(ag * 5.0 + r3 * 17.0)) * 0.16 * ag;
        p = Pivot + rotation(axis, ag * (3.0 + 7.0 * r3)) * (Position * size) + drift + swirl;
    }
    vec4 view = WorldMat * vec4(p, 1.0);
    gl_Position = ProjMat * view;
    texCoord = UV0;
    localPos = Aux.y > 0.5 ? Pivot : p;
    viewPos = view.xyz;
    tint = Tint;
}
