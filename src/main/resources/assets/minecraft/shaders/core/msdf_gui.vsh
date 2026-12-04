#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in ivec2 UV2;

out vec2 texCoord;
out vec4 charColor;
out float pxRange;
out vec2 quadCoord;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy, 0.0, 1.0);
    texCoord = UV0;
    charColor = Color;
    pxRange = float(UV2.x) / 100.0;
    quadCoord = vec2(float(UV2.y & 1), float((UV2.y >> 1) & 1));
}
