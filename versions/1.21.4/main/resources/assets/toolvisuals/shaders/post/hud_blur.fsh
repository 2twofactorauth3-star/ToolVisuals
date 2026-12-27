#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D CurrentSampler;
uniform vec4 Mask0;
uniform vec4 Mask1;
uniform vec4 Mask2;
uniform vec4 Mask3;
uniform vec4 Mask4;
uniform vec4 Mask5;
uniform vec4 Mask6;
uniform vec4 Mask7;
uniform vec4 Mask8;
uniform vec4 Mask9;
uniform vec4 Mask10;
uniform vec4 Mask11;
uniform vec4 Mask12;
uniform vec4 Mask13;
uniform vec4 Mask14;
uniform vec4 Mask15;
uniform vec4 Mask16;
uniform vec4 Mask17;
uniform vec4 Mask18;
uniform vec4 Mask19;
uniform vec4 Mask20;
uniform vec4 Mask21;
uniform vec4 Mask22;
uniform vec4 Mask23;
uniform vec4 Mask24;
uniform vec4 Mask25;
uniform vec4 Mask26;
uniform vec4 Mask27;
uniform vec4 Mask28;
uniform vec4 Mask29;
uniform vec4 Mask30;
uniform vec4 Mask31;
uniform vec4 Mask32;
uniform vec4 Mask33;
uniform vec4 Mask34;
uniform vec4 Mask35;
uniform vec4 Mask36;
uniform vec4 Mask37;
uniform vec4 Mask38;
uniform vec4 Mask39;
uniform vec4 Mask40;
uniform vec4 Mask41;
uniform vec4 Mask42;
uniform vec4 Mask43;
uniform vec4 Mask44;
uniform vec4 Mask45;
uniform vec4 Mask46;
uniform vec4 Mask47;
uniform vec4 Mask48;
uniform vec4 Mask49;
uniform vec4 Mask50;
uniform vec4 Mask51;
uniform vec4 Mask52;
uniform vec4 Mask53;
uniform vec4 Mask54;
uniform vec4 Mask55;
uniform vec4 Mask56;
uniform vec4 Mask57;
uniform vec4 Mask58;
uniform vec4 Mask59;
uniform vec4 Mask60;
uniform vec4 Mask61;
uniform vec4 Mask62;
uniform vec4 Mask63;
uniform vec4 Mask64;
uniform vec4 Mask65;
uniform vec4 Mask66;
uniform vec4 Mask67;
uniform vec4 Mask68;
uniform vec4 Mask69;
uniform vec4 Mask70;
uniform vec4 Mask71;
uniform vec4 Mask72;
uniform vec4 Mask73;
uniform vec4 Mask74;
uniform vec4 Mask75;
uniform vec4 Mask76;
uniform vec4 Mask77;
uniform vec4 Mask78;
uniform vec4 Mask79;
uniform vec4 Mask80;
uniform vec4 Mask81;
uniform vec4 Mask82;
uniform vec4 Mask83;
uniform vec4 Mask84;
uniform vec4 Mask85;
uniform vec4 Mask86;
uniform vec4 Mask87;
uniform vec4 Mask88;
uniform vec4 Mask89;
uniform vec4 Mask90;
uniform vec4 Mask91;
uniform vec4 Mask92;
uniform vec4 Mask93;
uniform vec4 Mask94;
uniform vec4 Mask95;
uniform vec4 Mask96;
uniform vec4 Mask97;
uniform vec4 Mask98;
uniform vec4 Mask99;
uniform vec4 Mask100;
uniform vec4 Mask101;
uniform vec4 Mask102;
uniform vec4 Mask103;
uniform vec4 Mask104;
uniform vec4 Mask105;
uniform vec4 Mask106;
uniform vec4 Mask107;
uniform vec4 Mask108;
uniform vec4 Mask109;
uniform vec4 Mask110;
uniform vec4 Mask111;
uniform vec4 Mask112;
uniform vec4 Mask113;
uniform vec4 Mask114;
uniform vec4 Mask115;
uniform vec4 Mask116;
uniform vec4 Mask117;
uniform vec4 Mask118;
uniform vec4 Mask119;
uniform vec4 Mask120;
uniform vec4 Mask121;
uniform vec4 Mask122;
uniform vec4 Mask123;
uniform vec4 Mask124;
uniform vec4 Mask125;
uniform vec4 Mask126;
uniform vec4 Mask127;
uniform vec4 Mask128;

in vec2 texCoord;
out vec4 fragColor;

float coverage(vec2 point, vec2 size, vec4 rect, vec4 style) {
    vec2 delta = abs(point - (rect.xy + 0.5 * rect.zw) * size) - rect.zw * size * 0.5;
    if (max(delta.x, delta.y) >= 0.0) return 0.0;
    float radius = style.x * size.y;
    vec2 d = delta + radius;
    float inside = radius - length(max(d, 0.0)) - min(max(d.x, d.y), 0.0);
    return style.y * smoothstep(0.0, 1.0, inside);
}

