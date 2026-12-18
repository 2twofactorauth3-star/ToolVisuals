#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 localPos;
layout(location = 1) out vec4 tint;
layout(location = 2) flat out vec2 cornerCenter;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    localPos = UV0;
    cornerCenter = max(abs(UV0) - 1.5, vec2(0.0));
    tint = Color * ColorModulator;
}
