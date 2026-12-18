#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D CurrentSampler;
layout(std140) uniform HudMask {
    vec4 Mask[129];
};
layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float coverage(vec2 point, vec2 size, vec4 rect, vec4 style) {
    vec2 delta = abs(point - (rect.xy + 0.5 * rect.zw) * size) - rect.zw * size * 0.5;
    if (max(delta.x, delta.y) >= 0.0) return 0.0;
    float radius = style.x * size.y;
    vec2 d = delta + radius;
    float inside = radius - length(max(d, 0.0)) - min(max(d.x, d.y), 0.0);
    return style.y * smoothstep(0.0, 1.0, inside);
}

void main() {
    vec2 size = vec2(textureSize(CurrentSampler, 0));
    vec2 point = vec2(texCoord.x, 1.0 - texCoord.y) * size;
    float amount = 0.0;
    for (int i = 0; i < min(64, int(Mask[0].x)); ++i)
        amount = max(amount, coverage(point, size, Mask[1 + i * 2], Mask[2 + i * 2]));

    vec4 color = texture(CurrentSampler, texCoord);
    if (amount > 0.0) {
        vec2 stepUV = amount * clamp(size.y / 900.0, 1.0, 2.0) / size;
        vec4 sum = color * 4.0;
        for (int y = -2; y <= 2; ++y)
            for (int x = -2; x <= 2; ++x) {
                if (x == 0 && y == 0) continue;
                sum += texture(CurrentSampler, clamp(texCoord + vec2(x,y) * stepUV, 0.5 / size, 1.0 - 0.5 / size))
                     * float((3 - abs(x)) * (3 - abs(y)));
            }
        color = sum / 76.0;
    }
    fragColor = color;
}
