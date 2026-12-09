#version 150
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;

out vec2 panelCoord;
out vec4 panelColor;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    panelCoord = UV0;
    panelColor = Color;
}
