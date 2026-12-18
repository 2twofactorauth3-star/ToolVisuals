#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;
layout(location = 0) in vec2 localPos;
layout(location = 1) in vec4 tint;
layout(location = 2) flat in vec2 cornerCenter;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 d = abs(localPos) - cornerCenter;
    float distanceToEdge = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - 1.0;
    float pixel = max(length(vec2(dFdx(distanceToEdge), dFdy(distanceToEdge))), 0.00001);
    float coverage = clamp(0.5 - distanceToEdge / pixel, 0.0, 1.0);
    if (coverage <= 0.0) discard;
    fragColor = vec4(tint.rgb, tint.a * coverage * texelFetch(Sampler0, ivec2(0), 0).a);
}
