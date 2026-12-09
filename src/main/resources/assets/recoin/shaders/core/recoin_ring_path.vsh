#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in ivec2 UV2;

out vec2 localCoord;
flat out vec2 halfSize;
flat out float outerRadius;
flat out float strokeWidth;
flat out vec2 progressRange;
out vec4 vertexColor;

void main() {
    vec2 padding = sign(UV0) * 0.75;
    gl_Position = ProjMat * ModelViewMat * vec4(Position.xy + padding, 0.0, 1.0);

    localCoord = UV0 + padding;
    halfSize = abs(UV0);

    int packedShape = int(Position.z + 0.5);
    outerRadius = float(packedShape / 4096) / 64.0;
    strokeWidth = float(packedShape % 4096) / 64.0;

    progressRange = vec2(float(UV2.x & 0xFFFF), float(UV2.y & 0xFFFF)) / 65535.0;
    vertexColor = Color;
}
