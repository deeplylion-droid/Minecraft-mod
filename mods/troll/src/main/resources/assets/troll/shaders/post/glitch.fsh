#version 330
#extension GL_ARB_separate_shader_objects : require

// The same block as minecraft:globals.glsl (post shaders cannot #moj_import, and a post shader that
// does not compile sends the player back to the title screen).
layout(std140) uniform Globals {
    ivec3 CameraBlockPos;
    float GlintAlpha;
    vec3 CameraOffset;
    float GameTime;
    vec2 ScreenSize;
    int MenuBlurRadius;
    int UseRgss;
};

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

// The picture breaking: torn slices, colours apart, broken blocks, scan lines. Everything changes about
// 14 times a second (GameTime is a fraction of a day: 24000 ticks).
void main() {
    float ticks = GameTime * 24000.0;
    float t = floor(ticks * 0.7);
    vec2 uv = texCoord;

    float bands = 7.0 + floor(hash(vec2(t, 3.0)) * 24.0);
    float band = floor(uv.y * bands);
    float shift = 0.0;
    if (hash(vec2(band, t)) > 0.70) {
        shift = (hash(vec2(band, t + 7.0)) - 0.5) * 0.18;
    }
    float line = floor(uv.y * 230.0);
    if (hash(vec2(line, t + 13.0)) > 0.985) {
        shift += (hash(vec2(line, t + 19.0)) - 0.5) * 0.5;
    }
    uv.x = fract(uv.x + shift);

    float split = 0.004 + 0.016 * hash(vec2(t, 29.0));
    float r = texture(InSampler, vec2(clamp(uv.x + split, 0.0, 1.0), uv.y)).r;
    float g = texture(InSampler, uv).g;
    float b = texture(InSampler, vec2(clamp(uv.x - split, 0.0, 1.0), uv.y)).b;
    vec3 col = vec3(r, g, b);

    vec2 tile = floor(vec2(uv.x * 26.0, uv.y * 15.0));
    if (hash(tile + t * 1.7) > 0.965) {
        float pick = hash(tile + 5.0 + t);
        float tone = 0.6 + 0.4 * hash(tile + 2.0);
        if (pick < 0.35) {
            col = vec3(1.0, 0.1, 0.8) * tone;
        } else if (pick < 0.6) {
            col = vec3(0.1, 0.95, 1.0) * tone;
        } else if (pick < 0.8) {
            col = 1.0 - col;
        } else {
            col = floor(col * 3.0) / 3.0;
        }
    }
    col *= 0.94 + 0.06 * step(0.5, fract(gl_FragCoord.y * 0.5));
    float d = abs(texCoord.y - fract(ticks * 0.02));
    col += vec3(0.10, 0.06, 0.12) * (1.0 - smoothstep(0.0, 0.06, d));
    fragColor = vec4(col, 1.0);
}
