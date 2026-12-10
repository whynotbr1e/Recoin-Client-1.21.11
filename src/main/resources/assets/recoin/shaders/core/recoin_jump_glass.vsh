#version 150
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;

flat out mat4 viewProj;
flat out mat4 invViewProj;

void main() {
    viewProj = ProjMat * ModelViewMat;
    gl_Position = viewProj * vec4(Position, 1.0);
    invViewProj = inverse(viewProj);
}
