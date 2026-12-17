#version 330

// 1.21.11: рисуется пайплайном через VertexBatch; юниформы 1.21.4 собраны в блок PrisonParams
// (пишет PrisonRealm), ProjMat/ModelViewMat — ванильные Projection/DynamicTransforms.

layout(std140) uniform KillEffectProjection {
    mat4 ProjMat;
};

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

// «Тюремное царство». Координаты — от точки на земле под целью (PrisonRig).
// part 0 — куб, врата, глыбы и щупальца: сетка PrisonRig на кадр;
// part 1 — их контур: та же сетка, раздутая по Hull на пару пикселей, видны только задние грани;
// part 2 — трещины на земле: KillScene.Ground, позиция — в сцене.

// 26.3: every declared input must exist in the pipeline's vertex format. Mesh pipelines
// (PrisonRealm.MESH_FORMAT: Position, Normal, Face, Mat, Look, Hull, Local) have no UV0; the
// cracks pipeline (POSITION_TEX: Position, UV0) is built with the GROUND_FORMAT define. An input
// the format lacks is a constant equal to what 1.21.11 read from the disabled attribute
// array: (0, 0, 0, 1).
in vec3 Position;
#ifdef GROUND_FORMAT
in vec2 UV0;
const vec3 Normal = vec3(0.0);
const vec4 Face = vec4(0.0, 0.0, 0.0, 1.0);
const vec4 Mat = vec4(0.0, 0.0, 0.0, 1.0);
const vec4 Look = vec4(0.0, 0.0, 0.0, 1.0);
const vec3 Hull = vec3(0.0);
const vec3 Local = vec3(0.0);
#else
const vec2 UV0 = vec2(0.0);
in vec3 Normal;
in vec4 Face;
in vec4 Mat;
in vec4 Look;
in vec3 Hull;
in vec3 Local;
#endif


out vec3 vPos;
out vec3 vNormal;
out vec4 vFace;
out vec4 vMat;
out vec4 vLook;
out vec3 vLocal;
out vec2 vUv;

/** Толщина контура, пикселей. */
const float OUTLINE = 2.2;

void main() {
    vUv = UV0;
    vNormal = Normal;
    vFace = Face;
    vMat = Mat;
    vLook = Look;
    vLocal = Local;
    vec3 p = Position;
    if (part == 1) p += Hull * (OUTLINE * pixelAngle * length(cameraLocal - Position));
    vPos = p;
    gl_Position = ProjMat * WorldMat * vec4(p, 1.0);
}
