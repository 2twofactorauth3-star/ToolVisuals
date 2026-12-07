float uiDistanceCoverage(vec2 uv) {
    ivec2 size = textureSize(Sampler0, 0);
    vec2 position = uv * vec2(size) - 0.5;
    ivec2 base = ivec2(floor(position));
    vec2 fraction = fract(position);
    vec3 top = mix(texelFetch(Sampler0, clamp(base, ivec2(0), size - 1), 0).rgb,
                   texelFetch(Sampler0, clamp(base + ivec2(1, 0), ivec2(0), size - 1), 0).rgb, fraction.x);
    vec3 bottom = mix(texelFetch(Sampler0, clamp(base + ivec2(0, 1), ivec2(0), size - 1), 0).rgb,
                      texelFetch(Sampler0, clamp(base + ivec2(1, 1), ivec2(0), size - 1), 0).rgb, fraction.x);
    vec3 channels = mix(top, bottom, fraction.y);
    float distance = max(min(channels.r, channels.g), min(max(channels.r, channels.g), channels.b)) - 0.5;
    vec2 dx = dFdx(uv) * vec2(size);
    vec2 dy = dFdy(uv) * vec2(size);
    // Match DistanceFont.PIXEL_RANGE. The small positive offset keeps thin strokes visible.
    float screenRange = 10.0 * inversesqrt(max(dot(dx, dx) + dot(dy, dy), 0.0001));
    float screenDistance = (distance + 0.035) * screenRange;
    return smoothstep(-0.5, 0.5, screenDistance);
}