bool touchesTile(vec2 masks, int tile) {
    int bits = int(tile < 16 ? masks.x : masks.y);
    return (bits & (1 << (tile & 15))) != 0;
}

void main() {
    vec2 size = vec2(textureSize(CurrentSampler, 0));
    vec2 point = vec2(texCoord.x, 1.0 - texCoord.y) * size;
    float amount = 0.0;
    ivec2 cell = clamp(ivec2(vec2(texCoord.x, 1.0 - texCoord.y) * vec2(8, 4)), ivec2(0), ivec2(7, 3));
    int tile = cell.y * 8 + cell.x;
    if (Mask0.x > 0.0 && (Mask0.y == 0.0 || touchesTile(Mask2.zw, tile))) {
        if (Mask0.x > 0.0) amount = max(amount, coverage(point, size, Mask1, Mask2));
        if (Mask0.x > 1.0) amount = max(amount, coverage(point, size, Mask3, Mask4));
        if (Mask0.x > 2.0) amount = max(amount, coverage(point, size, Mask5, Mask6));
        if (Mask0.x > 3.0) amount = max(amount, coverage(point, size, Mask7, Mask8));
    }
    if (Mask0.x > 4.0 && (Mask0.y == 0.0 || touchesTile(Mask10.zw, tile))) {
        if (Mask0.x > 4.0) amount = max(amount, coverage(point, size, Mask9, Mask10));
        if (Mask0.x > 5.0) amount = max(amount, coverage(point, size, Mask11, Mask12));
        if (Mask0.x > 6.0) amount = max(amount, coverage(point, size, Mask13, Mask14));
        if (Mask0.x > 7.0) amount = max(amount, coverage(point, size, Mask15, Mask16));
    }
    if (Mask0.x > 8.0 && (Mask0.y == 0.0 || touchesTile(Mask18.zw, tile))) {
        if (Mask0.x > 8.0) amount = max(amount, coverage(point, size, Mask17, Mask18));
        if (Mask0.x > 9.0) amount = max(amount, coverage(point, size, Mask19, Mask20));
        if (Mask0.x > 10.0) amount = max(amount, coverage(point, size, Mask21, Mask22));
        if (Mask0.x > 11.0) amount = max(amount, coverage(point, size, Mask23, Mask24));
    }
    if (Mask0.x > 12.0 && (Mask0.y == 0.0 || touchesTile(Mask26.zw, tile))) {
        if (Mask0.x > 12.0) amount = max(amount, coverage(point, size, Mask25, Mask26));
        if (Mask0.x > 13.0) amount = max(amount, coverage(point, size, Mask27, Mask28));
        if (Mask0.x > 14.0) amount = max(amount, coverage(point, size, Mask29, Mask30));
        if (Mask0.x > 15.0) amount = max(amount, coverage(point, size, Mask31, Mask32));
    }
    if (Mask0.x > 16.0 && (Mask0.y == 0.0 || touchesTile(Mask34.zw, tile))) {
        if (Mask0.x > 16.0) amount = max(amount, coverage(point, size, Mask33, Mask34));
        if (Mask0.x > 17.0) amount = max(amount, coverage(point, size, Mask35, Mask36));
        if (Mask0.x > 18.0) amount = max(amount, coverage(point, size, Mask37, Mask38));
        if (Mask0.x > 19.0) amount = max(amount, coverage(point, size, Mask39, Mask40));
    }
    if (Mask0.x > 20.0 && (Mask0.y == 0.0 || touchesTile(Mask42.zw, tile))) {
        if (Mask0.x > 20.0) amount = max(amount, coverage(point, size, Mask41, Mask42));
        if (Mask0.x > 21.0) amount = max(amount, coverage(point, size, Mask43, Mask44));
        if (Mask0.x > 22.0) amount = max(amount, coverage(point, size, Mask45, Mask46));
        if (Mask0.x > 23.0) amount = max(amount, coverage(point, size, Mask47, Mask48));
    }
    if (Mask0.x > 24.0 && (Mask0.y == 0.0 || touchesTile(Mask50.zw, tile))) {
        if (Mask0.x > 24.0) amount = max(amount, coverage(point, size, Mask49, Mask50));
        if (Mask0.x > 25.0) amount = max(amount, coverage(point, size, Mask51, Mask52));
        if (Mask0.x > 26.0) amount = max(amount, coverage(point, size, Mask53, Mask54));
        if (Mask0.x > 27.0) amount = max(amount, coverage(point, size, Mask55, Mask56));
    }
    if (Mask0.x > 28.0 && (Mask0.y == 0.0 || touchesTile(Mask58.zw, tile))) {
        if (Mask0.x > 28.0) amount = max(amount, coverage(point, size, Mask57, Mask58));
        if (Mask0.x > 29.0) amount = max(amount, coverage(point, size, Mask59, Mask60));
        if (Mask0.x > 30.0) amount = max(amount, coverage(point, size, Mask61, Mask62));
        if (Mask0.x > 31.0) amount = max(amount, coverage(point, size, Mask63, Mask64));
    }
    if (Mask0.x > 32.0 && (Mask0.y == 0.0 || touchesTile(Mask66.zw, tile))) {
        if (Mask0.x > 32.0) amount = max(amount, coverage(point, size, Mask65, Mask66));
        if (Mask0.x > 33.0) amount = max(amount, coverage(point, size, Mask67, Mask68));
        if (Mask0.x > 34.0) amount = max(amount, coverage(point, size, Mask69, Mask70));
        if (Mask0.x > 35.0) amount = max(amount, coverage(point, size, Mask71, Mask72));
    }
    if (Mask0.x > 36.0 && (Mask0.y == 0.0 || touchesTile(Mask74.zw, tile))) {
        if (Mask0.x > 36.0) amount = max(amount, coverage(point, size, Mask73, Mask74));
        if (Mask0.x > 37.0) amount = max(amount, coverage(point, size, Mask75, Mask76));
        if (Mask0.x > 38.0) amount = max(amount, coverage(point, size, Mask77, Mask78));
        if (Mask0.x > 39.0) amount = max(amount, coverage(point, size, Mask79, Mask80));
    }
    if (Mask0.x > 40.0 && (Mask0.y == 0.0 || touchesTile(Mask82.zw, tile))) {
        if (Mask0.x > 40.0) amount = max(amount, coverage(point, size, Mask81, Mask82));
        if (Mask0.x > 41.0) amount = max(amount, coverage(point, size, Mask83, Mask84));
        if (Mask0.x > 42.0) amount = max(amount, coverage(point, size, Mask85, Mask86));
        if (Mask0.x > 43.0) amount = max(amount, coverage(point, size, Mask87, Mask88));
    }
    if (Mask0.x > 44.0 && (Mask0.y == 0.0 || touchesTile(Mask90.zw, tile))) {
        if (Mask0.x > 44.0) amount = max(amount, coverage(point, size, Mask89, Mask90));
        if (Mask0.x > 45.0) amount = max(amount, coverage(point, size, Mask91, Mask92));
        if (Mask0.x > 46.0) amount = max(amount, coverage(point, size, Mask93, Mask94));
        if (Mask0.x > 47.0) amount = max(amount, coverage(point, size, Mask95, Mask96));
    }
    if (Mask0.x > 48.0 && (Mask0.y == 0.0 || touchesTile(Mask98.zw, tile))) {
        if (Mask0.x > 48.0) amount = max(amount, coverage(point, size, Mask97, Mask98));
        if (Mask0.x > 49.0) amount = max(amount, coverage(point, size, Mask99, Mask100));
        if (Mask0.x > 50.0) amount = max(amount, coverage(point, size, Mask101, Mask102));
        if (Mask0.x > 51.0) amount = max(amount, coverage(point, size, Mask103, Mask104));
    }
    if (Mask0.x > 52.0 && (Mask0.y == 0.0 || touchesTile(Mask106.zw, tile))) {
        if (Mask0.x > 52.0) amount = max(amount, coverage(point, size, Mask105, Mask106));
        if (Mask0.x > 53.0) amount = max(amount, coverage(point, size, Mask107, Mask108));
        if (Mask0.x > 54.0) amount = max(amount, coverage(point, size, Mask109, Mask110));
        if (Mask0.x > 55.0) amount = max(amount, coverage(point, size, Mask111, Mask112));
    }
    if (Mask0.x > 56.0 && (Mask0.y == 0.0 || touchesTile(Mask114.zw, tile))) {
        if (Mask0.x > 56.0) amount = max(amount, coverage(point, size, Mask113, Mask114));
        if (Mask0.x > 57.0) amount = max(amount, coverage(point, size, Mask115, Mask116));
        if (Mask0.x > 58.0) amount = max(amount, coverage(point, size, Mask117, Mask118));
        if (Mask0.x > 59.0) amount = max(amount, coverage(point, size, Mask119, Mask120));
    }
    if (Mask0.x > 60.0 && (Mask0.y == 0.0 || touchesTile(Mask122.zw, tile))) {
        if (Mask0.x > 60.0) amount = max(amount, coverage(point, size, Mask121, Mask122));
        if (Mask0.x > 61.0) amount = max(amount, coverage(point, size, Mask123, Mask124));
        if (Mask0.x > 62.0) amount = max(amount, coverage(point, size, Mask125, Mask126));
        if (Mask0.x > 63.0) amount = max(amount, coverage(point, size, Mask127, Mask128));
    }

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
