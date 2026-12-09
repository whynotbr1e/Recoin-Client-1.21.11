#version 330

// 1.21.11: рисуется пайплайном через VertexBatch; юниформы 1.21.4 собраны в блок KillFormParams
// (пишет KillFormRenderer), ProjMat/ModelViewMat — ванильные Projection/DynamicTransforms.

layout(std140) uniform KillFormParams {
    mat4 WorldMat;
    float progress;
    float duration;  // секунды на весь эффект
    float height;    // рост цели
    vec4 color;      // rgb — оттенок льда, a — прозрачность из пикера
};

// Kill Effect «Заморозка»: лёд поднимается по телу от ног, скин и броня видны сквозь голубую
// толщу; по границам будущих глыб пробегают трещины. Изнанка глыбы — сплошной лёд: после
// раскалывания видно, что кусок цельный, а не скорлупа.

uniform sampler2D Sampler0;

in vec2 texCoord;
in vec3 localPos;
in vec3 viewPos;
in vec4 aux;
in vec3 edge;
in vec3 tint;
in float flying;
in float melt;
out vec4 fragColor;

const float SHATTER = 0.44;   // то же число в kill_freeze.vsh

float hash(vec3 p) {
    return fract(sin(dot(p, vec3(127.1, 311.7, 74.7))) * 43758.5453);
}

void main() {
    bool spike = aux.y > 1.5;
    vec4 skin = spike ? vec4(1.0) : texture(Sampler0, texCoord);
    if (skin.a < 0.1) discard;
    skin.rgb *= tint;

    float frontY = height * (-0.05 + 1.15 * smoothstep(0.0, 0.32, progress));
    float frozen = (spike || flying > 0.5) ? 1.0 : 1.0 - smoothstep(frontY - 0.04, frontY, localPos.y);

    vec3 n = cross(dFdx(viewPos), dFdy(viewPos));
    float nl = length(n);
    vec3 V = normalize(-viewPos);
    float facing = nl > 1e-8 ? abs(dot(n / nl, V)) : 1.0;
    float fres = pow(1.0 - clamp(facing, 0.0, 1.0), 3.0);
    float spec = pow(clamp(facing, 0.0, 1.0), 24.0);
    // иней искрится на стоящей фигуре; у разлетевшихся глыб искр меньше — меньше ряби
    float frost = step(flying > 0.5 ? 0.985 : 0.93, hash(floor(localPos * 48.0)));

    // трещины — только по границам глыб; проступают по одной, в случайном порядке
    float e = min(min(edge.x, edge.y), edge.z);
    float line = 1.0 - smoothstep(0.0, fwidth(e) * 1.5, e);
    line *= step(aux.w, clamp((progress - 0.3) / 0.12, 0.0, 1.0));

    vec3 col;
    float alpha;
    if (!gl_FrontFacing) {
        // изнанка: толща льда, светлее к краю глыбы
        col = mix(color.rgb * 0.7, vec3(0.86, 0.95, 1.0), 0.55) * (0.8 + 0.2 * facing);
        alpha = 0.92;
    } else {
        // лёд: скин, утопленный в голубую толщу; у шипов — чистый лёд
        float lum = dot(skin.rgb, vec3(0.299, 0.587, 0.114));
        vec3 ice = spike ? mix(color.rgb * 0.6, vec3(0.9, 0.97, 1.0), 0.45)
                         : mix(color.rgb * 0.55 + skin.rgb * 0.3, vec3(0.88, 0.96, 1.0), 0.2 + 0.3 * lum);
        ice += fres * 0.65 + spec * 0.35 + frost * 0.25;
        col = mix(skin.rgb, ice, frozen);
        // светлая кромка ползущего льда
        float rim = exp(-abs(localPos.y - frontY) * 30.0) * (1.0 - smoothstep(0.3, 0.36, progress));
        // свежий скол светится и гаснет после раскалывания
        float fresh = flying > 0.5 ? 1.0 - smoothstep(SHATTER, SHATTER + 0.1, progress) : 1.0;
        col += (rim * 0.8 + line * 0.9 * frozen * fresh) * vec3(0.9, 0.97, 1.0);
        alpha = mix(1.0, 0.8 + 0.2 * fres, frozen);
    }
    // тает — мутнеет и уходит в землю
    col = mix(col, vec3(0.8, 0.9, 1.0), melt * 0.3);
    alpha *= 1.0 - smoothstep(0.55, 1.0, melt);
    fragColor = vec4(col, alpha * color.a);
}
