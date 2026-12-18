#version 330
#extension GL_ARB_separate_shader_objects : require

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec2 UV0;
in vec4 Color;

out vec2 localPos;
out vec4 tint;
flat out vec2 cornerCenter;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    localPos = UV0;
    cornerCenter = max(abs(UV0) - 1.5, vec2(0.0));
    tint = Color * ColorModulator;
}
