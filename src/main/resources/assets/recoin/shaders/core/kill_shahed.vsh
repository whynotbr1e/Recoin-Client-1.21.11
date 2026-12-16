#version 330

// 1.21.11: рисуется пайплайном через VertexBatch; юниформы 1.21.4 собраны в блок ShahedParams
// (пишет ShahedStrike), ProjMat/ModelViewMat — ванильные Projection/DynamicTransforms.

layout(std140) uniform KillEffectProjection {
    mat4 ProjMat;
};

layout(std140) uniform ShahedParams {
    mat4 WorldMat;
    mat4 pieces[12];
    int part;
    vec3 cameraLocal;
    vec3 lightDir;
    float ambient;     // свет неба на месте: днём 1, ночью меньше
    float appear;      // 0..1: дрон проявляется вдали точечным растром
    float tau;         // секунд после взрыва; < 0 — ещё летит
    float paint;       // 0 — чёрная «Герань-2», 1 — серая
    float propAngle;
    float propBlur;    // на сколько радиан смазана лопасть за кадр
    vec4 scorch;       // x, z середины пятна, радиус, непрозрачность
    vec4 crater;       // x, z середины воронки, радиус, непрозрачность
    float debris;      // 0..1: грунт из воронки долетел и лёг
    float glow;        // отсвет огня на земле
    float seed;
};

// «Шахед». Координаты — от точки на земле под целью (ShahedRig).
// part 0 — дрон и обломки: сетка ShahedRig в осях дрона, загружена один раз; кусок (Mat.y)
//   ставит матрица pieces[] — у скрытого она нулевая, его треугольники схлопываются;
// part 1 — диск винта: та же раскладка;
// part 2 — подпалина на земле: KillScene.Ground, позиция — уже в сцене.

// 26.3: every declared input must exist in the pipeline's vertex format. Mesh pipelines
// (ShahedStrike.MESH_FORMAT: Position, Normal, Mat, Local) have no UV0; the ground pipeline
// (POSITION_TEX: Position, UV0) is built with the GROUND_FORMAT define. An input the format
// lacks is a constant equal to what 1.21.11 read from the disabled attribute array: (0, 0, 0, 1).
in vec3 Position;
#ifdef GROUND_FORMAT
in vec2 UV0;
const vec3 Normal = vec3(0.0);
const vec4 Mat = vec4(0.0, 0.0, 0.0, 1.0);
const vec3 Local = vec3(0.0);
#else
const vec2 UV0 = vec2(0.0);
in vec3 Normal;
in vec4 Mat;
in vec3 Local;
#endif


out vec3 vPos;
out vec3 vNormal;
out vec4 vMat;
out vec3 vLocal;
out vec2 vUv;

void main() {
    vUv = UV0;
    vMat = Mat;
    vLocal = Local;
    vec3 p = Position;
    vec3 n = Normal;
    if (part != 2) {
        mat4 m = pieces[int(Mat.y + 0.5)];
        p = (m * vec4(Position, 1.0)).xyz;
        n = mat3(m) * Normal;
    }
    vPos = p;
    vNormal = n;
    gl_Position = ProjMat * WorldMat * vec4(p, 1.0);
}
